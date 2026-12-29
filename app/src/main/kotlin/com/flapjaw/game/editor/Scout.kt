package com.flapjaw.game.editor

import android.content.Context
import android.net.Uri
import android.util.Log
import com.flapjaw.game.model.Cue
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicIntegerArray
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.*

/** A part of a video that is worth dubbing. Times are in the video's ms, those in [talk] count from [fromMs]. */
class Scene(val fromMs: Int, val toMs: Int, val people: Int, /** Lines per person, who speaks first comes first. */ val talk: List<List<Cue>>, /** The moment to show on a card. */ val stillMs: Int, /** 0..1 */ val score: Float)

/** What [Scout] needs of a video; the tests have their own. */
interface Source {
    /** Pictures spread over the whole video. */
    fun pictures(step: (Float) -> Unit): List<Tiny>
    /** Cuts that can be told without looking closer. */
    fun likelyCuts(): List<Int>
    fun cuts(parts: List<IntRange>, step: (Float) -> Unit): List<Int>
    /** At [NET_RATE], null when there is none. */
    fun sound(fromMs: Int, lengthMs: Int): FloatArray?
    val net: VoiceNet
    /** The player doesn't want to wait any longer: finish with what there is. */
    val hurry: Boolean get() = false
}

/**
 * Finds the scenes of a video that are fun to dub: two to four people taking turns, with pauses, from cut to cut.
 *
 * What is looked at: up to 600 pictures spread over the whole video. Up to 36 minutes are listened to from start to end.
 * Of longer videos, and on slow phones, 10 seconds are heard every now and then (every 40 s in a two-hour film), and a
 * minute around each of the six liveliest places. Exact cuts are only looked for where a scene could begin or end.
 * A video of up to a minute and a half is also offered whole.
 */
object Scout {
    const val MIN_MS = 8_000
    const val MAX_MS = 40_000
    const val WHOLE_MS = 90_000
    private const val LISTEN = VoiceNet.WINDOW / (NET_RATE / 1000) // one listen of the network, 10 s
    private const val CELL = 50 // ms
    private const val PLACES = 6

    /** Set to end the search soon with what there is. */
    @Volatile var hurry = false
    /** The last search left something out: the phone's decoders broke off, or there was no time. */
    @Volatile var half = false

    /** Slow, off the main thread. [step] gets the stage (0 looking at the picture, 1 finding cuts, which also listens for talk, 2 listening for people) and 0..1, and may throw [Cancelled]. The best scenes first, never empty; without speech they have people = 0. */
    fun scenes(ctx: Context, uri: Uri, info: VideoInfo, step: (Int, Float) -> Unit): List<Scene> {
        val eye = Eye(ctx, uri, info); var bad = 0; of = null; kept = emptyMap(); hurry = false; half = false
        return scenes(info.durationMs, object : Source {
            override fun pictures(step: (Float) -> Unit) = eye.pictures({ hurry }, step)
            override fun likelyCuts() = eye.likelyCuts()
            override fun cuts(parts: List<IntRange>, step: (Float) -> Unit) = eye.cuts(parts, if (hurry) 3000 else 20_000, step)
            override fun sound(fromMs: Int, lengthMs: Int): FloatArray? {
                if (!info.hasSound || bad > 2) return null // three failures in a row: it is gone, not just a damaged spot
                try { val t = MediaKit.sound(ctx, uri, fromMs, lengthMs, { SoundTrack(it, lengthMs, true) }) {}; bad = 0; t ?: return null
                    t.mono(); return Voices.toNetRate(Pcm.toAppRate(t.l, t.rate, com.flapjaw.game.audio.msToSamples(lengthMs)))
                } catch (e: Exception) { bad++; Log.w("flapjaw", "no sound at $fromMs", e); return null }
            }
            override val net by lazy { VoiceNet(ctx.assets.open("voices/model.bin")) }
            override val hurry get() = Scout.hurry
        }, step).also { of = uri; half = bad > 2 || eye.broke || hurry }
    }

    /** Who was heard in a scene, to make the clip with the same people as on its card and without listening again. */
    class Known(val heard: Heard, val who: IntArray, val count: Int, val cuts: List<Int>)
    @Volatile private var kept: Map<Pair<Int, Int>, Known> = emptyMap()
    @Volatile private var of: Uri? = null
    fun known(uri: Uri, fromMs: Int, toMs: Int): Known? = if (uri == of) kept[fromMs to toMs] else null

