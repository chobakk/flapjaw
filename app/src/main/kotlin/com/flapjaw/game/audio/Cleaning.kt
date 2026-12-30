package com.flapjaw.game.audio

import android.os.Process
import android.util.Log
import java.io.InputStream
import kotlin.math.*

/** One moment is 10 ms; the window around it is two of them. [BINS] frequencies, 50 Hz apart. */
private const val HOP = 480
private const val WIN = 960
private const val BINS = 481
/** The first three seconds are heard twice, once only so that the network knows the room before the first word. */
private const val WARM = 300
/** How far the steady noise looks either way, in moments. */
private const val REACH = 75
/** By how many moments the steady noise of the whole take is kept, and how many such steps, 8 s, a sound must last to be noise. */
private const val HALF = 50
private const val LONG = 16
/** Works out where [REACH] twice over is still needed, so more than 151 moments; a power of two. */
private const val RING = 256
private const val HUGE = 1e30f

private val window = FloatArray(WIN) { sin(PI / 2 * sin(PI * (it + 0.5) / WIN).pow(2)).toFloat() }
/** Bands of the network: how many of the frequencies are in each. */
private val WIDTHS = intArrayOf(2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 5, 5, 7, 7, 8, 10, 12, 13, 15, 18, 20, 24, 28, 31, 37, 42, 50, 56, 67)
private fun dB(p: Float) = 10 * log10(p + 1e-14f)
private fun ramp(v: Float, a: Float, b: Float) = ((v - a) / (b - a)).coerceIn(0f, 1f)
/** The place [part] of the way up a sorted list. */
private fun FloatArray.mark(part: Double) = this[(part * (size - 1)).toInt()]

/**
 * Takes the noise and the echo of the room out of a take, and leaves in what the player did: laughs, claps, animals, notes held for long. A network that knows
 * voices does most of it ([CleanNet]), and already while the recording goes on: it starts after three seconds and catches up. What needs the
 * whole take comes at the end. The method is that of tools/clean.py, step by step.
 *
 * [raw] fills up while this runs, see [heard]; the take is its [n] samples from [from] on, silence where there are none.
 */
internal class Cleaning(private val raw: ShortArray, private val from: Int, private val n: Int, private val model: () -> InputStream) : Thread("cleaning") {
    @Volatile private var there = 0
    @Volatile private var out: ShortArray? = null
    // How far the network is, how much it did, and the nanoseconds it takes for a moment lately
    private val frames = n / HOP + 3; private val warm = min(WARM, frames - 1); private val all = warm + frames
    @Volatile private var made = 0; @Volatile private var ran = 0; @Volatile private var pace = 0f

    /** So many samples of [raw] are there. */
    fun heard(samples: Int) { there = if (samples >= raw.size) n else (samples - from).coerceIn(0, n) }

    /** The clean take, once all of it was heard; null if that fails or would take longer than [ms]. */
    fun result(ms: Long): ShortArray? {
        val end = System.nanoTime() + ms * 1_000_000
        try { while (isAlive) {
            val left = end - System.nanoTime(); val need = if (ran < 300) 0 else ((all - made) * pace).toLong() // code is slow until Android has compiled it
            if (left <= 0 || need > left) { Log.w("flapjaw", "too slow to clean: ${need / 1_000_000} ms to go"); break }
            join(min(100, left / 1_000_000 + 1))
        } } finally { interrupt() }
        return out
    }

    override fun run() {
        try {
            Process.setThreadPriority(Process.THREAD_PRIORITY_LESS_FAVORABLE) // not "background": Android gives that only the slowest cores
            if (n >= WIN) out = voice(FloatArray(n)).clean()
        } catch (e: InterruptedException) { // nobody wants it any more
        } catch (e: Throwable) { Log.w("flapjaw", "cleaning", e) } // memory above all; the plain take will do
    }

    private fun at(i: Int) = if (i in 0 until n && i + from in raw.indices) raw[i + from] / 32768f else 0f

    // ---- the network's part ----
    /** The ten loudest 20 ms so far and the next, falling; the last one that counts is the loudness of the take. */
    private val top = FloatArray(11); private var measured = 0
    private fun loudest(): Float {
        while ((measured + 1) * WIN <= there) { var s = 0.0; for (i in measured * WIN until (measured + 1) * WIN) { val v = at(i).toDouble(); s += v * v }
            var v = sqrt(s / WIN).toFloat(); for (k in top.indices) if (v > top[k]) { val w = top[k]; top[k] = v; v = w }; measured++ }
        return top[min(10, measured / 10)]
    }

