package com.flapjaw.game.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.media.SoundPool
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.SystemClock
import android.util.Log
import com.flapjaw.game.Prefs
import com.flapjaw.game.scenes.Props
import com.flapjaw.game.scenes.Theme
import com.flapjaw.game.scenes.Tune
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.concurrent.thread
import kotlin.math.max
import kotlin.math.min

/** Where finished sounds wait for the next start. Those of an older version of the game go away. */
private fun shelf(ctx: Context): File {
    val now = "sound-${File(ctx.packageCodePath).lastModified()}"
    ctx.cacheDir.listFiles { f -> (f.name.startsWith("sound-") || f.name.startsWith("tune-")) && f.name != now }?.forEach { it.deleteRecursively() }
    return File(ctx.cacheDir, now).apply { mkdirs() }
}
private fun bytes(pcm: ShortArray, head: Int = 0): ByteBuffer = ByteBuffer.allocate(head + 2 * pcm.size).order(ByteOrder.LITTLE_ENDIAN).apply { position(head); slice().order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().put(pcm); rewind() }

/** The menu's tunes. Step aside while a film or a recording runs, and never play over somebody else's music. Main thread only. */
object Music {
    /** Enough bars to start with; the rest is made faster than it plays. */
    private const val HEAD = 2
    private const val BEAT = RATE / 2
    private const val PHRASE = 8 * RATE
    /** Beside a big sound the tune goes down to about 10 dB below a film. */
    private const val LOW = 0.36f

    /** A tune in a file of raw samples, which may still be growing. */
    private class Disc(val tune: Tune) {
        @Volatile var file: File? = null
        @Volatile var bars = 0
        /** The phrase to go on with after a pause. */
        @Volatile var at = 0
        val all get() = tune.bars + Theme.LEAD
        val full get() = bars == all
    }
    private val discs = Tune.values().map { Disc(it) }
    @Volatile private var making = false
    private var made = false
    private var wanted: Context? = null
    private var which = Tune.MAIN
    private var player: Loop? = null
    @Volatile private var lowUntil = 0L
    /** Another app was playing when we came: the player chose their own music. */
    private var shy = false

    /** [on]: the page in front of the player goes with music, best with [tune]. */
    fun want(ctx: Context, on: Boolean, tune: Tune = Tune.MAIN) { wanted = if (on) ctx.applicationContext else null; if (on) which = tune; update() }
    /** The app comes to the front. */
    fun arrive(ctx: Context) {
        val on = (ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager).isMusicActive
        // After a short moment away Android may still hear our own last notes, which says nothing about other apps
        if (!on || !Loop.ringing && SystemClock.elapsedRealtime() - Loop.ended > 2000) shy = on
    }
    /** The player asked for it just now, whatever else is playing. */
    fun ask() { shy = false }
    /** A call or another app took the sound over; the tune waits until the app is opened again. */
    internal fun yield() { shy = true; player?.let { it.fading = true }; player = null }
    /** Something louder plays for so long. */
    internal fun low(ms: Int) { lowUntil = max(lowUntil, SystemClock.uptimeMillis() + ms) }

    internal fun update() {
        val ctx = wanted?.takeIf { Prefs(it).music && Focus.free }
        if (ctx == null) { player?.let { it.fading = true }; player = null; return }
        if (shy) return
        val p = player; val best = discs[which.ordinal].takeIf { it.full }
        if (p != null && p.isAlive) { if (best != null) p.disc = best; return }
        val am = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        if (am.mode != AudioManager.MODE_NORMAL) return
        val d = best ?: discs.firstOrNull { it.bars >= HEAD } ?: return make(ctx)
        player = Loop(d).also { it.start() }
        if (!made) make(ctx)
    }

