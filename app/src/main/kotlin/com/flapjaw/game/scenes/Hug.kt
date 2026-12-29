package com.flapjaw.game.scenes

import com.flapjaw.game.ui.C
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

private const val CACTUS = 0; private const val BALLOON = 1
private const val GREEN = 0xFF4DB56A.toInt(); private const val BANG = 15f; private const val SPLAT = 16.9f

/** A cactus and a balloon on a first date. */
internal object Hug : Film("hug", 19800,
    Voice("cactus", 0xFF5CC97A.toInt(), 400, 2000, 4300, 6100, 7900, 9500, 10100, 11900),
    Voice("balloon", C.PINK, 2500, 4200, 6200, 8200, 12400, 13900, 15300, 18000)) {

    /** x, y, angle of each spine, from the foot of the cactus. */
    private val spines = floatArrayOf(-62f, -60f, 180f, -62f, -110f, 180f, 62f, -40f, 0f, 62f, -92f, 0f, 62f, -136f, 0f, -62f, -230f, 184f, -56f, -262f, 200f, 62f, -236f, -4f, 56f, -266f, -22f, -26f, -300f, -112f, 26f, -300f, -68f)

    /** The sun stands behind them, low. */
    override val light = Light(560f, 200f, 0xFFFFE9A8.toInt(), 0.24f, 0xFFC97AA0.toInt(), 0.36f, 0xFFFFF3C8.toInt(), 0xFF3E1238.toInt(), 0.6f)

    private val sky = Flat(-90f, -90f, 890f, 700f, 0.9f, solid = true) {
        tint(0f, -60f, 0f, 480f, 0xFFB2437E.toInt(), 0xFFF2685A.toInt(), 0xFFFF9E50.toInt(), 0xFFFFC96A.toInt(), 0xFFFFE6A0.toInt()); box(-90f, -90f, 890f, 700f, C.WHITE, 0f); plain()
        puff(560f, 250f, 480f, 420f, 0xFFFFE8A0.toInt(), 0.7f)
        gleam = 0.3f; for (i in 0..4) { val x = -20f + i * 210; val y = 90f + 50 * rnd(i); blob(if (i % 2 == 0) 0xFFFF8F70.toInt() else 0xFFE8668A.toInt(), 5f, x - 120, y, x - 30, y - 15, x + 60, y - 9, x + 130, y + 4, x + 20, y + 13) }
        ball(560f, 250f, 190f, 190f, 0xFFFFDC90.toInt(), 0f); ball(560f, 250f, 170f, 170f, CREAM, 0f); puff(530f, 210f, 170f, 170f, C.WHITE, 0.7f)
        // table mountains, paler the further they are
        for (k in 0..1) { tint(0f, 330f, 0f, 480f, if (k == 0) 0xFFF59A6A.toInt() else 0xFFDD6A5C.toInt(), 0xFFFFC27A.toInt())
            for (i in 0..2) { val x = -110f + i * 370 + k * 170; val h = 350f + 26 * rnd(i + k * 3) + 34 * k; poly(0xFFF08A60.toInt(), 6f, x, 500f, x + 26, h + 40, x + 44, h + 34, x + 56, h, x + 168, h - 4, x + 186, h + 32, x + 208, h + 40, x + 240, 500f) } }
        plain()
    }
    private val dunes = Flat(-120f, 340f, 920f, 700f, 0.9f) {
        gleam = 0.5f; tint(0f, 370f, 0f, 520f, 0xFFF89A4C.toInt(), 0xFFC95A3C.toInt()); blob(0xFFF08A45.toInt(), 8f, -160f, 640f, -100f, 420f, 120f, 382f, 330f, 430f, 520f, 640f); blob(0xFFF08A45.toInt(), 8f, 420f, 640f, 560f, 424f, 760f, 388f, 960f, 450f, 960f, 640f); plain()
        for (i in 0..2) { val x = floatArrayOf(60f, 716f, 790f)[i]; val s = floatArrayOf(0.8f, 1f, 0.6f)[i]; at(x, 440f, 0f, s) { rod(0f, 0f, 0f, -92f, 20f, 0xFF3C8A5A.toInt()); rod(0f, -34f, -28f, -38f, 13f, 0xFF3C8A5A.toInt()); rod(-28f, -38f, -28f, -66f, 13f, 0xFF3C8A5A.toInt()); rod(0f, -48f, 26f, -52f, 13f, 0xFF3C8A5A.toInt()); rod(26f, -52f, 26f, -78f, 13f, 0xFF3C8A5A.toInt()) } }
        gleam = 0.6f; tint(0f, 462f, 0f, 640f, 0xFFFFD060.toInt(), 0xFFF2A030.toInt(), 0xFFC9702C.toInt()); blob(C.MUSTARD, 9f, -200f, 760f, -190f, 474f, 60f, 462f, 330f, 470f, 620f, 461f, 1000f, 474f, 1000f, 760f); plain()
        for (i in 0..17) { val x = -80f + i * 56; val y = 486f + 130 * rnd(i); arc(x, y, x + 26, y - 9, x + 54, y, 4f, 0x3A9A4A20); arc(x, y + 4, x + 26, y - 5, x + 54, y + 4, 3f, 0x55FFF0B0) }
        for (i in 0..9) { val x = 20f + 800 * rnd(i + 30); val y = 500f + 90 * rnd(i + 40); ball(x, y, 7f + 6 * rnd(i), 5f + 3 * rnd(i), 0xFFC98048.toInt(), 4f) }
        // picnic
        shape(C.TOMATO, 6f) { moveTo(326f, 562f); quadTo(400f, 516f, 420f, 516f); lineTo(588f, 516f); quadTo(630f, 540f, 646f, 562f); quadTo(490f, 574f, 326f, 562f); close() }
        push(); c.clipPath(path); for (i in 0..7) line(396f + i * 30, 512f, 330f + i * 48, 572f, 9f, 0x66FFFFFF); for (i in 0..2) line(320f, 527f + i * 15, 650f, 527f + i * 15, 6f, 0x55FFFFFF); pop()
        arc(396f, 502f, 420f, 452f, 444f, 502f, 9f, BROWN); arc(396f, 500f, 420f, 450f, 444f, 500f, 4f, WOOD); box(388f, 500f, 452f, 542f, WOOD, 6f, 7f); for (i in 0..2) for (k in 0..4) line(394f + k * 12, 510f + i * 11, 401f + k * 12, 510f + i * 11, 4f, 0x887A3A18.toInt()); poly(C.WHITE, 4f, 430f, 497f, 462f, 500f, 456f, 524f, 442f, 512f)
    }
    private val near = Flat(-140f, 380f, 240f, 760f, 0.5f, 8f) { for (i in 0..8) { val x = -60f + i * 20; blob(0xFF5A2A4E.toInt(), 0f, x, 700f, x - 30 + i * 8, 560f, x - 60 + i * 18, 470f + 60 * rnd(i), x - 14 + i * 9, 570f) } }
    private val pinkRoom = Flat(-60f, -60f, 860f, 660f, 0.7f, solid = true) {
        tint(200f, 0f, 700f, 600f, 0xFFFFC4D2.toInt(), C.PINK, 0xFFD9608A.toInt()); box(-60f, -60f, 860f, 660f, C.PINK, 0f); plain()
        for (i in 0..17) at(462f, 120f, i * 20f) { poly(0x38FFFFFF, 0f, 0f, 0f, 900f, -80f, 900f, 80f) }; dots(-40f, -40f, 840f, 640f, 60f, 12f, 0x44FFFFFF)
    }

    override fun Pen.play(t: Float) {
        if (t in 14f..BANG) return closeUp(t)
        val hug = during(t, 12.1f, 14.9f, 0.5f); val alone = ease(t, SPLAT + 0.3f, 19f)
        push(); camera(400f + 8 * jolt(t, BANG, 1f) - 34 * hug - 30 * alone, 300f + 8 * jolt(t, BANG, 0.8f, 17f) - 8 * hug, 1.05f + 0.16f * during(t, 12.2f, 15.2f, 0.6f) + 0.07f * alone)
        flat(sky, 0.25f)
        plane(0.25f) { for (i in 0..2) { val x = 160f + 70 * i + 12 * t; val y = 140f + 22 * i + 8 * wave(t, 0.3f, i * 0.3f); val f = 7 * wave(t, 1.6f, i * 0.23f); arc(x - 14, y - f, x - 5, y - 6, x, y, 4f, 0xFF7A2A5A.toInt()); arc(x, y, x + 5, y - 6, x + 14, y - f, 4f, 0xFF7A2A5A.toInt()) } }
        glow(560f, 250f, 300f, 0xFFC97A20.toInt(), 0.5f + 0.06f * wave(t, 0.2f) - 0.4f * alone)
        flat(dunes)
        wind(t)
        shade(240f, 574f, 118f, 17f, 0.55f)
        if (hug > 0.02f) { glow(330f, 300f, 260f, 0xFFFF7A70.toInt(), 0.55f * hug); cactus(t, hug); balloon(t, hug) } else { balloon(t, 0f); cactus(t, 0f) }
        if (hug > 0f) { for (i in 0..6) { val u = (t * 0.5f + i / 7f) % 1f; val h = hug * sin(u * 3.1f); if (h > 0.03f) heart(330f + 46 * (i - 3) + 18 * wave(t, 0.8f, i * 0.3f), 230f - 220 * u, h * (0.6f + 0.5f * rnd(i)), if (i % 3 == 1) C.PINK else C.TOMATO, 14 * wave(t, 0.6f, rnd(i))) }
            for (i in 0..7) { val f = wave(t, 0.9f, rnd(i)); if (f > 0f) at(180f + 300 * rnd(i + 2), 130f + 300 * rnd(i + 11), 30 * t, f * hug) { star(C.WHITE, 0f, 15f, 4, 0.16f) } } }
        if (t in BANG..BANG + 0.22f) { glow(345f, 260f, 620f, C.WHITE, 1 - (t - BANG) * 3); bang(1 + (t - BANG) * 3) }
        if (t in BANG..SPLAT) { val u = (t - BANG) / 1.1f; sparks(345f, 260f, u, 420f, 0xFFFFF3C8.toInt(), 22, 9f)
            // the shock runs outwards, and shreds of rubber follow it
            if (u < 1f) { val r = 90 + 560 * u; stroke(C.WHITE.fade(0.5f * (1 - u)), 30 * (1 - u) + 2); c.drawCircle(345f, 260f, r, p); for (i in 0..11) { val a = i * 0.55f; val d = 300 * u * (0.5f + rnd(i)); at(345f + cos(a) * d, 260f + sin(a) * d + 330 * u * u, 700 * u * (rnd(i) + 0.3f), 1 - 0.5f * u) { blob(if (i % 3 == 0) C.TEAL else C.PINK, 4f, -13f, 0f, 0f, -8f, 14f, 2f, 0f, 9f) } } } }
        // tumbleweed crosses the silence
        if (t > 17.9f) { val u = t - 17.9f; val x = -60f + 480 * u; val hop = abs(wave(t, 0.9f)); shade(x, 562f, 34f - 10 * hop, 7f, 0.5f * (1 - 0.5f * hop)); puffs(x - 50, 560f, (u * 1.8f) % 1f, 16f, 0xFFFFE2A8.toInt(), 3); at(x, 522f - 52 * hop, 300 * u) { ball(0f, 0f, 35f, 35f, 0xFF8E4E22.toInt(), 5f); for (k in 0..7) { turn(45f); arc(-26f, -12f, 4f, 34f, 28f, -10f, 4f, if (k % 2 == 0) WOOD else 0xFFF0B060.toInt()); arc(-12f, 28f, 26f, 6f, 2f, -30f, 3f, 0xFFB8702F.toInt()) } } }
        dust(0f, 200f, 800f, 580f, 21, 0xFFFFE0A0.toInt(), 0.5f, vx = if (t in 7.4f..9.8f) -90f else -12f)
        flat(near, 1.6f)
        pop()
        if (alone > 0f) fog(-40f, 700f, 0xFF4A2A6E.toInt(), 0.5f * alone)
    }

    private fun Pen.closeUp(t: Float) {
        val out = ease(t, 14.3f, 14.75f); val fall = ease(t, 14.65f, 15.1f)
        push(); camera(400f + 3 * wave(t, 9f), 300f, 1f + 0.25f * ease(t, 14f, BANG))
        flat(pinkRoom, 0.4f); beam(620f, -160f, 420f, 460f, 420f, 0xFFFFE8C0.toInt(), 0.5f)
        blob(GREEN, 10f, -120f, 760f, -100f, 360f, 200f, 300f, 420f, 350f, 600f, 470f, 640f, 760f)
        for (i in 0..2) arc(-90f + i * 180, 470f + 30 * i, 60f + i * 170, 330f + 40 * i, 150f + i * 190, 640f, 9f, 0x550B7568)
        poly(CREAM, 9f, 372f, 366f, 462f, 100f, 446f, 392f); poly(0x33A85A2E, 0f, 420f, 372f, 462f, 100f, 446f, 392f)
        if (out > 0.9f) { val k = 1f + 0.4f * wave(t, 3f); glow(462f, 100f, 200f * k, 0xFFFFF0C0.toInt(), 0.9f); at(462f, 100f, t * 90, 2.6f * k) { star(C.WHITE, 0f, 34f, 4, 0.1f); turn(45f); star(C.WHITE, 0f, 19f, 4, 0.12f) } }
        at(mix(438f, 470f, out) + 170 * fall, mix(190f, 92f, out) + 620 * fall * fall, 17f + 12 * wave(t, 5f) * (1 - out) + 160 * fall, 1 - 0.1f * jolt(t, 14.62f, 0.3f, 6f), 1 + 0.12f * jolt(t, 14.62f, 0.3f, 6f)) { poly(WOOD, 10f, -70f, 74f, -56f, -84f, 56f, -84f, 70f, 74f); poly(0xFFE8A868.toInt(), 4f, -56f, -84f, -50f, -94f, 50f, -94f, 56f, -84f); for (i in 0..8) ball((rnd(i) - 0.5f) * 96, (rnd(i + 5) - 0.5f) * 130, 4f + 5 * rnd(i + 2), 3f + 4 * rnd(i + 7), BROWN, 0f) }
        if (t > 14.6f) sparks(455f, 120f, (t - 14.62f) / 0.4f, 150f, C.WHITE, 9, 8f)
        pop()
    }

    private fun Pen.wind(t: Float) {
        if (t !in 7.4f..9.8f) return
        val a = during(t, 7.4f, 9.8f, 0.3f)
        for (i in 0..9) { val x = 1000 - ((t - 7.4f) * 900 + i * 330) % 1300; val y = 70f + i * 46; val q = C.WHITE.fade(a * (0.45f + 0.5f * rnd(i))); val w = 3f + 4 * rnd(i); arc(x, y, x + 90, y - 24, x + 150, y, w, q); arc(x + 150, y, x + 172, y + 16, x + 150, y + 22, w, q) }
        for (i in 0..6) { val x = 900 - ((t - 7.4f) * 700 + i * 210) % 1000; at(x, 180f + 340 * rnd(i) + 26 * wave(t, 1.1f, rnd(i)), t * 500 + i * 60) { blob(if (i % 2 == 0) C.TOMATO else C.LILAC, 3f, -9f, 0f, 0f, -6f, 9f, 0f, 0f, 6f) } }
        puffs(430f, 560f, (t * 1.2f) % 1f, 30f * a, 0xFFFFD890.toInt(), 6, 2f)
    }
    private fun Pen.bang(s: Float) = at(345f, 260f, 12f, s) { star(C.TOMATO, 10f, 236f, 12, 0.52f); star(C.MUSTARD, 8f, 182f, 12, 0.52f); star(C.WHITE, 8f, 128f, 12, 0.52f) }

    private fun Pen.cactus(t: Float, hug: Float) {
        val m = mouth(CACTUS); val offer = during(t, 4.2f, 7.4f, 0.4f); val dodge = during(t, 7.8f, 9.7f, 0.35f); val dressed = t > 11.7f; val sad = ease(t, BANG, 15.4f)
        val nervous = during(t, 0.2f, 2.3f)
        val deg = -3 + 2 * wave(t, 0.4f) - 20 * dodge + 6 * hug + 5 * nervous * wave(t, 1.4f)
        at(240f, 545f + if (t in 10.1f..11.7f) -abs(wave(t, 1.6f)) * 10 else 0f, deg, (1 - 0.22f * dodge), 1 + 0.08f * dodge - 0.02f * m) {
            // far arm: bouquet
            var bx = 118f; var by = -186f
            bx = mix(bx, 150f, offer); by = mix(by, -160f + 5 * wave(t, 1f), offer); bx = mix(bx, 30f, dodge); by = mix(by, -330f, dodge); bx = mix(bx, 178f, hug); by = mix(by, -190f, hug)
            bx = mix(bx, 146f, sad); by = mix(by, -170f, sad)
            var ax = -112f; var ay = -176f
            ax = mix(ax, -96f, nervous); ay = mix(ay, -200f + 8 * wave(t, 2.6f), nervous); ax = mix(ax, -70f, dodge); ay = mix(ay, -340f, dodge); ax = mix(ax, 150f, hug); ay = mix(ay, -110f, hug)
            val arms = { limb(-50f, -110f, ax, ay, 120f, 1f, 32f, GREEN); ball(ax, ay, 19f, 19f, GREEN, 5f); limb(50f, -92f, bx, by, 128f, -1f, 32f, GREEN); ball(bx, by, 19f, 19f, GREEN, 5f) }
            if (dodge > 0.1f) arms()
            // body
            blob(C.TOMATO, 6f, -74f, 6f, -56f, -30f, 56f, -30f, 74f, 6f, 58f, 34f, -58f, 34f); box(-82f, -34f, 82f, -10f, C.TOMATO, 7f, 6f); for (i in 0..4) ball(-46f + i * 23, 12f, 6f, 6f, 0xFFFFB060.toInt(), 0f)
            at(0f, 0f, 0f, 1f) {
                flap(-56f, -188f, 58f, m, 34f, 4) {
                    blob(GREEN, 7f, -56f, -34f, -62f, -140f, -58f, -262f, 0f, -304f, 58f, -262f, 62f, -140f, 56f, -34f, 0f, -26f)
                    for (k in -1..1) { arc(k * 30f, -34f, k * 38f, -160f, k * 26f, -292f, 7f, 0x4A0B7568); arc(k * 30f - 5, -34f, k * 38f - 5, -160f, k * 26f - 4, -290f, 3f, 0x40D8FFC0) }
                    for (i in spines.indices step 3) spine(i, t)
                    // face looks right, at the date
                    val lid = maxOf(blink(t, 2), if (hug > 0.5f) 1f else 0.14f * sad); val lx = if (t < 1.8f) 0.4f else 0.8f; val r = 16f + 7 * dodge
                    if (hug > 0.6f) { glad(6f, -238f, 14f); glad(42f, -238f, 12f) } else { eye(4f, -238f, r, lx, 0.1f - 0.4f * nervous, lid, GREEN); eye(42f, -238f, r, lx, 0.1f - 0.4f * nervous, lid, GREEN) }
                    brow(2f, -264f - 6 * dodge, 13f, -16f * (dodge + nervous + sad), 7f); brow(44f, -264f - 6 * dodge, 12f, 16f * (dodge + nervous + sad), 7f)
                    ball(60f, -216f, 13f, 10f, PINE, 4f); ball(56f, -220f, 4f, 3f, 0x99FFFFFF.toInt(), 0f); puff(24f, -210f, 17f, 11f, C.TOMATO, 0.4f)
                    // flower behind the ear, bow tie below
                    at(-26f, -290f, -20f) { turn(20 * follow(t, 9.4f, 1.6f) - 20 * during(t, 7.6f, 9.5f, 0.2f)); flower(0f, 0f, 1.5f, C.PINK) }
                    poly(C.MUSTARD, 5f, 8f, -160f, -18f, -176f, -18f, -142f); poly(C.MUSTARD, 5f, 8f, -160f, 34f, -176f, 34f, -142f); ball(8f, -159f, 7f, 7f, C.MUSTARD, 4f)
                    if (nervous + dodge > 0.4f) { val u = (t * 1.3f) % 1f; bead(-34f, -250f + 60 * u, 1.2f) }
                    mark(CACTUS, 0f, -318f)
                }
            }
            if (dodge <= 0.1f) arms()
            if (t < 11f && dodge < 0.5f) at(bx, by - 8, 8f) { for (i in -1..1) { line(0f, 0f, i * 18f, -46f, 5f, PINE); flower(i * 20f, -52f - (if (i == 0) 10 else 0), 1f, if (i == 0) C.TOMATO else C.LILAC) }; ball(0f, 6f, 18f, 17f, GREEN, 5f) }
            if (sad > 0.5f && t > SPLAT) scrap(t, bx, by - 6)
        }
    }

    private fun Pen.spine(i: Int, t: Float) {
        val at = 10.1f + i / 3 * 0.15f; val lost = i == 21 && t > 14f
        at(spines[i], spines[i + 1], spines[i + 2]) {
            poly(CREAM, 4f, -3f, -5f, 27f, 0f, -3f, 5f)
            if (t > at && !lost) { val k = spring(t, at, at + 0.2f); at(16f + 40 * (1 - k), 0f) { poly(WOOD, 4f, -10f, -9f, 13f, -12f, 13f, 12f, -10f, 9f) } }
        }
    }

    private fun Pen.balloon(t: Float, hug: Float) {
        val m = mouth(BALLOON)
        if (t < 14.9f) {
            val near = during(t, 6.2f, 9.7f, 0.6f); val blown = during(t, 7.7f, 9.5f, 0.3f)
            var x = mix(960f, 575f, ease(t, 0.9f, 2.6f)); x = mix(x, 452f, near) - 34 * blown * (0.7f + 0.3f * wave(t, 1.7f)); x = mix(x, 372f, hug)
            val y = 285f + 12 * wave(t, 0.45f) - 14 * hug
            // the handbag that keeps her on the ground
            val bag = mix(x + 26 + 60 * near, 480f, hug * 0.6f); val hop = if (t in 0.9f..2.6f) abs(wave(t, 1.8f)) * 22 else 0f
            shade(bag, 548f, 36f - hop * 0.6f, 8f, 0.5f)
            arc(x + 6, y + 112, x + 50, y + 180, bag, 500f - hop, 4f)
            at(bag, 532f - hop) { arc(-16f, -28f, 0f, -54f, 16f, -28f, 5f); box(-28f, -30f, 28f, 12f, C.TEAL, 5f, 6f); ball(0f, -12f, 5f, 5f, C.MUSTARD, 3f) }
            val lean = -14 * blown - 7 * near + 4 * wave(t, 0.45f, 0.2f)
            at(x, y, lean, 1 - 0.06f * hug, 1 + 0.04f * hug) { face(t, m, blown, hug); mark(BALLOON, 0f, -150f)
                val wv = during(t, 2.6f, 4f); val clap = during(t, 4.8f, 6.2f)
                val ax = mix(mix(-78f, -118f, wv), -42f, clap); val ay = mix(mix(128f, 20f + 16 * wave(t, 2.6f), wv), 112f + 5 * wave(t, 4f), clap)
                if (hug < 0.3f) { limb(-46f, 84f, ax, ay, 84f, 1f, 11f, C.PINK); hand(ax, ay, 11f, C.WHITE); limb(48f, 84f, mix(84f, -16f, clap), mix(134f, 114f, clap), 78f, -1f, 11f, C.PINK); hand(mix(84f, -16f, clap), mix(134f, 114f, clap), 11f, C.WHITE) }
                else { limb(-46f, 84f, -130f, 60f, 90f, 1f, 11f, C.PINK); hand(-130f, 60f, 11f, C.WHITE) }
            }
        } else if (t < SPLAT) {
            // loose and very fast; ends where the cactus holds out his arm
            val u = ((t - BANG) / (SPLAT - BANG)).coerceIn(0f, 1f); val v = 1 - u
            val x = 400f + 270 * sin(u * 15f + 3.4f) * (0.35f + 0.65f * v) - 20 * u; val y = 250f + 150 * sin(u * 22f) * v + 100 * u
            for (i in 1..10) { val w = (u - i * 0.018f).coerceAtLeast(0f); val q = 1 - w; puff(400f + 270 * sin(w * 15f + 3.4f) * (0.35f + 0.65f * q) - 20 * w, 250f + 150 * sin(w * 22f) * q + 100 * w, 40f - 2.6f * i, 36f - 2.6f * i, C.WHITE, 0.85f - 0.07f * i) }
            at(x, y, u * 1500, mix(0.85f, 0.42f, u)) { face(t, m, 1f, 0f); mark(BALLOON, 0f, -120f) }
        }
    }

    /** What is left of her, over his arm. */
    private fun Pen.scrap(t: Float, x: Float, y: Float) {
        val m = mouth(BALLOON); val d = jolt(t, SPLAT, 0.8f, 4f)
        at(x + 8, y - 2, 4 * wave(t, 0.6f)) {
            blob(C.PINK, 6f, -44f, -6f, 0f, -16f, 40f, -6f, 50f, 44f + 8 * d, 36f, 96f, 22f, 62f, 6f, 108f + 10 * d, -10f, 60f, -28f, 84f, -46f, 42f)
            arc(20f, 100f, 40f, 130f, 16f, 150f, 4f)
            at(2f, 26f, 6f, 0.72f, 0.4f) { face(t, m, 0f, 0f) }
            mark(BALLOON, 0f, -40f)
        }
    }

    private fun Pen.face(t: Float, m: Float, fear: Float, hug: Float) = at(0f, 0f, 3 * m, 1f, flip = true) {
        poly(C.PINK, 5f, -6f, 104f, -20f, 126f, 14f, 126f, 4f, 104f)
        flap(-90f, 28f, 91f, m, 34f, 4) {
            blob(C.PINK, 7f, 0f, -108f, 66f, -84f, 98f, -14f, 78f, 58f, 0f, 108f, -78f, 58f, -98f, -14f, -66f, -84f)
            puff(-34f, -52f, 46f, 42f, C.WHITE, 0.6f); arc(-72f, -50f, -60f, -76f, -40f, -86f, 9f, C.WHITE); ball(-77f, -34f, 5f, 6f, C.WHITE, 0f); arc(84f, 34f, 70f, 66f, 40f, 88f, 5f, 0x77FFF3C8)
            puff(20f, 10f, 24f, 16f, C.TOMATO, 0.6f)
            val tired = t > SPLAT; val lid = if (tired) 0.45f else blink(t, 3)
            if (hug > 0.6f) { glad(28f, -24f, 17f); glad(74f, -24f, 14f) }
            else {
                val r = 20f + 5 * fear; eye(26f, -28f, r, 0.8f, 0f, lid, C.PINK); eye(72f, -28f, r - 2, 0.8f, 0f, lid, C.PINK)
                for (i in -1..1) { line(26f + i * 11, -28f - r + abs(i) * 4, 26f + i * 17, -28f - r - 12 + abs(i) * 4, 4f); line(72f + i * 10, -28f - r + 2 + abs(i) * 4, 72f + i * 16, -28f - r - 10 + abs(i) * 4, 4f) }
            }
            // sun hat
            at(-14f, -98f, -8f + 16 * follow(t, 9.4f, 1.8f) - 13 * during(t, 7.7f, 9.5f, 0.2f)) { blob(C.TEAL, 6f, -72f, 8f, -34f, -4f, -26f, -40f, 24f, -42f, 34f, -4f, 74f, 8f, 0f, 18f); box(-28f, -14f, 34f, -2f, CREAM, 4f); val f = 5 * wave(t, 1.1f); poly(CREAM, 3f, -26f, -12f, -56f, -4f + f, -62f, 10f + f, -48f, 6f + f, -26f, -3f) }
        }
    }

    override fun Band.score() {
        // bossa on vibraphone, F
        val b = 60f / 126; val roots = intArrayOf(41, 38, 43, 36); val chords = arrayOf(intArrayOf(57, 60, 64), intArrayOf(57, 60, 65), intArrayOf(58, 62, 65), intArrayOf(58, 62, 64))
        for (bar in 0..10) { val at = bar * 4 * b; val k = bar % 4
            for (s in floatArrayOf(0f, 1.5f, 2f, 3.5f)) note(at + s * b, (roots[k] + if (s == 2f || s == 3.5f) 7 else 0).toFloat(), b * 0.6f, 0.5f, Inst.BASS)
            for (s in floatArrayOf(0f, 1f, 2.5f, 3.5f)) for (q in chords[k]) note(at + s * b, q.toFloat(), b * 0.4f, 0.12f, Inst.PLUCK)
            for (s in 0..7) hat(at + s * b / 2, if (s % 2 == 0) 0.07f else 0.12f, 0.07f); for (s in floatArrayOf(0f, 1.5f, 3f)) block(at + s * b, 79f, 0.12f) }
        tune(0f, b, 0.3f, Inst.VIBES, 72, -1, 76, 74, 72, -1, 69, -1, 70, -1, 74, 72, 70, -1, 67, -1, 72, -1, 76, 79, 77, -1, 74, -1, 70, 74, 77, 76, 72, -1, -1, -1, 72, 76, 79, 81, 77, -1, 74)
        dip(7.6f, 9.6f, 0.25f); dip(14f, 19.8f)
        for (i in 0..4) pop(1f + i * 0.28f, 0.2f, 180f); ding(4.5f, 84f, 0.2f)
        hiss(7.3f, 2.6f, 500f, 1500f, 0.9f, 0.55f, true); squeak(8f, 1.2f, 500f, 900f, 0.12f)
        for (i in 0..10) pop(10.1f + i * 0.15f, 0.7f, 330f + i * 25)
        tune(12.2f, 0.11f, 0.2f, Inst.VIBES, 77, 81, 84, 89, 93)
        // the cork comes off
        sweep(14f, 0.95f, 260f, 1050f, 0.25f, Inst.WAIL); for (i in 0..3) squeak(14.05f + i * 0.13f, 0.08f, 700f + i * 90, 900f + i * 100, 0.2f); pop(14.62f, 0.8f); ding(14.78f, 100f, 0.2f)
        crash(BANG, 1.3f); hiss(BANG, 0.25f, 5000f, 900f, 1.2f, 0f)
        sweep(BANG + 0.2f, 1.6f, 520f, 170f, 0.4f, Inst.REED, 3f, 21f); hiss(BANG + 0.2f, 1.7f, 3000f, 1200f, 0.35f, 0.2f, true); splash(SPLAT, 0.3f); thud(SPLAT, 0.5f)
        hiss(17.6f, 2.1f, 500f, 800f, 0.3f, 0.55f, true); for (i in 0..3) block(18.2f + i * 0.38f, 60f, 0.25f); tune(18.4f, 0.3f, 0.25f, Inst.VIBES, 65, 64, 60, -1)
    }
}