    /** Fills [y] with what the network leaves of the take, louder than that was, because it takes quiet voices for noise. */
    private fun voice(y: FloatArray): Room {
        val net = CleanNet(model()); val fft = Fft960(); val b = CleanNet.BLOCK; val low = CleanNet.LOW; val bands = CleanNet.BANDS
        // The last moments, by number. The network's first [warm] ones are 1..warm of the take, then it begins again
        val re = Array(32) { FloatArray(BINS) }; val im = Array(32) { FloatArray(BINS) }; fun frame(d: Int) = if (d < warm) d + 1 else d - warm
        val loud = FloatArray((b + 2) * bands); val part = Array(2) { FloatArray((b + 2) * low) }; val meanE = FloatArray(bands); val meanU = FloatArray(low)
        val gains = FloatArray(b * bands); val taps = FloatArray(b * low * 2 * CleanNet.TAPS); val a = FloatArray(WIN); val c = FloatArray(WIN)
        var lift = 0f; lateinit var room: Room; var d = 0; var loaded = 0
        while (d < all) {
            val t = min(b, all - d); val need = (d until min(all, d + t + 2)).maxOf { min(n, (frame(it) + 1) * HOP) }
            while (there < need) sleep(30)
            goOn(); val now = loudest(); val began = System.nanoTime()
            // Steps of 12 dB until the loud words are near the top; with less, a line whispered before a shout is gone. The first guess is mostly the quiet
            // before the first line. Once it gets too loud everything starts again, but for one step too much only if the recording leaves the time, and
            // never when it would get too late: heard too loud a take still comes out much better than not at all
            val left = (n - there) * (1e9f / RATE)
            if (lift == 0f || lift > 1f && now * lift >= (if (d * pace < left) 1f else if (ran < 300 || all * pace < left + 1e10f) 4f else HUGE)) {
                lift = 1f; while (lift < 256f && now * lift < 0.2511886f) lift *= 4f
                d = 0; loaded = 0; net.reset(); y.fill(0f); loud.fill(0f); part.forEach { it.fill(0f) }
                for (i in 0 until bands) meanE[i] = -60 - 30f * i / (bands - 1); for (i in 0 until low) meanU[i] = 0.001f - 0.0009f * i / (low - 1)
                made = 0; room = Room(y, lift); continue
            }
            // What the network hears runs two moments ahead of what it answers for
            while (loaded < min(all, d + t + 2)) {
                val r = re[loaded and 31]; val m = im[loaded and 31]; val s = (frame(loaded) - 1) * HOP; val at = loaded - d
                for (i in 0 until WIN) { a[i] = at(s + i) * lift * window[i]; c[i] = 0f }; fft.run(a, c)
                for (f in 0 until BINS) { r[f] = a[f] / WIN; m[f] = c[f] / WIN }
                var f = 0; for (k in 0 until bands) { var p = 0f; repeat(WIDTHS[k]) { p += r[f] * r[f] + m[f] * m[f]; f++ }
                    val e = 10 * log10(p / WIDTHS[k] + 1e-10f); meanE[k] = 0.99f * meanE[k] + 0.01f * e; loud[at * bands + k] = (e - meanE[k]) / 40 }
                for (k in 0 until low) { meanU[k] = 0.99f * meanU[k] + 0.01f * sqrt(r[k] * r[k] + m[k] * m[k]); val q = 1 / sqrt(meanU[k]); part[0][at * low + k] = r[k] * q; part[1][at * low + k] = m[k] * q }
                loaded++
            }
            for (k in loaded - d until t + 2) { loud.fill(0f, k * bands, (k + 1) * bands); part.forEach { it.fill(0f, k * low, (k + 1) * low) } }
            net.run(t, loud.copyOfRange(2 * bands, (t + 2) * bands), Array(2) { part[it].copyOfRange(2 * low, (t + 2) * low) }, gains, taps)
            for (j in 0 until t) if (d + j >= warm) {
                val r = re[d + j and 31]; val m = im[d + j and 31]; var f = 0; for (k in 0 until bands) { val g = gains[j * bands + k]; repeat(WIDTHS[k]) { a[f] = r[f] * g; c[f] = m[f] * g; f++ } }
                for (k in 0 until low) { var x = 0f; var z = 0f
                    for (h in 0 until CleanNet.TAPS) { val o = d + j - 2 + h; if (o >= all) break; val p = re[o and 31][k]; val q = im[o and 31][k]; val w = ((j * low + k) * CleanNet.TAPS + h) * 2; x += p * taps[w] - q * taps[w + 1]; z += p * taps[w + 1] + q * taps[w] }
                    a[k] = x; c[k] = z }
                fft.back(a, c); val s = (d + j - warm - 1) * HOP; for (i in max(0, -s) until min(WIN, n - s)) y[s + i] += a[i] * window[i]
            }
            if (t == b) { System.arraycopy(loud, b * bands, loud, 0, 2 * bands); part.forEach { System.arraycopy(it, b * low, it, 0, 2 * low) } }
            d += t; made = d; room.follow(d - warm - 1); ran += t; val took = (System.nanoTime() - began).toFloat() / t; pace = if (ran <= b) took else 0.95f * pace + 0.05f * took
        }
        return room
    }

