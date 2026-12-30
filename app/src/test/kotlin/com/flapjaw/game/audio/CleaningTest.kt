// build.sh compiles tests as a stranger to main, so internals need this
@file:Suppress("INVISIBLE_MEMBER", "INVISIBLE_REFERENCE")

package com.flapjaw.game.audio

import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Base64
import kotlin.math.*

/** Computed sound only. How the method does on real voices, laughs and rooms was measured with tools/clean.py; here the port must equal that. */
@RunWith(RobolectricTestRunner::class)
class CleaningTest {
    private val model = { File("app/src/main/assets/clean/model.bin").inputStream() }
    private fun clean(x: ShortArray): ShortArray { val c = Cleaning(x, 0, x.size, model); c.heard(x.size); c.start(); return c.result(120_000)!! }

    private val n = msToSamples(9000)
    /** Three lines with a second and a half of pause between them. */
    private val lines = listOf(1000 until 2800, 4300 until 5800, 7300 until 8300)
    private val voice = speech(9000, noise = 0f).also { x -> for (i in x.indices) if (lines.none { samplesToMs(i) in it }) x[i] = 0 }
    private fun mix(level: Float = 1f, vararg of: (Int) -> Float) = ShortArray(n) { i -> var s = voice[i] / 32768f; for (f in of) s += f(i); toShort(s * level) }
    /** Wind of a fan and the hum of its motor. */
    private fun fan(loud: Float): (Int) -> Float { val x = FloatArray(n); val r = Noise(3); for (i in x.indices) x[i] = r.next(); Biquad.low(1500.0).run(x, x); return { i -> loud * (4 * x[i] + 0.5f * sin(TAU * 100 * i / RATE).toFloat()) } }
    /** Two claps in the second pause. */
    private val claps: (Int) -> Float = run { val r = Noise(4); val x = FloatArray(n) { r.next() }; { i -> var s = 0f; for (at in listOf(6300, 6700)) { val t = i - msToSamples(at); if (t >= 0) s += x[i] * exp(-t / 500f) * 0.5f }; s } }
    /** "Ha ha ha ha" in the first pause: bursts of breath and a high voice, six a second. */
    private val laugh: (Int) -> Float = run { val r = Noise(6); val p = speech(9000, { 330.0 - 60 * (it % 1.0) }, 0.2f, 0f); { i -> val t = (samplesToMs(i) - 3100) / 160f; if (t < 0 || t >= 6) { r.next(); 0f } else (p[i] / 32768f + 0.02f * r.next()) * max(0f, sin(PI * (t % 1) / 0.6).toFloat()) } }
    /** Copies of the voice after it, fading by 60 dB in [seconds], as in a tiled kitchen. */
    private fun echo(seconds: Float): (Int) -> Float { val r = Noise(8); val dt = 211; val h = FloatArray((seconds * RATE / dt).toInt()) { r.next() * 10f.pow(-3 * it * dt / (seconds * RATE)) }
        return { i -> var s = 0f; for (k in h.indices) { val at = i - 400 - k * dt; if (at >= 0) s += h[k] * voice[at] / 32768f }; 0.35f * s } }
    private val fan by lazy { mix(0.05f, fan(0.02f), claps, laugh) }
    private val kitchen by lazy { mix(1f, echo(0.6f), claps) }
    private fun db(x: ShortArray, from: Int, to: Int) = 20 * log10(rms(x, msToSamples(from), msToSamples(to)) + 1e-7)

