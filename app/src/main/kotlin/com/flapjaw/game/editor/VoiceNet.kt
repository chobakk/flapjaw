package com.flapjaw.game.editor

import java.io.DataInputStream
import java.io.InputStream
import kotlin.math.*

/** The sound rate both networks were trained on. */
const val NET_RATE = 16_000

/**
 * Two small neural networks in plain Kotlin, which work on every phone; the big ones are in [Nets]:
 * [who] hears up to three people take turns in ten seconds of sound (pyannote segmentation-3.0), [print] turns a stretch of
 * one voice into numbers that are alike for the same person (3D-Speaker CAM++). The numbers in assets/voices/model.bin are
 * written by tools/voices-model.py in the order they are read here. Safe to use from several threads; takes 34 MB.
 */
class VoiceNet(input: InputStream) {
    companion object {
        /** Samples [who] listens to, frames it answers with, and samples from one frame to the next. */
        const val WINDOW = 160_000
        const val FRAMES = 589
        const val STEP = 270
        /** Middle of the first frame. */
        const val FIRST = 495
        const val SIZE = 192
        const val MELS = 80
        /** Which of the three local people each of the seven answers means. */
        private val WHO = byteArrayOf(0, 1, 2, 4, 3, 5, 6)
        private const val H = 128
    }

    // ---- reading the numbers ----
    private val raw = DataInputStream(input.buffered(1 shl 16)).also { require(it.readInt() == 0x464A5631) { "not a voice model" } }
    private fun read(n: Int): FloatArray { val b = ByteArray(2 * n); raw.readFully(b); return FloatArray(n) { half(b[2 * it].toInt() and 255 or (b[2 * it + 1].toInt() shl 8)) } }
    private fun half(h: Int): Float {
        val e = h shr 10 and 31; val m = h and 1023; val s = h and 0x8000 shl 16
        return if (e == 0) (if (s != 0) -m else m) * 5.9604645e-8f else Float.fromBits(s or (e + 112 shl 23) or (m shl 13))
    }

    private class Conv(val w: FloatArray, val b: FloatArray?, val out: Int, val inp: Int)
    private inner class Norm(n: Int) { val w = read(n); val b = read(n) }
    private fun conv(out: Int, inp: Int, taps: Int, bias: Boolean = true) = Conv(read(out * inp * taps), if (bias) read(out) else null, out, inp)

    private val norm0 = Norm(1)
    private val sinc = lines(read(251 * 80), 80); private val norm1 = Norm(80)
    private val conv2 = conv(60, 80, 5); private val norm2 = Norm(60)
    private val conv3 = conv(60, 60, 5); private val norm3 = Norm(60)
    /** Input, state and bias weights; one row of 4 * H per input. */
    private inner class Lstm(inp: Int) { val x = lines(read(inp * 4 * H), 4 * H); val h = lines(read(H * 4 * H), 4 * H); val b = read(4 * H) }
    private val lstm = Array(4) { l -> Array(2) { Lstm(if (l == 0) 60 else 2 * H) } }
    /** One row of outputs per input. */
    private inner class Dense(inp: Int, out: Int) { val w = lines(read(inp * out), out); val b = read(out) }
    private val dense = listOf(Dense(2 * H, H), Dense(H, H), Dense(H, 7))

    private inner class Res(val stride: Int) { val a = conv(32, 32, 9); val b = conv(32, 32, 9); val short = if (stride > 1) conv(32, 32, 1) else null }
    private val head1 = conv(32, 1, 9); private val res = listOf(Res(2), Res(1), Res(2), Res(1)); private val head2 = conv(32, 32, 9)
    private val tdnn = conv(H, 320, 5)
    private inner class Layer(ch: Int) { val norm = Norm(ch); val squeeze = conv(H, ch, 1); val local = conv(32, H, 3, false); val a = Mat(H, 64); val b = Mat(64, 32) }
    /** Plain matrix, one row per output, with bias. */
    private inner class Mat(val inp: Int, val out: Int) { val w = read(inp * out); val b = read(out) }
    private inner class Block(from: Int, n: Int, val gap: Int) { val layers = List(n) { Layer(from + 32 * it) }; val end = from + 32 * n; val norm = Norm(end); val half = conv(end / 2, end, 1, false) }
    private val blocks = listOf(Block(128, 12, 1), Block(256, 24, 2), Block(512, 16, 2))
    private val norm9 = Norm(512); private val last = Mat(1024, SIZE)

    init { raw.use { require(it.read() < 0) { "voice model has another shape" } } }

    // ---- arithmetic ----
    /** Channels as rows of [len] numbers. */
    private class Rows(val r: Array<FloatArray>, val len: Int) { constructor(ch: Int, len: Int) : this(Array(ch) { FloatArray(len) }, len); val ch get() = r.size }
    private fun lines(w: FloatArray, len: Int) = Array(w.size / len) { w.copyOfRange(it * len, it * len + len) }

