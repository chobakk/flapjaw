package com.flapjaw.game.editor

import com.flapjaw.game.audio.RATE
import kotlin.math.*

/** In-place radix-2 complex FFT of a fixed power-of-two size. */
class Fft(val n: Int) {
    private val cos = FloatArray(n / 2) { cos(2 * PI * it / n).toFloat() }
    private val sin = FloatArray(n / 2) { sin(2 * PI * it / n).toFloat() }
    private val rev = IntArray(n) { Integer.reverse(it) ushr (32 - Integer.numberOfTrailingZeros(n)) }

    fun run(re: FloatArray, im: FloatArray) {
        for (i in 0 until n) { val j = rev[i]; if (j > i) { val a = re[i]; re[i] = re[j]; re[j] = a; val b = im[i]; im[i] = im[j]; im[j] = b } }
        var len = 2
        while (len <= n) {
            val half = len / 2; val step = n / len; var i = 0
            while (i < n) {
                for (k in 0 until half) {
                    val c = cos[k * step]; val s = sin[k * step]; val p = i + k; val q = p + half
                    val xr = re[q] * c + im[q] * s; val xi = im[q] * c - re[q] * s
                    re[q] = re[p] - xr; im[q] = im[p] - xi; re[p] += xr; im[p] += xi
                }
                i += len
            }
            len *= 2
        }
    }
}

class Cancelled : RuntimeException()

/**
 * Guesses the voices in a film's sound. Stereo: keep what sits in the middle (dialogue nearly always does). Then, for
 * both stereo and mono, take away what also sounds at similar moments elsewhere (REPET-SIM: music and noise repeat,
 * sentences don't). Works between 100 Hz and 9 kHz.
 */
object VoiceSplit {
    private const val N = 4096
    private const val HOP = 1024
    private const val LO = 9
    private const val BINS = 768
    private const val BANDS = 40
    /** Similar moments looked at per frame, and how far around it to look: about 55 s each way. */
    private const val K = 12
    private const val REACH = 2600
    // K, OVER and the centre exponent come from trying them on synthetic speech over music and noise, see DspTest
    private val OVER = System.getProperty("over", "1.5").toFloat()

    /**
     * The voices, mono, as long as [l]. (l+r)/2 minus this is the bed. With [talk], the times in ms when somebody talks, it
     * is quicker and surer; without, a first rough look has to find them. Slow; [step] gets 0..1 and may throw [Cancelled].
     */
    fun voice(l: ShortArray, r: ShortArray?, talk: List<IntRange>? = null, step: (Float) -> Unit = {}): ShortArray {
        val frames = l.size / HOP + 1
        val mix = if (r == null) l else ShortArray(l.size) { ((l[it] + r[it]) / 2).toShort() }
        val mag = Array(frames) { FloatArray(BINS) }
        val stft = Stft(l, r)
        for (f in 0 until frames) {
            if (f and 63 == 0) step(0.35f * f / frames)
            stft.load(f); val m = mag[f]
            for (b in LO until BINS) m[b] = hypot(stft.cr[b], stft.ci[b])
        }
        // Too much rather than too little here
        val speech = talk ?: SpeechFinder.find(render(stft, mag, background(mag, null) { step(0.35f + 0.2f * it) }, l.size) { step(0.55f + 0.1f * it) }, mix, 0f)
        // Learn the background from the moments without speech
        val busy = BooleanArray(frames)
        for (s in speech) for (f in (s.first.toLong() * RATE / 1000 / HOP).toInt() - 3..(s.last.toLong() * RATE / 1000 / HOP).toInt() + 3) if (f in 0 until frames) busy[f] = true
        var back = background(mag, busy) { step(0.65f + (if (AGAIN) 0.1f else 0.2f) * it) }
        // The voice itself misled the search for similar moments, so search again without it
        if (AGAIN) back = background(mag, busy, back) { step(0.75f + 0.1f * it) }
        val v = render(stft, mag, back, l.size) { step(0.85f + 0.15f * it) }
        gate(v, talk ?: SpeechFinder.find(v, mix, 0.12f))
        return v
    }
    val AGAIN = System.getProperty("again") != null

    /** Leave the sound alone where nobody talks. */
    private fun gate(v: ShortArray, speech: List<IntRange>) {
        val g = Ducker.gain(speech, 200, 150)
        for (i in v.indices) v[i] = (v[i] * (1f - g(i))).toInt().toShort()
    }