    /** Every cut of a video up to a few minutes long; of longer ones those found in half a minute. */
    fun cuts(ctx: Context, uri: Uri, info: VideoInfo, step: (Float) -> Unit): IntArray = Eye(ctx, uri, info).cuts(listOf(0..info.durationMs), 30_000, step).toIntArray()

    fun scenes(total: Int, src: Source, step: (Int, Float) -> Unit): List<Scene> {
        step(0, 0f); val (pics, heard) = lookAndHear(total, src, step); val known = src.likelyCuts(); step(1, 0.8f)
        var spots = apart(heard.flatMap { spots(it, known, total) }.sortedByDescending { it.score }, PLACES)
        val exact = src.cuts(spots.flatMap { listOf(it.start, it.end) }.filter { r -> known.none { it in r } }) { step(1, 0.8f + 0.2f * it) } + known
        step(2, 0f)
        // A short video is mostly sent around because all of it is good
        if (total <= WHOLE_MS && spots.isNotEmpty()) spots = listOf(Spot(0..0, total..total, 0, total, 0f)) + spots.filter { s -> ends(s, exact, total).let { it.last - it.first } < 0.8f * total }
        val t = System.nanoTime(); val parts = ArrayList<Part>()
        for ((i, s) in spots.withIndex()) { if (parts.isNotEmpty() && (src.hurry || System.nanoTime() - t > 30e9)) break; listen(s, ends(s, exact, total), exact, src) { step(2, (i + it) / spots.size) }?.let { parts += it } }
        // The scenes of a film share their people, and all of it together tells them apart better than each scene alone
        fun whole(from: Int, to: Int) = from == 0 && to == total
        val (all, some) = parts.partition { whole(it.from, it.to) }; val (who, _) = Speakers.sort(Heard.joined(some.map { it.heard }), most = 2 * MAX_ROLES); var at = 0; var most = 0; val know = ArrayList<Pair<Scene, Known>>()
        for (p in some + all) {
            // The whole video is sorted by itself, or its pieces would count twice; but nobody in a scene can be missing from it
            val (mine, m) = if (whole(p.from, p.to)) Speakers.sort(p.heard).let { Speakers.fewer(p.heard, it.first) }.let { if (it.second < most) Speakers.sort(p.heard, most) else it }
                else Speakers.fewer(p.heard, who.copyOfRange(at, at + p.heard.size)).let { if (it.second <= MAX_ROLES) it else Speakers.sort(p.heard) }.also { at += p.heard.size; most = max(most, it.second) }
            val k = Known(p.heard, mine, m, p.cuts)
            scene(p, k, pics)?.let { know += it to k }
        }
        kept = know.associate { (s, k) -> (s.fromMs to s.toMs) to k }; val (entire, cut) = know.map { it.first }.partition { whole(it.fromMs, it.toMs) }; val found = cut.sortedByDescending { it.score }
        val best = found.filterIndexed { i, s -> i < 3 || s.score > 0.5f * found[0].score }.ifEmpty { if (entire.isEmpty()) silent(total, pics, known, src) { step(2, it) } else emptyList() }
        // First, so its mark is the highest
        val first = entire.firstOrNull() ?: if (total <= WHOLE_MS && best.none { whole(it.fromMs, it.toMs) }) Scene(0, total, 0, emptyList(), still(pics, 0, total, emptyList()), 0f) else null
        return (listOfNotNull(first?.run { Scene(0, total, people, talk, stillMs, 1f) }) + best).take(6)
    }

    /** Both at once where there are cores for it, or the player would wait for one after the other. */
    private fun lookAndHear(total: Int, src: Source, step: (Int, Float) -> Unit): Pair<List<Tiny>, List<Stretch>> {
        val stop = AtomicBoolean(); val far = AtomicIntegerArray(2); val pics = AtomicReference<List<Tiny>>(); val heard = AtomicReference<List<Stretch>>()
        fun at(k: Int): (Float) -> Unit = { if (stop.get()) throw Cancelled(); far.set(k, (it * 999).toInt()) }
        Speakers.parallel(2, { try { if (pics.get() == null) step(0, far.get(0) / 1000f) else step(1, 0.8f * far.get(1) / 1000) } catch (e: Throwable) { stop.set(true); throw e } }) {
            if (it == 0) pics.set(src.pictures(at(0))) else heard.set(hear(total, src, at(1)))
        }
        return pics.get() to heard.get()
    }

    // ---- where somebody talks ----
    /** A stretch that was listened to, in cells of [CELL] ms: who talks as bits, which mean the same person only within one listen, and how loud it is in dB. */
    private class Stretch(val from: Int, val who: ByteArray, val loud: FloatArray)

