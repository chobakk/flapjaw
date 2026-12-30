// build.sh compiles tests as a stranger to main, so internals need this
@file:Suppress("INVISIBLE_MEMBER", "INVISIBLE_REFERENCE")

package com.flapjaw.game.audio

import android.media.AudioManager
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowAudioTrack
import org.robolectric.shadows.ShadowLooper
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Collections
import kotlin.math.*

@RunWith(RobolectricTestRunner::class)
class LiveFxTest {
    private fun sine(n: Int, hz: Double, loud: Int = 9000) = ShortArray(n) { (loud * sin(TAU * hz * it / RATE)).toInt().toShort() }
    /** The largest step from one sample to the next: a click is a step that the sound itself never takes. */
    private fun step(x: ShortArray, from: Int = 1, to: Int = x.size) = (from until to).maxOf { abs(x[it] - x[it - 1]) }
    private fun Turntable.blocks(n: Int): ShortArray { val out = ShortArray(n * FRAME); val b = ShortArray(FRAME); for (k in 0 until n) { read(b); b.copyInto(out, k * FRAME) }; return out }

    @Test fun roundAndRoundWithoutAClick() {
        val t = Turntable(Round(sine(RATE, 440.0))); val x = t.blocks(230) // 4.6 s of a sound of 1 s
        assertTrue(step(x) <= step(sine(RATE, 440.0))); assertEquals(msToSamples(600), t.at)
        for (ms in listOf(0, 999, 1000, 3500)) assertEquals(msToSamples(ms % 1000), t.where(msToSamples(ms).toLong()))
    }

    @Test fun anotherSoundTakesOverAtTheSamePlace() {
        val a = sine(RATE, 440.0); val b = sine(RATE, 600.0); val t = Turntable(Round(a)); val x = t.blocks(20); t.put(Round(b)); val y = t.blocks(60)
        assertTrue("click: ${step(x + y)}", step(x + y) <= 1.1 * step(b)); assertEquals(msToSamples(600), t.at)
        for (i in FRAME until y.size) assertEquals(b[(x.size + i) % RATE], y[i])
        // Only the last of several counts, and one that is not there yet at this place has to wait
        t.put(Round(a)); t.put(Round(ShortArray(RATE / 5) { 77 }, msToSamples(800), RATE)); val z = t.blocks(15)
        assertEquals("the sound of before goes on", b[msToSamples(790)], z[msToSamples(190)]); assertEquals(77, z[msToSamples(230)].toInt())
    }

    @Test fun aPieceStartsOverUntilTheRestIsThere() {
        val whole = sine(3 * RATE, 440.0); val from = 24_000; val t = Turntable(Round(whole.copyOfRange(from, from + RATE), from, whole.size))
        assertEquals(from, t.at); val x = t.blocks(70); assertTrue(step(x) <= 1.1 * step(whole))
        for (n in listOf(0, 40_000, 47_000)) assertEquals(from + n, t.where(n.toLong()))
        val turn = RATE - FRAME; assertEquals("the picture goes back with it", from, t.where(turn.toLong())); assertEquals(from + 5000, t.where(turn + 5000L)); assertEquals(from - 1 + turn, t.where(turn - 1L))
        t.put(Round(whole)); val at = t.at; val y = t.blocks(10); for (i in FRAME until y.size) assertEquals(whole[at + i], y[i])
    }

    private val bed = sine(20 * RATE, 200.0, 2500)
    /** Two lines with seven seconds of silence in between, and a third after more than enough. */
    private val take = ShortArray(40 * RATE).also { x -> val v = speech(12_000); v.copyInto(x, 2 * RATE, 0, 3 * RATE); v.copyInto(x, 12 * RATE, 3 * RATE, 7 * RATE); v.copyInto(x, 30 * RATE, 0, 4 * RATE) }

    @Test fun silenceBetweenTheLinesIsLeftOut() {
        val l = Loop(take, bed); assertTrue("${samplesToMs(l.size)} ms", samplesToMs(l.size) in 7000..9000); assertEquals(0, l.size % FRAME)
        val film = (0 until samplesToMs(l.size) step 20).map { l.filmMs(it) }
        assertTrue(film.first() in 1500..2100); assertTrue("both lines, and nothing between them", film.all { it in 1500..5700 || it in 11_500..16_700 } && film.any { it > 15_000 }); assertEquals(1, film.zipWithNext().count { (a, b) -> b - a != 20 })
        val dry = l.render(emptyList()); val heard = Loudness(ShortArray(l.size) { dry[it] }); assertTrue("mostly talk", l.size / FRAME * 0.6 < heard.rms.count { it > 0.03f })
        // One shout, nothing at all, and hardly a film
        assertTrue(Loop(ShortArray(20 * RATE).also { speech(300).copyInto(it, 19 * RATE) }, bed).size >= 3 * RATE - FRAME)
        for (n in listOf(0, 700, RATE, 20 * RATE)) { val q = Loop(ShortArray(n), bed); assertTrue(q.size > 0); q.filmMs(samplesToMs(q.size)); q.render(listOf(FxSlot("robot"))) }
    }

