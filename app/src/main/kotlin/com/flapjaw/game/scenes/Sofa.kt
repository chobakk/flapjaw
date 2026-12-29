package com.flapjaw.game.scenes

import com.flapjaw.game.ui.C
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

private const val SURGEON = 0; private const val NURSE = 1; private const val SOFA = 2
private const val HERON = 0xFF6EC4EA.toInt(); private const val VELVET = 0xFFD93424.toInt()
private const val BONK = 7.3f; private const val GULP = 16f; private const val DIVE = 14.1f

/** A heron operates on a sofa and keeps finding things between the cushions. */
internal object Sofa : Film("sofa", 22300,
    Voice("surgeon", HERON, 2300, 4300, 9000, 10700, 13700, 15400),
    Voice("nurse", C.MUSTARD, 5600, 7100, 11000, 12500, 14800, 16400, 19500, 21300),
    Voice("sofa", C.TOMATO, 600, 2400, 4500, 6200, 12200, 14000, 17400, 19300)) {

    /** When each lost thing comes out. */
    private val finds = floatArrayOf(8.3f, 8.9f, 9.7f, 10.5f, 11.0f, 11.5f, 11.9f, 12.3f, 12.7f, 13.0f, 13.3f)

    override val light = Light(400f, 20f, 0xFFFFF4C0.toInt(), 0.12f, 0xFF5FA0C0.toInt(), 0.5f, 0xFFFFFFFF.toInt(), 0xFF06202C.toInt(), 0.75f)

    private val room = Flat(-90f, -90f, 890f, 700f, 0.9f, solid = true) {
        tint(0f, -60f, 0f, 480f, 0xFF3FA8A0.toInt(), 0xFF7AD6C6.toInt(), 0xFF9CE8D6.toInt()); box(-90f, -90f, 890f, 480f, C.TEAL, 0f); plain()
        gleam = 0.8f; for (i in 0..12) for (k in 0..6) { val x = -84f + i * 75; val y = -72f + k * 75; box(x, y, x + 69, y + 69, blend(0xFF8ADCCB.toInt(), if (rnd(i * 7 + k) > 0.8f) 0xFF62C4B8.toInt() else 0xFFA4EADB.toInt(), 0.2f + 0.7f * rnd(i * 11 + k)), 2.5f, 5f); line(x + 9, y + 10, x + 22, y + 10, 3f, 0x66FFFFFF) }
        // a frosted window with the night behind it
        box(20f, 46f, 190f, 246f, C.WHITE, 8f, 8f); tint(30f, 56f, 180f, 236f, 0xFF27407A.toInt(), 0xFF4A7ABA.toInt()); box(32f, 58f, 178f, 234f, NIGHT, 0f, 4f); plain(); puff(138f, 98f, 46f, 46f, CREAM, 0.7f); ball(138f, 98f, 16f, 16f, CREAM, 0f); for (i in 0..5) box(26f, 70f + i * 29, 184f, 78f + i * 29, 0xFFE4F4F0.toInt(), 4f, 3f)
        // shelf of things in jars
        for (i in 0..3) { val x = 246f + i * 44; if (x > 330f) continue; tint(x, 0f, x + 34, 0f, 0xFFE0FFF8.toInt(), 0xFF8AC8D0.toInt()); box(x, 196f, x + 34, 246f, C.SKY, 5f, 7f); plain(); ball(x + 17, 226f, 9f, 11f, intArrayOf(C.TOMATO, C.LIME, C.PINK, C.MUSTARD)[i], 0f); box(x - 2, 188f, x + 36, 199f, C.MUSTARD, 4f, 3f) }
        box(232f, 246f, 346f, 256f, C.WHITE, 6f, 3f)
        tint(0f, 470f, 0f, 640f, 0xFFD8BC8A.toInt(), CREAM, 0xFFE0BE8E.toInt()); box(-90f, 470f, 900f, 720f, CREAM, 0f); plain()
        for (r in 0..3) for (k in -7..7) if ((r + k) and 1 == 0) { val y0 = 484f + r * r * 9f + r * 22; val y1 = 484f + (r + 1) * (r + 1) * 9f + (r + 1) * 22; val s0 = 88f + (y0 - 478) * 0.5f; val s1 = 88f + (y1 - 478) * 0.5f; poly(0x50C09058, 0f, 400 + k * s0, y0, 400 + (k + 1) * s0, y0, 400 + (k + 1) * s1, y1, 400 + k * s1, y1) }
        box(-90f, 456f, 900f, 486f, 0xFFE8FFF8.toInt(), 6f); line(-90f, 476f, 900f, 476f, 3f, 0x332A8A80); puff(400f, 545f, 320f, 60f, C.WHITE, 0.6f)
    }
    private val lampHead = Flat(-140f, -40f, 140f, 140f, 1.2f, off = 14f) {
        rod(0f, -40f, 0f, 50f, 15f, 0xFFD8E8F0.toInt()); tint(0f, 34f, 0f, 112f, 0xFFFFE28A.toInt(), C.MUSTARD, 0xFFC87A18.toInt()); blob(C.MUSTARD, 8f, -118f, 106f, -88f, 56f, 0f, 36f, 88f, 56f, 118f, 106f); plain()
        ball(0f, 106f, 118f, 17f, 0xFFE8A83A.toInt(), 6f); shining = true; ball(0f, 107f, 106f, 12f, 0xFFFFFBE8.toInt(), 0f); shining = false; for (i in -2..2) ball(i * 42f, 107f, 15f, 6f, C.WHITE, 0f); arc(-84f, 76f, -60f, 56f, -20f, 48f, 7f, 0x88FFFFFF.toInt())
    }
    /** The tray of tools right under the camera's nose. */
    private val tray = Flat(480f, 540f, 960f, 740f, 0.5f, 6f) { box(540f, 612f, 960f, 740f, 0xFF3C7C88.toInt(), 0f, 14f); line(600f, 620f, 640f, 566f, 13f, 0xFFB8DCE4.toInt()); line(660f, 620f, 684f, 574f, 11f, 0xFFB8DCE4.toInt()); ball(690f, 566f, 15f, 15f, 0xFFB8DCE4.toInt(), 0f); line(760f, 620f, 744f, 566f, 13f, 0xFFE8A05A.toInt()) }

    override fun Pen.play(t: Float) {
        push()
        val near = during(t, 7.8f, 10.4f, 0.6f); val peril = during(t, 14.6f, 16.4f, 0.4f); val swing = 4 * wave(t, 0.2f) + 26 * jolt(t, BONK, 2.2f, 0.9f) + 14 * jolt(t, GULP, 2f, 0.9f)
        camera(mix(400f, 375f, near) + 8 * jolt(t, GULP, 0.5f) - 20 * peril, 300f + 20 * near + 14 * jolt(t, BONK, 0.5f) + 14 * jolt(t, GULP, 0.6f, 6f), 1.05f + 0.19f * near + 0.09f * peril, 1.6f * jolt(t, BONK, 0.6f, 7f))
        lampX = 400f + swing * 3
        flat(room, 0.75f)
        beam(400f + swing, 60f, 400f + swing * 5, 700f, 900f, 0xFFFFEFB0.toInt(), 0.36f)
        // the heart monitor screams while he is in there
        if (peril > 0f) glow(690f, 190f, 330f, 0xFFFF3A2A.toInt(), peril * (0.35f + 0.35f * wave(t, 3f)))
        monitor(t)
        shade(402f, 588f, 260f, 18f, 0.6f)
        sofa(t)
        shade(700f, 582f, 80f, 13f, 0.55f)
        nurse(t)
        for (i in 0 until finds.size) if (t > finds[i] + 0.55f) thing(i, t)
        if (t <= DIVE) { shade(130f - 260 * (1 - ease(t, 0.9f, 2.3f)), 572f, 52f, 10f, 0.55f); surgeon(t) }
        for (i in 0 until finds.size) if (t in finds[i]..finds[i] + 0.55f) { thing(i, t); puffs(290f, 410f, (t - finds[i]) / 0.55f, 20f, 0xFFFFE8D0.toInt(), 4, 1f, i) }
        for (i in 0 until finds.size) if (t - finds[i] - 0.55f in 0f..0.5f) puffs(590f + i * 53 % 190, 596f - i / 4 * 26, (t - finds[i] - 0.55f) / 0.5f, 18f, 0xFFE8CFA0.toInt(), 5, 1.4f, i)
        if (t in GULP..17f) for (i in 0..7) { val u = ((t - GULP) / 0.9f - 0.04f * i).coerceIn(0f, 1f); if (u > 0f && u < 1f) feather(250f - 90 * u * (i % 3 - 0.5f) - 60 * u, 380f - 260 * u * (0.4f + rnd(i)) + 230 * u * u, 340 * u + i * 60, 0.8f) }
        if (t > 17.5f) { val u = ((t - 17.5f) / 1.2f).coerceIn(0f, 1f); val gone = ease(t, 19.6f, 20.2f)
            for (k in 0..2) puffs(270f - 60 * k, 390f - 26 * k, (t - 17.45f - 0.1f * k) / 1.6f, 44f, 0xFFB7D843.toInt(), 6, 1.3f, k * 6)
            if (gone < 1f) at(mix(mix(290f, 130f, u), 660f, gone), mix(mix(380f, 545f, u * u), 400f, gone) - 420 * u * (1 - u) - 200 * gone * (1 - gone), 700 * u + 20) { headMirror() }
            for (i in 0..8) { val v = ((t - 17.5f - i * 0.1f) / 2.6f).coerceIn(0f, 1f); if (v > 0f && v < 1f) feather(300f - 220 * v * (0.4f + rnd(i)), 360f - 200 * sin(v * 3f) * rnd(i + 3) + 180 * v + 10 * wave(t, 1f, rnd(i)), 60 * wave(t, 0.8f, rnd(i)), 1f) } }
        dust(160f, 110f, 640f, 560f, 21, 0xFFFFFBE0.toInt(), 0.5f)
        at(400f, -30f, swing * 0.5f) { put(lampHead); glow(0f, 108f, 190f, 0xFFFFF0B0.toInt(), 0.6f, 90f) }
        flat(tray, 1.5f)
        pop()
    }
    private fun Pen.feather(x: Float, y: Float, deg: Float, s: Float) = at(x, y, deg, s) { blob(HERON, 4f, -26f, 0f, 0f, -11f, 28f, 0f, 0f, 11f); line(-32f, 0f, 14f, 0f, 3f, C.WHITE); line(-4f, 0f, 6f, -8f, 2f, 0x99FFFFFF.toInt()); line(-4f, 0f, 6f, 8f, 2f, 0x99FFFFFF.toInt()) }

    private fun Pen.monitor(t: Float) = at(690f, 200f) {
        rod(0f, 56f, 0f, 280f, 10f, 0xFFD8E8F0.toInt()); box(-74f, -62f, 74f, 56f, C.WHITE, 8f, 10f); box(-62f, -50f, 62f, 30f, 0xFF10203A.toInt(), 4f, 7f)
        val calm = t > BONK && t < 12f; val rate = if (calm) 0.6f else 1.6f; val red = t in 14.6f..GULP + 0.4f; val q = if (red) 0xFFFF5A48.toInt() else C.LIME
        for (i in 0..3) line(-58f, -36f + i * 18, 58f, -36f + i * 18, 1.5f, 0x3380FFE0)
        val fx = -56f + ((t * rate / 2.2f) % 1f) * 112
        path.rewind(); for (i in 0..28) { val x = -56f + i * 4; val k = ((i / 28f) * 2.2f - t * rate) % 1f; val f = (k + 1) % 1f; val y = -8f + if (f < 0.08f) -26f else if (f < 0.16f) 20f else 0f; if (i == 0) path.moveTo(x, y) else path.lineTo(x, y) }
        stroke(q.fade(0.3f), 11f); c.drawPath(path, p); stroke(q, 4f); c.drawPath(path, p); glow(fx.coerceIn(-50f, 50f), -8f, 46f, q, 0.4f)
        arc(-56f, 6f, -58f, -44f, -30f, -45f, 5f, 0x33FFFFFF)
        ball(-44f, 43f, 6f, 6f, C.TOMATO, 3f); ball(-24f, 43f, 6f, 6f, C.LIME, 3f); if (red) glow(-44f, 43f, 40f, 0xFFFF3A2A.toInt(), 0.5f + 0.5f * wave(t, 3f))
    }

    private fun Pen.sofa(t: Float) {
        val m = mouth(SOFA); val out = ease(t, BONK, 7.8f) * (1 - ease(t, GULP - 0.12f, GULP)); val open = mix(m, 0.5f + 0.5f * m, out)
        val scared = (1 - ease(t, BONK, BONK + 0.1f)) * (0.4f + 0.6f * during(t, 4.3f, 6.4f)); val hit = jolt(t, BONK, 0.6f, 4f); val full = ease(t, GULP, GULP + 0.2f); val chew = during(t, GULP, 17.2f, 0.1f)
        at(402f + 3 * scared * wave(t, 10f), 520f, 0f, 1 + 0.05f * full + 0.04f * hit + 0.03f * chew * wave(t, 2.6f), 1 - 0.09f * hit + 0.05f * full * (1 - 0.5f * chew * wave(t, 2.6f))) {
            // trolley
            box(-196f, 8f, 196f, 26f, C.WHITE, 7f, 6f); for (k in 0..1) { val s = -160f + 320 * k; rod(s, 26f, s, 44f, 8f, 0xFFB8CCD8.toInt()); ball(s, 54f, 14f, 14f, 0xFF3A3A5A.toInt()); ball(s, 54f, 5f, 5f, C.WHITE, 2f) }
            for (k in 0..1) { val s = -140f + 280 * k; poly(WOOD, 5f, s - 14f, -14f, s + 14f, -14f, s + 7f, 10f, s - 7f, 10f) }
            flap(166f, -92f, -176f, open, 30f, 5, inside = if (t > DIVE) ({ push(); move(-402f, -520f); surgeon(t); pop() }) else null) {
                blob(C.TOMATO, 7f, -176f, -92f, -168f, -206f, -120f, -240f, 0f, -254f, 120f, -240f, 166f, -206f, 172f, -92f, 172f, -20f, 0f, -12f, -176f, -20f)
                puff(-60f, -200f, 150f, 60f, 0xFFFF9A78.toInt(), 0.45f); for (i in 0..3) for (k in 0..1) { val x = -126f + i * 84; val y = -216f + k * 84 + if (i % 4 == 1 || i % 4 == 2) -6 else 0; for (n in 0..3) { val a = 0.785f + n * 1.571f; line(x + 9 * cos(a), y + 9 * sin(a), x + 24 * cos(a), y + 20 * sin(a), 3f, 0x668E1420) } }
                for (i in 0..7) ball(-126f + i % 4 * 84, -216f + i / 4 * 84 + if (i % 4 == 1 || i % 4 == 2) -6 else 0, 6f, 6f, VELVET, 4f)
                line(-168f, -52f, 168f, -52f, 4f, 0xAA7A1220.toInt()); line(-166f, -47f, 166f, -47f, 3f, 0x55FFB0A0); puff(-120f, -120f, 26f, 15f, 0xFFFF9EB5.toInt(), 0.4f)
                // eyes where two buttons should be
                val dazed = t in BONK..GULP; val r = 27f + 7 * scared
                if (dazed && t < 12f) for (s in 0..1) { val x = -86f + s * 86; ball(x, -164f, r, r, C.WHITE, 4f); path.rewind(); path.moveTo(x, -164f); for (i in 1..22) { val a = i * 0.7f + t * 3; path.lineTo(x + cos(a) * i * 0.95f, -164f + sin(a) * i * 0.95f) }; stroke(C.INK, 4f); c.drawPath(path, p) }
                else if (t in 12f..14.1f) { glad(-86f, -164f, 24f); glad(0f, -164f, 24f) }
                else { val lx = if (t < 2.4f) -0.8f + 1.4f * ease(t, 1f, 1.4f) - 1.4f * ease(t, 1.7f, 2f) else if (t in 5.6f..BONK) 0.8f else if (t > 20.4f) 0.8f else -0.7f; val lid = if (t in GULP..17.2f) 0.62f else if (t in 17.2f..20.4f) 0.4f else blink(t, 1); eye(-86f, -164f, r, lx, 0f, lid, VELVET); eye(0f, -164f, r, lx, 0f, lid, VELVET) }
                brow(-90f, -204f - 8 * scared, 22f, -16 * scared + 4, 9f); brow(4f, -204f - 8 * scared, 22f, 16 * scared - 4, 9f)
                if (scared > 0.3f) { val u = (t * 1.1f) % 1f; bead(70f, -200f + 80 * u, 1.3f) }
                mark(SOFA, -40f, -264f)
            }
            // arm rests with little trembling hands
            blob(VELVET, 6f, -218f, -4f, -222f, -112f, -196f, -138f, -164f, -120f, -166f, -4f); ball(-194f, -112f, 22f, 22f, C.TOMATO, 5f); ball(-194f, -112f, 7f, 7f, C.MUSTARD, 3f)
            blob(VELVET, 6f, 164f, -4f, 162f, -120f, 194f, -138f, 220f, -112f, 216f, -4f); ball(192f, -112f, 22f, 22f, C.TOMATO, 5f); ball(192f, -112f, 7f, 7f, C.MUSTARD, 3f)
        }
        // seeing stars
        if (t in BONK..9.6f) for (i in 0..3) { val a = t * 4 + i * PI.toFloat() / 2; at(380f + 110 * cos(a), 226f + 24 * sin(a), t * 120) { glow(0f, 0f, 40f, 0xFFFFC04A.toInt(), 0.6f); star(C.MUSTARD, 4f, 19f) } }
        if (t in BONK..BONK + 0.6f) { val u = (t - BONK) / 0.6f; glow(545f, 262f, 330f, 0xFFFFF0C0.toInt(), 1 - u); sparks(545f, 262f, u, 230f, 0xFFFFE680.toInt(), 14, 8f); stroke(C.WHITE.fade(0.7f * (1 - u)), 16 * (1 - u) + 1); c.drawCircle(545f, 262f, 60 + 260 * u, p) }
        if (t in BONK..BONK + 0.25f) at(545f, 262f, 10f, 0.9f + 1.2f * (t - BONK)) { star(C.TOMATO, 7f, 112f, 8, 0.5f); star(C.MUSTARD, 5f, 84f, 8, 0.5f); star(C.WHITE, 5f, 56f, 8, 0.5f) }
    }

    private fun Pen.surgeon(t: Float) {
        if (t > GULP) return
        val m = mouth(SURGEON); val walk = 1 - ease(t, 0.9f, 2.3f); val dig = during(t, 7.8f, 14f, 0.4f); val dive = ease(t, DIVE, 14.6f); val deep = ease(t, 15.3f, GULP)
        val tug = dig * (0.5f + 0.5f * wave(t, 1.7f))
        at(120f - 260 * walk + 40 * dig - 10 * dive + 230 * deep, 566f - 76 * dive - 8 * walk * abs(wave(t, 2f)), 8 * dig + 6 * tug + 62 * dive) {
            if (dive > 0.5f) mark(SURGEON, -50f, -190f)
            // legs
            val k = dive * (wave(t, 3.6f) * 14 + 34 * m); // his legs do the talking
            val st = walk * 26 * wave(t, 2f)
            limb(-10f, -140f, -20f + st - k, -6f + dive * 10, 150f, -1f, 8f, C.MUSTARD, 8f); limb(12f, -140f, 16f - st + k, -6f + dive * 10, 150f, -1f, 8f, C.MUSTARD, 8f)
            for (s in 0..1) { val x = if (s == 0) -20f + st - k else 16f - st + k; poly(C.MUSTARD, 4f, x - 6, -8f + dive * 10, x + 34, 2f + dive * 10, x - 12, 4f + dive * 10) }
            poly(HERON, 5f, -50f, -190f, -92f, -150f, -44f, -156f)
            blob(PINE, 6f, -48f, -250f, 0f, -276f, 40f, -250f, 54f, -190f, 30f, -130f, -30f, -128f, -58f, -180f); line(4f, -272f, 10f, -132f, 4f); box(16f, -226f, 40f, -200f, C.TEAL, 4f)
            // neck, head with a very long beak
            val hx = 34f + 30 * dig; val hy = -350f + 40 * dig + 30 * tug
            limb(6f, -262f, hx - 12, hy + 14, 118f, -1f, 20f, HERON)
            at(hx, hy, 14 * dig - 4 * m + 8 * tug) {
                flap(-24f, 8f, 132f, m, 26f, 0) {
                    poly(ORANGE_BEAK, 6f, 20f, -14f, 136f, 6f, 130f, 12f, 20f, 26f); line(34f, -6f, 96f, 3f, 4f, 0x88FFF0C0.toInt())
                    blob(HERON, 6f, -30f, -4f, -20f, -38f, 14f, -44f, 38f, -18f, 38f, 18f, 8f, 32f, -24f, 22f)
                    blob(C.INK, 3f, -18f, -34f, -44f, -46f, -76f, -34f, -44f, -30f, -16f, -20f)
                    eye(4f, -16f, 13f, 0.7f, 0.3f * dig, maxOf(blink(t, 2), 0.25f), HERON); eye(28f, -18f, 12f, 0.7f, 0.3f * dig, maxOf(blink(t, 2), 0.25f), HERON); brow(8f, -36f, 14f, 8f, 5f)
                    at(-2f, -40f, -12f) { headMirror() }
                    if (dive <= 0.5f) mark(SURGEON, 0f, -74f)
                }
                blob(C.WHITE, 4f, -14f, 30f, 20f, 26f, 34f, 44f, 6f, 54f)
            }
            // wings as arms: gloves on, tongs, then up to the elbows in upholstery
            val tongs = during(t, 3.6f, 7.8f); val glove = during(t, 1.8f, 3.2f)
            var ax = mix(70f, 74f, glove); var ay = mix(-170f, -240f + 10 * wave(t, 3f), glove); ax = mix(ax, 104f, tongs); ay = mix(ay, -262f + 6 * wave(t, 1f), tongs)
            ax = mix(ax, 118f + 40 * tug, dig); ay = mix(ay, -196f + 20 * tug, dig)
            limb(-20f, -240f, mix(60f, 100f + 30 * (1 - tug), dig), mix(-190f, -176f, dig), 110f, 1f, 20f, HERON); hand(mix(60f, 100f + 30 * (1 - tug), dig), mix(-190f, -176f, dig), 14f, C.WHITE)
            limb(24f, -240f, ax, ay, 100f, 1f, 20f, HERON); hand(ax, ay, 14f, C.WHITE)
            if (tongs > 0.5f) at(ax, ay, 8 * wave(t, 2f)) { val o = 7 + 6 * wave(t, 3f); line(0f, 20f, -o, -70f, 11f); line(0f, 20f, o + 6, -70f, 11f); line(0f, 20f, -o, -70f, 5f, C.WHITE); line(0f, 20f, o + 6, -70f, 5f, C.WHITE) }
        }
    }
    private const val ORANGE_BEAK = 0xFFFF9A3D.toInt()
    private fun Pen.headMirror() { line(-24f, 8f, 26f, 4f, 7f, C.TOMATO); ball(6f, -4f, 19f, 19f, C.WHITE, 5f); puff(2f, -9f, 15f, 15f, 0xFF9AD8F0.toInt(), 0.8f); ball(6f, -4f, 5f, 5f, C.INK, 0f); arc(-6f, -8f, -4f, -17f, 6f, -18f, 3f, C.WHITE); glow(4f, -6f, 40f, 0xFFFFFBE0.toInt(), 0.35f) }

    private fun Pen.nurse(t: Float) {
        val m = mouth(NURSE); val raise = ease(t, 5.6f, 6.4f); val bonk = ease(t, 7.12f, BONK); val rest = ease(t, 7.8f, 8.4f); val cheer = during(t, 10.9f, 13.6f); val alarm = during(t, 14.8f, 17.2f); val chief = t > 20.2f
        at(mix(mix(708f, 668f, raise), 706f, rest), 578f - 14 * cheer * abs(wave(t, 2.4f)) - 20 * during(t, 7f, 7.3f, 0.1f), 3 * alarm * wave(t, 8f), 1.12f, flip = true) {
            limb(-22f, -20f, -26f, 0f, 24f, 1f, 18f, BROWN); limb(22f, -20f, 26f, 0f, 24f, -1f, 18f, BROWN)
            // hedgehog: spikes behind, round front
            shape(BROWN, 6f) { for (i in 0..24) { val a = (100 + i * 9.6f) * PI.toFloat() / 180; val r = if (i % 2 == 0) 108f else 84f; val x = cos(a) * r * 0.86f - 6; val y = -84f + sin(a) * r; if (i == 0) moveTo(x, y) else lineTo(x, y) }; close() }
            for (i in 0..8) { val a = (112 + i * 24f) * PI.toFloat() / 180; line(cos(a) * 58 - 6, -84f + sin(a) * 66, cos(a) * 76 - 6, -84f + sin(a) * 88, 4f, 0x99E8A878.toInt()) }
            blob(C.WHITE, 6f, -20f, -78f, 24f, -92f, 58f, -74f, 66f, -34f, 34f, -8f, -30f, -8f, -46f, -40f)
            heart(24f, -42f, 0.62f + 0.04f * wave(t, 1.6f))
            at(6f, -88f, -5 * m) {
                flap(-34f, -8f, 78f, m, 36f, 2) {
                    blob(C.MUSTARD, 6f, -36f, -12f, -34f, -50f, 0f, -66f, 36f, -50f, 76f, -18f, 78f, -4f, 44f, 14f, -4f, 18f, -30f, 8f)
                    ball(78f, -16f, 12f, 11f, C.INK, 3f); ball(-26f, -46f, 13f, 14f, C.MUSTARD, 5f); puff(14f, -22f, 16f, 11f, C.TOMATO, 0.55f)
                    val r = 11f + 7 * alarm; val lx = if (chief) 0.9f else 0.7f
                    eye(6f, -40f, r, lx, -0.2f, if (chief) 0.4f else blink(t, 6), C.MUSTARD); eye(32f, -40f, r, lx, -0.2f, if (chief) 0.4f else blink(t, 6), C.MUSTARD)
                    if (chief) { brow(4f, -56f, 12f, 16f, 6f); brow(34f, -56f, 11f, -16f, 6f) }
                    at(-4f, -58f, -6f) { blob(C.WHITE, 5f, -34f, 4f, -40f, -34f, 0f, -44f, 40f, -34f, 34f, 4f); blob(C.TOMATO, 3f, 0f, -6f, -11f, -19f, -6f, -27f, 0f, -22f, 6f, -27f, 11f, -19f) }
                    if (chief) at(8f, -62f, -8f, spring(t, 20.2f, 20.6f)) { headMirror() }
                    mark(NURSE, 10f, -112f)
                }
            }
            var ax = 74f; var ay = -34f; ax = mix(ax, 58f, raise * (1 - rest)); ay = mix(ay, -190f, raise * (1 - rest)); ax = mix(ax, 96f, bonk * (1 - rest)); ay = mix(ay, -130f, bonk * (1 - rest))
            val up = (cheer + alarm).coerceAtMost(1f); ax = mix(ax, 92f, up); ay = mix(ay, -160f + 12 * wave(t, 3.4f), up); val snip = ease(t, 20.6f, 21f); ax = mix(ax, 96f, snip); ay = mix(ay, -120f, snip)
            if (raise > 0.05f && rest < 0.9f) at(ax, ay, mix(-28f, 62f, bonk) + 20 * rest) { box(-6f, -86f, 6f, 24f, WOOD, 5f, 3f); box(-44f, -126f, 44f, -78f, C.TEAL, 6f, 8f); line(-30f, -124f, -30f, -80f, 4f); line(30f, -124f, 30f, -80f, 4f); line(-22f, -117f, 22f, -117f, 5f, 0x66FFFFFF) }
            limb(28f, -72f, ax, ay, 76f, 1f, 16f, C.MUSTARD); hand(ax, ay, 12f, C.MUSTARD)
            val bx = mix(-58f, -74f, up); val by = mix(-30f, -168f + 12 * wave(t, 3.4f, 0.4f), up); limb(-26f, -66f, bx, by, 72f, 1f, 16f, C.MUSTARD); hand(bx, by, 12f, C.MUSTARD)
            if (snip > 0.3f) at(ax, ay - 8, 10f) { val o = 14 * abs(wave(t, 1.8f)); for (s in intArrayOf(-1, 1)) at(0f, 0f, s * (o + 4)) { line(0f, 0f, 0f, -62f, 13f); line(0f, 0f, 0f, -62f, 6f, C.WHITE); stroke(C.INK, 6f); c.drawCircle(s * 4f, 14f, 9f, p) } }
        }
    }

    private fun Pen.thing(i: Int, t: Float) {
        val u = ((t - finds[i]) / 0.55f).coerceIn(0f, 1f)
        val tx = 590f + i * 53 % 190; val ty = 590f - i / 4 * 26 - 6 * rnd(i)
        at(mix(290f, tx, u), mix(400f, ty, u) - 900 * u * (1 - u), (1 - u) * 420 + (rnd(i) - 0.5f) * 60, 1f) {
            when (i % 11) {
                0 -> { box(-34f, -13f, 34f, 13f, C.INK, 4f, 5f); for (k in 0..3) ball(-22f + k * 14, 0f, 4f, 4f, if (k == 0) C.TOMATO else C.WHITE, 0f) }
                1 -> { blob(C.PINK, 5f, -14f, -40f, 12f, -40f, 12f, 0f, 40f, 14f, 36f, 30f, 0f, 28f, -16f, 10f); box(-17f, -46f, 15f, -32f, C.WHITE, 4f) }
                2 -> { line(0f, 60f, 0f, -40f, 7f); arc(0f, 60f, 4f, 78f, 18f, 66f, 7f); blob(C.LILAC, 5f, -56f, -14f, -34f, -50f, 0f, -64f, 34f, -50f, 56f, -14f, 28f, -22f, 0f, -12f, -28f, -22f) }
                3 -> { stroke(C.INK, 11f); c.drawCircle(0f, 0f, 44f, p); for (k in 0..5) at(0f, 0f, k * 30f) { line(0f, -42f, 0f, 42f, 3f) }; ball(0f, 0f, 9f, 9f, C.MUSTARD, 4f) }
                4 -> { blob(C.MUSTARD, 5f, -40f, 10f, -34f, -8f, 0f, -4f, 8f, -36f, 34f, -34f, 34f, -8f, 38f, 18f, 0f, 26f); poly(C.TOMATO, 4f, 34f, -26f, 54f, -20f, 34f, -12f); ball(24f, -24f, 3f, 3f, C.INK, 0f) }
                5 -> { poly(C.TEAL, 5f, -44f, -30f, 44f, -30f, 28f, -84f, -28f, -84f); line(0f, -30f, 0f, 66f, 8f); line(-26f, 68f, 26f, 68f, 9f) }
                6 -> { blob(C.MUSTARD, 5f, -60f, -8f, 10f, -9f, 52f, -36f, 52f, 36f, 10f, 9f, -60f, 8f); for (k in 0..2) line(-30f + k * 14, -8f, -30f + k * 14, -24f, 6f) }
                7 -> { ball(0f, 0f, 34f, 34f, C.WHITE, 5f); poly(C.INK, 0f, 0f, -13f, 12f, -4f, 8f, 11f, -8f, 11f, -12f, -4f); for (k in 0..4) at(0f, 0f, k * 72f) { line(0f, -13f, 0f, -32f, 4f) } }
                8 -> { box(-40f, -24f, 40f, 24f, C.TOMATO, 5f, 5f); line(-40f, -6f, 40f, -6f, 4f); ball(0f, -6f, 7f, 7f, C.MUSTARD, 3f); arc(-14f, -24f, 0f, -44f, 14f, -24f, 6f) }
                9 -> { blob(C.LILAC, 5f, -26f, 34f, -34f, 0f, -12f, -14f, -22f, -40f, 0f, -30f, 22f, -40f, 12f, -14f, 34f, 0f, 26f, 34f); ball(-7f, -22f, 3f, 3f, C.INK, 0f); ball(8f, -22f, 3f, 3f, C.INK, 0f) }
                else -> { ball(0f, 0f, 30f, 30f, C.WHITE, 5f); line(0f, 0f, 0f, -18f, 5f); line(0f, 0f, 12f, 6f, 5f); ball(-18f, -30f, 10f, 9f, C.TOMATO, 4f); ball(18f, -30f, 10f, 9f, C.TOMATO, 4f) }
            }
        }
    }

    override fun Band.score() {
        // tiptoe pizzicato in A minor with a heart monitor as metronome
        val b = 0.27f; val riff = intArrayOf(45, 0, 57, 0, 52, 0, 57, 58, 57, 0, 52, 0, 45, 0, 47, 48)
        for (k in 0..51) { val n = riff[k % 16] + if (k / 16 == 1) 2 else 0; if (riff[k % 16] > 0) note(0.2f + k * b, n + 0f, b * 0.7f, 0.5f, Inst.PLUCK); if (k % 4 == 2) block(0.2f + k * b, 78f, 0.14f) }
        tune(0.2f, b * 2, 0.2f, Inst.REED, 69, 72, 71, -1, 68, -1, 69, -1, 71, 74, 73, -1, 70, -1, 71, -1, 76, 75, 76, -1, 72, 69, 68, 69, 64, -1)
        dip(6.9f, 8f)
        for (i in 0..8) note(0.1f + i * 0.78f, 93f, 0.08f, 0.13f, Inst.PURE); for (i in 0..3) note(8f + i * 1.7f, 93f, 0.08f, 0.13f, Inst.PURE); for (i in 0..8) note(13.8f + i * 0.24f, 95f, 0.06f, 0.15f, Inst.PURE)
        hiss(1.9f, 0.12f, 1500f, 700f, 0.5f); pop(2.3f, 0.5f); for (i in 0..5) hiss(3.7f + i * 0.33f, 0.04f, 5500f, 5000f, 0.35f)
        sweep(5.6f, 0.8f, 180f, 520f, 0.25f, Inst.WAIL); hiss(7.1f, 0.2f, 600f, 1500f, 0.5f, 0.4f, true); thud(BONK, 1.2f); boing(BONK + 0.03f, 0.5f, 130f, 1f); tune(7.5f, 0.13f, 0.18f, Inst.VIBES, 88, 91, 86, 90, 84, 88)
        for (i in 0 until finds.size) { pop(finds[i], 0.8f, 240f + 30 * i); hiss(finds[i], 0.45f, 600f, 1500f, 0.35f, 0.4f, true); when (i % 4) { 0 -> block(finds[i] + 0.55f, 66f, 0.7f); 1 -> thud(finds[i] + 0.55f, 0.4f); 2 -> ding(finds[i] + 0.55f, 80f + i, 0.25f); else -> squeak(finds[i] + 0.55f, 0.12f, 800f, 1200f, 0.25f) } }
        for (i in 0..6) sweep(8.1f + i * 0.8f, 0.3f, 140f, 220f, 0.2f, Inst.REED, 1f, 24f)
        sweep(13.7f, 2.2f, 110f, 440f, 0.3f, Inst.REED, 0.5f, 16f); thud(GULP, 1.3f); sweep(GULP + 0.15f, 0.45f, 300f, 70f, 0.6f, Inst.PURE); for (i in 0..2) hiss(16.6f + i * 0.28f, 0.1f, 900f, 500f, 0.35f)
        // burp, feathers, promotion
        sweep(17.4f, 0.9f, 82f, 60f, 0.55f, Inst.REED, 2.5f, 27f); pop(17.5f, 0.6f); for (i in 0..2) block(18.7f + i * 0.1f, 74f - i, 0.25f)
        note(19f, 93f, 0.9f, 0.13f, Inst.PURE); tune(20.2f, 0.16f, 0.22f, Inst.BRASS, 64, 69, 72, 76, -1, -1); for (i in 0..3) hiss(20.9f + i * 0.28f, 0.05f, 5500f, 4800f, 0.4f)
    }
}
