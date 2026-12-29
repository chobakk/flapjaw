package com.flapjaw.game.stage

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/**
 * "The Terror of Fog Lane": a horned shadow as tall as a house frightens the lamplighter. It belongs to something the size of a boot, whose mother has come to fetch him for dinner. She is as tall as a house.
 * The lane runs along z: the camera stands at its near end, a house closes it at z = [WALL], and the lamplighter's lantern on the ground throws the shadow on that house for real.
 */
class FogLane : Play(*CUES) {
    companion object {
        /** The lamplighter, the terror, his mother. */
        val CUES = arrayOf(intArrayOf(2750, 4650, 8800, 10250, 14000, 15800, 28950, 29850), intArrayOf(6000, 8450, 10550, 13450, 16100, 17850, 25450, 26750), intArrayOf(21000, 22900, 23300, 25100, 26950, 28350)); const val LENGTH = 30_000
        private const val MAN = 0; private const val TERROR = 1; private const val MUM = 2
        private const val LIT = 2.05f; private const val CLANG = 4.85f; private const val EYES = 20.52f; private const val WAKE = 22.45f; private const val HAT = 25.35f; private const val HORNS = 25.78f; private const val WHUMP = 28.52f; private const val PEEK = 28.86f
        private val STEPS = floatArrayOf(18.25f, 18.95f, 19.6f, 20.2f)
        /** Lamp posts: x, z, and when each goes out. The first is the one he lights. */
        private val POSTS = floatArrayOf(-3.3f, 1.9f, 20.24f, 3.5f, -1.6f, 19.64f, -3.5f, -4.9f, 19.0f, 3.5f, -8.0f, 18.3f)
        private const val WALL = -10.4f; private const val TALL = 5f; private const val SMALL = .34f; private const val BIG = 5.5f
        /** The lantern once it lies on the ground: the light behind the shadow. */
        private const val LX = .25f; private const val LY = .42f; private const val LZ = 5.7f
        private val DIM = intArrayOf(P.SKIN, P.PALE, P.MOUTH, P.TONGUE, P.NOSE, P.INK, P.GEAR, P.TRIM, P.SUIT, P.COLLAR)
        private const val FUR = 0xFF9A62E8.toInt(); private const val HORN = 0xFFFFE2B0.toInt(); private const val WARM = 0xFFFFB45A.toInt(); private const val NIGHT = 0xFF6F9BFF.toInt(); private const val MIST = 0xFF3F64A8.toInt(); private const val IRON = 0xFF1E2438.toInt()
    }
    private val man = Actor(0xFFFF8E62.toInt(), 0, 0).apply { paints.paint(P.SUIT, 0xFF27407A.toInt(), .75f, 0xFFF3E6C8.toInt(), Pattern.STRIPES, felt = .9f, bump = .2f).paint(P.COLLAR, 0xFFF2B632.toInt(), .7f, 0xFFE8402A.toInt(), Pattern.KNIT, felt = .9f, bump = .2f) }
    private val terror = Actor(FUR, 2, 2).apply { scale = SMALL; fur(paints, 0xFFFFC53A.toInt()); paints.paint(P.GEAR, 0xFFFF8A2E.toInt(), .35f, bump = .10f) }
    private val mum = Actor(FUR, 3, 5).apply { scale = BIG; fur(paints, 0xFFFFC53A.toInt()); paints.paint(P.SUIT, 0xFFFF7FA8.toInt(), .8f, 0xFFFFF3E0.toInt(), Pattern.DOTS, felt = .9f, bump = .2f).paint(P.TRIM, 0xFF38E0D0.toInt(), .3f, bump = .04f) }
    init { cast.add(man); cast.add(terror); cast.add(mum) }
    override val cuts = floatArrayOf(2.6f, 5.4f, 8.6f, 10.4f, 13.75f, 16f, 18f, 20.95f, 23.05f, 25.2f, 26.8f, 28.4f)
    private fun fur(p: FloatArray, iris: Int) { p.paint(P.SKIN, FUR, .8f, felt = 1f, bump = .30f).paint(P.SUIT, FUR, .8f, felt = 1f, bump = .30f).paint(P.COLLAR, FUR, .8f, felt = 1f, bump = .3f).paint(P.PALE, FUR, .8f, felt = 1f, bump = .3f).paint(P.GEAR, HORN, .35f, bump = .10f).paint(P.TOOTH, 0xFFFFF6E0.toInt(), .2f, bump = .02f).paint(P.NOSE, 0xFFFF6A9A.toInt(), .2f, bump = .02f).paint(P.INK, 0xFF4A2590.toInt(), .8f, felt = 1f, bump = .3f).paint(P.SHOE, FUR, .8f, felt = 1f, bump = .3f)
        for (k in 0..2) p[P.EYE * 12 + 4 + k] = light(iris, 16 - k * 8) }

    // ---- the set ----
    private lateinit var small: Mesh; private lateinit var large: Mesh
    private lateinit var lane: Prop; private lateinit var ground: Prop; private lateinit var posts: Prop; private lateinit var lantern: Prop; private lateinit var pole: Prop; private lateinit var hats: Prop; private lateinit var mitt: Prop; private lateinit var moon: Prop
    override fun body(i: Int) = when (i) { TERROR -> small; MUM -> large; else -> null }
    override fun crown(i: Int) = if (i == MUM) 1.5f else if (i == TERROR) 2.1f else 1.9f
    override fun grain(i: Int) = if (i == MUM) 2.6f else 1f

    /** A cone that points along (nx, ny, nz). */
    private fun Clay.cone(bone: Int, paint: Int, x: Float, y: Float, z: Float, nx: Float, ny: Float, nz: Float, r: Float, len: Float, nu: Int = 6) { val l = kotlin.math.sqrt(nx * nx + ny * ny + nz * nz)
        set(x, y, z, rx = asin(nz / l), rz = atan2(-nx, ny)); lathe(bone, paint, floatArrayOf(r * .8f, -len * .2f, r, 0f, r * .62f, len * .5f, 0f, len), nu = nu, soft = 2) }
    /** Tufts all over but for the face, horns' places left out; spikes down the back. */
    private fun Clay.shaggy(f: Face, n: Int, len: Float) {
        for (k in 0 until n) { val a = k * 2.39996f; val y = mix(-f.chin * .85f, f.top * .93f, (k + .5f) / n); if (y in -.22f..0.24f) continue; val q = f.wide(y); val x = f.w * q * sin(a); val z = f.d * q * cos(a); if (z > f.d * .12f && y > -.3f && y < f.top * .80f) continue
            cone(if (y > 0) B.HEAD else B.JAW, P.SKIN, x * .97f, y, z * .97f, x / f.w, y / f.top * .8f - .35f, z / f.d, .11f, len * (.8f + .5f * luck(k + .5f))) }
        for (k in 0 until n / 2) { val a = k * 2.39996f; val y = mix(.22f, 1.0f, (k + .5f) / (n / 2)); val r = .72f * mix(1f, .62f, ease(.55f, 1f, y)); cone(B.BODY, P.SUIT, r * sin(a), y, r * .84f * cos(a), sin(a), -.9f, cos(a), .10f, len * .8f) }
        for (k in 0..4) { val a = .25f + k * .42f; cone(B.HEAD, P.GEAR, 0f, f.top * cos(a) * .97f, -f.d * sin(a) * .97f, 0f, cos(a), -sin(a), .10f, .26f, 8) } }
    private fun Clay.fangs(f: Face, x: Float, len: Float) { for (s in intArrayOf(-1, 1)) cone(B.HEAD, P.TOOTH, s * x, f.smile * ((x / f.w).pow(2) - .28f) + .03f, f.front(x, 0f) - .07f, 0f, -1f, .06f, .065f, len, 8)
        for (i in 0..1) for (k in -1..1) cone(B.HAND + i, P.TOOTH, k * .125f, .43f - abs(k) * .03f, .03f, k * .2f, 1f, .15f, .038f, .13f, 6) }

