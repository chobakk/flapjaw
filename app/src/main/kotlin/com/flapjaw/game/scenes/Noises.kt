package com.flapjaw.game.scenes

import com.flapjaw.game.scenes.Orchestra.Companion.clap
import com.flapjaw.game.scenes.Orchestra.Companion.knock
import com.flapjaw.game.scenes.Orchestra.Companion.ping
import com.flapjaw.game.scenes.Orchestra.Companion.skin
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/** The box of noises beside the stage: short sounds of the interface. [take] picks one of several versions, so that nothing sounds like a machine. */
internal class Props {
    private val hands = Orchestra()
    private fun s(t: Float) = (t * RATE).toInt()

    fun tap(take: Int) = Band(120).apply { pop(0f, 0.5f, floatArrayOf(380f, 430f, 345f)[take]); block(0.004f, floatArrayOf(79f, 81f, 77f)[take], 0.3f); knock(out, 0.12f, 0.003f, 2600f, seed = take) }.print(7500f, 0.1f, 0.3f, 12)
    fun back() = Band(200).apply { block(0f, 79f, 0.4f); pop(0f, 0.25f, 420f); block(0.062f, 72f, 0.45f); knock(out, 0.1f, 0.004f, 1500f, s(0.062f)) }.print(7000f, 0.12f, 0.3f, 12)
    fun toggle() = Band(200).apply { knock(out, 0.35f, 0.003f, 3200f); block(0f, 74f, 0.35f); knock(out, 0.3f, 0.003f, 4200f, s(0.055f)); block(0.055f, 81f, 0.4f) }.print(8000f, 0.12f, 0.3f, 12)

    /** Three, two, one: each higher and busier than the one before. Gone after half a second, before a recording starts. */
    fun tick(take: Int) = Band(520).apply {
        val m = floatArrayOf(69f, 74f, 81f)[take]; hit(0f, hands.santur(m), 0.55f); hit(0f, hands.santur(m - 12), 0.35f); hit(0f, hands.tom(), 0.5f); block(0f, m + 5, 0.3f)
        if (take > 0) hit(0f, hands.jingle(), 0.12f * take); if (take > 1) { hit(0.07f, hands.bak(), 0.22f); hit(0.13f, hands.bak(1), 0.3f) }
    }.print(15000f, 0.14f, 0.5f, 12, 12000)

    fun whoosh() = Band(420).apply { hiss(0f, 0.36f, 420f, 2100f, 0.5f, 0.3f, true); hiss(0.05f, 0.33f, 1500f, 4800f, 0.22f, 0.1f, true); hiss(0f, 0.3f, 180f, 500f, 0.4f, 0.2f, true) }.print(8000f, 0.2f, 0.5f, 48)

    /** Heavy velvet on a brass rail: cloth in waves, rings that rattle past, a soft bump at the end. */
    fun curtain() = Band(2100).apply {
        for (i in 0..8) { val at = i * 0.17f; val u = i / 8f; hiss(at, 0.42f, 380f + 260 * rnd(i + 60), 700f + 500 * rnd(i + 70), 0.5f * (0.6f + 0.4f * sin(PI.toFloat() * u)), 0.05f, true); hiss(at + 0.04f, 0.3f, 2400f, 3600f, 0.12f, 0f, true) }
        for (i in 0 until 52) { val u = i / 52f; ping(out, s(0.06f + u * 1.45f + 0.03f * rnd(i + 80)), 2300f + 3600 * rnd(i + 90), 0.05f * (0.4f + 0.6f * sin(PI.toFloat() * u)), 0.03f + 0.05f * rnd(i + 95)) }
        val end = FloatArray(12000).also { skin(it, 1f, 82f, 0.2f, 0.07f, 1f, 1f, 1.7f, 0.6f, 3f, 0.4f) }; hit(1.56f, end, 0.38f); knock(out, 0.12f, 0.02f, 420f, s(1.56f))
    }.print(14000f, 0.25f, 0.9f, 240)

