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

    override val light = Light(300f, -160f, 0xFFFFE6A8.toInt(), 0.24f, 0xFF9A6AE0.toInt(), 0.5f, 0xFFFFE2B0.toInt(), 0xFF160826.toInt(), 0.85f)

    private val hall = Flat(-90f, -90f, 890f, 560f, 0.9f, solid = true) {
        tint(0f, -60f, 0f, 520f, 0xFF2B1F63.toInt(), 0xFF5B46A8.toInt(), 0xFF8A64C4.toInt()); box(-90f, -90f, 890f, 700f, DUSK, 0f); plain()
        for (i in 0..11) for (k in 0..5) { val x = -60f + i * 84 + k % 2 * 42; at(x, 30f + k * 78) { star(0xFF6F58BE.toInt(), 0f, 15f, 4, 0.35f); ball(0f, 0f, 4f, 4f, 0xFF9A82E0.toInt(), 0f) } }
        // the painted sun: rings of card, one on the other
        at(505f, 270f) { for (i in 0..23) at(0f, 0f, i * 15f) { poly(if (i % 2 == 0) 0xFFFFC94A.toInt() else 0xFFE88A2A.toInt(), 5f, -21f, -188f, 0f, if (i % 2 == 0) -262f else -238f, 21f, -188f) }
            ball(0f, 0f, 198f, 198f, 0xFFE8912C.toInt(), 9f); ball(0f, 0f, 182f, 182f, C.MUSTARD, 7f); ball(0f, 0f, 150f, 150f, 0xFFFFC94A.toInt(), 7f); puff(-30f, -40f, 170f, 170f, 0xFFFFF0B0.toInt(), 0.6f) }
        for (i in 0..5) cloud(-20f + i * 170, 440f + 16 * rnd(i), 1.3f, if (i % 2 == 0) 0xFFF08CA8.toInt() else 0xFFB890EC.toInt(), 9f)
    }
    private val boards = Flat(-90f, 440f, 890f, 700f, 0.9f, solid = false) {
        tint(0f, 470f, 0f, 640f, 0xFF8E4A2C.toInt(), 0xFFE0924C.toInt(), 0xFFB05E30.toInt()); box(-90f, 470f, 900f, 720f, WOOD, 9f)
        plain(); for (i in 0..12) { line(-60f + i * 78, 472f, -220f + i * 104, 660f, 3f, 0x70301020); for (k in 0..2) arc(-52f + i * 78 - k * 30, 490f + k * 44 + 14 * rnd(i + k), -30f + i * 78 - k * 30, 494f + k * 44 + 14 * rnd(i + k), -10f + i * 78 - k * 30, 489f + k * 44 + 14 * rnd(i + k), 2f, 0x38301020) }
        box(-90f, 462f, 900f, 474f, 0xFFB8692F.toInt(), 5f)
    }
    private val drape = Flat(-90f, -70f, 170f, 680f, 0.9f, off = 16f) {
        velvet(-80f, -60f, 150f, 660f, 5, 0xFFFF6A50.toInt(), C.TOMATO, 0xFF8E1424.toInt()) { moveTo(-80f, -60f); lineTo(140f, -60f); cubicTo(142f, 120f, 120f, 260f, 74f, 374f); cubicTo(96f, 440f, 118f, 520f, 124f, 660f); lineTo(-80f, 660f); close() }
        tint(0f, 360f, 0f, 392f, 0xFFFFD970.toInt(), 0xFFB06A14.toInt()); box(-80f, 362f, 88f, 388f, C.MUSTARD, 7f, 9f); plain(); for (i in 0..5) line(-10f + i * 16, 364f, -16f + i * 16, 386f, 3f, 0x66803A10)
        for (i in 0..4) line(80f + i * 5, 392f, 74f + i * 7, 446f, 5f, if (i % 2 == 0) C.MUSTARD else 0xFFD98A20.toInt()); ball(88f, 388f, 13f, 13f, C.MUSTARD, 5f)
    }
    private val valance = Flat(-90f, -90f, 890f, 120f, 0.9f, off = 18f) {
        for (i in 0..4) { val x = -90f + i * 196
            velvet(x, -90f, x + 212, 110f, 3, 0xFFFF6A50.toInt(), C.TOMATO, 0xFF96182A.toInt()) { moveTo(x, -90f); lineTo(x + 206, -90f); lineTo(x + 206, 24f); quadTo(x + 103, 112f, x, 24f); close() }
            for (k in 0..18) { val u = k / 18f; val y = 24f * (1 - u) * (1 - u) + 224f * u * (1 - u) + 24f * u * u; line(x + 206 * u, y - 2, x + 206 * u, y + 13, 7f, if (k % 2 == 0) C.MUSTARD else 0xFFE0921E.toInt()) } }
        for (i in 0..5) { val x = -90f + i * 196; ball(x + 3, 20f, 15f, 17f, C.MUSTARD, 6f); for (k in 0..3) line(x - 4 + k * 5, 38f, x - 8 + k * 7, 66f, 5f, 0xFFE8A02A.toInt()) }
    }
    /** The front row, out of focus. */
    private val heads = Flat(-150f, 480f, 950f, 700f, 0.5f, 6f) {
        for (i in 0..8) { val x = -90f + i * 125 + 30 * rnd(i); val y = 604f - 16 * rnd(i + 4); ball(x, y, 44f, 50f, 0xFF1E1236.toInt(), 0f); ball(x, y + 90, 80f, 60f, 0xFF1E1236.toInt(), 0f)
            when (i % 4) { 0 -> { ball(x - 34, y - 38, 20f, 20f, 0xFF1E1236.toInt(), 0f); ball(x + 34, y - 38, 20f, 20f, 0xFF1E1236.toInt(), 0f) }; 1 -> poly(0xFF1E1236.toInt(), 0f, x - 40, y - 20, x - 30, y - 80, x - 4, y - 40); 2 -> ball(x, y - 52, 26f, 22f, 0xFF1E1236.toInt(), 0f) } }
    }
    private val footlight = Flat(-32f, -30f, 32f, 20f, 1f) { tint(0f, -26f, 0f, 14f, 0xFFFFE08A.toInt(), 0xFF9A5A14.toInt()); shape(C.MUSTARD, 5f) { moveTo(-26f, 12f); cubicTo(-30f, -30f, 30f, -30f, 26f, 12f); close() }; plain(); for (i in -2..2) line(i * 5f, 10f, i * 10f, -16f, 2f, 0x66703A10) }

    override fun Pen.play(t: Float) {
        val big = during(t, NOTE, 14.7f, 0.3f); val ruin = t > FALLS; val after = ease(t, FALLS, FALLS + 0.5f)
        push()
        val inh = during(t, 10.2f, 11.5f, 0.4f); val hold = ease(t, NOTE, 14f) * (1 - ease(t, FALLS, 15.1f))
        // creeps in while she fills up, shakes with the note, and stands well back for the wreckage
        camera(400f + 70 * inh + 7 * big * wave(t, 13f) + 26 * hold, 300f - 20 * inh + 6 * big * wave(t, 17f) + 20 * jolt(t, FALLS, 0.8f), 1.04f + 0.25f * inh + 0.1f * hold, 0.9f * big * wave(t, 7f) + 2 * jolt(t, FALLS, 0.9f, 6f))
        flat(hall, 0.55f)
        glow(515f, 270f, 260f, 0xFFB0701C.toInt(), 0.35f + 0.45f * big)
        for (i in 0..1) { val x = 150f + i * 440; at(x + 30, 480f, if (ruin) (11f - 20 * i) * spring(t, FALLS, FALLS + 0.5f) else 0.5f * big * wave(t, 11f, i * 0.4f)) { box(-34f, -330f, 34f, 0f, C.PINK, 8f); for (k in -1..1) { box(k * 19f - 5, -318f, k * 19f + 5, -8f, 0xFFE8788E.toInt(), 0f, 5f) }; box(-48f, -352f, 48f, -326f, C.PINK, 7f, 6f); box(-42f, -330f, 42f, -320f, 0xFFFFC0CC.toInt(), 4f, 4f); if (t > 13f) crack(-20f, -300f, 130f); if (t > 13.6f) crack(10f, -190f, 90f) } }
        flat(boards)
        if (t > 12.6f) at(470f, 500f) { crack(0f, 0f, 90f); crack(-90f, 30f, 80f) }
        shade(330f, 486f, 50f, 9f); shade(170f, 570f, 110f, 14f)
        glass(t)
        // the follow spot: a pool on the boards, and dust in the beam
        val spot = if (t > HOLE) 1 - 0.4f * ease(t, 19.5f, 20.5f) else 1f - 0.35f * after; val sx = 540f + 6 * wave(t, 0.23f)
        puff(sx, 562f, 215f, 40f, 0xFFFFD890.toInt(), 0.34f * spot)
        val sink = ease(t, HOLE, 19.5f)
        if (sink > 0f) { ball(545f, 560f, 215f, 46f, 0xFF120A22.toInt(), 4f); puff(545f, 578f, 170f, 24f, 0xFF7A2E14.toInt(), 0.7f); push(); c.clipPath(aboveHole); diva(t, sink); pop(); for (i in 0..7) if (t < 20.2f) at(545f + (i - 3.5f) * (56 + 150 * (t - HOLE)), 540f - 520 * (t - HOLE) * (0.4f + rnd(i + 2)) + 640 * (t - HOLE) * (t - HOLE), i * 50 + 300 * (t - HOLE)) { box(-40f, -8f, 40f, 8f, WOOD, 5f); line(-26f, -1f, 20f, 1f, 2f, 0x50301020) }; puffs(545f, 556f, (t - HOLE) / 1.5f, 70f, 0xFFE8CBA0.toInt(), 7, 1.6f) }
        else { if (t < FALLS || t > 15f) shade(540f, 572f, 200f, 20f, 0.55f); diva(t, 0f) }
        maestro(t, big)
        rings(t)
        if (big > 0.4f) for (i in 0..11) { val u = (t * 2.2f + i * 0.37f) % 1f; val y = 150f + i * 34; line(430f - 420 * u, y, 330f - 430 * u, y + 4, 5f, C.WHITE.fade(0.7f * (1 - u))) }
        // programmes and petals torn along by the note
        if (big > 0.2f) for (i in 0..8) { val u = (t * 0.9f + rnd(i)) % 1f; at(620f - 760 * u, 180f + 330 * rnd(i + 9) + 40 * wave(t, 1.4f, rnd(i)), 700 * u + i * 40, big, big * (0.4f + 0.6f * abs(wave(t, 2f, rnd(i))))) { if (i % 3 == 0) box(-13f, -17f, 13f, 17f, C.WHITE, 4f) else ball(0f, 0f, 11f, 7f, C.TOMATO, 3f) } }
        chandelier(t, big)
        beam(120f, -120f, sx + 24, 640f, 500f, 0xFFFFE2A0.toInt(), (0.42f + 0.25f * big) * spot)
        dust(210f, 60f, 640f, 540f, 24, 0xFFFFE8B8.toInt(), 0.5f * spot, vx = 6f - 160 * big, vy = 8f)
        // side curtains, one comes down
        val gust = big * wave(t, 6f)
        plane(1.12f) {
            at(-34f, 0f, -1.2f * wave(t, 0.21f) + 3f * gust, 1 + 0.02f * wave(t, 0.4f) + 0.09f * gust, 1f) { put(drape) }
            val down = if (t > 13.4f) ease(t, 13.4f, 13.9f) else 0f
            at(836f + 10 * down, 380 * down, 1.2f * wave(t, 0.21f, 0.3f) + 3f * gust + 9 * down, 1 + 0.02f * wave(t, 0.4f, 0.4f) + 0.09f * gust, 1 - 0.1f * jolt(t, 13.8f, 0.6f, 3f), flip = true) { put(drape) }
            at(400f, -26f + 6 * gust) { move(-400f, 0f); put(valance) }
        }
        // the crash: a flash, sparks from the candles, and a lot of old dust
        if (t in 14.6f..17.4f) { val u = t - FALLS; glow(200f, 500f, 420f, 0xFFFF9A3D.toInt(), 1 - ease(u, 0f, 0.35f)); sparks(180f, 480f, u / 0.9f, 330f, 0xFFFFD060.toInt(), 20, 7f); for (k in 0..2) puffs(60f + k * 120, 560f, (u - 0.04f * k) / (2f + 0.3f * k), 66f, 0xFFE8CBA0.toInt(), 6, 1.5f, k * 5) }
        if (t in 16f..18f) for (i in 0..4) { val u = ((t - 16f - i * 0.25f)).coerceIn(0f, 0.8f) / 0.8f; if (u > 0f) at(mix(200f, 420f + i * 50, u), 540f - 330 * u * (1 - u) * 1.6f, 200 * u) { line(0f, 0f, 0f, 38f, 5f, PINE); poly(PINE, 3f, 0f, 22f, 14f, 12f, 4f, 30f); ball(0f, 0f, 12f, 13f, C.TOMATO, 4f); arc(-6f, -2f, 0f, 6f, 6f, -2f, 3f, 0xFF9E1C22.toInt()) } }
        plane(1.3f) { for (i in 0..5) at(90f + i * 124, 580f) { glow(0f, -18f, 74f, 0xFFFFA030.toInt(), 0.4f + 0.08f * wave(t, 2f, rnd(i)) + 0.3f * big); put(footlight) } }
        plane(1.6f) { move(0f, 12f - 10 * abs(wave(t, 1.7f)) * during(t, 15.5f, 18f)); put(heads) }
        pop()
    }

    private fun Pen.crack(x: Float, y: Float, h: Float) { line(x, y, x + h * 0.2f, y + h * 0.3f, 4f); line(x + h * 0.2f, y + h * 0.3f, x + h * 0.05f, y + h * 0.55f, 4f); line(x + h * 0.05f, y + h * 0.55f, x + h * 0.3f, y + h, 4f); line(x + h * 0.2f, y + h * 0.3f, x + h * 0.45f, y + h * 0.42f, 3f) }
    private fun Pen.chandelier(t: Float, big: Float) {
        val fall = if (t < 14.35f) 0f else ((t - 14.35f) / (FALLS - 14.35f)).coerceAtMost(1f); val y = 64f + 366 * fall * fall
        val sway = 4 * wave(t, 0.4f) + 20 * during(t, 7f, 14.4f, 1f) * wave(t, 1.1f)
        at(mix(250f, 178f, fall), if (fall < 1f) 20f else 0f, sway * (1 - fall)) {
            if (fall < 1f) { rod(0f, -60f, 0f, y - 30, 5f, 0xFFD98A20.toInt()); glow(0f, y, 190f, 0xFFFF9A3D.toInt(), 0.42f) }
            at(0f, y, 7 * fall) {
                for (k in 0..1) { val f = if (k == 0) -1 else 1; arc(8f * f, -24f, 100f * f, -16f, 110f * f, 40f, 11f, 0xFF9A5A14.toInt()); arc(8f * f, -26f, 100f * f, -18f, 110f * f, 38f, 6f, C.MUSTARD) }
                blob(C.MUSTARD, 6f, -10f, -44f, 10f, -44f, 15f, -14f, 26f, 40f, -26f, 40f, -15f, -14f)
                box(-122f, 36f, 122f, 52f, C.MUSTARD, 7f, 8f); line(-112f, 41f, 100f, 41f, 3f, 0x99FFF6D0.toInt())
                for (i in 0..4) { val h = -104f + i * 52; box(h - 7, 8f, h + 7, 36f, CREAM, 4f, 3f); if (fall < 1f || i == 2) flame(h, 9f, 0.95f, t, i, if (fall > 0f && fall < 1f) 6f else -7 * big)
                    // crystals throw the light about
                    if (i < 4) { val f = 0.5f + 0.5f * wave(t, 0.9f + 3 * big, i * 0.23f); blob(C.SKY, 4f, h + 26, 52f, h + 34, 68f, h + 26, 82f, h + 18, 68f); line(h + 23, 60f, h + 23, 72f, 3f, C.WHITE.fade(0.4f + 0.6f * f)); if (f > 0.9f) at(h + 26, 66f, t * 60, (f - 0.9f) * 9) { star(C.WHITE, 0f, 20f, 4, 0.14f) } } }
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
        for (i in 0..3) { val u = ((t * 1.9f + i * 0.25f) % 1f); val r = 60 + 330 * u * power; val k = (1 - u) * power.coerceAtMost(1f); val q = if (i % 2 == 0) C.WHITE else C.PINK
            for (n in 0..1) { stroke(q.fade((if (n == 0) 0.22f else 0.9f) * minOf(1f, k * 1.6f)), (if (n == 0) 26f else 7f) * k + 2); c.drawArc(430f - r, 235f - r, 430f + r, 235f + r, 158f, 52f, false, p) } }
    }

    private fun Pen.diva(t: Float, sink: Float) {
        val m = mouth(DIVA); val inh = ease(t, 10.2f, 11.2f) * (1 - ease(t, 11.4f, 14.4f)); val big = during(t, NOTE, 14.7f, 0.3f); val bow = during(t, 15.3f, 16.4f, 0.4f) + 0.2f * during(t, 16.6f, 17.4f)
        val hic = jolt(t, 18f, 0.5f, 3f)
        at(530f, 560f + 330 * sink, 3 * big + 2 * wave(t, 0.4f), 1f) {
            at(0f, 0f, 0f, 1 + 0.16f * inh, 1 + 0.05f * inh) {
                blob(C.TEAL, 7f, -170f, 0f, -120f, -90f, -72f - 26 * inh, -190f, -60f, -246f, 60f, -246f, 72f + 26 * inh, -190f, 120f, -90f, 172f, 0f, 0f, 20f)
                for (k in 0..2) { val x = -86f + k * 82; blob(0xFF0C7F78.toInt(), 0f, x * 0.4f, -180f, x * 0.55f + 9, -110f, x + 26, -12f, x - 8, -10f, x * 0.55f - 9, -110f) }
                for (i in 0..5) arc(-160f + i * 53, -8f, -134f + i * 53, 8f, -107f + i * 53, -8f, 6f, 0xFF5FD8C4.toInt())
                for (i in 0..17) { val f = wave(t, 0.8f, rnd(i)); if (f > 0f) ball((rnd(i + 3) - 0.5f) * (120 + 160 * rnd(i + 9)), -190f + 165 * rnd(i + 9), 2.4f * f + 0.6f, 2.4f * f + 0.6f, 0xFFFFF6C8.toInt(), 0f) }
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
                    puff(26f, -48f, 22f, 15f, 0xFFFF6E9A.toInt(), 0.75f); arc(-100f, -52f, -90f, -62f, -78f, -58f, 4f, 0x66FFFFFF)
                    val shut = during(t, 2.4f, 4.3f) + big; val lid = if (shut > 0.5f) 1f else maxOf(0.42f, blink(t, 2)) * (1 - during(t, 17.9f, 21f))
                    eye(-28f, -92f, 17f, -0.7f, 0f, lid, 0xFF8E78D8.toInt()); eye(18f, -92f, 17f, -0.7f, 0f, lid, 0xFF8E78D8.toInt())
                    brow(-30f, -120f - 5 * m, 14f, -10f, 5f); brow(20f, -120f - 5 * m, 14f, 10f, 5f)
                    at(20f, -124f, 8f + 5 * hic) { poly(C.MUSTARD, 5f, -36f, 4f, -44f, -30f, -20f, -14f, 0f, -44f, 20f, -14f, 44f, -30f, 36f, 4f); ball(0f, -46f, 6f, 6f, C.TOMATO, 3f); ball(0f, -8f, 6f, 6f, C.TOMATO, 3f); for (k in -1..1 step 2) ball(k * 40f, -32f, 4f, 4f, C.WHITE, 3f); val f = wave(t, 0.7f); if (f > 0.75f) at(-16f, -18f, 20f, (f - 0.75f) * 3.4f) { star(C.WHITE, 0f, 24f, 4, 0.14f) } }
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
            box(-66f, -62f, 66f, 10f, BROWN, 7f); box(-52f, -48f, 52f, -2f, 0xFF8E4526.toInt(), 4f, 4f); at(0f, -25f) { star(C.MUSTARD, 3f, 15f) }; box(-78f, -76f, 78f, -58f, C.MUSTARD, 7f, 5f)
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
