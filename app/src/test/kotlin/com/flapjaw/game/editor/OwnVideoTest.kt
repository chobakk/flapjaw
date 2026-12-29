package com.flapjaw.game.editor

import android.Manifest
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.ScrollView
import android.widget.TextView
import com.flapjaw.game.*
import com.flapjaw.game.audio.RATE
import com.flapjaw.game.model.*
import com.flapjaw.game.scenes.SceneBook
import com.flapjaw.game.ui.*
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import org.robolectric.shadows.ShadowMediaMetadataRetriever
import org.robolectric.shadows.util.DataSource
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** From a video to a running game. The phone's codecs are played by [OwnVideo]'s four replaceable parts. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xhdpi")
class OwnVideoTest {
    private lateinit var act: MainActivity
    private val app get() = RuntimeEnvironment.getApplication()
    private val video = Uri.parse("content://gallery/7"); private val info = VideoInfo(600_000, 1920, 1080, 0, "video/avc", true)
    private val real = Triple(OwnVideo.open, OwnVideo.scenes, OwnVideo.make)
    private val bed = OwnVideo.bed; private var beds = 0
    private var made = 0; private var searched = 0
    private fun talk(vararg v: Pair<Int, Int>) = v.map { Cue(it.first * 1000, it.second * 1000) }
    private val found = listOf(
        Scene(61_000, 103_000, 2, listOf(talk(2 to 6, 13 to 19, 30 to 34), talk(7 to 12, 20 to 28, 35 to 41)), 70_000, 0.9f),
        Scene(200_000, 268_000, 3, listOf(talk(1 to 9, 40 to 52), talk(10 to 22, 55 to 60), talk(24 to 38, 61 to 66)), 210_000, 0.7f),
        Scene(400_000, 425_000, 1, listOf(talk(3 to 9, 12 to 20)), 410_000, 0.4f))
    private val says = listOf(Triple(0, 1000, 4000), Triple(1, 5000, 8000), Triple(0, 9000, 12_000), Triple(1, 13_000, 17_500), Triple(2, 18_500, 23_000), Triple(0, 24_000, 28_000), Triple(2, 29_000, 32_000))

    @Before fun up() {
        ClipStore.canShow = { true }; org.robolectric.shadows.ShadowChoreographer.setPaused(true); shadowOf(app).grantPermissions(Manifest.permission.RECORD_AUDIO)
        OwnVideo.open = { _, u, _ -> u to info }; OwnVideo.scenes = { _, _, _, step -> searched++; Scout.half = false; for (k in 0..2) step(k, 1f); found }; OwnVideo.bed = { _, dir, _ -> beds++; File(dir, "bed.part").apply { writeText("bed $beds") } }
        OwnVideo.make = { act, _, _, part, name, step -> step(0.5f); made++; film(act, part.last - part.first, OwnVideo.title(name, ClipStore.videos(act).map { it.title })).also { ClipStore.setTry(act, it.id, true) } }
        val ds = DataSource.toDataSource(app, video)
        (found.map { it.stillMs } + (0..4).map { 60_000 * (2 * it + 1) }).forEachIndexed { i, t -> ShadowMediaMetadataRetriever.addFrame(ds, t * 1000L, photo(i)) }
    }
    @After fun down() { if (::act.isInitialized) act.home(); OwnVideo.open = real.first; OwnVideo.scenes = real.second; OwnVideo.make = real.third; OwnVideo.bed = bed; Scout.half = false; T.load(app, "en") }