    @Test fun theLoopMeetsItsBeginningWithoutAClick() {
        val l = Loop(take, bed)
        for (fx in listOf(emptyList(), listOf("reverb"), listOf("stutter"), listOf("giant", "echo"))) { val r = l.render(fx.map { FxSlot(it) }); val n = l.size
            val seam = ShortArray(3 * FRAME) { r[n - 3 * FRAME / 2 + it] }; val all = ShortArray(n) { r[it] }
            assertTrue("$fx: ${step(seam)} of ${step(all)}", step(seam) <= 0.7 * step(all)); assertEquals(n / FRAME, r.mouth!!.size) }
        // A piece says the same at the same moment as the whole
        val a = l.render(emptyList()); val b = l.render(emptyList(), RATE, RATE); assertFalse(b.has(0, 1)); assertTrue(b.has(RATE, RATE)); assertFalse(b.has(RATE + 1, RATE))
        var ab = 0.0; var aa = 0.0; var bb = 0.0; for (i in RATE until 2 * RATE) { ab += a[i] * b[i]; aa += a[i] * a[i]; bb += b[i] * b[i] }; assertTrue(ab / sqrt(aa * bb) > 0.98)
    }

    private fun waitFor(what: () -> Boolean) { val end = System.nanoTime() + 60_000_000_000; while (!what()) { if (System.nanoTime() > end) fail("timed out"); Thread.sleep(5); ShadowLooper.idleMainLooper(20, java.util.concurrent.TimeUnit.MILLISECONDS) } }

    @Test fun onlyTheLatestWishCounts() {
        val ctx = RuntimeEnvironment.getApplication(); val sound = Collections.synchronizedList(ArrayList<Short>())
        val ear = ShadowAudioTrack.OnAudioDataWrittenListener { _, b, _ -> val s = ByteBuffer.wrap(b).order(ByteOrder.nativeOrder()).asShortBuffer(); while (s.hasRemaining()) sound += s.get() }; ShadowAudioTrack.addAudioDataListener(ear)
        try {
            val p = PcmPlayer(ctx); val loop = Loop(take, bed); var starts = 0; var cuts = 0; var backs = 0; val l = LiveFx(p, { loop }, { starts++ }, { backs++ }) { cuts++ }
            val slow = List(MAX_FX) { FxSlot("crowd") }; val last = listOf(FxSlot("robot"))
            l.want(emptyList()); waitFor { starts == 1 }
            // A finger that runs over everything: what it leaves behind is given up
            val t = System.nanoTime(); repeat(5) { l.want(slow); Thread.sleep(10) }; l.want(last)
            val want = loop.render(last); fun end(r: Round): Boolean { val n = p.ahead; val x = synchronized(sound) { sound.takeLast(FRAME).toShortArray() }; return p.ahead == n && x.size == FRAME && x.indices.all { x[it] == r[n - FRAME + it] } }
            waitFor { end(want) }; println("latest of six heard after ${(System.nanoTime() - t) / 1_000_000} ms"); Thread.sleep(300); waitFor { end(want) }; assertEquals("one player all the while", 1, starts)
            // While a slider is dragged, steps in between may be missed but not the last
            for (v in 1..30) l.want(listOf(FxSlot("robot", v / 100f)), true); val rest = loop.render(listOf(FxSlot("robot", 0.3f))); waitFor { end(rest) }
            // A call, and the end of it
            val f = shadowOf(ctx.getSystemService(android.content.Context.AUDIO_SERVICE) as AudioManager).lastAudioFocusRequest.listener
            f.onAudioFocusChange(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT); assertEquals(1, cuts); f.onAudioFocusChange(AudioManager.AUDIOFOCUS_GAIN); f.onAudioFocusChange(AudioManager.AUDIOFOCUS_GAIN); assertEquals(1, backs)
            l.want(slow); l.close(); Thread.sleep(2000); val n = sound.size; Thread.sleep(300); ShadowLooper.idleMainLooper(); assertEquals("silent after leaving", n, sound.size)
            assertTrue("nothing goes on", Thread.getAllStackTraces().keys.none { it.isAlive && it.name in listOf("player", "effects") })
        } finally { ShadowAudioTrack.removeAudioDataListener(ear) }
    }
}
