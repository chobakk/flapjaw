package com.flapjaw.game.editor

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import java.nio.FloatBuffer
import java.nio.LongBuffer
import kotlin.math.*

/**
 * Speech cut into pieces of about 0.2 s, each with a print of the voice in it, in order. Times are in steps of 10 ms. No
 * piece reaches over a pause, however short, because that is where another person starts talking.
 */
class Pieces(
    val from: IntArray, val to: IntArray,
    /** Pieces with the same number follow each other without a pause. */
    val run: IntArray,
    /** The 0.6 s or less that the print is made of. */
    val lookFrom: IntArray, val lookTo: IntArray,
    val print: Array<FloatArray>,
) {
    val size get() = from.size
    val sec = DoubleArray(size) { (to[it] - from[it]) / 100.0 }
    fun starts(i: Int) = i == 0 || run[i] != run[i - 1]
    fun seconds(g: List<Int>) = g.sumOf { sec[it] }
    /** The sum of the prints of [g], the longer ones count more. */
    fun middle(g: List<Int>): DoubleArray { val m = DoubleArray(print[0].size); for (i in g) { val p = print[i]; val w = sec[i]; for (k in m.indices) m[k] += p[k] * w }; return m }
}

internal fun DoubleArray.unit(): DoubleArray { var s = 0.0; for (v in this) s += v * v; s = 1 / max(sqrt(s), 1e-9); return DoubleArray(size) { this[it] * s } }
internal fun dot(a: DoubleArray, b: DoubleArray): Double { var s = 0.0; for (i in a.indices) s += a[i] * b[i]; return s }
internal fun dot(a: FloatArray, b: DoubleArray): Double { var s = 0.0; for (i in a.indices) s += a[i] * b[i]; return s }
/** Where [on] holds, as from until to. */
internal fun runs(n: Int, on: (Int) -> Boolean): List<IntArray> { val r = ArrayList<IntArray>(); var s = -1; for (i in 0..n) { val o = i < n && on(i); if (o && s < 0) s = i; if (!o && s >= 0) { r += intArrayOf(s, i); s = -1 } }; return r }

/** Listens: when somebody talks, and what the voice is like then. */
object Ear {
    private const val WIN = 60
    private const val STEP = 20
    /** Rough shares of the time. */
    private const val TALK = 0.15f
    private const val SMALL = 0.25f

    /** The pieces, and when two people talk at once. [x] is the film's sound at [NET_RATE], -1..1. Slow. */
    fun listen(small: VoiceNet, nets: Nets, x: FloatArray, step: (Float) -> Unit = {}): Pair<Pieces, List<IntRange>> {
        val none = Pieces(IntArray(0), IntArray(0), IntArray(0), IntArray(0), IntArray(0), emptyArray()) to emptyList<IntRange>()
        val n = (x.size + 159) / 160; if (x.size < NET_RATE / 2) return none
        val speech = speech(nets, x, n) { step(it * 0.03f) }; nets.drop("speech")
        val (any, two) = turns(small, x, n) { step(0.03f + it * (TALK - 0.03f)) }
        val t = pieces(stretches(speech, any)); if (t.isEmpty()) return none
        // The shortest get a little of what is around them
        val look = t.map { p -> if (p[4] - p[3] >= 30) p[3] to p[4] else max(0, min((p[3] + p[4]) / 2 - 15, n - 30)).let { it to it + 30 } }
        val a = arrayOfNulls<FloatArray>(t.size); val b = arrayOfNulls<FloatArray>(t.size)
        small.mel(x, centred = true).let { mel -> Speakers.parallel(t.size, { step(TALK + it * SMALL) }) { i -> a[i] = small.print(mel, look[i].first, min(mel.size, look[i].second)) } }
        val mel = small.mel(x, centred = true, hamming = true); val order = t.indices.sortedBy { look[it].second - look[it].first }; var at = 0
        while (at < order.size) { // those of one length together
            val len = look[order[at]].run { second - first }; var g = 1; while (g < 8 && at + g < order.size && look[order[at + g]].run { second - first } == len) g++
            step(TALK + SMALL + (1 - TALK - SMALL) * at / order.size)
            val buf = Nets.floats(g * len * VoiceNet.MELS)
            for (k in 0 until g) { val f = look[order[at + k]].first; val avg = FloatArray(VoiceNet.MELS) { m -> var s = 0f; for (i in f until f + len) s += mel[min(i, mel.size - 1)][m]; s / len }
                for (i in f until f + len) { val r = mel[min(i, mel.size - 1)]; for (m in 0 until VoiceNet.MELS) buf.put(r[m] - avg[m]) } }
            buf.rewind(); val out = nets["voice"].run(buf to longArrayOf(g.toLong(), len.toLong(), VoiceNet.MELS.toLong())); val size = out.size / g
            for (k in 0 until g) b[order[at + k]] = out.copyOfRange(k * size, (k + 1) * size)
            at += g
        }
        nets.drop("voice")
        fun one(v: FloatArray): FloatArray { var s = 0f; for (q in v) s += q * q; s = 1 / max(sqrt(s), 1e-9f); return FloatArray(v.size) { v[it] * s } }
        return Pieces(IntArray(t.size) { t[it][0] }, IntArray(t.size) { t[it][1] }, IntArray(t.size) { t[it][2] }, IntArray(t.size) { t[it][3] }, IntArray(t.size) { t[it][4] }, Array(t.size) { one(one(a[it]!!) + one(b[it]!!)) }) to
            runs(n) { two[it] > 0.6 }.filter { it[1] - it[0] >= 20 }.map { it[0]..it[1] }
    }

