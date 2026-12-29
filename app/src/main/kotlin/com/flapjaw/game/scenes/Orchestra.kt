package com.flapjaw.game.scenes

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

private const val RATE = 48000

/** Lets one pitch through, as a wooden body or a mouth does. */
internal class Peak(hz: Float, q: Float) {
    private val w = 2 * PI.toFloat() * hz / RATE; private val al = sin(w) / (2 * q)
    private val b = al / (1 + al); private val a1 = -2 * cos(w) / (1 + al); private val a2 = (1 - al) / (1 + al)
    private var x1 = 0f; private var x2 = 0f; private var y1 = 0f; private var y2 = 0f
    fun run(x: Float): Float { val y = b * (x - x2) - a1 * y1 - a2 * y2; x2 = x1; x1 = x; y2 = y1; y1 = y; return y }
}

/** The hall: eight delay lines that feed each other, a little quieter and duller on every turn. [ring]: seconds until it is gone. */
internal class Room(ring: Float, private val dull: Float = 0.35f) {
    private val lines = Array(8) { FloatArray(SIZES[it]) }; private val at = IntArray(8); private val last = FloatArray(8)
    private val keep = FloatArray(8) { 10f.pow(-3 * SIZES[it] / (RATE * ring)) }
    private val wait = FloatArray(620); private var w = 0
    private val spread = arrayOf(FloatArray(241), FloatArray(557)); private val s = IntArray(2)

    fun run(x: Float): Float {
        var v = wait[w]; wait[w] = x; if (++w == wait.size) w = 0
        for (k in 0..1) { val d = spread[k]; val old = d[s[k]]; val y = old - 0.6f * v; d[s[k]] = v + 0.6f * y; if (++s[k] == d.size) s[k] = 0; v = y }
        var sum = 0f; var out = 0f
        for (k in 0..7) { val y = lines[k][at[k]] * keep[k]; last[k] += (1 - dull) * (y - last[k]); sum += last[k]; out += if (k and 1 == 0) last[k] else -last[k] }
        sum *= 0.25f
        for (k in 0..7) { lines[k][at[k]] = v + last[k] - sum + 1e-15f; if (++at[k] == SIZES[k]) at[k] = 0 }
        return out * 0.35f
    }
    private companion object { val SIZES = intArrayOf(1433, 1601, 1867, 2053, 2251, 2399, 2617, 2803) }
}

/** Last in the chain: takes out what no phone can play, holds loud moments down and warms them. Nothing gets past [top], a share of full scale. */
internal class Master(private val gain: Float, private val top: Float) {
    private var x1 = 0f; private var y1 = 0f; private var x2 = 0f; private var y2 = 0f; private var env = 0f; private var held = 1f
    fun run(x: Float): Float {
        y1 = 0.9948f * (y1 + x - x1); x1 = x; y2 = 0.9948f * (y2 + y1 - x2); x2 = y1 // 40 Hz, twice
        val v = y2 * gain / top; env = max(abs(v), env * 0.99985f)
        held += (min(1f, 0.75f / max(0.01f, env)).pow(0.6f) - held) * 0.02f
        val h = (v * held).coerceIn(-3f, 3f); return h * (27 + h * h) / (27 + 9 * h * h) * top
    }
}

/** Single strokes on strings, skins and metal. Each is worked out once and then mixed in as often as a tune needs it. */
internal class Orchestra {
    private val kept = HashMap<Int, FloatArray>()
    private fun once(kind: Int, pitch: Float, make: () -> FloatArray) = kept.getOrPut(kind * 1000 + (pitch * 2).toInt(), make)

    /** Hammers on courses of steel strings over a wooden box: bright, shimmering, long. */
    fun santur(midi: Float) = once(0, midi) { FloatArray((2.4f * RATE).toInt()).also { o ->
        val f = hz(midi)
        string(o, f * 0.9984f, 3.2f, 1.5f, 0.18f, 0.31f, 0.42f, 11); string(o, f, 3.4f, 1.6f, 0.18f, 0.31f, 0.42f, 12); string(o, f * 1.0019f, 3f, 1.4f, 0.18f, 0.31f, 0.42f, 13)
        body(o, 0.8f, 0.4f, 235f, 3f, 470f, 4f, 980f, 4f, 2300f, 3f); knock(o, 0.10f, 0.004f, 3400f); finish(o)
    } }
    /** A plectrum on a long neck and a skin belly: nasal and quick to fade. */
    fun tar(midi: Float) = once(1, midi) { FloatArray((1.3f * RATE).toInt()).also { o ->
        val f = hz(midi)
        string(o, f * 0.9988f, 1.3f, 0.32f, 0.13f, 0.32f, 0.5f, 21); string(o, f * 1.0014f, 1.2f, 0.3f, 0.13f, 0.32f, 0.5f, 22)
        body(o, 0.6f, 0.8f, 310f, 2.2f, 640f, 3f, 1250f, 3.5f, 2700f, 4f); knock(o, 0.12f, 0.006f, 1700f); finish(o)
    } }
    /** A fat gut string. Its overtones are driven a little, because a phone can't play the bottom one. */
    fun bass(midi: Float) = once(2, midi) { FloatArray((1.6f * RATE).toInt()).also { o ->
        val f = hz(midi)
        string(o, f, 1.7f, 0.12f, 0.28f, 0.14f, 0.7f, 31); string(o, f * 1.001f, 1.5f, 0.16f, 0.17f, 0.2f, 0.45f, 32)
        for (k in o.indices) { val t = k.toFloat() / RATE; val x = o[k] * 0.9f + sin(2 * PI.toFloat() * f * t) * 0.35f * exp(-t * 3.2f) * min(1f, t * 200); o[k] = x * 1.8f / (1 + 0.8f * abs(x) * 1.8f) }
        body(o, 0.85f, 0.4f, 180f, 1.5f, 420f, 2f, 800f, 2f, 1500f, 2f); finish(o)
    } }

