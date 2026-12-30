package com.flapjaw.game.audio

import android.os.Handler
import android.os.Looper
import android.os.Process
import android.util.Log
import java.util.Collections
import java.util.concurrent.Executors
import java.util.concurrent.Future
import kotlin.math.*

/** From a to b in [n] steps; [i] is the step. */
internal fun fade(a: Short, b: Short, i: Int, n: Int): Short = ((a * (n - i) + b * i) / n).toShort()

/**
 * A sound of [size] samples to be heard round and round. [pcm] may be only a piece of it, starting at [from], while the rest is still in the making.
 * [mouth] is how far the mouth opens for each 20 ms of the whole.
 */
class Round(private val pcm: ShortArray, val from: Int = 0, val size: Int = pcm.size, val mouth: FloatArray? = null) {
    operator fun get(at: Int) = pcm[(at - from).mod(size)]
    fun has(at: Int, n: Int) = pcm.size == size || (at - from).mod(size) + n <= pcm.size
}

/** Hands out a [Round] block by block without an end. The next one takes over at the same place, in the course of one block, as soon as it has that place. */
internal class Turntable(private var now: Round) {
    private var next: Round? = null
    private var gone = 0L
    // A piece whose rest is not there in time starts over, and from the sample number [turn] on the place is another
    private var turn = 0L; private var before = 0L; private var shift = now.from.toLong()

    /** The place that goes out next. */
    val at: Int @Synchronized get() = where(gone)
    /** The place of the sample that went out as number [n]. */
    @Synchronized fun where(n: Long): Int = ((if (n < turn) before else shift) + n).mod(now.size)
    @Synchronized fun put(r: Round) { next = r }
    @Synchronized fun read(out: ShortArray) {
        val n = out.size; val old = now; val a = at; var b = a; val r = next
        if (r != null && r.has(a, 2 * n)) { now = r; next = null }
        else if (!old.has(a, 2 * n)) { b = old.from; before = shift; turn = gone; shift = b - gone }
        val same = now === old && a == b
        for (i in 0 until n) out[i] = if (same) old[a + i] else fade(old[a + i], now[b + i], i, n)
        gone += n
    }
}

/** The player's first lines of a take straight after one another, over the film's own sound at those moments. A silence of up to [gap] ms stays in. */
class Loop(take: ShortArray, bed: ShortArray, gap: Int = 1000) {
    private val loud = Loudness(take); private val parts = stretches(loud, gap)
    private val voice = join(take); private val under = join(bed)
    val size get() = voice.size

    /** The moment in the film that is heard at [ms] of the loop. */
    fun filmMs(ms: Int): Int { var left = msToSamples(ms); for (p in parts) { if (left < p.n) return samplesToMs(p.first + left); left -= p.n }; return samplesToMs(parts.last().last) }

    /** Each part begins with the fading rest of the one before it, and the first with that of the last, so there is no click where they meet. */
    private fun join(x: ShortArray): ShortArray {
        val y = ShortArray(parts.sumOf { it.n }); var at = 0; var old = parts.last()
        for (p in parts) {
            for (i in 0 until p.n) { val v = x.getOrElse(p.first + i) { 0 }; y[at + i] = if (i < FRAME) fade(x.getOrElse(old.last + 1 + i) { 0 }, v, i, FRAME) else v }
            at += p.n; old = p
        }
        return y
    }

    /** With [fx] on the voice and mixed as in the film: all of it, or [len] samples from [from] on. Slow; off the main thread. */
    fun render(fx: List<FxSlot>, from: Int = 0, len: Int = size): Round {
        // What was heard just before belongs to it: echoes, and how far the film's sound is turned down. The whole take sets the level, as in the film; a quiet piece alone would come out loud
        val n = LEAD + len + RATE / 100; val a = from - LEAD
        val v = FxRack.apply(ShortArray(n) { voice[(a + it).mod(size)] }, fx, loud.talk)
        val mix = Mixer.mix(ShortArray(n) { under[(a + it).mod(size)] }, listOf(v), loud.talk)
        val out = mix.copyOfRange(LEAD, LEAD + len)
        if (len < size) return Round(out, from, size)
        for (i in 0 until FRAME) out[size - FRAME + i] = fade(out[size - FRAME + i], mix[LEAD - FRAME + i], i, FRAME)
        return Round(out, mouth = Mixer.mouth(v).copyOfRange(LEAD / FRAME, (LEAD + size) / FRAME))
    }

