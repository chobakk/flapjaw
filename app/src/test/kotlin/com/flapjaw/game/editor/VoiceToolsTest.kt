package com.flapjaw.game.editor

import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import com.flapjaw.game.*
import com.flapjaw.game.audio.RATE
import com.flapjaw.game.model.*
import com.flapjaw.game.ui.C
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import org.robolectric.shadows.ShadowToast
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xhdpi")
class VoiceToolsTest {
    private lateinit var act: MainActivity
    private lateinit var dir: File
    private val says = listOf(Triple(0, 1000, 4000), Triple(1, 5000, 8000), Triple(0, 9000, 12_000), Triple(1, 13_000, 17_500), Triple(2, 18_500, 23_000), Triple(0, 24_000, 28_000), Triple(2, 29_000, 32_000))
    private val old = Draft("Soup", "", listOf(Role("Martin", "", C.PLAYERS[0], listOf(Cue(900, 32_100)))), 36_000)

    @Before fun up() { ClipStore.canShow = { true }; act = Shot.app() }
    private fun open(d: Draft = old, heard: Heard? = heardOf(36_000, says) { listOf(110f, 210f, 165f)[it] }) {
        dir = File(ClipStore.root(act), "abc").apply { deleteRecursively(); mkdirs(); File(this, "video.mp4").writeText("video") }
        for (n in listOf("mix.pcm", "voice.pcm")) Pcm.write(File(dir, n), ShortArray(RATE * 36) { ((it % 200) * 30).toShort() })
        heard?.write(File(dir, "voices.bin")); ClipStore.keepDraft(act, "abc", d); act.go(EditorScreen(act, "abc")); tap(T("editor.voices"))
    }
    private fun views(v: View = act.root): List<View> = listOf(v) + if (v is ViewGroup) (0 until v.childCount).flatMap { views(v.getChildAt(it)) } else emptyList()
    private fun all(s: String) = views().filter { it.contentDescription == s || (it as? TextView)?.text?.toString() == s }
    private fun tap(s: String, i: Int = -1) { val a = all(s); assertTrue("no '$s'", a.isNotEmpty()); (if (i < 0) a.last() else a[i]).performClick(); settle() }
    private fun settle() = repeat(8) { Thread.sleep(40); ShadowLooper.idleMainLooper() }
    private fun shot(name: String) { settle(); Shot.save(act.root, "voices_$name") }
    private fun now(): Draft { act.top!!.paused(); return ClipStore.draft(act, "abc")!! }
    private fun names() = now().roles.map { it.name }
    private fun check(where: String) = views().filter { it.isShown && it.width > 0 }.forEach { v ->
        if (v is TextView && v.layout != null && v !is android.widget.EditText) { val need = v.layout.height + v.compoundPaddingTop + v.compoundPaddingBottom; assertTrue("$where: '${v.text}' $need > ${v.height}", need <= v.height + 2) }
        if (v is android.widget.Button && v.layout != null) assertTrue("$where: '${v.text}' breaks inside a word", (1 until v.layout.lineCount).all { v.text[v.layout.getLineStart(it) - 1] == ' ' })
        if (v.isClickable && v.hasOnClickListeners()) assertTrue("$where: '${v.contentDescription ?: (v as? TextView)?.text}' ${v.width}x${v.height}", v.height >= 96 && v.width >= 96)
    }

    @Test fun findsPeopleAndUndoes() {
        open(); shot("before"); check("before")
        tap("Find the voices again"); assertEquals("Voices found: 3. Undo brings the old lines back.", ShadowToast.getTextOfLatestToast())
        val d = now(); assertEquals(listOf("Low voice", "High voice", "Voice 1"), d.roles.map { it.name }); assertEquals(listOf(3, 2, 2), d.roles.map { it.cues.size }); assertEquals(3, d.roles.map { it.color }.toSet().size); assertEquals("Soup", d.title); shot("found"); check("found")
        tap("Lines"); shot("lines"); tap("Voices")
        tap("Undo"); assertEquals(old.roles, now().roles)
        assertEquals(1, all("Guess").size); tap("More people"); assertEquals(1, all("1").size); tap("More people"); tap("Find the voices again"); assertEquals(2, now().roles.size)
        tap("Fewer people"); tap("Fewer people"); tap("Fewer people"); assertEquals(1, all("Guess").size)
    }

