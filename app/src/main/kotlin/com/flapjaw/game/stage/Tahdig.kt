package com.flapjaw.game.stage

import com.flapjaw.game.ui.C
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * "The Last Crispy Piece": one piece of golden rice crust is left, and four people who all swear that they are full. A western, then a spy film, then a leap in slow motion, and then the doorbell.
 * The table stands around 0, its top at [TOP]; the family sits behind it from left to right, facing +z: Grandma, Dad, the little one, the teenager. Behind them a wall with a window (the guest has been looking in all along) and the door.
 */
class Tahdig : Play(*CUES) {
    companion object {
        /** Grandma, Dad, the teenager, the little one. */
        val CUES = arrayOf(intArrayOf(2400, 4200, 13_250, 14_850, 22_500, 23_400, 30_950, 32_050), intArrayOf(4600, 6400, 15_200, 16_650, 23_750, 24_650, 32_400, 33_600), intArrayOf(6800, 8400, 17_000, 18_300, 25_000, 25_900, 33_950, 35_000), intArrayOf(8800, 10_400, 18_750, 20_000, 26_250, 27_150, 36_300, 37_550)); const val LENGTH = 39_900
        private const val GRAN = 0; private const val DAD = 1; private const val TEEN = 2; private const val KID = 3; private const val CAT = 4
        private const val DARK = 20.15f; private const val LIGHT = 21.35f; private const val SNAP = 22.0f; private const val BANG = 22.2f; private const val DING = 29.1f; private const val CRUNCH = 35.62f
        /** When the other guests come up between them, and where. */
        private val POPS = floatArrayOf(37.70f, 37.92f, 38.14f, 38.36f); private val PLACES = floatArrayOf(-2.75f, 2.65f, -.92f, .90f)
        private val HOP = floatArrayOf(.6f, 0f, 1.6f, .3f); private val BANK = floatArrayOf(.16f, -.10f, -.20f, .12f); private val ROLL = floatArrayOf(.10f, -.12f, -.10f, .14f)
        /** Four knocks in the dark: when, and where. */
        private val KNOCKS = floatArrayOf(20.5f, 20.72f, 20.9f, 21.12f); private val SPOTS = floatArrayOf(-1.2f, .9f, 0f, -.3f)
        private const val TOP = 1.02f; private const val WALL = -7f; private const val WX = -4.4f; private const val DX = 4.7f; private const val HOOK = 9.2f
        private val SEATS = floatArrayOf(-3.75f, -1.1f, .62f, -1.35f, -2.95f, .15f, 3.75f, -1.1f, -.62f, 1.3f, -2.85f, -.12f)
        private const val PINK = 0xFFFF93B4.toInt(); private const val BLUE = 0xFF58B8EE.toInt(); private const val LIME = 0xFFB4DC3C.toInt(); private const val RED = 0xFFFF5A40.toInt(); private const val GOLD = 0xFFFFB01E.toInt(); private const val CREAM = 0xFFFFF3DC.toInt(); private const val TURQ = 0xFF12A7B4.toInt(); private const val WOOD = 0xFF7A3F22.toInt(); private const val BRASS = 0xFFF0B24A.toInt(); private const val FUR = 0xFF3B3355.toInt(); private const val PLUM = 0xFF5B2F66.toInt()
        private val COAT = intArrayOf(P.SKIN, P.PALE, P.NOSE, P.SUIT, P.COLLAR, P.TRIM, P.GEAR)
        private const val GRAINS = 24; private const val BITS = 24
    }
    private val gran = Actor(PINK, 5, 2).apply { paints.paint(P.INK, 0xFFFFF9F2.toInt(), .7f, felt = .7f, bump = .25f).paint(P.SUIT, 0xFF7C4FC4.toInt(), .8f, 0xFFFFD9EC.toInt(), Pattern.DOTS, felt = .9f, bump = .2f).paint(P.GEAR, 0xFFC98142.toInt(), .5f, bump = .1f).paint(P.TRIM, 0xFF2FBFAD.toInt(), .8f, CREAM, Pattern.KNIT, felt = 1f, bump = .3f) }
    private val dad = Actor(BLUE, 7, 3).apply { paints.paint(P.INK, 0xFF231A36.toInt(), .55f, felt = .5f, bump = .2f).paint(P.SUIT, 0xFFFFF6E4.toInt(), .75f, 0xFF2F62C8.toInt(), Pattern.STRIPES, felt = .8f, bump = .2f).paint(P.COLLAR, 0xFF2F62C8.toInt(), .7f, felt = .8f, bump = .2f).paint(P.TRIM, 0xFF2F62C8.toInt(), .7f, felt = .8f, bump = .2f) }
    private val teen = Actor(LIME, 0, 4).apply { paints.paint(P.INK, 0xFF5A2AA8.toInt(), .45f, felt = .4f, bump = .2f).paint(P.SUIT, 0xFFFF7A2A.toInt(), .8f, felt = .9f, bump = .25f).paint(P.COLLAR, 0xFFFF7A2A.toInt(), .8f, felt = .9f, bump = .25f).paint(P.GEAR, 0xFF19C3D6.toInt(), .25f, bump = .03f).paint(P.TRIM, 0xFF2A2342.toInt(), .5f, felt = .4f) }
    private val kid = Actor(RED, 2, 1).apply { scale = .70f; paints.paint(P.INK, 0xFF2A1A2E.toInt(), .45f, felt = .4f, bump = .15f).paint(P.SUIT, 0xFFFFC93A.toInt(), .8f, felt = .9f, bump = .2f).paint(P.COLLAR, 0xFFFFC93A.toInt(), .8f, felt = .9f, bump = .2f).paint(P.GEAR, 0xFF2FBFAD.toInt(), .3f, bump = .05f).paint(P.TRIM, 0xFFFFFFFF.toInt(), .7f, felt = .7f, bump = .15f).paint(P.NOSE, 0xFFFFC93A.toInt(), .2f, bump = .02f) }
    private val cat = Actor(FUR, 1, 0).apply { scale = .64f; paints.paint(P.SKIN, FUR, .8f, felt = 1f, bump = .28f).paint(P.NOSE, 0xFFFF8FB0.toInt(), .2f, bump = .02f).paint(P.COLLAR, 0xFFE8302A.toInt(), .6f, felt = .7f, bump = .15f).paint(P.INK, 0xFF241C3C.toInt(), .7f, felt = .8f, bump = .2f).paint(P.SUIT, FUR, .8f, felt = 1f, bump = .28f).paint(P.TRIM, 0xFFFFF6EC.toInt(), .8f, felt = 1f, bump = .3f).paint(P.GEAR, 0xFFFF9EB5.toInt(), .7f, felt = .6f); for (k in 0..2) paints[P.EYE * 12 + 4 + k] = light(0xFF7ED321.toInt(), 16 - k * 8) }
    init { cast.add(gran); cast.add(dad); cast.add(teen); cast.add(kid); cast.add(cat) }
    override val cuts = floatArrayOf(2.25f, 4.4f, 6.6f, 8.6f, 10.6f, 11.5f, 11.9f, 12.3f, 12.7f, 13.1f, 15.03f, 16.83f, 18.53f, DARK, LIGHT, 22.32f, 23.58f, 24.83f, 26.08f, 27.22f, 29.85f, 30.8f, 32.23f, 33.78f, 35.1f, 36.15f)
    private fun shot(t: Float): Int { var n = 0; for (c in cuts) if (t >= c) n++; return n }
    override fun crown(i: Int) = when (i) { GRAN -> 2.15f; TEEN -> 1.95f; else -> 1.6f }

    // ---- the family's own heads ----
    private lateinit var heads: Array<Mesh>
    override fun body(i: Int) = heads[i]
    /** Hair that follows the skull: down to [hem], which is a share of the height, for every direction (0 right, a quarter turn = the face). */
    private fun Clay.cap(f: Face, bone: Int, paint: Int, thick: Float, nu: Int, nv: Int, rough: Float, hem: (Float) -> Float) { set(); sheet(bone, paint, nu, nv) { u, v, o -> val a = u * TAU; val b = mix(hem(a) * 1.45f, TAU / 4, v); val c = cos(a); val s = sin(a); val edge = if (v < .01f) .97f else thick + rough * sin(a * 15f + 2f * sin(b * 5f)) * (1 - v)
        val q = cos(b).coerceAtLeast(0f).pow(2 / f.n) * edge; o[0] = f.w * q * sign(c) * abs(c).pow(2 / f.n); o[2] = f.d * q * sign(s) * abs(s).pow(2 / f.n); o[1] = f.top * sin(b).coerceAtLeast(0f).pow(2 / f.n) * (1 + (thick - 1) * .8f) } }
    private fun sign(x: Float) = if (x < 0) -1f else 1f
    private fun Clay.cone(bone: Int, paint: Int, x: Float, y: Float, z: Float, nx: Float, ny: Float, nz: Float, r: Float, len: Float, nu: Int = 6) { val l = sqrt(nx * nx + ny * ny + nz * nz)
        set(x, y, z, rx = asin(nz / l), rz = atan2(-nx, ny)); lathe(bone, paint, floatArrayOf(r * .8f, -len * .2f, r, 0f, r * .62f, len * .5f, 0f, len), nu = nu, soft = 2) }

