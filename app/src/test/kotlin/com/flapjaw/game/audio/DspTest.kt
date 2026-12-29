// build.sh compiles tests as a stranger to main, so internals need this
@file:Suppress("INVISIBLE_MEMBER", "INVISIBLE_REFERENCE")

package com.flapjaw.game.audio

import com.flapjaw.game.model.Clip
import com.flapjaw.game.model.Cue
import com.flapjaw.game.model.micOpen
import com.flapjaw.game.model.Role
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import kotlin.math.*

class DspTest {
    private val voice = speech(3000)
    private fun fx(id: String, a: Float = 0.6f, x: ShortArray = voice) = FxRack.apply(x, listOf(FxSlot(id, a)))
    private fun dump(name: String, x: ShortArray) {
        File("build/sound").mkdirs()
        val b = java.nio.ByteBuffer.allocate(44 + 2 * x.size).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        b.put("RIFF".toByteArray()).putInt(36 + 2 * x.size).put("WAVEfmt ".toByteArray()).putInt(16).putShort(1).putShort(1).putInt(RATE).putInt(2 * RATE).putShort(2).putShort(16).put("data".toByteArray()).putInt(2 * x.size)
        for (v in x) b.putShort(v)
        File("build/sound/$name.wav").writeBytes(b.array())
    }

    /** Only a player's own lines are recorded: nobody's voice may land on the next player's lines. */
    @Test fun onlyTheOwnLinesAreKept() {
        fun clip(length: Int, vararg cues: List<Cue>) = Clip("x", "", "", length, cues.map { Role("", "", 0, it) })
        val c = clip(10_000, listOf(Cue(1000, 2000), Cue(2500, 3000), Cue(6000, 7000)), listOf(Cue(3050, 5900), Cue(8000, 9900)))
        assertEquals("room for a late word, but not in the other's line", listOf(750 until 3100, 5900 until 7400), c.micOpen(0))
        assertEquals(listOf(2950 until 6000, 7750 until 10_000), c.micOpen(1))
        assertEquals("both talk at once", listOf(400 until 1600), clip(2000, listOf(Cue(500, 1500)), listOf(Cue(300, 1700))).micOpen(0))
        val x = ShortArray(msToSamples(10_000)) { 9000 }; keepOnly(x, c.micOpen(0))
        for (ms in 0 until 10_000 step 10) assertEquals("at $ms ms", ms in 750 until 3100 || ms in 5900 until 7400, x[msToSamples(ms) + 5] != 0.toShort())
        assertEquals("the line itself is untouched", 9000, x[msToSamples(1500)].toInt())
        val none = ShortArray(500) { 9 }; keepOnly(none, emptyList()); assertTrue(none.all { it == 0.toShort() })
        keepOnly(ShortArray(msToSamples(1000)), c.micOpen(0)) // a take that ended early
    }

    /** Silenced stretches must not make the room noise inside the lines pass for talking. */
    @Test fun silencedStretchesDoNotRaiseTheNoise() {
        val n = Noise(3); val x = ShortArray(msToSamples(12_000)) { val on = it / RATE in listOf(4, 6); if (it / RATE !in 3..7) 0 else (n.next() * 500 + if (on) 9000 * sin(it / 40.0) else 0.0).toInt().toShort() }
        val m = Mixer.mouth(x); assertEquals("mouth on noise", 0f, m[5 * 50 + 25]); assertTrue(m[4 * 50 + 25] > 0.5f)
    }

    @Test fun seventeenEffectsWithNames() {
        assertEquals(17, FxRack.all.toSet().size); assertEquals(17, FxRack.all.size)
        val en = File("app/src/main/assets/lang/en/audio.json").readText()
        for (id in FxRack.all) assertTrue(id, "\"fx.$id\"" in en)
    }

