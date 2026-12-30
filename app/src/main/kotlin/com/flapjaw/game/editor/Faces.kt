package com.flapjaw.game.editor

import java.nio.FloatBuffer
import kotlin.math.*

/** A picture of a film, three bytes a pixel: blue, green, red. */
class Pic(val w: Int, val h: Int, val v: ByteArray = ByteArray(w * h * 3)) {
    fun at(x: Int, y: Int, c: Int) = v[(y * w + x) * 3 + c].toInt() and 255
    /** Between four pixels; [edge] stands for what is outside, or below 0 the nearest pixel does. */
    fun at(x: Float, y: Float, c: Int, edge: Float): Float {
        val i = floor(x).toInt(); val j = floor(y).toInt(); val a = x - i; val b = y - j
        fun p(x: Int, y: Int) = if (x in 0 until w && y in 0 until h) at(x, y, c).toFloat() else if (edge >= 0) edge else at(x.coerceIn(0, w - 1), y.coerceIn(0, h - 1), c).toFloat()
        return (p(i, j) * (1 - a) + p(i + 1, j) * a) * (1 - b) + (p(i, j + 1) * (1 - a) + p(i + 1, j + 1) * a) * b
    }
    /** Every cell the average of what it covers. */
    fun shrunk(tw: Int, th: Int): FloatArray {
        val out = FloatArray(tw * th * 3); val cols = Shares(w, tw); val rows = Shares(h, th); val line = FloatArray(tw * 3)
        for (y in 0 until th) for (j in rows.from[y] until rows.to(y)) {
            line.fill(0f); val r = rows.share(y, j); for (x in 0 until tw) for (i in cols.from[x] until cols.to(x)) { val s = cols.share(x, i); val p = (j * w + i) * 3; for (c in 0..2) line[3 * x + c] += (v[p + c].toInt() and 255) * s }
            for (i in line.indices) out[y * tw * 3 + i] += line[i] * r
        }
        return out
    }
}

/** How [n] pixels are shared out over [m] fewer ones. */
class Shares(n: Int, m: Int) {
    private val k = n.toFloat() / m
    val from = IntArray(m) { (it * k).toInt() }; private val w = Array(m) { c -> val a = c * k; val b = min(n.toFloat(), a + k); FloatArray(max(1, ceil(b - 1e-3f).toInt() - from[c])) { i -> val p = from[c] + i; (min(b, p + 1f) - max(a, p.toFloat())) / k } }
    fun to(c: Int) = from[c] + w[c].size
    fun share(c: Int, i: Int) = w[c][i - from[c]]
}

/** Something that shows a film from its start, [FPS] pictures a second, as often as asked. The picture may be reused after [each] returns. */
fun interface Footage { fun play(each: (Int, Pic) -> Unit) }
const val FPS = 25

/** One face followed through a shot. [box] has a row for each picture from [start] on: left, top, right, bottom, both eyes, nose, both corners of the mouth, how sure. */
class Track(val start: Int, val box: Array<FloatArray>, private val seen: IntArray) {
    val end get() = start + box.size
    private val sizes = FloatArray(box.size) { min(box[it][2] - box[it][0], box[it][3] - box[it][1]) }
    val size = middle(sizes)
    /** How good each picture is to know the face by: sure, big, and facing us, which is the nose midway between the eyes. */
    private val good = FloatArray(box.size) { i -> val b = box[i]; val turn = abs((b[8] - b[4]) / (b[6] - b[4] + 1e-6f) - 0.5f); b[14] * min(sizes[i], 80f) / 80 * exp(-2 * min(turn, 2f)) }
    val clear get() = best.maxOf { good[it] }
    /** The best pictures, not too close to each other. */
    private val best = ArrayList<Int>().also { l -> for (i in seen.sortedByDescending { good[it] }) if (l.size < 6 && l.all { abs(i - it) >= 5 }) l += i }

