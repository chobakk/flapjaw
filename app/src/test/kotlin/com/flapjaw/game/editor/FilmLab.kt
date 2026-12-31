package com.flapjaw.game.editor

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.SurfaceTexture
import android.media.*
import android.net.Uri
import android.view.Surface
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.shadow.api.Shadow
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Arrays
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * The phone's extractor, codecs and muxer, played by ffmpeg, so that tests can send real videos through all of [MediaKit]
 * and [Eye]. A sample is as large as in the file but only says which one it is. Only true to what the app relies on: how a
 * real codec behaves is for the checks in app/src/device.
 */
object FilmLab {
    val here by lazy { runCatching { run("ffprobe", "-version"); run("ffmpeg", "-version") }.isSuccess }
    /** What the encoder made, by the number in its samples. */
    val sounds = ArrayList<ShortArray>()
    private val seen = HashMap<String, Reel>()
    @Synchronized fun open(path: String): Reel { val f = File(path); if (!f.exists()) throw IOException("no file"); return seen.getOrPut("$path ${f.length()} ${f.lastModified()}") { Reel(f) } }
    fun reel(n: Int) = seen.values.first { it.n == n }
    private var count = 0

    class Sample(val us: Long, val size: Int, val key: Boolean, val reel: Int, val at: Int)
    class Track(val format: MediaFormat, val samples: List<Sample>)

