package com.flapjaw.game.audio

import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.util.Log
import com.flapjaw.game.model.MAX_CLIP_MS
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.*

/**
 * Voices travel and are stored as AAC. decode(encode(x)) keeps length and timing.
 *
 * Bytes: "FJV1", sample count (int), then AAC-LC frames, each behind its length (unsigned short), all big-endian.
 * Encoders and decoders each add their own delay, and not all report it. So a short chirp goes in ahead of the voice, and
 * the decoder counts from where the chirp comes out.
 */
object Codec {
    private const val MAGIC = 0x464A5631
    private const val MAX_FRAME = 4096
    private const val CHIRP_AT = 1024
    private const val LEAD = 5120
    private const val TAIL = 4096
    /** The largest coder delay looked for. */
    private const val SLACK = 8192
    private val MAX_SAMPLES = msToSamples(MAX_CLIP_MS) + RATE
    private val chirp = FloatArray(1024) { val t = it / 1024.0; (0.5 * sin(PI * t).pow(2) * sin(TAU * 1024 / RATE * (500 * t + 2500 * t * t))).toFloat() }

    /** Empty if the phone's encoder fails. Slow; off the main thread. */
    fun encode(pcm: ShortArray): ByteArray {
        var codec: MediaCodec? = null
        try {
            codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
            codec.configure(format().apply {
                setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
                setInteger(MediaFormat.KEY_BIT_RATE, 64_000)
            }, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            codec.start()
            val bytes = ByteArrayOutputStream(pcm.size / 6 + 4096); val out = DataOutputStream(bytes)
            out.writeInt(MAGIC); out.writeInt(pcm.size)
            val src = wrap(pcm); var at = 0
            pump(codec, { at * 1_000_000L / RATE }, { b ->
                val n = min(b.remaining() / 2, src.size - at)
                b.order(ByteOrder.nativeOrder()).asShortBuffer().put(src, at, n)
                at += n; if (n == 0) -1 else 2 * n
            }) { b, _, _ ->
                val frame = ByteArray(b.remaining()); b.get(frame)
                check(frame.size <= MAX_FRAME) { "AAC frame of ${frame.size} bytes" }
                out.writeShort(frame.size); out.write(frame); true
            }
            return bytes.toByteArray()
        } catch (e: Exception) {
            Log.w("flapjaw", "encode", e); return ByteArray(0)
        } finally { codec?.release() }
    }

    /** Safe on bytes from strangers: empty if they are not a voice. Slow; off the main thread. */
    fun decode(bytes: ByteArray): ShortArray {
        val v = parse(bytes) ?: return ShortArray(0)
        var codec: MediaCodec? = null
        try {
            codec = MediaCodec.createDecoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
            codec.configure(format().apply { setByteBuffer("csd-0", ByteBuffer.wrap(byteArrayOf(0x11, 0x88.toByte()))) }, null, null, 0) // AAC-LC, 48 kHz, mono
            codec.start()
            val sink = PcmSink(LEAD + v.samples + SLACK); var at = 0
            pump(codec, { at * 1024 * 1_000_000L / RATE }, { b ->
                if (at == v.frames.size) -1 else { val from = v.frames[at]; val n = v.length(at++); b.put(bytes, from, n); n }
            }) { b, _, f -> sink.add(b, f) }
            return unwrap(sink.finish(), v.samples)
        } catch (e: Exception) {
            Log.w("flapjaw", "decode", e); return ShortArray(0)
        } finally { codec?.release() }
    }

    private fun format() = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, RATE, 1).apply { setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 8192) }

    internal class Voice(val samples: Int, val frames: IntArray, private val end: Int) {
        fun length(i: Int) = (if (i + 1 < frames.size) frames[i + 1] - 2 else end) - frames[i]
    }

    /** Checks the whole layout before a codec or a large buffer sees any of it. */
    internal fun parse(bytes: ByteArray): Voice? {
        val b = ByteBuffer.wrap(bytes)
        if (bytes.size < 8 || b.int != MAGIC) return null
        val samples = b.int
        if (samples !in 0..MAX_SAMPLES) return null
        val frames = ArrayList<Int>()
        while (b.hasRemaining()) {
            if (b.remaining() < 2) return null
            val n = b.short.toInt() and 0xffff
            if (n !in 1..MAX_FRAME || n > b.remaining()) return null
            frames.add(b.position()); b.position(b.position() + n)
        }
        // A frame holds 1024 samples, so a few bytes can't claim a long voice and its large buffer
        if (frames.size * 1024L < samples) return null
        // Nor may a short one keep the decoder busy with millions of tiny frames; eight times the usual number is plenty
        if (frames.size * 128L > samples + LEAD + TAIL + SLACK) return null
        return Voice(samples, frames.toIntArray(), bytes.size)
    }

    internal fun wrap(pcm: ShortArray): ShortArray {
        val out = ShortArray(LEAD + pcm.size + TAIL)
        for (i in chirp.indices) out[CHIRP_AT + i] = toShort(chirp[i])
        pcm.copyInto(out, LEAD)
        return out
    }

    /** Finds the chirp and cuts the voice that follows it. */
    internal fun unwrap(decoded: ShortArray, samples: Int): ShortArray {
        var best = CHIRP_AT + 2048; var top = 0.5f // a usual delay, should the chirp be missing
        for (at in 0..min(CHIRP_AT + SLACK - 1024, decoded.size - chirp.size)) {
            var ab = 0f; var aa = 1e-3f; var bb = 1e-3f
            for (i in chirp.indices) { val a = decoded[at + i] / 32768f; ab += a * chirp[i]; aa += a * a; bb += chirp[i] * chirp[i] }
            val s = ab / sqrt(aa * bb); if (s > top) { top = s; best = at }
        }
        val out = ShortArray(samples); val from = best - CHIRP_AT + LEAD
        val n = min(samples, decoded.size - from)
        if (n > 0) decoded.copyInto(out, 0, from, from + n)
        return out
    }
}
