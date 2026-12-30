package com.flapjaw.game.editor

import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.Uri
import com.flapjaw.game.MainActivity
import com.flapjaw.game.audio.RATE
import com.flapjaw.game.model.*
import com.flapjaw.game.scenes.SceneBook
import com.flapjaw.game.ui.C
import org.robolectric.RuntimeEnvironment
import org.robolectric.shadows.ShadowMediaMetadataRetriever
import org.robolectric.shadows.util.DataSource
import java.io.File

/** A video in the gallery and the films made of it, in place of the four parts of [OwnVideo] that need a phone's codecs. */
object Fake {
    val video: Uri = Uri.parse("content://gallery/7"); val info = VideoInfo(600_000, 1920, 1080, 0, "video/avc", true)
    fun talk(vararg v: Pair<Int, Int>) = v.map { Cue(it.first * 1000, it.second * 1000) }
    val found = listOf(
        Scene(61_000, 103_000, 2, listOf(talk(2 to 6, 13 to 19, 30 to 34), talk(7 to 12, 20 to 28, 35 to 41)), 70_000, 0.9f),
        Scene(200_000, 268_000, 3, listOf(talk(1 to 9, 40 to 52), talk(10 to 22, 55 to 60), talk(24 to 38, 61 to 66)), 210_000, 0.7f),
        Scene(400_000, 425_000, 1, listOf(talk(3 to 9, 12 to 20)), 410_000, 0.4f))
    private val says = listOf(Triple(0, 1000, 4000), Triple(1, 5000, 8000), Triple(0, 9000, 12_000), Triple(1, 13_000, 17_500), Triple(2, 18_500, 23_000), Triple(0, 24_000, 28_000), Triple(2, 29_000, 32_000))
    /** A moment of a drawn film stands in for a photo. */
    fun photo(i: Int): Bitmap = Bitmap.createBitmap(640, 360, Bitmap.Config.ARGB_8888).also { b -> val s = SceneBook.scenes[i % SceneBook.scenes.size]; Canvas(b).apply { scale(0.8f, 0.8f); translate(0f, -90f); s.draw(this, s.clip.lengthMs / 3, FloatArray(s.clip.roles.size), -1) } }
    /** What making a scene leaves in the game's folder. */
    fun film(act: android.content.Context, ms: Int, title: String, heard: Talk = castOf(says) { listOf(110f, 210f, 165f)[it] }): Clip {
        val id = newClipId(); val dir = File(ClipStore.root(act), id).apply { mkdirs(); File(this, "video.mp4").writeText("video") }
        for (n in listOf("mix.pcm", "voice.pcm")) Pcm.write(File(dir, n), ShortArray(RATE * 36) { ((it % 200) * 30).toShort() })
        heard.write(File(dir, "voices.bin")); val roles = Voices.roles(heard, 0, ms).ifEmpty { listOf(Role("Voice 1", "", C.PLAYERS[0], emptyList())) }; val d = OwnVideo.dress(Draft(roles = roles, lengthMs = ms), title)
        ClipStore.keepDraft(act, id, d); val c = ClipStore.save(act, id, d, File(dir, "bed.part").apply { writeText("bed") })
        val ds = DataSource.toDataSource(act, Uri.fromFile(File(c.dir, "video.mp4"))); d.roles.forEachIndexed { i, r -> r.cues.maxByOrNull { it.endMs - it.startMs }?.let { ShadowMediaMetadataRetriever.addFrame(ds, (it.startMs + it.endMs) / 2 * 1000L, photo(i + 3)) } }
        File(c.dir, "still.jpg").outputStream().use { photo(3).compress(Bitmap.CompressFormat.JPEG, 90, it) }; return c
    }

    private val open = OwnVideo.open; private val scenes = OwnVideo.scenes; private val make = OwnVideo.make; private val bed = OwnVideo.bed
    fun on() {
        OwnVideo.open = { _, u, _ -> u to info }; OwnVideo.scenes = { _, _, _, step -> Scout.half = false; for (k in 0..2) step(k, 1f); found }; ClipStore.sound = { _, f, _ -> f.writeText("sound") }; OwnVideo.bed = { _, dir, _ -> File(dir, "bed.part").apply { writeText("bed") } }
        OwnVideo.make = { act, _, _, part, name, _ -> film(act, part.last - part.first, OwnVideo.title(name, ClipStore.videos(act).map { it.title })).also { ClipStore.setTry(act, it.id, true) } }
        val ds = DataSource.toDataSource(RuntimeEnvironment.getApplication(), video)
        (found.map { it.stillMs } + (0..4).map { 60_000 * (2 * it + 1) }).forEachIndexed { i, t -> ShadowMediaMetadataRetriever.addFrame(ds, t * 1000L, photo(i)) }
    }
    fun off() { OwnVideo.open = open; OwnVideo.scenes = scenes; OwnVideo.make = make; OwnVideo.bed = bed; ClipStore.sound = MediaKit::writeSound; Scout.half = false }
}