    override fun model(): List<Prop> {
        small = Mesh(Puppets.own(2) { val f = Puppets.FACES[2]; shaggy(f, 90, .24f); fangs(f, .42f, .20f)
            for (i in 0..1) { val s = i * 2 - 1f; set(); tube(B.GEAR + i, P.GEAR, floatArrayOf(0f, -.10f, 0f, s * .12f, .20f, 0f, s * .16f, .42f, .03f, s * .04f, .62f, .08f), 12, 18) { t -> .125f * (1 - t * .86f) } }
            set(); tube(B.BODY, P.SUIT, floatArrayOf(0f, .40f, -.45f, 0f, .48f, -.95f, 0f, .95f, -1.28f, 0f, 1.45f, -1.15f), 10, 18) { t -> .11f * (1 - t * .5f) }; for (k in 0..8) { val a = k * .7f; cone(B.BODY, P.INK, 0f, 1.45f, -1.15f, .5f * cos(a), 1f, .5f * sin(a), .07f, .30f) } })
        large = Mesh(Puppets.own(3, 2) { val f = Puppets.FACES[3]; shaggy(f, 150, .20f); fangs(f, .40f, .17f)
            for (s in intArrayOf(-1, 1)) { set(); tube(B.HEAD, P.GEAR, floatArrayOf(s * .58f, .72f, -.05f, s * .98f, 1.05f, -.05f, s * 1.18f, 1.45f, .02f, s * 1.02f, 1.86f, .12f), 16, 26) { t -> .19f * (1 - t * .88f) + .008f * sin(t * 60f) } }
            // She was just doing her hair
            for (k in -1..1) { val a = k * .68f; set(sin(a) * .74f, cos(a) * f.top + .07f, .22f, rz = TAU / 4 - a, sx = 1.2f, sy = .9f); val line = FloatArray(28); for (i in 0..13) { line[i * 2] = if (i == 0 || i == 13) 0f else .165f + .022f * (i % 2); line[i * 2 + 1] = -.20f + .40f * i / 13 }; lathe(B.HEAD, P.TRIM, line, nu = 18, soft = 2)
                set(sin(a) * .74f, cos(a) * f.top + .07f, .22f, rz = TAU / 4 - a); lathe(B.HEAD, P.INK, floatArrayOf(0f, -.07f, .19f, -.07f, .225f, -.05f, .225f, .05f, .19f, .07f, 0f, .07f), nu = 20, soft = 2) }
            for (k in 0..12) { val a = (k - 6) * .30f; set(sin(a) * .56f, 1.20f - .10f * cos(a), cos(a) * .46f); ball(B.TIE, P.TOOTH, .075f, nu = 12, nv = 8) } })
        lane = Prop(street(), 1, paints(14).paint(0, 0xFFF2E8D2.toInt(), .85f, pattern = Lens.PLASTER, bump = .25f).paint(1, 0xFFB98A86.toInt(), .85f, pattern = Lens.PLASTER, bump = .25f).paint(2, 0xFF86A5A8.toInt(), .85f, pattern = Lens.PLASTER, bump = .25f).paint(3, 0xFF4A3140.toInt(), .7f, bump = .25f).paint(4, 0xFF38466E.toInt(), .6f, bump = .2f).paint(5, 0xFF565A7A.toInt(), .6f, bump = .2f).paint(6, 0xFF6B6F86.toInt(), .8f, bump = .3f)
            .paint(7, 0xFF16203A.toInt(), .06f, bump = .01f).paint(8, 0xFFFFA63C.toInt(), .3f, bump = .02f).paint(9, 0xFFFFA63C.toInt(), .1f, bump = .02f).paint(10, 0xFFFFB950.toInt(), .1f, bump = .02f).paint(11, 0xFFFF9A34.toInt(), .1f, bump = .02f).paint(12, 0xFFB8323A.toInt(), .5f, bump = .1f).paint(13, 0xFFF0B24A.toInt(), .3f, metal = 1f), grain = 1.4f)
        ground = Prop(Clay().apply { sheet(0, 0, 24, 36, round = false) { u, v, o -> o[0] = (u - .5f) * 40f; o[2] = 16f - 44f * v; o[1] = 0f } }.fire(), 1, paints(1).paint(0, 0xFF5E6788.toInt(), .5f, pattern = Lens.COBBLES, bump = .14f), shades = false)
        posts = Prop(Clay().apply { for (i in 0..3) { set()
            lathe(i, 0, floatArrayOf(0f, 0f, .34f, 0f, .34f, .16f, .22f, .30f, .16f, .75f, .20f, .82f, .10f, .95f, .075f, 2.6f, .085f, TALL - .62f, .20f, TALL - .55f, .26f, TALL - .46f, 0f, TALL - .45f), nu = 16, soft = 3)
            lathe(i, 1 + i, floatArrayOf(0f, TALL - .46f, .21f, TALL - .45f, .33f, TALL + .28f, 0f, TALL + .30f), nu = 20, soft = 3)
            for (k in 0..3) { val a = (k + .5f) * TAU / 4; tube(i, 0, floatArrayOf(cos(a) * .24f, TALL - .46f, sin(a) * .24f, cos(a) * .36f, TALL + .30f, sin(a) * .36f), 6, 8) { .032f } }
            lathe(i, 0, floatArrayOf(.0f, TALL + .26f, .46f, TALL + .27f, .44f, TALL + .34f, .20f, TALL + .58f, .08f, TALL + .66f, .09f, TALL + .74f, .03f, TALL + .90f, 0f, TALL + .92f), nu = 20, soft = 3)
            tube(i, 0, floatArrayOf(-.5f, TALL - .95f, 0f, 0f, TALL - .90f, 0f, .5f, TALL - .95f, 0f), 7, 10) { .04f } } }.fire(), 4, paints(5).paint(0, IRON, .35f, metal = .4f, bump = .1f).also { p -> for (i in 1..4) p.paint(i, 0xFFFFC46A.toInt(), .1f, bump = 0f) })
        // Its handle is at 0, it hangs from there
        lantern = Prop(Clay().apply { set(0f, -.13f, 0f); sheet(0, 0, 22, 8) { u, v, o -> val a = u * TAU; val b = v * TAU; val q = .13f + .02f * cos(b); o[0] = q * cos(a); o[1] = q * sin(a); o[2] = .02f * sin(b) }
            set(0f, -.86f, 0f); lathe(0, 0, floatArrayOf(0f, .0f, .25f, .0f, .27f, .05f, .22f, .10f, 0f, .10f), nu = 20, soft = 3); lathe(0, 1, floatArrayOf(0f, .09f, .17f, .09f, .22f, .26f, .16f, .45f, 0f, .46f), nu = 20, soft = 3); lathe(0, 0, floatArrayOf(0f, .43f, .23f, .44f, .22f, .49f, .10f, .58f, .06f, .64f, 0f, .65f), nu = 20, soft = 3)
            for (k in 0..3) { val a = k * TAU / 4; tube(0, 0, floatArrayOf(cos(a) * .22f, .06f, sin(a) * .22f, cos(a) * .27f, .26f, sin(a) * .27f, cos(a) * .20f, .46f, sin(a) * .20f), 6, 10) { .018f } } }.fire(), 1, paints(2).paint(0, 0xFFC98A3A.toInt(), .3f, metal = 1f, bump = .06f).paint(1, 0xFFFFC46A.toInt(), .1f, bump = 0f, glow = 2.6f), shades = false)
        pole = Prop(Clay().apply { set(); lathe(0, 0, floatArrayOf(0f, 0f, .05f, .01f, .045f, .9f, 0f, .92f), nu = 10, soft = 2); set(0f, .93f, 0f); lathe(0, 1, floatArrayOf(.05f, -.03f, .075f, 0f, .05f, .04f, 0f, .045f), nu = 12, soft = 3) }.fire(), 1, paints(2).paint(0, 0xFF8A5A34.toInt(), .5f, bump = .1f).paint(1, 0xFFF0B24A.toInt(), .3f, metal = 1f))
        // Knitted by her: 0 the small one, 1 the big one. Its rim is at 0
        hats = Prop(Clay().apply { for (b in 0..1) { set(); lathe(b, 0, floatArrayOf(.80f, .10f, .99f, .0f, 1.0f, .3f, .90f, .72f, .58f, 1.05f, .16f, 1.20f, 0f, 1.21f), nu = 44, soft = 5); sheet(b, 2, 28, 6, round = false) { u, v, o -> val a = u * TAU; val q = .94f * cos(v * 1.57f); o[0] = q * cos(a); o[1] = .08f + 1.0f * sin(v * 1.57f); o[2] = q * sin(a) }
            set(0f, .06f, 0f); sheet(b, 1, 56, 10) { u, v, o -> val a = u * TAU; val c = v * TAU; val rib = .012f * sin(a * 28); val q = 1.0f + (.11f + rib) * cos(c); o[0] = q * cos(a); o[1] = (.15f + rib) * sin(c); o[2] = q * sin(a) }
            for (k in 0 until 90) { val y = 1 - 2 * (k + .5f) / 90; val q = kotlin.math.sqrt(1 - y * y); val a = k * 2.4f; cone(b, 1, cos(a) * q * .14f, 1.36f + y * .14f, sin(a) * q * .14f, cos(a) * q, y, sin(a) * q, .055f, .17f, 5) } } }.fire(), 2,
            paints(3).paint(0, 0xFFE8402A.toInt(), .8f, 0xFFFFF0DC.toInt(), Pattern.KNIT, felt = .9f, bump = .2f).paint(1, 0xFFFFD04A.toInt(), .8f, felt = 1f, bump = .3f).paint(2, 0xFF3A1420.toInt(), 1f))
        // Her hand, coming down from above with a finger out
        mitt = Prop(Clay().apply { set(0f, 2.5f, 0f); ball(0, 0, 1.25f, 1.35f, .85f, 30, 20, 2.3f); set(0f, 3.2f, 0f); lathe(0, 1, floatArrayOf(1.05f, 0f, 1.30f, .25f, 1.18f, .6f, 1.25f, 5f, 1.4f, 12f), nu = 28, soft = 4)
            set(-.35f, .95f, .1f); ball(0, 0, .50f, 1.05f, .52f, 22, 16); for (k in 0..1) { set(.42f + k * .55f, 1.75f + k * .2f, .45f, rx = .9f); ball(0, 0, .50f, .85f, .48f, 20, 14) }; set(-1.25f, 2.1f, .35f, rz = .5f); ball(0, 0, .42f, .85f, .45f, 20, 14); cone(0, 2, -.35f, .22f, .42f, 0f, -1f, .5f, .20f, .55f, 10) }.fire(), 1,
            paints(3).paint(0, FUR, .8f, felt = 1f, bump = .3f).paint(1, 0xFFFF7FA8.toInt(), .8f, 0xFFFFF3E0.toInt(), Pattern.DOTS, felt = .9f, bump = .2f).paint(2, HORN, .3f), grain = 2.6f)
        moon = Prop(Clay().apply { ball(0, 0, 1f, nu = 48, nv = 30) }.fire(), 1, paints(1).paint(0, 0xFFFFF0CC.toInt(), 1f, pattern = Lens.MOON, glow = 1.55f), shades = false)
        return listOf(lane, ground, posts, lantern, pole, hats, mitt, moon)
    }