    private fun family() { heads = arrayOf(
        Mesh(Puppets.own(5) { val f = Puppets.FACES[5]; cap(f, B.HEAD, P.INK, 1.07f, 60, 12, .012f) { a -> mix(-.02f, .62f, ease(-.15f, .85f, sin(a))) }
            // Waves from the parting to the ears
            for (s in intArrayOf(-1, 1)) for (k in 0..3) { val y = f.top * (.98f - k * .13f); val z = f.d * (.30f + k * .17f); set(); tube(B.HEAD, P.INK, floatArrayOf(s * .02f, y + .06f, z, s * .34f, y + .02f - .03f * k, z - .02f, s * .68f, y - .22f - .05f * k, z - .16f, s * .98f, y - .60f - .07f * k, z - .48f), 9, 16) { t -> .115f * (.65f + .5f * sin(t * 3.14f)) } }
            // A bun as big as her patience, with the wooden spoon that has ruled this family for fifty years
            val b = B.GEAR + 2; set(0f, .62f, -.12f); ball(b, P.INK, .60f, .50f, .56f, 26, 16); for (k in 0..3) { set(0f, .40f + k * .15f, -.12f, rx = .12f * sin(k * 2f), rz = .14f * cos(k * 2.3f)); val r = floatArrayOf(.55f, .59f, .50f, .30f)[k]; sheet(b, P.INK, 30, 7) { u, v, o -> val a = u * TAU; val c = v * TAU; val q = r + .085f * cos(c); o[0] = q * cos(a); o[1] = .085f * sin(c); o[2] = q * .93f * sin(a) } }
            set(); tube(b, P.GEAR, floatArrayOf(-.86f, .28f, .12f, 0f, .66f, .10f, .74f, .98f, .06f), 9, 14) { .05f }; set(.92f, 1.06f, .05f, rz = -1.15f); ball(b, P.GEAR, .15f, .24f, .06f, 16, 10)
            for (s in intArrayOf(-1, 1)) { set(s * 1.03f, -.02f, .10f); ball(B.HEAD, P.BRASS, .09f, nu = 12, nv = 8) }
            // Her shawl
            set(0f, 1.12f, 0f); sheet(B.TIE, P.TRIM, 44, 8) { u, v, o -> val a = u * TAU; val r = mix(.36f, .80f, v); o[0] = r * cos(a) * 1.08f; o[1] = .16f - .52f * v * v - .20f * v * ease(.5f, 1f, sin(a)) + .03f * sin(a * 9f) * v; o[2] = r * .92f * sin(a) } }),
        Mesh(Puppets.own(7) { val f = Puppets.FACES[7]
            // A moustache one could sweep the yard with
            for (s in intArrayOf(-1, 1)) { fun q(x: Float, y: Float, k: Float = .10f): FloatArray { return floatArrayOf(s * x, y, f.front(x, .08f) + k) }; set(); tube(B.HEAD, P.INK, q(.02f, .11f, .15f) + q(.22f, .12f, .15f) + q(.46f, .06f, .13f) + q(.68f, .06f) + q(.84f, .17f, .08f), 12, 22) { t -> .125f * sqrt((1 - t).coerceAtLeast(0f)) * (.8f + .5f * sin(min(1f, t * 1.7f) * 3.14f)) + .012f }
                for (k in 0..4) { val a = 2.6f + k * .30f; val x = s * f.w * .98f * -cos(a).let { if (it > 0) 0f else it }; tube(B.HEAD, P.INK, floatArrayOf(x, .34f + .06f * k, -.10f - k * .15f, x * 1.10f, .42f + .06f * k, -.14f - k * .15f, x * 1.13f, .30f + .05f * k, -.18f - k * .15f), 7, 8) { t -> .10f * (1 - t * .6f) } } }
            // Three hairs, combed with great care
            for (k in 0..2) { set(); tube(B.GEAR + 1 + k, P.INK, floatArrayOf(0f, -.04f, 0f, .10f, .16f, .05f, .26f, .20f, .10f, .40f, .10f, .16f), 7, 14) { t -> .036f * (1 - t * .5f) } } }),
        Mesh(Puppets.own(0) { val f = Puppets.FACES[0]; cap(f, B.HEAD, P.INK, 1.10f, 56, 12, .03f) { a -> mix(.05f, .66f, ease(.0f, .8f, sin(a))) }
            // A fringe that has never been asked to move: over one eye, away from the other
            for (k in 0..6) { val u = k / 6f; val b = B.GEAR + min(2, k / 3); val ox = (b - B.GEAR - 1) * .10f; val x0 = mix(.42f, -.30f, u); val x1 = mix(.30f, -.98f, u); val y1 = mix(-.42f, -.86f, u); set(-ox, 0f, 0f)
                tube(b, P.INK, floatArrayOf(x0, -.02f, .10f, mix(x0, x1, .4f), .16f - .04f * u, .52f - .12f * u, mix(x0, x1, .8f), y1 * .45f, .80f - .30f * u, x1, y1, .84f - .40f * u), 10, 16) { t -> .165f * (1 - t * .80f) + .01f } }
            for (k in 0..5) { val a = k * 1.05f + .4f; cone(B.HEAD, P.INK, cos(a) * .32f, f.top * .98f, sin(a) * .28f - .1f, cos(a) * .7f, 1f, sin(a) * .5f - .2f, .20f, .46f, 9) }
            // Headphones: he hears nothing, which is the point
            set(); tube(B.HEAD, P.GEAR, FloatArray(33) { i -> val a = (i / 3) / 10f * PI.toFloat(); when (i % 3) { 0 -> -cos(a) * 1.10f; 1 -> .34f + sin(a) * 1.16f; else -> -.10f } }, 9, 30, 1.6f) { .06f }
            for (s in intArrayOf(-1, 1)) { set(s * 1.0f, .32f, -.08f, rz = s * -TAU / 4); lathe(B.HEAD, P.TRIM, floatArrayOf(0f, -.10f, .34f, -.10f, .38f, .0f, .33f, .10f, 0f, .10f), nu = 26, soft = 3); lathe(B.HEAD, P.GEAR, floatArrayOf(.31f, .06f, .33f, .12f, .27f, .22f, 0f, .24f), nu = 24, soft = 3) }
            set(0f, 1.24f, -.16f); sheet(B.TIE, P.SUIT, 32, 10) { u, v, o -> val a = u * TAU; val c = v * TAU; val q = .50f + .17f * cos(c); o[0] = q * cos(a) * 1.1f; o[1] = .16f * sin(c) + .06f * sin(a); o[2] = q * sin(a) } }),
        Mesh(Puppets.own(2) { val f = Puppets.FACES[2]; cap(f, B.HEAD, P.INK, 1.08f, 60, 12, .008f) { a -> mix(.0f, .625f, ease(.05f, .35f, sin(a))) }
            for (i in 0..1) { val s = i * 2 - 1f; set(); val g = B.GEAR + i; tube(g, P.INK, floatArrayOf(s * .52f, -.22f, 0f, s * .74f, -.10f, 0f, s * .98f, -.20f, .04f, s * 1.10f, -.52f, .10f, s * 1.02f, -.88f, .14f, s * 1.16f, -1.10f, .16f), 12, 22) { t -> .07f + .17f * sin((t * .88f + .08f) * 3.14f) }; set(s * .74f, -.12f, 0f, rz = s * -1.2f); ball(g, P.GEAR, .17f, .09f, .17f, 16, 8); for (k in intArrayOf(-1, 1)) { set(s * .74f, .02f, .10f, rz = k * 1.1f); ball(g, P.GEAR, .09f, .19f, .06f, 12, 8) } }
            // A fringe cut along a ruler
            for (k in 0..8) { val x = (k - 4) * .165f; set(); tube(B.HEAD, P.INK, floatArrayOf(x * .5f, f.top * 1.02f, .30f, x * .9f, f.top * .97f, f.front(x, f.top * .90f) + .03f, x, f.top * .80f, f.front(x, f.top * .80f) + .05f), 8, 9) { .105f } }
            // The bib means business
            set(0f, .80f, .50f, rx = -.30f); ball(B.BODY, P.TRIM, .42f, .40f, .07f, 26, 10, 2.6f); set(0f, .80f, .58f, rx = -.30f); ball(B.BODY, P.GEAR, .17f, .17f, .03f, 18, 8) }),
        Mesh(Puppets.own(1) { val f = Puppets.FACES[1]
            for (s in intArrayOf(-1, 1)) { fun ear(k: Float, paint: Int, z: Float) { set(s * .58f, f.top * .74f, z, rz = -s * .26f); sheet(B.HEAD, paint, 20, 8) { u, v, o -> val a = u * TAU; val r = .40f * k * (1 - v).pow(.75f); o[0] = r * cos(a); o[1] = v * .72f * k; o[2] = r * .42f * sin(a) } }; ear(1f, P.SKIN, 0f); ear(.68f, P.GEAR, .10f)
                set(s * .21f, .075f, f.front(.2f, .05f) + .0f); ball(B.HEAD, P.TRIM, .27f, .15f, .16f, 20, 12); for (k in -1..1) { set(); tube(B.HEAD, P.TRIM, floatArrayOf(s * .38f, .09f + k * .03f, f.front(.36f, .05f) + .12f, s * .85f, .12f + k * .12f, f.front(.2f, .05f) + .10f, s * 1.30f, .08f + k * .22f, f.front(.2f, .05f) - .08f), 5, 8) { t -> .017f * (1 - t * .6f) } } }
            set(); tube(B.BODY, P.SUIT, floatArrayOf(0f, .30f, -.5f, .3f, .34f, -.95f, .85f, .75f, -1.1f, .95f, 1.45f, -1.0f, .65f, 1.85f, -.95f), 12, 22) { t -> .15f - .03f * t } })) }

    // ---- the set ----
    private lateinit var room: Prop; private lateinit var table: Prop; private lateinit var lamp: Prop; private lateinit var gold: Prop; private lateinit var bits: Prop; private lateinit var rice: Prop; private lateinit var things: Prop; private lateinit var guests: Prop
    /** Parts of [things]. */
    private val herbs = 0; private val sieve = 1; private val phone = 2; private val ladle = 3; private val bib = 4; private val fork = 5; private val knife = 6; private val leaf = 7; private val flower = 8

