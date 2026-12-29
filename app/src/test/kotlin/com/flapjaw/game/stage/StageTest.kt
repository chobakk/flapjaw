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
        val q = Pace(1 / 60f); for (i in 0 until 3600) q.frame(.0167f); assertEquals(0, q.level)
        val z = Pace(1 / 60f); for (i in 0 until 3600) z.frame(.09f); assertEquals(Engine.LEVELS.size - 1, z.level)
    }

    @Test fun everyFaceHasItsPhoto() {
        val act = Shot.app(); assertNull(act.world.view)
        val b = Bitmap.createBitmap(1200, 800, Bitmap.Config.ARGB_8888); val c = Canvas(b); c.drawColor(C.SKY)
        for (k in 0..8) for (j in 0..4) Puppet.draw(c, 15f + k * 132, 20f + j * 155, 104f, if (k == 8) C.TOMATO else C.PLAYERS[k], if (k == 8) 1 else k, j / 4f, j / 2f - 1, j == 3)
        Shot.png(b, "faces"); for (k in 0..8) act.assets.open("puppets/$k.webp").close()
    }
}