    private fun street(): Solid = Clay().apply {
        house(-7.5f, 8.6f, 1, 2.8f, 2.7f, 8.4f, 0, 5, .35f, false, 1); house(-7.6f, 3.0f, 1, 2.6f, 2.7f, 7.2f, 2, 4, -.30f, true, 2); house(-7.4f, -2.4f, 1, 2.6f, 2.7f, 9.2f, 1, 5, .40f, false, 3); house(-7.6f, -7.7f, 1, 2.5f, 2.7f, 7.6f, 0, 4, .20f, false, 4)
        house(7.7f, 8.4f, -1, 2.8f, 2.7f, 7.8f, 1, 4, .30f, false, 5); house(7.6f, 2.9f, -1, 2.6f, 2.7f, 9.0f, 0, 5, .42f, false, 6); house(7.5f, -2.5f, -1, 2.6f, 2.7f, 7.0f, 2, 4, -.25f, true, 7); house(7.7f, -7.8f, -1, 2.5f, 2.7f, 8.6f, 1, 5, .35f, false, 8)
        house(0f, WALL - 2.6f, 0, 6.3f, 2.6f, 7.9f, 0, 4, .0f, true, 9)
    }.fire()

    /** A crooked house: middle, which way it faces (1 to +x, -1 to -x, 0 to +z), half width, half depth, height of the walls, paints, how far it leans over the lane, ridge along the front. */
    private fun Clay.house(x: Float, z: Float, side: Int, w: Float, d: Float, h: Float, wall: Int, roof: Int, lean: Float, along: Boolean, seed: Int) {
        val c = if (side == 0) 1f else 0f; val s = side.toFloat(); val end = side == 0; var n = seed * 31f; fun rnd() = luck(++n)
        warp = { o -> val t = o[1] / h; val a = o[0] + .10f * sin(t * 3f + seed) * t; val b = o[2] + lean * t * t; o[0] = x + a * c + b * s; o[2] = z - a * s + b * c }
        val jut = if (end) 0f else .16f; val h1 = 3.3f
        set(0f, h / 2, 0f); box(0, wall, w, h / 2, d, .10f); if (!end) { set(0f, (h1 + h) / 2, jut); box(0, wall, w * 1.02f, (h - h1) / 2, d, .10f) }
        fun wood(x: Float, y: Float, z: Float, hx: Float, hy: Float, hz: Float, rz: Float = 0f, paint: Int = 3) { set(x, y, z, rz = rz); box(0, paint, hx, hy, hz, min(.04f, min(hx, min(hy, hz)) * .8f), 1) }
        // Beams
        val f = d + jut; if (!end) { wood(0f, h1, jut, w * 1.05f, .15f, d + .06f); for (k in -1..1) wood(k * w * .97f, (h1 + h) / 2, f, .11f, (h - h1) / 2, .07f); wood(0f, h1 + 1.0f, f, w, .08f, .06f); for (q in intArrayOf(-1, 1)) wood(q * w * .5f, h1 + .52f, f - .01f, w * .46f, .07f, .06f, q * .33f); wood(0f, h - .1f, f, w, .12f, .08f) } else { for (q in intArrayOf(-1, 1)) wood(q * w * .985f, h / 2, d, .16f, h / 2, .08f); wood(0f, h - .15f, d, w, .16f, .10f) }
        wood(0f, .2f, 0f, w * 1.03f, .24f, d + .08f, paint = 6)
        // Windows, doors
        fun window(x: Float, y: Float, hw: Float, hh: Float, front: Float) { val lit = rnd(); val p = if (lit < .22f && !end) 8 else 9 + (rnd() * 2.99f).toInt(); wood(x, y, front, hw + .10f, hh + .10f, .07f); wood(x, y, front + .05f, hw, hh, .05f, paint = p); wood(x, y, front + .10f, .035f, hh, .03f); wood(x, y + hh * .15f, front + .10f, hw, .035f, .03f); wood(x, y - hh - .14f, front + .10f, hw + .18f, .06f, .14f)
            if (rnd() < .75f) for (q in intArrayOf(-1, 1)) { val b = .12f + .25f * rnd(); set(x + q * (hw + .12f + hw * .48f), y, front + .10f, ry = -q * b); box(0, 12, hw * .48f, hh + .04f, .035f, .03f, 1) } }
        if (end) { for (q in intArrayOf(-1, 1)) { window(q * 5.0f, 5.9f, .50f, .70f, d); window(q * 5.0f, 2.4f, .50f, .70f, d) } } else { val many = if (w > 2.55f) 2 else 2; for (k in 0 until many) window((k - .5f) * w * 1.0f, h1 + 2.15f, .42f, .62f, f); if (h > 8f) window(0f, h - 1.05f + .35f, .36f, .42f, f)
            val q = if (seed % 2 == 0) 1 else -1; window(-q * w * .45f, 1.95f, .55f, .60f, d); wood(q * w * .48f, 1.25f, d, .62f, 1.25f, .07f); wood(q * w * .48f, 1.2f, d + .05f, .50f, 1.12f, .06f, paint = 12); set(q * w * .48f - .34f, 1.2f, d + .14f); ball(0, 13, .06f, nu = 10, nv = 6); wood(q * w * .48f, .12f, d + .35f, .75f, .13f, .35f, paint = 6) }
        // The roof: two slopes in rows of tiles, with a tired back
        val rw = (if (along) d else w) + .45f; val rl = (if (along) w else d) + .5f; val up = if (end) 1.9f else rw * 1.05f
        if (!along) { set(); sheet(0, wall, 8, 5, round = false) { u, v, o -> o[0] = (u - .5f) * 2 * w * (1 - v) * 1.02f; o[1] = h - .05f + v * up * .92f; o[2] = f } }
        else for (q in intArrayOf(-1, 1)) { set(ry = q * TAU / 4); sheet(0, wall, 6, 4, round = false) { u, v, o -> o[0] = (u - .5f) * 2 * d * (1 - v); o[1] = h - .05f + v * up * .92f; o[2] = w } }
        set(z = if (along) jut else jut, ry = if (along) TAU / 4 else 0f); val rows = if (end) 5 else 7
        sheet(0, roof, 80, if (end) 56 else 26) { u, v, o -> val top = u < .5f; val m = if (top) u * 4 - 1 else 3 - u * 4; val cap = v == 0f || v == 1f; val a = abs(m); val y = h - .28f + (up + .28f) * (1 - a); val saw = (a * rows) % 1f; val tile = .10f * saw + .035f * sin(v * rl * 22f + (a * rows).toInt() * 3.1f)
            o[0] = m * rw; o[1] = y + (if (cap) .02f else if (top) .16f + tile else -.10f) - .22f * sin(v * 3.14f); o[2] = (v - .5f) * 2 * rl }
        set(); val cx = w * .45f; wood(cx, h + up * .75f, -d * .2f, .34f, .95f, .34f, paint = 6); wood(cx, h + up * .75f + .95f, -d * .2f, .42f, .10f, .42f, paint = 6); for (q in intArrayOf(-1, 1)) { set(cx + q * .15f, h + up * .75f + 1.0f, -d * .2f); lathe(0, 5, floatArrayOf(0f, 0f, .12f, 0f, .10f, .40f, .13f, .44f, 0f, .45f), nu = 12, soft = 2) }
        warp = null
    }

