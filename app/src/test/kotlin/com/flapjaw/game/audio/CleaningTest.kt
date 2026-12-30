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
        for ((x, want) in listOf(fan to "AQABAP//AAAAAAAAAAAAAP//AAABAAAAAAAAAAAAAQD//wAAAAD//wAAAAABAAAAAAAAAAAA//8AAP//AAAAAAIACAAAABwA4v+m//n/AAD8//f/vQDC/zMAvQAAAP///f/u/7kCbADE/9z/AwD///3/8/+r/ygApACnAAgAAAAIANn/9v8OAf//BQD7/wAAAADf/zQA0gLz/7gAAAABAAoAzf/+/xwAAADXABsA///9/7v/+v8CAAEAAgABAAQA//8AAAEAAQAVAKb/DQABAAAA9f6vAX///f8AAAAA/P/q/wAAAAAKAI7+0//+/wQABgBJ/iMBAgABAPr/5////wAAAQAAAP//AAAAAP//AAAAAAAAhf8TAbv/yv/v/wAA/v/C/wr+Q/+5/wAA/f8BAAEA5f/4/8P/rv/P/wgAAAD8/4IAzf9b/93/3/+7//z/AADY/8P/1/3c/3z/JgD9/wUAQQHe/7n/ev+3/0YA/f/9//P/CgADAAAA/P///wEAAQAAAAAAAAABAAAAAAAAAAAAAAD//xgAAQAAAAAAAAAAAAAAAAAAAAAAAAD//xsACQAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA4P9/AMb/mv8DAAIA/v9cASYA9f8UAPb//P///wAA8P/l//f/4f+Z/3EA/v8BAMf/9v8SAD0B6v/u/wEAAADdAO7/AQAAAP7/AgD//wAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=", kitchen to "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAMv/4QKEC4cJnfeY8Y4BVAQ4A3IDKxH/7+sDIwma+10EPwGgAcklHwjI9M8OtPruAN/+j/20+mf+QQeCBln9ufwQ/4f4H/2pIqT/sP689UoEAAZAA6kJRBmvCf4GMwU+AVIBaf4FCPcGBf01C0L5wQFnAu75Vvjc/i//VQD0//7/+v/3/wMAAAD//wEAAAAAAP//AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAevKqI+v2dgUA/5T/vQD0/CneS/g8/kn9Ffxr+639Jv7b9Hv/tPUG+BH9hgNN/ygS8f0z7Hv8AwCD/6z9D/4o9rH1vuhS9/f6Uf4JAXr8NBdb9jL46vWCBd4N3vYz/aX7bwnO/1EAOAAKAO7/9f/9/wAA/v8CAAEAAQABAAAACQDH/3ICBwD//wAAAAAAAAAAAAAAAAAAAAAAADcEFAD//wAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAALP6MDSX4d++DCe0I8/+iF+IBRfMSAtry+vxYAjcC+fsdDT7u7f38/eEV0PsK/w32zgHUBUUA5QIIAen9AgE1FZn98gBuAFMAGwDf/wEABgD5/wMAAgD/////AAAAAAAAAAD//wAAAAAAAAAAAAA=")) {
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

    /** An engine made with the mouth for five seconds lasts long enough to look like noise; a motor that starts and stays is noise, if as loud. */
    @Test fun aLongNoteIsNoNoise() {
        fun take(upTo: Int) = ShortArray(n + msToSamples(4000)) { val t = samplesToMs(it); if (t in 3000 until upTo) toShort((0.8 * (0.5 - 70.0 * it / RATE % 1) * (0.5 + 0.5 * sin(TAU * 18 * it / RATE))).toFloat()) else if (t < 2800) voice[it] else 0 }
        val note = take(8000); val y = clean(note); for (t in 3100..7800 step 100) assertEquals("note at $t", db(note, t, t + 100), db(y, t, t + 100), 3.0)
        val motor = take(13000); val z = clean(motor); assertTrue("motor: ${db(z, 5000, 12500) - db(motor, 5000, 12500)} dB", db(z, 5000, 12500) < db(motor, 5000, 12500) - 8)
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