    /** Numbers of the face, near each other for the same one; the colours of clothes and hair; how much the face is the one speaking, above 0 is yes. */
    val face = FloatArray(128); val cloth = DoubleArray(2 * BINS); var speaks = FloatArray(0)
    fun likeFace(o: Track): Double { var s = 0.0; for (i in face.indices) s += (face[i] - o.face[i]).toDouble().pow(2); return (1 - sqrt(s) / 1.2 - 0.64) * 3 + 0.5 }
    fun likeCloth(o: Track) = dot(cloth, o.cloth)

    // ---- the face itself ----
    fun look(i: Int, p: Pic, who: Net) {
        if (i !in best) return; val b = box[i]
        val x = Nets.floats(2 * 3 * CHIP * CHIP); chip(p, b, x); val r = who.run(x to longArrayOf(2, 3, CHIP.toLong(), CHIP.toLong())); val w = good[i] / best.sumOf { good[it].toDouble() }.toFloat()
        for (k in 0 until 128) face[k] += (r[k] + r[128 + k]) / 2 * w
        colours(p, b, 1.15f, 2.2f, 1.1f, 0); colours(p, b, -0.35f, 0.1f, 0.6f, BINS)
        if (i == best.maxOrNull()) for (o in 0..1) { var s = 0.0; for (k in 0 until BINS) s += cloth[o * BINS + k]; for (k in 0 until BINS) cloth[o * BINS + k] = sqrt(cloth[o * BINS + k] / max(1.0, s) / 2) }
    }
    /** The face turned and scaled so that its five points are where the network expects them, red first, and once more in the mirror. */
    private fun chip(p: Pic, b: FloatArray, out: FloatBuffer) {
        var mx = 0f; var my = 0f; var nx = 0f; var ny = 0f; for (i in 0..4) { mx += b[4 + 2 * i] / 5; my += b[5 + 2 * i] / 5; nx += PLACES[2 * i] / 5; ny += PLACES[2 * i + 1] / 5 }
        var d = 0f; var c = 0f; var s = 0f; for (i in 0..4) { val x = b[4 + 2 * i] - mx; val y = b[5 + 2 * i] - my; val u = PLACES[2 * i] - nx; val v = PLACES[2 * i + 1] - ny; d += x * x + y * y; c += x * u + y * v; s += x * v - y * u }
        c /= d; s /= d; val k = hypot(c, s); val q = if (k >= 0.7f) p else p.around(mx, my, CHIP / k, 0.45f / k); val edge = if (k >= 0.7f) -1f else 0f
        for (y in 0 until CHIP) for (x in 0 until CHIP) { val u = (x - nx) / (k * k); val v = (y - ny) / (k * k); val sx = mx + c * u + s * v; val sy = my - s * u + c * v
            for (ch in 0..2) { val w = q.at(sx, sy, 2 - ch, edge); out.put((ch * CHIP + y) * CHIP + x, w); out.put(((3 + ch) * CHIP + y) * CHIP + CHIP - 1 - x, w) } }
    }
    /** The same picture, soft within [r] of a place, so that shrinking doesn't leave jagged edges. */
    private fun Pic.around(x: Float, y: Float, r: Float, sigma: Float): Pic {
        val n = Math.rint(sigma * 6.0 + 1).toInt() or 1; val g = FloatArray(n) { val d = it - n / 2; exp(-d * d / (2 * sigma * sigma)) }; val sum = g.sum(); for (i in g.indices) g[i] /= sum
        val x0 = max(0, (x - r).toInt()); val x1 = min(w, (x + r).toInt() + 2); val y0 = max(0, (y - r).toInt()); val y1 = min(h, (y + r).toInt() + 2); val o = Pic(w, h)
        if (x1 <= x0 || y1 <= y0) return o
        fun mirror(i: Int, n: Int): Int { var q = i; while (q < 0 || q >= n) q = if (q < 0) -q else 2 * n - 2 - q; return q }
        val half = n / 2; val rows = Array(y1 - y0 + 2 * half) { j -> val yy = mirror(y0 - half + j, h); FloatArray((x1 - x0) * 3) { i -> var s = 0f; for (t in 0 until n) s += g[t] * at(mirror(x0 + i / 3 + t - half, w), yy, i % 3); s } }
        for (yy in y0 until y1) for (i in 0 until (x1 - x0) * 3) { var s = 0f; for (t in 0 until n) s += g[t] * rows[yy - y0 + t][i]; o.v[(yy * w + x0) * 3 + i] = (s + 0.5f).toInt().toByte() }
        return o
    }
    /** Counts the colours in a part of the picture given in heights of the face from its top. */
    private fun colours(p: Pic, b: FloatArray, up: Float, down: Float, wide: Float, at: Int) {
        val f = b[3] - b[1]; val x = (b[0] + b[2]) / 2; val y0 = max(0, (b[1] + up * f).toInt()); val y1 = min(p.h, (b[1] + down * f).toInt()); val x0 = max(0, (x - wide * f).toInt()); val x1 = min(p.w, (x + wide * f).toInt())
        if (y1 <= y0 || x1 <= x0 || (y1 - y0) * (x1 - x0) * 3 <= 300) return
        for (y in y0 until y1) for (x in x0 until x1) {
            val bl = p.at(x, y, 0); val gr = p.at(x, y, 1); val re = p.at(x, y, 2); val v = max(bl, max(gr, re)); val d = v - min(bl, min(gr, re)); val s = if (v == 0) 0 else (255f * d / v).roundToInt()
            var hue = if (d == 0) 0f else if (v == re) 30f * (gr - bl) / d else if (v == gr) 60 + 30f * (bl - re) / d else 120 + 30f * (re - gr) / d; if (hue < 0) hue += 180
            cloth[at + ((if (s > 40) min(179, hue.roundToInt()) else 0) / 30 * 8 + s / 32) * 4 + v / 64]++
        }
    }

