package com.flapjaw.game.audio

import com.flapjaw.game.model.Cue
import kotlin.math.*

/**
 * How well a take sat on the film's line: [score] 0..100. [late]: ms the lines began too late on average, below 0 too early.
 * [hits]: the beginnings and ends of lines, in ms, that were met.
 */
class Timing(val score: Int, val late: Int, val hits: List<Int>) {
    companion object {
        /** Half a second in steps of 20 ms: how far around the beginning and the end of a line somebody's voice counts. */
        private const val REACH = 25
        private const val TALK = 0.1f

        /**
         * Only time counts. Each beginning and each end should have silence before and talking after it, or the other way round; between
         * them the player should talk and pause where the film does, and get louder and softer with it. The second only counts as far as
         * the first is right, so that a hum through everything earns nothing. Everything is tried up to 120 ms earlier and later, because
         * phones are that far off. [film] is the wave of the role, null or flat when nobody knows it: then beginnings and ends are all there is.
         * [take] is the whole recording, before the microphone's pauses are cut out: a voice that never stops can't be told from a good one after that.
         */
        fun of(film: FloatArray?, cues: List<Cue>, take: ShortArray): Timing {
            // In a video of one's own some lines can have a voice and others none, or only crumbs of one: there the whole line counts
            val size = max(film?.size ?: 0, (cues.maxOfOrNull { it.endMs } ?: 0) / 20); val film = film?.copyOf(size) ?: FloatArray(size); val mute = BooleanArray(size)
            for (q in cues) { val a = q.startMs / 20; val b = q.endMs / 20; if (a < b && (a until b).count { film[it] > TALK } <= (b - a) / 8) { film.fill(1f, a, b); mute.fill(true, a, b) } }
            val lines = ArrayList<IntArray>()
            for (q in cues.sortedBy { it.startMs }) { val a = q.startMs / 20; val b = q.endMs / 20
                val from = (a until b).firstOrNull { film[it] > TALK } ?: a; val to = (b - 1 downTo a).firstOrNull { film[it] > TALK }?.plus(1) ?: b
                val last = lines.lastOrNull(); if (last != null && from - last[1] < 15) last[1] = max(last[1], to) else if (to > from) lines += intArrayOf(from, to) }
            val mine = heard(take, lines); if (lines.isEmpty() || mine.none { it > TALK }) return Timing(0, 0, emptyList())
            val known = lines.any { (a, b) -> (a until b).any { !mute[it] && film[it] > TALK } }
            val on = talk(mine, 15); val fine = talk(mine, 10); val soft = soften(mine); val whole = talk(film, 15); val lead = talk(film, 10); val tune = soften(film)

            var top = -1f; var hits = emptyList<Int>(); var late = 0f
            for (lag in intArrayOf(0, 1, -1, 2, -2, 3, -3, 4, -4, 5, -5, 6, -6)) {
                val met = ArrayList<Int>(); var edges = 0f; var talked = 0; var talks = 0; var hushed = 0; var hushes = 0; var xy = 0f; var xx = 0f; var yy = 0f; var slip = 0f
                lines.forEachIndexed { k, (a, b) ->
                    // Half of the pause to one's own next line belongs to that one. Where the film pauses right after its first word, the player may, too
                    fun edge(at: Int, step: Int, room: Int): Float { var i = 0; var o = 0; var inside = 0
                        for (n in 0 until min(REACH, (b - a + 1) / 2)) if (whole[at + step * n]) { inside++; if (on.getOrNull(at + lag + step * n) != true) i++ }
                        for (n in 1..room) if (on.getOrNull(at + lag - step * n) == true) o++
                        // 60 ms are forgiven, also in a line of one word, where they weigh more
                        val share = REACH.toFloat() / max(1, inside); val miss = i * share; val extra = o * REACH.toFloat() / room; val good = if (i == 0 || i < inside) (1 - (miss + extra - 3 * share) / 20).coerceIn(0f, 1f) else 0f
                        if (step > 0 && i < inside) slip += miss - extra; if (good > 0.6f) met += (if (step > 0) at else at + 1) * 20
                        return good }
                    edges += edge(a, 1, if (k == 0) REACH else min(REACH, (a - lines[k - 1][1]) / 2)) + edge(b - 1, -1, if (k == lines.size - 1) REACH else min(REACH, (lines[k + 1][0] - b) / 2))
                    val heard = (a until b).filter { !mute[it] }
                    if (heard.isNotEmpty()) { val his = { i: Int -> tune[i] }; val own = { i: Int -> soft.getOrElse(i + lag) { 0f } }
                        var x = 0f; var y = 0f; for (i in heard) { x += his(i); y += own(i) }; x /= heard.size; y /= heard.size
                        for (i in heard) { val p = his(i) - x; val q = own(i) - y; xy += p * q; xx += p * p; yy += q * q
                            val talking = fine.getOrNull(i + lag) == true; if (lead[i]) { talks++; if (talking) talked++ } else { hushes++; if (!talking) hushed++ } } }
                }
                edges /= 2 * lines.size
                // A film that hardly pauses can't ask for it
                val ask = min(1f, hushes / max(1f, (talks + hushes) * 0.08f)); val flat = yy < 0.001f * (talks + hushes)
                val pauses = ((talked.toFloat() / max(1, talks) - 0.6f) / 0.35f).coerceIn(0f, 1f) * (1 - ask + ask * hushed / max(1, hushes)); val rises = if (flat) 0f else max(0f, xy / sqrt(xx * yy + 1e-9f))
                val v = edges * if (known) 0.5f + 0.5f * (0.65f * pauses + 0.35f * rises) else 0.83f
                if (lag == 0) late = slip * 20 / lines.size
                if (v > top + 1e-4f) { top = v; hits = met }
            }
            return Timing(((top - 0.05f) / 0.77f * 100).roundToInt().coerceIn(0, 100), late.toInt(), hits)
        }

        /**
         * How loud the player is around the lines, 0..1. The rest is left out before it is measured: somebody laughing in between must not make
         * the lines sound soft. Unlike Mixer.mouth it needs the voice to stand out from the room by 3 dB and a half, which a loud party asks for.
         */
        private fun heard(take: ShortArray, lines: List<IntArray>): FloatArray {
            val out = FloatArray((take.size + FRAME - 1) / FRAME); val near = out.indices.filter { f -> lines.any { (a, b) -> f in a - REACH - 6 until b + REACH + 6 } }
            val part = ShortArray(near.size * FRAME); near.forEachIndexed { n, f -> take.copyInto(part, n * FRAME, f * FRAME, min(take.size, (f + 1) * FRAME)) }
            val l = Loudness(part); if (l.talk == 0f) return out
            // The room is what is heard beside the lines: a long line sung without a breath leaves too little silence among the rest
            val room = near.indices.filter { n -> lines.none { (a, b) -> near[n] in a until b } }.ifEmpty { near.indices.toList() }.map { l.rms[it] }.sorted()
            val floor = max(l.gate, 1.5f * room[room.size / 10])
            if (floor < l.top) l.rms.forEachIndexed { n, v -> out[near[n]] = ((v - floor) / (l.top - floor)).coerceIn(0f, 1f).pow(0.6f) }
            return out
        }

        /** Where somebody talks. Pauses under [gap] steps belong to the talking, and a short click is none. */
        private fun talk(wave: FloatArray, gap: Int): BooleanArray {
            val on = BooleanArray(wave.size) { wave[it] > TALK }
            for (what in booleanArrayOf(true, false)) { var i = 0
                while (i < on.size) { var j = i; while (j < on.size && on[j] == on[i]) j++
                    if (on[i] == what && if (what) j - i < 4 else j - i < gap && i > 0 && j < on.size) on.fill(!what, i, j)
                    i = j } }
            return on
        }

        /** Rises and falls of a third of a second and more; syllables are gone. */
        private fun soften(wave: FloatArray): FloatArray { val w = FloatArray(21) { (0.5 - 0.5 * cos(TAU * (it + 1) / 22)).toFloat() / 11 }
            return FloatArray(wave.size) { i -> var s = 0f; for (k in w.indices) s += w[k] * wave.getOrElse(i + k - 10) { 0f }; s } }
    }
}
