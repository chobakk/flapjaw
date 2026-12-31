package com.flapjaw.game.editor

import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import kotlin.math.*

/**
 * What the picture says about the [Pieces]. Faces are numbered; one that couldn't be told surely is a face of its own.
 * Nothing in here shows what anybody looks like.
 */
class Seen(
    /** How much the picture speaks for each face, per piece, in log odds; 0 when it is not to be seen. */
    val pro: Array<FloatArray>,
    /** The face that most likely says a piece, or -1; [sure] when there is no doubt. */
    val likely: IntArray, val sure: BooleanArray,
    /** Extra log odds that two faces are one person: [NEVER] for two in one picture, above 0 for the same face. */
    val same: Array<FloatArray>,
) {
    fun write(o: DataOutputStream) { o.writeInt(same.size); for (r in same) for (v in r) o.writeFloat(v); for (i in pro.indices) { for (v in pro[i]) o.writeFloat(v); o.writeInt(likely[i]); o.writeBoolean(sure[i]) } }
    companion object {
        const val NEVER = -99f
        fun read(i: DataInputStream, n: Int): Seen { val q = i.readInt(); val same = Array(q) { FloatArray(q) { i.readFloat() } }; val likely = IntArray(n); val sure = BooleanArray(n); return Seen(Array(n) { k -> FloatArray(q) { i.readFloat() }.also { likely[k] = i.readInt(); sure[k] = i.readBoolean() } }, likely, sure, same) }

        /** Null when the picture doesn't show who speaks: no faces, somebody telling a story over it, or a film dubbed once before. */
        fun of(t: Pieces, tracks: List<Track>): Seen? {
            if (tracks.isEmpty() || t.size == 0) return null
            val (face, count) = known(tracks); val n = max(t.to.last() / 4 + 2, tracks.maxOf { it.end }); val score = Array(count) { FloatArray(n) { Float.NaN } }; val big = BooleanArray(n)
            for ((k, f) in tracks.zip(face.asIterable())) {
                val s = k.speaks; val row = score[f]
                for (i in s.indices) { var v = 0f; for (d in -2..2) v += s[(i + d).coerceIn(0, s.size - 1)] / 5; val at = k.start + i; if (row[at].isNaN() || v > row[at]) row[at] = v }
                if (k.size >= 24) big.fill(true, k.start, k.end)
            }
            val pics = Array(t.size) { i -> val a = t.from[i] / 4; a until max(a + 1, (t.to[i] + 3) / 4) }
            // Mouths that go with the sound score high now and then; those that belong to something else hardly ever do
            val talk = BooleanArray(n); for (r in pics) for (f in r) if (f < n && big[f]) talk[f] = true
            val on = talk.indices.filter { talk[it] }; if (on.isEmpty() || on.count { f -> score.any { it[f] > 2 } } < TRUST * on.size) return null
            val pro = Array(t.size) { i -> FloatArray(count) { q -> (pics[i].sumOf { f -> score[q][f].let { if (it.isNaN()) 0.0 else (it + UP).coerceIn(-3f, 3f).toDouble() } } / pics[i].count() * 4 * t.sec[i] / 0.6).toFloat() } }
            val likely = IntArray(t.size); val sure = BooleanArray(t.size); val by = Array(count) { ArrayList<Int>() }
            for (i in likely.indices) {
                val mean = DoubleArray(count) { q -> pics[i].sumOf { f -> score[q][f].let { if (it.isNaN()) -9.0 else it.toDouble() } } / pics[i].count() }; val b = mean.indices.maxByOrNull { mean[it] }!!; val second = mean.indices.filter { it != b }.maxOfOrNull { mean[it] } ?: -9.0
                likely[i] = if (mean[b] > -UP && mean[b] > second + 1) b else -1
                for (q in 0 until count) if (pics[i].count { f -> val v = score[q][f]; v > 0 && score.indices.all { it == q || !(score[it][f] >= v - 1) } } * 2 > pics[i].count()) by[q] += i
            }
            for (g in by) if (g.isNotEmpty() && t.seconds(g) >= 0.24) for (i in g) sure[i] = true
            val clear = BooleanArray(count) { q -> tracks.indices.any { face[it] == q && tracks[it].clear >= CLEAR } }
            val same = Array(count) { a -> FloatArray(count) { b ->
                if (a == b) SAME else if ((0 until n).count { !score[a][it].isNaN() && !score[b][it].isNaN() } > 2) NEVER
                else if (clear[a] && clear[b]) { var s = 0.0; var c = 0; for (i in tracks.indices) if (face[i] == a) for (j in tracks.indices) if (face[j] == b) { s += tracks[i].likeFace(tracks[j]); c++ }; if (s / c > 0.35) -0.33f * SAME else -SAME } else 0f
            } }
            return Seen(pro, likely, sure, same)
        }

        /** Which tracks are the same face, by face, clothes and hair. */
        private fun known(k: List<Track>): Pair<IntArray, Int> {
            val n = k.size; val like = Array(n) { i -> DoubleArray(n) { j -> val f = k[i].likeFace(k[j]); f + if (f > 0.2) 0.6 * (k[i].likeCloth(k[j]) - 0.6) else 0.0 } }
            fun both(i: Int, j: Int) = i != j && min(k[i].end, k[j].end) - max(k[i].start, k[j].start) > 2
            val groups = k.indices.filter { k[it].clear >= CLEAR }.map { arrayListOf(it) }.toMutableList()
            fun link(a: List<Int>, b: List<Int>) = if (a.any { i -> b.any { both(i, it) } }) -1.0 else a.sumOf { i -> b.sumOf { like[i][it] } } / a.size / b.size
            while (groups.size > 1) {
                var top = -9.0; var a = 0; var b = 0; for (i in groups.indices) for (j in i + 1 until groups.size) { val l = link(groups[i], groups[j]); if (l >= top) { top = l; a = i; b = j } }
                if (top < 0.5) break; groups[a].addAll(groups.removeAt(b))
            }
            val who = IntArray(n) { i -> groups.indexOfFirst { i in it } }; var count = groups.size
            // The unclear ones: to whom they are clearly nearest
            for (i in 0 until n) if (who[i] < 0) {
                val v = groups.map { g -> if (g.any { both(i, it) }) -1.0 else g.map { like[i][it] }.sortedDescending().take(3).average() }; val b = v.indices.maxByOrNull { v[it] }; val second = v.indices.filter { it != b }.maxOfOrNull { v[it] }
                who[i] = if (b != null && v[b] > 0.45 && (second == null || v[b] - second > 0.12)) b else count++
            }
            return who to count
        }
        private const val CLEAR = 0.3f; private const val TRUST = 0.32f; private const val UP = 1.5f; private const val SAME = 6f
    }
}