    /**
     * Nearly all the time goes here: y += eight rows, weighted. Every row is an array of its own and read at the same place
     * as y, because in this form both ART and desktop Java can use vector instructions.
     */
    private fun add8(y: FloatArray, x: Array<FloatArray>, w: FloatArray, k: Int, n: Int) {
        val a = x[k]; val b = x[k + 1]; val c = x[k + 2]; val d = x[k + 3]; val e = x[k + 4]; val f = x[k + 5]; val g = x[k + 6]; val h = x[k + 7]
        val s = w[k]; val t = w[k + 1]; val u = w[k + 2]; val v = w[k + 3]; val o = w[k + 4]; val p = w[k + 5]; val q = w[k + 6]; val r = w[k + 7]
        for (i in 0 until n) y[i] += s * a[i] + t * b[i] + u * c[i] + v * d[i] + o * e[i] + p * f[i] + q * g[i] + r * h[i]
    }
    private fun add1(y: FloatArray, x: FloatArray, w: Float, n: Int) { for (i in 0 until n) y[i] += w * x[i] }
    /** y += the first [k] rows of x, weighted. */
    private fun sum(y: FloatArray, x: Array<FloatArray>, w: FloatArray, k: Int) {
        var i = 0; while (i + 8 <= k) { add8(y, x, w, i, y.size); i += 8 }; while (i < k) { add1(y, x[i], w[i], y.size); i++ }
    }
    /** [len] numbers from [by] on, zeros beyond both ends. For reading only: it can be [x] itself. */
    private fun shifted(x: FloatArray, by: Int, len: Int) = if (by == 0 && len == x.size) x else FloatArray(len).also { val a = max(0, by); System.arraycopy(x, a, it, a - by, max(0, min(x.size - a, len - (a - by)))) }

    /** Over time. The filter's middle is on the moment, or with [inside] it never looks past the ends and the result is shorter. */
    private fun conv1(x: Rows, c: Conv, taps: Int = 1, gap: Int = 1, inside: Boolean = false): Rows {
        val len = if (inside) x.len - (taps - 1) * gap else x.len; val from = if (inside) 0 else -(taps / 2) * gap; val y = Rows(c.out, len)
        val rows = Array(c.inp * taps) { shifted(x.r[it / taps], from + it % taps * gap, len) }; val w = FloatArray(rows.size)
        for (o in 0 until c.out) { if (c.b != null) y.r[o].fill(c.b[o]); System.arraycopy(c.w, o * w.size, w, 0, w.size); sum(y.r[o], rows, w, w.size) }
        return y
    }

    /** Over pitch and time, 3x3 or 1x1; row channel * height + pitch. [stride] is for pitch only. */
    private fun conv2(x: Rows, c: Conv, stride: Int): Rows {
        val hi = x.ch / c.inp; val ho = (hi + stride - 1) / stride; val y = Rows(c.out * ho, x.len); val side = if (c.w.size == c.out * c.inp) 1 else 3
        val moved = Array(side) { t -> if (t == side / 2) x.r else Array(x.ch) { shifted(x.r[it], t - side / 2, x.len) } }
        val near = Array(c.inp * side * side) { x.r[0] }; val w = FloatArray(near.size)
        for (f in 0 until ho) for (o in 0 until c.out) {
            var k = 0
            for (i in 0 until c.inp) for (p in 0 until side) {
                val g = f * stride + p - side / 2; if (g < 0 || g >= hi) continue
                for (t in 0 until side) { near[k] = moved[t][i * hi + g]; w[k++] = c.w[((o * c.inp + i) * side + p) * side + t] }
            }
            val z = y.r[o * ho + f]; z.fill(c.b!![o]); sum(z, near, w, k)
        }
        return y
    }
    private fun relu(x: Rows, leak: Float = 0f) = x.apply { for (d in r) for (i in d.indices) if (d[i] < 0) d[i] *= leak }

    /** Each channel to mean 0 and spread 1, then scaled. */
    private fun normal(x: Rows, n: Norm) = x.apply {
        for ((c, d) in r.withIndex()) {
            var m = 0.0; for (v in d) m += v; m /= len; var v = 0.0; for (q in d) v += (q - m) * (q - m)
            val s = (n.w[c] / sqrt(v / len + 1e-5)).toFloat(); val b = n.b[c] - (m * s).toFloat(); for (i in d.indices) d[i] = d[i] * s + b
        }
    }
    /** The loudest of every three. */
    private fun pool(x: Rows) = Rows(Array(x.ch) { c -> val d = x.r[c]; FloatArray(x.len / 3) { max(d[3 * it], max(d[3 * it + 1], d[3 * it + 2])) } }, x.len / 3)
    private fun turned(x: Rows) = Rows(Array(x.len) { t -> FloatArray(x.ch) { x.r[it][t] } }, x.ch)