    /** A video file: a real one, or one that [Mux] wrote, which only names the samples in it. */
    class Reel(val file: File) {
        val n = ++count; val tracks = ArrayList<Track>(); var rate = 0; var channels = 0
        private val shown: LongArray
        init {
            if (file.inputStream().use { i -> ByteArray(4).also { i.read(it) } }.contentEquals("MUX\n".toByteArray())) {
                for (t in file.readText().split("\nTRACK ").drop(1)) { val l = t.trim().lines(); val f = l[0].split(' ')
                    val s = l.drop(1).map { it.split(' ') }.map { Sample(it[0].toLong(), it[1].toInt(), it[2] == "1", it[3].toInt(), it[4].toInt()) }
                    tracks += Track(format(f[0], f[1].toInt(), f[2].toInt(), f[3].toInt(), (s.maxOfOrNull { it.us } ?: 0) + 33_000), s) }
                shown = LongArray(0)
            } else {
                val s = run("ffprobe", "-v", "error", "-show_entries", "stream=index,codec_type,codec_name,width,height,sample_rate,channels,duration:stream_side_data=rotation:format=duration", "-of", "json", file.path)
                fun num(o: org.json.JSONObject, k: String) = o.optString(k).toDoubleOrNull() ?: 0.0
                val j = org.json.JSONObject(s); val all = num(j.optJSONObject("format") ?: org.json.JSONObject(), "duration"); val list = j.optJSONArray("streams") ?: org.json.JSONArray(); val by = HashMap<Int, ArrayList<Sample>>()
                for (l in run("ffprobe", "-v", "error", "-show_entries", "packet=stream_index,pts_time,size,flags", "-of", "csv=p=0", file.path).lines()) { val p = l.split(','); val t = p.getOrNull(1)?.toDoubleOrNull() ?: continue
                    by.getOrPut(p[0].toInt()) { ArrayList() }.let { it += Sample(Math.round(t * 1e6), p[2].toInt(), 'K' in p[3], n, it.size) } }
                var pictures = emptyList<Sample>()
                for (o in (0 until list.length()).map { list.getJSONObject(it) }) { val kind = o.getString("codec_type"); val q = by[o.getInt("index")] ?: continue; if (kind != "video" && kind != "audio") continue
                    val us = ((num(o, "duration").takeIf { it > 0 } ?: all) * 1e6).toLong()
                    if (kind == "video") { val turn = o.optJSONArray("side_data_list")?.let { a -> (0 until a.length()).map { a.getJSONObject(it) }.firstOrNull { it.has("rotation") }?.getInt("rotation") } ?: 0
                        if (pictures.isEmpty()) pictures = q; tracks += Track(format("video/" + (mapOf("h264" to "avc", "hevc" to "hevc", "mpeg4" to "mp4v-es", "vp9" to "x-vnd.on2.vp9")[o.getString("codec_name")] ?: "unheard-of"), o.getInt("width"), o.getInt("height"), (-turn + 360) % 360, us), q)
                    } else { rate = o.getInt("sample_rate"); channels = o.getInt("channels"); tracks += Track(format("audio/mp4a-latm", rate, channels, 0, us), q) } }
                shown = pictures.map { it.us }.sorted().toLongArray()
            }
        }
        private fun format(mime: String, a: Int, b: Int, turn: Int, us: Long) = (if (mime.startsWith("video")) MediaFormat.createVideoFormat(mime, a, b).apply { if (turn != 0) setInteger("rotation-degrees", turn) } else MediaFormat.createAudioFormat(mime, a, b)).apply { setLong(MediaFormat.KEY_DURATION, us) }
        /** All pictures, 96x54 and planar. */
        private val pictures by lazy { RandomAccessFile(File.createTempFile("reel", ".yuv").apply { deleteOnExit(); run("ffmpeg", "-y", "-v", "fatal", "-noautorotate", "-i", file.path, "-map", "0:v:0", "-vf", "scale=96:54,format=yuv420p", "-fps_mode", "passthrough", "-f", "rawvideo", path) }, "r") }
        private val pcm by lazy { RandomAccessFile(File.createTempFile("reel", ".pcm").apply { deleteOnExit(); run("ffmpeg", "-y", "-v", "fatal", "-i", file.path, "-map", "0:a:0", "-f", "s16le", path) }, "r") }
        /** Decodes everything now, so that it doesn't count as the app's time. */
        fun warm() { if (shown.isNotEmpty()) pictures; if (channels > 0) pcm }
        /** Null for one that ffmpeg couldn't decode. */
        @Synchronized fun picture(us: Long): ByteArray? { val i = Arrays.binarySearch(shown, us); if (i < 0 || (i + 1) * SIZE > pictures.length()) return null; pictures.seek(i.toLong() * SIZE); return ByteArray(SIZE).also { pictures.readFully(it) } }
        @Synchronized fun sound(at: Int): ByteArray { val s = tracks.first { it.format.getString("mime")!!.startsWith("audio") }.samples; val from = Math.round((s[at].us - s[0].us) * rate / 1e6); val to = if (at + 1 < s.size) Math.round((s[at + 1].us - s[0].us) * rate / 1e6) else from + 1024
            val a = min(from * 2 * channels, pcm.length()); val b = min(to * 2 * channels, pcm.length()); pcm.seek(a); return ByteArray((b - a).toInt()).also { pcm.readFully(it) } }
        companion object { const val SIZE = 96L * 54 * 3 / 2; private fun ByteArray(n: Long) = ByteArray(n.toInt()) }
    }

    fun run(vararg c: String): String { val p = ProcessBuilder(*c).redirectError(ProcessBuilder.Redirect.DISCARD).redirectInput(ProcessBuilder.Redirect.from(File("/dev/null"))).apply { environment().remove("LD_LIBRARY_PATH") }.start(); val s = p.inputStream.bufferedReader().readText(); p.waitFor(); return s }
    fun path(uri: Uri) = if (uri.scheme == "file") uri.path!! else throw IOException("$uri")