    // ---- the rest, with the whole take ----
    /** [y]: what the network made of the take times [lift]. */
    private inner class Room(private val y: FloatArray, private val lift: Float) {
        private val fft = Fft960(); private val a = FloatArray(WIN); private val c = FloatArray(WIN)
        private fun ring() = Array(RING) { FloatArray(BINS) }
        /** Spectra of the take and of [y], power of the first, least and mean power around, by moment. */
        private val sr = ring(); private val si = ring(); private val yr = ring(); private val yi = ring(); private val pow = ring(); private val least = ring(); private val low = ring()
        /** Loudness of the take without its steady noise, and of what the network left, in moments; and of eight bands, for the echo. */
        private val whole = FloatArray(frames); private val left = FloatArray(frames); private val falls = Array(8) { FloatArray(frames) }
        /** The steady noise by [HALF] moments; after [lasting] the most it can be. */
        private val calm = Array((frames + HALF - 1) / HALF) { FloatArray(BINS) }; private var known = false

        /** Both spectra at once: two real sounds fit into one complex one. */
        private fun spectra(t: Int) {
            val s = (t - 1) * HOP; val k = t and RING - 1; for (i in 0 until WIN) { a[i] = at(s + i) * lift * window[i]; c[i] = if (s + i in 0 until n) y[s + i] * window[i] else 0f }; fft.run(a, c)
            val sr = sr[k]; val si = si[k]; val yr = yr[k]; val yi = yi[k]; val p = pow[k]; val h = 0.5f / WIN
            for (f in 0 until BINS) { val g = if (f == 0) 0 else WIN - f; sr[f] = (a[f] + a[g]) * h; si[f] = (c[f] - c[g]) * h; yr[f] = (c[f] + c[g]) * h; yi[f] = (a[g] - a[f]) * h; p[f] = sr[f] * sr[f] + si[f] * si[f] + 1e-16f }
        }

        /**
         * Goes through the take with the gain that takes out steady noise only, so whatever happens suddenly stays: the noise is 1.9 times the least
         * power within 0.75 s, averaged over as long; the gain is Ephraim and Malah's log-MMSE. [each] gets the moment and the gains, a second and a
         * half later than the spectra are read. One at a time: they share the memory above.
         */
        private inner class Steady(private val each: (Int, FloatArray) -> Unit) {
            // Only moments that lie wholly in the take count as noise
            private val end = max(2, min(frames, n / HOP)); private val span = 2 * REACH + 1; private var h = 0
            private val soft = FloatArray(BINS); private val since = FloatArray(BINS); private val total = DoubleArray(BINS)
            private val g = FloatArray(BINS) { 1f }; private val was = FloatArray(BINS) { 1f }; private val out = FloatArray(BINS)
            private fun count(t: Int, by: Int) { val m = low[t and RING - 1]; for (f in 0 until BINS) total[f] += by * m[f].toDouble() }
            /** Reads the spectra of the moments before [to]; without it, all, and gives the rest of the gains. */
            fun go(to: Int = frames + 2 * REACH) { while (h < to) { goOn(); step(); h++ } }
            private fun step() {
                if (h < frames) { spectra(h); val p = pow[h and RING - 1]; val o = if (h == 0) 0f else 0.85f; for (f in 0 until BINS) soft[f] = o * soft[f] + (1 - o) * p[f] }
                // Least of the last [span] moments: up to the last border of [span], backwards, and since then
                val i = h % span; val z = least[h and RING - 1]; if (h in 1 until end) System.arraycopy(soft, 0, z, 0, BINS) else z.fill(HUGE)
                if (i == 0) System.arraycopy(z, 0, since, 0, BINS) else for (f in 0 until BINS) since[f] = min(since[f], z[f])
                if (i == span - 1) for (k in h - 1 downTo h - i) { val u = least[k and RING - 1]; val v = least[k + 1 and RING - 1]; for (f in 0 until BINS) u[f] = min(u[f], v[f]) }
                val m = h - REACH
                if (m in 1 until frames) { val to = low[m and RING - 1]
                    if (m >= end) System.arraycopy(low[m - 1 and RING - 1], 0, to, 0, BINS) else if (m < REACH) System.arraycopy(since, 0, to, 0, BINS)
                    else { val o = least[m - REACH and RING - 1]; for (f in 0 until BINS) to[f] = min(since[f], o[f]) }
                    if (m == 1) { System.arraycopy(to, 0, low[0], 0, BINS); count(0, 1) }; count(m, 1) }
                val t = m - REACH; if (t < 0) return
                if (t > REACH) count(t - REACH - 1, -1)
                val k = 1.9 / (min(frames, t + REACH + 1) - max(0, t - REACH)); val p = pow[t and RING - 1]; val most = calm[t / HALF]
                for (f in 0 until BINS) {
                    var noise = max((total[f] * k).toFloat(), 1e-16f); if (known) noise = min(noise, most[f]) else if (t % HALF == 0) most[f] = noise
                    val now = min(p[f] / noise, 1000f); val x = max(0.98f * g[f] * g[f] * was[f] + 0.02f * max(now - 1, 0f), 0.0031622776f); val w = x / (1 + x)
                    g[f] = min(w * bend(w * now), 1f); was[f] = now; out[f] = max(g[f], 0.12589254f)
                }
                each(t, out)
            }
        }

        /** The same with the echo's gain: what of now is still the sound of 50 ms ago. [much] of it, 0..1, in a room that rings for [seconds]. */
        private fun both(seconds: Float, much: Float, each: (Int, FloatArray, FloatArray) -> Unit): Steady {
            val d = 0.6f * 10f.pow(-0.3f / min(1f, 1.45f * seconds)); val q = FloatArray(BINS); val e = FloatArray(BINS) { 1f }
            return Steady { t, g ->
                if (much > 0 && t >= 5) { val old = pow[t - 5 and RING - 1]; val p = pow[t and RING - 1]; val o = if (t == 5) 0f else 0.6f
                    for (f in 0 until BINS) { q[f] = o * q[f] + (1 - o) * old[f]; e[f] = 1 - much + much * max(1 - sqrt(min(d * q[f] / p[f], 1f)), 0.63095734f) } }
                each(t, g, e)
            }
        }

        private fun listen(seconds: Float, much: Float) = both(seconds, much) { t, g, e -> val k = t and RING - 1; val r = yr[k]; val m = yi[k]; val p = pow[k]
            if (!known) for (b in 0 until 8) { var s = 0f; for (f in 8 + 24 * b until 32 + 24 * b) s += p[f] * g[f] * g[f]; falls[b][t] = dB(s) }
            var x = 0f; var z = 0f; for (f in 4..240) { val w = e[f] * e[f]; x += (p[f] - 1e-16f) * g[f] * g[f] * w; z += (r[f] * r[f] + m[f] * m[f]) * w }; whole[t] = dB(x); left[t] = dB(z) }

        private val first = listen(0.1f, 0f)
        /** The first [t] moments of what the network made are there: some work that need not wait for the end. */
        fun follow(t: Int) = first.go(t)

        /** Where the sound falls by itself, evenly, it is the room that rings. Its seconds, and how many falls say so. */
        private fun ringing(): Pair<Float, Int> {
            val all = ArrayList<Float>()
            for (e in falls) { val s = e.sortedArray(); val high = s.mark(0.95) - 25; val floor = s.mark(0.05) + 6
                for (t in 3 until frames - 8) { if (e[t] <= high || e[t + 7] <= floor || e[t] - e[t + 7] <= 4 || (1..7).any { e[t + it] - e[t + it - 1] >= 1 }) continue
                    var mean = 0f; var k = 0f; for (i in 0..7) { mean += e[t + i] / 8; k += e[t + i] * (i - 3.5f) / 42 }
                    var off = 0f; for (i in 0..7) { val v = e[t + i] - mean - k * (i - 3.5f); off += v * v / 8 }; if (off < 2.25f) all += k } }
            return if (all.isEmpty()) 0.1f to 0 else -0.6f / all.toFloatArray().apply { sort() }.mark(0.1) to all.size
        }

        /** What sounds for less than eight seconds is the player holding a note, no noise: that is at most 6 dB over what stays for so long. */
        private fun lasting() {
            val n = calm.size; val w = min(LONG, n - 1); val e = FloatArray(n - w)
            for (f in 0 until BINS) { for (i in e.indices) { var v = HUGE; for (k in i..i + w) v = min(v, calm[k][f]); e[i] = v }
                for (i in 0 until n) { var v = 0f; for (k in max(0, i - w)..min(i, e.size - 1)) v = max(v, e[k]); calm[i][f] = 4 * v } }
            known = true
        }

        /** By how many dB the network turned down the loud moments within half a second, at most 6, the loudest counting most; [left] gets that back. */
        private fun makeup(top: Float, ground: Float): FloatArray {
            val a = DoubleArray(frames + 1); val b = DoubleArray(frames + 1)
            for (t in 0 until frames) { val v = whole[t]; val w = 10.0.pow((v - top) / 10.0) * ramp(v - top, -20f, -12f) * ramp(v - ground, 20f, 30f); a[t + 1] = a[t] + w * (v - left[t]).coerceIn(0f, 6f); b[t + 1] = b[t] + w }
            return FloatArray(frames) { t -> val i = max(0, t - 50); val k = min(frames, t + 51); ((a[k] - a[i]) / max(b[k] - b[i], 1e-9)).toFloat().also { left[t] += it } }
        }

        /** How much of the take comes back in each moment, 0..1: where it is loud and near and yet the network took it, it was the player. */
        private fun back(much: Float, top: Float, ground: Float): FloatArray {
            val p = FloatArray(frames) { val v = whole[it]; ramp(v - top, -20 + 8 * much, -12 + 6 * much) * ramp(v - ground, 20f, 30f) * ramp(v - left[it], 5f, 10f) }
            val wide = FloatArray(frames) { t -> var m = 0f; for (i in max(0, t - 3)..min(frames - 1, t + 3)) m = max(m, p[i]); m }
            return FloatArray(frames) { t -> val r = max(0, t - 2)..min(frames - 1, t + 2); var m = 0f; for (i in r) m += wide[i]; m / (r.last - r.first + 1) }
        }

        fun clean(): ShortArray {
            first.go(); val (seconds, sure) = ringing(); val much = ramp(seconds, 0.19f, 0.24f) * ramp(sure.toFloat(), 60f, 120f); lasting(); listen(seconds, much).go()
            val s = whole.sortedArray(); val top = s[frames - 1 - min(10, frames / 10)]; val ground = s.mark(0.15); val up = makeup(top, ground); val p = back(much, top, ground); val out = ShortArray(n); val tail = FloatArray(HOP)
            both(seconds, much) { t, g, e -> val k = t and RING - 1; val s = (t - 1) * HOP; val u = p[t]; val o = (1 - u) * 10f.pow(up[t] / 20)
                for (f in 0 until BINS) { val w = u * g[f]; a[f] = e[f] * (w * sr[k][f] + o * yr[k][f]); c[f] = e[f] * (w * si[k][f] + o * yi[k][f]) }; fft.back(a, c)
                for (i in 0 until HOP) { if (s + i in 0 until n) out[s + i] = toShort((tail[i] + a[i] * window[i]) / lift); tail[i] = a[HOP + i] * window[HOP + i] } }.go()
            return out
        }
    }
}