    /** A full house: thirty-odd pairs of hands, each with its own pace and place, and people who can't keep quiet. */
    fun applause() = Band(5200).apply {
        fun size(t: Float) = min(1f, t / 0.35f) * (if (t < 2.4f) 1f else (1 - (t - 2.4f) / 2.5f).coerceAtLeast(0f).pow(1.3f))
        for (p in 0 until 38) { var t = 0.02f + 0.3f * rnd(p * 7 + 1); val pace = 0.17f + 0.1f * rnd(p * 7 + 2); val far = 0.25f + 0.75f * rnd(p * 7 + 3); val f = 750f + 1300 * rnd(p * 7 + 4); val stop = 2.7f + 2.1f * rnd(p * 7 + 5); var i = 0
            while (t < stop) { clap(out, s(t), 0.3f * far * size(t) * (0.75f + 0.5f * rnd(p * 50 + i)), f * (0.92f + 0.16f * rnd(p * 51 + i)), p * 60 + i % 5); t += pace * (0.88f + 0.24f * rnd(p * 53 + i)); i++ } }
        for (v in 0 until 16) voice(out, 0.05f + 1.3f * rnd(v + 200), 0.7f + 1.2f * rnd(v + 220), (if (v % 2 == 0) 130f else 235f) * (0.85f + 0.5f * rnd(v + 240)), v % 3 == 0, 0.085f * (0.4f + 0.6f * rnd(v + 260)), v)
        for ((at, f) in listOf(0.7f to 1750f, 1.5f to 2050f)) { sweep(at, 0.16f, f, f * 1.35f, 0.035f); sweep(at + 0.2f, 0.34f, f * 1.15f, f * 1.5f, 0.045f); sweep(at + 0.54f, 0.2f, f * 1.5f, f * 0.9f, 0.035f) }
        hiss(0f, 4.6f, 900f, 1100f, 0.10f, 0f, true)
    }.print(14000f, 0.3f, 1.4f, 240, 9600)

    /** Somebody shouting "yeah" or "woo": a buzzing throat behind a mouth that changes shape. */
    private fun voice(out: FloatArray, at: Float, dur: Float, f: Float, woo: Boolean, vol: Float, seed: Int) {
        val m1 = Peak(if (woo) 390f else 640f, 5f); val m2 = Peak(if (woo) 850f else 1750f, 7f); val m3 = Peak(2700f, 7f); val g = Grain(seed + 900); var ph = 0f; var drift = 0f; val from = s(at)
        for (k in 0 until min(s(dur), out.size - from)) { val t = k.toFloat() / RATE; val u = t / dur
            if (k and 63 == 0) drift += (g.next() * 0.03f - drift * 0.02f)
            val hz = f * (1 + 0.55f * sin(PI.toFloat() * min(1f, u * 1.25f)).pow(0.7f)) * (1 + 0.012f * sin(t * 36 + seed) + drift * 0.3f); ph += hz / RATE; if (ph >= 1) ph -= 1
            // a throat closes faster than it opens
            val x = (if (ph < 0.6f) 6f * ph * ph else 0f) - 0.43f + g.next() * 0.16f
            out[from + k] += (m1.run(x) + m2.run(x) * 0.8f + m3.run(x) * 0.35f) * vol * min(1f, t * 14) * min(1f, (1 - u) * 3.5f) }
    }