    /** The chance of speech every 10 ms. Heard twice, half a step apart, for finer pauses. */
    private fun speech(nets: Nets, x: FloatArray, n: Int, step: (Float) -> Unit): DoubleArray {
        val net = nets["speech"]; val sum = DoubleArray(n); val buf = Nets.floats(576); val one = FloatArray(576)
        OnnxTensor.createTensor(OrtEnvironment.getEnvironment(), LongBuffer.wrap(longArrayOf(NET_RATE.toLong())), longArrayOf()).use { rate ->
            for (off in intArrayOf(0, 256)) {
                var state = Nets.floats(256); one.fill(0f); val p = DoubleArray((x.size + off + 511) / 512)
                for (k in p.indices) {
                    if (k and 63 == 0) step((k / p.size.toFloat() + off / 256) / 2)
                    System.arraycopy(one, 512, one, 0, 64); for (i in 0 until 512) { val q = k * 512 + i - off; one[64 + i] = if (q in x.indices) x[q] else 0f }
                    buf.clear(); buf.put(one); buf.rewind()
                    val r = net.all(buf to longArrayOf(1, 576), state to longArrayOf(2, 1, 128), more = mapOf("sr" to rate)); p[k] = r[0][0].toDouble(); state = Nets.floats(256).apply { put(r[1]); rewind() }
                }
                for (i in 0 until n) sum[i] += between(p, (i * 160.0 - 256 + off) / 512) / 2
            }
        }
        return sum
    }
    private fun between(p: DoubleArray, at: Double): Double { if (at <= 0) return p[0]; val i = at.toInt(); return if (i >= p.size - 1) p.last() else p[i] + (p[i + 1] - p[i]) * (at - i) }

    /** Chances of speech and of two at once every 10 ms, the average over listens of ten seconds, one every second. */
    private fun turns(net: VoiceNet, x: FloatArray, n: Int, step: (Float) -> Unit): Pair<DoubleArray, DoubleArray> {
        val hop = NET_RATE / VoiceNet.STEP; val last = max(0, x.size - VoiceNet.WINDOW); val at = (0..last / VoiceNet.STEP step hop).toMutableList()
        if (at.last() * VoiceNet.STEP < last) at += (last + VoiceNet.STEP - 1) / VoiceNet.STEP
        val got = arrayOfNulls<Pair<FloatArray, FloatArray>>(at.size); Speakers.parallel(at.size, step) { got[it] = net.chances(x, at[it] * VoiceNet.STEP) }
        val m = at.last() + VoiceNet.WINDOW / VoiceNet.STEP + 2; val any = DoubleArray(m); val two = DoubleArray(m); val w = DoubleArray(m) { 1e-9 }
        for ((k, g) in got.withIndex()) { val f = g!!.first.size; for (i in 0 until f) { val v = min(60, min(i + 5, f - i + 4)) / 60.0; val q = at[k] + i; any[q] += v * g.first[i]; two[q] += v * g.second[i]; w[q] += v } }
        for (i in 0 until m) { any[i] /= w[i]; two[i] /= w[i] }
        fun even(v: DoubleArray) = DoubleArray(n) { between(v, (it * 160.0 - VoiceNet.FIRST) / VoiceNet.STEP) }
        return even(any) to even(two)
    }

