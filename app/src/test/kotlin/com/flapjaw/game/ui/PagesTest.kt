package com.flapjaw.game.ui

import android.Manifest
import android.graphics.Rect
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.ScrollView
import android.widget.TextView
import com.flapjaw.game.MainActivity
import com.flapjaw.game.Shot
import com.flapjaw.game.T
import com.flapjaw.game.audio.*
import com.flapjaw.game.editor.*
import com.flapjaw.game.mini.MiniScreen
import com.flapjaw.game.model.*
import com.flapjaw.game.scenes.Acted
import com.flapjaw.game.scenes.SceneBook
import com.flapjaw.game.stage.*
import com.flapjaw.game.stage.Recorder
import com.flapjaw.game.update.AboutScreen
import com.flapjaw.game.update.Updater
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
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** Not a check but a camera: tools/glview/pages.sh has it write each page, see-through, and the drawing calls for the theatre behind it. */
@RunWith(RobolectricTestRunner::class)
class PagesTest {
    /** A voice for pages whose microphone has nothing to say. */
    private fun late(ms: Int) = maxOf(0f, (.55f + .45f * Math.sin(ms / 130.0).toFloat()) * (if (ms / 700 % 3 == 2) .1f else .9f))
    private fun Cinema.wave(at: Int, n: Int) = all(view).filterIsInstance<Ribbon>().single().run { waves = List(n) { r -> FloatArray(6000) { i -> if (i / 60 % n == r) late(i * 20) else 0f } }; show(at) }
    private val want = System.getenv("PAGES"); private lateinit var act: MainActivity; private lateinit var rec: Recorder; private lateinit var e: Engine; private lateinit var q: Projector; private lateinit var set: String

    private val sara = listOf("سارا", "بهرام", "نیلوفر", "کیان", "مهرناز", "علی"); private val mira = listOf("Mira", "Jonas", "Bartholomew Long", "Ed", "Noor", "Sam", "Pia", "Max")
    @Test @Config(qualifiers = "w411dp-h891dp-xhdpi") fun faTall() = start("fa-tall") { if (want != "award") walk(sara.take(3)) }
    @Test @Config(qualifiers = "w360dp-h640dp-xhdpi") fun faSmall() = start("fa-small") { if (want != "award") walk(sara) }
    @Test @Config(qualifiers = "w411dp-h891dp-xhdpi") fun enTall() = start("en-tall") { if (want != "award") walk(mira) }
    @Test @Config(qualifiers = "w360dp-h640dp-xhdpi") fun enSmall() = start("en-small") { if (want != "award") walk(mira.take(2)) }
    @Test @Config(qualifiers = "w411dp-h891dp-xhdpi") fun faTallFilms() = start("fa-tall") { if (want != "award") films(sara.take(3)) }
    @Test @Config(qualifiers = "w360dp-h640dp-xhdpi") fun faSmallFilms() = start("fa-small") { if (want != "award") films(sara.take(4)) }
    @Test @Config(qualifiers = "w411dp-h891dp-xhdpi") fun enTallFilms() = start("en-tall") { if (want != "award") films(mira.take(4)) }
    @Test @Config(qualifiers = "w360dp-h640dp-xhdpi") fun enSmallFilms() = start("en-small") { if (want != "award") films(mira.take(2)) }

    @Test @Config(qualifiers = "w411dp-h891dp-xhdpi") fun awardFaTall() = start("fa-tall") { award(sara.take(3), 1); award(sara.take(2), 2); award(sara + listOf("نگار", "پویا"), 1) }
    @Test @Config(qualifiers = "w360dp-h640dp-xhdpi") fun awardFaSmall() = start("fa-small") { award(sara.take(3), 1); award(sara, 4); award(sara.take(3), 1, flat = true); award(sara, 1, flat = true) }
    @Test @Config(qualifiers = "w411dp-h891dp-xhdpi") fun awardEnTall() = start("en-tall") { award(mira, 8); award(mira.take(1), 1); award(mira.take(2), 2, flat = true); award(mira, 8, flat = true) }
    @Test @Config(qualifiers = "w360dp-h640dp-xhdpi") fun awardEnSmall() = start("en-small") { award(mira, 1); award(mira.take(2), 1); award(mira.take(3), 1, still = true); award(mira.take(3), 1, flat = true, still = true) }