    /** A moment of a drawn film stands in for a photo. */
    private fun photo(i: Int): Bitmap = Bitmap.createBitmap(640, 360, Bitmap.Config.ARGB_8888).also { b -> val s = SceneBook.scenes[i % SceneBook.scenes.size]; Canvas(b).apply { scale(0.8f, 0.8f); translate(0f, -90f); s.draw(this, s.clip.lengthMs / 3, FloatArray(s.clip.roles.size), -1) } }
    private fun film(act: MainActivity, ms: Int, title: String, heard: Heard = heardOf(36_000, says) { listOf(110f, 210f, 165f)[it] }): Clip {
        val id = newClipId(); val dir = File(ClipStore.root(act), id).apply { mkdirs(); File(this, "video.mp4").writeText("video") }
        for (n in listOf("mix.pcm", "voice.pcm")) Pcm.write(File(dir, n), ShortArray(RATE * 36) { ((it % 200) * 30).toShort() })
        heard.write(File(dir, "voices.bin")); val roles = Voices.roles(heard, 0, ms).ifEmpty { listOf(Role("Voice 1", "", C.PLAYERS[0], emptyList())) }; val d = OwnVideo.dress(Draft(roles = roles, lengthMs = ms), title)
        ClipStore.keepDraft(act, id, d); val c = ClipStore.save(act, id, d, File(dir, "bed.part").apply { writeText("bed") })
        val ds = DataSource.toDataSource(act, Uri.fromFile(File(c.dir, "video.mp4"))); d.roles.forEachIndexed { i, r -> r.cues.maxByOrNull { it.endMs - it.startMs }?.let { ShadowMediaMetadataRetriever.addFrame(ds, (it.startMs + it.endMs) / 2 * 1000L, photo(i + 3)) } }
        return c
    }
    private fun settle() = repeat(6) { Thread.sleep(25); ShadowLooper.idleMainLooper(45, TimeUnit.MILLISECONDS) }
    private fun views(v: View = act.root): List<View> = listOf(v) + if (v is ViewGroup) (0 until v.childCount).flatMap { views(v.getChildAt(it)) } else emptyList()
    private fun all(s: String) = views().filter { it.isShown && (it.contentDescription == s || (it as? TextView)?.text?.toString() == s) }
    private fun has(key: String, vararg a: Any) = all(T(key, *a)).isNotEmpty()
    private fun tap(s: String, i: Int = -1) { val a = all(s).filter { it.isClickable }; assertTrue("no '$s' among ${views().mapNotNull { (it as? TextView)?.text ?: it.contentDescription }}", a.isNotEmpty()); (if (i < 0) a.last() else a[i]).let { assertTrue(it.isEnabled); it.performClick() }; settle() }
    private fun until(what: String, ok: () -> Boolean) { repeat(300) { if (ok()) return settle(); Thread.sleep(30); ShadowLooper.idleMainLooper(45, TimeUnit.MILLISECONDS) }; fail("$what never came; on ${act.top}: ${views().mapNotNull { (it as? TextView)?.text }}") }
    private fun scenes() = until("scenes") { has("own.play_scene") }
    private fun pick(i: Int) { tap(T("own.play_scene"), i); until("people") { act.top is PeopleScreen } }
    private val bad = ArrayList<String>()
    private fun scroller(v: View): ScrollView? { var p = v.parent; while (p is View) { if (p is ScrollView) return p; p = p.parent }; return null }
    /** Pictures of the page, moved down as far as it goes, and the usual complaints. */
    private fun look(name: String) {
        settle(); Shot.save(act.root, "own-$name")
        for (v in views().filter { it.isShown }) { val what = "$name: ${(v as? TextView)?.text ?: v.contentDescription ?: v.javaClass.simpleName}"
            if (v is TextView && v.text.isNotEmpty() && v.layout != null && v !is EditText) (v.layout.height + v.compoundPaddingTop + v.compoundPaddingBottom).let { if (it > v.height + 2) bad += "$what needs $it, has ${v.height}" }
            if (v is ScrollView && v.height < 180) bad += "$what: only ${v.height / 2}dp to scroll in"
            if (v.hasOnClickListeners() && v.isClickable) { if (v.height < 88 || v.width < 88) bad += "$what is ${v.width}x${v.height}"
                val at = IntArray(2); v.getLocationInWindow(at); if (scroller(v) == null && at[1] + v.height > act.root.height + 2) bad += "$what is off the screen" }
        }
        val s = views().filterIsInstance<ScrollView>().firstOrNull { it.isShown && it.canScrollVertically(1) } ?: return
        var n = 2; while (s.canScrollVertically(1) && n < 9) { val was = s.scrollY; s.scrollTo(0, was + s.height - 60); if (s.scrollY == was) break; Shot.save(act.root, "own-$name-${n++}") }; s.scrollTo(0, 0)
    }

