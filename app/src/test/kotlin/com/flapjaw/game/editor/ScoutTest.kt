package com.flapjaw.game.editor

import org.junit.Assert.*
import org.junit.Test
import java.util.Random
import kotlin.math.*

/** Made-up pictures: a pattern of light per [shot] that wanders a little with time. */
private fun pic(ms: Int, shot: Int, light: Float = 1f, move: Double = ms / 4000.0) = Tiny(ms, ByteArray(Tiny.SIZE) { i ->
    val r = Random(shot * 977L); val a = r.nextDouble() * 6 + 2; val b = r.nextDouble() * 6 - 3; val c = r.nextInt(80) - 40
    if (i < Tiny.LUMA) ((110 + 80 * sin(a * (i % Tiny.W) / 32.0 * 2 + b * (i / Tiny.W) / 18.0 * 3 + move)) * light).toInt().toByte() else (128 + (if (i < Tiny.LUMA * 5 / 4) c else -c) * light).toInt().toByte()
})

class ScoutTest {
    private fun film(n: Int, at: (Int) -> Tiny) = List(n) { at(it * 40) }
    @Test fun findsCutsButNotMovement() {
        assertEquals(listOf(2000, 3200), Cuts.among(film(150) { pic(it, if (it < 2000) 1 else if (it < 3200) 2 else 3) }))
        assertEquals("a moving camera", emptyList<Int>(), Cuts.among(film(150) { pic(it, 1, move = it / 250.0) }))
        assertEquals("a flash", emptyList<Int>(), Cuts.among(film(100) { if (it == 2000) Tiny(it, ByteArray(Tiny.SIZE) { i -> if (i < Tiny.LUMA) -6 else -128 }) else pic(it, 1) }))
        assertEquals(emptyList<Int>(), Cuts.among(emptyList())); assertEquals(emptyList<Int>(), Cuts.among(film(2) { pic(it, it) }))
    }
    @Test fun findsSlowChanges() {
        val black = Cuts.among(film(100) { pic(it, if (it < 2000) 1 else 2, min(1f, abs(it - 2000) / 500f)) }); assertEquals("$black", 1, black.size); assertEquals(2000f, black[0].toFloat(), 80f)
        val melt = Cuts.among(film(100) { t -> val k = ((t - 1700) / 600f).coerceIn(0f, 1f); val a = pic(t, 1); val b = pic(t, 2); Tiny(t, ByteArray(Tiny.SIZE) { ((a.v[it].toInt() and 255) * (1 - k) + (b.v[it].toInt() and 255) * k).toInt().toByte() }) })
        assertEquals("$melt", 1, melt.size); assertEquals(2000f, melt[0].toFloat(), 250f)
    }

    /** A film with a new shot every few seconds and the talk of [VoiceNetTest] at [talks]. */
    private class Pretend(val total: Int, val talks: List<Int>, val shots: List<Int>, val hears: Boolean = true) : Source {
        var heard = 0L; var looked = 0L
        fun shot(ms: Int) = shots.count { it <= ms }
        override fun pictures(step: (Float) -> Unit) = (0 until total step max(2000, total / 600)).map { step(it / total.toFloat()); pic(it, shot(it)) }
        override fun likelyCuts() = emptyList<Int>()
        override fun cuts(parts: List<IntRange>, step: (Float) -> Unit) = parts.flatMap { r -> looked += r.last - r.first; shots.filter { it in r } }.distinct()
        override fun sound(fromMs: Int, lengthMs: Int): FloatArray? {
            heard += lengthMs; if (!hears) return null; val t = VoiceNetTest.talk; val a = fromMs * 16
            return FloatArray(lengthMs * 16) { i -> talks.firstNotNullOfOrNull { s -> t.getOrNull(a + i - s * 16) } ?: 0f }
        }
        override val net get() = VoiceNetTest.net
    }
    private fun check(p: Pretend, l: List<Scene>) {
        assertTrue(l.size in 1..6)
        for (s in l) { assertTrue("${s.fromMs}..${s.toMs}", s.fromMs in 0 until s.toMs && s.toMs <= p.total && s.stillMs in s.fromMs..s.toMs && (s.toMs - s.fromMs in min(Scout.MIN_MS, p.total)..Scout.MAX_MS || s.fromMs == 0 && s.toMs == p.total)); assertTrue(s.score in 0f..1f); assertEquals(s.people, s.talk.size); for (c in s.talk.flatten()) assertTrue(c.startMs >= 0 && c.endMs <= s.toMs - s.fromMs) }
        assertEquals(l.map { it.score }.sortedDescending(), l.map { it.score })
    }

