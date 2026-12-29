package com.flapjaw.game.editor

import android.content.ContentValues
import android.content.Context
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.SystemClock
import android.provider.MediaStore
import android.view.Surface
import com.flapjaw.game.audio.Codec
import com.flapjaw.game.model.Clip
import com.flapjaw.game.model.ClipKind
import com.flapjaw.game.scenes.Acted
import com.flapjaw.game.scenes.SceneBook
import com.flapjaw.game.ui.at
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer
import kotlin.math.max

/** Makes an ordinary video of a finished film, picture and voices together, and puts it in the phone's gallery. Slow; off the main thread. */
object Movie {
    private const val FPS = 30
    private const val STALL_MS = 10_000L
    const val FOLDER = "Ververoo"

    /** [sound] is the film's mix as [Codec] keeps it. [step] hears how far it is, 0..1. */
    fun save(ctx: Context, clip: Clip, mouths: List<FloatArray>, sound: ByteArray, step: (Float) -> Unit): Uri {
        val dir = File(ctx.cacheDir, "movie").apply { deleteRecursively(); mkdirs() }
        try {
            val pcm = Codec.decode(sound); if (pcm.isEmpty()) throw IOException("no sound")
            val voices = File(dir, "sound.m4a"); MediaKit.writeSound(pcm, voices, dir); step(0.05f)
            val drawn = File(dir, "picture.mp4"); val far = { x: Float -> step(0.05f + 0.85f * x) }
            val picture = if (clip.kind == ClipKind.VIDEO) filmed(ctx, clip, drawn, far) else { draw(ctx, clip, mouths, drawn, far); drawn }
            val whole = File(dir, "film.mp4"); join(picture, clip.lengthMs * 1000L, voices, whole); step(0.95f)
            return publish(ctx, whole, clip.title).also { step(1f) }
        } finally { dir.deleteRecursively() }
    }

    /** The picture of an own video. Its file can start before the film does; only new frames get rid of that. */
    private fun filmed(ctx: Context, clip: Clip, out: File, step: (Float) -> Unit): File {
        val video = File(clip.dir, "video.mp4"); val info = MediaKit.probe(video) ?: throw IOException("no picture"); val offset = ClipStore.offsetMs(ctx, clip.dir!!)
        if (info.mime == "video/avc" && offset == 0) return video
        try { MediaKit.shrink(ctx, Uri.fromFile(video), info, offset * 1000L, (offset + clip.lengthMs) * 1000L, out, step); return out
        } catch (e: Exception) { if (offset > 0) throw e; android.util.Log.w("flapjaw", "can't re-encode, copying", e); return video }
    }