    /** The prize giving from the curtain to the end, the first [won] sharing it, page and theatre on one clock: `pages.sh award`. */
    private fun award(names: List<String>, won: Int, flat: Boolean = false, still: Boolean = false) {
        val view = act.world.javaClass.getDeclaredField("view").apply { isAccessible = true }; val v = view.get(act.world); if (flat) view.set(act.world, null)
        android.provider.Settings.Global.putFloat(act.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, if (still) 0f else 1f)
        val s = FakeSession(act, true, ""); val g = Game(act, s, true); g.open(); names.forEach { s.addPlayer(it) }; settle(90); for (i in 0..300) e.step(.05f, null); s.cast(); val ids = s.state.players.map { it.id }.shuffled(java.util.Random(3)); val part = s.state.films[0].parts.first { it.playerId >= 0 }
        s.poke { it.copy(phase = Phase.RESULTS, tally = mapOf(part.id to 2)) }; val tag = "award-${names.size}-$won${if (flat) "-flat" else ""}${if (still) "-still" else ""}"
        val end = FinalScreen.OPEN + FinalScreen.HUNT + FinalScreen.DARK; fun run(name: String, marks: List<Long>, cue: (Long) -> Unit) { var told: Show? = null; var t = 0L; act.root.run { rec.canvas(width, height); e.resize(width, height) }; e.mirror = T.rtl
            for (m in marks) { while (t < m) { ShadowLooper.idleMainLooper(45, TimeUnit.MILLISECONDS); t += 45; val now = act.top!!.show; if (told == null || told!!.color != now.color || told!!.cast.map { it.mood to it.step } != now.cast.map { it.mood to it.step }) { e.show(Show(now.place, now.color, now.cast, still)); told = now; if (name == "round" && !still && now.cast.any { it.mood == Mood.LIFT }) { e.hunt(0f); e.burst(Burst.CONFETTI); e.burst(Burst.APPLAUSE) } }
                    boxOf(mark(act.top!!, "spot"), act.root, IntArray(4))?.let { e.aim(it[0], it[1], it[2], it[3]) }; cue(t); for (i in 0..2) e.step(.015f, FloatArray(8) { -1f }) }
                if (!flat) { e.draw(); rec.snap("$set-$tag-$name$m") }; Shot.save(act.root, if (flat) "../pages/$set-$tag-$name$m" else "../pages/flat/$set-$tag-$name$m", 0) } }
        fun at(t: Long, m: Long) = t >= m && t < m + 45
        e.curtain(false, false); run("round", if (still) listOf(1500L) else listOf(2200L, 5500L)) { t -> if (!still) { if (at(t, 1400)) e.hunt(1.55f) } }
        s.poke { it.copy(phase = Phase.FINAL, players = it.players.map { p -> p.copy(score = maxOf(0, ids.indexOf(p.id).let { i -> if (i < won) 7 else 7 - i })) }) }; ShadowLooper.idleMainLooper(); if (!still) e.curtain(true, false)
        run("", if (still) listOf(1500L) else listOf(500L, 2500L, end - 100, end + 300, end + 900, end + 2300, end + 5600)) { t -> if (!still) { if (at(t, 900)) { e.curtain(false, true); e.hunt(3f) }; if (at(t, end)) { e.hunt(0f); e.burst(Burst.CONFETTI) }; if (at(t, end + 550)) e.burst(Burst.APPLAUSE); if (at(t, end + 1400)) e.burst(Burst.FIREWORKS) } }
        act.home(); if (flat) view.set(act.world, v)
    }

    /** Everybody throws; some of it has landed when the picture is taken and some is still in the air. */
    private fun Cinema.storm(ids: List<Int>, turn: () -> Unit = {}) = listOf(.22f to .3f, .5f to .5f, .78f to .24f, .35f to .5f, .62f to .72f, .7f to .4f, .3f to .3f, .55f to .3f, .85f to .5f).forEachIndexed { i, (x, y) -> turn(); thrown(Toss(ids[i % ids.size], i % 2 == 1, x, y)); settle(if (i < 6) 270 else 135) }
    private fun settle(ms: Int = 700) = repeat(ms / 45) { ShadowLooper.idleMainLooper(45, TimeUnit.MILLISECONDS) }
    private fun all(v: View = act.root): List<View> = listOf(v) + if (v is ViewGroup) (0 until v.childCount).flatMap { all(v.getChildAt(it)) } else emptyList()
    private fun mark(s: Screen, name: String) = Screen::class.java.getDeclaredField(name).apply { isAccessible = true }.get(s) as View?
    private fun peek(o: Any, name: String): Any? = o.javaClass.getDeclaredField(name).apply { isAccessible = true }.get(o)
    /** The empty view of a film acted in 3D that runs on this page, and the film. */
    private fun reel(): Pair<View, Showing>? = all().filterIsInstance<StageView>().firstNotNullOfOrNull { (peek(it, "pic") as? StagePicture)?.let { p -> (peek(p, "on") as Showing?)?.let { s -> p.view to s } } }

