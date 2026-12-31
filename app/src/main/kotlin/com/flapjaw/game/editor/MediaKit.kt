package com.flapjaw.game.editor

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import android.net.Uri
import android.os.SystemClock
import android.view.Surface
import com.flapjaw.game.audio.RATE
import com.flapjaw.game.audio.msToSamples
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.max
import kotlin.math.min

class VideoInfo(val durationMs: Int, val width: Int, val height: Int, val rotation: Int, val mime: String, val hasSound: Boolean) {
    /** Times as wide as high, the way it is watched. */
    val ratio get() = if (width <= 0 || height <= 0) 4 / 3f else if (rotation % 180 == 0) width.toFloat() / height else height.toFloat() / width
}

/** The video part cannot be brought under [MAX_VIDEO_BYTES]. */
class TooBig : IOException()
/** The app a video comes from stopped handing it over, or never began. */
class NotFetched : IOException()
/** This phone has nothing that can decode the picture. */
class NoDecoder : IOException()

/** Everything that touches the phone's codecs, kept thin because it can only run on a real phone. Blocking; not for the main thread. */
object MediaKit {
    /** Of uptime, which stands still while the phone sleeps. */
    private const val STALL_MS = 10_000L

    /** Null when there is no picture track, or one of a size no phone should be asked to play. */
    fun probe(f: File): VideoInfo? = probe { it.setDataSource(f.path) }
    fun probe(ctx: Context, uri: Uri): VideoInfo? = probe { it.setDataSource(ctx, uri, null) }

    /** [uri], or a copy of it when the app it comes from only streams it (cloud storage): a pipe can't be read twice or jumped around in. [step] gets the bytes copied so far. */
    fun local(ctx: Context, uri: Uri, step: (Long) -> Unit): Uri {
        copies(ctx).forEach { it.delete() }
        val fd = ctx.contentResolver.openAssetFileDescriptor(uri, "r") ?: throw NotFetched()
        if (fd.parcelFileDescriptor.statSize >= 0) { fd.close(); return uri }
        return Uri.fromFile(fetch(ctx, { fd.createInputStream() }, step))
    }
    internal fun fetch(ctx: Context, open: () -> java.io.InputStream, step: (Long) -> Unit): File {
        // A name of its own: a cancelled copy that still hangs in a download may only ever delete itself
        val copy = File.createTempFile(COPY, null, ctx.cacheDir); var bytes = 0L; var ok = false
        try {
            val from = object : java.io.FilterInputStream(open()) { override fun read(b: ByteArray, at: Int, n: Int): Int { step(bytes); return super.read(b, at, n).also { if (it > 0) bytes += it } } }
            ok = from.use { ClipStore.copy(it, copy, ctx.cacheDir.usableSpace - MAX_VIDEO_BYTES) }
        } catch (e: IOException) { android.util.Log.w("flapjaw", "fetching", e); throw if (ctx.cacheDir.usableSpace < 1 shl 20) NoRoom() else NotFetched()
        } finally { if (!ok) copy.delete() }
        if (!ok) throw if (bytes > 0) NoRoom() else NotFetched()
        return copy
    }
    private const val COPY = "picked"
    fun copies(ctx: Context) = ctx.cacheDir.listFiles().orEmpty().filter { it.name.startsWith(COPY) }

    /** Only the missing kind counts: a busy decoder is free again later, and many phones decode larger pictures than they promise. */
    fun canDecode(mime: String) = try { MediaCodec.createDecoderByType(mime).release(); true } catch (e: IllegalArgumentException) { false } catch (e: Exception) { true }

