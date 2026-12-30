// build.sh compiles tests as a stranger to main, so internals need this
@file:Suppress("INVISIBLE_MEMBER", "INVISIBLE_REFERENCE")

package com.flapjaw.game.scenes

import android.media.AudioDeviceInfo
import android.media.AudioManager
import com.flapjaw.game.Shot
import com.flapjaw.game.T
import com.flapjaw.game.audio.*
import com.flapjaw.game.editor.FilmLab
import com.flapjaw.game.ui.*
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.AudioDeviceInfoBuilder
import org.robolectric.shadows.ShadowChoreographer
import org.robolectric.shadows.ShadowLooper
import java.io.File
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.math.sin
import kotlin.math.sqrt

/** The voices of the built-in films, made by tools/talk/make.py. */
@RunWith(RobolectricTestRunner::class)
@Config(shadows = [FilmLab.Extractor::class, FilmLab.Codec::class])
class SpokenTest {
    private val ctx = RuntimeEnvironment.getApplication(); private val home = File("app/src/main/assets/talk")
    private val wanted = listOf("fa", "en").flatMap { l -> SceneBook.scenes.flatMap { s -> s.clip.roles.indices.map { Triple(l, s.clip, it) } } }
    private fun file(v: Triple<String, com.flapjaw.game.model.Clip, Int>) = File(home, "${v.first}/${v.second.id}/${v.third}.m4a")

    @Test fun everyRoleHasAVoiceInBothLanguages() =
        assertEquals(wanted.map { file(it).path }.toSet(), home.walk().filter { it.isFile && it.name != "Kokoro-Apache.txt" }.map { it.path }.toSet())

    /** Through the app's own way from file to sound, wave and score. */
    @Test fun theyTalkInTheirLinesAndWhoSpeaksLikeThemScoresHigh() { assumeTrue("no ffmpeg", FilmLab.here); val bad = ArrayList<String>(); val ms = RATE / 1000
        for ((lang, some) in wanted.groupBy { it.first }) { T.load(ctx, lang)
            for ((_, clip, role) in some) { val who = "$lang ${clip.id} $role"; val x = Talk.voice(ctx, clip, role); if (x == null) { bad += "$who: nothing"; continue }
                val cues = clip.roles[role].cues; val wave = Waves.of(ctx, clip)[role]
                for (q in cues) { var e = 0.0; for (i in q.startMs * ms until q.endMs * ms) e += x[i].toDouble() * x[i]; val loud = sqrt(e / ((q.endMs - q.startMs) * ms)); if (loud < 1500) bad += "$who at ${q.startMs}: only $loud"
                    val on = (q.startMs / 20 until q.endMs / 20).count { wave[it] > 0.1f } * 20f / (q.endMs - q.startMs); if (on < 0.33f) bad += "$who at ${q.startMs}: a wave in only $on of the line" }
                val out = BooleanArray(clip.lengthMs) { t -> cues.none { t in it.startMs until it.endMs } }; val loudest = x.indices.maxOf { if (out[it / ms]) abs(x[it].toInt()) else 0 }; if (loudest > 60) bad += "$who: $loudest outside its lines"
                for (k in wave.indices) if (wave[k] > 0f && cues.none { k * 20 in it.startMs - 20 until it.endMs + 200 }) bad += "$who: a wave at ${k * 20}"
                val noise = Noise(5); fun take(at: (Int) -> Float) = Timing.of(wave, cues, ShortArray(x.size) { toShort(at(it) + noise.next() * 0.0004f) }).score
                val same = take { x[it] / 65536f }; val late = take { x.getOrElse(it - 100 * ms) { 0 } / 65536f }; val hum = take { 0.2f * sin(it / 40f) }; val still = take { 0f }
                println("%-24s itself %3d  100 ms late %3d  hum %3d  silence %3d".format(who, same, late, hum, still)); if (same < 95 || late < 90 || hum > 10 || still > 5) bad += "$who: scores $same $late $hum $still" } }
        assertTrue(bad.joinToString("\n"), bad.isEmpty())
    }

    private fun Any.hidden(field: String): Any? = javaClass.getDeclaredField(field).apply { isAccessible = true }.get(this)
    private fun until(ms: Int = 20_000, ok: () -> Boolean) { val end = System.nanoTime() + ms * 1_000_000L; while (!ok()) { assertTrue("too long", System.nanoTime() < end); Thread.sleep(20); ShadowLooper.idleMainLooper(20, TimeUnit.MILLISECONDS) } }

    /** One player alone with headphones: hears everybody first, everybody else while recording, and those nobody recorded in the finished film. */
    @Test @Config(qualifiers = "w411dp-h891dp-xhdpi") fun oneAloneHearsTheOthers() { assumeTrue("no ffmpeg", FilmLab.here); ShadowChoreographer.setPaused(true)
        shadowOf(ctx).grantPermissions(android.Manifest.permission.RECORD_AUDIO); val act = Shot.app()
        shadowOf(act.getSystemService(AudioManager::class.java)).setOutputDevices(listOf(AudioDeviceInfoBuilder.newBuilder().setType(AudioDeviceInfo.TYPE_WIRED_HEADPHONES).build()))
        val s = FakeSession(act, true, ""); s.addPlayer("Mira"); Game(act, s, true).open(); val clip = SceneBook.scene("rent").clip; s.play(clip); s.startRecording(); until { act.top is RecordScreen }; val r = act.top as RecordScreen; val own = r.part!!.role
        fun guide() = r.hidden("guide")?.let { (it.hidden("key") as Pair<*, *>).second to it.hidden("pcm") as ShortArray }
        /** How loud it is in a role's lines, where nobody else talks, less the film's own noises. */
        fun talk(x: ShortArray, role: Int): Double { val bed = Bed.of(act, clip); val others = clip.roles.filterIndexed { i, _ -> i != role }.flatMap { it.cues }; var e = 0.0; var n = 0
            for (q in clip.roles[role].cues) for (t in q.startMs until q.endMs) if (others.none { t in it.startMs - 200 until it.endMs + 200 }) { val i = t * 48; e += (x[i] - bed[i] / 2.0).let { it * it }; n++ }; assertTrue(n > 500); return sqrt(e / n) }
        until { guide()?.first == -1 }; val all = guide()!!.second
        // Straight to the microphone, without watching
        r.javaClass.getDeclaredMethod("to", RecordScreen.Step::class.java).apply { isAccessible = true }.invoke(r, RecordScreen.Step.COUNT)
        until { guide()?.first == own }; val rest = guide()!!.second
        for (i in clip.roles.indices) { val a = talk(all, i); val b = talk(rest, i); println("role $i: $a, while recording $b"); if (i == own) assertTrue("$a $b", b < a / 3) else assertTrue("$a $b", b > a * 0.7) }
        r.took(ShortArray(msToSamples(clip.lengthMs))); r.javaClass.getDeclaredMethod("hand").apply { isAccessible = true }.invoke(r); until { act.top is PremiereScreen }
        until { act.top!!.hidden("loaded") != null }; val (_, film, mouths) = act.top!!.hidden("loaded") as Triple<Int, ShortArray, List<FloatArray>>
        for (i in clip.roles.indices) { val v = talk(film, i); println("role $i in the film: $v"); if (i == own) assertTrue("$v", v < talk(all, i) / 3 && mouths[i].none { it > 0f }) else { assertTrue("$v", v > talk(all, i) * 0.7); assertArrayEquals("mouth and voice", Waves.of(act, clip)[i], mouths[i], 0f) } }
        act.home()
    }
}