    @Test fun mergesSplitsListens() {
        open(); tap("Split"); assertEquals("Some lines moved to Voice 1. Listen to both.", ShadowToast.getTextOfLatestToast()); val d = now(); assertEquals(listOf("Martin", "Voice 1"), d.roles.map { it.name }); assertTrue(d.roles.all { r -> r.cues.isNotEmpty() })
        tap("Merge", 0); shot("merge"); check("merge"); tap("Cancel"); assertEquals(d, now())
        tap("Merge", 0); all("Voice 1").last { it is android.widget.Button }.performClick(); settle(); assertEquals(listOf("Voice 1"), names()); assertEquals(d.roles.sumOf { r -> r.cues.sumOf { it.endMs - it.startMs } }, now().roles[0].cues.sumOf { it.endMs - it.startMs })
        tap("Undo"); assertEquals(d, now()); tap("Undo"); assertEquals(old.roles, now().roles)
        assertFalse("nothing to merge with", all("Merge").single().isEnabled)
        // The pretend loudspeaker is done in no time, so look at once
        fun listen() { all("Listen").single().performClick(); for (i in 0 until 1000) { ShadowLooper.idleMainLooper(); if (all("Stop").isNotEmpty()) return; Thread.sleep(2) }; fail("nothing plays") }
        listen(); all("Stop").single().performClick(); assertEquals(1, all("Listen").size); listen(); tap("Lines"); tap("Voices"); assertEquals(1, all("Listen").size)
        // One line to a voice that isn't there yet
        tap("Lines"); val t = views().filterIsInstance<Tracks>().single(); t.pick = Pick(0, 0); t.onEdit(); tap("Edit line"); shot("line_sheet"); check("line sheet"); tap("New voice"); tap("Done"); assertEquals(listOf(0, 1), now().roles.map { it.cues.size })
    }

    @Test fun oldClipsAreListenedToAndFailuresChangeNothing() {
        open(heard = null); File(dir, "mix.pcm").let { f -> Pcm.write(f, ShortArray(RATE * 5)) }; tap("Find the voices again")
        repeat(200) { if (!File(dir, "voices.bin").exists()) Thread.sleep(50) }; settle(); assertEquals(0, Heard.read(File(dir, "voices.bin")).size); assertEquals(old.roles, now().roles); assertEquals("The game heard nobody talking. You can add lines yourself.", ShadowToast.getTextOfLatestToast())
        // A damaged file is made again; without the sound there is nothing to make it from
        File(dir, "voices.bin").writeText("junk"); File(dir, "mix.pcm").delete(); tap("Find the voices again"); assertEquals("That didn't work on this phone. Your lines are unchanged.", ShadowToast.getTextOfLatestToast()); assertEquals(old.roles, now().roles)
        // The import goes on without, unless the player stopped it
        assertEquals(emptyList<Role>(), Importer.people(act, dir, 36_000) {}); heardOf(36_000, says).write(File(dir, "voices.bin")); assertEquals(3, Importer.people(act, dir, 36_000) {}.size)
        File(dir, "voices.bin").delete(); Pcm.write(File(dir, "mix.pcm"), ShortArray(RATE * 5)); assertThrows(Cancelled::class.java) { Importer.people(act, dir, 5000) { throw Cancelled() } }
    }

    private fun small(lang: String) {
        val many = old.copy(roles = (0..5).map { Role("Character name $it", "", C.PLAYERS[it], listOf(Cue(1000 + it * 1500, 2400 + it * 1500))) })
        open(many); shot("small_$lang"); check("small $lang"); val s = views().filterIsInstance<android.widget.ScrollView>().first(); s.scrollTo(0, 700); shot("small_${lang}_roles"); check("small $lang roles")
        tap(T("editor.merge"), 0); shot("small_${lang}_merge"); check("small $lang merge")
    }
    @Config(qualifiers = "w360dp-h640dp-xhdpi") @Test fun smallScreen() { small("en"); act.go(com.flapjaw.game.update.AboutScreen(act)); shot("about"); check("about"); act.go(com.flapjaw.game.ui.LicenceScreen(act)); assertTrue(views().any { (it as? TextView)?.text?.contains("CNRS") == true }) }
    @Config(qualifiers = "w360dp-h640dp-xhdpi") @Test fun smallScreenRightToLeft() {
        T.userFile(act, "fa").writeText(org.json.JSONObject(T.english().mapValues { (_, v) -> v + " " + "سلام".repeat(1 + v.length / 10) }).toString()); act.prefs.language = "fa"; T.load(act, "fa")
        try { small("rtl") } finally { act.prefs.language = "en"; T.load(act, "en") }
    }
}
