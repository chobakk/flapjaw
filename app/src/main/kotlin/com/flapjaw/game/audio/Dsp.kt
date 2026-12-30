package com.flapjaw.game.audio

import kotlin.math.*

/** 20 ms, the step for loudness, mouths and gain curves. */
internal const val FRAME = RATE / 50
internal const val TAU = 2 * PI

/** Cheap repeatable noise, -1..1. */
internal class Noise(seed: Int) {
    private var s = seed or 1
    fun next(): Float { s = s xor (s shl 13); s = s xor (s ushr 17); s = s xor (s shl 5); return s / 2147483648f }
}

/** Second-order filter, coefficients from the RBJ audio EQ cookbook. */
internal class Biquad private constructor(a0: Double, b0: Double, b1: Double, b2: Double, a1: Double, a2: Double) {
    val b0 = (b0 / a0).toFloat(); val b1 = (b1 / a0).toFloat(); val b2 = (b2 / a0).toFloat()
    val a1 = (a1 / a0).toFloat(); val a2 = (a2 / a0).toFloat()

    /** x and y may be the same array. */
    fun run(x: FloatArray, y: FloatArray) {
        val b0 = b0; val b1 = b1; val b2 = b2; val a1 = a1; val a2 = a2
        var z1 = 0f; var z2 = 0f
        each(x) { i -> val v = x[i]; val o = b0 * v + z1; z1 = b1 * v - a1 * o + z2; z2 = b2 * v - a2 * o; y[i] = o }
    }

    companion object {
        private inline fun make(f: Double, q: Double, k: (cos: Double, alpha: Double) -> Biquad): Biquad { val w = TAU * f / RATE; return k(cos(w), sin(w) / (2 * q)) }
        fun low(f: Double, q: Double = 0.707) = make(f, q) { c, a -> Biquad(1 + a, (1 - c) / 2, 1 - c, (1 - c) / 2, -2 * c, 1 - a) }
        fun high(f: Double, q: Double = 0.707) = make(f, q) { c, a -> Biquad(1 + a, (1 + c) / 2, -1 - c, (1 + c) / 2, -2 * c, 1 - a) }
        fun band(f: Double, q: Double) = make(f, q) { c, a -> Biquad(1 + a, a, 0.0, -a, -2 * c, 1 - a) }
        fun peak(f: Double, q: Double, db: Double) = make(f, q) { c, a -> val g = 10.0.pow(db / 40); Biquad(1 + a / g, 1 + a * g, -2 * c, 1 - a * g, -2 * c, 1 - a / g) }
    }
}

/** Cubic read between samples; 0 outside. */
internal fun at(x: FloatArray, i: Int, t: Float): Float {
    if (i < 1 || i + 2 >= x.size) return if (i in x.indices) x[i] * (1 - t) else 0f
    val a = x[i - 1]; val b = x[i]; val c = x[i + 1]; val d = x[i + 2]
    return b + 0.5f * t * (c - a + t * (2 * a - 5 * b + 4 * c - d + t * (3 * (b - c) + d - a)))
}

/** Long work asks this now and then: whoever waited for it may want something else by now. */
internal fun goOn() { if (Thread.currentThread().isInterrupted) throw InterruptedException() }
/** Every sample of [x], and [goOn] now and then. */
internal inline fun each(x: FloatArray, run: (Int) -> Unit) { for (i in x.indices) { if (i and 8191 == 0) goOn(); run(i) } }

private const val HOP = RATE * 15 / 1000
private const val REACH = RATE / 120
private val hann = FloatArray(2 * HOP) { (0.5 - 0.5 * cos(PI * it / HOP)).toFloat() }

/**
 * Adds x to y at another pitch without moving it in time. Overlapping grains are read at ratio(sample) speed, each
 * from the spot within REACH of its own time that best carries on the wave of the grain before.
 */
internal fun shift(x: FloatArray, y: FloatArray, gain: Float = 1f, delay: Int = 0, ratio: (Int) -> Float) {
    val n = x.size
    var center = 0; var last = 1f
    for (t in 0..n + HOP step HOP) { goOn()
        val r = ratio(min(t, n - 1))
        val c = if (t == 0) 0 else bestMatch(x, t, (center + HOP * last).roundToInt())
        for (k in max(-HOP, -t - delay) until min(HOP, n - t - delay)) {
            val p = k * r; val f = floor(p)
            y[t + k + delay] += gain * hann[k + HOP] * at(x, c + f.toInt(), p - f)
        }
        center = c; last = r
    }
}