    // ---- acting ----
    private fun thuds(t: Float, len: Float): Float { var s = 0f; for (h in STEPS) s += jolt(t, h, len); return s }
    /** The terror comes up to the lantern, so that its shadow grows; for the second speech it comes closer still. */
    private fun near(t: Float) = mix(3.1f, 3.72f, rush(5.45f, 6.2f, t)) + .18f * ease(10.4f, 11.2f, t) - .25f * ease(8.5f, 9f, t) * (1 - ease(9.8f, 10.4f, t))

    override fun act(i: Int, a: Actor, t: Float) { when (i) { MAN -> lamplighter(a, t); TERROR -> terror(a, t); else -> mother(a, t) } }

    private fun lamplighter(a: Actor, t: Float) {
        a.tipX = 0f; a.tipZ = 0f; a.here.jump(1f)
        when {
            t < 2.6f -> { a.turned = -.25f; a.walk(t, -.5f, 1.3f, 1.8f, 4.2f, -1.3f, 2.5f, step = .85f); val up = ease(1.25f, LIT - .1f, t); a.watch(-3.3f, 4.8f, 1.9f, .3f + .7f * up); a.arm(0, 1.0f, mix(1.25f, 2.05f, up), .45f, .4f); a.arm(1, 1.0f, .95f, .55f, 2.8f); a.face(.08f, .1f, .95f, .4f) }
            t < 5.4f -> { a.stand(-1.35f, 0f, 3.2f, .12f); val say = during(t, 2.8f, 4.6f, .2f); val shock = ease(4.76f, 4.84f, t); a.watch(5f * sin(t * 2.3f), 2.4f, 12f); a.face(.05f, .25f, .85f, .75f); a.arm(0, .85f, 1.05f, .60f, .5f); a.arm(1, 1.12f, 1.35f, .75f, 2.8f)
                a.squash.to = .03f * sin(t * 6f); a.roll.to += .09f * sin(t * 3.1f) * say; a.bow.to = -.05f * say; if (sin(t * 2.3f) < -.5f) a.gazeX.to = -.9f
                if (shock > 0) { a.face(.16f, .45f, 1.1f, 0f, shock); a.watch(1.5f, 2f, 9f, shock); a.arm(0, .75f, 1.75f, .5f, .3f, 0f, shock); a.arm(1, .95f, 1.75f, .5f, .3f, 0f, shock); a.shiver(t, shock); a.squash.to = .10f * jolt(t, 4.8f, .4f) } }
            t < 8.6f -> { a.stand(-2.7f, 0f, -4.8f, 2.5f); a.arm(0, .95f, 1.7f, .4f, .4f); a.arm(1, .95f, 1.7f, .4f, .4f); a.nod.to = -.35f; a.bow.to = -.12f; a.shiver(t, 1.2f) }
            t < 10.4f -> { a.stand(-1.45f, -.32f, -2.2f, .25f); a.shiver(t, 1.1f); a.face(.14f, .5f, 1.05f, 0f); val beg = sin(t * 13f) * .08f; a.arm(0, .10f, .72f + beg, 1.02f, -.1f); a.arm(1, .10f, .72f + beg, 1.02f, -.1f); a.watch(1.2f, 4.6f, 4f); a.gazeX.to = if (t > 9.6f) 1f else .5f; a.bow.to = .06f }
            t < 13.75f -> { a.stand(-1.9f, 0f, -2.6f, .15f); val look = ease(12.75f, 13.0f, t); a.shiver(t, 1f - look); a.arm(0, .24f, 1.95f, .95f, -.2f); a.arm(1, .24f, 1.95f, .95f, -.2f); a.face(.12f, .5f, .3f, 0f)
                if (look > 0) { a.arm(0, .75f, 1.15f, .7f, .9f, 0f, look); a.arm(1, .75f, 1.15f, .7f, .9f, 0f, look); a.watch(.3f, .6f, 4.3f, look); a.face(.10f, 0f, .95f, .2f, look); a.roll.to = .22f * look } }
            t < 18f -> { a.stand(-.62f, 0f, 2.8f, .22f); val coo = during(t, 14f, 15.8f, .2f); hold(a); a.watch(.75f, 2.35f, 4.0f); a.face(.13f, .30f, .92f, 1f); a.roll.to = .17f * sin(t * 2.6f) * coo + .06f; a.squash.to = .04f * sin(t * 8f) * coo; a.arm(0, .55f, 1.35f, .95f, .1f)
                val poke = ease(15.0f, 15.2f, t) * (1 - ease(15.75f, 15.95f, t)); if (poke > 0) a.arm(0, -.50f, 1.50f + .06f * sin(t * 26f), 1.22f, -1.35f, 0f, poke)
                if (t > 16f) { a.lean.to = -.05f * during(t, 16.2f, 17.7f); a.face(.15f, .15f, 1f, 1f); a.arm(0, .30f, 1.42f, .95f, -.3f) } }
            t < 20.95f -> { a.stand(-.62f, 0f, 2.8f, .08f); hold(a); val scared = ease(18.95f, 19.1f, t); a.squash.to = -.10f * thuds(t, .2f); a.watch(0f, 2.2f, 12f); a.face(.10f, .2f, 1f, .3f * (1 - scared)); a.arm(0, .55f, 1.35f, .95f, .1f); if (t > 18.3f) a.gazeX.to = if (t < 18.7f) -.8f else if (t < 19f) .8f else 0f
                if (scared > 0) { a.face(.16f, .5f, 1.1f, 0f, scared); a.shiver(t, scared); a.arm(0, .02f, 1.55f, 1.12f, -1.0f, 0f, scared) }; val back = ease(20.4f, 20.9f, t); a.yaw.to = .9f * back; a.gazeX.to = mix(a.gazeX.to, 1f, back); a.gazeY.to = .8f * back; a.twist.to = .3f * back }
            t < 25.2f -> { a.stand(.5f, 0f, -2.6f, 2.9f); a.arm(0, .95f, 1.7f, .4f, .4f); a.arm(1, .95f, 1.7f, .4f, .4f); a.nod.to = -.45f; a.shiver(t, 1f); a.lean.to = 0f }
            t < 28.4f -> { a.stand(-.62f, 0f, 2.8f, .18f); hold(a); val laugh = ease(25.7f, 26f, t); a.watch(.75f, 2.4f, 4f, .8f); a.face(.12f, .3f, 1f, .2f); a.arm(0, .55f, 1.35f, .95f, .1f)
                if (laugh > 0) { a.face(.10f, .25f, .75f, 1f, laugh); a.arm(0, .12f, 1.62f, 1.12f, -.9f, 0f, laugh); a.squash.to = .05f * sin(t * 30f) * laugh; a.nod.to += .08f * laugh } }
            else -> { a.stand(-.55f, 0f, 2.8f, .05f); val hit = jolt(t, WHUMP, .35f); val up = ease(PEEK, PEEK + .16f, t); a.squash.to = -.34f * hit; a.watch(0f, 5f, 10f); a.arm(0, .9f, .8f, .5f, 1.4f); a.arm(1, .9f, .8f, .5f, 1.4f); a.face(.16f, .5f, 1.05f, .1f); if (t < WHUMP) { a.watch(0f, 9f, 4.5f); for (i in 0..1) a.lid[i].to = 1.1f } else { a.arm(0, 1.02f, 2.05f, .62f, .1f, 0f, up); a.arm(1, 1.02f, 2.05f, .62f, .1f, 0f, up); a.watch(0f, 3.4f, 9f, up); a.face(.08f, .35f, .95f, .9f, up); a.squash.to -= .05f * (1 - up) } }
        }
        a.speak(jaws[MAN], heat[MAN])
    }
    private fun hold(a: Actor) = a.arm(1, .98f, 1.22f, 1.05f, 1.45f, .9f)

