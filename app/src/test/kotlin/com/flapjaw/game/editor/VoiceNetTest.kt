package com.flapjaw.game.editor

import org.junit.Assert.*
import org.junit.Test
import java.io.File
import kotlin.math.*

/** The Kotlin networks against the published ones in PyTorch, on a made-up buzz of two voices (no recording). */
class VoiceNetTest {
    companion object {
        val net by lazy { VoiceNet(File("app/src/main/assets/voices/model.bin").inputStream()) }
        /** The same numbers as the script that asked PyTorch. */
        val talk by lazy {
            val x = FloatArray(160_000)
            fun say(a: Int, b: Int, f0: Double, vararg fm: Double) { for (i in a until b) {
                val t = (i - a) / 16000.0; val ph = 2 * PI * (f0 * t - 0.12 * f0 * cos(2 * PI * 0.9 * t) / (2 * PI * 0.9)); val mv = 1 + 0.25 * sin(2 * PI * 1.3 * t); var s = 0.0
                for (h in 1..25) s += sin(h * ph) * fm.indices.sumOf { k -> exp(-((h * f0 - fm[k] * mv) / (90 + 40 * k)).pow(2)) / (k + 1) }
                x[i] += (s * sqrt(max(0.0, sin(2 * PI * 2.1 * t))) * 0.2).toFloat()
            } }
            say(8000, 40000, 115.0, 600.0, 1100.0, 2500.0); say(46000, 80000, 210.0, 450.0, 2100.0, 2900.0); say(84000, 120000, 120.0, 350.0, 800.0, 2300.0); say(112000, 150000, 215.0, 700.0, 1700.0, 2800.0); x
        }
    }

    @Test fun hearsWhoTalksLikeTheOriginal() {
        val want = listOf(0 to 27, 4 to 49, 2 to 5, 4 to 46, 2 to 3, 0 to 36, 4 to 163, 0 to 5, 2 to 77, 6 to 30, 4 to 102, 0 to 46).flatMap { (b, n) -> List(n) { b } }
        val got = net.who(talk, 0); assertEquals(589, got.size)
        val same = got.indices.count { got[it].toInt() == want[it] }; assertTrue("$same of 589", same >= 586) // rounding may move an edge by a frame
        // Beyond the end there is silence
        assertTrue(net.who(talk, 150_000).drop(80).all { it.toInt() == 0 }); assertTrue(net.who(FloatArray(20_000), 0).all { it.toInt() == 0 })
    }

    @Test fun printsVoicesLikeTheOriginal() {
        val mel = net.mel(talk); assertEquals(998, mel.size)
        listOf(-10.512, -9.67, 0.816, 1.06, -10.921, 1.145, -11.017, -15.942, -15.942, -15.942).forEachIndexed { i, v -> assertEquals(v, mel[100][8 * i].toDouble(), 0.002) }
        val a = net.print(mel, 60, 240); val b = net.print(mel, 300, 480); val c = net.print(mel, 540, 680)
        fun dot(x: FloatArray, y: FloatArray) = x.indices.sumOf { (x[it] * y[it]).toDouble() }
        assertEquals(1.0, dot(a, a), 1e-4); assertEquals(0.4882, dot(a, b), 0.003); assertEquals(0.6415, dot(a, c), 0.003)
        val want = "-18 -42 -2 -32 80 85 42 79 -32 16 15 92 -90 -17 19 75 113 -47 -10 0 73 2 66 1 19 62 -71 -126 -1 -25 -61 -25 24 40 54 -55 -192 67 -40 161 25 16 -132 9 54 -70 -73 107 31 243 144 29 18 -100 64 -13 130 3 60 41 -36 40 34 -27 -21 57 75 -59 68 -24 83 46 8 174 -131 -10 72 83 6 -105 -7 59 -14 50 -25 20 146 -37 -123 -96 21 -134 -1 -11 -24 168 116 -98 50 13 -25 -79 -1 -64 23 -55 51 -50 67 -43 -83 -27 68 176 -82 17 17 -40 31 -24 35 -73 -106 -64 -36 35 -54 -71 46 -62 -28 150 161 -12 22 -27 -73 -7 -117 -7 35 -28 4 31 -49 -114 87 -12 -29 -30 29 -82 90 48 -112 -72 29 -53 -27 -34 -22 25 74 -8 80 46 74 35 119 -25 -91 -41 120 -110 -6 -83 110 -50 33 82 -42 211 -64 -24 -18 -15 34 59 -27 8 57 90"
            .split(' ').map { it.toFloat() / 1000 }
        want.forEachIndexed { i, v -> assertEquals("$i", v, a[i], 0.002f) }
    }

    @Test fun listensToAWholeFilm() {
        val seen = ArrayList<Float>(); val before = talk.copyOf(); val h = Speakers.listen(net, talk) { seen += it }; assertArrayEquals("the sound was changed", before, talk, 0f)
        assertTrue(h.size >= 4); assertTrue(seen.zipWithNext().all { (a, b) -> b >= a }); assertTrue(seen.last() in 0.3f..1f)
        for (i in 0 until h.size) assertTrue(h.from[i] < h.to[i] && h.to[i] <= h.talk.size)
        assertTrue("${h.pitch.toList()}", h.pitch.filter { it > 0 }.let { p -> p.any { it in 95f..135f } && p.any { it in 180f..245f } })
        // Shorter than one listen, and nothing at all
        assertTrue(Speakers.listen(net, talk.copyOf(48_000)).size > 0); assertEquals(0, Speakers.listen(net, FloatArray(48_000)).size); assertEquals(0, Speakers.listen(net, FloatArray(100)).size)
    }

    @Test fun canBeCancelled() {
        val t = System.nanoTime(); var asked = 0
        assertThrows(Cancelled::class.java) { Speakers.listen(net, FloatArray(NET_RATE * 210) { talk[it % talk.size] }) { if (++asked > 3) throw Cancelled() } }
        assertTrue("${(System.nanoTime() - t) / 1e9} s", System.nanoTime() - t < 15e9)
        assertThrows(IllegalArgumentException::class.java) { VoiceNet(ByteArray(100).inputStream()) }
    }
}
