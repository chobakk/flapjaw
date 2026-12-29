package com.flapjaw.game.scenes

import com.flapjaw.game.ui.C
import kotlin.math.floor

private const val BEAR = 0; private const val EXAMINER = 1
private const val ORANGE = 0xFFFF9A3D.toInt(); private const val FUR = 0xFFB9652F.toInt()
private const val GO = 4.3f; private const val CLIFF = 12.3f; private const val DROP = 14.2f; private const val LAND = 16.7f

/** A bear takes his driving test. The examiner's tall hair collects everything he hits. */
internal object Driving : Film("driving", 22500,
    Voice("bear", ORANGE, 2600, 3900, 10300, 12200, 14300, 16300, 19700, 21400),
    Voice("examiner", C.PINK, 500, 2500, 6200, 8300, 14600, 16300, 17700, 19700)) {

    private fun road(t: Float) = if (t < GO) 0f else { val u = t - GO; 230 * u + 62 * u * u }

    /** A bright morning; the sun stands ahead of them, over the bonnet. */
    override val light = Light(660f, 60f, 0xFFFFE48A.toInt(), 0.2f, 0xFF5668C8.toInt(), 0.3f, 0xFFFFF6D0.toInt(), 0xFF140E3A.toInt(), 0.5f)
    /** The car park, much later the same morning by the look of the sky. */
    private val evening = Light(120f, 40f, 0xFFFFC46A.toInt(), 0.24f, 0xFF6A4AA8.toInt(), 0.36f, 0xFFFFE2A0.toInt(), 0xFF1A0A34.toInt(), 0.6f)

    private val sky = Flat(-90f, -90f, 890f, 700f, 0.8f, solid = true) {
        tint(0f, -60f, 0f, 480f, 0xFF4FA4E8.toInt(), C.SKY, 0xFFE8F4E8.toInt(), 0xFFFFE8B8.toInt()); box(-100f, -100f, 900f, 720f, C.SKY, 0f); plain(); gleam = 0.2f
        puff(650f, 120f, 420f, 380f, 0xFFFFF0A8.toInt(), 0.8f); tint(610f, 70f, 690f, 170f, 0xFFFFE87A.toInt(), C.MUSTARD); ball(650f, 120f, 56f, 56f, C.MUSTARD, 7f); plain()
        for (i in 0..5) cloud(60f + i * 150, 250f + 40 * rnd(i), 0.5f + 0.3f * rnd(i + 3), 0xFFDCEFFA.toInt(), 3f)
        blob(0xFF9CC4DC.toInt(), 3f, -140f, 480f, -40f, 330f, 60f, 360f, 150f, 290f, 260f, 370f, 380f, 310f, 500f, 370f, 620f, 300f, 740f, 360f, 860f, 310f, 980f, 480f); fog(480f, 270f, 0xFFF4F4DC.toInt(), 0.7f)
    }
    private val hills = Array(2) { k -> Flat(-256f, 240f, 256f, 520f, 0.9f) {
        gleam = 0.3f; tint(0f, 262f, 0f, 500f, if (k == 0) 0xFFCDE85A.toInt() else 0xFFAAD860.toInt(), if (k == 0) 0xFF86B43A.toInt() else 0xFF6EA244.toInt()); blob(C.LIME, 6f, -240f, 500f, -120f, 330f, 0f, 262f, 130f, 336f, 240f, 500f); plain(); push(); c.clipPath(android.graphics.Path(path))
        for (i in 0..5) arc(-210f + i * 30, 520f, -90f + i * 26, 380f, -30f + i * 24, 300f + 6 * i, 5f, 0x2A3A7A20); fog(500f, 330f, 0xFFF4F0C0.toInt(), 0.5f); pop()
        if (k == 0) { at(60f, 300f, 6f) { box(-20f, -16f, 20f, 14f, C.WHITE, 4f); poly(C.TOMATO, 4f, -27f, -14f, 0f, -36f, 27f, -14f); box(-5f, -4f, 5f, 14f, BROWN, 0f) } } else for (i in 0..3) at(-60f + i * 34, 316f - 12 * i + 5 * i * i, 0f, 0.34f) { box(-7f, -40f, 7f, 20f, BROWN, 4f); blob(0xFF2F9A7A.toInt(), 5f, -30f, -36f, -34f, -90f, 0f, -140f, 34f, -90f, 30f, -36f) }
    } }
    private val tree = Flat(-66f, -184f, 66f, 30f, 1.3f) {
        tint(-9f, 0f, 9f, 0f, 0xFF6A3018.toInt(), 0xFFC47A48.toInt()); box(-9f, -60f, 9f, 20f, BROWN, 6f); tint(-46f, -40f, 50f, -160f, 0xFF087A70.toInt(), C.TEAL, 0xFF6AD0A0.toInt()); blob(C.TEAL, 6f, -46f, -56f, -52f, -110f, 0f, -168f, 50f, -112f, 46f, -56f, 0f, -44f); plain()
        blob(0x26FFFFC0, 0f, 0f, -156f, 40f, -112f, 30f, -72f, 8f, -100f); for (i in 0..7) ball(-28f + 58 * rnd(i), -130f + 70 * rnd(i + 5), 4f, 4f, C.TOMATO, 2f)
    }
    private val ground = Flat(-100f, 426f, 900f, 720f, 1f) {
        tint(0f, 440f, 0f, 700f, 0xFFD4EC60.toInt(), 0xFF8CB83A.toInt()); box(-120f, 440f, 920f, 760f, C.LIME, 7f)
        tint(0f, 462f, 0f, 572f, 0xFF7464C0.toInt(), DUSK, 0xFF473888.toInt()); box(-120f, 462f, 920f, 572f, DUSK, 0f); plain(); box(-120f, 462f, 920f, 468f, 0x55FFF0C0, 0f); box(-120f, 566f, 920f, 574f, 0x44140E3A, 0f)
    }
    private val grass = Flat(-90f, -84f, 90f, 20f, 0.6f, blur = 3.4f) { for (i in 0..16) at(-70f + i * 8.6f, 20f, -26f + 52 * rnd(i)) { blob(if (i % 3 == 0) PINE else 0xFF4C8A2A.toInt(), 0f, -7f, 0f, -4f, -40f - 40 * rnd(i + 2), 0f, -70f - 26 * rnd(i + 2), 5f, -40f, 7f, 0f) }; for (i in 0..2) flower(-44f + i * 42, -60f + 16 * (i % 2), 1.2f, if (i == 1) C.WHITE else C.PINK) }
    /** The country from much too far up. */
    private val below = Flat(-200f, 330f, 1000f, 760f, 0.6f) {
        gleam = 0.15f; box(-300f, 400f, 1100f, 800f, C.LIME, 0f); push(); c.clipRect(-300f, 400f, 1100f, 800f)
        for (y in 0..5) for (x in -6..6) { val a = 1f + y * 0.5f; val b = a + 0.5f; val t0 = 400f + y * y * 9; val b0 = 400f + (y + 1) * (y + 1) * 9; val n = intArrayOf(0xFFC6E05A.toInt(), 0xFF9CCB50.toInt(), 0xFFF0D870.toInt(), 0xFF7CB858.toInt(), 0xFFE8B860.toInt(), 0xFF5CA878.toInt()); poly(n[(rnd(y * 17 + x) * 5.9f).toInt()], 2f, 400 + x * 90 * a, t0, 400 + (x + 1) * 90 * a - 5, t0, 400 + (x + 1) * 90 * b - 5, b0 - 3, 400 + x * 90 * b, b0 - 3) }
        stroke(0xFF8AD0F0.toInt(), 12f); path.rewind(); path.moveTo(260f, 396f); path.cubicTo(420f, 440f, 300f, 500f, 480f, 560f); path.cubicTo(620f, 610f, 560f, 700f, 700f, 800f); c.drawPath(path, p); pop(); fog(396f, 520f, 0xFFE8F4E8.toInt(), 0.9f)
    }
    private val town = Flat(-90f, -90f, 890f, 720f, 0.9f, solid = true) {
        tint(0f, -60f, 0f, 380f, 0xFFE8785A.toInt(), 0xFFFFB45A.toInt(), 0xFFFFDC90.toInt()); box(-100f, -100f, 900f, 720f, 0xFFFFC766.toInt(), 0f); plain(); gleam = 0.35f
        puff(120f, 180f, 420f, 380f, 0xFFFFF4B0.toInt(), 0.9f); ball(120f, 170f, 46f, 46f, 0xFFFFF0A0.toInt(), 0f); for (i in 0..4) cloud(80f + i * 190, 60f + 70 * rnd(i), 0.6f + 0.4f * rnd(i + 1), 0xFFFFC098.toInt(), 4f)
        for (i in 0..11) { val h = 190f + 120 * rnd(i + 20); box(i * 84f - 110, 370f - h, i * 84f - 40, 380f, 0xFFE8926A.toInt(), 3f) }; fog(380f, 120f, 0xFFFFD890.toInt(), 0.65f)
        for (i in 0..5) { val h = 150f + 120 * rnd(i); val k = if (i % 2 == 0) C.PINK else C.LILAC; tint(0f, 370f - h, 0f, 380f, blend(k, C.WHITE, 0.2f), blend(k, 0xFF6A3A90.toInt(), 0.35f)); box(i * 150f - 60, 370f - h, i * 150f + 74, 384f, k, 7f); plain(); box(i * 150f - 66, 364f - h, i * 150f + 80, 376f - h, blend(k, C.WHITE, 0.3f), 5f)
            for (q in 0..8) { val x = i * 150f - 40 + q % 3 * 36; val y = 392f - h + q / 3 * 48; if (y < 330f) { val on = rnd(i * 9 + q) > 0.35f; box(x, y, x + 20, y + 28, if (on) CREAM else 0xFF7A6AB0.toInt(), 3f); if (on) puff(x + 10, y + 14, 24f, 26f, 0xFFFFE890.toInt(), 0.35f) else line(x + 4, y + 20, x + 14, y + 5, 3f, 0x66FFFFFF) } } }
        gleam = 0.6f; tint(0f, 372f, 0f, 640f, 0xFF7A5AB0.toInt(), DUSK, 0xFF3A2C78.toInt()); box(-100f, 372f, 900f, 740f, DUSK, 7f); plain(); box(-100f, 372f, 900f, 384f, 0xFF9A84C8.toInt(), 5f)
        for (i in 0..3) { val x = -60f + i * 306; poly(C.WHITE, 0f, x - 5, 392f, x + 5, 392f, x - 34 + i * 14, 580f, x - 50 + i * 14, 580f) }; puff(180f, 420f, 420f, 60f, 0xFFFFC070.toInt(), 0.5f)
    }
    /** The bodywork, all but the back door. */
    private val body = Flat(-216f, -112f, 226f, 4f, 1.2f) {
        tint(0f, -100f, 0f, -8f, 0xFF5CD8C0.toInt(), C.TEAL, 0xFF0A7A72.toInt()); shape(C.TEAL, 6f) { moveTo(-196f, -8f); lineTo(-200f, -74f); quadTo(-196f, -98f, -160f, -100f); lineTo(118f, -100f); quadTo(180f, -92f, 206f, -58f); quadTo(214f, -30f, 206f, -8f); close() }
        box(0f, -92f, 112f, -20f, C.TEAL, 5f, 8f); plain(); box(12f, -80f, 32f, -73f, C.WHITE, 3f, 3f)
        line(-186f, -92f, 116f, -94f, 5f, 0x99FFFFFF.toInt()); arc(122f, -93f, 172f, -86f, 198f, -58f, 4f, 0x88FFFFFF.toInt()); for (x in floatArrayOf(-120f, 124f)) { puff(x, -4f, 60f, 44f, light.drop, 0.7f) }
        tint(0f, -26f, 0f, -8f, C.WHITE, 0xFFF4F0FF.toInt(), 0xFF9A94C8.toInt()); box(-206f, -26f, 214f, -8f, C.WHITE, 5f, 8f); plain(); ball(196f, -56f, 15f, 17f, C.WHITE, 5f); ball(197f, -56f, 11f, 13f, C.MUSTARD, 0f); ball(193f, -61f, 4f, 4f, C.WHITE, 0f)
        // learner plate: a seedling, not a letter
        box(134f, -84f, 172f, -46f, C.WHITE, 5f); line(153f, -52f, 153f, -68f, 4f); ball(146f, -70f, 7f, 5f, C.LIME, 3f); ball(160f, -73f, 7f, 5f, C.LIME, 3f)
    }
    private val door = Flat(-6f, -6f, 112f, 84f, 1.2f) { tint(0f, 0f, 0f, 90f, 0xFF50CDB6.toInt(), C.TEAL, 0xFF0A7A72.toInt()); box(0f, 0f, 104f, 76f, C.TEAL, 5f, 8f); plain(); box(12f, 14f, 32f, 21f, C.WHITE, 3f, 3f) }

    override fun Pen.play(t: Float) { when { t < CLIFF -> drive(t); t < LAND - 0.35f -> air(t); else -> park(t) } }

    private fun Pen.drive(t: Float) {
        val x = road(t); val moving = ease(t, GO, GO + 0.6f); val go = during(t, GO, 5.6f)
        push(); camera(400f - 26 * go, 300f + 5 * jolt(t, 5.5f, 0.4f) + 9 * jolt(t, 8.42f, 0.7f), 1.12f + 0.06f * during(t, 0.3f, 4f, 0.5f) - 0.05f * during(t, 5.4f, 12.3f, 1.2f) + 0.04f * during(t, 8.35f, 9.4f, 0.12f), 1.6f * jolt(t, 8.42f, 0.6f, 6f))
        flat(sky, 0.1f)
        plane(0.3f) { for (i in 0..3) cloud(wrap(i * 300f - x * 0.05f - 6 * t, 1200f), 70f + 50 * rnd(i), 0.8f + 0.4f * rnd(i + 4)) }
        plane(0.5f) { for (i in 0..3) at(wrap(i * 330f - x * 0.18f, 1320f), 0f) { put(hills[i % 2]) } }
        plane(0.8f) { for (i in 0..5) at(wrap(i * 210f - x * 0.55f, 1260f), 446f, 1.5f * wave(t, 0.4f, rnd(i)) - 5 * moving, 0.8f + 0.4f * rnd(i)) { put(tree) } }
        put(ground)
        for (i in 0..5) { val h = wrap(i * 200f - x, 1200f); box(h - 12 * moving, 512f, h + 90 + 12 * moving, 524f, C.WHITE, 0f, 4f) }
        for (i in 0..7) { val h = wrap(i * 150f + 40 * rnd(i) - x, 1200f); arc(h - 10, 612f, h - 14, 596f, h - 18, 590f, 5f, PINE); arc(h, 612f, h, 590f, h + 4, 584f, 5f, PINE) }
        // what is on the road
        for (i in 0..2) { val hit = 5.35f + i * 0.33f; if (t < hit) { val u = road(hit) - x + 520; if (u < 1000) { shade(u, 476f, 34f, 8f); cone(u, 470f, 0f, 1f) } } else if (i != 1 && t < hit + 1.2f) { val u = t - hit; cone(520f - 330 * u, 470f - 620 * u + 700 * u * u, 500 * u, 1f) }; sparks(520f - 200 * (t - hit), 440f, (t - hit) / 0.35f, 90f, C.WHITE, 9, 6f, i * 9) }
        // hen house
        val coop = road(8.35f) - x + 560
        if (t < 8.45f && coop < 1000) { shade(coop + 65, 482f, 100f, 14f); box(coop, 330f, coop + 130, 480f, C.TOMATO, 7f); for (i in 1..4) line(coop + i * 26, 336f, coop + i * 26, 478f, 3f, 0x55701010); ball(coop + 65, 400f, 28f, 28f, NIGHT, 0f); hen(coop + 65, 408f, 0.8f, t); poly(CREAM, 7f, coop - 22, 334f, coop + 65, 262f, coop + 152, 334f); line(coop - 14, 332f, coop + 65, 268f, 4f, C.WHITE) }
        // the edge
        val edge = road(CLIFF) - x + 330
        if (edge < 900) { box(edge, 430f, 1400f, 700f, 0xFFCFE8F0.toInt(), 0f); fog(700f, 470f, C.SKY, 1f, edge, 1400f); fog(440f, 720f, 0xFF7A4A2A.toInt(), 0.9f, edge - 16, edge); line(edge - 20, 462f, edge, 462f, 5f, PINE); at(edge - 60, 482f, 5 * wave(t, 3f)) { rod(0f, 0f, 0f, -90f, 9f, WOOD); poly(C.MUSTARD, 7f, 0f, -170f, 44f, -120f, 0f, -72f, -44f, -120f); line(0f, -146f, 0f, -116f, 9f); ball(0f, -98f, 3f, 3f, C.INK, 0f) } }
        val rev = during(t, 3.6f, GO, 0.1f); val bump = 7 * jolt(t, 5.4f, 0.8f, 9f) + 13 * jolt(t, 8.45f, 0.7f, 8f) + 3 * moving * wave(t, 6.1f); val cx = 380f + 190 * (ease(t, GO, 5f) - ease(t, 5f, 6.2f)) * 0.4f
        shade(cx + 4, 512f, 270f, 20f, 0.7f)
        if (t in 3.6f..6f) for (i in 0..5) { val u = (t * 1.7f + i / 6f) % 1f; puff(160f - 150 * u - 60 * go, 456f - 44 * u, 16f + 46 * u, 13f + 34 * u, 0xFFF4F0FF.toInt(), 0.9f * (1 - u)) }
        if (t in GO..5.6f) for (s in 0..1) puffs(cx - 150 + 244 * s, 508f, (t - GO - 0.1f * s) / 0.9f, 22f, 0xFFE8DCC8.toInt(), 6, 2f, s * 6)
        at(cx, 470f + bump + 2.5f * wave(t, 12f) * (rev + 0.2f), -7 * during(t, GO, 5.2f) + bump * 0.25f) { car(t, x, moving) }
        burst(t)
        // the air tears past, then what grows at the roadside
        if (moving > 0.9f) for (i in 0..8) { val h = wrap(i * 127f - x * 1.7f, 1100f); val y = 60f + 47 * i; line(h, y, h + 110 + 80 * rnd(i), y, 3f + 2 * rnd(i + 2), 0xFFFFFFFF.toInt().fade(0.35f + 0.4f * rnd(i + 4))) }
        plane(1.3f) { for (i in 0..2) at(wrap(i * 470f + 90 - x * 1.5f, 1410f), 600f) { size(1f + 0.35f * moving, 1f); put(grass) } }
        glow(720f, 40f, 420f, 0xFF7A5A20.toInt(), 0.5f)
        pop()
        val bang = jolt(t, 8.4f, 0.16f, 0f); if (bang > 0f) c.drawColor(0xFFFFF4D0.toInt().fade(0.6f * bang))
    }

    /** One hen house, in very small pieces. */
    private fun Pen.burst(t: Float) {
        val u = t - 8.42f; if (u !in 0f..2.4f) return
        if (u < 0.3f) { shining = true; at(520f - 200 * u, 390f, 14f, 0.5f + 3.2f * u) { star(0xFFFFE070.toInt().fade(1 - u * 3), 0f, 130f, 11, 0.6f); star(C.WHITE.fade(1 - u * 3), 0f, 84f, 11, 0.6f) }; shining = false }
        puffs(500f - 240 * u, 440f, u / 1.1f, 48f, 0xFFF4E0C0.toInt(), 8, 2.2f); sparks(510f - 200 * u, 390f, u / 0.7f, 300f, C.MUSTARD, 16, 7f)
        for (i in 0..11) { val near = 1f + 1.1f * u * (rnd(i + 2) - 0.2f); at(500f - (190 + 160 * rnd(i)) * u + 260 * u * (rnd(i + 11) - 0.3f), 400f - (380 + 330 * rnd(i + 7)) * u + 560 * u * u, 300 * u * (rnd(i) - 0.3f) * 3, near) { box(-46f + 20 * rnd(i + 5), -9f, 46f, 9f, if (i % 2 == 0) C.TOMATO else CREAM, 7f); line(-20f, -3f, 34f, -4f, 2f, 0x55702010) } }
        for (i in 0..17) { val v = 1 - (1 - (u / 2.4f)) * (1 - (u / 2.4f)); at(500f - 620 * v * rnd(i + 3) + 180 * v * rnd(i + 8) + 26 * wave(t, 0.7f, rnd(i)), 350f - 330 * v * rnd(i) + 150 * u * u * 0.35f, 30 * wave(t, 0.7f, rnd(i) + 0.2f) + i * 40, 0.8f + 0.5f * rnd(i)) { feather() } }
    }
    private fun Pen.feather() { blob(C.WHITE, 3f, -20f, 0f, -4f, -8f, 16f, -5f, 22f, 0f, 14f, 5f, -4f, 6f); line(-24f, 0f, 14f, -1f, 2f, 0xFFB8B4DC.toInt()) }

    private fun Pen.air(t: Float) {
        val hang = t < DROP; val d = (t - DROP).coerceAtLeast(0f); val fall = d * d * 900 + d * 300; val dive = ease(t, DROP, LAND)
        push(); camera(400f, 300f + (if (hang) 0f else 5 * wave(t, 9f)), if (hang) 1f + 0.16f * ease(t, 12.6f, 14.1f) else 1.12f + 0.08f * dive, if (hang) 0f else 2.5f * wave(t, 5f))
        flat(sky, 0.1f)
        // the ground has never been so far away, and then it is not
        plane(0.35f) { size(1f + 1.5f * dive * dive, 1f + 1.9f * dive * dive, 400f, 400f); put(below) }
        for (q in 0..1) plane(if (q == 0) 0.5f else 0.9f) { for (i in q * 3 until 3 + q * 3) cloud(90f + i * 140 - (if (hang) 14 * (t - CLIFF) * (1 + q) else 0f), wrap(rnd(i) * 700 - fall * (0.6f + 0.4f * q), 900f), 1f + 0.5f * rnd(i + 2), if (q == 0) 0xFFE8F4FC.toInt() else C.WHITE, 6f + 3 * q) }
        // a passing bird overtakes them while they hang
        if (hang) { val b = (t - CLIFF) * 330 - 60; at(b, 150f + 14 * wave(t, 1.6f)) { poly(0xFFC02C1C.toInt(), 4f, -4f, -4f, 8f, -30f * wave(t, 3f, 0.1f), 16f, -4f); blob(C.TOMATO, 6f, -34f, 0f, 0f, -16f, 30f, -4f, 0f, 14f); poly(C.MUSTARD, 4f, 28f, -8f, 50f, -2f, 28f, 4f); poly(C.TOMATO, 5f, -8f, -4f, 4f, -34f * wave(t, 3f), 12f, -4f); eye(16f, -7f, 7f, -0.4f, 0.8f, 0f, C.TOMATO) } }
        else for (i in 0..13) { val h = wrap(rnd(i + 5) * 900 - fall * 1.4f, 900f); line(20f + i * 60, h, 20f + i * 60, h + 130 + 160 * dive, 3f + 3 * rnd(i), 0xFFFFFFFF.toInt().fade(0.35f + 0.4f * rnd(i + 1))) }
        val x = mix(330f, 400f, ease(t, CLIFF, 12.9f)); val y = mix(440f, 420f, ease(t, CLIFF, 13f)) + 7 * wave(t, 0.8f); val deg = if (hang) -8 + 8 * ease(t, 12.4f, 13.4f) else 20 * ease(t, DROP, 15f) + 2 * wave(t, 8f)
        val heat = ease(t, 15.2f, 16.2f); if (heat > 0f) glow(x + 60, y + 40, 330f * heat, 0xFFE0561A.toInt(), 0.75f, 200f)
        at(x, y, deg) { if (heat > 0f) hot(t, heat); car(t, road(CLIFF) + (t - CLIFF) * 700, 1f) }
        if (!hang) for (i in 0..5) { val v = (d * 1.3f + rnd(i)) % 1f; at(330f + 60 * wave(i * 0.37f, 1f), 230f - 330 * v, 400 * v + 60 * i) { feather() } }
        // a cloud in the face
        val face = (t - 15f) / 0.5f; if (face in 0f..1f) for (i in 0..3) puff(200f + 140 * i, 900f - 1200 * face + 60 * rnd(i), 330f, 240f, C.WHITE, 0.85f)
        pop()
    }
    /** Falling this fast warms the bumper. */
    private fun Pen.hot(t: Float, k: Float) {
        shining = true
        for (i in 0..8) { val x = -200f + i * 52; val h = (130 + 90 * rnd(i) + 40 * wave(t, 7f, rnd(i + 3))) * k; val w = 9 * wave(t, 9f, rnd(i)); blob(0xD9FF7A2A.toInt(), 0f, x - 32, -20f, x, 34f, x + 34, -20f, x + 18 + w, -h * 0.6f, x + 6 + 2 * w, -h, x - 10 + w, -h * 0.55f); blob(0xE6FFD860.toInt(), 0f, x - 18, -16f, x, 26f, x + 20, -14f, x + 6 + w, -h * 0.62f) }
        blob(0xD9FFF2B0.toInt(), 0f, -196f, 0f, 0f, 40f + 6 * wave(t, 8f), 216f, -4f, 0f, 14f)
        shining = false; for (i in 0..11) { val u = (t * 2.6f + rnd(i)) % 1f; val x = -190f + 400 * rnd(i + 6); line(x, 20f - 300 * u, x - 4, -6f - 300 * u, 5f * (1 - u) + 1, C.MUSTARD.fade(k)) }
    }

    private fun Pen.park(t: Float) {
        val u = t - LAND; val hit = jolt(t, LAND, 0.9f, 5f); val apart = ease(t, 21.3f, 21.9f); val proud = ease(t, 18.8f, 19.2f)
        push(); lit(evening); camera(400f - 26 * during(t, 17.3f, 21.2f, 0.7f), 300f + 22 * jolt(t, LAND, 0.7f, 14f) + 7 * jolt(t, 21.35f, 0.5f), 1f + 0.12f * ease(t, 17.4f, 18f) + 0.08f * (1 - ease(t, LAND, LAND + 0.5f)) * (if (u > 0) 1f else 0f), 1.4f * jolt(t, LAND, 0.7f, 6f))
        flat(town, 0.8f)
        // the neighbours jump
        val hop = if (u in 0f..0.5f) 90 * u * (0.5f - u) * 4 else 0f; val alarm = if (u > 0.5f && u < 4f && (t * 3).toInt() % 2 == 0) 1f else 0f
        for (s in 0..1) { val x = if (s == 0) 60f else 745f; shade(x, 506f, 150f - hop, 16f); at(x, 480f - hop, (if (s == 0) -1 else 1) * hop * 0.12f) { plain(0f, 0f, if (s == 0) C.TOMATO else C.LIME, t); if (alarm > 0f) { val lx = if (s == 0) 112f else -112f; glow(lx, -36f, 90f, 0xFFFF9A20.toInt(), 0.9f); ball(lx, -36f, 8f, 8f, CREAM, 0f) } } }
        if (u > 0f) { // the tarmac did not expect this
            val k = ease(u, 0f, 0.12f); for (i in 0..8) { val a = 0.35f * i + 0.17f; val dx = kotlin.math.cos(a); val dy = kotlin.math.sin(a) * 0.32f; val r = (190 + 110 * rnd(i)) * k; stroke(0xFF1C1048.toInt(), 2.5f + 2.5f * rnd(i + 2)); path.rewind(); path.moveTo(400f + dx * 60, 512f + dy * 60); path.lineTo(400f + dx * r * 0.6f + 10, 512f + dy * r * 0.6f + 5); path.lineTo(400f + dx * r * 0.8f - 6, 512f + dy * r * 0.8f + 8); path.lineTo(400f + dx * r * 1.15f, 512f + dy * r * 1.15f); c.drawPath(path, p) }
        }
        val y = if (u < 0) mix(-250f, 480f, 1 + u / 0.35f) else 480f
        shade(404f, 524f, if (u < 0) 180f else 280f, 22f, if (u < 0) 0.3f + 0.5f * (1 + u / 0.35f) else 0.75f)
        // the verdict has a light of its own
        if (proud > 0f) { val a = proud * (1 - 0.7f * ease(t, 21f, 21.4f)); glow(194f, 270f, 230f, 0xFFB87820.toInt(), 0.9f * a); shining = true; at(194f, 285f, t * 14, proud) { for (i in 0..9) { turn(36f); poly(0xFFFFF0A0.toInt().fade(0.3f * a), 0f, -5f, -40f, 5f, -40f, 24f, -210f, -24f, -210f) } }; shining = false; sparks(194f, 285f, (t - 19f) / 0.8f, 190f, C.MUSTARD, 14, 7f) }
        at(400f, y + 16 * apart, 0f, 1 + 0.14f * hit, 1 - 0.2f * hit) { car(t, 0f, 0f) }
        if (u < 0) for (i in 0..5) line(240f + 64 * i, y - 330 - 60 * rnd(i), 240f + 64 * i, y - 190, 6f, 0xAAFFFFFF.toInt())
        if (u in 0f..1.6f) {
            if (u < 0.6f) { stroke(0xFFFFF0D0.toInt().fade(0.8f * (1 - u / 0.6f)), 16f * (1 - u) + 2); val r = 160 + 900 * u; c.drawOval(400 - r, 515 - r * 0.22f, 400 + r, 515 + r * 0.22f, p) }
            for (s in -1..1 step 2) puffs(400f + s * (170 + 210 * u), 512f, u / 1.5f, 52f, 0xFFF0D8C0.toInt(), 7, 1.5f, s + 3)
            for (i in 0..9) { val s = if (i % 2 == 0) -1 else 1; at(400f + s * (120 + (160 + 260 * rnd(i)) * u), 510f - (420 + 260 * rnd(i + 4)) * u + 900 * u * u, 700 * u * s) { poly(0xFF6E5AB4.toInt(), 5f, -12f, 8f, -6f, -11f, 11f, -7f, 13f, 9f) } }
        }
        if (t > 21.3f) { val v = t - 21.35f; for (s in -1..1 step 2) puffs(400f + s * 130, 510f, v / 1.1f, 40f, 0xFFF0D8C0.toInt(), 6, 1.5f, s + 1); for (i in 0..7) { val s = if (i % 2 == 0) -1 else 1; at(400f + s * (60 + (120 + 160 * rnd(i)) * v), 440f - (430 + 200 * rnd(i + 3)) * v + 800 * v * v, 500 * v * s) { if (i % 3 == 0) { for (k in 0..3) arc(-14f, -14f + k * 9, 16f, -10f + k * 9, -14f, -6f + k * 9, 4f, 0xFFD8D4F0.toInt()) } else ball(0f, 0f, 9f, 9f, if (i % 3 == 1) C.MUSTARD else C.WHITE, 5f) } }
            for (i in 0..3) { val q = ((t - 21.5f) * 0.9f + i * 0.25f); if (q > 0f) puff(560f + 16 * wave(t, 0.6f, i * 0.3f), 400f - 150 * (q % 1f), 20f + 40 * (q % 1f), 18f + 36 * (q % 1f), C.WHITE, 0.7f * (1 - q % 1f)) } }
        lit(light); pop()
        val flash = if (u in 0f..0.14f) 1 - u / 0.14f else 0f; if (flash > 0f) c.drawColor(0xFFFFF4E0.toInt().fade(0.75f * flash))
    }

    private fun wrap(x: Float, span: Float) = x - floor((x + 220) / span) * span
    private fun Pen.cone(x: Float, y: Float, deg: Float, s: Float) = at(x, y, deg, s) { poly(ORANGE, 5f, -20f, 0f, -6f, -56f, 6f, -56f, 20f, 0f); poly(C.WHITE, 3f, -14f, -22f, -10f, -38f, 10f, -38f, 14f, -22f); box(-30f, -4f, 30f, 7f, ORANGE, 5f, 3f) }
    private fun Pen.hen(x: Float, y: Float, s: Float, t: Float) = at(x, y, 4 * wave(t, 2f), s) {
        blob(C.WHITE, 5f, -44f, -26f, -28f, -4f, 14f, 4f, 34f, -20f, 32f, -52f, 14f, -58f, 6f, -32f, -18f, -26f); puff(24f, -34f, 9f, 6f, C.TOMATO, 0.5f)
        blob(C.TOMATO, 4f, 10f, -58f, 14f, -72f, 22f, -64f, 30f, -72f, 34f, -56f); poly(C.MUSTARD, 4f, 32f, -46f, 50f, -40f, 32f, -34f)
        eye(22f, -44f, 7f, 0.3f, 0f, blink(t, 5), C.WHITE); arc(-22f, -14f, -6f, 4f, 8f, -16f, 4f)
    }
    private fun Pen.plain(x: Float, y: Float, color: Int, t: Float) = at(x, y) {
        blob(color, 7f, -120f, 0f, -122f, -54f, -70f, -66f, -48f, -112f, 40f, -114f, 66f, -64f, 118f, -52f, 122f, 0f); arc(-112f, -50f, -90f, -58f, -66f, -60f, 4f, 0x77FFFFFF); arc(-44f, -108f, 0f, -113f, 38f, -108f, 4f, 0x77FFFFFF)
        poly(C.SKY, 4f, -52f, -66f, -36f, -100f, 0f, -102f, 0f, -66f); poly(C.SKY, 4f, 12f, -66f, 12f, -102f, 34f, -100f, 50f, -66f); line(-30f, -72f, -18f, -96f, 5f, 0x99FFFFFF.toInt()); line(4f, -58f, 4f, -10f, 3f, 0x44140E3A); box(-118f, -14f, 120f, -4f, 0xFFE8E4FA.toInt(), 4f, 4f)
        for (i in 0..1) { val x0 = -72f + 144 * i; ball(x0, 4f, 27f, 27f, C.INK); ball(x0, 4f, 11f, 11f, C.WHITE, 3f) }
    }

    /** Car with both of them in it. Origin on the road under the middle. */
    private fun Pen.car(t: Float, x: Float, spin: Float) {
        val apart = ease(t, 21.3f, 21.9f); val wild = during(t, 10.2f, 12.3f); val fall = during(t, DROP, LAND + 0.1f, 0.2f)
        // bodies stand behind the car side
        examiner(t, fall); bear(t, wild, fall)
        if (t > 18.8f) at(-206f, -186f + 4 * wave(t, 0.7f), -8f, 1.7f * spring(t, 18.7f, 19.1f)) { board(); at(0f, -5f, -10f, spring(t, 19f, 19.4f) + 0.01f) { star(C.MUSTARD, 4f, 20f) }; hand(16f, 24f, 8f, PEACH) }
        put(body); at(-128f, -98f, 58 * apart, 1f) { put(door) }
        rod(128f, -98f, 152f, -176f, 7f, 0xFF8A84C0.toInt()); line(152f, -176f, 158f, -182f, 7f, 0xFF8A84C0.toInt())
        for (s in 0..1) { val out = apart * (if (s == 0) -110 else 120); at(-120f + s * 244 + out, 2f + 6 * apart) {
            ball(0f, 0f, 42f, 42f, C.INK, 6f); stroke(0xFF4A4478.toInt(), 4f); c.drawCircle(0f, 0f, 34f, p); ball(0f, 0f, 22f, 22f, CREAM, 4f); turn(x * 0.9f + out); for (k in 0..2) { turn(60f); line(0f, -17f, 0f, 17f, 4f, 0xFF6A5A90.toInt()) }; ball(0f, 0f, 6f, 6f, C.MUSTARD, 0f)
            // turning too fast to see
            if (spin > 0.9f) for (k in 0..2) { stroke(0x66FFF0CC, 4f); c.drawArc(-28f - k * 3, -28f - k * 3, 28f + k * 3, 28f + k * 3, k * 120f, 70f, false, p) } } }
    }

    private fun Pen.bear(t: Float, wild: Float, fall: Float) {
        val m = mouth(BEAR); val back = t in 10.3f..12.25f || t in 13.3f..14f || t in 19.6f..21.2f; val hug = during(t, 20.1f, 21.3f)
        val lean = 7 * ease(t, GO, 5f) * (1 - ease(t, 12f, 12.5f)) - 16 * hug
        at(74f, -70f - 3 * m, lean) {
            blob(FUR, 7f, -72f, 20f, -78f, -70f, -44f, -130f, 34f, -132f, 72f, -72f, 72f, 20f)
            blob(PEACH, 4f, -8f, 10f, -14f, -66f, 24f, -100f, 56f, -58f, 56f, 10f)
            for (i in 0..5) arc(-52f + 9 * (i % 3), -76f + i * 15, -50f + 9 * (i % 3), -68f + i * 15, -44f + 9 * (i % 3), -66f + i * 15, 3f, 0x55602A10)
            // tie for the big day
            poly(C.TOMATO, 4f, 14f, -112f, 34f, -112f, 38f, -50f, 24f, -36f, 10f, -50f)
            val mirror = during(t, 0.6f, 2.2f)
            var ax = 62f; var ay = -52f + 3 * wave(t, 3f) * (if (t > GO) 1f else 0f); var bx = 72f; var by = -36f
            ax = mix(ax, 92f, mirror); ay = mix(ay, -132f + 6 * wave(t, 2f), mirror)
            val thumb = during(t, 2.7f, 3.7f); ax = mix(ax, -76f, thumb); ay = mix(ay, -150f, thumb)
            ax = mix(ax, -78f, wild); ay = mix(ay, -224f + 18 * wave(t, 2.4f), wild); bx = mix(bx, 104f, wild); by = mix(by, -214f + 18 * wave(t, 2.4f, 0.5f), wild)
            ax = mix(ax, -84f, fall); ay = mix(ay, -240f + 12 * wave(t, 7f), fall); bx = mix(bx, 110f, fall); by = mix(by, -236f + 12 * wave(t, 7f, 0.4f), fall)
            ax = mix(ax, -190f, hug); ay = mix(ay, -60f, hug)
            limb(46f, -92f, bx, by, 104f, 1f, 30f, FUR); ball(bx, by, 19f, 18f, FUR, 5f)
            val arm = { limb(-34f, -92f, ax, ay, 116f, if (wild + fall + thumb > 0.4f) 1f else -1f, 32f, FUR); ball(ax, ay, 21f, 20f, FUR, 5f) }
            if (wild > 0.1f) arm()
            at(6f, -124f, (if (back) 3f else -3f) - 5 * m, 1f, flip = back) {
                flap(-54f, -14f, 86f, m, 34f, 4, true) {
                    ball(-36f, -96f, 20f, 20f, FUR, 6f); ball(-36f, -96f, 9f, 9f, C.PINK, 3f); ball(32f, -100f, 19f, 19f, FUR, 6f); ball(32f, -100f, 8f, 8f, C.PINK, 3f)
                    blob(FUR, 7f, -58f, -40f, -34f, -92f, 24f, -98f, 56f, -58f, 58f, 6f, 22f, 26f, -34f, 20f)
                    blob(PEACH, 6f, 20f, -34f, 58f, -48f, 88f, -30f, 90f, -2f, 60f, 16f, 22f, 8f)
                    puff(18f, -30f, 20f, 13f, C.TOMATO, 0.5f); for (k in 0..2) ball(44f + k * 13, -8f - 4 * (k % 2), 2f, 2f, 0x88804020.toInt(), 0f); ball(80f, -40f, 15f, 11f, C.INK, 3f); ball(77f, -44f, 5f, 3f, 0xBBFFFFFF.toInt(), 0f)
                    val shock = during(t, 12.9f, LAND, 0.3f); val r = 12f + 7 * shock
                    eye(8f, -60f, r, 0.7f, 0.7f * shock, blink(t, 2), FUR); eye(40f, -62f, r, 0.7f, 0.7f * shock, blink(t, 2), FUR)
                    brow(6f, -80f - 9 * shock, 12f, -12f, 7f); brow(42f, -83f - 9 * shock, 12f, 10f, 7f)
                    mark(BEAR, 0f, -118f)
                }
            }
            if (wild <= 0.1f) arm()
            if (thumb > 0.4f) { limb(ax, ay - 12, ax - 2, ay - 34, 10f, 1f, 9f, FUR) }
            if (wild < 0.3f && fall < 0.3f && t < 19.8f) { stroke(C.INK, 10f); c.save(); c.rotate(18f, 78f, -34f); path.rewind(); path.addOval(66f, -66f, 90f, -2f, android.graphics.Path.Direction.CW); c.drawPath(path, p); c.restore() }
        }
    }

    private fun Pen.examiner(t: Float, fall: Float) {
        val m = mouth(EXAMINER); val back = t in 13.2f..14.1f; val still = t < GO; val worn = t > LAND
        val push = ease(t, GO, GO + 0.3f) * (1 - ease(t, 5.2f, 6f)); val wind = ease(t, GO, 6f) * (if (t > CLIFF) 1 - ease(t, CLIFF, 12.8f) else 1f)
        at(-88f, -64f - 3 * m, -20 * push + 3 * wind * wave(t, 3.4f) + 9 * during(t, 20.1f, 21.3f)) {
            blob(C.LILAC, 6f, -40f, 20f, -42f, -50f, -20f, -84f, 20f, -84f, 40f, -50f, 38f, 20f)
            poly(C.WHITE, 4f, -14f, -84f, 14f, -84f, 2f, -52f); ball(1f, -74f, 6f, 6f, C.TOMATO, 3f)
            val note = during(t, 0.5f, 2.6f) + during(t, 17.5f, 19.7f); val show = ease(t, 18.6f, 19f)
            var ax = 44f; var ay = -26f; ax = mix(ax, -56f, fall); ay = mix(ay, -170f + 10 * wave(t, 8f), fall)
            val hold = during(t, 5f, 12.3f, 0.4f)
            // clipboard, held until the cliff and turned round for the verdict
            val bx = mix(mix(52f, 40f, hold), 70f, fall); val by = mix(mix(mix(-40f, -78f, show), -34f, hold), -190f + 10 * wave(t, 9f), fall)
            limb(26f, -66f, bx, by, 70f, 1f, 15f, C.LILAC)
            if (fall < 0.4f && show < 0.5f) at(bx + 4, by, if (still || worn) 8f else 14f + 6 * wave(t, 4f)) {
                board()
                for (i in 0..3) { line(-12f, -22f + i * 11, 4f, -22f + i * 11, 3f); if (t > 0.9f + i * 0.4f) line(9f, -22f + i * 11, 13f, -19f + i * 11, 3f, C.TOMATO) }
            }
            hand(bx, by, 11f, PEACH)
            at(0f, -92f, -5 * m - 5 * wind) {
                val sway = 7 * wind * wave(t, 2.8f) + 10 * jolt(t, 6.5f, 1f, 4f) + 14 * jolt(t, 9f, 1f, 3f) - 14 * push
                at(0f, 0f, 0f, 1f, flip = back) {
                    flap(-28f, 2f, 38f, m, 36f, 3) {
                        blob(TAN, 5f, -32f, -30f, -10f, -48f, 26f, -46f, 36f, -22f, 38f, 4f, 24f, 24f, -10f, 24f, -30f, 6f)
                        blob(TAN, 5f, 32f, -24f, 54f, -12f, 38f, -2f)
                        ball(-24f, -8f, 8f, 10f, TAN, 4f); ball(-24f, 8f, 5f, 5f, C.MUSTARD, 3f)
                        puff(20f, -4f, 12f, 8f, C.TOMATO, 0.45f); if (t in 5.4f..DROP && t !in CLIFF..13f) { val u = (t * 1.1f) % 1f; bead(-14f, -34f + 34 * u, 0.6f) }
                        val panic = during(t, 5f, LAND, 0.3f); val r = 9f + 6 * panic
                        eye(8f, -20f, r, 0.7f, if (t > CLIFF) 0.7f else 0f, if (worn) 0.5f + 0.5f * blink(t, 6) else maxOf(blink(t, 6), 0.3f * (1 - panic)), TAN); eye(29f, -20f, r, 0.7f, if (t > CLIFF) 0.7f else 0f, if (worn) 0.5f else maxOf(blink(t, 6), 0.3f * (1 - panic)), TAN)
                        stroke(C.INK, 3f); c.drawCircle(8f, -20f, r + 5, p); c.drawCircle(29f, -20f, r + 5, p)
                        at(-2f, -34f, sway) { hair(t, worn) }
                        mark(EXAMINER, 0f, -110f)
                    }
                }
            }
            if (note > 0.3f) { ax = 46f; ay = -56f + 6 * wave(t, 3f) }; ax = mix(ax, -88f, show); ay = mix(ay, -86f, show)
            limb(-26f, -66f, ax, ay, 74f, if (fall > 0.4f) 1f else -1f, 15f, C.LILAC); hand(ax, ay, 11f, PEACH)
            if (note > 0.3f && show < 0.3f) line(ax, ay, ax + 14, ay - 16, 6f, C.TOMATO)
        }
    }

    private fun Pen.board() { box(-24f, -38f, 24f, 26f, WOOD, 5f, 4f); box(-18f, -30f, 18f, 20f, C.WHITE, 3f); box(-9f, -43f, 9f, -32f, C.MUSTARD, 3f) }

    private fun Pen.hair(t: Float, worn: Boolean) {
        val flop = if (worn) ease(t, LAND, LAND + 0.5f) else 0f
        blob(C.PINK, 6f, -34f, 12f, -40f, -40f, -30f - 14 * flop, -92f + 34 * flop, 6f - 26 * flop, -112f + 40 * flop, 36f - 14 * flop, -84f + 28 * flop, 40f, -34f, 34f, 2f, 0f, -10f)
        blob(0x40FFFFFF, 0f, -24f, -30f, -20f - 10 * flop, -78f + 26 * flop, 0f - 20 * flop, -98f + 38 * flop, -8f, -60f); arc(-34f, -22f, 4f, -8f, 38f, -26f, 4f, 0xFFD8607E.toInt()); arc(-34f, -54f, 2f, -38f, 38f, -56f, 4f, 0xFFD8607E.toInt())
        if (worn) for (i in 0..3) arc(-20f + i * 18, -60f, -30f + i * 22, -84f, -34f + i * 24, -78f - 6 * i, 4f)
        val c1 = 5.68f
        if (t > c1) { val f = spring(t, c1 + 0.35f, c1 + 0.8f); val u = ((t - c1) / 0.4f).coerceIn(0f, 1f); cone(mix(210f, -16f, u) - 6 * flop, mix(110f, -76f, u) - 190 * u * (1 - u) + 24 * flop, mix(380f, -24f, u), 0.82f * (0.6f + 0.4f * maxOf(f, 0.5f))) }
        if (t > 8.75f) { val u = ((t - 8.75f) / 0.35f).coerceIn(0f, 1f); hen(mix(150f, 26f, u) - 20 * flop, mix(-40f, -92f, u) - 150 * u * (1 - u) + 34 * flop, 0.85f, t) }
        if (t > 18f) { val u = ease(t, 18f, 18.5f); ball(-46f, mix(-50f, 6f, u * u), 10f, 13f, CREAM, 4f) }
    }

    override fun Band.score() {
        // surf guitar gallop in E
        val b = 60f / 168; val roots = intArrayOf(40, 40, 45, 40, 47, 45, 40, 47)
        for (bar in 0..21) {
            val at = GO + bar * 4 * b * 0.5f; val r = roots[bar / 2 % 8]
            for (k in 0..3) { note(at + k * b / 2, (if (k == 2) r + 7 else r).toFloat(), b * 0.45f, 0.4f, Inst.BASS); note(at + k * b / 2, (r + 24 + intArrayOf(0, 4, 7, 9)[k]).toFloat(), b * 0.4f, 0.22f, Inst.PLUCK); hat(at + k * b / 2, 0.12f) }
            kick(at, 0.5f); snare(at + b, 0.3f)
        }
        tune(GO + 4 * b, b, 0.24f, Inst.BRASS, 76, 76, 80, 83, -1, 81, 80, 76, 78, -1, 80, 81, 80, 78, 76, 71)
        dip(CLIFF, 22.5f)
        for (k in 0..7) { note(0.2f + k * 0.5f, if (k % 2 == 0) 40f else 47f, 0.25f, 0.4f, Inst.BASS); if (k % 2 == 1) chord(0.2f + k * 0.5f, 0.12f, 0.12f, Inst.PLUCK, 64, 68, 71) }
        for (i in 0..3) hiss(0.9f + i * 0.4f, 0.1f, 4000f, 5200f, 0.2f)
        for (i in 0..3) squeak(0.8f + i * 0.33f, 0.14f, 700f, 1000f, 0.1f)
        sweep(3.55f, 0.75f, 55f, 120f, 0.5f, Inst.REED, 0.5f, 28f); sweep(GO, 0.6f, 900f, 500f, 0.22f, Inst.REED, 0.4f, 30f); hiss(GO, 8f, 300f, 700f, 0.22f, 0f, true)
        for (i in 0..2) { pop(5.35f + i * 0.33f, 0.8f, 260f + i * 60); boing(5.36f + i * 0.33f, 0.3f, 200f + 50 * i) }
        block(6.05f, 70f, 0.7f); crash(8.4f, 0.9f); for (i in 0..5) squeak(8.8f + i * 0.13f, 0.09f, 900f, 600f, 0.24f)
        // hanging in the air: only wind and one ticking triangle
        hiss(CLIFF, 2f, 900f, 700f, 0.12f, 0.6f, true); sweep(CLIFF, 0.5f, 700f, 1100f, 0.12f, Inst.WAIL); for (i in 0..2) ding(12.9f + i * 0.45f, 91f, 0.14f); block(13.95f, 90f, 0.3f)
        sweep(DROP, LAND - DROP, 1500f, 180f, 0.3f, Inst.WAIL); hiss(DROP, LAND - DROP, 500f, 2600f, 0.35f, 0.2f, true)
        crash(LAND, 1.1f); boing(LAND + 0.15f, 0.35f, 110f, 0.8f); pop(18.1f, 0.5f); block(18.5f, 76f, 0.5f)
        // fire under the bumper, then the neighbours' alarms
        hiss(15.3f, 1.35f, 350f, 1400f, 0.4f, 0f, true); for (i in 0..9) if (LAND + 0.6f + i * 0.34f < 20.6f) squeak(LAND + 0.6f + i * 0.34f, 0.13f, if (i % 2 == 0) 880f else 700f, if (i % 2 == 0) 880f else 700f, 0.05f)
        ding(18.75f, 83f, 0.3f); ding(18.9f, 88f, 0.35f); tune(19.2f, 0.15f, 0.25f, Inst.BRASS, 71, 71, 71, 76, -1, -1, 71, 76, 80, -1, -1, -1); chord(20.6f, 0.6f, 0.15f, Inst.BRASS, 64, 68, 71)
        crash(21.35f, 0.9f); for (i in 0..7) block(21.6f + i * i * 0.012f + i * 0.05f, 80f - i, 0.35f)
    }
}
