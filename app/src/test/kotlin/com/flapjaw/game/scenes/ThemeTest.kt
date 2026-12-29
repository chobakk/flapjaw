// build.sh compiles tests as a stranger to main, so internals need this
@file:Suppress("INVISIBLE_MEMBER", "INVISIBLE_REFERENCE")

package com.flapjaw.game.scenes

import com.flapjaw.game.audio.Sfx
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.sqrt

class ThemeTest {
    private fun keep(n: String, p: ShortArray) { File("build/shots").mkdirs(); File("build/shots/$n.pcm").writeBytes(ByteArray(2 * p.size).also { ByteBuffer.wrap(it).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().put(p) }) }
    private fun rms(p: ShortArray, from: Int = 0, to: Int = p.size): Double { var s = 0.0; for (k in from until to) s += p[k].toDouble() * p[k]; return sqrt(s / (to - from)) }
    private fun peak(p: ShortArray) = p.maxOf { abs(it.toInt()) }

    @Test fun tunesLoopWithoutAGapOrAClick() {
        for (t in Tune.values()) {
            val t0 = System.nanoTime(); var first = 0L; val bars = ArrayList<ShortArray>()
            Theme.play(t) { bars += it; if (bars.size == 2) first = System.nanoTime() - t0; true }
            val ms = (System.nanoTime() - t0) / 1_000_000; val p = ShortArray(bars.size * 48_000) { bars[it / 48_000][it % 48_000] }; keep("tune-$t", p)
            println("$t: two bars in ${first / 1_000_000} ms, ${bars.size} in $ms ms, peak ${peak(p)}, rms ${rms(p).toInt()}")
            assertEquals(t.bars + Theme.LEAD, bars.size); assertEquals("phrases of eight bars", 0, t.bars % 8); assertTrue("$t too slow", first < 1_500_000_000 && ms < 100L * bars.size)
            assertTrue("$t peak", peak(p) < 16_000); assertTrue("$t loudness", rms(p) in 1700.0..3600.0); assertTrue("$t leans", abs(p.average()) < 20)
            for (a in 0 until p.size - 24_000 step 24_000) assertTrue("$t silent at ${a / 48_000f} s", rms(p, a, a + 24_000) > 500)
            // The loop goes from the last sample back to the end of the bars that were played twice
            val seam = Theme.LEAD * 48_000; val back = t.bars * 48_000
            for (k in seam - 4800 until seam) assertTrue("$t seam", abs(p[k] - p[k + back]) <= 2)
            val hits = (1 until bars.size).count { rms(p, it * 48_000, it * 48_000 + 960) > 1.3 * rms(p, it * 48_000 - 960, it * 48_000) }
            assertTrue("$t: only $hits of ${bars.size} bars begin with a beat", hits > bars.size * 3 / 4)
        }
    }

    @Test fun soundsAreCleanAndBalanced() {
        val props = Props()
        for (k in Sfx.Kind.values()) for (i in 0 until k.takes) {
            val t0 = System.nanoTime(); val p = k.print(props, i); println("$k $i: ${(System.nanoTime() - t0) / 1_000_000} ms, ${p.size / 48} ms long, peak ${peak(p)}, rms ${rms(p).toInt()}"); keep("sfx-$k$i", p)
            assertTrue("$k peak", peak(p) in 4_900..18_000); assertTrue("$k clicks", abs(p[0].toInt()) < 60 && abs(p.last().toInt()) < 60); assertTrue("$k leans", abs(p.average()) < 30)
        }
        assertTrue("a count must be over before the recording starts", props.tick(2).size < 700 * 48)
    }
}
