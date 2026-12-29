package com.flapjaw.game.audio

import kotlin.math.*

object Mixer {
    private const val VOICE = 0.11f
    private const val DUCKED = 0.5f

    /** Bed plus finished voices, ducked and limited, as long as the bed. */
    fun mix(bed: ShortArray, voices: List<ShortArray>): ShortArray {
        val frames = (bed.size + FRAME - 1) / FRAME
        val duck = BooleanArray(frames)
        val gains = voices.map { voiceGain(it, frames, duck) }
        val bedGain = FloatArray(frames + 1)
        var g = 1f
        for (f in 0..frames) { val on = f < frames && duck[f]; g += ((if (on) DUCKED else 1f) - g) * (if (on) 0.35f else 0.06f); bedGain[f] = g }

        // Summed twice, once for the peaks and once for the output, so a long clip needs no extra buffer
        val sum = FloatArray(FRAME)
        fun add(pcm: ShortArray, gain: FloatArray, f: Int) {
            val from = f * FRAME; val a = gain[f] / 32768; val d = (gain[f + 1] / 32768 - a) / FRAME
            for (i in 0 until min(FRAME, min(pcm.size, bed.size) - from)) sum[i] += pcm[from + i] * (a + d * i)
        }
        fun frame(f: Int) { sum.fill(0f); add(bed, bedGain, f); for (v in voices.indices) add(voices[v], gains[v], f) }

        val per = FRAME / LIMIT_BLOCK
        val peaks = FloatArray(frames * per)
        for (f in 0 until frames) { frame(f); for (i in sum.indices) { val b = f * per + i / LIMIT_BLOCK; peaks[b] = max(peaks[b], abs(sum[i])) } }
        val limit = limiterCurve(peaks)
        val out = ShortArray(bed.size)
        for (f in 0 until frames) {
            frame(f)
            for (i in 0 until min(FRAME, bed.size - f * FRAME)) {
                val b = f * per + i / LIMIT_BLOCK
                out[f * FRAME + i] = toShort(sum[i] * (limit[b] + (limit[b + 1] - limit[b]) * (i % LIMIT_BLOCK) / LIMIT_BLOCK))
            }
        }
        return out
    }

    /** Gain at each frame edge: brings the talking to one level and turns the room noise between lines down. Marks talking in [duck]. */
    private fun voiceGain(pcm: ShortArray, frames: Int, duck: BooleanArray): FloatArray {
        val l = Loudness(pcm)
        if (l.talk == 0f) return FloatArray(frames + 1) { 1f }
        val g = (VOICE / l.talk).coerceIn(0.2f, 40f)
        val on = BooleanArray(frames)
        for (f in l.rms.indices) if (l.rms[f] >= l.gate) for (k in max(0, f - 3)..min(frames - 1, f + 5)) { on[k] = true; duck[k] = true }
        return FloatArray(frames + 1) { if ((it < frames && on[it]) || (it > 0 && on[it - 1])) g else g * 0.25f }
    }

    /** Mouth opening 0..1 for each 20 ms of a voice. */
    fun mouth(voice: ShortArray): FloatArray {
        val l = Loudness(voice)
        val m = FloatArray(l.rms.size)
        var prev = 0f
        for (f in m.indices) {
            val v = if (l.rms[f] <= l.gate) 0f else ((l.rms[f] - l.gate) / (l.top - l.gate)).coerceIn(0f, 1f).pow(0.6f)
            prev = max(v, prev * 0.45f); if (prev < 0.05f) prev = 0f
            m[f] = prev
        }
        return m
    }
}
