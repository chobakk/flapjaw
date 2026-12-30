package com.flapjaw.game.audio

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.util.Log
import com.flapjaw.game.Prefs
import kotlin.math.*

/** Records exactly lengthMs from the microphone. Position is the clock the picture follows while recording. */
class Recorder(private val ctx: Context) {
    private val main = Handler(Looper.getMainLooper())
    @Volatile private var take: Take? = null
    private var worker: Thread? = null

    /** 0 until sound really comes in; stays at lengthMs once done. */
    val positionMs: Int get() = take?.position() ?: 0
    /** 0..1 for a meter */
    val level: Float get() = take?.level ?: 0f
    /** The level [ms] into the take as it will be handed over, so without the microphone's delay; 0 where nothing has come in yet. */
    fun levelAt(ms: Int): Float = take?.let { it.levels.getOrNull((ms + it.delayMs) / 20) } ?: 0f

    /** The take as the microphone heard it, while it is still being cleaned; null before that. Whoever can't wait takes this one. */
    val plain: ShortArray? get() = take?.plain

    /**
     * Callbacks on the main thread. onDone gets a take of exactly lengthMs, already shifted by Prefs.micDelayMs; onFail also comes when a call cuts in,
     * with the plain take if all of it was recorded by then. Nothing may start to play then.
     * [clean]: without the noise and echo of the room, a moment later; as it was if this phone can't do that in time.
     */
    fun start(lengthMs: Int, onDone: (ShortArray) -> Unit, onFail: (ShortArray?) -> Unit, clean: Boolean = false) {
        cancel()
        val t = Take(worker, lengthMs, Prefs(ctx).micDelayMs.coerceIn(-1000, 1000), clean, onDone, onFail); take = t; worker = t; Sfx.hush(true)
        // Android hands an app silence instead of an error while a call has the microphone, so this is the only sign
        Focus.take(ctx, this, true) { if (t.live) { cancel(); onFail(t.plain) } }
        t.start()
    }

    /** Abandon. No callback. */
    fun cancel() { if (take?.live == true) Sfx.hush(false); take?.live = false; take?.cleaning?.interrupt(); take = null; Focus.drop(this) }

    private inner class Take(private var before: Thread?, val lengthMs: Int, val delayMs: Int, val clean: Boolean, val onDone: (ShortArray) -> Unit, val onFail: (ShortArray?) -> Unit) : Thread("recorder") {
        @Volatile var live = true
        @Volatile var level = 0f
        @Volatile var plain: ShortArray? = null
        @Volatile var cleaning: Cleaning? = null
        val levels = FloatArray((lengthMs + max(0, delayMs)) / 20 + 1)
        private val clock = CaptureClock()
        fun position() = min(lengthMs, clock.positionMs(System.nanoTime()))

        override fun run() {
            Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO)
            before?.join(1000); before = null // it may still hold the microphone
            val pcm = try { capture()?.let { trimTake(it, msToSamples(delayMs), msToSamples(lengthMs)) } } catch (e: OutOfMemoryError) { Log.w("flapjaw", "recording", e); null }
            level = 0f; plain = pcm; if (!live || pcm == null) cleaning?.interrupt()
            val done = if (pcm == null) null else cleaning?.result(PATIENCE_MS) ?: pcm
            main.post { if (live) { live = false; Sfx.hush(false); Focus.drop(this@Recorder); if (done == null) onFail(null) else onDone(done) } }
        }

