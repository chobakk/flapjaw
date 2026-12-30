// build.sh compiles tests as a stranger to main, so internals need this
@file:Suppress("INVISIBLE_MEMBER", "INVISIBLE_REFERENCE")

package com.flapjaw.game.audio

import com.flapjaw.game.scenes.Tune
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowAudioTrack
import org.robolectric.shadows.ShadowLooper
import org.robolectric.util.ReflectionHelpers
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs

@RunWith(RobolectricTestRunner::class)
class MusicTest {
    private val ctx = RuntimeEnvironment.getApplication()
    private fun waitFor(what: () -> Boolean) { val end = System.nanoTime() + 60_000_000_000; while (!what()) { if (System.nanoTime() > end) fail("timed out"); Thread.sleep(5); ShadowLooper.idleMainLooper() } }
    private fun shorts(b: ByteArray, o: ByteOrder) = ShortArray(b.size / 2).also { ByteBuffer.wrap(b).order(o).asShortBuffer().get(it) }
    private fun file(n: String) = File(ctx.cacheDir.listFiles()!!.first { it.name.startsWith("sound-") }, n)

    /** Other tests in the same process may have made the sounds already, in a folder that is gone now. */
    @Before fun fresh() {
        waitFor { ReflectionHelpers.getField<Boolean>(Music, "making") == false && (ReflectionHelpers.getField<Any?>(Sfx, "pool") == null || Sfx.Kind.APPLAUSE.ids.get(0) != 0) }
        ReflectionHelpers.setField(Music, "made", false); for (d in ReflectionHelpers.getField<List<Any>>(Music, "discs")) { ReflectionHelpers.setField(d, "bars", 0); ReflectionHelpers.setField(d, "at", 0) }
        // A recording whose looper went away with its test never lets go
        ReflectionHelpers.setField(Focus, "leaving", false); ReflectionHelpers.getField<MutableMap<*, *>>(Focus, "holders").clear()
        ReflectionHelpers.setField(Sfx, "pool", null); Sfx.Kind.APPLAUSE.ids.set(0, 0); Sfx.Kind.TICK.last = -9999; Sfx.away = false
    }

    @Test fun musicAndSoundEffectsSwitchApart() {
        val p = com.flapjaw.game.Prefs(ctx); assertTrue(p.sound && p.music)
        p.sound = false; assertTrue("the music went with the sound effects", p.music)
        p.music = false; p.sound = true; assertFalse("the sound effects brought the music back", p.music)
        // Before the two were split there was only "sound"
        ctx.getSharedPreferences("flapjaw", 0).edit().clear().putBoolean("sound", false).commit(); assertFalse(p.music)
        p.sound = true; assertFalse(p.music)
        ctx.getSharedPreferences("flapjaw", 0).edit().clear().commit()
    }

    @Test fun oneTuneTakesOverFromAnotherOnTheBeat() {
        val heard = ByteArrayOutputStream(); val listener = ShadowAudioTrack.OnAudioDataWrittenListener { _, b, _ -> synchronized(heard) { heard.write(b) }; Thread.sleep(1) }
        File(ctx.cacheDir, "tune-123").writeBytes(ByteArray(9)); File(ctx.cacheDir, "sound-1").mkdirs()
        ShadowAudioTrack.addAudioDataListener(listener)
        try {
            fun size() = synchronized(heard) { heard.size() / 2 }
            Music.arrive(ctx); Music.want(ctx, true, Tune.TENSE); waitFor { size() > 2 * RATE }
            assertEquals("old sounds are gone", 1, ctx.cacheDir.listFiles()!!.count { it.name.startsWith("tune-") || it.name.startsWith("sound-") })
            // The main tune is made first and bridges the time until the wanted one is there
            waitFor { ReflectionHelpers.getField<Boolean>(Music, "making") == false }; val now = size(); waitFor { size() > now + 3 * RATE }
            Music.want(ctx, false); waitFor { ReflectionHelpers.getStaticField<java.util.concurrent.atomic.AtomicInteger>(Class.forName("com.flapjaw.game.audio.Music\$Loop"), "going").get() == 0 }
            val x = synchronized(heard) { shorts(heard.toByteArray(), ByteOrder.nativeOrder()) }
            val main = shorts(file("MAIN.pcm").readBytes(), ByteOrder.LITTLE_ENDIAN); val tense = shorts(file("TENSE.pcm").readBytes(), ByteOrder.LITTLE_ENDIAN)
            for (k in 0 until RATE) assertEquals(main[k].toFloat(), x[FRAME + k].toFloat(), 1f)
            // Half a second before the end is the other tune alone, at the same place of its phrase
            val end = (x.size / RATE - 1) * RATE; val at = (0 until tense.size - RATE step RATE / 2).filter { p -> (0 until 4800).all { abs(tense[p + it] - x[FRAME + end - RATE / 2 + it]) <= 1 } }
            assertTrue("not the wanted tune", at.isNotEmpty()); assertEquals((end - RATE / 2) % (8 * RATE), at[0] % (8 * RATE))
            fun jump(p: ShortArray) = (1 until p.size).maxOf { abs(p[it] - p[it - 1]) }
            assertTrue("a click", jump(x) <= jump(main) + jump(tense)); assertTrue("stopped without fading", abs(x.last().toInt()) < 60)
        } finally { ShadowAudioTrack.removeAudioDataListener(listener); Music.want(ctx, false) }
    }