    /** Speech between pauses, however short the pause. */
    internal fun stretches(sv: DoubleArray, any: DoubleArray): List<IntArray> {
        val on = BooleanArray(sv.size) { sv[it] + any[it] > 1 && sv[it] > 0.15 }; fun loudest(r: IntArray): Double { var m = 0.0; for (i in r[0] until r[1]) m = max(m, sv[i]); return m }
        // Where one network hears nothing at all the other's word counts
        for (r in runs(any.size) { any[it] > 0.5 }) if (r[1] - r[0] >= 30 && loudest(r) < 0.5) on.fill(true, r[0], r[1])
        val out = ArrayList<IntArray>(); val least = 8
        for (r in runs(on.size) { on[it] }) {
            val (a, b) = r; if (b - a < least) continue; val sure = loudest(r) >= 0.5; var s = a
            if (sure) for (i in a + least until b - least) if (sv[i] < 0.5 && (s == a || i - s > 12) && (max(a, i - 12) until min(b, i + 13)).all { sv[it] >= sv[i] }) { out += intArrayOf(s, i); s = i }
            out += intArrayOf(s, b)
        }
        return out
    }
    /** From, to, number of the stretch, and where the print is taken. */
    internal fun pieces(st: List<IntArray>): List<IntArray> = st.flatMapIndexed { k, (a, b) ->
        val n = if (b - a <= WIN) 1 else rint((b - a) / STEP.toDouble()).toInt(); val w = min(WIN, b - a)
        List(n) { i -> val s = a + (b - a) * i / n.toDouble(); val e = a + (b - a) * (i + 1) / n.toDouble(); val p = rint(min(max(a.toDouble(), (s + e) / 2 - w / 2.0), (b - w).toDouble())).toInt(); intArrayOf(rint(s).toInt(), rint(e).toInt(), k, p, p + w) }
    }
    private fun rint(v: Double) = Math.rint(v)
}

/**
 * Tells the people in [t] apart by their voices. The numbers in here were chosen on 18 free scenes and one film scene with known speakers.
 * What counts are log odds: how much likelier it is that two groups of pieces are one person than that they are two.
 */
class Sort(val t: Pieces) {
    /** How alike two people's prints are in this recording, and one person's when long. */
    private var other = OTHER; private var top = TOP
    init { if (t.size > 0) levels() }

    fun odds(like: Double, sec1: Double, sec2: Double): Double { val a = g(sec1) * g(sec2); return SLOPE * (like - (other + max(top * a, other + 0.05)) / 2 + 0.05 - 0.1 * a) }
    fun odds(a: List<Int>, b: List<Int>) = odds(dot(t.middle(a).unit(), t.middle(b).unit()), t.seconds(a), t.seconds(b))
    /** Extra proof asked for before two who both talk much are taken for one person. */
    fun caution(sec1: Double, sec2: Double) = KEEP * ((min(sec1, sec2) - 2) / 2).coerceIn(0.0, 1.0)

    /** Stretches in parts of about [size] seconds. */
    private fun parts(size: Double): List<List<Int>> = t.from.indices.groupBy { t.run[it] }.values.flatMap { r ->
        val len = t.seconds(r); val m = max(1, Math.rint(len / size).toInt()); var at = 0.0
        r.groupBy { i -> min(m - 1, ((at + t.sec[i] / 2) / len * m).toInt()).also { at += t.sec[i] } }.values
    }