/**
 * What was heard and seen in a film, before deciding who is who, so that can be done again in no time with another number
 * of people. It takes the ear and the eye together: whoever is surely seen speaking is that person, and the voice goes on
 * from there.
 */
class Cast(val pieces: Pieces, /** The person of each piece by the ear alone. */ private val ear: IntArray, /** When two talk at once, in steps of 10 ms. */ private val two: List<IntRange>, private val seen: Seen?, override val pitch: FloatArray) : Talk {
    override val size get() = pieces.size

    /** A film has at most [MAX_ROLES], so with more than that the most alike share one. */
    override fun sort(people: Int): Pair<IntArray, Int> = told(people).let { r -> if (people > 0) r else if (r.second > MAX_ROLES) told(MAX_ROLES) else if (r.second == 1 && seen == null) told(2).takeIf { apart(it) } ?: r else r }
    /**
     * Whether two that the ear first took for one are two after all: both talk for a while, and it isn't sure that they are one.
     * For two people with much alike voices, since hardly anybody brings a scene where only one talks. Tried on 56 single voices from the test scenes, one of which it parted wrongly.
     */
    private fun apart(r: Pair<IntArray, Int>): Boolean {
        val (a, b) = r.first.indices.partition { r.first[it] == 0 }; val x = pieces.seconds(a); val y = pieces.seconds(b); val s = Sort(pieces)
        return min(x, y) >= 2 && s.odds(a, b) - s.caution(x, y) < Sort.JOIN
    }
    private fun told(people: Int): Pair<IntArray, Int> {
        if (size == 0) return IntArray(0) to 0
        if (seen == null && (people == 0 || people == ear.toSet().size)) return ear to ear.toSet().size
        val s = Sort(pieces); class Group(val of: ArrayList<Int>, val faces: HashSet<Int>) { var middle = pieces.middle(of).unit(); var sec = pieces.seconds(of); val ears = of.mapTo(HashSet()) { ear[it] } }
        fun link(a: Group, b: Group): Double {
            var o = s.odds(dot(a.middle, b.middle), a.sec, b.sec) - s.caution(a.sec, b.sec); if (seen == null) return o
            if (a.faces.isEmpty() && b.faces.isEmpty()) return min(o, Sort.JOIN - 0.01) // the ear has decided about those, unless there have to be fewer
            for (f in a.faces) for (e in b.faces) { val v = seen.same[f][e]; if (v == Seen.NEVER) return -99.0; o += v }
            for ((x, y) in listOf(a to b, b to a)) if (y.faces.isNotEmpty()) o += x.of.sumOf { i -> y.faces.sumOf { seen.pro[i][it].toDouble() } }.coerceIn(-8.0, 8.0)
            if (a.ears.any { it in b.ears } && (a.faces.isEmpty() || b.faces.isEmpty())) o += 3
            return o
        }
        val groups = pieces.from.indices.groupBy { i -> if (seen == null) ear[i] to -1 else (if (seen.sure[i]) -1 else ear[i]) to seen.likely[i] }
            .map { (k, g) -> Group(ArrayList(g), if (k.second >= 0 && (k.first < 0 || pieces.seconds(g) >= 0.8)) hashSetOf(k.second) else HashSet()) }.toMutableList()
        val links = MutableList(groups.size) { i -> MutableList(groups.size) { j -> if (j > i) link(groups[i], groups[j]) else 0.0 } }
        while (groups.size > 1) {
            var a = 0; var b = 1; for (i in groups.indices) for (j in i + 1 until groups.size) if (links[i][j] >= links[a][b]) { a = i; b = j }
            if (if (links[a][b] >= Sort.JOIN) seen == null && groups.size <= people else people == 0 || groups.size <= people) break
            val g = groups[a]; val h = groups.removeAt(b); g.of += h.of; g.faces += h.faces; g.ears += h.ears; g.middle = pieces.middle(g.of).unit(); g.sec += h.sec; links.removeAt(b); for (r in links) r.removeAt(b)
            for (k in groups.indices) if (k < a) links[k][a] = link(groups[k], g) else if (k > a) links[a][k] = link(g, groups[k])
        }
        while (groups.size < people) { // the least of one mind falls into two
            val (g, parts) = groups.mapNotNull { g -> halves(s, g.of.sorted())?.let { g to it } }.minByOrNull { (_, p) -> s.odds(p.first, p.second) + if (min(pieces.seconds(p.first), pieces.seconds(p.second)) < 0.3) 20 else 0 } ?: break
            groups[groups.indexOf(g)] = Group(ArrayList(parts.first), g.faces); groups += Group(ArrayList(parts.second), HashSet())
        }
        var who = IntArray(size); for ((k, g) in groups.withIndex()) for (i in g.of) who[i] = k; var faces = groups.map { it.faces.toList() }
        for (round in 0 until 3) {
            val f = faces; val now = s.follow(who, f.size) { i, k -> if (seen == null) 0.0 else f[k].sumOf { seen.pro[i][it].toDouble() } }; val left = now.distinct().sorted()
            if (people > 0 && left.size < f.size) break // nobody goes who was asked for
            who = Sort.tidy(now); faces = left.map { f[it] }
        }
        return who to faces.size
    }

