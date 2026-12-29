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

    override val light = Light(250f, -200f, 0xFFFFE9B0.toInt(), 0.16f, 0xFF2A2060.toInt(), 0.2f)

    override fun Pen.play(t: Float) {
        when {
            t in SHOT1 + 0.1f..5.8f -> print(t, SHOT1, cry)
            t in SHOT2 + 0.1f..12.8f -> print(t, SHOT2, sneeze)
            t > SHOT3 + 0.1f -> print(t, SHOT3, finale)
            else -> studio(t, t)
        }
        val s = if (t < 8) SHOT1 else if (t < 15) SHOT2 else SHOT3
        if (t in s - 0.05f..s + 0.1f) c.drawColor(C.WHITE) else if (t in s..s + 0.35f) c.drawColor(((1 - (t - s) / 0.35f) * 255).toInt().coerceIn(0, 255) shl 24 or 0xFFFFFF)
    }

    private fun Pen.studio(t: Float, live: Float) {
        c.drawColor(0xFF7ACFC0.toInt())
        push(); camera(400f + 6 * jolt(t, SHOT2 - 0.2f, 0.6f), 300f, 1.02f)
        // painted backdrop hanging from a rail
        line(300f, 34f, 800f, 34f, 13f); line(300f, 34f, 800f, 34f, 6f, WOOD)
        poly(C.SKY, 6f, 322f, 38f, 790f, 38f, 790f, 500f, 322f, 500f); ball(700f, 120f, 38f, 38f, C.MUSTARD, 5f)
        push(); c.clipRect(326f, 42f, 787f, 497f); blob(C.WHITE, 5f, 360f, 150f, 384f, 112f, 430f, 104f, 470f, 122f, 490f, 152f, 420f, 160f); blob(0xFFF4C35A.toInt(), 5f, 250f, 520f, 330f, 360f, 460f, 300f, 590f, 380f, 640f, 520f); blob(C.TOMATO, 5f, 520f, 520f, 620f, 340f, 730f, 300f, 860f, 360f, 900f, 520f); pop()
        box(-60f, 492f, 900f, 720f, C.TOMATO, 6f); dots(-40f, 520f, 860f, 640f, 50f, 7f, 0xFFD43320.toInt())
        uncle(t); granny(t); baby(t)
        camera0(t, live)
        photographer(t, live)
        pop()
    }

    private fun Pen.print(t: Float, shot: Float, faces: FloatArray) {
        val wall = shot == SHOT3
        c.drawColor(if (wall) DUSK else C.MUSTARD); if (wall) dots(0f, 0f, 800f, 600f, 70f, 12f, 0xFF6A58B4.toInt())
        val u = spring(t, shot + 0.1f, shot + 0.5f); val swing = if (wall) 6 * Math.exp(-(t - shot) * 0.9).toFloat() * wave(t - shot, 0.8f) else 0f
        push(); move(400f, 300f); size(0.6f + 0.4f * u); turn((if (wall) 0f else if (shot == SHOT1) -4f else 4f) + 12 * (1 - u)); turn(swing, 0f, -290f)
        if (wall) { line(0f, -290f, -150f, -240f, 5f); line(0f, -290f, 150f, -240f, 5f); ball(0f, -290f, 9f, 9f, C.MUSTARD, 4f); box(-352f, -250f, 352f, 262f, WOOD, 7f); box(-326f, -226f, 326f, 238f, C.WHITE, 6f) } else box(-330f, -240f, 330f, 262f, C.WHITE, 7f)
        push(); c.clipRect(-300f, -212f, 300f, 206f)
        val live = mouths; mouths = faces
        // the camera's own view of the family
        size(1.08f); move(if (wall) -500f else -556f, -296f); studio(shot - 0.02f, -1f)
        mouths = live
        pop(); stroke(C.INK, 6f); c.drawRect(-300f, -212f, 300f, 206f, p)
        pop()
    }

    private fun Pen.camera0(t: Float, live: Float) {
        if (live < 0) return
        at(262f, 580f) {
            line(0f, -210f, -44f, 0f, 16f); line(0f, -210f, 46f, 0f, 16f); line(0f, -210f, 4f, 6f, 16f); line(0f, -210f, -44f, 0f, 8f, WOOD); line(0f, -210f, 46f, 0f, 8f, WOOD); line(0f, -210f, 4f, 6f, 8f, WOOD)
            box(-46f, -286f, 14f, -212f, BROWN, 6f, 4f); poly(C.TOMATO, 5f, 14f, -276f, 44f, -270f, 44f, -226f, 14f, -220f); line(24f, -274f, 24f, -222f, 4f); line(34f, -272f, 34f, -224f, 4f); box(44f, -268f, 62f, -230f, C.INK, 4f, 4f); ball(64f, -249f, 8f, 16f, C.SKY, 4f)
            val s = if (t < 8) SHOT1 else if (t < 15) SHOT2 else SHOT3
            line(-20f, -286f, -20f, -326f, 7f); box(-46f, -338f, 10f, -326f, C.WHITE, 5f, 3f)
            if (t in s - 0.9f..s) { val k = 1 + 0.4f * wave(t, 6f); at(-18f, -340f, t * 200, k) { for (i in 0..5) { turn(60f); line(0f, -8f, 0f, -26f, 6f, C.MUSTARD) } } }
        }
    }

    private fun Pen.photographer(t: Float, live: Float) {
        if (live < 0 && t < 15) return
        val m = mouth(PHOTOGRAPHER); val run = ease(t, 17.2f, 18.6f); val trip = ease(t, 18.6f, SHOT3 - 0.02f)
        if (trip > 0f) { // straight into the picture, very close
            at(mix(330f, 120f, trip), mix(560f, 625f, trip), mix(6f, 60f, trip), mix(1f, 1.35f, trip)) { figure(t, m, 1f, true) }
            return
        }
        val hurry = if (t in 17.2f..18.6f) abs(wave(t, 3f)) * 18 else 0f
        at(mix(116f, 330f, run), 580f - hurry, 6 * run + 2 * wave(t, 0.4f), 1f) { figure(t, m, run, t in 17.2f..18.6f) }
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
                blob(C.INK, 2f, 14f, -4f, 34f, -14f, 52f, -10f, 66f, -22f, 58f, -2f, 38f, 0f); blob(C.INK, 2f, 16f, 34f, 30f, 32f, 26f, 62f)
                val r = 11f + 5 * maxOf(upset, if (running) 1f else 0f); eye(4f, -54f, r, 0.8f, 0f, blink(t, 2), TAN); eye(27f, -56f, r, 0.8f, 0f, blink(t, 2), TAN); brow(4f, -72f, 10f, -16 * upset - 8, 5f); brow(29f, -74f, 9f, 16 * upset + 4, 5f)
                blob(C.TOMATO, 6f, -56f, -62f, -44f, -92f, 6f, -106f, 44f, -92f, 48f, -76f, 0f, -74f); line(4f, -104f, 10f, -118f, 7f)
                mark(PHOTOGRAPHER, 0f, -124f)
            }
        }
        limb(26f, -248f, bx, by, 116f, if (by < -260f) 1f else -1f, 14f, C.WHITE); hand(bx, by, 12f, TAN); if (point > 0.4f) limb(bx, by, bx + 4, by - 30, 10f, 0f, 9f, TAN, 7f)
    }

    private fun Pen.uncle(t: Float) {
        val m = mouth(UNCLE); val ahh = ease(t, 10f, 10.95f) * (1 - ease(t, 11.02f, 11.12f)); val choo = ease(t, 11.02f, 11.12f) * (1 - ease(t, 11.4f, 11.8f)); val play = during(t, 6.6f, 8.6f); val sorry = during(t, 15.2f, 16.8f); val shut = t in SHOT1 - 0.2f..SHOT1 + 0.05f
        at(700f, 584f, 9 * ahh - 14 * choo + 2 * wave(t, 0.3f), 1f, flip = true) {
            blob(SCALES, 6f, -40f, -60f, -90f, -40f, -128f + 6 * wave(t, 0.5f), 4f, -80f, 0f, -20f, -10f)
            limb(-24f, -110f, -28f, -4f, 108f, 1f, 30f, C.MUSTARD); limb(26f, -110f, 32f, -4f, 108f, -1f, 30f, C.MUSTARD); blob(SCALES, 5f, -56f, 4f, -34f, -14f, -4f, 4f); blob(SCALES, 5f, 8f, 4f, 32f, -14f, 66f, 4f)
            blob(C.MUSTARD, 6f, -58f, -330f, 0f, -344f, 56f, -330f, 68f, -210f, 60f, -96f, 0f, -84f, -60f, -96f, -70f, -210f); poly(C.WHITE, 4f, -12f, -338f, 34f, -338f, 12f, -250f); poly(C.TOMATO, 4f, 12f, -322f, -14f, -340f, -14f, -304f); poly(C.TOMATO, 4f, 12f, -322f, 38f, -340f, 38f, -304f); ball(12f, -322f, 6f, 6f, C.TOMATO, 4f); for (i in 0..2) ball(10f, -226f + i * 38, 6f, 6f, BROWN, 3f)
            val hx = 86f; var hy = -214f; hy = mix(hy, -300f + 26 * wave(t, 3f), play)
            limb(-52f, -300f, -84f, mix(-190f, -260f, sorry), 116f, 1f, 28f, C.MUSTARD); hand(-84f, mix(-190f, -260f, sorry), 16f, SCALES)
            at(4f, -352f, 14 * ahh * -1 + 12 * choo - 3 * m) {
                flap(-48f, -4f, 170f, maxOf(m, 0.35f * ahh), 30f, 8, true) {
                    blob(SCALES, 7f, -54f, -18f, -40f, -66f, 8f, -80f, 44f, -48f, 100f, -36f, 150f, -46f, 174f, -26f, 172f, 2f, 150f, 22f, 60f, 26f, -10f, 34f, -46f, 16f)
                    ball(154f, -42f, 13f, 10f, SCALES, 5f); ball(156f, -44f, 4f, 3f, C.INK, 0f); for (i in 0..3) poly(PINE, 4f, -52f + i * 5, -40f - i * 12, -74f + i * 10, -58f - i * 14, -38f + i * 8, -58f - i * 10)
                    ball(0f, -70f, 23f, 23f, SCALES, 6f); ball(34f, -66f, 21f, 21f, SCALES, 6f)
                    val lid = if (shut || choo > 0.3f) 1f else maxOf(blink(t, 1), 0.3f, 0.7f * ahh); eye(2f, -72f, 17f, 0.7f, if (play > 0.4f) 0.6f else 0f, lid, SCALES); eye(36f, -68f, 16f, 0.7f, if (play > 0.4f) 0.6f else 0f, lid, SCALES)
                    mark(UNCLE, 14f, -100f)
                }
            }
            limb(52f, -300f, hx, hy, 116f, -1f, 28f, C.MUSTARD); if (play > 0.3f) at(hx, hy - 10, 24 * wave(t, 3f)) { line(0f, 0f, 0f, -34f, 10f); line(0f, 0f, 0f, -34f, 5f, C.WHITE); ball(0f, -50f, 24f, 22f, C.SKY, 5f); line(-22f, -50f, 22f, -50f, 6f, C.TOMATO) }; hand(hx, hy, 16f, SCALES)
            if (choo > 0.05f) for (i in 0..8) { val u = ((t - 11.02f) * 2.4f + i * 0.11f) % 1f; ball(170f + 260 * u, -380f + 70 * (rnd(i) - 0.4f) * (1 + 2 * u), 7f + 6 * rnd(i), 6f + 5 * rnd(i), C.WHITE, 4f) }
        }
    }

    private fun Pen.granny(t: Float) {
        val m = mouth(GRANNY); val blown = ease(t, 11.05f, 11.2f) * (1 - ease(t, 13.6f, 14f)); val fuss = during(t, 2.2f, 4f); val scold = during(t, 12.8f, 14.7f)
        at(432f, 584f, 2 * wave(t, 0.35f) - 5 * blown, 1f, flip = scold < 0.4f && t !in 2.2f..4f) {
            // an armchair just for her
            blob(C.TEAL, 6f, -78f, 0f, -84f, -190f, -50f, -222f, 40f, -222f, 76f, -190f, 74f, 0f)
            blob(C.LILAC, 6f, -48f, -190f, 0f, -204f, 46f, -190f, 62f, -80f, 66f, -14f, 0f, -4f, -68f, -14f, -62f, -80f); for (i in 0..3) arc(-56f + i * 30, -30f, -42f + i * 30, -18f, -28f + i * 30, -30f, 4f)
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
                    blob(PEACH, 5f, 36f, -34f, 66f, -18f, 40f, -8f); line(-12f, -8f, -6f, -2f, 3f); line(-14f, -14f, -4f, -12f, 3f); ball(12f, -12f, 9f, 6f, C.PINK, 0f)
                    eye(6f, -34f, 9f, 0.6f, 0f, if (blown > 0.5f && scold < 0.2f) 0f else maxOf(blink(t, 4), 0.2f), PEACH); eye(30f, -36f, 9f, 0.6f, 0f, if (blown > 0.5f && scold < 0.2f) 0f else maxOf(blink(t, 4), 0.2f), PEACH)
                    stroke(C.INK, 4f); c.drawCircle(6f, -34f, 15f, p); c.drawCircle(33f, -36f, 15f, p); line(-9f, -36f, -32f, -30f, 4f); brow(4f, -56f, 11f, 22 * scold - 6, 5f); brow(34f, -58f, 10f, -22 * scold + 4, 5f)
                    mark(GRANNY, 0f, -156f)
                }
            }
            limb(42f, -172f, bx, by, 88f, -1f, 20f, C.LILAC); if (scold > 0.4f) limb(bx, by, bx + 14, by - 26, 10f, 0f, 9f, PEACH, 7f); hand(bx, by, 12f, PEACH)
        }
    }

    private fun Pen.baby(t: Float) {
        val m = mouth(BABY); val crying = during(t, 4f, 7.7f); val glee = during(t, 7.6f, 8.6f) + during(t, 14f, 15.9f); val fly = during(t, 11.05f, 11.6f, 0.1f)
        val kick = (crying + glee) * wave(t, 2.6f)
        at(560f + 14 * fly, 588f - 16 * fly - 8 * glee * abs(wave(t, 2f)), 3 * wave(t, 0.5f) - 14 * fly, 1f, flip = true) {
            blob(C.WHITE, 5f, -50f, -26f, 0f, -44f, 50f, -26f, 34f, -2f, -34f, -2f); limb(-26f, -16f, -52f, -8f - 10 * kick, 30f, 1f, 20f, PEACH); limb(26f, -16f, 54f, -8f + 10 * kick, 30f, -1f, 20f, PEACH)
            blob(C.PINK, 6f, -44f, -84f, 0f, -96f, 44f, -84f, 46f, -34f, 0f, -26f, -46f, -34f); ball(0f, -58f, 6f, 6f, C.WHITE, 3f)
            val up = maxOf(crying, glee, fly); limb(-36f, -74f, mix(-66f, -78f, up), mix(-50f, -108f + 14 * wave(t, 3f), up), 46f, 1f, 19f, C.PINK); hand(mix(-66f, -78f, up), mix(-50f, -108f + 14 * wave(t, 3f), up), 11f, PEACH)
            limb(36f, -74f, mix(66f, 84f, up), mix(-50f, -104f + 14 * wave(t, 3f, 0.5f), up), 46f, -1f, 19f, C.PINK); hand(mix(66f, 84f, up), mix(-50f, -104f + 14 * wave(t, 3f, 0.5f), up), 11f, PEACH)
            at(0f, -100f, -4 * m + 4 * crying * wave(t, 4f)) {
                flap(-70f, -30f, 82f, m, 44f, 0) {
                    blob(PEACH, 7f, -76f, -46f, -72f, -112f, -20f, -152f, 42f, -146f, 82f, -96f, 86f, -34f, 60f, 6f, 6f, 20f, -50f, 6f)
                    ball(-56f, -44f, 13f, 15f, PEACH, 5f); ball(50f, -46f, 15f, 11f, C.PINK, 0f); ball(-12f, -46f, 15f, 11f, C.PINK, 0f); ball(84f, -54f, 11f, 10f, PEACH, 5f)
                    if (crying > 0.4f) { arc(4f, -84f, 20f, -70f, 36f, -84f, 7f); arc(52f, -84f, 66f, -70f, 80f, -84f, 7f); for (i in 0..5) { val u = (t * 1.9f + i / 6f) % 1f; val s = if (i % 2 == 0) -1 else 1; ball(38f + s * (14 + 90 * u), -86f - 70 * u + 150 * u * u, 8f, 9f, C.SKY, 4f) } }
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