    /** A snare rolls louder and louder and ends in a cymbal. The crash is at [ROLL] seconds. */
    fun drumroll() = Band(4300).apply {
        val stroke = Array(3) { v -> FloatArray(5760).also { o -> skin(o, 0.5f, 185f, 0.05f, 0.05f, 1f, 1f, 1.6f, 0.6f, 2.4f, 0.4f); val g = Grain(400 + v); val p = Peak(3300f, 0.5f); val q = Peak(6500f, 0.7f); for (k in o.indices) { val n = g.next(); o[k] += (p.run(n) * 0.9f + q.run(n) * 0.5f) * exp(-k / 1900f) * min(1f, k / 24f) * min(1f, (5760 - k) / 960f) } } }
        var t = 0f; var i = 0; while (t < ROLL - 0.02f) { val u = t / ROLL; hit(t + rnd(i + 30) * 0.004f, stroke[i % 3], (0.1f + 0.55f * u * u) * (if (i % 2 == 0) 1f else 0.8f)); t += 0.043f; i++ }
        hit(ROLL, hands.cymbal(), 0.6f); hit(ROLL, stroke[0], 0.6f); hit(ROLL, hands.tom(), 0.9f); hit(ROLL, hands.daf(), 0.8f)
    }.print(17000f, 0.22f, 1.2f, 48, 9600)

    /** A rubber stamp on a wooden desk. */
    fun stamp() = Band(520).apply { val o = FloatArray(12000).also { skin(it, 1f, 128f, 0.25f, 0.06f, 1f, 1f, 1.9f, 0.7f, 3.1f, 0.6f, 5.2f, 0.4f) }; hit(0f, o, 0.55f); knock(out, 1.9f, 0.014f, 850f); knock(out, 1.1f, 0.006f, 2700f)
        hiss(0.11f, 0.09f, 2600f, 3800f, 0.12f, 0f); knock(out, 0.12f, 0.004f, 1500f, s(0.17f)) }.print(17000f, 0.18f, 0.5f, 12)

    /** A paper popper and its shower of scraps. */
    fun pop() = Band(1300).apply { knock(out, 1.6f, 0.010f, 1100f); pop(0f, 0.7f, 260f); hiss(0f, 0.16f, 4200f, 1500f, 0.6f, 0f)
        for (i in 0 until 70) { val u = rnd(i + 500); val at = 0.05f + 1.0f * u * u; knock(out, 0.13f * (1 - at * 0.75f), 0.0025f + 0.004f * rnd(i + 510), 2500f + 5000 * rnd(i + 520), s(at), i) } }.print(15000f, 0.2f, 0.7f, 12)

    /** Two clicks of a shutter, the puff of the lamp and the whine of it loading again. */
    fun flash() = Band(1000).apply { knock(out, 0.9f, 0.004f, 3600f); knock(out, 0.7f, 0.006f, 1800f, s(0.07f)); hiss(0.005f, 0.24f, 5200f, 1800f, 0.45f, 0f); sweep(0.14f, 0.75f, 2400f, 6200f, 0.022f, Inst.PURE) }.print(13000f, 0.16f, 0.5f, 12, 7200)

    /** A ripe tomato against a cinema screen: a slap, the wet inside, and drops that follow. */
    fun splat(take: Int) = Band(620).apply { val d = floatArrayOf(1f, 1.14f, 0.88f)[take]; knock(out, 0.9f, 0.012f, 520f * d, seed = take + 20); pop(0f, 0.35f, 170f * d); hiss(0.004f, 0.17f, 1500f * d, 380f, 0.75f, 0.15f); hiss(0.03f, 0.22f, 700f * d, 260f, 0.4f, 0.35f)
        for (i in 0..5) { val u = rnd(i + 40 * take + 600); pop(0.1f + 0.05f * i + 0.04f * u, 0.16f - 0.02f * i, (420f + 500 * u) * d) } }.print(9000f, 0.1f, 0.35f, 24)

    /** A rose on the boards: leaves rustle, and a small glint. */
    fun petals(take: Int) = Band(700).apply { hiss(0f, 0.16f, 2600f, 4300f, 0.4f, 0.2f, true); hiss(0.1f, 0.2f, 3600f, 2200f, 0.25f, 0.2f, true); knock(out, 0.25f, 0.006f, 700f, s(0.03f)); val f = Orchestra.hz(floatArrayOf(88f, 91f)[take]); ping(out, s(0.05f), f, 0.16f, 0.3f); ping(out, s(0.12f), f * 1.4983f, 0.1f, 0.3f) }.print(6500f, 0.14f, 0.5f, 48)