    /** Two bells fitted to the likenesses of all pairs of parts, held near what is usual. */
    private fun levels() {
        val p = parts(1.0).filter { t.seconds(it) >= 0.5 }; if (p.size < 4) return
        val sec = p.map { t.seconds(it) }; val v = p.map { t.middle(it).unit() }; val c = DoubleArray(p.size * (p.size - 1) / 2); val a = DoubleArray(c.size); var k = 0
        for (i in p.indices) for (j in i + 1 until p.size) { c[k] = dot(v[i], v[j]); a[k++] = g(sec[i]) * g(sec[j]) }
        var o = OTHER; var s = TOP; var w = 0.5; val n = p.size; val q = n / c.size.toDouble()
        repeat(50) {
            var r1 = 0.0; var rc = 0.0; var rca = 0.0; var raa = 0.0; var oc = 0.0
            for (i in c.indices) {
                val e = ln(1 - w) - ((c[i] - o) / SDO).pow(2) / 2 - ln(SDO) - ln(w) + ((c[i] - max(s * a[i], o + 0.05)) / SDS).pow(2) / 2 + ln(SDS); val r = 1 / (1 + exp(e.coerceIn(-50.0, 50.0)))
                r1 += r; rc += (1 - r) * c[i]; oc += 1 - r; rca += r * c[i] * a[i]; raa += r * a[i] * a[i]
            }
            o = (OTHER / 0.0036 + q * rc / (SDO * SDO)) / (1 / 0.0036 + q * oc / (SDO * SDO)); s = (TOP / 0.01 + q * rca / (SDS * SDS)) / (1 / 0.01 + q * raa / (SDS * SDS)); w = ((r1 * q + 2) / (n + 4)).coerceIn(0.05, 0.95)
        }
        other = o; top = s
    }

    /** Joins the two likeliest groups again and again while their odds are at least [least]. The person of each piece. */
    fun join(groups: List<List<Int>>, least: Double, careful: Boolean, few: Int = 1): IntArray {
        val g = groups.map { it.toMutableList() }.toMutableList(); val sec = g.map { t.seconds(it) }.toMutableList(); val v = g.mapIndexed { i, q -> t.middle(q).unit().also { m -> for (k in m.indices) m[k] *= sec[i] } }.toMutableList(); val u = v.map { it.unit() }.toMutableList()
        fun odds(i: Int, j: Int) = odds(dot(u[i], u[j]), sec[i], sec[j]) - if (careful) caution(sec[i], sec[j]) else 0.0
        val l = MutableList(g.size) { i -> MutableList(g.size) { j -> if (j > i) odds(i, j) else 0.0 } }
        while (g.size > few) {
            var a = 0; var b = 1; for (i in g.indices) for (j in i + 1 until g.size) if (l[i][j] > l[a][b]) { a = i; b = j }
            if (l[a][b] < least) break
            for (k in v[a].indices) v[a][k] += v[b][k]; u[a] = v[a].unit(); sec[a] += sec[b]; g[a] += g[b]
            g.removeAt(b); sec.removeAt(b); v.removeAt(b); u.removeAt(b); l.removeAt(b); for (r in l) r.removeAt(b)
            for (k in g.indices) if (k < a) l[k][a] = odds(k, a) else if (k > a) l[a][k] = odds(a, k)
        }
        return IntArray(t.size).also { who -> for ((k, q) in g.withIndex()) for (i in q) who[i] = k }
    }

