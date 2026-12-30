package com.flapjaw.game.ui

import android.Manifest
import android.net.Uri
import android.view.View
import android.view.ViewGroup
import android.widget.ScrollView
import android.widget.TextView
import com.flapjaw.game.MainActivity
import com.flapjaw.game.Shot
import com.flapjaw.game.T
import com.flapjaw.game.audio.FxRack
import com.flapjaw.game.audio.FxSlot
import com.flapjaw.game.audio.Mumble
import com.flapjaw.game.audio.msToSamples
import com.flapjaw.game.editor.*
import com.flapjaw.game.model.*
import com.flapjaw.game.update.AboutScreen
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import java.io.File
import java.util.concurrent.TimeUnit

/** Every page on a 360x640 phone (568 without the system bars) with the text size turned up: all buttons in reach, nothing cut off. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w360dp-h568dp-xhdpi")
class BigTextTest {
    private lateinit var act: MainActivity
    private var scale = 1f
    private val bad = ArrayList<String>()
    private fun settle() = repeat(4) { Thread.sleep(15); ShadowLooper.idleMainLooper(45, TimeUnit.MILLISECONDS) }
    private fun all(v: View = act.root): List<View> = listOf(v) + if (v is ViewGroup) (0 until v.childCount).flatMap { all(v.getChildAt(it)) } else emptyList()
    private fun scroller(v: View): ScrollView? { var p = v.parent; while (p is View) { if (p is ScrollView) return p; p = p.parent }; return null }

    private fun press(s: String) = (all().lastOrNull { (it as? TextView)?.text?.toString() == s } ?: throw AssertionError("$scale: no '$s' on ${act.top} among ${all().mapNotNull { (it as? TextView)?.text }}")).performClick()

    private fun look(name: String) {
        settle(); Shot.save(act.root, "big-$scale-$name")
        for (v in all().filter { it.isShown }) {
            val what = "$scale $name: ${(v as? TextView)?.text ?: v.contentDescription ?: v.javaClass.simpleName}"
            if (v is TextView && v.text.isNotEmpty() && v.layout != null && v.ellipsize == null && v !is android.widget.EditText) (v.layout.height + v.compoundPaddingTop + v.compoundPaddingBottom).let { if (it > v.height + 2) bad += "$what needs $it, has ${v.height}" }
            if (v is ScrollView && v.height < 180) bad += "$what: only ${v.height / 2}dp to scroll in"
            if (v.hasOnClickListeners() && v.isClickable) { val s = scroller(v)
                val at = IntArray(2); v.getLocationInWindow(at); val top = IntArray(2); act.root.getLocationInWindow(top)
                if (s == null && (at[1] - top[1] + v.height > act.root.height + 2 || at[1] < top[1] - 2)) bad += "$what is off the screen (${at[1]}+${v.height} of ${act.root.height})"
                if (v.height < 88 || v.width < 88) bad += "$what is ${v.width}x${v.height}" }
        }
    }

    private fun walk(f: Float) {
        scale = f; RuntimeEnvironment.setFontScale(f); org.robolectric.shadows.ShadowChoreographer.setPaused(true)
        shadowOf(RuntimeEnvironment.getApplication()).grantPermissions(Manifest.permission.RECORD_AUDIO); ClipStore.canShow = { true }
        act = Shot.app(); stock(); look("home")
        for ((n, s) in listOf("how" to HowToScreen(act), "open" to OpenRoomScreen(act), "join" to JoinRoomScreen(act), "settings" to SettingsScreen(act), "mic" to MicScreen(act), "language" to LanguageScreen(act), "about" to AboutScreen(act), "films" to ClipsScreen(act))) { act.go(s); look(n); act.back() }
        for (n in 1..2) {
            val s = FakeSession(act, true, ""); listOf("Bartholomew Long", "Wolfeschlegelste", "Tilly", "Ed").forEach { s.addPlayer(it) }
            s.setRules(Rules(casting = Casting.HOST)); Game(act, s, true).open(); look("$n-lobby")
            act.go(RulesScreen((act.top as GameScreen).g)); look("rules"); act.back()
            s.cast(films = n); look("$n-cast"); s.startRecording(); settle()
            while (s.state.phase == Phase.RECORDING) {
                val r = act.top as RecordScreen; val p = r.part!!; val role = s.clip(s.state.films[p.film].clipId)!!.roles[p.role]
                val hush = Shot.hush()
                if (r.step == RecordScreen.Step.GATE) { look("$n-gate"); press(T("gate.go", s.state.player(p.playerId)!!.name)); settle() }
                look("$n-card"); press(T("card.watch")); look("$n-watch"); hush.countDown()
                r.took(Mumble.voice(role, s.clip(s.state.films[p.film].clipId)!!.lengthMs, 5)); assertNotNull(r.g.takes[p.id]!!.timing); r.g.takes[p.id]!!.fx = FxRack.all.take(3).map { FxSlot(it) }; r.refresh(); look("$n-review")
                press(T("review.fx.n", 3)); look("$n-booth-mix"); r.g.takes[p.id]!!.fx = listOf(FxSlot(FxRack.all[2])); r.paused(); act.top!!.backPressed(); settle(); press(T("review.fx.n", 1)); look("$n-booth"); r.g.takes[p.id]!!.fx = FxRack.all.take(3).map { FxSlot(it) }; act.top!!.backPressed(); settle()
                press(T("review.send")); settle()
            }
            look("$n-premiere"); (act.top as PremiereScreen).finished(); look("$n-credits")
            s.state.films[0].let { f -> act.go(object : Screen(act) { override val color = C.INK; override fun content() = Cinema(this, s.clip(f.clipId)!!, f, s.state.players.associateBy { it.id }) {}.view }) }; look("$n-cinema"); act.back(); s.openVoting()
            look("$n-vote")
            s.poke { it.copy(voted = listOf(1, 2, 3, 4)) }; look("$n-votes-in"); s.poke { it.copy(phase = Phase.RESULTS, tally = mapOf(it.films[0].parts[0].id to 3)) }; repeat(80) { ShadowLooper.idleMainLooper(60, TimeUnit.MILLISECONDS) }; look("$n-results")
            s.poke { it.copy(phase = Phase.FINAL, players = it.players.map { p -> p.copy(score = 3) }) }; look("$n-final"); repeat(110) { ShadowLooper.idleMainLooper(60, TimeUnit.MILLISECONDS) }; look("$n-winners"); act.top!!.backPressed(); look("$n-leave"); act.home()
        }
        val d = Draft("A title that takes all forty letters ok", "Two neighbours argue about a ladder.", (0..2).map { Role("Character name $it", "Somebody", C.PLAYERS[it], listOf(Cue(1000 + it * 3000, 3000 + it * 3000, "hint"))) }, 20_000)
        File(ClipStore.root(act), "abc").mkdirs(); ClipStore.keepDraft(act, "abc", d); File(ClipStore.root(act), "abc/mix.pcm").writeBytes(ByteArray(960)); File(ClipStore.root(act), "abc/voice.pcm").writeBytes(ByteArray(960))
        act.go(PartScreen(act, Uri.parse("content://x/y"), VideoInfo(900_000, 1920, 1080, 0, "video/avc", true)) { _, _ -> }); look("part"); act.back()
        act.go(EditorScreen(act, "abc")); for (t in listOf("lines", "voices", "story", "sound")) { press(T("editor.$t")); look("edit-$t") }
        act.home()
        assertEquals(bad.joinToString("\n"), 0, bad.size)
    }
    @Test fun bigger() = walk(1.3f)
    @Test fun biggest() = walk(2f)
}