    override fun model(): List<Prop> { family()
        room = Prop(Clay().apply { fun box(x: Float, y: Float, z: Float, hx: Float, hy: Float, hz: Float, p: Int, r: Float = .06f) { set(x, y, z); box(0, p, hx, hy, hz, min(r, min(hx, min(hy, hz)) * .8f), 2) }
            /** A flat piece of wall, papered. */
            fun wall(x0: Float, x1: Float, y0: Float, y1: Float) { set(); sheet(0, 0, 4, 4, round = false) { u, v, o -> o[0] = mix(x0, x1, u); o[1] = mix(y0, y1, v); o[2] = WALL } }
            val wy0 = 2.3f; val wy1 = 5.5f; val ww = 1.35f; val dw = 1.05f; val dh = 4.3f
            wall(-11f, WX - ww, 0f, 9.4f); wall(WX - ww, WX + ww, 0f, wy0); wall(WX - ww, WX + ww, wy1, 9.4f); wall(WX + ww, DX - dw, 0f, 9.4f); wall(DX - dw, DX + dw, dh, 9.4f); wall(DX + dw, 11f, 0f, 9.4f)
            for (s in intArrayOf(-1, 1)) { set(); sheet(0, 0, 4, 4, round = false) { u, v, o -> val z = if (s < 0) mix(12f, WALL, u) else mix(WALL, 12f, u); o[0] = s * 10.5f; o[1] = 9.4f * v; o[2] = z } }
            set(); sheet(0, 7, 4, 4, round = false) { u, v, o -> o[0] = mix(-11f, 11f, u); o[1] = 9.4f; o[2] = mix(WALL, 12f, v) }; sheet(0, 2, 8, 8, round = false) { u, v, o -> o[0] = mix(-11f, 11f, u); o[1] = 0f; o[2] = mix(12f, WALL, v) }
            // Golden boteh on the wallpaper
            for (i in 0 until 19) for (j in 0 until 7) { val x = -9.9f + i * 1.1f + (j % 2) * .55f; val y = 2.6f + j * .98f; if (abs(x - WX) < ww + .5f && y in wy0 - .6f..wy1 + .6f || abs(x - DX) < dw + .5f && y < dh + .6f) continue; val s = if ((i + j) % 2 == 0) 1 else -1
                set(x, y, WALL + .02f, sx = 1f); sheet(0, 1, 14, 2) { u, v, o -> val a = u * TAU; val r = v * .17f; val yy = sin(a) * r * 1.5f; o[0] = cos(a) * r * (1 - .6f * ease(-.05f, .24f, yy)) + s * 1.5f * max(0f, yy).pow(2); o[1] = yy; o[2] = .03f * (1 - v * v) } }
            // Panelling, skirting, a rail
            for ((a, b) in listOf(-11f to DX - dw - .12f, DX + dw + .12f to 11f)) { box((a + b) / 2, .95f, WALL + .08f, (b - a) / 2, .95f, .08f, 3); box((a + b) / 2, 1.98f, WALL + .14f, (b - a) / 2, .10f, .14f, 4); box((a + b) / 2, .16f, WALL + .14f, (b - a) / 2, .16f, .10f, 4) }
            // Window and door frames
            for (s in intArrayOf(-1, 1)) { box(WX + s * ww, (wy0 + wy1) / 2, WALL + .05f, .13f, (wy1 - wy0) / 2 + .13f, .16f, 5); box(DX + s * dw, dh / 2, WALL + .05f, .15f, dh / 2 + .15f, .18f, 5)
                // Curtains, tied up
                set(); sheet(0, 6, 28, 16) { u, v, o -> val a = u * TAU; val y = mix(6.1f, 1.5f, v); val tie = kotlin.math.exp(-((v - .62f) / .16f).pow(2)); val w = mix(.62f, .26f, tie); o[0] = WX + s * (ww + .30f + .10f * tie - .2f * (1 - v) * .5f) + w * cos(a) * (if (v < .01f || v > .99f) .01f else 1f); o[1] = y; o[2] = WALL + .42f + .16f * sin(a) * (1 + .6f * sin(cos(a) * 11f)) } }
            box(WX, wy0, WALL + .25f, ww + .3f, .09f, .35f, 5); box(WX, wy1, WALL + .05f, ww + .13f, .13f, .16f, 5); box(WX, (wy0 + wy1) / 2 + .55f, WALL, ww, .05f, .05f, 5); box(DX, dh, WALL + .05f, dw + .15f, .15f, .18f, 5); set(WX, 6.15f, WALL + .45f, rz = TAU / 4); lathe(0, 8, floatArrayOf(0f, -2.3f, .07f, -2.3f, .07f, 2.3f, 0f, 2.3f), nu = 10, soft = 1)
            // A sideboard with the samovar, grandfather's tea glasses and two pictures over it
            box(.1f, 1.15f, WALL + .75f, 1.9f, 1.15f, .62f, 4, .10f); box(.1f, 2.36f, WALL + .78f, 2.05f, .08f, .72f, 5); for (s in intArrayOf(-1, 1)) { box(.1f + s * .92f, 1.2f, WALL + 1.38f, .78f, .85f, .04f, 5); set(.1f + s * .22f, 1.25f, WALL + 1.46f); ball(0, 8, .07f, nu = 10, nv = 7) }
            set(-.65f, 2.44f, WALL + .8f); lathe(0, 8, floatArrayOf(0f, 0f, .36f, 0f, .34f, .10f, .16f, .22f, .20f, .34f, .46f, .62f, .52f, 1.0f, .44f, 1.34f, .30f, 1.44f, .32f, 1.52f, .22f, 1.60f, 0f, 1.62f), nu = 28, soft = 4); set(-.65f, 4.08f, WALL + .8f); lathe(0, 9, floatArrayOf(0f, 0f, .20f, .02f, .30f, .20f, .24f, .38f, .10f, .46f, .05f, .52f, .07f, .58f, 0f, .60f), nu = 22, soft = 3)
            for (s in intArrayOf(-1, 1)) { set(); tube(0, 8, floatArrayOf(-.65f + s * .50f, 3.55f, WALL + .8f, -.65f + s * .80f, 3.62f, WALL + .8f, -.65f + s * .78f, 3.25f, WALL + .8f, -.65f + s * .48f, 3.2f, WALL + .8f), 7, 14) { .045f } }; set(); tube(0, 8, floatArrayOf(-.65f, 2.95f, WALL + 1.25f, -.65f, 2.95f, WALL + 1.6f, -.65f, 2.78f, WALL + 1.66f), 8, 10) { .05f }
            for (k in 0..2) { set(.45f + k * .42f, 2.44f, WALL + .85f + .1f * (k % 2)); lathe(0, 9, floatArrayOf(0f, .02f, .22f, .02f, .24f, .06f, 0f, .06f), nu = 16, soft = 2); lathe(0, 10, floatArrayOf(0f, .06f, .10f, .07f, .09f, .20f, .13f, .34f, 0f, .35f), nu = 14, soft = 2) }
            for ((k, p) in listOf(floatArrayOf(-.6f, 6.35f, .62f, .78f), floatArrayOf(1.2f, 6.1f, .72f, .56f)).withIndex()) { box(p[0], p[1], WALL + .08f, p[2], p[3], .07f, 8, .05f); box(p[0], p[1], WALL + .13f, p[2] - .11f, p[3] - .11f, .05f, 9, .03f)
                // Grandfather had the moustache too; and a view of the mountain
                if (k == 0) { set(p[0], p[1] - .02f, WALL + .18f); ball(0, 11, .30f, .36f, .05f, 22, 8); for (s in intArrayOf(-1, 1)) { set(p[0] + s * .13f, p[1] - .08f, WALL + .24f, rz = s * -.25f); ball(0, 4, .16f, .07f, .03f, 12, 6); set(p[0] + s * .11f, p[1] + .10f, WALL + .23f); ball(0, 4, .035f, nu = 8, nv = 6) } } else { set(p[0] - .05f, p[1] - .40f, WALL + .17f); sheet(0, 10, 3, 3) { u, v, o -> val a = u * TAU + .5f; o[0] = .42f * (1 - v) * cos(a); o[1] = .62f * v; o[2] = .06f * (1 - v) * sin(a) }; set(p[0] + .36f, p[1] + .24f, WALL + .18f); ball(0, 8, .10f, .10f, .03f, 14, 6) } }
            // The rug
            for (k in 0..3) { set(0f, .012f + k * .008f, 1f); sheet(0, intArrayOf(12, 13, 12, 8)[k], 48, 3) { u, v, o -> val a = u * TAU; val r = v * floatArrayOf(1f, .86f, .70f, .24f)[k]; val c = cos(a); val s = sin(a); val w = if (k == 3) 1 + .14f * cos(a * 8) else 1f; o[0] = 7.4f * r * w * sign(c) * abs(c).pow(if (k == 3) 1f else .5f); o[1] = .004f * (1 - v); o[2] = 5.2f * r * w * sign(s) * abs(s).pow(if (k == 3) 1f else .5f) } }
        }.fire(), 1, paints(14).paint(0, PLUM, .85f, pattern = Lens.PLASTER, felt = .5f, bump = .16f).paint(1, 0xFF9C5A6A.toInt(), .55f, felt = .3f, bump = .08f).paint(2, 0xFF6A3A28.toInt(), .45f, bump = .12f).paint(3, 0xFF2C6E70.toInt(), .55f, bump = .10f).paint(4, 0xFF4A2338.toInt(), .45f, bump = .10f).paint(5, 0xFFA85B30.toInt(), .42f, bump = .12f).paint(6, 0xFFD8443A.toInt(), .8f, felt = .9f, bump = .2f).paint(7, 0xFF7A4A72.toInt(), .9f, bump = .1f)
            .paint(8, BRASS, .22f, metal = 1f, bump = .04f).paint(9, CREAM, .4f, bump = .06f).paint(10, 0xFF2F9FB4.toInt(), .35f, bump = .05f).paint(11, BLUE, .5f, felt = .3f).paint(12, 0xFF7E1C2A.toInt(), .95f, felt = 1f, bump = .35f).paint(13, 0xFF1B2F5C.toInt(), .9f, felt = 1f, bump = .35f), shades = false, grain = 1.6f)

        table = Prop(Clay().apply { fun edge(a: Float, k: Float, o: FloatArray, y: Float) { val c = cos(a); val s = sin(a); o[0] = 3.55f * k * sign(c) * abs(c).pow(.8f); o[2] = 2.05f * k * sign(s) * abs(s).pow(.8f); o[1] = y }
            set(); sheet(0, 0, 96, 22) { u, v, o -> val a = u * TAU; if (v < .6f) edge(a, v / .6f, o, TOP) else { val w = (v - .6f) / .4f; edge(a, 1 + .035f * sin(min(1f, w * 4) * 1.57f) + w * (.035f + .035f * sin(a * 18f + sin(a * 5f))), o, TOP - .03f * ease(0f, .15f, w) - .92f * w * w.pow(.15f)) } }
            // Embroidered along the edge, and a runner across
            for (k in 0..1) sheet(0, 1 + k, 96, 3) { u, v, o -> val a = u * TAU; edge(a, floatArrayOf(.90f, .84f)[k] + (v - .5f) * floatArrayOf(.055f, .02f)[k], o, TOP + .006f + .012f * sin(v * 3.14f)) }
            for (k in 0 until 32) { val a = k * TAU / 32; val o = FloatArray(3); edge(a, .765f, o, TOP + .01f); set(o[0], o[1], o[2], ry = -a); ball(0, 1 + k % 2, .10f, .012f, .06f, 10, 4) }
            for (s in intArrayOf(-1, 1)) for (q in intArrayOf(-1, 1)) { set(s * 2.4f, 0f, q * 1.1f); lathe(0, 3, floatArrayOf(0f, 0f, .16f, 0f, .12f, .3f, .2f, .8f, 0f, .9f), nu = 12, soft = 2) }
            // Chairs, and the cushions under the little one
            for (i in 0..3) { val x = SEATS[i * 3]; val z = SEATS[i * 3 + 1]; val t = SEATS[i * 3 + 2]; val c = cos(t); val s = sin(t); fun at(lx: Float, ly: Float, lz: Float, rz: Float = 0f) = set(x + lx * c + lz * s, ly, z - lx * s + lz * c, ry = t, rz = rz)
                for (q in intArrayOf(-1, 1)) { at(q * .98f, 1.25f, -1.02f, q * -.05f); box(0, 3, .085f, 1.25f, .085f, .06f, 2); at(q * .98f - q * .06f, 2.56f, -1.02f); ball(0, 4, .13f, nu = 14, nv = 9) }; at(0f, 2.18f, -1.02f); box(0, 3, .98f, .15f, .06f, .05f, 2); at(0f, 1.55f, -1.02f); box(0, 3, .98f, .10f, .05f, .04f, 2) }
            for (k in 0..2) { set(SEATS[9] + .05f * (k - 1), .13f + k * .235f, SEATS[10], ry = k * .5f, rz = .04f * (k - 1)); ball(0, 5 + k, .72f - .04f * k, .15f, .62f, 26, 8, 3.2f) }
            dim(0, 0) { x, y, z -> if (y > TOP - .02f) mix(.80f, 1f, ease(1.3f, .55f, sqrt(x * x / 12.6f + z * z / 4.2f))) else mix(.5f, .9f, ease(0f, TOP, y)) }
        }.fire(), 1, paints(8).paint(0, 0xFFFFF0D6.toInt(), .8f, felt = .8f, bump = .16f).paint(1, 0xFFE03A34.toInt(), .8f, felt = .8f, bump = .3f).paint(2, TURQ, .8f, felt = .8f, bump = .3f).paint(3, WOOD, .35f, bump = .12f).paint(4, BRASS, .22f, metal = 1f).paint(5, TURQ, .8f, felt = .9f, bump = .2f).paint(6, 0xFFE8842A.toInt(), .8f, felt = .9f, bump = .2f).paint(7, 0xFFC03A7A.toInt(), .8f, felt = .9f, bump = .2f))

        lamp = Prop(Clay().apply { set(); lathe(0, 2, floatArrayOf(0f, 0f, .03f, 0f, .03f, -2.5f, 0f, -2.5f), nu = 7, soft = 1); set(0f, -2.4f, 0f); lathe(0, 0, floatArrayOf(.06f, .06f, .14f, .0f, .22f, -.14f, .75f, -.45f, 1.18f, -.88f, 1.24f, -1.02f, 1.20f, -1.05f), nu = 40, soft = 4); sheet(0, 1, 36, 7, round = false) { u, v, o -> val a = u * TAU; o[0] = mix(1.20f, .15f, v) * cos(a); o[1] = -1.05f + .80f * sin(v * 1.57f); o[2] = mix(1.20f, .15f, v) * sin(a) }
            set(0f, -3.45f, 0f); sheet(0, 2, 40, 6) { u, v, o -> val a = u * TAU; val b = v * TAU; o[0] = (1.22f + .035f * cos(b)) * cos(a); o[1] = .035f * sin(b); o[2] = (1.22f + .035f * cos(b)) * sin(a) }; set(0f, -3.22f, 0f); ball(0, 3, .25f, .28f, .25f, 18, 12) }.fire(), 1,
            paints(4).paint(0, 0xFFE0482C.toInt(), .28f, bump = .05f).paint(1, 0xFFFFE6B4.toInt(), .5f, glow = .8f).paint(2, BRASS, .25f, metal = 1f).paint(3, 0xFFFFF0C8.toInt(), .3f, glow = 6f), shades = false)

        // The treasure, and the dish it lies on
        gold = Prop(Clay().apply { val r = java.util.Random(8); fun rim(a: Float): Float { return .60f + .10f * cos(a * 3 + .6f) + .05f * sin(a * 5) + .025f * sin(a * 11 + 1) }; fun bowl(x: Float, z: Float): Float { return .20f * (x * x + z * z) + .035f * sin(x * 7 + 1) * cos(z * 6) }
            set(); sheet(0, 0, 54, 16) { u, v, o -> val a = u * TAU; val c = (v - .5f) * TAU / 2; val q = rim(a) * cos(c).coerceAtLeast(0f).pow(.45f); o[0] = q * 1.12f * cos(a); o[2] = q * sin(a); o[1] = .10f * sin(c) + bowl(o[0], o[2]) }
            for (k in 0 until 230) { val a = k * 2.39996f; val q = sqrt((k + .5f) / 230) * .985f * rim(a); val x = q * 1.12f * cos(a); val z = q * sin(a); set(x, .10f * sqrt((1 - (q / rim(a)).pow(3)).coerceAtLeast(0f)) + bowl(x, z) - .010f, z, ry = r.nextFloat() * 6.28f, rx = (r.nextFloat() - .5f) * .45f); ball(0, if (k % 9 == 0 && q < .4f) 2 else if (q > .50f || k % 7 == 0) 0 else 1, .023f, .026f, .082f, 6, 4) }
            dim(0, 0) { x, _, z -> mix(1f, .62f, ease(.38f, .66f, sqrt(x * x * .8f + z * z))) }; dim(0, 1) { x, y, z -> mix(.72f, 1f, ease(-.02f, .05f, y - .10f - bowl(x, z))) }
            set(); lathe(1, 3, floatArrayOf(0f, 0f, .42f, .0f, .40f, .05f, .14f, .12f, .12f, .24f, .30f, .31f, 1.02f, .34f, 1.14f, .43f, 1.10f, .45f, .92f, .39f, 0f, .385f), nu = 48, soft = 4)
            for (k in 0..13) { val a = k * TAU / 14; set(cos(a) * 1.0f, .425f, sin(a) * 1.0f, ry = -a); ball(1, if (k % 2 == 0) 4 else 5, .055f, .015f, .085f, 10, 4) }
        }.fire(), 2, paints(6).paint(0, 0xFFD06A08.toInt(), .20f, bump = .40f, glow = .05f).paint(1, 0xFFF2960C.toInt(), .14f, bump = .05f, glow = .08f).paint(2, 0xFFFFC445.toInt(), .14f, bump = .05f, glow = .08f).paint(3, 0xFF1696AE.toInt(), .12f, bump = .02f).paint(4, CREAM, .2f).paint(5, 0xFF123F78.toInt(), .2f))

        bits = Prop(Clay().apply { set()
            for (b in 0..3) { set(); lathe(b, 0, floatArrayOf(0f, .02f, .34f, .02f, .60f, .07f, .72f, .13f, .70f, .15f, .52f, .10f, 0f, .06f), nu = 32, soft = 3); set(0f, .125f, 0f); sheet(b, 1, 32, 4) { u, v, o -> val a = u * TAU; val c = v * TAU; o[0] = (.635f + .035f * cos(c)) * cos(a); o[1] = .012f * sin(c); o[2] = (.635f + .035f * cos(c)) * sin(a) }
                for (k in 0..4) { set(.25f * cos(k * 2f + b), .09f, .22f * sin(k * 2.2f + b), ry = k * 1f); ball(b, 5, .03f, .03f, .08f, 6, 4) } }
            fun handle(b: Int) { set(); sheet(b, 2, 10, 10) { u, v, o -> val a = u * TAU; val e = if (v < .01f || v > .99f) 0f else 1f; o[0] = mix(.075f, .035f, ease(0f, .6f, v)) * cos(a) * e; o[1] = -.62f + .85f * v; o[2] = .024f * sin(a) * e } }
            for (b in 4..7) { handle(b); set(0f, .34f, 0f); ball(b, 2, .115f, .13f, .026f, 14, 7, 2.6f); for (k in 0..3) { val x = (k - 1.5f) * .062f; set(); tube(b, 2, floatArrayOf(x, .40f, 0f, x, .55f, .02f, x, .72f, .05f), 5, 7) { t -> .022f * (1 - t * .5f) } } }
            for (b in 8..10) { handle(b); set(0f, .42f, .01f, rx = .08f); sheet(b, 2, 18, 8) { u, v, o -> val a = u * TAU; val c = (v - .5f) * TAU / 2; o[0] = .15f * cos(c) * cos(a); o[1] = .23f * cos(c) * sin(a); o[2] = .03f * sin(c) - .05f * cos(c).pow(2) } }
            for (b in 11..14) { set(); lathe(b, 3, floatArrayOf(0f, 0f, .19f, 0f, .20f, .04f, .22f, .30f, .245f, .62f, .23f, .64f, .215f, .60f, 0f, .56f), nu = 22, soft = 2); set(0f, .565f, 0f); ball(b, 7, .205f, .03f, .205f, 18, 6); set(.05f, .60f, .02f, ry = 1f); ball(b, 4, .07f, .012f, .035f, 8, 4) }
            for (b in 15..16) { set(); sheet(b, 6, 22, 8) { u, v, o -> val a = u * TAU; val c = v * TAU / 4; o[0] = .24f * cos(c) * cos(a); o[2] = .24f * cos(c) * sin(a); o[1] = -.23f * sin(c) * (1 + .2f * ease(.8f, 1f, v)) }; set(0f, .004f, 0f); ball(b, 7, .225f, .012f, .225f, 22, 4); for (k in 0..6) { val a = k * TAU / 7; set(cos(a) * .115f, .012f, sin(a) * .115f, ry = -a); ball(b, 6, .085f, .012f, .035f, 8, 4) } }
            for (b in 17..18) { set(); ball(b, 8, .16f, .17f, .16f, 16, 10); cone(b, 7, 0f, -.15f, 0f, 0f, -1f, 0f, .035f, .16f); for (k in -1..1) cone(b, 4, k * .03f, .14f, 0f, k * .5f, 1f, k * .2f, .04f, .30f) }
            set(); lathe(19, 7, floatArrayOf(0f, 0f, .15f, 0f, .16f, .06f, .12f, .34f, 0f, .36f), nu = 18, soft = 2); lathe(19, 2, floatArrayOf(.125f, .33f, .13f, .40f, .07f, .48f, 0f, .49f), nu = 18, soft = 2)
            set(); lathe(20, 9, floatArrayOf(0f, 0f, .20f, 0f, .26f, .05f, .42f, .26f, .46f, .33f, .42f, .33f, .34f, .24f, 0f, .22f), nu = 28, soft = 3); for (k in 0..11) { val a = k * 2.4f; val q = .09f * sqrt(k.toFloat()); set(cos(a) * q, .27f, sin(a) * q, ry = k * 1f, rx = .3f); ball(20, if (k % 3 == 0) 8 else if (k % 3 == 1) 4 else 6, .07f, .06f, .10f, 8, 5) }
            for (b in 21..22) { set(); lathe(b, 10, floatArrayOf(0f, 0f, .40f, .0f, .52f, .16f, .56f, .22f, .50f, .22f, .40f, .10f, 0f, .08f), nu = 24, soft = 2); for (k in 0..26) { val a = k * 2.4f; val q = .085f * sqrt(k.toFloat()); cone(b, 4, cos(a) * q, .10f, sin(a) * q, cos(a) * q * 1.6f, .9f, sin(a) * q * 1.6f, .06f, .30f + .12f * luck(k + 2f), 5) } }
            // Bread, folded like a letter
            set(0f, .05f, 0f); for (k in 0..2) { set(.05f * k, .05f + .055f * k, .02f * k, ry = .15f * k); ball(23, 11, .52f - .03f * k, .04f, .34f, 24, 6, 3.5f) }
        }.fire(), BITS, paints(12).paint(0, 0xFFFFFBF2.toInt(), .14f, bump = .02f).paint(1, 0xFF1C4FA0.toInt(), .2f).paint(2, 0xFFDFE4F0.toInt(), .18f, metal = 1f, bump = .02f).paint(3, 0xFFBFE6EA.toInt(), .06f, bump = 0f).paint(4, 0xFF3F9E3A.toInt(), .7f, felt = .5f, bump = .15f).paint(5, 0xFFFFF6E2.toInt(), .5f, bump = .05f).paint(6, 0xFFFFD42A.toInt(), .3f, bump = .12f).paint(7, 0xFFFFFDF2.toInt(), .4f, bump = .06f).paint(8, 0xFFE0285A.toInt(), .2f, bump = .03f).paint(9, 0xFFE8842A.toInt(), .2f, bump = .04f).paint(10, 0xFFC98A4A.toInt(), .7f, 0xFF8A5226.toInt(), Pattern.KNIT, bump = .2f).paint(11, 0xFFEBB56A.toInt(), .75f, felt = .3f, bump = .35f))
        rice = Prop(Clay().apply { val r = java.util.Random(3); for (b in 0 until GRAINS) for (k in 0 until 13) { set((r.nextFloat() - .5f) * 2.4f, (r.nextFloat() - .5f) * 2.4f, (r.nextFloat() - .5f) * 2.4f, rx = r.nextFloat() * 6, ry = r.nextFloat() * 6); ball(b, if (k % 6 == 0) 1 else 0, .036f, .036f, .105f, 6, 4) } }.fire(), GRAINS, paints(2).paint(0, 0xFFFFFAEE.toInt(), .4f, bump = .04f, glow = .10f).paint(1, 0xFFFFB81F.toInt(), .3f, glow = .15f), shades = false)

        things = Prop(Clay().apply { val r = java.util.Random(6)
            // What rolls through an empty street in a western, here from the herb basket
            for (k in 0 until 80) { val y = 1 - 2 * (k + .5f) / 80; val q = sqrt(1 - y * y); val a = k * 2.4f; cone(herbs, k % 2, cos(a) * q * .24f, y * .24f, sin(a) * q * .24f, cos(a) * q + r.nextFloat() - .5f, y + r.nextFloat() - .5f, sin(a) * q, .055f, .26f, 5) }; set(); ball(herbs, 0, .27f, nu = 14, nv = 10)
            // A sieve makes a fine helmet
            set(); lathe(sieve, 2, floatArrayOf(1.24f, .0f, 1.30f, .05f, 1.24f, .10f, 1.16f, .45f, .86f, .82f, .4f, 1.0f, 0f, 1.03f), nu = 40, soft = 3); for (s in intArrayOf(-1, 1)) { set(s * 1.36f, .06f, 0f); sheet(sieve, 2, 18, 6) { u, v, o -> val a = u * TAU; val b = v * TAU; o[0] = (.17f + .035f * cos(b)) * cos(a); o[1] = .035f * sin(b); o[2] = (.24f + .035f * cos(b)) * sin(a) } }
            for (j in 0..2) for (k in 0 until 14 - j * 4) { val a = k * TAU / (14 - j * 4) + j * .2f; val b = .35f + j * .32f; set(1.17f * cos(b) * cos(a), .05f + .96f * sin(b), 1.17f * cos(b) * sin(a)); ball(sieve, 3, .055f, nu = 8, nv = 5) }
            set(); box(phone, 3, .26f, .46f, .035f, .03f, 2); set(0f, 0f, .03f); box(phone, 4, .225f, .41f, .015f, .012f, 1)
            set(); tube(ladle, 5, floatArrayOf(0f, -.5f, 0f, 0f, .4f, .02f, 0f, 1.2f, 0f), 9, 12) { .06f }; set(0f, 1.42f, 0f); ball(ladle, 5, .24f, .32f, .08f, 18, 10)
            // The guest's napkin and cutlery
            set(0f, 1.02f, .46f, rx = -.35f); sheet(bib, 6, 28, 8) { u, v, o -> val a = u * TAU; val c = (v - .5f) * TAU / 2; val q = cos(c); val y = sin(a) * q; o[0] = .56f * cos(a) * q * (.55f + .45f * ease(-1f, .6f, y)); o[1] = .50f * y; o[2] = .035f * sin(c) + .04f * cos(a * 3) * q }
            for (b in fork..knife) { set(); tube(b, 7, floatArrayOf(0f, -.5f, 0f, 0f, 0f, 0f, 0f, .5f, 0f), 7, 9) { .045f }; if (b == fork) { set(0f, .60f, 0f); ball(b, 7, .15f, .15f, .03f, 14, 7, 2.6f); for (k in 0..3) { val x = (k - 1.5f) * .08f; set(); tube(b, 7, floatArrayOf(x, .66f, 0f, x, 1.02f, .03f), 5, 7) { .026f } } } else { set(0f, .85f, 0f); ball(b, 7, .10f, .42f, .02f, 12, 8, 2.6f) } }
            set(.98f, 2.12f, 0f); box(leaf, 5, .98f, 2.12f, .07f, .05f, 2); for (k in 0..1) { set(.98f, 1.15f + k * 1.95f, .06f); box(leaf, 8, .70f, .72f, .05f, .04f, 2) }; set(1.75f, 2.05f, .16f); ball(leaf, 9, .11f, nu = 14, nv = 9)
            // Nobody comes with empty paws
            set(); tube(flower, 1, floatArrayOf(0f, -.35f, 0f, .02f, .3f, .02f, 0f, .85f, 0f), 6, 10) { .035f }; for (k in 0..6) { val a = k * TAU / 7; set(cos(a) * .19f, .95f + sin(a) * .19f, .02f, rz = a); ball(flower, 10, .16f, .10f, .05f, 12, 7) }; set(0f, .95f, .06f); ball(flower, 9, .12f, .12f, .07f, 12, 8)
        }.fire(), 9, paints(11).paint(0, 0xFF2F7F34.toInt(), .8f, felt = .7f, bump = .2f).paint(1, 0xFF5DB642.toInt(), .8f, felt = .7f, bump = .2f).paint(2, 0xFFD8DEEA.toInt(), .22f, metal = 1f, bump = .03f).paint(3, 0xFF2A2342.toInt(), .3f).paint(4, 0xFF9FE4FF.toInt(), .2f, glow = 1.6f).paint(5, 0xFFA85B30.toInt(), .42f, bump = .14f).paint(6, 0xFFFFFFFF.toInt(), .8f, felt = .8f, bump = .15f).paint(7, 0xFFFFD27A.toInt(), .2f, metal = 1f).paint(8, 0xFFC06E3A.toInt(), .42f, bump = .12f).paint(9, BRASS, .22f, metal = 1f).paint(10, 0xFFFFF6FA.toInt(), .7f, felt = .6f))

        // More guests: the same family of cats, a little plainer. Five parts each: body, head, two paws with cutlery, lids
        guests = Prop(Clay().apply { for (g in 0..3) { val b = g * 5; val fur = g * 2; val pale = g * 2 + 1
            set(); lathe(b, fur, floatArrayOf(0f, -1.2f, .60f, -1.1f, .64f, -.5f, .42f, .0f, 0f, .15f), nu = 18, soft = 3); set(0f, -.32f, .40f, rx = -.25f); ball(b, 8, .34f, .40f, .08f, 18, 8); for (s in intArrayOf(-1, 1)) { set(s * .17f, .06f, .48f); ball(b, 9, .17f, .12f, .08f, 12, 7) }
            set(0f, .72f, 0f); ball(b + 1, fur, .98f, .80f, .82f, 24, 14, 2.4f); for (s in intArrayOf(-1, 1)) { set(s * .56f, 1.22f, 0f, rz = -s * .25f); sheet(b + 1, fur, 14, 5) { u, v, o -> val a = u * TAU; val q = .36f * (1 - v).pow(.8f); o[0] = q * cos(a); o[1] = v * .66f; o[2] = q * .45f * sin(a) }; set(s * .56f, 1.24f, .08f, rz = -s * .25f); sheet(b + 1, 11, 12, 4) { u, v, o -> val a = u * TAU; val q = .24f * (1 - v).pow(.8f); o[0] = q * cos(a); o[1] = v * .46f; o[2] = q * .45f * sin(a) }
                set(s * .36f, .84f, .55f); ball(b + 1, 10, .29f, nu = 16, nv = 10); set(s * .345f, .845f, .775f); ball(b + 1, 13, .115f, .175f, .08f, 14, 9); set(s * .345f + .05f, .93f, .85f); ball(b + 1, 8, .035f, nu = 7, nv = 5); set(s * .17f, .44f, .74f); ball(b + 1, pale, .23f, .16f, .14f, 14, 8); for (k in -1..1) { set(); tube(b + 1, 8, floatArrayOf(s * .32f, .46f + k * .03f, .84f, s * 1.15f, .46f + k * .20f, .66f), 4, 6) { .016f } } }
            set(0f, .56f, .88f); ball(b + 1, 11, .11f, .08f, .08f, 12, 7)
            for (i in 0..1) { set(0f, 0f, 0f); ball(b + 2 + i, pale, .19f, .18f, .17f, 14, 8); set(); tube(b + 2 + i, 12, floatArrayOf(0f, -.3f, .08f, 0f, .5f, .08f), 6, 7) { .035f }; if (i == 0) { set(0f, .60f, .08f); ball(b + 2, 12, .13f, .12f, .03f, 12, 6, 2.6f); for (k in 0..2) { set(); tube(b + 2, 12, floatArrayOf((k - 1) * .09f, .62f, .08f, (k - 1) * .09f, .92f, .10f), 5, 6) { .024f } } } else { set(0f, .76f, .08f); ball(b + 3, 12, .085f, .34f, .02f, 10, 6, 2.6f) } } } }.fire(), 20,
            paints(14).also { p -> for ((g, c) in intArrayOf(0xFFF08A3A.toInt(), CREAM, 0xFF8E98B8.toInt(), 0xFFFFFFFF.toInt(), 0xFFFFF1DE.toInt(), 0xFFFFFFFF.toInt(), 0xFF6E4630.toInt(), 0xFFFFE6C8.toInt()).withIndex()) p.paint(g, c, .8f, felt = 1f, bump = .28f) }.paint(8, 0xFFFFFFFF.toInt(), .8f, felt = .7f).paint(9, 0xFFE8302A.toInt(), .6f, felt = .7f).paint(10, 0xFFC4F046.toInt(), .05f, bump = 0f).paint(13, C.INK, .08f, bump = 0f).paint(11, 0xFFFF9EB5.toInt(), .5f, felt = .3f).paint(12, 0xFFFFD27A.toInt(), .2f, metal = 1f))
        return listOf(room, table, lamp, gold, bits, rice, things, guests)
    }

