package com.flapjaw.game.audio

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.util.Log
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.*

object MediaSound {
    /**
     * The first sound track of a video or audio file as app PCM, from its beginning, at most maxMs long (shorter if the
     * file is). null if there is no sound track or it can't be read. Decodes piece by piece; slow, off the main thread.
     */
    fun load(ctx: Context, uri: Uri, maxMs: Int) = load(maxMs) { it.setDataSource(ctx, uri, null) }
    fun load(maxMs: Int, open: (MediaExtractor) -> Unit): ShortArray? {
        val ex = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            open(ex)
            val i = (0 until ex.trackCount).firstOrNull { ex.getTrackFormat(it).getString(MediaFormat.KEY_MIME).orEmpty().startsWith("audio/") } ?: return null
            ex.selectTrack(i)
            val f = ex.getTrackFormat(i)
            codec = MediaCodec.createDecoderByType(f.getString(MediaFormat.KEY_MIME)!!)
            codec.configure(f, null, null, 0)
            codec.start()
            val listed = if (f.containsKey(MediaFormat.KEY_DURATION)) f.getLong(MediaFormat.KEY_DURATION) / 1000 + 1000 else 0
            val sink = PcmSink(msToSamples(if (listed > 1000) min(maxMs.toLong(), listed).toInt() else maxMs))
            var first = true
            pump(codec, { max(0, ex.sampleTime) }, { b -> ex.readSampleData(b, 0).also { ex.advance() } }) { b, info, format ->
                if (first) { first = false; sink.startAt(info.presentationTimeUs) }
                sink.add(b, format)
            }
            return sink.finish()
        } catch (e: Exception) { // extractors and codecs throw nearly anything on a broken file
            Log.w("flapjaw", "can't read sound", e)
            return null
        } finally {
            codec?.release(); ex.release()
        }
    }
}

/**
 * Drives a started codec to its end. feed fills a buffer and returns the byte count, or -1 when there is no more; timeUs
 * is asked just before. take gets each output and returns false to stop early.
 */
internal fun pump(codec: MediaCodec, timeUs: () -> Long, feed: (ByteBuffer) -> Int, take: (ByteBuffer, MediaCodec.BufferInfo, MediaFormat) -> Boolean) {
    val info = MediaCodec.BufferInfo()
    var fed = false; var moved = System.nanoTime(); var format: MediaFormat? = null
    while (true) {
        val i = if (fed) -1 else codec.dequeueInputBuffer(0)
        if (i >= 0) {
            val b = codec.getInputBuffer(i)!!; b.clear()
            val t = timeUs(); val n = feed(b)
            if (n < 0) { fed = true; codec.queueInputBuffer(i, 0, 0, t, MediaCodec.BUFFER_FLAG_END_OF_STREAM) } else codec.queueInputBuffer(i, 0, n, t, 0)
            moved = System.nanoTime()
        }
        val o = codec.dequeueOutputBuffer(info, if (i >= 0) 0 else 5_000)
        if (o >= 0) {
            var more = true
            if (info.size > 0 && info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG == 0) {
                val b = codec.getOutputBuffer(o)!!
                b.limit(info.offset + info.size); b.position(info.offset)
                more = take(b, info, format ?: codec.outputFormat.also { format = it })
            }
            codec.releaseOutputBuffer(o, false)
            if (!more || info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) return
            moved = System.nanoTime()
        } else if (o == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) format = codec.outputFormat
        else if (System.nanoTime() - moved > 5_000_000_000) throw IOException("codec stalled")
    }
}

/** Collects decoder output of any channel count and rate as app PCM, up to [max] samples. */
internal class PcmSink(max: Int) {
    private val out = ShortArray(max)
    private var n = 0
    private var skip = 0
    private var resampler: Resampler? = null
    private var rate = 0

    /** Sound that starts late gets silence in front; sound from before zero is dropped. */
    fun startAt(us: Long) { val s = (us * (RATE / 1e6)).toLong().coerceIn(-RATE.toLong(), out.size.toLong()).toInt(); if (s > 0) n = s else skip = -s }

    /** false once full */
    fun add(bytes: ByteBuffer, format: MediaFormat): Boolean {
        val ch = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT); val hz = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
        if (ch !in 1..16 || hz !in 4000..384_000) throw IOException("$ch channels at $hz Hz")
        // MediaFormat.KEY_PCM_ENCODING; the name is only public from API 24
        val encoding = if (format.containsKey("pcm-encoding")) format.getInteger("pcm-encoding") else 2
        bytes.order(ByteOrder.nativeOrder())
        val mono = when (encoding) {
            2 -> { val s = bytes.asShortBuffer(); FloatArray(s.remaining() / ch) { var v = 0f; for (c in 0 until ch) v += s.get(it * ch + c); v / ch / 32768 } }
            4 -> { val s = bytes.asFloatBuffer(); FloatArray(s.remaining() / ch) { var v = 0f; for (c in 0 until ch) v += s.get(it * ch + c); v / ch } }
            else -> throw IOException("sample format $encoding")
        }
        if (hz != rate) { resampler?.let { put(it.end()) }; rate = hz; resampler = if (hz == RATE) null else Resampler(hz) }
        put(resampler?.add(mono) ?: mono)
        return n < out.size
    }
    private fun put(x: FloatArray) { for (v in x) if (skip > 0) skip-- else if (n < out.size) out[n++] = toShort(v) }
    fun finish(): ShortArray { resampler?.let { put(it.end()) }; return if (n == out.size) out else out.copyOf(n) }
}

/** Windowed-sinc rate change to [RATE], fed in pieces of any size. */
internal class Resampler(hz: Int) {
    private val div = gcd(hz, RATE)
    private val up = RATE / div; private val down = hz / div
    private val cut = min(1.0, RATE.toDouble() / hz) * 0.94
    private val half = ceil(12 / cut).toInt()
    /** One filter per position between two input samples. */
    private val taps = Array(up) { p ->
        val f = FloatArray(2 * half) { k ->
            val d = k - half + 1 - p.toDouble() / up
            val s = if (abs(d) < 1e-9) 1.0 else sin(PI * d * cut) / (PI * d * cut)
            (s * (0.5 + 0.5 * cos(PI * d / (half + 1)))).toFloat()
        }
        val sum = f.sum(); for (k in f.indices) f[k] /= sum
        f
    }
    /** Input not yet used up; hist[0] is half-1 samples before the next output. */
    private var hist = FloatArray(half - 1)
    private var phase = 0

    fun add(x: FloatArray): FloatArray {
        val h = hist + x; val out = FloatArray((h.size.toLong() * up / down).toInt() + 1)
        var i = 0; var n = 0
        while (i + 2 * half <= h.size) {
            val f = taps[phase]; var s = 0f
            for (k in f.indices) s += f[k] * h[i + k]
            out[n++] = s
            phase += down; i += phase / up; phase %= up
        }
        hist = h.copyOfRange(i, h.size)
        return out.copyOf(n)
    }
    fun end() = add(FloatArray(half))
    private fun gcd(a: Int, b: Int): Int = if (b == 0) a else gcd(b, a % b)
}
