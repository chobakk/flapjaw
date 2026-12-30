package com.flapjaw.game.stage

import android.graphics.Bitmap
import android.graphics.Canvas
import com.flapjaw.game.Shot
import com.flapjaw.game.ui.C
import com.flapjaw.game.ui.Puppet
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

/** The theatre without a phone; how it looks is for tools/glview. The recorder itself refuses numbers that got lost. */
@RunWith(RobolectricTestRunner::class)
class StageTest {
    private fun engine(name: String) = Recorder(File("build/glview/$name.txt")).let { r -> r.canvas(270, 585); r to Takes.engine(r).apply { resize(270, 585) } }
    private fun frames(r: Recorder, e: Engine): Int { val a = r.calls; e.draw(); return r.calls - a }

    @Test fun castsOfAnySizeInEveryMoodAndFrame() {
        val (r, e) = engine("test"); var at = 0f
        for (n in listOf(1, 3, 8, 0, 5, 2)) for (m in Mood.values()) {
            e.show(Show(Place.values()[n % 6], C.SKY, List(n) { Takes.doll(it, m, if (n == 3) it + 1 else 0) }))
            e.aim(.2f, -.3f, .05f + .1f * n, .4f); for (i in 0..20) { e.step(if (i == 7) .3f else 1 / 60f, FloatArray(8) { if (it == 1) (i % 5) / 4f else -1f }); at += 1 }
            e.poke(.2f, -.3f); e.step(1 / 60f, null); e.draw()
        }
        for ((w, h) in listOf(1 to 1, 2000 to 10, 1440 to 3120)) { e.resize(w, h); e.step(.016f, null); e.draw() }
        for (l in Engine.LEVELS.indices) { e.level = l; e.draw() }
        r.close()
    }

    /** The recorder throws at a number that got lost; tools/glview shows what it wrote. */
    @Test fun everyRoomWithNobodyToEightOnEveryScreen() {
        val (r, e) = engine("rooms"); var most = 0
        for ((w, h) in listOf(270 to 585, 180 to 320, 640 to 300)) { e.resize(w, h); e.aim(0f, -.1f, .9f, .4f)
            for (p in Place.values()) for (n in if (w == 270) 0..8 else 0..8 step 4) { e.show(Show(p, C.PLAYERS[n % 8], List(n) { Takes.doll(it, Mood.values()[it % 8], if (p == Place.PODIUM && it < 4) it + 1 else 0) })); for (i in 0..5) e.step(.05f, null); e.draw(); most = maxOf(most, e.count) } }
        r.close(); println("most triangles in a picture: $most"); assertTrue("$most", most < 550_000)
    }

    @Test fun everyBurstAndTheCurtainOnTheirWay() {
        val (r, e) = engine("special"); e.show(Show(Place.PODIUM, C.PINK, List(3) { Takes.doll(it, Mood.CHEER, it + 1) })); e.aim(0f, 0f, .9f, .4f)
        for (b in Burst.values()) { e.burst(b); for (i in 0..16) { e.step(.05f, null); if (i % 4 == 0) e.draw() } }
        for (shut in listOf(true, false)) { e.curtain(shut, true); for (i in 0..60) { e.step(.05f, null); if (i % 12 == 0) e.draw() } }; r.close()
    }