        /** The take plus the microphone's delay, or null when cancelled or the microphone gave up. */
        private fun capture(): ShortArray? {
            val rec = open() ?: return null
            try {
                val raw = ShortArray(msToSamples(lengthMs) + max(0, msToSamples(delayMs)))
                if (clean) cleaning = Cleaning(raw, msToSamples(delayMs), msToSamples(lengthMs)) { ctx.assets.open("clean/model.bin") }.also { it.start() }
                var at = 0; var heard = System.nanoTime()
                while (live && at < raw.size) {
                    val n = rec.read(raw, at, min(FRAME, raw.size - at))
                    val now = System.nanoTime()
                    if (n < 0) { Log.w("flapjaw", "microphone error $n"); return null }
                    if (n == 0) { if (now - heard > 2_000_000_000) return null; sleep(5); continue }
                    heard = now
                    val l = meter(raw, at, n); levels[at / FRAME] = l; level = l
                    at += n
                    clock.got(now, at); cleaning?.heard(at)
                }
                return if (live) raw else null
            } finally {
                try { rec.stop() } catch (e: IllegalStateException) {}
                rec.release()
            }
        }

        /** A started recorder. These two sources come without echo cancelling, so Android stays out of its phone call mode. */
        private fun open(): AudioRecord? {
            if (ctx.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) return null
            val least = AudioRecord.getMinBufferSize(RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
            for (source in intArrayOf(MediaRecorder.AudioSource.VOICE_RECOGNITION, MediaRecorder.AudioSource.MIC)) for (bytes in intArrayOf(max(RATE, 2 * least), least)) {
                var r: AudioRecord? = null
                try {
                    r = AudioRecord(source, RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, bytes)
                    if (r.state == AudioRecord.STATE_INITIALIZED) { r.startRecording(); if (r.recordingState == AudioRecord.RECORDSTATE_RECORDING) return r }
                } catch (e: Exception) { Log.w("flapjaw", "microphone source $source, buffer $bytes", e) }
                r?.release()
            }
            return null
        }
    }
}

/** Nobody waits longer than this for a clean take after the last word. */
private const val PATIENCE_MS = 12_000L

/** Loudness on a decibel scale, -60 dB is 0 and -10 dB is 1. */
internal fun meter(pcm: ShortArray, from: Int, n: Int): Float {
    var s = 0.0
    for (i in from until from + n) s += pcm[i].toDouble() * pcm[i]
    return ((10 * log10(s / n / (32768.0 * 32768.0) + 1e-12) + 60) / 50).toFloat().coerceIn(0f, 1f)
}

/** raw starts [delay] samples of microphone delay too early; negative means too late. */
internal fun trimTake(raw: ShortArray, delay: Int, length: Int): ShortArray {
    val out = ShortArray(length)
    val from = max(0, delay); val to = max(0, -delay)
    val n = min(raw.size - from, length - to)
    if (n > 0) raw.copyInto(out, to, from, from + n)
    return out
}

/** Silences the take outside [open] (milliseconds, in order), with short fades inside the edges. */
internal fun keepOnly(pcm: ShortArray, open: List<IntRange>) {
    val fade = msToSamples(60); var at = 0
    for (r in open) {
        val a = msToSamples(r.first).coerceAtMost(pcm.size); val b = msToSamples(r.last + 1).coerceAtMost(pcm.size)
        if (a > at) pcm.fill(0, at, a)
        for (i in a until b) { val k = min(i - a, b - 1 - i); if (k < fade) pcm[i] = (pcm[i] * k / fade).toShort() }
        at = max(at, b)
    }
    if (at < pcm.size) pcm.fill(0, at, pcm.size)
}

/** Smooth time from reads that arrive in lumps. The earliest start any read implies is the true one; the others were just late. */
internal class CaptureClock {
    private var startNs = Long.MAX_VALUE; private var gotMs = 0.0; private var last = 0
    @Synchronized fun got(nowNs: Long, samples: Int) { startNs = min(startNs, nowNs - samples * 1_000_000_000L / RATE); gotMs = samples * 1000.0 / RATE }
    @Synchronized fun positionMs(nowNs: Long): Int {
        if (gotMs == 0.0) return 0
        // never runs far ahead of the sound, should the microphone stall
        last = max(last, min((nowNs - startNs) / 1e6, gotMs + 250).toInt())
        return last
    }
}