    @Test fun everyEffectIsSoundAndDifferent() {
        dump("dry", voice)
        val outs = FxRack.all.associateWith { fx(it) }
        for ((id, y) in outs) {
            dump(id, y)
            assertEquals(id, voice.size, y.size)
            assertArrayEquals("$id repeats", y, fx(id))
            val diff = sqrt(y.indices.sumOf { (y[it] - voice[it]).toDouble().pow(2) } / y.size) / 32768
            val lag = lagMs(voice, y)
            val hiss = y.indices.drop(1).maxOf { abs(y[it] - y[it - 1]) }
            println("%-11s rms %.3f diff %.3f lag %d ms peak %d step %d".format(id, rms(y), diff, lag, y.maxOf { abs(it.toInt()) }, hiss))
            assertTrue("$id changes the voice", diff > 0.2 * rms(voice))
            assertTrue("$id keeps the level", rms(y) in 0.5 * rms(voice)..1.6 * rms(voice))
            assertTrue("$id stays in time, was $lag", abs(lag) <= 25)
            assertTrue("$id is quiet at its ends", abs(y.first().toInt()) < 50 && abs(y.last().toInt()) < 50)
        }
        for (a in FxRack.all) for (b in FxRack.all) if (a < b) assertFalse("$a $b", outs[a]!!.contentEquals(outs[b]!!))
    }

    @Test fun amountGoesFromNothingToStrong() {
        for (id in FxRack.all) {
            assertArrayEquals(id, voice, fx(id, 0f))
            fun far(a: Float) = fx(id, a).let { y -> y.indices.sumOf { (y[it] - voice[it]).toDouble().pow(2) } }
            // two pitches never line up sample by sample; pitchMovesByTheRatio measures those
            if (id != "squeaky" && id != "giant") assertTrue(id, far(0.05f) < far(1f))
        }
        assertArrayEquals(voice, fx("robot", Float.NaN)); assertArrayEquals(voice, fx("nope"))
    }

    @Test fun pitchMovesByTheRatioAndKeepsTime() {
        val steady = speech(3000, { 150.0 })
        for ((id, a, ratio) in listOf(Triple("squeaky", 1f, 2.0), Triple("squeaky", 0.5f, 1.414), Triple("giant", 1f, 0.5), Triple("giant", 0.5f, 0.707))) {
            val y = fx(id, a, steady)
            for (ms in listOf(560, 1310, 2060)) assertEquals("$id $a at $ms", 150 * ratio, pitchAt(y, ms), 150 * ratio * 0.03)
            assertTrue(abs(lagMs(steady, y)) <= 10)
        }
    }

    @Test fun popstarLandsOnNotes() {
        val y = fx("popstar", 1f, speech(5000, { 160 + 12 * it }))
        val off = (0 until 18).map { pitchAt(y, 60 + 250 * it) }.filter { it > 0 }.map { val s = 12 * log2(it / 55); val near = listOf(0, 2, 4, 7, 9, 12).minOf { n -> abs(s.mod(12.0) - n) }; near }
        println("popstar distance from notes: $off")
        assertTrue(off.sorted()[off.size / 2] < 0.3)
    }

    @Test fun pitchTrackIsRight() {
        val x = speech(2000, { 220.0 }); val t = pitchTrack(FloatArray(x.size) { x[it] / 32768f }).filter { it > 0 }
        assertTrue(t.size > 60); assertEquals(220f, t.sorted()[t.size / 2], 3f)
    }

    @Test fun orderMatters() {
        val a = FxSlot("robot"); val b = FxSlot("echo")
        assertFalse(FxRack.apply(voice, listOf(a, b)).contentEquals(FxRack.apply(voice, listOf(b, a))))
        assertArrayEquals(FxRack.apply(voice, List(9) { b }), FxRack.apply(voice, List(MAX_FX) { b }))
    }

    @Test fun hardInputs() {
        val square = ShortArray(RATE) { if (it / 120 % 2 == 0) 32767 else -32768 }
        for (id in FxRack.all) for (x in listOf(square, ShortArray(0), ShortArray(1) { 9000 }, ShortArray(700) { 9000 }, ShortArray(RATE))) {
            val y = fx(id, 1f, x)
            assertEquals(id, x.size, y.size)
            assertTrue(id, y.all { abs(it.toInt()) <= 31_200 } || y.contentEquals(x))
        }
        assertTrue(fx("reverb", 1f, ShortArray(RATE)).all { it.toInt() == 0 })
    }

    @Test fun quietPlayersGetTheSameEffect() {
        val quiet = ShortArray(voice.size) { (voice[it] / 8).toShort() }
        assertEquals(rms(fx("megaphone")) / 8, rms(fx("megaphone", x = quiet)), 0.002)
    }