    // ---- the mouth ----
    // What the network looks at: twice the middle half of 1.4 faces around and 0.4 below, seen at 112 pixels
    private val half = smooth(FloatArray(box.size) { max(box[it][2] - box[it][0], box[it][3] - box[it][1]) / 2 }); private val x = smooth(FloatArray(box.size) { (box[it][0] + box[it][2]) / 2 }); private val y = smooth(FloatArray(box.size) { (box[it][1] + box[it][3]) / 2 })
    private var crops: ByteArray? = null; private var first = 0; private var got = 0; private val sight = Nets.floats(if (box.size > 0) box.size * SEEN else 0)

    /** Has to be shown every picture of the track in turn. The network sees [CHUNK] at a time and [MARGIN] around, which gives the same as all at once. */
    fun lips(i: Int, p: Pic, net: Net) {
        val c = crops ?: ByteArray((CHUNK + 2 * MARGIN) * CROP * CROP).also { crops = it }; val k = 1.4f * half[i] / CROP; val cy = y[i] + 0.4f * half[i]; var at = (i - first) * CROP * CROP
        for (v in 0 until CROP) for (u in 0 until CROP) { val sx = x[i] + (u - CROP / 2) * k; val sy = cy + (v - CROP / 2) * k; c[at++] = Math.rint(0.114 * p.at(sx, sy, 0, 110f) + 0.587 * p.at(sx, sy, 1, 110f) + 0.299 * p.at(sx, sy, 2, 110f)).toInt().toByte() }
        val last = i == box.size - 1; if (i + 1 < got + CHUNK + MARGIN && !last) return
        val n = i + 1 - first; val b = Nets.floats(n * CROP * CROP); val row = FloatArray(CROP); for (r in 0 until n * CROP) { for (u in 0 until CROP) row[u] = (c[r * CROP + u].toInt() and 255).toFloat(); b.put(row) }; b.rewind()
        val r = net.run(b to longArrayOf(1, n.toLong(), CROP.toLong(), CROP.toLong())); val done = if (last) box.size else got + CHUNK
        sight.position(got * SEEN); sight.put(r, (got - first) * SEEN, (done - got) * SEEN); got = done
        if (last) { crops = null; return }
        val keep = max(0, got - MARGIN); System.arraycopy(c, (keep - first) * CROP * CROP, c, 0, (i + 1 - keep) * CROP * CROP); first = keep
    }
    /** How well the mouth goes with the [sound] of the film at [NET_RATE]. */
    fun hear(sound: FloatArray, nets: Nets) {
        val n = box.size; val from = start * (NET_RATE / FPS); val m = Mfcc.of(FloatArray(n * NET_RATE / FPS) { sound.getOrElse(from + it) { 0f } }, 4 * n); val heard = Nets.floats(n * SEEN)
        for (a in 0 until n step 500) {
            val lo = max(0, a - MARGIN); val b = min(n, a + 500); val hi = min(n, b + MARGIN); val x = Nets.floats((hi - lo) * 4 * Mfcc.N); x.put(m, lo * 4 * Mfcc.N, x.capacity()); x.rewind()
            heard.put(nets["lips-a"].run(x to longArrayOf(1, (hi - lo) * 4L, Mfcc.N.toLong())), (a - lo) * SEEN, (b - a) * SEEN)
        }
        speaks = FloatArray(n); val net = nets["lips-b"]
        fun part(b: FloatBuffer, i: Int, len: Int) = (b.duplicate().position(i * SEEN).limit((i + len) * SEEN) as FloatBuffer).slice()
        // As its authors do, the average over pieces of several lengths
        for (sec in intArrayOf(1, 2, 3, 4, 6, 1000)) for (i in 0 until n step sec * FPS) { val len = min(n - i, sec * FPS); val shape = longArrayOf(1, len.toLong(), SEEN.toLong()); val r = net.run(part(heard, i, len) to shape, part(sight, i, len) to shape); for (k in 0 until len) speaks[i + k] += r[k] / 6 }
    }

