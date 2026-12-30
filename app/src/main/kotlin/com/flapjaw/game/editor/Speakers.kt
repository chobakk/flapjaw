package com.flapjaw.game.editor

import com.flapjaw.game.model.Cue
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import kotlin.concurrent.thread
import kotlin.math.*

/** What is known about a film's voices, before deciding who is who. The people of its pieces are numbered from 0. */
interface Talk {
    val size: Int
    /** In Hz, 0 when unclear. */
    val pitch: FloatArray
    /** The person of each piece and how many there are. [people] 0 means find out. */
    fun sort(people: Int = 0): Pair<IntArray, Int>
    /** When each of [count] people talks, in ms. Two may talk at once. */
    fun turns(who: IntArray, count: Int): List<List<IntRange>>
    /** Where a piece is, in ms. */
    fun span(i: Int): IntRange
    /** Shares pieces of one person out over two. Null when there is too little to go by. */
    fun halves(mine: List<Int>): IntArray?
    fun write(f: File)
}

/**
 * What was heard in a film by [VoiceNet] alone: what [Scout] goes by, what is left where the big [Nets] don't run, and what
 * films made before version 0.3 have; the better way is [Cast].
 * [talk] and [look] go by frames of [VoiceNet.STEP] samples: the people talking as bits 1, 2 and 4, and in which listen
 * that was; the bits mean the same person only within one listen. The rest goes by pieces of one voice alone, in order.
 */
class Heard(
    val talk: ByteArray, val look: ShortArray,
    val from: IntArray, val to: IntArray,
    /** Pieces with the same number follow each other without a pause. */
    val run: IntArray,
    val print: Array<FloatArray>,
    override val pitch: FloatArray,
    /** For each piece who it was to every listen that heard it, as listen * 4 + bit number: two bits in one listen are two people. */
    val local: Array<IntArray> = Array(from.size) { IntArray(0) },
) : Talk {
    override val size get() = from.size
    override fun sort(people: Int) = Speakers.sort(this, people)
    override fun turns(who: IntArray, count: Int) = Speakers.turns(this, who, count)
    override fun span(i: Int) = Speakers.ms(from[i])..Speakers.ms(to[i])
    override fun halves(mine: List<Int>) = Speakers.sort(this, 2, mine).let { (who, n) -> if (n < 2) null else who }
    fun seconds(i: Int) = (to[i] - from[i]) * VoiceNet.STEP / NET_RATE.toFloat()

    override fun write(f: File) = DataOutputStream(f.outputStream().buffered()).use { o ->
        o.writeInt(KIND); o.writeInt(talk.size); o.write(talk); for (v in look) o.writeShort(v.toInt())
        o.writeInt(size); for (i in 0 until size) { o.writeInt(from[i]); o.writeInt(to[i]); o.writeInt(run[i]); o.writeFloat(pitch[i]); for (v in print[i]) o.writeFloat(v); o.writeInt(local[i].size); for (v in local[i]) o.writeInt(v) }
    }
    companion object {
        /** Several parts of one film as if they followed each other, so that the same people can be found in all of them. */
        fun joined(l: List<Heard>): Heard {
            var at = 0; var runs = 0; var listens = 0; val from = ArrayList<Int>(); val to = ArrayList<Int>(); val run = ArrayList<Int>(); val local = ArrayList<IntArray>()
            for (h in l) {
                for (i in 0 until h.size) { from += h.from[i] + at; to += h.to[i] + at; run += h.run[i] + runs; local += IntArray(h.local[i].size) { h.local[i][it] + listens * 4 } }
                at += h.talk.size; runs += (h.run.maxOrNull() ?: -1) + 1; listens += (h.look.maxOrNull() ?: 0) + 2
            }
            return Heard(ByteArray(0), ShortArray(0), from.toIntArray(), to.toIntArray(), run.toIntArray(), l.flatMap { it.print.asList() }.toTypedArray(), l.flatMap { it.pitch.asList() }.toFloatArray(), local.toTypedArray())
        }
        private const val KIND = 0x464A4832
        fun read(f: File): Heard = DataInputStream(f.inputStream().buffered()).use { i ->
            require(i.readInt() == KIND)
            val talk = ByteArray(i.readInt()).also { i.readFully(it) }; val look = ShortArray(talk.size) { i.readShort() }; val n = i.readInt()
            val a = IntArray(n); val b = IntArray(n); val r = IntArray(n); val p = FloatArray(n); val l = Array(n) { IntArray(0) }
            Heard(talk, look, a, b, r, Array(n) { k -> a[k] = i.readInt(); b[k] = i.readInt(); r[k] = i.readInt(); p[k] = i.readFloat(); FloatArray(VoiceNet.SIZE) { i.readFloat() }.also { l[k] = IntArray(i.readInt()) { i.readInt() } } }, p, l)
        }
    }
}

