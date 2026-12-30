package com.flapjaw.game.audio

import com.flapjaw.game.Prefs
import com.flapjaw.game.editor.Pcm
import com.flapjaw.game.model.*
import com.flapjaw.game.scenes.SceneBook
import com.flapjaw.game.ui.mixFilm
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.io.File

@RunWith(RobolectricTestRunner::class)
class TalkTest {
    private val ctx = RuntimeEnvironment.getApplication(); private val dir = File(ctx.filesDir, "film").apply { mkdirs() }
    private val roles = listOf(Role("A", "", 0, listOf(Cue(1000, 2000), Cue(6000, 7000))), Role("B", "", 0, listOf(Cue(2050, 3000))), Role("C", "", 0, listOf(Cue(4000, 5000))))
    private fun flat(v: (Int) -> Int) = ShortArray(msToSamples(8000)) { v(it / 48).toShort() }
    /** The original is 3000 everywhere, the bed can't be read and is silent; C has a line where nobody talks in the video. */
    private fun film(): Clip { Pcm.write(File(dir, "mix.pcm"), flat { 3000 }); Pcm.write(File(dir, "voice.pcm"), flat { t -> if (roles.take(2).any { r -> r.cues.any { t in it.startMs until it.endMs } }) 9000 else 0 }); return Clip("film", "", "", 8000, roles, ClipKind.VIDEO, dir) }
    private fun ShortArray.at(ms: Int) = this[ms * 48].toInt()

    @Test fun theOriginalTakesThePlaceOfTheBed() {
        val c = film(); val kept = Talk.kept(ctx, c); assertEquals(setOf(0, 1), kept.keys)
        assertTrue("watching first: all of it", Talk.bed(ctx, c, kept.keys, emptySet()).all { it.toInt() == 3000 })
        val b = Talk.bed(ctx, c, kept.keys, setOf(1)); assertEquals(8000 * 48, b.size)
        for (t in listOf(1000, 1500, 2000, 6000, 6990)) assertEquals("$t", 3000, b.at(t)); for (t in listOf(0, 500, 2050, 2500, 3000, 3500, 4500, 7900)) assertEquals("$t", 0, b.at(t))
        for (i in 1 until b.size) assertTrue("no click at ${i / 48}", kotlin.math.abs(b[i] - b[i - 1]) < 10)
        Pcm.write(File(dir, "mix.pcm"), flat { 15_000 }); assertEquals(3600, Talk.bed(ctx, c, kept.keys, setOf(1)).at(1500), 100) // as loud as a player
        assertTrue("everybody dubbed", Talk.bed(ctx, c, kept.keys, setOf(0, 1)).all { it.toInt() == 0 })
    }
    @Test fun whoeverNobodyRecordsTalksOrMumbles() {
        val c = film(); val kept = Talk.kept(ctx, c); val asked = ArrayList<Int>()
        val f = Film(0, "film", roles.indices.map { Part(10 + it, 0, it, it) }); val (pcm, mouths) = mixFilm(c, f, mapOf(11 to Performance(ShortArray(msToSamples(8000)), emptyList())), kept, { asked += it; Talk.orMumble(ctx, c, it) }) { Talk.bed(ctx, c, kept.keys, setOf(1)) }
        assertEquals("only C has no voice in the video", listOf(2), asked); assertEquals(3000, pcm.at(1500), 60); assertEquals(0, pcm.at(2500), 1)
        assertTrue(mouths[0].let { it[75] > .5f && it[125] == 0f } && mouths[1].none { it > 0f } && mouths[2].let { m -> (200 until 250).any { m[it] > .3f } })
    }
    @Test fun switchedOffOrWithoutAnOriginalItIsAsBefore() {
        val c = film(); Prefs(ctx).talk = false; assertTrue(Talk.kept(ctx, c).isEmpty()); Prefs(ctx).talk = true
        File(dir, "mix.pcm").delete(); assertTrue(Talk.kept(ctx, c).isEmpty()); File(dir, "talk.m4a").writeText("broken"); assertTrue(Talk.kept(ctx, c).isEmpty())
        val s = SceneBook.scenes[0].clip; assertTrue(Talk.kept(ctx, s).isEmpty()); Prefs(ctx).talk = false; assertNull(Talk.voice(ctx, s, 0)); assertArrayEquals(Mumble.voice(s.roles[0], s.lengthMs, 1), Talk.orMumble(ctx, s, 0))
    }
    private fun assertEquals(want: Int, got: Int, off: Int) = assertTrue("$want, not $got", kotlin.math.abs(want - got) <= off)
}
