package com.flapjaw.game.editor

import com.flapjaw.game.model.*
import org.junit.Assert.*
import org.junit.Test

class EditingTest {
    private val d = Draft(lengthMs = 10_000, roles = listOf(Role("A", "", 1, listOf(Cue(1000, 2000, "x"), Cue(3000, 4000), Cue(6000, 9000))), Role("B", "", 2, emptyList())))
    private fun Draft.times(r: Int = 0) = roles[r].cues.map { it.startMs to it.endMs }

    @Test fun addsWhereThereIsRoom() {
        val (a, p) = d.addCue(0, 4500)!!; assertEquals(4500 to 6000, a.times()[2]); assertEquals(Pick(0, 2), p)
        assertEquals(4000 to 4000 + 1500, d.addCue(0, 4000)!!.first.times()[2])
        assertNull(d.addCue(0, 3500))
        assertEquals("not a sliver at the end", 9000 to 10_000, d.addCue(0, 9990)!!.first.times().last())
        assertNull(d.copy(lengthMs = 9200).addCue(0, 9100))
    }
    @Test fun movesHopOverNeighbours() {
        assertEquals(2000 to 3000, d.moveCue(Pick(0, 0), 2300).first.times()[0])
        val (m, p) = d.moveCue(Pick(0, 0), 4600); assertEquals(listOf(3000 to 4000, 4600 to 5600, 6000 to 9000), m.times()); assertEquals(Pick(0, 1), p); assertEquals("x", m.cue(p)!!.hint)
        assertEquals(0 to 1000, d.moveCue(Pick(0, 0), -500).first.times()[0])
        val (b, q) = d.moveCue(Pick(0, 2), 9500, 1); assertEquals(listOf(7000 to 10_000), b.times(1)); assertEquals(2, b.roles[0].cues.size); assertEquals(Pick(1, 0), q)
        // 3 s long: the free spots before are too small
        assertEquals(4000 to 7000, d.moveCue(Pick(0, 2), 0).first.times()[2])
        val full = d.copy(roles = listOf(d.roles[0], Role("B", "", 2, listOf(Cue(2000, 8500))))); assertEquals(full to Pick(0, 2), full.moveCue(Pick(0, 2), 0, 1))
    }
    @Test fun resizeStopsAtNeighboursAndShortest() {
        assertEquals(1000 to 3000, d.resizeCue(Pick(0, 0), endMs = 3500).times()[0]); assertEquals(1000 to 1300, d.resizeCue(Pick(0, 0), endMs = 0).times()[0])
        assertEquals(2000 to 4000, d.resizeCue(Pick(0, 1), startMs = 0).times()[1]); assertEquals(6000 to 10_000, d.resizeCue(Pick(0, 2), endMs = 99_999).times()[2])
    }
    @Test fun oneDragIsOneUndo() {
        val e = Editing(d); for (t in 1000..2000 step 100) e.set(e.now.moveCue(Pick(0, 0), t).first, "drag"); e.settle()
        e.set(e.now.deleteCue(Pick(0, 1))); e.set(e.now.copy(title = "a"), "title"); e.set(e.now.copy(title = "ab"), "title")
        e.undo(); assertEquals("", e.now.title); e.undo(); assertEquals(3, e.now.roles[0].cues.size); e.undo(); assertEquals(d, e.now); assertFalse(e.canUndo); e.undo(); assertEquals(d, e.now)
    }
    @Test fun tidyCuesNeverOverlap() {
        assertEquals(listOf(0 to 500, 500 to 900, 2000 to 3000), tidy(listOf(Cue(2000, 99_999), Cue(-50, 500), Cue(300, 900), Cue(910, 950), Cue(1500, 1000)), 3000).map { it.startMs to it.endMs })
        assertEquals(MAX_CUES, tidy((0 until 500).map { Cue(it * 400, it * 400 + 350) }, 210_000).size)
    }
    @Test fun partsStayInBounds() {
        assertEquals(57_000 to 60_000, fitPart(90_000, 0, 0, 10_000 to 60_000, 600_000)); assertEquals(0 to 210_000, fitPart(-5, 0, 0, 100_000 to 300_000, 600_000))
        assertEquals(90_000 to 300_000, fitPart(0, 300_000, 1, 10_000 to 60_000, 600_000)); assertEquals(550_000 to 600_000, fitPart(590_000, 0, 2, 10_000 to 60_000, 600_000))
        assertEquals(500 to 3500, fitPart(0, 1000, 1, 500 to 3500, 3500))
    }
    @Test fun driftClosesWithoutJitter() {
        assertEquals(1f, Follow.speed(30, 1f)); assertEquals(1f, Follow.speed(-8, 1.1f)); assertTrue(Follow.speed(100, 1f) < 1f); assertTrue(Follow.speed(-100, 1f) > 1f); assertTrue(Follow.speed(20, 0.9f) < 1f)
        // Player starting 200 ms behind, looked at every 100 ms
        var drift = -200.0; var v = 1f; repeat(40) { v = Follow.speed(drift.toInt(), v); drift += 100 * (v - 1) }; assertTrue("$drift", kotlin.math.abs(drift) < 40)
    }
    @Test fun strangersJsonIsForcedIntoRange() {
        val evil = """{"id":"../../x","title":"a\u202Eb\nc${"y".repeat(500)}","lengthMs":999999999,"offsetMs":-4,"strength":77,"roles":[${(0..40).joinToString(",") { """{"name":"${"N".repeat(99)}","color":$it,"cues":[{"s":-9,"e":999999999},{"s":5,"e":9}]}""" }}]}"""
        val (id, x) = ClipJson.read(evil); assertFalse(safeId(id)); assertEquals(TITLE_LEN, x.title.length); assertTrue(x.title.startsWith("ab c")); assertEquals(MAX_CLIP_MS, x.lengthMs); assertEquals(0, x.offsetMs); assertEquals(1f, x.strength)
        assertEquals(MAX_ROLES, x.roles.size); assertEquals(listOf(0 to MAX_CLIP_MS), x.times()); assertEquals(NAME_LEN, x.roles[0].name.length); assertTrue(x.roles.all { it.color in com.flapjaw.game.ui.C.PLAYERS })
        for (bad in listOf("", "[]", "{}", """{"lengthMs":-5,"roles":[]}""", """{"lengthMs":5000,"roles":[{"name":"a"}]}""", """{"lengthMs":5000,"roles":{}}""")) assertTrue(bad, runCatching { ClipJson.read(bad) }.isFailure)
        assertTrue(clean("abc😀", 4) == "abc")
    }
    @Test fun largeVideosAreMadeSmaller() {
        for ((w, h, want) in listOf(Triple(3840, 2160, 1920 to 1080), Triple(2160, 3840, 1080 to 1920), Triple(4096, 2160, 1920 to 1012), Triple(1920, 1080, 1920 to 1080), Triple(640, 360, 640 to 360), Triple(1080, 2400, 864 to 1920), Triple(2160, 2160, 1080 to 1080))) assertEquals(want, MediaKit.fit(w, h, 1080))
        assertEquals(1280 to 720, MediaKit.fit(3840, 2160, 720))
    }
    @Test fun fastVideosLoseEverySecondPicture() {
        fun left(fps: Int): Int { var last = -1_000_000L; var n = 0; for (i in 0 until fps) { val t = i * 1_000_000L / fps; if (MediaKit.keep(t, last)) { last = t; n++ } }; return n }
        assertEquals(listOf(24, 25, 30, 25, 30), listOf(24, 25, 30, 50, 60).map { left(it) })
    }
}