/** Works out who speaks when. The numbers in here were chosen on test conversations with known speakers, in several languages. */
object Speakers {
    private const val SECOND = NET_RATE.toFloat() / VoiceNet.STEP
    private const val HOP = VoiceNet.WINDOW / 2

    // ---- listening ----
    /** [x] is the film's sound at [NET_RATE], -1..1. Slow. [step] gets 0..1 and may throw [Cancelled]. */
    fun listen(net: VoiceNet, x: FloatArray, step: (Float) -> Unit = {}): Heard {
        val starts = (0..max(0, x.size - VoiceNet.WINDOW) step HOP).toMutableList()
        if (starts.last() + VoiceNet.WINDOW < x.size) starts += x.size - VoiceNet.WINDOW
        val who = arrayOfNulls<ByteArray>(starts.size)
        parallel(who.size, { step(it * 0.35f) }) { who[it] = net.who(x, starts[it]) }
        // Every moment as heard by the listen it is nearest to the middle of
        val frames = max(0, (x.size - VoiceNet.FIRST + VoiceNet.STEP - 1) / VoiceNet.STEP)
        val look = ShortArray(frames) { t -> starts.indices.minByOrNull { abs(t - (starts[it] / VoiceNet.STEP.toFloat() + VoiceNet.FRAMES / 2)) }!!.toShort() }
        val talk = ByteArray(frames) { t -> val i = look[t].toInt(); who[i]!!.getOrElse(t - (starts[i] / VoiceNet.STEP.toFloat()).roundToInt()) { 0 } }

        val from = ArrayList<Int>(); val to = ArrayList<Int>(); val run = ArrayList<Int>(); var s = -1; var runs = 0
        fun alone(t: Int) = t < frames && Integer.bitCount(talk[t].toInt()) == 1
        for (t in 0..frames) {
            if (s >= 0 && (!alone(t) || look[t] == look[t - 1] && talk[t] != talk[t - 1])) {
                val n = max(1, ((t - s) / SECOND / PIECE).roundToInt())
                if (t - s >= 0.25f * SECOND) { for (k in 0 until n) { from += s + (t - s) * k / n; to += s + (t - s) * (k + 1) / n; run += runs }; runs++ }
                s = -1
            }
            if (s < 0 && alone(t)) s = t
        }
        val mel = net.mel(x); val print = arrayOfNulls<FloatArray>(from.size); val pitch = FloatArray(from.size)
        fun ten(f: Int) = ((f * VoiceNet.STEP + 360) / 160).coerceAtMost(mel.size) // frames of 10 ms
        parallel(print.size, { step(0.35f + it * 0.65f) }) { i ->
            val b = ten(to[i]); print[i] = net.print(mel, max(0, min(ten(from[i]), b - 20)), b)
            pitch[i] = pitch(x, from[i] * VoiceNet.STEP + 360, min(x.size, to[i] * VoiceNet.STEP + 360))
        }
        val local = Array(from.size) { i -> starts.indices.mapNotNull { w ->
            val o = (starts[w] / VoiceNet.STEP.toFloat()).roundToInt(); val a = max(from[i], o); val b = min(to[i], o + VoiceNet.FRAMES); if (b - a < 10) return@mapNotNull null
            val n = IntArray(3); for (t in a until b) for (k in 0..2) if (who[w]!![t - o].toInt() shr k and 1 == 1) n[k]++
            val k = n.indices.maxByOrNull { n[it] }!!; if (n[k] >= 0.6f * (b - a)) w * 4 + k else null
        }.toIntArray() }
        return Heard(talk, look, from.toIntArray(), to.toIntArray(), run.toIntArray(), Array(print.size) { print[it]!! }, pitch, local)
    }
    /** Seconds of voice compared at a time. */
    private const val PIECE = 1.8f