    private fun walk(tag: String) {
        look("$tag-home"); val gate = CountDownLatch(1); val quick = OwnVideo.scenes
        OwnVideo.scenes = { c, u, i, step -> step(0, 1f); step(1, 0.4f); gate.await(); step(1, 1f); quick(c, u, i, step) }
        act.go(FindScreen(act, video)); look("$tag-looking"); gate.countDown(); scenes()
        look("$tag-scenes"); tap(T("own.watch", 1) + ", " + listOf((act.top as FindScreen).length(42_000), T("own.people_n", 2)).joinToString(" · ")); look("$tag-preview"); tap(T("own.back"))
        val slow = CountDownLatch(1); val make = OwnVideo.make; OwnVideo.make = { a, u, i, p, n, step -> step(0.3f); slow.await(); make(a, u, i, p, n, step) }
        tap(T("own.play_scene"), 0); look("$tag-making"); slow.countDown(); until("people") { act.top is PeopleScreen }; look("$tag-people")
        tap(T("own.same"), 0); look("$tag-same"); tap(T("app.cancel")); tap(T("own.room")); look("$tag-room"); act.back(); settle()
        tap(T("own.other")); look("$tag-part"); act.back(); settle(); pick(0); tap(T("own.play")); look("$tag-lobby")
        assertTrue(act.top is LobbyScreen); act.session!!.addPlayer("Mira"); act.session!!.addPlayer("آرش"); settle(); val hush = Shot.hush()
        tap(T("lobby.start")); look("$tag-cast"); tap(T("cast.go")); val r = act.top as RecordScreen; tap(T("gate.go", act.session!!.state.player(r.part!!.playerId)!!.name)); look("$tag-role")
        tap(T("card.watch")); r.follow(0); views().filterIsInstance<StageView>().first().still(2500, r.part!!.role); look("$tag-watch"); hush.countDown(); act.home()
        act.go(ClipsScreen(act)); look("$tag-films"); act.home()
        OwnVideo.open = { _, _, _ -> throw NotVideo() }; act.go(FindScreen(act, video)); until("trouble") { has("own.trouble") }; look("$tag-trouble"); act.home()
        assertEquals(bad.joinToString("\n"), 0, bad.size)
    }
    private fun persian(): MainActivity { app.getSharedPreferences("flapjaw", 0).edit().putString("language", "fa").putBoolean("sound", false).commit(); return Shot.fresh() }
    @Test fun english() { act = Shot.app(); walk("en") }
    @Test fun farsi() { act = persian(); walk("fa") }
    @Test @Config(qualifiers = "w360dp-h568dp-xhdpi") fun smallFarsi() { act = persian(); walk("fa-small") }
    @Test @Config(qualifiers = "w360dp-h568dp-xhdpi") fun bigEnglish() { RuntimeEnvironment.setFontScale(1.5f); act = Shot.app(); walk("en-big") }
    @Test @Config(qualifiers = "w360dp-h568dp-xhdpi") fun biggestFarsi() { RuntimeEnvironment.setFontScale(2f); act = persian(); walk("fa-big") }

    @Test fun correctionsAreKeptAndPlayed() {
        act = Shot.app(); act.go(FindScreen(act, video)); scenes(); pick(1); assertTrue(act.top is PeopleScreen); assertEquals(1, made)
        fun film() = ClipStore.videos(act).single()
        assertEquals("Our film 1", film().title); assertEquals(listOf("Low voice", "High voice", "Voice 1"), film().roles.map { it.name })
        // Same scene again: not made twice, and the names stay
        views().filterIsInstance<EditText>().first().setText("Grandma"); act.onBackPressed(); until("the scenes") { act.top is FindScreen }; assertEquals("Grandma", film().roles[0].name); assertEquals(0, beds); pick(1); assertEquals(1, made); assertEquals("Grandma", views().filterIsInstance<EditText>().first().text.toString())
        tap("Same person as another", 0); tap("High voice"); tap("Undo"); tap("Same person as another", 0); tap("High voice")
        views().filterIsInstance<EditText>().let { it[0].setText("  "); it.last().setText("The wedding") }
        tap("Fewer people"); until("one person") { views().filterIsInstance<TalkStrip>().size == 1 }; assertEquals("the name stays", "Voice 2", views().filterIsInstance<EditText>().first().text.toString()); assertEquals(1, views().filterIsInstance<TalkStrip>().size); tap("More people"); until("two") { views().filterIsInstance<TalkStrip>().size == 2 }; assertEquals(2, views().filterIsInstance<TalkStrip>().size)
        tap("Play now"); until("the lobby") { act.top is LobbyScreen }; val c = film(); assertEquals("The wedding", c.title); assertEquals(2, c.roles.size); assertEquals(Rules(rounds = 1, clipIds = listOf(c.id)), act.session!!.state.rules); assertTrue(ClipStore.all(act).any { it.id == c.id })
        act.session!!.addPlayer("Mira"); settle(); tap("Start"); assertEquals(listOf(c.id), act.session!!.state.films.map { it.clipId }); act.home()
    }

