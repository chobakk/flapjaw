package com.flapjaw.game.scenes

import android.graphics.Path
import com.flapjaw.game.ui.C
import kotlin.math.abs

private const val DIVA = 0; private const val MAESTRO = 1
/** Everything over the hole's front rim, so the diva sinks behind it. */
private val aboveHole = Path().apply { addRect(-200f, -200f, 1000f, 560f, Path.Direction.CW); addOval(330f, 514f, 760f, 606f, Path.Direction.CW) }
private const val NOTE = 11.3f; private const val FALLS = 14.7f; private const val HOLE = 18.95f

/** An opera star sings higher and higher; the theatre does not survive it. */
internal object HighNote : Film("highnote", 20800,
    Voice("diva", C.LILAC, 2200, 4500, 5900, 8600, 11300, 14600, 18000, 18900),
    Voice("maestro", C.LIME, 500, 1900, 4400, 6100, 8500, 10300, 15800, 17500)) {

    override val light = Light(250f, -200f, 0xFFFFE9B0.toInt(), 0.16f, 0xFF2A2060.toInt(), 0.2f)

    override fun Pen.play(t: Float) {
        val big = during(t, NOTE, 14.7f, 0.3f); val ruin = t > FALLS
        c.drawColor(DUSK)
        push()
        val inh = during(t, 10.2f, 11.5f, 0.4f)
        camera(400f + 70 * inh + 7 * big * wave(t, 13f), 300f - 20 * inh + 6 * big * wave(t, 17f) + 16 * jolt(t, FALLS, 0.7f), 1.03f + 0.25f * inh + 0.05f * big, 0.9f * big * wave(t, 7f))
        // painted set: arches and a sun
        dots(100f, 0f, 700f, 200f, 44f, 8f, NIGHT)
        ball(505f, 270f, 190f, 190f, C.MUSTARD, 6f)
        for (i in 0..1) { val x = 150f + i * 440; at(x + 30, 480f, if (ruin) 11f - 20 * i else 0f) { box(-34f, -330f, 34f, 0f, C.PINK, 6f); box(-48f, -352f, 48f, -326f, C.PINK, 6f, 6f); line(-12f, -310f, -12f, -10f, 4f); line(12f, -310f, 12f, -10f, 4f); if (t > 13f) crack(-20f, -300f, 130f) } }
        box(-80f, 470f, 900f, 720f, WOOD, 6f)
        for (i in 0..8) line(-60f + i * 116, 470f, -160f + i * 142, 640f, 4f)
        if (t > 12.6f) at(470f, 500f) { crack(0f, 0f, 90f); crack(-90f, 30f, 80f) }
        glass(t)
        val sink = ease(t, HOLE, 19.5f)
        if (sink > 0f) { ball(545f, 560f, 215f, 46f, C.INK, 6f); push(); c.clipPath(aboveHole); diva(t, sink); pop(); for (i in 0..5) if (t < 20f) at(545f + (i - 2.5f) * (70 + 160 * (t - HOLE)), 540f - 520 * (t - HOLE) * rnd(i + 2) + 640 * (t - HOLE) * (t - HOLE), i * 50 + 300 * (t - HOLE)) { box(-40f, -8f, 40f, 8f, WOOD, 5f) } }
        else diva(t, 0f)
        maestro(t, big)
        rings(t)
        if (big > 0.4f) for (i in 0..7) { val u = (t * 2.2f + i * 0.37f) % 1f; line(430f - 420 * u, 210f + i * 40, 330f - 430 * u, 214f + i * 41, 5f, C.WHITE) }
        chandelier(t, big)
        // side curtains, one comes down
        curtain(-40f, 0f, t, big); at(840f, 0f, 0f, 1f, flip = true) { curtain(0f, if (t > 13.4f) ease(t, 13.4f, 13.9f) else 0f, t, big) }
        blob(C.TOMATO, 6f, -80f, -60f, 900f, -60f, 900f, 40f, 740f, 74f, 600f, 40f, 460f, 70f, 320f, 40f, 180f, 72f, 40f, 40f, -80f, 60f)
        if (t in FALLS..16f) for (i in 0..8) { val u = t - FALLS; ball(60f + i * 40 + 60 * u * (i - 4) + 20, 545f - 60 * u - 130 * rnd(i), 58 * (1 - u * 0.75f), 50 * (1 - u * 0.75f), CREAM, 4f) }
        if (t in 16f..18f) for (i in 0..4) { val u = ((t - 16f - i * 0.25f)).coerceIn(0f, 0.8f) / 0.8f; if (u > 0f) at(mix(200f, 420f + i * 50, u), 540f - 330 * u * (1 - u) * 1.6f, 200 * u) { line(0f, 0f, 0f, 38f, 5f, PINE); ball(0f, 0f, 11f, 12f, C.TOMATO, 4f) } }
        pop()
    }

    private fun Pen.crack(x: Float, y: Float, h: Float) { line(x, y, x + h * 0.2f, y + h * 0.3f, 4f); line(x + h * 0.2f, y + h * 0.3f, x + h * 0.05f, y + h * 0.55f, 4f); line(x + h * 0.05f, y + h * 0.55f, x + h * 0.3f, y + h, 4f); line(x + h * 0.2f, y + h * 0.3f, x + h * 0.45f, y + h * 0.42f, 3f) }
    private fun Pen.curtain(x: Float, down: Float, t: Float, big: Float) = at(x, -20f + 380 * down, 0f, 1f) {
        val s = 8 * wave(t, 0.4f) + 26 * big * wave(t, 6f)
        blob(C.TOMATO, 7f, -60f, -40f, 130f, -40f, 128f + s, 200f, 74f + s, 380f, 112f + s, 620f, -60f, 620f)
        arc(30f, -20f, 40f + s, 200f, 20f + s, 600f, 5f); arc(80f, -20f, 86f + s, 200f, 44f + s, 372f, 5f); box(-60f, 366f, 84f + s, 386f, C.MUSTARD, 5f, 8f)
    }
    private fun Pen.chandelier(t: Float, big: Float) {
        val fall = if (t < 14.35f) 0f else ((t - 14.35f) / (FALLS - 14.35f)).coerceAtMost(1f); val y = 64f + 366 * fall * fall
        val sway = 4 * wave(t, 0.4f) + 20 * during(t, 7f, 14.4f, 1f) * wave(t, 1.1f)
        at(mix(250f, 178f, fall), if (fall < 1f) 20f else 0f, sway * (1 - fall)) {
            if (fall < 1f) line(0f, -60f, 0f, y - 20, 5f)
            at(0f, y, 7 * fall) {
                box(-10f, -40f, 10f, 0f, C.MUSTARD, 5f, 4f); arc(-8f, -20f, -100f, -10f, -110f, 40f, 7f); arc(8f, -20f, 100f, -10f, 110f, 40f, 7f)
                box(-122f, 36f, 122f, 52f, C.MUSTARD, 5f, 8f)
                for (i in 0..4) { val h = -104f + i * 52; box(h - 7, 8f, h + 7, 36f, CREAM, 4f); if (fall < 1f || i == 2) blob(C.TOMATO, 4f, h, -20f + 4 * wave(t, 5f, i * 0.2f), h + 8, 0f, h, 8f, h - 8, 0f); if (i < 4) blob(C.SKY, 4f, h + 26, 52f, h + 33, 66f, h + 26, 78f, h + 19, 66f) }
            }
        }
    }
    private fun Pen.glass(t: Float) {
        at(330f, 480f) {
            box(-34f, -92f, 34f, -78f, BROWN, 5f, 4f); line(0f, -78f, 0f, 0f, 8f); line(-24f, 2f, 24f, 2f, 8f)
            if (t < 7f) { val z = 3 * during(t, 3.4f, 4.6f) * wave(t, 14f) + 5 * during(t, 6f, 7.4f) * wave(t, 15f); at(z, -92f) { poly(C.SKY, 5f, -20f, -56f, 20f, -56f, 13f, 0f, -13f, 0f); line(-17f, -36f, 17f, -36f, 4f, C.WHITE); if (t > 4.1f) crack(-10f, -52f, 44f) } }
            else { val u = t - 7f; if (u < 1.2f) for (i in 0..7) at((i - 3.5f) * 200 * u, -110f - 300 * u * rnd(i + 3) + 640 * u * u, i * 47 + 400 * u) { poly(C.SKY, 4f, -9f, -8f, 11f, -3f, -2f, 13f) } }
        }
    }
    private fun Pen.rings(t: Float) {
        val m = mouth(DIVA); if (m < 0.03f) return
        val power = if (t < 5f) 0.6f else if (t < 10f) 0.85f else if (t < 16f) 1.35f else 0.35f
        for (i in 0..3) { val u = ((t * 1.9f + i * 0.25f) % 1f); val r = 60 + 330 * u * power; stroke(if (i % 2 == 0) C.WHITE else C.PINK, (11 * (1 - u) + 3) * power.coerceAtMost(1f)); c.drawArc(430f - r, 235f - r, 430f + r, 235f + r, 158f, 52f, false, p) }
    }

    private fun Pen.diva(t: Float, sink: Float) {
        val m = mouth(DIVA); val inh = ease(t, 10.2f, 11.2f) * (1 - ease(t, 11.4f, 14.4f)); val big = during(t, NOTE, 14.7f, 0.3f); val bow = during(t, 15.3f, 16.4f, 0.4f) + 0.2f * during(t, 16.6f, 17.4f)
        val hic = jolt(t, 18f, 0.5f, 3f)
        at(530f, 560f + 330 * sink, 3 * big + 2 * wave(t, 0.4f), 1f) {
            at(0f, 0f, 0f, 1 + 0.16f * inh, 1 + 0.05f * inh) {
                blob(C.TEAL, 7f, -170f, 0f, -120f, -90f, -72f - 26 * inh, -190f, -60f, -246f, 60f, -246f, 72f + 26 * inh, -190f, 120f, -90f, 172f, 0f, 0f, 20f)
                for (i in 0..4) arc(-150f + i * 62, -4f, -120f + i * 62, -26f, -90f + i * 62, -4f, 5f)
                arc(-100f, -124f, 0f, -96f, 100f, -124f, 6f, C.MUSTARD)
            }
            var ax = -96f; var ay = -168f; val s1 = during(t, 2.1f, 4.6f); val s2 = during(t, 5.8f, 8.8f)
            ax = mix(ax, -34f, s1); ay = mix(ay, -198f, s1); ax = mix(ax, -168f, s2 + big); ay = mix(ay, -262f + 9 * wave(t, 2f), s2 + big)
            val bx = mix(mix(120f, 168f, s2 + big), 60f, bow); val by = mix(mix(-160f, -286f, s2 + big), -150f, bow)
            limb(58f, -222f, bx, by, 128f, -1f, 30f, C.LILAC); ball(bx, by, 18f, 18f, C.LILAC, 5f)
            at(0f, -250f, 40 * -bow - 7 * m * (0.5f + big) + 8 * inh, 1 + 0.06f * inh) {
                for (i in 0..5) ball(-40f + i * 16, 6f + 7 * (1 - abs(i - 2.5f) / 2.5f), 9f, 9f, C.WHITE, 4f)
                flap(66f, -34f, -112f, m, 42f, 3) {
                    // small ears and a tower of a tiara
                    ball(44f, -122f, 15f, 18f, C.LILAC, 5f); ball(-14f, -128f, 15f, 18f, C.LILAC, 5f)
                    blob(C.LILAC, 7f, 70f, -40f, 60f, -104f, 14f, -126f, -34f, -104f, -58f, -78f, -106f, -72f, -118f, -34f, -100f, 2f, -20f, 8f, 50f, 0f)
                    ball(-94f, -66f, 6f, 9f, C.INK, 0f); ball(-70f, -70f, 6f, 9f, C.INK, 0f)
                    ball(26f, -48f, 14f, 9f, C.PINK, 0f)
                    val shut = during(t, 2.4f, 4.3f) + big; val lid = if (shut > 0.5f) 1f else maxOf(0.42f, blink(t, 2)) * (1 - during(t, 17.9f, 21f))
                    eye(-28f, -92f, 17f, -0.7f, 0f, lid, 0xFF8E78D8.toInt()); eye(18f, -92f, 17f, -0.7f, 0f, lid, 0xFF8E78D8.toInt())
                    brow(-30f, -120f - 5 * m, 14f, -10f, 5f); brow(20f, -120f - 5 * m, 14f, 10f, 5f)
                    at(20f, -124f, 8f + 5 * hic) { poly(C.MUSTARD, 5f, -36f, 4f, -44f, -30f, -20f, -14f, 0f, -44f, 20f, -14f, 44f, -30f, 36f, 4f); ball(0f, -46f, 6f, 6f, C.TOMATO, 3f); ball(0f, -8f, 6f, 6f, C.TOMATO, 3f) }
                    mark(DIVA, 0f, -170f)
                }
            }
            limb(-58f, -222f, ax, ay, 128f, 1f, 30f, C.LILAC); ball(ax, ay, 18f, 18f, C.LILAC, 5f)
            if (s2 + big > 0.4f) poly(C.WHITE, 4f, ax - 8, ay + 8, ax + 10, ay + 10, ax + 18 + 10 * wave(t, 3f), ay + 66, ax - 22 + 10 * wave(t, 3f), ay + 60)
        }
    }

    private fun Pen.maestro(t: Float, big: Float) {
        val m = mouth(MAESTRO); val buried = t > FALLS; val hush = during(t, 4.4f, 6.2f); val fear = during(t, 8.4f, 15f); val rise = if (buried) ease(t, 15.5f, 15.9f) else 1f
        at(170f, 560f) {
            box(-66f, -62f, 66f, 10f, BROWN, 6f); box(-78f, -76f, 78f, -58f, C.MUSTARD, 6f, 5f)
            // flat out in the gale of the last note, holding on to the podium
            val fly = big * (if (buried) 0f else 1f)
            at(mix(0f, 105f, fly), -76f + (1 - rise) * 40 - 30 * fly, -82 * fly + 7 * fly * wave(t, 6f), 1f, 1 - 0.35f * (1 - rise) - 0.15f * during(t, 10.2f, 11.3f)) {
                limb(-16f, -34f, -22f + 10 * fly * wave(t, 8f), 0f, 38f, 1f, 14f, C.INK); limb(16f, -34f, 22f + 10 * fly * wave(t, 8f, 0.5f), 0f, 38f, -1f, 14f, C.INK)
                blob(C.INK, 5f, -28f, -114f, 28f, -114f, 40f, -46f, 52f, -8f, 14f, -34f, -14f, -34f, -52f, -8f, -40f, -46f)
                poly(C.WHITE, 4f, -12f, -114f, 20f, -114f, 6f, -56f); poly(C.TOMATO, 3f, 4f, -106f, -8f, -114f, -8f, -98f); poly(C.TOMATO, 3f, 4f, -106f, 16f, -114f, 16f, -98f)
                val beat = if (t < 10f && hush < 0.3f) 1f else 0f
                var ax = 80f + 14 * wave(t, 1.05f) * beat; var ay = -128f + 24 * wave(t, 1.05f, 0.25f) * beat; var bx = -56f - 10 * wave(t, 1.05f) * beat; var by = -124f + 20 * wave(t, 1.05f, 0.25f) * beat
                ax = mix(ax, 58f, hush); ay = mix(ay, -66f + 12 * wave(t, 2f), hush); bx = mix(bx, 50f, hush); by = mix(by, -84f + 12 * wave(t, 2f), hush)
                val cover = during(t, 8.4f, 11.4f); ax = mix(ax, 40f, cover); ay = mix(ay, -150f, cover); bx = mix(bx, -40f, cover); by = mix(by, -150f, cover)
                ax = mix(ax, 20f, fly); ay = mix(ay, 6f, fly); bx = mix(bx, -14f, fly); by = mix(by, 4f, fly)
                if (buried) { val clap = 12 * abs(wave(t, 2.1f)); ax = 34f + clap; bx = 26f - clap; ay = -92f; by = -88f }
                limb(-24f, -104f, bx, by, 70f, 1f, 14f, C.INK); hand(bx, by, 11f, C.LIME)
                at(0f, -118f, -5 * m - 8 * jolt(t, 7.9f, 0.6f, 4f)) {
                    flap(-46f, -12f, 56f, m, 40f, 0) {
                        blob(C.LIME, 6f, -50f, -14f, -44f, -46f, 0f, -58f, 48f, -44f, 60f, -14f, 34f, 14f, -30f, 14f)
                        ball(-16f, -56f, 21f, 21f, C.LIME, 6f); ball(30f, -58f, 21f, 21f, C.LIME, 6f)
                        val r = 14f + 4 * fear; eye(-14f, -58f, r, 0.7f, 0f, if (buried) 0.45f else blink(t, 4), C.LIME); eye(32f, -60f, r, 0.7f, 0f, if (buried) 0.45f else blink(t, 4), C.LIME)
                        stroke(C.INK, 4f); c.drawCircle(-14f, -58f, r + 4, p); c.drawCircle(32f, -60f, r + 4, p); line(4f, -60f, 14f, -60f, 4f)
                        if (t > 7.9f) { crack(-22f, -70f, 26f); crack(24f, -72f, 26f) }
                        for (i in 0..3) arc(-40f + i * 8, -50f + i * -6, -60f + i * 6, -78f - 8 * i, -66f + i * 12, -60f - 14 * i, 5f)
                        mark(MAESTRO, 6f, -92f)
                    }
                }
                limb(24f, -104f, ax, ay, 70f, -1f, 14f, C.INK); hand(ax, ay, 11f, C.LIME)
                if (t < 15f && fly < 0.5f && cover < 0.5f) line(ax, ay, ax + 30, ay - 36, 5f, CREAM)
            }
        }
    }

    override fun Band.score() {
        // piano in C minor that climbs with her
        val b = 60f / 100; val ch = arrayOf(intArrayOf(48, 55, 60, 63), intArrayOf(44, 56, 60, 63), intArrayOf(41, 53, 60, 65), intArrayOf(43, 55, 59, 65))
        for (i in 0..2) block(0.3f + i * 0.2f, 88f, 0.5f)
        for (bar in 0..4) for (k in 0..7) { val q = ch[bar % 4]; val up = if (bar > 1) 2 else 0; note(2.1f + (bar * 4 + k / 2f) * b * 0.96f, (q[intArrayOf(0, 2, 3, 2, 1, 2, 3, 2)[k]] + up).toFloat(), b, if (k == 0) 0.5f else 0.28f, Inst.PIANO); if (k == 0) note(2.1f + bar * 4 * b * 0.96f, q[0] - 12f + up, 2 * b, 0.45f, Inst.PIANO) }
        dip(4.7f, 5.8f, 0.3f); dip(8.8f, 20.8f)
        for (i in 0..11) hiss(3.4f + i * 0.09f, 0.03f, 6000f, 6200f, 0.1f); sweep(4.1f, 0.1f, 3000f, 2300f, 0.3f, Inst.VIBES)
        crash(7f, 0.9f, true); crash(7.9f, 0.5f, true)
        // the breath, the note, and everything that breaks
        hiss(10.2f, 1.05f, 300f, 2600f, 0.6f, 0.3f, true); for (i in 0..5) snare(10.7f + i * 0.09f, 0.08f + i * 0.05f)
        for (q in intArrayOf(36, 48, 55, 60, 63, 67)) note(NOTE, q.toFloat(), 3f, 0.22f, Inst.BRASS)
        for (i in 0..30) { note(NOTE + i * 0.1f, (if (i % 2 == 0) 36 else 43).toFloat(), 0.2f, 0.35f, Inst.PIANO); hiss(NOTE + i * 0.1f, 0.08f, 200f, 120f, 0.2f + i * 0.02f, 0f) }
        for (i in 0..5) block(12.6f + i * 0.31f, 58f + i, 0.6f); hiss(13.4f, 0.5f, 900f, 3000f, 0.4f); sweep(14.35f, 0.35f, 1400f, 300f, 0.3f, Inst.REED)
        crash(FALLS, 1.3f); crash(FALLS + 0.06f, 0.6f, true); for (i in 0..6) ding(FALLS + 0.3f + i * i * 0.05f, 92f - i * 2, 0.12f)
        for (i in 0..4) block(16f + i * 0.24f, 76f, 0.3f); tune(16f, 0.4f, 0.3f, Inst.PIANO, 67, 72, 75, 79)
        pop(18f, 0.6f, 500f); for (i in 0..5) block(18.4f + i * 0.09f, 70f - 2 * i, 0.4f); crash(HOLE, 1f); sweep(HOLE + 0.1f, 1f, 900f, 120f, 0.3f, Inst.WAIL); thud(20.1f, 0.9f); note(20.3f, 36f, 0.4f, 0.4f, Inst.PIANO)
    }
}