    private fun terror(a: Actor, t: Float) {
        val j = jaws[TERROR]; a.here.jump(if (t < 5.4f) 0f else 1f); a.on = null; a.tipX = 0f; a.tipZ = 0f; a.droop.to = 0f; a.gait = 0f
        fun claws(k: Float) { val s = sin(t * 7f); if (t < 12.3f) { a.arm(0, .30f, 3.0f + .16f * s, 1.30f, .2f, 1.5f + .3f * s, k); a.arm(1, .30f, .62f - .10f * s, 1.42f, .2f, 1.1f - .25f * s, k); return }
            a.arm(0, .34f, .70f + .22f * s, 1.62f, .1f, .55f + .3f * s, k); a.arm(1, .34f, .92f - .22f * s, 1.55f, .1f, .55f - .3f * s, k) }
        when {
            t < 13.75f -> { // Only its shadow is in the picture until the camera comes back
                val seen = ease(12.3f, 12.9f, t); a.stand(LX - .05f * (1 - seen), .10f * abs(sin(t * 5.2f)) * during(t, 6.1f, 8.4f), near(t), mix(-1.62f, -.62f, seen)); claws(1f); a.watch(-6f, 1.4f, 5f, 1 - seen); a.face(.02f, -.45f, .8f, 0f); a.bow.to = -.12f + .06f * sin(t * 3.4f); a.nod.to = -.10f - .30f * j * (1 - seen)
                if (t > 10.4f) { val eat = during(t, 11.0f, 12.2f, .3f); a.arm(0, .3f + .5f * abs(sin(t * 5f)), 1.55f, 1.25f, -.1f, 0f, eat); a.arm(1, .3f + .5f * abs(sin(t * 5f)), 1.55f, 1.25f, -.1f, 0f, eat) }
                if (seen > 0) { a.watch(-1.2f, 1.2f, 8f, seen); a.floor.x += .05f * abs(sin(t * 11f)); a.lean.to = .10f * sin(t * 9f) * seen; val tummy = during(t, 12.9f, 13.5f, .15f); a.arm(0, .28f, .95f + .10f * sin(t * 14f), .85f, -.9f, 0f, tummy) } }
            t < 20.95f -> { a.on = palm; a.onBone = 0; a.stand(0f, 0f, 0f, -.55f); a.watch(-2.2f, .6f, 1.4f); claws(.9f); a.face(-.16f, -.45f, .66f, 0f); a.droop.to = .3f
                val tickle = during(t, 15.15f, 15.85f, .1f); if (tickle > 0) { a.shut(tickle); a.face(.1f, .1f, 1f, 1f, tickle); a.jaw.to = max(a.jaw.to, .55f * tickle); a.roll.to = .25f * sin(t * 20f) * tickle; a.arm(0, .3f, .8f, .8f, -.8f, 0f, tickle); a.arm(1, .3f, .8f, .8f, -.8f, 0f, tickle) }
                val rage = during(t, 16.1f, 17.85f, .12f); if (rage > 0) { a.turned = -.30f; a.floor.x += .22f * abs(sin((t - 16.1f) * 11f)) * rage; a.arm(0, .95f, 1.35f + .75f * sin(t * 11f), .5f, .5f, 0f, rage); a.arm(1, .95f, 1.35f - .75f * sin(t * 11f), .5f, .5f, 0f, rage); a.face(-.24f, -.60f, .62f, 0f, rage); a.watch(1.5f, 1.2f, 6f, rage * .7f); a.puff.to = .5f * rage }
                if (t > 18f) { val s = ease(18.3f, 18.45f, t); a.turned = -.2f; a.watch(0f, .7f, 9f); a.face(.14f, .3f, 1.05f, 0f, s); a.arm(0, .2f, 1.35f, 1f, -.2f, 0f, s); a.arm(1, .2f, 1.35f, 1f, -.2f, 0f, s); a.squash.to = -.14f * thuds(t, .2f); a.droop.to = 1.1f * s; a.shiver(t, s * .8f); a.gazeY.to = .9f * ease(20.0f, 20.3f, t) } }
            t < 25.2f -> { a.on = man.bones; a.onBone = B.HEAD; a.stand(0f, 1.12f, 0f, 0f); a.arm(0, .9f, .5f, .5f, 2.6f); a.arm(1, .9f, .5f, .5f, 2.6f); a.shiver(t, 1f); a.nod.to = -.5f; a.droop.to = .8f }
            t < 28.4f -> { a.on = palm; a.onBone = 0; a.stand(0f, 0f, 0f, -.15f); val on = ease(HAT - .05f, HAT + .05f, t); a.watch(0f, 6f, 1f, 1 - on); a.face(.12f, .3f, 1f, 0f); a.arm(0, .85f, .6f, .5f, 2.4f); a.arm(1, .85f, .6f, .5f, 2.4f); a.squash.to = -.30f * (jolt(t, HAT, .25f) + .8f * jolt(t, HAT + .32f, .2f)); a.droop.to = .9f * (1 - on)
                if (on > 0) { val wail = during(t, 25.5f, 26.7f, .1f); a.watch(.6f, 1.0f, 9f, on); a.face(.10f, .55f, .55f, 0f, on); a.arm(0, .95f, 1.15f, .8f, 1.1f, .5f, wail); a.arm(1, .95f, 1.15f, .8f, 1.1f, .5f, wail); a.bow.to = .12f; a.roll.to = .14f * sin(t * 7f) * wail; a.squash.to += .06f * sin(t * 14f) * wail; a.nod.to -= .10f * wail } }
            else -> { a.stand(1.45f, 0f, 3.6f, -.35f); val ha = ease(WHUMP + .12f, WHUMP + .25f, t); a.watch(-.6f, 2.2f, 3f); a.face(.1f, .1f, 1f, .4f); a.scaleTo(.44f); if (ha > 0) { a.show(0, -.5f, 1.6f, 3f, ha); a.arm(1, .3f, .85f, .85f, -.8f, 0f, ha); a.face(.12f, .2f, .5f, 1f, ha); a.jaw.to = max(j, ha * (.55f + .3f * sin(t * 26f))); a.squash.to = .10f * sin(t * 26f) * ha; a.nod.to = -.15f * ha } }
        }
        if (t < 28.4f) a.scaleTo(if (t in 13.75f..18f) .37f else SMALL)
        a.speak(j, heat[TERROR])
    }
    private fun Actor.scaleTo(s: Float) { scale = s }

