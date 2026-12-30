package com.flapjaw.game.editor

import com.flapjaw.game.model.Cue
import com.flapjaw.game.model.Role
import com.flapjaw.game.audio.RATE
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.util.Random
import kotlin.math.*

/** Something heard without hearing anything: [says] are person, start and end in ms; pieces are cut like the real ones. */
fun heardOf(lengthMs: Int, says: List<Triple<Int, Int, Int>>, unlike: Float = 0.8f, seed: Long = 1, pitch: (Int) -> Float = { 0f }): Heard {
    val rnd = Random(seed); val n = lengthMs * 16 / VoiceNet.STEP; val talk = ByteArray(n); val from = ArrayList<Int>(); val to = ArrayList<Int>(); val run = ArrayList<Int>(); val who = ArrayList<Int>()
    fun unit(v: FloatArray) = v.apply { val s = sqrt(v.sumOf { (it * it).toDouble() }).toFloat(); for (i in v.indices) v[i] /= s }
    fun any() = unit(FloatArray(VoiceNet.SIZE) { rnd.nextGaussian().toFloat() })
    val people = List(12) { any() }; fun f(ms: Int) = min(n, ms * 16 / VoiceNet.STEP)
    says.forEachIndexed { r, (p, a, b) ->
        for (t in f(a) until f(b)) talk[t] = (talk[t].toInt() or (1 shl p % 3)).toByte()
        val k = max(1, ((b - a) / 1800f).roundToInt()); for (i in 0 until k) { from += f(a + (b - a) * i / k); to += f(a + (b - a) * (i + 1) / k); run += r; who += p }
    }
    return Heard(talk, ShortArray(n) { (it / 300).toShort() }, from.toIntArray(), to.toIntArray(), run.toIntArray(), Array(who.size) { i -> val e = any(); unit(FloatArray(VoiceNet.SIZE) { people[who[i]][it] + unlike * e[it] }) }, FloatArray(who.size) { pitch(who[it]) })
}

/** The same as the bigger networks leave it: a piece every 0.2 s and voices that can't be mistaken. */
fun castOf(says: List<Triple<Int, Int, Int>>, seen: Seen? = null, unlike: Float = 0.3f, pitch: (Int) -> Float = { 0f }): Cast {
    val l = says.flatMapIndexed { r, (p, a, b) -> val k = max(1, (b - a) / 200); List(k) { i -> intArrayOf((a + (b - a) * i / k) / 10, (a + (b - a) * (i + 1) / k) / 10, r, p) } }; val rnd = Random(3)
    fun unit(v: FloatArray) = v.apply { val s = sqrt(v.sumOf { (it * it).toDouble() }).toFloat(); for (i in v.indices) v[i] /= s }
    fun any() = unit(FloatArray(704) { rnd.nextGaussian().toFloat() })
    val people = List(8) { any() }
    fun row(k: Int) = IntArray(l.size) { l[it][k] }
    val print = Array(l.size) { i -> val e = any(); val v = people[l[i][3]]; unit(FloatArray(704) { v[it] + unlike * e[it] }) }
    return Cast(Pieces(row(0), row(1), row(2), row(0), row(1), print), row(3), emptyList(), seen, FloatArray(l.size) { pitch(l[it][3]) })
}

class SpeakersTest {
    private fun chat(people: Int, turns: Int, seed: Long = 5): List<Triple<Int, Int, Int>> { val r = Random(seed); var t = 500; var p = 0; return List(turns) { p = if (it < 3 * people) it % people else (p + 1 + r.nextInt(max(1, people - 1))) % people; val a = t; t += 900 + r.nextInt(3500); Triple(p, a, t).also { t += 200 + r.nextInt(700) } } }

