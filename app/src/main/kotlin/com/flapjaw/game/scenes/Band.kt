package com.flapjaw.game.scenes

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.tanh

/**
 * An instrument is one wave cycle that fades from [bright] to a duller copy, plus an envelope.
 * hold: level kept while the note lasts (0 = plucked). fall: seconds for the pluck to fade.
 */
internal class Inst(val attack: Float, val fall: Float, val hold: Float, val shine: Float, val vibrato: Float = 0f, val tremolo: Float = 0f, vararg bright: Float) {
    val hi = FloatArray(SIZE + 1); val lo = FloatArray(SIZE + 1)
    init {
        bright.forEachIndexed { h, a -> for (i in 0..SIZE) { val s = sin(2 * PI * (h + 1) * i / SIZE).toFloat() * a; hi[i] += s; lo[i] += s / (1f + h * 1.6f) } }
        val m = hi.maxOf { abs(it) }; for (i in 0..SIZE) { hi[i] /= m; lo[i] /= m }
    }
    companion object {
        const val SIZE = 1024
        val PLUCK = Inst(0.003f, 0.35f, 0f, 0.08f, 0f, 0f, 1f, 0.7f, 0.5f, 0.35f, 0.2f, 0.12f)
        val HARPSI = Inst(0.002f, 0.55f, 0f, 0.25f, 0f, 0f, 0.6f, 0.8f, 0.7f, 0.65f, 0.5f, 0.5f, 0.4f, 0.35f, 0.3f, 0.2f)
        val PIANO = Inst(0.004f, 0.9f, 0f, 0.15f, 0f, 0f, 1f, 0.5f, 0.32f, 0.2f, 0.1f, 0.1f, 0.05f)
        val VIBES = Inst(0.004f, 1.3f, 0f, 0.05f, 0f, 0.5f, 1f, 0.05f, 0f, 0.45f, 0f, 0f, 0f, 0f, 0f, 0.12f)
        val SQUEEZE = Inst(0.05f, 0.2f, 0.8f, 0.6f, 0.05f, 0.35f, 0.8f, 0.6f, 0.8f, 0.4f, 0.45f, 0.3f, 0.25f, 0.2f)
        val ORGAN = Inst(0.02f, 0.2f, 0.85f, 0.5f, 0.12f, 0.2f, 1f, 0.7f, 0.1f, 0.35f, 0f, 0.05f, 0f, 0.2f)
        val BRASS = Inst(0.035f, 0.18f, 0.7f, 0.12f, 0.05f, 0f, 1f, 0.95f, 0.8f, 0.7f, 0.5f, 0.35f, 0.25f, 0.15f)
        val TUBA = Inst(0.03f, 0.25f, 0.5f, 0.08f, 0f, 0f, 1f, 0.55f, 0.3f, 0.14f, 0.05f)
        val BASS = Inst(0.008f, 0.5f, 0.1f, 0.06f, 0f, 0f, 1f, 0.5f, 0.25f, 0.1f)
        val WAIL = Inst(0.09f, 0.3f, 0.95f, 0.5f, 0.45f, 0f, 1f, 0.12f, 0.06f)
        val REED = Inst(0.03f, 0.2f, 0.8f, 0.4f, 0.12f, 0f, 1f, 0.05f, 0.6f, 0.05f, 0.4f, 0.03f, 0.2f, 0f, 0.1f)
        val CLARINET = Inst(0.045f, 0.25f, 0.85f, 0.7f, 0.14f, 0.1f, 1f, 0.05f, 0.55f, 0.07f, 0.3f, 0.08f, 0.17f, 0.07f, 0.09f, 0.05f, 0.05f)
        val BELLOWS = Inst(0.05f, 0.3f, 0.9f, 1.5f, 0f, 0f, 0.7f, 0.8f, 0.7f, 0.55f, 0.45f, 0.35f, 0.25f, 0.2f, 0.14f, 0.1f, 0.07f)
        val PURE = Inst(0.004f, 0.3f, 1f, 0.3f, 0f, 0f, 1f, 0.18f, 0.08f)
    }
}

/** Mixes notes and noises for one film. Times are seconds, pitches MIDI numbers, sweeps Hz. */
internal class Band(ms: Int) {
    private val n = (ms.toLong() * RATE / 1000).toInt()
    val out = FloatArray(n)
    var seed = 12345
    private fun white(): Float { seed = seed * 1664525 + 1013904223; return seed / 2147483648f }

    fun note(at: Float, midi: Float, dur: Float, vol: Float, i: Inst) = sweep(at, dur, hz(midi), hz(midi), vol, i)

