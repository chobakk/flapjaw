package com.flapjaw.game.audio

import java.io.InputStream

/**
 * DeepFilterNet3 by Hendrik Schröter in plain Kotlin: tells a voice from the room it is in. It hears a take [BLOCK] moments at a time,
 * 10 ms each, and remembers what came before, so it can work while somebody is still recording. The numbers in assets/clean/model.bin
 * are written by tools/clean-model.py in the order they are read here. Takes 9 MB; one take at a time.
 */
internal class CleanNet(input: InputStream) {
    companion object {
        const val BLOCK = 10
        /** Loudness bands it hears and answers for, and the lowest frequencies, which it hears and mends one by one. */
        const val BANDS = 32
        const val LOW = 96
        /** Moments it combines into one for each low frequency: two before, the moment itself, two after. */
        const val TAPS = 5
        private const val H = 256
        private const val CH = 64
    }

    // ---- reading the numbers ----
    private val from = Weights(input, 0x464A4331)
    private fun rows(n: Int, len: Int) = lines(from.read(n * len), len)
    /** One narrow filter per channel, then a mix of the channels. */
    private inner class Sep { val near = rows(CH, 3); val mix = rows(CH, CH); val b = from.read(CH) }
    /** Channels scaled one by one. */
    private inner class Path { val w = from.read(CH); val b = from.read(CH) }
    /** [n] small matrices side by side, each with its own part of the numbers: one row of [out] per input. */
    private inner class Group(val n: Int, val inp: Int, val out: Int) { val w = from.read(n * inp * out) }
    /** Weights turned, one row per input: update, reset and new value behind one another. */
    private inner class Gru { val x = turned(from.read(3 * H * H)); val h = turned(from.read(3 * H * H)); val b = from.read(6 * H); val state = FloatArray(H)
        private fun turned(w: FloatArray) = Array(H) { i -> FloatArray(3 * H) { w[it * H + i] } } }

    private val erb0 = rows(CH, 9); private val erb0b = from.read(CH); private val erb1 = Sep(); private val erb2 = Sep(); private val erb3 = Sep()
    private val df0 = rows(CH, 9); private val df0mix = rows(CH, CH); private val df0b = from.read(CH); private val df1 = Sep(); private val dfEmb = Group(32, 96, 16)
    private val in1 = Group(16, 32, 16); private val gru1 = Gru(); private val out1 = Group(16, 16, 32)
    private val in2 = Group(16, 32, 16); private val gru2 = List(2) { Gru() }; private val out2 = Group(16, 16, 32)
    private val p3 = Path(); private val t3 = Sep(); private val p2 = Path(); private val t2 = Sep(); private val p1 = Path(); private val t1 = Sep(); private val p0 = Path()
    private val last = rows(CH, 3); private val lastb = from.read(1)[0]
    private val in3 = Group(8, 64, 32); private val gru3 = List(2) { Gru() }; private val skip = Group(16, 32, 16)
    private val dfp = rows(10, 160); private val dfpMix = rows(10, 10); private val dfpb = from.read(10); private val out3 = Group(16, 16, 60)
    init { from.end() }

    // ---- what it remembers ----
    /** [ch] rows of moments of [wide] numbers; in front, the last [back] moments of the block before. */
    private class Tape(ch: Int, val wide: Int, val back: Int) { val r = Array(ch) { FloatArray((back + BLOCK) * wide) }
        fun forward(t: Int) { for (x in r) System.arraycopy(x, t * wide, x, 0, back * wide) } }
    private val bandsIn = Tape(1, BANDS, 2); private val lowIn = Tape(2, LOW, 2); private val c0 = Tape(CH, LOW, 4)
    /** Forget everything: silence before the beginning. */
    fun reset() { for (t in listOf(bandsIn, lowIn, c0)) t.r.forEach { it.fill(0f) }; (listOf(gru1) + gru2 + gru3).forEach { it.state.fill(0f) } }

    // ---- arithmetic; [t] moments, frequencies of a moment next to each other ----
    private fun rowsOf(len: Int) = Array(CH) { FloatArray(len) }
    private fun relu(x: FloatArray) { for (i in x.indices) if (x[i] < 0) x[i] = 0f }
    private fun mix(x: Array<FloatArray>, w: Array<FloatArray>, b: FloatArray) = Array(w.size) { o -> FloatArray(x[0].size).also { it.fill(b[o]); sum(it, x, w[o], x.size); relu(it) } }
    /** The nine neighbours of every number in time (two moments back) and frequency, zeros beyond the edges. */
    private fun around(x: FloatArray, wide: Int, t: Int) = Array(9) { n -> FloatArray(t * wide).also { y -> val by = n % 3 - 1
        for (m in 0 until t) System.arraycopy(x, (m + n / 3) * wide + maxOf(0, by), y, m * wide + maxOf(0, -by), wide - (if (by == 0) 0 else 1)) } }
    /** Each channel through its three-wide filter, at every [step]th frequency. */
    private fun near(x: Array<FloatArray>, w: Array<FloatArray>, wide: Int, t: Int, step: Int) = Array(CH) { c -> val s = x[c]; val (a, b, d) = w[c]; val n = wide / step
        FloatArray(t * n).also { y -> for (m in 0 until t) for (f in 0 until n) { val g = f * step; val i = m * wide + g
            y[m * n + f] = b * s[i] + (if (g > 0) a * s[i - 1] else 0f) + (if (g < wide - 1) d * s[i + 1] else 0f) } } }
    private fun sep(x: Array<FloatArray>, l: Sep, wide: Int, t: Int, step: Int = 1) = mix(near(x, l.near, wide, t, step), l.mix, l.b)
    /** Twice the frequencies: number f lands on 2f - 1, 2f and 2f + 1. */
    private fun up(x: Array<FloatArray>, l: Sep, wide: Int, t: Int) = mix(Array(CH) { c -> val s = x[c]; val (a, b, d) = l.near[c]
        FloatArray(2 * t * wide).also { y -> for (m in 0 until t) for (f in 0 until wide) { val v = s[m * wide + f]; val i = 2 * (m * wide + f)
            if (f > 0) y[i - 1] += a * v; y[i] += b * v; y[i + 1] += d * v } } }, l.mix, l.b)
    private fun path(e: Array<FloatArray>, p: Path, d: Array<FloatArray>) = Array(CH) { c -> val x = e[c]; val y = d[c]; val w = p.w[c]; val b = p.b[c]; FloatArray(x.size) { val v = x[it] * w + b; (if (v > 0) v else 0f) + y[it] } }
    /** One array per moment: frequency by frequency, all channels of each. */
    private fun flat(x: Array<FloatArray>, wide: Int, t: Int) = Array(t) { m -> FloatArray(wide * CH) { x[it % CH][m * wide + it / CH] } }
    private fun group(x: FloatArray, g: Group) = FloatArray(g.n * g.out).also { y -> val n = g.out
        for (i in x.indices) { val v = x[i]; if (v == 0f) continue; val to = i / g.inp * n; val at = i * n; for (o in 0 until n) y[to + o] += v * g.w[at + o] } }