    @Test fun pickedFromTheRulesOfARunningGame() {
        act = Shot.app(); tap("Play on this phone"); act.session!!.addPlayer("Mira"); act.go(RulesScreen((act.top as LobbyScreen).g)); settle(); tap("Your own video")
        val ask = shadowOf(act).nextStartedActivityForResult; assertEquals("video/*", ask.intent.type); shadowOf(act).receiveResult(ask.intent, android.app.Activity.RESULT_OK, Intent().setData(video)); scenes()
        pick(0); assertFalse(has("own.room")); tap("Use it in this game"); until("the lobby") { act.top is LobbyScreen }; assertEquals(ClipStore.videos(act).map { it.id }, act.session!!.state.rules.clipIds); assertEquals(1, act.session!!.state.players.size); act.go(RulesScreen((act.top as LobbyScreen).g)); look("rules"); act.home()
    }

    @Test fun nothingFoundNothingHeard() {
        OwnVideo.scenes = { _, _, _, _ -> throw OutOfMemoryError() }; OwnVideo.make = { a, _, _, p, n, _ -> film(a, p.last - p.first, OwnVideo.title(n, emptyList()), Heard(ByteArray(0), ShortArray(0), IntArray(0), IntArray(0), IntArray(0), emptyArray(), FloatArray(0))) }
        act = Shot.app(); act.go(FindScreen(act, video)); scenes(); assertEquals("still something to choose from", 4, all("Play this scene").size); look("plain"); pick(0)
        assertTrue(has("own.silent")); look("silent"); tap("More people"); until("three") { views().filterIsInstance<TalkStrip>().size == 3 }; assertEquals(3, views().filterIsInstance<TalkStrip>().size); tap("Play now"); until("the lobby") { act.top is LobbyScreen }; val c = ClipStore.videos(act).single(); assertTrue(c.roles.all { it.cues.isNotEmpty() }); act.home()
    }

    @Test fun stopsAndFails() {
        act = Shot.app(); val gate = CountDownLatch(1); var end: Throwable? = null
        OwnVideo.scenes = { _, _, _, step -> try { gate.await(); step(2, 0.5f); found } catch (e: Throwable) { end = e; throw e } }
        act.go(FindScreen(act, video)); settle(); tap("Cancel"); assertTrue(act.top is HomeScreen); gate.countDown(); until("the end") { end != null }; assertTrue(end is Cancelled); assertTrue(act.top is HomeScreen)
        // Android takes the decoders away in the background: once more, and only then a message
        var tries = 0; val wait = CountDownLatch(1); OwnVideo.scenes = { _, _, _, _ -> found }; OwnVideo.make = { _, _, _, _, _, _ -> tries++; if (tries == 1) wait.await(); throw TooBig() }
        act.go(FindScreen(act, video)); scenes(); tap("Play this scene", 0); act.top!!.paused(); wait.countDown(); until("the message") { has("editor.too_big") }; assertEquals(2, tries); assertTrue(has("editor.too_big")); tap("Back to the scenes"); assertEquals(3, all("Play this scene").size); assertEquals(0, ClipStore.videos(act).size)
        OwnVideo.open = { _, _, _ -> throw SecurityException() }; act.replace(FindScreen(act, video)); until("the message") { has("own.gone") }
    }

    @Test fun sharedFromTheGalleryAndBackAfterBeingClosed() {
        val send = Intent(Intent.ACTION_SEND).setType("video/mp4").putExtra(Intent.EXTRA_STREAM, video)
        assertTrue(app.packageManager.queryIntentActivities(Intent(send).setPackage(app.packageName).addCategory(Intent.CATEGORY_DEFAULT), 0).isNotEmpty())
        Shot.english(); val c = Shot.build(send).setup(); act = c.get(); scenes(); assertTrue(act.top is FindScreen); val b = Bundle(); c.saveInstanceState(b); assertEquals("$video", b.getString("video"))
        pick(0); views().filterIsInstance<EditText>().first().setText("Grandma"); c.pause().saveInstanceState(b).stop().destroy()
        act = Shot.build(send).create(b).start().resume().visible().get(); settle(); assertTrue(act.top is PeopleScreen); assertEquals("Grandma", views().filterIsInstance<EditText>().first().text.toString()); act.onBackPressed(); until("the first page") { act.top is HomeScreen }; assertEquals("Grandma", ClipStore.videos(act).single().roles[0].name)
        for (i in listOf(Intent(send).putExtra(Intent.EXTRA_STREAM, Uri.parse("file:///data/data/com.flapjaw.game/x")), Intent(Intent.ACTION_SEND).setType("video/mp4"))) { act = Shot.build(i).setup().get(); assertTrue(act.top is HomeScreen) }
        act = Shot.build(Intent(Intent.ACTION_VIEW).setDataAndType(video, "video/mp4")).setup().get(); assertTrue(act.top is FindScreen)
    }