    private fun mother(a: Actor, t: Float) {
        val j = jaws[MUM]; a.here.jump(if (t < 19.55f) 0f else 1f); a.tipX = 0f; a.droop.to = 0f
        val rise = ease(19.6f, 20.4f, t); val sweet = ease(WAKE, WAKE + .2f, t)
        a.stand(.4f, mix(-19f, if (t in 20.95f..23.05f) 7.4f else 6.2f, rise), -23.5f, 0f); a.arm(0, 1.35f, 1.15f, .55f, .6f); a.arm(1, 1.35f, 1.15f, .55f, .6f)
        when {
            t < cuts[8] -> { a.shut(1 - ease(EYES, EYES + .12f, t)); a.face(-.04f, -.5f, .95f, 0f); a.bow.to = .16f; a.nod.to = .12f; val r = heat[MUM]; a.arm(0, 1.35f + .1f * r, mix(1.15f, 2.1f, ease(20.95f, 21.3f, t)), .75f, .4f); a.arm(1, 1.35f + .1f * r, mix(1.15f, 2.1f, ease(20.95f, 21.3f, t)), .75f, .4f); a.lean.to = .05f * sin(t * 2.2f); a.watch(0f, 1f, 6f, .8f); a.face(.14f, .2f, 1.05f, .2f, ease(22.75f, 22.95f, t)) }
            t < 25.2f -> { a.face(.12f, .35f, .92f, .9f, sweet); a.bow.to = .20f; a.nod.to = .16f; a.roll.to = .10f * sin(t * 2.4f); a.arm(0, 1.05f, 1.12f, .95f, .9f); a.arm(1, 1.12f, 2.62f + .10f * sin(t * 9f) * during(t, 23.4f, 25f), .95f, 2.75f, .3f); a.watch(0f, 1.5f, 4f, .7f) }
            else -> { a.stand(if (t < 28.4f) -.2f else 2.6f, if (t < 28.4f) 6.2f else 7f, -22f, 0f); val ask = during(t, 26.95f, 28.3f, .2f); a.face(.14f, .55f, 1f, .3f); a.bow.to = .26f; a.nod.to = .16f; a.roll.to = -.16f * ask; a.arm(0, .80f, 1.25f, 1.05f, .3f, .3f); a.arm(1, 1.05f, 1.62f, .85f, -.45f, 0f); a.watch(-.6f, 2f, 4f, .8f) }
        }
        a.speak(j, heat[MUM], .55f)
    }

    // ---- the picture ----
    /** The lamplighter's open hand as a floor: upright, not scaled. */
    private val palm = Bones(1); private var now = 0f
    private val coat = FloatArray(DIM.size * 3) { mum.paints[DIM[it / 3] * 12 + it % 3] }
    override fun point(i: Int, o: FloatArray) { if (i == MUM && now < 20.6f) o[1] = 900f; if (i == TERROR && now > 5.4f && now < 11.9f) { // Over the shadow's horns, not over what throws it
        val k = (LZ - WALL) / (LZ - o[2]); o[0] = LX + (o[0] - LX) * k - 1.1f; o[1] = min(8.6f, LY + (o[1] - LY) * k); o[2] = WALL } }
    private fun on(i: Int, t: Float) = (if (i == 0) ease(LIT, LIT + .06f, t) * (1 - .55f * jolt(t, LIT + .1f, .12f) * abs(sin(t * 60f))) else 1f) * (if (t > POSTS[i * 3 + 2]) (if (t < POSTS[i * 3 + 2] + .16f) .5f * luck((t * 60f).toInt().toFloat()) else 0f) else 1f)
    /** Windows light up one after another when she has roared. */
    private fun wake(k: Int, t: Float) = ease(WAKE - .15f + k * .13f, WAKE - .09f + k * .13f, t)

    override fun picture(f: Frame, t: Float) { now = t
        man.pose(); val b = man.bones; palm.reset(0); palm.move(0, b.x(B.HAND + 1, 0f, .26f, .05f), b.y(B.HAND + 1, 0f, .26f, .05f) + .07f, b.z(B.HAND + 1, 0f, .26f, .05f)); terror.pose(); mum.pose()
        // His horns: flat under the new hat, then out through the wool
        if (t > HAT) for (i in 0..1) { val out = spring(HORNS + i * .11f, HORNS + i * .11f + .16f, t); terror.bones.size(B.GEAR + i, 1 + .75f * out, .35f + 2.55f * out, 1 + .75f * out) }
        val hair = if (t in 4.78f..13f || t in 18.9f..25.2f) 1.5f else 1f; for (i in 0..2) b.size(B.GEAR + i, 1f, hair, 1f)
        val dark = ease(20.0f, 20.35f, t); val home = wake(1, t)
        f.sky(0, 0xFF0A1236.toInt(), .50f, .8f); f.sky(1, 0xFF4A73C8.toInt(), .42f, .55f); f.sky(2, 0xFF22386E.toInt(), .4f, .5f); f.sky(5, 0xFF3A62B0.toInt(), .30f, .8f); f.sky(6, 0xFF6A4CA8.toInt(), .28f, .6f); f.sun(.05f, .40f, -1f, .02f, 0xFFFFF0CC.toInt(), 0f, 0f)
        f.fog(MIST, .42f, 6f, if (t in 5.4f..13.75f) .016f else .050f, 1.2f, .30f, .35f); f.vivid = 1.15f; f.exposure = if (t in 5.4f..13.75f) .84f else 1f; f.glow = .09f
        camera(f, t); props(f, t); lights(f, t, dark, home); air(f, t, dark)
        if (t > 28.6f) { f.focus = 8.5f + 2f * ease(28.75f, 29.7f, t); f.blur = .006f }
        if (t < .3f) f.fade = 1 - ease(0f, .3f, t); if (t > 29.84f) f.fade = ease(29.84f, 29.96f, t)
    }

    private fun camera(f: Frame, t: Float) { when {
        t < 2.6f -> { val u = ease(-.4f, 2.1f, t); f.look(.6f, 12.5f, 17f, .4f, 15.5f, -10f, .44f); f.to(u, 1.7f, 1.5f, 10.8f, -1.5f, 3.1f, 1.5f, .40f); f.hand(t, .004f) }
        t < 5.4f -> { val u = ease(2.6f, 5.2f, t); f.look(-.1f, 1.7f, 8.4f, -1.35f, 2.05f, 3.2f, .34f); f.to(u, -.3f, 1.75f, 7.8f, -1.25f, 2.05f, 3.2f, .33f); f.hand(t, .008f); f.shake(t, .012f * jolt(t, 4.76f, .3f)); f.blur = .014f }
        t < 8.6f -> { val u = ease(5.5f, 8.6f, t); f.look(.2f, .85f, 2.7f, -.3f, 3.6f, -10f, .43f); f.to(u, .35f, .7f, 2.2f, -.3f, 4.1f, -10f, .42f); f.hand(t, .006f); f.shake(t, .008f * heat[TERROR]) }
        t < 10.4f -> { val u = ease(8.6f, 10.4f, t); f.look(.1f, .75f, 2.3f, -.8f, 2.7f, -5f, .40f); f.to(u, 0f, .8f, 1.8f, -.9f, 2.6f, -5f, .39f); f.hand(t, .008f) }
        t < 13.75f -> { val u = ease(11.7f, 12.7f, t); f.look(1.1f, 2.2f, 1.5f, .3f, 4.9f, WALL, .27f); f.hand(t, .005f); f.shake(t, .006f * heat[TERROR] * (1 - u)); f.to(u, -1.05f, .85f, 8.8f, .1f, 1.55f, 3f, .37f); f.to(ease(12.9f, 13.9f, t), -.7f, .85f, 8.0f, .15f, 1.0f, 4f, .29f) }
        t < 16f -> { val u = ease(13.75f, 16f, t); f.look(.35f, 2.0f, 9.2f, .05f, 2.05f, 3f, .27f); f.to(u, .45f, 2.1f, 8.6f, .10f, 2.1f, 3f, .25f); f.hand(t, .006f); f.blur = .016f }
        t < 18f -> { val u = ease(16f, 17.9f, t); f.look(.9f, 1.9f, 8.6f, .32f, 2.12f, 3.5f, .185f); f.to(u, .85f, 1.95f, 8.2f, .35f, 2.15f, 3.5f, .175f); f.hand(t, .010f); f.shake(t, .010f * heat[TERROR]); f.blur = .018f }
        t < 20.95f -> { val u = ease(18f, 20.9f, t); f.look(.1f, 1.35f, 10.6f, .1f, 4.0f, -3f, .42f); f.to(u, .1f, 1.2f, 10.1f, .1f, 5.0f, -3f, .45f); f.hand(t, .004f); f.shake(t, .030f * thuds(t, .30f)) }
        t < 23.05f -> { val u = ease(20.95f, 23f, t); f.look(-.4f, .8f, 6.6f, .3f, 9.0f, -16f, .50f); f.to(u, -.4f, .8f, 5.6f, .3f, 9.8f, -16f, .49f); f.hand(t, .006f); f.shake(t, .022f * heat[MUM]); f.blast = .018f * heat[MUM] }
        t < 25.2f -> { val u = ease(23.05f, 25.2f, t); f.look(.9f, 11.6f, 1.5f, 1.7f, 17.0f, -20f, .42f); f.to(u, .9f, 11.8f, .2f, 2.2f, 16.9f, -20f, .42f); f.hand(t, .004f) }
        t < 26.8f -> { val u = ease(25.2f, 26.8f, t); f.look(.35f, 1.75f, 9.0f, .12f, 2.35f, 3f, .29f); f.to(u, .4f, 1.85f, 8.5f, .15f, 2.25f, 3f, .26f); f.hand(t, .006f); f.shake(t, .014f * jolt(t, HAT, .2f)); f.blur = .016f }
        t < 28.4f -> { val u = ease(26.8f, 28.4f, t); f.look(-1.2f, 11.6f, -.5f, -.2f, 16.0f, -20f, .40f); f.to(u, -1.0f, 11.6f, -2f, -.2f, 15.8f, -20f, .38f); f.hand(t, .004f) }
        else -> { f.look(.5f, 1.35f, 10.6f, .15f, 2.05f, 2.8f, .34f); f.to(ease(28.75f, 29.7f, t), .3f, 1.0f, 12.0f, .2f, 5.6f, -4f, .50f); f.hand(t, .005f); f.shake(t, .035f * jolt(t, WHUMP, .3f)); f.blur = .012f }
    } }