    // ---- time that slows down, and stops when the bell rings ----
    private fun slow(t: Float) = (min(t, DING) - BANG) * .42f
    private fun flying(s: Int) = s in 16..20
    /** Where the piece hangs in the air when they all meet. */
    private val meet = floatArrayOf(0f, 4.35f, -.2f)
    /** Which way each of them flies towards the camera in his own picture. */
    private fun way(i: Int) = when (i) { GRAN -> .80f; DAD -> .06f; TEEN -> -.80f; else -> -.20f }

    // ---- acting ----
    override fun act(i: Int, a: Actor, t: Float) { val s = shot(t); a.here.jump(1f); a.tipX = 0f; a.tipZ = 0f; a.gait = 0f; a.droop.to = 0f; a.awake = flying(s) || i < CAT && (jaws[i] > .05f || heat[i] > .2f)
        if (i == CAT) { guest(a, t, s); return }
        when { s in 14..15 -> spies(i, a, t, s); flying(s) -> leap(i, a, t, s); s >= 21 -> host(i, a, t, s); else -> sit(i, a, t, s) }
        a.speak(jaws[i], heat[i], if (flying(s)) .9f else .7f) }

    private fun home(i: Int, a: Actor, wide: Float = 0f) { val k = i * 3; val x = SEATS[k]; a.stand(x + wide * (if (i == DAD) -.85f else if (i == KID) .72f else if (i == GRAN) -.35f else .35f), if (i == KID) .72f else 0f, SEATS[k + 1], SEATS[k + 2]) }
    /** Looks at what everybody looks at. */
    private fun Actor.want(k: Float = 1f) = watch(0f, 1.5f, 0f, k)
    /** Hands on the edge of the table, fingers down. */
    private fun rest(i: Int, a: Actor) { val z = 1.22f / a.scale; val y = (TOP + .10f - a.floor.x) / a.scale; a.arm(0, .52f, y, z, .15f, 1.15f); a.arm(1, .52f, y, z, .15f, 1.15f) }
    /** A hand that goes for a walk over the table by itself: [u] 0 at the edge, 1 at the piece. */
    private fun creep(i: Int, a: Actor, h: Int, t: Float, u: Float) { val c = cos(a.turned); val n = sin(a.turned); val x0 = a.x.x + n * 1.25f + (h * 2 - 1) * .4f * c; val z0 = a.z.x + c * 1.25f; val x1 = if (i == GRAN) -.85f else if (i == TEEN) .85f else (if (i == DAD) -.42f else .42f); val z1 = if (i == GRAN || i == TEEN) .12f else -.72f
        a.hold(h, mix(x0, x1, u), TOP + .13f + .10f * abs(sin(t * 9f + i)) * (if (u > .98f || u < .02f) 0f else 1f), mix(z0, z1, u), .1f, 1.25f) }