    /** 1 / (1 + e^-x) from a table: exact to 1e-6, and much faster than exp. */
    private val curve = FloatArray(16 * 256 * 2 + 2) { (1 / (1 + exp(16 - it / 256.0))).toFloat() }
    private fun sigmoid(x: Float): Float { val p = (x + 16f) * 256f; if (p <= 0f) return 0f; if (p >= 8192f) return 1f; val i = p.toInt(); val a = curve[i]; return a + (curve[i + 1] - a) * (p - i) }

    // ---- who talks ----
    /**
     * For each of [FRAMES] moments the people talking, as bits 1, 2 and 4 (never all three). The bits mean the same person
     * only within one call. Listens to [WINDOW] samples (-1..1) from [at]; beyond the end there is silence.
     */
    fun who(x: FloatArray, at: Int): ByteArray { val f = hear(x, at); return ByteArray(f.ch) { t -> val v = f.r[t]; var b = 0; for (k in 1 until 7) if (v[k] > v[b]) b = k; WHO[b] } }
    /** The same moments as chances: that anybody talks, and that two do at once. */
    fun chances(x: FloatArray, at: Int): Pair<FloatArray, FloatArray> {
        val f = hear(x, at); val any = FloatArray(f.ch); val two = FloatArray(f.ch)
        for (t in 0 until f.ch) { val v = f.r[t]; val top = v.maxOrNull()!!; val e = DoubleArray(7) { exp((v[it] - top).toDouble()) }; val s = e.sum(); any[t] = (1 - e[0] / s).toFloat(); two[t] = ((e[4] + e[5] + e[6]) / s).toFloat() }
        return any to two
    }
    private fun hear(x: FloatArray, at: Int): Rows {
        val w = normal(Rows(arrayOf(FloatArray(WINDOW) { x.getOrElse(at + it) { 0f } }), WINDOW), norm0).r[0] // a copy: the threads share x
        // First layer: 80 band filters, a value every 10 samples. Filters lie across, so work moment by moment
        val part = FloatArray(251)
        val a = turned(Rows(Array((WINDOW - 251) / 10 + 1) { t -> FloatArray(80).also { v -> System.arraycopy(w, t * 10, part, 0, 251); sum(v, sinc, part, 251); for (c in v.indices) v[c] = abs(v[c]) } }, 80))
        var y = relu(normal(pool(a), norm1), 0.01f)
        for ((c, m) in listOf(conv2 to norm2, conv3 to norm3)) y = relu(normal(pool(conv1(y, c, 5, inside = true)), m), 0.01f)
        // From here one row per moment
        var f = turned(y)
        for (l in lstm) { val o = Rows(f.ch, 2 * H); run(l[0], f, o, 0, false); run(l[1], f, o, H, true); f = o }
        for ((i, q) in dense.withIndex()) { f = Rows(Array(f.ch) { t -> q.b.clone().also { sum(it, q.w, f.r[t], f.len) } }, q.b.size); if (i < 2) relu(f, 0.01f) }
        return f
    }

    private fun run(l: Lstm, x: Rows, y: Rows, to: Int, back: Boolean) {
        val g = FloatArray(4 * H); val h = FloatArray(H); val c = FloatArray(H)
        for (k in 0 until x.ch) {
            val t = if (back) x.ch - 1 - k else k
            System.arraycopy(l.b, 0, g, 0, 4 * H); sum(g, l.x, x.r[t], x.len); sum(g, l.h, h, H)
            for (i in 0 until H) { // input, forget, new value, output; tanh(x) = 2 sigmoid(2x) - 1
                c[i] = sigmoid(g[H + i]) * c[i] + sigmoid(g[i]) * (2 * sigmoid(2 * g[2 * H + i]) - 1)
                h[i] = sigmoid(g[3 * H + i]) * (2 * sigmoid(2 * c[i]) - 1)
            }
            System.arraycopy(h, 0, y.r[t], to, H)
        }
    }

