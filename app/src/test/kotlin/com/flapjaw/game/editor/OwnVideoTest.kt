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
import com.flapjaw.game.editor.Fake.film
import com.flapjaw.game.editor.Fake.found
import com.flapjaw.game.editor.Fake.talk
import com.flapjaw.game.editor.Fake.video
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
    private var beds = 0
    private var made = 0; private var searched = 0

    @Before fun up() {
        ClipStore.canShow = { true }; org.robolectric.shadows.ShadowChoreographer.setPaused(true); shadowOf(app).grantPermissions(Manifest.permission.RECORD_AUDIO); Fake.on()
        val scenes = OwnVideo.scenes; val make = OwnVideo.make; val bed = OwnVideo.bed
        OwnVideo.scenes = { c, u, i, step -> searched++; scenes(c, u, i, step) }; OwnVideo.make = { a, u, i, part, name, step -> step(0.5f); made++; make(a, u, i, part, name, step) }; OwnVideo.bed = { c, dir, d -> beds++; bed(c, dir, d).apply { writeText("bed $beds") } }
    }
    @After fun down() { if (::act.isInitialized) act.home(); Making.stop(app); Fake.off(); T.load(app, "en") }

    private fun settle() = repeat(6) { Thread.sleep(25); ShadowLooper.idleMainLooper(45, TimeUnit.MILLISECONDS) }
    private fun views(v: View = act.root): List<View> = listOf(v) + if (v is ViewGroup) (0 until v.childCount).flatMap { views(v.getChildAt(it)) } else emptyList()
    private fun all(s: String) = views().filter { it.isShown && (it.contentDescription == s || (it as? TextView)?.text?.toString() == s) }
    private fun has(key: String, vararg a: Any) = all(T(key, *a)).isNotEmpty()
    private fun tap(s: String, i: Int = -1) { val a = all(s).filter { it.isClickable }; assertTrue("no '$s' among ${views().mapNotNull { (it as? TextView)?.text ?: it.contentDescription }}", a.isNotEmpty()); (if (i < 0) a.last() else a[i]).let { assertTrue(it.isEnabled); it.performClick() }; settle() }
    private fun until(what: String, ok: () -> Boolean) { repeat(300) { if (ok()) return settle(); Thread.sleep(30); ShadowLooper.idleMainLooper(45, TimeUnit.MILLISECONDS) }; fail("$what never came; on ${act.top}: ${views().mapNotNull { (it as? TextView)?.text }}") }
    private fun tracks() = views().filterIsInstance<Tracks>().single()
    private fun people() = tracks().let { t -> Tracks::class.java.getDeclaredField("edit").apply { isAccessible = true }.get(t) as Editing }.now.roles.size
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
        act.go(ClipsScreen(act)); look("$tag-films"); act.home(); act.go(PeopleScreen(act, ClipStore.videos(act)[0].id)); settle(); tracks().performAccessibilityAction(0x7F0F0001, null); look("$tag-window"); act.home()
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
        tap(T("own.same"), 0); tap("High voice"); tap("Undo"); tap(T("own.same"), 0); tap("High voice")
        views().filterIsInstance<EditText>().let { it[0].setText("  "); it.last().setText("The wedding") }
        tap("Fewer people"); until("one person") { people() == 1 }; assertEquals("the name stays", "Voice 2", views().filterIsInstance<EditText>().first().text.toString()); assertEquals(1, people()); tap("More people"); until("two") { people() == 2 }; assertEquals(2, people())
        tap("Play now"); until("the lobby") { act.top is LobbyScreen }; val c = film(); assertEquals("The wedding", c.title); assertEquals(2, c.roles.size); assertEquals(Rules(rounds = 1, clipIds = listOf(c.id)), act.session!!.state.rules); assertTrue(ClipStore.all(act).any { it.id == c.id })
        act.session!!.addPlayer("Mira"); settle(); tap("Start"); assertEquals(listOf(c.id), act.session!!.state.films.map { it.clipId }); act.home()
    }

    @Test fun pickedFromTheRulesOfARunningGame() {
        act = Shot.app(); tap("Play on this phone"); act.session!!.addPlayer("Mira"); act.go(RulesScreen((act.top as LobbyScreen).g)); settle(); tap("Your own video")
        val ask = shadowOf(act).nextStartedActivityForResult; assertEquals("video/*", ask.intent.type); shadowOf(act).receiveResult(ask.intent, android.app.Activity.RESULT_OK, Intent().setData(video)); scenes()
        pick(0); assertFalse(has("own.room")); tap("Use it in this game"); until("the lobby") { act.top is LobbyScreen }; assertEquals(ClipStore.videos(act).map { it.id }, act.session!!.state.rules.clipIds); assertEquals(1, act.session!!.state.players.size); act.go(RulesScreen((act.top as LobbyScreen).g)); look("rules"); act.home()
    }

    @Test fun nothingFoundNothingHeard() {
        OwnVideo.scenes = { _, _, _, _ -> throw OutOfMemoryError() }; OwnVideo.make = { a, _, _, p, n, _ -> film(a, p.last - p.first, OwnVideo.title(n, emptyList()), castOf(emptyList())) }
        act = Shot.app(); act.go(FindScreen(act, video)); scenes(); assertEquals("still something to choose from", 4, all("Play this scene").size); look("plain"); pick(0)
        assertTrue(has("own.silent")); look("silent"); tap("More people"); until("three") { people() == 3 }; assertEquals(3, people()); tap("Play now"); until("the lobby") { act.top is LobbyScreen }; val c = ClipStore.videos(act).single(); assertTrue(c.roles.all { it.cues.isNotEmpty() }); act.home()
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
        act.session!!.addPlayer("Mira"); act.home(); settle(); tap("Your own video"); look("more"); act.onBackPressed(); settle(); assertTrue(act.top is HomeScreen); tap("Your own video"); tap("Another scene from this video"); scenes(); assertEquals(1, searched)
        // Closed by Android: from the note, not from memory
        val b = Bundle(); act.top.let { (it as FindScreen).keep(b) }; val note = OwnVideo.last(act)!!.write(); val l = Look.read(note); assertEquals(note, l.write()); assertEquals(found.map { it.talk }, l.scenes.map { it.talk }); assertEquals(video, l.picked)
        act = Shot.build().create(b).start().resume().visible().get(); scenes(); assertEquals(1, searched)
        // A new start of the game forgets it: Android may have too
        act = Shot.app(); tap("Your own video"); assertNotNull(shadowOf(act).nextStartedActivityForResult)
    }

    private fun films() = ClipStore.videos(act).map { it.roles[0].name }
    private fun rename(n: String) = views().filterIsInstance<EditText>().first().setText(n)

    /** A film that was made stays, with its edits, whatever way the player goes. */
    @Test fun filmsStay() {
        // Back, then another scene of the same video, then out
        act = Shot.app(); act.go(FindScreen(act, video)); scenes(); pick(0); act.onBackPressed(); settle(); assertEquals(T("own.kept"), Shot.toast(act)); pick(1); rename("Grandma"); act.onBackPressed(); until("the scenes") { act.top is FindScreen }; act.onBackPressed(); settle()
        assertTrue(act.top is HomeScreen); assertEquals(setOf("Low voice", "Grandma"), films().toSet()); assertEquals("in every game's choice", 2, ClipStore.all(act).count { it.dir != null })
        // Pushed away by a video from another app
        act.go(FindScreen(act, video)); scenes(); pick(2); rename("Uncle"); act.home(); until("the edit") { "Uncle" in films() }
        // Said so, and shown
        act.go(FindScreen(act, video)); scenes(); pick(0); rename("Aunt"); tap(T("own.done")); until("the films") { act.top is ClipsScreen }; assertTrue(has("own.kept_here")); look("kept"); assertEquals("Aunt", films()[0]); act.onBackPressed(); assertTrue(act.top is HomeScreen)
        // A crash or an empty battery while editing: nobody said good-bye
        fun changed() = ClipStore.root(act).listFiles()!!.filter { File(it, "draft.json").exists() }
        act.go(PeopleScreen(act, ClipStore.videos(act)[0].id)); settle(); rename("Crash"); ShadowLooper.idleMainLooper(KEEP_MS, TimeUnit.MILLISECONDS); assertEquals(1, changed().size); assertTrue("Aunt" in films())
        // The whole game is gone then, with what it knew
        ClipStore::class.java.getDeclaredField("opened").apply { isAccessible = true }.get(ClipStore).let { (it as MutableList<*>).clear() }
        act = Shot.app(); until("the edit") { "Crash" in films() && changed().isEmpty() }; assertEquals(4, films().size)
        // The home button, then the game is swept away, and the film opened from the list
        val c = ClipStore.videos(act)[0]; ClipStore.keepDraft(act, c.id, ClipStore.saved(act, c.id)!!.withRole(0) { it.copy(name = "Asleep") }); act.go(ClipScreen(act, c.id)); until("the edit") { "Asleep" in films() && has("own.play_film") }; assertEquals("the same film", 4, films().size)
        // Undone is undone
        act.go(PeopleScreen(act, c.id)); settle(); rename("No"); act.top!!.paused(); assertEquals(1, changed().size); tap(T("editor.undo")); act.top!!.paused(); assertEquals(0, changed().size); act.onBackPressed(); settle(); assertTrue("Asleep" in films())
        // Only the player deletes, and is asked
        act.home(); tap(T("own.title")); assertTrue(act.top is ClipsScreen); assertTrue(has("own.new")); look("mine"); val gone = ClipStore.videos(act)[0]; val bin = T("editor.delete") + ", " + gone.title
        tap(bin); tap(T("app.cancel")); assertEquals(4, films().size); tap(bin); tap(T("editor.delete")); assertEquals(3, films().size); assertFalse(gone.dir!!.exists())
    }

    /** Edits left behind are saved in the background, but never under the hands of a page or a game that has the film. */
    @Test fun nothingChangesUnderAnOpenFilm() {
        act = Shot.app(); val c = film(act, 36_000, "Ours"); val quick = OwnVideo.bed; var gate = CountDownLatch(1); var at = CountDownLatch(1); OwnVideo.bed = { x, dir, d -> at.countDown(); gate.await(); quick(x, dir, d) }
        fun left(n: String) = ClipStore.saved(app, ClipStore.latest(c.id))!!.let { d -> ClipStore.keepDraft(app, ClipStore.latest(c.id), d.copy(hush = !d.hush).withRole(0) { it.copy(name = n) }) }
        left("Killed"); var end = kotlin.concurrent.thread { runCatching { OwnVideo.settle(app, c.id) } }; at.await(); act.go(PeopleScreen(act, c.id)); settle(); assertEquals("Killed", views().filterIsInstance<EditText>().first().text.toString()); rename("Mine")
        gate.countDown(); end.join(); assertEquals(c.id, (act.top as PeopleScreen).id); assertTrue(File(c.dir, "clip.json").exists()); act.onBackPressed(); until("the first page") { act.top is HomeScreen }; assertEquals(listOf("Mine"), films()); assertFalse(File(ClipStore.videos(act)[0].dir, "bed.part").exists())
        // A game with this film begins meanwhile
        left("Later"); val id = ClipStore.latest(c.id); gate = CountDownLatch(1); at = CountDownLatch(1); end = kotlin.concurrent.thread { runCatching { OwnVideo.settle(app, id) } }; at.await(); OwnVideo.play(act, c.id); settle(); gate.countDown(); end.join()
        assertEquals(listOf(id), act.session!!.state.rules.clipIds); assertNotNull(ClipStore.get(act, id)); act.home(); assertNull(act.session); assertEquals("Later", OwnVideo.settle(app, id)!!.roles[0].name); assertEquals("asked with its old id", "Later", OwnVideo.settle(app, c.id)!!.roles[0].name)
        // Cards drawn before that still mean the same film
        act.go(ClipsScreen(act)); settle(); left("Newest"); OwnVideo.settle(app, c.id); tap(T("editor.edit") + ", Ours"); assertTrue(act.top is PeopleScreen); act.onBackPressed(); settle()
    }

    @Test fun aFilmOfTheRunningGameIsEdited() {
        act = Shot.app(); val c = film(act, 36_000, "Ours"); OwnVideo.play(act, c.id); settle(); act.go(PeopleScreen(act, c.id)); settle(); rename("Grandma"); tap(T("own.done")); until("the lobby") { act.top is LobbyScreen }
        val now = ClipStore.videos(act).single(); assertNotEquals(c.id, now.id); assertEquals(listOf(now.id), act.session!!.state.rules.clipIds); assertEquals("Grandma", now.roles[0].name)
        act.go(EditorScreen(act, now.id)); settle(); tap(T("editor.story")); views().filterIsInstance<EditText>().first().setText("New name"); tap(T("editor.save")); until("the page to use it") { act.top is PeopleScreen }; assertEquals(ClipStore.videos(act).map { it.id }, act.session!!.state.rules.clipIds); act.home()
    }

    /** No room even for the draft: said so before anything is lost, the film stays as it was, and nobody is locked in. */
    @Test fun aFullPhone() {
        act = Shot.app(); val c = film(act, 36_000, "Ours"); for (n in listOf("draft.json.part", "clip.json.new.part")) File(c.dir, n).mkdirs()
        for (page in listOf({ PeopleScreen(act, c.id) }, { EditorScreen(act, c.id) })) {
            act.go(page()); settle(); if (act.top is EditorScreen) tap(T("editor.voices")); rename("Lost"); act.onBackPressed(); until("the question") { has("own.lose_ask") }; look("full"); tap(T("app.cancel")); assertFalse(act.top is HomeScreen); assertEquals("Lost", views().filterIsInstance<EditText>().first().text.toString())
            act.onBackPressed(); until("the question") { has("own.lose_ask") }; tap(T("own.lose_yes")); assertTrue(act.top is HomeScreen); assertEquals(listOf("Low voice"), films())
        }
        // Room again
        for (n in listOf("draft.json.part", "clip.json.new.part")) File(c.dir, n).delete(); act.go(PeopleScreen(act, c.id)); settle(); rename("Kept"); act.onBackPressed(); until("the first page") { act.top is HomeScreen }; assertEquals(listOf("Kept"), films())
    }

    /** From a friend: without the sound from before, so only its windows and words can change. */
    @Test fun aFilmFromAFriend() {
        act = Shot.app(); val c = film(act, 36_000, "Theirs"); for (n in listOf("mix.pcm", "voice.pcm", "voices.bin")) File(c.dir, n).delete(); val sound = File(c.dir, "bed.m4a").readText()
        act.go(ClipsScreen(act)); settle(); tap(T("editor.edit") + ", Theirs"); assertTrue(act.top is EditorScreen); tracks().performAccessibilityAction(0x7F0F0001, null); act.home(); act.go(ClipScreen(act, c.id)); until("the edit") { ClipStore.edited(act, ClipStore.latest(c.id)).not() && has("own.play_film") }
        val now = ClipStore.videos(act).single(); assertEquals(3, now.roles[1].cues.size); assertEquals(sound, File(now.dir, "bed.m4a").readText()); assertEquals(0, beds)
    }

    /** Films of older versions: marked as tries, and with their sound as large as can be. */
    @Test fun oldFilmsStayAndShrink() {
        val c = film(app, 36_000, "Old"); val f = File(c.dir, "mix.pcm"); File(c.dir, "try").createNewFile(); val x = ShortArray(RATE * 36) { (9000 * Math.sin(it / 50.0)).toInt().toShort() }; Pcm.write(f, x); val was = ClipStore.bytes(c)
        act = Shot.app(); until("less of it") { ClipStore.bytes(c) < was / 2 }; assertTrue(ClipStore.all(act).any { it.id == c.id }); assertEquals(x.size, Pcm.read(f).size)
        act.go(PeopleScreen(act, c.id)); until("the sound") { tracks().peaks != null }; assertEquals(3, people()); assertTrue(tracks().peaks!!.any { it > 0.1f })
        assertEquals(listOf("Today", "Yesterday", "3 days ago"), listOf(0, 1, 3).map { age(System.currentTimeMillis() - it * 86_400_000L) })
    }

    @Test fun theFilmGoesOnWithoutItsPage() {
        act = Shot.app(); val notes = app.getSystemService(android.app.NotificationManager::class.java)!!; val make = OwnVideo.make; var gate = CountDownLatch(1); var asked = emptyList<Any>()
        OwnVideo.make = { a, u, i, p, n, step -> asked = listOf(u, p, n); step(0.3f); gate.await(); step(0.5f); make(a, u, i, p, n, step) }
        fun title() = notes.activeNotifications.map { it.notification.extras.getCharSequence("android.title").toString() }
        act.go(FindScreen(act, video)); scenes(); tap(T("own.play_scene"), 0); assertEquals(MakingService::class.java.name, shadowOf(app).nextStartedService.component!!.className)
        act.onBackPressed(); settle(); assertTrue(act.top is HomeScreen); assertEquals(T("own.goes_on"), Shot.toast(act)); assertNotNull(Making.now)
        // Pressing the button again leads to it, and Back away from it once more
        tap(T("own.title")); assertTrue(has("own.make_hush") || has("own.make_who") || has("own.making")); act.onBackPressed(); settle()
        // Android ended the game: the note is all that is left
        val f = File(app.filesDir, "making.json"); val note = f.readText(); val was = asked; Making.stop(app); assertFalse(f.exists()); gate.countDown(); until("the end") { ClipStore.unfinished(app).isEmpty() }; assertEquals(0, ClipStore.videos(app).size)
        gate = CountDownLatch(1); asked = emptyList(); f.writeText(note); Making.resume(app); until("the same again") { asked == was }; gate.countDown(); until("the film") { Making.now == null }
        val c = ClipStore.videos(app).single(); assertTrue("one to keep", ClipStore.all(app).any { it.id == c.id }); assertEquals(listOf(T("own.ready")), title()); assertFalse(f.exists()); assertTrue(act.top is HomeScreen)
        // Tapping the note opens it; one that can't be read is forgotten
        val i = shadowOf(notes.activeNotifications.single().notification.contentIntent).savedIntent; act = Shot.build(i).setup().get(); settle(); assertEquals(c.id, (act.top as PeopleScreen).id); assertEquals(emptyList<String>(), title())
        f.writeText("junk"); Making.resume(app); assertNull(Making.now); assertFalse(f.exists())
    }

    /** Lets the film being made wait until the gate opens. */
    private fun slowly() = CountDownLatch(1).also { gate -> val make = OwnVideo.make; OwnVideo.make = { a, u, i, p, n, step -> step(0.3f); gate.await(); make(a, u, i, p, n, step) } }
    private fun failed() = app.getSystemService(android.app.NotificationManager::class.java)!!.activeNotifications.any { it.notification.extras.getCharSequence("android.title").toString() == T("own.trouble") }

    @Test fun finishedWhileTheScreenIsOff() {
        val gate = slowly(); val c = Shot.build().setup(); act = c.get(); act.go(FindScreen(act, video)); scenes(); tap(T("own.play_scene"), 0); val b = Bundle()
        c.pause().stop().saveInstanceState(b); gate.countDown(); until("the end") { Making.now == null }
        val id = ClipStore.videos(app).single().id; assertFalse("nobody saw it, so it stays", ClipStore.isTry(app, id)); assertEquals("there when the screen is on again", id, (act.top as PeopleScreen).id)
        // Android ended the game after that: the film, not another search
        act = Shot.build().create(b).start().resume().visible().get(); settle(); assertEquals(id, (act.top as PeopleScreen).id); assertEquals(1, searched)
    }
    @Test fun failsWhileTheScreenIsOff() {
        val gate = CountDownLatch(1); OwnVideo.make = { _, _, _, _, _, _ -> gate.await(); throw NoRoom() }; val c = Shot.build().setup(); act = c.get(); act.go(FindScreen(act, video)); scenes(); tap(T("own.play_scene"), 0)
        c.pause(); Making.now!!.away = false; gate.countDown(); until("the end") { Making.now == null }; assertTrue(failed()); assertTrue(has("editor.no_room"))
    }

    @Test fun theCopyStaysAsLongAsItIsNeeded() {
        act = Shot.app(); val copy = MediaKit.fetch(app, { ByteArray(300_000).inputStream() }) {}; val open = OwnVideo.open; OwnVideo.open = { a, u, s -> Uri.fromFile(copy) to open(a, u, s).second }
        val search = CountDownLatch(1); OwnVideo.scenes = { _, _, _, step -> step(1, 0.2f); search.await(); step(1, 1f); found }; val gate = slowly()
        act.go(FindScreen(act, video)); until("a way out") { has("own.part") }; tap(T("own.part")); tap(T("editor.use_part")); until("making") { Making.now != null }
        act.onBackPressed(); settle(); assertTrue(act.top is HomeScreen); assertTrue(copy.exists()); assertEquals(Uri.fromFile(copy), Making.now!!.uri); search.countDown(); gate.countDown(); until("the end") { Making.now == null }
    }

    @Test fun theServiceIsAskedForAgain() {
        act = Shot.app(); val gate = slowly(); act.go(FindScreen(act, video)); scenes(); tap(T("own.play_scene"), 0); while (shadowOf(app).nextStartedService != null) {}
        act = Shot.fresh(); settle(); assertEquals(MakingService::class.java.name, shadowOf(app).nextStartedService?.component?.className); gate.countDown(); until("the end") { Making.now == null }
        act = Shot.fresh(); settle(); assertNull("nothing to do", shadowOf(app).nextStartedService)
    }

    @Test fun aSecondVideoWaitsForTheFirst() {
        act = Shot.app(); val gate = slowly(); val other = Uri.parse("content://other/2"); act.go(FindScreen(act, video)); scenes(); tap(T("own.play_scene"), 0); assertTrue(all(T("own.left_unknown") + " " + T("own.wait2")).isNotEmpty()); act.home()
        act.go(FindScreen(act, other)); settle(); assertTrue(all(T("own.left_unknown") + " " + T("own.first")).isNotEmpty()); look("second"); assertEquals(bad.joinToString("\n"), 0, bad.size)
        tap(T("app.cancel")); assertTrue(act.top is HomeScreen); assertEquals("only the second is called off", video, Making.now?.picked)
        act.go(FindScreen(act, other)); settle(); gate.countDown(); until("the first film") { act.top is PeopleScreen }; val n = searched; act.onBackPressed(); scenes(); assertEquals("then the second has its turn", n + 1, searched)
    }

    /** [Importer] with its first steps done already, as after Android ended the game. */
    @Test fun goesOnFromWhatIsThere() {
        T.load(app, "en")
        val uri = Uri.parse("content://x/1"); val says = listOf(Triple(0, 500, 4000), Triple(1, 4500, 8500)); fun dir(name: String) = File(ClipStore.root(app), name).apply { mkdirs(); File(this, "job").writeText("$uri 0 9000") }
        fun run(name: String, tries: Int, heard: Boolean): File {
            // A buzz that goes on under quiet voices
            val d = dir(".new-$name"); val x = VoiceNetTest.talk; Pcm.write(File(d, "mix.pcm"), ShortArray(RATE * 9) { i -> (x[i / 3] * 800 + 12_000 * Math.sin(i * 0.31)).toInt().toShort() })
            File(d, "video.mp4").writeText("video"); File(d, "cut").writeText("0"); File(d, "tries").writeText("$tries"); if (heard) castOf(says).write(File(d, "voices.bin"))
            assertEquals(name, Importer.run(app, uri, Fake.info, 0, 9000) { _, _ -> }); return File(ClipStore.root(app), name)
        }
        run("net", 0, true).let { d -> val f = ClipStore.draft(app, "net")!!; assertTrue("a loud buzz", f.roles.size == 2 && Pcm.drop(Pcm.read(File(d, "mix.pcm")), Pcm.read(File(d, "voice.pcm")), f) < 10); assertFalse("it is all that is left, so it may be heard", f.hush); assertFalse(File(d, "voice.part").exists()); Importer.forget(d); assertFalse(File(d, "job").exists()) }
        run("old", 3, true).let { d -> assertTrue("without the network silence is better", ClipStore.draft(app, "old")!!.hush)
            // Ended while the film was put together: nothing is done twice
            val was = File(d, "voice.pcm").lastModified(); assertEquals("old", Importer.run(app, uri, Fake.info, 0, 9000) { _, _ -> fail("again") }); assertEquals(was, File(d, "voice.pcm").lastModified()); assertEquals("5", File(d, "tries").readText())
            File(d, "tries").writeText("6"); assertThrows(OutOfMemoryError::class.java) { Importer.run(app, uri, Fake.info, 0, 9000) { _, _ -> } }; assertEquals(emptyList<String>(), ClipStore.root(app).list()!!.filter { "old" in it }) }
        run("small", 3, false).let { d -> assertTrue(File(d, "voices.bin").exists()); assertNull("the small network alone", Cast.read(File(d, "voices.bin"))) }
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

    /** On the full screen a video gets all the room there is, and shapes itself in it. */
    @Test fun fullScreen() {
        Fake.on(); try {
            val act = com.flapjaw.game.Shot.fresh(); val v = com.flapjaw.game.ui.StageView(act).apply { load(Fake.film(act, 36_000, "Our film")) }
            fun size(): Pair<Int, Int> { v.measure(android.view.View.MeasureSpec.makeMeasureSpec(1600, 1 shl 30), android.view.View.MeasureSpec.makeMeasureSpec(720, 1 shl 30)); return v.measuredWidth to v.measuredHeight }
            assertEquals("in its own shape", 1280 to 720, size()); v.wide = true; assertEquals(1600 to 720, size())
        } finally { Fake.off() }
    }
}