    @Test fun speed() {
        val x = speech(25_000)
        FxRack.apply(x, FxRack.all.take(6).map { FxSlot(it) })
        for (id in FxRack.all) { val t = System.nanoTime(); fx(id, 0.6f, x); println("%-11s %4d ms".format(id, (System.nanoTime() - t) / 1_000_000)) }
        val t = System.nanoTime(); FxRack.apply(x, listOf("crowd", "popstar", "robot", "monster", "whisper", "reverb").map { FxSlot(it) })
        val ms = (System.nanoTime() - t) / 1_000_000; println("slowest six on 25 s: $ms ms"); assertTrue(ms < 6000)
        val u = System.nanoTime(); Mixer.mix(x, List(8) { x }); println("mix of 8: ${(System.nanoTime() - u) / 1_000_000} ms")
    }

    // ---- mixer ----
    @Test fun mixLevelsQuietAndLoud() {
        val bed = ShortArray(msToSamples(3000))
        val loud = Mixer.mix(bed, listOf(speech(3000, level = 0.25f))); val quiet = Mixer.mix(bed, listOf(speech(3000, level = 0.012f, noise = 0.0003f)))
        println("levels ${rms(loud)} ${rms(quiet)}")
        assertEquals(1.0, rms(loud) / rms(quiet), 0.12)
    }

    @Test fun mixDucksAndNeverClips() {
        val bed = ShortArray(msToSamples(6000)) { (3000 * sin(it * TAU * 440 / RATE)).toInt().toShort() }
        assertArrayEquals(bed, Mixer.mix(bed, emptyList()))
        assertArrayEquals(bed, Mixer.mix(bed, listOf(ShortArray(bed.size))))
        // a tone only the bed has, measured while an all but silent-at-440 voice talks
        val v = ShortArray(bed.size); speech(2000).copyInto(v, msToSamples(2000))
        val out = Mixer.mix(bed, listOf(v))
        fun tone(from: Int): Double { var s = 0.0; var c = 0.0; val a = msToSamples(from); for (i in a until a + RATE) { s += out[i] * sin(i * TAU * 440 / RATE); c += out[i] * cos(i * TAU * 440 / RATE) }; return hypot(s, c) * 2 / RATE }
        assertEquals(3000.0, tone(500), 60.0); assertEquals(1500.0, tone(2700), 300.0); assertEquals(3000.0, tone(4900), 150.0)

        val full = Mixer.mix(ShortArray(RATE * 2) { if (it / 100 % 2 == 0) 32767 else -32768 }, List(8) { speech(2500, level = 0.3f) })
        assertEquals(RATE * 2, full.size); assertTrue(full.maxOf { abs(it.toInt()) } in 28_000..31_200)
        assertEquals(1001, Mixer.mix(ShortArray(1001), listOf(speech(500), ShortArray(3))).size); assertEquals(0, Mixer.mix(ShortArray(0), listOf(voice)).size)
    }

    @Test fun mouthFollowsTheVoice() {
        for (level in listOf(0.01f, 0.2f)) {
            val x = speech(4000, level = level, noise = level / 40)
            speech(4000, level = level / 1000, noise = level / 40).copyInto(x, msToSamples(2000), msToSamples(2000), msToSamples(3000))
            val m = Mixer.mouth(x)
            assertEquals(200, m.size); assertTrue(m.all { it in 0f..1f }); assertTrue(m.maxOrNull()!! > 0.9f)
            assertTrue("closed in the pause", (103 until 149).all { m[it] == 0f })
            assertTrue("open on syllables", (0 until 8).all { m[(it * 250 + 90) / 20] > 0.5f })
        }
        assertTrue(Mixer.mouth(ShortArray(RATE)).all { it == 0f })
        val n = Noise(3); assertTrue("room noise", Mixer.mouth(ShortArray(RATE * 2) { toShort(n.next() * 0.01f) }).all { it == 0f })
        assertEquals(0, Mixer.mouth(ShortArray(0)).size); assertEquals(1, Mixer.mouth(ShortArray(5)).size)
    }

