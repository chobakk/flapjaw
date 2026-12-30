package com.flapjaw.game.ui

import android.Manifest
import android.app.Activity
import android.content.*
import android.content.pm.PackageInstaller
import android.database.Cursor
import android.net.Uri
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.TextView
import com.flapjaw.game.MainActivity
import com.flapjaw.game.Shot
import com.flapjaw.game.T
import com.flapjaw.game.editor.*
import com.flapjaw.game.model.*
import com.flapjaw.game.play.Sessions
import com.flapjaw.game.update.InstallAnswer
import com.flapjaw.game.update.Updater
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import java.io.ByteArrayInputStream
import java.io.File
import java.util.concurrent.TimeUnit

/** Ways through the app that cross several modules, and what the phone does to it on the way. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xhdpi")
class JourneyTest {
    private lateinit var act: MainActivity
    private val app get() = RuntimeEnvironment.getApplication()
    private val draft = Draft("Soup", "A premise", listOf(Role("Ann", "cook", C.PLAYERS[0], listOf(Cue(500, 1500, "loud")))), 5000, author = "Me")

    @Before fun up() {
        ClipStore.canShow = { true }; org.robolectric.shadows.ShadowChoreographer.setPaused(true)
        shadowOf(app).grantPermissions(Manifest.permission.RECORD_AUDIO)
    }
    @After fun down() { set("found", null); set("front", null); Updater.cancel() }
    private fun set(field: String, v: Any?) = Updater::class.java.getDeclaredField(field).apply { isAccessible = true }.set(Updater, v)
    private fun settle() = repeat(6) { Thread.sleep(25); ShadowLooper.idleMainLooper(45, TimeUnit.MILLISECONDS) }
    private fun all(v: View = act.root): List<View> = listOf(v) + if (v is ViewGroup) (0 until v.childCount).flatMap { all(v.getChildAt(it)) } else emptyList()
    private fun has(s: String) = all().any { (it as? TextView)?.text?.toString() == s }
    private fun tap(s: String) { val v = all().lastOrNull { (it as? TextView)?.text?.toString() == s } ?: throw AssertionError("no '$s' among " + all().mapNotNull { (it as? TextView)?.text }); assertTrue(v.isEnabled); v.performClick(); settle() }
    /** The way a friend's clip arrives. */
    private fun saved(): Clip {
        val id = newClipId(); val dir = File(ClipStore.root(act), id).apply { mkdirs() }; File(dir, "video.mp4").writeText("video")
        ClipStore.keepDraft(act, id, draft); return ClipStore.save(act, id, draft, File(dir, "bed.part").apply { writeText("bed") })
    }

    @Test fun secondGameOnTheSamePhone() {
        act = Shot.app(); tap(T("home.play"))
        for (n in listOf("Mira", "Jonas")) { all().filterIsInstance<EditText>().first().setText(n); if (n == "Mira") tap(T("lobby.add")) }
        tap(T("lobby.start")); assertTrue("typed names count even without tapping Add", has("Jonas") && act.top is CastScreen)
        act.home(); assertNull(act.session)
        tap(T("home.play")); assertTrue(act.top is LobbyScreen); assertEquals(listOf("Mira", "Jonas"), act.session!!.state.players.map { it.name }); assertTrue(has("Mira"))
    }

    @Test fun oneNameTypedAndStart() { act = Shot.app(); tap(T("home.play")); all().filterIsInstance<EditText>().first().setText("Mira"); tap(T("lobby.start")); assertTrue(act.top is CastScreen); assertEquals(listOf("Mira"), act.session!!.state.players.map { it.name }) }

    @Test fun practisingAlone() {
        act = Shot.app(); val s = Sessions.local(act); s.addPlayer("Mira"); s.setRules(Rules(rounds = 1)); Game(act, s, true).open()
        tap(T("lobby.start")); tap(T("cast.go")); val r = act.top as RecordScreen
        assertEquals("nobody to hand the phone to", RecordScreen.Step.CARD, r.step); r.took(ShortArray(48_000) { 5000 }); settle(); tap(T("review.send"))
        settle(); (act.top as PremiereScreen).finished(); settle(); assertFalse("there is nobody to vote for", has(T("premiere.vote")))
        tap(T("premiere.on")); assertTrue(act.top is ResultsScreen); ShadowLooper.idleMainLooper(4, TimeUnit.SECONDS); settle(); Shot.save(act.root, "solo-results")
        tap(T("results.end")); Shot.save(act.root, "solo-final"); assertTrue(has(T("final.again")))
    }

    @Test fun keyboardGoesWithItsField() {
        act = Shot.app(); val imm = shadowOf(act.getSystemService(InputMethodManager::class.java))
        fun type(): EditText = all().filterIsInstance<EditText>().last().also { it.requestFocus(); act.getSystemService(InputMethodManager::class.java)!!.showSoftInput(it, 0); assertTrue(imm.isSoftInputVisible) }
        tap(T("home.play")); act.session!!.addPlayer("Mira"); type(); act.hideKeyboard(); assertFalse(imm.isSoftInputVisible); type(); tap(T("lobby.start")); assertTrue(act.top is CastScreen); assertFalse(imm.isSoftInputVisible); act.home()
        tap(T("home.play")); all().last { it.contentDescription == T("lobby.edit", "Mira") }.performClick(); type(); assertTrue(act.top!!.backPressed()); assertFalse("sheet closed", imm.isSoftInputVisible)
    }

    @Test fun sheetsHideThePageBelowFromTalkBack() {
        act = Shot.app(); tap(T("home.play")); val page = act.root.getChildAt(0)
        act.onBackPressed(); assertEquals(2, act.root.childCount); assertEquals(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS, page.importantForAccessibility)
        tap(T("app.cancel")); assertEquals(1, act.root.childCount); assertEquals(View.IMPORTANT_FOR_ACCESSIBILITY_AUTO, page.importantForAccessibility)
    }

    @Test fun backClosesTheQuestionFirst() {
        act = Shot.app(); val c = saved(); act.go(ClipsScreen(act)); act.go(ClipScreen(act, c.id)); settle()
        tap(T("editor.delete")); assertTrue(has(T("editor.delete_ask"))); act.onBackPressed(); settle()
        assertTrue("still on the film", act.top is ClipScreen); assertFalse(has(T("editor.delete_ask"))); act.onBackPressed(); assertTrue(act.top is ClipsScreen)
    }

    @Test fun savingCannotBeLeftHalfDone() {
        act = Shot.app(); val c = saved(); act.go(EditorScreen(act, c.id)); tap(T("editor.story")); all().filterIsInstance<EditText>().first().setText("Stew")
        val save = all().last { (it as? TextView)?.text == T("editor.save") }; save.performClick()
        assertFalse("no cancel while saving", has(T("app.cancel"))); act.onBackPressed(); assertTrue(act.top is EditorScreen); settle()
        assertTrue("${act.top}", act.top is ClipScreen); assertEquals(listOf("Stew"), ClipStore.videos(act).map { it.title })
    }

    @Test fun closedBySystemMidGame() {
        val c = Shot.build().setup(); act = c.get()
        val s = FakeSession(act, true, "ABCD"); s.addPlayer("Mira"); Game(act, s, false).open(); settle(); assertEquals(1, s.listeners)
        c.pause().stop().destroy(); assertTrue(s.left); assertEquals("the game lets go of the closed activity", 0, s.listeners)
    }

    /** Hands out files the way chat apps and the picker do. */
    class Files : ContentProvider() {
        override fun onCreate() = true
        override fun getType(u: Uri) = if (u.path!!.endsWith("mp4")) "video/mp4" else "application/octet-stream"
        override fun query(u: Uri, p: Array<String>?, s: String?, a: Array<String>?, o: String?): Cursor? = null
        override fun insert(u: Uri, v: ContentValues?): Uri? = null
        override fun update(u: Uri, v: ContentValues?, s: String?, a: Array<String>?) = 0
        override fun delete(u: Uri, s: String?, a: Array<String>?) = 0
    }

    @Test fun pickerOutlivesTheGame() {
        Robolectric.setupContentProvider(Files::class.java, "files"); act = Shot.app()
        fun answer(uri: String?) = MainActivity::class.java.getDeclaredMethod("onActivityResult", Int::class.java, Int::class.java, Intent::class.java).apply { isAccessible = true }.invoke(act, 1, if (uri == null) 0 else Activity.RESULT_OK, uri?.let { Intent().setData(Uri.parse(it)) })
        answer(null); answer("content://files/words.json"); assertTrue(act.top is HomeScreen)
        answer("content://files/a.mp4"); assertTrue("goes on with the video", act.top is FindScreen); for (i in 1..200) if (!has(T("own.gone"))) settle(); assertTrue("says so when it can't be read", has(T("own.gone"))); 
    }

    @Test fun filmFromAFriend() {
        act = Shot.app(); val c = saved(); val bytes = ClipStore.pack(act, c).readBytes(); ClipStore.delete(act, c.id)
        val uri = Uri.parse("content://chat/item/5"); val view = Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/octet-stream")
        shadowOf(app.contentResolver).registerInputStreamSupplier(uri) { ByteArrayInputStream(bytes) }
        assertTrue("offered by the phone", app.packageManager.queryIntentActivities(Intent(view).setPackage(app.packageName).addCategory(Intent.CATEGORY_DEFAULT), 0).isNotEmpty())
        // Closed before
        act = Shot.build(view).setup().get(); settle(); assertTrue("${act.top}", act.top is ClipScreen); assertTrue(has("Soup")); act.home(); ClipStore.delete(act, c.id)
        // Reopened from the recent apps: the same intent, but old news
        val door = Shot.build(Intent(view).addFlags(Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY)).setup(); act = door.get()
        assertTrue(act.top is HomeScreen)
        // Open already, first in a game, then not
        tap(T("home.play")); door.newIntent(view); assertTrue("the game goes on", act.top is LobbyScreen); act.home()
        door.newIntent(view); settle(); assertTrue(act.top is ClipScreen); assertEquals(c.id, ClipStore.videos(act).single().id)
    }

    @Test @Config(qualifiers = "en-w411dp-h891dp-xhdpi") fun persianUntilSomebodyPicksEnglish() {
        act = Shot.fresh(); assertEquals("fa", T.code); assertEquals(View.LAYOUT_DIRECTION_RTL, act.root.layoutDirection); Shot.save(act.root, "first-open")
        tap(T("home.settings")); tap("فارسی"); tap("English"); assertEquals("en", T.code)
        act = Shot.fresh(); assertEquals("the choice is kept", "en", T.code); assertEquals(View.LAYOUT_DIRECTION_LTR, act.root.layoutDirection)
    }

    @Test fun musicGoesOffWithOneTap() {
        fun press(key: String) { all().single { it.contentDescription == T(key) }.performClick(); settle() }
        // Tests start with the old single switch off, and whoever had that hears no music
        act = Shot.app(); assertFalse(act.prefs.music); Shot.save(act.root, "home-music-off"); press("home.music.on"); assertTrue(act.prefs.music); assertFalse("the little sounds stay as they were", act.prefs.sound); Shot.save(act.root, "home-music-on")
        fun ticks() = all().filterIsInstance<android.widget.CheckBox>().map { it.isChecked }
        tap(T("home.settings")); assertEquals("music, sounds, clear voices, films talk", listOf(true, false, true, true), ticks()); Shot.save(act.root, "settings-music"); act.back()
        press("home.music.off"); assertFalse(act.prefs.music)
    }

    // ---- updates ----
    private fun release(code: Int) = """{"versionCode":$code,"version":"9.0.0","notes":"New films","apk":"flapjaw-9.0.0.apk","size":5,"sha256":"${"ab".repeat(32)}"}"""

    @Test fun noticeStaysUntilUpdated() {
        val p = app.getSharedPreferences("update", 0).edit(); p.putBoolean("auto", false).putString("latest", release(90_000)).commit()
        act = Shot.app(); assertTrue("known since the last check, though the app was closed since", has(T("about.newVersion", "9.0.0"))); settle(); Shot.save(act.root, "home-update")
        set("found", null); p.putString("latest", release(1)).commit(); act = Shot.app(); assertFalse(has(T("about.newVersion", "9.0.0")))
    }

    @Test fun installerAsksWhenTheGameIsOnScreen() {
        val c = Shot.build().setup(); act = c.get()
        val ask = Intent("confirm"); val pending = Intent().putExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_PENDING_USER_ACTION).putExtra(Intent.EXTRA_INTENT, ask)
        InstallAnswer().onReceive(app, pending); assertEquals("confirm", shadowOf(act).nextStartedActivity.action)
        c.pause(); InstallAnswer().onReceive(app, pending); assertNull("not from the background", shadowOf(act).nextStartedActivity)
        c.resume(); assertEquals("confirm", shadowOf(act).nextStartedActivity.action); c.pause().resume(); assertNull("only once", shadowOf(act).nextStartedActivity)
        // What any app on the phone could send to the one exported door
        c.newIntent(Intent("com.flapjaw.game.INSTALL_STATUS").putExtras(pending)); assertNull(shadowOf(act).nextStartedActivity)
        assertFalse(app.packageManager.getReceiverInfo(ComponentName(app, InstallAnswer::class.java), 0).exported)
    }
}
