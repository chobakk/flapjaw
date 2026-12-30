package com.flapjaw.game.editor

import android.media.Image
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaExtractor
import android.media.MediaFormat
import android.os.SystemClock
import android.util.Log
import java.io.File
import java.io.IOException
import kotlin.math.*

/** The pictures of a film in the game's folder for [Faces], at most 640 wide or high, from [offsetMs] on, [count] of them whatever happens. */
class Frames(private val f: File, private val info: VideoInfo, private val offsetMs: Int, private val count: Int) : Footage {
    private val turned = info.rotation % 180 != 0
    private val k = min(1f, 640f / max(info.width, info.height)); private val w = (info.width * k).toInt() / 2 * 2; private val h = (info.height * k).toInt() / 2 * 2

    override fun play(each: (Int, Pic) -> Unit) {
        val now = if (turned) Pic(h, w) else Pic(w, h); var next = 0; var some = false; var tries = 0
        while (next < count) try {
            some = false; run { atMs, image -> // the picture for a moment is the last one that begins before it or nearly then
                val i = ((atMs - offsetMs) * FPS / 1000f).roundToInt(); if (some) while (next < min(i, count)) each(next++, now)
                if (next < count) { copy(image, now); some = true }; next < count
            }
            if (!some) throw IOException("no picture"); while (next < count) each(next++, now)
        } catch (e: Cancelled) { throw e } catch (e: Exception) { // Android can take the decoder away while the game is in the background
            if (++tries > 3) throw e; Log.w("flapjaw", "once more from $next", e); Thread.sleep(1000L * tries)
        }
    }

    /** Decodes from the start until [each] has had enough. */
    private fun run(each: (Int, Image) -> Boolean) {
        val ex = MediaExtractor(); var dec: MediaCodec? = null
        try {
            ex.setDataSource(f.path); val t = (0 until ex.trackCount).first { ex.getTrackFormat(it).getString(MediaFormat.KEY_MIME)!!.startsWith("video/") }; ex.selectTrack(t)
            val fmt = ex.getTrackFormat(t).apply { setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible) }
            dec = MediaCodec.createDecoderByType(info.mime); dec.configure(fmt, null, null, 0); dec.start()
            val b = MediaCodec.BufferInfo(); var fed = false; var alive = SystemClock.elapsedRealtime()
            while (true) {
                if (!fed) { val i = dec.dequeueInputBuffer(0); if (i >= 0) { val n = ex.readSampleData(dec.getInputBuffer(i)!!, 0); if (n < 0) { dec.queueInputBuffer(i, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM); fed = true } else { dec.queueInputBuffer(i, 0, n, ex.sampleTime, 0); ex.advance() } } }
                val o = dec.dequeueOutputBuffer(b, 5_000); if (o < 0) { if (SystemClock.elapsedRealtime() - alive > 8000) throw IOException("the decoder is stuck"); continue }
                val more = if (b.size == 0) true else dec.getOutputImage(o)?.let { each((b.presentationTimeUs / 1000).toInt(), it) } ?: throw IOException("no image")
                dec.releaseOutputBuffer(o, false); alive = SystemClock.elapsedRealtime(); if (!more || b.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) return
            }
        } finally { ex.release(); runCatching { dec?.release() } }
    }

    private val planes = Array(3) { FloatArray(w * h) }
    private fun copy(m: Image, to: Pic) {
        val c = m.cropRect; val high = if (m.format == 54) 1 else 0 // P010: two bytes a sample, the upper one last
        for ((n, p) in m.planes.withIndex()) {
            val half = if (n == 0) 1 else 2; val cols = Shares(c.width() / half, w); val rows = Shares(c.height() / half, h); val out = planes[n]; out.fill(0f); val b = p.buffer; val line = ByteArray(min(p.rowStride, b.capacity())); val step = p.pixelStride; val left = c.left / half * step + high
            for (y in 0 until h) for (j in rows.from[y] until rows.to(y)) {
                val s = rows.share(y, j); val at = (c.top / half + j) * p.rowStride; b.position(at); b.get(line, 0, min(line.size, b.limit() - at))
                for (x in 0 until w) { var v = 0f; for (i in cols.from[x] until cols.to(x)) v += (line[left + i * step].toInt() and 255) * cols.share(x, i); out[y * w + x] += v * s }
            }
        }
        val (ys, us, vs) = planes
        for (y in 0 until h) for (x in 0 until w) { // BT.601 for every film: the networks don't mind a slightly greener face
            val i = y * w + x; val l = 1.164f * (ys[i] - 16); val u = us[i] - 128; val v = vs[i] - 128
            val at = 3 * when (info.rotation) { 90 -> x * h + h - 1 - y; 180 -> (h - 1 - y) * w + w - 1 - x; 270 -> (w - 1 - x) * h + y; else -> i }
            to.v[at] = byte(l + 2.018f * u); to.v[at + 1] = byte(l - 0.391f * u - 0.813f * v); to.v[at + 2] = byte(l + 1.596f * v)
        }
    }
    private fun byte(v: Float) = v.roundToInt().coerceIn(0, 255).toByte()
}
