// build.sh compiles tests as a stranger to main, so internals need this
@file:Suppress("INVISIBLE_MEMBER", "INVISIBLE_REFERENCE")

package com.flapjaw.game.audio

import kotlin.math.*

/** Speech-like test sound: a buzz of [hz] through two mouth resonances, in syllables of 180 ms with 70 ms gaps, over faint noise. */
fun speech(ms: Int, hz: (Double) -> Double = { 140 + 25 * sin(it * 2.1) }, level: Float = 0.1f, noise: Float = 0.001f): ShortArray {
    val x = FloatArray(msToSamples(ms)); val n = Noise(9); var p = 0.0
    for (i in x.indices) {
        val t = i / RATE.toDouble(); p += hz(t) / RATE; if (p >= 1) p -= 1
        val e = (t % 0.25) / 0.18
        x[i] = ((0.5 - p) * if (e < 1) sin(PI * e).pow(0.5) else 0.0).toFloat()
    }
    val y = FloatArray(x.size); val z = FloatArray(x.size)
    Biquad.band(600.0, 3.0).run(x, y); Biquad.band(1500.0, 5.0).run(x, z)
    var s = 0.0; for (i in x.indices) { y[i] += z[i]; s += y[i] * y[i] }
    val g = level / sqrt(s / x.size).toFloat()
    return ShortArray(x.size) { toShort(y[it] * g + noise * n.next()) }
}

fun rms(x: ShortArray, from: Int = 0, to: Int = x.size): Double { var s = 0.0; for (i in from until to) s += x[i].toDouble() * x[i]; return sqrt(s / max(1, to - from)) / 32768 }

/** Strongest repeat rate between 50 and 700 Hz in the 60 ms at [ms]. */
fun pitchAt(x: ShortArray, ms: Int): Double {
    val from = msToSamples(ms); val n = msToSamples(40); var top = 0.0; val c = DoubleArray(962)
    for (lag in 68..961) { var ab = 0.0; var e = 1.0; for (i in from until from + n step 2) { val a = x[i].toDouble(); val b = x[i + lag].toDouble(); ab += a * b; e += a * a + b * b }; c[lag] = 2 * ab / e; top = max(top, c[lag]) }
    for (lag in 69..960) if (c[lag] > 0.9 * top && c[lag] >= c[lag - 1] && c[lag] >= c[lag + 1]) return RATE / lag.toDouble()
    return 0.0
}

/** How many ms later b's loudness follows a's. */
fun lagMs(a: ShortArray, b: ShortArray): Int {
    fun env(x: ShortArray) = DoubleArray(x.size / 240) { ln(rms(x, it * 240, it * 240 + 240) + 0.003) }.let { e -> val m = e.average(); DoubleArray(e.size) { e[it] - m } }
    val p = env(a); val q = env(b)
    return (-24..24).maxByOrNull { l -> p.indices.sumOf { if (it + l in q.indices) p[it] * q[it + l] else 0.0 } }!! * 5
}