    /** Slides between two pitches; wobble adds a cartoon spring of [wobble] semitones at [rate] Hz. */
    fun sweep(at: Float, dur: Float, f0: Float, f1: Float, vol: Float, i: Inst = Inst.PURE, wobble: Float = 0f, rate: Float = 11f) {
        val from = (at * RATE).toInt(); val body = (dur * RATE).toInt()
        val tail = if (i.hold > 0f) (0.07f * RATE).toInt() else (i.fall * 3.5f * RATE).toInt()
        val len = min(if (i.hold > 0f) body + tail else min(max(body, 1200) * 4, tail), n - from)
        val att = max(1f, i.attack * RATE); val fall = exp(-1f / (i.fall * RATE)); val dull = exp(-1f / (i.shine * RATE))
        var ph = 0f; var env = 1f; var shine = 1f; var step = 0f; var trem = 1f
        val ratio = f1 / f0
        for (k in 0 until len) {
            if (k and 31 == 0) {
                val s = k.toFloat() / RATE; val u = min(1f, k.toFloat() / body)
                var f = f0 * ratio.pow(u)
                val bend = (if (i.vibrato > 0f) i.vibrato * min(1f, s * 3) * sin(s * 34.5f) else 0f) + (if (wobble > 0f) wobble * sin(s * rate * 6.283f) else 0f)
                if (bend != 0f) f *= 2f.pow(bend / 12)
                step = f * Inst.SIZE / RATE; trem = 1 - i.tremolo * 0.5f * (1 + sin(s * 36f)) * 0.5f
            }
            env = i.hold + (env - i.hold) * fall; shine *= dull
            var a = env * trem; if (k < att) a *= k / att
            if (k > len - 200) a *= (len - k) / 200f
            if (i.hold > 0f && k > body) a *= 1 - (k - body).toFloat() / tail
            else if (i.hold == 0f && k > body) a *= max(0f, 1 - (k - body) / (0.6f * RATE))
            val x = ph.toInt(); val fr = ph - x
            val h = i.hi[x] + (i.hi[x + 1] - i.hi[x]) * fr; val l = i.lo[x] + (i.lo[x + 1] - i.lo[x]) * fr
            if (from + k >= 0) out[from + k] += (l + (h - l) * shine) * a * vol
            ph += step; while (ph >= Inst.SIZE) ph -= Inst.SIZE
        }
    }

    /** Filtered noise whose pitch slides f0 -> f1. narrow: 0 airy .. 1 whistling. swell: loudest in the middle, else at the start. */
    fun hiss(at: Float, dur: Float, f0: Float, f1: Float, vol: Float, narrow: Float = 0.3f, swell: Boolean = false) {
        val from = (at * RATE).toInt(); val len = min((dur * RATE).toInt(), n - from)
        var low = 0f; var band = 0f; val q = 1.4f - narrow * 1.32f; var g = 0f
        for (k in 0 until len) {
            val u = k.toFloat() / (dur * RATE)
            if (k and 31 == 0) g = 2 * sin(PI.toFloat() * min(7500f, f0 * (f1 / f0).pow(u)) / RATE)
            low += g * band; band += g * (white() - low - q * band)
            val e = if (swell) sin(PI.toFloat() * u).let { it * it } else (1 - u) * (1 - u) * min(1f, k / 90f)
            if (from + k >= 0) out[from + k] += band * e * vol * (0.7f + narrow)
        }
    }

    /** Mixes in a stroke of the [Orchestra]. */
    fun hit(at: Float, stroke: FloatArray, vol: Float) { val from = (at * RATE).toInt(); for (k in 0 until min(stroke.size, n - from)) out[from + k] += stroke[k] * vol }
    /** Throws the first [by] samples away and makes room for as many at the end. */
    fun shift(by: Int) { out.copyInto(out, 0, by); out.fill(0f, n - by) }

