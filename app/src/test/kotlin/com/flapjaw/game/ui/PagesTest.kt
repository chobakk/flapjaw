package com.flapjaw.game.ui

import android.Manifest
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import com.flapjaw.game.MainActivity
import com.flapjaw.game.Shot
import com.flapjaw.game.T
import com.flapjaw.game.audio.*
import com.flapjaw.game.editor.ClipsScreen
import com.flapjaw.game.mini.MiniScreen
import com.flapjaw.game.model.*
import com.flapjaw.game.stage.*
import com.flapjaw.game.stage.Recorder
import com.flapjaw.game.update.AboutScreen
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import java.io.File
import java.util.concurrent.TimeUnit

/** Not a check but a camera: tools/glview/pages.sh has it write each page, see-through, and the drawing calls for the theatre behind it. */
@RunWith(RobolectricTestRunner::class)
class PagesTest {
    private val want = System.getenv("PAGES"); private lateinit var act: MainActivity; private lateinit var rec: Recorder; private lateinit var e: Engine; private lateinit var set: String

    @Test @Config(qualifiers = "w411dp-h891dp-xhdpi") fun faTall() = walk("fa-tall", listOf("سارا", "بهرام", "نیلوفر"))
    @Test @Config(qualifiers = "w360dp-h640dp-xhdpi") fun faSmall() = walk("fa-small", listOf("سارا", "بهرام", "نیلوفر", "کیان", "مهرناز", "علی"))
    @Test @Config(qualifiers = "w411dp-h891dp-xhdpi") fun enTall() = walk("en-tall", listOf("Mira", "Jonas", "Bartholomew Long", "Ed", "Noor", "Sam", "Pia", "Max"))
    @Test @Config(qualifiers = "w360dp-h640dp-xhdpi") fun enSmall() = walk("en-small", listOf("Mira", "Jonas"))

    private fun settle(ms: Int = 700) = repeat(ms / 45) { ShadowLooper.idleMainLooper(45, TimeUnit.MILLISECONDS) }
    private fun all(v: View = act.root): List<View> = listOf(v) + if (v is ViewGroup) (0 until v.childCount).flatMap { all(v.getChildAt(it)) } else emptyList()
    private fun mark(s: Screen, name: String) = Screen::class.java.getDeclaredField(name).apply { isAccessible = true }.get(s) as View?

    /** The page as it is now, and the theatre two and a half seconds after it was told to show it. */
    private fun snap(page: String, shut: Boolean = false, burst: Burst? = null, wait: Int = 900) {
        val name = "$set-$page"; settle(wait); if (!Regex(want!!).containsMatchIn(name)) return
        Shot.save(act.root, "../pages/flat/$name", 0); val s = act.top!!; val v = act.root; val show = s.show
        rec.canvas(v.width, v.height); e.resize(v.width, v.height); e.live(all().any { (it as? TextView)?.text?.toString() == T("tape.on") && it.isShown }); val at = mark(s, "spot"); val film = mark(s, "filmView"); e.mirror = T.rtl; e.show(show, true, at == null && film == null); e.curtain(shut, false)
        (boxOf(at, v, IntArray(4)) ?: floatArrayOf(0f, -.2f, .9f, .5f)).let { e.aim(it[0], it[1], it[2], it[3]) }
        (boxOf(film, v, IntArray(4)) ?: FloatArray(4)).let { e.film(it[0], it[1], it[2], it[3]) }
        val jaws = FloatArray(8) { i -> if (show.cast.getOrNull(i)?.jaw == null) -1f else if (i % 2 == 0) .75f else .05f }
        for (i in 0 until 150) { if (i == 60 && burst != null) e.burst(burst); e.step(1 / 60f, jaws) }
        e.draw(); rec.snap(name); println("$name ${e.count}")
    }

