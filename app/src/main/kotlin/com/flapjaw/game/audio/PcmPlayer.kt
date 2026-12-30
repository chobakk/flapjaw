package com.flapjaw.game.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTimestamp
import android.media.AudioTrack
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.util.Log
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.*

/** Plays one finished buffer, or a loop that can change; other apps' music pauses meanwhile. Position is what is audible now, so the picture stays in sync. */
class PcmPlayer(private val ctx: Context) {
    private val main = Handler(Looper.getMainLooper())
    @Volatile private var run: Run? = null

    /** 0 before the first play(); keeps its last value after stop(). */
    val positionMs: Int get() = run?.position() ?: 0

    /** Starts from the top, also when already playing. onEnd comes once on the main thread, never after stop(); early when a call takes over. */
    fun play(pcm: ShortArray, onEnd: () -> Unit) = go(Run(pcm, null, onEnd), null)
    /** Plays [r] round and round until stop(); positionMs is the place in it. A call that takes over ends it with onCut, and once the call is over onBack may start it again. */
    fun loop(r: Round, onBack: () -> Unit, onCut: () -> Unit) = go(Run(ShortArray(0), Turntable(r), onCut), onBack)
    /** Another sound at the same place, without a gap. */
    fun swap(r: Round) { run?.table?.put(r) }
    /** The sample of the loop that goes out next. */
    val ahead: Int get() = run?.table?.at ?: 0
    private fun go(r: Run, onBack: (() -> Unit)?) { stop(); run = r; Focus.take(ctx, this, false, onBack) { r.cut() }; r.start() }
    fun stop() { run?.halt(); Focus.drop(this) }

    private inner class Run(val pcm: ShortArray, val table: Turntable?, val onEnd: () -> Unit) : Thread("player") {
        @Volatile private var live = true
        private val totalMs = samplesToMs(pcm.size)
        // Guarded by lock, which is never held during a blocking write
        private val lock = Any()
        private var track: AudioTrack? = null
        private var stamp: AudioTimestamp? = null
        private var askedNs = 0L
        /** Without working audio out the clock runs on alone, so the show goes on. */
        private var muteFromNs = 0L; private var muteFromMs = 0.0
        private val clock = SmoothClock()
        private var stoppedMs = -1

        fun position(): Int = synchronized(lock) {
            if (stoppedMs >= 0) stoppedMs else { val now = System.nanoTime(); val ms = clock.read(now, heardMs(now)); if (table != null) samplesToMs(table.where((ms * RATE / 1000).toLong())) else min(totalMs, ms.toInt()) }
        }

        fun halt() { synchronized(lock) {
            if (!live) return
            stoppedMs = position(); live = false
            // lets go of a write that is waiting for room
            try { track?.pause(); track?.flush() } catch (e: IllegalStateException) {}
        } }

        fun cut() { if (live) { halt(); onEnd() } }

        override fun run() {
            Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO)
            val t = if (pcm.isEmpty() && table == null) null else open()
            synchronized(lock) { track = t; if (t == null) mute() }
            try {
                t?.play()
                val piece = ByteBuffer.allocateDirect(2 * FRAME).order(ByteOrder.nativeOrder()); var at = 0; var movedNs = System.nanoTime(); val began = movedNs; val block = ShortArray(FRAME); var took = true
                while (live && !over()) {
                    if (synchronized(lock) { track } == null) { sleep(10); continue }
                    // Silence after the end pushes the last samples out and keeps the position moving
                    if (table == null) for (i in 0 until FRAME) block[i] = if (at + i < pcm.size) pcm[at + i] else 0
                    else {
                        // An output that swallows everything at once would keep an endless sound busy for nothing
                        if (at * 1e9 / RATE - (System.nanoTime() - began) > 1e9) { sleep(5); continue }
                        if (took) table.read(block)
                    }
                    piece.clear(); piece.asShortBuffer().put(block)
                    val n = t!!.write(piece, 2 * FRAME, AudioTrack.WRITE_BLOCKING); val now = System.nanoTime(); took = n > 0
                    if (n > 0) { at += n / 2; movedNs = now }
                    else if (n < 0 || now - movedNs > 2_000_000_000) { Log.w("flapjaw", "audio out error $n"); synchronized(lock) { mute() } }
                    else sleep(5)
                }
            } catch (e: IllegalStateException) {
                Log.w("flapjaw", "audio out", e)
                synchronized(lock) { mute() }
                while (live && !over()) sleep(10)
            } finally {
                synchronized(lock) { track = null; if (live) stoppedMs = totalMs }
                t?.release()
            }
            main.post { if (live) { live = false; Focus.drop(this@PcmPlayer); onEnd() } }
        }

        private fun open(): AudioTrack? {
            var t: AudioTrack? = null
            try {
                val least = AudioTrack.getMinBufferSize(RATE, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)
                t = AudioTrack.Builder()
                    .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MOVIE).build())
                    .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(RATE).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                    .setTransferMode(AudioTrack.MODE_STREAM).setBufferSizeInBytes(max(2 * least, (if (table == null) RATE / 5 else RATE / 8) * 2)).build()
                if (t.state == AudioTrack.STATE_INITIALIZED) return t
            } catch (e: Exception) { Log.w("flapjaw", "no audio out", e) }
            t?.release()
            return null
        }

        private fun over() = table == null && synchronized(lock) {
            // Without a timestamp the position is ahead of the speaker, so leave the last word time to come out
            heardMs(System.nanoTime()) >= pcm.size * 1000.0 / RATE + if (track != null && stamp == null) 150 else 0
        }

        private fun mute() { val now = System.nanoTime(); muteFromMs = heardMs(now); muteFromNs = now; track = null }

        /** What the device says is audible, in ms. Jittery. */
        private fun heardMs(now: Long): Double {
            if (muteFromNs != 0L) return muteFromMs + (now - muteFromNs) / 1e6
            val t = track ?: return 0.0
            val taken = t.playbackHeadPosition.toLong() and 0xffffffffL
            if (now - askedNs > if (stamp == null) 20_000_000 else 200_000_000) {
                askedNs = now
                val s = AudioTimestamp()
                if (t.getTimestamp(s) && s.framePosition > 0 && abs(now - s.nanoTime) < 5_000_000_000) stamp = s
            }
            return audibleMs(taken, stamp?.framePosition, stamp?.nanoTime ?: 0, now)
        }
    }
}

/** From the last frame known to have left the speaker, or, without that, from the frames the device has taken. */
internal fun audibleMs(taken: Long, stampFrame: Long?, stampNs: Long, nowNs: Long): Double =
    (if (stampFrame == null) taken.toDouble() else min(stampFrame + (nowNs - stampNs) * (RATE / 1e9), taken.toDouble()).coerceAtLeast(0.0)) * 1000 / RATE

/** Runs on the system clock and leans towards the device's position, so small jitter never shows. Only moves forward. */
internal class SmoothClock {
    private var atNs = 0L; private var pos = 0.0
    fun read(nowNs: Long, measuredMs: Double): Double {
        if (measuredMs <= 0 && pos == 0.0) return 0.0
        if (pos == 0.0) { atNs = nowNs; pos = measuredMs; return pos }
        val dt = (nowNs - atNs) / 1e6; atNs = nowNs
        val free = pos + dt; val off = measuredMs - free
        pos = max(pos, if (abs(off) > 120) measuredMs else free + off * (1 - exp(-dt / 250)))
        return pos
    }
}
