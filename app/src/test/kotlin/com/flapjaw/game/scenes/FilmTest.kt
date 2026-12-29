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

    @Test fun drawTime() {
        val b = Bitmap.createBitmap(800, 600, Bitmap.Config.ARGB_8888); val c = Canvas(b)
        for (s in SceneBook.scenes) { val m = FloatArray(s.clip.roles.size) { 0.7f }
            val t0 = System.nanoTime(); for (i in 0 until 100) s.draw(c, s.clip.lengthMs * i / 100, m, 0)
            val ms = (System.nanoTime() - t0) / 100_000_000f
            println("${s.clip.id}: $ms ms a frame on the CPU")
            assertTrue("${s.clip.id} takes $ms ms a frame", ms < 60f) // loose: a shared machine, and no GPU
        }
    }
}
