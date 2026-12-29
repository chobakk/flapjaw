package com.flapjaw.game.scenes

import com.flapjaw.game.ui.C
import kotlin.math.abs

private const val CAPTAIN = 0; private const val BERG = 1
private const val ICE = 0xFFE4F6FF.toInt(); private const val DEEP_ICE = 0xFF86CFE6.toInt(); private const val RAM = 9f

/** A proud captain orders an iceberg out of his way, until he sees the rest of it. */
internal object RightOfWay : Film("berg", 19600,
    Voice("captain", C.TOMATO, 900, 3000, 5000, 7300, 9200, 10700, 15600, 17300),
    Voice("berg", 0xFF6EC4EA.toInt(), 3100, 5000, 7000, 8900, 10700, 12600, 17000, 18800)) {

    override val light = Light(250f, -200f, 0xFFFFE9B0.toInt(), 0.16f, 0xFF2A2060.toInt(), 0.2f)

    override fun Pen.play(t: Float) {
        c.drawColor(0xFFFFD98A.toInt())
        push()
        val dive = if (t < 15.4f) ease(t, 12.5f, 13.7f) else 0f
        camera(mix(396f, 500f, dive), mix(262f, 865f, dive) + 10 * jolt(t, RAM, 0.6f), mix(1.08f, 0.36f, dive))
        ball(420f, 200f, 90f, 90f, C.TOMATO, 6f)
        for (i in 0..3) { val x = i * 290f - 60 - t * 6; blob(C.WHITE, 5f, x - 90, 96f + 40 * rnd(i), x - 40, 66f + 40 * rnd(i), x + 30, 60f + 40 * rnd(i), x + 90, 96f + 40 * rnd(i), x, 104f + 40 * rnd(i)) }
        if (dive > 0f) { box(-900f, 420f, 1900f, 2400f, C.TEAL, 0f); depths(t) } else sea(395f, t * 0.1f, PINE)
        ship(t)
        berg(t)
        if (dive > 0f) for (i in -1..1) at(i * 1100f, 0f) { for (k in 0..7) arc(-150f + k * 140, 430f, -80f + k * 140, 462f, -10f + k * 140, 430f, 12f, C.WHITE) } else sea(440f, -t * 0.14f, C.TEAL)
        pop()
    }

    private fun Pen.depths(t: Float) {
        blob(PINE, 12f, -1000f, 2000f, -500f, 1590f, 200f, 1640f, 900f, 1580f, 1500f, 1650f, 2000f, 2000f)
        // the rest of it: folded arms, belly, slippers
        limb(330f, 1250f, 300f, 1550f, 340f, 1f, 170f, DEEP_ICE, 30f); limb(760f, 1250f, 800f, 1550f, 340f, -1f, 170f, DEEP_ICE, 30f)
        blob(C.PINK, 14f, 130f, 1640f, 180f, 1560f, 320f, 1540f, 420f, 1590f, 430f, 1640f); blob(C.PINK, 14f, 650f, 1640f, 670f, 1580f, 800f, 1540f, 930f, 1570f, 970f, 1640f); ball(210f, 1560f, 44f, 40f, C.WHITE, 12f); ball(740f, 1560f, 44f, 40f, C.WHITE, 12f)
        blob(DEEP_ICE, 16f, 400f, 380f, 780f, 380f, 1010f, 620f, 1080f, 940f, 960f, 1300f, 560f, 1400f, 180f, 1310f, 50f, 960f, 140f, 620f)
        blob(ICE, 10f, 260f, 1010f, 560f, 950f, 860f, 1010f, 830f, 1240f, 560f, 1320f, 300f, 1240f); ball(560f, 1140f, 16f, 22f, C.INK, 0f)
        limb(150f, 660f, 700f, 850f, 700f, 1f, 150f, DEEP_ICE, 28f); limb(1000f, 660f, 430f, 860f, 720f, -1f, 150f, DEEP_ICE, 28f)
        ball(690f, 850f, 95f, 90f, DEEP_ICE, 14f); for (i in 0..3) { val a = 0.25f * abs(wave(t, 0.8f, i * 0.1f)); ball(350f + i * 40, 850f - 40 * a, 36f, 60f, DEEP_ICE, 12f) }
        // small, unimpressed neighbours
        for (i in 0..5) { val x = ((i * 430f + t * 90) % 2500) - 700; at(x, 560f + 170f * i % 900, 0f, 1.6f) { ball(0f, 0f, 34f, 20f, if (i % 2 == 0) C.MUSTARD else C.PINK, 7f); poly(if (i % 2 == 0) C.MUSTARD else C.PINK, 7f, -28f, 0f, -58f, -18f, -58f, 18f); eye(16f, -4f, 9f, 0.4f, -0.6f, 0f, C.PINK) } }
    }

    private fun Pen.berg(t: Float) {
        val m = mouth(BERG); val awake = ease(t, 2.6f, 3f) * (1 - 0.75f * ease(t, 18.4f, 19.2f)); val laugh = during(t, 7f, 8.9f); val smug = during(t, 10.4f, 14f)
        at(585f, 430f + 5 * wave(t, 0.3f) + 5 * laugh * abs(wave(t, 3f)), 1.2f * wave(t, 0.25f) + 2 * jolt(t, RAM, 0.8f, 3f)) {
            flap(140f, -92f, -160f, m, 27f, 5) {
                poly(ICE, 8f, -120f, -170f, -206f, -118f, -110f, -104f)
                poly(ICE, 8f, -190f, 40f, -176f, -50f, -150f, -110f, -118f, -190f, -70f, -240f, -34f, -330f, 14f, -286f, 50f, -340f, 96f, -230f, 138f, -170f, 152f, -60f, 196f, 40f)
                poly(C.SKY, 0f, 14f, -280f, 50f, -330f, 92f, -226f, 134f, -166f, 148f, -58f, 188f, 40f, 110f, 40f, 92f, -120f, 48f, -200f)
                line(14f, -286f, 48f, -200f, 4f); line(48f, -200f, 92f, -120f, 4f); line(92f, -120f, 110f, 40f, 4f); line(-118f, -190f, -96f, -176f, 4f); line(-150f, 10f, -120f, -20f, 4f); line(-60f, 14f, -20f, -16f, 4f)
                val lid = mix(1f, maxOf(0.5f - 0.2f * smug, blink(t, 3)), awake)
                if (laugh > 0.5f) { glad(-88f, -156f, 22f); glad(-22f, -156f, 22f) } else { eye(-88f, -158f, 26f, -0.6f, 0.35f, lid, C.SKY); eye(-22f, -158f, 26f, -0.6f, 0.35f, lid, C.SKY) }
                brow(-90f, -196f - 8 * smug, 24f, 7f, 10f, DEEP_ICE); brow(-20f, -196f, 24f, -4f, 10f, DEEP_ICE)
                mark(BERG, -40f, -345f)
            }
            // a penguin sleeps on top through all of it
            at(96f - 9 * m, -236f - 90 * m, 10 * m, 1f) { val z = 1 + 0.05f * wave(t, 0.4f); at(0f, 6f, 0f, 1f, z) { blob(C.INK, 4f, -18f, 0f, -22f, -34f, 0f, -58f, 20f, -34f, 18f, 0f); blob(C.WHITE, 0f, -14f, -4f, -15f, -28f, -2f, -36f, 8f, -26f, 8f, -4f); poly(C.MUSTARD, 3f, -16f, -44f, -32f, -38f, -16f, -34f); arc(-12f, -44f, -8f, -40f, -4f, -44f, 3f, C.WHITE) } }
            val point = during(t, 11.2f, 13.2f, 0.4f)
            if (point > 0.02f) { val hy = -100f + 46 * point + 16 * wave(t, 1.6f); limb(-120f, -30f, -236f, hy, 170f, 1f, 28f, ICE); limb(-236f, hy + 8, -238f, hy + 72, 20f, 0f, 16f, ICE); hand(-236f, hy, 23f, ICE, -30f) }
        }
    }

    private fun Pen.ship(t: Float) {
        val hit = jolt(t, RAM, 0.9f, 5f); val bent = t > RAM
        var x = mix(-260f, 205f, ease(t, -0.4f, 1.6f)) + 65 * ease(t, 8.2f, RAM) - 60 * ease(t, RAM, 9.6f)
        x -= 560 * ease(t, 16.7f, 18.9f)
        val hurry = during(t, 16.6f, 19f)
        at(x, 432f + 7 * wave(t, 0.4f), 2 * wave(t, 0.4f, 0.2f) - 6 * hit) {
            // cabin and funnel
            box(-150f, -196f, -50f, -90f, C.WHITE, 6f); box(-166f, -210f, -36f, -192f, C.TEAL, 6f, 5f); ball(-122f, -148f, 15f, 15f, C.SKY, 5f); ball(-78f, -148f, 15f, 15f, C.SKY, 5f)
            poly(C.MUSTARD, 6f, -130f, -210f, -124f, -290f, -78f, -290f, -74f, -210f); box(-130f, -300f, -72f, -276f, C.INK, 5f)
            for (i in 0..3) { val u = (t * (0.5f + hurry) + i * 0.25f) % 1f; ball(-100f - 70 * u + 40 * hurry * u, -310f - 110 * u, 12f + 26 * u, 10f + 22 * u, C.WHITE, 4f) }
            captain(t)
            shape(C.TOMATO, 7f) {
                moveTo(-216f, -92f)
                if (bent) { lineTo(120f, -92f); lineTo(134f, -112f); lineTo(142f, -76f); lineTo(156f, -92f); lineTo(150f, -52f); lineTo(134f, -36f); lineTo(140f, -8f) } else { lineTo(140f, -92f); lineTo(214f, -116f); quadTo(180f, -30f, 150f, 30f) }
                lineTo(120f, 70f); lineTo(-190f, 70f); close()
            }
            line(-214f, -70f, if (bent) 134f else 194f, -70f, 9f, C.WHITE); for (i in 0..3) ball(-150f + i * 72, -34f, 14f, 14f, CREAM, 5f)
        }
    }

    private fun Pen.captain(t: Float) {
        val m = mouth(CAPTAIN); val rage = during(t, 4.9f, 7.5f) + during(t, 9.1f, 10.9f); val small = ease(t, 14f, 15f); val tip = during(t, 15.7f, 17.4f)
        at(60f, -92f - 12 * abs(wave(t, 2.6f)) * rage - 3 * m, 5 * rage * wave(t, 2.6f) - 6 * small + 12 * tip * abs(wave(t, 0.9f)), 1f - 0.08f * small) {
            limb(-16f, -40f, -20f, 0f, 42f, 1f, 18f, NIGHT); limb(16f, -40f, 22f, 0f, 42f, -1f, 18f, NIGHT)
            blob(C.WHITE, 6f, -40f, -126f, 0f, -136f, 38f, -126f, 56f, -70f, 44f, -26f, -42f, -26f, -52f, -70f)
            line(4f, -128f, 8f, -30f, 4f); for (i in 0..2) { ball(22f, -104f + i * 26, 5f, 5f, C.MUSTARD, 3f); ball(-10f, -104f + i * 26, 5f, 5f, C.MUSTARD, 3f) }
            // hands: shooing away, rule book, then the hat
            val shoo = during(t, 0.9f, 3.1f)
            var ax = 60f; var ay = -60f; ax = mix(ax, 104f + 14 * wave(t, 1.6f), shoo); ay = mix(ay, -110f + 14 * wave(t, 1.6f, 0.2f), shoo); ax = mix(ax, 98f, rage); ay = mix(ay, -170f + 26 * wave(t, 3f), rage); ax = mix(ax, 34f, small); ay = mix(ay, -88f, small); ax = mix(ax, 104f, tip); ay = mix(ay, -212f + 8 * wave(t, 1.8f), tip)
            var bx = -62f; var by = -64f; bx = mix(bx, 84f, rage); by = mix(by, -84f, rage); bx = mix(bx, 26f, small); by = mix(by, -80f, small)
            limb(-34f, -112f, bx, by, 84f, 1f, 19f, C.WHITE); hand(bx, by, 12f, PEACH)
            at(0f, -134f, -5 * m + 6 * rage) {
                flap(-40f, 2f, 54f, m, 38f, 4) {
                    blob(PEACH, 6f, -42f, -30f, -24f, -58f, 24f, -58f, 46f, -32f, 58f, 6f, 40f, 30f, 0f, 30f, -38f, 10f)
                    ball(-22f, -10f, 9f, 11f, PEACH, 4f)
                    blob(PEACH, 5f, 38f, -34f, 74f, -22f, 66f, -6f, 42f, -8f)
                    blob(C.TOMATO, 5f, 6f, -2f, 30f, -16f, 60f, -8f, 88f, -22f, 78f, 0f, 44f, 1f)
                    val fear = small; val r = 12f + 6 * fear; val down = if (t in 11f..15.4f) 0.8f else 0f
                    eye(8f, -34f, r, 0.8f, down, maxOf(blink(t, 1), 0.3f * rage), PEACH); eye(36f, -36f, r, 0.8f, down, maxOf(blink(t, 1), 0.3f * rage), PEACH)
                    brow(6f, -52f - 4 * fear, 13f, 20 * rage - 18 * fear, 7f, C.TOMATO); brow(38f, -54f - 4 * fear, 12f, -20 * rage + 18 * fear, 7f, C.TOMATO)
                    if (tip < 0.5f) hat(0f, -58f)
                    if (fear > 0.5f) { val u = (t * 1.2f) % 1f; blob(C.SKY, 4f, -22f, -46f + 50 * u, -15f, -32f + 50 * u, -22f, -24f + 50 * u, -29f, -32f + 50 * u) }
                    mark(CAPTAIN, 0f, -112f)
                }
            }
            limb(32f, -112f, ax, ay, 88f, -1f, 19f, C.WHITE); hand(ax, ay, 12f, PEACH); line(ax - 14, ay + 8, ax - 4, ay + 14, 4f, C.MUSTARD)
            if (rage > 0.5f) at(ax, ay - 14, 14 * wave(t, 3f)) { box(-26f, -44f, 26f, 6f, C.TEAL, 5f, 3f); box(-18f, -38f, 20f, 0f, CREAM, 3f); line(-10f, -28f, 12f, -28f, 3f); line(-10f, -18f, 12f, -18f, 3f) }
            if (tip >= 0.5f) hat(ax + 4, ay - 6)
        }
    }
    private fun Pen.hat(x: Float, y: Float) = at(x, y, -6f) { blob(C.WHITE, 6f, -44f, -4f, -58f, -36f, 0f, -52f, 58f, -36f, 44f, -4f); box(-44f, -14f, 44f, 4f, NIGHT, 5f); poly(C.INK, 4f, 14f, 4f, 66f, 14f, 44f, -4f); ball(4f, -20f, 9f, 9f, C.MUSTARD, 4f) }

    override fun Band.score() {
        // pompous march in B flat
        val b = 60f / 112; val roots = intArrayOf(34, 34, 39, 34, 41, 34, 41, 34); val th = intArrayOf(62, 62, 63, 62, 60, 62, 63, 62)
        for (beat in 0..23) { val k = beat / 2 % 8; val at = beat * 2 * b / 2 * 1f; note(at, (roots[k] + if (beat % 2 == 1) 7 else 0) * 1f, b * 0.5f, 0.55f, Inst.TUBA); chord(at + b / 2, b * 0.25f, 0.13f, Inst.BRASS, th[k], th[k] + (if (k == 4 || k == 6) 3 else 3), 58 + (if (k == 2) 0 else -5) + 12); if (beat % 2 == 0) kick(at, 0.35f) else snare(at, 0.2f) }
        tune(0f, b / 2, 0.24f, Inst.BRASS, 70, -1, 70, 74, 77, -1, 74, -1, 75, 74, 75, 79, 77, -1, -1, -1, 77, -1, 75, 72, 74, -1, 70, -1, 72, 70, 69, 67, 65, -1, -1, -1)
        dip(3f, 5f, 0.25f, 0.2f); dip(8.9f, 19.6f)
        chord(1.1f, 0.35f, 0.3f, Inst.BRASS, 45, 52); chord(1.6f, 0.8f, 0.3f, Inst.BRASS, 45, 52)
        for (i in 0..4) hiss(i * 4f, 3.8f, 380f, 600f, 0.16f, 0f, true)
        sweep(2.6f, 0.5f, 200f, 320f, 0.15f, Inst.WAIL); sweep(8.2f, 0.8f, 70f, 140f, 0.4f, Inst.TUBA); crash(RAM, 1.2f); boing(RAM + 0.1f, 0.5f, 90f, 1f); for (i in 0..4) sweep(RAM + 0.2f + i * 0.11f, 0.09f, 320f - 30 * i, 260f - 30 * i, 0.3f, Inst.REED)
        // down, down, down
        sweep(12.4f, 1.4f, 420f, 60f, 0.35f, Inst.WAIL); for (i in 0..5) pop(12.8f + i * 0.17f, 0.25f, 300f + 120 * (i % 3)); hiss(12.5f, 2.9f, 180f, 120f, 1f, 0.2f, true)
        chord(13.7f, 1.4f, 0.3f, Inst.BRASS, 34, 41, 46); note(13.7f, 22f, 1.6f, 0.7f, Inst.TUBA); kick(13.7f, 1f)
        // retreat on tiptoe, then a lullaby
        for (i in 0..9) { note(16.6f + i * 0.17f, 58f + (i % 4) * 2, 0.1f, 0.24f, Inst.PLUCK); hiss(16.6f + i * 0.17f, 0.12f, 900f, 500f, 0.25f) }
        tune(17.4f, 0.3f, 0.22f, Inst.VIBES, 77, 74, 70, 74, 70, 65, -1)
    }
}
