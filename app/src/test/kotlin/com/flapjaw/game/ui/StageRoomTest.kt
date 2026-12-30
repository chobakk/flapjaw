package com.flapjaw.game.ui

import android.Manifest
import android.graphics.*
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import com.flapjaw.game.MainActivity
import com.flapjaw.game.Shot
import com.flapjaw.game.T
import com.flapjaw.game.audio.msToSamples
import com.flapjaw.game.model.*
import com.flapjaw.game.scenes.SceneBook
import com.flapjaw.game.stage.layOut
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import java.util.concurrent.TimeUnit

/** The pages over a 3D theatre (here a bright test picture): see-through, with room left for the cast. And what only moves for a moment. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xhdpi")
class StageRoomTest {
    private lateinit var act: MainActivity
    private fun start(three: Boolean) {
        shadowOf(RuntimeEnvironment.getApplication()).grantPermissions(Manifest.permission.RECORD_AUDIO)
        org.robolectric.shadows.ShadowChoreographer.setPaused(true); org.robolectric.shadows.ShadowChoreographer.setFrameDelay(java.time.Duration.ofMillis(40))
        act = Shot.app(); stock(); if (!three) return
        val v = object : View(act) { override fun onDraw(c: Canvas) { val p = Paint(); p.shader = LinearGradient(0f, 0f, width.toFloat(), height.toFloat(), intArrayOf(0xFFB3202A.toInt(), 0xFFFFC24D.toInt(), 0xFF6E3B1E.toInt()), null, Shader.TileMode.CLAMP); c.drawRect(0f, 0f, width.toFloat(), height.toFloat(), p) } }
        act.world.javaClass.getDeclaredField("view").apply { isAccessible = true }.set(act.world, v); (act.root.parent as ViewGroup).addView(v, 0); act.home()
    }
    private fun settle() = repeat(16) { ShadowLooper.idleMainLooper(45, TimeUnit.MILLISECONDS) }
    private fun all(v: View = act.root): List<View> = listOf(v) + if (v is ViewGroup) (0 until v.childCount).flatMap { all(v.getChildAt(it)) } else emptyList()
    private fun tap(s: String) = all().last { (it as? TextView)?.text?.toString() == s }.performClick()
    /** The empty view that marks where the 3D cast stands. */
    private fun spot() = Screen::class.java.getDeclaredField("spot").apply { isAccessible = true }.get(act.top) as View?
    private fun look(name: String, cast: Boolean = true) {
        settle(); Shot.save(act.root.parent as View, "3d-$name"); assertTrue("$name lets the theatre through", (act.root.getChildAt(0) as ViewGroup).background is Scrim)
        if (cast) spot().let { assertTrue("$name keeps room for the cast: ${it?.width}x${it?.height}", it != null && it.isShown && it.height >= act.dp(90) && it.width >= act.dp(90)) }
    }

    @Test fun roomForTheCast() {
        start(true); look("home"); act.go(OpenRoomScreen(act)); look("open"); act.back()
        val s = FakeSession(act, true, "KWMP", listOf("Jonas")); s.addPlayer("Mira"); Game(act, s, false).open(); look("lobby"); s.cast(); look("cast", false); s.startRecording(); look("card", false)
        val r = act.top as RecordScreen; r.took(ShortArray(msToSamples(9000))); settle(); s.skipWaiting(); look("premiere"); s.showFilm(0); settle(); look("title", false)
        (act.top as PremiereScreen).finished(); s.openVoting(); look("vote")
        s.poke { it.copy(phase = Phase.RESULTS, tally = mapOf(it.films[0].parts[0].id to 2)) }; repeat(6) { settle() }; look("results")
        s.poke { it.copy(phase = Phase.FINAL, players = it.players.mapIndexed { i, p -> p.copy(score = 5 - 2 * i) }) }; repeat(4) { settle() }; look("final"); act.home()
    }

    /** A film acted in 3D lies under the page's shade like the theatre, but the shade has to leave it alone, and only while it runs. */
    @Test fun shadeLeavesTheFilmAlone() {
        start(true); lateinit var v: StageView; val clip = SceneBook.scene("nobody").clip
        act.go(object : Screen(act) { override val color = C.INK; override fun content() = column(StageView(act).apply { load(clip) }.also { v = it }) }); settle(); v.run { 3900 }
        var n = 0; while (act.world.film == null && n++ < 400) { Thread.sleep(25); settle() }; act.world.film!!.onFirst!!(); settle()
        fun hole() = ((act.root.getChildAt(0) as ViewGroup).background as Scrim).let { s -> Scrim::class.java.getDeclaredField("hole").apply { isAccessible = true }.get(s) as Rect }
        val p = IntArray(8); layOut(v, act.root, act.root.width, act.root.height, p); assertEquals(Rect(p[4], p[5], p[6], p[7]), hole()); assertEquals(v.width, p[2]); assertEquals(v.width, hole().width())
        // A smaller picture that is enlarged on the screen: the edges stay together
        val q = IntArray(8); layOut(v, act.root, act.root.width * 3 / 4, act.root.height * 3 / 4, q); for (i in 0..1) { assertEquals(q[4 + i], q[i]); assertEquals(q[6 + i], q[i] + q[2 + i]) }
        v.still(0); settle(); assertTrue(hole().isEmpty); assertNull(act.world.film); act.home()
    }

    /** The film comes out from behind the curtain, and then nothing cuts it any more: on the full screen it is bigger. */
    @Test fun unveiledForGood() {
        start(true); val s = FakeSession(act, true, ""); s.addPlayer("Mira"); s.addPlayer("Jonas"); s.setRules(Rules(clipIds = listOf("nobody"))); s.cast(); lateinit var c: Cinema
        act.go(object : Screen(act) { override val color = C.INK; override fun content() = Cinema(this, s.clip("nobody")!!, s.state.films[0], emptyMap()) {}.also { c = it }.view }); settle(); val v = all().filterIsInstance<StageView>().single()
        c.unveil(); assertNotNull(v.clipBounds); repeat(3) { settle() }; assertNull(v.clipBounds); act.home()
    }

    /** The people of a player's own film stand in front of their page. */
    @Test fun peopleOfAnOwnFilm() {
        com.flapjaw.game.editor.ClipStore.canShow = { true }; start(true); val c = com.flapjaw.game.editor.Fake.film(act, 36_000, "Our film"); act.go(com.flapjaw.game.editor.PeopleScreen(act, c.id)); repeat(5) { Thread.sleep(50); settle() }; look("people")
        act.top!!.show.let { s -> assertEquals(c.roles.map { it.color }, s.cast.map { it.color }); assertFalse("the faces are there", s.calm); assertTrue(s.cast.all { it.jaw!!() == 0f }) }; act.home()
    }

    @Test fun recordingLamp() {
        start(false); val s = FakeSession(act, true, ""); s.addPlayer("Mira"); Game(act, s, true).open(); s.cast(); s.startRecording(); settle(); val r = act.top as RecordScreen
        tap(T("card.record.now")); repeat(8) { ShadowLooper.idleMainLooper(45, TimeUnit.MILLISECONDS) }; Shot.save(act.root, "tape-count", 0)
        var n = 0; while (r.step != RecordScreen.Step.TAPE && n++ < 200) ShadowLooper.idleMainLooper(20, TimeUnit.MILLISECONDS)
        act.root.run { measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY)); layout(0, 0, width, height) }
        val part = r.part!!; r.follow(s.clip(s.state.films[0].clipId)!!.roles[part.role].cues[0].startMs + 500); all().filterIsInstance<Meter>().forEach { it.level = 0.7f }; all().filterIsInstance<PuppetView>().forEach { it.jaw = 0.7f }
        assertTrue(all().any { it.background is Lamp }); Shot.save(act.root, "tape", 0); act.home()
    }

    /** Pages overlap while they change, but only as a picture: the old one can't be tapped or found, and is soon gone. */
    @Test fun nothingOldStaysBehind() {
        start(false); settle(); val old = act.root.getChildAt(0); tap(T("home.settings")); assertEquals(1, act.root.childCount); assertNotSame(old, act.root.getChildAt(0))
        act.onBackPressed(); act.go(HowToScreen(act)); act.back(); settle(); assertEquals(1, act.root.childCount); assertNull(old.parent)
        assertEquals("everything has arrived", emptyList<String>(), all().filter { it.isShown && (it.alpha < 0.4f || it.translationX != 0f || it.translationY != 0f) }.map { "$it ${it.alpha} ${it.translationX} ${it.translationY}" })
    }

    @Test fun textFollowsItsGround() {
        start(false); val s = object : Screen(act) { override val color = C.SKY; lateinit var a: TextView; lateinit var b: TextView; lateinit var c: TextView
            override fun content(): View { a = text("a"); b = text("b"); c = text("c"); return column(a, panel(b), panel(c, fill = C.VELVET)) } }
        act.go(s); settle(); assertEquals(listOf(C.PAPER, C.INK, C.PAPER), listOf(s.a, s.b, s.c).map { it.currentTextColor })
        for (k in C.PLAYERS + intArrayOf(C.TOMATO, C.TEAL, C.SKY, C.WHITE)) assertTrue(bright(k)); for (k in intArrayOf(C.INK, C.VELVET, C.NIGHT)) assertFalse(bright(k))
    }
}