    /**
     * Starts from too many people and lets those go that explain nothing of their own: a hidden Markov model over the course
     * of the pieces, as in VBx (Landini and others), but with one spread for all directions. [mean] is the average print.
     */
    private fun fewer(start: IntArray, mean: FloatArray): IntArray {
        val n = t.size; val d = mean.size; val k = start.max() + 1; val m = DoubleArray(d) { mean[it].toDouble() }; val extra = max(0.0, other - OTHER); val all = (0 until n).groupBy { start[it] }
        if (extra > 0.02 && k > 2) { // what this room and microphone add to everybody
            val s = DoubleArray(d); for (g in all.values) { val c = t.middle(g).unit(); val w = min(1.0, t.seconds(g)); for (i in 0 until d) s[i] += (c[i] - m[i]) * w }
            val u = s.unit(); for (i in 0 until d) m[i] += u[i] * sqrt(extra)
        }
        val scale = sqrt(d / WITHIN) * sqrt(PHI); val z = Array(n) { i -> val p = t.print[i]; DoubleArray(d) { (p[it] - m[it]) * scale } }
        val amp = DoubleArray(n) { g(min((t.lookTo[it] - t.lookFrom[it]) / 100.0, 0.6)) / g(0.6) }; val fw = DoubleArray(n) { t.sec[it] / 0.6 * FA }; val stay = DoubleArray(n) { if (t.starts(it)) OVER else STAY }
        var ga = Array(n) { i -> DoubleArray(k) { (if (start[i] == it) 0.9 else 0.0) + 0.1 / k } }; var pi = DoubleArray(k) { 1.0 / k }; var last = -1e99
        for (round in 0 until 25) {
            val v = DoubleArray(k) { q -> var s = 0.0; for (i in 0 until n) s += ga[i][q] * fw[i] * amp[i] * amp[i]; 1 / (1 + s / FB * PHI) }
            val al = Array(k) { q -> val s = DoubleArray(d); for (i in 0 until n) { val w = ga[i][q] * fw[i] * amp[i]; if (w > 1e-12) { val y = z[i]; for (j in 0 until d) s[j] += w * y[j] } }; val f = v[q] / FB; for (j in 0 until d) s[j] *= f; s }
            val size = DoubleArray(k) { dot(al[it], al[it]) }
            val lp = Array(n) { i -> DoubleArray(k) { q -> fw[i] * (amp[i] * dot(z[i], al[q]) - 0.5 * amp[i] * amp[i] * PHI * (d * v[q] + size[q])) } }
            val lpi = DoubleArray(k) { ln(pi[it] + 1e-12) }; val f = Array(n) { DoubleArray(k) }; val b = Array(n) { DoubleArray(k) }; val sum = DoubleArray(n)
            for (q in 0 until k) f[0][q] = lpi[q] + lp[0][q]
            for (i in 1 until n) { sum[i - 1] = lse(f[i - 1]); val s = ln(stay[i]); val c = ln(1 - stay[i]) + sum[i - 1]; for (q in 0 until k) f[i][q] = lp[i][q] + lse(s + f[i - 1][q], c + lpi[q]) }
            for (i in n - 2 downTo 0) { val y = DoubleArray(k) { lp[i + 1][it] + b[i + 1][it] }; val s = ln(stay[i + 1]); val c = ln(1 - stay[i + 1]) + lse(DoubleArray(k) { y[it] + lpi[it] }); for (q in 0 until k) b[i][q] = lse(s + y[q], c) }
            val total = lse(f[n - 1]); ga = Array(n) { i -> val h = DoubleArray(k) { f[i][it] + b[i][it] - total }; val s = lse(h); DoubleArray(k) { exp(h[it] - s) } }
            val bound = total + 0.5 * FB * (0 until k).sumOf { d * (ln(v[it]) + 1) - d * v[it] - size[it] }
            val en = ga[0].clone(); for (i in 1 until n) { val c = ln(1 - stay[i]) + sum[i - 1] - total; for (q in 0 until k) en[q] += exp(c + lpi[q] + lp[i][q] + b[i][q]) }
            val s = en.sum(); pi = DoubleArray(k) { en[it] / s }
            if (bound - last < 1e-4 * abs(bound) && round > 5) break; last = bound
        }
        return tidy(IntArray(n) { i -> best(ga[i]) })
    }

    /** Pieces of one stretch and one person, in order. */
    fun bits(who: IntArray): List<List<Int>> { val r = ArrayList<MutableList<Int>>(); for (i in who.indices) if (!t.starts(i) && who[i] == who[i - 1]) r.last() += i else r += mutableListOf(i); return r }

    /** Log odds of a bit to be its own person, measured without the bit itself; null for a person who says nothing else. */
    private fun fits(bit: List<Int>, who: IntArray): Double? { val rest = who.indices.filter { who[it] == who[bit[0]] && it !in bit }; return if (rest.isEmpty()) null else odds(bit, rest) }

