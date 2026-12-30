package com.flapjaw.game.play

import android.os.Handler
import android.os.Looper
import com.flapjaw.game.audio.Codec
import com.flapjaw.game.audio.msToSamples
import com.flapjaw.game.model.*
import org.json.JSONObject
import java.io.File
import java.util.concurrent.Executors

/** What a session needs from the rest of the app; tests hand in fakes. */
class Gear(
    val device: String,
    /** Known only to this phone and its host: proves after a lost connection that we are the same phone. */
    val key: String,
    val cache: File,
    val clips: () -> List<Clip>,
    val clip: (String) -> Clip?,
    val pack: (Clip) -> File,
    val install: (File) -> Clip?,
    val encode: (ShortArray) -> ByteArray = Codec::encode,
    val decode: (ByteArray) -> ShortArray = Codec::decode,
)

/** True while voices are still travelling and the premiere has to wait a moment. */
val Session.loading: Boolean get() = (this as? PhoneSession)?.loading ?: false

/** What people type on their phones to get in without a code ("192.168.1.5"). Can change while the room is open; listeners hear about it. Empty for guests, shared-phone rooms and without Wi-Fi. */
val Session.address: String get() = (this as? HostSession)?.address.orEmpty()

/** Phones play together only when this is the same on both. 1: up to version 0.2.2. */
internal const val PROTOCOL = 2
internal const val MAX_VOICE = 6L shl 20

/** How fast one phone may throw: [most] at once, then three a second. Any thread. */
internal class Arm(private val most: Float) {
    private var left = most; private var at = System.nanoTime()
    @Synchronized fun throws(): Boolean { val now = System.nanoTime(); left = minOf(most, left + (now - at) / 1e9f * 3); at = now; if (left < 1) return false; left--; return true }
}

/** What host and guest have in common: listeners, finished voices, clips and the hop between threads. */
abstract class PhoneSession(internal val gear: Gear) : Session {
    override val device get() = gear.device
    final override var problem: String? = null; protected set
    abstract val loading: Boolean

    internal val main = Handler(Looper.getMainLooper())
    private val worker = Executors.newSingleThreadExecutor()
    private val listeners = LinkedHashSet<() -> Unit>()
    internal val takes = HashMap<Int, Performance>()
    private val clips = HashMap<String, Clip>()
    @Volatile internal var over = false

    override fun listen(l: () -> Unit) { listeners += l }
    override fun unlisten(l: () -> Unit) { listeners -= l }
    internal fun tell() = listeners.toList().forEach { if (it in listeners) it() }

    internal fun ui(f: () -> Unit) { main.post { if (!over) f() } }
    /** Encoding, decoding and files, one after the other, away from the main thread. */
    internal fun work(f: () -> Unit) { if (!over) runCatching { worker.execute(f) } }

    // ---- throwing things at the film ----
    private val arm = Arm(5f); private var counted = 0 to 0; private var countedAt = 0 to 0
    /** The running showing. The number of a part is never used again, not even in the next game, where rounds and showings start anew. */
    private val now get() = (state.films.firstOrNull()?.parts?.firstOrNull()?.id ?: -1) to state.playCount
    override var onToss: ((Toss) -> Unit)? = null
    /** Counts are of one showing of a film, so the next one starts at nothing. */
    override val tossed get() = if (countedAt == now) counted else 0 to 0
    internal fun count(c: Pair<Int, Int>) { counted = c; countedAt = now }
    internal fun count(t: Toss) = count(tossed.let { (r, m) -> if (t.rose) r + 1 to m else r to m + 1 })
    internal val showing get() = state.phase == Phase.PREMIERE && state.playCount > 0
    override fun toss(t: Toss): Boolean { if (!showing || localPlayers.none { it.id == t.by } || !arm.throws()) return false; count(t); pass(t); return true }
    /** Sends a throw that was just counted on its way. */
    internal abstract fun pass(t: Toss)
    /** The place travels in thousandths, [n] is the showing it was meant for. */
    internal fun write(t: Toss): JSONObject = JSONObject().put("t", "toss").put("id", t.by).put("rose", t.rose).put("x", (t.x * 1000).toInt()).put("y", (t.y * 1000).toInt()).put("n", state.playCount)
    internal fun read(o: JSONObject) = Toss(o.getInt("id"), o.getBoolean("rose"), o.getInt("x").coerceIn(0, 1000) / 1000f, o.getInt("y").coerceIn(0, 1000) / 1000f)

    override fun performance(partId: Int) = takes[partId]
    override fun clip(id: String): Clip? = clips[id] ?: gear.clip(id)?.also { clips[id] = it }
    internal fun keepClip(id: String, c: Clip) { clips[id] = c }

    /** Bytes from another phone to sound; null when they are no good. Off the main thread. */
    internal fun decode(bytes: ByteArray): ShortArray? = try { gear.decode(bytes).takeIf { it.isNotEmpty() } } catch (_: Exception) { null } catch (_: OutOfMemoryError) { null }
    /** A take is always exactly as long as its clip, whatever was sent. */
    internal fun fit(partId: Int, pcm: ShortArray): ShortArray {
        val film = state.films.firstOrNull { f -> f.parts.any { it.id == partId } }
        val n = msToSamples(film?.let { clip(it.clipId) }?.lengthMs ?: return pcm)
        return if (pcm.size == n) pcm else pcm.copyOf(n)
    }
    /** Forget voices of earlier rounds and of parts that got mumbled after all. */
    internal fun forgetOldTakes() { takes.keys.retainAll { (state.part(it)?.playerId ?: -1) >= 0 } }

    internal fun shut() { over = true; listeners.clear(); worker.shutdown() }
}