    // ---- mumble ----
    @Test fun mumbleTalksOnTheCuesOnly() {
        val role = Role("Bo", "", 0, listOf(Cue(500, 2200), Cue(3000, 3700), Cue(4900, 9000), Cue(100, 50)))
        val x = Mumble.voice(role, 5000, 1); dump("mumble", x); dump("mumble2", Mumble.voice(role, 5000, 2))
        assertEquals(msToSamples(5000), x.size)
        for ((a, b) in listOf(0 to 500, 2200 to 3000, 3700 to 4900)) assertEquals(0.0, rms(x, msToSamples(a), msToSamples(b)), 0.0)
        assertTrue(rms(x, msToSamples(500), msToSamples(2200)) in 0.05..0.2)
        assertArrayEquals(x, Mumble.voice(role, 5000, 1)); assertFalse(x.contentEquals(Mumble.voice(role, 5000, 2)))
        val m = Mixer.mouth(x).slice(25 until 110)
        val dips = m.zipWithNext().count { (a, b) -> a >= 0.45f && b < 0.45f }
        println("mumble syllable dips $dips"); assertTrue(dips in 4..14)
    }

    // ---- pieces of the device code ----
    @Test fun takeIsShiftedAndExact() {
        val raw = ShortArray(100) { it.toShort() }
        assertArrayEquals(ShortArray(80) { (it + 20).toShort() }, trimTake(raw, 20, 80))
        assertArrayEquals(ShortArray(100) { max(0, it - 5).toShort() }, trimTake(raw, -5, 100))
        assertEquals(50, trimTake(raw, 90, 50).size); assertEquals(50, trimTake(raw, 200, 50).size)
    }

    @Test fun captureClockIsSmoothOverLumpyReads() {
        val c = CaptureClock(); var last = 0; val ms = 1_000_000L; val base = 7_000_000_000L
        assertEquals(0, c.positionMs(base))
        // sound starts at base+100; reads come up to 35 ms late
        for (t in 0..2000) {
            if (t >= 120 && t % 40 == 0) c.got(base + t * ms, msToSamples(t - 100 - if (t / 40 % 3 == 0) 0 else 35))
            val p = c.positionMs(base + t * ms)
            assertTrue(p >= last)
            if (t > 250) assertEquals(t - 100.0, p.toDouble(), 2.0)
            last = p
        }
        assertTrue("a dead microphone stops the clock", c.positionMs(base + 9000 * ms) <= 2200)
    }

    @Test fun playClockIsSmoothOverJitter() {
        val c = SmoothClock(); val n = Noise(5); var last = 0.0; val ms = 1_000_000L
        assertEquals(0.0, c.read(5 * ms, 0.0), 0.0)
        for (t in 0..5000 step 16) {
            val p = c.read((1000 + t) * ms, max(0.0, t - 50 + 12.0 * n.next()))
            assertTrue(p >= last); if (t > 600) { assertEquals(t - 50.0, p, 8.0); assertEquals(16.0, p - last, 3.0) }
            last = p
        }
        repeat(200) { c.read((6000 + it * 16) * ms, 5000.0) }
        assertTrue("holds when the device stalls", c.read(9999 * ms, 5000.0) <= 5130)
    }

    @Test fun audiblePosition() {
        assertEquals(1000.0, audibleMs(48_000, null, 0, 5), 0.01)
        assertEquals(1500.0, audibleMs(96_000, 48_000, 1_000_000_000, 1_500_000_000), 0.01)
        assertEquals("not past what was taken", 1100.0, audibleMs(52_800, 48_000, 1_000_000_000, 1_500_000_000), 0.01)
    }

    @Test fun resampling() {
        for (hz in listOf(8000, 22050, 44100, 96000)) {
            val r = Resampler(hz); val x = FloatArray(hz) { (0.5 * sin(TAU * 1000 * it / hz)).toFloat() }
            var out = FloatArray(0); var i = 0; var k = 1
            while (i < x.size) { val e = min(x.size, i + k); out += r.add(x.copyOfRange(i, e)); i = e; k = k * 3 % 5000 + 1 }
            out += r.end()
            assertEquals("$hz", RATE.toDouble(), out.size.toDouble(), 6.0)
            for (j in 2000 until 46_000) assertEquals("$hz at $j", 0.5 * sin(TAU * 1000 * j / RATE), out[j].toDouble(), 0.004)
        }
        // what 48 kHz can't hold must not fold back
        val r = Resampler(96_000); val y = r.add(FloatArray(96_000) { sin(TAU * 31_000 * it / 96_000).toFloat() })
        assertTrue(sqrt(y.drop(500).sumOf { it.toDouble() * it } / y.size) < 0.01)
    }
}