    // ---- drums and props ----
    fun kick(at: Float, v: Float = 0.7f) = sweep(at, 0.13f, 130f, 42f, v, THUMP)
    fun snare(at: Float, v: Float = 0.4f) { hiss(at, 0.13f, 2600f, 1800f, v, 0.1f); sweep(at, 0.05f, 220f, 160f, v * 0.5f, THUMP) }
    fun hat(at: Float, v: Float = 0.16f, dur: Float = 0.05f) = hiss(at, dur, 7200f, 7400f, v, 0.2f)
    fun brush(at: Float, v: Float = 0.16f) = hiss(at, 0.2f, 3200f, 4600f, v, 0f, true)
    fun block(at: Float, midi: Float = 84f, v: Float = 0.35f) = sweep(at, 0.04f, hz(midi) * 1.1f, hz(midi), v, KNOCK)
    fun thud(at: Float, v: Float = 1f) { sweep(at, 0.22f, 150f, 38f, v, THUMP); hiss(at, 0.12f, 500f, 180f, v * 0.7f, 0f) }
    fun boing(at: Float, v: Float = 0.5f, f: Float = 170f, dur: Float = 0.6f) = sweep(at, dur, f, f * 2.1f, v, Inst.PLUCK, 3f, 14f)
    fun pop(at: Float, v: Float = 0.6f, f: Float = 420f) = sweep(at, 0.05f, f, f * 2.6f, v, KNOCK)
    fun whoosh(at: Float, dur: Float, v: Float = 0.4f, f0: Float = 400f, f1: Float = 1600f) = hiss(at, dur, f0, f1, v, 0.45f, true)
    fun ding(at: Float, midi: Float = 88f, v: Float = 0.4f) { note(at, midi, 1.2f, v, Inst.VIBES); note(at, midi + 12.1f, 0.6f, v * 0.3f, Inst.VIBES) }
    fun squeak(at: Float, dur: Float = 0.18f, f0: Float = 900f, f1: Float = 1500f, v: Float = 0.25f) = sweep(at, dur, f0, f1, v, Inst.REED, 0.6f, 23f)
    fun splash(at: Float, v: Float = 0.6f) { hiss(at, 0.7f, 2600f, 500f, v, 0.1f); for (i in 0..4) sweep(at + 0.1f + i * 0.07f, 0.05f, 400f + 180 * i, 900f + 200 * i, v * 0.25f) }
    fun crash(at: Float, v: Float = 0.9f, glass: Boolean = false) {
        if (!glass) thud(at, v)
        hiss(at, if (glass) 0.35f else 0.7f, if (glass) 6000f else 1800f, if (glass) 5000f else 500f, v * 0.8f, 0f)
        for (i in 0..8) sweep(at + 0.02f + rnd(i) * 0.4f, 0.05f, (if (glass) 2300f else 500f) * (1 + rnd(i + 20)), (if (glass) 2200f else 420f) * (1 + rnd(i + 20)), v * 0.2f, if (glass) Inst.VIBES else KNOCK)
    }

    // ---- arranging ----
    /** One pitch per step; 0 rests, -1 holds the note before it. */
    fun tune(at: Float, step: Float, vol: Float, i: Inst, vararg notes: Int) {
        for (k in notes.indices) if (notes[k] > 0) {
            var len = 1; while (k + len < notes.size && notes[k + len] == -1) len++
            note(at + k * step, notes[k].toFloat(), len * step * 0.92f, vol, i)
        }
    }
    fun chord(at: Float, dur: Float, vol: Float, i: Inst, vararg notes: Int) { for (m in notes) note(at, m.toFloat(), dur, vol, i) }
    /** Turns down what is written so far between two moments. Write the music, dip it, then add the effects. */
    fun dip(a: Float, b: Float, level: Float = 0f, fade: Float = 0.04f) {
        for (k in max(0, ((a - fade) * RATE).toInt()) until min(n, ((b + fade) * RATE).toInt())) {
            val s = k.toFloat() / RATE; val e = min(((s - a + fade) / fade).coerceIn(0f, 1f), ((b + fade - s) / fade).coerceIn(0f, 1f))
            out[k] *= 1 + (level - 1) * e
        }
    }

    /** Peaks near -10 dBFS so that voices sit on top. [air]: how much of the room around it is heard. [start], [end]: samples of fade. */
    fun print(peak: Float = 10300f, air: Float = 0.16f, ring: Float = 0.6f, start: Int = 480, end: Int = 480): ShortArray {
        val room = Room(ring); for (k in out.indices) out[k] = tanh((out[k] + room.run(out[k]) * air) * 0.9f)
        val lean = out.average().toFloat(); for (k in out.indices) out[k] -= lean
        for (k in 0 until min(n, start)) out[k] *= k / start.toFloat()
        for (k in 0 until min(n, end)) out[n - 1 - k] *= k / end.toFloat()
        val g = peak / max(0.05f, out.maxOf { abs(it) })
        return ShortArray(n) { (out[it] * g).toInt().toShort() }
    }

    private companion object {
        const val RATE = 48000
        fun hz(midi: Float) = Orchestra.hz(midi)
        val THUMP = Inst(0.002f, 0.11f, 0f, 0.03f, 0f, 0f, 1f, 0.2f, 0.05f)
        val KNOCK = Inst(0.001f, 0.05f, 0f, 0.02f, 0f, 0f, 1f, 0.3f, 0.35f, 0.1f)
    }
}