    @Test fun findsTheTalkAndItsCuts() {
        val p = Pretend(100_000, listOf(20_000, 60_000), listOf(5000, 19_800, 31_000, 45_000, 59_700, 70_500, 90_000)); val seen = ArrayList<Pair<Int, Float>>()
        val l = Scout.scenes(100_000, p) { s, f -> seen += s to f }; check(p, l)
        assertEquals(listOf(19_800 to 31_000, 59_700 to 70_500), l.map { it.fromMs to it.toMs }.sortedBy { it.first }.take(2)); assertTrue("${l[0].people}", l[0].people in 1..3)
        assertEquals(seen.map { it.first }.sorted(), seen.map { it.first }); assertEquals(setOf(0, 1, 2), seen.map { it.first }.toSet()); assertTrue(seen.all { it.second in 0f..1f })
    }
    @Test fun videosWithoutTalkHaveScenesToo() {
        for ((total, hears) in listOf(120_000 to true, 120_000 to false, 9000 to false, 900 to true, 13_000 to false)) { val p = Pretend(total, emptyList(), (4000 until total step 7000).toList(), hears); val l = Scout.scenes(total, p) { _, _ -> }; check(p, l); assertTrue(l.all { it.people == 0 && it.talk.isEmpty() }); if (total == 120_000) assertTrue("${l.size}", l.size >= 3) }
        // Nothing can be seen or heard
        val blind = object : Source { override fun pictures(step: (Float) -> Unit) = emptyList<Tiny>(); override fun likelyCuts() = emptyList<Int>(); override fun cuts(parts: List<IntRange>, step: (Float) -> Unit) = emptyList<Int>(); override fun sound(fromMs: Int, lengthMs: Int): FloatArray? = null; override val net get() = VoiceNetTest.net }
        assertTrue(Scout.scenes(60_000, blind) { _, _ -> }.isNotEmpty())
    }
    @Test fun aLongFilmIsOnlyTasted() {
        val p = Pretend(7_200_000, listOf(3_600_000 + 5000), listOf(3_600_000)); val l = Scout.scenes(p.total, p) { _, _ -> }; check(p, l)
        assertTrue("${p.heard / 60_000} minutes heard", p.heard < 45 * 60_000); assertTrue("${p.looked / 1000} s looked at", p.looked < 180_000)
    }
    @Test fun aShortVideoIsOfferedWhole() {
        // Little talk near the start used to give a scene of six seconds
        for (talks in listOf(listOf(-6500), listOf(12_000, 36_000), emptyList())) { val p = Pretend(50_000, talks, listOf(3000, 22_000)); val l = Scout.scenes(p.total, p) { _, _ -> }; check(p, l); assertEquals(0 to 50_000, l[0].fromMs to l[0].toMs); assertEquals(talks.isEmpty(), l[0].talk.isEmpty()); assertTrue(l.drop(1).all { it.toMs - it.fromMs < 40_000 }) }
        val p = Pretend(100_000, listOf(-6500, 50_000), emptyList()); check(p, Scout.scenes(p.total, p) { _, _ -> })
    }
    @Test fun aPlayerInAHurryGetsWhatThereIs() {
        val p = Pretend(3_600_000, listOf(20_000, 1_800_000), listOf(19_000)); val quick = object : Source by p { override val hurry get() = true }; val l = Scout.scenes(p.total, quick) { _, _ -> }; check(p, l)
        assertEquals(1, l.count { it.people > 0 }); assertTrue("${p.heard}", p.heard < 120_000)
    }
    @Test fun spreadsOut() { for (n in listOf(0, 1, 5, 8, 600)) assertEquals((0 until n).toList(), spread(n).sorted()); val s = spread(600).take(40).sorted(); assertTrue(s.first() < 20 && s.last() > 570 && s.zipWithNext().all { (a, b) -> b - a < 40 }) }
    @Test fun canBeStopped() { for (stage in 0..2) assertThrows(Cancelled::class.java) { Scout.scenes(60_000, Pretend(60_000, listOf(20_000), listOf(19_000))) { s, _ -> if (s == stage) throw Cancelled() } } }
}