    /** Reads or makes all tunes, the main one first, bar by bar. */
    private fun make(ctx: Context) {
        if (making || made) return
        making = true; made = true
        val main = Handler(Looper.getMainLooper())
        thread(name = "tune") {
            Process.setThreadPriority(5) // gives way to the pages, but Android would send anything lower to its slowest corner
            try {
                val dir = shelf(ctx)
                for (d in discs) {
                    val f = File(dir, "${d.tune}.pcm"); d.file = f
                    if (f.length() == 2L * RATE * d.all) d.bars = d.all
                    else f.outputStream().use { o -> d.bars = 0; Theme.play(d.tune) { o.write(bytes(it).array()); if (++d.bars == HEAD) main.post { update() }; true } }
                    main.post { update() }
                    if (d.tune == Tune.MAIN) Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND)
                }
            } catch (e: Throwable) { Log.w("flapjaw", "tune", e); for (d in discs) if (!d.full) d.bars = 0 } // no room or no memory: the game is fine without it
            making = false
        }
    }

    private class Loop(@Volatile var disc: Disc) : Thread("music") {
        @Volatile var fading = false
        init { going.incrementAndGet() }

        /** One record on the turntable; two while one tune takes over from another. */
        private class Side(val disc: Disc, var pos: Int) {
            val file = RandomAccessFile(disc.file!!, "r"); val raw = ByteArray(2 * FRAME); val pcm = ShortArray(FRAME); private val view = ByteBuffer.wrap(raw).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer(); var gain = 0f
            /** The next [FRAME] samples; silence before the first. After the last bar it goes on after the same bars at the start. */
            fun read() {
                if (pos >= disc.all * RATE) pos -= disc.tune.bars * RATE
                if (pos < 0) pcm.fill(0) else { file.seek(2L * pos); file.readFully(raw); view.rewind(); view.get(pcm) }
                pos += FRAME
            }
        }

        override fun run() {
            Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO)
            var t: AudioTrack? = null; var cur: Side? = null; var old: Side? = null
            try {
                t = AudioTrack.Builder()
                    .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                    .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(RATE).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                    .setTransferMode(AudioTrack.MODE_STREAM).setBufferSizeInBytes(max(2 * FRAME * 6, AudioTrack.getMinBufferSize(RATE, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT))).build(); t.play()
                val piece = ByteBuffer.allocateDirect(2 * FRAME).order(ByteOrder.nativeOrder()); var g = 1f; var low = 1f; var late = false
                // Everything starts one frame early to come in without a click and be there in full on the beat
                var a = Side(disc, disc.at * RATE - FRAME); cur = a
                while (true) {
                    val next = disc
                    if (next !== a.disc && old == null && (a.pos + FRAME) % BEAT == 0) { old = a; a = Side(next, enter(next, a.pos + FRAME) - FRAME); cur = a }
                    // Caught up with the bars being made: wait for three more
                    val left = a.disc.bars * RATE - a.pos; late = !a.disc.full && left < if (late) 3 * RATE else RATE / 2
                    if (late && g <= 0f && !fading) { if (!making) break; sleep(100); continue }
                    a.read(); val b = old; b?.read()
                    val quiet = if (SystemClock.uptimeMillis() < lowUntil) LOW else 1f
                    piece.clear()
                    for (k in 0 until FRAME) {
                        // A quarter of a second in or out
                        g = if (fading || late) max(0f, g - 4f / RATE) else min(1f, g + 4f / RATE)
                        low = if (low > quiet) max(quiet, low - 12f / RATE) else min(quiet, low + 1f / RATE)
                        a.gain = min(1f, a.gain + 1f / FRAME); var v = a.pcm[k] * a.gain
                        if (b != null) { b.gain = max(0f, b.gain - 1f / BEAT); v += b.pcm[k] * b.gain }
                        piece.putShort(2 * k, (v * g * low).toInt().coerceIn(-32768, 32767).toShort())
                    }
                    if (b != null && b.gain <= 0f) { b.file.close(); old = null }
                    if (a.disc.tune != Tune.WIN) a.disc.at = max(0, a.pos) / PHRASE * 8
                    if (t.write(piece, 2 * FRAME, AudioTrack.WRITE_BLOCKING) <= 0) { Log.w("flapjaw", "music stopped"); break }
                    if (fading && g <= 0f) break
                }
            } catch (e: Exception) { Log.w("flapjaw", "music", e); if (e is java.io.IOException) lost() } finally { t?.release(); cur?.file?.close(); old?.file?.close(); ended = SystemClock.elapsedRealtime(); going.decrementAndGet() }
        }
        /** Android may empty the cache at any time; the next page makes the tunes again. */
        private fun lost() { Handler(Looper.getMainLooper()).post { if (!making) { made = false; for (d in discs) d.bars = 0 } } }
        companion object { private val going = java.util.concurrent.atomic.AtomicInteger()
            /** Coming back quickly starts the next one while the last still fades: count, or the old one's end hides the new one. */
            val ringing get() = going.get() > 0
            @Volatile var ended = -2001L }
    }

    /** Where [d] comes in when the tune before it is at sample [from]: at the same place of a phrase, so that the harmony fits. Only the last one always starts at its top. */
    private fun enter(d: Disc, from: Int): Int = if (d.tune == Tune.WIN) 0 else entry(d.at, from)
    internal fun entry(at: Int, from: Int) = at * RATE + ((from - at * RATE) % PHRASE + PHRASE) % PHRASE
}