    /** The lamp stops at everybody's, tells nothing, and leaves nobody behind; winners get a prize each, also when all share it. */
    @Test fun theLampFindsNobodyAndThePrizeEverybody() {
        for ((n, won) in listOf(1 to 1, 2 to 1, 8 to 1, 8 to 8)) { val (r, e) = engine("award"); val cast = List(n) { Takes.doll(it, Mood.NERVOUS) }; e.show(Show(Place.PODIUM, C.LILAC, cast)); e.aim(0f, 0f, .9f, .4f); for (i in 0..30) e.step(1 / 60f, null)
            e.hunt(3f); val lit = HashSet<Int>(); for (i in 0 until 200) { e.step(1 / 60f, null); val on = e.cast.indices.filter { e.cast[it].mood == Mood.WAVE }; assertTrue("$on", on.size <= 1); lit += on; if (i % 40 == 0) e.draw() }
            assertTrue("$n: $lit", lit.size >= minOf(n, 3)); assertTrue(e.cast.none { it.mood == Mood.WAVE })
            e.show(Show(Place.PODIUM, C.PINK, List(n) { Takes.doll(it, if (it < won) Mood.LIFT else Mood.SULK, if (it < won) 1 else 0) })); e.step(1 / 60f, null); assertTrue("told too early", e.cast.none { it.mood == Mood.LIFT })
            e.hunt(0f); assertEquals(won, e.cast.count { it.mood == Mood.LIFT }); for (i in 0..240) { e.step(1 / 60f, null); if (i % 20 == 0) e.draw() }; assertTrue(e.count in 1..550_000)
            // A page that goes away in the dark leaves the light on, also on a phone that manages twenty pictures a second
            e.hunt(3f); for (i in 0..70) e.step(.05f, null); e.draw(); e.show(Show(Place.FOYER, C.SKY, listOf(Takes.doll(1, Mood.IDLE)))); for (i in 0..60) e.step(1 / 60f, null); assertEquals(Mood.IDLE, e.cast[0].mood); r.close() }
    }

    @Test fun calmShowTravelsThereAndThenStops() {
        val (r, e) = engine("still"); e.show(Show(Place.FOYER, C.SKY, listOf(Takes.doll(1)))); e.aim(0f, 0f, .8f, .4f); for (i in 0..60) e.step(1 / 60f, null); assertFalse(e.still)
        e.show(Show(Place.STUDIO, C.PINK, listOf(Takes.doll(1)), calm = true), moves = true); var n = 0; while (!e.still && n < 600) { e.step(1 / 60f, null); n++ }
        assertTrue("$n frames", n in 60..100); val a = e.cast[0].bones.m.toList(); e.draw(); e.step(1 / 60f, null); e.draw(); val b = e.cast[0].bones.m.toList(); e.step(1 / 60f, null); e.draw(); assertEquals(b, e.cast[0].bones.m.toList()); assertEquals(a.size, b.size)
        // The curtain still works over a page that stands still, and with animations off everything is there at once
        e.curtain(true, true); assertFalse(e.still); n = 0; while (!e.still && n < 600) { e.step(1 / 60f, null); n++ }; assertTrue("$n frames", n in 20..90)
        e.curtain(false, false); e.show(Show(Place.CINEMA, C.INK, emptyList(), calm = true), moves = false); assertTrue(e.still); r.close()
    }

    @Test fun theWinnerStandsHighestInTheMiddle() {
        val (r, e) = engine("winner"); e.show(Show(Place.PODIUM, C.PINK, List(8) { Takes.doll(it, step = intArrayOf(0, 3, 0, 1, 0, 2, 0, 0)[it]) })); val c = e.cast
        assertTrue(c[3].floor.to > c[5].floor.to && c[5].floor.to > c[1].floor.to && c[1].floor.to > c[0].floor.to); assertEquals(0f, c[3].x.to, 0f); r.close()
    }

    @Test fun theCastReadsLikeThePage() {
        val (r, e) = engine("mirror"); fun row(m: Boolean): List<Float> { e.mirror = m; e.aim(0f, 0f, .9f, .12f); e.show(Show(Place.DRESSING, C.SKY, List(3) { Takes.doll(it) })); return e.cast.map { it.x.to } }
        val a = row(false); val b = row(true); assertTrue(a[0] < a[1] && a[1] < a[2]); assertArrayEquals(a.reversed().toFloatArray(), b.toFloatArray(), .001f); r.close()
    }

    /** The cinema's screen hangs exactly where the page shows its film, wherever the camera looks from. */
    @Test fun aSpotOfThePictureIsFoundInTheRoom() {
        val f = Sight(); Mat.camera(f.see, .7f, 3.1f, 17f, 0f, 1.8f, -.4f, .3f, .46f, 1f, 41f, .1f, -.35f); val s = f.see
        for ((px, py) in listOf(-.9f to .8f, .4f to -.2f, .9f to .1f)) { val q = f.at(px, py, -5.2f); val w = s[3] * q[0] + s[7] * q[1] + s[11] * -5.2f + s[15]
            assertEquals(px, (s[0] * q[0] + s[4] * q[1] + s[8] * -5.2f + s[12]) / w, .001f); assertEquals(py, (s[1] * q[0] + s[5] * q[1] + s[9] * -5.2f + s[13]) / w, .001f) }
    }

