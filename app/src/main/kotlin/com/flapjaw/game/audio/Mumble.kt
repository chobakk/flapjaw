package com.flapjaw.game.audio

import com.flapjaw.game.model.Role
import kotlin.math.*
import java.util.Random

object Mumble {
    /** First three resonances of the mouth for a spread of vowels, in Hz. */
    private val VOWELS = arrayOf(
        floatArrayOf(730f, 1090f, 2440f), floatArrayOf(270f, 2290f, 3010f), floatArrayOf(300f, 870f, 2240f), floatArrayOf(530f, 1840f, 2480f),
        floatArrayOf(570f, 840f, 2410f), floatArrayOf(660f, 1720f, 2410f), floatArrayOf(490f, 1350f, 1690f),
    )
    private val NOSE = floatArrayOf(250f, 1100f, 2200f)
    private val STRENGTH = floatArrayOf(1f, -0.8f, 0.5f)
    private enum class Start { VOWEL, POP, HISS, HUM }

    /** Nonsense voice on a role's cues, for parts nobody recorded. Different per seed. */
    fun voice(role: Role, lengthMs: Int, seed: Int): ShortArray {
        val out = ShortArray(msToSamples(lengthMs))
        val r = Random(seed * 31L + role.name.hashCode())
        val pitch = 95f * 2f.pow(r.nextFloat() * 1.5f); val size = 0.88f + 0.12f * log2(pitch / 95f) + r.nextFloat() * 0.12f
        for (c in role.cues) {
            val from = msToSamples(c.startMs.coerceIn(0, lengthMs)); val to = msToSamples(c.endMs.coerceIn(0, lengthMs))
            if (to - from > RATE / 20) line(r, to - from, pitch, size).forEachIndexed { i, v -> out[from + i] = toShort(v) }
        }
        return out
    }

    private fun line(r: Random, n: Int, pitch: Float, size: Float): FloatArray {
        val out = FloatArray(n); val breath = FloatArray(n); val noise = Noise(r.nextInt())
        val count = max(1, (n / (RATE * (0.15f + 0.08f * r.nextFloat()))).toInt())
        val ends = IntArray(count) { ((it + 1 + if (it < count - 1) r.nextFloat() * 0.5f - 0.25f else 0f) * n / count).toInt() }
        val asks = r.nextInt(3) == 0
        val f = FloatArray(3) { VOWELS[0][it] * size }; val a1 = FloatArray(3); val a2 = FloatArray(3); val level = FloatArray(3); val z1 = FloatArray(3); val z2 = FloatArray(3)
        var hz = pitch; var phase = 0f; var tilt = 0f; var loud = 0f; var hissPast = 0f; var from = 0
        for (s in 0 until count) {
            val to = ends[s]; val len = to - from
            val vowel = VOWELS[r.nextInt(VOWELS.size)]; val start = Start.values()[r.nextInt(4)]
            val intro = min(len / 3, msToSamples(if (start == Start.POP) 45 else 70))
            val done = s / count.toFloat()
            // the line sinks as breath runs out, or rises into a question
            val note = pitch * 2f.pow((3f + r.nextFloat() * 6f - 5f * done + if (asks && s == count - 1) 8f else 0f) / 12)
            for (i in 0 until len) {
                val opening = i < intro
                if (i % 32 == 0) for (k in 0..2) {
                    val goal = if (opening && start == Start.HUM) NOSE[k] else vowel[k] * size
                    f[k] += (goal - f[k]) * 0.035f; hz += (note - hz) * 0.004f
                    val rad = exp(-PI * (70 + 30 * k) / RATE).toFloat(); a1[k] = 2 * rad * cos(TAU * f[k] / RATE).toFloat(); a2[k] = -rad * rad
                    // a resonance this simple is louder the lower it sits
                    level[k] = STRENGTH[k] * f[k] / 500
                }
                val goal = when {
                    i > len - RATE / 25 -> 0.25f
                    !opening -> 1f
                    start == Start.HUM -> 0.45f
                    start == Start.VOWEL -> 0.8f
                    else -> 0f
                }
                loud += (goal - loud) * 0.0025f
                phase += hz * (1 + 0.012f * sin(i * 0.0008f)) / RATE; if (phase >= 1) phase -= 1
                // a throat pulse: slow opening, quick closing
                val pulse = if (phase < 0.6f) phase / 0.6f else if (phase < 0.75f) (0.75f - phase) / 0.15f else 0f
                val src = pulse - tilt; tilt = pulse
                val white = noise.next()
                var v = 0f
                for (k in 0..2) { val o = (src + white * 0.002f) * loud + a1[k] * z1[k] + a2[k] * z2[k]; z2[k] = z1[k]; z1[k] = o; v += o * level[k] }
                val burst = when {
                    !opening -> 0f
                    start == Start.POP -> if (i > intro * 2 / 3) 0.5f else 0f
                    start == Start.HISS -> 0.22f * sin(PI.toFloat() * i / intro)
                    else -> 0f
                }
                out[from + i] = v; breath[from + i] = (white - hissPast) * burst * 0.6f; hissPast = white
            }
            from = to
        }
        var e = 1e-9; for (v in out) e += v * v
        val g = (0.1 / sqrt(e / n)).toFloat(); val edge = min(n / 4, RATE / 100)
        for (i in out.indices) out[i] = 0.95f * tanh(out[i] * g + breath[i]) * min(1f, min(i, n - 1 - i).toFloat() / edge)
        return out
    }
}