    /** Leaves one core for the screen. */
    fun parallel(n: Int, step: (Float) -> Unit, work: (Int) -> Unit) {
        val next = AtomicInteger(); val done = AtomicInteger(); val bad = AtomicReference<Throwable>()
        val crew = List((Runtime.getRuntime().availableProcessors() - 1).coerceIn(1, 6)) {
            thread(name = "voices") { // anything below normal Android may keep on the slow cores
                try { while (bad.get() == null) { val i = next.getAndIncrement(); if (i >= n) break; work(i); done.incrementAndGet() } } catch (e: Throwable) { bad.compareAndSet(null, e) }
            }
        }
        try { while (crew.any { it.isAlive }) { step(done.get().toFloat() / max(1, n)); Thread.sleep(25) } } catch (e: Throwable) { bad.compareAndSet(null, e) }
        crew.forEach { it.join() }
        bad.get()?.let { throw it }
    }

    /** The middle one of the clear pitches between two samples, in Hz; 0 when there are few, as in whispers or under music. */
    fun pitch(x: FloatArray, from: Int, to: Int): Float {
        val y = FloatArray((to - from) / 2) { (x[from + 2 * it] + x[from + 2 * it + 1]) / 2 }; val rate = NET_RATE / 2; val got = ArrayList<Float>(); var all = 0
        val lags = rate / 400..rate / 65; val like = FloatArray(lags.last + 1)
        for (s in 0..y.size - 320 - lags.last step 160) {
            all++; var e0 = 1e-9f; for (i in s until s + 320) e0 += y[i] * y[i]
            for (l in lags) { var c = 0f; var e = 1e-9f; for (i in s until s + 320) { c += y[i] * y[i + l]; e += y[i + l] * y[i + l] }; like[l] = c / sqrt(e0 * e) }
            val top = lags.maxOf { like[it] }; if (top < 0.75f) continue
            // The shortest lag that does nearly as well: twice the lag always looks good too
            var l = lags.first { like[it] > top * 0.9f }; while (l < lags.last && like[l + 1] > like[l]) l++
            got += rate / l.toFloat()
        }
        return if (got.size < 8 || got.size * 5 < all) 0f else got.sorted()[got.size / 2]
    }

    // ---- telling people apart ----
    /** For each piece of [only] the person it belongs to, from 0, and how many there are. [people] 0 means find out. */
    fun sort(h: Heard, people: Int = 0, only: List<Int> = h.from.indices.toList(), most: Int = MAX_ROLES): Pair<IntArray, Int> {
        if (only.isEmpty()) return IntArray(0) to 0
        val p = Array(only.size) { h.print[only[it]] }; val sec = FloatArray(p.size) { h.seconds(only[it]) }
        // Short pieces are hard to tell, so the long ones decide who there is, unless there is hardly a long one, as in quick banter
        fun share(g: List<Int>) = g.sumOf { sec[it].toDouble() } >= 0.5 * sec.sum()
        val good = (floatArrayOf(1f, 0.7f, 0.5f).asSequence().map { least -> p.indices.filter { sec[it] >= least } }.firstOrNull(::share) ?: p.indices.toList()).let { g -> if (g.size >= max(1, people)) g else p.indices.sortedByDescending { sec[it] }.take(max(1, people)).sorted() }
        val total = sec.sum(); val least = (total * 0.1f).coerceIn(1.5f, 3.5f)
        var groups = groups(good, p, sec, only.map { h.local[it] }, people, least)
        if (people == 0) groups = groups.filter { g -> g.sumOf { sec[it].toDouble() } >= least }.ifEmpty { groups.take(1) }.take(most)
        var heart = Array(groups.size) { k -> middle(groups[k], p, sec) }
        var who = IntArray(p.size)
        repeat(2) {
            who = follow(only.map { h.run[it] }, p, sec, heart)
            heart = Array(heart.size) { k -> who.indices.filter { who[it] == k }.let { g -> if (g.isEmpty()) heart[k] else middle(g, p, sec) } }
        }
        return who to heart.size
    }

