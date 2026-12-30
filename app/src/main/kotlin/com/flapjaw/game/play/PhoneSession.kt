package com.flapjaw.game.play

import android.os.Handler
import android.os.Looper
import com.flapjaw.game.audio.Codec
import com.flapjaw.game.audio.msToSamples
import com.flapjaw.game.model.*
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