    companion object {
        private const val CHIP = 150; private const val CROP = 112; private const val SEEN = 128; private const val CHUNK = 48; private const val MARGIN = 12
        const val BINS = 6 * 8 * 4
        /** Eyes, nose and corners of the mouth on the network's picture. */
        private val PLACES = floatArrayOf(.2255f, .2160f, .7547f, .2160f, .490127f, .515625f, .254149f, .780233f, .726104f, .780233f).also { for (i in it.indices) it[i] = (it[i] + 0.25f) / 1.5f * CHIP }
        private fun middle(v: FloatArray): Float { val s = v.sortedArray(); return (s[(s.size - 1) / 2] + s[s.size / 2]) / 2 }
        /** The middle one of 13 neighbours, or fewer where the whole is short. */
        private fun smooth(v: FloatArray): FloatArray { val h = min(13, (v.size - 1) / 2 * 2 + 1) / 2; return FloatArray(v.size) { i -> middle(FloatArray(2 * h + 1) { v[(i + it - h).coerceIn(0, v.size - 1)] }) } }
    }
}

/** Sound as LR-ASD learnt it: 13 numbers for its colour, 100 times a second, as python_speech_features makes them. */
internal object Mfcc {
    const val N = 13; private const val BANDS = 26
    private val edges = IntArray(BANDS + 2) { val top = 2595 * log10(1 + 8000 / 700.0); floor(513 * 700 * (10.0.pow(top * it / (BANDS + 1) / 2595) - 1) / NET_RATE).toInt() }
    /** [rows] of them; the last is repeated when the sound ends too soon. */
    fun of(x: FloatArray, rows: Int): FloatArray {
        val out = FloatArray(rows * N); val n = min(rows, 1 + max(0, ceil((x.size - 400) / 160.0).toInt())); val fft = Fft(512); val re = FloatArray(512); val im = FloatArray(512); val e = DoubleArray(BANDS)
        for (f in 0 until rows) {
            if (f >= n) { System.arraycopy(out, (n - 1) * N, out, f * N, N); continue }
            re.fill(0f); im.fill(0f); for (i in 0 until 400) { val p = f * 160 + i; if (p < x.size) re[i] = (x[p] - if (p > 0) 0.97f * x[p - 1] else 0f) * 32768 }
            fft.run(re, im); var all = 0.0; val p = DoubleArray(257) { k -> ((re[k].toDouble() * re[k] + im[k].toDouble() * im[k]) / 512).also { all += it } }
            for (b in 0 until BANDS) { val l = edges[b]; val m = edges[b + 1]; val r = edges[b + 2]; var s = 0.0; for (k in l until m) s += p[k] * (k - l) / (m - l); for (k in m until r) s += p[k] * (r - k) / (r - m); e[b] = ln(if (s == 0.0) 2.2e-16 else s) }
            for (c in 1 until N) { var s = 0.0; for (b in 0 until BANDS) s += e[b] * cos(PI * c * (2 * b + 1) / (2 * BANDS)); out[f * N + c] = (s * sqrt(2.0 / BANDS) * (1 + 11 * sin(PI * c / 22))).toFloat() }
            out[f * N] = ln(if (all == 0.0) 2.2e-16 else all).toFloat()
        }
        return out
    }
}