    private fun hear(total: Int, src: Source, step: (Float) -> Unit): List<Stretch> {
        fun at(from: Int, listens: Int, step: (Float) -> Unit): Stretch? {
            val x = src.sound(from, min(listens * LISTEN, total - from)) ?: return null; if (x.size < NET_RATE / 2) return null
            val net = src.net; val per = LISTEN / CELL; val who = ByteArray(x.size / (NET_RATE / 1000 * CELL)); val n = NET_RATE / 1000 * CELL
            val loud = FloatArray(who.size) { c -> var s = 0f; for (i in c * n until (c + 1) * n) s += x[i] * x[i]; 10 * log10(s / n + 1e-9f) }
            Speakers.parallel((who.size + per - 1) / per, step) { w ->
                if ((w * per until min(who.size, (w + 1) * per)).all { loud[it] < -60 }) return@parallel // nothing to hear
                val b = net.who(x, w * VoiceNet.WINDOW); for (c in w * per until min(who.size, (w + 1) * per)) who[c] = b[(((c - w * per + 0.5f) * n - VoiceNet.FIRST) / VoiceNet.STEP).roundToInt().coerceIn(0, b.size - 1)]
            }
            return Stretch(from, who, loud)
        }
        // The first minute shows how fast this phone is; about 45 s may go into this, with the places below, and a minute or so on the slowest
        val t = System.nanoTime(); fun spent() = (System.nanoTime() - t) / 1e6f
        val first = at(0, 6) { step(0f) }; val each = spent() / 6
        val can = min(180f, 45_000 / max(1f, each) - 6 * PLACES).toInt().coerceAtLeast(12); val all = (total + LISTEN - 1) / LISTEN
        if (all <= 6) return listOfNotNull(first)
        if (all <= can + 6 * PLACES) {
            val l = arrayListOf(first); for (f in 6 * LISTEN until total step 6 * LISTEN) { if (src.hurry || spent() > 75_000) break; step(f.toFloat() / total); l += at(f, 6) { step(f.toFloat() / total) } }
            // Put together again; a part that couldn't be read is silence
            val c = total / CELL; val who = ByteArray(c); val loud = FloatArray(c) { -90f }
            l.forEachIndexed { i, s -> if (s != null) for (k in s.who.indices) { val q = i * 6 * LISTEN / CELL + k; if (q < c) { who[q] = s.who[k]; loud[q] = s.loud[k] } } }
            return listOf(Stretch(0, who, loud))
        }
        val taste = ArrayList<Stretch>()
        for ((k, i) in spread(can).withIndex()) { if (src.hurry || k >= 12 && spent() > 40_000) break; step(0.7f * k / can); at((i * (total - LISTEN).toLong() / max(1, can - 1)).toInt(), 1) {}?.let { taste += it } }
        val live = taste.sortedByDescending { s -> val r = runs(s.who); r.sumOf { it.to - it.from }.toFloat() / s.who.size + 0.3f * changes(s.who, r, 0, s.who.size) }
        val near = ArrayList<Int>(); for (s in live) if (near.size < PLACES && s.who.any { it.toInt() != 0 } && near.all { abs(it - s.from) > 60_000 }) near += s.from
        val out = ArrayList<Stretch>(); for ((i, f) in near.withIndex()) { if (out.isNotEmpty() && (src.hurry || spent() > 60_000)) break; step(0.7f + 0.3f * i / near.size); at((f - 25_000).coerceIn(0, max(0, total - 6 * LISTEN)), 6) {}?.let { out += it } }
        return out.ifEmpty { listOfNotNull(first) }
    }

    private class Run(val from: Int, val to: Int)
    /** Stretches of talk in cells, short breaths included. */
    private fun runs(who: ByteArray): List<Run> {
        val r = ArrayList<Run>(); var s = -1
        for (c in 0..who.size) { val on = c < who.size && who[c].toInt() != 0; if (on && s < 0) s = c; if (!on && s >= 0) { if (r.isNotEmpty() && s - r.last().to < 7) r[r.size - 1] = Run(r.last().from, c) else r += Run(s, c); s = -1 } }
        return r.filter { it.to - it.from >= 4 }
    }
    /** How often another person goes on talking, as far as a single listen can tell. */
    private fun changes(who: ByteArray, runs: List<Run>, from: Int, to: Int): Int {
        var n = 0; var last = 0; var listen = -1
        for (r in runs) if (r.from >= from && r.to <= to) for (c in r.from until r.to) { val b = who[c].toInt(); if (Integer.bitCount(b) != 1) continue; val l = c / (LISTEN / CELL); if (l != listen) { listen = l; last = b } else if (b != last) { n++; last = b } }
        return n
    }

