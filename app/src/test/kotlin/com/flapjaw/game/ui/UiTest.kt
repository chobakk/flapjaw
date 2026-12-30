package com.flapjaw.game.ui

import android.Manifest
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.TextView
import com.flapjaw.game.MainActivity
import com.flapjaw.game.Shot
import com.flapjaw.game.T
import com.flapjaw.game.audio.*
import com.flapjaw.game.editor.ClipStore
import com.flapjaw.game.model.*
import com.flapjaw.game.play.RoomAd
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.abs
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import java.io.File
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xhdpi")
class UiTest {
    private lateinit var act: MainActivity
    private var prefix = ""

    private fun start(name: String): MainActivity {
        prefix = name; shadowOf(RuntimeEnvironment.getApplication()).grantPermissions(Manifest.permission.RECORD_AUDIO)
        calm(); act = Shot.app(); stock(); return act
    }
    /** Frames come only as test time passes; otherwise a running film would keep the looper busy for ever. */
    private fun calm() { org.robolectric.shadows.ShadowChoreographer.setPaused(true); org.robolectric.shadows.ShadowChoreographer.setFrameDelay(java.time.Duration.ofMillis(40)) }
    private fun settle(ms: Long = 0) { repeat(4) { Thread.sleep(20); ShadowLooper.idleMainLooper(45, TimeUnit.MILLISECONDS) }; if (ms > 0) ShadowLooper.idleMainLooper(ms, TimeUnit.MILLISECONDS) }
    private fun shot(name: String, still: Boolean = false) { if (!still) settle(); Shot.save(act.root, prefix + name, if (still) 0 else 600) }
    private fun all(v: View = act.root): List<View> = listOf(v) + if (v is ViewGroup) (0 until v.childCount).flatMap { all(v.getChildAt(it)) } else emptyList()
    private fun find(s: String) = all().lastOrNull { it.isShown && ((it as? TextView)?.text?.toString() == s || it.contentDescription?.toString() == s) }
    private fun tap(key: String, vararg a: Any) {
        var v: View? = find(T(key, *a)) ?: throw AssertionError("no \"${T(key, *a)}\" among " + all().filterIsInstance<TextView>().map { it.text })
        while (v != null && !v.hasOnClickListeners()) v = v.parent as? View
        assertNotNull("${T(key, *a)} cannot be tapped", v); assertTrue(v!!.isEnabled); v.performClick(); settle()
    }
    private fun sees(key: String, vararg a: Any) = assertNotNull("\"${T(key, *a)}\" is not on the page: " + all().filterIsInstance<TextView>().map { it.text }, find(T(key, *a)))
    private inline fun <reified S : Screen> on(): S { settle(); val t = act.top; assertTrue("on $t, not ${S::class.java}", t is S); return t as S }
    private fun voice(ms: Int) = ShortArray(msToSamples(ms)) { ((it % 200 - 100) * 60).toShort() }

