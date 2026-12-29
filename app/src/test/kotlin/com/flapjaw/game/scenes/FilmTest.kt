package com.flapjaw.game.scenes

import android.graphics.Bitmap
import android.graphics.Canvas
import com.flapjaw.game.Shot
import com.flapjaw.game.T
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.math.abs

@RunWith(RobolectricTestRunner::class)
class FilmTest {
    @Before fun texts() { Shot.app() }

    private fun frame(s: Scene, t: Int, mouths: FloatArray, focus: Int = -1): IntArray {
        val b = Bitmap.createBitmap(400, 300, Bitmap.Config.ARGB_8888); s.draw(Canvas(b).apply { scale(0.5f, 0.5f) }, t, mouths, focus)
        return IntArray(400 * 300).also { b.getPixels(it, 0, 400, 0, 0, 400, 300); b.recycle() }
    }
    private fun differ(a: IntArray, b: IntArray) = a.indices.count { a[it] != b[it] }

    @Test fun lineUp() {
        assertEquals(listOf(2, 2, 2, 2, 2, 3, 3, 3, 3, 3, 3, 3, 4, 4, 4, 4), SceneBook.scenes.map { it.clip.roles.size }.sorted())
        assertEquals(16, SceneBook.scenes.map { it.clip.id }.toSet().size)
    }

    @Test fun cuesFitTheClip() {
        for (s in SceneBook.scenes) { val c = s.clip
            assertTrue(c.id, c.lengthMs in 12_000..40_000)
            for (r in c.roles) {
                assertTrue("${c.id} ${r.name}", r.cues.size in 2..4)
                var last = 0
                for (q in r.cues) { assertTrue("${c.id} ${r.name} $q", q.startMs >= last && q.endMs <= c.lengthMs && q.endMs - q.startMs in 800..3500); last = q.endMs + 300 }
            }
        }
    }

    @Test fun everyTextExists() {
        for (s in SceneBook.scenes) { val c = s.clip
            for (x in listOf(c.title, c.premise) + c.roles.flatMap { r -> listOf(r.name, r.blurb) + r.cues.map { it.hint } }) { assertFalse(x, x.startsWith("scenes.")); assertTrue(x, x.isNotBlank()) }
        }
        val used = SceneBook.scenes.sumOf { s -> 2 + s.clip.roles.sumOf { 2 + it.cues.size } }
        assertEquals("unused texts", used, T.english().keys.count { it.startsWith("scenes.") })
    }

    /** The mouth must visibly move on the picture all through each cue, and the marker must find the head. */
    @Test fun speakersAreOnScreen() {
        val bad = ArrayList<String>()
        for (s in SceneBook.scenes) { val c = s.clip; val n = c.roles.size
            c.roles.forEachIndexed { r, role -> for (q in role.cues) for (k in 0..4) {
                val t = q.startMs + 60 + (q.endMs - q.startMs - 120) * k / 4
                val shut = frame(s, t, FloatArray(n)); val open = frame(s, t, FloatArray(n) { if (it == r) 1f else 0f })
                val moved = differ(shut, open); if (moved < 250) bad += "${c.id} ${role.name} at $t: mouth moves $moved px"
                val mark = differ(shut, frame(s, t, FloatArray(n), r)); if (mark < 150) bad += "${c.id} ${role.name} at $t: marker $mark px"
            } }
        }
        assertTrue(bad.joinToString("\n"), bad.isEmpty())
    }

    @Test fun drawingDependsOnlyOnItsArguments() {
        for (s in SceneBook.scenes) { val n = s.clip.roles.size; val m = FloatArray(n) { 0.6f }
            val first = frame(s, 5000, m); frame(s, s.clip.lengthMs, FloatArray(n)); frame(s, 0, m, 0)
            assertEquals(s.clip.id, 0, differ(first, frame(s, 5000, m)))
        }
    }