    /** A scene still open at both ends: it can begin and end anywhere in [start] and [end], where nobody talks. [first] and [last] are the edges of the talk. */
    private class Spot(val start: IntRange, val end: IntRange, val first: Int, val last: Int, val score: Float)

    private fun spots(s: Stretch, known: List<Int>, total: Int): List<Spot> {
        val r = runs(s.who); if (r.isEmpty()) return emptyList(); val out = ArrayList<Spot>()
        val talk = IntArray(s.who.size + 1); val both = IntArray(s.who.size + 1); for (c in s.who.indices) { talk[c + 1] = talk[c] + (if (s.who[c].toInt() != 0) 1 else 0); both[c + 1] = both[c] + (if (Integer.bitCount(s.who[c].toInt()) > 1) 1 else 0) }
        fun ms(c: Int) = s.from + c * CELL
        val stop = min(total, ms(s.who.size))
        fun gap(i: Int) = (if (i >= r.size) stop else ms(r[i].from)) - (if (i == 0) s.from else ms(r[i - 1].to)) // before run i
        for (pause in intArrayOf(500, 250)) {
            for (i in r.indices) if (i == 0 || gap(i) >= pause) for (j in i until r.size) {
                val a = ms(r[i].from); val b = ms(r[j].to); if (b - a > MAX_MS - 800) break; if (j < r.size - 1 && gap(j + 1) < pause) continue
                val lo = if (i == 0) s.from else ms(r[i - 1].to) + 80; val hi = if (j == r.size - 1) stop else ms(r[j + 1].from) - 80
                if (hi - lo < min(MIN_MS, total)) continue
                val cells = r[j].to - r[i].from; val len = max(cells * CELL + 1200, MIN_MS) / 1000f
                val share = (talk[r[j].to] - talk[r[i].from]) * CELL / 1000f / len; val turns = changes(s.who, r, r[i].from, r[j].to) * 10 / len; val over = both[r[j].to] - both[r[i].from]
                val rest = (i until j).maxOfOrNull { gap(it + 1) } ?: 0; val alone = (i..j).maxOf { r[it].to - r[it].from } * CELL
                val score = 1.2f * hill(share, 0.25f, 0.5f, 0.85f, 1f) + min(1f, turns / 3) + 0.7f * hill(len, 6f, 20f, 36f, 46f) - 2f * over / cells - 0.5f * ((rest - 4000) / 6000f).coerceIn(0f, 1f) -
                    0.3f * ((alone - 9000) / 10_000f).coerceIn(0f, 1f) - 0.4f * noisy(s, r, r[i].from, r[j].to) + (if (known.any { it in lo..a }) 0.1f else 0f) + (if (known.any { it in b..hi }) 0.1f else 0f)
                val room = max(4000, MIN_MS - (b - a)); out += Spot(max(lo, a - room)..max(lo, a - 50), min(hi, b + 50)..min(hi, b + room), a, b, score)
            }
            if (out.isNotEmpty()) break // else people talk without a pause, or over music that sounds like it
        }
        return out
    }
    private fun hill(x: Float, a: Float, b: Float, c: Float, d: Float) = if (x < b) ((x - a) / (b - a)).coerceIn(0f, 1f) else ((d - x) / (d - c)).coerceIn(0f, 1f)
    /** 1 when the pauses are as loud as the talk, 0 when they are quiet: loud music hides words and is hard to keep without them. */
    private fun noisy(s: Stretch, r: List<Run>, from: Int, to: Int): Float {
        val on = ArrayList<Float>(); val off = ArrayList<Float>(); var k = 0
        for (c in from until to) { while (k < r.size && r[k].to <= c) k++; (if (k < r.size && c >= r[k].from) on else off) += s.loud[c] }
        if (off.size < 6 || on.isEmpty()) return 0f; on.sort(); off.sort(); return 1 - ((on[on.size / 2] - off[off.size / 2] - 4) / 14).coerceIn(0f, 1f)
    }

    /** The best of a sorted list that don't have more than a quarter in common. */
    private fun apart(l: List<Spot>, n: Int): List<Spot> {
        val r = ArrayList<Spot>()
        for (s in l) { if (r.size == n) break; if (r.all { min(it.last, s.last) - max(it.first, s.first) < min(it.last - it.first, s.last - s.first) / 4 }) r += s }
        return r
    }