    /** Home, the shared-phone game from names to winner, with a picture of each page. */
    private fun sharedWalk(names: List<String>, small: Boolean = false) {
        shot("01-home")
        tap("home.how"); shot("02-how"); act.back()
        val s = FakeSession(act, true, ""); Game(act, s, true).open()
        shot("03-names-empty")
        names.forEach { n -> all().filterIsInstance<EditText>().first().setText(n); tap("lobby.add") }
        assertEquals(names, s.state.players.map { it.name }); shot("04-names")
        tap("rules.change"); on<RulesScreen>(); tap("rules.rounds.n".let { "rules.fewer" }); shot("05-rules")
        assertEquals(1, s.state.rules.rounds); tap("ok")
        tap("lobby.start"); on<CastScreen>(); shot("06-cast")
        tap("cast.go")
        val clip = SceneBookClip(s)
        s.state.films.flatMap { it.parts }.filter { it.playerId >= 0 }.forEachIndexed { i, p ->
            val r = on<RecordScreen>(); val n = s.state.player(p.playerId)!!.name
            assertEquals(p.id, r.part!!.id)
            val hush = Shot.hush(); if (i == 0) shot("07-gate"); tap("gate.go", n)
            if (i == 0) { shot("08-role"); tap("card.watch"); r.follow(clip.roles[p.role].cues[0].startMs + 700); shot("09-watch"); tap("tape.skip"); shot("10-count"); val t0 = android.os.SystemClock.uptimeMillis(); while (r.step == RecordScreen.Step.COUNT) { ShadowLooper.idleMainLooper(50, TimeUnit.MILLISECONDS); if (android.os.SystemClock.uptimeMillis() - t0 > 9000) break }; assertEquals(RecordScreen.Step.TAPE, r.step); settle(); r.follow(clip.roles[p.role].cues[0].startMs + 700); act.root.run { measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY)); layout(0, 0, width, height) }; shot("11-record", still = true) }
            hush.countDown(); r.took(voice(recordMs(clip, clip.roles[p.role]))); settle(); assertEquals(RecordScreen.Step.REVIEW, r.step)
            assertEquals(msToSamples(clip.lengthMs), g(r).takes[p.id]!!.pcm.size)
            if (i == 0) {
                shot("12-review"); tap("review.fx"); shot("13-booth-empty")
                FxRack.all.take(2).forEach { tap("fx.$it") }; assertEquals("a tap goes over to that effect", listOf(FxRack.all[1]), g(r).takes[p.id]!!.fx.map { it.fx }); shot("14-booth")
                assertTrue(find(T("fx." + FxRack.all[1]))!!.isSelected); assertFalse(find(T("booth.own"))!!.isSelected); tap("booth.own"); assertTrue(g(r).takes[p.id]!!.fx.isEmpty())
                tap("booth.mix"); assertTrue(find(T("booth.mix"))!!.isSelected); FxRack.all.take(3).forEach { tap("fx.$it") }; shot("14-booth-mix")
                tap("booth.up", T("fx." + FxRack.all[2])); assertEquals(FxRack.all[2], g(r).takes[p.id]!!.fx[1].fx)
                tap("booth.done"); shot("15-review-fx")
            }
            tap("review.send"); assertTrue("submit ${p.id}" in s.calls)
        }
        val prem = on<PremiereScreen>(); shot("16-premiere"); tap("premiere.go"); assertEquals(PremiereScreen.Step.TITLE, prem.step); shot("17-title")
        settle(3500); film(prem)
        if (prem.step == PremiereScreen.Step.FILM) prem.finished()
        cinema(s); shot("18-film"); act.back(); shot("19-credits")
        tap("premiere.vote"); val v = on<VoteScreen>()
        s.state.players.forEachIndexed { i, p ->
            assertEquals(p.id, v.voter!!.id)
            val pick = s.state.ballot().first { it.playerId != p.id }
            tapPart(s, pick); if (i == 0) shot("21-vote"); tap("vote.go", s.state.player(pick.playerId)!!.name)
        }
        on<ResultsScreen>(); settle(6000); shot("22-results"); tap("results.final")
        on<FinalScreen>(); settle(1500); val won = T("final.one", s.state.players.maxByOrNull { it.score }!!.name)
        assertFalse("the name comes late", all().any { it.isShown && (it as? TextView)?.text?.toString() in listOf(won, T("final.again")) }); tap("final.skip"); settle(1000); sees("final.again"); assertNull(find(T("final.skip"))); shot("23-final"); tap("final.again"); on<LobbyScreen>()
        assertTrue(act.top!!.backPressed()); shot("24-leave"); tap("leave.yes")
        assertTrue(s.left); assertEquals(0, s.listeners); on<HomeScreen>()
    }
    /** The simulated speaker of the test may be done with the film at once. */
    private fun film(p: PremiereScreen) { var n = 0; while (p.step == PremiereScreen.Step.TITLE && n++ < 240) { Thread.sleep(250); settle() };  assertTrue("${p.step}", p.step == PremiereScreen.Step.FILM || p.step == PremiereScreen.Step.CREDITS); assertNull(find(T("busy.fail"))) }
    private fun cinema(s: FakeSession): Cinema { lateinit var c: Cinema; val f = s.state.films[0]
        act.go(object : Screen(act) { override val color = C.INK; override fun content() = Cinema(this, s.clip(f.clipId)!!, f, s.state.players.associateBy { it.id }) {}.also { c = it }.view }); settle(); return c }
    private fun g(s: GameScreen) = s.g
    private fun SceneBookClip(s: FakeSession) = s.clip(s.state.films[0].clipId)!!
    private fun tapPart(s: FakeSession, p: Part) { var v: View? = all().first { it.isShown && it.hasOnClickListeners() && it !is android.widget.Button && all(it).any { t -> (t as? TextView)?.text == s.state.player(p.playerId)!!.name } }; v!!.performClick(); settle() }

    @Test fun aFilmIsHeardBeforeAnybodyRecords() {
        calm(); act = Shot.app(); val s = FakeSession(act, true, ""); Game(act, s, true).open(); listOf("Mira", "Jonas").forEach { s.addPlayer(it) }; s.cast(); s.startRecording()
        val r = on<RecordScreen>(); var loud = 0; org.robolectric.shadows.ShadowAudioTrack.addAudioDataListener { _, b, _ -> for (i in 0 until b.size / 2) loud = maxOf(loud, abs((b[2 * i + 1].toInt() shl 8) or (b[2 * i].toInt() and 255))) }
        tap("gate.go", s.state.player(r.part!!.playerId)!!.name); tap("card.watch")
        val end = System.nanoTime() + 60_000_000_000; while (find(T("card.record")) == null && System.nanoTime() < end) settle()
        assertTrue("the film was silent: $loud", loud > 3000); assertEquals(RecordScreen.Step.CARD, r.step); sees("card.watch.again")
    }

    @Test fun shared() { start("a-"); sharedWalk(listOf("Mira", "Jonas", "Tilly")) }
    @Test @Config(qualifiers = "w360dp-h640dp-xhdpi") fun sharedSmall() { start("s-"); sharedWalk(listOf("Mira", "Bartholomew Long", "Tilly", "Ed", "Noor", "Sam", "Pia", "Max")) }
    @Test fun sharedRtl() {
        start("r-")
        // Any Arabic-script words do: this checks layout, and is 40% longer than English on purpose
        val word = listOf("سلام", "دوستان", "بازی", "صدا", "فیلم", "بگو", "گوشی", "نقش"); var i = 0
        val test = T.english().mapValues { (_, v) -> val slots = Regex("\\{\\d}").findAll(v).joinToString(" ") { it.value }; val b = StringBuilder(slots); while (b.length < v.length * 1.3) b.append(' ').append(word[i++ % 8]); b.toString().trim() + if (v.length < 25) " ${i}" else "" }
        T.userFile(act, "fa").writeText(JSONObject(test).toString()); T.load(act, "fa"); act.home()
        sharedWalk(listOf("مینا", "سارا", "Tilly"))
        T.userFile(act, "fa").delete()
    }

    @Test @Config(qualifiers = "w360dp-h640dp-xhdpi") fun sharedPersian() { start("f-"); T.load(act, "fa"); act.home(); sharedWalk(listOf("مینا", "سارا", "امیرحسین")) }
    @Test fun roomsPersian() {
        start("g-"); T.load(act, "fa"); act.prefs.name = "مینا"; act.home(); tap("home.open"); shot("01-open"); act.back(); tap("home.join"); shot("02-join"); act.back()
        val s = FakeSession(act, true, "KWMP", listOf("سارا", "رضا")); s.addPlayer("مینا"); Game(act, s, false).open(); shot("03-lobby"); tap("rules.change"); shot("04-rules")
        act.go(com.flapjaw.game.mini.MiniScreen(act, s)); shot("05-mini"); act.back()
        act.go(com.flapjaw.game.update.AboutScreen(act)); shot("06-about"); act.back(); act.go(SettingsScreen(act)); shot("07-settings"); act.back()
        act.go(com.flapjaw.game.editor.ClipsScreen(act)); shot("08-films"); act.back(); act.go(LanguageScreen(act)); shot("09-language"); act.back(); act.go(MicScreen(act)); shot("10-mic")
        // The gold of a slider grows from the right, where its knob comes from
        val bar = all().filterIsInstance<android.widget.SeekBar>().first(); bar.progress = bar.max / 2; val b = android.graphics.Bitmap.createBitmap(bar.width, bar.height, android.graphics.Bitmap.Config.ARGB_8888); bar.draw(android.graphics.Canvas(b))
        assertEquals(listOf(C.INK, C.MUSTARD), listOf(bar.width / 4, bar.width * 3 / 4).map { b.getPixel(it, bar.height / 2) })
    }

    /** Pages that only several phones have, as host and as guest. */
    @Test fun rooms() {
        start("b-"); act.prefs.name = "Mira"
        tap("home.open"); shot("01-open"); act.back(); tap("home.join"); shot("02-join"); act.back()
        val s = FakeSession(act, true, "KWMP", listOf("Jonas", "Tilly")); s.addPlayer("Mira"); Game(act, s, false).open()
        shot("03-lobby")
        tap("lobby.chat"); s.poke { it.copy(chat = listOf(ChatLine(1, "Jonas", "Is the soup film in it?"))) }
        all().filterIsInstance<EditText>().first().setText("It is. Bring napkins."); tap("chat.send"); assertEquals(2, s.state.chat.size); shot("04-chat"); act.back()
        s.setRules(s.state.rules.copy(casting = Casting.HOST)); s.cast(films = 2); on<CastScreen>(); shot("05-cast-two")
        tapSwap(s); shot("06-swap"); tap("app.cancel")
        // The recording starts while a sheet is open and this phone's part is third
        s.startRecording(); val r = on<RecordScreen>(); assertEquals(RecordScreen.Step.CARD, r.step); shot("07-role")
        r.took(voice(24000)); settle(); tap("review.send"); assertEquals(RecordScreen.Step.WAIT, r.step); s.done(s.state.films[0].parts[0].id); shot("08-waiting")
        tap("wait.skip"); shot("09-skip"); tap("wait.skip.yes"); assertTrue("skip" in s.calls)
        on<PremiereScreen>(); tap("premiere.go"); settle(3500); film(act.top as PremiereScreen); (act.top as PremiereScreen).finished(); sees("save.do"); shot("10-credits-two"); tap("premiere.next"); settle(3500)
        (act.top as PremiereScreen).finished(); tap("premiere.vote"); on<VoteScreen>(); shot("11-vote-two")
        s.problem = "app.cancel"; s.poke { it.copy(voted = listOf(3)) }; shot("12-vote-wait")
    }
    private fun tapSwap(s: FakeSession) { val p = s.state.films[0].parts[0]; tap("cast.swap.one", s.clip(s.state.films[0].clipId)!!.roles[p.role].name, s.state.player(p.playerId)!!.name) }

    @Test fun guest() {
        start("c-"); val s = FakeSession(act, false, "KWMP", listOf("Jonas", "Tilly")); s.addPlayer("Mira"); Game(act, s, false).open(); shot("01-lobby")
        act.go(ChatScreen(g(act.top as GameScreen)))
        s.cast(); on<CastScreen>(); shot("02-cast"); s.startRecording(); on<RecordScreen>()
        s.skipWaiting(); on<PremiereScreen>(); shot("03-premiere"); s.showFilm(0); settle(14_000); settle(4000)
        film(act.top as PremiereScreen) // even though one voice never arrives
        act.top!!.paused(); assertEquals(PremiereScreen.Step.CREDITS, (act.top as PremiereScreen).step); shot("04-credits")
        s.openVoting(); s.poke { it.copy(phase = Phase.RESULTS, tally = emptyMap()) }; on<ResultsScreen>(); settle(5000); shot("05-results")
        s.poke { it.copy(phase = Phase.FINAL) }; on<FinalScreen>(); settle(7000); shot("06-final")
    }

    /** Somebody calls during the drum roll: afterwards the winner is there, and so is the way on. And a game nobody got a vote in ends without a prize. */
    @Test fun prizeInTheBackground() {
        start("w-"); act.finish(); val c = Shot.build().setup(); act = c.get()
        for (score in listOf(3, 0)) { val s = FakeSession(act, true, ""); val g = Game(act, s, true); g.open(); listOf("Mira", "Jonas", "Tilly").forEach { s.addPlayer(it) }; s.cast()
            s.poke { it.copy(phase = Phase.FINAL, players = it.players.mapIndexed { i, p -> p.copy(score = if (i == 1) score else 0) }) }; on<FinalScreen>()
            if (score > 0) { settle(1200); assertNull(find(T("final.one", "Jonas"))); c.pause(); settle(6000); c.resume(); settle(500); sees("final.one", "Jonas") } else { settle(3000); sees("final.none"); assertNull(find(T("final.skip"))) }
            sees("final.again"); shot("final-$score"); act.home() }
    }

    @Test fun settings() {
        start("d-"); tap("home.settings"); shot("01-settings"); tap(Lang.name("en").let { "set.mic.open" }); shot("02-mic")
        val m = on<MicScreen>(); val claps = ShortArray(msToSamples(7300)); for (i in 0 until 8) for (k in 0 until 900) claps[msToSamples(1500 + i * 700 + 60) + k] = 12000
        m.heard(claps); assertEquals(60, act.prefs.micDelayMs); shot("03-mic-set"); act.back()
        act.go(LanguageScreen(act)); shot("04-language"); tap("lang.save"); shot("05-which"); act.top!!.backPressed(); act.back(); tap("about.title"); shot("06-about"); tap("set.fonts"); shot("06-fonts"); act.back()
        act.back(); act.back(); act.go(HomeScreen(act)); shot("07-home")
    }

    /** A Persian sentence stays one when it begins with a name in Latin letters. */
    @Test fun latinNameInPersian() {
        start("r-"); try { T.load(act, "fa"); val way = android.text.TextDirectionHeuristics.FIRSTSTRONG_LTR
            for (k in listOf("final.one", "card.you", "vote.title")) T(k, "Mira").let { assertTrue(k, way.isRtl(it, 0, it.length)) }
            act.go(object : Screen(act) { override val color = C.INK; override fun content() = column(Poster(act, T("final.one", "Mira"), 66, C.WHITE, 2, true), title(T("card.you", "Mira"), 30)) }); shot("name")
        } finally { act.home(); T.load(act, "en") }
    }

    @Test fun fullScreenIsLandscape() {
        calm(); val c = Shot.build().setup(); act = c.get(); prefix = "e-"; stock()
        val s = FakeSession(act, true, ""); Game(act, s, true).open(); s.addPlayer("Mira"); s.addPlayer("Jonas"); s.cast(); settle(); s.startRecording(); s.skipWaiting(); on<PremiereScreen>(); val cin = cinema(s)
        tap("cinema.full"); assertEquals(android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE, act.requestedOrientation)
        RuntimeEnvironment.setQualifiers("w891dp-h411dp-land-xhdpi"); c.configurationChange(); shot("01-full")
        tap("cinema.exit"); assertFalse(cin.full); assertEquals(android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT, act.requestedOrientation)
    }

    /** Whatever phase the state jumps to, from whatever page or sheet, the right page is up and nothing crashes. */
    @Test fun neverDeadEnds() {
        start("x-"); val s = FakeSession(act, true, "ABCD", listOf("Jonas")); s.addPlayer("Mira"); s.addPlayer("Tilly"); Game(act, s, false).open(); s.cast()
        val base = s.state; val parts = base.films.flatMap { it.parts }; val rnd = java.util.Random(7)
        val pages = mapOf(Phase.LOBBY to LobbyScreen::class.java, Phase.CASTING to CastScreen::class.java, Phase.RECORDING to RecordScreen::class.java, Phase.PREMIERE to PremiereScreen::class.java, Phase.VOTING to VoteScreen::class.java, Phase.RESULTS to ResultsScreen::class.java, Phase.FINAL to FinalScreen::class.java)
        repeat(120) {
            val ph = Phase.values()[rnd.nextInt(7)]
            s.poke { base.copy(phase = ph, round = 1 + rnd.nextInt(3), openParts = if (ph == Phase.RECORDING) parts.filter { it.playerId >= 0 && rnd.nextBoolean() }.map { it.id } else emptyList(), playCount = rnd.nextInt(3), voted = if (rnd.nextBoolean()) listOf(2) else emptyList(), films = if (ph == Phase.LOBBY) emptyList() else base.films) }
            ShadowLooper.idleMainLooper(90 + rnd.nextInt(900).toLong(), TimeUnit.MILLISECONDS)
            assertEquals(pages[ph], act.top!!.javaClass)
            when (rnd.nextInt(5)) { 0 -> act.top!!.backPressed(); 1 -> act.top!!.paused(); 2 -> { all().filter { it.isShown && it.hasOnClickListeners() && it.isEnabled }.let { v -> if (v.isNotEmpty()) v[rnd.nextInt(v.size)].let { x -> if ((x as? TextView)?.text != T("leave.yes")) x.performClick() } }; settle() } }
            while (act.top !is GameScreen) act.back()
        }
        act.home(); assertTrue(s.left); assertEquals(0, s.listeners)
    }

    /** An IN_TURNS part can be taken away while its player is recording. */
    @Test fun skippedWhileRecording() {
        start("y-"); val s = FakeSession(act, true, ""); s.addPlayer("Mira"); s.addPlayer("Jonas"); Game(act, s, true).open(); s.cast(); s.startRecording(); val r = on<RecordScreen>()
        tap("gate.go", "Mira"); tap("card.record.now"); s.done(s.state.films[0].parts[0].id); settle()
        assertEquals(RecordScreen.Step.GATE, r.step); assertEquals("Jonas", s.state.player(r.part!!.playerId)!!.name)
    }

    /** A call in the middle of "Record again" must not cost the take that was there before. */
    @Test fun interruptedRedoKeepsTheOldTake() {
        start("w-"); val s = FakeSession(act, true, ""); s.addPlayer("Mira"); Game(act, s, true).open(); s.cast(); s.startRecording(); val r = on<RecordScreen>(); val id = r.part!!.id
        r.took(voice(4000)); settle(); val old = g(r).takes[id]!!
        org.robolectric.shadows.ShadowAudioRecord.setSource(object : org.robolectric.shadows.ShadowAudioRecord.AudioRecordSource { override fun readInShortArray(b: ShortArray, off: Int, n: Int, blocking: Boolean): Int { Thread.sleep(20); return n } })
        fun taping() { tap("review.redo"); var n = 0; while (r.step == RecordScreen.Step.COUNT && n++ < 200) ShadowLooper.idleMainLooper(50, TimeUnit.MILLISECONDS); assertEquals(RecordScreen.Step.TAPE, r.step) }
        taping(); r.paused(); settle(); assertEquals(RecordScreen.Step.REVIEW, r.step); assertSame(old, g(r).takes[id]); sees("rec.left")
        taping(); val am = shadowOf(act.getSystemService(android.content.Context.AUDIO_SERVICE) as android.media.AudioManager)
        am.lastAudioFocusRequest.listener.onAudioFocusChange(android.media.AudioManager.AUDIOFOCUS_LOSS_TRANSIENT); settle()
        assertEquals(RecordScreen.Step.REVIEW, r.step); assertSame(old, g(r).takes[id]); sees("rec.fail")
        assertNull("the old take must not start playing into a call", find(T("busy.mix"))); assertNull(find(T("review.playing")))
        tap("review.send"); assertNull("only the session keeps it", g(r).takes[id])
    }

    /** The room goes out of every take unless the switch in the settings is off; leaving the app or a call while that is worked on keeps the take as it was. */
    @Test fun clearVoicesHaveASwitch() {
        // Short, because this microphone needs no time at all and the cleaning can't work ahead
        start("w-"); val clip = com.flapjaw.game.editor.Fake.film(act, 7000, "Short"); val s = FakeSession(act, true, ""); s.addPlayer("Mira"); Game(act, s, true).open(); s.play(clip); s.startRecording(); val r = on<RecordScreen>(); val id = r.part!!.id; act.prefs.micDelayMs = 0
        val fan = java.util.Random(1); org.robolectric.shadows.ShadowAudioRecord.setSource(object : org.robolectric.shadows.ShadowAudioRecord.AudioRecordSource { override fun readInShortArray(b: ShortArray, off: Int, n: Int, blocking: Boolean): Int { for (i in 0 until n) b[off + i] = (fan.nextGaussian() * 1000).toInt().toShort(); return n } })
        val open = clip.micOpen(r.part!!.role)[0]; fun loud() = Loudness(g(r).takes[id]!!.pcm.copyOfRange(msToSamples(open.first + 200), msToSamples(open.last - 200))).rms.average()
        val mic = RecordScreen::class.java.getDeclaredField("recorder").apply { isAccessible = true }.get(r) as Recorder
        fun tape(key: String, ok: () -> Boolean) { tap(key); var n = 0; while (r.step == RecordScreen.Step.COUNT && n++ < 200) ShadowLooper.idleMainLooper(50, TimeUnit.MILLISECONDS); n = 0; while (!ok()) { assertTrue("${r.step}", n++ < 12_000); Thread.sleep(5); if (mic.plain == null || n % 20 == 0) ShadowLooper.idleMainLooper(1, TimeUnit.MILLISECONDS) } }
        tape("card.record.now") { r.step == RecordScreen.Step.REVIEW }; assertTrue("${loud()}", loud() < 0.003)
        tape("review.redo") { mic.plain != null }; r.paused(); settle(); assertEquals(RecordScreen.Step.REVIEW, r.step); assertNull(find(T("rec.left"))); assertEquals(1000.0 / 32768, loud(), 0.002)
        tape("review.redo") { mic.plain != null }; shadowOf(act.getSystemService(android.content.Context.AUDIO_SERVICE) as android.media.AudioManager).lastAudioFocusRequest.listener.onAudioFocusChange(android.media.AudioManager.AUDIOFOCUS_LOSS_TRANSIENT); settle()
        assertEquals(RecordScreen.Step.REVIEW, r.step); assertNull(find(T("rec.fail"))); assertEquals(1000.0 / 32768, loud(), 0.002); assertNull("nothing must play into the call", find(T("busy.mix")) ?: find(T("review.playing")))
        act.prefs.clean = false; tape("review.redo") { r.step == RecordScreen.Step.REVIEW }; assertEquals(1000.0 / 32768, loud(), 0.002)
        act.go(SettingsScreen(act)); settle(); val box = all().filterIsInstance<android.widget.CheckBox>().single { it.text.startsWith(T("set.clean")) }; assertFalse(box.isChecked); box.performClick(); assertTrue(act.prefs.clean)
    }

    /** A take that follows the line gets a number and a remark, a better one says by how much, and the best of the round is named beside the votes. */
    @Test fun timingIsAGame() {
        start("w-"); val s = FakeSession(act, true, ""); s.addPlayer("Mira"); s.addPlayer("Jonas"); Game(act, s, true).open(); s.cast(); s.startRecording(); val r = on<RecordScreen>(); tap("gate.go", "Mira"); val clip = SceneBookClip(s); val id = r.part!!.id
        fun say(late: Int) { val role = clip.roles[r.part!!.role]; r.took(Mumble.voice(role.copy(cues = role.cues.map { it.copy(startMs = it.startMs + late, endMs = it.endMs + late) }), clip.lengthMs, 9)); settle(1200) }
        fun got() = g(r).takes[id]!!.timing!!
        fun dial() = all().firstOrNull { it.isShown && it.contentDescription == T("timing.is", T.count(got().score)) }
        settle(2500); say(400); val first = got(); assertTrue("${first.score}", first.score in 5..60); assertTrue(first.late > 160); assertNotNull(dial()); sees("timing.late"); shot("08-review-late")
        say(0); val second = got(); assertTrue("${second.score}", second.score > 80); assertNotNull(dial()); sees("timing.beat", T.count(second.score - first.score)); assertNull(find(T("review.title"))); shot("08-review-beat")
        r.took(ShortArray(msToSamples(6000))); settle(); assertNull("silence gets a hint, not a number", g(r).takes[id]!!.timing); sees("review.title"); say(0)
        tap("review.send"); assertEquals(second.score, s.state.part(id)!!.timing); tap("gate.go", "Jonas"); say2(r, clip); tap("review.send")
        s.openVoting(); assertNull("nothing about it before the vote", all().firstOrNull { (it as? TextView)?.text?.contains(T.count(second.score)) == true })
        s.poke { it.copy(phase = Phase.RESULTS, tally = emptyMap()) }; on<ResultsScreen>(); settle(5000); sees("results.timing", T.count(second.score)); shot("08-results-timing")
        // Switched off: the page as it was
        act.home(); val o = FakeSession(act, true, ""); o.addPlayer("Mira"); o.setRules(Rules(timing = false)); Game(act, o, true).open(); o.cast(); o.startRecording(); val q = on<RecordScreen>(); q.took(voice(4000)); settle(); sees("review.title"); assertNull(g(q).takes[q.part!!.id]!!.timing)
    }
    private fun say2(r: RecordScreen, clip: Clip) { r.took(voice(clip.lengthMs)); settle() }

    @Test fun bestTimingNeedsSomebodyToBeat() {
        fun room(vararg t: Int) = RoomState(films = listOf(Film(0, "x", t.mapIndexed { i, v -> Part(i, 0, i, i, done = true, timing = v) })))
        assertEquals(listOf(1), room(40, 90, 70).onTime().map { it.id }); assertEquals(listOf(0, 2), room(90, 40, 90).onTime().map { it.id }); assertEquals("a hum was measured, too", listOf(0), room(90, 0).onTime().map { it.id })
        assertEquals("alone, or measured by one phone only", emptyList<Part>(), room(90).onTime() + room(90, -1).onTime() + room(-1, -1).onTime() + room(0, 0).onTime())
    }

    /** The booth plays by itself, and is silent at once when the game goes to the background, a call comes, the plug is pulled or the page is left. */
    @Test fun boothPlaysAndFallsSilent() {
        start("w-"); val s = FakeSession(act, true, ""); s.addPlayer("Mira"); Game(act, s, true).open(); s.cast(); s.startRecording(); val r = on<RecordScreen>()
        r.took(voice(4000)); settle(); tap("review.fx")
        fun threads(left: Int = 0): Int { val end = System.nanoTime() + 10_000_000_000; while (true) { val n = Thread.getAllStackTraces().keys.count { it.isAlive && it.name in listOf("player", "effects") }; if (n <= left || System.nanoTime() > end) return n; Thread.sleep(20) } }
        fun plays() { val end = System.nanoTime() + 60_000_000_000; while (Thread.getAllStackTraces().keys.none { it.isAlive && it.name == "player" } && System.nanoTime() < end) settle(); sees("booth.pause"); assertEquals("one player and one maker", 2, threads(2)) }
        plays(); val at = IntArray(2); for (k in listOf("fx." + FxRack.all[0], "booth.done")) { val b = find(T(k))!!; b.getLocationInWindow(at); assertTrue("$k at ${at[1]}, ${b.height} high in ${act.root.height}; above it " + generateSequence(b.parent as? View) { it.parent as? View }.joinToString { "${it.javaClass.simpleName} ${it.top}+${it.height}" }, at[1] + b.height <= act.root.height && b.getGlobalVisibleRect(android.graphics.Rect())) }
        g(r).onActivityPaused(act); r.paused(); settle(); assertEquals(RecordScreen.Step.BOOTH, r.step); assertEquals("nothing goes on in the background", 0, threads())
        g(r).onActivityResumed(act); plays()
        val am = shadowOf(act.getSystemService(android.content.Context.AUDIO_SERVICE) as android.media.AudioManager); val ear = am.lastAudioFocusRequest.listener
        ear.onAudioFocusChange(android.media.AudioManager.AUDIOFOCUS_LOSS_TRANSIENT); sees("booth.play"); s.poke { it }; settle(); sees("booth.play"); assertEquals(0, threads())
        ear.onAudioFocusChange(android.media.AudioManager.AUDIOFOCUS_GAIN); plays()
        act.sendBroadcast(android.content.Intent(android.media.AudioManager.ACTION_AUDIO_BECOMING_NOISY)); settle(); sees("booth.play"); assertEquals(0, threads())
        tap("booth.play"); plays(); tap("booth.pause"); sees("booth.play"); tap("fx." + FxRack.all[3]); s.poke { it }; settle(); sees("booth.play"); assertEquals("whoever wants silence keeps it", 0, threads())
        tap("booth.play"); plays(); val hush = Shot.hush(); tap("booth.done"); assertEquals("only the review may play now", 0, threads()); hush.countDown()
        assertEquals(listOf(FxSlot(FxRack.all[3])), g(r).takes[r.part!!.id]!!.fx)
    }

    /** A voice that comes in after the film was mixed without it must still be heard. */
    @Test fun lateVoiceIsMixedIn() {
        start("w-"); val s = FakeSession(act, false, "KWMP", listOf("Jonas", "Tilly")); s.addPlayer("Mira"); Game(act, s, false).open(); s.cast(); s.startRecording(); on<RecordScreen>()
        s.skipWaiting(); val p = on<PremiereScreen>(); val part = s.state.films[0].parts[0]
        settle(14_000); Thread.sleep(1500); settle()
        fun mixed(): Any? = PremiereScreen::class.java.getDeclaredField("loaded").apply { isAccessible = true }.get(p)
        for (i in 1..100) if (mixed() == null) { Thread.sleep(100); settle() }; val early = mixed(); assertNotNull(early)
        s.voices[part.id] = Performance(voice(4000).copyOf(msToSamples(SceneBookClip(s).lengthMs)), emptyList())
        s.showFilm(0); settle(3500); film(p); assertNotSame(early, mixed())
    }

    /** The next film gets mixed while the credits run; "again" at that moment must not play its sound over this film. */
    @Test fun againWhileTheNextFilmIsMixed() {
        start("w-"); val s = FakeSession(act, true, "", listOf("Jonas")); s.addPlayer("Mira"); Game(act, s, true).open(); s.cast(films = 2); s.startRecording(); s.skipWaiting()
        val p = on<PremiereScreen>(); tap("premiere.go"); settle(3500); film(p); if (p.step == PremiereScreen.Step.FILM) p.finished()
        val loaded = PremiereScreen::class.java.getDeclaredField("loaded").apply { isAccessible = true }
        fun first() = (loaded.get(p) as Triple<*, *, *>?)?.first
        s.showFilm(0); assertEquals(PremiereScreen.Step.TITLE, p.step)
        loaded.set(p, Triple(1, ShortArray(10), emptyList<FloatArray>())) // film 2 is ready before the title is over
        settle(3500); film(p); assertEquals(0, first())
    }

    /** Phones record normal talk at about 200 of 32768 (Android asks for 2500 at 90 dB), which the mixer brings up: no reason to complain. */
    @Test fun onlySilenceIsCalledQuiet() {
        start("w-"); val s = FakeSession(act, true, ""); s.addPlayer("Mira"); Game(act, s, true).open(); s.cast(); s.startRecording(); val r = on<RecordScreen>()
        r.took(ShortArray(msToSamples(6000)) { if (it / RATE % 3 == 1) (400 * kotlin.math.sin(it / 30.0)).toInt().toShort() else (it % 5).toShort() }); settle(); assertNull(find(T("review.quiet")))
        r.took(ShortArray(msToSamples(6000)) { (it % 5).toShort() }); settle(); sees("review.quiet")
    }

    /** Talking all through the film leaves only the player's own lines, and the page says when the microphone is on. */
    @Test fun nobodyRecordsOverTheOthers() {
        start("w-"); val s = FakeSession(act, true, ""); s.addPlayer("Mira"); Game(act, s, true).open(); s.cast(); s.startRecording(); val r = on<RecordScreen>(); val p = r.part!!
        val clip = SceneBookClip(s); val open = clip.micOpen(p.role)
        r.took(voice(clip.lengthMs)); settle(); val pcm = g(r).takes[p.id]!!.pcm
        for (ms in 0 until clip.lengthMs step 20) if (open.none { ms in it }) assertEquals("at $ms ms", 0, pcm[msToSamples(ms)].toInt())
        assertTrue(clip.roles[p.role].cues.all { q -> pcm.copyOfRange(msToSamples(q.startMs), msToSamples(q.endMs)).any { it > 3000 } })
        val only = voice(clip.lengthMs); for (w in open) only.fill(0, msToSamples(w.first), msToSamples(w.last + 1)); r.took(only); settle(); sees("review.missed")
        tap("review.redo"); val hush = Shot.hush(); var n = 0; while (r.step == RecordScreen.Step.COUNT && n++ < 200) ShadowLooper.idleMainLooper(50, TimeUnit.MILLISECONDS); assertEquals(RecordScreen.Step.TAPE, r.step)
        fun up() = listOf("tape.on", "tape.off").filter { find(T(it)) != null } // find() skips what is hidden
        r.follow(open[0].first + 5); val on = up(); r.follow(open.last().last + 5); val off = up(); act.root.run { measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY)); layout(0, 0, width, height) }; shot("11-record-off", still = true); hush.countDown()
        assertEquals(listOf("tape.on"), on); assertEquals(listOf("tape.off"), off)
    }

    /** A film whose sound could not be kept says so instead of flashing by. */
    @Test fun emptyReelSaysSo() {
        start("w-"); val c = com.flapjaw.game.scenes.SceneBook.scenes[0].clip; val f = File(act.cacheDir, "none.aac").apply { writeBytes(ByteArray(0)) }
        act.go(ReplayScreen(act, Reel("1-0", Film(0, c.id, emptyList()), c, emptyMap(), emptyList(), f))); Thread.sleep(300); settle(); sees("busy.fail")
    }

    /** One picture per frame, however often the film was started over. */
    @Test fun stageTicksOnce() {
        start("w-"); val st = StageView(act); act.root.addView(st, 400, 300); st.load(com.flapjaw.game.scenes.SceneBook.scenes[0].clip)
        var asked = 0; repeat(5) { st.halt(); st.run { asked++; 0 } }
        repeat(10) { ShadowLooper.idleMainLooper(45, TimeUnit.MILLISECONDS) }; st.halt(); assertTrue("$asked", asked in 5..15)
    }

    /** On a real screen a still must not hold up the page: it comes from the background, and then it is the same picture. */
    @Test fun stillsComeFromTheBackground() {
        start("w-"); val pic = DrawnPicture(act, com.flapjaw.game.scenes.SceneBook.scenes[0].clip); pic.show(5000, false, null, -1); pic.view.layout(0, 0, 400, 300)
        fun shot(chip: Boolean): IntArray { val b = android.graphics.Bitmap.createBitmap(400, 300, android.graphics.Bitmap.Config.ARGB_8888); pic.view.draw(object : android.graphics.Canvas(b) { override fun isHardwareAccelerated() = chip }); return IntArray(400 * 300).also { b.getPixels(it, 0, 400, 0, 0, 400, 300) } }
        val want = shot(false); assertEquals("a plain card at first", 1, shot(true).toSet().size)
        var got = shot(true); for (i in 0..600) { if (got.contentEquals(want)) break; Thread.sleep(50); ShadowLooper.idleMainLooper(45, TimeUnit.MILLISECONDS); got = shot(true) }
        assertArrayEquals(want, got)
    }

    @Test fun everyTextExists() {
        start("z-"); val used = File("app/src/main/kotlin/com/flapjaw/game/ui").listFiles()!!.flatMap { f -> Regex("\"((?:home|how|set|lang|mic|door|open|join|leave|lobby|chat|rules|cast|film|gate|card|tape|rec|busy|review|booth|wait|premiere|cinema|toss|credits|reels|save|vote|results|final|app)\\.[a-z0-9.]+)\"").findAll(f.readText()).map { it.groupValues[1] } }.toSet()
        assertTrue(used.size > 150); assertEquals(emptyList<String>(), used.filter { it !in T.english() && it != "lang.code" })
    }

    @Test fun translationFiles() {
        val en = mapOf("a" to "Hi {0}", "b" to "Bye", "c" to "Go")
        val (code, t) = Lang.clean("""{"lang.code":"de","a":"Hallo {0}","b":"","c":5,"evil":"x"}""", en)!!
        assertEquals("de", code); assertEquals(mapOf("a" to "Hallo {0}"), t)
        assertNull(Lang.clean("""{"lang.code":"de","a":"no slot"}""", en)); assertNull(Lang.clean("not json", en)); assertNull(Lang.clean("""{"lang.code":"../x","b":"y"}""", en)); assertNull(Lang.clean("""{"b":"y"}""", en))
        start("z-"); val again = Lang.clean(Lang.export("fr"), T.english())!!; assertEquals("fr", again.first); assertEquals(T.english().filterValues { it.isNotBlank() }.size, again.second.size)
    }

    @Test fun soundHelpers() {
        val beats = List(8) { 1500 + it * 700 }; val pcm = ShortArray(msToSamples(7300)) { ((it % 7) * 20).toShort() }
        assertNull("noise is not clapping", clapDelay(pcm, beats))
        beats.forEachIndexed { i, b -> if (i != 3) for (k in 0 until 1200) pcm[msToSamples(b + 120 + i) + k] = 15000 }
        assertEquals(120.0, clapDelay(pcm, beats)!!.toDouble(), 10.0)
        assertArrayEquals(shortArrayOf(49, 50, 0), shift(ShortArray(51) { it.toShort() }, 1).copyOfRange(1, 4).let { shortArrayOf(it[0], it[1], it[2]) })
        assertEquals(0, shift(ShortArray(100) { 9 }, -1)[47].toInt()); assertEquals(9, shift(ShortArray(100) { 9 }, -1)[48].toInt())
        val long = ShortArray(msToSamples(10_000)) { samplesToMs(it).toShort() }
        val s = spoken(long, listOf(Cue(1000, 2000), Cue(2100, 3000), Cue(9000, 12_000)))
        assertEquals(msToSamples(2600 + 1200), s.size); assertEquals(800, s[0].toInt()); assertEquals(long.size, spoken(long, emptyList()).size)
    }
}
