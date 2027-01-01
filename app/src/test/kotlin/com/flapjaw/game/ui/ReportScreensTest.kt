package com.flapjaw.game.ui

import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.TextView
import com.flapjaw.game.Desk
import com.flapjaw.game.MainActivity
import com.flapjaw.game.Report
import com.flapjaw.game.Shot
import com.flapjaw.game.T
import com.flapjaw.game.play.Sessions
import com.flapjaw.game.update.AboutScreen
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xhdpi")
class ReportScreensTest {
    private val desk = Desk(); private lateinit var door: ActivityController<MainActivity>; private val act get() = door.get()
    @Before fun up() { Report::class.java.getDeclaredField("app").apply { isAccessible = true }.set(null, RuntimeEnvironment.getApplication()); Report.url = desk.url }
    @After fun down() { door.pause().stop(); calm(); desk.answer = """{"ok":true}"""; Report.front(this, true); calm(); Report.front(this, false); Report.url = ""; desk.close() }

    private fun calm() { repeat(3) { (Report::class.java.getDeclaredField("work").apply { isAccessible = true }.get(Report) as java.util.concurrent.ExecutorService).submit {}.get(); repeat(6) { ShadowLooper.idleMainLooper(50, java.util.concurrent.TimeUnit.MILLISECONDS) } } }
    private fun open(answer: String) { desk.answer = answer; door = Shot.build().setup(); calm() }
    private fun again(answer: String) { desk.answer = answer; door.pause().stop().start().resume(); calm() }
    private fun all(v: View = act.root): List<View> = listOf(v) + if (v is ViewGroup) (0 until v.childCount).flatMap { all(v.getChildAt(it)) } else emptyList()
    private fun has(s: String) = all().any { (it as? TextView)?.text?.toString() == s }
    private fun tap(s: String) { all().last { (it as? TextView)?.text?.toString() == s }.performClick(); calm() }

    @Test fun blocked() {
        open("""{"ok":true,"blocked":true}"""); assertTrue(act.top is BlockedScreen); assertTrue(has(T("report.blocked"))); Shot.save(act.root, "report-blocked")
        act.go(AboutScreen(act)); assertTrue("no way round it", act.top is BlockedScreen)
        again("rubbish"); assertTrue(act.top is BlockedScreen)
        again("""{"ok":true,"blocked":false}"""); assertTrue(act.top is HomeScreen)
        // Not in the middle of a game
        Game(act, Sessions.local(act), true).open(); val page = act.top; again("""{"ok":true,"blocked":true}"""); assertSame(page, act.top)
        act.home(); calm(); assertTrue(act.top is BlockedScreen)
    }

    @Test fun neededAndNews() {
        val all = """{"ok":true,"update":{"latest":"9.0.0","required":true,"message":{"en":"Please do."}},"announcements":[{"id":3,"title":{"en":"Hello"},"body":{"en":"<b>News</b>"}}]}"""
        open(all); assertTrue(act.top is NeededScreen); assertTrue(has("Please do.")); assertFalse(has(T("report.later"))); Shot.save(act.root, "report-needed")
        tap(T("about.install")); Shot.save(act.root, "report-needed-tried"); tap(T("report.later"))
        assertTrue(act.top is NewsScreen); assertTrue(has("<b>News</b>")); Shot.save(act.root, "report-news"); tap(T("how.ok")); assertTrue(act.top is HomeScreen)
        again(all); assertTrue("neither comes twice", act.top is HomeScreen)
    }

    @Test fun feedback() {
        open("""{"ok":true}"""); act.go(AboutScreen(act)); calm(); tap(T("report.feedback")); assertTrue(act.top is FeedbackScreen)
        this.all().filterIsInstance<EditText>().first().setText("Good\ngame"); Shot.save(act.root, "report-feedback"); tap(T("chat.send"))
        assertEquals("Good\ngame", desk.got.last { it.getString("type") == "feedback" }.getJSONObject("data").getString("text")); assertTrue(act.top is AboutScreen); assertEquals(T("report.feedback.sent"), Shot.toast(act))
    }

    @Test fun quietWithoutAnAddress() { Report.url = ""; open("""{"ok":true,"blocked":true}"""); act.go(AboutScreen(act)); calm(); assertFalse(has(T("report.feedback"))); assertTrue(desk.got.isEmpty()) }
}
