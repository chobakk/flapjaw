package com.flapjaw.game.editor

import com.flapjaw.game.audio.RATE
import com.flapjaw.game.model.Cue
import com.flapjaw.game.model.Role
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.util.Random
import kotlin.math.*

class DspTest {
    private val rnd = Random(7)
    private val len = 20
    private val said = listOf(2000..4200, 6500..8000, 11000..14500, 17000..18600)

    /** Speech-like sound: a gliding buzz through three moving resonances, in syllables, with hiss in between. */
    private fun talk(): FloatArray {
        val x = FloatArray(len * RATE)
        for (s in said) {
            var phase = 0.0; val y1 = DoubleArray(3); val y2 = DoubleArray(3); var f = doubleArrayOf(500.0, 1500.0, 2500.0); var hiss = false
            for (i in s.first * 48 until s.last * 48) {
                val k = i - s.first * 48
                if (k % 8600 == 0) { f = doubleArrayOf(300 + rnd.nextDouble() * 500, 900 + rnd.nextDouble() * 1300, 2400 + rnd.nextDouble() * 500); hiss = rnd.nextInt(4) == 0 }
                val pitch = 130 + 25 * sin(k / 9000.0) + 12 * sin(k / 2300.0); phase += pitch / RATE
                val push = if (phase >= 1) { phase -= 1.0; 1.0 } else 0.0
                val inp = if (hiss) rnd.nextGaussian() * 0.05 else push + rnd.nextGaussian() * 0.002; var o = 0.0
                for (r in 0..2) { val q = exp(-PI * (80 + 40 * r) / RATE); val v = inp * (1 - q) * 8 + 2 * q * cos(2 * PI * f[r] / RATE) * y1[r] - q * q * y2[r]; y2[r] = y1[r]; y1[r] = v; o += v / (r + 1) }
                x[i] = (o * sin(PI * (k % 8600) / 8600).pow(0.6)).toFloat()
            }
        }
        return level(x)
    }
    private fun level(x: FloatArray): FloatArray { val on = x.filter { it != 0f }; val r = sqrt(on.sumOf { (it * it).toDouble() } / on.size).toFloat(); return FloatArray(x.size) { x[it] / r } }

    /** Plucked tune, held chord and drums, with some of it off to the sides. */
    private fun band(): Pair<FloatArray, FloatArray> {
        val l = FloatArray(len * RATE); val r = FloatArray(len * RATE); val notes = doubleArrayOf(220.0, 261.6, 329.6, 392.0, 440.0, 523.3)
        for (b in 0 until len * 2) { val at = b * RATE / 2; val n = notes[rnd.nextInt(6)]; val pan = b % 3 / 2f; val chord = notes[(b / 4) % 3] / 2
            for (i in 0 until RATE / 2) { val t = i / RATE.toDouble()
                val pluck = (1..6).sumOf { sin(2 * PI * n * it * t) / it } * exp(-5 * t); val hold = (1..4).sumOf { sin(2 * PI * chord * it * t) / it } * 0.4
                val drum = if (b % 2 == 0) sin(2 * PI * 55 * t) * exp(-14 * t) * 1.5 else rnd.nextGaussian() * exp(-30 * t) * 0.8
                l[at + i] += (pluck * (1 - pan) + hold + drum).toFloat(); r[at + i] += (pluck * pan + hold * 0.4 + drum).toFloat() } }
        return level(l) to level(r)
    }
    private fun noise(): FloatArray { var a = 0.0; return level(FloatArray(len * RATE) { a = a * 0.97 + rnd.nextGaussian(); a.toFloat() }) }

