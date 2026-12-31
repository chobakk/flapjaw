package com.flapjaw.game.editor

import android.content.pm.ProviderInfo
import android.graphics.*
import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.net.Uri
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import com.flapjaw.game.*
import com.flapjaw.game.audio.RATE
import com.flapjaw.game.model.*
import com.flapjaw.game.ui.C
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import org.robolectric.shadows.ShadowMediaPlayer
import org.robolectric.shadows.util.DataSource
import java.io.File
import java.util.concurrent.CountDownLatch
import kotlin.math.sin

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xhdpi")
class EditorUiTest {
    private lateinit var act: MainActivity
    private val draft = Draft("The last ladder", "Two neighbours argue about a ladder that may or may not be on the moon.", listOf(
        Role("Martin", "Wants his soup back", C.PLAYERS[0], listOf(Cue(1000, 3200, "suspicious"), Cue(7000, 9500), Cue(15_000, 15_600))),
        Role("Mrs Okafor", "Knows too much", C.PLAYERS[1], listOf(Cue(3500, 6400, "very calm"), Cue(10_000, 13_800)))), 20_000, author = "Sam")

    @Before fun up() { ClipStore.canShow = { true }; ClipStore.sound = { _, f, _ -> f.writeText("sound") }; act = Shot.app() }
    @org.junit.After fun down() { ClipStore.sound = MediaKit::writeSound }

