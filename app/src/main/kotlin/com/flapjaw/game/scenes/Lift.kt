package com.flapjaw.game.scenes

import com.flapjaw.game.ui.C
import kotlin.math.abs

private const val COURIER = 0; private const val LADY = 1; private const val PLANT = 2
private const val ORANGE = 0xFFFF9A3D.toInt(); private const val FUR = 0xFFB9A5F0.toInt()
private const val JERK = 4.6f; private const val DING = 14.5f

/** Two strangers stuck in a lift, very high up, with a pot plant that knows its way around. */
internal object Lift : Film("lift", 22300,
    Voice("courier", ORANGE, 900, 2600, 5600, 7800, 10500, 12100, 15400, 17000),
    Voice("lady", C.LILAC, 2500, 4200, 4900, 7000, 10800, 12500, 18800, 20700),
    Voice("plant", C.LIME, 8700, 10500, 12400, 14100, 17300, 19000)) {

    override val light = Light(400f, -120f, 0xFFFFEBB4.toInt(), 0.24f, 0xFFB06AA8.toInt(), 0.42f, 0xFFFFF0C4.toInt(), 0xFF240C1E.toInt(), 0.7f)
    /** Stuck: only the red lamp over the door still works. */
    private val alarm = Light(640f, 40f, 0xFFFF6A50.toInt(), 0.34f, 0xFF8A3A78.toInt(), 0.62f, 0xFFFF9070.toInt(), 0xFF12041A.toInt(), 0.92f)

    private val cabin = Flat(-90f, -70f, 890f, 690f, 1f, solid = true) {
        tint(0f, -40f, 0f, 480f, 0xFFFFD05A.toInt(), C.MUSTARD, 0xFFD9822A.toInt()); box(-90f, -70f, 890f, 690f, C.MUSTARD, 0f)
        // panels with a fan of inlaid wood in each
        for (i in 0..7) { val x = -92f + i * 124; if (x in 220f..500f) continue; tint(0f, 0f, 0f, 330f, 0xFFFFDB7A.toInt(), 0xFFE8932A.toInt()); box(x + 8, -30f, x + 116, 318f, C.MUSTARD, 6f, 6f); plain()
            push(); c.clipRect(x + 14, -30f, x + 110, 312f); for (k in -3..3) at(x + 62, 312f, k * 17f) { poly(if (k % 2 == 0) 0xFFC8641E.toInt() else 0xFFFFE08A.toInt(), 3f, 0f, 0f, -17f, -136f, 0f, -150f, 17f, -136f) }; ball(x + 62, 312f, 26f, 26f, C.TOMATO, 4f); pop() }
        tint(0f, 344f, 0f, 480f, 0xFFC4682C.toInt(), 0xFF7A3420.toInt()); box(-90f, 344f, 890f, 490f, WOOD, 0f); for (i in 0..15) { plain(); line(-60f + i * 62, 350f, -60f + i * 62, 480f, 3f, 0x55301018) }
        rod(-90f, 336f, 890f, 336f, 17f, C.MUSTARD); for (i in 0..6) if (i !in 2..4) ball(-20f + i * 140, 336f, 11f, 11f, 0xFFFFD970.toInt(), 5f)
        // floor of polished squares running away from us
        tint(0f, 474f, 0f, 660f, 0xFF3E3280.toInt(), DUSK, 0xFF7C68C8.toInt()); box(-90f, 474f, 890f, 700f, DUSK, 0f); plain()
        for (r in 0..3) for (k in -7..7) if ((r + k) and 1 == 0) { val y0 = 478f + r * r * 9f + r * 24; val y1 = 478f + (r + 1) * (r + 1) * 9f + (r + 1) * 24; val s0 = 90f + (y0 - 478) * 0.5f; val s1 = 90f + (y1 - 478) * 0.5f; poly(0x3CC8B4FF, 0f, 400 + k * s0, y0, 400 + (k + 1) * s0, y0, 400 + (k + 1) * s1, y1, 400 + k * s1, y1) }
        box(-90f, 468f, 890f, 482f, 0xFF7A3420.toInt(), 6f)
        // door frame, and over it the dial
        tint(250f, 0f, 550f, 0f, 0xFF9E1E24.toInt(), 0xFFFF6A48.toInt(), 0xFF9E1E24.toInt()); box(240f, 100f, 560f, 482f, C.TOMATO, 9f, 6f); plain(); box(262f, 114f, 538f, 482f, 0xFF1B1430.toInt(), 0f)
        for (i in 0..9) for (k in 0..1) ball(251f + k * 298, 128f + i * 37, 4f, 4f, C.MUSTARD, 2f)
        shape(C.MUSTARD, 8f) { moveTo(306f, 104f); arcTo(306f, 4f, 494f, 192f, 180f, 180f, false); close() }; tint(0f, 20f, 0f, 98f, 0xFFFFFBE8.toInt(), 0xFFF2D8A0.toInt()); shape(CREAM, 0f) { moveTo(322f, 98f); arcTo(322f, 20f, 478f, 176f, 180f, 180f, false); close() }; plain()
        for (i in 0..8) at(400f, 98f, -80f + i * 20) { line(0f, -68f, 0f, if (i == 8) -46f else -56f, if (i == 8) 7f else 4f, if (i == 8) C.TOMATO else C.INK) }
        tint(18f, 190f, 98f, 372f, C.WHITE, 0xFFC4B8D8.toInt()); box(14f, 186f, 102f, 376f, C.WHITE, 8f, 9f); plain(); for (x in floatArrayOf(22f, 94f)) for (y in floatArrayOf(194f, 368f)) ball(x, y, 3f, 3f, C.MUSTARD, 2f)
        box(622f, 18f, 658f, 34f, 0xFF7A3420.toInt(), 5f, 4f)
        puff(400f, 40f, 420f, 220f, 0xFFFFF0B0.toInt(), 0.3f)
    }
    private val leaf = Flat(0f, 0f, 134f, 364f, 1f) {
        tint(0f, 0f, 134f, 360f, 0xFF2CC4AE.toInt(), C.TEAL, 0xFF0A6A66.toInt()); box(0f, 0f, 130f, 360f, C.TEAL, 0f); plain()
        for (k in 0..1) { val y0 = if (k == 0) 24f else 210f; val y1 = if (k == 0) 192f else 338f; box(18f, y0, 112f, y1, PINE, 0f, 6f); tint(0f, y0, 0f, y1, 0xFF17988A.toInt(), 0xFF0B6F68.toInt()); box(24f, y0 + 6, 106f, y1 - 6, PINE, 4f, 5f); plain(); at(65f, (y0 + y1) / 2) { star(C.MUSTARD, 4f, 30f, 4, 0.3f); ball(0f, 0f, 6f, 6f, C.TOMATO, 3f) } }
    }
    /** What lies outside the doors. */
    private val space = Flat(220f, 80f, 580f, 500f, 0.8f, solid = true) {
        tint(260f, 90f, 500f, 500f, 0xFF120F38.toInt(), 0xFF2F2B7C.toInt(), 0xFF7A4AA8.toInt(), 0xFFE07AA0.toInt()); box(220f, 80f, 580f, 500f, NIGHT, 0f); plain()
        puff(330f, 300f, 130f, 60f, 0xFF9A6AF0.toInt(), 0.5f); puff(480f, 330f, 140f, 60f, 0xFF4AC8D8.toInt(), 0.3f)
        for (i in 0..60) { val r = 0.8f + 2f * rnd(i + 5) * rnd(i); ball(230f + 340 * rnd(i), 90f + 300 * rnd(i + 30), r, r, CREAM, 0f) }
        at(455f, 205f, -20f) { stroke(0xFF8A4A18.toInt(), 12f); c.drawArc(-60f, -15f, 60f, 15f, 180f, 180f, false, p); tint(-30f, -30f, 30f, 34f, 0xFFFFC8D8.toInt(), C.PINK, 0xFFA8488A.toInt()); ball(0f, 0f, 35f, 35f, C.PINK, 5f); plain(); arc(-26f, 12f, 4f, 24f, 30f, 8f, 4f, 0x66FFFFFF); stroke(0xFF8A4A18.toInt(), 13f); c.drawArc(-60f, -15f, 60f, 15f, -4f, 188f, false, p); stroke(C.MUSTARD, 7f); c.drawArc(-60f, -15f, 60f, 15f, -4f, 188f, false, p) }
    }

    override fun Pen.play(t: Float) {
        val stuck = t in JERK..DING; val blackout = t in JERK..5.5f && (t * 11).toInt() % 3 != 0; val open = ease(t, 14.7f, 15.5f) * (1 - ease(t, 20f, 20.7f))
        if (stuck) lit(alarm)
        push()
        val close = during(t, 8.2f, 10.4f, 0.5f); val gaze = during(t, 14.8f, 17f, 0.8f); val squeeze = ease(t, 17f, 18.8f)
        // down to the plant, out into the stars, and squeezed closer as the lift fills up
        camera(400f + 9 * jolt(t, JERK, 1f), mix(300f, 390f, close) + 18 * jolt(t, JERK, 0.8f, 9f) + 1.5f * (if (t < JERK || t > 20.9f) wave(t, 7f) else 0f) - 14 * gaze + 10 * squeeze, 1.04f + 0.48f * close + 0.09f * gaze + 0.05f * squeeze, 2.4f * jolt(t, JERK, 1.2f, 3f) + (if (stuck) 0.7f * wave(t, 0.23f) else 0f))
        cabin(t, open, stuck)
        // the light from outside falls into the lift
        if (open > 0f) { glow(400f, 300f, 300f, 0xFF4A3AA0.toInt(), 0.75f * open); beam(400f, 210f, 400f, 720f, 640f * open, 0xFFB8A8FF.toInt(), 0.55f * open) }
        val crowd = ease(t, 17f, 18.6f)
        for (i in 0..8) visitor(i, t, true)
        shade(186f, 588f, 72f, 12f, 0.6f); shade(630f, 588f, 105f, 13f, 0.6f)
        courier(t, crowd); lady(t, crowd)
        vine(t)
        shade(404f, 590f, 76f, 11f, 0.6f)
        plant(t)
        for (i in 0..8) visitor(i, t, false)
        if (open > 0f) dust(180f, 160f, 620f, 590f, 24, 0xFFE8DCFF.toInt(), 0.7f * open, vx = 5f, vy = 16f)
        pop()
        if (blackout) c.drawColor(0xB00C0620.toInt())
        // the cable goes: sparks from the ceiling
        if (t in JERK..6f) for (k in 0..2) { val at = JERK + 0.05f + k * 0.42f; val u = (t - at) / 0.6f; if (u in 0f..1f) { val x = floatArrayOf(150f, 640f, 420f)[k]; glow(x, 6f, 260f, 0xFFFFD890.toInt(), 1 - u); sparks(x, 0f, u, 230f, 0xFFFFE08A.toInt(), 14, 6f, k * 9) } }
    }

    private fun Pen.cabin(t: Float, open: Float, stuck: Boolean) {
        put(cabin)
        if (stuck) { c.drawColor(0x8A2A0620.toInt()) }
        push(); c.clipRect(262f, 114f, 538f, 478f)
        if (open > 0f) {
            flat(space, 0.45f)
            for (i in 0..3) { val x = 240f + (i * 110 + t * 16) % 400; cloud(x, 470f, 0.95f, 0xFFD8C8FF.toInt(), 6f) }
            for (i in 0..5) { val f = 0.5f + 0.5f * wave(t, 0.7f, rnd(i)); at(285f + 230 * rnd(i + 2), 140f + 190 * rnd(i + 6), 0f, 0.25f + 0.5f * f) { star(C.WHITE, 0f, 15f, 4, 0.15f) } }
            if (t in 15.6f..17f) { val b = 560 - (t - 15.6f) * 270; at(b, 300f + 8 * wave(t, 1f), 0f, 1f) { ball(0f, 0f, 26f, 13f, C.WHITE, 5f); poly(C.WHITE, 4f, -2f, -4f, 20f, -34 * wave(t, 2.4f), 14f, -4f); poly(ORANGE, 3f, -24f, -4f, -44f, 2f, -24f, 5f); eye(-15f, -4f, 6f, -0.4f, 0f, 0f, C.WHITE) } }
        }
        for (s in 0..1) at(if (s == 0) 270f - 126 * open else 400f + 126 * open, 120f) { put(leaf); if (stuck) { p.color = 0x662A0620; p.style = android.graphics.Paint.Style.FILL; c.drawRect(0f, 0f, 134f, 364f, p) } }
        if (open < 1f) line(400f - 126 * open, 120f, 400f - 126 * open, 480f, 4f, 0x99120820.toInt())
        pop()
        // floor needle: no numbers needed
        val a = when { t < JERK -> -80 + 30 * t; t < 5.6f -> 58 + 380 * (t - JERK) + 0f; t < DING -> 74f + 5 * wave(t, 6f) * during(t, 5.6f, 6.6f); t > 20.8f -> 80 - 110 * (t - 20.8f); else -> 80f }
        at(400f, 98f, a) { poly(C.TOMATO, 4f, -5f, 0f, 0f, -60f, 5f, 0f); ball(0f, 0f, 10f, 10f, C.MUSTARD, 4f) }
        if (t in DING..DING + 1.2f) glow(400f, 70f, 170f, 0xFFFFE08A.toInt(), 1 - (t - DING) / 1.2f)
        // the red lamp turns
        ball(640f, 46f, 17f, 19f, if (stuck) 0xFFFF4A30.toInt() else 0xFF8E2A30.toInt(), 5f); ball(634f, 40f, 4f, 5f, 0xAAFFFFFF.toInt(), 0f)
        if (stuck && t > 5.4f) { val r = t * 3.4f; val co = kotlin.math.cos(r); glow(640f, 46f, 150f + 90 * abs(kotlin.math.sin(r)), 0xFFFF3A20.toInt(), 0.85f); beam(640f, 46f, 640f + 760 * co, 260f, 300f, 0xFFFF4A2A.toInt(), 0.6f * abs(co)); beam(640f, 46f, 640f - 760 * co, 260f, 300f, 0xFFFF4A2A.toInt(), 0.6f * abs(co)) }
        // buttons
        for (i in 0..7) { val x = 42f + i % 2 * 32; val y = 216f + i / 2 * 42; val lit = if (t in 5.6f..7.6f) rnd((t * 9).toInt() + i) > 0.5f else i == 5 && t > 13.7f
            if (t < 7.5f || i != 2) { ball(x, y, 12f, 12f, if (lit) 0xFFFFB02A.toInt() else C.SKY, 4f); ball(x - 3, y - 4, 4f, 3f, 0xAAFFFFFF.toInt(), 0f); if (lit) glow(x, y, 34f, 0xFFFF8A20.toInt(), 0.9f) }
            else at(x, y, 8 * wave(t, 1.3f) + 40 * follow(t, 7.5f, 3f, 1.5f)) { for (k in 0..4) line(-7f + k % 2 * 14, k * -7f, 7f - k % 2 * 14, k * -7f - 7, 4f); ball(0f, -42f, 11f, 9f, C.SKY, 4f) } }
    }

    private fun Pen.courier(t: Float, crowd: Float) {
        val m = mouth(COURIER); val mash = during(t, 5.4f, 7.8f, 0.2f); val fear = during(t, 5f, 8f) + during(t, 10.3f, 12.2f); val awe = during(t, 15.2f, 17f)
        val toDoor = t in 8.3f..10.3f; val hop = abs(jolt(t, JERK, 0.5f, 4f)) * 40 + abs(jolt(t, 10.4f, 0.5f, 3f)) * 50
        at(mix(186f, 196f, crowd), 588f - hop, 5 * jolt(t, JERK, 1f, 3f) - 3 * awe, 1 - 0.3f * crowd, 1 + 0.1f * crowd + 0.01f * wave(t, 0.5f)) {
            limb(-16f, -120f, -22f, -6f, 118f, 1f, 22f, NIGHT); limb(16f, -120f, 22f, -6f, 118f, -1f, 22f, NIGHT)
            blob(C.TOMATO, 5f, -44f, 2f, -34f, -16f, -10f, -14f, -8f, 2f); blob(C.TOMATO, 5f, 8f, 2f, 10f, -16f, 36f, -18f, 48f, 2f)
            blob(ORANGE, 6f, -36f, -250f, 0f, -260f, 36f, -250f, 44f, -120f, 0f, -108f, -44f, -120f)
            line(0f, -254f, 0f, -116f, 4f); for (k in 0..1) { line(-34f, -150f + 9 * k, 36f, -150f + 9 * k, 4f, 0x66FFF0C0) }; box(10f, -220f, 30f, -200f, CREAM, 4f); for (k in 0..3) ball(0f, -236f + k * 26, 3f, 3f, C.MUSTARD, 2f)
            // parcel under one arm
            val px = 38f; val py = -160f
            at(px + 10, py, 4f) { box(-36f, -30f, 40f, 32f, WOOD, 6f, 2f); line(2f, -28f, 2f, 30f, 6f, CREAM); line(-34f, 0f, 38f, 0f, 6f, CREAM); arc(2f, -1f, -14f, -16f, -4f, -20f, 4f, CREAM); arc(2f, -1f, 18f, -16f, 8f, -20f, 4f, CREAM) }
            limb(34f, -238f, 74f, -146f, 100f, -1f, 18f, ORANGE); hand(74f, -146f, 13f, COCOA)
            // the neck does the talking
            limb(0f, -250f, 4f + 4 * wave(t, 0.6f), -300f - 14 * fear, 40f, 1f, 24f, COCOA)
            at(2f + 4 * wave(t, 0.6f), -304f - 14 * fear, -4 * m + 3 * fear * wave(t, 9f), 1f, flip = mash > 0.5f) {
                val down = if (toDoor || t in 12f..14f) 0.9f else 0f
                flap(-32f, 4f, 46f, m, 38f, 3) {
                    blob(COCOA, 6f, -34f, -10f, -34f, -84f, 0f, -100f, 34f, -86f, 42f, -30f, 48f, 10f, 36f, 40f, 0f, 44f, -30f, 24f)
                    blob(COCOA, 5f, 34f, -46f, 74f, -26f, 72f, -12f, 40f, -10f); ball(-22f, -28f, 9f, 12f, COCOA, 4f)
                    line(12f, 30f, 14f, 36f, 3f); line(22f, 28f, 24f, 34f, 3f); line(2f, 32f, 4f, 38f, 3f)
                    puff(20f, -24f, 18f, 11f, C.TOMATO, 0.35f)
                    val r = 12f + 6 * fear + 5 * awe; eye(6f, -56f, r, 0.8f, down, blink(t, 1), COCOA); eye(32f, -58f, r, 0.8f, down, blink(t, 1), COCOA)
                    brow(4f, -76f - 8 * fear, 10f, -14 * fear, 6f); brow(34f, -78f - 8 * fear, 9f, 14 * fear, 6f)
                    at(0f, -88f - 18 * abs(jolt(t, 10.4f, 0.6f, 2f)), -4f) { blob(ORANGE, 6f, -40f, 4f, -36f, -30f, 0f, -42f, 36f, -30f, 40f, 4f); blob(ORANGE, 5f, 20f, -6f, 74f, 2f, 70f, 12f, 20f, 8f) }
                    mark(COURIER, 0f, -134f)
                }
            }
            var ax = -56f; var ay = -140f; ax = mix(ax, -122f, mash); ay = mix(ay, -300f + 60 * wave(t, 4.3f), mash); val up = during(t, 10.4f, 12.1f); ax = mix(ax, -66f, up); ay = mix(ay, -300f, up); ax = mix(ax, 26f, awe); ay = mix(ay, -280f, awe)
            limb(-34f, -238f, ax, ay, 110f, 1f, 18f, ORANGE); hand(ax, ay, 13f, COCOA)
        }
    }

    private fun Pen.lady(t: Float, crowd: Float) {
        val m = mouth(LADY); val panic = during(t, 4.8f, 7.1f); val fright = during(t, 10.5f, 12.6f); val hop = abs(jolt(t, JERK, 0.5f, 4f)) * 24 + abs(jolt(t, 10.5f, 0.5f, 3f)) * 36
        at(mix(632f, 612f, crowd), 588f - hop, -4 * jolt(t, JERK, 1f, 3f), 1 - 0.32f * crowd, 1 + 0.12f * crowd, flip = true) {
            limb(-26f, -40f, -30f, 0f, 40f, 1f, 24f, PEACH); limb(26f, -40f, 30f, 0f, 40f, -1f, 24f, PEACH); blob(C.TOMATO, 5f, -54f, 4f, -40f, -14f, -14f, 4f); blob(C.TOMATO, 5f, 12f, 4f, 24f, -16f, 54f, 4f)
            // fur coat: scalloped edge all round
            shape(FUR, 6f) {
                val q = floatArrayOf(-70f, -206f, -96f, -160f, -116f, -110f, -120f, -60f, -100f, -24f, -56f, -22f, -14f, -18f, 28f, -20f, 72f, -22f, 104f, -40f, 112f, -86f, 98f, -134f, 82f, -180f, 58f, -214f, 20f, -226f, -26f, -224f)
                moveTo(q[0], q[1]); for (i in 2 until q.size + 2 step 2) { val x = q[i % q.size]; val y = q[(i + 1) % q.size]; val x0 = q[i - 2]; val y0 = q[i - 1]; quadTo((x + x0) / 2 + (y - y0) * -0.42f * -1, (y + y0) / 2 - (x - x0) * -0.42f * -1, x, y) }; close()
            }
            for (i in 0..5) ball(-30f + i * 15, -194f + 9 * (1 - abs(i - 2.5f) / 2.5f), 8f, 8f, C.WHITE, 4f)
            for (i in 0..19) { val x = -88f + i * 47 % 180; val y = -190f + i * 71 % 160; val w = 2 * wave(t, 0.7f, rnd(i)); arc(x, y, x + 4 + w, y + 11, x + 1 + w, y + 19, 4f, if (i % 2 == 0) 0x8C7E68C9.toInt() else 0x8CF0E6FF.toInt()) }
            val nose = during(t, 2.5f, 4.4f)
            at(4f, -214f, -7 * nose - 4 * m + 4 * fright * wave(t, 8f)) {
                flap(-52f, -8f, 62f, m, 38f, 4) {
                    blob(PEACH, 6f, -54f, -30f, -36f, -72f, 20f, -78f, 52f, -46f, 66f, -6f, 48f, 20f, 0f, 28f, -44f, 16f)
                    blob(BROWN, 5f, -64f, -4f, -76f, -50f, -40f, -82f, -14f, -70f, -34f, -40f, -36f, -2f)
                    ball(66f, -34f, 16f, 13f, PEACH, 5f); puff(-22f, -20f, 22f, 15f, C.TOMATO, 0.55f); puff(30f, -18f, 16f, 10f, C.TOMATO, 0.35f); ball(-42f, 2f, 8f, 10f, C.TEAL, 4f)
                    val wide = panic + fright; val r = 14f + 5 * wide; val down = if (t in 8.4f..10.4f || t in 12.2f..14f) 0.9f else 0f
                    val lid = maxOf(0.45f * (1 - wide.coerceAtMost(1f)) * (if (t > 8.3f) 0f else 1f), blink(t, 2))
                    eye(8f, -46f, r, 0.7f, down, lid, C.TEAL); eye(40f, -46f, r, 0.7f, down, lid, C.TEAL)
                    brow(8f, -68f - 8 * wide, 13f, -10f, 5f); brow(42f, -68f - 8 * wide, 12f, 10f, 5f)
                    ball(56f, 2f, 12f, 6f, C.TOMATO, 3f)
                    at(-4f, -74f - 16 * abs(jolt(t, 10.5f, 0.6f, 2f)), -7f) { blob(C.TOMATO, 6f, -108f, 10f, -50f, -8f, -44f, -56f, 40f, -58f, 50f, -8f, 104f, 6f, 0f, 22f); box(-46f, -20f, 48f, -4f, C.INK, 4f); blob(C.TEAL, 5f, 30f, -12f, 62f, -70f + 5 * wave(t, 1f), 104f, -80f + 5 * wave(t, 1f), 86f, -48f, 48f, -8f) }
                    mark(LADY, 0f, -142f)
                }
            }
            var ax = -86f; var ay = -84f; var bx = 84f; var by = -96f; val up = (panic + fright).coerceAtMost(1f)
            ax = mix(ax, -96f, up); ay = mix(ay, -262f + 16 * wave(t, 4f), up); bx = mix(bx, 118f, up); by = mix(by, -250f + 16 * wave(t, 4f, 0.5f), up)
            limb(-74f, -166f, ax, ay, 100f, 1f, 30f, FUR); hand(ax, ay, 13f, PEACH); limb(70f, -166f, bx, by, 96f, if (up > 0.5f) 1f else -1f, 30f, FUR); hand(bx, by, 13f, PEACH)
            if (up < 0.5f) at(bx, by) { arc(-10f, 4f, 0f, 26f, 10f, 4f, 4f); box(-24f, 20f, 24f, 56f, C.TEAL, 5f, 5f) }
        }
    }

    private fun Pen.leafy(kind: Int, sway: Float, color: Int) {
        when (kind) {
            0 -> for (i in 0..6) at(0f, 0f, -66f + i * 22 + sway * (1 + 0.3f * abs(i - 3)), 1f) { blob(color, 5f, 0f, 6f, -20f, -60f, 0f, -150f + 12 * abs(i - 3), 20f, -60f); line(0f, 0f, 0f, -110f, 3f, PINE) }
            1 -> { ball(0f, -50f, 44f, 54f, color, 5f); for (i in 0..5) line(-22f + i % 3 * 22, -80f + i / 3 * 40, -22f + i % 3 * 22, -68f + i / 3 * 40, 4f) }
            2 -> for (i in 0..4) at(0f, 0f, -50f + i * 25 + sway) { line(0f, 0f, 0f, -90f, 5f, PINE); ball(0f, -96f, 17f, 17f, color, 4f) }
            else -> for (i in 0..4) at(0f, 0f, -56f + i * 28 + sway) { poly(color, 5f, -9f, 4f, -13f, -40f, 0f, -120f, 13f, -40f, 9f, 4f) }
        }
    }

    private fun awakeness(t: Float) = ease(t, 8.3f, 8.7f)
    private fun Pen.plant(t: Float) {
        val m = mouth(PLANT); val awake = spring(t, 8.3f, 8.7f); val hop = abs(jolt(t, JERK, 0.5f, 4f)) * 30
        val greet = during(t, 17.2f, 19.2f)
        at(404f, 590f - hop - 8 * greet * abs(wave(t, 2f)), 3 * jolt(t, JERK, 1f, 3f)) {
            flap(-56f, -52f, 62f, m, 36f, 3) {
                at(0f, -122f) { leafy(0, 3 * wave(t, 0.4f) + 9 * wave(t, 3f) * (during(t, 8f, 8.8f) + greet) - 6 * m, C.LIME) }
                poly(C.PINK, 8f, -66f, -118f, 66f, -118f, 48f, 0f, -48f, 0f); poly(0x22FFFFFF, 0f, -58f, -112f, -40f, -112f, -30f, -4f, -44f, -4f); for (k in 0..5) line(-46f + k * 18, -13f, -37f + k * 18, -23f, 4f, 0x88FFFFFF.toInt()); puff(16f, -62f, 20f, 9f, C.TOMATO, 0.4f * awakeness(t)); box(-74f, -134f, 74f, -110f, C.PINK, 7f, 5f)
                if (awake > 0f) { val lid = maxOf(1 - awake.coerceIn(0f, 1f), 0.32f, blink(t, 2)); val lx = if (t in 9.4f..10.2f) -0.6f else if (t < 10.4f) 0.5f else 0.2f; eye(-4f, -82f, 17f, lx, -0.5f, lid, 0xFFE87E98.toInt()); eye(36f, -82f, 17f, lx, -0.5f, lid, 0xFFE87E98.toInt()); brow(-6f, -106f, 13f, -8f, 5f); brow(38f, -106f, 13f, 8f, 5f) }
                else { line(-30f, -76f, 30f, -76f, 4f, 0xFFE87E98.toInt()); line(-28f, -64f, 28f, -64f, 4f, 0xFFE87E98.toInt()) }
                mark(PLANT, 0f, -290f)
            }
        }
    }

    /** One long shoot reaches past everyone and presses the right button. */
    private fun Pen.vine(t: Float) {
        val u = ease(t, 12.6f, 13.7f) * (1 - ease(t, 14.4f, 15f)); if (u < 0.02f) return
        var px = 390f; var py = 440f
        for (pass in 0..1) { px = 390f; py = 440f; for (i in 1..20) { val v = i / 20f * u; val w = 1 - v; val x = w * w * w * 390 + 3 * w * w * v * 330 + 3 * w * v * v * 170 + v * v * v * 78; val y = w * w * w * 440 + 3 * w * w * v * 220 + 3 * w * v * v * 440 + v * v * v * 300; if (pass == 0) line(px + 5, py + 9, x + 5, y + 9, 15f, 0x55120818) else { line(px, py, x, y, 14f, 0xFF5E8E22.toInt()); line(px - 1, py - 2, x - 1, y - 2, 8f, C.LIME) }; if (pass == 1 && i % 5 == 0) at(x, y, i * 40f) { blob(C.LIME, 4f, 0f, 0f, 10f, -14f, 30f, -12f, 18f, 4f) }; px = x; py = y } }
        ball(px, py, 11f, 11f, C.LIME, 4f); if (t in 13.6f..14.5f) glow(px, py, 70f, 0xFFFFB02A.toInt(), 1 - (t - 13.6f) / 0.9f)
    }

    private fun Pen.visitor(i: Int, t: Float, back: Boolean) {
        val start = 16.8f + i * 0.21f; val u = ease(t, start, start + 0.9f)
        if (t < start || back != (i % 2 == 0)) return
        val x = floatArrayOf(300f, 92f, 510f, 716f, 60f, 262f, 752f, 548f, 408f)[i]; val y = if (back) 524f else 600f
        val s = mix(0.45f, if (back) 1.2f else 1f, u); val hop = 60 * abs(wave(t, 1.6f, i * 0.2f)) * (1 - u) + 5 * abs(wave(t, 1.8f, i * 0.23f))
        at(mix(400f, x, u), mix(470f, y, u) - hop, 5 * wave(t, 1.8f, i * 0.3f), s) {
            at(0f, -80f) { leafy(1 + i % 3, 5 * wave(t, 0.9f, i * 0.2f), if (i % 2 == 0) C.LIME else C.TEAL) }
            val pot = intArrayOf(C.TOMATO, C.SKY, C.LILAC, C.WHITE, C.SKY, ORANGE, C.PINK, C.TOMATO, CREAM)[i]
            poly(pot, 6f, -46f, -78f, 46f, -78f, 34f, 0f, -34f, 0f); box(-52f, -90f, 52f, -72f, pot, 5f, 4f)
            eye(-14f, -48f, 11f, if (i % 2 == 0) 0.5f else -0.5f, -0.6f, blink(t, i + 3), pot); eye(14f, -48f, 11f, if (i % 2 == 0) 0.5f else -0.5f, -0.6f, blink(t, i + 3), pot); arc(-12f, -24f, 0f, -12f, 12f, -24f, 4f)
        }
    }

    override fun Band.score() {
        // lift music: lazy organ swing in G
        val b = 60f / 92; val ch = arrayOf(intArrayOf(59, 62, 66), intArrayOf(60, 64, 69), intArrayOf(60, 64, 66), intArrayOf(59, 62, 67)); val r = intArrayOf(43, 45, 38, 43)
        fun bars(from: Float, bars: Int) {
            for (bar in 0 until bars) for (k in 0..3) { val at = from + (bar * 4 + k) * b; note(at, (r[bar % 4] + (if (k % 2 == 1) 7 else 0)).toFloat(), b * 0.7f, 0.45f, Inst.BASS); brush(at, 0.2f); hat(at + b * 0.66f, 0.1f); if (k % 2 == 1) chord(at, b * 0.4f, 0.1f, Inst.ORGAN, *ch[bar % 4]) }
            tune(from, b / 3, 0.2f, Inst.ORGAN, 74, -1, 71, 74, -1, 78, 76, -1, -1, 74, -1, 71, 72, -1, -1, 76, -1, 72, 69, -1, -1, 0, 0, 0)
        }
        bars(0.1f, 3); dip(JERK, 8f); bars(DING + 0.6f, 3)
        crash(JERK, 1.2f); sweep(JERK, 1f, 300f, 50f, 0.5f, Inst.REED, 1f, 18f); for (i in 0..5) hiss(4.7f + i * 0.16f, 0.06f, 5000f, 3000f, 0.35f)
        for (i in 0..18) block(5.5f + i * 0.115f, 72f + i * 5 % 13, 0.4f); boing(7.5f, 0.6f, 240f, 1f)
        // creaking cable while nobody moves
        hiss(7.8f, 6.6f, 220f, 300f, 0.25f, 0.4f, true); squeak(8f, 0.35f, 300f, 380f, 0.2f); hiss(8.1f, 0.5f, 3500f, 5000f, 0.35f, 0.2f, true); pop(8.35f, 0.5f); pop(8.45f, 0.5f)
        chord(10.45f, 0.5f, 0.3f, Inst.BRASS, 54, 60, 63, 69)
        sweep(12.6f, 1.05f, 200f, 640f, 0.22f, Inst.REED, 1f, 9f); pop(13.7f, 0.9f, 300f); ding(DING, 84f, 0.6f); ding(DING + 0.28f, 79f, 0.5f)
        hiss(14.7f, 0.8f, 500f, 1500f, 0.5f, 0.3f, true); hiss(15.4f, 5f, 700f, 900f, 0.2f, 0.4f, true)
        for (i in 0..8) for (k in 0..1) boing(16.8f + i * 0.21f + k * 0.3f, 0.22f, 200f + 40 * i, 0.22f)
        hiss(20f, 0.7f, 1500f, 500f, 0.5f, 0.3f, true); thud(20.7f, 0.7f); ding(20.85f, 84f, 0.5f); sweep(20.9f, 1.3f, 70f, 130f, 0.3f, Inst.REED)
    }
}