    /** The picture of a drawn film, frame by frame. */
    private fun draw(ctx: Context, clip: Clip, mouths: List<FloatArray>, out: File, step: (Float) -> Unit) {
        val acted = SceneBook.scene(clip.id) as? Acted
        if (acted != null && Reshoot.can(ctx)) try { return draw(clip, mouths, out, 1280, 960, step, acted) } catch (e: Exception) { android.util.Log.w("flapjaw", "photos instead of 3D", e) }
        try { draw(clip, mouths, out, 1280, 960, step) } catch (e: Exception) { android.util.Log.w("flapjaw", "a smaller picture", e); draw(clip, mouths, out, 640, 480, step) }
    }
    private fun draw(clip: Clip, mouths: List<FloatArray>, out: File, w: Int, h: Int, step: (Float) -> Unit, acted: Acted? = null) {
        var enc: MediaCodec? = null; var mux: MediaMuxer? = null; var surface: Surface? = null; var paint: Repaint? = null; var shoot: Reshoot? = null
        try {
            enc = MediaCodec.createEncoderByType("video/avc")
            enc.configure(MediaFormat.createVideoFormat("video/avc", w, h).apply {
                setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
                setInteger(MediaFormat.KEY_BIT_RATE, w * h * 5); setInteger(MediaFormat.KEY_FRAME_RATE, FPS); setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
            }, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            surface = enc.createInputSurface(); enc.start(); if (acted != null) shoot = Reshoot(acted, surface, w, h) else paint = Repaint(surface, w, h); mux = MediaMuxer(out.path, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            val b = MediaCodec.BufferInfo(); var to = -1
            fun drain(end: Boolean) {
                val since = SystemClock.elapsedRealtime()
                while (true) {
                    val o = enc.dequeueOutputBuffer(b, if (end) 5_000 else 0)
                    if (o == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) { to = mux.addTrack(enc.outputFormat); mux.start(); continue }
                    if (o < 0) { if (!end) return; if (SystemClock.elapsedRealtime() - since > STALL_MS) throw IOException("codec stalled"); continue }
                    if (b.size > 0 && b.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG == 0) mux.writeSampleData(to, enc.getOutputBuffer(o)!!.apply { position(b.offset); limit(b.offset + b.size) }, b)
                    enc.releaseOutputBuffer(o, false)
                    if (b.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) return
                }
            }
            val scene = SceneBook.scene(clip.id); val n = clip.lengthMs * FPS / 1000
            for (i in 0 until n) {
                val t = i * 1000 / FPS; val open = FloatArray(clip.roles.size) { mouths.getOrNull(it)?.at(t) ?: 0f }
                if (shoot != null) shoot.shoot(t, open, i * 1_000_000_000L / FPS)
                else { val p = paint!!; val c = try { p.input.lockHardwareCanvas() } catch (e: IllegalStateException) { p.input.lockCanvas(null) }
                    try { c.scale(w / 800f, h / 600f); scene.draw(c, t, open, -1) } finally { p.input.unlockCanvasAndPost(c) }
                    p.pass(i * 1_000_000_000L / FPS) }
                drain(false); step(i.toFloat() / n)
            }
            enc.signalEndOfInputStream(); drain(true); mux.stop()
        } finally { runCatching { enc?.release() }; runCatching { paint?.release() }; runCatching { shoot?.release() }; runCatching { surface?.release() }; runCatching { mux?.release() } }
    }

    /** One file from the picture of one and the sound of the other, both cut at [endUs]. */
    private fun join(picture: File, endUs: Long, sound: File, out: File) {
        val from = listOf(picture to "video/", sound to "audio/").map { (f, kind) -> MediaExtractor().apply {
            setDataSource(f.path); selectTrack((0 until trackCount).first { getTrackFormat(it).getString(MediaFormat.KEY_MIME).orEmpty().startsWith(kind) }) } }
        var mux: MediaMuxer? = null
        try {
            mux = MediaMuxer(out.path, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            val formats = from.map { it.getTrackFormat(it.sampleTrackIndex) }; val to = formats.map { mux.addTrack(it) }
            MediaKit.probe(picture)?.rotation?.takeIf { it != 0 }?.let { mux.setOrientationHint(it) }; mux.start()
            val room = formats.maxOf { if (it.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) it.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE) else 0 }
            val buf = ByteBuffer.allocateDirect(max(room, 4 shl 20)); val b = MediaCodec.BufferInfo()
            while (true) {
                val k = from.indices.filter { from[it].sampleTime >= 0 }.minByOrNull { from[it].sampleTime } ?: break; val ex = from[k]; val at = ex.sampleTime
                val n = ex.readSampleData(buf, 0); if (n < 0) break
                // Pictures come in the order of decoding, so an earlier one can follow
                if (at < endUs) { b.set(0, n, at, if (ex.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC != 0) MediaCodec.BUFFER_FLAG_KEY_FRAME else 0); mux.writeSampleData(to[k], buf, b) } else if (at > endUs + 1_000_000) ex.unselectTrack(ex.sampleTrackIndex)
                ex.advance()
            }
            mux.stop()
        } finally { from.forEach { it.release() }; runCatching { mux?.release() } }
    }

    /** Copies [film] to Movies/Ververoo. Before Android 10 this needs WRITE_EXTERNAL_STORAGE. */
    private fun publish(ctx: Context, film: File, title: String): Uri {
        val name = title.map { if (it.isLetterOrDigit() || it in " -\u200c") it else '-' }.joinToString("").trim().ifEmpty { "film" }
        val r = ctx.contentResolver; val v = ContentValues().apply { put(MediaStore.MediaColumns.TITLE, title); put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4") }
        if (Build.VERSION.SDK_INT < 29) {
            val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES), FOLDER).apply { mkdirs() }
            var f = File(dir, "$name.mp4"); var i = 2; while (f.exists()) f = File(dir, "$name ${i++}.mp4")
            try { film.copyTo(f) } catch (e: IOException) { f.delete(); throw e }
            @Suppress("DEPRECATION") v.put(MediaStore.MediaColumns.DATA, f.path); v.put(MediaStore.MediaColumns.DISPLAY_NAME, f.name)
            return r.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, v) ?: throw IOException("the gallery said no")
        }
        // These two columns are newer than our android.jar
        v.put(MediaStore.MediaColumns.DISPLAY_NAME, "$name.mp4"); v.put("relative_path", Environment.DIRECTORY_MOVIES + "/" + FOLDER); v.put("is_pending", 1)
        val uri = r.insert(MediaStore.Video.Media.getContentUri("external_primary"), v) ?: throw IOException("the gallery said no")
        try {
            (r.openOutputStream(uri) ?: throw IOException("the gallery is shut")).use { o -> film.inputStream().use { it.copyTo(o) } }
            r.update(uri, ContentValues().apply { put("is_pending", 0) }, null, null); return uri
        } catch (e: Exception) { r.delete(uri, null, null); throw e }
    }
}
