package com.flapjaw.game.scenes

import com.flapjaw.game.ui.C
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

private const val DETECTIVE = 0; private const val CONSTABLE = 1; private const val JAR = 2
private const val COAT = 0xFFE3B65C.toInt(); private const val GLASS = 0xFFF58CA8.toInt()
private const val SPILL = 16.9f; private const val SWAP = 20.3f

/** A detective grills a cookie jar about missing cookies, with crumbs in his own moustache. */
internal object Cookies : Film("cookies", 23000,
    Voice("detective", C.MUSTARD, 800, 2800, 6200, 8100, 14100, 15700, 18700, 20000),
    Voice("constable", 0xFF6EC4EA.toInt(), 4600, 6300, 9900, 11600, 15700, 17000),
    Voice("jar", C.PINK, 2800, 4700, 8000, 9900, 17300, 18900, 20800, 22400)) {

    /** One lamp on a wire. It swings, and every shadow in the room swings with it. */
    override val light = Light(400f, 90f, 0xFFFFE29A.toInt(), 0.24f, 0xFF5450B8.toInt(), 0.66f, 0xFFFFEDB8.toInt(), 0xFF07041C.toInt(), 0.95f)

    private val wall = Flat(-90f, -90f, 890f, 620f, 0.9f, solid = true) {
        tint(0f, -60f, 0f, 560f, 0xFF1C1948.toInt(), 0xFF2E2A6C.toInt()); box(-90f, -90f, 890f, 640f, 0xFF26235A.toInt(), 0f); plain(); gleam = 0.22f
        for (i in 0..13) for (k in 0..8) { val x = -140f + k * 124 + i % 2 * 62; val y = -80f + i * 48; box(x, y, x + 116, y + 41, blend(0xFF3A3480.toInt(), if (rnd(i * 9 + k) > 0.75f) 0xFF6A5AB0.toInt() else 0xFF2E2A6E.toInt(), rnd(i * 13 + k)), 3f, 4f) }
        puff(400f, 200f, 420f, 330f, 0xFF8A70D0.toInt(), 0.45f)
        // street light through the blinds
        for (i in 0..6) poly(0x2CFFD890, 0f, 20f, 60f + i * 30, 214f, 34f + i * 30, 214f, 48f + i * 30, 20f, 75f + i * 30)
        // the case so far
        gleam = 0.5f; tint(560f, 70f, 780f, 250f, 0xFFE0A060.toInt(), 0xFFA8683A.toInt()); box(566f, 74f, 792f, 246f, WOOD, 9f, 4f); plain(); for (i in 0..40) ball(572f + 214 * rnd(i), 80f + 160 * rnd(i + 50), 2f, 1.5f, 0x55703A18, 0f)
        for (i in 0..4) { val x = 604f + i % 3 * 74; val y = 116f + i / 3 * 78 + 12 * (i % 2); at(x, y, -8f + 5 * i) { box(-25f, -28f, 25f, 26f, C.WHITE, 5f); if (i == 3) { ball(0f, -4f, 11f, 11f, C.PINK, 0f); line(-6f, 6f, 6f, 6f, 3f) } else cookie(0f, -3f, 15f, i * 40f) } }
        for (i in 0..3) { val x = 604f + i % 3 * 74; val y = 92f + i / 3 * 78 + 12 * (i % 2); val k = i + 1; line(x, y, 604f + k % 3 * 74, 92f + k / 3 * 78 + 12 * (k % 2), 2.5f, C.TOMATO) }; for (i in 0..4) ball(604f + i % 3 * 74, 92f + i / 3 * 78 + 12 * (i % 2), 4f, 4f, C.TOMATO, 3f)
        fog(620f, 380f, 0xFF0A0724.toInt(), 0.8f)
    }
    private val table = Flat(70f, 430f, 800f, 700f, 1f, off = 16f) {
        for (x in floatArrayOf(130f, 690f)) { tint(x, 0f, x + 40, 0f, 0xFF5A2A1C.toInt(), BROWN, 0xFF6A3420.toInt()); box(x, 548f, x + 40, 720f, BROWN, 6f) }
        tint(0f, 452f, 0f, 520f, 0xFFB06A34.toInt(), 0xFFE8A05A.toInt(), WOOD); poly(WOOD, 7f, 150f, 452f, 690f, 452f, 776f, 522f, 84f, 522f); plain()
        for (i in 0..4) { val y = 462f + i * 12; line(150f - i * 14, y, 692f + i * 16, y, 2f, 0x44602A10) }; arc(560f, 500f, 610f, 484f, 660f, 500f, 2f, 0x44602A10); puff(400f, 480f, 210f, 32f, 0xFFFFF0B8.toInt(), 0.75f)
        tint(0f, 520f, 0f, 550f, 0xFFC87A40.toInt(), 0xFF7A3C20.toInt()); box(84f, 520f, 776f, 550f, BROWN, 7f, 3f); plain(); stroke(0x33703A18, 4f); c.drawOval(568f, 466f, 622f, 484f, p)
    }

    override fun Pen.play(t: Float) {
        if (t in 12.7f..14.05f) return lens(t)
        push()
        val slam = 14 * jolt(t, 1.6f, 0.4f) + 14 * jolt(t, 2.2f, 0.4f) + 10 * jolt(t, 21.1f, 0.4f) + 10 * jolt(t, 21.8f, 0.4f); val court = t > SWAP; val doubt = during(t, 14f, 16.8f); val grill = during(t, 0.5f, 4.6f, 1f)
        // leans on the suspect, then on the detective; after the swap it backs away from the judge
        camera(400f - 26 * doubt + 18 * grill, 300f + slam + 8 * grill, if (court) 1.12f - 0.07f * ease(t, SWAP, 23f) else 1.05f + 0.1f * doubt + 0.07f * grill, 0.8f * jolt(t, 1.6f, 0.5f, 6f) + 0.8f * jolt(t, 2.2f, 0.5f, 6f))
        val sw = (if (court) 5f else 9f) * wave(t, 0.33f) + 9 * follow(t, 1.6f, 0.9f, 1.2f) + 9 * follow(t, SPILL + 0.4f, 0.9f, 1.2f); val r = sw * 0.01745f
        val lx = 400f - 184 * sin(r); val ly = -60f + 184 * cos(r); lampX = lx; lampY = ly - 30
        flat(wall, 0.7f)
        // what the lamp makes of them on the wall
        val s = 0xFF07041C.toInt().fade(0.42f)
        if (court) at(655f + 50 * sin(r), 610f, 0f, 2.05f + 0.1f * abs(sin(r))) { blob(s, 0f, -72f, -168f, 0f, -178f, 72f, -168f, 84f, -100f, 74f, 0f, -74f, 0f, -84f, -100f); blob(s, 0f, -92f, -176f, -50f, -186f, -46f, -240f, 0f, -250f, 48f, -240f, 52f, -186f, 94f, -178f, 0f, -166f) }
        else at(120f + 70 * sin(r) + 30 * during(t, 0.6f, 3f), 640f, 0f, 1.35f) { blob(s, 0f, -96f, -330f, -40f, -346f, -56f, -430f, -44f, -480f, 10f, -496f, 62f, -470f, 76f, -400f, 50f, -346f, 92f, -320f, 130f, 20f, -130f, 20f); blob(s, 0f, -96f, -440f, 0f, -452f, 100f, -436f, 0f, -422f) }
        beam(lx, ly + 10, 400f - 760 * sin(r), 700f, 620f, 0xFFFFD98A.toInt(), 0.5f)
        for (i in 0..3) puff(300f + 80 * i + 60 * wave(t, 0.05f, i * 0.3f), 250f + 40 * wave(t, 0.07f, i * 0.23f), 130f, 34f, 0xFFB8A8E0.toInt(), 0.16f)
        if (!court) { detective(t); put(table); trail(); jarOnTop(t); duck(t); spill(t) } else court(t)
        // the lamp itself, over everybody
        at(400f, -60f, sw) { rod(0f, 0f, 0f, 124f, 5f, 0xFF4A4390.toInt()); shining = true; ball(0f, 182f, 25f, 17f, 0xFFFFF6D0.toInt(), 0f); shining = false; poly(C.TOMATO, 7f, -34f, 118f, 34f, 118f, 84f, 176f, -84f, 176f); poly(0x44FFFFFF, 0f, -26f, 124f, -10f, 124f, -40f, 170f, -66f, 170f); box(-20f, 106f, 20f, 122f, C.MUSTARD, 5f, 4f); line(-80f, 176f, 80f, 176f, 5f, 0xFFFFE9A0.toInt()) }
        glow(lx, ly + 4, 170f, 0xFFFFC04A.toInt(), 0.8f)
        dust(230f, 180f, 600f, 520f, 24, 0xFFFFE8B0.toInt(), 0.55f)
        for (at in SLAMS) if (t in at..at + 0.8f) puffs(if (court) 560f else 300f, 520f, (t - at) / 0.8f, 26f, 0xFFE8C890.toInt(), 6, 2.4f)
        pop()
    }
    private val SLAMS = floatArrayOf(1.6f, 2.2f, 21.1f, 21.8f)

    private fun Pen.trail() { for (i in 0..11) crumb(345f - i * 15 + 8 * rnd(i), 484f + 18 * rnd(i + 9), 4f + 3 * rnd(i + 3)) }
    private fun Pen.crumb(x: Float, y: Float, r: Float) = ball(x, y, r, r * 0.8f, COOKIE, 3f)
    private fun Pen.cookie(x: Float, y: Float, r: Float, deg: Float) = at(x, y, deg) { ball(0f, 0f, r, r, COOKIE, 5f); puff(-r * 0.25f, -r * 0.3f, r * 0.6f, r * 0.5f, 0xFFFFDCA0.toInt(), 0.6f); for (i in 0..4) ball((rnd(i) - 0.5f) * r * 1.2f, (rnd(i + 5) - 0.5f) * r * 1.2f, r * 0.15f, r * 0.14f, 0xFF6A3018.toInt(), 0f) }

    private fun Pen.jarOnTop(t: Float) {
        val fear = during(t, 1.5f, 5f) + during(t, 6.2f, 8.2f); val hop = 26 * abs(jolt(t, 1.6f, 0.5f, 3f)) + 26 * abs(jolt(t, 2.2f, 0.5f, 3f)) + 20 * during(t, 17f, 17.4f, 0.1f)
        val empty = during(t, 8f, 9.9f)
        at(430f + 3 * fear * wave(t, 11f), 498f - hop, 2 * fear * wave(t, 5f), 1f) { jarArt(t, mouth(JAR), fear, empty, t in 4.9f..6.2f || t in 9.9f..11.6f, 0f); if (empty > 0.3f) { val u = ((t - 8.6f) / 1f).coerceIn(0f, 1f); if (u > 0 && u < 1) crumb(-90f - 40 * u, -150f - 80 * u * (1 - u) * 4 + 140 * u, 6f) } }
    }

    /** Lid and face swing open on the right; it looks left unless told to look right. */
    private fun Pen.jarArt(t: Float, m: Float, fear: Float, empty: Float, right: Boolean, hat: Float) {
        limb(-70f, -60f, mix(-92f, -96f, fear.coerceAtMost(1f)), mix(-30f, -150f, fear.coerceAtMost(1f)), 74f, -1f, 13f, GLASS); limb(72f, -60f, mix(94f, 96f, fear.coerceAtMost(1f)), mix(-28f, -146f, fear.coerceAtMost(1f)), 74f, 1f, 13f, GLASS)
        hand(mix(-92f, -96f, fear.coerceAtMost(1f)), mix(-30f, -150f, fear.coerceAtMost(1f)), 11f, C.WHITE); hand(mix(94f, 96f, fear.coerceAtMost(1f)), mix(-28f, -146f, fear.coerceAtMost(1f)), 11f, C.WHITE)
        flap(76f, -104f, -82f, m, 46f + 10 * empty, 3) {
            blob(GLASS, 7f, -72f, -168f, 0f, -178f, 72f, -168f, 84f, -100f, 74f, -14f, 0f, -2f, -74f, -14f, -84f, -100f)
            puff(-46f, -70f, 26f, 70f, C.WHITE, 0.35f); line(-60f, -40f, -62f, -74f, 9f, 0xDDFFFFFF.toInt()); line(-58f, -26f, -58f, -28f, 8f, 0xDDFFFFFF.toInt()); arc(66f, -30f, 74f, -70f, 74f, -100f, 5f, 0x66FFFFFF); puff(-52f, -112f, 17f, 10f, C.TOMATO, 0.45f); puff(34f, -112f, 17f, 10f, C.TOMATO, 0.45f)
            // a picture of what ought to be inside
            cookie(6f, -52f, 30f, 12f)
            box(-82f, -190f, 82f, -168f, C.TEAL, 7f, 8f); line(-70f, -184f, 60f, -184f, 4f, 0x77FFFFFF); ball(0f, -202f, 19f, 16f, C.TEAL, 6f); ball(-6f, -208f, 5f, 4f, 0x99FFFFFF.toInt(), 0f)
            val r = 18f + 6 * fear; val lx = if (right) 0.8f else -0.8f
            eye(-38f, -140f, r, lx, if (fear > 0.4f) -0.5f else -0.2f, blink(t, 1), GLASS); eye(12f, -140f, r, lx, if (fear > 0.4f) -0.5f else -0.2f, blink(t, 1), GLASS)
            if (fear > 0.4f) { val u = (t * 1.4f) % 1f; bead(54f, -148f + 60 * u, 1.2f) }
            if (hat > 0f) { fedora(-2f, -196f, 1.05f); brow(-38f, -168f, 18f, 18f, 8f); brow(14f, -168f, 18f, -18f, 8f) } else { brow(-40f, -168f - 4 * fear, 14f, -14f, 6f); brow(14f, -168f - 4 * fear, 14f, 14f, 6f) }
            mark(JAR, 0f, if (hat > 0f) -270f else -222f)
        }
    }
    private fun Pen.fedora(x: Float, y: Float, s: Float) = at(x, y, -5f, s) { blob(BROWN, 6f, -52f, 0f, -48f, -52f, -14f, -66f, 0f, -56f, 20f, -68f, 50f, -50f, 54f, 0f); box(-54f, -20f, 54f, -4f, C.INK, 4f); blob(BROWN, 6f, -92f, 2f, -40f, -6f, 40f, -6f, 94f, 4f, 40f, 14f, -40f, 12f) }

    private fun Pen.detective(t: Float) {
        val m = mouth(DETECTIVE); val loom = during(t, 0.6f, 3f) + during(t, 6f, 8.2f); val guilty = during(t, 13.8f, SWAP, 0.3f); val photo = during(t, 6.1f, 8.2f); val shrug = during(t, 18.6f, 20f)
        at(172f + 26 * loom + 8 * guilty, 640f, 5 * loom - 5 * guilty + 2 * wave(t, 0.3f), 1f) {
            blob(COAT, 7f, -96f, -330f, 0f, -350f, 88f, -330f, 122f, -180f, 130f, 20f, -130f, 20f, -124f, -180f)
            poly(COAT, 5f, -20f, -344f, 40f, -344f, 78f, -250f, 24f, -210f); poly(COAT, 5f, -20f, -344f, -50f, -250f, 24f, -210f); poly(C.WHITE, 4f, -6f, -344f, 40f, -344f, 22f, -270f); poly(C.TOMATO, 4f, 12f, -330f, 26f, -330f, 32f, -270f, 22f, -254f, 12f, -270f)
            line(24f, -210f, 26f, 10f, 5f); for (i in 0..1) ball(50f, -180f + i * 60, 8f, 8f, BROWN, 4f)
            // a coat that is suspiciously lumpy
            for (i in 0..2) arc(-84f + i * 22, -110f + i * 34, -60f + i * 22, -136f + i * 34, -40f + i * 22, -106f + i * 34, 5f, 0xFFB98A35.toInt())
            box(-100f, -166f, 116f, -144f, BROWN, 5f, 4f); box(12f, -172f, 44f, -138f, C.MUSTARD, 5f, 3f)
            val s1 = during(t, 1.35f, 1.75f, 0.12f) + during(t, 1.95f, 2.4f, 0.12f); val lift = during(t, 0.9f, 2.5f, 0.2f)
            var ax = 128f; var ay = -160f
            ax = mix(ax, 132f, lift); ay = mix(ay, mix(-330f, -166f, s1), lift); ax = mix(ax, 150f, photo); ay = mix(ay, -402f + 6 * wave(t, 1f), photo)
            var bx = -124f; var by = -170f; bx = mix(bx, -150f, shrug); by = mix(by, -262f, shrug); ax = mix(ax, 128f, guilty); ay = mix(ay, -236f, guilty); ax = mix(ax, 62f, shrug); ay = mix(ay, -350f + 6 * abs(wave(t, 3f)), shrug)
            limb(-86f, -300f, bx, by, 150f, 1f, 36f, COAT); hand(bx, by, 19f, PEACH)
            at(2f, -348f, -4 * m + 3 * loom) {
                flap(-54f, -14f, 70f, m, 38f, 4) {
                    blob(PEACH, 7f, -58f, -34f, -42f, -84f, 12f, -92f, 54f, -62f, 66f, -14f, 60f, 24f, 14f, 40f, -40f, 26f)
                    ball(-40f, -34f, 10f, 14f, PEACH, 5f); line(4f, 26f, 8f, 32f, 4f); line(20f, 28f, 24f, 34f, 4f); line(36f, 24f, 40f, 30f, 4f)
                    puff(24f, -28f, 22f, 14f, C.TOMATO, 0.4f + 0.4f * guilty)
                    val r = 14f + 6 * guilty; val lx = if (guilty > 0.5f) 0.9f * wave(t, 0.9f) else 0.8f; val lid = maxOf(blink(t, 4), 0.36f * (1 - guilty))
                    eye(12f, -56f, r, lx, 0.1f, lid, PEACH); eye(44f, -58f, r, lx, 0.1f, lid, PEACH); brow(10f, -76f - 7 * guilty, 15f, 18 - 34 * guilty, 9f); brow(48f, -78f - 7 * guilty, 14f, -18 + 34 * guilty, 9f)
                    ball(68f, -42f, 19f, 16f, PEACH, 6f)
                    tash(1f, t)
                    fedora(-2f, -82f, 1.02f)
                    if (guilty > 0.5f) for (i in 0..1) { val u = (t * 1.1f + i * 0.5f) % 1f; bead(-34f + i * 12, -58f + 60 * u, 1.2f) }
                    mark(DETECTIVE, 0f, -156f)
                }
            }
            limb(84f, -300f, ax, ay, 156f, if (lift > 0.4f) -1f else 1f, 36f, COAT)
            if (photo > 0.4f) at(ax + 24, ay - 6, 6f + 4 * wave(t, 1.4f)) { box(-44f, -62f, 44f, 48f, C.WHITE, 5f); box(-35f, -53f, 35f, 24f, C.SKY, 3f); cookie(0f, -14f, 28f, 0f); ball(24f, -36f, 14f, 14f, C.SKY, 0f); ball(30f, -22f, 9f, 9f, C.SKY, 0f) }
            if (shrug > 0.5f) cookie(ax + 14, ay - 8, 24f, 10f)
            hand(ax, ay, 20f, PEACH)
        }
    }
    /** The moustache, with evidence. */
    private fun Pen.tash(s: Float, t: Float) = at(46f, -16f, 0f, s) {
        blob(C.INK, 3f, -40f, 4f, -20f, -14f, 6f, -10f, 34f, -16f, 48f, 2f, 26f, 1f, 6f, 1f, -18f, 1f)
        for (i in 0..5) crumb(-28f + i * 12.5f, -5f + 5 * rnd(i) - 3, 3.6f)
    }

    /** Close-up through the constable's magnifying glass: crumbs, crumbs, moustache. */
    private fun Pen.lens(t: Float) {
        p.shader = null; c.drawColor(0xFF171338.toInt()); glow(400f, 290f, 520f, 0xFF4A3A90.toInt(), 1f)
        val u = ease(t, 12.8f, 13.4f); val x = 400f + 5 * wave(t, 1.3f); val found = ease(t, 13.35f, 13.5f)
        c.save(); path.rewind(); path.addCircle(x, 290f, 225f, android.graphics.Path.Direction.CW); c.clipPath(path)
        c.drawColor(if (u < 0.5f) WOOD else PEACH)
        if (u < 0.5f) for (i in 0..7) crumb(x - 230 + i * 70 - 700 * u + 40 * rnd(i), 250f + 90 * rnd(i + 4), 20f + 14 * rnd(i))
        else at(x + 500 * (1 - u), 300f) { ball(0f, -120f, 92f, 78f, PEACH, 9f); arc(-52f, -100f, -30f, -66f, -10f, -96f, 7f); arc(52f, -100f, 30f, -66f, 10f, -96f, 7f)
            blob(C.INK, 3f, -190f, 60f, -150f, -20f, -60f, -40f, 0f, -14f, 60f, -40f, 150f, -20f, 190f, 60f, 100f, 40f, 0f, 48f, -100f, 40f)
            for (i in 0..12) crumb(-160f + i * 27, -4f + 40 * rnd(i), 9f + 8 * rnd(i + 2)); arc(-70f, 100f, 0f, 126f, 70f, 100f, 9f); puff(-120f, 20f, 70f, 46f, C.TOMATO, 0.4f); puff(120f, 20f, 70f, 46f, C.TOMATO, 0.4f) }
        // the edge of the glass darkens, its belly shines
        stroke(0x22100828, 60f); c.drawCircle(x, 290f, 210f, p); stroke(0x30100828, 26f); c.drawCircle(x, 290f, 214f, p); glow(x - 80, 190f, 170f, 0xFF8A90B0.toInt(), 0.55f)
        c.restore()
        stroke(0x66060318, 40f); c.drawCircle(x + 9, 304f, 240f, p); stroke(0xFF8A4E12.toInt(), 40f); c.drawCircle(x, 290f, 240f, p); stroke(C.MUSTARD, 30f); c.drawCircle(x - 1, 288f, 240f, p); stroke(0xFFFFE9A0.toInt(), 6f); c.drawArc(x - 248, 42f, x + 248, 538f, 170f, 110f, false, p)
        arc(x - 160, 190f, x - 120, 118f, x - 50, 100f, 13f, 0xCCFFFFFF.toInt()); if (found > 0f) for (i in 0..15) { val a = i * 0.3927f; val r0 = 290f + 20 * wave(t, 3f, i * 0.5f); line(x + cos(a) * r0, 290f + sin(a) * r0, x + cos(a) * (r0 + 60 * found), 290f + sin(a) * (r0 + 60 * found), 9f, C.TOMATO) }
        limb(x + 180, 468f, x + 300, 640f, 200f, 0f, 46f, BROWN); hand(x + 262, 584f, 44f, C.WHITE, -140f)
    }

    private fun Pen.duck(t: Float) {
        val m = mouth(CONSTABLE); val milk = during(t, 4.5f, 6.4f); val search = during(t, 9.8f, 12.7f, 0.3f); val walk = ease(t, 11.5f, 12.6f); val shock = during(t, 14f, 15.6f, 0.2f); val tug = during(t, 15.7f, 17f, 0.3f)
        val x = mix(690f, 420f, if (t < 13f) walk else 1f); val stool = 1 - (if (t < 13f) walk else 1f); val waddle = if (t in 11.4f..12.7f) wave(t, 3f) else 0f
        val px = if (t > 13f) 316f - 8 * tug * abs(wave(t, 3f)) + 60 * ease(t, SPILL, 17.4f) else x; val py = if (t > 13f) 512f else mix(566f, 512f, ease(t, 11.4f, 11.8f)) - 8 * abs(waddle)
        if (stool > 0.3f || t > 13f) { box(640f, 560f, 742f, 578f, C.TOMATO, 5f, 5f); line(660f, 578f, 650f, 660f, 9f); line(722f, 578f, 732f, 660f, 9f) }
        at(px, py, 8 * waddle + 5 * search, 1.12f - 0.12f * (1 - stool), flip = true) {
            poly(ORANGE, 4f, -20f, 0f, 16f, 0f, 2f, -14f); poly(ORANGE, 4f, 10f, 0f, 46f, 0f, 28f, -14f)
            blob(C.WHITE, 6f, -58f, -92f, -34f, -72f, 0f, -96f, 38f, -100f, 52f, -50f, 34f, -12f, -14f, -10f, -46f, -38f)
            blob(0xFF6EC4EA.toInt(), 5f, -32f, -72f, 2f, -98f, 38f, -100f, 52f, -50f, 40f, -26f, -20f, -26f); for (k in 0..2) arc(-44f + k * 12, -40f + k * 6, -30f + k * 14, -28f + k * 5, -14f + k * 14, -34f + k * 6, 3f, 0x5590A0C0); ball(20f, -70f, 6f, 6f, C.MUSTARD, 3f); ball(24f, -46f, 6f, 6f, C.MUSTARD, 3f)
            at(16f, -108f, -5 * m - 8 * shock) {
                flap(-26f, 0f, 74f, m, 36f, 0) {
                    blob(ORANGE, 5f, 18f, -14f, 50f, -8f, 78f, -8f, 78f, 8f, 48f, 14f, 18f, 14f)
                    blob(C.WHITE, 6f, -30f, -12f, -20f, -46f, 12f, -54f, 34f, -28f, 32f, 12f, 4f, 26f, -24f, 14f)
                    val r = 11f + 6 * shock; eye(4f, -26f, r, 0.7f, 0.5f * search, blink(t, 3), C.WHITE); eye(26f, -28f, r, 0.7f, 0.5f * search, blink(t, 3), C.WHITE)
                    at(4f, -46f - 8 * shock, -4f) { blob(0xFF6EC4EA.toInt(), 5f, -36f, 2f, -44f, -28f, 0f, -42f, 44f, -28f, 34f, 2f); poly(C.INK, 3f, 14f, 0f, 58f, 10f, 34f, -6f); ball(6f, -18f, 7f, 7f, C.MUSTARD, 3f) }
                    mark(CONSTABLE, 0f, -98f)
                }
            }
            var ax = 62f; var ay = -48f; ax = mix(ax, 124f, milk); ay = mix(ay, -44f, milk); ax = mix(ax, 82f, search); ay = mix(ay, -34f + 6 * wave(t, 1f), search); ax = mix(ax, 64f + 14 * abs(wave(t, 3f)), tug); ay = mix(ay, -66f, tug)
            if (milk > 0.4f) at(ax + 8, ay) { poly(C.SKY, 4f, -17f, -46f, 17f, -46f, 13f, 6f, -13f, 6f); poly(C.WHITE, 0f, -14f, -32f, 15f, -32f, 12f, 3f, -11f, 3f); line(6f, -30f, 20f, -66f, 5f, C.TOMATO) }
            if (search > 0.4f) at(ax + 4, ay, 30f) { line(0f, 0f, 0f, -26f, 9f, BROWN); ball(0f, -46f, 23f, 23f, C.SKY, 6f); arc(-10f, -50f, -6f, -60f, 4f, -60f, 4f, C.WHITE) }
            limb(8f, -76f, ax, ay, 66f, 1f, 17f, C.WHITE)
        }
    }

    private fun Pen.spill(t: Float) {
        if (t < SPILL) return
        val gush = t - SPILL; puffs(230f, 520f, (gush - 0.4f) / 1.6f, 50f, 0xFFE8C890.toInt(), 7, 1.6f)
        for (i in 0..15) { val u = gush / 1.1f - 0.05f * i; if (u in 0f..1f) crumb(200f + (rnd(i) - 0.3f) * 330 * u, 480f - 260 * u * (0.4f + rnd(i + 3)) + 330 * u * u, 5f + 3 * rnd(i)) }
        for (i in 0..19) { val at = SPILL + i * 0.07f; val u = t - at; if (u < 0) continue; val tx = 190f + (i * 67 % 300); val ty = 520f - i / 5 * 22 - 10 * rnd(i); val k = (u / 0.5f).coerceAtMost(1f); cookie(mix(200f, tx, k), mix(480f, ty, k * k) - 120 * k * (1 - k) * (1 + rnd(i)), 25f + 6 * rnd(i + 3), 300 * k + i * 30) }
    }

    /** Roles reversed. */
    private fun Pen.court(t: Float) {
        val m = mouth(JAR); val slam = abs(jolt(t, 21.1f, 0.4f, 3f)) + abs(jolt(t, 21.8f, 0.4f, 3f))
        // the detective, very small behind the table, hatless
        at(400f, 560f, 2 * wave(t, 6f) * slam, 0.8f) {
            blob(COAT, 7f, -84f, -170f, 0f, -196f, 84f, -170f, 104f, 20f, -104f, 20f); poly(C.WHITE, 4f, -16f, -190f, 16f, -190f, 0f, -120f)
            blob(PEACH, 7f, -62f, -220f, -54f, -296f, 0f, -318f, 54f, -296f, 62f, -220f, 30f, -172f, -30f, -172f); ball(-62f, -240f, 10f, 14f, PEACH, 5f); ball(62f, -240f, 10f, 14f, PEACH, 5f)
            for (i in -1..1) arc(i * 14f, -316f, i * 20f, -336f, i * 26f + 6, -332f, 4f)
            val lx = wave(t, 0.7f); eye(-22f, -256f, 19f, lx, -0.4f, 0f, PEACH); eye(24f, -256f, 19f, lx, -0.4f, 0f, PEACH); brow(-24f, -286f, 15f, -20f, 8f); brow(26f, -286f, 15f, 20f, 8f); ball(0f, -230f, 17f, 15f, PEACH, 5f)
            blob(C.INK, 3f, -46f, -200f, -26f, -220f, 0f, -212f, 26f, -220f, 46f, -200f, 0f, -206f); for (i in 0..5) crumb(-28f + i * 11, -211f + 4 * rnd(i), 3.6f); arc(-16f, -184f, 0f, -194f, 16f, -184f, 5f)
            for (i in 0..1) { val u = (t * 1.1f + i * 0.5f) % 1f; bead(46f - i * 90, -278f + 60 * u, 1.3f) }
            mark(DETECTIVE, 0f, -340f)
        }
        at(0f, 20f) { put(table) }
        for (i in 0..5) cookie(330f + i * 28, 500f - (i % 2) * 14, 21f, i * 40f)
        at(620f, 535f - 30 * slam, -4 * slam, 1.2f) { jarArt(t, m, 0f, 0f, false, 1f) }
        at(170f, 535f, 0f, 1.25f) {
            poly(ORANGE, 4f, -20f, 0f, 16f, 0f, 2f, -14f); poly(ORANGE, 4f, 10f, 0f, 46f, 0f, 28f, -14f)
            blob(0xFF6EC4EA.toInt(), 6f, -58f, -92f, -34f, -72f, 0f, -96f, 38f, -100f, 52f, -50f, 34f, -12f, -14f, -10f, -46f, -38f); ball(20f, -70f, 6f, 6f, C.MUSTARD, 3f); ball(24f, -46f, 6f, 6f, C.MUSTARD, 3f)
            at(16f, -108f) { blob(ORANGE, 5f, 18f, -14f, 50f, -8f, 78f, -8f, 78f, 8f, 48f, 14f, 18f, 14f); line(30f, 1f, 76f, 0f, 4f); blob(C.WHITE, 6f, -30f, -12f, -20f, -46f, 12f, -54f, 34f, -28f, 32f, 12f, 4f, 26f, -24f, 14f); eye(4f, -26f, 11f, 0.7f, 0f, 0.45f, C.WHITE); eye(26f, -28f, 11f, 0.7f, 0f, 0.45f, C.WHITE); blob(0xFF6EC4EA.toInt(), 5f, -32f, -44f, -40f, -74f, 4f, -88f, 48f, -74f, 38f, -44f); poly(C.INK, 3f, 18f, -46f, 62f, -36f, 38f, -52f); mark(CONSTABLE, 0f, -98f) }
            limb(8f, -76f, 58f, -70f, 90f, 1f, 17f, C.WHITE); at(62f, -74f, 10f) { box(-18f, -22f, 20f, 22f, CREAM, 4f); for (i in 0..2) line(-10f, -12f + i * 10, 10f, -12f + i * 10, 3f) }
        }
    }
    private const val ORANGE = 0xFFFF9A3D.toInt(); private const val COOKIE = 0xFFE9A95C.toInt()

    override fun Band.score() {
        // walking bass and brushes, D minor
        val b = 60f / 104; val walk = intArrayOf(38, 41, 45, 48, 50, 48, 45, 41, 43, 46, 50, 53, 45, 49, 52, 49)
        for (k in 0..21) { note(k * b, walk[k % 16] + 0f, b * 0.8f, 0.6f, Inst.BASS); brush(k * b, 0.2f); if (k % 2 == 1) hat(k * b, 0.12f); hat(k * b + b * 0.66f, 0.08f) }
        for (k in 0..4) chord(k * 4 * b + b * 1.66f, 0.12f, 0.12f, Inst.PIANO, 65, 69, 72, 76)
        tune(0.1f, b / 3, 0.2f, Inst.REED, 0, 0, 0, 74, -1, 77, 76, -1, 74, 69, -1, -1, 0, 0, 0, 72, -1, 74, 68, -1, -1, 69, -1, -1, 0, 0, 0, 74, -1, 77, 81, -1, 79, 77, -1, 74, 76, -1, -1, 73, -1, 69)
        dip(1.55f, 2.7f, 0.15f); dip(12.6f, 23f)
        thud(1.6f, 1.3f); thud(2.2f, 1.3f); for (i in 0..7) block(1.65f + i * 0.11f, 90f - i % 2 * 3, 0.22f); for (i in 0..5) block(6.3f + i * 0.13f, 92f, 0.14f)
        ding(5f, 95f, 0.18f); squeak(8.1f, 0.3f, 500f, 900f, 0.16f); block(9.4f, 96f, 0.3f)
        // the trail: one note a crumb, rising
        for (i in 0..7) { note(10f + i * 0.33f, 62f + i, 0.2f, 0.3f, Inst.PLUCK); block(11.5f + i % 4 * 0.3f, 74f, 0.2f) }
        hiss(12.7f, 0.25f, 800f, 2000f, 0.4f, 0.3f, true); chord(13.4f, 0.9f, 0.32f, Inst.BRASS, 50, 56, 62, 65); kick(13.4f, 1f)
        for (i in 0..9) block(14.2f + i * 0.28f, if (i % 2 == 0) 77f else 72f, 0.24f); for (i in 0..3) squeak(15.8f + i * 0.28f, 0.16f, 600f, 850f, 0.16f)
        pop(SPILL, 0.9f); for (i in 0..19) block(SPILL + 0.45f + i * 0.07f, 60f + i * 7 % 12, 0.5f); crash(SPILL + 0.5f, 0.5f)
        sweep(18.6f, 0.9f, 330f, 200f, 0.3f, Inst.BRASS); for (i in 0..5) hiss(19.1f + i * 0.17f, 0.07f, 2600f, 1500f, 0.5f, 0f)
        thud(SWAP, 0.7f); chord(SWAP, 0.5f, 0.28f, Inst.BRASS, 50, 57, 62); thud(21.1f, 1.2f); thud(21.8f, 1.2f); for (k in 0..4) { note(SWAP + 0.2f + k * b, walk[k] + 0f, b * 0.8f, 0.6f, Inst.BASS); brush(SWAP + 0.2f + k * b, 0.2f) }
    }
}
