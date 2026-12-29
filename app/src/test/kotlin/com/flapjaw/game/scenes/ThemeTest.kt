package com.flapjaw.game.scenes

import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs

class ThemeTest {
    private fun keep(n: String, p: ShortArray) { File("build/shots").mkdirs(); File("build/shots/$n.pcm").writeBytes(ByteArray(2 * p.size).also { ByteBuffer.wrap(it).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().put(p) }) }

    @Test fun theLoopHasNoGapAndNoClick() {
        val t0 = System.nanoTime(); val p = Theme.print(); println("tune made in ${(System.nanoTime() - t0) / 1_000_000} ms"); keep("tune", p)
        assertEquals(Theme.MS / 1000f, p.size / 48_000f, 0.1f)
        for (a in 0 until p.size - 24_000 step 24_000) assertTrue("silent at ${a / 48_000f} s", (a until a + 24_000).maxOf { abs(p[it].toInt()) } > 1500)
        val step = (1 until p.size).maxOf { abs(p[it] - p[it - 1]) }; assertTrue("jump at the seam", abs(p[0] - p[p.size - 1]) <= step)
        for ((n, s) in mapOf("tap" to Theme.tap(), "tick" to Theme.tick(), "fanfare" to Theme.fanfare())) { keep(n, s); assertTrue(n, s.maxOf { abs(it.toInt()) } > 5000) }
    }
}