    private fun probe(open: (MediaExtractor) -> Unit): VideoInfo? {
        val ex = MediaExtractor()
        try {
            open(ex)
            val t = track(ex, "video/"); if (t < 0) return null; val f = pictures(ex, t)
            val w = f.getInteger(MediaFormat.KEY_WIDTH); val h = f.getInteger(MediaFormat.KEY_HEIGHT)
            if (min(w, h) < 32 || max(w, h) > 4096) return null
            val ms = (if (f.containsKey(MediaFormat.KEY_DURATION)) f.getLong(MediaFormat.KEY_DURATION) / 1000 else 0).let { if (it > 0) it else end(ex, t) }
            return VideoInfo(ms.coerceIn(0, Int.MAX_VALUE.toLong()).toInt(), w, h, int(f, "rotation-degrees", 0), f.getString(MediaFormat.KEY_MIME)!!, track(ex, "audio/") >= 0)
        } catch (e: Exception) { return null // unreadable, protected or not a video at all
        } finally { ex.release() }
    }

    /** The time of the last picture, for files that don't say how long they are, such as recordings from a browser. */
    private fun end(ex: MediaExtractor, t: Int): Long {
        ex.selectTrack(t); var last = 0L; val stop = SystemClock.elapsedRealtime() + 5000
        while (ex.sampleTime >= 0 && SystemClock.elapsedRealtime() < stop) { last = max(last, ex.sampleTime); ex.advance() }
        return last / 1000
    }

    private fun track(ex: MediaExtractor, kind: String) = (0 until ex.trackCount).firstOrNull { ex.getTrackFormat(it).getString(MediaFormat.KEY_MIME).orEmpty().startsWith(kind) } ?: -1
    /** Few phones decode Dolby Vision, but what iPhones and others film is HEVC with extras, which plays as plain HEVC. */
    private fun pictures(ex: MediaExtractor, t: Int) = ex.getTrackFormat(t).apply { if (getString(MediaFormat.KEY_MIME) == "video/dolby-vision") setString(MediaFormat.KEY_MIME, "video/hevc") }
    /** Opens a video with its picture track chosen. */
    fun pictures(ex: MediaExtractor, ctx: Context, uri: Uri): MediaFormat { ex.setDataSource(ctx, uri, null); val t = track(ex, "video/"); if (t < 0) throw IOException("no picture"); ex.selectTrack(t); return pictures(ex, t) }
    /** Halves 50 and 60 pictures a second, which would double the file for nothing; leaves 30 and less alone. */
    fun keep(atUs: Long, lastUs: Long) = atUs - lastUs >= 25_000
    private fun int(f: MediaFormat, key: String, other: Int) = if (f.containsKey(key)) f.getInteger(key) else other

    /** The size for a film that every phone in a room has to play: at most [side] x 16/9 [side], whole or on its side, in even numbers as encoders want them. */
    fun fit(w: Int, h: Int, side: Int): Pair<Int, Int> {
        val f = min(1.0, min(side.toDouble() / min(w, h), side * 16 / 9.0 / max(w, h))); fun even(x: Int) = Math.round(x * f / 2).toInt() * 2
        return even(w) to even(h)
    }

    /**
     * Writes the picture between the two times to [out], without sound. Returns where the part starts inside [out].
     * Heavy, large or uncommon video is made smaller as H.264, which every phone plays. If this phone can't do that, and for
     * everything else, the frames are copied as they are, starting from the last frame that can be shown on its own.
     */
    fun picture(ctx: Context, uri: Uri, info: VideoInfo, startMs: Int, endMs: Int, out: File, step: (Float) -> Unit): Int {
        val total = ctx.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: -1
        val part = if (total > 0) total * (endMs - startMs) / max(1, info.durationMs) else Long.MAX_VALUE
        val sizes = listOf(1080, 720).map { fit(info.width, info.height, it) }.distinct()
        if (info.mime != "video/avc" || part > (40L shl 20) || sizes[0] != info.width to info.height) for (size in sizes) {
            try { shrink(ctx, uri, info, startMs * 1000L, endMs * 1000L, out, step, size); return 0
            } catch (e: Cancelled) { throw e
            } catch (e: Exception) { android.util.Log.w("flapjaw", "can't re-encode as $size", e); out.delete() }
        }
        return copy(ctx, uri, info, startMs * 1000L, endMs * 1000L, out, step)
    }