    @Test fun countsPeople() {
        for (n in 1..6) for (seed in 1L..4L) { val says = chat(n, 24, seed); val h = heardOf(110_000, says, seed = seed); val (who, k) = Speakers.sort(h); assertEquals("$n people, seed $seed", n, k)
            // Everybody has a number of their own
            assertEquals(n, h.from.indices.map { i -> says[h.run[i]].first to who[i] }.toSet().size)
            assertArrayEquals(who, Speakers.sort(h).first) }
    }
    @Test fun theCountCanBeSaid() {
        val h = heardOf(110_000, chat(4, 24))
        for (n in 1..6) assertEquals(n, Speakers.sort(h, n).second)
        val two = heardOf(5000, listOf(Triple(0, 0, 900), Triple(1, 1200, 2000))); assertEquals(2, Speakers.sort(two, 6).second)
        assertEquals(0, Speakers.sort(heardOf(5000, emptyList())).second); assertEquals(1, Speakers.sort(heardOf(5000, listOf(Triple(0, 0, 400)))).second)
    }
    @Test fun aCoughIsNotAPerson() {
        val h = heardOf(60_000, chat(2, 10) + Triple(7, 55_000, 56_200)); val (who, n) = Speakers.sort(h); assertEquals(2, n); assertTrue(who.last() in 0..1)
        assertEquals("fair groups come first", 2, Speakers.sort(h, 2).second)
    }
    @Test fun turnsFollowWhoWasHeard() {
        // The second starts before the first has finished
        val h = heardOf(12_000, listOf(Triple(0, 1000, 4000), Triple(1, 3600, 7000), Triple(0, 8000, 10_000), Triple(1, 10_500, 11_500))).let { x ->
            // As when listening for real: pieces only where one talks alone
            val a = 3600 * 16 / 270; val b = 4000 * 16 / 270; val to = x.to.clone(); val from = x.from.clone(); for (i in from.indices) { if (to[i] in a..b) to[i] = a; if (from[i] in a until b) from[i] = b }; Heard(x.talk, x.look, from, to, x.run, x.print, x.pitch) }
        val (who, n) = Speakers.sort(h, 2); val t = Speakers.turns(h, who, n).sortedBy { it[0].first }
        fun near(want: Int, got: Int) = assertTrue("$got, not $want", abs(want - got) < 60)
        assertEquals(listOf(2, 2), t.map { it.size }); near(1000, t[0][0].first); near(4000, t[0][0].last); near(3600, t[1][0].first); near(7000, t[1][0].last); near(10_500, t[1][1].first)
        assertEquals(listOf<List<IntRange>>(emptyList()), Speakers.turns(heardOf(3000, emptyList()), IntArray(0), 1))
    }
    @Test fun linesAreReadyToDub() {
        val l = Speakers.lines(listOf(0..1000, 1300..2000, 2900..2950, 4000..4210, 9000..9990), 10_000).map { it.startMs to it.endMs }
        assertEquals(listOf(0 to 2100, 3940 to 4540, 8940 to 10_000), l)
        val many = Speakers.lines((0 until 200).map { it * 1000..it * 1000 + 400 }, 210_000); assertTrue("${many.size}", many.size in 1..MAX_CUES); assertTrue("the end isn't cut off", many.last().endMs > 190_000)
    }
    @Test fun longSpeechIsPartedAndShortCallsGetTime() {
        assertEquals("at the longest breath", listOf(0 to 4100, 4340 to 9100), Speakers.lines(listOf(0..2000, 2100..4000, 4400..9000), 9100).map { it.startMs to it.endMs })
        val cut = Speakers.lines(listOf(1000..13_000), 20_000, listOf(6500)).map { it.startMs to it.endMs }; assertEquals(2, cut.size); assertEquals(6500, cut[0].second, 0); assertEquals(6500, cut[1].first, 0)
        assertEquals("nowhere to part it", 1, Speakers.lines(listOf(1000..13_000), 20_000).size)
        for (c in Speakers.lines(listOf(100..350, 1000..1300, 5000..5250), 5300)) assertTrue("$c", c.endMs - c.startMs >= 560)
        val l = Speakers.lines(listOf(0..700, 1160..1400, 1860..2500), 3000); assertTrue("$l", l.zipWithNext().all { (a, b) -> a.endMs <= b.startMs })
    }
    @Test fun quickBanterIsNotOnePerson() {
        val h = heardOf(30_000, (0 until 24).map { Triple(it % 2, it * 1200, it * 1200 + 800) }); assertEquals(2, Speakers.sort(h).second)
    }
    @Test fun whoAListenToldApartStaysApart() {
        // Voices so alike that the prints alone make them one
        val a = FloatArray(VoiceNet.SIZE) { if (it == 0) 1f else 0f }; val b = FloatArray(VoiceNet.SIZE) { if (it == 0) 0.5f else if (it == 1) 0.866f else 0f }
        fun h(told: Boolean) = Heard(ByteArray(2000), ShortArray(2000), IntArray(12) { it * 150 }, IntArray(12) { it * 150 + 120 }, IntArray(12) { it }, Array(12) { if (it % 2 == 0) a else b }, FloatArray(12), Array(12) { intArrayOf(it / 4 * 4 + (if (told) it % 2 else 0)) })
        assertEquals(1, Speakers.sort(h(false)).second); assertEquals(2, Speakers.sort(h(true)).second)
    }
    @Test fun scenesOfOneFilmShareTheirPeople() {
        val l = listOf(Triple(0, 0, 3000), Triple(1, 3500, 7000), Triple(0, 7500, 10_000), Triple(1, 12_000, 15_000)); val x = heardOf(20_000, l); val y = heardOf(20_000, l); val j = Heard.joined(listOf(x, y))
        val (who, n) = Speakers.sort(j); assertEquals(2, n); assertArrayEquals(who.copyOfRange(0, x.size), who.copyOfRange(x.size, j.size)); assertTrue(j.from[x.size] >= j.to[x.size - 1])
    }
    @Test fun oneRoleBecomesTwo() {
        val h = heardOf(40_000, listOf(Triple(0, 1000, 4000), Triple(1, 5000, 8000), Triple(0, 9000, 12_000), Triple(1, 12_000, 15_000), Triple(2, 20_000, 26_000)))
        val s = Speakers.split(h, listOf(Cue(900, 4100, "hint"), Cue(4900, 8100), Cue(8900, 15_100)), 40_000)!!.sortedBy { it[0].startMs }
        assertEquals("hint", s[0][0].hint); assertEquals(listOf(2, 2), s.map { it.size }); assertEquals(12_000, s[0][1].endMs, 60); assertEquals(12_000, s[1][1].startMs, 60); assertEquals(15_100, s[1][1].endMs)
        assertNull(Speakers.split(h, listOf(Cue(30_000, 32_000)), 40_000))
    }
    private fun assertEquals(want: Int, got: Int, near: Int) = assertTrue("$got, not $want", abs(want - got) <= near)
    @Test fun rolesMergeAndSplit() {
        val d = Draft(lengthMs = 10_000, roles = listOf(Role("A", "", 1, listOf(Cue(0, 1000, "a"), Cue(5000, 6000))), Role("B", "", 2, listOf(Cue(800, 2000), Cue(7000, 8000, "b"))), Role("Voice 1", "", 3, listOf(Cue(1, 2)))))
        val m = d.mergeRoles(0, 1); assertEquals(listOf("B", "Voice 1"), m.roles.map { it.name }); assertEquals(listOf(Cue(0, 2000, "a"), Cue(5000, 6000), Cue(7000, 8000, "b")), m.roles[0].cues)
        val s = d.splitRole(0, d.roles[0].cues.map { listOf(it) }, 9); assertEquals(listOf(1, 2, 1, 1), s.roles.map { it.cues.size }); assertEquals(9, s.roles[3].color)
    }
    @Test fun whatWasHeardIsKept() {
        val h = heardOf(20_000, chat(3, 5)) { 100f + it }; val f = File.createTempFile("heard", null); h.write(f); val g = Heard.read(f); f.delete()
        assertArrayEquals(h.talk, g.talk); assertArrayEquals(h.look, g.look); assertArrayEquals(h.from, g.from); assertArrayEquals(h.to, g.to); assertArrayEquals(h.run, g.run); assertArrayEquals(h.pitch, g.pitch, 0f); assertTrue(h.print.contentDeepEquals(g.print)); assertTrue(h.local.contentDeepEquals(g.local))
    }
    @Test fun pitchAndSampling() {
        fun buzz(hz: Double) = FloatArray(NET_RATE) { t -> (1..8).sumOf { sin(2 * PI * hz * it * t / NET_RATE) / it }.toFloat() * 0.2f }
        for (hz in listOf(90.0, 130.0, 210.0, 300.0)) assertEquals(hz.toFloat(), Speakers.pitch(buzz(hz), 0, NET_RATE), hz.toFloat() * 0.04f)
        val r = Random(3); assertEquals(0f, Speakers.pitch(FloatArray(NET_RATE) { r.nextGaussian().toFloat() }, 0, NET_RATE), 0f); assertEquals(0f, Speakers.pitch(FloatArray(100), 0, 100), 0f)
        // Down to a third: a low tone stays, one above the new range goes
        fun tone(hz: Double) = Voices.toNetRate(ShortArray(RATE) { (20_000 * sin(2 * PI * hz * it / RATE)).toInt().toShort() }).let { x -> assertEquals(NET_RATE, x.size); x.drop(100).dropLast(100).maxOf { abs(it) } }
        assertEquals(20_000 / 32768f, tone(1000.0), 0.01f); assertTrue(tone(11_000.0) < 0.01f)
        val s = Voices.sample(ShortArray(RATE * 20) { 1000 }, listOf(Cue(0, 500), Cue(1000, 9000), Cue(10_000, 11_000), Cue(15_000, 15_400))); assertEquals(RATE * (500 + 1666 + 1000) / 1000, s.size); assertEquals(0, s[0].toInt()); assertEquals(1000, s[s.size / 3].toInt())
    }
}
