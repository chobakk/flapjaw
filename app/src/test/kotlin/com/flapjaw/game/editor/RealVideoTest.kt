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
@Config(qualifiers = "w411dp-h891dp-xhdpi", shadows = [FilmLab.Extractor::class, FilmLab.Codec::class, FilmLab.Mux::class, FilmLab.Stills::class, FilmLab.Paper::class, FilmLab.Brush::class])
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
    private fun go(f: File, scene: Int = 0): Boolean {
        if (System.getenv("FLAPJAW_VIDEOS") != null) { org.robolectric.shadows.ShadowLog.stream = System.out; runCatching { FilmLab.open(f.path).apply { warm() }.tracks.forEach { println("${it.format} ${it.samples.size}") } }.onFailure { it.printStackTrace(System.out) } }
        val t = System.nanoTime(); fun secs() = "%.1f s".format((System.nanoTime() - t) / 1e9)
        act.go(FindScreen(act, Uri.fromFile(f))); until("scenes of ${f.name}") { has("own.play_scene") || has("own.trouble") }; pictures(); Shot.save(act.root, "ownreal-${f.nameWithoutExtension}-1")
        if (has("own.trouble")) { println("${f.name}: ${views().mapNotNull { (it as? TextView)?.text }} after ${secs()}"); act.home(); return false }
        println("${f.name}: scenes after ${secs()}: ${views().filterIsInstance<TextView>().filter { it.isShown }.map { it.text }}")
        all(T("own.play_scene")).let { it[scene.coerceAtMost(it.size - 1)] }.performClick(); until("people of ${f.name}") { act.top is PeopleScreen || has("own.trouble") }; pictures(); Shot.save(act.root, "ownreal-${f.nameWithoutExtension}-2")
        assertFalse("${f.name} ${views().mapNotNull { (it as? TextView)?.text }}", has("own.trouble")); val c = ClipStore.videos(act)[0]
        println("${f.name}: '${c.title}' ${c.lengthMs} ms after ${secs()}: ${c.roles.map { r -> r.name + r.cues.map { "${it.startMs}-${it.endMs}" } }}")
        assertTrue(c.roles.isNotEmpty() && c.roles.all { it.cues.isNotEmpty() }); val bed = Bed.of(act, c); assertEquals(msToSamples(c.lengthMs), bed.size); System.getenv("FLAPJAW_VIDEOS")?.let { Pcm.write(File(dir, f.nameWithoutExtension + ".bed.pcm"), bed); File(c.dir, "mix.pcm").copyTo(File(dir, f.nameWithoutExtension + ".mix.pcm"), true) }
        all(T("own.play"))[0].performClick(); until("the lobby") { act.top is LobbyScreen }; assertEquals(listOf(c.id), act.session!!.state.rules.clipIds); act.home(); return true
    }

    /** Forty seconds, eight shots of five; two real people (the networks are not taken in by made-up ones) talk from 10.2 to 19.3 s and from 25.2 on. Filmed upright. */
    private fun talkingFilm(): File {
        val pcm = File(dir, "talk.pcm"); val film = File(dir, "Two friends.mp4"); val x = ShortArray(NET_RATE * 40)
        val talk = File(dir, "two.pcm").also { FilmLab.run("ffmpeg", "-y", "-v", "error", "-i", "app/src/test/sound/two.ogg", "-ar", "$NET_RATE", "-ac", "1", "-f", "s16le", it.path) }.let { Pcm.read(it) }
        for (from in listOf(10_200, 25_200)) talk.copyInto(x, from * 16)
        Pcm.write(pcm, x); val shots = listOf("testsrc2", "smptebars", "mandelbrot", "testsrc", "smptehdbars", "yuvtestsrc", "testsrc2", "rgbtestsrc")
        FilmLab.run("ffmpeg", "-y", "-v", "error", *shots.flatMap { listOf("-f", "lavfi", "-t", "5", "-i", "$it=s=320x180:r=25") }.toTypedArray(), "-f", "s16le", "-ar", "$NET_RATE", "-ac", "1", "-i", pcm.path,
            "-filter_complex", shots.indices.joinToString("") { "[$it:v]format=yuv420p,setsar=1[v$it];" } + shots.indices.joinToString("") { "[v$it]" } + "concat=n=${shots.size}[v]", "-map", "[v]", "-map", "${shots.size}:a", "-c:v", "libx264", "-preset", "ultrafast", "-g", "125", "-c:a", "aac", "$film.mp4")
        FilmLab.run("ffmpeg", "-y", "-v", "error", "-display_rotation", "-90", "-i", "$film.mp4", "-c", "copy", film.path); return film
    }
    @Test fun aVideoOfTwoPeopleTalking() {
        val film = talkingFilm(); assertTrue(go(film, 1)); assertTrue("the player's own video was deleted", film.exists()); val c = ClipStore.videos(act).single(); val d = ClipStore.draft(act, c.id)!!
        assertEquals(2, c.roles.size); assertEquals("${c.lengthMs}: not from cut to cut", 0, c.lengthMs % 5000); assertEquals(setOf(T("editor.low_voice"), T("editor.high_voice")), c.roles.map { it.name }.toSet()); assertEquals(d.roles, c.roles)
        for (r in c.roles) for (q in r.cues) assertTrue("${r.name} $q", q.startMs in 0 until q.endMs && q.endMs <= c.lengthMs)
        // Each of them has a wave to speak over
        val waves = com.flapjaw.game.audio.Waves.of(act, c); assertEquals(2, waves.size)
        c.roles.forEachIndexed { i, r -> for (q in r.cues) assertTrue("${r.name} $q", (q.startMs / 20 until q.endMs / 20).maxOf { waves[i].getOrElse(it) { 0f } } > 0.3f) }
        // Their voices are gone from the lines
        fun loud(x: ShortArray) = c.roles.flatMap { it.cues }.sumOf { q -> x.copyOfRange(msToSamples(q.startMs), msToSamples(q.endMs)).sumOf { it.toDouble() * it } }
        val left = loud(Bed.of(act, c)) / loud(Pcm.read(File(c.dir, "mix.pcm"))); assertTrue("$left of the voices is left", left < 0.1)
    }

    /** What a phone films in 4K would be too large for a room, and too much for older phones in it. */
    @Test fun largeVideosAreMadeSmaller() {
        val film = File(dir, "uhd.mp4"); FilmLab.run("ffmpeg", "-y", "-v", "error", "-f", "lavfi", "-i", "testsrc2=s=3840x2160:r=5:d=4", "-c:v", "libx264", "-preset", "ultrafast", film.path); val u = Uri.fromFile(film); val out = File(dir, "uhd-out.mp4")
        MediaKit.picture(act, u, MediaKit.probe(act, u)!!, 1000, 3000, out) {}; val o = MediaKit.probe(out)!!; assertEquals(1920 to 1080, o.width to o.height); assertEquals("video/avc", o.mime)
    }
    /** As browsers record: the file doesn't say how long it is. And a kind this phone can't decode is refused at once. */
    @Test fun filesWithoutALength() {
        val film = File(dir, "live.webm"); FilmLab.run("ffmpeg", "-y", "-v", "error", "-f", "lavfi", "-i", "testsrc2=s=320x180:r=10:d=6", "-c:v", "libvpx-vp9", "-deadline", "realtime", "-f", "webm", "-live", "1", film.path); assumeTrue(film.length() > 0)
        assertEquals(5900f, MediaKit.probe(act, Uri.fromFile(film))!!.durationMs.toFloat(), 100f)
        val odd = File(dir, "odd.avi"); FilmLab.run("ffmpeg", "-y", "-v", "error", "-f", "lavfi", "-i", "testsrc2=s=320x180:r=10:d=6", "-c:v", "mjpeg", odd.path); assertThrows(NoDecoder::class.java) { OwnVideo.open(act, Uri.fromFile(odd)) {} }
    }

    /** All videos of a folder, to look at what comes out: FLAPJAW_VIDEOS=folder ./build.sh test RealVideoTest */
    @Test fun anyVideo() { for (f in File(System.getenv("FLAPJAW_VIDEOS") ?: return).listFiles()!!.sorted()) { try { go(f) } catch (e: Throwable) { println("${f.name} FAILED"); e.printStackTrace(System.out); act.home() } } }
}
