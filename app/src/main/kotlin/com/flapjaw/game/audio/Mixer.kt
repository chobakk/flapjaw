package com.flapjaw.game.audio

import kotlin.math.*

object Mixer {
    internal const val VOICE = 0.11f
    private const val DUCKED = 0.5f

    /** Bed plus finished voices, ducked and limited, as long as the bed. */
    fun mix(bed: ShortArray, voices: List<ShortArray>, talk: Float? = null): ShortArray = mix(bed.size, voices.asSequence(), talk) { bed }

    /**
     * The same for [size] samples, asking for one voice at a time and for the bed last. A long clip with several voices
     * must fit in 256 MB, so nothing here may keep a voice. [talk]: how loud the talking is, where a voice is only a piece of a longer one.
     */
    fun mix(size: Int, voices: Sequence<ShortArray>, talk: Float? = null, bed: () -> ShortArray): ShortArray {
        val frames = (size + FRAME - 1) / FRAME
        val duck = BooleanArray(frames)
        val sum = FloatArray(size)
        voices.forEach { add(it, voiceGain(it, frames, duck, talk), sum) }
        val bedGain = FloatArray(frames + 1)
        var g = 1f
        for (f in 0..frames) { val on = f < frames && duck[f]; g += ((if (on) DUCKED else 1f) - g) * (if (on) 0.35f else 0.06f); bedGain[f] = g }
        add(bed(), bedGain, sum)

        val peaks = FloatArray(frames * (FRAME / LIMIT_BLOCK))
        for (i in sum.indices) { val b = i / LIMIT_BLOCK; peaks[b] = max(peaks[b], abs(sum[i])) }
        val limit = limiterCurve(peaks)
        return ShortArray(size) { val b = it / LIMIT_BLOCK; toShort(sum[it] * (limit[b] + (limit[b + 1] - limit[b]) * (it % LIMIT_BLOCK) / LIMIT_BLOCK)) }
    }

    private fun add(pcm: ShortArray, gain: FloatArray, sum: FloatArray) {
        for (f in 0 until gain.size - 1) { goOn()
            val from = f * FRAME; val a = gain[f] / 32768; val d = (gain[f + 1] / 32768 - a) / FRAME
            for (i in 0 until min(FRAME, min(pcm.size, sum.size) - from)) sum[from + i] += pcm[from + i] * (a + d * i)
        }
    }

    /** Gain at each frame edge: brings the talking to one level and turns the room noise between lines down. Marks talking in [duck]. */
    private fun voiceGain(pcm: ShortArray, frames: Int, duck: BooleanArray, of: Float?): FloatArray {
        val l = Loudness(pcm)
        val talk = of ?: l.talk; if (talk == 0f) return FloatArray(frames + 1) { 1f }
        val g = (VOICE / talk).coerceIn(0.2f, 40f)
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
