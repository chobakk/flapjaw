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

    override val light = Light(250f, -200f, 0xFFFFE9B0.toInt(), 0.16f, 0xFF2A2060.toInt(), 0.2f)

    override fun Pen.play(t: Float) {
        c.drawColor(C.SKY)
        when { t < CLIFF -> drive(t); t < LAND - 0.35f -> air(t); else -> park(t) }
    }

    private fun Pen.drive(t: Float) {
        val x = road(t); val moving = ease(t, GO, GO + 0.6f)
        push(); camera(400f - 26 * during(t, GO, 5.6f), 300f + 5 * jolt(t, 5.5f, 0.4f) + 7 * jolt(t, 8.6f, 0.6f), 1.12f + 0.06f * during(t, 0.3f, 4f, 0.5f), 0.7f * moving * wave(t, 2.3f))
        ball(650f, 120f, 56f, 56f, C.MUSTARD, 6f)
        for (i in 0..3) cloud(wrap(i * 300f - x * 0.05f, 1200f), 70f + 50 * rnd(i), 0.8f + 0.4f * rnd(i + 4))
        for (i in 0..3) { val h = wrap(i * 330f - x * 0.18f, 1320f); blob(if (i % 2 == 0) C.LIME else 0xFF8FC24A.toInt(), 5f, h - 240, 500f, h - 120, 330f, h, 262f, h + 130, 336f, h + 240, 500f) }
        for (i in 0..5) { val h = wrap(i * 210f - x * 0.55f, 1260f); tree(h, 446f, 0.8f + 0.4f * rnd(i)) }
        ground(x)
        if (moving > 0.9f) for (i in 0..5) { val h = wrap(i * 190f - x * 1.7f, 1100f); line(h, 90f + 60 * i, h + 90, 90f + 60 * i, 4f, C.WHITE) }
        // what is on the road
        for (i in 0..2) { val hit = 5.35f + i * 0.33f; if (t < hit) cone(road(hit) - x + 520, 470f, 0f, 1f) else if (i != 1 && t < hit + 1.2f) { val u = t - hit; cone(520f - 330 * u, 470f - 620 * u + 700 * u * u, 500 * u, 1f) } }
        // hen house
        val coop = road(8.35f) - x + 560
        if (t < 8.45f) { if (coop < 1000) { box(coop, 330f, coop + 130, 480f, C.TOMATO, 6f); poly(CREAM, 6f, coop - 22, 334f, coop + 65, 262f, coop + 152, 334f); ball(coop + 65, 400f, 28f, 28f, NIGHT, 5f); hen(coop + 65, 408f, 0.8f, t) } }
        else if (t < 10f) { val u = t - 8.45f; for (i in 0..6) at(500f - (190 + 60 * rnd(i)) * u, 400f - (420 + 260 * rnd(i + 7)) * u + 560 * u * u, 300 * u * (rnd(i) - 0.3f) * 3) { box(-46f, -9f, 46f, 9f, if (i % 2 == 0) C.TOMATO else CREAM, 5f) }; for (i in 0..9) at(480f - 220 * u * rnd(i + 3) - 40 * u, 330f - 220 * u * rnd(i) + 70 * u, 200 * u + i * 40) { ball(0f, 0f, 16f, 5f, C.WHITE, 3f) } }
        // the edge
        val edge = road(CLIFF) - x + 330
        if (edge < 900) { box(edge, 440f, 1400f, 700f, C.SKY, 0f); line(edge, 482f, edge, 700f, 7f); at(edge - 60, 482f) { line(0f, 0f, 0f, -90f, 9f); poly(C.MUSTARD, 6f, 0f, -170f, 44f, -120f, 0f, -72f, -44f, -120f); line(0f, -146f, 0f, -116f, 9f); ball(0f, -98f, 3f, 3f, C.INK) } }
        val rev = during(t, 3.6f, GO, 0.1f); val bump = 7 * jolt(t, 5.4f, 0.8f, 9f) + 13 * jolt(t, 8.45f, 0.7f, 8f) + 3 * moving * wave(t, 6.1f)
        at(380f + 190 * (ease(t, GO, 5f) - ease(t, 5f, 6.2f)) * 0.4f, 470f + bump + 2.5f * wave(t, 12f) * (rev + 0.2f), -7 * during(t, GO, 5.2f) + bump * 0.25f) { car(t, x) }
        if (t in 3.6f..6f) for (i in 0..4) { val u = ((t * 1.7f + i * 0.2f) % 1f); ball(160f - 110 * u, 452f - 26 * u, 8f + 26 * u, 7f + 20 * u, C.WHITE, 4f) }
        pop()
    }

    private fun Pen.air(t: Float) {
        val fall = if (t < DROP) 0f else (t - DROP) * (t - DROP) * 900 + (t - DROP) * 300; val hang = t < DROP
        push(); camera(400f, 300f, if (hang) 1f + 0.12f * ease(t, 12.6f, 14f) else 1.12f, if (hang) 0f else 2.5f * wave(t, 5f))
        ball(650f, 120f, 56f, 56f, C.MUSTARD, 6f)
        for (i in 0..5) cloud(90f + i * 140, wrap(rnd(i) * 700 - fall, 900f), 1f + 0.5f * rnd(i + 2))
        // a passing bird overtakes them while they hang
        if (hang) { val b = (t - CLIFF) * 330 - 60; at(b, 150f + 14 * wave(t, 1.6f)) { blob(C.TOMATO, 5f, -34f, 0f, 0f, -16f, 30f, -4f, 0f, 14f); poly(C.MUSTARD, 4f, 28f, -8f, 50f, -2f, 28f, 4f); poly(C.TOMATO, 4f, -8f, -4f, 4f, -34f * wave(t, 3f), 12f, -4f); eye(16f, -7f, 7f, -0.4f, 0.8f, 0f, C.TOMATO) } }
        else for (i in 0..9) { val h = wrap(rnd(i + 5) * 900 - fall * 1.4f, 900f); line(40f + i * 80, h, 40f + i * 80, h + 150, 5f, C.WHITE) }
        at(mix(330f, 400f, ease(t, CLIFF, 12.9f)), mix(440f, 420f, ease(t, CLIFF, 13f)) + 7 * wave(t, 0.8f), if (hang) -8 + 8 * ease(t, 12.4f, 13.4f) else 20 * ease(t, DROP, 15f) + 2 * wave(t, 8f)) { car(t, road(CLIFF) + (t - CLIFF) * 700) }
        pop()
    }

    private fun Pen.park(t: Float) {
        val u = t - LAND; val hit = jolt(t, LAND, 0.9f, 5f)
        c.drawColor(0xFFFFC766.toInt())
        push(); camera(400f, 300f + 16 * jolt(t, LAND, 0.6f, 14f), 1f + 0.12f * ease(t, 17.4f, 18f))
        for (i in 0..5) { val h = 150f + 120 * rnd(i); box(i * 150f - 60, 370f - h, i * 150f + 74, 380f, if (i % 2 == 0) C.PINK else C.LILAC, 5f); for (k in 0..5) box(i * 150f - 40 + k % 3 * 36, 390f - h + k / 3 * 48, i * 150f - 20 + k % 3 * 36, 418f - h + k / 3 * 48, CREAM, 3f) }
        box(-60f, 372f, 900f, 700f, DUSK, 6f)
        for (i in 0..3) line(-60f + i * 306, 390f, -100f + i * 320, 560f, 11f, C.WHITE)
        plain(60f, 480f, C.TOMATO, t); plain(745f, 480f, C.LIME, t)
        val y = if (u < 0) mix(-250f, 480f, 1 + u / 0.35f) else 480f
        val apart = ease(t, 21.3f, 21.9f)
        at(400f, y + 16 * apart, 0f, 1 + 0.14f * hit, 1 - 0.2f * hit) { car(t, 0f) }
        if (u in 0f..0.9f) for (i in 0..7) { val s = if (i < 4) -1 else 1; ball(400f + s * (150 + 230 * u + i % 4 * 26), 486f - 40 * u - i % 4 * 12, 40 * (1 - u) + 4, 32 * (1 - u) + 4, C.WHITE, 4f) }
        pop()
    }

    private fun wrap(x: Float, span: Float) = x - floor((x + 220) / span) * span
    private fun Pen.cloud(x: Float, y: Float, s: Float) = at(x, y, 0f, s) { blob(C.WHITE, 5f, -80f, 20f, -66f, -14f, -30f, -18f, 0f, -42f, 34f, -18f, 70f, -14f, 82f, 20f, 0f, 26f) }
    private fun Pen.tree(x: Float, y: Float, s: Float) = at(x, y, 0f, s) { box(-9f, -60f, 9f, 20f, BROWN, 5f); blob(C.TEAL, 5f, -46f, -56f, -52f, -110f, 0f, -168f, 50f, -112f, 46f, -56f, 0f, -44f) }
    private fun Pen.ground(x: Float) {
        box(-80f, 440f, 900f, 700f, C.LIME, 6f); box(-80f, 462f, 900f, 572f, DUSK, 6f)
        for (i in 0..5) { val h = wrap(i * 200f - x, 1200f); box(h, 512f, h + 90, 524f, C.WHITE, 0f) }
        for (i in 0..7) { val h = wrap(i * 150f + 40 * rnd(i) - x, 1200f); arc(h - 10, 612f, h - 14, 596f, h - 18, 590f, 5f, PINE); arc(h, 612f, h, 590f, h + 4, 584f, 5f, PINE) }
    }
    private fun Pen.cone(x: Float, y: Float, deg: Float, s: Float) = at(x, y, deg, s) { poly(ORANGE, 5f, -20f, 0f, -6f, -56f, 6f, -56f, 20f, 0f); poly(C.WHITE, 3f, -14f, -22f, -10f, -38f, 10f, -38f, 14f, -22f); box(-30f, -4f, 30f, 7f, ORANGE, 5f, 3f) }
    private fun Pen.hen(x: Float, y: Float, s: Float, t: Float) = at(x, y, 4 * wave(t, 2f), s) {
        blob(C.WHITE, 5f, -44f, -26f, -28f, -4f, 14f, 4f, 34f, -20f, 32f, -52f, 14f, -58f, 6f, -32f, -18f, -26f)
        blob(C.TOMATO, 4f, 10f, -58f, 14f, -72f, 22f, -64f, 30f, -72f, 34f, -56f); poly(C.MUSTARD, 4f, 32f, -46f, 50f, -40f, 32f, -34f)
        eye(22f, -44f, 7f, 0.3f, 0f, blink(t, 5), C.WHITE); arc(-22f, -14f, -6f, 4f, 8f, -16f, 4f)
    }
    private fun Pen.plain(x: Float, y: Float, color: Int, t: Float) = at(x, y) {
        blob(color, 6f, -120f, 0f, -122f, -54f, -70f, -66f, -48f, -112f, 40f, -114f, 66f, -64f, 118f, -52f, 122f, 0f)
        poly(C.SKY, 4f, -52f, -66f, -36f, -100f, 0f, -102f, 0f, -66f); poly(C.SKY, 4f, 12f, -66f, 12f, -102f, 34f, -100f, 50f, -66f)
        for (s in intArrayOf(-72, 72)) { ball(s.toFloat(), 4f, 27f, 27f, C.INK); ball(s.toFloat(), 4f, 11f, 11f, C.WHITE, 3f) }
    }

    /** Car with both of them in it. Origin on the road under the middle. */
    private fun Pen.car(t: Float, x: Float) {
        val apart = ease(t, 21.3f, 21.9f); val wild = during(t, 10.2f, 12.3f); val fall = during(t, DROP, LAND + 0.1f, 0.2f)
        // bodies stand behind the car side
        examiner(t, fall); bear(t, wild, fall)
        if (t > 18.8f) at(-206f, -186f + 4 * wave(t, 0.7f), -8f, 1.7f * spring(t, 18.7f, 19.1f)) { board(); at(0f, -5f, -10f, spring(t, 19f, 19.4f) + 0.01f) { star(C.MUSTARD, 4f, 20f) }; hand(16f, 24f, 8f, PEACH) }
        at(0f, 0f, 0f) {
            shape(C.TEAL, 7f) {
                moveTo(-196f, -8f); lineTo(-200f, -74f); quadTo(-196f, -98f, -160f, -100f); lineTo(118f, -100f); quadTo(180f, -92f, 206f, -58f); quadTo(214f, -30f, 206f, -8f); close()
            }
            at(-128f, -98f, 58 * apart, 1f) { box(0f, 0f, 104f, 76f, C.TEAL, 5f, 8f); box(12f, 14f, 32f, 21f, C.WHITE, 3f) }
            box(0f, -92f, 112f, -20f, C.TEAL, 5f, 8f); box(12f, -80f, 32f, -73f, C.WHITE, 3f)
            box(-206f, -26f, 214f, -8f, C.WHITE, 5f, 8f); ball(196f, -56f, 14f, 16f, C.MUSTARD, 5f)
            // learner plate: a seedling, not a letter
            box(134f, -84f, 172f, -46f, C.WHITE, 4f); line(153f, -52f, 153f, -68f, 4f); ball(146f, -70f, 7f, 5f, C.LIME, 3f); ball(160f, -73f, 7f, 5f, C.LIME, 3f)
            line(128f, -98f, 152f, -176f, 8f); line(152f, -176f, 158f, -182f, 8f)
        }
        for (s in 0..1) { val out = apart * (if (s == 0) -110 else 120); at(-120f + s * 244 + out, 2f + 6 * apart, x * 0.9f + out) { ball(0f, 0f, 42f, 42f, C.INK, 5f); ball(0f, 0f, 21f, 21f, CREAM, 4f); for (k in 0..2) { turn(60f); line(0f, -17f, 0f, 17f, 4f) } } }
    }

    private fun Pen.bear(t: Float, wild: Float, fall: Float) {
        val m = mouth(BEAR); val back = t in 10.3f..12.25f || t in 13.3f..14f || t in 19.6f..21.2f; val hug = during(t, 20.1f, 21.3f)
        val lean = 7 * ease(t, GO, 5f) * (1 - ease(t, 12f, 12.5f)) - 16 * hug
        at(74f, -70f - 3 * m, lean) {
            blob(FUR, 7f, -72f, 20f, -78f, -70f, -44f, -130f, 34f, -132f, 72f, -72f, 72f, 20f)
            blob(PEACH, 4f, -8f, 10f, -14f, -66f, 24f, -100f, 56f, -58f, 56f, 10f)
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
                    ball(80f, -40f, 15f, 11f, C.INK, 3f)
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

    private fun Pen.star(color: Int, w: Float, r: Float) = shape(color, w) {
        for (i in 0..9) { val a = i * 0.6283f - 1.5708f; val q = if (i % 2 == 0) r else r * 0.45f; val x = kotlin.math.cos(a) * q; val y = kotlin.math.sin(a) * q; if (i == 0) moveTo(x, y) else lineTo(x, y) }; close()
    }

    private fun Pen.hair(t: Float, worn: Boolean) {
        val flop = if (worn) ease(t, LAND, LAND + 0.5f) else 0f
        blob(C.PINK, 6f, -34f, 12f, -40f, -40f, -30f - 14 * flop, -92f + 34 * flop, 6f - 26 * flop, -112f + 40 * flop, 36f - 14 * flop, -84f + 28 * flop, 40f, -34f, 34f, 2f, 0f, -10f)
        arc(-34f, -22f, 4f, -8f, 38f, -26f, 4f); arc(-34f, -54f, 2f, -38f, 38f, -56f, 4f)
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
        ding(18.75f, 83f, 0.3f); ding(18.9f, 88f, 0.35f); tune(19.2f, 0.15f, 0.25f, Inst.BRASS, 71, 71, 71, 76, -1, -1, 71, 76, 80, -1, -1, -1); chord(20.6f, 0.6f, 0.15f, Inst.BRASS, 64, 68, 71)
        crash(21.35f, 0.9f); for (i in 0..7) block(21.6f + i * i * 0.012f + i * 0.05f, 80f - i, 0.35f)
    }
}