    private fun sit(i: Int, a: Actor, t: Float, s: Int) { home(i, a); rest(i, a); a.want(); val mine = when (s) { 1, 6, 10 -> GRAN; 2, 7, 11 -> DAD; 3, 8, 12 -> TEEN; 4, 9, 13 -> KID; else -> -1 } == i
        when (i) { GRAN -> a.face(.05f, .10f, .74f, .45f); DAD -> a.face(.03f, .05f, .70f, .35f); TEEN -> a.face(0f, .05f, .52f, .05f); else -> a.face(-.03f, -.16f, .80f, 0f) }
        if (s == 0) { // All of them are full. All of them look at one thing
            val lean = ease(.9f, 1.9f, t); a.bow.to = .02f + .16f * lean; a.face(.08f, .05f, 1.0f, .2f, lean); if (i == KID) a.face(-.02f, -.2f, 1.05f, 0f, lean) }
        if (mine && s < 5) { val c = CUES[i]; val a0 = c[0] / 1000f; val b0 = c[1] / 1000f; val say = during(t, a0, b0, .15f); val slip = during(t, mix(a0, b0, .52f), mix(a0, b0, .72f), .07f)
            a.turned = when (i) { GRAN -> .50f; DAD -> .10f; TEEN -> -.50f; else -> -.05f }; a.watch(if (i == GRAN) 3f else if (i == TEEN) -3f else 0f, 2.6f, 11f)
            when (i) {
                GRAN -> { a.face(.10f, .16f, .62f, 1f); a.roll.to = .10f * sin(t * 3.2f); a.arm(0, .10f, 1.10f, .95f, -1.2f, .2f, say); a.arm(1, .95f, 1.45f + .08f * sin(t * 8f), .75f, .7f + .3f * sin(t * 8f), .1f, say); a.bow.to = .05f }
                DAD -> { a.face(.09f, .22f, .66f, .9f); a.arm(1, .05f, 1.0f, .95f, -1.25f, .2f, say); val pat = abs(sin(t * 7f)); a.arm(0, .95f, 1.50f + .08f * sin(t * 6f), .8f, .4f, .2f, say); a.squash.to = -.02f * pat; a.lean.to = -.07f; a.bow.to = -.06f
                    // His stomach has another opinion
                    val growl = during(t, 6.34f, 6.6f, .05f); a.x.x += .02f * sin(t * 70f) * growl; a.face(.15f, .4f, 1.1f, 0f, growl); a.arm(0, .1f, .62f, .95f, -1.2f, 0f, growl); a.nod.to += .2f * growl }
                TEEN -> { a.face(-.02f, .10f, .40f, 0f); a.roll.to = -.12f; a.arm(0, 1.22f, 1.22f, .85f, .1f, 0f); a.arm(1, 1.05f, 1.35f, .7f, .8f, .2f, say); a.lean.to = -.05f; a.gazeX.to = -.75f; a.gazeY.to = -.45f; a.nod.to = .06f; a.yaw.to = -.12f }
                KID -> { val up = spring(8.62f, 8.92f, t); a.floor.jump(mix(-.55f, .72f, up)); a.face(-.05f, -.26f, .62f, 0f); a.arm(0, .16f, 1.02f, 1.0f, -1.3f, .1f); a.arm(1, .16f, .86f, 1.06f, -1.3f, .1f); a.nod.to = .02f; a.yaw.to = .14f * sin(t * 4.2f) * say; a.gazeY.to = 0f; a.bow.to = -.04f }
            }
            // The eyes don't lie as well as the mouth does
            if (slip > 0 && i != KID) { a.gazeX.to = mix(a.gazeX.to, if (i == GRAN) .75f else if (i == DAD) .55f else -.8f, slip); a.gazeY.to = mix(a.gazeY.to, -.95f, slip); for (k in 0..1) a.lid[k].to = mix(a.lid[k].to, 1f, slip) } else if (slip > 0) a.gazeY.to = -1f * slip }
        if (s == 5) { a.watch(0f, 1.5f, 1f); a.face(-.05f, -.25f, .58f, 0f); a.bow.to = .06f; creep(i, a, if (i == GRAN || i == DAD) 1 else 0, t, .20f * ease(10.7f, 11.6f, t)) }
        if (s in 6..9) { a.turned = when (i) { GRAN -> .30f; TEEN -> -.30f; else -> 0f }; val c = cuts[5] + (s - 6) * .4f; val u = ease(c + .14f, c + .24f, t); a.nod.to = .03f; a.yaw.to = 0f; a.gazeY.to = 0f; val from = if (s % 2 == 0) 1f else -1f; a.gazeX.to = mix(0f, from * .8f, u); a.face(-.06f, -.38f, mix(.80f, .50f, u), 0f)
            if (i == GRAN) a.face(-.02f, -.28f, mix(.8f, .56f, u), 0f); if (i == KID) { a.face(-.08f, -.42f, .72f, 0f); a.gazeX.to = 0f }; if (i == DAD) for (k in 0..1) a.lid[k].to += .05f * sin(t * 40f) }
        if (s == 10) { // There are too many hands on this table
            when (i) { GRAN -> { a.turned = .42f; val got = ease(13.12f, 13.24f, t); a.watch(-.75f, 1.6f, .7f); a.face(.10f, -.30f, 1.0f, 0f); a.hold(0, -2.45f, TOP + .42f, .62f, -.6f, .9f, got); val shake = during(t, 13.3f, 14.8f, .1f); a.arm(1, .80f, 1.85f + .08f * sin(t * 14f), .85f, .1f, .2f, shake); val look = ease(13.8f, 13.95f, t); a.watch(3f, 2.4f, 9f, look); a.gazeX.to = mix(a.gazeX.to, .5f, look); a.lean.to = .06f * sin(t * 9f) * shake }
                DAD -> { a.turned = .1f; val pull = ease(13.2f, 13.35f, t); a.watch(8f, 6f, 3f); a.face(.14f, .35f, .9f, .8f); a.hold(0, mix(-1.6f, -2.35f, pull) + .05f * sin(t * 30f) * pull, TOP + mix(.15f, .42f, pull), .55f, 1.2f, 1.1f); a.roll.to = -.12f }
                else -> { a.watch(-3f, 2f, 0f); a.face(.05f, 0f, .9f, 0f); creep(i, a, 0, t, .35f) } } }
        if (s == 11) when (i) { DAD -> { a.turned = .12f; a.watch(-1f, 2.5f, 11f); a.face(.14f, .42f, 1.02f, .8f); val shaker = during(t, 15.2f, 16.6f, .1f); a.arm(1, 1.38f, 2.05f + .14f * sin(t * 19f) * ease(15.8f, 15.9f, t), .75f, .1f, .2f, shaker); a.arm(0, .85f, 1.25f, .8f, .9f, .2f); a.gazeX.to = .8f * sin(t * 5.5f); a.shiver(t, .5f); a.roll.to = .06f * sin(t * 6f) }
            GRAN -> { a.watch(-1.3f, 2.4f, -2f); a.face(-.02f, -.3f, .5f, 0f) }; else -> creep(i, a, 0, t, .45f) }
        if (s == 12) when (i) { TEEN -> { a.turned = -.46f; val yell = during(t, 16.98f, 18.35f, .1f); a.watch(-4f, 2.6f, 11f); a.face(.15f, .25f, 1.1f, .2f); a.arm(1, 1.10f, 1.95f, .55f, .5f, .1f, yell); a.arm(0, .60f, 2.05f, .75f, .2f, .1f, yell); a.squash.to = .06f; val sneak = ease(17.7f, 17.85f, t); a.gazeX.to = mix(a.gazeX.to, -.7f, sneak); a.gazeY.to = mix(a.gazeY.to, -.9f, sneak); a.arm(0, .15f, 1.12f, 1.55f, .1f, 1.2f, sneak) }
            else -> { val k = ease(17.25f, 17.5f, t); a.watch(WX, 4f, WALL, k); a.turned = mix(a.turned, -2.6f, k * .5f) } }
        if (s == 13) when (i) { KID -> { a.floor.jump(.72f + .14f * spring(18.5f, 18.75f, t)); a.face(-.10f, -.55f, 1.05f, 0f); a.watch(0f, 2.3f, 12f); a.arm(0, 1.12f, 1.75f, .75f, .3f, -.3f); a.arm(1, 1.12f, 1.75f, .75f, .3f, -.3f); a.gazeX.to = .75f * (if (t < 19.15f) -1f else if (t < 19.6f) 1f else 0f); a.bow.to = -.05f }
            else -> { creep(i, a, if (i == TEEN) 0 else 1, 0f, .9f); a.watch(1.3f, 2f, -2.4f); a.face(.12f, .3f, 1.1f, 0f) } } }

    /** In the dark only eyes; then the light comes back, too soon. */
    private fun spies(i: Int, a: Actor, t: Float, s: Int) { val on = s == 15; val fell = drop(SNAP, BANG, t); val hop = .55f * during(t, BANG, 22.6f, .06f)
        if (!on) { home(i, a); val u = ease(20.45f, 21.2f, t); rest(i, a); a.stand(mix(a.x.x, if (i == GRAN) -1.8f else if (i == TEEN) 1.8f else a.x.x * .6f, u), a.floor.x + mix(0f, HOP[i], u) + .10f * abs(sin(t * 12f + i)), mix(a.z.x, if (i == KID) .3f else -.6f, u), 0f); a.watch(0f, 1.5f, 6f); a.gazeX.to = .9f * sin(t * (9f + i) + i * 2f); a.face(.08f, 0f, 1.08f, 0f); a.gazeY.to = -.2f; return }
        when (i) {
            GRAN -> { a.stand(-2.15f, TOP + hop, -.30f, .55f); a.arm(1, .55f, 1.15f, 1.15f, 1.2f, 1.3f); a.arm(0, .95f, 2.15f, .45f, .1f, -.2f); a.face(.14f, .2f, 1.08f, .5f); a.watch(2f, 2.4f, 12f); a.bow.to = .08f }
            DAD -> { a.stand(-.62f, .52f + hop, -1.62f, .16f); a.tipX = 1.28f; a.nod.to = -.95f; a.arm(0, .75f, 2.35f, .30f, .2f); a.arm(1, .28f, 2.75f, .40f, .0f, .2f); a.face(.15f, .35f, 1.1f, .9f); a.gazeY.to = .1f; a.gazeX.to = 0f; a.gait = .5f; a.pace = 1f }
            TEEN -> { a.stand(.55f, 3.10f - 1.75f * fell + hop, -.25f, -.10f); a.tipZ = PI.toFloat() + .06f * sin(t * 3f); a.arm(0, .55f, 3.0f, .55f, .1f, .3f); a.arm(1, .50f, 2.9f, .75f, .1f, .3f); a.nod.to = -.10f; a.yaw.to = 0f; a.face(.10f, .2f, 1.1f, 0f); if (t > 21.8f) a.gazeY.to = .95f; if (t > SNAP) a.face(.15f, .4f, 1.1f, 0f) }
            KID -> { a.stand(1.70f, TOP + hop, .55f, -.55f); a.arm(0, .75f, 1.25f, 1.05f, .9f, .9f); a.arm(1, .55f, 1.05f, 1.0f, .2f, .8f); a.face(-.08f, -.4f, 1.0f, 0f); a.watch(-1f, 2f, 12f); a.squash.to = -.10f }
        }
        a.gazeX.to = if (t < 21.62f) 0f else if (t < 21.8f) (if (i == GRAN || i == DAD) .8f else -.8f) else a.gazeX.to; if (t > 21.8f && i != TEEN) { a.watch(.5f, 5f, 1f, .7f); a.face(.15f, .3f, 1.1f, 0f) } }

