package com.flapjaw.game.scenes

import com.flapjaw.game.ui.C
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

private const val CAPTAIN = 0; private const val BERG = 1
private const val ICE = 0xFFE4F6FF.toInt(); private const val DEEP_ICE = 0xFF86CFE6.toInt(); private const val RAM = 9f

/** A proud captain orders an iceberg out of his way, until he sees the rest of it. */
internal object RightOfWay : Film("berg", 19600,
    Voice("captain", C.TOMATO, 900, 3000, 5000, 7300, 9200, 10700, 15600, 17300),
    Voice("berg", 0xFF6EC4EA.toInt(), 3100, 5000, 7000, 8900, 10700, 12600, 17000, 18800)) {

    override val light = Light(420f, 130f, 0xFFFFEDB8.toInt(), 0.22f, 0xFF8C7CD8.toInt(), 0.42f, 0xFFFFF6D8.toInt(), 0xFF241038.toInt(), 0.6f)

    private val sky = Flat(-130f, -90f, 930f, 900f, 0.8f, solid = true) {
        tint(0f, -60f, 0f, 420f, 0xFFE8806A.toInt(), 0xFFFFB266.toInt(), 0xFFFFD98A.toInt(), 0xFFFFF0B8.toInt()); box(-130f, -90f, 930f, 900f, C.WHITE, 0f); plain()
        // rays of card behind the sun
        for (i in 0..15) at(420f, 200f, 11.25f + i * 22.5f) { poly(0x2EFFFFFF, 0f, 0f, 0f, 900f, -88f, 900f, 88f) }
        puff(420f, 200f, 300f, 300f, 0xFFFFE28A.toInt(), 0.9f); ball(420f, 200f, 96f, 96f, 0xFFFF8A4A.toInt(), 7f); tint(0f, 110f, 0f, 290f, 0xFFFF6A3A.toInt(), C.TOMATO); ball(420f, 200f, 84f, 84f, C.TOMATO, 5f); plain()
        gleam = 0.3f; for (i in 0..5) { val x = -90f + i * 200; val y = 356f + 14 * rnd(i); tint(0f, y - 40, 0f, y + 40, 0xFFF7A08A.toInt(), 0xFFFFD39A.toInt()); cloud(x, y, 1.4f, 0xFFF7B08A.toInt(), 6f) }; plain()
    }
    /** The sea as nobody up there knows it. */
    private val deep = Flat(-960f, 420f, 1960f, 1960f, 0.34f, solid = true) {
        tint(0f, 420f, 0f, 1960f, 0xFF35D0BC.toInt(), C.TEAL, 0xFF0B6F86.toInt(), 0xFF123A66.toInt(), 0xFF14204A.toInt()); box(-960f, 420f, 1960f, 1960f, C.TEAL, 0f); plain()
        gleam = 0.15f
        blob(0xFF14657C.toInt(), 30f, -1100f, 2000f, -960f, 1330f, -620f, 1180f, -330f, 1420f, -60f, 1360f, 60f, 1700f, 300f, 2000f); blob(0xFF14657C.toInt(), 30f, 900f, 2000f, 1080f, 1480f, 1330f, 1260f, 1640f, 1130f, 2000f, 1280f, 2050f, 2000f)
        tint(0f, 1560f, 0f, 1960f, 0xFF1E8C86.toInt(), 0xFF153E62.toInt()); blob(PINE, 24f, -1100f, 2100f, -960f, 1660f, -500f, 1590f, 200f, 1640f, 900f, 1580f, 1500f, 1650f, 2000f, 1600f, 2100f, 2100f); plain()
        for (i in 0..13) { val x = -900f + i * 215; if (x in 60f..1040f) continue; val y = 1640f - 20 * rnd(i); val q = if (i % 3 == 0) 0xFFE86A8A.toInt() else if (i % 3 == 1) 0xFFF0A040.toInt() else 0xFF6A5BC8.toInt(); for (k in -2..2) limb(x, y + 20, x + k * 46f, y - 130 - 60 * rnd(i + k + 9), 190f, 0.4f, 26f - 3 * kotlin.math.abs(k), q, 18f) }
        for (i in 0..8) ball(-800f + i * 330, 1760f + 70 * rnd(i), 50f + 40 * rnd(i), 30f + 18 * rnd(i), 0xFF2A6F8C.toInt(), 14f)
        fog(1960f, 900f, 0xFF10204C.toInt(), 0.5f, -960f, 1960f)
    }
    /** The rest of it: folded arms, belly, slippers. */
    private val body = Flat(0f, 330f, 1120f, 1680f, 0.6f, off = 60f) {
        val high = 0xFFD8F6FF.toInt(); val low = 0xFF3F86C0.toInt()
        tint(0f, 1240f, 0f, 1560f, 0xFF6EBBDD.toInt(), 0xFF3468A8.toInt()); limb(330f, 1250f, 300f, 1550f, 340f, 1f, 170f, DEEP_ICE, 30f); limb(760f, 1250f, 800f, 1550f, 340f, -1f, 170f, DEEP_ICE, 30f)
        tint(0f, 1530f, 0f, 1650f, 0xFFFFB4C6.toInt(), 0xFFC05A92.toInt()); blob(C.PINK, 22f, 130f, 1640f, 180f, 1560f, 320f, 1540f, 420f, 1590f, 430f, 1640f); blob(C.PINK, 22f, 650f, 1640f, 670f, 1580f, 800f, 1540f, 930f, 1570f, 970f, 1640f); plain()
        for (x in floatArrayOf(210f, 740f)) for (k in 0..7) ball(x + 34 * cos(k * 0.785f), 1560f + 30 * sin(k * 0.785f), 26f, 24f, C.WHITE, 8f)
        tint(200f, 400f, 760f, 1380f, high, 0xFFA8DDF2.toInt(), DEEP_ICE, low); blob(DEEP_ICE, 30f, 400f, 380f, 780f, 380f, 1010f, 620f, 1080f, 940f, 960f, 1300f, 560f, 1400f, 180f, 1310f, 50f, 960f, 140f, 620f)
        plain(); push(); c.clipPath(path) // facets under the skin of the ice
        for (i in 0..8) { val x = 120f + 880 * rnd(i); val y = 430f + 860 * rnd(i + 9); poly(if (i % 2 == 0) 0x30FFFFFF else 0x223070B0, 0f, x, y, x + 190, y - 90, x + 260, y + 130, x + 40, y + 210) }
        pop(); tint(300f, 960f, 800f, 1300f, C.WHITE, 0xFFB4E2F6.toInt()); blob(ICE, 18f, 260f, 1010f, 560f, 950f, 860f, 1010f, 830f, 1240f, 560f, 1320f, 300f, 1240f); plain(); ball(560f, 1140f, 16f, 22f, C.INK, 0f); arc(540f, 1118f, 556f, 1106f, 574f, 1116f, 6f, 0x66305080)
        tint(200f, 560f, 700f, 960f, high, DEEP_ICE, 0xFF5AA6D2.toInt()); limb(150f, 660f, 700f, 850f, 700f, 1f, 150f, DEEP_ICE, 38f); limb(1000f, 660f, 430f, 860f, 720f, -1f, 150f, DEEP_ICE, 38f); ball(690f, 850f, 95f, 90f, DEEP_ICE, 24f); plain()
    }

    override fun Pen.play(t: Float) {
        push()
        val dive = if (t < 15.4f) ease(t, 12.5f, 13.7f) else 0f; val hit = t - RAM
        // slow push in on the quarrel, a kick from the ram, and then all the way down
        camera(mix(396f + 14 * during(t, 5f, 12.4f, 1f), 500f, dive), mix(262f, 865f, dive) + 14 * jolt(t, RAM, 0.8f), mix(1.08f + 0.07f * during(t, 5f, 12.4f, 1.5f), 0.36f, dive), 1.2f * jolt(t, RAM, 0.8f, 6f))
        flat(sky, 0.2f)
        plane(0.3f) { for (i in 0..3) cloud(((i * 290f - 60 - t * 6 + 1200) % 1200) - 130, 84f + 46 * rnd(i), 0.9f + 0.3f * rnd(i + 3), 0xFFFFD0A4.toInt()); for (i in 0..2) { val x = 640f - 14 * t + 46 * i; val y = 150f + 18 * i + 7 * wave(t, 0.3f, i * 0.3f); val f = 8 * wave(t, 1.3f, i * 0.27f); arc(x - 15, y - f, x - 5, y - 6, x, y, 4f, 0xFF8A3A5A.toInt()); arc(x, y, x + 5, y - 6, x + 15, y - f, 4f, 0xFF8A3A5A.toInt()) } }
        plane(0.3f) { glow(420f, 200f, 260f, 0xFFB85A1C.toInt(), 0.5f + 0.05f * wave(t, 0.3f)) }
        if (dive > 0f) { put(deep); depths(t, dive) } else { sea(395f, t * 0.1f, PINE, deep = 130f); glitter(430f, 408f, t, 0xFFFFE0A0.toInt(), 0.9f, 4) }
        ship(t)
        berg(t)
        if (hit in 0f..1.6f) { // the ram: a wall of spray and a few of the berg's corners
            puffs(392f, 436f, hit / 1.1f, 60f, C.WHITE, 8, 1.7f); for (i in 0..11) { val v = 0.5f + rnd(i); bead(392f + (i - 5.5f) * 56 * hit * v, 420f - 560 * hit * v + 620 * hit * hit, 1f + rnd(i + 4)) }
            for (i in 0..8) at(410f + (i - 4f) * 64 * hit, 330f - (200 + 330 * rnd(i)) * hit + 640 * hit * hit, 500 * hit * (rnd(i) - 0.3f)) { poly(if (i % 2 == 0) ICE else C.SKY, 5f, -14f, -9f, 12f, -15f, 17f, 8f, -6f, 14f) } }
        if (dive > 0f) surface(t, dive) else { sea(440f, -t * 0.14f, C.TEAL, w = 9f); glitter(420f, 462f, t, 0xFFFFE8B0.toInt(), 0.7f, 6) }
        pop()
        if (dive == 0f) dust(0f, 40f, 800f, 420f, 12, 0xFFFFF0C8.toInt(), 0.4f)
    }

    /** Light breaking through from above, and the line where the two worlds meet. */
    private fun Pen.surface(t: Float, dive: Float) {
        for (i in 0..4) { val x = -300f + i * 420 + 40 * wave(t, 0.13f, i * 0.2f); beam(x, 380f, x - 330, 1720f, 520f, 0xFFBFFFF0.toInt(), dive * (0.24f + 0.1f * wave(t, 0.3f, i * 0.37f))) }
        for (i in -1..1) at(i * 1100f, 0f) { for (n in 0..1) for (k in 0..7) arc(-150f + k * 140, 430f + n * 22, -80f + k * 140, 462f + n * 26 + 6 * wave(t, 0.5f, k * 0.2f), -10f + k * 140, 430f + n * 22, if (n == 0) 15f else 8f, C.WHITE.fade(if (n == 0) 1f else 0.4f)) }
        for (i in 0..21) { val u = (t * (0.1f + 0.1f * rnd(i)) + rnd(i + 5)) % 1f; val r = 9f + 16 * rnd(i + 9); val x = -480f + 1960 * rnd(i + 30) + 26 * wave(t, 0.5f, rnd(i)); val y = 1640f - 1200 * u; stroke(0xCCE8FFFA.toInt(), 5f); c.drawCircle(x, y, r, p); arc(x - r * 0.5f, y - r * 0.2f, x - r * 0.3f, y - r * 0.6f, x + r * 0.1f, y - r * 0.6f, 4f, C.WHITE) }
    }

    private fun Pen.depths(t: Float, dive: Float) {
        glow(560f, 760f, 900f, 0xFF1A6A7A.toInt(), 0.6f * dive)
        put(body)
        for (i in 0..3) { val a = 0.25f * abs(wave(t, 0.8f, i * 0.1f)); ball(350f + i * 40, 850f - 40 * a, 36f, 60f, DEEP_ICE, 14f); puff(344f + i * 40, 822f - 40 * a, 26f, 30f, C.WHITE, 0.5f) }
        // small, unimpressed neighbours
        for (i in 0..6) { val x = ((i * 430f + t * 90) % 2500) - 700; val q = if (i % 2 == 0) C.MUSTARD else C.PINK; at(x, 560f + 170f * i % 900 + 16 * wave(t, 0.4f, rnd(i)), 5 * wave(t, 0.4f, rnd(i) + 0.25f), 1.7f) { poly(q, 7f, -26f, 0f, -58f - 5 * wave(t, 2f, rnd(i)), -18f, -58f + 5 * wave(t, 2f, rnd(i)), 18f); ball(0f, 0f, 34f, 20f, q, 7f); poly(blend(q, C.TOMATO, 0.4f), 4f, -8f, -16f, 12f, -30f, 14f, -16f); arc(2f, -10f, 10f, 0f, 2f, 11f, 3f, 0x55402030); eye(18f, -4f, 9f, 0.4f, -0.6f, 0f, C.PINK) } }
    }

    private fun Pen.berg(t: Float) {
        val m = mouth(BERG); val awake = ease(t, 2.6f, 3f) * (1 - 0.75f * ease(t, 18.4f, 19.2f)); val laugh = during(t, 7f, 8.9f); val smug = during(t, 10.4f, 14f)
        at(585f, 430f + 5 * wave(t, 0.3f) + 5 * laugh * abs(wave(t, 3f)), 1.2f * wave(t, 0.25f) + 2 * jolt(t, RAM, 0.8f, 3f)) {
            flap(140f, -92f, -160f, m, 27f, 5) {
                poly(ICE, 8f, -120f, -170f, -206f, -118f, -110f, -104f)
                poly(ICE, 5.5f, -190f, 40f, -176f, -50f, -150f, -110f, -118f, -190f, -70f, -240f, -34f, -330f, 14f, -286f, 50f, -340f, 96f, -230f, 138f, -170f, 152f, -60f, 196f, 40f)
                poly(C.SKY, 0f, 14f, -280f, 50f, -330f, 92f, -226f, 134f, -166f, 148f, -58f, 188f, 40f, 110f, 40f, 92f, -120f, 48f, -200f)
                poly(0x66FFFFFF, 0f, -118f, -190f, -70f, -240f, -34f, -330f, -20f, -250f, -60f, -200f); poly(0x33609CD0, 0f, -34f, -330f, 14f, -286f, 0f, -214f, -20f, -250f); poly(0x44FFFFFF, 0f, -176f, -50f, -150f, -110f, -120f, -20f, -170f, 30f)
                poly(0x3D3F78B8, 0f, 50f, -340f, 96f, -230f, 74f, -166f, 48f, -200f); poly(0x3D3F78B8, 0f, 138f, -170f, 152f, -60f, 100f, -40f, 92f, -120f); line(14f, -286f, 48f, -200f, 3f, 0x99FFFFFF.toInt()); line(48f, -200f, 92f, -120f, 3f, 0x99FFFFFF.toInt()); line(92f, -120f, 110f, 40f, 3f, 0x99FFFFFF.toInt()); line(-60f, 14f, -20f, -16f, 4f, 0x884C94C0.toInt()); line(-20f, -16f, 10f, 4f, 3f, 0x884C94C0.toInt())
                for (i in 0..5) { val f = wave(t, 0.5f, rnd(i)); if (f > 0.4f) at(-130f + 230 * rnd(i + 2), -270f + 240 * rnd(i + 6), 20f, (f - 0.4f) * 1.4f) { star(C.WHITE, 0f, 17f, 4, 0.14f) } }
                val lid = mix(1f, maxOf(0.5f - 0.2f * smug, blink(t, 3)), awake)
                if (laugh > 0.5f) { glad(-88f, -156f, 22f); glad(-22f, -156f, 22f) } else { eye(-88f, -158f, 26f, -0.6f, 0.35f, lid, C.SKY); eye(-22f, -158f, 26f, -0.6f, 0.35f, lid, C.SKY) }
                brow(-90f, -196f - 8 * smug, 24f, 7f, 10f, DEEP_ICE); brow(-20f, -196f, 24f, -4f, 10f, DEEP_ICE)
                puff(-128f, -120f, 26f, 15f, 0xFFFF9EB5.toInt(), 0.35f + 0.4f * laugh); mark(BERG, -40f, -345f)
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
            box(-150f, -196f, -50f, -90f, C.WHITE, 6f); box(-166f, -210f, -36f, -192f, C.TEAL, 7f, 5f); for (k in 0..1) { ball(-122f + 44 * k, -148f, 18f, 18f, C.MUSTARD, 4f); ball(-122f + 44 * k, -148f, 12f, 12f, 0xFFFFE9A0.toInt(), 0f); arc(-129f + 44 * k, -150f, -127f + 44 * k, -157f, -120f + 44 * k, -157f, 3f, C.WHITE) }; box(-148f, -108f, -52f, -100f, 0xFFD8D0E0.toInt(), 0f)
            poly(C.MUSTARD, 6f, -130f, -210f, -124f, -290f, -78f, -290f, -74f, -210f); box(-130f, -300f, -72f, -276f, C.INK, 5f); line(-116f, -270f, -120f, -216f, 6f, 0x55FFFFFF)
            for (i in 0..5) { val u = (t * (0.5f + hurry) + i / 6f) % 1f; puff(-100f - 90 * u + 40 * hurry * u, -308f - 130 * u, 22f + 46 * u, 20f + 38 * u, if (i % 2 == 0) 0xFF8E7C9A.toInt() else 0xFFE8D8D0.toInt(), 0.9f * (1 - u * u)) }
            captain(t)
            shape(C.TOMATO, 7f) {
                moveTo(-216f, -92f)
                if (bent) { lineTo(120f, -92f); lineTo(134f, -112f); lineTo(142f, -76f); lineTo(156f, -92f); lineTo(150f, -52f); lineTo(134f, -36f); lineTo(140f, -8f) } else { lineTo(140f, -92f); lineTo(214f, -116f); quadTo(180f, -30f, 150f, 30f) }
                lineTo(120f, 70f); lineTo(-190f, 70f); close()
            }
            line(-214f, -70f, if (bent) 134f else 194f, -70f, 9f, C.WHITE); for (i in 0..1) line(-204f + 6 * i, -8f + 26 * i, 128f, -8f + 26 * i, 3f, 0x44301020); for (i in 0..3) { ball(-150f + i * 72, -34f, 17f, 17f, C.MUSTARD, 4f); ball(-150f + i * 72, -34f, 11f, 11f, 0xFF3A3A78.toInt(), 0f); arc(-157f + i * 72, -36f, -155f + i * 72, -42f, -149f + i * 72, -42f, 3f, C.WHITE) }
            for (i in 0..3) puff(-200f + 100 * i + 20 * wave(t, 0.6f, rnd(i)), 8f, 70f, 14f, C.WHITE, 0.55f)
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
                    puff(20f, 6f, 20f, 13f, C.TOMATO, 0.35f + 0.5f * rage)
                    val fear = small; val r = 12f + 6 * fear; val down = if (t in 11f..15.4f) 0.8f else 0f
                    eye(8f, -34f, r, 0.8f, down, maxOf(blink(t, 1), 0.3f * rage), PEACH); eye(36f, -36f, r, 0.8f, down, maxOf(blink(t, 1), 0.3f * rage), PEACH)
                    brow(6f, -52f - 4 * fear, 13f, 20 * rage - 18 * fear, 7f, C.TOMATO); brow(38f, -54f - 4 * fear, 12f, -20 * rage + 18 * fear, 7f, C.TOMATO)
                    if (tip < 0.5f) hat(0f, -58f)
                    if (fear > 0.5f) { val u = (t * 1.2f) % 1f; bead(-22f, -36f + 50 * u, 1.1f) }
                    mark(CAPTAIN, 0f, -112f)
                }
            }
            limb(32f, -112f, ax, ay, 88f, -1f, 19f, C.WHITE); hand(ax, ay, 12f, PEACH); line(ax - 14, ay + 8, ax - 4, ay + 14, 4f, C.MUSTARD)
            if (rage > 0.5f) at(ax, ay - 14, 14 * wave(t, 3f)) { box(-26f, -44f, 26f, 6f, C.TEAL, 5f, 3f); box(-18f, -38f, 20f, 0f, CREAM, 3f); line(-10f, -28f, 12f, -28f, 3f); line(-10f, -18f, 12f, -18f, 3f) }
            if (tip >= 0.5f) hat(ax + 4, ay - 6)
        }
    }
    private fun Pen.hat(x: Float, y: Float) = at(x, y, -6f) { blob(C.WHITE, 6f, -44f, -4f, -58f, -36f, 0f, -52f, 58f, -36f, 44f, -4f); box(-44f, -14f, 44f, 4f, NIGHT, 5f); poly(C.INK, 4f, 14f, 4f, 66f, 14f, 44f, -4f); ball(4f, -20f, 9f, 9f, C.MUSTARD, 4f); puff(-20f, -36f, 22f, 10f, C.WHITE, 0.8f) }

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