/** Watches: who is to be seen when, and how much each is the one speaking. */
object Faces {
    /** Smaller faces say nothing, in pixels of a picture 640 wide. */
    const val SMALL = 16

    /** Slow. [sound] is the film's at [NET_RATE]. Faces that are to be seen for a third of a second or more. */
    fun watch(film: Footage, frames: Int, sound: FloatArray, nets: Nets, step: (Float) -> Unit = {}): List<Track> {
        val found = ArrayList<List<FloatArray>>(); val change = ArrayList<Float>(); var was: FloatArray? = null; val find = nets["face"]; val buf = arrayOfNulls<FloatBuffer>(1)
        film.play { i, p ->
            if (i % 5 == 0) step(0.45f * i / frames); found += faces(p, find, buf)
            val s = p.shrunk(32, 18); for (k in s.indices) s[k] = Math.rint(s[k].toDouble()).toFloat(); val b = was; var d = 0f; if (b != null) for (k in s.indices) d += abs(s[k] - b[k]); change += d / s.size; was = s
        }
        nets.drop("face"); buf[0] = null
        val t = tracks(found, cuts(change)); val who = nets["who"]; val lips = nets["lips-v"]; if (t.isEmpty()) return t
        film.play { i, p -> if (i % 5 == 0) step(0.45f + 0.45f * i / frames); for (k in t) if (i >= k.start && i < k.end) { k.look(i - k.start, p, who); k.lips(i - k.start, p, lips) } }
        nets.drop("who"); nets.drop("lips-v")
        for ((i, k) in t.withIndex()) { step(0.9f + 0.1f * i / t.size); k.hear(sound, nets) }
        nets.drop("lips-a"); nets.drop("lips-b"); return t
    }

    /** First pictures of the shots: where the picture changes much more than it does around there. The end comes last. */
    internal fun cuts(d: List<Float>): List<Int> = listOf(0) + (1 until d.size).filter { t ->
        val near = ((max(1, t - 6) until t) + (t + 1..min(d.size - 1, t + 6))).map { d[it] }.sorted()
        d[t] > 14 && near.isNotEmpty() && d[t] > 1.5f * (near[(near.size - 1) / 2] + near[near.size / 2]) + 4 && (max(1, t - 3)..min(d.size - 1, t + 3)).all { d[it] <= d[t] }
    } + d.size