    private fun copy(ctx: Context, uri: Uri, info: VideoInfo, startUs: Long, endUs: Long, out: File, step: (Float) -> Unit): Int {
        val ex = MediaExtractor(); var mux: MediaMuxer? = null
        try {
            ex.setDataSource(ctx, uri, null)
            val t = track(ex, "video/"); val fmt = pictures(ex, t)
            ex.selectTrack(t); ex.seekTo(startUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
            val first = ex.sampleTime; if (first < 0) throw IOException("no frames")
            val base = min(first, startUs)
            mux = MediaMuxer(out.path, if (info.mime.startsWith("video/x-vnd.on2")) MediaMuxer.OutputFormat.MUXER_OUTPUT_WEBM else MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            val to = mux.addTrack(fmt); if (info.rotation != 0) mux.setOrientationHint(info.rotation); mux.start()
            var buf = ByteBuffer.allocateDirect(max(int(fmt, MediaFormat.KEY_MAX_INPUT_SIZE, 0), 1 shl 20)); val b = MediaCodec.BufferInfo(); var bytes = 0L
            while (true) {
                val n = try { ex.readSampleData(buf, 0) } catch (e: IllegalArgumentException) { // frame larger than the buffer
                    if (buf.capacity() >= 32 shl 20) throw e
                    buf = ByteBuffer.allocateDirect(buf.capacity() * 2); continue
                }
                val at = ex.sampleTime
                // Frames come in decoding order, so a few with earlier times may follow; read a second more
                if (n < 0 || at > endUs + 1_000_000) break
                // Frames before the first one belong to the part we don't have
                if (at >= first) {
                    bytes += n; if (bytes > MAX_VIDEO_BYTES - (1 shl 20)) throw TooBig()
                    b.set(0, n, at - base, if (ex.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC != 0) MediaCodec.BUFFER_FLAG_KEY_FRAME else 0)
                    mux.writeSampleData(to, buf, b)
                    step(((at - startUs).toFloat() / (endUs - startUs)).coerceIn(0f, 1f))
                }
                ex.advance()
            }
            mux.stop()
            val offset = ((startUs - base) / 1000).toInt(); if (offset > 60_000) throw IOException("no frame to start from")
            return offset
        } finally { ex.release(); runCatching { mux?.release() } }
    }

    /** From the decoder through [Repaint] to the encoder: far fewer bytes, a full frame every second. */
    internal fun shrink(ctx: Context, uri: Uri, info: VideoInfo, startUs: Long, endUs: Long, out: File, step: (Float) -> Unit, size: Pair<Int, Int> = fit(info.width, info.height, 1080)) {
        val ex = MediaExtractor(); var dec: MediaCodec? = null; var enc: MediaCodec? = null; var mux: MediaMuxer? = null; var surface: Surface? = null; var paint: Repaint? = null
        try {
            ex.setDataSource(ctx, uri, null)
            val t = track(ex, "video/"); val fmt = pictures(ex, t)
            ex.selectTrack(t); ex.seekTo(startUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
            enc = MediaCodec.createEncoderByType("video/avc")
            enc.configure(MediaFormat.createVideoFormat("video/avc", size.first, size.second).apply {
                setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
                // Encoders overshoot, so aim for three quarters of the room there is
                val room = (MAX_VIDEO_BYTES * 6 * 1_000_000 / (endUs - startUs)).coerceAtMost(7_000_000).toInt()
                setInteger(MediaFormat.KEY_BIT_RATE, (size.first * size.second * 2).coerceIn(800_000, room))
                setInteger(MediaFormat.KEY_FRAME_RATE, 30); setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
            }, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            surface = enc.createInputSurface(); enc.start(); paint = Repaint(surface)
            fmt.setInteger("rotation-degrees", 0) // the muxer notes the rotation; don't turn the picture twice
            fmt.setInteger("color-transfer-request", 3) // API 31, ignored before: turn HDR into ordinary colour
            dec = MediaCodec.createDecoderByType(info.mime); dec.configure(fmt, paint.input, null, 0); dec.start()
            mux = MediaMuxer(out.path, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4); if (info.rotation != 0) mux.setOrientationHint(info.rotation)
            val b = MediaCodec.BufferInfo(); var to = -1; var fed = false; var drawn = false; var shownUs = -1_000_000L; var bytes = 0L; var done = 0f; var alive = SystemClock.uptimeMillis()
            while (true) {
                if (!fed) { val i = dec.dequeueInputBuffer(0); if (i >= 0) {
                    alive = SystemClock.uptimeMillis()
                    val n = ex.readSampleData(dec.getInputBuffer(i)!!, 0)
                    if (n < 0 || ex.sampleTime > endUs + 1_000_000) { dec.queueInputBuffer(i, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM); fed = true }
                    else { dec.queueInputBuffer(i, 0, n, ex.sampleTime, 0); ex.advance() }
                } }
                if (!drawn) { val o = dec.dequeueOutputBuffer(b, 5_000); if (o >= 0) {
                    alive = SystemClock.uptimeMillis()
                    val last = b.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0 || b.presentationTimeUs >= endUs
                    val at = b.presentationTimeUs - startUs
                    if (b.size > 0 && at in 0 until endUs - startUs && keep(at, shownUs)) { shownUs = at; dec.releaseOutputBuffer(o, true); paint.pass(at * 1000) } else dec.releaseOutputBuffer(o, false)
                    if (last) { enc.signalEndOfInputStream(); drawn = true }
                } }
                while (true) {
                    val o = enc.dequeueOutputBuffer(b, if (drawn) 5_000 else 0)
                    if (o == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) { to = mux.addTrack(enc.outputFormat); mux.start(); continue }
                    if (o < 0) break
                    alive = SystemClock.uptimeMillis()
                    if (b.size > 0 && b.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG == 0) {
                        bytes += b.size; if (bytes > MAX_VIDEO_BYTES - (1 shl 20)) throw TooBig()
                        mux.writeSampleData(to, enc.getOutputBuffer(o)!!.apply { position(b.offset); limit(b.offset + b.size) }, b)
                        done = (b.presentationTimeUs.toFloat() / (endUs - startUs)).coerceIn(0f, 1f)
                    }
                    enc.releaseOutputBuffer(o, false)
                    if (b.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) { if (bytes == 0L) throw IOException("no frames"); mux.stop(); return }
                }
                step(done) // also the chance to cancel
                if (SystemClock.uptimeMillis() - alive > STALL_MS) throw IOException("codec stalled")
            }
        } finally {
            ex.release(); runCatching { dec?.release() }; runCatching { enc?.release() }; runCatching { paint?.release() }; runCatching { surface?.release() }; runCatching { mux?.release() }
        }
    }

    /** Hands the sound from [startMs] for [lengthMs] to a [SoundTrack] in the file's own rate. Null when the video has none. */
    fun sound(ctx: Context, uri: Uri, startMs: Int, lengthMs: Int, make: (rate: Int) -> SoundTrack, step: (Float) -> Unit) = sound({ it.setDataSource(ctx, uri, null) }, startMs, lengthMs, make, step)

    private fun sound(open: (MediaExtractor) -> Unit, startMs: Int, lengthMs: Int, make: (rate: Int) -> SoundTrack, step: (Float) -> Unit): SoundTrack? {
        val ex = MediaExtractor(); var dec: MediaCodec? = null
        try {
            open(ex)
            val t = track(ex, "audio/"); if (t < 0) return null
            val startUs = startMs * 1000L; val endUs = startUs + lengthMs * 1000L
            // A little earlier, because the first piece of sound after a jump comes out empty; a jump to 0 would skip one as well
            ex.selectTrack(t); if (startUs > 100_000) ex.seekTo(startUs - 100_000, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
            val fmt = ex.getTrackFormat(t)
            dec = MediaCodec.createDecoderByType(fmt.getString(MediaFormat.KEY_MIME)!!); dec.configure(fmt, null, null, 0); dec.start()
            var res: SoundTrack? = null; val b = MediaCodec.BufferInfo(); var fed = false; var alive = SystemClock.uptimeMillis()
            // The rate in the file can be half the real one (HE-AAC), so trust only what the decoder says
            var rate = 0; var ch = 0; var float = false
            while (true) {
                if (!fed) { val i = dec.dequeueInputBuffer(0); if (i >= 0) {
                    val n = ex.readSampleData(dec.getInputBuffer(i)!!, 0)
                    if (n < 0 || ex.sampleTime > endUs) { dec.queueInputBuffer(i, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM); fed = true }
                    else { dec.queueInputBuffer(i, 0, n, ex.sampleTime, 0); ex.advance() }
                } }
                val o = dec.dequeueOutputBuffer(b, 5_000)
                if (o == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) dec.outputFormat.let { f ->
                    rate = f.getInteger(MediaFormat.KEY_SAMPLE_RATE); ch = f.getInteger(MediaFormat.KEY_CHANNEL_COUNT); float = int(f, "pcm-encoding", 2) == 4
                }
                if (o >= 0) {
                    alive = SystemClock.uptimeMillis()
                    if (b.size > 0) {
                        if (rate <= 0 || ch <= 0) throw IOException("no format")
                        val d = dec.getOutputBuffer(o)!!.apply { position(b.offset); limit(b.offset + b.size) }.order(ByteOrder.nativeOrder())
                        val pcm = if (float) d.asFloatBuffer().let { f -> ShortArray(f.remaining()) { (f.get() * 32767f).toInt().coerceIn(-32768, 32767).toShort() } }
                            else d.asShortBuffer().let { s -> ShortArray(s.remaining()).also { s.get(it) } }
                        val r = res ?: make(rate).also { res = it }
                        r.add(b.presentationTimeUs - startUs, pcm, ch)
                        step(((b.presentationTimeUs - startUs) / (lengthMs * 1000f)).coerceIn(0f, 1f))
                    }
                    dec.releaseOutputBuffer(o, false)
                    if (b.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) return res
                }
                if (SystemClock.uptimeMillis() - alive > STALL_MS) throw IOException("codec stalled")
            }
        } finally { ex.release(); runCatching { dec?.release() } }
    }

    /**
     * Writes app sound as an ordinary AAC file. Encoders put a little silence in front and not every phone says how much,
     * so send a short click track through first and start that much later in the real sound.
     */
    fun writeSound(pcm: ShortArray, out: File, scratch: File) {
        val probe = File.createTempFile("lag", ".m4a", scratch)
        val late = try {
            val test = ShortArray(RATE / 2); val r = java.util.Random(1); for (i in 6000 until 12000) test[i] = (r.nextGaussian() * 5000).toInt().coerceIn(-32768, 32767).toShort()
            encode(test, 0, probe)
            sound({ it.setDataSource(probe.path) }, 0, 500, { SoundTrack(it, 500, true) }) {}?.let { if (it.rate == RATE) Pcm.lag(test, it.l, 4096) else 0 } ?: 0
        } catch (e: Exception) { android.util.Log.w("flapjaw", "encoder delay unknown", e); 0 } finally { probe.delete() }
        encode(pcm, late, out)
    }

    private fun encode(pcm: ShortArray, from: Int, out: File) {
        var enc: MediaCodec? = null; var mux: MediaMuxer? = null
        try {
            enc = MediaCodec.createEncoderByType("audio/mp4a-latm")
            enc.configure(MediaFormat.createAudioFormat("audio/mp4a-latm", RATE, 1).apply {
                setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC); setInteger(MediaFormat.KEY_BIT_RATE, 96_000)
            }, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            enc.start(); mux = MediaMuxer(out.path, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            val b = MediaCodec.BufferInfo(); var at = 0; var to = -1; var fed = false; var alive = SystemClock.uptimeMillis()
            while (true) {
                if (!fed) { val i = enc.dequeueInputBuffer(0); if (i >= 0) {
                    val buf = enc.getInputBuffer(i)!!.apply { clear() }; val n = min(buf.remaining() / 2, pcm.size - at); val s = buf.order(ByteOrder.nativeOrder()).asShortBuffer()
                    // Skipped at the start, made up with silence at the end
                    for (k in 0 until n) s.put(if (at + k + from < pcm.size) pcm[at + k + from] else 0)
                    fed = at + n >= pcm.size
                    enc.queueInputBuffer(i, 0, n * 2, at * 1_000_000L / RATE, if (fed) MediaCodec.BUFFER_FLAG_END_OF_STREAM else 0); at += n
                } }
                val o = enc.dequeueOutputBuffer(b, 5_000)
                if (o == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) { to = mux.addTrack(enc.outputFormat); mux.start() }
                if (o >= 0) {
                    alive = SystemClock.uptimeMillis()
                    if (b.size > 0 && b.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG == 0) mux.writeSampleData(to, enc.getOutputBuffer(o)!!.apply { position(b.offset); limit(b.offset + b.size) }, b)
                    enc.releaseOutputBuffer(o, false)
                    if (b.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) { mux.stop(); return }
                }
                if (SystemClock.uptimeMillis() - alive > STALL_MS) throw IOException("codec stalled")
            }
        } finally { runCatching { enc?.release() }; runCatching { mux?.release() } }
    }

    /** Small pictures at the given times, one by one as they are ready. Skips what can't be read. */
    fun frames(ctx: Context, uri: Uri, timesMs: List<Int>, width: Int, exact: Boolean, each: (Int, Bitmap) -> Unit) {
        val r = MediaMetadataRetriever()
        try {
            r.setDataSource(ctx, uri)
            timesMs.forEachIndexed { i, t ->
                val b = r.getFrameAtTime(t * 1000L, if (exact) MediaMetadataRetriever.OPTION_CLOSEST else MediaMetadataRetriever.OPTION_CLOSEST_SYNC) ?: return@forEachIndexed
                each(i, Bitmap.createScaledBitmap(b, width, max(1, b.height * width / b.width), true))
            }
        } catch (e: RuntimeException) { // the documented way it says "can't"
        } finally { runCatching { r.release() } }
    }
}

/** Collects decoded sound of a stretch of video at its own rate. [stereo] keeps two channels; peaks are always kept, 50 a second. */
class SoundTrack(val rate: Int, lengthMs: Int, private val keep: Boolean) {
    val size = (lengthMs.toLong() * rate / 1000).toInt()
    val l = ShortArray(if (keep) size else 0)
    var r: ShortArray? = null; private set
    val peaks = FloatArray(lengthMs / 20 + 1)
    private var next = Int.MIN_VALUE

    /** Both channels together in [l]. */
    fun mono() { r?.let { for (i in l.indices) l[i] = ((l[i] + it[i]) / 2).toShort() }; r = null }

    /** [atUs] is counted from the start of the stretch and may be negative. */
    fun add(atUs: Long, pcm: ShortArray, ch: Int) {
        val at = (atUs * rate / 1_000_000).toInt()
        // Times are rounded, so run on seamlessly unless there is a real jump
        if (next == Int.MIN_VALUE || kotlin.math.abs(at - next) > rate / 20) next = at
        if (keep && ch > 1 && r == null) r = l.copyOf()
        val right = r
        for (f in 0 until pcm.size / ch) {
            val p = next + f; if (p < 0 || p >= size) continue
            var a = pcm[f * ch].toFloat(); var b = if (ch > 1) pcm[f * ch + 1].toFloat() else a
            // 5.1 order: left right centre bass back-left back-right. Speech is in the centre.
            if (ch >= 3) { val c = pcm[f * ch + 2] * 0.707f; a += c; b += c }
            if (ch >= 6) { a += pcm[f * ch + 4] * 0.5f; b += pcm[f * ch + 5] * 0.5f }
            if (keep) { l[p] = a.toInt().coerceIn(-32768, 32767).toShort(); right?.set(p, b.toInt().coerceIn(-32768, 32767).toShort()) }
            val k = (p.toLong() * 50 / rate).toInt(); val v = kotlin.math.abs(a + b) / 65536f; if (k < peaks.size && v > peaks[k]) peaks[k] = min(1f, v)
        }
        next += pcm.size / ch
    }
}

/** Sound files the editor keeps for itself: bare 16-bit samples while a film is being made, 6 MB a minute, and [pack]ed once it is there. */
object Pcm {
    /** [more] adds to what is in the file. */
    fun write(f: File, x: ShortArray, more: Boolean = false) = java.io.FileOutputStream(f, more).channel.use { c ->
        val b = ByteBuffer.allocate(1 shl 16).order(ByteOrder.LITTLE_ENDIAN); var i = 0
        while (i < x.size) { b.clear(); val n = min(x.size - i, b.capacity() / 2); b.asShortBuffer().put(x, i, n); b.limit(n * 2); while (b.hasRemaining()) c.write(b); i += n }
    }
    /** What a packed file begins with; eight bytes that no sound begins with. */
    private const val PACKED = 0x7F80_7F80_1D5E_AA01L
    private const val BLOCK = 4096
    /**
     * Makes a finished sound file smaller for good, and [read] goes on reading it. The two lowest bits go, far below what can be
     * heard; the rest comes back exactly, so mix minus voice stays clean, which it would not with AAC. In blocks: a guess
     * from the last samples (order 0 to 3, as in FLAC) and how far off it was, in Rice code.
     */
    fun pack(f: File) {
        if (f.length() < 8 || java.io.DataInputStream(f.inputStream()).use { it.readLong() } == PACKED) return
        val x = read(f); for (i in x.indices) x[i] = ((x[i] + 2) shr 2).coerceAtMost(8191).toShort()
        val part = File(f.path + ".part")
        try { java.io.FileOutputStream(part).use { file ->
            val o = java.io.DataOutputStream(file.buffered(1 shl 16)); o.writeLong(PACKED); o.writeInt(x.size); var bits = 0L; var n = 0
            fun put(v: Int, k: Int) { bits = bits shl k or v.toLong(); n += k; while (n >= 8) { n -= 8; o.write((bits shr n).toInt()) } }
            for (from in x.indices step BLOCK) {
                val to = min(x.size, from + BLOCK); val order = (0..3).minByOrNull { k -> var s = 0L; for (i in from until to) s += kotlin.math.abs(x[i] - guess(x, i, k)); s }!!
                fun code(i: Int) = (x[i] - guess(x, i, order)).let { it shl 1 xor (it shr 31) }
                var sum = 0L; for (i in from until to) sum += code(i)
                // 15 stands for a block of silence
                val k = if (sum == 0L) 15 else (0..14).minByOrNull { k -> var s = 0L; for (i in from until to) s += (code(i) shr k) + k; s }!!
                put(order, 2); put(k, 4)
                if (k < 15) for (i in from until to) { val c = code(i); var q = c shr k; while (q >= 16) { put(0, 16); q -= 16 }; put(1, q + 1); if (k > 0) put(c and (1 shl k) - 1, k) }
            }
            put(0, 7); o.flush(); file.fd.sync()
        } } catch (e: Throwable) { part.delete(); throw e }
        if (!part.renameTo(f)) throw IOException("rename ${f.name}")
    }
    /** What sample [i] would be if the ones before went on evenly. */
    private fun guess(x: ShortArray, i: Int, order: Int): Int { if (i < order) return 0; return when (order) { 0 -> 0; 1 -> x[i - 1].toInt(); 2 -> 2 * x[i - 1] - x[i - 2]; else -> 3 * (x[i - 1] - x[i - 2]) + x[i - 3] } }
    private fun unpack(b: ByteBuffer): ShortArray {
        val x = ShortArray(b.getInt(8)); var at = 12; var bits = 0L; var n = 0
        fun fill() { while (n <= 48) { bits = bits shl 8 or (if (at < b.limit()) b.get(at).toLong() and 255 else 0); at++; n += 8 } }
        fun take(k: Int): Int { if (n < k) fill(); n -= k; return (bits shr n).toInt() and (1 shl k) - 1 }
        for (from in x.indices step BLOCK) {
            val order = take(2); val k = take(4)
            for (i in from until min(x.size, from + BLOCK)) {
                var c = 0
                if (k < 15) { var q = 0; while (take(1) == 0) if (++q > 1 shl 20) throw IOException("broken sound"); c = q shl k or (if (k > 0) take(k) else 0) }
                x[i] = (guess(x, i, order) + (c ushr 1 xor -(c and 1))).toShort()
            }
        }
        for (i in x.indices) x[i] = (x[i].toInt() shl 2).toShort()
        return x
    }
    fun read(f: File): ShortArray = f.inputStream().channel.use { c -> // opened once: [pack] may put another file in its place meanwhile
        if (c.size() >= 12) c.map(java.nio.channels.FileChannel.MapMode.READ_ONLY, 0, c.size()).let { b -> if (b.getLong(0) == PACKED) return unpack(b) }
        val x = ShortArray((c.size() / 2).toInt())
            val b = ByteBuffer.allocate(1 shl 16).order(ByteOrder.LITTLE_ENDIAN); var i = 0
            while (i < x.size) { b.clear(); while (b.hasRemaining() && c.read(b) >= 0) { if (b.position() / 2 >= x.size - i) break }; b.flip(); val n = min(b.remaining() / 2, x.size - i); if (n == 0) break; b.asShortBuffer().get(x, i, n); i += n }
        x
    }
    /** How many samples (0..[max]) [heard] runs behind [sent]; 0 when they don't resemble each other. */
    fun lag(sent: ShortArray, heard: ShortArray, max: Int): Int {
        fun power(x: ShortArray) = x.sumOf { it.toDouble() * it }
        var best = 0; var top = 0.0
        for (d in 0..max) { var s = 0.0; for (i in 0 until min(sent.size, heard.size - d)) s += sent[i].toDouble() * heard[i + d]; if (s > top) { top = s; best = d } }
        return if (top > 0.5 * Math.sqrt(power(sent) * power(heard))) best else 0
    }

    /** [size] samples at the app's rate. Windowed sinc, so music keeps its brightness. */
    fun toAppRate(x: ShortArray, rate: Int, size: Int): ShortArray {
        if (rate == RATE) return x.copyOf(size)
        val half = 16; val phases = 256; val cut = min(1.0, RATE.toDouble() / rate) * 0.95
        val table = Array(phases + 1) { p -> FloatArray(half * 2) { i ->
            val d = i - half + 1 - p.toDouble() / phases
            ((if (d == 0.0) cut else Math.sin(Math.PI * d * cut) / (Math.PI * d)) * (0.5 + 0.5 * Math.cos(Math.PI * (d / half).coerceIn(-1.0, 1.0)))).toFloat()
        } }
        return ShortArray(size) { o ->
            val at = o.toLong() * rate; val i = (at / RATE).toInt(); val h = table[(at % RATE * phases / RATE).toInt()]
            var s = 0f; for (k in 0 until half * 2) { val p = i - half + 1 + k; if (p >= 0 && p < x.size) s += x[p] * h[k] }
            Math.round(s).coerceIn(-32768, 32767).toShort()
        }
    }

    /** By how many dB taking out the voices makes the lines of [d] quieter. */
    fun drop(mix: ShortArray, voice: ShortArray, d: Draft): Float {
        var was = 1.0; var left = 1.0
        for (q in d.roles.flatMap { it.cues }) for (i in msToSamples(q.startMs) until minOf(msToSamples(q.endMs), mix.size, voice.size)) { val v = mix[i] - voice[i] * d.strength; was += mix[i].toDouble() * mix[i]; left += v * v }
        return (10 * Math.log10(was / left)).toFloat()
    }

    /** The film's sound with the voices turned down, and silent during lines when [Draft.hush] is on. */
    fun bed(mix: ShortArray, voice: ShortArray, d: Draft): ShortArray {
        val g = if (d.hush) Ducker.gain(d.roles.flatMap { r -> r.cues.map { it.startMs..it.endMs } }, 80, 60) else null
        return ShortArray(msToSamples(d.lengthMs)) { i ->
            val v = if (i < mix.size) mix[i] - (if (i < voice.size) voice[i] * d.strength else 0f) else 0f
            Math.round(if (g == null) v else v * g(i)).coerceIn(-32768, 32767).toShort()
        }
    }
}
