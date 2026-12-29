package com.flapjaw.game.editor

import android.content.Context
import android.media.Image
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.os.SystemClock
import android.util.Log
import kotlin.math.*

/** A video frame from far away: brightness in [W] x [H] cells, then both colour channels in half as many each way. */
class Tiny(val ms: Int, val v: ByteArray) {
    companion object { const val W = 32; const val H = 18; const val LUMA = W * H; const val SIZE = LUMA + LUMA / 2 }
    /** Average brightness and its spread over the picture, and how colourful it is, all 0..1. */
    val light: Float; val spread: Float; val colour: Float
    init {
        var s = 0f; var q = 0f; for (i in 0 until LUMA) { val x = (v[i].toInt() and 255) / 255f; s += x; q += x * x }
        light = s / LUMA; spread = sqrt(max(0f, q / LUMA - light * light)); var c = 0f; for (i in LUMA until SIZE) c += abs((v[i].toInt() and 255) - 128); colour = c / (LUMA / 2) / 128
    }
    val black get() = light < 0.11f && spread < 0.04f

    /** 0 for the same picture, about 0.1 for ordinary movement, mostly over 0.35 for another shot. */
    fun unlike(o: Tiny): Float {
        var d = 0; var both = 0f; for (i in 0 until LUMA) { val a = v[i].toInt() and 255; val b = o.v[i].toInt() and 255; d += abs(a - b); both += (a / 255f - light) * (b / 255f - o.light) }
        var c = 0; for (i in LUMA until SIZE) c += abs((v[i].toInt() and 255) - (o.v[i].toInt() and 255))
        // The pattern of light and dark says more than the brightness, but flat pictures hardly have one
        val pattern = 1 - (both / LUMA + 0.0008f) / (spread * o.spread + 0.0008f)
        return min(1f, 0.45f * min(1f, pattern) + 1.6f * d / LUMA / 255f + 3f * c / (LUMA / 2) / 255f)
    }
}

/** 1 when every cell changed equally, near 0 when only a few did. */
private fun Tiny.spreadOfChange(o: Tiny): Float {
    var s = 0f; var q = 0f; for (i in 0 until Tiny.LUMA) { val d = abs((v[i].toInt() and 255) - (o.v[i].toInt() and 255)).toFloat(); s += d; q += d * d }
    return if (q == 0f) 1f else s * s / q / Tiny.LUMA // a change of colour only counts as everywhere
}

/** Finds the places where a video changes to another shot. */
object Cuts {
    // ---- deciding ----
    /** Shot changes in a stretch of frames that follow each other. Each is the time of the first frame of the new shot. */
    fun among(f: List<Tiny>): List<Int> {
        if (f.size < 3) return emptyList()
        val d = FloatArray(f.size) { if (it == 0) 0f else f[it].unlike(f[it - 1]) }; val out = ArrayList<Int>()
        for (i in 1 until f.size) {
            if (d[i] < HARD) continue
            // Movement and shaking make every frame differ; a cut stands out from the frames on at least one side of it
            fun near(r: IntRange) = r.filter { it in 1 until f.size }.let { q -> if (q.size < 3) 1f else q.sumOf { min(d[it], d[i]).toDouble() }.toFloat() / q.size }
            if (d[i] < 3f * min(near(i - 6 until i), near(i + 1..i + 6)) + 0.12f || (max(1, i - 2)..min(f.size - 1, i + 2)).any { d[it] > d[i] }) continue
            // A caption or something small popping up changes one place, a cut nearly all of them
            if (f[i].spreadOfChange(f[i - 1]) < 0.25f) continue
            // A flash or a flicker: the picture from before it is back soon, or just came back
            if ((i + 1..min(f.size - 1, i + 5)).any { f[it].unlike(f[i - 1]) < 0.4f * d[i] } || (max(0, i - 6)..i - 2).any { f[it].unlike(f[i]) < 0.4f * d[i] }) continue
            out += i
        }
        // Through black: the middle of a short dark moment, both ends of a long one
        var a = -1
        for (i in 0..f.size) {
            val dark = i < f.size && f[i].black
            if (dark && a < 0) a = i
            if (!dark && a >= 0) { if (a > 0 && i < f.size) { out.removeAll { it in a - 3..i + 3 }; if (f[i].ms - f[a].ms < 600) out += (a + i) / 2 else { out += a; out += i } }; a = -1 }
        }
        // One picture melting into the next: halfway it looks like the average of both, paler than either. A moving camera isn't pale
        val step = max(1, ((f.last().ms - f[0].ms) / (f.size - 1).toFloat()).let { (100 / max(1f, it)).roundToInt() })
        for (half in intArrayOf(2, 4, 7)) { var i = half * step
            while (i + half * step < f.size) {
                val p = f[i - half * step]; val q = f[i + half * step]; val far = p.unlike(q); val m = mean(p, q)
                if (far > MELT && out.none { it in i - half * step - 2..i + half * step + 2 } && f[i].unlike(m) < 0.2f * far && f[i].spread < 1.15f * m.spread && f[i].unlike(p) in 0.25f * far..0.8f * far && f[i].unlike(q) in 0.25f * far..0.8f * far) { out += i; i += half * step }
                i += step
            }
        }
        return out.sorted().map { f[it].ms }
    }
    private fun mean(a: Tiny, b: Tiny) = Tiny(0, ByteArray(Tiny.SIZE) { (((a.v[it].toInt() and 255) + (b.v[it].toInt() and 255)) / 2).toByte() })
    private const val HARD = 0.2f
    private const val MELT = 0.45f
}