    /** The page as it is now, and the theatre two and a half seconds after it was told to show it. */
    private fun snap(page: String, shut: Boolean = false, burst: Burst? = null, wait: Int = 900) {
        val name = "$set-$page"; settle(wait); if (!Regex(want!!).containsMatchIn(name)) return
        // A video in place of the phone's player
        all().filterIsInstance<MoviePane>().filter { it.childCount == 1 }.forEach { it.addView(ImageView(act).apply { setImageBitmap(Fake.photo(1)) }) }; act.root.run { if (isLayoutRequested) { measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY)); layout(0, 0, width, height) } }
        val s = act.top!!; val v = act.root; val show = s.show
        rec.canvas(v.width, v.height); e.resize(v.width, v.height); e.live(all().any { (it as? TextView)?.text?.toString() == T("tape.on") && it.isShown }); val at = mark(s, "spot"); val film = mark(s, "filmView"); e.mirror = T.rtl; e.show(show, true, at == null && film == null); e.curtain(shut, false)
        (boxOf(at, v, IntArray(4)) ?: floatArrayOf(0f, -.2f, .9f, .5f)).let { e.aim(it[0], it[1], it[2], it[3]) }
        (boxOf(film, v, IntArray(4)) ?: FloatArray(4)).let { e.film(it[0], it[1], it[2], it[3]) }
        val jaws = FloatArray(8) { i -> if (show.cast.getOrNull(i)?.jaw == null) -1f else if (i % 2 == 0) .75f else .05f }
        for (i in 0 until 150) { if (i == 60 && burst != null) e.burst(burst); e.step(1 / 60f, jaws) }
        val on = reel()
        if (on == null) e.draw() else { val (at, r) = on; layOut(at, v, v.width, v.height, r.place); q.put(r)
            // Nobody turned this window itself
            if (v.width > v.height) intArrayOf(0, 0, v.width, v.height).copyInto(r.place, 4); val ms = r.ms
            for (k in 23 downTo 0) { r.ms = maxOf(0, ms - k * 40); for (i in 0 until r.roles) r.jaws[i] = .8f * r.play.said(i, r.ms / 1000f); q.stale = k == 0; q.show(v.width, v.height, 1, false, .05f) { e.draw() } }; r.ms = ms }
        // After the film, which says where its pointer goes
        rec.snap(name); if (on == null) ShadowLooper.idleMainLooper() else { val w = v.width; val h = v.height; settle(90); if (w > h) { all().forEach { it.forceLayout() }; v.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY)); v.layout(0, 0, w, h); all().forEach { (it.background as? Scrim)?.open(Rect(0, 0, w, h)) } } }; Shot.save(act.root, "../pages/flat/$name", 0); if (on != null) q.put(null); println("$name ${e.count}")
    }

    private fun start(set: String, pages: () -> Unit) {
        assumeTrue(want != null); this.set = set
        RuntimeEnvironment.getApplication().getSharedPreferences("flapjaw", 0).edit().putString("language", set.take(2)).putBoolean("sound", false).commit()
        shadowOf(RuntimeEnvironment.getApplication()).grantPermissions(Manifest.permission.RECORD_AUDIO)
        org.robolectric.shadows.ShadowChoreographer.setPaused(true); org.robolectric.shadows.ShadowChoreographer.setFrameDelay(java.time.Duration.ofMillis(40))
        File("build/pages/flat").mkdirs(); rec = Recorder(File("build/pages/flat/$set-${n++}.txt")); e = Takes.engine(rec); q = Projector(rec, Takes::shape); Fake.on(); ClipStore.canShow = { true }
        act = Shot.fresh(); stock(); val v = View(act)
        act.world.javaClass.getDeclaredField("view").apply { isAccessible = true }.set(act.world, v); (act.root.parent as ViewGroup).addView(v, 0); act.home()
        try { pages() } finally { Fake.off() }; rec.close(); act.home()
    }

    /** A newer version on its way, or there. */
    private fun update(ready: Boolean): java.lang.reflect.Field {
        val sha = "ab".repeat(32); act.getSharedPreferences("update", 0).edit().putString("latest", """{"versionCode":90000,"version":"0.9.0","notes":"${if (T.rtl) "• فیلم‌های تازه" else "• New films"}","apk":"a.apk","size":1000,"sha256":"$sha"}""").commit()
        File(act.filesDir, "update").mkdirs(); File(act.filesDir, "update/$sha." + if (ready) "apk" else "part").writeBytes(ByteArray(460)); Updater.recall(act)
        return Updater::class.java.getDeclaredField("found").apply { isAccessible = true }
    }

    private fun walk(names: List<String>) {
        snap("01-home"); val latest = update(false); act.home(); snap("01-home-fetching"); act.go(AboutScreen(act)); snap("08-about-fetching"); act.back()
        update(true); act.home(); snap("01-home-ready"); act.go(AboutScreen(act)); snap("08-about-ready"); act.back(); latest.set(Updater, null); act.home()
        act.go(HowToScreen(act)); snap("02-how"); act.back(); act.go(OpenRoomScreen(act)); snap("03-open"); act.back(); act.go(JoinRoomScreen(act)); snap("04-join"); act.back()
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
        settle(300); r.strip.film(Waves.of(act, clip)[mine]); r.follow(at); film(); snap("18-watch", wait = 90); step(RecordScreen.Step.COUNT); settle(300); film(); snap("19-count", wait = 45)
        var n = 0; while (r.step == RecordScreen.Step.COUNT && n++ < 200) settle(45)
        if (r.step == RecordScreen.Step.TAPE) { r.strip.film(Waves.of(act, clip)[mine]); r.strip.mine = ::late; r.follow(at); act.root.run { measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY)); layout(0, 0, width, height) }; film(); all().filterIsInstance<Meter>().forEach { it.level = .7f }; snap("20-tape", wait = 0) }
        r.took(ShortArray(msToSamples(recordMs(clip, clip.roles[mine]))) { i -> if (i / 40000 % 3 == 0) 0 else (9000 * Math.sin(i / 20.0)).toInt().toShort() }); settle(300); r.strip.run { film(Waves.of(act, clip)[mine]); this.mine = ::late; show(at) }; snap("21-review", wait = 2000)
        // Again, and better: other words, but in time with the line
        fun take(by: Int, seed: Int) { r.took(Mumble.voice(clip.roles[mine].copy(cues = clip.roles[mine].cues.map { it.copy(startMs = it.startMs + by, endMs = it.endMs + by) }), clip.lengthMs, seed)); settle(300); r.strip.run { film(Waves.of(act, clip)[mine]); this.mine = { ms -> late(ms) }; show(at) } }
        take(240, 5); snap("21-review-again", wait = 2000); act.root.post { film() }; step(RecordScreen.Step.BOOTH); val shot = g.takes[r.part!!.id]!!
        fun booth(name: String, fx: List<String>) { shot.fx = fx.map { FxSlot(it) }; step(RecordScreen.Step.BOOTH); var w = 0; while (Thread.getAllStackTraces().keys.none { it.isAlive && it.name == "player" } && w++ < 400) { Thread.sleep(25); settle(45) }; snap(name) }
        booth("22-booth", listOf("monster")); booth("22-booth-mix", listOf("giant", "echo")); hush.countDown()
        // Everybody but the first
        for (p in s.state.films[0].parts.filter { it.playerId >= 0 && it.playerId != s.state.players[0].id }.drop(1)) s.done(p.id)
        s.skipWaiting(); snap("24-premiere"); s.showFilm(0); snap("25-title", shut = true)
        // The film is only kept, and can only be saved, once its voices are mixed
        var w = 0; while (g.reels.isEmpty() && w++ < 240) { Thread.sleep(250); settle(50) }; assertTrue(g.reels.isNotEmpty())
        val f = s.state.films[0]; val cast = s.state.players.associateBy { it.id }; var c: Cinema? = null
        act.go(object : Screen(act) { override val color = C.INK; override fun content() = Cinema(this, clip, f, cast, who = { listOfNotNull(cast[it]) }) {}.also { c = it }.view; override val show get() = Show(Place.CINEMA, color, c?.dolls.orEmpty()) }); film(); c!!.wave(at, clip.roles.size); snap("26-film"); c!!.storm(cast.keys.toList()); snap("26-throws", wait = 90); act.back()
        s.tossed = 12 to 5; (act.top as PremiereScreen).finished(); snap("27-credits"); s.openVoting(); snap("29-vote")
        s.state.players.dropLast(1).forEach { s.votes[it.id] = f.parts[0].id }; s.poke { it.copy(voted = it.players.drop(1).map { p -> p.id }) }
        s.poke { it.copy(phase = Phase.RESULTS, films = it.films.map { q -> q.copy(parts = q.parts.mapIndexed { i, p -> if (p.playerId < 0) p else p.copy(timing = if (i == 1) 87 else 60) }) }, tally = mapOf(f.parts[0].id to 2, (f.parts.getOrNull(1) ?: f.parts[0]).id to 1), players = it.players.mapIndexed { i, p -> p.copy(score = if (i == 0) 2 else if (i == 1) 1 else 0) }) }; snap("31-results", burst = Burst.CONFETTI, wait = 6500)
        s.poke { it.copy(phase = Phase.FINAL, players = it.players.mapIndexed { i, p -> p.copy(score = maxOf(0, 7 - 2 * i)) }) }; snap("32-final", burst = Burst.FIREWORKS, wait = 7000)
    }

    private fun tap(key: String, vararg a: Any) = all().first { (it as? TextView)?.text?.toString() == T(key, *a) || it.contentDescription == T(key, *a) }.performClick()
    private fun until(ok: () -> Boolean) { var n = 0; while (!ok()) { assertTrue("${act.top}", n++ < 400); Thread.sleep(25); settle(45) } }
    /** Without a graphics chip its clipping would scroll along. */
    private fun down() = repeat(2) { settle(200); all().filterIsInstance<ScrollView>().first { it.isShown }.run { scrollTo(0, maxOf(0, getChildAt(0).height - height)); clipBounds = null } }

    /** The player's own video from the gallery to the game, and a film acted in 3D on every page that shows one. */
    private fun films(names: List<String>) {
        val gate = CountDownLatch(1); val quick = OwnVideo.scenes; OwnVideo.scenes = { c, u, i, step -> step(0, 1f); step(1, .4f); gate.await(); quick(c, u, i, step) }
        act.go(FindScreen(act, Fake.video)); snap("40-own-look", wait = 2000); gate.countDown(); until { all().any { (it as? TextView)?.text?.toString() == T("own.play_scene") } }; snap("41-own-scenes")
        all().first { it.contentDescription?.startsWith(T("own.watch", 1)) == true }.performClick(); snap("42-own-watch"); act.onBackPressed()
        val slow = CountDownLatch(1); val make = OwnVideo.make; OwnVideo.make = { a, u, i, p, n, step -> step(.3f); slow.await(); make(a, u, i, p, n, step) }
        tap("own.play_scene"); snap("43-own-make"); slow.countDown(); until { act.top is PeopleScreen }
        fun part(of: Any, name: String) = of.javaClass.getDeclaredField(name).apply { isAccessible = true }
        fun tracks() = all().filterIsInstance<Tracks>().single()
        // The test film hums; a wave like speech
        fun speech() { settle(1500); tracks().run { peaks = FloatArray(peaks?.size ?: 720) { i -> .08f + .85f * kotlin.math.abs(kotlin.math.sin(i * .9f) * kotlin.math.sin(i * .13f + 1)) * (if (i / 7 % 4 == 3) .15f else 1f) } } }
        speech(); snap("44-own-people", wait = 0)
        tracks().run { moveHead(5400, true); onScrub(5400); onPlus(0) }; snap("44-own-window", wait = 0); act.onBackPressed(); until { act.top is FindScreen }; tap("own.play_scene"); until { act.top is PeopleScreen }
        val pad = all().first { it.contentDescription == T("own.hold_who", ClipStore.videos(act)[0].roles[1].name) }; fun finger(a: Int) = android.view.MotionEvent.obtain(0, 0, a, 9f, 9f, 0).let { pad.dispatchTouchEvent(it) }
        tracks().run { moveHead(8800, true); onScrub(8800) }; speech(); finger(0)
        // The film stands still for the picture
        val line = part(act.top!!, "line").get(act.top) as Timeline; part(line, "reel").get(line)!!.let { part(it, "playing").set(it, false) }; for (t in 8800..11_400 step 100) line.follow(t); snap("44-own-hold", wait = 0); finger(1)
        down(); snap("45-own-people2"); act.home()
        act.go(PartScreen(act, Fake.video, Fake.info) { _, _ -> }); all().filterIsInstance<PartStrip>().first().run { peaks = FloatArray(13_600) { .5f + .5f * Math.sin(it / 40.0).toFloat() }; for (i in pics.indices) pics[i] = Fake.photo(i); snap("46-own-part") }; act.back()
        val open = OwnVideo.open; OwnVideo.open = { _, _, _ -> throw java.io.IOException() }; act.go(FindScreen(act, Fake.video)); until { all().any { (it as? TextView)?.text?.toString() == T("own.trouble") } }; snap("47-own-trouble"); act.home(); OwnVideo.open = open
        val own = Fake.film(act, 36_000, T("own.film", 1))
        act.go(EditorScreen(act, own.id)); snap("48-own-edit", wait = 1500); tap("editor.voices"); snap("49-own-edit2"); act.back(); act.go(ClipScreen(act, own.id)); snap("50-own-clip"); act.back(); act.go(ClipsScreen(act)); snap("51-own-clips"); act.back(); act.go(ClipsScreen(act, own = true, kept = own.id)); snap("52-own-kept"); act.back()

        for ((id, k) in listOf(own.id to 60, "nobody" to 70)) {
            val s = FakeSession(act, true, ""); val g = Game(act, s, true); g.open(); names.forEach { s.addPlayer(it) }; val clip = ClipStore.get(act, id)!!; s.setRules(Rules(clipIds = listOf(id))); act.go(RulesScreen(g)); if (k == 60) { settle(); down(); all().first { (it as? TextView)?.text?.toString() == T("rules.films") }.run { val y = IntArray(2); getLocationInWindow(y); all().filterIsInstance<ScrollView>().first { it.isShown }.scrollBy(0, y[1] - act.dp(110)) }; snap("60-own-rules") }; act.back()
            s.play(clip); val tag = if (k == 60) "own" else "acted"; settle(); snap("${k + 1}-$tag-cast"); s.startRecording(); settle(); val r = act.top as RecordScreen; val hush = Shot.hush()
            fun step(x: RecordScreen.Step) = RecordScreen::class.java.getDeclaredMethod("to", RecordScreen.Step::class.java).apply { isAccessible = true }.invoke(r, x)
            val mine = r.part!!.role; val at = clip.roles[mine].cues[0].startMs + 900
            /** Rolls the film on this page and stops its clock at one moment. */
            fun film(mine: Int = r.part!!.role) { all().filterIsInstance<StageView>().forEach { if (k == 60) it.still(at, mine) else it.run(mine) { at } }; if (k == 70) until { reel() != null } }
            step(RecordScreen.Step.CARD); snap("${k + 2}-$tag-card", wait = 1500); step(RecordScreen.Step.WATCH); settle(300); r.follow(at); film(); snap("${k + 3}-$tag-watch", wait = 90)
            step(RecordScreen.Step.COUNT); var n = 0; while (r.step == RecordScreen.Step.COUNT && n++ < 200) settle(45)
            // Without the microphone, which has nothing to say here and would end the page
            RecordScreen::class.java.getDeclaredMethod("quiet").apply { isAccessible = true }.invoke(r); r.strip.film(Waves.of(act, clip).getOrNull(mine)); r.strip.mine = ::late; r.follow(at); film(); all().filterIsInstance<Meter>().forEach { it.level = .7f }; snap("${k + 4}-$tag-tape", wait = 0); hush.countDown()
            val f = s.state.films[0]; val cast = s.state.players.associateBy { it.id }; var c: Cinema? = null
            act.go(object : Screen(act) { override val color = C.INK; override fun content() = Cinema(this, clip, f, cast, who = { listOfNotNull(cast[it]) }) {}.also { c = it }.view; override val show get() = Show(Place.CINEMA, color, c?.dolls.orEmpty(), c?.calm == true) }); settle(); film(-1); c!!.wave(at, clip.roles.size); snap("${k + 5}-$tag-film"); c!!.storm(cast.keys.toList()); snap("${k + 5}-$tag-throws", wait = 90)
            c!!.full(true); val w = act.root.width; val h = act.root.height; film(-1); val turn = { act.root.run { all().forEach { it.forceLayout() }; measure(View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY)); layout(0, 0, h, w) } }; turn(); snap("${k + 6}-$tag-full", wait = 0); c!!.storm(cast.keys.toList(), turn); turn(); snap("${k + 6}-$tag-throws-full", wait = 0); act.root.layout(0, 0, w, h); act.home()
        }
    }
    private companion object { var n = 0 }
}