    private class Stft(val l: ShortArray, val r: ShortArray?) {
        val fft = Fft(N); val win = FloatArray(N) { (0.5 - 0.5 * cos(2 * PI * it / N)).toFloat() }
        val re = FloatArray(N); val im = FloatArray(N)
        /** Spectrum of the middle of the stereo picture (or of the mono sound). */
        val cr = FloatArray(N / 2 + 1); val ci = FloatArray(N / 2 + 1)
        fun load(f: Int) {
            val at = f * HOP - N / 2
            for (i in 0 until N) { val p = at + i; val ok = p >= 0 && p < l.size; re[i] = if (ok) l[p] * win[i] else 0f; im[i] = if (ok && r != null) r[p] * win[i] else 0f }
            fft.run(re, im)
            for (b in 1 until BINS) {
                if (r == null) { cr[b] = re[b]; ci[b] = im[b]; continue }
                // One FFT carried left as real and right as imaginary; pull them apart
                val m = N - b
                val lr = (re[b] + re[m]) / 2; val li = (im[b] - im[m]) / 2; val rr = (im[b] + im[m]) / 2; val ri = (re[m] - re[b]) / 2
                val sr = lr + rr; val si = li + ri; val dr = lr - rr; val di = li - ri
                val sum = sr * sr + si * si
                // How much of this tone sits in the middle: 1 when left and right are the same, 0 when they share nothing.
                // The square root goes easy on it, because rooms smear voices to the sides a little
                val a = if (sum < 1e-6f) 0f else 0.5f * sqrt((1 - sqrt((dr * dr + di * di) / sum)).coerceAtLeast(0f))
                cr[b] = sr * a; ci[b] = si * a
            }
        }
    }

    /** For every frame, the median spectrum of its most similar frames: what keeps coming back. [was] is an earlier answer, written over. */
    private fun background(mag: Array<FloatArray>, busy: BooleanArray?, was: Array<FloatArray>? = null, step: (Float) -> Unit): Array<FloatArray> {
        val frames = mag.size
        val edges = IntArray(BANDS + 1) { (LO * (BINS.toDouble() / LO).pow(it.toDouble() / BANDS)).toInt() + it / BANDS }
        val bands = Array(frames) { f ->
            val v = FloatArray(BANDS) { b -> var s = 0f; for (i in edges[b] until max(edges[b] + 1, edges[b + 1])) { val k = min(i, BINS - 1); s += if (was == null || !busy!![f]) mag[f][k] else min(mag[f][k], was[f][k] * OVER) }; sqrt(s) }
            var n = 0f; for (x in v) n += x * x; n = 1 / sqrt(n + 1e-9f); for (i in v.indices) v[i] *= n; v
        }
        val free = busy?.count { !it } ?: 0
        val clean = busy != null && free > K * 3
        val sim = FloatArray(frames); val pick = FloatArray(K)
        return Array(frames) { f ->
            if (f and 31 == 0) step(f.toFloat() / frames)
            val lo = max(0, f - REACH); val hi = min(frames - 1, f + REACH); val me = bands[f]
            for (g in lo..hi) { val o = bands[g]; var s = 0f; if (clean && busy!![g]) s = -1f else for (b in 0 until BANDS) s += me[b] * o[b]; sim[g] = s }
            val chosen = IntArray(K); var n = 0
            while (n < K) {
                var best = -1; var bs = 0f
                for (g in lo..hi) if (sim[g] > bs) { bs = sim[g]; best = g }
                if (best < 0) break
                chosen[n++] = best
                for (g in max(lo, best - 4)..min(hi, best + 4)) sim[g] = -1f
            }
            val w = was?.get(f) ?: FloatArray(BINS)
            for (b in LO until BINS) {
                for (i in 0 until n) { val x = mag[chosen[i]][b]; var j = i - 1; while (j >= 0 && pick[j] > x) { pick[j + 1] = pick[j]; j-- }; pick[j + 1] = x }
                w[b] = if (n == 0) 0f else pick[n / 2]
            }
            w
        }
    }