/** Short sounds of the interface. */
object Sfx {
    /** [takes]: versions of the sound. One that [climbs] goes through them when it is played again and again, others never play the same twice. [over]: ms for which the tune steps back. */
    enum class Kind(internal val takes: Int, internal val climbs: Boolean, internal val over: Int, internal val print: (Props, Int) -> ShortArray) {
        TAP(3, false, 0, Props::tap), BACK(1, false, 0, { p, _ -> p.back() }), TOGGLE(1, false, 0, { p, _ -> p.toggle() }), TICK(3, true, 300, Props::tick),
        WHOOSH(1, false, 0, { p, _ -> p.whoosh() }), SQUEAK(4, false, 0, Props::squeak), STAMP(1, false, 300, { p, _ -> p.stamp() }), SCORE(6, true, 0, Props::score),
        POP(1, false, 300, { p, _ -> p.pop() }), FLASH(1, false, 0, { p, _ -> p.flash() }), SPLAT(3, false, 0, Props::splat), PETALS(2, false, 0, Props::petals), CURTAIN(1, false, 1500, { p, _ -> p.curtain() }),
        FANFARE(1, false, 2000, { p, _ -> p.fanfare() }), DRUMROLL(1, false, 2600, { p, _ -> p.drumroll() }), APPLAUSE(1, false, 3500, { p, _ -> p.applause() }),
        SUSPENSE(1, false, 3600, { p, _ -> p.suspense() }), TRIUMPH(1, false, 4000, { p, _ -> p.triumph() });
        internal val ids = java.util.concurrent.atomic.AtomicIntegerArray(takes); internal var take = 0; internal var last = -9999L
    }
    private var pool: SoundPool? = null
    /** What may still sound, to be able to stop it. */
    private val live = IntArray(8); private var spin = 0
    private var mute = false
    /** The game is in the background: whatever its pages still have on their minds, nobody wants to hear it over a call. */
    var away = false; set(on) { field = on; if (on) hush() }
    @Volatile var on = false; private set

    /** Also called when the setting changes. */
    fun load(ctx: Context) {
        on = Prefs(ctx).sound
        if (!on) return hush()
        if (pool != null) return
        val app = ctx.applicationContext
        val p = SoundPool.Builder().setMaxStreams(live.size).setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()).build(); pool = p
        thread(name = "sfx") { try {
            val dir = shelf(app); val props = lazy { Props() }
            for (k in Kind.values()) for (i in 0 until k.takes) {
                val f = File(dir, "$k$i.wav")
                if (!f.exists()) { val tmp = File(dir, "$k$i.tmp"); tmp.writeBytes(wav(k.print(props.value, i))); tmp.renameTo(f) }
                k.ids.set(i, p.load(f.path, 1))
            }
        } catch (e: Throwable) { Log.w("flapjaw", "sounds", e) } }
    }
    private fun wav(pcm: ShortArray): ByteArray = bytes(pcm, 44).apply {
        put("RIFF".toByteArray()).putInt(36 + 2 * pcm.size).put("WAVEfmt ".toByteArray()).putInt(16).putShort(1).putShort(1).putInt(RATE).putInt(2 * RATE).putShort(2).putShort(16).put("data".toByteArray()).putInt(2 * pcm.size)
    }.array()

    /** Main thread only. Sounds overlap; a long one is not cut off by taps. */
    fun play(k: Kind, volume: Float = 1f) {
        val p = pool; if (!on || mute || away || p == null) return
        val now = SystemClock.uptimeMillis()
        k.take = if (k.climbs) { if (now - k.last < 1200) min(k.take + 1, k.takes - 1) else 0 } else (k.take + 1 + kotlin.random.Random.nextInt(max(1, k.takes - 1))) % k.takes
        k.last = now
        val s = p.play(k.ids.get(k.take), volume, volume, if (k.over > 0) 2 else 1, 0, 1f)
        if (s != 0) { live[spin++ % live.size] = s; if (k.over > 0) Music.low(k.over) }
    }
    /** Stops everything at once, and keeps quiet as long as the microphone is open ([mic]). */
    fun hush(mic: Boolean = mute) { mute = mic; for (s in live) if (s != 0) pool?.stop(s); live.fill(0) }
}
