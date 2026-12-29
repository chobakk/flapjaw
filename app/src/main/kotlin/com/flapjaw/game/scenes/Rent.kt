package com.flapjaw.game.scenes

import com.flapjaw.game.ui.C
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

private const val MOON = 0; private const val KEEPER = 1
private const val CRATER = 0xFFDE8F1F.toInt()

/** The moon rises to collect the rent from a lighthouse keeper, who has nothing but the lamp. */
internal object Rent : Film("rent", 20500,
    Voice("moon", C.MUSTARD, 3300, 5700, 8700, 11200, 13700, 15500, 17700, 19000),
    Voice("keeper", C.TEAL, 500, 2300, 6000, 8300, 10700, 13100, 15200, 17000)) {

    override val light = Light(590f, 225f, 0xFFFFE08A.toInt(), 0.2f, 0xFF6A6CE0.toInt(), 0.46f, 0xFFFFE9A8.toInt(), 0xFF0B0828.toInt(), 0.8f)
    /** After the lamp has gone. */
    private val gloom = Light(590f, 225f, 0xFFFFD27A.toInt(), 0.1f, 0xFF3A3AA8.toInt(), 0.85f, 0xFFFFD98A.toInt(), 0xFF070518.toInt(), 0.9f)

    /** The moon needs nobody's light. */
    private val lunar = Light(300f, 0f, 0xFFFFF6B0.toInt(), 0.3f, 0xFFE58A2A.toInt(), 0.5f, 0xFFFFF6D0.toInt(), 0xFF0B0828.toInt(), 0.8f)

    private val sky = Flat(-80f, -80f, 880f, 700f, 0.9f, solid = true) {
        tint(0f, -80f, 0f, 560f, 0xFF17143F.toInt(), 0xFF2B2A72.toInt(), 0xFF4B47A6.toInt(), 0xFF8873C9.toInt()); box(-80f, -80f, 880f, 700f, NIGHT, 0f); plain()
        for (i in 0..6) puff(60f + i * 130, 60f + 26 * i + 40 * rnd(i), 190f, 70f, 0xFF7C6BE0.toInt(), 0.16f)
        for (i in 0..90) { val r = 0.8f + 2.2f * rnd(i) * rnd(i + 7); ball(rnd(i + 50) * 960 - 80, rnd(i + 190) * 470 - 40, r, r, CREAM, 0f) }
        for (i in 0..5) { val x = 60f + 150 * i; val y = 40f + 300 * rnd(i + 20); puff(x, y, 16f, 16f, 0xFFBFD0FF.toInt(), 0.5f); at(x, y, 0f, 0.5f + 0.4f * rnd(i)) { star(CREAM, 0f, 11f, 4, 0.25f) } }
        // far banks of cloud, sinking into the haze
        gleam = 0.12f; tint(0f, 330f, 0f, 520f, 0xFF7E70D2.toInt(), 0xFF4A459E.toInt()); for (i in 0..6) cloud(-60f + i * 165, 410f + 34 * rnd(i), 1.5f + 0.5f * rnd(i + 2), 0xFF6A60BE.toInt(), 9f)
        tint(0f, 390f, 0f, 540f, 0xFF9684DC.toInt(), 0xFF544DA8.toInt()); for (i in 0..5) cloud(20f + i * 180, 470f + 16 * rnd(i + 9), 1.7f, 0xFF7C6EC8.toInt(), 9f); plain()
        fog(560f, 330f, 0xFF8577D8.toInt(), 0.45f)
    }
    private val stone = Flat(40f, 330f, 420f, 780f, 1.25f) {
        blob(0xFF3A3478.toInt(), 9f, 30f, 800f, 52f, 640f, 110f, 604f, 190f, 622f, 280f, 596f, 344f, 650f, 380f, 800f)
        // round, so the side by the moon is bright and the far one is not
        tint(84f, 0f, 300f, 0f, 0xFF8F7FA8.toInt(), 0xFFE9D2B4.toInt(), 0xFFFFF4D2.toInt(), 0xFFD9BC98.toInt()); poly(CREAM, 8f, 78f, 690f, 118f, 345f, 262f, 345f, 307f, 690f)
        tint(90f, 0f, 296f, 0f, 0xFF7E1C3A.toInt(), 0xFFD8362B.toInt(), 0xFFFF6040.toInt(), 0xFFB02A2C.toInt()); poly(C.TOMATO, 3f, 106f, 432f, 113f, 376f, 266f, 376f, 274f, 432f); poly(C.TOMATO, 3f, 90f, 560f, 98f, 490f, 282f, 490f, 291f, 560f); plain()
        for (i in 0..22) { val y = 392f + i * 14; val x = 118f + 130 * rnd(i); line(x, y, x + 12 + 10 * rnd(i + 4), y, 2f, 0x30140C2A) }
        blob(0xFF2A2452.toInt(), 4f, 160f, 494f, 160f, 452f, 190f, 432f, 220f, 452f, 220f, 494f)
        for (i in 0..5) poly(0xFF7E1C3A.toInt(), 3f, 96f + i * 34, 352f, 116f + i * 34, 352f, 106f + i * 34, 372f)
        tint(0f, 330f, 0f, 356f, 0xFFFF6A48.toInt(), 0xFFB4282C.toInt()); box(58f, 331f, 392f, 353f, C.TOMATO, 7f, 4f); plain()
        for (i in 0..11) ball(76f + i * 27, 342f, 2.5f, 2.5f, C.MUSTARD, 2f)
    }
    private val rail = Flat(50f, 270f, 400f, 340f, 1.5f) {
        for (i in 0..5) rod(76f + i * 60, 332f, 76f + i * 60, 284f, 6f, 0xFF4A4390.toInt()); rod(66f, 282f, 386f, 282f, 8f, 0xFF6058B4.toInt()); rod(72f, 308f, 380f, 308f, 4f, 0xFF4A4390.toInt())
        for (i in 0..5) ball(76f + i * 60, 276f, 5f, 5f, C.MUSTARD, 3f)
    }
    /** Close to the camera and out of focus. */
    private val post = Flat(810f, 430f, 970f, 760f, 0.5f, 8f) {
        line(870f, 780f, 850f, 470f, 44f, 0xFF14112F.toInt()); line(930f, 780f, 936f, 540f, 38f, 0xFF14112F.toInt()); arc(850f, 520f, 890f, 620f, 936f, 570f, 9f, 0xFF231D4A.toInt())
    }

    override fun Pen.play(t: Float) {
        val dark = t > 16.6f; val shine = ease(t, 17.1f, 17.7f)
        if (dark) lit(gloom)
        val tide = 175 * ease(t, 8.8f, 11.5f) - 135 * ease(t, 13.4f, 15f); val storm = during(t, 8.4f, 13.2f, 0.7f)
        val my = moonY(t); lampY = my.coerceAtMost(560f)
        push()
        val close = during(t, 6.1f, 8.4f, 0.4f); val crest = 545f - tide
        // in on the empty pockets, a push towards the angry moon, and slowly out when the light has changed hands
        camera(mix(400f, 300f, close) + 24 * storm, mix(300f, 235f, close) + 7 * jolt(t, 9f, 2f) + 5 * storm * wave(t, 0.7f), 1.03f + 0.72f * close + 0.07f * storm + 0.05f * (1 - ease(t, 16.8f, 20.5f)) , 1.6f * jolt(t, 15.6f, 0.9f, 5f) + 1.1f * storm * wave(t, 0.45f))
        flat(sky, 0.2f)
        plane(0.15f) { for (i in 0..9) { val a = 0.5f + 0.5f * wave(t, 0.3f + 0.5f * rnd(i), rnd(i + 3)); val x = rnd(i + 50) * 860 - 30; val y = rnd(i + 90) * 380; line(x - 5 * a, y, x + 5 * a, y, 2f, CREAM.fade(a)); line(x, y - 7 * a, x, y + 7 * a, 2f, CREAM.fade(a)) }
            // a shooting star nobody has time for
            if (t in 4.6f..5.3f) { val u = (t - 4.6f) / 0.7f; for (k in 0..5) line(60f + 330 * u - k * 22, 60f + 110 * u - k * 7.3f, 82f + 330 * u - k * 22, 67f + 110 * u - k * 7.3f, 5f - 0.7f * k, CREAM.fade((1 - u) * (1 - k / 6f))) } }
        val up = 1 - ease(my, 330f, 640f); val glowing = up * (0.62f + 0.1f * wave(t, 0.4f)) * (if (dark) shine else 1f)
        plane(0.7f) { glow(590f, my, 350f, if (storm > 0.5f) 0xFFB8421E.toInt() else 0xFF8E7434.toInt(), glowing) }
        plane(0.85f) { sea(496f - tide * 0.75f, t * 0.16f, PINE); glitter(590f, 520f - tide * 0.75f, t, 0xFFFFE9A8.toInt(), glowing * 0.9f, 5) }
        tower(t, dark, storm)
        if (dark) { c.drawColor(0x700A0826); if (t > 17.35f) candle(380f - 3 * mouth(KEEPER), 218f, t) }
        lit(lunar); moon(t, my, shine); lit(if (dark) gloom else light); lampY = my.coerceAtMost(560f)
        bill(t)
        sea(crest, -t * 0.22f - storm * 0.5f * wave(t, 0.2f), if (dark) 0xFF17605F.toInt() else C.TEAL, w = 9f)
        glitter(590f - 40 * shine, crest + 34, t, 0xFFFFE9A8.toInt(), glowing * 0.75f, 7)
        // spray where the tide meets the tower
        if (storm > 0.05f) for (i in 0..2) puffs(170f + 60 * (i - 1), crest + 30, ((t * 0.9f + i * 0.37f) % 1f), 26f * storm, 0xFFE4FFFA.toInt(), 5, 1.3f, i * 7)
        fish(t, crest)
        plane(1.25f) { sea(592f - tide * 0.9f, -t * 0.3f + 0.4f, if (dark) 0xFF0F4748.toInt() else 0xFF0E8278.toInt(), w = 10f) }
        if (storm > 0.05f) for (i in 0..13) { val u = (t * 2.4f + rnd(i)) % 1f; val x = 900f - 1100 * u; val y = 60f + 480 * rnd(i + 20) + 60 * u; line(x, y, x + 70, y - 9, 3f, C.WHITE.fade(0.34f * storm * (1 - abs(2 * u - 1)))) }
        flat(post, 1.6f)
        pop()
        if (!dark) dust(0f, 0f, 800f, 420f, 12, 0xFFFFE08A.toInt(), 0.35f) else fog(0f, 420f, 0xFFFFC04A.toInt(), 0.12f * shine)
    }

    private fun Pen.moonY(t: Float) = mix(790f, 225f, spring(t, 1.6f, 3f)) + 6 * wave(t, 0.3f)

    private fun Pen.moon(t: Float, my: Float, shine: Float) {
        val m = mouth(MOON); val angry = during(t, 8.4f, 13f)
        val near = ease(t, 14.4f, 15.2f) - ease(t, 16.8f, 17.4f)
        val x = 590f - 65 * near + 9 * angry * wave(t, 9f); val y = my + 20 * near; val hot = (angry * 6).toInt() / 6f
        // rays once it owns the lamp
        if (shine > 0f) for (i in 0..11) { val a = i * 0.5236f + t * 0.22f; val r = (430f + 90 * wave(t, 0.5f, i * 0.37f)) * shine; beam(x + cos(a) * 90, y + sin(a) * 90, x + cos(a) * r, y + sin(a) * r, 150f, 0xFFFFD27A.toInt(), 0.5f) }
        at(x, y, -4 * m + 3 * wave(t, 0.25f), flip = true) {
            flap(-116f, 34f, 131f, m, 30f, 5) {
                ball(0f, 0f, 135f, 135f, blend(C.MUSTARD, 0xFFFF7420.toInt(), hot), 9f); puff(-64f, 60f, 110f, 100f, 0xFFB05A10.toInt(), 0.4f)
                ball(-78f, -40f, 20f, 16f, CRATER, 4f); ball(-40f, 92f, 25f, 17f, CRATER, 4f); ball(-94f, 8f, 9f, 8f, CRATER, 4f); ball(52f, 98f, 11f, 8f, CRATER, 4f)
                ball(-74f, -36f, 13f, 9f, 0xFFC87A14.toInt(), 0f); ball(-37f, 95f, 17f, 10f, 0xFFC87A14.toInt(), 0f); puff(46f, 12f, 30f, 18f, C.TOMATO, 0.32f + 0.4f * angry)
                // nose first, so that eyes and monocle sit over it
                blob(C.MUSTARD, 6f, 112f, -18f, 158f, -8f, 164f, 16f, 134f, 26f, 110f, 18f)
                val look = if (t < 6) 0.4f else if (t in 11.2f..13.6f) 0.1f else 0.7f
                val lid = maxOf(blink(t, 1), if (angry > 0.3f) 0.36f else 0.3f)
                eye(12f, -42f, 25f, look, 0.3f, lid, C.MUSTARD); eye(82f, -40f, 25f, look, 0.3f, lid, C.MUSTARD)
                stroke(C.INK, 5f); c.drawCircle(82f, -40f, 34f, p); stroke(C.MUSTARD, 2f); c.drawCircle(82f, -40f, 34f, p); arc(62f, -58f, 70f, -68f, 84f, -68f, 4f, 0xAAFFFFFF.toInt()); arc(114f, -28f, 134f, 60f, 70f, 118f, 3f)
                brow(10f, -80f, 27f, 6 + 20 * angry); brow(84f, -82f, 27f, -6 - 20 * angry)
                // bowler
                blob(C.TOMATO, 6f, -72f, -112f, -62f, -186f, 0f, -212f, 62f, -186f, 72f, -112f)
                box(-68f, -140f, 68f, -118f, C.INK, 4f); box(-106f, -122f, 106f, -106f, C.TOMATO, 6f, 8f)
                if (t > 16.6f) at(0f, -128f, 0f, 0.55f) { lamp(shine) }; arc(-44f, -150f, -40f, -186f, -8f, -198f, 7f, 0x55FFFFFF)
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
        if (shine > 0f) glow(x + 4, y - 150, 210f, 0xFFFFD27A.toInt(), 0.75f * shine)
        if (y < 500) { limb(x - 104, y + 78, hx, hy, mix(230f, 130f, angry), 1f, 22f, C.MUSTARD); hand(hx, hy, 23f, C.MUSTARD, -120f) }
    }

    private fun Pen.candle(x: Float, y: Float, t: Float) {
        val f = 0.85f + 0.15f * wave(t, 7f) * wave(t, 2.3f); glow(x, y - 62, 150f, 0xFFFF9A3D.toInt(), 0.6f * f)
        box(x - 8, y - 46, x + 8, y + 2, CREAM, 4f, 3f); hand(x, y, 12f, PEACH)
        flame(x, y - 48, 1f, t, 1)
    }

    private fun Pen.lamp(on: Float) {
        if (on > 0f) glow(0f, -38f, 120f, 0xFFFFC04A.toInt(), 0.7f * on)
        shining = on > 0f; blob(if (on > 0f) 0xFFFFF6D6.toInt() else C.WHITE, 5f, -18f, -2f, -34f, -34f, 0f, -72f, 34f, -34f, 18f, -2f); shining = false; arc(-12f, -30f, 0f, -52f, 12f, -30f, 4f, C.MUSTARD)
        box(-18f, -4f, 18f, 14f, C.TOMATO, 5f, 4f); for (i in 0..1) line(-16f, 2f + i * 6, 16f, 2f + i * 6, 2f, 0x55140C2A)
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

    private fun Pen.tower(t: Float, dark: Boolean, storm: Float) {
        put(stone)
        ball(190f, 466f, 17f, 19f, if (blink(t, 4) > 0 || dark) NIGHT else C.MUSTARD, 3f); if (blink(t, 4) == 0f && !dark) glow(190f, 466f, 70f, 0xFFFFA82E.toInt(), 0.55f); line(190f, 448f, 190f, 484f, 3f); line(174f, 466f, 206f, 466f, 3f)
        // glass room and cap; the cap is knocked aside when the lamp goes
        val loose = ease(t, 15.4f, 16.5f)
        box(112f, 196f, 226f, 332f, if (dark) 0xFF1B184C.toInt() else 0xFF7A4B8E.toInt(), 5f)
        if (!dark) {
            // the lens turns all night: the beam shortens as it comes round, and for a moment it looks at us
            val a = t * 0.85f + 2.6f; val co = cos(a); val at = sin(a).coerceAtLeast(0f); val face = at * at * at * at
            val lx = 170f + 40 * loose; val ly = 262f - 60 * loose
            glow(lx, ly, 150f + 230 * face, 0xFFFFB13A.toInt(), 0.8f)
            beam(lx, ly, lx + 960 * co, ly - 40 - 30 * co, 130f + 210 * abs(co), 0xFFFFE08A.toInt(), 0.62f * abs(co) + 0.1f)
            at(lx, 306f - 60 * loose, 24 * jolt(t, 15f, 1.5f, 2.4f)) { lamp(1f) }
        }
        arc(124f, 306f, 122f, 240f, 146f, 206f, 5f, 0x40FFFFFF)
        rod(112f, 196f, 112f, 330f, 7f, 0xFF6058B4.toInt()); rod(226f, 196f, 226f, 330f, 7f, 0xFF6058B4.toInt()); if (loose < 0.4f) line(170f, 196f, 170f, 214f, 4f)
        at(100f, 196f, -72 * loose + 8 * jolt(t, 16.4f, 1f, 4f)) { poly(C.TOMATO, 7f, -3f, 0f, 69f, -66f, 141f, 0f); poly(0xFFC9302A.toInt(), 0f, -3f, 0f, 69f, -66f, 44f, 0f); for (i in 0..6) ball(6f + i * 21, 1f, 11f, 7f, if (i % 2 == 0) CREAM else C.TOMATO, 3f); ball(69f, -70f, 9f, 9f, C.MUSTARD, 5f); rod(69f, -78f, 69f, -108f, 4f, C.MUSTARD)
            // the pennant shows which way it blows
            val f = 6 * wave(t, 1.3f) * (1 + storm); blob(C.MUSTARD, 3f, 71f, -108f, 92f, -112f + f, 124f, -100f - f - 8 * storm, 92f, -94f + f, 71f, -92f); pin(0f, 0f, 7f) }
        shade(306f, 331f, 62f, 7f, 0.6f)
        keeper(t)
        put(rail)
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
        val u = (t - 11.4f) / 1.8f; at(500f - u * 160, y + 20 - 520 * u * (1 - u), -50 + 130 * u, flip = true) { ball(0f, 0f, 26f, 15f, C.PINK, 5f); arc(-4f, -10f, 6f, 0f, -4f, 10f, 3f, 0x66B01E30); poly(C.PINK, 5f, -22f, 0f, -44f, -14f, -44f, 14f); eye(12f, -4f, 7f, 0.4f, 0f, 0f, C.PINK) }
    }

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