    /** People heard for less than a moment in a scene are mostly a mistake: their pieces go to whoever there they sound most like. Numbers people from 0. */
    fun fewer(h: Heard, who: IntArray): Pair<IntArray, Int> {
        val sec = FloatArray(h.size) { h.seconds(it) }; val all = who.indices.groupBy { who[it] }; val most = all.values.maxOfOrNull { g -> g.sumOf { sec[it].toDouble() } } ?: return who to 0
        val stay = all.filterValues { g -> g.sumOf { sec[it].toDouble() } >= min(1.5, most) }.keys.toList(); val heart = stay.map { middle(all[it]!!, h.print, sec) }
        return IntArray(who.size) { i -> val k = stay.indexOf(who[i]); if (k >= 0) k else stay.indices.maxByOrNull { dot(h.print[i], heart[it]) }!! } to stay.size
    }

    private fun dot(a: FloatArray, b: FloatArray): Float { var s = 0f; for (i in a.indices) s += a[i] * b[i]; return s }
    private fun middle(g: List<Int>, p: Array<FloatArray>, sec: FloatArray): FloatArray {
        val m = FloatArray(p[0].size); for (i in g) for (k in m.indices) m[k] += p[i][k] * sec[i]
        val s = 1 / sqrt(dot(m, m) + 1e-12f); for (k in m.indices) m[k] *= s; return m
    }

    /** Joins the two most alike groups again and again and picks the step to stop at. Largest group first. */
    private fun groups(good: List<Int>, p: Array<FloatArray>, sec: FloatArray, local: List<IntArray>, people: Int, least: Float): List<List<Int>> {
        val n = good.size; val w = FloatArray(n) { sec[good[it]] }
        val s = Array(n) { i -> FloatArray(n) { j -> dot(p[good[i]], p[good[j]]) * w[i] * w[j] } } // likeness times weight, so groups just add up
        // Seconds in which a listen heard both, and those in which it took them for two people; it is rarely wrong about that
        val both = Array(n) { FloatArray(n) }; val apart = Array(n) { FloatArray(n) }; val own = ArrayList<Float>()
        for (i in 0 until n) for (j in 0 until i) {
            val t = min(w[i], w[j]); var same = false
            for (a in local[good[i]]) for (b in local[good[j]]) if (a shr 2 == b shr 2) { both[i][j] += t; if (a != b) apart[i][j] += t else same = true }
            both[j][i] = both[i][j]; apart[j][i] = apart[i][j]; if (same) own += s[i][j] / (w[i] * w[j])
        }
        fun unlike(i: Int, j: Int) = APART * ((apart[i][j] / (both[i][j] + 4) - 0.1f) / 0.3f).coerceIn(0f, 1f)
        val live = (0 until n).toMutableList(); val joins = ArrayList<IntArray>(); val like = ArrayList<Float>(); val edges = ArrayList<Float>()
        while (live.size > 1) {
            var a = 0; var b = 0; var top = -9f
            for (i in live) for (j in live) if (i < j) { val v = s[i][j] / (w[i] * w[j]) - unlike(i, j); if (v > top) { top = v; a = i; b = j } }
            like += min(top, like.lastOrNull() ?: 9f); if (min(w[a], w[b]) >= least) edges += top
            for (m in arrayOf(s, both, apart)) { for (k in 0 until n) m[a][k] += m[b][k]; for (k in 0 until n) m[k][a] += m[k][b] }
            w[a] += w[b]; joins += intArrayOf(a, b); live.remove(b)
        }
        fun after(steps: Int): List<List<Int>> {
            val g = Array(n) { listOf(good[it]) }; for (k in 0 until steps) { g[joins[k][0]] = g[joins[k][0]] + g[joins[k][1]]; g[joins[k][1]] = emptyList() }
            return g.filter { it.isNotEmpty() }.sortedByDescending { l -> l.sumOf { sec[it].toDouble() } }
        }
        if (people > 0) {
            // The first time there are enough groups of a fair size, so that a cough doesn't count as a person
            for (fair in floatArrayOf(least, 1.5f, 0f)) for (k in joins.size downTo 0) after(k).filter { l -> l.sumOf { sec[it].toDouble() } >= fair }.let { if (it.size >= people) return it.take(people) }
            return after(0)
        }
        // Two pieces of one person are mostly more alike than HI, of two people less than LO; noise and music lower both, which
        // shows in how alike pieces are that one listen gave to one person. In between, recordings differ, so look for the
        // widest empty stretch between the likenesses at which groups were joined
        val by = 0.4f * ((if (own.size > 2) own.sorted().let { (it[(it.size - 1) / 2] + it[it.size / 2]) / 2 } else 0.55f) - 0.55f); val lo = LO + by; val hi = HI + by
        val e = listOf(lo) + edges.filter { it > lo && it < hi }.sorted() + hi; val k = (0 until e.size - 1).maxByOrNull { e[it + 1] - e[it] }!!; val stop = (e[k] + e[k + 1]) / 2
        return after(like.count { it >= stop })
    }
    private const val LO = 0.27f
    private const val HI = 0.63f
    private const val APART = 0.15f