    private fun folder(id: String, d: Draft = draft): File = File(ClipStore.root(act), id).apply {
        mkdirs(); File(this, "video.mp4").writeText("video")
        Pcm.write(File(this, "mix.pcm"), ShortArray(RATE * d.lengthMs / 1000) { (6000 * sin(it / 30.0)).toInt().toShort() })
        Pcm.write(File(this, "voice.pcm"), ShortArray(RATE * d.lengthMs / 1000) { val t = it / 48; if (d.roles.any { r -> r.cues.any { c -> t in c.startMs..c.endMs } }) (9000 * sin(it / 5000.0) * sin(it / 20.0)).toInt().toShort() else 0 })
        val b = Bitmap.createBitmap(320, 240, Bitmap.Config.ARGB_8888); Canvas(b).apply { drawColor(C.LIME); drawCircle(110f, 120f, 60f, Paint().apply { color = C.TOMATO }); drawCircle(220f, 140f, 50f, Paint().apply { color = C.WHITE }) }
        File(this, "still.jpg").outputStream().use { b.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        ClipStore.keepDraft(act, id, d)
    }
    private fun saved(d: Draft = draft): Clip { val f = folder(newClipId(), d); return ClipStore.save(act, f.name, d, File(f, "bed.part").apply { writeText("bed") }) }
    private fun views(v: View = act.root): List<View> = listOf(v) + if (v is ViewGroup) (0 until v.childCount).flatMap { views(v.getChildAt(it)) } else emptyList()
    private fun named(s: String) = views().last { it.contentDescription == s || (it as? TextView)?.text?.toString() == s }
    private fun tap(s: String) { named(s).performClick(); settle() }
    private fun settle() = repeat(6) { Thread.sleep(40); ShadowLooper.idleMainLooper() }
    private fun shot(name: String) { settle(); Shot.save(act.root, "editor_$name") }
    /** No text may be cut off and nothing that can be tapped may be under 48dp. */
    private fun check(where: String) = views().filter { it.isShown && it.width > 0 }.forEach { v ->
        if (v is TextView && v.layout != null && v !is android.widget.EditText) { val need = v.layout.height + v.compoundPaddingTop + v.compoundPaddingBottom; assertTrue("$where: '${v.text}' $need > ${v.height}", need <= v.height + 2) }
        if (v.isClickable && v.hasOnClickListeners()) assertTrue("$where: '${v.contentDescription ?: (v as? TextView)?.text}' ${v.width}x${v.height}", v.height >= 96 && v.width >= 96)
    }
    private fun drag(v: View, x0: Float, y0: Float, x1: Float, y1: Float) {
        val t = SystemClock.uptimeMillis()
        fun e(a: Int, x: Float, y: Float) = MotionEvent.obtain(t, t + 10, a, x, y, 0).also { v.dispatchTouchEvent(it); it.recycle() }
        e(MotionEvent.ACTION_DOWN, x0, y0); if (x0 != x1 || y0 != y1) for (i in 1..10) e(MotionEvent.ACTION_MOVE, x0 + (x1 - x0) * i / 10, y0 + (y1 - y0) * i / 10); e(MotionEvent.ACTION_UP, x1, y1); settle()
    }

    @Test fun lists() {
        act.go(ClipsScreen(act)); shot("clips_empty")
        act.home(); saved(); saved(draft.copy(title = "A title that takes all forty letters ok", author = "")); folder("half", draft.copy(title = "")); act.go(ClipsScreen(act)); shot("clips"); check("clips")
        views().last { it.isClickable && it.contentDescription?.startsWith("The last ladder, Voices: 2 · 0:20\nBy Sam\nToday") == true }.performClick(); settle(); shot("clip"); check("clip")
        tap("Share"); shot("share_reminder"); tap("I may share it")
        val sent = Shadows.shadowOf(act).nextStartedActivity.getParcelableExtra<android.content.Intent>(android.content.Intent.EXTRA_INTENT)!!; val uri = sent.getParcelableExtra<Uri>(android.content.Intent.EXTRA_STREAM)!!
        assertEquals("The last ladder.flap", uri.lastPathSegment); assertEquals(uri, sent.clipData!!.getItemAt(0).uri); assertTrue(sent.flags and android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
        val p = Robolectric.buildContentProvider(FlapProvider::class.java).create(ProviderInfo().apply { authority = FlapProvider.AUTHORITY }).get()
        val c = p.query(uri, null, null, null, null)!!; c.moveToFirst(); assertEquals("The last ladder.flap", c.getString(0)); assertTrue(c.getLong(1) > 0); assertNotNull(p.openFile(uri, "r")); c.close()
        for (bad in listOf("..%2f..%2fshared_prefs%2fflapjaw.xml/x", "nope/x", "")) assertThrows(java.io.FileNotFoundException::class.java) { p.openFile(Uri.parse("content://${FlapProvider.AUTHORITY}/$bad"), "r") }
        assertThrows(java.io.FileNotFoundException::class.java) { p.openFile(uri, "rw") }
        tap("Delete"); shot("delete"); tap("Delete"); assertEquals(1, ClipStore.videos(act).size)
    }

    @Test fun editorTabs() {
        folder("abc"); act.go(EditorScreen(act, "abc")); settle(); shot("lines"); check("lines")
        val t = views().filterIsInstance<Tracks>().single(); val u = 2f; fun x(ms: Int) = t.x(ms)
        val row0 = t.y(0); val row1 = t.y(1)
        fun cues(r: Int) = t.let { val f = Tracks::class.java.getDeclaredField("edit"); f.isAccessible = true; (f.get(it) as Editing).now.roles[r].cues.map { c -> c.startMs to c.endMs } }
        drag(t, x(2000), row0, x(2000), row0); assertEquals(Pick(0, 0), t.pick); shot("lines_picked")
        drag(t, x(3200) + 30 * u, row0, x(4200) + 30 * u, row0); assertEquals(1000, cues(0)[0].first); assertEquals(4200, cues(0)[0].second, 60)
        drag(t, x(2000), row0, x(2000), row1); assertEquals(Pick(1, 0), t.pick); assertEquals(2, cues(0).size); assertEquals(3, cues(1).size)
        tap("Undo"); tap("Undo"); assertEquals(draft.roles[0].cues.map { it.startMs to it.endMs }, views().filterIsInstance<Tracks>().single().let { cues(0) })
        val t2 = views().filterIsInstance<Tracks>().single(); drag(t2, t2.x(2000), row0, t2.x(2000), row0); tap(T("own.window_exact")); shot("line_sheet"); check("sheet"); tap("Done"); tap(T("own.window_give")); tap("Mrs Okafor"); assertEquals(Pick(1, 0), t2.pick)
        tap("Voices"); shot("voices"); check("voices"); tap("Add a voice"); tap("Story"); shot("story"); check("story"); tap("Sound"); shot("sound"); check("sound")
        // In the background and back, as after the system closed the app
        act.top!!.paused(); act.home(); act.go(EditorScreen(act, "abc")); tap("Voices"); assertNotNull(named("Voice 1"))
        tap("Save"); shot("need_lines"); assertEquals(1, ClipStore.unfinished(act).size)
    }
    private fun assertEquals(want: Int, got: Int, near: Int) = assertTrue("$got, not $want", kotlin.math.abs(want - got) <= near)

    @Config(qualifiers = "w360dp-h640dp-xhdpi") @Test fun sixRolesOnASmallScreenInALongRightToLeftLanguage() {
        val long = T.english().mapValues { (_, v) -> v + " " + "سلام".repeat(1 + v.length / 10) }; T.userFile(act, "fa").writeText(org.json.JSONObject(long).toString()); act.prefs.language = "fa"; T.load(act, "fa")
        try {
            val many = draft.copy(roles = (0..5).map { Role("Character name $it", "", C.PLAYERS[it], listOf(Cue(1000 + it * 1500, 2400 + it * 1500, "hint"))) }); val c = saved(many); folder("abc", many)
            act.go(ClipScreen(act, c.id)); shot("rtl_clip"); check("rtl clip"); act.home(); act.go(ClipsScreen(act)); shot("rtl_clips"); check("rtl clips"); act.home()
            act.go(EditorScreen(act, "abc")); shot("rtl_lines"); check("rtl lines")
            for (n in listOf("voices", "story", "sound")) { tap(T("editor.$n")); shot("rtl_$n"); check("rtl $n") }
            act.home(); act.go(PartScreen(act, Uri.parse("content://x/y"), VideoInfo(900_000, 1920, 1080, 0, "video/avc", true)) { _, _ -> }); shot("rtl_part"); check("rtl part")
        } finally { act.prefs.language = "en"; T.load(act, "en") }
    }

    @Test fun choosingAPart() {
        act.go(PartScreen(act, Uri.parse("content://x/y"), VideoInfo(200_000, 1920, 1080, 0, "video/avc", true)) { _, _ -> }); settle()
        val s = views().filterIsInstance<PartStrip>().single()
        s.peaks = FloatArray(10_001) { (0.5f + 0.5f * sin(it / 90f)) * (0.5f + 0.5f * sin(it / 7f)) }
        for (i in s.pics.indices) s.pics[i] = Bitmap.createBitmap(160, 90, Bitmap.Config.ARGB_8888).apply { eraseColor(C.PLAYERS[i]) }
        s.invalidate(); shot("part"); check("part")
        drag(s, s.width * 0.265f + 20, 200f, s.width * 0.6f, 200f); assertTrue("${s.end}", s.end > 100_000); shot("part_moved")
        val gate = CountDownLatch(1); (act.top as Layered).task("Looking for voices. This can take a minute.", { step -> step("Looking for voices. This can take a minute.", 0.6f); gate.await(); 1 }) { _, _ -> fail("cancelled work must not report") }
        shot("progress"); assertTrue(act.top!!.backPressed()); gate.countDown(); settle(); assertFalse(act.top!!.backPressed())
    }

    @Test fun videoFollowsTheClock() {
        val src = DataSource.toDataSource("film"); ShadowMediaPlayer.addMediaInfo(src, ShadowMediaPlayer.MediaInfo(10_000, 0)); var mp: MediaPlayer? = null
        val pane = MoviePane(act, 0f) { mp = it; it.setDataSource("film") }; act.root.addView(pane); settle()
        pane.onSurfaceTextureAvailable(SurfaceTexture(0), 100, 100); settle(); val sh = Shadows.shadowOf(mp!!)
        pane.show(4000, false); settle(); assertEquals(4000, mp!!.currentPosition); assertFalse(mp!!.isPlaying)
        pane.show(5000, true); settle(); pane.show(5100, true); assertTrue(mp!!.isPlaying); assertEquals(0f, sh.leftVolume)
        pane.show(2000, false); settle(); assertFalse(mp!!.isPlaying); assertEquals(2000, mp!!.currentPosition)
        pane.show(9990, true); settle(); assertFalse("must hold the last frame", mp!!.isPlaying)
        // Surface lost in the background, then back
        assertTrue(pane.onSurfaceTextureDestroyed(SurfaceTexture(0))); pane.show(3000, false); pane.onSurfaceTextureAvailable(SurfaceTexture(0), 100, 100); settle(); assertEquals(3000, mp!!.currentPosition)
        // No decoder free: tried twice more before it says so
        repeat(2) { val was = mp; Shadows.shadowOf(was!!).invokeErrorListener(1, 0); ShadowLooper.idleMainLooper(3, java.util.concurrent.TimeUnit.SECONDS); assertNotSame(was, mp); pane.show(3000, false); settle(); assertEquals(3000, mp!!.currentPosition); assertTrue(pane.settled) }
        Shadows.shadowOf(mp!!).invokeErrorListener(1, 0); settle(); pane.show(3100, true); shot("video_bad"); assertEquals("This phone can't show this video.", (pane.getChildAt(0) as TextView).text)
        val broken = MoviePane(act, 0f) { throw java.io.IOException() }; broken.onSurfaceTextureAvailable(SurfaceTexture(0), 1, 1); broken.show(0, true); broken.release()
    }
}
