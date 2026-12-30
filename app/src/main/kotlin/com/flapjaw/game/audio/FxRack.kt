package com.flapjaw.game.audio

import kotlin.math.*

object FxRack {
    /** Reads x, writes y (which starts as zeros). a is above 0, up to 1. */
    private class Fx(val id: String, val run: (x: FloatArray, y: FloatArray, a: Float) -> Unit)

    private val rack = listOf(
        Fx("squeaky") { x, y, a -> val r = semis(12 * a); shift(x, y) { r } },
        Fx("giant") { x, y, a -> val r = semis(-12 * a); shift(x, y) { r } },
        Fx("robot") { x, y, a -> vocoder(x, y, 98f); blend(x, y, 1.5f * a) },
        Fx("whisper") { x, y, a -> vocoder(x, y, 0f); blend(x, y, 1.6f * a) },
        Fx("popstar", ::popstar),
        Fx("crowd", ::crowd),
        Fx("monster", ::monster),
        Fx("alien", ::alien),
        Fx("reverb", ::reverb),
        Fx("echo", ::echo),
        Fx("phone") { x, y, a ->
            Biquad.high(380.0).run(x, y); Biquad.high(380.0).run(y, y); Biquad.peak(1500.0, 1.0, 6.0).run(y, y)
            Biquad.low(3000.0).run(y, y); Biquad.low(3000.0).run(y, y)
            blend(x, y, 1.6f * a)
        },
        Fx("megaphone", ::megaphone),
        Fx("lofi", ::lofi),
        Fx("underwater", ::underwater),
        Fx("jet", ::jet),
        Fx("nervous", ::nervous),
        Fx("stutter", ::stutter),
    )

    /** The 17 effect ids; names are T("fx.<id>"). */
    val all: List<String> = rack.map { it.id }

    /** Runs a stack in order. Same length out as in. Slow; off the main thread, and interrupting that thread ends it with an InterruptedException. Unknown ids are skipped; amount 0 changes nothing. */
    fun apply(pcm: ShortArray, stack: List<FxSlot>): ShortArray {
        val todo = stack.take(MAX_FX).mapNotNull { s -> rack.firstOrNull { it.id == s.fx && s.amount > 0 }?.let { it to min(1f, s.amount) } }
        val talk = Loudness(pcm).talk
        if (todo.isEmpty() || talk == 0f) return pcm
        // Effects that distort work at one level, so quiet and loud players get the same sound
        val g = 0.1f / talk
        var x = FloatArray(pcm.size) { pcm[it] / 32768f * g }
        var y = FloatArray(pcm.size)
        for ((fx, a) in todo) { goOn(); y.fill(0f); fx.run(x, y, a); match(x, y); val t = x; x = y; y = t }

        val fade = min(RATE / 200, x.size / 2)
        for (i in 0 until fade) { x[i] *= i.toFloat() / fade; x[x.size - 1 - i] *= i.toFloat() / fade }
        val peaks = FloatArray(x.size / LIMIT_BLOCK + 1)
        for (i in x.indices) { x[i] /= g; val b = i / LIMIT_BLOCK; peaks[b] = max(peaks[b], abs(x[i])) }
        val limit = limiterCurve(peaks)
        y = FloatArray(0) // 40 MB for a long clip, and the result needs room
        return ShortArray(x.size) { val b = it / LIMIT_BLOCK; toShort(x[it] * (limit[b] + (limit[b + 1] - limit[b]) * (it % LIMIT_BLOCK) / LIMIT_BLOCK)) }
    }

    private fun semis(s: Float) = 2f.pow(s / 12)

    /** Brings y to the loudness of x. */
    private fun match(x: FloatArray, y: FloatArray) {
        var ex = 0.0; var ey = 1e-9
        for (i in x.indices) { ex += x[i] * x[i]; ey += y[i] * y[i] }
        val g = sqrt(ex / ey).coerceAtMost(20.0).toFloat()
        for (i in y.indices) y[i] *= g
    }

    private fun blend(x: FloatArray, y: FloatArray, wet: Float) {
        match(x, y); val w = min(1f, wet)
        for (i in y.indices) y[i] = w * y[i] + (1 - w) * x[i]
    }