    internal companion object {
        private const val LEAD = 20 * FRAME
        private val IntRange.n get() = last + 1 - first

        /** Where in a take somebody talks, in samples and whole frames: enough of it for the ear, and short enough for quick work. */
        fun stretches(l: Loudness, gap: Int): List<IntRange> {
            val end = max(l.rms.size, 1); val all = ArrayList<IntRange>()
            for (f in l.rms.indices) if (l.rms[f] >= l.gate) { val p = all.lastOrNull(); if (p != null && f - p.last <= gap / 20) all[all.size - 1] = p.first..f else all += f..f }
            val out = ArrayList<IntRange>(); var n = 0
            // A little air around the words, and room for an echo after them
            for (p in all) { if (n >= 300) break; val a = max(p.first - 10, (out.lastOrNull()?.last ?: -1) + 1); val b = min(min(p.last + 25, end - 1), a + 449 - n); if (b >= a) { out += a..b; n += b + 1 - a } }
            if (out.isEmpty()) out += 0..min(299, end - 1).also { n = it + 1 }
            // One short shout would come round again too soon
            if (n < 150) { val p = out.removeAt(out.size - 1); val b = min(end - 1, p.last + 150 - n); val a = max((out.lastOrNull()?.last ?: -1) + 1, p.first - (150 - n - (b - p.last))); out += a..b }
            return out.map { it.first * FRAME until (it.last + 1) * FRAME }
        }
    }
}

/**
 * Keeps a [Loop] playing while the effects on it change. The sound of before goes on until the first piece of the new one is there, and only the latest
 * wish counts. While nobody wants anything the other effects are made ahead. Main thread only; [make] runs off it. [onCut]: a call took over, or true: it can't be made.
 */
class LiveFx(private val player: PcmPlayer, make: () -> Loop, private val onStart: () -> Unit, private val onBack: () -> Unit, private val onCut: (failed: Boolean) -> Unit) {
    private val main = Handler(Looper.getMainLooper())
    private val pool = Executors.newSingleThreadExecutor { Thread(it, "effects").apply { isDaemon = true } }
    /** The latest sounds, below 1 MB each. A small phone keeps few and makes none ahead. */
    private val keep = if (Runtime.getRuntime().maxMemory() < 200L shl 20) 4 else FxRack.all.size + 4
    private val made: MutableMap<List<FxSlot>, Round> = Collections.synchronizedMap(object : LinkedHashMap<List<FxSlot>, Round>(32, 0.75f, true) {
        override fun removeEldestEntry(e: MutableMap.MutableEntry<List<FxSlot>, Round>) = size > keep })
    @Volatile private var loop: Loop? = null
    private var job: Future<*>? = null; private var turn = 0; private var started = false
    /** The first piece for the latest wish is still being made, and what a finger on the slider has asked for since. */
    private var busy = false; private var later: List<FxSlot>? = null
    private var mouth = FloatArray(0)

    init { pool.execute { try { loop = make() } catch (e: Throwable) { Log.e("flapjaw", "no loop", e) } } }

    /** How far the mouth is open, and the moment in the film, at [ms] of the loop. */
    fun mouth(ms: Int) = mouth.getOrElse(ms / 20) { 0f }
    fun filmMs(ms: Int) = loop?.filmMs(ms) ?: 0

    /** [drag]: one of many steps on the way, so each may wait for the one before to be heard. */
    fun want(fx: List<FxSlot>, drag: Boolean = false) {
        if (drag && busy) { later = fx; return }
        later = null; job?.cancel(true); val me = ++turn; val have = made[fx]; busy = have == null; have?.let(::put)
        fun tell(what: () -> Unit) { main.post { if (me == turn) what() } }
        job = pool.submit {
            try {
                Process.setThreadPriority(Process.THREAD_PRIORITY_DEFAULT)
                val l = loop ?: throw IllegalStateException("no loop")
                if (have == null) {
                    val piece = l.render(fx, player.ahead, min(PIECE, l.size)); tell { put(piece); main.postDelayed({ if (me == turn) { busy = false; later?.let { want(it, true) } } }, 80) }
                    val all = l.render(fx); made[fx] = all; tell { put(all) }
                }
                if (fx.size < 2 && keep > FxRack.all.size) { Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND - 1) // from 10 on Android gives it next to nothing, and the next wish would wait for that
                    val at = FxRack.all.indexOf(fx.firstOrNull()?.fx)
                    for (k in 1..FxRack.all.size) { val one = listOf(FxSlot(FxRack.all[(at + k) % FxRack.all.size])); if (!made.containsKey(one)) made[one] = l.render(one) } }
            } catch (e: InterruptedException) { // somebody wants something else
            } catch (e: Throwable) { Log.e("flapjaw", "effects failed", e); tell { busy = false; if (!started) onCut(true) } }
        }
    }

    private fun put(r: Round) {
        r.mouth?.let { mouth = it }
        if (started) player.swap(r) else { started = true; player.loop(r, onBack) { onCut(false) }; onStart() }
    }

    fun close() { turn++; pool.shutdownNow(); player.stop() }

    private companion object { const val PIECE = RATE * 3 / 2 }
}