    private fun render(s: Stft, mag: Array<FloatArray>, back: Array<FloatArray>, size: Int, step: (Float) -> Unit): ShortArray {
        val res = ShortArray(size); val acc = FloatArray(N)
        val k = 1f / (N * 1.5f) // Hann squared at 3/4 overlap adds up to 1.5
        for (f in 0 until mag.size + N / HOP) {
            if (f and 63 == 0) step(min(1f, f.toFloat() / mag.size))
            if (f < mag.size) {
                s.load(f)
                java.util.Arrays.fill(s.re, 0f); java.util.Arrays.fill(s.im, 0f)
                for (b in LO until BINS) {
                    val v = mag[f][b]; if (v <= 0f) continue
                    val w = min(v, back[f][b] * OVER)
                    val e = (v - w) * (v - w); val m = e / (e + w * w + 1e-9f)
                    // conjugate in, conjugate out: inverse transform with the forward one
                    s.re[b] = s.cr[b] * m; s.im[b] = -s.ci[b] * m; s.re[N - b] = s.re[b]; s.im[N - b] = -s.im[b]
                }
                s.fft.run(s.re, s.im)
                for (i in 0 until N) acc[i] += s.re[i] * s.win[i]
            }
            val at = f * HOP - N / 2
            for (i in 0 until HOP) if (at + i in 0 until size) res[at + i] = (acc[i] * k).roundToInt().coerceIn(-32768, 32767).toShort()
            System.arraycopy(acc, HOP, acc, 0, N - HOP); java.util.Arrays.fill(acc, N - HOP, N, 0f)
        }
        return res
    }
}

/** Finds stretches of talking, in ms, in a sound that is mostly voice. */
object SpeechFinder {
    private const val STEP = RATE / 50 // 20 ms

    /** Power without the bass, per step. */
    private fun power(x: ShortArray): FloatArray { var low = 0f; return FloatArray(x.size / STEP) { i ->
        var e = 0f; for (k in i * STEP until (i + 1) * STEP) { low += (x[k] - low) * 0.03f; val h = x[k] - low; e += h * h }; e / STEP
    } }

    /**
     * [v] is what was split off from [mix]. Music alone also leaves some scraps in it, but they are a small part of the
     * whole, so a stretch counts only when the voice makes up at least [share] of the power there.
     */
    fun find(v: ShortArray, mix: ShortArray, share: Float = 0.28f): List<IntRange> {
        val n = v.size / STEP; if (n < 10) return emptyList()
        val pv = power(v); val pm = power(mix); val db = FloatArray(n) { 10 * log10(pv[it] + 1) }
        val smooth = FloatArray(n) { i -> var s = 0f; var c = 0; for (k in max(0, i - 2)..min(n - 1, i + 2)) { s += db[k]; c++ }; s / c }
        val sorted = smooth.sortedArray()
        val floor = sorted[n / 5]; val top = sorted[(n * 0.97f).toInt()]
        if (top < 30f || top - floor < 8f) return emptyList() // near silence, or nothing stands out
        val on = max(floor + (top - floor) * 0.45f, top - 22f); val off = on - 4f
        val raw = ArrayList<IntRange>(); var start = -1
        for (i in 0 until n) {
            if (start < 0 && smooth[i] > on) { start = i; while (start > 0 && smooth[start - 1] > off) start-- }
            else if (start >= 0 && smooth[i] < off) { raw += start until i; start = -1 }
        }
        if (start >= 0) raw += start until n
        val joined = ArrayList<IntRange>()
        for (s in raw) if (joined.isNotEmpty() && s.first - joined.last().last < 20) joined[joined.size - 1] = joined.last().first..s.last else joined += s
        return joined.filter { s ->
            var a = 0f; var b = 0f; for (i in s) if (i < n) { a += pv[i]; b += pm[i] }
            s.last - s.first >= 12 && a >= b * share
        }.map { max(0, it.first * 20 - 60)..min(v.size / (RATE / 1000), it.last * 20 + 100) }
    }
}

/** Smooth volume dips over stretches of time. */
object Ducker {
    /** gain(sample): 0 inside the stretches (widened by padMs), 1 outside, with rampMs slopes. Ask with rising sample numbers. */
    fun gain(quiet: List<IntRange>, padMs: Int, rampMs: Int): (Int) -> Float {
        val q = ArrayList<IntArray>()
        for (s in quiet.sortedBy { it.first }) {
            val a = (s.first - padMs) * (RATE / 1000); val b = (s.last + padMs) * (RATE / 1000)
            if (q.isNotEmpty() && a <= q.last()[1]) q.last()[1] = max(q.last()[1], b) else q += intArrayOf(a, b)
        }
        val ramp = rampMs * (RATE / 1000f); var k = 0
        return { i ->
            while (k < q.size && i > q[k][1] + ramp) k++
            var g = 1f
            for (j in k until min(q.size, k + 2)) { val d = if (i < q[j][0]) q[j][0] - i else if (i > q[j][1]) i - q[j][1] else 0; g = min(g, d / ramp) }
            g
        }
    }
}