    /** Prints the voice's changing spectrum onto a flat buzz of [hz], or onto noise when hz is 0. */
    private fun vocoder(x: FloatArray, y: FloatArray, hz: Float) {
        val up = 1 - exp(-1f / (0.002f * RATE)); val down = 1 - exp(-1f / (0.015f * RATE))
        for (band in 0 until 18) { goOn()
            val f = 130.0 * 1.265.pow(band)
            val buzz = hz > 0 && f < 4500
            val q = Biquad.band(f, 4.3); val b0 = q.b0; val a1 = q.a1; val a2 = q.a2
            // undo the slope of the source, a falling buzz or noise that grows with the band's width
            val w = if (buzz) sqrt(f / 1000).toFloat() * 3 else sqrt(1000 / f).toFloat() * (if (hz > 0) 2f else 1f + (f / 3000).toFloat())
            val noise = Noise(77 + band); val step = hz / RATE; var phase = 0f; var env = 0f
            var x1 = 0f; var x2 = 0f; var c1 = 0f; var c2 = 0f; var d1 = 0f; var d2 = 0f
            for (i in x.indices) {
                val v = x[i]; val o = b0 * v + x1; x1 = x2 - a1 * o; x2 = -b0 * v - a2 * o
                val e = abs(o); env += (e - env) * if (e > env) up else down
                phase += step; if (phase >= 1) phase -= 1
                val c = if (buzz) phase - 0.5f else noise.next()
                val p = b0 * c + c1; c1 = c2 - a1 * p; c2 = -b0 * c - a2 * p
                val r = b0 * p + d1; d1 = d2 - a1 * r; d2 = -b0 * p - a2 * r
                y[i] += r * env * w
            }
        }
    }

    /** Pulls the voice onto the notes of a five-note scale and adds a second singer above. */
    private fun popstar(x: FloatArray, y: FloatArray, a: Float) {
        val track = pitchTrack(x)
        val pull = 1 - (1 - a).pow(3)
        var note = -100
        val ratios = FloatArray(track.size) { h ->
            if (track[h] == 0f) return@FloatArray 1f
            val s = 12 * log2(track[h] / 55f)
            // stay on a note until the voice has clearly left it
            if (abs(s - note) > 1.8f) note = (s.toInt() - 4..s.toInt() + 4).filter { it.mod(12) in FIVE }.minByOrNull { abs(it - s) }!!
            semis((note - s) * pull)
        }
        shift(x, y) { ratios[it / 480] }
        shift(x, y, 0.45f * a) { ratios[it / 480] * 1.5f }
    }
    private val FIVE = setOf(0, 2, 4, 7, 9)

    private fun crowd(x: FloatArray, y: FloatArray, a: Float) {
        for (i in x.indices) y[i] = x[i]
        val by = floatArrayOf(-3.5f, 2.6f, -1.4f, 4.2f); val late = intArrayOf(11, 19, 27, 38)
        for (k in by.indices) { val r = semis(by[k]); shift(x, y, 0.9f * a, msToSamples(late[k])) { r } }
    }

    private fun monster(x: FloatArray, y: FloatArray, a: Float) {
        val r = semis(-8 * a)
        shift(x, y) { r }
        shift(x, y, 0.8f * a) { r * 0.5f }
        val drive = 1 + 5 * a; var p = 0.0; val step = TAU / RATE
        for (i in y.indices) {
            p += step * (31 + 9 * sin(i * step * 2.3))
            y[i] = tanh(y[i] * drive * (1 - 0.75f * a * (0.5f + 0.5f * sin(p.toFloat()))))
            if (p > TAU) p -= TAU
        }
        Biquad.peak(140.0, 0.8, 8.0 * a).run(y, y)
    }

    private fun alien(x: FloatArray, y: FloatArray, a: Float) {
        var p = 0.0; val step = TAU / RATE
        for (i in x.indices) { p += step * (110 + 260 * a * (0.5 + 0.5 * sin(i * step * 0.8))); if (p > TAU) p -= TAU; y[i] = x[i] * sin(p.toFloat()) }
        blend(x, y, 1.5f * a)
    }

    private fun reverb(x: FloatArray, y: FloatArray, a: Float) {
        val seconds = 0.8f + 2.7f * a
        for (len in intArrayOf(1423, 1523, 1613, 1709, 1801, 1901, 1997, 2089)) {
            val line = FloatArray(len); var p = 0; var lp = 0f
            val g = 10f.pow(-3 * len / (seconds * RATE))
            for (i in x.indices) { val o = line[p]; y[i] += o; lp = o * 0.7f + lp * 0.3f; line[p] = x[i] + lp * g; if (++p == len) p = 0 }
        }
        for (len in intArrayOf(601, 433, 239)) {
            val line = FloatArray(len); var p = 0
            for (i in y.indices) { val o = line[p]; val v = y[i] + 0.6f * o; line[p] = v; y[i] = o - 0.6f * v; if (++p == len) p = 0 }
        }
        blend(x, y, 0.65f * a)
    }

