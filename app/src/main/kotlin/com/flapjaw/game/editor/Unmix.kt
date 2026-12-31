package com.flapjaw.game.editor

import com.flapjaw.game.audio.RATE
import java.io.File
import kotlin.math.*

/** Takes the speech out of a film's sound with a network made for that, BandIt v2. Needs about half a GB while it works, next to nothing of it in the Java heap. */
object Unmix {
    private const val N = 2048
    private const val HOP = 512
    private const val BINS = N / 2 + 1
    /** Pieces of four seconds, as long as the network learnt with; they share a bit with the next, where one fades into the other. Sharing half, or pieces of eight seconds, measured no better. */
    private const val PIECE = 4 * RATE / HOP * HOP
    private const val LAP = PIECE / 10
    /** Up to 82 Hz everything stays in the bed: no voice goes there, but rumble and bass do. */
    private const val LOW = 4
    private val win = FloatArray(N) { (0.5 - 0.5 * cos(2 * PI * it / N)).toFloat() }
    private val scale = 1 / sqrt(win.sumOf { (it * it).toDouble() }).toFloat()

    /**
     * The voices in [mix]; [mix] minus this is the bed. Slow; [step] gets 0..1 and may throw [Cancelled]. What is done goes
     * into [kept] on the way, and what is in there already isn't done again.
     */
    fun voice(mix: ShortArray, nets: Nets, kept: File? = null, step: (Float) -> Unit = {}): ShortArray {
        val hop = PIECE - LAP; val out = ShortArray(mix.size); val x = FloatArray(PIECE); var tail = FloatArray(LAP); val spec = Nets.floats((PIECE / HOP + 1) * BINS * 2)
        val old = if (kept?.exists() == true) Pcm.read(kept) else ShortArray(0); val had = old.size / hop; System.arraycopy(old, min(LAP, old.size), out, 0, min(out.size, max(0, had * hop - LAP)))
        if (kept != null && old.size > had * hop) Pcm.write(kept, old.copyOf(had * hop)) // the end of one was not written whole
        // The last piece from before once more, for what it shares with the next
        for (n in max(0, had - 1)..(mix.size + LAP - 1) / hop) {
            val a = n * hop - LAP; step(max(0f, (a + LAP).toFloat() / (mix.size + LAP)))
            var loud = false; for (i in 0 until PIECE) { x[i] = if (a + i in mix.indices) mix[a + i] / 32768f else 0f; if (x[i] != 0f) loud = true }
            val v = if (loud) piece(x, nets["unmix"], spec) else FloatArray(PIECE)
            for (i in 0 until LAP) v[i] = v[i] * (i + 1) / (LAP + 1) + tail[i]
            tail = FloatArray(LAP) { v[hop + it] * (LAP - it) / (LAP + 1) }; if (n < had) continue
            val done = ShortArray(hop) { (v[it] * 32768).roundToInt().coerceIn(-32768, 32767).toShort() }; for (i in 0 until hop) if (a + i in out.indices) out[a + i] = done[i]
            if (kept != null) Pcm.write(kept, done, more = true)
        }
        return out
    }

    private fun piece(x: FloatArray, net: Net, spec: java.nio.FloatBuffer): FloatArray {
        val frames = x.size / HOP + 1; val fft = Fft(N); val re = FloatArray(N); val im = FloatArray(N)
        for (f in 0 until frames) {
            for (i in 0 until N) { var p = f * HOP - N / 2 + i; if (p < 0) p = -p; if (p >= x.size) p = 2 * x.size - 2 - p; re[i] = x[p] * win[i]; im[i] = 0f }
            fft.run(re, im); for (b in 0 until BINS) { val at = (f * BINS + b) * 2; spec.put(at, re[b] * scale); spec.put(at + 1, im[b] * scale) }
        }
        spec.rewind(); val m = net.run(spec to longArrayOf(1, frames.toLong(), BINS.toLong(), 2)); val out = FloatArray(x.size); val sum = FloatArray(x.size)
        for (f in 0 until frames) {
            for (b in 0 until BINS) {
                val at = (f * BINS + b) * 2; val xr = spec.get(at); val xi = spec.get(at + 1); val mr = if (b < LOW) 0f else m[at]; val mi = if (b < LOW) 0f else m[at + 1]
                val vr = xr * mr - xi * mi; val vi = xr * mi + xi * mr; val br = xr - vr; val bi = xi - vi; val e = br * br + bi * bi
                // What is over 20 dB under the voice in the same place is rather a remnant of it than bed
                val g = e / (e + 0.01f * (vr * vr + vi * vi) + 1e-14f); re[b] = xr - br * g; im[b] = -(xi - bi * g)
                if (b in 1 until N / 2) { re[N - b] = re[b]; im[N - b] = -im[b] }
            }
            im[0] = 0f; im[N / 2] = 0f; fft.run(re, im) // of the mirrored spectrum, which turns it back into sound
            for (i in 0 until N) { val p = f * HOP - N / 2 + i; if (p in out.indices) { out[p] += re[i] / N / scale * win[i]; sum[p] += win[i] * win[i] } }
        }
        for (i in out.indices) out[i] /= max(sum[i], 1e-8f); return out
    }
}