    private fun db(good: Double, bad: Double) = 10 * log10(good / bad)
    /** How close the bed is to the real background inside the lines, before and after. */
    private fun tryOut(name: String, talk: List<IntRange>?, bl: FloatArray, br: FloatArray?, speechOverBedDb: Int): Pair<Double, Double> {
        val v = talk(); val g = 10.0.pow(-speechOverBedDb / 20.0).toFloat(); fun s(x: Float) = (x * 2500).roundToInt().coerceIn(-32768, 32767).toShort()
        val l = ShortArray(v.size) { s(v[it] + bl[it] * g) }; val r = br?.let { b -> ShortArray(v.size) { s(v[it] + b[it] * g) } }
        val mix = if (r == null) l else ShortArray(l.size) { ((l[it] + r[it]) / 2).toShort() }
        val voice = VoiceSplit.voice(mix, talk); assertEquals(l.size, voice.size)
        var bed = 0.0; var before = 0.0; var after = 0.0; var left = 0.0; var all = 0.0
        for (c in said) for (i in c.first * 48 until c.last * 48) {
            val b = (bl[i] + (br?.get(i) ?: bl[i])) / 2 * g * 2500.0; val mix = (l[i] + (r?.get(i) ?: l[i])) / 2.0; val e = mix - voice[i] - b; val w = v[i] * 2500.0
            bed += b * b; before += w * w; after += e * e; left += e * w; all += w * w
        }
        val found = SpeechFinder.find(voice, r?.let { q -> ShortArray(l.size) { ((l[it] + q[it]) / 2).toShort() } } ?: l); var hit = 0; var miss = 0; var extra = 0
        for (t in 0 until len * 1000 step 10) { val a = said.any { t in it }; val b = found.any { t in it }; if (a && b) hit++ else if (a) miss++ else if (b) extra++ }
        println("$name: bed SDR inside lines %.1f -> %.1f dB, voice left %.1f dB, speech found %d%%, false %d%% of found, %d stretches of ${said.size}".format(db(bed, before), db(bed, after), 20 * log10(abs(left / all) + 1e-6), 100 * hit / (hit + miss), 100 * extra / max(1, hit + extra), found.size))
        assertTrue("$name finds speech", hit > 9 * miss)
        if (talk != null) assertTrue("$name: silence between the lines is touched", (0 until 1600 * 48).all { voice[it].toInt() == 0 })
        return db(bed, before) to db(bed, after)
    }

    @Test fun takesVoicesOutOfMusicAndNoise() {
        val (a, b) = band(); val hiss = noise(); val mono = FloatArray(a.size) { (a[it] + b[it]) / 2 }
        for ((name, l, r) in listOf(Triple("stereo music", a, b), Triple("mono music", mono, null), Triple("mono noise", hiss, null))) for (over in listOf(3, 10)) {
            val (was, now) = tryOut("$name, speech +$over dB", null, l, r, over)
            assertTrue("$name +$over: $was -> $now", now > was + 5)
            val (_, told) = tryOut("$name, speech +$over dB, times known", said, l, r, over); assertTrue("$name +$over: $told", told > was + 5)
        }
    }

    @Test fun leavesSilenceAndShortInputAlone() {
        assertTrue(VoiceSplit.voice(ShortArray(RATE)).all { it.toInt() == 0 }); assertEquals(0, VoiceSplit.voice(ShortArray(0)).size); assertEquals(100, VoiceSplit.voice(ShortArray(100) { 500 }, listOf(0..2)).size)
        assertEquals(emptyList<IntRange>(), SpeechFinder.find(ShortArray(RATE * 3), ShortArray(RATE * 3)))
    }
    @Test fun musicWithoutSpeech() {
        val (a, b) = band(); val m = ShortArray(a.size) { ((a[it] + b[it]) * 1200).toInt().toShort() }; val f = SpeechFinder.find(VoiceSplit.voice(m), m)
        println("music only: ${f.size} stretches suggested by mistake, ${f.sumOf { it.last - it.first }} of ${len * 1000} ms"); assertTrue(f.sumOf { it.last - it.first } < len * 1000 / 4)
    }
    @Test(expected = Cancelled::class) fun stops() { VoiceSplit.voice(ShortArray(RATE * 2) { 100 }) { if (it > 0.1f) throw Cancelled() } }

