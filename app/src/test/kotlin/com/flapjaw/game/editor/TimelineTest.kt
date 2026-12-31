package com.flapjaw.game.editor

import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import com.flapjaw.game.*
import com.flapjaw.game.model.*
import com.flapjaw.game.ui.C
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import java.util.concurrent.TimeUnit

/** Windows in which somebody speaks, put right with a finger on the page that comes after making a film. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xhdpi")
class TimelineTest {
    private lateinit var act: MainActivity
    @Before fun up() { ClipStore.canShow = { true }; org.robolectric.shadows.ShadowChoreographer.setPaused(true); Fake.on(); act = Shot.app(); val c = Fake.film(act, 36_000, "Our film"); act.go(PeopleScreen(act, c.id)); repeat(100) { if (tracks().peaks == null) settle() } }
    @After fun down() { act.home(); Fake.off() }

    private fun settle(n: Int = 4) = repeat(n) { Thread.sleep(25); ShadowLooper.idleMainLooper(20, TimeUnit.MILLISECONDS) }
    private fun views(v: View = act.root): List<View> = listOf(v) + if (v is ViewGroup) (0 until v.childCount).flatMap { views(v.getChildAt(it)) } else emptyList()
    private fun named(s: String) = views().filter { it.isShown && (it.contentDescription == s || (it as? TextView)?.text?.toString() == s) }
    private fun tap(s: String) { named(s).last { it.isClickable }.let { assertTrue(it.isEnabled); it.performClick() }; settle() }
    private fun tracks() = views().filterIsInstance<Tracks>().single()
    private fun <T> Any.hidden(n: String): T { @Suppress("UNCHECKED_CAST") return javaClass.getDeclaredField(n).apply { isAccessible = true }.get(this) as T }
    private fun now() = act.top!!.hidden<Editing>("edit").now
    private fun cues(i: Int) = now().roles[i].cues.map { it.startMs to it.endMs }
    private var t0 = 0L
    private fun touch(v: View, a: Int, x: Float = v.width / 2f, y: Float = v.height / 2f) { if (a == MotionEvent.ACTION_DOWN) t0 = SystemClock.uptimeMillis(); MotionEvent.obtain(t0, SystemClock.uptimeMillis(), a, x, y, 0).let { v.dispatchTouchEvent(it); it.recycle() } }
    private fun drag(x0: Float, y0: Float, x1: Float = x0, y1: Float = y0) { val v = tracks(); touch(v, MotionEvent.ACTION_DOWN, x0, y0); if (x0 != x1 || y0 != y1) for (i in 1..10) touch(v, MotionEvent.ACTION_MOVE, x0 + (x1 - x0) * i / 10, y0 + (y1 - y0) * i / 10); touch(v, MotionEvent.ACTION_UP, x1, y1); settle() }
    private fun near(want: Int, got: Int, by: Int = 80) = assertTrue("$got, not $want", Math.abs(want - got) <= by)
    private fun apart() = now().roles.forEach { r -> assertEquals(r.cues, tidy(r.cues, now().lengthMs)) }
    /** Puts the playhead somewhere, as a finger on the ruler does. */
    private fun head(ms: Int) { repeat(3) { tap(T("editor.zoom_out")) }; drag(tracks().x(ms), 10f); near(ms, tracks().head) }

    @Test fun aPlusAddsAWindowAndUndoTakesItAway() {
        val was = now(); head(4400); drag(20f, tracks().y(0)); assertEquals(4, cues(0).size); near(4400, cues(0)[1].first); near(5900, cues(0)[1].second); assertEquals(Pick(0, 1), tracks().pick); assertEquals(1, named(T("own.window_give")).size); Shot.save(act.root, "windows-added"); apart()
        // Where they speak already nothing is added, but that window is there to be changed
        head(2000); val all = now(); drag(20f, tracks().y(0)); assertEquals(all, now()); assertEquals(Pick(0, 0), tracks().pick); assertEquals(T("own.window_there", "Low voice"), Shot.toast(act))
        tap(T("editor.undo")); assertEquals(was, now()); assertFalse(named(T("editor.undo")).last().isEnabled)
    }

    @Test fun endsAreDraggedAndNeverOverANeighbour() {
        val (a, b) = cues(0); val y = tracks().y(0); val u = 2f
        drag(tracks().x(a.first + 500), y); assertEquals(Pick(0, 0), tracks().pick)
        drag(tracks().x(a.second) + 14 * u, y, tracks().x(a.second + 1000) + 14 * u, y); near(a.second + 1000, cues(0)[0].second); assertEquals(a.first, cues(0)[0].first)
        drag(tracks().x(cues(0)[0].second) + 14 * u, y, tracks().x(b.first + 2000), y); assertEquals("up to the next one", b.first, cues(0)[0].second)
        // The very first moment has room for its handle too
        drag(tracks().x(a.first) - 14 * u, y, tracks().x(0) - 40 * u, y); assertEquals(0, cues(0)[0].first); assertTrue(tracks().x(0) - 26 * u >= 56 * u)
        apart(); tap(T("editor.undo")); near(a.first, cues(0)[0].first, 0)
        // Moved as a whole: around what is in the way
        drag(tracks().x(cues(0)[0].first + 300), y); drag(tracks().x(cues(0)[0].first + 300), y, tracks().x(cues(0)[0].first + 6000), y); apart(); assertEquals(3, cues(0).size)
    }

    @Test fun aScrollOfThePageMovesNothing() {
        val was = now(); val t = tracks(); val x = t.x(cues(0)[0].first + 400); touch(t, MotionEvent.ACTION_DOWN, x, t.y(0)); for (i in 1..8) touch(t, MotionEvent.ACTION_MOVE, x, t.y(0) + 30 * i); touch(t, MotionEvent.ACTION_CANCEL, x, t.y(1)); assertEquals(was, now()); assertNull(t.pick)
    }

    /** The film only goes where the test takes it. */
    private fun line() = act.top!!.hidden<Timeline>("line").also { l -> val r = l.hidden<Reel>("reel"); val on = Reel::class.java.getDeclaredField("playing").apply { isAccessible = true }
        Timeline::class.java.getDeclaredField("run").apply { isAccessible = true }.set(l, { _: Int, _: Int -> on.set(r, true) }) }
    @Test fun holdingMarksWhatTheySay() {
        val line = line(); val pad = { i: Int -> named(T("own.hold_who", now().roles[i].name)).single() }
        /** The film runs up to here. */
        fun runs(to: Int) { val from = line.hidden<Int>("head"); for (ms in from..to step 40) line.follow(ms); line.follow(to) }
        val free = cues(2)[0].second + 1500; val n = cues(2).size; head(free); touch(pad(2), MotionEvent.ACTION_DOWN)
        runs(free + 1000); Shot.save(act.root, "windows-holding"); runs(free + 2000); touch(pad(2), MotionEvent.ACTION_UP); settle()
        assertEquals(n + 1, cues(2).size); near(free, cues(2)[1].first); near(free + 1800, cues(2)[1].second); apart()
        // Into the next window: the two become one. And two can speak at once
        head(6000); val mine = cues(0); touch(pad(0), MotionEvent.ACTION_DOWN); val at = line.hidden<Int>("head"); runs(at + 500); touch(pad(2), MotionEvent.ACTION_DOWN); runs(at + 1500); touch(pad(2), MotionEvent.ACTION_UP); runs(10_000); touch(pad(0), MotionEvent.ACTION_UP); settle()
        assertEquals(mine.size, cues(0).size); near(at, cues(0)[1].first, 200); assertEquals(mine[1].second, cues(0)[1].second); near(at + 300, cues(2)[0].first); near(at + 1300, cues(2)[0].second); apart()
        tap(T("editor.undo")); assertEquals("one step for all of it", mine, cues(0)); assertEquals(n + 1, cues(2).size)
        // Only touched
        val was = now(); touch(pad(1), MotionEvent.ACTION_DOWN); touch(pad(1), MotionEvent.ACTION_UP); settle(); assertEquals(was, now()); assertEquals(T("own.hold_more"), Shot.toast(act))
    }

    @Test fun givenAwayAndDeleted() {
        val (a, b) = cues(0); drag(tracks().x(a.first + 500), tracks().y(0)); tap(T("own.window_give")); Shot.save(act.root, "windows-give"); tap("High voice")
        assertEquals(2, cues(0).size); assertTrue(a in cues(1)); assertEquals(Pick(1, 0), tracks().pick); apart()
        // Straight up again with the finger
        drag(tracks().x(a.first + 500), tracks().y(1), tracks().x(a.first + 500), tracks().y(0)); assertEquals(listOf(a, b), cues(0).take(2))
        tap(T("editor.delete")); assertEquals(b, cues(0)[0]); assertNull(tracks().pick); tap(T("editor.undo")); assertEquals(a, cues(0)[0])
        // Over something the other one says at the same time it is one window
        val d = Draft(roles = listOf(Role("a", "", C.PLAYERS[0], listOf(Cue(1000, 3000, "slow"))), Role("b", "", C.PLAYERS[1], listOf(Cue(500, 1500), Cue(2500, 4000), Cue(6000, 7000)))), lengthMs = 9000)
        val (g, p) = d.giveCue(Pick(0, 0), 1)!!; assertEquals(listOf(Cue(500, 4000, "slow"), Cue(6000, 7000)), g.roles[1].cues); assertEquals(Pick(1, 0), p); assertTrue(g.roles[0].cues.isEmpty())
        val full = d.withRole(0) { r -> r.copy(cues = (0 until MAX_CUES).map { Cue(it * 100, it * 100 + 50) }) }; assertNull(full.copy(lengthMs = 30_000).markCue(0, 20_000, 21_000))
    }

    @Test fun peopleComeAndGo() {
        head(10_000); tap(T("own.person_add")); assertEquals(4, now().roles.size); near(10_000, cues(3)[0].first); assertEquals(Pick(3, 0), tracks().pick); assertEquals(4, now().roles.map { it.color }.toSet().size); Shot.save(act.root, "windows-person")
        // Somebody without a window can't be played yet, but nothing is lost by leaving
        tap(T("editor.delete")); tap(T("own.play")); assertTrue(act.top is PeopleScreen); assertEquals(T("editor.need_lines", now().roles[3].name), Shot.toast(act))
        tap(T("own.person_away", now().roles[3].name)); assertEquals(3, now().roles.size); val names = now().roles.map { it.name }
        tap(T("own.person_away", names[1])); assertEquals(listOf(names[0], names[2]), now().roles.map { it.name }); tap(T("editor.undo")); assertEquals(names, now().roles.map { it.name })
        repeat(3) { tap(T("own.person_add")) }; assertEquals(MAX_ROLES, now().roles.size); assertFalse(named(T("own.person_add")).last().isEnabled); Shot.save(act.root, "windows-six"); apart()
    }

    @Test fun fromTheFirstMomentToTheLast() {
        val line = line(); val pad = { i: Int -> named(T("own.hold_who", now().roles[i].name)).single() }; fun runs(from: Int, to: Int) { for (ms in from..to step 40) line.follow(ms) }
        /** The sound came to its end. */
        fun over() = line.stop()
        head(0); touch(pad(1), MotionEvent.ACTION_DOWN); assertEquals(0, line.hidden<HashMap<Int, Int>>("holds")[1]); runs(0, 1000); touch(pad(1), MotionEvent.ACTION_UP); settle(); assertEquals(0, cues(1)[0].first); over(); val was = now()
        // Two are still speaking when the film ends under the fingers; the third stopped it by hand
        head(34_000); touch(pad(1), MotionEvent.ACTION_DOWN); touch(pad(2), MotionEvent.ACTION_DOWN); runs(34_000, 35_960); over(); touch(pad(1), MotionEvent.ACTION_UP); touch(pad(2), MotionEvent.ACTION_UP); settle()
        assertEquals(36_000, cues(1).last().second); assertEquals(36_000, cues(2).last().second); apart(); tap(T("editor.undo")); assertEquals(was, now())
        // At the very end the plus gives a window one can see, and holding begins the film again
        head(36_000); drag(20f, tracks().y(1)); assertEquals(34_500 to 36_000, cues(1).last()); tap(T("editor.undo")); head(36_000); touch(pad(0), MotionEvent.ACTION_DOWN); assertEquals(0, line.hidden<HashMap<Int, Int>>("holds")[0]); touch(pad(0), MotionEvent.ACTION_UP); apart()
    }

    /** Three and a half minutes with 60 short windows, close to each other. */
    @Test fun aLongFilmFullOfWindows() {
        val c = Fake.film(act, 210_000, "Long"); val many = (0 until 60).map { Cue(3000 * it + 500, 3000 * it + if (it % 2 == 0) 900 else 3300) }
        ClipStore.keepDraft(act, c.id, ClipStore.saved(act, c.id)!!.let { d -> d.copy(roles = d.roles.map { it.copy(cues = many) }) }); act.home(); act.go(PeopleScreen(act, c.id)); settle(); val t = tracks(); val y = t.y(0)
        assertEquals(60, cues(0).size); drag(t.x(3500 + 1000), y); assertEquals(Pick(0, 1), t.pick)
        // The handle of the second lies over the third, which is still only a tap away; and the other way round
        drag(t.x(6700), y); assertEquals(Pick(0, 2), t.pick); drag(t.x(6000), y); assertEquals(Pick(0, 1), t.pick); assertEquals(many, now().roles[0].cues); Shot.save(act.root, "windows-many")
        // A finger that shakes a little on a handle changes nothing
        touch(t, MotionEvent.ACTION_DOWN, t.x(6300) + 20, y); touch(t, MotionEvent.ACTION_MOVE, t.x(6300) + 26, y); touch(t, MotionEvent.ACTION_UP, t.x(6300) + 26, y); assertEquals(many, now().roles[0].cues)
        // Dragged against the edge, the film moves on under the finger
        while (now().roles[0].cues.size > 2) act.top!!.hidden<Editing>("edit").run { set(now.deleteCue(Pick(0, 2))) }; drag(t.x(4500), y); val end = cues(0)[1].second; val x0 = t.x(end) + 28; val x1 = t.width - 10f
        touch(t, MotionEvent.ACTION_DOWN, x0, y); for (i in 1..10) touch(t, MotionEvent.ACTION_MOVE, x0 + (x1 - x0) * i / 10, y); val seen = cues(0)[1].second; settle(40); assertTrue("on from $seen to ${cues(0)[1].second}", cues(0)[1].second > seen + 1000); touch(t, MotionEvent.ACTION_UP, x1, y); settle(); val last = cues(0); settle(10); assertEquals("and stops there", last, cues(0)); apart()
    }

    /** A film from which everybody was taken out in the full editor. */
    @Test fun nobodyAtAll() {
        val id = (act.top as PeopleScreen).id; act.home(); val names = ClipStore.get(act, id)!!.roles.map { it.name }; ClipStore.keepDraft(act, id, ClipStore.saved(act, id)!!.copy(roles = emptyList()))
        act.go(PeopleScreen(act, id)); settle(); Shot.save(act.root, "windows-nobody"); tap(T("own.play")); assertTrue(act.top is PeopleScreen); assertEquals(T("editor.need_voice"), Shot.toast(act))
        act.onBackPressed(); settle(); assertTrue(act.top !is PeopleScreen); assertEquals("the film can still be played", names, ClipStore.get(act, ClipStore.latest(id))!!.roles.map { it.name })
        act.go(PeopleScreen(act, id)); settle(); tap(T("own.person_add")); assertEquals(1, now().roles.size); tap(T("own.play")); repeat(100) { if (act.top is PeopleScreen) settle() }; assertTrue(act.top is com.flapjaw.game.ui.LobbyScreen)
    }

    @Test fun withTalkBack() {
        val t = tracks(); val n = t.createAccessibilityNodeInfo(); assertTrue(n.actionList.any { it.label == T("own.window_add", "High voice") }); val next = n.actionList.single { it.label == T("own.window_next") }.id
        t.performAccessibilityAction(next, null); assertEquals(Pick(0, 0), t.pick); t.performAccessibilityAction(next, null); assertEquals(Pick(1, 0), t.pick); t.performAccessibilityAction(next + 1, null); assertEquals(Pick(0, 0), t.pick); t.performAccessibilityAction(next + 1, null); assertEquals(33_000, now().cue(t.pick)!!.endMs, 2000)
        val size = cues(1).size; head(36_000); t.performAccessibilityAction(next - MAX_ROLES + 1, null); assertEquals(size + 1, cues(1).size); apart()
    }
    private fun assertEquals(want: Int, got: Int, by: Int) = near(want, got, by)
}