    private fun lights(f: Frame, t: Float, dark: Float, home: Float) {
        val shadow = t in 5.4f..13.75f
        when {
            shadow -> f.key(LX, LY, LZ, LX + .3f, 4.0f, WALL, 6.4f, if (t in 8.6f..10.4f) 0xFFFFD2A4.toInt() else 0xFFFFC080.toInt(), (if (t in 8.6f..10.4f) 1.0f else 1.5f) + .12f * sin(t * 31f) * sin(t * 17f), 1.5f)
            t < 2.6f -> f.key(9f, 26f, -34f, -1f, 0f, 1f, 9f, NIGHT, 2.4f)
            t < 5.4f -> f.key(-2.6f, 6.2f, 11f, -1.2f, 1.7f, 3.2f, 4.2f, 0xFFFFE2BE.toInt(), 2.0f, 1.2f)
            t < 18f -> f.key(5f, 6.4f, 9.6f, 0f, 1.9f, 3f, 4.2f, 0xFFFFE2BE.toInt(), 2.0f, 1.2f)
            t < 20.95f -> f.key(5f, 7f, 9.6f, 0f, 1.6f, 2.8f, 4.6f, 0xFFFFE2BE.toInt(), mix(1.8f, .30f, dark), 1.2f)
            t < 23.05f -> f.key(-8f, 3f, 0f, 0f, 15f, -20f, 15f, 0xFFFFB45A.toInt(), 1.8f * home + .02f)
            t < 25.2f || t in 26.8f..28.4f -> f.key(-14f, 5f, 4f, 0f, 14f, -21f, 13f, 0xFFFFC27A.toInt(), 1.8f)
            else -> f.key(5f, 6.4f, 9.6f, 0f, 1.8f, 3f, 5f, 0xFFFFE2BE.toInt(), 2.0f, 1.3f)
        }
        val thin = if (t in 18f..23.05f) mix(2f, 4.5f, dark * (1 - home)) else 2f; f.rim(4, -.80f, .55f, -.60f, 0xFF7FB2FF.toInt(), 3.0f, thin); f.rim(6, .80f, .55f, -.60f, 0xFFA48CFF.toInt(), 2.4f, thin); val low = if (shadow) .5f else 1f; f.soft(0xFF4A78E0.toInt(), .26f * low, 0xFF5A5C9E.toInt(), .20f * low, -.5f, .5f, .6f, 0xFF5E86FF.toInt(), if (t > 20.95f && t < 23.05f) mix(.05f, .22f, home) else .26f * low)
        // The two lamps of the lane that matter most to this picture
        val l0 = on(0, t); val l1 = on(1, t); val l2 = on(2, t); val l3 = on(3, t)
        if (t < 18f || t < 20.95f) { f.lamp(0, POSTS[0], TALL - .2f, POSTS[1] + .3f, 3.0f, WARM, 2.0f * l0); if (t < 5.4f && t >= 2.6f || t in 13.75f..18f) f.lamp(1, POSTS[6], TALL, POSTS[7], 3f, WARM, 2f * l2) else f.lamp(1, POSTS[3], TALL - .2f, POSTS[4], 3.0f, WARM, 2.0f * l1); if (l3 < 0) return }
        else { f.lamp(0, -4f, 5f, -8f, 5f, 0xFFFFA63C.toInt(), 2.6f * wake(0, t)); f.lamp(1, 4f, 5f, -8f, 5f, 0xFFFFA63C.toInt(), 2.6f * wake(2, t)) }
        if (t < 5.4f) { val l = lantern.bones; f.lamp(1, l.x(0, .25f, -.4f, .5f), l.y(0, .25f, -.4f, .5f), l.z(0, .25f, -.4f, .5f), 1.2f, WARM, .28f) }
        if (shadow) f.lamp(0, LX, LY + .2f, LZ, 1.4f, WARM, .10f)
        for (i in 0..1) { val a = cast[i]; if (a.here.x > .5f && (a.on == null)) f.ball(a.bones.x(B.BODY, 0f, .55f, 0f), a.bones.y(B.BODY, 0f, .55f, 0f), a.bones.z(B.BODY, 0f, .55f, 0f), .80f * a.scale) }
    }