    @Test fun fftKnowsASine() {
        val f = Fft(64); val re = FloatArray(64) { cos(2 * PI * 5 * it / 64).toFloat() }; val im = FloatArray(64); f.run(re, im)
        assertEquals(32f, re[5], 1e-3f); assertEquals(32f, re[59], 1e-3f); assertEquals(0f, hypot(re[6], im[6]), 1e-3f)
    }
    @Test fun silencesLinesOnlyWhenAsked() {
        val mix = ShortArray(RATE * 3) { 1000 }; val voice = ShortArray(RATE * 3) { 400 }
        val d = Draft(lengthMs = 3000, strength = 0.5f, roles = listOf(Role("a", "", 0, listOf(Cue(1000, 1500))), Role("b", "", 0, listOf(Cue(1200, 2000)))))
        assertTrue(Pcm.bed(mix, voice, d).all { it.toInt() == 800 })
        val q = Pcm.bed(mix, voice, d.copy(hush = true)); assertEquals(800, q[RATE / 2].toInt()); assertTrue((RATE..2 * RATE).all { q[it].toInt() == 0 }); assertEquals(800, q[RATE * 5 / 2].toInt())
    }
    @Test fun knowsWhetherTheVoicesAreGone() {
        val voice = ShortArray(RATE * 3) { (4000 * sin(it / 20.0)).toInt().toShort() }; val d = Draft(lengthMs = 3000, strength = 1f, roles = listOf(Role("a", "", 0, listOf(Cue(1000, 1500)))))
        fun left(noise: Int) = ShortArray(RATE * 3) { (voice[it] + (if (it / RATE == 1) rnd.nextGaussian() * noise else 20_000.0)).toInt().toShort() }
        assertTrue(Pcm.drop(left(200), voice, d) > 20); assertTrue(Pcm.drop(left(5000), voice, d) < 4); assertEquals(0f, Pcm.drop(voice, voice, d.copy(roles = emptyList())), 0f)
    }
    @Test fun resamplesCleanly() {
        val n = 44100; val x = ShortArray(n) { (10000 * sin(2 * PI * 5000 * it / 44100)).roundToInt().toShort() }; val y = Pcm.toAppRate(x, 44100, RATE); var e = 0.0; var s = 0.0
        for (i in 1000 until RATE - 1000) { val t = 10000 * sin(2 * PI * 5000 * i / RATE); e += (y[i] - t).pow(2); s += t * t }
        assertTrue("SNR ${db(s, e)}", db(s, e) > 45)
    }
    @Test fun placesDecodedSoundByItsTime() {
        val t = SoundTrack(1000, 100, true)
        t.add(-20_000, ShortArray(40) { it.toShort() }, 1) // 20 early samples are dropped
        t.add(20_400, ShortArray(10) { 7 }, 1) // rounding: carries on without a hole
        t.add(90_000, ShortArray(30) { 9 }, 1) // a real gap; the tail is cut
        assertEquals(20, t.l[0].toInt()); assertEquals(39, t.l[19].toInt()); assertEquals(7, t.l[20].toInt()); assertEquals(0, t.l[50].toInt()); assertEquals(9, t.l[99].toInt()); assertNull(t.r)
        val six = SoundTrack(1000, 10, true); six.add(0, shortArrayOf(100, 0, 1000, 5000, 0, 200), 6); assertEquals(807, six.l[0].toInt()); assertEquals(807, six.r!![0].toInt())
    }
    @Test fun measuresEncoderDelay() {
        val a = ShortArray(12000) { if (it in 4000..8000) (rnd.nextGaussian() * 5000).toInt().toShort() else 0 }
        assertEquals(1713, Pcm.lag(a, ShortArray(14000) { if (it >= 1713 && it - 1713 < a.size) (a[it - 1713] * 0.7 + rnd.nextGaussian() * 300).toInt().toShort() else 0 }, 4096))
        assertEquals(0, Pcm.lag(a, ShortArray(14000) { rnd.nextInt(5000).toShort() }, 4096)); assertEquals(0, Pcm.lag(a, ShortArray(0), 4096))
    }
    @Test fun soundFilesComeBackWhole() { val f = File.createTempFile("pcm", "pcm"); val x = ShortArray(100_001) { (it * 7).toShort() }; Pcm.write(f, x); assertArrayEquals(x, Pcm.read(f)); f.delete() }
    /** Packed files take the sound of old and new films alike, come back within what nobody can hear, and don't get worse each time. */
    @Test fun packedSoundFiles() {
        val f = File.createTempFile("pcm", "pcm"); val rnd = java.util.Random(4)
        val hard = ShortArray(20_000) { i -> when (i / 5000) { 0 -> if (i % 2 == 0) 32767 else -32768; 1 -> rnd.nextInt(65536) - 32768; 2 -> 0; else -> (20_000 * Math.sin(i / 40.0) * Math.sin(i / 3000.0)).toInt() }.toShort() }
        for (x in listOf(hard, ShortArray(0), ShortArray(3) { 9 }, ShortArray(9000), hard.copyOf(4097))) {
            Pcm.write(f, x); Pcm.pack(f); val y = Pcm.read(f); assertEquals(x.size, y.size); for (i in x.indices) assertTrue("$i: ${x[i]} ${y[i]}", Math.abs(x[i] - y[i]) <= 3)
            val b = f.readBytes(); Pcm.pack(f); assertArrayEquals(b, f.readBytes()); Pcm.write(f, y); Pcm.pack(f); assertArrayEquals(y, Pcm.read(f))
        }
        Pcm.write(f, ShortArray(RATE * 10)); Pcm.pack(f); assertTrue("silence costs nothing", f.length() < 200)
        if (FilmLab.here) { val speech = FilmLab.run("ffmpeg", "-y", "-v", "error", "-i", "app/src/test/sound/two.ogg", "-ar", "$RATE", "-ac", "1", "-f", "s16le", f.path).let { f.length() }; Pcm.pack(f); assertTrue("${f.length()} of $speech", f.length() < speech * 0.55) }
        System.getenv("PCMS")?.split(":")?.forEach { p -> val g = File(p); val n = g.length(); val t = System.nanoTime(); Pcm.pack(g); val m = System.nanoTime(); Pcm.read(g); println("com.flapjaw.kt: $p ${g.length() * 100 / n}% pack ${(m - t) / 1000000} ms read ${(System.nanoTime() - m) / 1000000} ms") }; f.delete()
    }
}