    /** A little brass bell for every point; in a row they climb a scale. */
    fun score(take: Int) = Band(700).apply { val f = Orchestra.hz(floatArrayOf(86f, 89f, 91f, 93f, 96f, 98f)[take]); ping(out, 0, f, 0.5f, 0.55f); ping(out, 0, f * 2.76f, 0.2f, 0.22f); ping(out, 0, f * 5.4f, 0.07f, 0.1f); ping(out, s(0.055f), f * 1.4983f, 0.35f, 0.5f); knock(out, 0.12f, 0.002f, 5200f) }.print(5000f, 0.16f, 0.7f, 12, 4800)

    /** A poked puppet: air through a small reed. Surprised, asking, giggling, offended. */
    fun squeak(take: Int) = Band(520).apply { fun air(at: Float, dur: Float, a: Float, b: Float, v: Float) { sweep(at, dur, a, b, v, Inst.REED, 0.35f, 19f); sweep(at, dur, a * 2.01f, b * 2.03f, v * 0.25f, Inst.PURE); hiss(at, dur + 0.03f, a * 3, b * 3, v * 0.35f, 0.25f, true) }
        when (take) { 0 -> { air(0f, 0.07f, 620f, 1350f, 0.5f); air(0.07f, 0.13f, 1350f, 880f, 0.45f) }; 1 -> { air(0f, 0.1f, 760f, 690f, 0.4f); air(0.13f, 0.17f, 720f, 1480f, 0.5f) }
            2 -> for (i in 0..3) air(i * 0.085f, 0.06f, 1050f + 90 * i, 1420f - 60 * i, 0.5f - 0.07f * i); else -> { air(0f, 0.06f, 900f, 1150f, 0.45f); air(0.06f, 0.3f, 1150f, 430f, 0.5f) } }
    }.print(6000f, 0.12f, 0.4f, 24)

    fun fanfare() = Band(3000).apply {
        fun horns(at: Float, dur: Float, vol: Float, vararg m: Int) { for (x in m) for (d in floatArrayOf(-0.06f, 0f, 0.07f)) note(at + 0.004f * d, x + d, dur, vol / 3, Inst.BRASS) }
        val e = 1f / 6
        for ((i, m) in intArrayOf(65, 69, 72).withIndex()) { horns(i * e, 0.13f, 0.4f, m, m - 12); hit(i * e, hands.bak(i), 0.3f) }
        horns(3 * e, 0.3f, 0.3f, 65, 69, 74, 77); hit(3 * e, hands.tom(), 0.7f); horns(5 * e, 0.13f, 0.28f, 64, 67, 72, 79)
        horns(1f, 1.05f, 0.28f, 53, 65, 69, 72, 81); note(1f, 41f, 1f, 0.2f, Inst.TUBA); hit(1f, hands.cymbal(), 0.35f); hit(1f, hands.daf(), 0.45f); hit(1f, hands.tom(), 0.5f)
        for (i in 0..5) hit(1f + i / 12f, hands.santur(intArrayOf(77, 81, 84, 89, 84, 89)[i] + 0f), 0.3f)
    }.print(17000f, 0.3f, 1.3f, 24, 14400)