/** exp(E1(v) / 2), where E1 is the exponential integral, from a table with 64 steps for each doubling of v. */
private const val STEP = 17
private val bendFrom = 1e-6f.toRawBits() ushr STEP
private val bends = FloatArray((1100f.toRawBits() ushr STEP) - bendFrom + 2) { val v = Float.fromBits(bendFrom + it shl STEP).toDouble()
    // Abramowitz and Stegun 5.1.53 and 5.1.56
    val e = if (v <= 1) -ln(v) - .57721566 + v * (.99999193 + v * (-.24991055 + v * (.05519968 + v * (-.00976004 + v * .00107857))))
        else exp(-v) / v * (.2677737343 + v * (8.6347608925 + v * (18.0590169730 + v * (8.5733287401 + v)))) / (3.9584969228 + v * (21.0996530827 + v * (25.6329561486 + v * (9.5733223454 + v))))
    exp(e / 2).toFloat() }
private fun bend(v: Float): Float { val b = max(v, 1e-6f).toRawBits(); val i = (b ushr STEP) - bendFrom; val x = bends[i]; return x + (bends[i + 1] - x) * ((b and (1 shl STEP) - 1) * (1f / (1 shl STEP))) }

/** Fourier transform of 960 numbers, 4 * 4 * 4 * 5 * 3; editor/Dsp.kt's needs a power of two. */
internal class Fft960 {
    private val n = 960; private val cos = FloatArray(n) { cos(2 * PI * it / n).toFloat() }; private val sin = FloatArray(n) { -sin(2 * PI * it / n).toFloat() }
    private var r = FloatArray(n); private var m = FloatArray(n)