    @Test fun anotherSceneOfTheSameVideo() {
        act = Shot.app(); act.go(FindScreen(act, video)); scenes(); pick(0); tap("Play now"); until("the lobby") { act.top is LobbyScreen }
        act.session!!.addPlayer("Mira"); act.home(); settle(); tap("Your own video"); look("more"); act.onBackPressed(); settle(); assertTrue(act.top is HomeScreen && !has("own.more")); tap("Your own video"); tap("Another scene from this video"); scenes(); assertEquals(1, searched)
        // Closed by Android: from the note, not from memory
        val b = Bundle(); act.top.let { (it as FindScreen).keep(b) }; val note = OwnVideo.last(act)!!.write(); val l = Look.read(note); assertEquals(note, l.write()); assertEquals(found.map { it.talk }, l.scenes.map { it.talk }); assertEquals(video, l.picked)
        act = Shot.build().create(b).start().resume().visible().get(); scenes(); assertEquals(1, searched)
        // A new start of the game forgets it: Android may have too
        act = Shot.app(); tap("Your own video"); assertNotNull(shadowOf(act).nextStartedActivityForResult)
    }

    @Test fun scenesOnlyTriedDontStay() {
        act = Shot.app(); act.go(FindScreen(act, video)); scenes(); pick(0); act.onBackPressed(); settle(); pick(1); assertEquals(2, ClipStore.videos(act).size); assertTrue("not for ordinary games", ClipStore.all(act).none { it.dir != null })
        views().filterIsInstance<EditText>().first().setText("Grandma"); act.onBackPressed(); until("the scenes") { act.top is FindScreen }; act.onBackPressed(); until("only the changed one") { ClipStore.videos(act).size == 1 }
        val c = ClipStore.videos(act).single(); assertEquals("Grandma", c.roles[0].name); assertTrue(ClipStore.all(act).any { it.id == c.id })
        // Pushed away by a video from another app: kept as a draft, not lost
        act.go(FindScreen(act, video)); scenes(); pick(2); views().filterIsInstance<EditText>().first().setText("Uncle"); act.home(); until("the draft") { ClipStore.videos(act).any { ClipStore.draft(act, it.id)!!.roles[0].name == "Uncle" } }
    }

    @Test fun oldVoicesCanBeSilenced() {
        act = Shot.app(); act.go(FindScreen(act, video)); scenes(); pick(0); val box = views().filterIsInstance<android.widget.CheckBox>().single(); assertFalse(box.isChecked); box.performClick(); act.onBackPressed(); until("the scenes") { act.top is FindScreen }
        val c = ClipStore.videos(act).single(); assertTrue(ClipStore.saved(act, c.id)!!.hush); assertEquals("bed 1", File(c.dir, "bed.m4a").readText())
    }

    @Test fun nobodyHasToWait() {
        act = Shot.app(); val gate = CountDownLatch(1); val quick = OwnVideo.scenes; OwnVideo.scenes = { c, u, i, step -> step(1, 0.2f); if (searched == 0) { searched++; gate.await() }; quick(c, u, i, step) }
        act.go(FindScreen(act, video)); until("a way out") { has("own.part") }; assertFalse(has("own.enough")); ShadowLooper.idleMainLooper(31, TimeUnit.SECONDS); look("waiting"); tap("Show what you have"); assertTrue(Scout.hurry); Scout.hurry = false
        act.onBackPressed(); settle(); assertTrue(has("own.stop_ask")); act.onBackPressed(); settle(); assertTrue(act.top is FindScreen)
        tap("Choose a part myself"); assertTrue(act.top is PartScreen); gate.countDown(); tap(T("editor.use_part")); until("people") { act.top is PeopleScreen }; act.onBackPressed(); scenes(); assertEquals(1, made)
    }

