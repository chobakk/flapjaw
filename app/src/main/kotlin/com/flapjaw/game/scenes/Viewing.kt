package com.flapjaw.game.scenes

import com.flapjaw.game.ui.C
import kotlin.math.abs

private const val AGENT = 0; private const val BUYER = 1; private const val GHOST = 2
private const val HUNG = 16.6f; private const val SHEET = 0xFFF7FBFF.toInt()

/** An agent shows an old house; the buyer falls in love with the ghost, as a curtain. */
internal object Viewing : Film("viewing", 21500,
    Voice("agent", C.MUSTARD, 600, 2600, 5900, 7800, 14400, 16300),
    Voice("buyer", C.TEAL, 2500, 4300, 10300, 12500, 18800, 20700),
    Voice("ghost", 0xFFC9D8FF.toInt(), 4500, 6300, 8100, 10100, 12600, 14200, 17000, 19000)) {

    /** Moonlight from the window. */
    override val light = Light(400f, 120f, 0xFFDCE4FF.toInt(), 0.14f, 0xFF7A66C8.toInt(), 0.5f, 0xFFD8E6FF.toInt(), 0xFF0E0628.toInt(), 0.85f)
    private val morning = Light(400f, 120f, 0xFFFFE6A0.toInt(), 0.24f, 0xFFC890C0.toInt(), 0.36f, 0xFFFFF2C0.toInt(), 0xFF2A1038.toInt(), 0.55f)

    private val room = Flat(-90f, -90f, 890f, 700f, 1f, solid = true) {
        tint(0f, -60f, 0f, 470f, 0xFF4A3A8E.toInt(), 0xFF7E66C0.toInt(), 0xFF9C86DC.toInt()); box(-90f, -90f, 890f, 480f, 0xFF9C86DC.toInt(), 0f)
        tint(0f, -60f, 0f, 470f, 0xFF3E307E.toInt(), 0xFF6C56B2.toInt(), 0xFF8D76D0.toInt()); for (i in 0..9) box(-50f + i * 100, -90f, -4f + i * 100, 470f, 0xFF8D76D0.toInt(), 0f); plain()
        for (i in 0..9) for (k in 0..5) at(23f + i * 100 - 50, 10f + k * 80 + i % 2 * 40, 0f, 0.8f) { val q = 0x3CE0D0FF; blob(q, 0f, 0f, -26f, 9f, -8f, 0f, 6f, -9f, -8f); blob(q, 0f, -4f, 8f, -20f, -4f, -22f, 12f, -8f, 16f); blob(q, 0f, 4f, 8f, 20f, -4f, 22f, 12f, 8f, 16f); ball(0f, 20f, 3f, 3f, q, 0f) }
        // where pictures used to hang, and a wall that needs an agent's words
        box(40f, 236f, 96f, 306f, 0x24FFFFFF, 0f); for (k in 0..1) { val x = 560f + 176 * k; val y = 40f + 210 * k; line(x, y, x + 12, y + 26, 3f, 0x66180C38); line(x + 12, y + 26, x + 2, y + 50, 3f, 0x66180C38); line(x + 12, y + 26, x + 30, y + 40, 2.5f, 0x66180C38) }
        tint(292f, 92f, 508f, 348f, 0xFFF0A860.toInt(), WOOD, 0xFF8A4A24.toInt()); box(286f, 86f, 514f, 354f, WOOD, 9f, 4f); plain(); box(304f, 104f, 496f, 336f, 0xFF120A2C.toInt(), 0f); tint(0f, 340f, 0f, 366f, 0xFFF0B070.toInt(), 0xFF9A5426.toInt()); box(274f, 342f, 526f, 364f, WOOD, 8f, 4f); plain()
        rod(268f, 72f, 532f, 72f, 13f, C.MUSTARD); ball(262f, 72f, 13f, 13f, C.MUSTARD, 5f); ball(538f, 72f, 13f, 13f, C.MUSTARD, 5f); for (x in floatArrayOf(300f, 500f)) box(x - 5, 60f, x + 5, 84f, 0xFFB06A1C.toInt(), 4f, 2f)
        for (i in 0..5) line(890f, -60f, 650f + i * 40, 10f + i * i * 9f, 2f, 0x99FFFFFF.toInt()); for (i in 1..5) for (k in 0..4) { val q = i / 6f; val x0 = mix(890f, 650f + k * 40, q); val y0 = mix(-60f, 10f + k * k * 9f, q); val x1 = mix(890f, 690f + k * 40, q); val y1 = mix(-60f, 10f + (k + 1) * (k + 1) * 9f, q); arc(x0, y0, (x0 + x1) / 2 + 6, (y0 + y1) / 2 - 8, x1, y1, 2f, 0x88FFFFFF.toInt()) }
        // brass arm for the candle
        ball(616f, 214f, 15f, 20f, C.MUSTARD, 6f); arc(616f, 222f, 616f, 244f, 596f, 232f, 7f, C.MUSTARD); box(582f, 218f, 610f, 227f, C.MUSTARD, 5f, 4f); box(589f, 186f, 603f, 219f, CREAM, 4f, 3f)
        tint(0f, 470f, 0f, 640f, 0xFF7A4530.toInt(), 0xFFC47A44.toInt(), 0xFF8E5230.toInt()); box(-90f, 470f, 900f, 720f, WOOD, 0f); plain()
        for (i in 0..4) line(-90f, 502f + i * i * 6f + i * 18, 900f, 502f + i * i * 6f + i * 18, 3f, 0x77301020); for (i in 0..14) { val r = i % 5; val y = 484f + r * r * 6f + r * 18; val x = -60f + i * 67 + 30 * rnd(i); line(x, y, x - 4, y + 18 + r * 8, 3f, 0x66301020) }
        tint(0f, 446f, 0f, 484f, 0xFFF4EEFF.toInt(), 0xFFA89ACC.toInt()); box(-90f, 448f, 900f, 484f, C.WHITE, 7f); plain(); line(-90f, 458f, 900f, 458f, 3f, 0x33403070)
        ball(410f, 566f, 250f, 34f, 0xFF8E2440.toInt(), 6f); ball(410f, 565f, 222f, 27f, 0xFFB8405A.toInt(), 0f); for (i in 0..15) { val a = i * 0.3927f; at(410f + 236 * kotlin.math.cos(a), 565.5f + 30 * kotlin.math.sin(a), 0f, 0.6f) { ball(0f, 0f, 8f, 5f, C.MUSTARD, 0f) } }
    }
    private val night = Flat(300f, 100f, 500f, 340f, 1.2f, solid = true) {
        tint(0f, 100f, 0f, 340f, 0xFF15123E.toInt(), 0xFF35337E.toInt(), 0xFF6A66B8.toInt()); box(300f, 100f, 500f, 340f, NIGHT, 0f); plain()
        for (i in 0..22) ball(305f + 190 * rnd(i), 105f + 140 * rnd(i + 40), 0.8f + 1.4f * rnd(i + 3), 0.8f + 1.4f * rnd(i + 3), CREAM, 0f); puff(450f, 160f, 70f, 70f, 0xFFFFF0C0.toInt(), 0.7f); ball(450f, 160f, 25f, 25f, CREAM, 3f); ball(442f, 153f, 5f, 4f, 0xFFE8D09A.toInt(), 0f); ball(457f, 168f, 4f, 3f, 0xFFE8D09A.toInt(), 0f)
        blob(0xFF2C2660.toInt(), 0f, 280f, 360f, 300f, 296f, 380f, 276f, 450f, 300f, 520f, 280f, 520f, 360f)
        val q = 0xFF120C2C.toInt(); poly(q, 0f, 318f, 340f, 330f, 250f, 336f, 180f, 342f, 250f, 356f, 340f); line(337f, 250f, 312f, 210f, 5f, q); line(320f, 223f, 306f, 222f, 3f, q); line(338f, 230f, 364f, 196f, 5f, q); line(354f, 209f, 372f, 210f, 3f, q); line(360f, 201f, 358f, 184f, 3f, q)
    }
    private val dawnSky = Flat(300f, 100f, 500f, 340f, 1.2f, solid = true) {
        tint(0f, 100f, 0f, 340f, 0xFFF59AB0.toInt(), 0xFFFFC766.toInt(), 0xFFFFF0B0.toInt()); box(300f, 100f, 500f, 340f, C.WHITE, 0f); plain(); cloud(350f, 150f, 0.5f, 0xFFFFE0D0.toInt(), 4f); cloud(460f, 186f, 0.4f, 0xFFFFD0C0.toInt(), 4f)
    }

    override fun Pen.play(t: Float) {
        val dawn = ease(t, 17.8f, 19.4f); val scare = during(t, 8f, 10.2f, 0.3f); val flash = t in 8.1f..8.25f || t in 8.4f..8.5f
        if (dawn > 0.4f) lit(morning)
        push()
        val shy = during(t, 4.2f, 7.8f, 0.8f); val love = during(t, 10.6f, 13.4f, 0.8f); val final = ease(t, 17.2f, 20f)
        // sneaks after the ghost, jumps with the scare, and settles on the new curtain
        camera(400f - 34 * shy + 26 * love + 5 * scare * wave(t, 11f), 300f + 4 * scare * wave(t, 14f) + 12 * jolt(t, HUNG, 0.5f) - 16 * final, 1.04f + 0.07f * shy + 0.12f * scare + 0.06f * love + 0.06f * final, -2.2f * scare)
        room(t, dawn, scare, flash)
        if (dawn > 0f) { glow(400f, 230f, 620f, 0xFF9A5A28.toInt(), 0.75f * dawn, 480f) }; if (scare > 0f) c.drawColor(0xFF04122A.toInt().fade(0.62f * scare))
        ghostly(t) { shade(150f + 62 * during(t, 5.4f, 8.1f, 0.4f), 584f, 66f, 11f, 0.6f); shade(650f - 90 * during(t, 10.6f, HUNG, 0.6f), 586f, 100f, 13f, 0.6f); agent(t); buyer(t) }
        // the light the window lets in, on everything in its way
        beam(420f, 90f, 250f, 640f, 420f, 0xFFA8B8FF.toInt(), 0.42f * (1 - dawn) * (1 - 0.5f * scare)); if (dawn > 0f) { beam(400f, 200f, 300f, 760f, 760f, 0xFFFFB850.toInt(), 0.34f * dawn) }
        dust(150f, 120f, 620f, 580f, 24, if (dawn > 0.4f) 0xFFFFE8B0.toInt() else 0xFFD0D8FF.toInt(), 0.55f)
        if (t > 19.6f) { val u = ((t - 19.6f) / 0.6f).coerceAtMost(1f); val x = mix(246f, 522f, u); val y = mix(330f, 346f + 10 * wave(t, 2.6f), u) - 420 * u * (1 - u); glow(x, y + 20, 70f, 0xFFFFC04A.toInt(), 0.5f); keys(x, y, 560 * u + 14 * (if (u < 1f) 0f else wave(t, 2.6f))) }
        pop()
        if (flash) c.drawColor(0x55E8F0FF)
    }

    private fun Pen.room(t: Float, dawn: Float, scare: Float, flash: Boolean) {
        flat(room, 0.9f)
        plane(0.9f) {
            push(); c.clipRect(306f, 106f, 494f, 334f)
            if (dawn > 0f) { put(dawnSky); glow(400f, 330f - 90 * ease(t, 18.2f, 20f), 150f, 0xFFFFB04A.toInt(), 0.8f); ball(400f, 330f - 90 * ease(t, 18.2f, 20f), 48f, 48f, C.TOMATO, 5f) }
            if (dawn < 1f) { put(night, 1 - dawn); if (flash) { c.drawColor(0xCCEFF4FF.toInt()); line(430f, 100f, 416f, 160f, 6f, C.WHITE); line(416f, 160f, 438f, 176f, 6f, C.WHITE); line(438f, 176f, 420f, 250f, 5f, C.WHITE) } }
            pop()
            rod(400f, 106f, 400f, 334f, 9f, WOOD); rod(306f, 220f, 494f, 220f, 9f, WOOD); arc(318f, 200f, 324f, 128f, 372f, 116f, 5f, 0x2EFFFFFF)
            // the candle goes blue with fright
            if (scare > 0.4f) at(596f, 187f) { glow(0f, -12f, 90f, 0xFF3AB8FF.toInt(), 0.8f); shining = true; blob(0xFF4AC8FF.toInt(), 0f, 3 * wave(t, 5f), -44f, 9f, -12f, 0f, 0f, -9f, -12f); shining = false } else { glow(596f, 174f, 170f, 0xFFB8601A.toInt(), 0.6f * (1 - 0.6f * dawn)); flame(596f, 187f, 1f, t, 3, -9 * during(t, 7.7f, 8.4f, 0.2f)) }
            // crooked ancestor
            at(150f, 130f, 9f + 5 * wave(t, 0.3f) + 10 * jolt(t, 8.1f, 2f, 3f)) { box(-54f, -64f, 54f, 64f, C.MUSTARD, 9f, 4f); box(-44f, -54f, 44f, 54f, 0xFFB06A1C.toInt(), 0f, 3f); box(-36f, -46f, 36f, 46f, PINE, 0f); puff(0f, -10f, 34f, 40f, 0xFF3AA890.toInt(), 0.6f); blob(C.INK, 3f, -28f, 46f, -14f, 16f, 12f, 16f, 28f, 46f); blob(PEACH, 4f, -16f, -6f, 0f, -30f, 16f, -6f, 0f, 16f); val lx = if (t < 8f) wave(t, 0.2f) else 0.9f; ball(-6f, -8f, 5f, 5f, C.WHITE, 0f); ball(7f, -8f, 5f, 5f, C.WHITE, 0f); ball(-6f + 2 * lx, -8f, 3f, 3f, C.INK, 0f); ball(7f + 2 * lx, -8f, 3f, 3f, C.INK, 0f); arc(-9f, 4f, 0f, 0f, 9f, 4f, 3f, 0xFF5A2A18.toInt()) }
            // a spider with nothing better to do
            val y = 60f + 26 * wave(t, 0.11f) - 60 * scare; line(742f, -40f, 742f, y, 1.5f, 0x99FFFFFF.toInt()); for (k in 0..2) { arc(742f, y, 730f, y - 10 + 6 * k, 726f, y + 5 + 5 * k, 2f); arc(742f, y, 754f, y - 10 + 6 * k, 758f, y + 5 + 5 * k, 2f) }; ball(742f, y, 7f, 8f, 0xFF2A1838.toInt(), 3f)
        }
    }

    private fun Pen.keys(x: Float, y: Float, deg: Float) = at(x, y, deg) {
        for (i in 0..1) at(0f, 0f, i * 30f - 15) { rod(0f, 10f, 0f, 46f, 8f, C.MUSTARD); line(0f, 44f, 10f, 44f, 6f, C.MUSTARD); line(0f, 36f, 8f, 36f, 5f, C.MUSTARD) }; stroke(0xFF8A4A14.toInt(), 10f); c.drawCircle(1f, 2f, 11f, p); stroke(C.MUSTARD, 6f); c.drawCircle(0f, 0f, 11f, p)
    }

    private fun Pen.agent(t: Float) {
        val m = mouth(AGENT); val show = during(t, 0.5f, 2.7f); val hide = during(t, 5.4f, 8.1f, 0.4f); val scared = during(t, 4.9f, 5.6f, 0.2f) + during(t, 8.2f, 12.4f); val deal = ease(t, 14.2f, 14.8f)
        val step = 62 * hide - 34 * during(t, 8.3f, 13.8f, 0.5f); val away = during(t, 4.7f, 5.6f, 0.15f)
        at(140f + step, 580f - 5 * abs(wave(t, 1.4f)) * (show + deal), 3 * wave(t, 0.4f) - 5 * scared, 1f, flip = away > 0.5f) {
            limb(-16f, -112f, -20f, -4f, 110f, 1f, 24f, C.MUSTARD); limb(18f, -112f, 24f, -4f, 110f, -1f, 24f, C.MUSTARD)
            blob(C.INK, 3f, -42f, 4f, -30f, -14f, -8f, -12f, -4f, 4f); blob(C.INK, 3f, 12f, 4f, 14f, -14f, 38f, -14f, 58f, 4f)
            blob(C.MUSTARD, 6f, -42f, -258f, 0f, -266f, 44f, -258f, 44f, -110f, 0f, -98f, -44f, -110f)
            poly(C.WHITE, 4f, -10f, -260f, 26f, -260f, 10f, -186f); poly(C.TOMATO, 4f, 4f, -256f, 16f, -256f, 20f, -204f, 10f, -190f, 0f, -204f); line(10f, -186f, 10f, -108f, 4f); for (k in 0..3) line(-30f + 20 * k, -240f + 6 * k, -32f + 21 * k, -112f, 2f, 0x33703A08)
            box(-34f, -206f, -14f, -200f, C.WHITE, 3f)
            var ax = -58f; var ay = -140f; var bx = 66f; var by = -146f
            bx = mix(bx, 112f, show); by = mix(by, -266f + 26 * wave(t, 0.7f), show); ax = mix(ax, -78f, hide); ay = mix(ay, -276f + 10 * wave(t, 3f), hide); bx = mix(bx, 84f, hide); by = mix(by, -290f + 10 * wave(t, 3f, 0.4f), hide)
            ax = mix(ax, -20f, scared.coerceAtMost(1f)); ay = mix(ay, -236f, scared.coerceAtMost(1f)); bx = mix(bx, 104f, deal); by = mix(by, -218f - 60 * during(t, 19.4f, 20f, 0.2f), deal)
            limb(-38f, -244f, ax, ay, 116f, if (hide > 0.5f) -1f else 1f, 20f, C.MUSTARD); hand(ax, ay, 13f, TAN)
            at(4f, -270f, -4 * m + 3 * scared * wave(t, 9f)) {
                flap(-34f, 2f, 60f, m, 40f, 5) {
                    // more chin than face
                    blob(TAN, 6f, -34f, -10f, -30f, -58f, 4f, -70f, 38f, -52f, 44f, -14f, 62f, 6f, 74f, 40f, 52f, 60f, 14f, 40f, -26f, 22f)
                    blob(TAN, 5f, 36f, -34f, 66f, -22f, 40f, -12f); ball(-22f, -12f, 8f, 11f, TAN, 4f); arc(58f, 34f, 62f, 42f, 58f, 50f, 4f)
                    puff(16f, -12f, 16f, 10f, C.TOMATO, 0.4f)
                    val r = 11f + 7 * scared; val lx = if (t in 6f..8f) 0.8f * wave(t, 1f) else 0.8f
                    eye(8f, -34f, r, lx, 0f, maxOf(blink(t, 2), 0.3f * (1 - scared.coerceAtMost(1f))), TAN); eye(32f, -36f, r, lx, 0f, maxOf(blink(t, 2), 0.3f * (1 - scared.coerceAtMost(1f))), TAN)
                    brow(8f, -52f - 9 * scared, 10f, -14f, 6f); brow(34f, -54f - 9 * scared, 10f, 4f, 6f)
                    val q = 16 * scared; blob(C.INK, 4f, -40f, -20f, -46f - q, -62f - q, -10f, -92f - q, 40f, -84f - q, 62f, -66f - q * 0.5f, 30f, -58f, -14f, -52f, -28f, -20f)
                    mark(AGENT, 6f, -98f)
                }
            }
            limb(40f, -244f, bx, by, 110f, if (show + deal + hide > 0.5f) 1f else -1f, 20f, C.MUSTARD); hand(bx, by, 13f, TAN)
            if (deal > 0.4f) at(bx + 6, by, 8f) { box(-22f, -34f, 26f, 26f, C.WHITE, 4f); for (i in 0..2) line(-12f, -22f + i * 11, 14f, -22f + i * 11, 3f); arc(-12f, 16f, 0f, 4f, 14f, 16f, 4f, C.TOMATO) }
        }
    }

    private fun Pen.buyer(t: Float) {
        val m = mouth(BUYER); val gasp = during(t, 8.2f, 10.2f, 0.2f); val love = ease(t, 10.2f, 10.7f); val tape = during(t, 10.9f, 13.4f, 0.4f); val yank = during(t, 13.8f, HUNG, 0.4f); val away = t in 4.3f..7.9f; val done = ease(t, 17f, 17.6f)
        val x = 650f - 90 * during(t, 10.6f, HUNG, 0.6f) - 10 * done
        at(x, 582f - 10 * love * abs(wave(t, 1.8f)) * (1 - tape) * (1 - yank), 2 * wave(t, 0.3f) + 6 * yank * wave(t, 2.2f), 1f, flip = !away) {
            limb(-24f, -46f, -28f, -2f, 44f, 1f, 26f, C.PINK); limb(26f, -46f, 32f, -2f, 44f, -1f, 26f, C.PINK); blob(C.INK, 3f, -54f, 4f, -40f, -14f, -12f, 4f); blob(C.INK, 3f, 14f, 4f, 24f, -14f, 60f, 4f)
            blob(C.TEAL, 6f, -58f, -226f, 0f, -240f, 54f, -226f, 88f, -140f, 98f, -40f, 0f, -26f, -100f, -40f, -90f, -140f)
            for (i in 0..11) ball(-70f + (i * 53 % 148), -200f + (i * 37 % 150), 8f, 8f, C.MUSTARD, 2f); for (k in 0..2) arc(-58f + k * 52, -44f, -40f + k * 46, -110f, -28f + k * 30, -200f, 5f, 0x330A4A48); arc(-88f, -46f, 0f, -34f, 88f, -48f, 5f, 0x66FFF0B0)
            var ax = -96f; var ay = -96f; var bx = 92f; var by = -104f
            val clasp = during(t, 2.4f, 4.4f) + during(t, 10.2f, 11f) + done; ax = mix(ax, 34f, clasp.coerceAtMost(1f)); ay = mix(ay, -190f, clasp.coerceAtMost(1f)); bx = mix(bx, 46f, clasp.coerceAtMost(1f)); by = mix(by, -196f, clasp.coerceAtMost(1f))
            bx = mix(bx, 128f, tape); by = mix(by, -330f, tape); ax = mix(ax, 118f, tape); ay = mix(ay, -60f, tape)
            bx = mix(bx, 110f, yank); by = mix(by, -230f + 60 * wave(t, 2.2f), yank); ax = mix(ax, 104f, yank); ay = mix(ay, -190f + 60 * wave(t, 2.2f), yank)
            val hang = during(t, 16.3f, 17.1f, 0.2f); bx = mix(bx, 130f, hang); by = mix(by, -390f, hang)
            val catch = ease(t, 19.6f, 20f); bx = mix(bx, 118f, catch); by = mix(by, -236f + 10 * catch * wave(t, 2.6f), catch)
            limb(56f, -206f, bx, by, 112f, -1f, 28f, C.TEAL); hand(bx, by, 14f, COCOA)
            at(4f, -240f, -5 * m - 9 * gasp) {
                flap(-50f, 0f, 58f, m, 40f, 4) {
                    // hair blown straight back by the scream
                    blob(C.TOMATO, 6f, -30f, 10f, -74f - 60 * gasp, 6f - 30 * gasp, -76f - 70 * gasp, -60f, -30f - 50 * gasp, -106f, 30f - 20 * gasp, -100f, 56f, -60f, 20f, -40f)
                    blob(COCOA, 6f, -50f, -14f, -34f, -62f, 16f, -74f, 52f, -44f, 60f, 0f, 44f, 28f, 0f, 36f, -40f, 22f)
                    ball(60f, -22f, 14f, 12f, COCOA, 5f); puff(-14f, -14f, 21f, 14f, C.TOMATO, 0.7f); puff(26f, -12f, 15f, 10f, C.TOMATO, 0.4f)
                    if (love > 0.5f && t < 13.8f && gasp < 0.3f || done > 0.5f) { heartEye(4f, t); heartEye(36f, t) }
                    else { val r = 12f + 6 * gasp; eye(4f, -36f, r, 0.6f, if (away) -0.7f else 0f, blink(t, 5), COCOA); eye(36f, -36f, r, 0.6f, if (away) -0.7f else 0f, blink(t, 5), COCOA) }
                    stroke(C.INK, 5f); c.drawCircle(4f, -36f, 19f, p); c.drawCircle(38f, -36f, 19f, p); arc(-14f, -38f, -26f, -42f, -40f, -36f, 4f)
                    mark(BUYER, 0f, -108f)
                }
                ball(-34f, 24f, 9f, 9f, C.MUSTARD, 4f)
            }
            if (tape > 0.3f) { line(bx + 4, by + 5, bx + 4, by + (ay - by) * tape, 13f, 0x55100820); line(bx, by, bx, by + (ay - by) * tape, 12f, C.MUSTARD); for (i in 1..9) line(bx - 4, by + (ay - by) * tape * i / 10, bx + 1, by + (ay - by) * tape * i / 10, 3f) }
            limb(-60f, -206f, ax, ay, 124f, 1f, 28f, C.TEAL); hand(ax, ay, 14f, COCOA)
            if (clasp < 0.4f && tape + yank < 0.2f) at(ax, ay) { arc(-10f, 2f, 0f, 24f, 10f, 2f, 4f); box(-28f, 18f, 28f, 60f, C.PINK, 5f, 8f); ball(0f, 34f, 6f, 6f, C.MUSTARD, 3f) }
        }
    }
    private fun Pen.heartEye(x: Float, t: Float) = at(x, -36f, 0f, 0.62f + 0.08f * wave(t, 1.6f)) { blob(C.PINK, 5f, 0f, 24f, -26f, -4f, -15f, -24f, 0f, -12f, 15f, -24f, 26f, -4f) }

    /** Puts the ghost behind or in front of the people, as the moment needs. */
    private inline fun Pen.ghostly(t: Float, people: () -> Unit) {
        val behind = t < 8f || t > 10.6f
        if (behind) ghost(t); people(); if (!behind) ghost(t)
    }

    private fun Pen.ghost(t: Float) {
        if (t < 3.4f) return
        val m = mouth(GHOST)
        if (t > HUNG) return curtain(t, m)
        val rise = ease(t, 3.5f, 4.6f); val scare = during(t, 7.9f, 10.3f, 0.3f); val puzzled = ease(t, 10.4f, 10.9f); val held = ease(t, 13.8f, 14.2f); val hang = ease(t, 16.3f, HUNG)
        val x = mix(270f, 372f, ease(t, 7.9f, 8.3f)) + 26 * held * wave(t, 2.2f); val y = mix(720f, 520f, rise) + 9 * wave(t, 0.5f) - 14 * puzzled - 70 * hang
        val s = 1f + 0.42f * scare
        glow(x, y - 160, 230f + 170 * scare, if (scare > 0.4f) 0xFF2AB0A0.toInt() else 0xFF5A78E0.toInt(), 0.4f + 0.4f * scare)
        at(x, y, 5 * wave(t, 0.35f) + held * 24 * wave(t, 2.2f, 0.1f), s * (1 - 0.1f * held), s * (1 + 0.12f * held * wave(t, 4.4f))) {
            val up = maxOf(during(t, 4.4f, 6.4f), scare); val flapY = 8 * wave(t, 1f)
            flap(-62f, -160f, 66f, m, 40f + 8 * scare, 4, scare > 0.5f) {
                blob(SHEET, 7f, -66f, -200f, -40f, -268f, 14f, -284f, 60f, -250f, 72f, -180f, 78f, -80f, 90f, -6f + flapY, 60f, -26f, 38f, 0f - flapY, 8f, -26f, -20f, 4f + flapY, -46f, -24f, -84f, 2f - flapY, -74f, -90f)
                for (k in 0..3) { val q = flapY * (if (k % 2 == 0) 0.6f else -0.6f); blob(0x4A8FA4F0, 0f, -46f + k * 36, -130f, -40f + k * 38 + q, -70f, -34f + k * 38 + q, -22f, -50f + k * 38 + q, -24f, -52f + k * 37 + q, -76f) }; puff(-42f, -190f, 20f, 13f, 0xFFFF9EC0.toInt(), 0.6f * (1 - scare)); puff(48f, -190f, 20f, 13f, 0xFFFF9EC0.toInt(), 0.6f * (1 - scare))
                val r = 19f + 4 * scare; val lid = if (scare > 0.4f) 0f else if (puzzled > 0.5f) maxOf(0.34f, blink(t, 1)) else blink(t, 1)
                for (k in 0..1) { val ex = -10f + k * 42; ball(ex, -212f, r, r * 1.2f, C.INK, 0f); val lx = if (puzzled > 0.5f) 0.6f else 0.3f; ball(ex + 6 * lx, -212f, r * 0.42f, r * 0.42f, if (scare > 0.4f) C.TOMATO else C.WHITE, 0f); if (lid > 0.2f) { box(ex - r - 2, -238f, ex + r + 2, -238f + 52 * lid, SHEET, 0f); line(ex - r, -238f + 52 * lid, ex + r, -238f + 52 * lid, 5f) } }
                brow(-12f, -246f, 17f, 24 * scare - 16 * puzzled, 7f); brow(34f, -248f, 16f, -24 * scare + 4 * puzzled, 7f)
                mark(GHOST, 8f, -298f)
            }
            val ax = mix(-104f, -132f, up); val ay = mix(-90f, -246f + 14 * wave(t, 3f), up); val bx = mix(108f, 138f, up); val by = mix(-96f, -240f + 14 * wave(t, 3f, 0.5f), up)
            limb(-62f, -140f, ax, ay, 84f, 1f, 26f, SHEET); limb(66f, -140f, bx, by, 84f, -1f, 26f, SHEET)
            for (k in -1..1) { limb(ax, ay, ax - 6 + k * 13, ay - 24 * (if (up > 0.5f) 1 else -1), 10f, 0f, 9f, SHEET, 7f); limb(bx, by, bx + 6 + k * 13, by - 24 * (if (up > 0.5f) 1 else -1), 10f, 0f, 9f, SHEET, 7f) }
        }
    }

    /** Clipped to the rail, tied back with a ribbon, furious. */
    private fun Pen.curtain(t: Float, m: Float) {
        val drop = spring(t, HUNG, HUNG + 0.5f); val s = 6 * wave(t, 0.5f) + 10 * jolt(t, HUNG, 1.4f, 2f)
        at(400f, 78f, 0f, 1f, 0.5f + 0.5f * drop) {
            flap(-112f, 168f, 116f, m, 24f, 5) {
                blob(SHEET, 7f, -124f, 2f, -62f, 12f, 0f, 2f, 62f, 12f, 124f, 2f, 118f, 90f, 116f, 168f, 104f, 214f, 130f + s, 300f, 88f + s, 286f, 44f + s, 304f, 0f + s, 286f, -44f + s, 304f, -88f + s, 286f, -128f + s, 300f, -104f, 214f, -112f, 168f)
                // pleats and the buyer's taste in prints
                for (k in -2..2) { arc(k * 46f - 10, 8f, k * 42f - 8, 120f, k * 40f - 8, 210f, 8f, 0x448FA4F0); arc(k * 50f + 10, 222f, k * 50f + 14 + s * 0.5f, 260f, k * 50f + 10 + s, 292f, 8f, 0x448FA4F0) }
                if (t > 17.8f) for (i in 0..7) { val fx = -88f + i % 4 * 58; val fy = if (i < 4) 34f + 10 * (i % 2) else 262f - 10 * (i % 2); val k = spring(t, 17.8f + i * 0.09f, 18f + i * 0.09f); at(fx, fy, 0f, k + 0.01f) { flower(0f, 0f, 1f, C.PINK) } }
                val lx = if (t > 19.2f) 0f else 0.7f * wave(t, 0.4f)
                for (k in 0..1) { val ex = -34f + k * 68; ball(ex, 110f, 23f, 27f, C.INK, 0f); ball(ex + 7 * lx, 116f, 9f, 9f, C.WHITE, 0f); box(ex - 25, 80f, ex + 25, 102f, SHEET, 0f); line(ex - 25, 102f, ex + 25, 102f, 6f) }
                brow(-36f, 78f, 26f, 14f, 8f); brow(36f, 78f, 26f, -14f, 8f)
                mark(GHOST, 0f, -6f)
            }
            for (i in 0..5) { val rx = -118f + i * 47.2f; stroke(0x66100820, 7f); c.drawCircle(rx + 2, 2f, 11f, p); stroke(C.TOMATO, 6f); c.drawCircle(rx, -2f, 11f, p) }
            if (t > 17.3f) { box(-110f, 204f, 110f, 222f, C.TOMATO, 5f, 6f); poly(C.TOMATO, 5f, 104f, 212f, 142f, 192f, 142f, 234f); poly(C.TOMATO, 5f, 104f, 212f, 72f, 194f, 72f, 232f); ball(106f, 213f, 9f, 9f, C.TOMATO, 4f) }
        }
    }

    override fun Band.score() {
        // haunted waltz on a harpsichord, G minor
        val b = 60f / 156; val r = intArrayOf(43, 43, 38, 38, 36, 43, 38, 43); val h = arrayOf(intArrayOf(58, 62), intArrayOf(58, 62), intArrayOf(57, 60), intArrayOf(57, 60), intArrayOf(55, 60), intArrayOf(58, 62), intArrayOf(54, 60), intArrayOf(58, 62))
        for (bar in 0..17) { val at = bar * 3 * b; note(at, r[bar % 8] + 0f, b * 2, 0.4f, Inst.HARPSI); for (k in 1..2) chord(at + k * b, b * 0.6f, 0.13f, Inst.HARPSI, *h[bar % 8]) }
        tune(0f, b, 0.24f, Inst.HARPSI, 74, 70, 67, 79, -1, 78, 74, 72, 69, 78, -1, 75, 75, 72, 67, 74, 70, 67, 69, 66, 62, 67, -1, -1)
        dip(7.8f, 10.6f)
        sweep(3.4f, 1.2f, 260f, 520f, 0.3f, Inst.WAIL, 0.8f, 6f); sweep(4.6f, 1.6f, 520f, 390f, 0.16f, Inst.WAIL, 1.2f, 5f); boing(4.9f, 0.35f, 260f, 0.4f); for (i in 0..4) block(5.4f + i * 0.13f, 72f, 0.3f)
        // the big scare
        hiss(7.9f, 2.3f, 300f, 900f, 1f, 0.4f, true); crash(8.1f, 1.2f); chord(8.1f, 1.8f, 0.22f, Inst.ORGAN, 43, 49, 55, 61, 67); sweep(8.1f, 2f, 700f, 980f, 0.2f, Inst.WAIL, 1.5f, 7f)
        // love theme for a pair of hands clapped together
        tune(10.6f, b, 0.28f, Inst.VIBES, 79, 82, 86, 87, -1, 86, 84, 81, 78, 82); hiss(11f, 0.35f, 2500f, 5000f, 0.4f, 0.4f); for (i in 0..5) hat(11.4f + i * 0.2f, 0.2f)
        for (i in 0..5) hiss(13.9f + i * 0.41f, 0.32f, 500f, 1700f, 0.6f, 0.1f, true); for (i in 0..5) block(16.35f + i * 0.06f, 88f + i, 0.35f); sweep(HUNG, 0.4f, 700f, 200f, 0.3f, Inst.WAIL); boing(HUNG, 0.4f, 150f, 0.8f)
        val n = HUNG + 0.6f; for (bar in 0..3) { note(n + bar * 3 * b, floatArrayOf(43f, 48f, 38f, 43f)[bar], b * 2, 0.4f, Inst.HARPSI); for (k in 1..2) chord(n + (bar * 3 + k) * b, b * 0.6f, 0.13f, Inst.HARPSI, 59, 62) }; tune(n, b, 0.26f, Inst.VIBES, 79, 83, 86, 88, -1, 84, 81, 78, 74, 79, -1, -1)
        for (i in 0..7) pop(17.8f + i * 0.09f, 0.4f, 500f + i * 40); for (i in 0..5) ding(20.15f + i * 0.13f, 98f + i % 2 * 3, 0.13f)
    }
}