    private val some = Array(H) { FloatArray(0) }; private val weigh = FloatArray(H); private val a = FloatArray(3 * H); private val u = FloatArray(3 * H)
    private fun gru(x: FloatArray, g: Gru): FloatArray {
        // Half of what comes in is exactly zero
        var k = 0; for (i in 0 until H) if (x[i] != 0f) { some[k] = g.x[i]; weigh[k++] = x[i] }
        System.arraycopy(g.b, 0, a, 0, 3 * H); sum(a, some, weigh, k); System.arraycopy(g.b, 3 * H, u, 0, 3 * H); val h = g.state; sum(u, g.h, h, H)
        for (i in 0 until H) { val keep = sigmoid(a[i] + u[i]); val new = 2 * sigmoid(2 * (a[2 * H + i] + sigmoid(a[H + i] + u[H + i]) * u[2 * H + i])) - 1; h[i] = (1 - keep) * new + keep * h[i] } // tanh(x) = 2 sigmoid(2x) - 1
        return h.copyOf()
    }

    /**
     * [t] moments, at most [BLOCK]. [bands]: loudness per moment and band, [low]: real and imaginary parts per moment and low frequency.
     * [gains] gets a factor per moment and band; [taps] per moment and low frequency [TAPS] pairs, real and imaginary.
     */
    fun run(t: Int, bands: FloatArray, low: Array<FloatArray>, gains: FloatArray, taps: FloatArray) {
        System.arraycopy(bands, 0, bandsIn.r[0], 2 * BANDS, t * BANDS); for (p in 0..1) System.arraycopy(low[p], 0, lowIn.r[p], 2 * LOW, t * LOW)
        val e = around(bandsIn.r[0], BANDS, t)
        val e0 = Array(CH) { c -> FloatArray(t * BANDS).also { it.fill(erb0b[c]); sum(it, e, erb0[c], 9); relu(it) } }
        val e1 = sep(e0, erb1, 32, t, 2); val e2 = sep(e1, erb2, 16, t, 2); val e3 = sep(e2, erb3, 8, t)
        val l = Array(2) { around(lowIn.r[it], LOW, t) }
        val c = mix(Array(CH) { o -> FloatArray(t * LOW).also { sum(it, l[o / 32], df0[o], 9) } }, df0mix, df0b); for (o in 0 until CH) System.arraycopy(c[o], 0, c0.r[o], 4 * LOW, t * LOW)
        val side = flat(sep(c, df1, LOW, t, 2), LOW / 2, t)
        val emb = flat(e3, 8, t); for (m in 0 until t) { val s = group(side[m], dfEmb).also(::relu); for (i in s.indices) emb[m][i] += s[i]
            emb[m] = group(gru(group(emb[m], in1).also(::relu), gru1), out1).also(::relu) }

        // How loud each band should be
        val deep = Array(t) { m -> group(gru2.fold(group(emb[m], in2).also(::relu)) { x, g -> gru(x, g) }, out2).also(::relu) }
        var d = Array(CH) { ch -> FloatArray(t * 8) { deep[it / 8][it % 8 * CH + ch] } }
        d = sep(path(e3, p3, d), t3, 8, t); d = up(path(e2, p2, d), t2, 8, t); d = up(path(e1, p1, d), t1, 16, t)
        val z = near(path(e0, p0, d), last, 32, t, 1); for (i in 0 until t * BANDS) { var s = lastb; for (r in z) s += r[i]; gains[i] = sigmoid(s) }

        // How to put the low frequencies together again
        val past = Array(2) { half -> Array(160) { n -> c0.r[half * 32 + n / 5].copyOfRange(n % 5 * LOW, (n % 5 + t) * LOW) } }
        val a = mix(Array(10) { o -> FloatArray(t * LOW).also { sum(it, past[o / 5], dfp[o], 160) } }, dfpMix, dfpb)
        for (m in 0 until t) { val q = gru3.fold(group(emb[m], in3).also(::relu)) { x, g -> gru(x, g) }; val s = group(emb[m], skip); for (i in s.indices) q[i] += s[i]
            val o = group(q, out3); for (i in o.indices) taps[m * o.size + i] = 2 * sigmoid(2 * o[i]) - 1 + a[i % 10][m * LOW + i / 10] }
        for (x in listOf(bandsIn, lowIn, c0)) x.forward(t)
    }
}