    @Test fun soundIsExactAndLeavesRoomForVoices() {
        for (s in SceneBook.scenes) {
            val t0 = System.nanoTime(); val a = s.sound(); val ms = (System.nanoTime() - t0) / 1_000_000
            val peak = a.maxOf { abs(it.toInt()) }; var sum = 0.0; for (x in a) sum += x.toDouble() * x
            // longest stretch without anything to hear
            var quiet = 0; var worst = 0; for (k in 0 until a.size / 480) { if ((0 until 480).all { abs(a[k * 480 + it].toInt()) < 40 }) quiet++ else quiet = 0; if (quiet > worst) worst = quiet }
            println("${s.clip.id}: ${ms} ms, peak $peak, rms ${Math.sqrt(sum / a.size).toInt()}, longest silence ${worst * 10} ms")
            assertEquals(s.clip.id, s.clip.lengthMs * 48, a.size); assertTrue(peak in 9_000..11_000); assertTrue("${s.clip.id} $ms ms", ms < 1500)
            assertTrue("${s.clip.id} silent for ${worst * 10}", worst < 150)
        }
    }

    /** The sets of a film are painted once, and all of them fit on the shelf together: otherwise the film would stutter all the way. */
    @Test fun setsAreKept() {
        val c = Canvas(Bitmap.createBitmap(8, 6, Bitmap.Config.ARGB_8888)).apply { scale(0.01f, 0.01f) }
        for (s in SceneBook.scenes) { val m = FloatArray(s.clip.roles.size); fun run() { for (i in 0..60) s.draw(c, s.clip.lengthMs * i / 60, m, -1) }
            run(); val n = Flat.painted; run(); assertEquals("${s.clip.id} paints a set again", n, Flat.painted); assertTrue(Flat.held() <= Flat.MOST) }
    }

    /**
     * What a frame costs without a graphics chip, in units of a picture whose cost does not change, so that the machine does not matter.
     * [WAS] is what the flat films cost before they got light; the lit ones may take twice that.
     */
    @Test fun drawTime() {
        val b = Bitmap.createBitmap(800, 600, Bitmap.Config.ARGB_8888); val c = Canvas(b); val cpu = java.lang.management.ManagementFactory.getThreadMXBean()
        val p = android.graphics.Paint(3); val dots = android.graphics.RectF()
        fun yard() { p.shader = null; for (i in 0 until 400) { p.color = -0x1000000 or i * 9973; dots.set(i * 1.5f, i % 7 * 60f, i * 1.5f + 90, i % 7 * 60f + 120); c.drawOval(dots, p) } }
        fun time(f: () -> Unit): Double { val t = cpu.currentThreadCpuTime; f(); return (cpu.currentThreadCpuTime - t) / 1e6 }
        repeat(50) { yard() }; var sum = 0.0; val bad = ArrayList<String>()
        for (s in SceneBook.scenes) { if (s is Acted) continue; val m = FloatArray(s.clip.roles.size) { 0.7f }; val best = DoubleArray(40) { 1e9 }; val unit = DoubleArray(40) { 1e9 }
            // yardstick and film take turns, so that whatever else the machine does slows both
            for (r in 0..4) for (i in best.indices) { unit[i] = minOf(unit[i], time(::yard)); best[i] = minOf(best[i], time { s.draw(c, s.clip.lengthMs * i / 40, m, 0) }) }
            val k = best.average() / unit.average() / WAS.getValue(s.clip.id); sum += k / 10
            println("${s.clip.id}: %.1f ms a frame, %.2f units, %.2f of what it was".format(best.average(), best.average() / unit.average(), k)); if (k > 2.6) bad += "${s.clip.id} $k" }
        println("all: %.2f".format(sum)); assertTrue("$bad", bad.isEmpty()); assertTrue("$sum", sum < 2.1) // a tenth for the noise of a shared machine
    }
    private val WAS = mapOf("rent" to 2.5, "driving" to 2.8, "hug" to 3.2, "highnote" to 2.7, "berg" to 2.55, "lift" to 4.6, "sofa" to 3.25, "viewing" to 3.45, "cookies" to 3.95, "portrait" to 4.35)
}
