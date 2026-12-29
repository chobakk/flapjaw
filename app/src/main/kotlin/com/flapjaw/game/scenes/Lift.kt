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

    override val light = Light(250f, -200f, 0xFFFFE9B0.toInt(), 0.16f, 0xFF2A2060.toInt(), 0.2f)

    override fun Pen.play(t: Float) {
        c.drawColor(C.MUSTARD)
        push()
        val close = during(t, 8.2f, 10.4f, 0.5f)
        camera(400f + 9 * jolt(t, JERK, 1f), mix(300f, 390f, close) + 16 * jolt(t, JERK, 0.8f, 9f) + 1.5f * (if (t < JERK || t > 20.9f) wave(t, 7f) else 0f), 1.02f + 0.5f * close, 2 * jolt(t, JERK, 1.2f, 3f))
        cabin(t)
        val crowd = ease(t, 17f, 18.6f)
        for (i in 0..8) visitor(i, t, true)
        courier(t, crowd); lady(t, crowd)
        vine(t)
        plant(t)
        for (i in 0..8) visitor(i, t, false)
        pop()
        if (t in JERK..5.5f && (t * 11).toInt() % 3 != 0) c.drawColor(0x88120F3A.toInt()) else if (t in 5.5f..DING) c.drawColor(0x30F0442C)
    }

    private fun Pen.cabin(t: Float) {
        for (i in 0..7) line(-30f + i * 124, -40f, -30f + i * 124, 480f, 4f, 0xFFDE8F1F.toInt())
        box(-60f, 330f, 900f, 344f, WOOD, 5f)
        val open = ease(t, 14.7f, 15.5f) * (1 - ease(t, 20f, 20.7f))
        // what lies outside the doors
        push(); c.clipRect(270f, 122f, 530f, 478f)
        box(260f, 110f, 540f, 480f, NIGHT, 0f)
        if (open > 0f) {
            for (i in 0..16) ball(270f + 260 * rnd(i), 130f + 230 * rnd(i + 30), 2f + 2 * rnd(i + 5), 2f + 2 * rnd(i + 5), CREAM, 0f)
            at(455f, 205f, -20f) { ball(0f, 0f, 34f, 34f, C.PINK, 5f); stroke(C.INK, 11f); c.drawArc(-58f, -14f, 58f, 14f, -20f, 220f, false, p); stroke(C.MUSTARD, 5f); c.drawArc(-58f, -14f, 58f, 14f, -20f, 220f, false, p) }
            for (i in 0..3) { val x = 240f + (i * 110 + t * 16) % 400; blob(C.WHITE, 5f, x - 70, 480f, x - 58, 432f, x - 10, 410f, x + 44, 430f, x + 66, 480f) }
            if (t in 15.6f..17f) { val b = 560 - (t - 15.6f) * 270; at(b, 300f + 8 * wave(t, 1f), 0f, 1f) { ball(0f, 0f, 26f, 13f, C.WHITE, 5f); poly(C.WHITE, 4f, -2f, -4f, 20f, -34 * wave(t, 2.4f), 14f, -4f); poly(ORANGE, 3f, -24f, -4f, -44f, 2f, -24f, 5f); eye(-15f, -4f, 6f, -0.4f, 0f, 0f, C.WHITE) } }
        }
        pop()
        push(); c.clipRect(268f, 118f, 532f, 480f)
        for (s in 0..1) at(if (s == 0) 270f - 126 * open else 400f + 126 * open, 120f) { box(0f, 0f, 130f, 360f, C.TEAL, 6f); box(20f, 26f, 110f, 190f, PINE, 4f, 4f); box(20f, 212f, 110f, 336f, PINE, 4f, 4f) }
        pop()
        line(270f, 120f, 270f, 474f, 7f); line(530f, 120f, 530f, 474f, 7f); box(256f, 106f, 544f, 122f, C.TOMATO, 6f)
        // floor needle: no numbers needed
        shape(CREAM, 6f) { moveTo(322f, 98f); arcTo(322f, 20f, 478f, 176f, 180f, 180f, false); close() }
        for (i in 0..8) at(400f, 98f, -80f + i * 20) { line(0f, -68f, 0f, if (i == 8) -48f else -58f, 4f, if (i == 8) C.TOMATO else C.INK) }
        val a = when { t < JERK -> -80 + 30 * t; t < 5.6f -> 58 + 380 * (t - JERK) + 0f; t < DING -> 74f + 5 * wave(t, 6f) * during(t, 5.6f, 6.6f); t > 20.8f -> 80 - 110 * (t - 20.8f); else -> 80f }
        at(400f, 98f, a) { line(0f, 0f, 0f, -54f, 7f, C.TOMATO); ball(0f, 0f, 9f, 9f, C.INK) }
        box(-60f, 474f, 900f, 720f, DUSK, 6f); for (i in 0..9) line(400f + (i - 4.5f) * 90, 476f, 400f + (i - 4.5f) * 150, 640f, 4f, NIGHT)
        // buttons
        box(18f, 190f, 98f, 372f, C.WHITE, 6f, 8f)
        for (i in 0..7) { val x = 42f + i % 2 * 32; val y = 216f + i / 2 * 42; val lit = if (t in 5.6f..7.6f) rnd((t * 9).toInt() + i) > 0.5f else i == 5 && t > 13.7f; if (t < 7.5f || i != 2) ball(x, y, 12f, 12f, if (lit) C.TOMATO else C.SKY, 4f) else at(x, y, 8 * wave(t, 1.3f)) { for (k in 0..4) line(-7f + k % 2 * 14, k * -7f, 7f - k % 2 * 14, k * -7f - 7, 4f); ball(0f, -42f, 11f, 9f, C.SKY, 4f) } }
    }

    private fun Pen.courier(t: Float, crowd: Float) {
        val m = mouth(COURIER); val mash = during(t, 5.4f, 7.8f, 0.2f); val fear = during(t, 5f, 8f) + during(t, 10.3f, 12.2f); val awe = during(t, 15.2f, 17f)
        val toDoor = t in 8.3f..10.3f; val hop = abs(jolt(t, JERK, 0.5f, 4f)) * 40 + abs(jolt(t, 10.4f, 0.5f, 3f)) * 50
        at(mix(186f, 196f, crowd), 588f - hop, 5 * jolt(t, JERK, 1f, 3f) - 3 * awe, 1 - 0.3f * crowd, 1 + 0.1f * crowd + 0.01f * wave(t, 0.5f)) {
            limb(-16f, -120f, -22f, -6f, 118f, 1f, 22f, NIGHT); limb(16f, -120f, 22f, -6f, 118f, -1f, 22f, NIGHT)
            blob(C.TOMATO, 5f, -44f, 2f, -34f, -16f, -10f, -14f, -8f, 2f); blob(C.TOMATO, 5f, 8f, 2f, 10f, -16f, 36f, -18f, 48f, 2f)
            blob(ORANGE, 6f, -36f, -250f, 0f, -260f, 36f, -250f, 44f, -120f, 0f, -108f, -44f, -120f)
            line(0f, -254f, 0f, -116f, 4f); box(10f, -220f, 30f, -200f, CREAM, 4f)
            // parcel under one arm
            val px = 38f; val py = -160f
            at(px + 10, py, 4f) { box(-36f, -30f, 40f, 32f, WOOD, 5f); line(2f, -30f, 2f, 32f, 6f, CREAM); line(-36f, 0f, 40f, 0f, 6f, CREAM) }
            limb(34f, -238f, 74f, -146f, 100f, -1f, 18f, ORANGE); hand(74f, -146f, 13f, COCOA)
            // the neck does the talking
            limb(0f, -250f, 4f + 4 * wave(t, 0.6f), -300f - 14 * fear, 40f, 1f, 24f, COCOA)
            at(2f + 4 * wave(t, 0.6f), -304f - 14 * fear, -4 * m + 3 * fear * wave(t, 9f), 1f, flip = mash > 0.5f) {
                val down = if (toDoor || t in 12f..14f) 0.9f else 0f
                flap(-32f, 4f, 46f, m, 38f, 3) {
                    blob(COCOA, 6f, -34f, -10f, -34f, -84f, 0f, -100f, 34f, -86f, 42f, -30f, 48f, 10f, 36f, 40f, 0f, 44f, -30f, 24f)
                    blob(COCOA, 5f, 34f, -46f, 74f, -26f, 72f, -12f, 40f, -10f); ball(-22f, -28f, 9f, 12f, COCOA, 4f)
                    line(12f, 30f, 14f, 36f, 3f); line(22f, 28f, 24f, 34f, 3f); line(2f, 32f, 4f, 38f, 3f)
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
            for (i in 0..5) arc(-70f + 30 * i, -90f - 40 * rnd(i), -62f + 30 * i, -80f - 40 * rnd(i), -54f + 30 * i, -90f - 40 * rnd(i), 4f, 0xFF7E68C9.toInt())
            val nose = during(t, 2.5f, 4.4f)
            at(4f, -214f, -7 * nose - 4 * m + 4 * fright * wave(t, 8f)) {
                flap(-52f, -8f, 62f, m, 38f, 4) {
                    blob(PEACH, 6f, -54f, -30f, -36f, -72f, 20f, -78f, 52f, -46f, 66f, -6f, 48f, 20f, 0f, 28f, -44f, 16f)
                    blob(BROWN, 5f, -64f, -4f, -76f, -50f, -40f, -82f, -14f, -70f, -34f, -40f, -36f, -2f)
                    ball(66f, -34f, 16f, 13f, PEACH, 5f); ball(-22f, -20f, 13f, 9f, C.PINK, 0f); ball(-42f, 2f, 8f, 10f, C.TEAL, 4f)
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

    private fun Pen.plant(t: Float) {
        val m = mouth(PLANT); val awake = spring(t, 8.3f, 8.7f); val hop = abs(jolt(t, JERK, 0.5f, 4f)) * 30
        val greet = during(t, 17.2f, 19.2f)
        at(404f, 590f - hop - 8 * greet * abs(wave(t, 2f)), 3 * jolt(t, JERK, 1f, 3f)) {
            flap(-56f, -52f, 62f, m, 36f, 3) {
                at(0f, -122f) { leafy(0, 3 * wave(t, 0.4f) + 9 * wave(t, 3f) * (during(t, 8f, 8.8f) + greet) - 6 * m, C.LIME) }
                poly(C.PINK, 7f, -66f, -118f, 66f, -118f, 48f, 0f, -48f, 0f); box(-74f, -134f, 74f, -110f, C.PINK, 6f, 5f)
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
        for (pass in 0..1) { px = 390f; py = 440f; for (i in 1..20) { val v = i / 20f * u; val w = 1 - v; val x = w * w * w * 390 + 3 * w * w * v * 330 + 3 * w * v * v * 170 + v * v * v * 78; val y = w * w * w * 440 + 3 * w * w * v * 220 + 3 * w * v * v * 440 + v * v * v * 300; line(px, py, x, y, if (pass == 0) 17f else 9f, if (pass == 0) C.INK else C.LIME); if (pass == 1 && i % 5 == 0) at(x, y, i * 40f) { blob(C.LIME, 4f, 0f, 0f, 10f, -14f, 30f, -12f, 18f, 4f) }; px = x; py = y } }
        ball(px, py, 11f, 11f, C.LIME, 4f)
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