    /** The goblet drum: open in the middle, at the rim, and a finger. */
    fun tom() = once(3, 0f) { FloatArray(24000).also { skin(it, 1f, 104f, 0.12f, 0.13f, 1f, 1f, 1.59f, 0.7f, 2.14f, 0.6f, 3.6f, 0.45f); knock(it, 0.3f, 0.006f, 900f); finish(it) } }
    fun bak(take: Int = 0) = once(4, take + 0f) { FloatArray(9600).also { skin(it, 0.8f, 430f + 6 * take, 0.02f, 0.045f, 1f, 1f, 1.62f, 0.7f, 2.7f, 0.6f, 4.4f, 0.4f); knock(it, 1.7f, 0.008f, 2600f + 300 * take, seed = 40 + take); finish(it) } }
    fun finger(take: Int = 0) = once(5, take + 0f) { FloatArray(7200).also { skin(it, 0.6f, 505f + 14 * take, 0f, 0.025f, 1f, 1f, 1.5f, 0.5f, 2.3f, 0.4f, 3.7f, 0.2f); knock(it, 0.9f, 0.005f, 2300f, seed = 50 + take); finish(it) } }
    /** The big frame drum with rings inside, and its rings alone. */
    fun daf() = once(6, 0f) { FloatArray(38400).also { skin(it, 1f, 78f, 0.1f, 0.24f, 1f, 1f, 1.59f, 0.8f, 2.3f, 0.7f, 4.1f, 0.5f); knock(it, 0.4f, 0.01f, 700f); rings(it, 0.2f, 0.16f, 61); finish(it) } }
    fun jingle(take: Int = 0) = once(7, take + 0f) { FloatArray(14400).also { rings(it, 0.45f, 0.09f, 71 + take); finish(it) } }
    /** Several people at once, so never quite together. */
    fun claps(take: Int = 0) = once(8, take + 0f) { FloatArray(14400).also { o -> for (p in take * 9..take * 9 + 6) clap(o, (rnd(p * 3 + 1) * 0.022f * RATE).toInt(), 0.35f + 0.3f * rnd(p * 3 + 2), 950f + 1100 * rnd(p * 3), p); finish(o) } }
    fun cymbal() = once(9, 0f) { FloatArray((2.6f * RATE).toInt()).also { o ->
        val g = Grain(91); val hp = Peak(7600f, 0.6f); val mid = Peak(3900f, 0.8f)
        for (k in o.indices) { val t = k.toFloat() / RATE; val n = g.next(); val a = min(1f, t * 400); o[k] += (hp.run(n) * exp(-t * 2.6f) * 0.9f + mid.run(n) * exp(-t * 4.2f) * 0.5f) * a }
        for (p in 0 until 28) { val f = 2100f * 1.066f.pow(p) * (1 + 0.03f * rnd(p + 300)); ping(o, 0, f, 0.05f, 0.9f - 0.022f * p) }; finish(o)
    } }