    /** Four times the same thought. */
    private fun leap(i: Int, a: Actor, t: Float, s: Int) { val q = slow(t)
        if (s < 20) { val turn = way(i); if (s - 16 != i) { a.stand(0f, -30f, 0f); a.here.jump(0f); return }; val u = t - cuts[s - 1]; val dx = sin(turn); val dz = cos(turn); val go = -.7f + .75f * u
            a.stand(dx * go, 2.55f + .18f * u, dz * go, turn); a.tipX = .62f + .10f * u; a.tipZ = BANK[i] + .10f * u; a.nod.to = -.52f; a.yaw.to = 0f; a.face(.12f, -.38f, 1.12f, 0f); a.gazeX.to = if (i % 2 == 0) .27f else -.27f; a.gazeY.to = .45f
            val far = if (i == GRAN || i == TEEN) 1 else 0; a.arm(far, 1.02f, 2.45f, 1.15f, .25f, .5f); a.arm(1 - far, 1.30f, 1.35f, .55f, 1.2f, .2f); a.gait = .9f; a.pace = q * 6f + i; a.squash.to = .08f; a.puff.to = .1f; return }
        // From four sides, and all four too late: she from the left, he from the right, Dad from above, the little one straight up
        val far = .95f * (1 - ease(27.2f, DING, t)); a.yaw.to = 0f; a.face(.10f, -.30f, 1.1f, .5f)
        when (i) { GRAN -> { a.stand(-2.55f - far, 2.45f, -.75f, .72f); a.tipZ = -.45f; a.tipX = .35f; a.nod.to = -.25f; a.gazeX.to = .5f; a.gazeY.to = 0f; a.arm(1, 1.30f, 1.75f, 1.15f, 1.3f, .3f); a.arm(0, .20f, 1.10f, 1.45f, .1f, .9f) }
            DAD -> { a.stand(-.15f, 4.45f + far * .7f, -1.75f - far * .5f, .02f); a.tipX = .80f; a.tipZ = .10f; a.nod.to = -.35f; a.gazeY.to = -.75f; a.gazeX.to = 0f; a.arm(0, .95f, 1.75f, 1.25f, .6f, .9f); a.arm(1, .95f, 1.75f, 1.25f, .6f, .9f) }
            TEEN -> { a.stand(2.60f + far, 2.55f, -.75f, -.72f); a.tipZ = .45f; a.tipX = .35f; a.nod.to = -.25f; a.gazeX.to = -.5f; a.gazeY.to = 0f; a.arm(0, 1.30f, 1.75f, 1.15f, 1.3f, .3f); a.arm(1, .20f, 1.10f, 1.45f, .1f, .9f) }
            else -> { a.stand(.18f, .98f - far * .12f, -.45f, -.04f); a.tipZ = -.06f; a.nod.to = -.30f; a.gazeY.to = .9f; a.gazeX.to = 0f; a.arm(0, 1.05f, 2.75f, .55f, .1f); a.arm(1, 1.05f, 2.75f, .55f, .1f) } }; a.gait = .8f; a.pace = q * 5f + i * 1.7f; a.jaw.to = max(a.jaw.to, .55f * (1 - ease(DING, DING + .1f, t)))
        // Ding dong: only the eyes still move
        if (t > DING + .22f) { a.face(.13f, .15f, 1.1f, 0f); a.gazeX.to = if (i == TEEN) -.95f else .95f; a.gazeY.to = -.1f; if (i == TEEN) a.gazeX.to = .25f } }

    /** Company! Everybody sits as if nothing had ever happened. */
    private fun host(i: Int, a: Actor, t: Float, s: Int) { if (s == 21) { a.stand(0f, -30f, 0f); a.here.jump(0f); return }; home(i, a, 1f); if (s == 26) when (i) { GRAN -> a.stand(-3.25f, 0f, -1.35f, .42f); DAD -> a.stand(-1.72f, 0f, -2.75f, .12f); TEEN -> a.stand(3.25f, 0f, -1.35f, -.42f); else -> a.stand(1.42f, .72f, -2.55f, -.10f) }; rest(i, a); val pain = ease(CRUNCH, CRUNCH + .12f, t); a.watch(0f, 2.1f, -1.6f, .8f); a.face(.09f, .08f, .70f, 1f)
        val at = when (s) { 22 -> GRAN; 23 -> DAD; 24 -> TEEN; else -> -1 }
        if (at == i) { val c = CUES[i]; val say = during(t, c[6] / 1000f, c[7] / 1000f, .15f); a.turned = when (i) { GRAN -> .62f; TEEN -> -.55f; else -> .22f }; a.watch(if (i == TEEN) -3f else 3f, 2.4f, 10f, 1f); a.gazeX.to = if (i == TEEN) -.35f else .35f; a.gazeY.to = 0f
            when (i) { GRAN -> { a.face(.13f, .22f, .72f, 1f); a.arm(1, 1.05f, 1.45f, .9f, 1.1f, .2f, say); a.arm(0, .55f, 1.50f, .95f, .1f, .1f, say); a.roll.to = .10f * sin(t * 5f); a.bow.to = .06f }
                DAD -> { a.face(.12f, .45f, .72f, 1f); a.hold(1, .28f - .9f * (1 - ease(32.6f, 33.2f, t)) - .55f, TOP + .42f, -.75f, 1.3f, .6f); a.arm(0, .08f, 1.0f, .95f, -1.25f, .2f); a.shiver(t, .55f * ease(32.7f, 33f, t)); a.bow.to = .08f; val peek = during(t, 32.95f, 33.35f, .08f); a.gazeY.to = -.9f * peek; a.gazeX.to = mix(.35f, .75f, peek) }
                else -> { a.face(.10f, .35f, .85f, .95f); a.arm(0, .10f, 1.05f, .95f, -1.2f, .2f, say); a.arm(1, 1.0f, 1.5f + .1f * sin(t * 7f), .7f, .5f, .2f, say); a.yaw.to = .16f * sin(t * 7f) * say; a.lean.to = .04f } } }
        if (s >= 25) { // He ate it. They smile
            a.watch(0f, 2.0f, -1.7f, .5f); a.face(.10f, mix(.1f, .50f, pain), mix(.7f, 1.05f, pain), 1f); a.shiver(t, .30f * pain); if (s == 26) { a.turned *= .75f; a.watch(0f, 2.6f, 14f, .55f)
                if (i == KID) { a.face(.02f, .55f, .92f, 0f); a.watch(-.2f, 2.3f, 12f); val sob = during(t, 36.3f, 37.6f, .1f); a.arm(0, .5f, 1.02f, 1.1f, -.2f, .4f); a.arm(1, .5f, 1.02f, 1.1f, -.2f, .4f); a.squash.to = .05f * sin(t * 17f) * sob; a.shiver(t, .8f); a.gazeY.to = .1f }
                else if (t < 37.6f) a.gazeX.to = mix(a.gazeX.to, if (i == TEEN) -.7f else .7f, .7f)
                // And then there were more
                for (k in POPS.indices) { val u = ease(POPS[k], POPS[k] + .08f, t); if (u > 0) { val d = PLACES[k] - a.x.x; a.gazeX.to = mix(a.gazeX.to, (d * .8f).coerceIn(-1f, 1f), u); a.gazeY.to = mix(a.gazeY.to, -.35f, u); a.face(.15f, .35f, 1.12f, .9f, u); a.squash.v += (if (t - POPS[k] < .03f && abs(d) < 2f) .5f else 0f) } }
                val us = ease(38.82f, 38.92f, t); a.gazeX.to = mix(a.gazeX.to, 0f, us); a.gazeY.to = mix(a.gazeY.to, .1f, us); a.yaw.to = mix(a.yaw.to, 0f, us) } } }

    /** He never says a word. He doesn't have to. */
    private fun guest(a: Actor, t: Float, s: Int) { a.arm(0, .46f, .82f, .80f, -.2f, .2f); a.arm(1, .46f, .82f, .80f, -.2f, .2f); a.jaw.to = 0f; a.scale = .64f
        when { s in 2..15 -> { a.scale = .72f; val hide = during(t, 17.2f, 18.6f, .10f); a.stand(WX, 1.55f - 2.2f * hide, WALL - 1.0f, .32f); a.watch(0f, 1.5f, 0f); a.face(.05f, 0f, .85f, .3f); a.arm(0, .55f, 1.05f, .80f, .1f, .3f); a.arm(1, .55f, 1.05f, .80f, .1f, .3f); if (s == 14) { a.watch(0f, 2f, 6f); a.face(.05f, 0f, 1f, .3f) } }
            s in 16..20 || s < 2 -> { a.stand(0f, -30f, 0f); a.here.jump(0f) }
            s == 21 -> { a.scale = .78f; a.stand(DX - .05f, 0f, WALL + .1f, -.42f); a.watch(1.6f, 1.9f, 1f); a.face(.04f, .03f, .62f, .8f); a.bow.to = .22f * during(t, 30.1f, 30.45f, .15f); a.arm(1, .45f, 1.35f, .85f, .3f, .1f); a.arm(0, .12f, .95f, .85f, -1.2f, .1f) }
            else -> { a.stand(0f, .62f, -2.55f, 0f); a.watch(0f, 2.2f, 12f); a.face(.02f, .03f, .62f, .7f); a.arm(0, .74f, .98f, 1.15f, -.1f, .15f); a.arm(1, .74f, .98f, 1.15f, -.1f, .15f)
                if (s == 25) { val open = ease(35.18f, 35.42f, t) * (1 - drop(CRUNCH - .10f, CRUNCH, t)); a.jaw.to = 1.1f * open; a.nod.to = -.12f * open; val lift = ease(35.12f, 35.5f, t) * (1 - ease(CRUNCH + .1f, CRUNCH + .35f, t)); a.arm(0, .34f, mix(1.0f, 1.42f, lift), 1.35f, -.75f, .2f, lift); a.shut(ease(CRUNCH - .02f, CRUNCH + .05f, t)); a.face(.10f, .2f, .6f, 1f); a.squash.to = -.14f * jolt(t, CRUNCH, .25f) }
                if (s >= 25 && t > CRUNCH + .15f) { a.shut(1 - ease(37.3f, 37.45f, t)); a.puff.to = .5f * (1 - ease(37f, 37.2f, t)); val dab = during(t, 36.9f, 37.5f, .15f); a.arm(1, .16f, 1.45f + .05f * sin(t * 16f), 1.15f, -.7f, .2f, dab); a.jaw.to = .20f * max(0f, sin(t * 15f)) * (1 - ease(36.8f, 37f, t)); a.roll.to = .07f * sin(t * 3f); if (t > 37.6f) { a.watch(0f, 2.2f, 12f); a.face(.06f, 0f, .7f, 1f) } } } } }

    // ---- the picture ----
    private val coat = FloatArray(COAT.size * 3) { cat.paints[COAT[it / 3] * 12 + it % 3] }
    /** How bright the lamp burns: out for the spies, and with a flicker back on. */
    private fun power(t: Float) = if (t in DARK..LIGHT) 0f else 1f - .5f * jolt(t, LIGHT, .25f) * abs(sin(t * 50f))
    private fun sway(t: Float) = if (t < SNAP) .06f * sin(t * 1.7f) * ease(10.6f, 11.4f, t) + .16f * jolt(t, LIGHT, 1.6f) * sin((t - LIGHT) * 5f) else if (t < DING) .30f * sin((min(t, DING) - SNAP) * 2.2f) else .05f * sin(t * 1.6f)

    override fun picture(f: Frame, t: Float) { val s = shot(t); val dark = 1 - power(t)
        for (i in 0..4) { val p = cast[i].paints; p[P.EYE * 12 + 11] = if (s == 14) 1.5f else 0f }; for (i in 0 until cast.size) cast[i].pose(); for (i in 0..1) cat.bones.size(B.BROW + i, .8f, .6f, .8f)
        // Behind the window he is hardly more than a pair of eyes
        for (k in COAT.indices) for (c in 0..2) cat.paints[COAT[k] * 12 + c] = coat[k * 3 + c] * if (s < 16) .16f else 1f; if (s < 14) cat.paints[P.EYE * 12 + 11] = .30f
        f.sky(0, 0xFF101C52.toInt(), .6f, 1f); f.sky(1, 0xFF3A58B8.toInt(), .6f, .8f); f.sky(2, 0xFF2A3A86.toInt(), .5f, .4f); f.sky(5, 0xFF4A6AC8.toInt(), .4f, .6f); f.sky(6, 0xFF7A5AC0.toInt(), .3f, .5f); f.sun(-.62f, .62f, -1f, .055f, 0xFFFFF2CC.toInt(), 4f, .7f)
        camera(f, t, s); props(f, t, s); lights(f, t, s, dark); air(f, t, s)
        if (t < .25f) f.fade = 1 - ease(0f, .25f, t); if (t > 39.62f) f.fade = ease(39.62f, 39.84f, t); f.flash = .35f * jolt(t, BANG, .12f) }