    @Implements(MediaExtractor::class) class Extractor {
        private var reel: Reel? = null; private var on = -1; private var i = 0
        private val all get() = reel!!.tracks[on].samples; private val now get() = if (on < 0) null else all.getOrNull(i)
        @Implementation fun __constructor__() {}
        @Implementation fun setDataSource(ctx: Context, uri: Uri, h: Map<String, String>?) { reel = open(path(uri)); if (reel!!.tracks.isEmpty()) throw IOException("not media") }
        @Implementation fun setDataSource(path: String) { reel = open(path) }
        /** A file inside the app, which ffmpeg gets as a file of its own. */
        @Implementation fun setDataSource(fd: java.io.FileDescriptor, from: Long, n: Long) { val b = ByteArray(n.toInt()); java.io.FileInputStream(fd).channel.read(ByteBuffer.wrap(b), from)
            val f = File(System.getProperty("java.io.tmpdir"), "reel-${b.contentHashCode()}"); if (!f.exists()) { f.writeBytes(b); f.deleteOnExit() }; reel = open(f.path) }
        @Implementation fun getTrackCount() = reel!!.tracks.size
        @Implementation fun getTrackFormat(t: Int) = MediaFormat(reel!!.tracks[t].format)
        @Implementation fun selectTrack(t: Int) { on = t; i = 0 }
        @Implementation fun seekTo(us: Long, mode: Int) {
            val sync = all.indices.filter { all[it].key }; val before = sync.lastOrNull { all[it].us <= us }; val after = sync.firstOrNull { all[it].us >= us }
            i = when (mode) { MediaExtractor.SEEK_TO_PREVIOUS_SYNC -> before ?: after; MediaExtractor.SEEK_TO_NEXT_SYNC -> after; else -> if (before == null || after != null && all[after].us - us < us - all[before].us) after else before } ?: all.size
        }
        @Implementation fun advance(): Boolean { i++; return now != null }
        @Implementation fun getSampleTime() = now?.us ?: -1
        @Implementation fun getSampleFlags() = if (now?.key == true) 1 else 0
        @Implementation fun readSampleData(b: ByteBuffer, at: Int): Int { val s = now ?: return -1; val n = max(16, s.size); require(b.capacity() - at >= n) { "sample of $n bytes" }; b.clear(); b.order(ByteOrder.BIG_ENDIAN).putInt(at, s.reel).putInt(at + 4, s.at).putLong(at + 8, s.us); b.limit(at + n); return n }
        @Implementation fun release() { reel = null }
    }

    private class Out(val us: Long, val flags: Int, val bytes: ByteArray?, val picture: ByteArray? = null, val size: Int = bytes?.size ?: 0, val name: IntArray = intArrayOf(0, 0, 0))

