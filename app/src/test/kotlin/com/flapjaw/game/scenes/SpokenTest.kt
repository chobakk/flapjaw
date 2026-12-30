package com.flapjaw.game.scenes

import com.flapjaw.game.audio.RATE
import com.flapjaw.game.editor.FilmLab
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.sqrt

/** The voices of the built-in films, made by tools/talk/make.py. */
@RunWith(RobolectricTestRunner::class)
class SpokenTest {
    private val home = File("app/src/main/assets/talk")
    private val wanted = listOf("fa", "en").flatMap { l -> SceneBook.scenes.flatMap { s -> s.clip.roles.indices.map { Triple(l, s.clip, it) } } }
    private fun file(v: Triple<String, com.flapjaw.game.model.Clip, Int>) = File(home, "${v.first}/${v.second.id}/${v.third}.m4a")

    @Test fun everyRoleHasAVoiceInBothLanguages() =
        assertEquals(wanted.map { file(it).path }.toSet(), home.walk().filter { it.isFile && it.name != "Kokoro-Apache.txt" }.map { it.path }.toSet())

    @Test fun theyTalkInTheirLinesAndNowhereElse() { assumeTrue("no ffmpeg", FilmLab.here); val bad = ArrayList<String>(); val raw = File.createTempFile("talk", ".pcm")
        for (v in wanted) { val (lang, clip, role) = v; val who = "$lang ${clip.id} $role"
            FilmLab.run("ffmpeg", "-y", "-v", "error", "-i", file(v).path, "-f", "s16le", "-ar", "$RATE", "-ac", "1", raw.path)
            val x = ShortArray((raw.length() / 2).toInt()); ByteBuffer.wrap(raw.readBytes()).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(x)
            val ms = x.size / (RATE / 1000); if (ms !in clip.lengthMs..clip.lengthMs + 50) bad += "$who: $ms ms instead of ${clip.lengthMs}"
            fun loud(from: Int, to: Int): Double { var e = 0.0; for (i in from * (RATE / 1000) until to * (RATE / 1000)) e += x[i].toDouble() * x[i]; return sqrt(e / ((to - from) * (RATE / 1000))) }
            val cues = clip.roles[role].cues; for (q in cues) loud(q.startMs, q.endMs).let { if (it < 1500) bad += "$who at ${q.startMs}: only $it" }
            var loudest = 0; for (t in 0 until minOf(ms, clip.lengthMs)) if (cues.none { t in it.startMs until it.endMs }) for (i in t * (RATE / 1000) until (t + 1) * (RATE / 1000)) loudest = maxOf(loudest, abs(x[i].toInt()))
            if (loudest > 60) bad += "$who: $loudest outside its lines" }
        raw.delete(); assertTrue(bad.joinToString("\n"), bad.isEmpty())
    }
}