private fun bestMatch(x: FloatArray, t: Int, want: Int): Int {
    fun score(c: Int, step: Int): Float {
        var ab = 0f; var bb = 1e-9f
        var m = max(-640, -min(c, want))
        val end = min(0, x.size - max(c, want))
        while (m < end) { val b = x[c + m]; ab += x[want + m] * b; bb += b * b; m += step }
        return ab / sqrt(bb)
    }
    var best = t; var top = 1e-6f
    val from = -((want - (t - REACH)) / 4)
    for (j in from..(t + REACH - want) / 4) { val c = want + 4 * j; val s = score(c, 4); if (s > top) { top = s; best = c } }
    if (top <= 1e-6f) return t
    val mid = best; top = -1f
    for (c in mid - 3..mid + 3) { val s = score(c, 2); if (s > top || (s == top && c == want)) { top = s; best = c } }
    return best
}

/** Voice pitch in Hz for each 10 ms, 0 where there is no clear note. */
internal fun pitchTrack(x: FloatArray): FloatArray {
    val d = FloatArray(x.size / 6) { var s = 0f; for (k in 0 until 6) s += x[it * 6 + k]; s / 6 }
    val nac = FloatArray(116)
    return FloatArray(x.size / 480 + 1) { h ->
        val p = h * 80 - 160
        if (p < 0 || p + 320 + 115 >= d.size) return@FloatArray 0f
        goOn()
        var top = 0f
        for (lag in 15..115) {
            var ab = 0f; var e = 1e-5f
            for (i in p until p + 320) { val a = d[i]; val b = d[i + lag]; ab += a * b; e += a * a + b * b }
            nac[lag] = 2 * ab / e; if (lag in 16..114 && nac[lag] > top) top = nac[lag]
        }
        if (top < 0.6f) return@FloatArray 0f
        // the first strong peak, because twice the period matches just as well
        for (lag in 16..114) if (nac[lag] > 0.88f * top && nac[lag] >= nac[lag - 1] && nac[lag] >= nac[lag + 1]) {
            val l = nac[lag - 1]; val r = nac[lag + 1]; val bend = l - 2 * nac[lag] + r
            return@FloatArray RATE / 6f / (lag + if (bend < 0) 0.5f * (l - r) / bend else 0f)
        }
        0f
    }
}

internal const val LIMIT_BLOCK = RATE / 200
private const val CEILING = 0.95f

/**
 * Limiter gains at the block edges, from the peak of each 5 ms block; ramp straight between them. Both edges of a block
 * are low enough for its peak, so nothing ever passes the ceiling. It sees the future, so it needs no delay.
 */
internal fun limiterCurve(peaks: FloatArray): FloatArray {
    val g = FloatArray(peaks.size + 1) { 1f }
    for (b in peaks.indices) if (peaks[b] > CEILING) { val r = CEILING / peaks[b]; g[b] = min(g[b], r); g[b + 1] = min(g[b + 1], r) }
    for (b in 1 until g.size) g[b] = min(g[b], g[b - 1] + 0.02f)
    for (b in g.size - 2 downTo 0) g[b] = min(g[b], g[b + 1] + 0.25f)
    return g
}

internal fun toShort(v: Float): Short = (v * 32768f).roundToInt().coerceIn(-32768, 32767).toShort()

/** What a take sounds like in 20 ms steps: how loud the talking is, and where the talking is. */
internal class Loudness(pcm: ShortArray) {
    val rms = FloatArray((pcm.size + FRAME - 1) / FRAME) { f ->
        val from = f * FRAME; val to = min(pcm.size, from + FRAME); var s = 0.0
        for (i in from until to) s += pcm[i].toDouble() * pcm[i]
        (sqrt(s / (to - from)) / 32768).toFloat()
    }
    /** Loud syllables, ignoring a few frames of bumps and clicks. */
    val top: Float
    /** Below this it is room noise. */
    val gate: Float
    /** Average over the talking, 0 when nobody talks. */
    val talk: Float

    init {
        val s = rms.copyOf().apply { sort() }
        top = if (s.isEmpty()) 0f else s[s.size - 1 - min(10, s.size / 10)]
        val noise = if (s.isEmpty()) 0f else s[s.size / 5]
        // A phone's recognition source puts quiet talk near 0.005 and a quiet room below 0.0005. A flat, faint take is a fan, not a voice.
        val silent = top < 0.0015f || (top < 2 * noise && top < 0.02f)
        // The stretches a take was silenced in say nothing about the room
        val from = s.indexOfFirst { it > 0f }.coerceAtLeast(0); val room = if (s.isEmpty()) 0f else s[from + (s.size - from) / 5]
        gate = if (silent) Float.MAX_VALUE else (3 * room).coerceIn(top * 0.03f, top * 0.2f)
        var e = 0.0; var k = 0
        if (!silent) for (v in rms) if (v >= top * 0.2f) { e += v.toDouble() * v; k++ }
        talk = if (k == 0) 0f else sqrt(e / k).toFloat()
    }
}