    @Implements(MediaCodec::class) class Codec {
        var mime = ""; var makes = false; private var format = MediaFormat(); private val ins by lazy { Array<ByteBuffer>(3) { ByteBuffer.allocateDirect(if (makes) 8192 else 6 shl 20) } }; private val free = ArrayList(listOf(0, 1, 2))
        private val held = ArrayList<Out>(); private val ready = ArrayList<Out>(); private val lent = HashMap<Int, Out>(); private var next = 0; private var told = false; private var ended = false; private var keyUs = -9_000_000L
        companion object {
            /** The encoder with a surface to paint on, and the picture last put where [Repaint] takes it from. */
            private var canvas: Codec? = null; private var shown: Out? = null
            fun paint(ns: Long) { val o = shown ?: return; canvas?.apply { val key = ns / 1000 - keyUs >= 1_000_000; if (key) keyUs = ns / 1000; ready += Out(ns / 1000, if (key) 1 else 0, null, size = format.getInteger(MediaFormat.KEY_BIT_RATE) / 8 / 30, name = o.name) } }
            private fun make(mime: String, enc: Boolean): MediaCodec { if (mime == "video/unheard-of") throw IllegalArgumentException("no codec"); return Shadow.newInstanceOf(MediaCodec::class.java).also { Shadow.extract<Codec>(it).apply { this.mime = mime; makes = enc } } }
            @Implementation @JvmStatic fun createDecoderByType(mime: String) = make(mime, false)
            @Implementation @JvmStatic fun createEncoderByType(mime: String) = make(mime, true)
        }
        @Implementation fun configure(f: MediaFormat, s: Surface?, c: MediaCrypto?, flags: Int) { format = f }
        @Implementation fun createInputSurface() = Surface(SurfaceTexture(0)).also { canvas = this }
        @Implementation fun start() {}
        @Implementation fun release() {}
        @Implementation fun getOutputFormat() = MediaFormat(format)
        @Implementation fun dequeueInputBuffer(us: Long) = if (ended || ready.size > 4 || free.isEmpty()) -1 else free.removeAt(0)
        @Implementation fun getInputBuffer(i: Int): ByteBuffer = ins[i].apply { clear() }
        @Implementation fun queueInputBuffer(i: Int, at: Int, n: Int, us: Long, flags: Int) {
            free += i; val b = ins[i].duplicate().order(ByteOrder.BIG_ENDIAN); val end = flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM
            if (n > 0) {
                if (makes) { val x = ShortArray(n / 2).also { b.order(ByteOrder.nativeOrder()).asShortBuffer().get(it) }; sounds += x; ready += Out(us, 1, null, size = 200, name = intArrayOf(-1, sounds.size - 1, 0)) }
                else { val reel = b.getInt(0); val k = b.getInt(4); val was = b.getLong(8)
                    if (mime.startsWith("audio")) { val p = if (reel < 0) sounds[k].let { s -> ByteArray(s.size * 2).also { ByteBuffer.wrap(it).order(ByteOrder.nativeOrder()).asShortBuffer().put(s) } } else reel(reel).sound(k); ready += Out(us, 0, p) }
                    // Pictures come out in the order they are shown, two behind
                    else { reel(reel).picture(was)?.let { held += Out(us, 0, null, it, 1, intArrayOf(reel, k, 0)) }; held.sortBy { it.us }; if (held.size > 2) ready += held.removeAt(0) } }
            }
            if (end != 0) finish()
        }
        private fun finish() { ready += held; held.clear(); ready += Out(0, MediaCodec.BUFFER_FLAG_END_OF_STREAM, null, size = 0); ended = true }
        @Implementation fun signalEndOfInputStream() = finish()
        @Implementation fun dequeueOutputBuffer(b: MediaCodec.BufferInfo, us: Long): Int {
            if (ready.isEmpty()) return -1; if (!told) { told = true; return MediaCodec.INFO_OUTPUT_FORMAT_CHANGED }
            val o = ready.removeAt(0); lent[next] = o; b.set(0, o.size, o.us, o.flags); return next++
        }
        @Implementation fun getOutputBuffer(i: Int): ByteBuffer = lent[i]!!.let { o -> if (o.bytes != null) ByteBuffer.wrap(o.bytes) else ByteBuffer.allocate(max(16, o.size)).putInt(0, o.name[0]).putInt(4, o.name[1]) }
        @Implementation fun getOutputImage(i: Int): Image? = lent[i]?.picture?.let { Photo(it) }
        @Implementation fun releaseOutputBuffer(i: Int, show: Boolean) { val o = lent.remove(i); if (show) { shown = o; Paper.arrive?.onFrameAvailable(null) } }
    }

    /** As most phones hand them over: rows longer than the picture, both colours in one plane. */
    private class Photo(yuv: ByteArray) : Image() {
        private val y = ByteArray(128 * 54); private val c = ByteArray(128 * 27)
        init { for (r in 0 until 54) yuv.copyInto(y, r * 128, r * 96, r * 96 + 96); for (r in 0 until 27) for (x in 0 until 48) { c[r * 128 + 2 * x] = yuv[5184 + r * 48 + x]; c[r * 128 + 2 * x + 1] = yuv[5184 + 1296 + r * 48 + x] } }
        private class P(val b: ByteBuffer, val step: Int) : Plane() { override fun getRowStride() = 128; override fun getPixelStride() = step; override fun getBuffer() = b }
        override fun getPlanes(): Array<Plane> = arrayOf(P(ByteBuffer.wrap(y), 1), P(ByteBuffer.wrap(c), 2), P(ByteBuffer.wrap(c, 1, c.size - 1).slice(), 2))
        override fun getFormat() = 35; override fun getWidth() = 96; override fun getHeight() = 54; override fun getTimestamp() = 0L; override fun getTransform() = 0; override fun getScalingMode() = 0; override fun close() {}
        override fun getCropRect() = android.graphics.Rect(0, 0, 96, 54)
    }