    /** The likeliest order of people: each piece goes to the voice it is most like, but changing over costs a little, more so without a pause. */
    private fun follow(run: List<Int>, p: Array<FloatArray>, sec: FloatArray, heart: Array<FloatArray>): IntArray {
        val k = heart.size; var sum = FloatArray(k); val came = Array(p.size) { IntArray(k) }
        for (i in p.indices) {
            val cost = if (i == 0) 0f else if (run[i] == run[i - 1]) 0.12f else 0.03f; val best = sum.indices.maxByOrNull { sum[it] }!!; val w = min(1f, sec[i] / PIECE)
            sum = FloatArray(k) { q -> val stay = sum[q] >= sum[best] - cost; came[i][q] = if (stay) q else best; (if (stay) sum[q] else sum[best] - cost) + dot(p[i], heart[q]) * w }
        }
        val r = IntArray(p.size); var q = sum.indices.maxByOrNull { sum[it] }!!
        for (i in p.indices.reversed()) { r[i] = q; q = came[i][q] }
        return r
    }

    // ---- lines ----
    /** When each of [count] people talks, in ms. Two may talk at once. */
    fun turns(h: Heard, who: IntArray, count: Int): List<List<IntRange>> {
        val n = h.talk.size; val sure = IntArray(n) { -1 }; for (i in who.indices) sure.fill(who[i], h.from[i], h.to[i])
        val on = Array(count) { BooleanArray(n) }
        // Moments too short to judge go with the nearest judged one
        val before = IntArray(n); val behind = IntArray(n); var k = -1
        for (t in 0 until n) { if (sure[t] >= 0) k = t; before[t] = k }; k = -1; for (t in n - 1 downTo 0) { if (sure[t] >= 0) k = t; behind[t] = k }
        fun near(t: Int) = sure[if (before[t] < 0) behind[t] else if (behind[t] < 0 || t - before[t] <= behind[t] - t) before[t] else behind[t]]
        if (who.isEmpty()) return on.map { emptyList() }
        // In a listen each local voice is whoever it was most of the time when alone
        val known = HashMap<Int, IntArray>()
        for (t in 0 until n) if (sure[t] >= 0 && Integer.bitCount(h.talk[t].toInt()) == 1) known.getOrPut(h.look[t] * 8 + h.talk[t]) { IntArray(count) }[sure[t]]++
        for (t in 0 until n) {
            val b = h.talk[t].toInt()
            if (Integer.bitCount(b) == 1) on[near(t)][t] = true
            else if (b != 0) {
                val tally = listOf(1, 2, 4).filter { b and it != 0 }.mapNotNull { known[h.look[t] * 8 + it] }.sortedByDescending { it.maxOrNull() }; var first = -1
                for (c in tally) { val q = c.indices.filter { it != first && c[it] > 0 }.maxByOrNull { c[it] } ?: continue; on[q][t] = true; first = q }
                if (first < 0) on[near(t)][t] = true
            }
        }
        return on.map { o -> val r = ArrayList<IntRange>(); var s = -1; for (t in 0..n) { val v = t < n && o[t]; if (v && s < 0) s = t; if (!v && s >= 0) { r += ms(s)..ms(t); s = -1 } }; r }
    }
    fun ms(frame: Int) = (frame * VoiceNet.STEP + 360) / (NET_RATE / 1000)