    /** One person's pieces as two, the longer part first. */
    private fun halves(s: Sort, g: List<Int>): Pair<List<Int>, List<Int>>? {
        val b = ArrayList<List<Int>>(); for (i in g) { val l = b.lastOrNull(); if (l != null && l.last() == i - 1 && !pieces.starts(i) && pieces.seconds(l) < 0.8) b[b.size - 1] = l + i else b += listOf(i) }
        if (b.size < 2) return null
        val who = s.join(b, Double.NEGATIVE_INFINITY, false, 2); val (x, y) = g.partition { who[it] == 0 }
        return if (pieces.seconds(x) >= pieces.seconds(y)) x to y else y to x
    }

    override fun span(i: Int) = pieces.from[i] * 10..pieces.to[i] * 10
    override fun halves(mine: List<Int>): IntArray? { val (_, b) = (if (mine.isEmpty()) null else halves(Sort(pieces), mine)) ?: return null; return IntArray(mine.size) { if (mine[it] in b) 1 else 0 } }

    override fun turns(who: IntArray, count: Int): List<List<IntRange>> {
        val all = List(count) { ArrayList<IntRange>() }; for (i in who.indices) { val l = all[who[i]]; val a = pieces.from[i] * 10; val b = pieces.to[i] * 10; if (i > 0 && who[i] == who[i - 1] && !pieces.starts(i)) l[l.size - 1] = l.last().first..b else l += a..b }
        // The second one is whoever of those talking just before and after is somebody else and nearest in time
        val more = ArrayList<Pair<Int, IntRange>>()
        for (r in two) {
            val a = r.first * 10; val b = r.last * 10; val on = all.indices.filter { k -> all[k].any { it.first < b && it.last > a } }; if (on.size != 1) continue
            val near = all.indices.filter { it != on[0] && all[it].isNotEmpty() }.map { k -> k to all[k].minOf { max(0, max(it.first - b, a - it.last)) } }.minByOrNull { it.second } ?: continue
            if (near.second < 1000) more += near.first to a..b
        }
        for ((k, r) in more) all[k] += r
        return all.map { l -> l.sortedBy { it.first } }
    }