    // ---- whose voice ----
    /**
     * Loudness in [MELS] pitch bands, 100 times a second, the way Kaldi does it. One row per moment. With [centred] row i has
     * its middle at i * 10 ms, with the sound mirrored at both ends, and is as loud as the networks learnt it.
     */
    fun mel(sound: FloatArray, centred: Boolean = false, hamming: Boolean = false): Array<FloatArray> {
        val x = if (!centred) sound else FloatArray(sound.size + 400) { var i = abs(it - 200); if (i >= sound.size) i = 2 * sound.size - 2 - i; sound[i.coerceIn(0, sound.size - 1)] * 32768 }
        val fft = Fft(512); val win = FloatArray(400) { val c = cos(2 * PI * it / 399); (if (hamming) 0.54 - 0.46 * c else (0.5 - 0.5 * c).pow(0.85)).toFloat() }
        fun m(hz: Double) = 1127 * ln(1 + hz / 700)
        val lo = m(20.0); val d = (m(8000.0) - lo) / (MELS + 1); val at = DoubleArray(256) { (m(it * 31.25) - lo) / d }
        val re = FloatArray(512); val im = FloatArray(512)
        return Array(max(0, (x.size - 240) / 160)) { f ->
            val s = f * 160; var avg = 0f; for (i in 0 until 400) avg += x[s + i]; avg /= 400
            re.fill(0f); im.fill(0f); var was = x[s] - avg
            for (i in 0 until 400) { val v = x[s + i] - avg; re[i] = (v - 0.97f * was) * win[i]; was = v }
            fft.run(re, im)
            val e = FloatArray(MELS)
            for (k in 1 until 256) { val p = re[k] * re[k] + im[k] * im[k]; val q = at[k]; val b = floor(q).toInt(); val u = (q - b).toFloat() // rising in band b, falling in b - 1
                if (b in 0 until MELS) e[b] += p * u; if (b in 1..MELS) e[b - 1] += p * (1 - u) }
            for (b in 0 until MELS) e[b] = ln(max(e[b], 1.1920929e-7f)); e
        }
    }

    /** The voice in moments [from] until [to] of [mel] as [SIZE] numbers of length 1: the more alike two are, the nearer their product is to 1. */
    fun print(mel: Array<FloatArray>, from: Int, to: Int): FloatArray {
        val n = to - from
        var x = Rows(Array(MELS) { b -> var a = 0f; for (t in from until to) a += mel[t][b]; a /= n; FloatArray(n) { mel[from + it][b] - a } }, n)
        x = relu(conv2(x, head1, 1))
        for (r in res) {
            val y = conv2(relu(conv2(x, r.a, r.stride)), r.b, 1); val s = if (r.short == null) x else conv2(x, r.short, r.stride)
            for (c in y.r.indices) add1(y.r[c], s.r[c], 1f, n); x = relu(y)
        }
        x = conv1(relu(conv2(x, head2, 2)), tdnn, 5) // 32 channels of 10 bands have become 320 channels
        val len = (n + 1) / 2; var y = relu(Rows(Array(H) { c -> val d = x.r[c]; FloatArray(len) { d[2 * it] } }, len))
        for (b in blocks) {
            for (l in b.layers) { val s = relu(conv1(lift(y, l.norm), l.squeeze)); y = Rows(y.r + focus(l, s, conv1(s, l.local, 3, b.gap)).r, len) }
            y = conv1(lift(y, b.norm), b.half)
        }
        y = lift(y, norm9); val stat = FloatArray(1024)
        for ((c, d) in y.r.withIndex()) {
            var m = 0.0; for (v in d) m += v; m /= len; var v = 0.0; for (q in d) v += (q - m) * (q - m)
            stat[c] = m.toFloat(); stat[512 + c] = if (len > 1) sqrt(v / (len - 1)).toFloat() else 0.01f
        }
        val r = times(last, stat); var s = 0f; for (v in r) s += v * v; s = 1 / sqrt(s + 1e-12f); for (i in r.indices) r[i] *= s
        return r
    }
    /** The positive part of x scaled per channel. */
    private fun lift(x: Rows, n: Norm) = Rows(Array(x.ch) { c -> val d = x.r[c]; val w = n.w[c]; val b = n.b[c]; FloatArray(x.len) { val v = d[it] * w + b; if (v > 0) v else 0f } }, x.len)
    /** Weighs the 32 new channels [y] by what the whole stretch and the second around sound like. */
    private fun focus(l: Layer, s: Rows, y: Rows) = y.apply {
        val mean = FloatArray(H) { s.r[it].sum() / len }
        for (from in 0 until len step 100) {
            val to = min(len, from + 100)
            val g = times(l.a, FloatArray(H) { c -> var v = 0f; for (i in from until to) v += s.r[c][i]; mean[c] + v / (to - from) }); for (i in g.indices) if (g[i] < 0) g[i] = 0f
            val w = times(l.b, g); for (c in 0 until 32) { val k = sigmoid(w[c]); for (i in from until to) y.r[c][i] *= k }
        }
    }
    private fun times(m: Mat, x: FloatArray) = FloatArray(m.out) { o -> var s = m.b[o]; for (i in 0 until m.inp) s += m.w[o * m.inp + i] * x[i]; s }
}