    private fun walk(set: String, names: List<String>) {
        assumeTrue(want != null); this.set = set
        RuntimeEnvironment.getApplication().getSharedPreferences("flapjaw", 0).edit().putString("language", set.take(2)).putBoolean("sound", false).commit()
        shadowOf(RuntimeEnvironment.getApplication()).grantPermissions(Manifest.permission.RECORD_AUDIO)
        org.robolectric.shadows.ShadowChoreographer.setPaused(true); org.robolectric.shadows.ShadowChoreographer.setFrameDelay(java.time.Duration.ofMillis(40))
        File("build/pages/flat").mkdirs(); rec = Recorder(File("build/pages/flat/$set.txt")); e = Takes.engine(rec)
        act = Shot.fresh(); stock(); val v = View(act)
        act.world.javaClass.getDeclaredField("view").apply { isAccessible = true }.set(act.world, v); (act.root.parent as ViewGroup).addView(v, 0); act.home()
        snap("01-home"); act.go(HowToScreen(act)); snap("02-how"); act.back(); act.go(OpenRoomScreen(act)); snap("03-open"); act.back(); act.go(JoinRoomScreen(act)); snap("04-join"); act.back()
        act.go(SettingsScreen(act)); snap("05-settings"); act.back(); act.go(MicScreen(act)); snap("06-mic"); act.back(); act.go(LanguageScreen(act)); snap("07-language"); act.back(); act.go(AboutScreen(act)); snap("08-about"); act.back(); act.go(ClipsScreen(act)); snap("09-clips"); act.back()

        val room = FakeSession(act, true, "KWMP", names.drop(1)); room.addPlayer(names[0]); var g = Game(act, room, false); g.open(); snap("10-room"); act.go(MiniScreen(act, room)); snap("11-tables"); act.back(); act.go(ChatScreen(g)); room.chat(1, names[1]); snap("12-chat"); act.back()
        // Everybody has their own phone, and this one is done first
        room.cast(); room.startRecording(); if (names.size > 2) snap("23-wait"); room.skipWaiting(); room.openVoting(); room.vote(room.state.players.last().id, room.state.films[0].parts[0].id); if (names.size > 2) snap("30-counting"); act.home()
        val s = FakeSession(act, true, ""); g = Game(act, s, true); g.open(); names.forEach { s.addPlayer(it) }; snap("13-names"); act.go(RulesScreen(g)); snap("14-rules"); act.back()
        s.cast(); snap("15-cast"); s.startRecording(); val r = act.also { settle() }.top as RecordScreen; snap("16-gate")
        fun step(x: RecordScreen.Step) = RecordScreen::class.java.getDeclaredMethod("to", RecordScreen.Step::class.java).apply { isAccessible = true }.invoke(r, x)
        val hush = Shot.hush(); step(RecordScreen.Step.CARD); snap("17-card", wait = 2500); step(RecordScreen.Step.WATCH)
        val clip = s.clip(s.state.films[0].clipId)!!; val mine = r.part!!.role; val cue = clip.roles[mine].cues[0]; val at = cue.startMs + 900
        fun film(v: View = act.root) = all(v).filterIsInstance<StageView>().forEach { it.still(at, mine) }
        settle(300); r.follow(at); film(); snap("18-watch", wait = 90); step(RecordScreen.Step.COUNT); settle(300); film(); snap("19-count", wait = 45)
        var n = 0; while (r.step == RecordScreen.Step.COUNT && n++ < 200) settle(45)
        if (r.step == RecordScreen.Step.TAPE) { r.follow(at); act.root.run { measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY)); layout(0, 0, width, height) }; film(); all().filterIsInstance<Meter>().forEach { it.level = .7f }; snap("20-tape", wait = 0) }
        r.took(ShortArray(msToSamples(recordMs(clip, clip.roles[mine]))) { i -> if (i / 4000 % 3 == 0) 0 else (9000 * Math.sin(i / 20.0)).toInt().toShort() }); snap("21-review"); act.root.post { film() }; step(RecordScreen.Step.BOOTH); g.takes[r.part!!.id]!!.fx = FxRack.all.take(2).map { FxSlot(it) }; step(RecordScreen.Step.BOOTH); snap("22-booth"); hush.countDown()
        // Everybody but the first
        for (p in s.state.films[0].parts.filter { it.playerId >= 0 && it.playerId != s.state.players[0].id }.drop(1)) s.done(p.id)
        s.skipWaiting(); snap("24-premiere"); s.showFilm(0); snap("25-title", shut = true)
        val f = s.state.films[0]; val cast = s.state.players.associateBy { it.id }; var c: Cinema? = null
        act.go(object : Screen(act) { override val color = C.INK; override fun content() = Cinema(this, clip, f, cast) {}.also { c = it }.view; override val show get() = Show(Place.CINEMA, color, c?.dolls.orEmpty()) }); film(); snap("26-film"); act.back()
        // The film is only kept, and can only be saved, once its voices are mixed
        var w = 0; while (g.reels.isEmpty() && w++ < 240) { Thread.sleep(250); settle(50) }; assertTrue(g.reels.isNotEmpty())
        (act.top as PremiereScreen).finished(); snap("27-credits"); s.openVoting(); snap("28-hand"); act.top!!.also { x -> all().last { (it as? TextView)?.text?.toString() == T("gate.go", names[0]) }.performClick() }; snap("29-vote")
        s.state.players.dropLast(1).forEach { s.votes[it.id] = f.parts[0].id }; s.poke { it.copy(voted = it.players.drop(1).map { p -> p.id }) }
        s.poke { it.copy(phase = Phase.RESULTS, tally = mapOf(f.parts[0].id to 2, (f.parts.getOrNull(1) ?: f.parts[0]).id to 1), players = it.players.mapIndexed { i, p -> p.copy(score = if (i == 0) 2 else if (i == 1) 1 else 0) }) }; snap("31-results", burst = Burst.CONFETTI, wait = 6500)
        s.poke { it.copy(phase = Phase.FINAL, players = it.players.mapIndexed { i, p -> p.copy(score = maxOf(0, 7 - 2 * i)) }) }; snap("32-final", burst = Burst.FIREWORKS, wait = 5000)
        rec.close(); act.home()
    }
}