    @Test fun tunesMeetAtTheSamePlaceOfAPhrase() { for (at in listOf(0, 8, 72)) for (from in listOf(0, RATE / 2, 9 * RATE, 83 * RATE + RATE / 2)) { val p = Music.entry(at, from); assertEquals(from % (8 * RATE), p % (8 * RATE)); assertTrue(p in at * RATE until (at + 8) * RATE) } }

    /** The dark is silent from when the lamp goes out until the light comes, and the prize is heard when it is caught. */
    @Test fun thePrizeGivingKeepsTime() {
        val p = com.flapjaw.game.scenes.Props(); val a = p.suspense(); val b = p.triumph(); java.io.File("build/shots").mkdirs(); for ((n, x) in listOf("suspense" to a, "triumph" to b)) java.io.File("build/shots/$n.pcm").writeBytes(ByteBuffer.allocate(2 * x.size).order(ByteOrder.LITTLE_ENDIAN).also { it.asShortBuffer().put(x) }.array())
        fun loud(x: ShortArray, ms: Long, n: Int = 40): Double { val at = msToSamples(ms.toInt()); return Math.sqrt((at until at + msToSamples(n)).sumOf { x[it].toDouble() * x[it] } / msToSamples(n)) }
        val hunt = com.flapjaw.game.ui.FinalScreen.HUNT; val catch = com.flapjaw.game.ui.FinalScreen.CATCH; assertTrue("the last clack", loud(a, hunt) > 3 * loud(a, hunt + com.flapjaw.game.ui.FinalScreen.DARK - 60)); assertTrue(loud(a, 2600, 300) > 1.5 * loud(a, 300, 300))
        assertTrue("the catch", loud(b, catch) > 1.5 * loud(b, catch - 60)); for (x in listOf(a, b)) assertTrue("too long for the sound pool", x.size * 2 < 1_000_000)
    }

    @Test fun soundsStayAwayFromAnOpenMicrophone() {
        Sfx.load(ctx); waitFor { Sfx.Kind.APPLAUSE.ids.get(0) != 0 }
        val pool = shadowOf(ReflectionHelpers.getField<android.media.SoundPool>(Sfx, "pool"))
        val taps = List(3) { file("TICK$it.wav").path }; fun played() = taps.map { pool.getPathPlaybacks(it).size }
        val wav = file("TICK0.wav").readBytes(); assertEquals("RIFF", String(wav, 0, 4)); assertEquals(wav.size - 44, ByteBuffer.wrap(wav).order(ByteOrder.LITTLE_ENDIAN).getInt(40))
        for (i in 0..3) Sfx.play(Sfx.Kind.TICK); assertEquals("three, two, one climb", listOf(1, 1, 2), played())
        Sfx.hush(true); Sfx.play(Sfx.Kind.TICK); assertEquals(listOf(1, 1, 2), played())
        Sfx.hush(); Sfx.play(Sfx.Kind.TICK); assertEquals("still recording", listOf(1, 1, 2), played())
        Sfx.hush(false); Sfx.play(Sfx.Kind.TICK); assertEquals(listOf(1, 1, 3), played())
        Sfx.away = true; Sfx.play(Sfx.Kind.TICK); assertEquals("in the background", listOf(1, 1, 3), played()); Sfx.away = false
    }
}