    /**
     * Lines to dub from a person's turns: short breaths don't end a line, but a long speech is parted at its longest breaths
     * and at [cuts]; blips are dropped, short calls get time to be said, and there is a little room around.
     */
    fun lines(turns: List<IntRange>, lengthMs: Int, cuts: List<Int> = emptyList()): List<Cue> {
        var breath = 450; var r: List<IntRange>
        do {
            val j = ArrayList<List<IntRange>>(); for (t in turns) if (j.isNotEmpty() && t.first - j.last().last().last <= breath) j[j.size - 1] = j.last() + listOf(t) else j += listOf(t)
            r = j.flatMap { part(it, cuts) }.filter { it.last - it.first >= 200 }; breath = breath * 3 / 2
        } while (r.size > MAX_CUES)
        val out = ArrayList<Cue>()
        r.forEachIndexed { i, t ->
            // Not into the line before or after
            val lo = out.lastOrNull()?.endMs ?: 0; val hi = r.getOrNull(i + 1)?.first ?: lengthMs; var a = max(lo, t.first - 60); var b = min(min(hi, lengthMs), t.last + 100)
            if (b - a < SHORT) { b = min(min(hi, lengthMs), a + SHORT); a = max(lo, b - SHORT) }
            out += Cue(a, b)
        }
        return tidy(out, lengthMs)
    }
    /** Speech without a long pause in pieces that can be said in one go. */
    private fun part(t: List<IntRange>, cuts: List<Int>): List<IntRange> {
        val a = t[0].first; val b = t.last().last; if (b - a <= LONG) return listOf(a..b)
        // The best place to part: a long breath, a cut in or near it, not too near either end
        val at = (1 until t.size).filter { t[it].first - t[it - 1].last >= 60 && t[it - 1].last - a > 1200 && b - t[it].first > 1200 }.maxByOrNull { i ->
            val near = cuts.any { it in t[i - 1].last - 150..t[i].first + 150 }; t[i].first - t[i - 1].last + (if (near) 200 else 0) + 250 * min(t[i].first - a, b - t[i].first) / (b - a)
        }
        if (at != null) return part(t.subList(0, at), cuts) + part(t.subList(at, t.size), cuts)
        val cut = cuts.filter { it - a > 1500 && b - it > 1500 }.minByOrNull { abs(it - (a + b) / 2) }?.takeIf { b - a > LONG * 3 / 2 } ?: return listOf(a..b)
        return part(cutOff(t, 0, cut), cuts) + part(cutOff(t, cut, b), cuts)
    }
    private fun cutOff(t: List<IntRange>, from: Int, to: Int) = t.map { max(from, it.first)..min(to, it.last) }.filter { it.last > it.first }
    private const val LONG = 6000
    private const val SHORT = 600

    /** Shares one person's lines out over two. Null when there is too little to go by. */
    fun split(h: Talk, cues: List<Cue>, lengthMs: Int): List<List<Cue>>? {
        fun at(i: Int) = h.span(i).let { (it.first + it.last) / 2 }
        val mine = (0 until h.size).filter { i -> cues.any { at(i) in it.startMs..it.endMs } }
        val who = h.halves(mine) ?: return null; if (who.all { it == who[0] }) return null
        val out = List(2) { ArrayList<Cue>() }
        for (c in cues) {
            val k = mine.indices.filter { at(mine[it]) in c.startMs..c.endMs }.ifEmpty { listOf(mine.indices.minByOrNull { abs(at(mine[it]) - (c.startMs + c.endMs) / 2) }!!) }
            var from = c.startMs; var now = who[k[0]]
            for (i in k) if (who[i] != now) { val t = h.span(mine[i]).first.coerceIn(from, c.endMs); out[now] += c.copy(startMs = from, endMs = t); from = t; now = who[i] }
            out[now] += c.copy(startMs = from)
        }
        return out.map { tidy(it, lengthMs) }.takeIf { o -> o.all { it.isNotEmpty() } }
    }
}
