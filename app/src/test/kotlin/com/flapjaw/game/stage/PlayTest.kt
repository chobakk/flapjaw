package com.flapjaw.game.stage

import com.flapjaw.game.Shot
import com.flapjaw.game.scenes.Acted
import com.flapjaw.game.scenes.SceneBook
import com.flapjaw.game.scenes.Stills
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File
import kotlin.math.abs

/** Every film acted in 3D, without a graphics chip: the acting is the same however one gets to a moment, and the projector says only things that make sense. */
@RunWith(RobolectricTestRunner::class)
class PlayTest {
    private val films get() = SceneBook.scenes.filterIsInstance<Acted>()
    private fun voices(p: Play, t: Float) = FloatArray(8) { if (it < p.roles) p.said(it, t) else 0f }
    /** Everything that says how the picture looks. */
    private fun picture(p: Play, f: Frame, t: Float): FloatArray { p.reach(t, voices(p, t)); f.clear(); p.picture(f, t)
        return p.cast.flatMap { it.bones.m.asList() + it.bones.bend.asList() }.toFloatArray() + p.set.flatMap { it.bones.m.asList() }.toFloatArray() + f.eye + f.at + f.lamps.v + f.puffs.v.copyOf(f.puffs.n * 12) }

    /** Places of all bones; one that has shrunk to nothing may be anywhere. */
    private fun shown(b: Bones) = b.m.toList().chunked(12).flatMap { m -> if (m.indices.all { it % 4 == 3 || abs(m[it]) < 1e-6f }) List(12) { 0f } else m }
    @Test fun sameActingAfterJumpingAround() { Shot.app(); for (s in films) { val c = s.clip; val p = s.play().apply { build() }; val f = Frame()
        assertEquals(c.id, c.roles.map { r -> r.cues.flatMap { listOf(it.startMs, it.endMs) } }, p.cues.map { it.toList() })
        // A second one plays straight through; the first jumps back and forth. Props count too; whoever isn't seen doesn't
        val q = s.play().apply { build() }; val moments = (0..c.lengthMs / 1000).map { it * .97f + .1f }
        fun quiet(x: Play, t: Float) = run { x.reach(t, FloatArray(8)); f.clear(); x.picture(f, t); x.cast.map { if (it.here.x < .02f) emptyList() else it.bones.m.toList() } + x.set.map { if (it.seen) shown(it.bones) + it.paints.toList() else emptyList() } + listOf(f.eye.toList() + f.at.toList() + f.lamps.v.toList()) }
        val straight = HashMap<Int, List<List<Float>>>(); for (i in 0 until moments.last().times(20).toInt() + 1) { quiet(q, i / 20f); val k = moments.indexOfFirst { it >= i / 20f && it < (i + 1) / 20f }; if (k >= 0) straight[k] = quiet(q, moments[k]) }
        for (k in moments.indices) { val i = k * 17 % moments.size; val a = straight.getValue(i); val b = quiet(p, moments[i]); for (n in a.indices) assertEquals("${c.id} at ${moments[i]}: " + if (n < p.cast.size) "actor $n" else "prop ${n - p.cast.size}", a[n], b[n]) }
        val r = s.play().apply { build() }
        for (ms in 0..c.lengthMs step 50) { val v = picture(r, f, ms / 1000f); assertTrue("${c.id} at $ms", v.all { it.isFinite() }); assertTrue("${c.id} at $ms: ${f.puffs.n} puffs", f.puffs.n < Puffs.MAX) }
        for (t in p.set) { assertTrue("parts", t.bones.n <= BONES); assertTrue("corners", t.mesh.solid.corners.capacity() / 24 < 65536) }
    } }

    /** A shape that points past the lists of bones or paints reads whatever memory comes next, and some graphics drivers crash. */
    @Test fun shapesPointOnlyAtWhatIsThere() { Shot.app()
        fun check(what: String, s: Solid, bones: Int, paints: Int) { val n = s.corners.capacity() / 24
            assertTrue("$what: $bones bones, $paints paints", bones <= BONES && paints <= PAINTS)
            for (i in 0 until n) { val b = s.corners.get(i * 24 + 20).toInt() and 255; val q = s.corners.get(i * 24 + 21).toInt() and 255; assertTrue("$what: corner $i has bone $b of $bones, paint $q of $paints", b < bones && q < paints) }
            val f = s.faces.duplicate().order(java.nio.ByteOrder.nativeOrder()).asShortBuffer(); assertTrue(what, s.count + s.few <= f.capacity()); for (i in 0 until s.count + s.few) assertTrue("$what: face corner $i", (f.get(i).toInt() and 65535) < n) }
        fun check(what: String, t: Thing) = check(what, t.solid, t.bones.n, t.paints.size / 12)
        for (r in Place.values()) Rooms.build(r).let { m -> check("$r floor", m.floor); m.body.forEachIndexed { i, t -> check("$r $i", t) } }; check("pier", Rooms.pier())
        for (f in films) { val p = f.play().apply { build() }; for ((i, t) in p.set.withIndex()) check("${f.clip.id} $i", t.mesh.solid, t.bones.n, t.paints.size / 12); for (a in p.cast) check("${f.clip.id} cast", Puppets.build(a.kind)!!, a.bones.n, a.paints.size / 12) }
    }