    @Test fun decodersTakenAwayWhileSearching() {
        act = Shot.app(); val quick = OwnVideo.scenes; val gate = CountDownLatch(1); OwnVideo.scenes = { c, u, i, step -> if (searched == 0) gate.await(); quick(c, u, i, step).also { Scout.half = searched < 3 } }
        act.go(FindScreen(act, video)); until("the search") { has("own.part") }; act.top!!.paused(); gate.countDown(); scenes(); assertEquals("once more by itself", 2, searched); assertTrue(has("own.half")); look("half"); tap("Look again"); until("again") { searched == 3 }; scenes(); assertFalse(has("own.half"))
    }

    @Test fun videosFromTheCloud() {
        val far = ArrayList<Long>(); val full = { ByteArray(300_000).inputStream() }; val f = MediaKit.fetch(app, full) { far += it }
        assertEquals(300_000L, f.length()); assertEquals(listOf(f), MediaKit.copies(app)); assertEquals(0L, far[0]); assertTrue(far.last() > 200_000 && far == far.sorted())
        // Another one that was cancelled only ever takes its own copy away
        assertThrows(NotFetched::class.java) { MediaKit.fetch(app, { ByteArray(0).inputStream() }) {} }; assertThrows(Cancelled::class.java) { MediaKit.fetch(app, full) { if (it > 0) throw Cancelled() } }
        assertThrows(NotFetched::class.java) { MediaKit.fetch(app, { object : java.io.InputStream() { var n = 0; override fun read() = if (n++ < 99_999) 1 else throw java.io.IOException("the line is dead") } }) {} }; assertEquals(listOf(f), MediaKit.copies(app)); assertEquals(300_000L, f.length())
        val gate = CountDownLatch(1); OwnVideo.open = { _, _, step -> step(5L shl 20); gate.await(); throw NotFetched() }; act = Shot.app(); act.go(FindScreen(act, video)); until("the copy") { all("5 MB so far. A large video can take a while.").isNotEmpty() }; assertTrue(has("own.step_fetch")); look("fetching"); gate.countDown(); until("the message") { has("own.not_fetched") }
    }

    @Test fun names() {
        T.load(app, "en")
        for (s in listOf("VID_20240101_120000.mp4", "VID-20240101-WA0003.mp4", "PXL_20231201_101112123.mp4", "WhatsApp Video 2024-05-01 at 10.22.33.mp4", "1000012345.mp4", "8f14e45fceea167a5a36.mp4", "Screen_Recording_2024.mp4", "video.mp4", "dQwXcZtabcdefghijk.mp4", "")) assertEquals(s, "Our film 1", OwnVideo.title(s, emptyList()))
        assertEquals("Our film 2", OwnVideo.title("", listOf("Our film 1"))); assertEquals("Grandma's birthday 2023", OwnVideo.title("Grandma's_birthday_2023.mp4", emptyList())); assertEquals("عروسی علی 2", OwnVideo.title("عروسی_علی.mp4", listOf("عروسی علی")))
        assertTrue(OwnVideo.title("a very long name ".repeat(9), emptyList()).length <= TITLE_LEN)
        fun role(n: String, c: Int, vararg q: Pair<Int, Int>) = Role(n, "", C.PLAYERS[c], talk(*q))
        val old = listOf(role("Grandma", 0, 0 to 5, 9 to 12), role("Voice 1", 1, 6 to 8))
        val new = listOf(role("Voice 1", 0, 6 to 8), role("Voice 2", 1, 9 to 12), role("Voice 3", 2, 0 to 5)).namedLike(old); assertEquals(listOf("Voice 1", "Voice 2", "Grandma"), new.map { it.name }); assertEquals(3, new.map { it.color }.toSet().size); assertEquals(C.PLAYERS[0], new[2].color)
        assertEquals(listOf("Grandma"), listOf(role("Voice 1", 0, 0 to 12)).namedLike(old).map { it.name })
        for (ms in listOf(3000, 20_000, 90_000, 90_001, 7_200_000)) OwnVideo.plain(ms).let { l -> assertTrue(l.isNotEmpty()); for (s in l) assertTrue(s.fromMs >= 0 && s.toMs <= ms && s.toMs - s.fromMs in MIN_PART_MS..MAX_CLIP_MS) }
        for (n in 1..MAX_ROLES) for (ms in listOf(3000, MAX_CLIP_MS)) OwnVideo.turns(ms, n).let { r -> assertEquals(n, r.size); for (x in r) { assertTrue(x.cues.isNotEmpty()); assertEquals(x.cues, tidy(x.cues, ms)) } }
    }
}