    companion object {
        fun hz(midi: Float) = 440f * 2f.pow((midi - 69) / 12)

        /**
         * Karplus-Strong: a burst as long as one wave goes round and round and loses its brightness on the way. [ring] and [high] are the seconds
         * until the note and its part at 4 kHz are gone, [pick] is where along the string it is struck, [hard] how sharp the blow.
         */
        fun string(o: FloatArray, f: Float, ring: Float, high: Float, pick: Float, hard: Float, vol: Float, seed: Int) {
            val p = RATE / f; val g = 10f.pow(-3 * p / (RATE * ring))
            val loss = min(0.24f, (1 - 10f.pow(-6 * p / RATE * max(0f, 1 / high - 1 / ring))) / 0.268f); val s = (1 - sqrt(1 - 4 * loss)) / 2
            val n = (p - s - 0.3f).toInt(); val rest = p - s - n; val c = (1 - rest) / (1 + rest)
            val d = FloatArray(n); val e = FloatArray(n); val r = Grain(seed); var lp = 0f; var lp2 = 0f
            // One sharp blow gives every note the same colour; the noise is the plectrum scraping past
            for (k in 0 until n) { lp += hard * ((if (k == 0) sqrt(n.toFloat()) else 0f) + 0.45f * r.next() - lp); lp2 += hard * (lp - lp2); e[k] = lp2 }
            val back = max(1, (pick * p).toInt()); var sum = 0f
            for (k in 0 until n) { d[k] = e[k] - e[(k - back + n) % n]; sum += d[k] }
            var pow = 0f; for (k in 0 until n) { d[k] -= sum / n; pow += d[k] * d[k] }
            val even = vol / sqrt(pow / n + 1e-9f) * 0.4f; for (k in 0 until n) d[k] *= even
            var i = 0; var was = 0f; var ax = 0f; var ay = 0f
            for (k in o.indices) {
                val x = d[i]; o[k] += x
                val y = ((1 - s) * x + s * was) * g; was = x
                val z = c * (y - ay) + ax; ax = y; ay = z
                d[i] = z; if (++i == n) i = 0
            }
        }
        /** What the wood or skin behind the strings adds: four pitches with their sharpness. */
        private fun body(o: FloatArray, dry: Float, wet: Float, vararg f: Float) {
            val p = Array(f.size / 2) { Peak(f[it * 2], f[it * 2 + 1]) }
            for (k in o.indices) { val x = o[k]; var y = 0f; for (q in p) y += q.run(x); o[k] = x * dry + y * wet }
        }
        fun knock(o: FloatArray, vol: Float, fall: Float, f: Float, at: Int = 0, seed: Int = 5) {
            val g = Grain(seed); val p = Peak(f, 0.8f); val d = exp(-1 / (fall * RATE)); var a = vol * 2
            for (k in at until min(o.size, at + (fall * 9 * RATE).toInt())) { o[k] += p.run(g.next()) * a * min(1f, (k - at) / 24f); a *= d }
        }
        /** A drum skin: its first pitch drops by [drop] after the blow; pairs of ratio and loudness follow, higher ones fading sooner. */
        fun skin(o: FloatArray, vol: Float, f: Float, drop: Float, fall: Float, vararg modes: Float) {
            for (m in 0 until modes.size / 2) { val r = modes[m * 2]; var ph = 0f; val d = exp(-r.pow(0.7f) / (fall * RATE)); var a = vol * modes[m * 2 + 1] * 0.6f
                for (k in o.indices) { ph += 2 * PI.toFloat() * f * r * (1 + drop * exp(-k / 1100f)) / RATE; if (ph > 6.2831855f) ph -= 6.2831855f; o[k] += sin(ph) * a * min(1f, k / 48f); a *= d; if (a < 1e-5f) break } }
        }
        fun ping(o: FloatArray, at: Int, f: Float, vol: Float, fall: Float) {
            val w = 2 * PI.toFloat() * f / RATE; val r = exp(-1 / (fall * RATE / 3)); val c = 2 * r * cos(w); var y1 = 0f; var y2 = -sin(w) * vol / r
            for (k in at until min(o.size, at + (fall * 2.4f * RATE).toInt())) { val y = c * y1 - r * r * y2; o[k] += y; y2 = y1; y1 = y }
        }
        private fun rings(o: FloatArray, vol: Float, spread: Float, seed: Int) { for (i in 0 until 46) { val u = rnd(seed * 50 + i); ping(o, (u * u * spread * RATE).toInt(), 4200f + 6800 * rnd(seed * 51 + i * 7), vol * 0.16f * (1 - u * 0.7f), 0.05f + 0.07f * rnd(i + seed)) } }
        fun clap(o: FloatArray, at: Int, vol: Float, f: Float, seed: Int) { val g = Grain(seed + 700); val a = Peak(f, 2.2f); val b = Peak(f * 2.3f, 1.6f)
            for (k in at until min(o.size, at + 2900)) { val t = (k - at).toFloat() / RATE; val n = g.next(); o[k] += (a.run(n) * 1.6f + b.run(n)) * vol * min(1f, t * 3000) * (exp(-t * 170) + 0.12f * exp(-t * 45)) } }
        /** Every stroke is as loud as the next over its first tenth of a second, and has no click where it is cut off. */
        private fun finish(o: FloatArray) { var p = 0f; for (k in 0 until 4800) p += o[k] * o[k]; val g = 0.25f / sqrt(p / 4800); for (k in o.indices) o[k] *= g * min(1f, k / 20f); val n = min(o.size / 4, 14400); for (k in 0 until n) { val u = k.toFloat() / n; o[o.size - 1 - k] *= u * u * (3 - 2 * u) } }
    }
}

/** Noise that is the same every time. */
internal class Grain(private var seed: Int) { init { seed = seed * 7919 + 12345 }
    fun next(): Float { seed = seed * 1664525 + 1013904223; return seed / 2147483648f } }