    /** The same face followed within a shot. */
    internal fun tracks(found: List<List<FloatArray>>, cuts: List<Int>): List<Track> {
        class Live { val at = ArrayList<Int>(); val box = ArrayList<FloatArray>() }
        val out = ArrayList<Track>()
        for ((a, b) in cuts.zipWithNext()) {
            val all = ArrayList<Live>(); var live = emptyList<Live>()
            for (t in a until b) {
                val taken = HashSet<Live>(); val used = HashSet<Int>(); val d = found[t]
                for ((l, j) in live.flatMap { l -> d.indices.map { l to it } }.map { (l, j) -> Triple(both(l.box.last(), d[j]), l, j) }.filter { it.first > 0.25f }.sortedByDescending { it.first }.map { it.second to it.third }) if (l !in taken && j !in used) { l.at += t; l.box += d[j]; taken += l; used += j }
                live = (live + d.indices.filter { it !in used }.map { j -> Live().also { it.at += t; it.box += d[j]; all += it } }).filter { t - it.at.last() <= 12 }
            }
            for (l in all) if (l.at.size >= 8) {
                val s = l.at[0]; var k = 0 // in between, where it was missed, on a straight line
                val box = Array(l.at.last() + 1 - s) { i -> while (k + 1 < l.at.size && l.at[k + 1] <= s + i) k++; val u = if (k + 1 < l.at.size) (s + i - l.at[k]).toFloat() / (l.at[k + 1] - l.at[k]) else 0f; if (u == 0f) l.box[k] else FloatArray(15) { l.box[k][it] * (1 - u) + l.box[k + 1][it] * u } }
                val mean = box.map { min(it[2] - it[0], it[3] - it[1]) }.sorted().let { (it[(it.size - 1) / 2] + it[it.size / 2]) / 2 }
                if (mean >= SMALL) out += Track(s, box, IntArray(l.at.size) { l.at[it] - s })
            }
        }
        return out.sortedBy { it.start }
    }
    /** The share two boxes have in common. */
    private fun both(a: FloatArray, b: FloatArray): Float {
        val w = min(a[2], b[2]) - max(a[0], b[0]); val h = min(a[3], b[3]) - max(a[1], b[1])
        return if (w <= 0 || h <= 0) 0f else w * h / ((a[2] - a[0]) * (a[3] - a[1]) + (b[2] - b[0]) * (b[3] - b[1]) - w * h)
    }

    internal fun faces(p: Pic, net: Net, keep: Array<FloatBuffer?>): List<FloatArray> {
        val w = (p.w + 31) / 32 * 32; val h = (p.h + 31) / 32 * 32; val b = keep[0]?.takeIf { it.capacity() == w * h * 3 } ?: Nets.floats(w * h * 3).also { keep[0] = it }
        val row = FloatArray(w); for (c in 0..2) for (y in 0 until p.h) { for (x in 0 until p.w) row[x] = p.at(x, y, c).toFloat(); b.position((c * h + y) * w); b.put(row) }; b.rewind()
        val o = net.all(b to longArrayOf(1, 3, h.toLong(), w.toLong())); val r = ArrayList<FloatArray>()
        for ((i, s) in intArrayOf(8, 16, 32).withIndex()) for (k in o[i].indices) {
            val sure = sqrt(o[i][k].coerceIn(0f, 1f) * o[i + 3][k].coerceIn(0f, 1f)); if (sure <= 0.6f) continue
            val gx = k % (w / s) * s; val gy = k / (w / s) * s; val x = gx + o[i + 6][4 * k] * s; val y = gy + o[i + 6][4 * k + 1] * s; val hw = exp(o[i + 6][4 * k + 2]) * s / 2; val hh = exp(o[i + 6][4 * k + 3]) * s / 2
            r += FloatArray(15) { q -> when (q) { 0 -> x - hw; 1 -> y - hh; 2 -> x + hw; 3 -> y + hh; 14 -> sure; else -> o[i + 9][10 * k + q - 4] * s + if (q % 2 == 0) gx else gy } }
        }
        val out = ArrayList<FloatArray>(); for (q in r.sortedByDescending { it[14] }) if (out.all { both(q, it) < 0.35f }) out += q; return out
    }
}