    /** [Repaint] without OpenGL: what the decoder shows arrives at once, and the encoder gets it with the time it is painted for. */
    @Implements(SurfaceTexture::class) class Paper {
        companion object { var arrive: SurfaceTexture.OnFrameAvailableListener? = null }
        @Implementation fun __constructor__(n: Int) {}
        @Implementation fun setOnFrameAvailableListener(l: SurfaceTexture.OnFrameAvailableListener?) { arrive = l }
        @Implementation fun updateTexImage() {}
        @Implementation fun getTransformMatrix(m: FloatArray) {}
        @Implementation fun release() {}
    }
    @Implements(android.opengl.EGLExt::class) class Brush { companion object { @Implementation @JvmStatic fun eglPresentationTimeANDROID(d: android.opengl.EGLDisplay?, s: android.opengl.EGLSurface?, ns: Long): Boolean { Codec.paint(ns); return true } } }

    @Implements(MediaMuxer::class) class Mux {
        private var path = ""; private var turn = 0; private val formats = ArrayList<MediaFormat>(); private val said = ArrayList<StringBuilder>(); private val last = ArrayList<Long>()
        @Implementation fun __constructor__(path: String, kind: Int) { this.path = path; File(path).writeText("") }
        @Implementation fun setOrientationHint(d: Int) { turn = d }
        @Implementation fun addTrack(f: MediaFormat): Int { formats += f; said += StringBuilder(); return formats.size - 1 }
        @Implementation fun start() {}
        @Implementation fun writeSampleData(t: Int, b: ByteBuffer, i: MediaCodec.BufferInfo) { val q = b.duplicate().order(ByteOrder.BIG_ENDIAN); said[t].append("${i.presentationTimeUs} ${i.size} ${i.flags and 1} ${q.getInt(i.offset)} ${q.getInt(i.offset + 4)}\n") }
        @Implementation fun stop() { File(path).writeText("MUX\n" + formats.indices.joinToString("") { t -> val f = formats[t]; val m = f.getString("mime")!!; if (m.startsWith("video")) "\nTRACK $m ${f.getInteger("width")} ${f.getInteger("height")} $turn\n${said[t]}" else "\nTRACK $m ${f.getInteger("sample-rate")} ${f.getInteger("channel-count")} 0\n${said[t]}" }) }
        @Implementation fun release() {}
    }

    @Implements(MediaMetadataRetriever::class) class Stills {
        private var file = ""
        @Implementation fun __constructor__() {}
        @Implementation fun setDataSource(ctx: Context, uri: Uri) { file = path(uri) }
        @Implementation fun setDataSource(p: String) { file = p }
        @Implementation fun release() {}
        @Implementation fun getFrameAtTime(us: Long, how: Int): Bitmap? {
            var at = us; var f = file; val r = open(f); if (r.tracks.isEmpty()) return null
            r.tracks[0].samples.minByOrNull { abs(it.us - us) }?.let { if (it.reel != r.n) { val from = reel(it.reel); f = from.file.path; at = from.tracks.first { t -> t.format.getString("mime")!!.startsWith("video") }.samples[it.at].us } }
            val png = File.createTempFile("still", ".png"); run("ffmpeg", "-y", "-v", "fatal", "-ss", "${at / 1e6}", "-i", f, "-frames:v", "1", png.path); return BitmapFactory.decodeFile(png.path).also { png.delete() }
        }
    }
}
