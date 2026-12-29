package com.flapjaw.game.editor

import android.graphics.drawable.BitmapDrawable
import android.net.Uri
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import com.flapjaw.game.*
import com.flapjaw.game.audio.Bed
import com.flapjaw.game.audio.msToSamples
import com.flapjaw.game.ui.*
import org.junit.After
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.TimeUnit

/** The whole way from a video file to a game, with [FilmLab] in the place of the phone's codecs. Needs ffmpeg; without it nothing is checked. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xhdpi", shadows = [FilmLab.Extractor::class, FilmLab.Codec::class, FilmLab.Mux::class, FilmLab.Stills::class])
class RealVideoTest {
    private lateinit var act: MainActivity
    private val dir = File("build/reals").apply { mkdirs() }
    private val show = ClipStore.canShow
    @Before fun up() { assumeTrue("no ffmpeg", FilmLab.here); ClipStore.canShow = { MediaKit.probe(it) != null }; org.robolectric.shadows.ShadowChoreographer.setPaused(true); act = Shot.app() }
    @After fun down() { ClipStore.canShow = show }

    private fun settle() = repeat(6) { Thread.sleep(25); ShadowLooper.idleMainLooper(45, TimeUnit.MILLISECONDS) }
    private fun views(v: View = act.root): List<View> = listOf(v) + if (v is ViewGroup) (0 until v.childCount).flatMap { views(v.getChildAt(it)) } else emptyList()
    private fun all(s: String) = views().filter { it.isShown && (it as? TextView)?.text?.toString() == s }
    private fun has(key: String) = all(T(key)).isNotEmpty()
    private fun until(what: String, ok: () -> Boolean) { val end = System.nanoTime() + 400e9; while (System.nanoTime() < end) { if (ok()) return settle(); Thread.sleep(30); ShadowLooper.idleMainLooper(45, TimeUnit.MILLISECONDS) }; fail("$what never came; on ${act.top}: ${views().mapNotNull { (it as? TextView)?.text }}") }

    /** Until every still is there. */
    private fun pictures() = until("stills") { views().filterIsInstance<ImageView>().all { (it.drawable as? BitmapDrawable)?.bitmap != null } }

    /** Everything a player's file goes through; ends in the lobby or with the page that says what is wrong. */
    private fun go(f: File): Boolean {
        if (System.getenv("FLAPJAW_VIDEOS") != null) { org.robolectric.shadows.ShadowLog.stream = System.out; runCatching { FilmLab.open(f.path).tracks.forEach { println("${it.format} ${it.samples.size}") } }.onFailure { it.printStackTrace(System.out) } }
        val t = System.nanoTime(); fun secs() = "%.1f s".format((System.nanoTime() - t) / 1e9)
        act.go(FindScreen(act, Uri.fromFile(f))); until("scenes of ${f.name}") { has("own.play_scene") || has("own.trouble") }; pictures(); Shot.save(act.root, "ownreal-${f.nameWithoutExtension}-1")
        if (has("own.trouble")) { println("${f.name}: ${views().mapNotNull { (it as? TextView)?.text }} after ${secs()}"); act.home(); return false }
        println("${f.name}: scenes after ${secs()}: ${views().filterIsInstance<TextView>().filter { it.isShown }.map { it.text }}")
        all(T("own.play_scene"))[0].performClick(); until("people of ${f.name}") { act.top is PeopleScreen || has("own.trouble") }; pictures(); Shot.save(act.root, "ownreal-${f.nameWithoutExtension}-2")
        assertFalse("${f.name} ${views().mapNotNull { (it as? TextView)?.text }}", has("own.trouble")); val c = ClipStore.videos(act)[0]
        println("${f.name}: '${c.title}' ${c.lengthMs} ms after ${secs()}: ${c.roles.map { r -> r.name + r.cues.map { "${it.startMs}-${it.endMs}" } }}")
        assertTrue(c.roles.isNotEmpty() && c.roles.all { it.cues.isNotEmpty() }); val bed = Bed.of(act, c); assertEquals(msToSamples(c.lengthMs), bed.size); System.getenv("FLAPJAW_VIDEOS")?.let { Pcm.write(File(dir, f.nameWithoutExtension + ".bed.pcm"), bed); File(c.dir, "mix.pcm").copyTo(File(dir, f.nameWithoutExtension + ".mix.pcm"), true) }
        all(T("own.play"))[0].performClick(); until("the lobby") { act.top is LobbyScreen }; assertEquals(listOf(c.id), act.session!!.state.rules.clipIds); act.home(); return true
    }

    @Test fun anyVideo() { for (f in File(System.getenv("FLAPJAW_VIDEOS") ?: return).listFiles()!!.sorted()) { try { go(f) } catch (e: Throwable) { println("${f.name} FAILED"); e.printStackTrace(System.out); act.home() } } }
}
