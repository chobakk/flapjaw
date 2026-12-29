package com.flapjaw.game.scenes

import com.flapjaw.game.ui.C
import kotlin.math.abs

private const val PHOTOGRAPHER = 0; private const val GRANNY = 1; private const val UNCLE = 2; private const val BABY = 3
private const val SCALES = 0xFF8CCB4A.toInt()
private const val SHOT1 = 4.3f; private const val SHOT2 = 11.3f; private const val SHOT3 = 19.1f

/** A photographer wants one nice picture of a granny, a crocodile uncle and a giant baby. */
internal object Portrait : Film("portrait", 23000,
    Voice("photographer", C.TEAL, 600, 2400, 8300, 10000, 16500, 19000),
    Voice("granny", C.LILAC, 2300, 3900, 12800, 14600, 17800, 19000),
    Voice("uncle", C.LIME, 6900, 8500, 10000, 11300, 15300, 16700, 17800, 19000),
    Voice("baby", C.PINK, 5800, 7600, 14300, 15700, 17800, 19000)) {

    private val cry = floatArrayOf(0f, 0f, 0f, 1f); private val sneeze = floatArrayOf(0f, 0.25f, 1f, 0.5f); private val finale = floatArrayOf(1f, 0.3f, 0.3f, 0.3f)

    /** A big white umbrella throws the lamp back at the family from the left. */
    override val light = Light(70f, 60f, 0xFFFFE8B8.toInt(), 0.2f, 0xFF7A70C8.toInt(), 0.22f, 0xFFFFF6DC.toInt(), 0xFF120A30.toInt(), 0.62f)
    /** The little lamp over a picture on a wall at night. */
    private val gallery = Light(400f, -60f, 0xFFFFDC90.toInt(), 0.26f, 0xFF5A4AA8.toInt(), 0.5f, 0xFFFFEDC0.toInt(), 0xFF0C0626.toInt(), 0.85f)

    private val room = Flat(-90f, -70f, 890f, 720f, 1f, solid = true) { studioWall() }
    private val set = Flat(-90f, -70f, 890f, 720f, 1f, solid = true) { studioWall(); fog(520f, 500f, light.drop, 0.3f, 330f, 800f); fog(60f, 40f, light.drop, 0.2f, 330f, 800f); hanging() }
    private fun Pen.studioWall() {
        tint(-90f, 0f, 890f, 300f, 0xFF8CDCCB.toInt(), 0xFF6CC2B4.toInt(), 0xFF3C8E92.toInt()); box(-90f, -90f, 890f, 520f, 0xFF7ACFC0.toInt(), 0f); plain(); gleam = 0.25f
        for (i in 0..13) box(-90f + i * 72, -90f, -62f + i * 72, 420f, 0x14FFFFFF, 0f)
        tint(0f, 418f, 0f, 494f, 0xFF9FE0D0.toInt(), 0xFF4FA59C.toInt()); box(-100f, 418f, 900f, 500f, 0xFF7ACFC0.toInt(), 5f); plain(); box(-100f, 410f, 900f, 424f, 0xFFA8E8D8.toInt(), 5f)
        // earlier customers, none of them happy
        gleam = 0.6f; val inks = intArrayOf(C.LILAC, C.MUSTARD, C.PINK, C.LIME, C.SKY)
        for (i in 0..4) { val x = floatArrayOf(26f, 104f, 186f, 262f, 40f)[i]; val y = floatArrayOf(66f, 110f, 58f, 120f, 176f)[i]
            at(x, y, -7f + 4 * i, 0.95f) { tint(-30f, -36f, 30f, 36f, 0xFFF4B868.toInt(), 0xFF8E4E24.toInt()); box(-30f, -36f, 30f, 36f, WOOD, 6f, 3f); plain(); box(-23f, -29f, 23f, 29f, CREAM, 2f); push(); c.clipRect(-23f, -29f, 23f, 29f); ball(0f, 34f, 20f, 20f, blend(inks[i], C.INK, 0.35f), 3f); ball(0f, 0f, 13f, 15f, inks[i], 3f); pop(); line(-5f, -3f, -4f, -3f, 4f); line(5f, -3f, 6f, -3f, 4f); arc(-5f, 9f, 0f, 4f, 5f, 9f, 2.5f) } }
        tint(0f, 492f, 0f, 700f, 0xFFB82C1E.toInt(), C.TOMATO, 0xFFFF6A4A.toInt()); box(-100f, 492f, 900f, 760f, C.TOMATO, 7f); plain(); dots(-60f, 520f, 880f, 700f, 50f, 7f, 0xFFD43320.toInt()); fog(492f, 540f, light.drop, 0.4f)
        puff(520f, 590f, 380f, 90f, 0xFFFFC890.toInt(), 0.3f)
    }
    private val scenery = Flat(296f, 10f, 830f, 516f, 1f, off = 20f) { hanging() }
    private fun Pen.hanging() {
        rod(300f, 34f, 826f, 34f, 14f, WOOD); for (x in floatArrayOf(302f, 824f)) ball(x, 34f, 11f, 11f, C.MUSTARD, 5f)
        tint(0f, 38f, 0f, 500f, 0xFF7EC4EE.toInt(), C.SKY, 0xFFFFE9C4.toInt()); shape(C.SKY, 7f) { moveTo(322f, 38f); lineTo(790f, 38f); lineTo(790f, 494f); quadTo(730f, 510f, 670f, 498f); quadTo(600f, 488f, 530f, 502f); quadTo(420f, 512f, 322f, 496f); close() }; plain()
        push(); c.clipPath(android.graphics.Path(path)); puff(700f, 120f, 190f, 190f, 0xFFFFE890.toInt(), 0.75f); for (i in 0..11) at(700f, 120f, i * 30f) { poly(0x40FFF0A0, 0f, -7f, -58f, 7f, -58f, 0f, -92f) }; tint(670f, 80f, 730f, 160f, 0xFFFFE070.toInt(), C.MUSTARD); ball(700f, 120f, 38f, 38f, C.MUSTARD, 5f); plain()
        cloud(430f, 130f, 0.82f, C.WHITE); cloud(590f, 200f, 0.5f, C.WHITE)
        tint(0f, 300f, 0f, 520f, 0xFFFFD87A.toInt(), 0xFFDE9A3A.toInt()); blob(0xFFF4C35A.toInt(), 7f, 250f, 520f, 330f, 360f, 460f, 300f, 590f, 380f, 640f, 520f); tint(0f, 300f, 0f, 520f, 0xFFFF7A54.toInt(), 0xFFB02A28.toInt()); blob(C.TOMATO, 7f, 520f, 520f, 620f, 340f, 730f, 300f, 860f, 360f, 900f, 520f); plain()
        for (i in 0..4) at(350f + i * 34, 420f - 26 * i + 6 * i * i, 0f, 0.5f + 0.07f * i) { box(-5f, -20f, 5f, 14f, BROWN, 3f); blob(C.TEAL, 4f, -24f, -14f, -20f, -48f, 0f, -72f, 20f, -48f, 24f, -14f) }
        // creases of a cloth that is rolled up every night
        for (i in 0..5) { val x = 350f + i * 80; fog(38f, 500f, light.drop, 0.1f, x, x + 14); fog(38f, 500f, C.WHITE, 0.16f, x + 14, x + 22) }; pop()
    }
    private val umbrella = Flat(-110f, -90f, 230f, 210f, 1f, blur = 2.6f) {
        rod(-60f, 260f, 20f, 40f, 9f, NIGHT); tint(-60f, 60f, 150f, 60f, 0xFFB8A8D8.toInt(), C.WHITE, 0xFFFFF6D8.toInt()); blob(C.WHITE, 8f, 150f, -70f, 176f, 40f, 110f, 150f, 20f, 130f, -34f, 40f, 30f, -60f); plain(); for (y in floatArrayOf(-60f, -10f, 60f, 130f)) line(-20f, 40f, 156f, y, 3f, 0x559A8AC0)
    }
    private val desk = Flat(-60f, -60f, 860f, 660f, 0.8f, solid = true) {
        tint(-60f, -60f, 860f, 660f, 0xFFFFD25E.toInt(), C.MUSTARD, 0xFFC06A1C.toInt()); box(-80f, -80f, 880f, 680f, C.MUSTARD, 0f); plain(); for (i in 0..8) line(-60f, 10f + i * 80, 860f, -30f + i * 84, 3f, 0x30A04A10)
        for (i in 0..3) at(floatArrayOf(40f, 770f, 730f, 20f)[i], floatArrayOf(90f, 60f, 560f, 540f)[i], floatArrayOf(-24f, 18f, -14f, 12f)[i]) { box(-90f, -70f, 90f, 80f, C.WHITE, 7f); box(-78f, -58f, 78f, 50f, intArrayOf(C.SKY, C.LILAC, C.TEAL, C.PINK)[i], 0f); ball(0f, 20f, 36f, 40f, intArrayOf(C.LIME, PEACH, C.TOMATO, C.MUSTARD)[i], 5f) }
        puff(400f, 300f, 460f, 330f, 0xFFFFF0B0.toInt(), 0.4f)
    }
    private val wall = Flat(-60f, -60f, 860f, 660f, 0.8f, solid = true) {
        box(-80f, -80f, 880f, 680f, DUSK, 0f); gleam = 0.2f
        for (y in 0..7) for (x in 0..9) at(-30f + x * 96 + y % 2 * 48, -30f + y * 92f) { blob(0xFF6A58B4.toInt(), 3f, 0f, -26f, 13f, -6f, 0f, 14f, -13f, -6f); ball(0f, 24f, 5f, 5f, 0xFF7A68C4.toInt(), 0f) }
        puff(400f, 250f, 520f, 420f, 0xFFFFC890.toInt(), 0.36f); fog(700f, 360f, 0xFF140A34.toInt(), 0.7f)
    }
    private val frame = Flat(-360f, -258f, 360f, 270f, 1f, off = 34f) {
        tint(-352f, -250f, 352f, 262f, 0xFFFFDC86.toInt(), WOOD, 0xFF9A4E20.toInt(), 0xFFF0A858.toInt()); box(-352f, -250f, 352f, 262f, WOOD, 7f, 5f); tint(-352f, 262f, 352f, -250f, 0xFFFFD080.toInt(), 0xFF8A4218.toInt(), WOOD); box(-338f, -237f, 338f, 249f, WOOD, 4f, 3f); plain()
        for (sx in intArrayOf(-1, 1)) for (sy in intArrayOf(-1, 1)) at(344f * sx, 6f + 248f * sy, 45f) { star(C.MUSTARD, 5f, 17f, 4, 0.5f) }
        box(-326f, -226f, 326f, 238f, C.WHITE, 0f); fog(-226f, -206f, light.drop, 0.5f, -326f, 326f)
    }
    private val paper = Flat(-336f, -246f, 336f, 268f, 1f, off = 18f) { box(-330f, -240f, 330f, 262f, C.WHITE, 7f, 5f) }

    override fun Pen.play(t: Float) {
        when {
            t in SHOT1 + 0.1f..5.8f -> print(t, SHOT1, cry)
            t in SHOT2 + 0.1f..12.8f -> print(t, SHOT2, sneeze)
            t > SHOT3 + 0.1f -> print(t, SHOT3, finale)
            else -> studio(t, t)
        }
        val s = shot(t)
        if (t in s - 0.05f..s + 0.1f) c.drawColor(C.WHITE) else if (t in s..s + 0.35f) c.drawColor(((1 - (t - s) / 0.35f) * 255).toInt().coerceIn(0, 255) shl 24 or 0xFFFFFF)
    }
    private fun shot(t: Float) = if (t < 8) SHOT1 else if (t < 15) SHOT2 else SHOT3
    private fun ahh(t: Float) = ease(t, 10f, 10.95f) * (1 - ease(t, 11.02f, 11.12f))
    private fun choo(t: Float) = ease(t, 11.02f, 11.12f) * (1 - ease(t, 11.4f, 11.8f))

    private fun Pen.studio(t: Float, live: Float) {
        push()
        // closes in on whoever is about to ruin the picture
        val baby = during(t, 5.6f, 7.9f, 0.8f); val snout = ease(t, 9.9f, 10.95f) * (1 - ease(t, 11.02f, 11.14f)); val family = during(t, 2.4f, 4.6f, 0.7f); val rush = ease(t, 17.4f, 19f)
        if (live < 0) camera(400f, 300f, 1.02f)
        else camera(400f + 22 * baby + 34 * snout + 16 * family + 12 * rush + 12 * jolt(t, SHOT2 - 0.28f, 0.6f), 300f + 26 * baby - 24 * snout + 10 * family + 4 * rush, 1.03f + 0.13f * baby + 0.13f * snout + 0.05f * family + 0.07f * rush, 0.8f * jolt(t, SHOT2 - 0.28f, 0.6f, 7f))
        // the cloth hangs still until somebody sneezes at it, and swings for a while after
        val gale = choo(t)
        if (t !in 11f..15f) flat(set, 0.85f) else { flat(room, 0.85f); plane(0.85f) { turn(5 * gale + 5 * follow(t, 11.3f, 0.8f, 0.8f) * (1 - ease(t, 13f, 15f)), 560f, 20f); size(1f, 1f - 0.05f * gale, 0f, 34f); put(scenery) } }
        shade(690f, 584f, 120f, 26f); shade(436f, 586f, 120f, 24f); shade(560f, 592f, 96f, 20f, 0.6f)
        uncle(t); granny(t); baby(t)
        if (gale > 0.05f) storm(t, gale)
        val sniff = ahh(t); if (sniff > 0.1f) for (i in 0..9) { val u = 1 - (t * 1.6f + rnd(i)) % 1f; val a = -2.7f + 2.1f * rnd(i + 4) - 0.6f; val d = 40 + 230 * u; val x = 540f + kotlin.math.cos(a) * d; val y = 190f - kotlin.math.sin(a) * d * 0.8f; line(x, y, x + kotlin.math.cos(a) * 34 * u, y - kotlin.math.sin(a) * 27 * u, 4f, 0xFFFFFFFF.toInt().fade(0.7f * sniff * u)) }
        camera0(t, live)
        photographer(t, live)
        dust(60f, 60f, 760f, 480f, 20, 0xFFFFF4D0.toInt(), 0.5f)
        if (live >= 0) flat(umbrella, 1.35f)
        pop()
    }

    /** What comes out of a crocodile. */
    private fun Pen.storm(t: Float, k: Float) {
        val u = (t - 11.02f)
        for (i in 0..13) { val y = 150f + 330 * rnd(i); val x = 560f - ((u * 2600 + 900 * rnd(i + 20)) % 900f); arc(x, y, x + 60, y + 14 * (rnd(i + 5) - 0.5f), x + 110 + 90 * rnd(i + 9), y - 16 + 30 * rnd(i + 2), 4f + 4 * rnd(i), C.WHITE.fade(0.75f * k)) }
        for (i in 0..4) { val v = (u * 3f + i * 0.2f) % 1f; puff(520f - 420 * v, 210f + 40 * i - 30f + 80 * v * (i - 2) * 0.5f, 40f + 80 * v, 30f + 50 * v, 0xFFE8F4FF.toInt(), 0.5f * (1 - v) * k) }
        for (i in 0..15) { val v = (u * 2.4f + i * 0.0625f) % 1f; at(530f - 420 * v, 205f + 250 * (rnd(i) - 0.35f) * v, 90f + 40 * rnd(i)) { bead(0f, 0f, 0.6f + 0.8f * rnd(i + 3)) } }
        for (i in 0..5) at(500f - 700 * ((u * 1.7f + rnd(i)) % 1f), 260f + 200 * rnd(i + 3), 900 * u + i * 60) { box(-13f, -9f, 13f, 9f, if (i % 2 == 0) C.WHITE else C.MUSTARD, 4f) }
    }

    private fun Pen.print(t: Float, shot: Float, faces: FloatArray) {
        val wall = shot == SHOT3; val age = t - shot
        push(); if (wall) lit(gallery)
        camera(400f, 300f, 1f + 0.035f * ease(t, shot + 0.4f, shot + 4f))
        flat(if (wall) this@Portrait.wall else desk, 0.8f)
        val u = spring(t, shot + 0.1f, shot + 0.5f); val swing = if (wall) 6 * Math.exp(-age * 0.9).toFloat() * wave(age, 0.8f) else 0f
        push(); move(400f, 300f); size(0.6f + 0.4f * u); turn((if (wall) 0f else if (shot == SHOT1) -4f else 4f) + 12 * (1 - u)); turn(swing, 0f, -290f)
        if (wall) { line(0f, -290f, -150f, -240f, 4f, 0xFF2A1C50.toInt()); line(0f, -290f, 150f, -240f, 4f, 0xFF2A1C50.toInt()); ball(0f, -290f, 9f, 9f, C.MUSTARD, 6f); put(frame) } else put(paper)
        push(); c.clipRect(-300f, -212f, 300f, 206f)
        val live = mouths; mouths = faces
        // the camera's own view of the family
        size(1.08f); move(if (wall) -500f else -556f, -296f); studio(shot - 0.02f, -1f)
        mouths = live
        pop()
        // the picture comes up out of the white, then the light runs over the glossy paper
        push(); c.clipRect(-300f, -212f, 300f, 206f); fog(-212f, -180f, light.drop, 0.35f, -300f, 300f)
        val milk = 1 - ease(age, 0.2f, 0.95f); if (milk > 0f) c.drawColor(0xFFFFF8E8.toInt().fade(milk * 0.9f))
        val sheen = -480f + 1100 * ease(age, 0.7f, 1.5f); poly(0x4DFFFFFF, 0f, sheen, -230f, sheen + 90, -230f, sheen - 60, 230f, sheen - 150, 230f); poly(0x33FFFFFF, 0f, sheen + 110, -230f, sheen + 134, -230f, sheen - 16, 230f, sheen - 40, 230f); pop()
        pop()
        if (wall) {
            // a brass lamp warms up over the only good picture there will ever be
            val on = ease(t, SHOT3 + 0.5f, SHOT3 + 0.9f) * (if (t in SHOT3 + 1f..SHOT3 + 1.08f) 0.3f else 1f)
            beam(400f, -40f, 400f, 640f, 1000f, 0xFFFFCE78.toInt(), 0.34f * on); glow(400f, 20f, 330f, 0xFFB06A28.toInt(), 0.55f * on, 150f); rod(330f, 8f, 470f, 8f, 17f, C.MUSTARD)
            for (i in 0..15) { val v = age - 0.5f - rnd(i) * 0.5f; if (v > 0f && v < 5f) at(40f + 720 * rnd(i + 7) + 22 * wave(t, 0.5f, rnd(i)), -20f + 190 * v * (0.6f + 0.5f * rnd(i + 2)), 200 * v * (rnd(i) - 0.5f)) { box(-8f, -5f, 8f, 5f, CONFETTI[i % 5], 3f) } }
        } else dust(60f, 40f, 760f, 560f, 12, 0xFFFFF4D0.toInt(), 0.4f)
        pop(); if (wall) lit(light)
    }
    private val CONFETTI = intArrayOf(C.TEAL, C.LILAC, C.LIME, C.PINK, C.MUSTARD)

    private fun Pen.camera0(t: Float, live: Float) {
        if (live < 0) return
        shade(262f, 584f, 84f, 14f)
        at(262f, 580f) {
            rod(0f, -210f, 4f, 6f, 13f, 0xFF9A5A2C.toInt()); rod(0f, -210f, -44f, 0f, 13f, WOOD); rod(0f, -210f, 46f, 0f, 13f, WOOD)
            box(-46f, -286f, 14f, -212f, BROWN, 7f, 4f); box(-39f, -279f, 7f, -219f, 0xFF8A4522.toInt(), 0f, 3f); for (x in floatArrayOf(-41f, 9f)) { ball(x, -281f, 3f, 3f, C.MUSTARD, 0f); ball(x, -217f, 3f, 3f, C.MUSTARD, 0f) }
            poly(C.TOMATO, 5f, 14f, -276f, 44f, -270f, 44f, -226f, 14f, -220f); for (i in 0..2) { line(20f + i * 9, -274f + i * 2, 20f + i * 9, -222f - i * 2, 4f, 0xFF9A1E18.toInt()); line(24f + i * 9, -273f + i * 2, 24f + i * 9, -223f - i * 2, 2f, 0x88FFC0A0.toInt()) }
            box(44f, -268f, 62f, -230f, C.INK, 5f, 4f); ball(64f, -249f, 8f, 16f, C.SKY, 4f); ball(66f, -255f, 3f, 5f, C.WHITE, 0f)
            val s = shot(t)
            rod(-20f, -286f, -20f, -326f, 7f, C.MUSTARD); box(-46f, -338f, 10f, -326f, C.WHITE, 5f, 3f)
            if (t in s - 0.9f..s) { // the powder catches
                val k = ease(t, s - 0.9f, s); glow(-18f, -344f, 70f + 170 * k * k, 0xFFFFB040.toInt(), 0.9f); for (i in 0..11) { val u = (t * 3.4f + rnd(i)) % 1f; val a = -3.2f + 3.3f * rnd(i + 5); val d = (24 + 80 * k) * u; line(-18f + kotlin.math.cos(a) * d, -342f + kotlin.math.sin(a) * d + 30 * u * u, -18f + kotlin.math.cos(a) * (d + 9), -342f + kotlin.math.sin(a) * (d + 9) + 30 * u * u, 4.5f * (1 - u) + 1, C.MUSTARD) }
                shining = true; at(-18f, -342f, t * 200) { star(0xFFFFF3B0.toInt(), 0f, 15f + 12 * k, 6, 0.4f) }; shining = false }
            // and what is left of it afterwards
            for (q in 0..1) { val u = (t - (if (q == 0) 5.2f else 12.2f)) / 3f; puffs(-18f, -350f, u, 44f, 0xFFF4F0FF.toInt(), 6, 1.4f, q * 5) }
        }
    }

    private fun Pen.photographer(t: Float, live: Float) {
        if (live < 0 && t < 15) return
        val m = mouth(PHOTOGRAPHER); val run = ease(t, 17.2f, 18.6f); val trip = ease(t, 18.6f, SHOT3 - 0.02f)
        if (trip > 0f) { // straight into the picture, very close
            if (live >= 0) for (i in 0..5) { val y = 250f + 60 * i; line(40f + 60 * rnd(i), y, 130f + 90 * rnd(i) + 60 * trip, y + 16, 5f, 0xFFFFFFFF.toInt().fade(0.6f * trip)) }
            at(mix(330f, 120f, trip), mix(560f, 625f, trip), mix(6f, 60f, trip), mix(1f, 1.35f, trip)) { figure(t, m, 1f, true) }
            return
        }
        val hurry = if (t in 17.2f..18.6f) abs(wave(t, 3f)) * 18 else 0f; val x = mix(116f, 330f, run)
        shade(x, 584f, 62f - hurry, 12f)
        if (t in 17.2f..19f) for (i in 0..2) puffs(150f + 60 * i, 580f, (t - 17.35f - 0.35f * i) / 0.6f, 16f, 0xFFFFC8A8.toInt(), 4, 1.4f, i)
        at(x, 580f - hurry, 6 * run + 2 * wave(t, 0.4f), 1f) { figure(t, m, run, t in 17.2f..18.6f) }
    }

    private fun Pen.figure(t: Float, m: Float, run: Float, running: Boolean) {
        val pose = during(t, 0.6f, 2.5f) + during(t, 8.2f, 10.1f); val point = during(t, 3.2f, SHOT1 + 0.1f) + during(t, 10.2f, SHOT2 + 0.1f); val upset = during(t, 5.8f, 8.2f); val st = if (running) 44 * wave(t, 1.5f) else 0f
        limb(-10f, -130f, -14f + st, -4f - abs(st) * 0.3f, 126f, 1f, 15f, C.INK, 6f); limb(12f, -130f, 18f - st, -4f, 126f, -1f, 15f, C.INK, 6f); blob(C.TOMATO, 4f, -34f + st, 2f, -20f + st, -14f, -4f + st, 2f); blob(C.TOMATO, 4f, 4f - st, 2f, 16f - st, -14f, 42f - st, 2f)
        blob(C.WHITE, 6f, -30f, -262f, 0f, -272f, 30f, -262f, 34f, -130f, 0f, -120f, -34f, -130f); for (i in 0..4) line(-31f, -240f + i * 24, 32f, -240f + i * 24, 8f, C.TEAL)
        var ax = -54f; var ay = -150f; var bx = 58f; var by = -160f
        ax = mix(ax, -70f - 16 * wave(t, 1.3f), pose); ay = mix(ay, -300f, pose); bx = mix(bx, 84f + 16 * wave(t, 1.3f), pose); by = mix(by, -290f, pose)
        bx = mix(bx, 96f, point); by = mix(by, -296f, point); ax = mix(ax, -46f, upset); ay = mix(ay, -352f, upset); bx = mix(bx, 58f, upset); by = mix(by, -356f, upset)
        if (running) { ax = -92f; ay = -290f + 10 * wave(t, 3f); bx = 100f; by = -300f - 10 * wave(t, 3f) }
        limb(-26f, -248f, ax, ay, 116f, if (ay < -260f) -1f else 1f, 14f, C.WHITE); hand(ax, ay, 12f, TAN)
        blob(C.MUSTARD, 5f, -24f, -262f, 10f, -276f, 34f, -258f, 6f, -246f); blob(C.MUSTARD, 5f, -20f, -258f, -48f, -236f + 5 * wave(t, 1f), -54f, -206f + 8 * wave(t, 1f), -30f, -222f)
        at(2f, -276f, -5 * m + 6 * run) {
            flap(-28f, 0f, 44f, m, 42f, 3) {
                blob(TAN, 6f, -30f, -14f, -26f, -72f, 6f, -84f, 34f, -66f, 40f, -20f, 46f, 2f, 34f, 34f, 14f, 52f, -8f, 28f)
                blob(TAN, 5f, 30f, -46f, 78f, -40f, 86f, -22f, 38f, -14f); ball(-18f, -20f, 8f, 11f, TAN, 4f)
                puff(20f, -24f, 15f, 10f, C.TOMATO, 0.4f); if (upset > 0.4f || running) for (i in 0..1) { val u = (t * 1.2f + i * 0.5f) % 1f; bead(-22f + 12 * i, -52f + 56 * u, 0.7f) }
                blob(C.INK, 2f, 14f, -4f, 34f, -14f, 52f, -10f, 66f, -22f, 58f, -2f, 38f, 0f); blob(C.INK, 2f, 16f, 34f, 30f, 32f, 26f, 62f)
                val r = 11f + 5 * maxOf(upset, if (running) 1f else 0f); eye(4f, -54f, r, 0.8f, 0f, blink(t, 2), TAN); eye(27f, -56f, r, 0.8f, 0f, blink(t, 2), TAN); brow(4f, -72f, 10f, -16 * upset - 8, 5f); brow(29f, -74f, 9f, 16 * upset + 4, 5f)
                blob(C.TOMATO, 6f, -56f, -62f, -44f, -92f, 6f, -106f, 44f, -92f, 48f, -76f, 0f, -74f); line(4f, -104f, 10f, -118f, 7f)
                mark(PHOTOGRAPHER, 0f, -124f)
            }
        }
        limb(26f, -248f, bx, by, 116f, if (by < -260f) 1f else -1f, 14f, C.WHITE); hand(bx, by, 12f, TAN); if (point > 0.4f) limb(bx, by, bx + 4, by - 30, 10f, 0f, 9f, TAN, 7f)
    }

    private fun Pen.uncle(t: Float) {
        val m = mouth(UNCLE); val ahh = ahh(t); val choo = choo(t); val play = during(t, 6.6f, 8.6f); val sorry = during(t, 15.2f, 16.8f); val shut = t in SHOT1 - 0.2f..SHOT1 + 0.05f
        at(700f, 584f, 9 * ahh - 14 * choo + 2 * wave(t, 0.3f), 1f, flip = true) {
            blob(SCALES, 6f, -40f, -60f, -90f, -40f, -128f + 6 * wave(t, 0.5f), 4f, -80f, 0f, -20f, -10f)
            limb(-24f, -110f, -28f, -4f, 108f, 1f, 30f, C.MUSTARD); limb(26f, -110f, 32f, -4f, 108f, -1f, 30f, C.MUSTARD); blob(SCALES, 5f, -56f, 4f, -34f, -14f, -4f, 4f); blob(SCALES, 5f, 8f, 4f, 32f, -14f, 66f, 4f)
            blob(C.MUSTARD, 6f, -58f, -330f, 0f, -344f, 56f, -330f, 68f, -210f, 60f, -96f, 0f, -84f, -60f, -96f, -70f, -210f); poly(C.WHITE, 4f, -12f, -338f, 34f, -338f, 12f, -250f); poly(C.TOMATO, 4f, 12f, -322f, -14f, -340f, -14f, -304f); poly(C.TOMATO, 4f, 12f, -322f, 38f, -340f, 38f, -304f); ball(12f, -322f, 6f, 6f, C.TOMATO, 4f); for (i in 0..2) ball(10f, -226f + i * 38, 6f, 6f, BROWN, 3f); arc(-12f, -338f, -26f, -290f, 10f, -248f, 4f, 0x66804A08); arc(34f, -338f, 40f, -290f, 14f, -248f, 4f, 0x66804A08); poly(C.TOMATO, 3f, 34f, -262f, 40f, -284f, 48f, -266f, 56f, -280f, 58f, -258f); arc(30f, -258f, 46f, -254f, 60f, -258f, 3.5f, 0x88804A08.toInt())
            val hx = 86f; var hy = -214f; hy = mix(hy, -300f + 26 * wave(t, 3f), play)
            limb(-52f, -300f, -84f, mix(-190f, -260f, sorry), 116f, 1f, 28f, C.MUSTARD); hand(-84f, mix(-190f, -260f, sorry), 16f, SCALES)
            at(4f, -352f, 14 * ahh * -1 + 12 * choo - 3 * m) {
                flap(-48f, -4f, 170f, maxOf(m, 0.35f * ahh), 30f, 8, true) {
                    blob(SCALES, 7f, -54f, -18f, -40f, -66f, 8f, -80f, 44f, -48f, 100f, -36f, 150f, -46f, 174f, -26f, 172f, 2f, 150f, 22f, 60f, 26f, -10f, 34f, -46f, 16f)
                    for (i in 0..8) arc(-30f + i * 17, 10f + 7 * wave(i * 0.3f, 1f), -24f + i * 17, 17f + 7 * wave(i * 0.3f, 1f), -18f + i * 17, 10f + 7 * wave(i * 0.3f, 1f), 3f, 0x55306A10); for (i in 0..5) ball(52f + i * 16, -26f + 4 * (i % 2), 3f, 2f, 0x55306A10, 0f); puff(24f, -28f, 24f, 14f, C.MUSTARD, 0.45f); ball(154f, -42f, 13f, 10f, SCALES, 5f); ball(156f, -44f, 4f, 3f, C.INK, 0f); for (i in 0..3) poly(PINE, 4f, -52f + i * 5, -40f - i * 12, -74f + i * 10, -58f - i * 14, -38f + i * 8, -58f - i * 10)
                    ball(0f, -70f, 23f, 23f, SCALES, 6f); ball(34f, -66f, 21f, 21f, SCALES, 6f)
                    val lid = if (shut || choo > 0.3f) 1f else maxOf(blink(t, 1), 0.3f, 0.7f * ahh); eye(2f, -72f, 17f, 0.7f, if (play > 0.4f) 0.6f else 0f, lid, SCALES); eye(36f, -68f, 16f, 0.7f, if (play > 0.4f) 0.6f else 0f, lid, SCALES)
                    mark(UNCLE, 14f, -100f)
                }
            }
            limb(52f, -300f, hx, hy, 116f, -1f, 28f, C.MUSTARD); if (play > 0.3f) at(hx, hy - 10, 24 * wave(t, 3f)) { line(0f, 0f, 0f, -34f, 10f); line(0f, 0f, 0f, -34f, 5f, C.WHITE); ball(0f, -50f, 24f, 22f, C.SKY, 5f); line(-22f, -50f, 22f, -50f, 6f, C.TOMATO); ball(-8f, -59f, 6f, 4f, 0xAAFFFFFF.toInt(), 0f) }; hand(hx, hy, 16f, SCALES)
        }
    }

    private fun Pen.granny(t: Float) {
        val m = mouth(GRANNY); val blown = ease(t, 11.05f, 11.2f) * (1 - ease(t, 13.6f, 14f)); val fuss = during(t, 2.2f, 4f); val scold = during(t, 12.8f, 14.7f)
        at(432f, 584f, 2 * wave(t, 0.35f) - 5 * blown, 1f, flip = scold < 0.4f && t !in 2.2f..4f) {
            // an armchair just for her
            blob(C.TEAL, 6f, -78f, 0f, -84f, -190f, -50f, -222f, 40f, -222f, 76f, -190f, 74f, 0f); for (i in 0..5) ball(-44f + i % 3 * 42, -196f + i / 3 * 14f, 4f, 4f, PINE, 2f); arc(-74f, -120f, -66f, -190f, -44f, -208f, 5f, 0x55FFFFFF)
            blob(C.LILAC, 6f, -48f, -190f, 0f, -204f, 46f, -190f, 62f, -80f, 66f, -14f, 0f, -4f, -68f, -14f, -62f, -80f); for (i in 0..3) arc(-56f + i * 30, -30f, -42f + i * 30, -18f, -28f + i * 30, -30f, 4f)
            for (i in 0..8) ball(-50f + i * 13, -24f + 5 * abs(wave(i * 0.5f, 0.5f)), 3f, 3f, C.WHITE, 0f); for (i in 0..6) ball(-22f + i * 7.5f, -184f - 0.9f * (i - 3) * (i - 3), 4.5f, 4.5f, C.WHITE, 2f)
            blob(C.INK, 3f, -34f, 4f, -20f, -10f, -4f, 4f); blob(C.INK, 3f, 14f, 4f, 26f, -10f, 46f, 4f)
            var ax = -48f; var ay = -92f; var bx = 54f; var by = -96f; bx = mix(bx, 92f, fuss); by = mix(by, -190f + 14 * wave(t, 2f), fuss); bx = mix(bx, 96f, scold); by = mix(by, -246f + 22 * wave(t, 3f), scold)
            limb(-42f, -172f, ax, ay, 84f, 1f, 20f, C.LILAC); hand(ax, ay, 12f, PEACH)
            at(2f, -206f, -4 * m - 6 * blown) {
                val g = 88 * blown
                flap(-40f, 0f, 50f, m, 40f, 2) {
                    // a very large bun, which is not attached as well as she thinks
                    blob(C.WHITE, 6f, -34f - g * 0.3f, -40f, -58f - g, -92f + g * 0.2f, -34f - g * 1.5f, -142f + g * 0.5f, 18f - g * 1.5f, -152f + g * 0.6f, 50f - g, -108f + g * 0.3f, 36f - g * 0.2f, -52f)
                    arc(-34f - g, -98f + g * 0.2f, 0f - g, -128f + g * 0.4f, 28f - g, -100f + g * 0.2f, 5f, 0xFFB9BBDD.toInt()); arc(-20f - g, -84f + g * 0.2f, 0f - g, -102f + g * 0.3f, 16f - g, -84f + g * 0.2f, 5f, 0xFFB9BBDD.toInt())
                    blob(PEACH, 6f, -42f, -14f, -30f, -56f, 8f, -66f, 42f, -44f, 46f, -10f, 58f, 12f, 38f, 28f, 0f, 30f, -34f, 18f); blob(C.WHITE, 5f, -42f, -14f, -44f, -56f, 0f, -74f, 34f, -58f, 4f, -52f, -24f, -36f)
                    blob(PEACH, 5f, 36f, -34f, 66f, -18f, 40f, -8f); line(-12f, -8f, -6f, -2f, 3f); line(-14f, -14f, -4f, -12f, 3f); puff(14f, -10f, 15f, 10f, C.TOMATO, 0.55f)
                    eye(6f, -34f, 9f, 0.6f, 0f, if (blown > 0.5f && scold < 0.2f) 0f else maxOf(blink(t, 4), 0.2f), PEACH); eye(30f, -36f, 9f, 0.6f, 0f, if (blown > 0.5f && scold < 0.2f) 0f else maxOf(blink(t, 4), 0.2f), PEACH)
                    p.style = android.graphics.Paint.Style.FILL; p.color = 0x44FFFFFF; c.drawCircle(6f, -34f, 15f, p); c.drawCircle(33f, -36f, 15f, p); stroke(C.INK, 4f); c.drawCircle(6f, -34f, 15f, p); c.drawCircle(33f, -36f, 15f, p); line(-9f, -36f, -32f, -30f, 4f); brow(4f, -56f, 11f, 22 * scold - 6, 5f); brow(34f, -58f, 10f, -22 * scold + 4, 5f)
                    mark(GRANNY, 0f, -156f)
                }
            }
            limb(42f, -172f, bx, by, 88f, -1f, 20f, C.LILAC); if (scold > 0.4f) limb(bx, by, bx + 14, by - 26, 10f, 0f, 9f, PEACH, 7f); hand(bx, by, 12f, PEACH)
        }
    }

    private fun Pen.baby(t: Float) {
        val m = mouth(BABY); val crying = during(t, 4f, 7.7f); val glee = during(t, 7.6f, 8.6f) + during(t, 14f, 15.9f); val fly = during(t, 11.05f, 11.6f, 0.1f)
        if (t in 4f..8.6f) { val w = ease(t, 4.2f, 7.4f) * (1 - ease(t, 8f, 8.6f)); ball(560f, 594f, 120 * w, 13 * w, 0xAA8FD8F8.toInt(), 0f); line(560f - 70 * w, 591f, 560f - 20 * w, 590f, 3f, 0xAAFFFFFF.toInt()) }
        val kick = (crying + glee) * wave(t, 2.6f)
        at(560f + 14 * fly, 588f - 16 * fly - 8 * glee * abs(wave(t, 2f)), 3 * wave(t, 0.5f) - 14 * fly, 1f, flip = true) {
            blob(C.WHITE, 5f, -50f, -26f, 0f, -44f, 50f, -26f, 34f, -2f, -34f, -2f); limb(-26f, -16f, -52f, -8f - 10 * kick, 30f, 1f, 20f, PEACH); limb(26f, -16f, 54f, -8f + 10 * kick, 30f, -1f, 20f, PEACH)
            blob(C.PINK, 6f, -44f, -84f, 0f, -96f, 44f, -84f, 46f, -34f, 0f, -26f, -46f, -34f); ball(0f, -58f, 6f, 6f, C.WHITE, 3f)
            val up = maxOf(crying, glee, fly); limb(-36f, -74f, mix(-66f, -78f, up), mix(-50f, -108f + 14 * wave(t, 3f), up), 46f, 1f, 19f, C.PINK); hand(mix(-66f, -78f, up), mix(-50f, -108f + 14 * wave(t, 3f), up), 11f, PEACH)
            limb(36f, -74f, mix(66f, 84f, up), mix(-50f, -104f + 14 * wave(t, 3f, 0.5f), up), 46f, -1f, 19f, C.PINK); hand(mix(66f, 84f, up), mix(-50f, -104f + 14 * wave(t, 3f, 0.5f), up), 11f, PEACH)
            at(0f, -100f, -4 * m + 4 * crying * wave(t, 4f)) {
                flap(-70f, -30f, 82f, m, 44f, 0) {
                    blob(PEACH, 7f, -76f, -46f, -72f, -112f, -20f, -152f, 42f, -146f, 82f, -96f, 86f, -34f, 60f, 6f, 6f, 20f, -50f, 6f)
                    ball(-56f, -44f, 13f, 15f, PEACH, 5f); puff(50f, -44f, 25f, 18f, C.TOMATO, 0.6f); puff(-14f, -44f, 25f, 18f, C.TOMATO, 0.6f); puff(-20f, -120f, 36f, 20f, C.WHITE, 0.35f); ball(84f, -54f, 11f, 10f, PEACH, 5f)
                    if (crying > 0.4f) { arc(4f, -84f, 20f, -70f, 36f, -84f, 7f); arc(52f, -84f, 66f, -70f, 80f, -84f, 7f); for (i in 0..11) { val u = (t * 1.9f + i / 12f) % 1f; val s = if (i % 2 == 0) -1 else 1; bead(38f + s * (14 + (80 + 50 * rnd(i)) * u), -86f - (90 + 70 * rnd(i + 3)) * u + 230 * u * u, 0.8f + 0.5f * rnd(i + 6)) } }
                    else if (glee > 0.4f) { glad(20f, -82f, 17f); glad(66f, -82f, 15f) }
                    else { val lx = if (t < 3f) -0.7f else 0.5f; eye(20f, -84f, 19f + 5 * fly, lx, -0.2f, blink(t, 3), PEACH); eye(64f, -84f, 18f + 5 * fly, lx, -0.2f, blink(t, 3), PEACH) }
                    arc(0f, -148f, 6f, -196f, 34f, -184f, 7f); arc(34f, -184f, 44f, -170f, 26f, -168f, 7f)
                    mark(BABY, 8f, -200f)
                }
            }
        }
    }

    override fun Band.score() {
        // wobbly polka in F
        val b = 60f / 138; val r = intArrayOf(41, 41, 36, 36, 36, 36, 41, 41)
        for (k in 0..43) { val at = k * b; note(at, (r[k / 2 % 8] + if (k % 2 == 1) 7 else 0) * 1f, b * 0.45f, 0.5f, Inst.TUBA); if (r[k / 2 % 8] == 41) chord(at + b / 2, b * 0.3f, 0.13f, Inst.SQUEEZE, 60, 65, 69) else chord(at + b / 2, b * 0.3f, 0.13f, Inst.SQUEEZE, 58, 64, 67); kick(at, 0.25f); hat(at + b / 2, 0.13f) }
        for (rep in 0..1) tune(rep * 16 * b * 1.0f, b / 2, 0.2f, Inst.REED, 72, 77, 81, 77, 84, -1, 81, -1, 82, 79, 76, 79, 82, -1, -1, -1, 72, 76, 79, 76, 82, -1, 79, -1, 81, 79, 77, 76, 77, -1, -1, -1)
        for (s in floatArrayOf(SHOT1, SHOT2)) dip(s, s + 1.4f); dip(SHOT3, 23f)
        for (s in floatArrayOf(SHOT1, SHOT2, SHOT3)) { sweep(s - 0.8f, 0.75f, 1800f, 5200f, 0.12f); hiss(s - 0.02f, 0.5f, 4500f, 900f, 1.1f, 0f); pop(s, 1f, 200f); block(s + 0.35f, 70f, 0.4f); block(s + 0.42f, 64f, 0.4f) }
        // each print gets the verdict it deserves
        tune(SHOT1 + 0.55f, 0.24f, 0.32f, Inst.BRASS, 60, 59, 58, 57); for (i in 0..11) hiss(6.6f + i * 0.165f, 0.06f, 5200f, 5600f, 0.25f)
        sweep(10f, 0.95f, 160f, 420f, 0.2f, Inst.REED); hiss(11.02f, 0.4f, 1500f, 500f, 1.2f, 0.1f); boing(11.1f, 0.4f, 200f, 0.6f); tune(SHOT2 + 0.55f, 0.24f, 0.32f, Inst.BRASS, 60, 59, 58, 57)
        for (i in 0..11) note(16.6f + i * 0.2f, 88f, 0.05f, 0.14f, Inst.PURE); for (i in 0..8) block(17.2f + i * 0.16f, 66f, 0.4f); sweep(18.6f, 0.45f, 300f, 1100f, 0.3f, Inst.REED, 1f, 16f)
        crash(SHOT3 + 0.1f, 0.6f); val e = SHOT3 + 0.6f; tune(e, b / 2, 0.26f, Inst.BRASS, 72, 77, 81, 77, 84, -1, 81, -1, 82, 79, 76, 72, 77, -1, 0, 65); for (k in 0..3) note(e + k * b, if (k % 2 == 0) 41f else 48f, b * 0.45f, 0.5f, Inst.TUBA); for (i in 0..5) squeak(e + 1.9f + i * 0.31f, 0.12f, 700f, 640f, 0.07f)
    }
}
