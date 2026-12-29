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

    override val light = Light(250f, -200f, 0xFFFFE9B0.toInt(), 0.16f, 0xFF2A2060.toInt(), 0.2f)

    override fun Pen.play(t: Float) {
        if (t in 14f..BANG) return closeUp(t)
        c.drawColor(0xFFFFB55C.toInt())
        push(); camera(400f + 8 * jolt(t, BANG, 1f), 300f + 8 * jolt(t, BANG, 0.8f, 17f), 1f + 0.12f * during(t, 12.2f, 14.5f, 0.6f) + 0.04f)
        ball(560f, 250f, 170f, 170f, CREAM, 6f); dots(440f, 300f, 690f, 400f, 26f, 7f, 0xFFFFD98A.toInt())
        blob(0xFFF08A45.toInt(), 5f, -160f, 640f, -100f, 420f, 120f, 372f, 330f, 430f, 520f, 640f); blob(0xFFF08A45.toInt(), 5f, 420f, 640f, 560f, 420f, 760f, 380f, 960f, 450f, 960f, 640f)
        box(-80f, 462f, 900f, 700f, C.MUSTARD, 6f)
        for (i in 0..8) { val h = 20f + i * 98; arc(h, 500f + 80 * rnd(i), h + 18, 492f + 80 * rnd(i), h + 36, 500f + 80 * rnd(i), 4f, WOOD) }
        // picnic
        blob(C.TOMATO, 5f, 330f, 560f, 410f, 520f, 590f, 520f, 640f, 560f); for (i in 0..4) line(375f + i * 52, 536f, 365f + i * 58, 556f, 6f, C.WHITE)
        box(390f, 500f, 450f, 540f, WOOD, 5f, 6f); arc(396f, 500f, 420f, 456f, 444f, 500f, 5f)
        wind(t)
        val hug = during(t, 12.1f, 14.9f, 0.5f)
        if (hug > 0.02f) { cactus(t, hug); balloon(t, hug) } else { balloon(t, 0f); cactus(t, 0f) }
        if (hug > 0f) for (i in 0..4) { val u = (t * 0.55f + i * 0.2f) % 1f; at(330f + 60 * (i - 2) + 14 * wave(t, 0.8f, i * 0.3f), 200f - 190 * u, 0f, hug * 0.9f * sin(u * 3.1f) + 0.01f) { heart() } }
        if (t in BANG..BANG + 0.22f) bang(1 + (t - BANG) * 3)
        // tumbleweed crosses the silence
        if (t > 17.9f) { val u = t - 17.9f; at(-60f + 480 * u, 520f - 46 * abs(wave(t, 0.9f)), 300 * u) { ball(0f, 0f, 34f, 34f, WOOD, 5f); arc(-24f, -10f, 0f, 30f, 26f, -8f, 4f); arc(-10f, 26f, 26f, 0f, -4f, -28f, 4f); arc(-28f, 6f, -4f, -24f, 20f, 20f, 4f) } }
        pop()
    }

    private fun Pen.closeUp(t: Float) {
        c.drawColor(C.PINK); dots(0f, 0f, 800f, 260f, 60f, 16f, 0xFFFFB9C9.toInt())
        val out = ease(t, 14.3f, 14.75f); val fall = ease(t, 14.65f, 15.1f)
        push(); camera(400f + 3 * wave(t, 9f), 300f, 1f + 0.25f * ease(t, 14f, BANG))
        blob(GREEN, 9f, -120f, 760f, -100f, 360f, 200f, 300f, 420f, 350f, 600f, 470f, 640f, 760f)
        poly(CREAM, 8f, 372f, 366f, 462f, 100f, 446f, 392f)
        if (out > 0.9f) { at(462f, 100f, t * 90, 1f + 0.4f * wave(t, 3f)) { for (i in 0..3) { turn(90f); line(0f, -18f, 0f, -44f, 7f, C.WHITE) } } }
        at(mix(438f, 470f, out) + 170 * fall, mix(190f, 92f, out) + 620 * fall * fall, 17f + 12 * wave(t, 5f) * (1 - out) + 160 * fall) { poly(WOOD, 8f, -70f, 74f, -56f, -84f, 56f, -84f, 70f, 74f); ball(-20f, -20f, 9f, 7f, BROWN, 0f); ball(24f, 20f, 9f, 7f, BROWN, 0f); ball(16f, -46f, 6f, 5f, BROWN, 0f) }
        pop()
    }

    private fun Pen.wind(t: Float) {
        if (t !in 7.4f..9.8f) return
        for (i in 0..7) { val x = 1000 - ((t - 7.4f) * 900 + i * 330) % 1300; val y = 90f + i * 52; arc(x, y, x + 90, y - 24, x + 150, y, 6f, C.WHITE); arc(x + 150, y, x + 172, y + 16, x + 150, y + 22, 6f, C.WHITE) }
    }
    private fun Pen.heart() = blob(C.TOMATO, 5f, 0f, 24f, -26f, -4f, -15f, -24f, 0f, -12f, 15f, -24f, 26f, -4f)
    private fun Pen.bang(s: Float) = at(345f, 260f, 12f, s) {
        for (k in 0..1) shape(if (k == 0) C.TOMATO else C.WHITE, 8f) { for (i in 0..23) { val a = i * 0.2618f; val r = (if (i % 2 == 0) 230f else 120f) * (1 - 0.4f * k); if (i == 0) moveTo(r, 0f) else lineTo(cos(a) * r, sin(a) * r) }; close() }
    }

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
            blob(C.TOMATO, 6f, -74f, 6f, -56f, -30f, 56f, -30f, 74f, 6f, 58f, 34f, -58f, 34f); box(-82f, -34f, 82f, -10f, C.TOMATO, 6f, 6f)
            at(0f, 0f, 0f, 1f) {
                flap(-56f, -188f, 58f, m, 34f, 4) {
                    blob(GREEN, 7f, -56f, -34f, -62f, -140f, -58f, -262f, 0f, -304f, 58f, -262f, 62f, -140f, 56f, -34f, 0f, -26f)
                    line(-28f, -40f, -30f, -170f, 4f, PINE); line(30f, -40f, 32f, -170f, 4f, PINE); line(-32f, -200f, -28f, -280f, 4f, PINE)
                    for (i in spines.indices step 3) spine(i, t)
                    // face looks right, at the date
                    val lid = maxOf(blink(t, 2), if (hug > 0.5f) 1f else 0.14f * sad); val lx = if (t < 1.8f) 0.4f else 0.8f; val r = 16f + 7 * dodge
                    if (hug > 0.6f) { glad(6f, -238f, 14f); glad(42f, -238f, 12f) } else { eye(4f, -238f, r, lx, 0.1f - 0.4f * nervous, lid, GREEN); eye(42f, -238f, r, lx, 0.1f - 0.4f * nervous, lid, GREEN) }
                    brow(2f, -264f - 6 * dodge, 13f, -16f * (dodge + nervous + sad), 7f); brow(44f, -264f - 6 * dodge, 12f, 16f * (dodge + nervous + sad), 7f)
                    ball(60f, -216f, 13f, 10f, PINE, 4f)
                    // flower behind the ear, bow tie below
                    at(-26f, -290f, -20f) { for (i in 0..4) { turn(72f); ball(0f, -14f, 9f, 11f, C.PINK, 4f) }; ball(0f, 0f, 8f, 8f, C.MUSTARD, 4f) }
                    poly(C.MUSTARD, 5f, 8f, -160f, -18f, -176f, -18f, -142f); poly(C.MUSTARD, 5f, 8f, -160f, 34f, -176f, 34f, -142f); ball(8f, -159f, 7f, 7f, C.MUSTARD, 4f)
                    if (nervous + dodge > 0.4f) { val u = (t * 1.3f) % 1f; blob(C.SKY, 4f, -34f, -262f + 60 * u, -27f, -246f + 60 * u, -34f, -238f + 60 * u, -41f, -246f + 60 * u) }
                    mark(CACTUS, 0f, -318f)
                }
            }
            if (dodge <= 0.1f) arms()
            if (t < 11f && dodge < 0.5f) at(bx, by - 8, 8f) { for (i in -1..1) { line(0f, 0f, i * 18f, -46f, 5f, PINE); at(i * 20f, -52f - (if (i == 0) 10 else 0)) { for (k in 0..4) { turn(72f); ball(0f, -9f, 6f, 8f, if (i == 0) C.TOMATO else C.LILAC, 3f) }; ball(0f, 0f, 6f, 6f, C.MUSTARD, 3f) } }; ball(0f, 6f, 18f, 17f, GREEN, 5f) }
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
            for (i in 1..6) { val w = (u - i * 0.022f).coerceAtLeast(0f); val q = 1 - w; ball(400f + 270 * sin(w * 15f + 3.4f) * (0.35f + 0.65f * q) - 20 * w, 250f + 150 * sin(w * 22f) * q + 100 * w, 16f - 2 * i, 14f - 2 * i, C.WHITE, 4f) }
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
            arc(-70f, -52f, -58f, -74f, -40f, -84f, 9f, C.WHITE)
            ball(20f, 10f, 14f, 9f, C.TOMATO, 0f)
            val tired = t > SPLAT; val lid = if (tired) 0.45f else blink(t, 3)
            if (hug > 0.6f) { glad(28f, -24f, 17f); glad(74f, -24f, 14f) }
            else {
                val r = 20f + 5 * fear; eye(26f, -28f, r, 0.8f, 0f, lid, C.PINK); eye(72f, -28f, r - 2, 0.8f, 0f, lid, C.PINK)
                for (i in -1..1) { line(26f + i * 11, -28f - r + abs(i) * 4, 26f + i * 17, -28f - r - 12 + abs(i) * 4, 4f); line(72f + i * 10, -28f - r + 2 + abs(i) * 4, 72f + i * 16, -28f - r - 10 + abs(i) * 4, 4f) }
            }
            // sun hat
            at(-14f, -98f, -8f) { blob(C.TEAL, 6f, -72f, 8f, -34f, -4f, -26f, -40f, 24f, -42f, 34f, -4f, 74f, 8f, 0f, 18f); box(-28f, -14f, 34f, -2f, CREAM, 4f) }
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