    @Test fun projectorOnEveryLevelAndAfterLosingTheChip() { Shot.app(); for (s in films) { val p = s.play().apply { build() }; val out = File.createTempFile("calls", ".txt")
        val r = Recorder(out); r.canvas(540, 1170); val e = Projector(r) { Takes.shape(it) }; var house = 0; var first = 0
        val on = Showing(p, p.roles).also { it.onFirst = { first++ } }; intArrayOf(0, 200, 540, 405, 0, 250, 540, 605).copyInto(on.place); e.put(on)
        for (l in Engine.LEVELS.indices) for (i in 0..1) { on.ms = 4000 + l * 40 + i * 16; e.show(540, 1170, l, false, .016f) { house++ } }
        assertEquals("the still theatre is drawn once", 1, house); assertEquals(1, first)
        assertTrue("somebody has a pointer", on.marks.any { !it.isNaN() })
        e.lost(); on.ms = 5000; e.show(540, 1170, 1, true, .016f) { house++ }; assertEquals(2, house)
        e.put(null); e.show(540, 1170, 1, true, .016f) { house++ }; assertEquals(2, house)
        r.close(); out.delete()
    } }

    /** A film may not feed the garbage collector while it runs: its hiccups are what one sees. */
    @Test fun framesLeaveNoRubbish() { Shot.app(); val me = java.lang.management.ManagementFactory.getThreadMXBean() as com.sun.management.ThreadMXBean; val id = Thread.currentThread().id
        for (s in films) { val p = s.play().apply { build() }; val f = Frame(); val j = FloatArray(8); val n = s.clip.lengthMs * 60 / 1000
            fun run() { for (i in 0 until n) { p.reach(i / 60f, j); f.clear(); p.picture(f, i / 60f) } }
            run(); p.reach(0f, j); val b = me.getThreadAllocatedBytes(id); run(); val each = (me.getThreadAllocatedBytes(id) - b) / n; println("${s.clip.id}: $each bytes a frame"); assertTrue("${s.clip.id}: $each bytes a frame", each < 200) } }

    /** Two pages want the stage: the one that asked last has it, and the first never draws or answers again. */
    @Test fun twoPicturesAtOnce() { Shot.app(); val (a, b) = films.take(2).map { Showing(it.play().apply { build() }, it.clip.roles.size) }; val out = File.createTempFile("calls", ".txt")
        val r = Recorder(out); r.canvas(540, 1170); val e = Projector(r) { Takes.shape(it) }; val first = IntArray(2)
        for ((i, s) in listOf(a, b).withIndex()) { s.onFirst = { first[i]++ }; intArrayOf(0, 200, 540, 405, 0, 200, 540, 605).copyInto(s.place) }
        e.put(a); a.ms = 3000; e.show(540, 1170, 0, false, .016f) {}; e.put(b); b.ms = 9000; e.show(540, 1170, 0, false, .016f) {}; a.ms = 6000; e.show(540, 1170, 0, false, .016f) {}
        assertArrayEquals(intArrayOf(1, 1), first); assertSame(b, e.showing); assertTrue("the first set has left the chip", a.play.set.all { it.mesh.array == 0 }); assertTrue(b.play.set.any { it.mesh.array != 0 })
        r.close(); out.delete()
    }

    /** Pages and phones without 3D show photos; each needs its pointer wherever somebody speaks. */
    @Test fun photosShip() { val act = Shot.app(); Stills.load(act); for (s in films) { val c = s.clip; val r = Stills.reel(c.id); assertNotNull("tools/glview/stills.sh ${c.id}", r); r!!
        for (i in r.at.indices) assertNotNull("${c.id} $i", Stills.photo(c.id, i)); assertTrue(r.at.toList().zipWithNext().all { (a, b) -> b - a in 1..1700 })
        c.roles.forEachIndexed { k, role -> for (q in role.cues) { val i = r.near((q.startMs + q.endMs) / 2); assertTrue("${c.id} ${role.name} at ${r.at[i]}", r.at[i] in q.startMs - 100..q.endMs + 100 && !r.marks[i][k * 2].isNaN()) } } } }
}