    /** Looks at a spot from [far] away, from [side] (0 = the front, + = the right) and [rise] above it. */
    private fun Frame.from(x: Float, y: Float, z: Float, side: Float, rise: Float, far: Float, lens: Float) = look(x + far * sin(side), y + rise, z + far * cos(side), x, y, z, lens)
    private fun camera(f: Frame, t: Float, s: Int) { val u = ease(if (s == 0) 0f else cuts[s - 1], if (s < cuts.size) cuts[s] else 39.9f, t); val v = (t - (if (s == 0) 0f else cuts[s - 1])) / ((if (s < cuts.size) cuts[s] else 39.9f) - (if (s == 0) 0f else cuts[s - 1]))
        when (s) {
            0 -> { val w = ease(.45f, 1.75f, t); f.look(1.2f, 4.6f, 12.6f, 0f, 2.05f, -1.0f, .27f); f.to(w, 0f, 2.35f, 4.3f, 0f, 1.52f, 0f, .24f); f.blur = .016f * w; f.hand(t, .004f) }
            1 -> { f.from(-3.6f, 2.25f, -1.1f, .52f, .10f, 7.2f - .7f * u, .225f); f.blur = .018f }
            2 -> { f.from(-1.25f, 2.12f, -2.9f, .12f, .05f, 8.2f - .8f * u, .215f); f.shake(t, .010f * during(t, 6.36f, 6.6f, .03f)); f.blur = .018f }
            3 -> { f.from(3.55f, 2.35f, -1.1f, -.52f, .05f, 7.3f - .7f * u, .235f); f.blur = .018f }
            4 -> { f.from(1.25f, 1.98f, -2.85f, -.10f, .15f, 7.4f - .9f * u, .185f); f.blur = .018f }
            5 -> { f.look(-.4f + .8f * v, 3.0f, 8.6f, 0f, 1.72f, -1f, .295f); f.blur = .005f; f.hand(t, .004f) }
            6, 7, 8, 9 -> { val i = when (s) { 6 -> GRAN; 7 -> DAD; 8 -> TEEN; else -> KID }; val b = cast[i].bones; val y = Puppets.FACES[cast[i].kind].eyeY; f.from(b.x(B.HEAD, 0f, y, .7f), b.y(B.HEAD, 0f, y - .03f, .7f), b.z(B.HEAD, 0f, y, .7f), if (i == GRAN) .30f else if (i == TEEN) -.30f else 0f, 0f, (5.4f - .5f * v) * cast[i].scale, .118f); f.blur = .01f }
            10 -> { f.from(-2.95f, 2.10f, -.7f, .46f, .55f, 8.0f - .5f * u, .235f); f.hand(t, .010f); f.shake(t, .02f * jolt(t, 13.24f, .25f)); f.blur = .014f }
            11 -> { f.from(-1.25f, 2.15f, -2.9f, .04f, -.05f, 7.6f - .9f * u, .205f); f.hand(t, .012f); f.blur = .018f }
            12 -> { f.from(3.45f, 2.35f, -1.1f, -.50f, -.15f, 7.8f - .5f * u, .255f); f.hand(t, .014f); f.blur = .016f }
            13 -> { f.from(1.25f, 2.08f, -2.8f, .0f, -.25f, 6.9f - 1.4f * v, .225f); f.hand(t, .008f); f.shake(t, .008f * heat[KID]); f.blur = .016f }
            14 -> { f.look(0f, 3.0f, 12.2f, 0f, 2.4f, -1.2f, .30f); f.hand(t, .006f) }
            15 -> { f.look(.2f, 3.1f, 11.6f, .0f, 2.72f, -.6f, .245f); f.to(ease(LIGHT, SNAP, t), .2f, 2.9f, 10.8f, .05f, 2.70f, -.6f, .245f); f.shake(t, .045f * jolt(t, BANG, .4f)); f.blur = .006f }
            16, 17, 18, 19 -> { val i = s - 16; val turn = way(i); val low = if (i == KID) -.95f else -.35f; val sc = cast[i].scale; val y = if (i == KID) 4.25f else 4.40f
                f.from(sin(turn) * .55f, y + .15f * v, cos(turn) * .55f, turn + mix(-.12f, .16f, v) * (if (i % 2 == 0) 1 else -1), low, 7.4f * mix(1f, sc, .8f), .27f); f.tilt += ROLL[i]; f.blur = .020f; f.shake(t, .006f * heat[i]) }
            20 -> { val w = ease(27.2f, DING, t); f.from(meet[0], meet[1] - .20f, meet[2], mix(-.40f, .20f, w), mix(-1.2f, .1f, w), mix(12.2f, 10.6f, w), .325f); f.tilt += .10f * (1 - w); f.blur = .010f; val z = ease(DING + .2f, 29.85f, t); f.to(z * .10f, meet[0], meet[1], 6f, meet[0], meet[1], meet[2], .32f) }
            21 -> { f.from(DX - .05f, 1.75f, WALL + .2f, -.16f, .10f, 7.6f - .8f * v, .265f); f.blur = .008f }
            22 -> { f.from(-3.85f, 2.25f, -1.1f, .48f, .05f, 7.6f - .5f * u, .230f); f.blur = .016f }
            23 -> { f.from(-1.75f, 2.05f, -2.7f, .22f, .12f, 8.0f - .6f * u, .225f); f.blur = .016f }
            24 -> { f.from(3.85f, 2.35f, -1.1f, -.46f, .05f, 7.6f - .5f * u, .240f); f.blur = .016f }
            25 -> { f.from(.0f, 1.88f, -2.2f, -.06f, .02f, 6.6f - .6f * u, .185f); f.shake(t, .016f * jolt(t, CRUNCH, .2f)); f.blur = .018f }
            else -> { f.look(1.25f, 2.35f, 9.0f - .8f * ease(36.15f, 37.4f, t), 1.12f, 2.0f, -2.2f, .172f); f.to(ease(37.42f, 37.86f, t), 0f, 3.0f, 11.6f, 0f, 2.78f, -2f, .268f); f.hand(t, .003f); f.blur = .005f }
        } }

    private fun lights(f: Frame, t: Float, s: Int, dark: Float) { val on = 1 - dark; val l = lamp.bones; val lx = l.x(0, 0f, -3.25f, 0f); val ly = l.y(0, 0f, -3.25f, 0f); val lz = l.z(0, 0f, -3.25f, 0f); val duel = s in 5..9; val x = f.at[0]; val y = f.at[1]; val z = f.at[2]
        val reach = when { s == 0 || s == 14 || s == 15 || s == 26 -> 5.6f; s == 5 || s == 20 -> 5.4f; s in 6..9 -> 2f; else -> 3.6f }
        // In a duel the light comes from the lamp alone, and brows throw shadows
        if (duel) f.key(lx * 3 - 4f, 9.5f, 5.5f, x, y, z, reach, 0xFFFFB868.toInt(), 1.55f) else if (s in 16..19) f.key(f.eye[0] - 2f, f.eye[1] + 7f, f.eye[2] + 2f, x, y, z, reach, 0xFFFFDDB0.toInt(), 1.5f, 1.25f) else if (s == 21) f.key(1.0f, 6.5f, 3.5f, x, y, z, reach, 0xFFFFDDB0.toInt(), 1.7f) else f.key((if (x > 1.5f) 6f else -6f) + lx * 3f, 9.8f, 12f, x, y, z, reach, 0xFFFFDDB0.toInt(), 1.42f * on, 1.25f)
        f.rim(4, -.88f, .42f, -.55f, if (dark > .5f) 0xFF4A7CFF.toInt() else 0xFF6FA8FF.toInt(), if (dark > .5f) .8f else 2.6f, 1.9f); f.rim(6, .90f, .40f, -.52f, if (duel) 0xFFFF7A2C.toInt() else 0xFFFFA45A.toInt(), if (dark > .5f) .25f else 2.8f, 1.8f)
        f.soft(0xFF8A7CE8.toInt(), mix(.05f, if (duel) .10f else .17f, on), 0xFFD87A48.toInt(), mix(.015f, if (duel) .09f else .15f, on), .4f, .1f, .8f, 0xFFFFB088.toInt(), mix(.015f, if (duel) .06f else if (flying(s)) .30f else .15f, on))
        f.lamp(0, lx, min(ly, 6.6f), lz + .3f, 3.4f, 0xFFFFC070.toInt(), 1.5f * on); if (s == 21) f.lamp(1, DX, 3.2f, WALL - 1.2f, 2.4f, 0xFFFFE0A0.toInt(), 2.6f) else if (!flying(s) && s != 14) { val g = gold.bones; f.lamp(1, g.x(0, 0f, .8f, .3f), g.y(0, 0f, .8f, .3f), g.z(0, 0f, .8f, .3f), .9f, 0xFFFFC040.toInt(), .8f * on) }
        if (!flying(s)) for (i in 0..3) { val b = cast[i].bones; if (s != 15) f.ball(b.x(B.BODY, 0f, .6f, 0f), b.y(B.BODY, 0f, .6f, 0f), b.z(B.BODY, 0f, .6f, 0f), .7f * cast[i].scale) }; if (!flying(s)) f.ball(0f, TOP + .12f, 0f, .55f)
        f.fog(0xFF7A4060.toInt(), .20f * on, 13f, .010f); f.exposure = if (dark > .5f) .9f else if (duel) 1.05f else 1.0f; f.vivid = 1.12f; f.glow = .08f; if (duel) { f.grade[0] = 1.06f; f.grade[2] = .86f }; }

    /** Where everything lies on the table: x, z, turned. */
    private val laid = floatArrayOf(-2.35f, .15f, 0f, -1.25f, -1.05f, 0f, 2.35f, .15f, 0f, 1.25f, -1.05f, 0f, /* forks */ -2.05f, .85f, 1.2f, -.42f, -1.35f, -.3f, 1.75f, .75f, -1.0f, 1.98f, -1.0f, .3f, /* spoons */ -2.1f, -.55f, 2.2f, .42f, -1.45f, .5f, 2.75f, -.55f, -2.0f,
        /* glasses */ -1.55f, .92f, 0f, -2.05f, -.88f, 1f, 2.05f, -.72f, 2f, .62f, -1.62f, 0f, /* lemons, radishes */ -.95f, 1.35f, .4f, 1.15f, .95f, 1f, -1.25f, .35f, 0f, 1.35f, .28f, 0f, /* salt, pickles, herbs, bread */ -.55f, 1.55f, 0f, .75f, 1.45f, 0f, -.10f, -1.62f, 0f, 2.15f, 1.15f, 0f, -2.05f, 1.05f, .3f)