    private fun echo(x: FloatArray, y: FloatArray, a: Float) {
        val d = msToSamples(270); var lp = 0f; val g = 0.75f * a
        for (i in x.indices) { if (i >= d) lp += (y[i - d] - lp) * 0.35f; y[i] = x[i] + g * lp }
    }

    private fun megaphone(x: FloatArray, y: FloatArray, a: Float) {
        Biquad.high(500.0).run(x, y); Biquad.high(500.0).run(y, y); Biquad.peak(1900.0, 1.6, 12.0).run(y, y)
        val drive = 3 + 22 * a
        // lopsided on purpose: even harmonics give the honk
        for (i in y.indices) y[i] = tanh(y[i] * drive + 0.25f) - 0.2449f
        Biquad.high(400.0).run(y, y); Biquad.low(4200.0).run(y, y)
        val d = msToSamples(95)
        for (i in y.size - 1 downTo d) y[i] += 0.4f * a * y[i - d]
        blend(x, y, 1.8f * a)
    }

    private fun lofi(x: FloatArray, y: FloatArray, a: Float) {
        val hold = 1 + 12 * a; val levels = 2f.pow(9 - 5 * a); var next = 0f; var v = 0f
        for (i in x.indices) { if (i >= next) { v = (x[i] * levels).roundToInt() / levels; next += hold }; y[i] = v }
        Biquad.low(7000.0).run(y, y)
        blend(x, y, 3 * a)
    }

    private fun underwater(x: FloatArray, y: FloatArray, a: Float) {
        val step = (TAU / RATE).toFloat(); val top = 3000 * (1 - a).pow(1.5f) + 420
        var low = 0f; var mid = 0f; var low2 = 0f; var mid2 = 0f; var f = 0f; val damp = 0.7f
        for (i in x.indices) {
            if (i % 32 == 0) { val t = i * step; f = 2 * sin(PI.toFloat() * top * (1 + 0.45f * sin(t * 1.1f) + 0.2f * sin(t * 3.7f)) / RATE) }
            val d = 130 * a * (1 + sin(i * (TAU / RATE) * 2.1)).toFloat(); val k = ceil(d).toInt()
            val v = at(x, i - k, k - d)
            low += f * mid; mid += f * (v - low - damp * mid)
            low2 += f * mid2; mid2 += f * (low - low2 - damp * mid2)
            y[i] = low2
        }
        blend(x, y, 2.5f * a)
    }

    private fun jet(x: FloatArray, y: FloatArray, a: Float) {
        val g = 0.88f * a.pow(0.6f)
        for (i in x.indices) {
            val d = 48 + 190 * (1 - cos(i * (TAU / RATE) * 0.35)).toFloat(); val k = d.toInt(); val t = d - k
            y[i] = x[i] - if (i > k) g * (y[i - k] * (1 - t) + y[i - k - 1] * t) else 0f
        }
    }

    private fun nervous(x: FloatArray, y: FloatArray, a: Float) {
        for (i in x.indices) {
            val t = i * (TAU / RATE); val w = sin(8 * t + 1.5 * sin(1.7 * t)).toFloat()
            val d = 95 * a * (1 + w); val k = ceil(d).toInt()
            y[i] = at(x, i - k, k - d) * (1 - 0.7f * a * (0.5f + 0.5f * w))
        }
    }

    /** Some beats of 0.4 s repeat their first bit instead of going on. */
    private fun stutter(x: FloatArray, y: FloatArray, a: Float) {
        x.copyInto(y)
        val beat = RATE * 2 / 5; val pick = Noise(4242); val dip = RATE / 250
        for (from in 0 until x.size step beat) {
            val stuck = from == 0 || pick.next() * 0.5f + 0.5f < 1.3f * a
            val times = 3 + ((pick.next() * 0.5f + 0.5f) * 3).toInt()
            if (!stuck) continue
            val piece = beat / times
            for (k in 1 until times) for (i in 0 until piece) { val o = from + k * piece + i; if (o < y.size) y[o] = x[from + i] }
            for (k in 1..times) { val o = from + k * piece; for (i in 1 - dip until dip) if (o + i in y.indices) y[o + i] *= abs(i).toFloat() / dip }
        }
    }
}