    private fun props(f: Frame, t: Float) {
        val q = lane.paints; for (k in 0..2) { q[(9 + k) * 12 + 11] = 1.5f * wake(k, t); for (c in 0..2) q[(9 + k) * 12 + c] = mix(light(0xFF16203A.toInt(), 16 - c * 8), light(0xFFFFA63C.toInt(), 16 - c * 8), wake(k, t)) }; q[8 * 12 + 11] = 1.5f
        for (i in 0..3) { posts.bones.reset(i); posts.bones.move(i, POSTS[i * 3], 0f, POSTS[i * 3 + 1]); posts.bones.turnZ(i, .03f * (i % 2 * 2 - 1) + .012f * sin(t * 30f) * thuds(t, .4f)); val on = on(i, t); posts.paints[(1 + i) * 12 + 11] = 2.6f * on; for (c in 0..2) posts.paints[(1 + i) * 12 + c] = light(if (on > .1f) 0xFFFFC46A.toInt() else 0xFF26304E.toInt(), 16 - c * 8) }
        // Nothing but her outline and her eyes until the windows light up
        val gone = 1 - ease(WAKE - .1f, WAKE + .15f, t); for (p in DIM.indices) for (c in 0..2) mum.paints[DIM[p] * 12 + c] = coat[p * 3 + c] * mix(1f, if (DIM[p] == P.MOUTH || DIM[p] == P.TONGUE) .8f else .06f, gone); mum.paints[P.EYE * 12 + 11] = 1.5f * gone; mum.paints[P.MOUTH * 12 + 11] = 1.1f * gone; mum.paints[P.TONGUE * 12 + 11] = .7f * gone; mum.paints[P.TOOTH * 12 + 11] = .25f * gone
        moon.bones.reset(0); moon.bones.move(0, 6f, 100f, -190f); moon.bones.turnZ(0, .4f); moon.bones.size(0, 21f)
        val b = man.bones
        // The lantern: in his hand, then on the ground
        val l = lantern.bones; l.reset(0); val h = B.HAND + 1; val fall = ((t - CLANG) / .34f).coerceIn(0f, 1f)
        if (t < 5.4f) { l.move(0, mix(b.x(h, 0f, .2f, .12f), 1.1f, fall), mix(b.y(h, 0f, .2f, .12f), .86f, fall * fall), mix(b.z(h, 0f, .2f, .12f), 5.2f, fall)); l.turnZ(0, .12f * sin(t * 5f) + 5f * fall * (1 - fall)); l.turnX(0, .10f * sin(t * 4.1f)) } else l.move(0, LX, .86f, LZ)
        lantern.seen = t < 14f || t >= 28.4f || t in 18f..23.05f; if (t >= 18f) { l.reset(0); l.move(0, -2.3f, .86f, 4.4f) }
        // The pole with which he lights the lamps
        val p = pole.bones; pole.seen = t < 5.4f; p.reset(0); if (pole.seen) { val x = b.x(B.HAND, 0f, .15f, .12f); val y = b.y(B.HAND, 0f, .15f, .12f); val z = b.z(B.HAND, 0f, .15f, .12f); val aim = if (t < 2.6f) ease(1.25f, LIT - .05f, t) else 0f
            val dx = mix(-.25f, POSTS[0] - x, aim); val dy = mix(3f, TALL - .1f - y, aim); val dz = mix(.1f, POSTS[1] + .25f - z, aim); val s = 1 / kotlin.math.sqrt(dx * dx + dy * dy + dz * dz); val far = mix(2.2f, 1 / s, aim); val drop = ease(CLANG, 5.3f, t)
            p.move(0, -1.6f * drop, -1.2f * drop, .6f * drop); p.reach(0, x - dx * s * 1.1f, y - dy * s * 1.1f, z - dz * s * 1.1f, x + dx * s * far, y + dy * s * far, z + dz * s * far) }
        // Hats
        val g = hats.bones; hats.seen = t > 23f; g.reset(0); g.reset(1); if (t < 25.2f) { val k = B.HAND + 1; val m = mum.bones; g.move(0, m.x(k, 0f, .62f, .1f), m.y(k, 0f, .62f, .1f) - 1.75f, m.z(k, 0f, .62f, .1f) + .3f); g.turnZ(0, .16f * sin(t * 9f)); g.size(0, 1.35f) } else { val s = 1.0f; g.with(0, terror.bones, B.HEAD); val drop = ease(25.2f, HAT, t); g.move(0, 0f, mix(5f, .50f, drop) - .10f * jolt(t, HAT + .32f, .2f) + .20f * spring(HORNS, HORNS + .16f, t), 0f); g.size(0, 1.10f * s, .95f, .98f * s) }
        if (t < 28.4f) g.size(1, 0f) else { val fell = drop(28.38f, WHUMP, t); val up = spring(PEEK, PEEK + .22f, t); val sq = -.26f * jolt(t, WHUMP, .3f) * cos((t - WHUMP) * 26f); g.move(1, -.55f + .05f * sin(t * 3f), mix(9f, .10f, fell) + 2.42f * up, 2.8f); g.turnZ(1, .10f * (1 - fell) + .07f * sin(t * 2.4f) * up + .06f * up); g.turnX(1, -.16f * up); g.size(1, 1.48f * (1 - sq * .5f), mix(2.9f, 1.75f, up) * (1 + sq), 1.42f * (1 - sq * .5f)) }
        // Her finger
        mitt.seen = t in 25.2f..26.4f; mitt.bones.reset(0); if (mitt.seen) { val down = ease(25.2f, HAT, t) * (1 - ease(25.95f, 26.35f, t)); val pat = .28f * during(t, HAT + .10f, HAT + .22f, .08f); val m = terror.bones; mitt.bones.move(0, m.x(B.HEAD, 0f, 0f, 0f) + .12f, m.y(B.HEAD, 0f, 1.6f, 0f) + .16f + mix(4f, 0f, down) + pat, m.z(B.HEAD, 0f, 0f, 0f)); mitt.bones.turnZ(0, -.22f); mitt.bones.size(0, .52f) }
    }

    private fun air(f: Frame, t: Float, dark: Float) { val q = f.puffs
        // Halos: light that hangs in the fog around every lamp
        for (i in 0..3) { val k = on(i, t); if (k > .02f) { val x = POSTS[i * 3]; val z = POSTS[i * 3 + 1]; q.add(Puffs.GLOW, x, TALL - .1f, z + .4f, 1.1f, WARM, 1.0f, .45f * k, soft = .99f); q.add(Puffs.GLOW, x, TALL - .3f, z + .5f, 3.6f, WARM, .22f, .45f * k, soft = .99f) } }
        val u = t - LIT; if (u in 0f..0.6f) { q.add(Puffs.GLOW, POSTS[0], TALL - .1f, POSTS[1] + .5f, 3f + 5f * u, 0xFFFFE0A0.toInt(), 2.4f, .8f * (1 - u / .6f), soft = .99f); for (i in 0 until 10) { val a = i * .628f; val s = .5f + 1.6f * rush(0f, .5f, u); q.add(Puffs.STREAK, POSTS[0] + cos(a) * s, TALL + sin(a) * s, POSTS[1] + .6f, .03f, 0xFFFFE9A0.toInt(), 4f, 1 - u / .5f, 0f, .3f, cos(a) * .5f, sin(a) * .5f, 0f) } }
        if (lantern.seen) { val l = lantern.bones; q.add(Puffs.GLOW, l.x(0, 0f, -.6f, 0f), l.y(0, 0f, -.6f, 0f), l.z(0, 0f, -.6f, 0f) - .3f, 1.2f, WARM, .5f, if (t in 12f..13.75f) .07f else .5f, soft = .99f) }
        // Round the moon
        if (t < 20.9f) q.add(Puffs.GLOW, 5f, 84.5f, -160f, 50f, 0xFF9DBBFF.toInt(), .30f, .5f, soft = .99f)
        // Banks of fog that drift over the stones
        for (i in 0 until 22) { val z = -9.5f + (i * .9f) % 13f; val x = ((luck(i * 3f) * 16f + t * (.25f + .3f * luck(i + 4f))) % 16f) - 8f; val s = 1.7f + 1.5f * luck(i * 3f + 1); val near = ease(f.eye[2] - 1.5f, f.eye[2] - 5f, z); q.add(Puffs.SMOKE, x, s * .42f, z, s, 0xFF9DBCFF.toInt(), 1.0f, (if (t in 5.4f..11.7f) .26f else .46f) * near * ease(8f, 6f, abs(x)), luck(i + 7f), .99f) }
        if (t < 2.6f) for (i in 0 until 9) { val v = luck(i * 5f + 2); q.add(Puffs.SMOKE, -5f + i * 1.25f + .5f * t * (v - .3f), 4.6f + 1.6f * v, -7f + (i * 3.7f) % 9f, 2.6f + 1.4f * v, 0xFF86A8F0.toInt(), .9f, .42f * ease(2.4f, 1.0f, t), v, .99f) }
        // Chimneys
        for (i in 0 until 14) { val v = (t * .22f + i / 14f) % 1f; val left = i % 2 == 0; q.add(Puffs.SMOKE, (if (left) -7.4f else 7.7f) + 1.6f * v + .3f * sin(v * 9f), 11.6f + 3.4f * v, if (left) -3.5f else -9f, .35f + 1.1f * v, 0xFF8FA8DA.toInt(), .6f, .35f * (1 - v) * ease(0f, .1f, v), luck(i + 3f), .8f) }
        // Steps in the dark: dust jumps out of every crack
        for (n in 0..3) { val v = t - STEPS[n]; if (v in 0f..0.8f) for (i in 0 until 14) { val x = (luck(i * 2f + n) - .5f) * 9f; val z = -8f + 12f * luck(i * 3f + n); q.add(Puffs.SMOKE, x, .2f + 1.3f * rush(0f, .8f, v), z, .35f + .6f * v, 0xFFA9BEF0.toInt(), .7f, .5f * (1 - v / .8f), luck(i + 5f), .5f) } }
        // The roar blows down the lane
        if (t in 21f..23f) { val k = heat[MUM]; for (i in 0 until 26) { val v = (t * (.9f + luck(i + 2f)) + luck(i * 2f)) % 1f; val a = i * 2.4f; q.add(Puffs.STREAK, cos(a) * (1.5f + 4f * v), 12f - 9f * v + sin(a) * 2.5f, -15f + 13f * v, .03f, 0xFFBFD4FF.toInt(), 1.5f, .5f * k * sin(v * 3.14f), 0f, .3f, cos(a) * .6f, -1.0f, 2.2f) } }
        val w = t - WHUMP; if (w in 0f..0.8f) for (i in 0 until 18) { val a = i * .349f; val d = 2.2f + 1.6f * rush(0f, .7f, w); q.add(Puffs.SMOKE, -.55f + cos(a) * d, .25f + .5f * w, 2.6f + sin(a) * d * .8f, .4f + .7f * w, 0xFFE6ECFF.toInt(), 1.5f, (if (sin(a) > .1f) .18f else .6f) * (1 - w / .8f), luck(i + 1f), .4f) }
    }
}