    // ---- who it is ----
    /** Where a scene begins and ends: on the cut nearest to the talk, else a breath away from it. */
    private fun ends(s: Spot, cuts: List<Int>, total: Int): IntRange {
        var a = cuts.filter { it in s.start }.maxOrNull() ?: max(s.start.first, s.first - 700); var b = cuts.filter { it in s.end && it > s.last + 200 }.minOrNull() ?: min(s.end.last, s.last + 900)
        val more = MIN_MS - (b - a); if (more > 0) { a = max(s.start.first, a - more / 2); b = min(s.end.last, max(b, a + MIN_MS)); a = max(s.start.first, min(a, b - MIN_MS)) }
        return a..min(b, min(total, a + max(MAX_MS, s.last - s.first)))
    }
    private fun listen(s: Spot, part: IntRange, cuts: List<Int>, src: Source, step: (Float) -> Unit): Part? {
        val a = part.first; val b = part.last; val x = src.sound(a, b - a) ?: return null; return Part(a, b, s.score, Speakers.listen(src.net, x, step), cuts.filter { it in a..b }.map { it - a })
    }
    private class Part(val from: Int, val to: Int, val score: Float, val heard: Heard, val cuts: List<Int>)

    private fun scene(p: Part, k: Known, pics: List<Tiny>): Scene? {
        val a = p.from; val b = p.to
        val talk = Speakers.turns(k.heard, k.who, k.count).map { Speakers.lines(it, b - a, k.cuts) }.filter { it.isNotEmpty() }.sortedBy { it[0].startMs }; if (talk.isEmpty()) return null
        val all = talk.flatMapIndexed { i, l -> l.map { i to it } }.sortedBy { it.second.startMs }; val turns = all.zipWithNext().count { (p, q) -> p.first != q.first } * 10_000f / (b - a)
        val fit = when (talk.size) { 1 -> 0.45f; 2, 3 -> 1f; 4 -> 0.95f; else -> 0.8f }
        return Scene(a, b, talk.size, talk, still(pics, a, b, all.map { it.second }), (fit * (0.6f * (p.score / 2.9f).coerceIn(0f, 1f) + 0.4f * min(1f, turns / 3))).coerceIn(0.01f, 1f))
    }

    // ---- by the picture ----
    /** How much there is to see. */
    private fun looks(t: Tiny) = if (t.black) 0f else 2 * min(0.3f, t.spread) + min(0.3f, t.colour) + 0.4f * hill(t.light, 0.05f, 0.25f, 0.75f, 1f)
    private fun still(pics: List<Tiny>, a: Int, b: Int, talk: List<Cue>) =
        pics.filter { it.ms in a + 200..b - 200 }.maxByOrNull { p -> looks(p) + (if (talk.any { p.ms - a in it.startMs..it.endMs }) 0.2f else 0f) }?.ms ?: talk.firstOrNull()?.let { a + (it.startMs + it.endMs) / 2 } ?: ((a + b) / 2)

    /** Good-looking, lively parts of a video in which nobody talks. */
    private fun silent(total: Int, pics: List<Tiny>, known: List<Int>, src: Source, step: (Float) -> Unit): List<Scene> {
        if (total <= MIN_MS * 3 / 2) return listOf(Scene(0, total, 0, emptyList(), still(pics, 0, total, emptyList()), 0.1f))
        val len = (total / 4).coerceIn(MIN_MS, 20_000); val hop = max(1000, total / 400)
        val all = (0..total - len step hop).map { a ->
            val p = pics.filter { it.ms in a until a + len }; val nice = if (p.isEmpty()) 0f else p.sumOf { looks(it).toDouble() }.toFloat() / p.size; val busy = p.zipWithNext { x, y -> x.unlike(y) }.let { if (it.isEmpty()) 0f else it.sum() / it.size }
            Spot(max(0, a - 2500)..a + 2500, a + len - 2500..min(total, a + len + 2500), a, a + len, nice + 0.6f * busy)
        }.sortedByDescending { it.score }
        val spots = apart(all, 5); val cuts = src.cuts(spots.flatMap { listOf(it.start, it.end) }.filter { r -> known.none { it in r } }, step) + known
        return spots.map { s ->
            val a = cuts.filter { it in s.start }.minByOrNull { abs(it - s.first) } ?: s.first; val b = (cuts.filter { it in s.end }.minByOrNull { abs(it - s.last) } ?: s.last).coerceIn(a + min(MIN_MS, total - a), total)
            Scene(a, b, 0, emptyList(), still(pics, a, b, emptyList()), (0.1f + 0.2f * s.score).coerceIn(0.01f, 0.4f))
        }
    }
}
