package com.flapjaw.game.scenes

import com.flapjaw.game.ui.C

private const val MOON = 0; private const val KEEPER = 1
private const val CRATER = 0xFFDE8F1F.toInt()

/** The moon rises to collect the rent from a lighthouse keeper, who has nothing but the lamp. */
internal object Rent : Film("rent", 20500,
    Voice("moon", C.MUSTARD, 3300, 5700, 8700, 11200, 13700, 15500, 17700, 19000),
    Voice("keeper", C.TEAL, 500, 2300, 6000, 8300, 10700, 13100, 15200, 17000)) {

    override fun Pen.play(t: Float) {
        val dark = t > 16.6f
        c.drawColor(if (dark) 0xFF1F1C4E.toInt() else NIGHT)
        val tide = 175 * ease(t, 8.8f, 11.5f) - 135 * ease(t, 13.4f, 15f)
        push()
        val close = during(t, 6.1f, 8.4f, 0.4f)
        camera(mix(400f, 300f, close), mix(300f, 235f, close) + 7 * jolt(t, 9f, 2f), 1f + 0.75f * close + 0.03f * wave(t, 0.05f), 1.6f * jolt(t, 15.6f, 0.9f, 5f))
        for (i in 0..34) { val r = 2f + 3 * rnd(i) + if (blink(t, i) > 0) 2 else 0; ball(rnd(i + 50) * 860 - 30, rnd(i + 90) * 420, r, r, CREAM, 0f) }
        sea(500f - tide * 0.75f, t * 0.16f, PINE)
        tower(t, dark)
        if (dark) { c.drawColor(0x66120F3A); if (t > 17.35f) candle(380f - 3 * mouth(KEEPER), 218f, t) }
        moon(t)
        bill(t)
        sea(545f - tide, -t * 0.22f, if (dark) 0xFF17605F.toInt() else C.TEAL)
        fish(t, 545f - tide)
        pop()
    }

    private fun Pen.moonY(t: Float) = mix(790f, 225f, spring(t, 1.6f, 3f)) + 6 * wave(t, 0.3f)

    private fun Pen.moon(t: Float) {
        val m = mouth(MOON); val angry = during(t, 8.4f, 13f)
        val near = ease(t, 14.4f, 15.2f) - ease(t, 16.8f, 17.4f)
        val x = 590f - 65 * near + 9 * angry * wave(t, 9f); val y = moonY(t) + 20 * near
        // halo of paper rays once it owns the lamp
        if (t > 16.8f) at(x, y, t * 14) { for (i in 0..11) { turn(30f); poly(CREAM, 4f, -22f, -165f, 0f, -215f - 14 * wave(t, 1.2f, i * 0.5f), 22f, -165f) } }
        at(x, y, -4 * m + 3 * wave(t, 0.25f), flip = true) {
            flap(-116f, 34f, 131f, m, 30f, 5) {
                ball(0f, 0f, 135f, 135f, if (angry > 0.5f) 0xFFFF8A2B.toInt() else C.MUSTARD, 7f)
                ball(-78f, -40f, 20f, 16f, CRATER, 4f); ball(-40f, 92f, 25f, 17f, CRATER, 4f); ball(-94f, 8f, 9f, 8f, CRATER, 4f); ball(52f, 98f, 11f, 8f, CRATER, 4f)
                // nose first, so that eyes and monocle sit over it
                blob(C.MUSTARD, 6f, 112f, -18f, 158f, -8f, 164f, 16f, 134f, 26f, 110f, 18f)
                val look = if (t < 6) 0.4f else if (t in 11.2f..13.6f) 0.1f else 0.7f
                val lid = maxOf(blink(t, 1), if (angry > 0.3f) 0.36f else 0.3f)
                eye(12f, -42f, 25f, look, 0.3f, lid, C.MUSTARD); eye(82f, -40f, 25f, look, 0.3f, lid, C.MUSTARD)
                stroke(C.INK, 5f); c.drawCircle(82f, -40f, 34f, p); arc(114f, -28f, 134f, 60f, 70f, 118f, 3f)
                brow(10f, -80f, 27f, 6 + 20 * angry); brow(84f, -82f, 27f, -6 - 20 * angry)
                // bowler
                blob(C.TOMATO, 6f, -72f, -112f, -62f, -186f, 0f, -212f, 62f, -186f, 72f, -112f)
                box(-68f, -140f, 68f, -118f, C.INK, 4f); box(-106f, -122f, 106f, -106f, C.TOMATO, 6f, 8f)
                if (t > 16.6f) at(0f, -128f, 0f, 0.55f) { lamp() }
                mark(MOON, 0f, -205f)
            }
        }
        // the arm that knocks, holds the bill and takes the lamp
        val knock = during(t, 2.7f, 3.5f, 0.2f)
        var hx = 455f; var hy = 330f + 5 * wave(t, 0.6f)
        hx = mix(hx, 345f + 10 * wave(t, 5f), knock); hy = mix(hy, 190f, knock)
        hx = mix(hx, 460f, angry); hy = mix(hy, 300f + 16 * wave(t, 4f), angry)
        val grab = ease(t, 14.3f, 15.1f); val take = ease(t, 16.5f, 17.1f)
        hx = mix(hx, 238f + 9 * wave(t, 2.4f) * (1 - take), grab); hy = mix(hy, 218f, grab)
        hx = mix(hx, x + 5, take); hy = mix(hy, y - 215, take)
        val back = ease(t, 17.2f, 17.8f); hx = mix(hx, 440f, back); hy = mix(hy, 330f + 18 * wave(t, 0.8f), back)
        if (y < 500) { limb(x - 104, y + 78, hx, hy, mix(230f, 130f, angry), 1f, 22f, C.MUSTARD); hand(hx, hy, 23f, C.MUSTARD, -120f) }
    }

    private fun Pen.candle(x: Float, y: Float, t: Float) {
        box(x - 8, y - 46, x + 8, y + 2, CREAM, 4f); hand(x, y, 12f, PEACH)
        blob(C.MUSTARD, 4f, x, y - 78 + 4 * wave(t, 6f), x + 10, y - 58, x, y - 49, x - 10, y - 58)
    }

    private fun Pen.lamp() {
        for (i in 0..6) at(0f, -36f, -99f + i * 33) { line(0f, -48f, 0f, -60f, 5f, C.MUSTARD) }
        blob(C.WHITE, 6f, -18f, -2f, -34f, -34f, 0f, -72f, 34f, -34f, 18f, -2f); arc(-12f, -30f, 0f, -52f, 12f, -30f, 4f, C.MUSTARD)
        box(-18f, -4f, 18f, 14f, C.TOMATO, 5f, 4f)
    }

    private fun Pen.bill(t: Float) {
        if (t < 3.9f || t > 14.6f) return
        val y = 335f + 5 * wave(t, 0.6f); val angry = during(t, 8.4f, 13f)
        val len = 55 + 250 * ease(t, 4.7f, 6f); val sway = 10 * wave(t, 0.5f)
        at(mix(452f, 458f, angry), mix(y, 306f + 16 * wave(t, 4f), angry), sway * 0.4f, ease(t, 3.9f, 4.2f) * (1 - ease(t, 14.2f, 14.6f)) + 0.01f) {
            poly(C.WHITE, 5f, -36f, 0f, 36f, 0f, 36f + sway, len, 24f + sway, len + 12, 12f + sway, len, 0f + sway, len + 12, -12f + sway, len, -24f + sway, len + 12, -36f + sway, len)
            var i = 0; var q = 20f
            while (q < len - 10) { val s = sway * q / len; line(-24f + s, q, (if (i % 3 == 0) 4f else 24f) + s, q, if (i % 3 == 0) 6f else 3f, if (i % 5 == 4) C.TOMATO else C.INK); q += 16; i++ }
        }
    }

    private fun Pen.tower(t: Float, dark: Boolean) {
        poly(CREAM, 6f, 78f, 640f, 118f, 345f, 262f, 345f, 302f, 640f)
        poly(C.TOMATO, 5f, 106f, 432f, 114f, 376f, 266f, 376f, 274f, 432f); poly(C.TOMATO, 5f, 90f, 550f, 98f, 490f, 282f, 490f, 290f, 550f)
        box(172f, 448f, 208f, 482f, if (blink(t, 4) > 0 || dark) NIGHT else C.MUSTARD, 4f, 16f)
        // glass room and cap; the cap is knocked aside when the lamp goes
        val loose = ease(t, 15.4f, 16.5f)
        box(112f, 196f, 226f, 330f, if (dark) NIGHT else DUSK, 5f)
        if (!dark) {
            val a = wave(t, 0.09f) * 20
            at(170f, 262f, a) { p.style = android.graphics.Paint.Style.FILL; p.color = 0x66F7B32B; path.rewind(); path.moveTo(0f, -14f); path.lineTo(-700f, -120f); path.lineTo(-700f, 120f); path.lineTo(0f, 14f); path.close(); c.drawPath(path, p) }
            at(170f + 40 * loose, 306f - 60 * loose, 24 * jolt(t, 15f, 1.5f, 2.4f)) { lamp() }
        }
        line(112f, 196f, 112f, 330f, 6f); line(226f, 196f, 226f, 330f, 6f); if (loose < 0.4f) line(170f, 196f, 170f, 214f, 4f)
        at(100f, 196f, -72 * loose + 8 * jolt(t, 16.4f, 1f, 4f)) { poly(C.TOMATO, 6f, -3f, 0f, 69f, -66f, 141f, 0f); ball(69f, -70f, 9f, 9f, C.MUSTARD, 5f); pin(0f, 0f, 7f) }
        keeper(t)
        box(58f, 330f, 392f, 352f, C.TOMATO, 6f)
        for (i in 0..5) line(76f + i * 60, 330f, 76f + i * 60, 282f, 5f)
        line(68f, 282f, 384f, 282f, 7f)
    }

    private fun Pen.keeper(t: Float) {
        val m = mouth(KEEPER); val startle = spring(t, 3.2f, 3.5f) - ease(t, 3.8f, 4.4f)
        val broke = during(t, 6.2f, 8.6f); val plead = during(t, 10.6f, 13.4f); val no = during(t, 14.8f, 16.9f); val after = ease(t, 17.1f, 17.6f)
        val turned = t > 3.35f
        at(306f + 5 * plead * wave(t, 7f), 330f - 34 * startle - 3 * m) {
            limb(-18f, -52f, -24f, -6f, 48f, 1f, 18f, NIGHT); limb(18f, -52f, 24f, -6f, 48f, -1f, 18f, NIGHT)
            blob(C.INK, 4f, -44f, 0f, -36f, -18f, -14f, -14f, -12f, 0f); blob(C.INK, 4f, 12f, 0f, 14f, -16f, 36f, -18f, 48f, 0f)
            // back arm: polishing cloth, then an empty pocket, then candle
            val rub = 16 * wave(t, 1.8f)
            var ax = if (turned) -58f else -72f; var ay = if (turned) -70f else -118f + rub
            ax = mix(ax, -66f, broke); ay = mix(ay, -58f, broke); ax = mix(ax, 20f, plead); ay = mix(ay, -92f + 5 * wave(t, 5f), plead); ax = mix(ax, -88f, no); ay = mix(ay, -150f + 14 * wave(t, 3f), no)
            blob(C.TEAL, 6f, -32f, -130f, 0f, -140f, 32f, -130f, 50f, -44f, 0f, -34f, -50f, -44f)
            line(0f, -130f, 0f, -42f, 4f); for (i in 0..2) ball(12f, -112f + i * 24, 5f, 5f, C.MUSTARD, 3f)
            if (broke > 0.05f) { blob(CREAM, 4f, -44f, -66f, -44f - 28 * broke, -60f, -46f - 20 * broke, -34f, -40f, -50f); blob(CREAM, 4f, 44f, -66f, 44f + 28 * broke, -60f, 46f + 20 * broke, -34f, 40f, -50f) }
            limb(-34f, -118f, ax, ay, 84f, 1f, 17f, C.TEAL); hand(ax, ay, 12f, PEACH)
            if (!turned) poly(C.WHITE, 4f, ax - 14, ay - 10, ax + 14, ay - 14, ax + 18, ay + 16, ax - 10, ay + 20)
            head(t, m, turned, plead + no)
            var bx = 58f; var by = -74f
            bx = mix(bx, 68f, broke); by = mix(by, -58f, broke); bx = mix(bx, 38f, plead); by = mix(by, -94f + 5 * wave(t, 5f), plead); bx = mix(bx, -62f, no); by = mix(by, -166f + 14 * wave(t, 3f, 0.4f), no); bx = mix(bx, 74f, after); by = mix(by, -112f, after)
            limb(34f, -118f, bx, by, 84f, if (plead > 0.5f) 1f else -1f, 17f, C.TEAL); hand(bx, by, 12f, PEACH)
        }
        // the only thing in his pocket
        if (t in 7f..9.6f) { val u = t - 7f; at(262f - u * 34 + 14 * wave(t, 1.3f), 276f - u * 62, 12 * wave(t, 1f), 1.7f) { val f = 0.35f + 0.65f * kotlin.math.abs(wave(t, 5f)); ball(-10 * f, -4f, 12 * f, 13f, C.LILAC, 3f); ball(10 * f, -4f, 12 * f, 13f, C.LILAC, 3f); ball(0f, 0f, 3f, 11f, CREAM, 3f) } }
    }

    private fun Pen.head(t: Float, m: Float, right: Boolean, fear: Float) = at(0f, -166f, -5 * m, 1f, flip = !right) {
        flap(-33f, 12f, 44f, m, 38f, 3) {
            blob(PEACH, 5f, -36f, -14f, -22f, -42f, 14f, -46f, 40f, -26f, 42f, 8f, 30f, 34f, -14f, 34f, -34f, 14f)
            // beard and moustache
            blob(C.WHITE, 5f, -34f, 2f, -10f, 14f, 24f, 14f, 48f, 6f, 46f, 34f, 20f, 58f, -12f, 50f, -32f, 28f)
            blob(C.WHITE, 4f, 10f, 9f, 30f, -4f, 56f, 9f)
            ball(48f, -8f, 13f, 11f, C.TOMATO, 4f)
            val r = 10f + 2 * fear; eye(12f, -17f, r, 0.6f, -0.3f, blink(t, 3), PEACH); eye(34f, -18f, r, 0.6f, -0.3f, blink(t, 3), PEACH)
            brow(10f, -34f - 3 * fear, 9f, -14 * fear, 6f, C.WHITE); brow(36f, -34f - 3 * fear, 8f, 14 * fear, 6f, C.WHITE)
            blob(C.MUSTARD, 5f, -66f, -20f, -34f, -40f, -20f, -74f, 14f, -80f, 36f, -46f, 58f, -36f, 30f, -36f, -20f, -34f)
            mark(KEEPER, 0f, -78f)
        }
    }

    private fun Pen.fish(t: Float, y: Float) {
        if (t !in 11.4f..13.2f) return
        val u = (t - 11.4f) / 1.8f; at(500f - u * 160, y + 20 - 520 * u * (1 - u), -50 + 130 * u, flip = true) { ball(0f, 0f, 26f, 15f, C.PINK, 5f); poly(C.PINK, 5f, -22f, 0f, -44f, -14f, -44f, 14f); eye(12f, -4f, 7f, 0.4f, 0f, 0f, C.PINK) }
    }

    internal fun Pen.sea(y: Float, drift: Float, color: Int) = shape(color, 6f) {
        val o = ((drift % 1f) + 1f) % 1f * 100 - 200
        moveTo(o, 900f); lineTo(o, y)
        for (i in 0..10) quadTo(o + i * 100 + 50, y + 34, o + i * 100 + 100, y)
        lineTo(o + 1100, 900f); close()
    }.also { dots(-10f, y + 60, 810f, 640f, 46f, 5f, C.INK and 0x30FFFFFF) }

    override fun Band.score() {
        val b = 0.42f; val roots = intArrayOf(38, 45, 41, 38, 43, 38, 45, 45); val thirds = intArrayOf(65, 64, 65, 65, 67, 65, 61, 61)
        for (bar in 0..16) {
            val at = bar * 3 * b; val r = roots[bar % 8]; val h = thirds[bar % 8]; val fifth = if (r == 41) 60 else r + 31 - (if (r > 42) 12 else 0)
            note(at, r.toFloat(), b, 0.5f, Inst.TUBA)
            for (k in 1..2) chord(at + k * b, b * 0.45f, 0.11f, Inst.SQUEEZE, h, fifth, h - 12)
        }
        tune(0f, b, 0.2f, Inst.SQUEEZE, 74, -1, 77, 76, -1, 73, 72, -1, 69, 74, -1, -1, 79, -1, 77, 74, -1, 69, 73, -1, 76, 73, 71, 69, 74, -1, 77, 76, -1, 73, 72, -1, 69, 74, -1, -1, 79, -1, 82, 81, 77, 74, 73, 76, 73, 74)
        dip(16.5f, 17.1f)
        for (i in 0..4) hiss(i * 4.1f, 4f, 420f, 700f, 0.16f, 0f, true)
        for (i in 0..5) squeak(0.4f + i * 0.28f, 0.12f, 1100f, if (i % 2 == 0) 1500f else 900f, 0.07f)
        sweep(1.6f, 1.2f, 90f, 330f, 0.35f, Inst.WAIL); for (i in 0..2) block(2.85f + i * 0.17f, 62f, 0.8f); boing(3.2f, 0.4f)
        for (i in 0..16) hat(4.7f + i * 0.08f, 0.22f); splash(6f, 0.4f)
        pop(6.3f, 0.6f, 240f); pop(6.5f, 0.6f, 300f); for (i in 0..14) hat(7f + i * 0.1f, 0.09f, 0.04f)
        hiss(8.6f, 3.4f, 160f, 900f, 0.9f, 0f, true); sweep(8.6f, 2f, 55f, 82f, 0.4f, Inst.BRASS); splash(11.4f, 0.5f); splash(13.2f, 0.5f)
        for (i in 0..5) squeak(15.1f + i * 0.24f, 0.2f, 500f + i * 60, 760f + i * 80, 0.2f)
        pop(16.55f, 1f, 200f); sweep(16.6f, 0.5f, 400f, 60f, 0.4f, Inst.REED); ding(17.2f, 86f, 0.35f); ding(17.35f, 93f, 0.3f); hiss(17.5f, 0.3f, 3000f, 5000f, 0.3f)
    }
}
