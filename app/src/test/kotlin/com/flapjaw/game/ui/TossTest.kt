package com.flapjaw.game.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import com.flapjaw.game.MainActivity
import com.flapjaw.game.Shot
import com.flapjaw.game.T
import com.flapjaw.game.model.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import java.util.concurrent.TimeUnit

/** Throwing roses and tomatoes at the film, without 3D. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xhdpi")
class TossTest {
    private lateinit var act: MainActivity; private lateinit var s: FakeSession; private lateinit var c: Cinema
    private val sent = ArrayList<Toss>(); private var arm = true
    private fun pass(ms: Long) { repeat((ms / 40).toInt()) { ShadowLooper.idleMainLooper(40, TimeUnit.MILLISECONDS) }; ShadowLooper.idleMainLooper(ms % 40, TimeUnit.MILLISECONDS) }
    private fun all(v: View = act.root): List<View> = listOf(v) + if (v is ViewGroup) (0 until v.childCount).flatMap { all(v.getChildAt(it)) } else emptyList()
    private fun picture(v: View = act.root): Bitmap = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888).also { v.draw(Canvas(it)) }
    private val air get() = all().filterIsInstance<Tosses>().single(); private val stage get() = all().filterIsInstance<StageView>().single()
    private fun tray(key: String) = all().single { it.contentDescription == T(key) }

    private fun cinema() {
        org.robolectric.shadows.ShadowChoreographer.setPaused(true); org.robolectric.shadows.ShadowChoreographer.setFrameDelay(java.time.Duration.ofMillis(40)); act = Shot.app(); stock()
        s = FakeSession(act, true, "", listOf("Jonas", "Tilly")); val me = s.addPlayer("Mira"); s.cast(); val f = s.state.films[0]
        act.go(object : Screen(act) { override val color = C.INK; override fun content() = Cinema(this, s.clip(f.clipId)!!, f, s.state.players.associateBy { it.id }, me, { listOf(s.state.player(it)!!) }, { t -> if (arm) sent += t; arm }) {}.also { c = it }.view }); pass(900)
    }
    private fun touch(v: View, vararg at: Triple<Int, Float, Float>) { val t0 = SystemClock.uptimeMillis(); for ((a, x, y) in at) { v.dispatchTouchEvent(MotionEvent.obtain(t0, SystemClock.uptimeMillis(), a, x, y, 0)); pass(16) } }

    /** Where it is tapped, or pointed at, or flicked to, is where it lands; the picture throws what was thrown last. */
    @Test fun aim() {
        cinema(); val v = stage
        touch(v, Triple(MotionEvent.ACTION_DOWN, v.width * .3f, v.height * .6f)); sent.last().let { assertFalse(it.rose); assertEquals(.3f, it.x, .01f); assertEquals(.6f, it.y, .01f) }
        val r = tray("toss.rose"); r.performClick(); assertTrue(sent.last().rose); assertTrue(r.width >= act.dp(48))
        touch(v, Triple(MotionEvent.ACTION_DOWN, v.width * .9f, v.height * .2f)); sent.last().let { assertTrue(it.rose); assertEquals(.9f, it.x, .01f) }; assertEquals(3, air.flying); assertEquals(3, sent.size)
        // Pulled onto the picture and held there before letting go
        pass(600); val at = IntArray(2); val to = IntArray(2); r.getLocationInWindow(at); v.getLocationInWindow(to); val x = to[0] + v.width * .7f - at[0]; val y = to[1] + v.height * .5f - at[1]
        val hold = Array(12) { Triple(MotionEvent.ACTION_MOVE, x, y) }; touch(r, Triple(MotionEvent.ACTION_DOWN, 40f, 40f), *hold); Shot.save(act.root, "toss-aim", 0); touch(r, Triple(MotionEvent.ACTION_CANCEL, x, y)); assertEquals("taken back", 3, sent.size)
        touch(r, Triple(MotionEvent.ACTION_DOWN, 40f, 40f), *hold, Triple(MotionEvent.ACTION_UP, x, y)); sent.last().let { assertEquals(4, sent.size); assertEquals(.7f, it.x, .02f); assertEquals(.5f, it.y, .02f) }
        // A quick flick upwards lets go long before it gets there; pulled down it is put back
        touch(r, Triple(MotionEvent.ACTION_DOWN, 40f, 40f), *Array(6) { Triple(MotionEvent.ACTION_MOVE, 40f + 10 * it, 40f - 70 * it) }, Triple(MotionEvent.ACTION_UP, 100f, -390f)); assertEquals(5, sent.size)
        touch(r, Triple(MotionEvent.ACTION_DOWN, 40f, 40f), *Array(12) { Triple(MotionEvent.ACTION_MOVE, 100f, 90f) }, Triple(MotionEvent.ACTION_UP, 100f, 90f)); assertEquals(5, sent.size)
        arm = false; val before = air.flying; r.performClick(); assertEquals("a tired arm throws nothing", before, air.flying); act.home()
    }

    /** It flies, sticks, runs down and is gone; a whole crowd throwing leaves the film to be seen; and the film's own picture, which is what gets saved, has nothing of it. */
    @Test fun fromThrowToNothing() {
        cinema(); pass(600); val nothing = picture(air); val film = picture(stage)
        for (rose in listOf(false, true)) { c.thrown(Toss(1, rose, if (rose) .7f else .35f, .4f)); pass(60)
            val w = act.root.width; val strip = Bitmap.createBitmap(w * 4, act.dp(560) * 2, Bitmap.Config.ARGB_8888); val k = Canvas(strip)
            for (i in 0..7) { k.save(); k.translate((i % 4) * w.toFloat(), (i / 4) * act.dp(560f).toFloat()); k.clipRect(0, 0, w, act.dp(560)); act.root.draw(k); k.restore(); pass(longArrayOf(120, 160, 160, 160, 200, 500, 900, 0)[i]) }
            Shot.png(Bitmap.createScaledBitmap(strip, strip.width / 2, strip.height / 2, true), "toss-strip-" + if (rose) "rose" else "tomato") }
        assertEquals(1, air.lying); assertFalse(nothing.sameAs(picture(air))); assertTrue("throws got into the film's picture", film.sameAs(picture(stage)))
        for (i in 0 until 200) { c.thrown(Toss(1 + i % 2, i % 3 == 0, (i * .37f) % 1f, (i * .61f) % 1f)); pass(40); picture(air) }
        assertTrue("${air.flying} and ${air.lying}", air.flying + air.lying in 20..40); Shot.save(act.root, "toss-flood", 0)
        repeat(3) { pass(6000); picture(air) }; assertEquals(0, air.lying + air.flying); assertTrue(nothing.sameAs(picture(air))); act.home()
    }

    /** The phone is turned and turned back while everything flies, and the film ends in the middle of it. */
    @Test fun turnedInTheMiddle() {
        cinema(); val w = act.root.width; val h = act.root.height; fun storm() = repeat(30) { c.thrown(Toss(1 + it % 3, it % 2 == 0, it / 30f, .5f)); if (it % 3 == 0) { pass(40); picture(air) } }
        fun turn(w: Int, h: Int) { all().forEach { it.forceLayout() }; act.root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY)); act.root.layout(0, 0, w, h) }
        for (i in 0..1) { storm(); c.full(true); turn(h, w); picture(air); val v = stage; for (key in listOf("toss.rose", "toss.tomato")) { val t = tray(key); assertTrue("$key hides the film", t.right <= v.left || t.left >= v.left + v.width) }; assertTrue(v.width > h / 2)
            touch(v, Triple(MotionEvent.ACTION_DOWN, v.width * .3f, v.height * .6f)); assertEquals(.3f, sent.last().x, .01f); storm(); c.full(false); turn(w, h); picture(air) }
        assertTrue(air.flying + air.lying > 0); c.stop(); assertEquals(0, air.flying + air.lying); picture(air); act.home()
    }

    /** With animations switched off nothing flies, but it is still seen. */
    @Test fun still() {
        android.provider.Settings.Global.putFloat(org.robolectric.RuntimeEnvironment.getApplication().contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        cinema(); val clean = picture(); c.thrown(Toss(1, false, .5f, .4f)); picture(); assertEquals(1, air.lying); assertFalse(clean.sameAs(picture())); Shot.save(act.root, "toss-still", 0); act.home()
    }

    /** The premiere: what this phone throws goes to the room, what comes from the room is shown, and the credits count it. */
    @Test fun premiere() {
        cinema(); act.home(); sent.clear(); val g = Game(act, s, false); s.state = s.state.copy(phase = Phase.PREMIERE); g.open(); pass(900); assertNotNull(s.onToss)
        val p = act.top as PremiereScreen; assertFalse(all().any { it is Tosses }); s.showFilm(0); var n = 0; while (p.step == PremiereScreen.Step.TITLE && n++ < 240) { Thread.sleep(50); pass(100) }; pass(200)
        if (p.step == PremiereScreen.Step.FILM) { tray("toss.tomato").performClick(); assertEquals("toss 3 false", s.calls.last()); s.onToss!!(Toss(3, false, .5f, .5f)); assertEquals("our own again", 1, air.flying); s.onToss!!(Toss(1, true, .5f, .5f)); assertEquals(2, air.flying); p.finished() }
        s.tossed = 1 to 4; s.onToss!!(Toss(1, true, .5f, .5f)); assertTrue(all().any { (it as? android.widget.TextView)?.text == "1 rose, 4 tomatoes" }); act.home(); assertNull(s.onToss)
    }
}