    @Test fun calmShowsStandStill() {
        val (r, e) = engine("calm"); e.show(Show(Place.STUDIO, C.PINK, List(4) { Takes.doll(it, Mood.values()[it + 1]) }, calm = true)); e.aim(0f, 0f, .8f, .4f)
        e.step(.016f, null); e.draw(); val a = e.cast.map { it.bones.m.toList() }; e.step(.016f, null); e.draw()
        assertEquals(a, e.cast.map { it.bones.m.toList() }); r.close()
    }

    @Test fun newContextLoadsEverythingAgain() {
        val (r, e) = engine("again"); e.show(Show(Place.FOYER, C.SKY, listOf(Takes.doll(1)))); e.step(.016f, null)
        val first = frames(r, e); val next = frames(r, e); assertTrue(first > next); e.start(); e.resize(270, 585); assertEquals(first, frames(r, e)); r.close()
    }

    @Test fun pokedPuppetJumpsAndLands() {
        val a = Actor(C.TEAL, 1, 0); a.poke(); var top = 0f; for (i in 0..150) { a.step(1 / 60f); top = maxOf(top, a.height) }
        assertTrue(top > .4f); assertEquals(0f, a.height, 0f)
    }

    @Test fun slowPhonesGetLessAndNeverTryTheSameTwice() {
        val p = Pace(1 / 60f); val seen = ArrayList<Int>()
        fun run(s: Int, dt: (Int) -> Float) { for (i in 0 until s * 60) if (p.frame(dt(p.level))) seen.add(p.level) }
        run(40) { if (it < 3) .030f else .0167f }; assertEquals(listOf(2, 3), seen)
        // Much later once more, and after that only after twice the time
        run(80) { if (it < 3) .030f else .0167f }; assertEquals(listOf(2, 3, 2, 3), seen); run(150) { if (it < 3) .030f else .0167f }; assertEquals(4, seen.size)
        val q = Pace(1 / 60f); for (i in 0 until 3600) q.frame(.0167f); assertEquals(0, q.level)
        val z = Pace(1 / 60f); for (i in 0 until 3600) z.frame(.09f); assertEquals(Engine.LEVELS.size - 1, z.level); assertFalse(z.tired)
        // Five pictures in a row that take ages: straight to the last level, and if that doesn't help, no more movement. A single one is only a page loading
        val y = Pace(1 / 60f); for (i in 0 until 40) y.frame(if (i % 5 == 0) .9f else .016f); assertEquals(1, y.level)
        for (i in 0 until 5) y.frame(.5f); assertEquals(Engine.LEVELS.size - 1, y.level); assertFalse(y.tired); for (i in 0 until 5) y.frame(.5f); assertTrue(y.tired)
        // Six pictures a second for good are no good either, even if none of them takes ages
        val x = Pace(1 / 60f); for (i in 0 until 600) if (!x.tired) x.frame(if (i % 4 == 0) .21f else .15f); assertTrue(x.tired); assertEquals(Engine.LEVELS.size - 1, x.level)
    }

    @Test fun everyFaceHasItsPhoto() {
        val act = Shot.app(); assertNull(act.world.view)
        val b = Bitmap.createBitmap(1200, 800, Bitmap.Config.ARGB_8888); val c = Canvas(b); c.drawColor(C.SKY)
        for (k in 0..8) for (j in 0..4) Puppet.draw(c, 15f + k * 132, 20f + j * 155, 104f, if (k == 8) C.TOMATO else C.PLAYERS[k], if (k == 8) 1 else k, j / 4f, j / 2f - 1, j == 3)
        Shot.png(b, "faces"); for (k in 0..8) act.assets.open("puppets/$k.webp").close()
    }
}