/** 0 until [n] in an order that is spread over all of it wherever one stops. */
fun spread(n: Int): List<Int> { var p = 1; while (p < n) p *= 2; return (0 until p).map { i -> var r = 0; var b = 1; while (b < p) { r = 2 * r + (if (i and b != 0) 1 else 0); b *= 2 }; r }.filter { it < n } }

/** Looks at a video without showing it. Only hands over what this phone manages to decode; [Cancelled] comes through, nothing else. */
class Eye(private val ctx: Context, private val uri: Uri, private val info: VideoInfo) {
    /** Times of the frames that can be shown on their own, in ms. Cheap to jump to. All of them, unless there are too many to list: then some from everywhere, and [every] is false. */
    private var alone = IntArray(0); private var every = true
    private var seen: List<Tiny> = emptyList()
    /** The decoder broke off, so there is more to see than was seen. */
    @Volatile var broke = false; private set

    private fun list(step: () -> Unit): IntArray {
        val r = ArrayList<Int>(); val ex = MediaExtractor(); val end = SystemClock.elapsedRealtime() + 3000
        try {
            MediaKit.pictures(ex, ctx, uri); ex.seekTo(0, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
            while (ex.sampleTime >= 0) {
                step(); if (r.size >= 2 * MOST || SystemClock.elapsedRealtime() > end) { every = false; break }
                val t = ex.sampleTime; if (r.isNotEmpty() && t / 1000 <= r.last()) break; r += (t / 1000).toInt(); ex.seekTo(t + 1, MediaExtractor.SEEK_TO_NEXT_SYNC)
            }
            if (!every) { r.clear(); for (i in spread(MOST)) { step(); if (SystemClock.elapsedRealtime() > end + 3000) break; ex.seekTo(info.durationMs * 1000L / MOST * i, MediaExtractor.SEEK_TO_CLOSEST_SYNC); if (ex.sampleTime >= 0) r += (ex.sampleTime / 1000).toInt() } }
        } catch (e: Cancelled) { throw e } catch (e: Exception) { Log.w("flapjaw", "looking for frames", e); broke = true } finally { ex.release() }
        return r.distinct().sorted().toIntArray()
    }

    /** At most [MOST] pictures spread over the video. When time runs out or [enough] says so they are fewer, but still from everywhere. */
    fun pictures(enough: () -> Boolean = { false }, step: (Float) -> Unit): List<Tiny> {
        alone = list { step(0f) }; val n = min(MOST, alone.size); val want = List(n) { alone[(it.toLong() * alone.size / n).toInt()] }; val got = ArrayList<Tiny>(); var done = 0; val end = SystemClock.elapsedRealtime() + 15_000
        // Every fourth, then those halfway, then the rest; each time with a fresh decoder, because not every one likes to go back in time
        for ((from, hop) in listOf(0 to 4, 2 to 4, 1 to 2)) {
            val now = (from until n step hop).map { want[it] }; var i = 0; val left = end - SystemClock.elapsedRealtime(); if (now.isEmpty() || left <= 0 || broke || enough()) continue
            watch({ ex -> if (i >= now.size || enough()) false else { ex.seekTo(now[i++] * 1000L, MediaExtractor.SEEK_TO_CLOSEST_SYNC); done++; true } }, left, { got += it }) { step(done / n.toFloat()) }
        }
        seen = got.sortedBy { it.ms }.distinctBy { it.ms }; return seen
    }
    /** Encoders start afresh at a cut, so a frame that comes sooner than the usual distance and looks different gives one away. */
    fun likelyCuts(): List<Int> {
        if (alone.size < 4 || !every) return emptyList()
        val gaps = (1 until alone.size).map { alone[it] - alone[it - 1] }.sorted(); val usual = gaps[gaps.size * 19 / 20]; val at = seen.associateBy { it.ms }
        return (1 until alone.size).filter { alone[it] - alone[it - 1] < 0.93f * usual && at[alone[it]]?.let { b -> at[alone[it - 1]]?.unlike(b) }.let { d -> d != null && d > 0.25f } }.map { alone[it] }
    }
    /** Every cut in the given stretches, or in the first ones when [mostMs] of time run out. */
    fun cuts(parts: List<IntRange>, mostMs: Long, step: (Float) -> Unit): List<Int> {
        val p = ArrayList<IntRange>(); for (r in parts.sortedBy { it.first }) if (p.isNotEmpty() && r.first - p.last().last < 1500) p[p.size - 1] = p.last().first..max(p.last().last, r.last) else p += r
        if (p.isEmpty()) return emptyList()
        val got = List(p.size) { ArrayList<Tiny>() }; var k = -1; val sum = p.sumOf { it.last - it.first + 1 }.toFloat(); var at = 0
        watch({ ex ->
            // A little beyond the end, because frames come in the order they are decoded
            if (k >= 0) ex.advance()
            if (k < 0 || ex.sampleTime < 0 || ex.sampleTime / 1000 > p[k].last + 400) { k++; if (k < p.size) ex.seekTo(p[k].first * 1000L, MediaExtractor.SEEK_TO_PREVIOUS_SYNC) }
            k < p.size && ex.sampleTime >= 0
        }, mostMs, { t -> val i = p.indexOfFirst { t.ms in it }; if (i >= 0 && t.ms > (got[i].lastOrNull()?.ms ?: -1)) { got[i] += t; at = p.take(i).sumOf { it.last - it.first } + t.ms - p[i].first } }) { step(at / sum) }
        return got.flatMap { Cuts.among(it) }
    }

    /** Decodes the samples [next] moves to until it says false, a time limit is over or the codec gives up. */
    private fun watch(next: (MediaExtractor) -> Boolean, mostMs: Long, each: (Tiny) -> Unit, step: () -> Unit) {
        val ex = MediaExtractor(); var dec: MediaCodec? = null
        try {
            val fmt = MediaKit.pictures(ex, ctx, uri); fmt.setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible)
            dec = MediaCodec.createDecoderByType(info.mime); dec.configure(fmt, null, null, 0); dec.start()
            val b = MediaCodec.BufferInfo(); val end = SystemClock.elapsedRealtime() + mostMs; var alive = SystemClock.elapsedRealtime(); var fed = false; var more = next(ex)
            while (true) {
                step(); val now = SystemClock.elapsedRealtime(); if (now - alive > 4000) broke = true; if (now > end || broke) return
                if (!fed) { val i = dec.dequeueInputBuffer(0); if (i >= 0) {
                    val n = if (more) ex.readSampleData(dec.getInputBuffer(i)!!, 0) else -1
                    if (n < 0) { dec.queueInputBuffer(i, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM); fed = true } else { dec.queueInputBuffer(i, 0, n, ex.sampleTime, 0); more = next(ex) }
                } }
                val o = dec.dequeueOutputBuffer(b, 5_000); if (o < 0) continue
                alive = now
                val t = if (b.size > 0) dec.getOutputImage(o)?.let { shrink(it, (b.presentationTimeUs / 1000).toInt()) } else null
                dec.releaseOutputBuffer(o, false); if (t != null) each(t)
                if (b.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) return
            }
        } catch (e: Cancelled) { throw e } catch (e: Exception) { Log.w("flapjaw", "looking at the video", e); broke = true // the sound alone will do
        } finally { ex.release(); runCatching { dec?.release() } }
    }

    private fun shrink(m: Image, ms: Int): Tiny {
        val v = ByteArray(Tiny.SIZE); val c = m.cropRect; var at = 0
        for ((k, p) in m.planes.withIndex()) {
            val half = if (k == 0) 1 else 2; val w = Tiny.W / half; val h = Tiny.H / half; val b = p.buffer; val iw = c.width() / half; val ih = c.height() / half
            val high = if (m.format == P010) 1 else 0 // two bytes a sample, the upper one last
            for (y in 0 until h) for (x in 0 until w) {
                var s = 0
                for (j in 0..2) { val row = (c.top / half + (y * 3 + j) * ih / (h * 3)) * p.rowStride; for (i in 0..2) s += b.get(row + (c.left / half + (x * 3 + i) * iw / (w * 3)) * p.pixelStride + high).toInt() and 255 }
                v[at++] = (s / 9).toByte()
            }
        }
        return Tiny(ms, v)
    }
    private companion object { const val MOST = 600; const val P010 = 54 }
}