    fun run(re: FloatArray, im: FloatArray) {
        var x = re; var y = im; var u = r; var v = m; var len = n; var s = 1
        for (p in intArrayOf(4, 4, 4, 5, 3)) {
            val k = len / p; if (p == 4) four(x, y, u, v, k, s) else few(x, y, u, v, k, s, p)
            var h = x; x = u; u = h; h = y; y = v; v = h; len = k; s *= p
        }
        // An odd number of passes ends in the spare arrays
        System.arraycopy(x, 0, re, 0, n); System.arraycopy(y, 0, im, 0, n)
    }

    /** The sound of a spectrum of which only the first half is there, because sound is real; comes in [re], [im] is used up. */
    fun back(re: FloatArray, im: FloatArray) {
        im[0] = 0f; im[n / 2] = 0f; for (f in 1 until n / 2) { re[n - f] = re[f]; im[n - f] = -im[f] }
        run(im, re)
    }

    private fun four(x: FloatArray, y: FloatArray, u: FloatArray, v: FloatArray, k: Int, s: Int) {
        for (q in 0 until k) { val c1 = cos[q * s]; val s1 = sin[q * s]; val c2 = cos[2 * q * s]; val s2 = sin[2 * q * s]; val c3 = cos[3 * q * s]; val s3 = sin[3 * q * s]
            val a = q * s; val b = a + k * s; val c = b + k * s; val d = c + k * s; val o = 4 * q * s
            for (i in 0 until s) {
                val pr = x[a + i] + x[c + i]; val pi = y[a + i] + y[c + i]; val qr = x[a + i] - x[c + i]; val qi = y[a + i] - y[c + i]
                val tr = x[b + i] + x[d + i]; val ti = y[b + i] + y[d + i]; val wr = y[b + i] - y[d + i]; val wi = x[d + i] - x[b + i]
                u[o + i] = pr + tr; v[o + i] = pi + ti
                var g = qr + wr; var h = qi + wi; u[o + s + i] = g * c1 - h * s1; v[o + s + i] = g * s1 + h * c1
                g = pr - tr; h = pi - ti; u[o + 2 * s + i] = g * c2 - h * s2; v[o + 2 * s + i] = g * s2 + h * c2
                g = qr - wr; h = qi - wi; u[o + 3 * s + i] = g * c3 - h * s3; v[o + 3 * s + i] = g * s3 + h * c3
            } }
    }
    /** The same for any [p], straight from the definition. */
    private fun few(x: FloatArray, y: FloatArray, u: FloatArray, v: FloatArray, k: Int, s: Int, p: Int) {
        for (q in 0 until k) for (o in 0 until p) { val to = (p * q + o) * s; u.fill(0f, to, to + s); v.fill(0f, to, to + s)
            for (j in 0 until p) { val w = (j * o * (n / p) + q * o * s) % n; val c = cos[w]; val z = sin[w]; val a = (q + j * k) * s
                for (i in 0 until s) { val g = x[a + i]; val h = y[a + i]; u[to + i] += g * c - h * z; v[to + i] += g * z + h * c } } }
    }
}