    /** The one lamp in the dark: it clacks over to the next puppet every half second (Engine.HALT) over a roll that swells and a heart that beats faster; at three seconds everything goes out, and nobody breathes. */
    fun suspense() = Band(3700).apply {
        val soft = FloatArray(9600).also { skin(it, 1f, 92f, 0.05f, 0.06f, 1f, 1f, 1.6f, 0.5f, 2.3f, 0.3f) }
        var t = 0f; var i = 0; while (t < 2.96f) { val u = t / 3; hit(t + rnd(i + 30) * 0.006f, soft, (0.05f + 0.30f * u * u) * (0.8f + 0.4f * rnd(i + 90))); t += 0.052f; i++ }
        for (k in 0..5) { val at = k * 0.5f; knock(out, 0.8f, 0.005f, 1900f, s(at)); knock(out, 0.5f, 0.012f, 700f, s(at + 0.02f)); hiss(at - 0.12f, 0.22f, 700f, 1900f, 0.25f, 0.4f, true)
            note(at, 53f + k, 0.42f, 0.07f + 0.012f * k, Inst.REED); note(at, 59f + k, 0.42f, 0.06f + 0.012f * k, Inst.REED); hit(at, hands.tom(), 0.35f + 0.09f * k); hit(at + if (k < 3) 0.2f else 0.16f, hands.tom(), 0.2f + 0.05f * k) }
        knock(out, 2.4f, 0.012f, 900f, s(3f)); knock(out, 1.3f, 0.004f, 2600f, s(3f)); sweep(3.02f, 0.35f, 700f, 180f, 0.05f)
    }.print(15000f, 0.25f, 0.9f, 48, 4800)

    /** All lamps at once, something golden falls from the flies and lands in somebody's hands at [CATCH]; then everything that has a bell or a skin. */
    fun triumph() = Band(4600).apply {
        fun horns(at: Float, dur: Float, vol: Float, vararg m: Int) { for (x in m) for (d in floatArrayOf(-0.07f, 0f, 0.06f)) note(at + 0.004f * d, x + d, dur, vol / 3, Inst.BRASS) }
        fun drums(at: Float, v: Float) { hit(at, hands.daf(), 0.55f * v); hit(at, hands.tom(), 0.6f * v) }
        val b = CATCH; val e = 0.15f
        drums(0f, 1f); hit(0f, hands.cymbal(), 0.45f); horns(0f, 0.2f, 0.3f, 53, 60, 65, 69); sweep(0.05f, b - 0.07f, 2300f, 620f, 0.13f, Inst.PURE, 0.2f, 14f)
        ping(out, s(b), 1240f, 0.5f, 0.5f); ping(out, s(b), 1240f * 2.76f, 0.25f, 0.2f); ping(out, s(b), 1240f * 5.4f, 0.1f, 0.08f); drums(b, 0.8f); horns(b, 0.24f, 0.32f, 60, 65, 69, 72)
        // Six to the bar, as at any good wedding
        val tune = intArrayOf(0, 0, 72, 72, 74, 76, 77, -1, 72, 77, 79, 81, 82, 81, 79, 81, -1, -1)
        for ((i, m) in tune.withIndex()) { val at = b + i * e; if (m > 0) { val long = if (tune.getOrNull(i + 1) == -1) 1.8f * e else 0.85f * e; horns(at, long, 0.34f, m, m - 12); note(at, m - 5f, long, 0.07f, Inst.BRASS); hit(at, hands.santur(m + 12f), 0.22f) }
            when (i % 6) { 0 -> { drums(at, 0.8f); note(at, if (i < 12) 41f else 36f, 0.4f, 0.2f, Inst.TUBA) }; 3 -> hit(at, hands.tom(), 0.4f); else -> hit(at, hands.bak(i % 3), 0.28f) } }
        val z = b + 18 * e; drums(z, 1.1f); hit(z, hands.cymbal(), 0.55f); horns(z, 1.1f, 0.42f, 53, 60, 65, 69, 72, 77); note(z, 29f, 1.1f, 0.28f, Inst.TUBA)
        for (i in 0..11) hit(z + i / 14f, hands.santur(65f + intArrayOf(0, 4, 7, 12, 16, 19, 24, 19, 24, 28, 31, 36)[i]), 0.26f)
    }.print(17000f, 0.28f, 1.3f, 24, 14400)

    companion object { private const val RATE = 48000; const val ROLL = 1.7f; const val CATCH = .55f }
}