    /**
     * The likeliest course of [k] people through all pieces: changing over costs something, less so after a pause. What
     * overlaps a piece is no witness for it. [more] adds what else speaks for a person, such as the picture.
     */
    fun follow(who: IntArray, k: Int, more: (Int, Int) -> Double = { _, _ -> 0.0 }): IntArray {
        val n = t.size; val all = Array(k) { q -> (0 until n).filter { who[it] == q } }; val sum = Array(k) { t.middle(all[it]) }; val sec = DoubleArray(k) { t.seconds(all[it]) }; val whole = Array(k) { sum[it].unit() }
        val e = Array(n) { i -> DoubleArray(k) { q -> more(i, q) } }
        for (i in 0 until n) {
            var a = i; while (a > 0 && t.lookTo[a - 1] > t.lookFrom[i]) a--; var b = i; while (b < n - 1 && t.lookFrom[b + 1] < t.lookTo[i]) b++
            for (q in 0 until k) {
                val near = (a..b).filter { who[it] == q }; if (near.size == all[q].size) continue
                val rest = if (near.isEmpty()) whole[q] else { val s = sum[q].clone(); for (o in near) { val p = t.print[o]; val w = t.sec[o]; for (j in s.indices) s[j] -= p[j] * w }; s.unit() }
                e[i][q] += odds(dot(t.print[i], rest), max(t.sec[i], min(0.6, (t.lookTo[i] - t.lookFrom[i]) / 100.0)), sec[q] - t.seconds(near)) * min(1.0, t.sec[i] / 0.6)
            }
        }
        var s = e[0].clone(); val came = Array(n) { IntArray(k) }
        for (i in 1 until n) { val cost = if (t.starts(i)) ACROSS else INSIDE; val top = best(s); val was = s; s = DoubleArray(k) { q -> val same = was[q] >= was[top] - cost; came[i][q] = if (same) q else top; (if (same) was[q] else was[top] - cost) + e[i][q] } }
        val r = IntArray(n); var q = best(s); for (i in n - 1 downTo 0) { r[i] = q; q = came[i][q] }; return r
    }

    /** The person of each piece, by the voices alone. [mean] is the average print of anybody. */
    fun people(mean: FloatArray): IntArray {
        if (t.size == 0) return IntArray(0)
        var who = fewer(join(parts(0.8), 3.0, false), mean)
        repeat(2) { // whoever fits badly to his person gets a second chance as somebody new
            val free = bits(who).filter { b -> t.seconds(b) >= LEAST && (fits(b, who) ?: 0.0) < -FREE }; val out = free.flatten().toSet()
            who = join(free + (0..who.max()).map { k -> who.indices.filter { who[it] == k && it !in out } }.filter { it.isNotEmpty() }, JOIN, true)
            repeat(2) { who = tidy(follow(who, who.max() + 1)) }
        }
        return who
    }

    companion object {
        private const val OTHER = 0.10; private const val TOP = 0.75; private const val TAU = 0.9; private const val SDS = 0.12; private const val SDO = 0.09; private const val SLOPE = 25.0
        private const val FA = 0.5; private const val FB = 6.0; private const val PHI = 0.35; private const val WITHIN = 0.65; private const val STAY = 0.97; private const val OVER = 0.6
        private const val FREE = 1.0; private const val LEAST = 0.35; const val JOIN = -1.5; private const val KEEP = 4.0; private const val INSIDE = 1.2; private const val ACROSS = 0.5
        private fun g(sec: Double) = sqrt(sec / (sec + TAU))
        private fun lse(a: Double, b: Double): Double { val m = max(a, b); return m + ln(1 + exp(min(a, b) - m)) }
        private fun lse(v: DoubleArray): Double { var m = v[0]; for (q in v) m = max(m, q); var s = 0.0; for (q in v) s += exp(q - m); return m + ln(s) }
        private fun best(v: DoubleArray): Int { var b = 0; for (i in 1 until v.size) if (v[i] > v[b]) b = i; return b }
        /** The same people numbered from 0 without gaps. */
        fun tidy(who: IntArray): IntArray { val l = who.distinct().sorted(); return IntArray(who.size) { l.indexOf(who[it]) } }
        private fun IntArray.max() = maxOrNull()!!
    }
}