    /** Every 1497th sample of what tools/clean.py makes of the two takes: the first is lifted by 36 dB, in the second echo is taken out, in both claps are brought back. */
    @Test fun isWhatTheScriptMakes() {
        for ((x, want) in listOf(fan to "AQABAP//AAAAAAAAAAAAAP//AAABAAAAAAAAAAAAAQD//wAAAAD//wAAAAAAAAAAAAAAAAAA//8AAP//AAAAAAIACAAAABoA5P+r//n/AAD8//j/swDF/zAAtAAAAAAA/f/v/5cCZwDH/93/AwD///3/8/+t/ycAogCkAAgAAAAIANr/9v8JAf//BAD7/wAAAADg/zIAvAL0/7IAAAABAAoAz//+/xoAAAC3ABYA///+/8f/+/8CAAEAAgABAAMAAAAAAAEAAQAJAJ//DgAAAAAAN/9HAZv//f8AAAAA/f/w/wAAAAAHAOj+3v/+/wMABQCl/uUAAgABAPz/7f///wAAAQAAAP//AAAAAAAAAAAAAAAAnP/jAMb/0v/y/wAA/v/M/1f+Xv/D/wAA/f8BAAEA6f/5/8r/tv/S/wgAAAD9/3oA0f9k/97/4P+///z/AADZ/8b/8f3e/4H/JAD9/wQANQHf/7z/f/+6/0MA/f/9//P/CQACAAAA/P///wEAAQAAAAAAAAAAAAAAAAAAAAAAAAD//xgAAQAAAAAAAAAAAAAAAAAAAAAAAAD//xsACQAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA4v92AMr/of8DAAEA//9FASMA9v8TAPf//P///wAA8f/m//j/4v+d/20A/v8BAMr/9v8RAC8B6//u/wEAAADTAO//AQAAAP7/AgAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=", kitchen to "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAOT/iwHKBmwGqfCt71ECcAKGAfABoAkE9j4J4Qk9+sQEPwDKAFAbPwWX9dIS8vjhAJ//3/4O/dj+aAOQAWL9Hf95///7Zf5hGMT/G/4j+uwBwALkAWEGCRyyB9AK1wXPANwA4v5rBekHgvd2Djr3nAOzAKb8ofjB/rz/HQD6/////f/8/wEAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAP/iWFE35xQNL/8b/pgC1/cfqvvqB/Zr6cPtM+wL+6/6C+Xr/ivl1/Vz+9AKP/9YJ6f5J87L9rv+3AVL+F/+b+mT64ueb+ET6W/3mAf78zQ3G+Pz5b/gQBo4OZfda/vT8+wbS/4T/GAAFAPf/+v///wAA//8BAAAAAAABAAAAAgAOAHQCCAAAAAAAAAAAAAAAAAAAAAAAAAAAAEMEFgD//wAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAANv8UBzf8avVREXkLq/8xFkn/evVsAo7u5f1uAVAD0v01CPD0nftA98gT3vqy/xT6rACOA8UD2QOWAND8dAF8EAn8AQGDACoADwDu/wEAAwD8/wIAAQAAAAAAAAAAAAAAAAD//wAAAAAAAAAAAAA=")) {
            val w = ByteBuffer.wrap(Base64.getDecoder().decode(want)).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer(); val y = clean(x); assertEquals(n, y.size)
            for (i in 0 until w.limit()) assertTrue("sample ${i * 1497}: ${y[i * 1497]}, not ${w[i]}", abs(y[i * 1497] - w[i]) <= 2)
        }
    }

    @Test fun theRoomGoesAndThePlayerStays() {
        val f = clean(fan); val k = clean(kitchen); val whole = mix(1f, claps, laugh); val p = clean(whole)
        for ((a, b) in listOf(0 to 900, 5900 to 6250, 8500 to 9000)) assertTrue("fan at $a: ${db(f, a, b) - db(fan, a, b)} dB", db(f, a, b) < db(fan, a, b) - 18)
        assertTrue("echo: ${db(k, 5900, 6250) - db(kitchen, 5900, 6250)} dB", db(k, 5900, 6250) < db(kitchen, 5900, 6250) - 20)
        for ((x, y) in listOf(fan to f, kitchen to k, whole to p)) for (l in lines) assertEquals("line at ${l.first}", db(x, l.first, l.last), db(y, l.first, l.last), 3.5) // a buzz is no voice: real ones lose less than 1 dB
        for ((x, y) in listOf(fan to f, whole to p)) for ((a, b) in listOf(3100 to 4060, 6300 to 6400, 6700 to 6800)) assertEquals("laugh or clap at $a", db(x, a, b), db(y, a, b), 3.0)
        assertTrue(clean(ShortArray(n)).all { it.toInt() == 0 })
    }

    /** Hands a take over as a microphone does, but no faster than it is worked on. */
    private fun live(x: ShortArray, from: Int, n: Int): ShortArray { val c = Cleaning(x, from, n, model); c.start()
        for (at in 9600..x.size + 9599 step 9600) { c.heard(min(at, x.size)); Thread.sleep(2); while (c.isAlive && c.state != Thread.State.TIMED_WAITING) Thread.sleep(1) }; return c.result(120_000)!! }

    @Test fun worksWhileTheRecordingGoesOn() {
        // The microphone's delay is in front of the take, or the take begins before the recording
        val late = ShortArray(n + 4321); fan.copyInto(late, 4321); assertArrayEquals(clean(fan), live(late, 4321, n))
        val early = ShortArray(n) { fan.getOrElse(it - 1234) { 0 } }; assertArrayEquals(clean(early), live(fan.copyOf(n - 1234), -1234, n))
        // Soft first and loud at the end: it can't know how loud it gets, and has to begin again
        val rising = ShortArray(n) { (voice[it] * if (it < msToSamples(7000)) 0.05f else 1f).toInt().toShort() }; val y = live(rising, 0, n); assertEquals(db(rising, 7300, 8300), db(y, 7300, 8300), 3.5)
    }

    @Test fun givesUpInTime() {
        assertNull("too short", Cleaning(ShortArray(900), 0, 900, model).run { heard(900); start(); result(5000) })
        assertNull("no model", Cleaning(fan, 0, n) { throw java.io.IOException("gone") }.run { heard(n); start(); result(5000) })
        val t = System.nanoTime(); val c = Cleaning(fan, 0, n, model); c.start(); assertNull("never whole", c.result(300)); c.join(3000); assertFalse(c.isAlive); assertTrue(System.nanoTime() - t < 4e9)
    }
}