    override fun write(f: File) { DataOutputStream(f.outputStream().buffered()).use { o ->
        val p = pieces; o.writeInt(KIND); o.writeInt(size); o.writeInt(if (size == 0) 0 else p.print[0].size)
        for (i in 0 until size) { for (v in intArrayOf(p.from[i], p.to[i], p.run[i], p.lookFrom[i], p.lookTo[i], ear[i])) o.writeInt(v); o.writeFloat(pitch[i]); for (v in p.print[i]) o.writeFloat(v) }
        o.writeInt(two.size); for (r in two) { o.writeInt(r.first); o.writeInt(r.last) }
        o.writeBoolean(seen != null); seen?.write(o)
    } }
    companion object {
        private const val KIND = 0x464A4833
        /** Null when it is of the older kind, see [Heard]. */
        fun read(f: File): Cast? = DataInputStream(f.inputStream().buffered()).use { i ->
            if (i.readInt() != KIND) return null
            val n = i.readInt(); val d = i.readInt(); val v = Array(6) { IntArray(n) }; val pitch = FloatArray(n); val print = Array(n) { k -> for (a in v) a[k] = i.readInt(); pitch[k] = i.readFloat(); FloatArray(d) { i.readFloat() } }
            val two = List(i.readInt()) { i.readInt()..i.readInt() }; Cast(Pieces(v[0], v[1], v[2], v[3], v[4], print), v[5], two, if (i.readBoolean()) Seen.read(i, n) else null, pitch)
        }

        /**
         * Listens and, with a [film], watches. Slow. [x] is the sound at [NET_RATE], -1..1; [step] gets 0..1 and may throw
         * [Cancelled]. What was heard is put into [half], so that it needn't be done again when Android ends the game while it watches.
         */
        fun of(small: VoiceNet, nets: Nets, x: FloatArray, film: Footage?, half: File? = null, step: (Float) -> Unit = {}): Cast {
            val ears = if (film == null) 1f else EARS
            val c = half?.takeIf { it.exists() }?.let { runCatching { read(it) }.getOrNull() } ?: Ear.listen(small, nets, x) { step(it * ears) }.let { (p, two) ->
                Cast(p, Sort(p).people(nets.mean()), two, null, FloatArray(p.size) { Speakers.pitch(x, p.lookFrom[it] * 160, min(x.size, p.lookTo[it] * 160)) })
            }.also { if (half != null) File(half.path + ".new").let { f -> it.write(f); f.renameTo(half) } }
            if (film == null || c.size == 0) return c
            val seen = try { Seen.of(c.pieces, Faces.watch(film, x.size / (NET_RATE / FPS), x, nets) { step(ears + it * (1 - ears)) }) } catch (e: Cancelled) { throw e } catch (e: Throwable) { android.util.Log.w("flapjaw", "looking at faces", e); null } // the ear alone does well too
            return Cast(c.pieces, c.ear, c.two, seen, c.pitch)
        }
        /** The share of the time that listening takes, the rest is watching. */
        private const val EARS = 0.3f
    }
}