    private fun props(f: Frame, t: Float, s: Int) { val fly = flying(s); val bump = .26f * jolt(t, BANG, .5f) * abs(sin((t - BANG) * 16f)); val q = slow(t)
        table.seen = s != 21; bits.seen = s != 21; gold.seen = s != 21; table.bones.reset(0); table.bones.move(0, 0f, if (s == 15) bump * .35f else 0f, 0f)
        lamp.bones.reset(0); lamp.bones.move(0, 0f, HOOK - if (t > SNAP && t < DING + 1) .9f * drop(SNAP, BANG, t) else 0f, -.3f); lamp.bones.turnZ(0, sway(t)); lamp.paints[1 * 12 + 11] = .8f * power(t); lamp.paints[3 * 12 + 11] = 6f * power(t); lamp.seen = !fly

        // The piece: on its throne, in the air, on the guest's fork, gone
        val g = gold.bones; g.reset(0); g.reset(1); g.move(1, 0f, TOP + if (s == 15) bump else 0f, 0f); if (s >= 22) g.move(1, 0f, 0f, -.55f * ease(32.6f, 33.2f, t)); if (fly) { g.move(1, -3.4f, 2.2f, -3f); g.turnX(1, 1f + q); g.turnZ(1, .7f) }
        g.copy(1, 0); g.move(0, 0f, .47f, 0f); g.turnX(0, .34f); g.turnY(0, .4f)
        if (s == 15 && t > BANG) { g.move(0, 0f, 9f * (t - BANG), 0f); g.turnX(0, (t - BANG) * 14f) }
        if (fly) { g.reset(0); if (s < 20) { val i = s - 16; val turn = way(i); val u = t - cuts[s - 1]; val side = if (i == GRAN || i == TEEN) 1f else -1f; val far = 1.55f + .35f * u; val r = 1.42f
                g.move(0, sin(turn) * far + cos(turn) * side * r, 5.30f + .10f * u - (if (i == KID) .55f else 0f), cos(turn) * far - sin(turn) * side * r); g.turnY(0, turn + q * 1.2f); g.turnX(0, 1.0f + q * 1.7f); g.size(0, .95f) }
            else { g.move(0, meet[0], meet[1] + .05f, meet[2]); g.turnY(0, .5f + q * 1.5f); g.turnX(0, .95f + .3f * sin(q * 2f)); g.size(0, 1.15f) } }
        if (s == 25 && t < CRUNCH) { val u = ease(35.12f, 35.42f, t); val b = cat.bones; val into = drop(35.42f, CRUNCH - .02f, t); g.reset(0); g.move(0, mix(-.35f, b.x(B.HEAD, 0f, -.05f, .3f), u), mix(1.45f, b.y(B.HEAD, 0f, -.12f, 1.35f), u), mix(-1.0f, b.z(B.HEAD, 0f, 0f, 1.35f), u) - .75f * into); g.turnX(0, .5f); g.size(0, mix(.8f, .5f, into)) } else if (s >= 25 && t >= CRUNCH) g.size(0, 0f)

        // What lies on the table, and what happens to it
        val b = bits.bones; for (i in 0 until BITS) { b.reset(i); val lie = i in 4..10
            if (fly) { // Around the faces, never in front of them: a ring as the camera sees it, nearer things farther out
                val r0 = luck(i * 1.7f + s * 3f); val r1 = luck(i * 2.9f + 1 + s); val r2 = luck(i * 4.1f + 2); val a = i * TAU / BITS + .5f * r1 + s; val dx = (f.at[0] - f.eye[0]) / f.focus; val dz = (f.at[2] - f.eye[2]) / f.focus; val deep = if (s == 20) 2.6f + 2.4f * r1 else mix(-1.6f, 3.4f, r1); val wide = (if (s == 20) 1.12f else 1f) * (2.35f + .30f * deep + 1.0f * r0)
                b.move(i, f.at[0] + dx * deep - dz * cos(a) * wide * 1.15f, f.at[1] + sin(a) * wide * .82f + q * (.5f - r2) * .5f, f.at[2] + dz * deep + dx * cos(a) * wide * 1.15f)
                b.turnY(i, r0 * 6f + q * (1.5f * r1)); b.turnX(i, r1 * 6f + q * (2.2f + 2 * r2)); b.turnZ(i, r2 * 6f + q * 1.2f); b.size(i, if (lie) 1.25f else .9f) }
            else { b.move(i, laid[i * 3], TOP + .012f + (if (s == 15 && t > BANG) (1.5f + 5f * luck(i + 3f)) * (t - BANG) else 0f), laid[i * 3 + 1]); b.turnY(i, laid[i * 3 + 2]); if (s == 15 && t > BANG) b.turnX(i, 6f * (luck(i * 1f) - .3f) * (t - BANG))
                if (lie) { b.move(i, 0f, .03f, 0f); b.turnX(i, -TAU / 4); b.size(i, .72f) } else if (i in 15..16) { b.move(i, 0f, .2f, 0f); b.turnX(i, .5f); b.size(i, .8f) } else if (i in 17..18) { b.move(i, 0f, .13f, 0f); b.turnZ(i, 1.3f) } else if (i < 4) b.size(i, if (s in 14..15) .001f else .88f)
                // Dad's alibi
                if (i == 19 && s == 11) { val d = dad.bones; b.with(i, d, B.HAND + 1); b.move(i, 0f, .30f, .20f); b.size(i, 1.3f) }
                if (i == 14 && s >= 22 || i in 11..12 && (s == 2 || s == 11 || s == 23)) b.size(i, 0f) // no glass between Dad and his lines
                if (s in 14..15 && (i < 4 || i in 11..14 || i > 18)) b.size(i, .001f) } }

        // Rice, everywhere
        rice.seen = fly || s == 15 && t > BANG || s == 22; val r = rice.bones; for (i in 0 until GRAINS) { r.reset(i); val r0 = luck(i * 1.3f + s); val r1 = luck(i * 2.7f + 2); val r2 = luck(i * 3.9f + 5)
            if (s == 15) { val u = t - BANG; r.move(i, (r0 - .5f) * 5f * (1 + 3 * u), 1.2f + 14f * u * (.4f + r1) , (r2 - .5f) * 3f); r.size(i, .3f + 4 * u) } else if (s == 22) { r.move(i, -6f + 5f * r0, 7.5f - 11f * (t - 30.8f) - 3 * r1, -3f + 4f * r2); if (i > 9) r.size(i, 0f) }
            else { val c = f.at; r.move(i, c[0] + (r0 - .5f) * 9f, c[1] - 3.2f + 6.4f * ((r1 + 1.6f - q * .16f) % 1f), c[2] + (r2 - .62f) * 7f); r.turnY(i, r0 * 6f + q * .5f); r.turnX(i, r1 * 6f + q * .7f); r.turnZ(i, q * .4f)
                val near = (r.x(i, 0f, 0f, 0f) - f.eye[0]).pow(2) + (r.y(i, 0f, 0f, 0f) - f.eye[1]).pow(2) + (r.z(i, 0f, 0f, 0f) - f.eye[2]).pow(2); if (near < 9f) r.size(i, 0f) } }

        val h = things.bones; for (i in 0..8) { h.reset(i); h.size(i, 0f) }; fun use(i: Int) = h.reset(i)
        if (s == 5) { use(herbs); val u = (t - 10.6f) / .9f; val x = mix(-3.4f, 3.3f, u); h.move(herbs, x, TOP + .34f + .38f * abs(sin(u * 8f)), .95f); h.turnZ(herbs, -x * 2.6f); h.size(herbs, .85f) }
        if (s in 12..13 || s in 14..15) { h.with(sieve, kid.bones, B.HEAD); if (s == 12) h.size(sieve, 0f); h.move(sieve, 0f, .62f, -.05f); h.turnX(sieve, -.16f) }
        if (s == 3) { h.with(phone, teen.bones, B.HAND); h.move(phone, 0f, .34f, .16f); h.turnY(phone, 2.6f); h.turnZ(phone, .15f) }
        if (s in 10..10) { h.with(ladle, gran.bones, B.HAND + 1); h.move(ladle, 0f, .15f, .12f) }; if (s == 15) { h.with(ladle, gran.bones, B.HAND); h.move(ladle, 0f, .15f, .12f) }
        val ajar = if (s == 21) 1f else 0f; use(leaf); h.move(leaf, DX - .98f, 0f, WALL + .02f); h.turnY(leaf, -1.75f * ajar * spring(29.7f, 30.05f, t))
        if (s == 21) { h.with(flower, cat.bones, B.HAND + 1); h.move(flower, 0f, .25f, .16f); h.turnZ(flower, .1f) }
        if (s >= 22) { h.with(bib, cat.bones, B.TIE); for (i in 0..1) { val p = if (i == 0) fork else knife; h.with(p, cat.bones, B.HAND + i); h.move(p, 0f, .18f, .16f) } }

        guests.seen = t > POPS[0]; val n = guests.bones; if (guests.seen) for (k in 0..3) { val o = k * 5; val up = spring(POPS[k], POPS[k] + .17f, t); val x = PLACES[k]; val y = mix(.2f, 3.34f, up); val sq = .16f * jolt(t, POPS[k], .4f) * cos((t - POPS[k]) * 24f); for (j in 0..4) { n.reset(o + j); n.move(o + j, x, y, -3.9f); n.size(o + j, if (t < POPS[k]) 0f else .84f) }
            n.size(o, 1 - sq * .5f, 1 + sq, 1 - sq * .5f); n.move(o + 1, 0f, .1f + .3f * sq, 0f); n.turnZ(o + 1, .12f * sin(t * 6f + k * 2) * ease(0f, .2f, t - POPS[k])); n.size(o + 1, 1 - sq * .4f, 1 + sq, 1 - sq * .4f)
            for (i in 0..1) { n.move(o + 2 + i, (i * 2 - 1) * 1.06f, -.12f + .10f * abs(sin((t - 38.5f) * 12f + i * 1.57f)) * ease(38.6f, 38.7f, t), .62f); n.turnZ(o + 2 + i, (i * 2 - 1) * -.12f) }; n.size(o + 4, 0f) }
    }

    private fun air(f: Frame, t: Float, s: Int) { val q = f.puffs; val g = gold.bones
        fun star(x: Float, y: Float, z: Float, k: Float, a: Float) { if (a <= 0) return; q.add(Puffs.GLOW, x, y, z, .55f * k, 0xFFFFE9A0.toInt(), 3f, .8f * a, soft = .7f); for (i in 0..3) { val r = i * TAU / 4 + .3f; val l = (if (i % 2 == 0) 1.1f else .75f) * k; q.add(Puffs.STREAK, x, y, z, .035f * k, 0xFFFFF6D0.toInt(), 6f, a, 0f, .3f, cos(r) * l * f.right[0] + sin(r) * l * f.up[0], sin(r) * l * 1f, cos(r) * l * f.right[2]) } }
        // Dust in the light, all evening
        if (s != 14) for (i in 0 until 22) { val x = f.at[0] + (luck(i * 5f) - .5f) * 8f + drift(t * .3f, i * 1f) * .5f; val y = f.at[1] - 1f + luck(i * 5f + 1) * 4f + .4f * drift(t * .4f, i + 40f); val z = f.at[2] - 3f + luck(i * 5f + 2) * 5f; q.add(Puffs.GLOW, x, y, z, .025f + .03f * luck(i * 5f + 3), 0xFFFFD28A.toInt(), 2.4f, .3f + .3f * sin(t * 1.5f + i * 9f)) }
        val gx = g.x(0, 0f, 0f, 0f); val gy = g.y(0, 0f, 0f, 0f); val gz = g.z(0, 0f, 0f, 0f)
        // Treasure shines
        if (s == 0 || s == 5) { q.add(Puffs.GLOW, gx, gy + .1f, gz - .5f, 1.5f, GOLD, .9f, .30f, soft = .99f); star(g.x(0, .42f, .12f, .25f), g.y(0, .42f, .16f, .25f), g.z(0, .42f, .12f, .25f) + .15f, .8f, if (s == 0) during(t, 1.72f, 1.82f, .16f) else during(t, 11.2f, 11.25f, .12f)); for (i in 0 until 9) { val u = (t * .5f + i / 9f) % 1f; q.add(Puffs.GLOW, gx + (luck(i + 1f) - .5f) * 1.2f, gy + .2f + 1.1f * u, gz + (luck(i + 5f) - .5f) * .8f, .05f * (1 - u), 0xFFFFDC7A.toInt(), 4f, sin(u * 3.14f)) }
            // It is still warm
            for (i in 0 until 5) { val u = (t * .35f + i / 5f) % 1f; q.add(Puffs.SMOKE, gx + .12f * sin(u * 7f + i), gy + .2f + 1.0f * u, gz - .1f, .10f + .20f * u, 0xFFFFF4E0.toInt(), 1.1f, .20f * sin(u * 3.14f), luck(i + 3f), .95f) } }
        if (flying(s)) { q.add(Puffs.GLOW, gx, gy, gz - .1f, if (s == 20) 2.0f else 1.2f, GOLD, 1.1f, .40f, soft = .99f); if (s == 20) { star(gx + .45f, gy + .30f, gz + .5f, 1f, during(t, 28.5f, 28.75f, .25f)); val sp = slow(t); for (i in 0 until 26) { val a = i * 2.4f; val r = .8f + 1.6f * ((luck(i * 2f) + sp * .5f) % 1f); q.add(Puffs.GLOW, gx + cos(a) * r, gy + sin(a) * r * .7f, gz + .3f * sin(a * 3), .06f, 0xFFFFD25A.toInt(), 4f, .9f * (1 - (r - .8f) / 1.6f)) } }
            // Drops of doogh
            val sp = slow(t); for (i in 0 until 16) { val a = i * 2.4f + s; val r = 1.8f + 2.4f * luck(i + 1f); q.add(Puffs.GLOW, f.at[0] + cos(a) * r, f.at[1] + sin(a) * r * .7f - .3f * sp, f.at[2] - .5f + 1.6f * (luck(i + 7f) - .5f), .05f + .07f * luck(i + 4f), 0xFFFFFFFF.toInt(), 1.1f, .9f, soft = 0f) }
            if (s < 20) for (i in 0 until 16) { val a = i * .9f + s; val r = 2.6f + 1.4f * luck(i + 2f); val d = way(s - 16); q.add(Puffs.STREAK, f.at[0] + cos(d) * cos(a) * r, f.at[1] + sin(a) * r, f.at[2] - sin(d) * cos(a) * r, .025f, 0xFFFFE6C0.toInt(), 2f, .35f, 0f, .3f, -sin(d) * 2.6f, -.8f, -cos(d) * 2.6f) } }
        // Knocks in the dark
        if (s == 14) for (n in 0..3) { val u = t - KNOCKS[n]; if (u in 0f..0.2f) { val x = SPOTS[n]; for (i in 0 until 8) { val a = i * TAU / 8 + n; val r = .3f + 1.0f * rush(0f, .2f, u); q.add(Puffs.STREAK, x + cos(a) * r, 2.3f + .3f * n + sin(a) * r, 1f, .05f, 0xFFFFE08A.toInt(), 4f, 1 - u / .2f, 0f, .3f, cos(a) * .5f, sin(a) * .5f, 0f) } } }
        fun burst(at: Float, x: Float, y: Float, z: Float, k: Float, len: Float, c: Int, n: Int) { val u = t - at; if (u in 0f..len) for (i in 0 until n) { val a = i * TAU / n; val d = (.4f + 2.4f * rush(0f, len, u)) * k; q.add(Puffs.SMOKE, x + cos(a) * d, y + (.2f + luck(i + at)) * u * k, z + sin(a) * d * .6f, (.3f + .6f * u / len) * k, c, 1f, .75f * (1 - u / len), luck(i + at), .3f) } }
        burst(BANG, 0f, TOP + .2f, 0f, 1.1f, .5f, 0xFFFFF0D8.toInt(), 14)
        // Moonlight behind the guest
        if (s == 21) { q.add(Puffs.GLOW, DX, 2.4f, WALL - 1.6f, 2.6f, 0xFFFFE6B0.toInt(), 1.2f, .55f, soft = .99f); for (i in 0 until 14) { val a = i * TAU / 14 + t * .15f; q.add(Puffs.STREAK, DX + cos(a) * .9f, 1.6f + sin(a) * .9f, WALL - .8f, .10f, 0xFFFFE6B0.toInt(), 1.1f, .30f, 0f, .3f, cos(a) * 1.9f, sin(a) * 1.9f, 0f) } }
        // CRUNCH
        val u = t - CRUNCH; if (u in 0f..0.7f) { val b = cat.bones; val x = b.x(B.HEAD, 0f, 0f, 1f); val y = b.y(B.HEAD, 0f, 0f, 1f); val z = b.z(B.HEAD, 0f, 0f, 1f); for (i in 0 until 26) { val a = i * 2.4f; val k = .5f + luck(i + 2f); q.add(Puffs.GLOW, x + cos(a) * 2.0f * u * k, y + sin(a) * 1.8f * u * k - 2.4f * u * u, z + .3f, .055f * (1.2f - u), if (i % 2 == 0) GOLD else 0xFFFFE08A.toInt(), 2f, 1 - u / .7f, soft = 0f) }; if (u < .3f) for (i in 0 until 10) { val a = i * .628f; val r = .8f + 1.0f * rush(0f, .3f, u); q.add(Puffs.STREAK, x + cos(a) * r, y + sin(a) * r * .8f, z, .045f, 0xFFFFE9A0.toInt(), 4.5f, 1 - u / .3f, 0f, .3f, cos(a) * .5f, sin(a) * .4f, 0f) } }
        for (k in POPS.indices) { val w = t - POPS[k]; if (w in 0f..0.25f) for (i in 0 until 7) { val a = .2f + i * .46f; val r = .8f + .7f * rush(0f, .25f, w); q.add(Puffs.STREAK, PLACES[k] + cos(a) * r, 4.0f + sin(a) * r, -3.6f, .035f, 0xFFFFE9A0.toInt(), 4f, 1 - w / .25f, 0f, .3f, cos(a) * .35f, sin(a) * .35f, 0f) } }
        // The little one's tear, held back with all her might
        if (s == 26 && t < 38.7f) { val b = kid.bones; for (i in 0..1) q.add(Puffs.GLOW, b.x(B.HEAD, (i * 2 - 1) * .47f, .34f, .86f), b.y(B.HEAD, 0f, .30f - .05f * sin(t * 5f), .86f), b.z(B.HEAD, 0f, .3f, .90f) + .03f, .055f * ease(36.2f, 36.8f, t), 0xFFBFE8FF.toInt(), 1.8f, .95f, soft = 0f) }
    }
}
