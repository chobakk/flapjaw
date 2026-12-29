package com.flapjaw.game.stage

import com.flapjaw.game.ui.C
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/**
 * "After You": a plane falls to pieces in a storm, there is one parachute, and two men are far too polite to take it. Granny isn't.
 * The plane flies towards +z, so the camera flies ahead of it and looks back at the faces. Seats are places on the plane: y 0 is its floor.
 * Everything soft is needlework: clouds of cotton, fields that are a quilt, a parachute of patches, and the red wool that saves them.
 */
class AfterYou : Play(*CUES) {
    companion object {
        /** The pilot, the gentleman, Granny. */
        val CUES = arrayOf(intArrayOf(2750, 4650, 5900, 7800, 11450, 13250, 24550, 25750), intArrayOf(8150, 10150, 13700, 15350, 21700, 23150, 26150, 27150), intArrayOf(16000, 17900, 19650, 21300)); const val LENGTH = 29_700
        private const val PILOT = 0; private const val GENT = 1; private const val GRAN = 2
        private const val BOLT = 1.72f; private const val STICK = 4.72f; private const val PROP = 10.35f; private const val TAIL = 12.15f; private const val HAT = 14.75f; private const val TAKE = 17.35f; private const val JUMP = 18.45f; private const val OPEN = 18.95f
        private const val PLOP = 23.62f; private const val TWANG = 24.02f; private const val SNAP = 27.25f; private const val THUD = 27.42f; private const val WING = 27.72f
        private val FLASHES = floatArrayOf(.45f, BOLT, 3.6f, 7.9f, 11.32f, 13.52f, 18.32f)
        /** Seats: how far the two men sit from the middle, and Granny's place behind them. */
        private const val SX = 1.62f; private const val GY = 1.5f; private const val GZ = -3f
        private const val RED = 0xFFE8302A.toInt(); private const val YELLOW = 0xFFFFB81F.toInt(); private const val CREAM = 0xFFFFF1D8.toInt(); private const val LEATHER = 0xFF7A3F22.toInt(); private const val BRASS = 0xFFF0B24A.toInt()
        private const val CLOUDS = 28
        /** Seven lumps make a cloud: x, height, size. */
        private val HEAPS = floatArrayOf(-1.02f, 0f, .27f, -.60f, 0f, .42f, -.05f, .02f, .52f, .52f, 0f, .44f, .98f, 0f, .28f, -.28f, .34f, .40f, .26f, .44f, .34f)
    }
    private val pilot = Actor(0xFFFF6B52.toInt(), 0, 0).apply { paints.paint(P.SUIT, 0xFF8A4A28.toInt(), .45f, felt = .25f, bump = .16f).paint(P.COLLAR, CREAM, .9f, felt = 1f, bump = .5f).paint(P.PALE, CREAM, .9f, felt = 1f, bump = .4f) }
    private val gent = Actor(C.LIME, 1, 3)
    private val gran = Actor(C.LILAC, 5, 5).apply { scale = .86f; paints.paint(P.INK, 0xFFF6F0FF.toInt(), .8f, felt = .8f, bump = .3f) }
    init { cast.add(pilot); cast.add(gent); cast.add(gran) }
    override val cuts = floatArrayOf(2.55f, 5.1f, 11.3f, 13.5f, 15.6f, 18.3f, 19.35f, 21.5f, 23.3f)
    private fun shot(t: Float): Int { var n = 0; for (c in cuts) if (t >= c) n++; return n }
    /** Upside down the pointer hangs over the chin. */
    override fun crown(i: Int) = if (shot(cast[i].clock) == 4) -.75f else if (i == GENT) 2.35f else 1.75f

    // ---- the set ----
    private lateinit var plane: Prop; private lateinit var clouds: Prop; private lateinit var heaven: Prop; private lateinit var bolts: Prop; private lateinit var quilt: Prop; private lateinit var meadow: Prop; private lateinit var sheep: Prop
    private lateinit var bag: Prop; private lateinit var chute: Prop; private lateinit var knit: Prop; private lateinit var helmet: Prop; private lateinit var hat: Prop; private lateinit var beard: Prop; private lateinit var silk: Prop
    /** Parts of the plane. */
    private val hull = 0; private val wing = 1; private val prop = 2; private val tail = 3; private val low = 4; private val wheels = 6; private val stick = 7

    /** The plane's body from nose to tail: z, half its width, half its height, height of its middle. */
    private val ribs = floatArrayOf(4.2f, 1.9f, 1.7f, -.85f, 3.2f, 2.35f, 1.85f, -.9f, 1.6f, 3.0f, 1.95f, -.92f, 0f, 3.2f, 2.0f, -.95f, -1.5f, 3.0f, 2.1f, -.75f, -3f, 2.4f, 2.45f, -.25f, -4.6f, 1.7f, 2.0f, .05f, -6.4f, 1.0f, 1.25f, .35f, -8.2f, .5f, .7f, .6f, -9f, .06f, .1f, .7f)
    private fun rib(z: Float, k: Int): Float { var i = 0; while (i < ribs.size / 4 - 2 && z < ribs[i * 4 + 4]) i++; val a = ribs[i * 4]; val b = ribs[i * 4 + 4]; return mix(ribs[i * 4 + k], ribs[i * 4 + 4 + k], ease(0f, 1f, ((z - a) / (b - a)).coerceIn(0f, 1f))) }
    /** Height of its back at a place. */
    private fun back(x: Float, z: Float) = rib(z, 3) + rib(z, 2) * (1 - (abs(x) / rib(z, 1)).coerceAtMost(1f).pow(2.6f)).pow(1 / 2.6f)

    override fun model(): List<Prop> {
        plane = Prop(Clay().apply {
            sheet(hull, 0, 56, 44) { u, v, o -> val a = u * TAU; val z = mix(4.2f, -9f, v); val c = cos(a); val s = sin(a); val q = 2 / 2.6f; o[0] = rib(z, 1) * edge(c, q); o[1] = rib(z, 3) + rib(z, 2) * edge(s, q); o[2] = z }
            // Two holes to sit in: dark inside, a roll of leather around
            for (k in 0..1) { val cz = if (k == 0) .15f else GZ + .05f; val rx = if (k == 0) 2.72f else 1.28f; val rz = if (k == 0) 1.12f else .98f
                sheet(hull, 4, 40, 6, round = false) { u, v, o -> val a = -u * TAU; o[0] = rx * v * cos(a); o[2] = cz + rz * v * sin(a); o[1] = back(o[0], o[2]) + .035f }
                sheet(hull, 3, 56, 10) { u, v, o -> val a = u * TAU; val b = v * TAU; val r = .17f; val x = (rx + r * cos(b)) * cos(a); val z = cz + (rz + r * cos(b)) * sin(a); o[0] = x; o[2] = z; o[1] = back(rx * cos(a), cz + rz * sin(a)) + .06f + r * sin(b) } }
            // The engine: a red ring with seven shiny pots in it
            set(0f, -.85f, 0f, rx = TAU / 4); lathe(hull, 1, floatArrayOf(1.35f, 4.62f, 1.62f, 4.86f, 1.95f, 4.80f, 2.14f, 4.4f, 2.12f, 3.7f, 1.98f, 3.45f, 1.6f, 3.5f), nu = 44, soft = 4); lathe(hull, 4, floatArrayOf(0f, 3.8f, 1.7f, 3.8f, 1.7f, 4.3f, 0f, 4.3f), nu = 30, soft = 2)
            for (k in 0..6) { val a = k * TAU / 7; set(cos(a) * .95f, -.85f + sin(a) * .95f, 4.45f, rz = a - TAU / 4); lathe(hull, 5, floatArrayOf(0f, -.42f, .24f, -.42f, .20f, -.3f, .26f, -.2f, .20f, -.1f, .26f, 0f, .20f, .1f, .26f, .2f, .22f, .34f, 0f, .36f), nu = 14, soft = 2) }
            for (s in intArrayOf(-1, 1)) { set(); tube(hull, 5, floatArrayOf(s * 1.5f, -1.9f, 3.9f, s * 2.5f, -2.1f, 3.3f, s * 3.0f, -1.9f, 2.0f, s * 3.25f, -1.7f, .9f), 12, 16) { t -> .17f + .05f * t } }
            // A white stripe with patches sewn on, where earlier trips went wrong
            for (s in intArrayOf(-1, 1)) for ((k, z) in floatArrayOf(2.3f, -1.9f, -5.2f).withIndex()) { val w = rib(z, 1); set(s * (w - .02f), rib(z, 3) + .1f, z, ry = s * (TAU / 4 + if (z < -3) .42f else if (z > 2) -.35f else .1f), rz = .2f * k - .15f); box(hull, if (k == 1) 6 else 2, .42f, .36f, .07f, .06f)
                for (q in 0..5) { val a = q * TAU / 6 + .3f; val o = floatArrayOf(cos(a) * .46f, sin(a) * .40f); set(s * (w + .05f), rib(z, 3) + .1f + o[1], z + s * o[0], rx = a, rz = 0f); ball(hull, 7, .03f, .10f, .03f, 6, 4) } }
            shade(hull, 0f, 1.2f, .3f, 1.0f, .5f, 0)
            // Upper wing with its struts: the first thing to go
            set(0f, 5.5f, -.1f); slab(wing, 2, 9.5f, .26f, 1.75f); for (s in intArrayOf(-1, 1)) { set(s * 9.2f, 5.5f, -.1f); slab(wing, 1, 1.5f, .30f, 1.80f)
                set(); for (z in floatArrayOf(-1.1f, 1.1f)) { tube(wing, 3, floatArrayOf(s * 6.2f, -1.2f, z, s * 6.4f, 5.4f, z), 8, 10) { .09f }; tube(wing, 3, floatArrayOf(s * 2.9f, .2f, z, s * 2.6f, 5.4f, z), 8, 10) { .09f } }
                set(s * 6.3f, 5.78f, -.1f); lathe(wing, 1, floatArrayOf(0f, .03f, .95f, .03f, 1.0f, -.05f), nu = 30, soft = 2); set(s * 6.3f, 5.81f, -.1f); lathe(wing, 0, floatArrayOf(0f, .03f, .5f, .03f, .54f, -.05f), nu = 24, soft = 2) }
            // Propeller: two wooden blades with yellow tips, and a red nose
            set(0f, 0f, 0f, rx = TAU / 4); lathe(prop, 1, floatArrayOf(.55f, -.15f, .58f, .0f, .50f, .35f, .30f, .68f, 0f, .85f), nu = 28, soft = 4)
            for (s in intArrayOf(-1, 1)) { set(rz = if (s < 0) TAU / 2 else 0f); for (p in 0..1) sheet(prop, if (p == 0) 3 else 0, 16, 10) { u, v, o -> val a = u * TAU; val y = if (p == 0) mix(.3f, 2.1f, v) else mix(2.1f, 2.6f, v); val w = .30f * ease(.1f, 1.2f, y) * (1 - ease(1.9f, 2.62f, y) * .98f) + .10f * (1 - ease(.3f, 1f, y)); val e = if (v < .01f && p == 0) 0f else 1f; val x = w * cos(a) * e; val z = .07f * sin(a) * e; val tw = .5f; o[0] = x * cos(tw) - z * sin(tw); o[1] = y; o[2] = x * sin(tw) + z * cos(tw) + .15f } }
            // Tail
            set(0f, 2.35f, -8.1f); slabUp(tail, 1, .16f, 1.75f, 1.15f); set(0f, .75f, -8.2f); slab(tail, 1, 3.3f, .17f, 1.05f); set(0f, .65f, -8.0f); ball(tail, 0, .55f, .62f, 1.0f, 20, 12)
            for (i in 0..1) { val s = i * 2 - 1; set(s * 5.9f, -1.55f, .1f); slab(low + i, 2, 3.9f, .24f, 1.55f); set(s * 9.2f, -1.55f, .1f); slab(low + i, 1, 1.0f, .27f, 1.60f)
                set(); tube(wheels, 3, floatArrayOf(s * 1.3f, -2.4f, 1.9f, s * 2.0f, -4.1f, 2.1f), 8, 10) { .12f }; tube(wheels, 3, floatArrayOf(s * 1.5f, -2.4f, .5f, s * 2.0f, -4.1f, 2.1f), 8, 10) { .09f }
                set(s * 2.15f, -4.15f, 2.1f, rz = TAU / 4); lathe(wheels, 4, floatArrayOf(0f, -.24f, .72f, -.26f, .96f, -.16f, 1.0f, 0f, .96f, .16f, .72f, .26f, 0f, .24f), nu = 30, soft = 3); lathe(wheels, 0, floatArrayOf(0f, -.30f, .50f, -.29f, .56f, 0f, .50f, .29f, 0f, .30f), nu = 24, soft = 3) }
            set(); tube(stick, 5, floatArrayOf(0f, 0f, 0f, .0f, .5f, .02f, 0f, 1.0f, 0f), 10, 12) { .075f }; set(0f, 1.1f, 0f); ball(stick, 1, .21f, nu = 18, nv = 12)
        }.fire(), 8, paints(8).paint(0, YELLOW, .26f, bump = .05f).paint(1, RED, .22f, bump = .05f).paint(2, CREAM, .6f, felt = .4f, bump = .14f).paint(3, LEATHER, .42f, bump = .16f).paint(4, 0xFF231833.toInt(), .7f, felt = .3f, bump = .1f).paint(5, BRASS, .22f, metal = 1f).paint(6, 0xFF2FBFAD.toInt(), .8f, CREAM, Pattern.DOTS, felt = .8f, bump = .2f).paint(7, C.WHITE, .8f, felt = .6f))

        // Four lumps of cotton, seven of each
        val puff = Clay().apply { for (b in 0 until CLOUDS) { val r = java.util.Random((b % 4) * 7 + 3L); val n = 7
            for (k in 0 until n) { val x = HEAPS[k * 3] * (.9f + .2f * r.nextFloat()) * (if (b % 2 == 0) 1 else -1); val big = HEAPS[k * 3 + 2] * (.85f + .3f * r.nextFloat()); set(x, HEAPS[k * 3 + 1] + big * .70f - .30f, (r.nextFloat() - .5f) * .55f); val p1 = r.nextFloat() * 6; val p2 = r.nextFloat() * 6
                sheet(b, 0, 17, 10) { u, v, o -> val a = u * TAU; val c = (v - .5f) * TAU / 2; val q = big * (1 + .045f * sin(a * 3 + p1) * cos(c) + .05f * sin(c * 4 + a * 2 + p2) * cos(c)); o[0] = q * cos(c) * cos(a); o[1] = q * sin(c) * if (c < 0) .42f else 1.05f; o[2] = q * cos(c) * sin(a) } }
            dim(b, 0) { x, y, _ -> mix(.35f, 1f, ease(-.45f, .5f, y + .1f * sin(x * 7))) } } }.fire()
        clouds = Prop(puff, CLOUDS, paints(1).paint(0, 0xFF8F96C8.toInt(), .95f, pattern = Lens.COTTON, felt = 1f, bump = .32f), shades = false, grain = 3.4f)
        heaven = Prop(clouds.mesh, clouds.bones, paints(1).paint(0, 0xFFFFF0E4.toInt(), .95f, pattern = Lens.COTTON, felt = 1f, bump = .45f, glow = .10f), shades = false, grain = 2.4f)
        bolts = Prop(Clay().apply { for (b in 0..1) { val r = java.util.Random(b * 5 + 2L); set(); val n = 9; val main = FloatArray(n * 3) { i -> when (i % 3) { 0 -> if (i < 3) 0f else (r.nextFloat() - .5f) * 7f; 1 -> (i / 3) * 5f; else -> (r.nextFloat() - .5f) * 2f } }
            zig(b, main, .30f); for (k in 0..2) { val o = 6 + k * 6; val side = if (k % 2 == 0) 1f else -1f; zig(b, floatArrayOf(main[o], main[o + 1], main[o + 2], main[o] + side * 2.4f, main[o + 1] - 1.6f, 0f, main[o] + side * 2.9f, main[o + 1] - 4f, 0f, main[o] + side * 5f, main[o + 1] - 6f, 0f), .15f) } } }.fire(), 2,
            paints(1).paint(0, 0xFFFFF3B0.toInt(), .8f, felt = .4f, glow = 9f), shades = false)

        // The country below is a quilt, with a few houses sewn on
        quilt = Prop(Clay().apply { val n = 20; val r = java.util.Random(11)
            for (i in 0 until n) for (j in 0 until n) { val river = abs(j - 9.5f - 2.2f * sin(i * .55f)) < .8f; val p = if (river) 7 else r.nextInt(7); val tall = if (river) .05f else .22f + .12f * r.nextFloat()
                set(); sheet(0, p, 6, 6, round = false) { u, v, o -> val x = i - n / 2 + u; val z = j - n / 2 + 1 - v; o[0] = x; o[2] = z; o[1] = land(x, z) + tall * ((1 - abs(u * 2 - 1).pow(4)) * (1 - abs(v * 2 - 1).pow(4))).pow(.6f) } }
            for (k in 0 until 26) { val x = (r.nextFloat() - .5f) * n * .7f; val z = (r.nextFloat() - .5f) * n * .7f; val y = land(x, z) + .28f
                if (k % 2 == 0) { set(x, y + .09f, z, ry = r.nextFloat() * 6); box(0, 8, .15f, .11f, .11f, .02f, 1); set(x, y + .24f, z, ry = 0f); lathe(0, 9, floatArrayOf(.21f, -.04f, .20f, 0f, 0f, .16f), nu = 4, soft = 1) } else for (q in 0..2) { set(x + q * .2f, y + .12f, z + .1f * (q % 2)); ball(0, 3, .12f, .16f, .12f, 10, 7) } }
        }.fire(), 1, paints(10).paint(0, 0xFF8CC63F.toInt(), .9f, felt = .9f, bump = .35f).paint(1, 0xFFF4C430.toInt(), .9f, 0xFFE8A21C.toInt(), 0f, felt = .9f, bump = .35f).paint(2, 0xFF4FA84A.toInt(), .9f, felt = .9f, bump = .35f).paint(3, 0xFF2F8F5B.toInt(), .9f, felt = .9f, bump = .35f).paint(4, 0xFFE9764A.toInt(), .9f, felt = .9f, bump = .35f).paint(5, 0xFFB7D843.toInt(), .9f, felt = .9f, bump = .35f).paint(6, 0xFFD9A0D8.toInt(), .9f, felt = .9f, bump = .35f).paint(7, 0xFF35A8E0.toInt(), .3f, felt = .3f, bump = .1f, glow = .1f)
            .paint(8, CREAM, .8f, felt = .5f).paint(9, RED, .7f, felt = .5f), shades = false, grain = 3f)
        meadow = Prop(Clay().apply { set(); sheet(0, 0, 70, 50, round = false) { u, v, o -> val x = (u - .5f) * 90; val z = mix(24f, -46f, v); o[0] = x; o[2] = z; o[1] = lawn(x, z) }
            val r = java.util.Random(5)
            for (k in 0 until 60) { val z = 13f - 26f * r.nextFloat(); val x = (r.nextFloat() - .5f) * 34; val h = .35f + .35f * r.nextFloat(); val y = lawn(x, z); if (k % 3 != 0) { for (q in -1..1) { set(x + q * .10f, y - .05f, z, rz = q * -.35f); lathe(0, 1, floatArrayOf(.07f, 0f, .06f, h * .6f, 0f, h * 1.4f), nu = 5, soft = 2) } }
                else { set(x, y, z); lathe(0, 1, floatArrayOf(.03f, 0f, .03f, h, 0f, h), nu = 5, soft = 1); set(x, y + h, z, rx = .9f); sheet(0, 2 + (k / 3) % 3, 20, 5) { u, v, o -> val a = u * TAU; val b = (v - .5f) * TAU / 2; val q = .24f * (.72f + .28f * abs(cos(a * 2.5f))) * cos(b); o[0] = q * cos(a); o[1] = .03f * sin(b); o[2] = q * sin(a) }; set(x, y + h + .03f, z + .03f); ball(0, 5, .085f, nu = 10, nv = 6) } }
            // A fence that lost interest halfway
            for (k in 0..7) { val x = 5f + k * 2.3f; val z = -7f - k * .5f; val y = lawn(x, z); set(x, y + .8f, z, rz = .10f * sin(k * 2.3f)); box(0, 6, .16f, 1.0f, .12f, .05f, 2); if (k < 7) for (q in 0..1) { set(x + 1.15f, y + .75f + q * .55f, z - .1f, ry = .2f, rz = .06f * sin(k * 1.7f + q)); box(0, 6, 1.25f, .10f, .06f, .04f, 2) } }
        }.fire(), 1, paints(7).paint(0, 0xFF6FBF3A.toInt(), .9f, felt = 1f, bump = .4f).paint(1, 0xFF3E9A3E.toInt(), .8f, felt = .7f).paint(2, C.WHITE, .7f, felt = .6f).paint(3, 0xFFFF8FB5.toInt(), .7f, felt = .6f).paint(4, 0xFFFF6B3D.toInt(), .7f, felt = .6f).paint(5, 0xFFFFC52B.toInt(), .7f, felt = .6f).paint(6, 0xFFF3E3C8.toInt(), .7f, felt = .3f, bump = .15f), grain = 1.6f)
        sheep = Prop(Clay().apply { // body, head, chin
            for (k in 0 until 34) { val a = k * 2.4f; val y = 1 - 2 * (k + .5f) / 34; val q = kotlin.math.sqrt(1 - y * y); set(1.15f * q * cos(a), 1.45f + .85f * y, .85f * q * sin(a)); ball(0, 0, .42f, nu = 10, nv = 7) }; set(0f, 1.45f, 0f); ball(0, 0, 1.2f, .95f, .9f, 20, 12)
            for (sx in intArrayOf(-1, 1)) for (sz in intArrayOf(-1, 1)) { set(sx * .62f, 0f, sz * .42f); lathe(0, 1, floatArrayOf(0f, 0f, .19f, .02f, .17f, .5f, .15f, .9f, 0f, .95f), nu = 12, soft = 2) }
            set(0f, .12f, .12f); ball(1, 1, .46f, .62f, .50f, 22, 14, 2.3f); for (s in intArrayOf(-1, 1)) { set(s * .58f, .28f, -.08f, rz = s * -1.9f); ball(1, 1, .13f, .30f, .09f, 12, 8); set(s * .24f, .28f, .52f); ball(1, 2, .20f, nu = 18, nv = 12); set(s * .22f, .27f, .69f); ball(1, 3, .085f, nu = 12, nv = 8) }
            for (k in 0..6) { val a = k * .9f; set(.28f * cos(a) * (k + 2) / 8, .72f, .28f * sin(a) * (k + 2) / 8); ball(1, 0, .24f, nu = 10, nv = 7) }
            set(0f, 0f, .10f); ball(2, 1, .36f, .22f, .40f, 18, 10, 2.4f); set(0f, .20f, .46f); ball(2, 4, .16f, .05f, .05f, 10, 6)
        }.fire(), 3, paints(5).paint(0, 0xFFFFF8EC.toInt(), .9f, felt = 1f, bump = .5f).paint(1, 0xFF4A3A58.toInt(), .7f, felt = .5f, bump = .12f).paint(2, C.WHITE, .08f, bump = 0f).paint(3, C.INK, .05f, bump = 0f).paint(4, 0xFFFF9EB5.toInt(), .4f))

        bag = Prop(Clay().apply { box(0, 0, .52f, .50f, .30f, .20f, 4); set(0f, .22f, .06f); box(0, 0, .55f, .26f, .30f, .13f, 3); for (s in intArrayOf(-1, 1)) { set(s * .27f, 0f, 0f); sheet(0, 1, 24, 6) { u, v, o -> val a = u * TAU; val b = v * TAU; o[0] = .07f * cos(b); o[1] = (.53f + .035f * sin(b)) * sin(a); o[2] = (.375f + .035f * sin(b)) * cos(a) }; set(s * .27f, .06f, .385f); box(0, 2, .11f, .085f, .04f, .03f, 2) }
            // On its flap a little parachute, so that nobody can say he didn't know
            set(0f, .20f, .37f); sheet(0, 3, 20, 5) { u, v, o -> val a = u * TAU; val b = (v - .5f) * TAU / 2; o[0] = .15f * cos(b) * cos(a); o[1] = .13f * cos(b) * max(-.12f, sin(a)); o[2] = .025f * sin(b) }; for (k in -1..1) { set(); tube(0, 3, floatArrayOf(k * .11f, .19f, .375f, k * .03f, .0f, .365f), 5, 8) { .011f } }
            set(0f, .56f, 0f); sheet(0, 1, 18, 6) { u, v, o -> val a = u * TAU; val b = v * TAU; o[0] = (.14f + .035f * cos(b)) * cos(a); o[1] = (.12f + .035f * cos(b)) * sin(a); o[2] = .035f * sin(b) }
        }.fire(), 1, paints(4).paint(0, 0xFF2FA9E0.toInt(), .8f, felt = .7f, bump = .2f).paint(1, RED, .6f, felt = .4f).paint(2, BRASS, .2f, metal = 1f).paint(3, C.WHITE, .7f, felt = .4f))
        chute = Prop(Clay().apply { val n = 10
            fun dome(g: Float, v: Float, dent: Float, o: FloatArray) { val a = g * TAU / n; val f = g - kotlin.math.floor(g); val puffy = 1 + .07f * sin(f * 3.14159f) * v; val b = v * 1.62f; o[0] = 3.9f * sin(b) * puffy * cos(a) * dent; o[2] = 3.9f * sin(b) * puffy * sin(a) * dent; o[1] = (2.9f * cos(b) * puffy + .10f * sin(f * 3.14159f) * v + .34f * v * v * sin(f * 3.14159f)) * dent }
            for (g in 0 until n) for (r in 0..2) for (side in 0..1) { set(); sheet(0, (g * 2 + r * 3) % 5 + side * 5, 6, 5, round = false) { u, v, o -> val q = (if (side == 0) 1 - u else u) * .999f; dome(g + q, (r + v) / 3f, if (side == 0) 1f else .985f, o); if (g + q >= n) Unit } }
            for (g in 0 until n) { val a = g * TAU / n; val x = 3.9f * cos(a); val z = 3.9f * sin(a); set(); tube(1, 10, floatArrayOf(x, -.12f, z, x * .5f, -2.4f, z * .5f, 0f, -4.7f, 0f), 4, 8) { .018f } }
        }.fire(), 2, paints(11).also { p -> for (s in 0..1) for ((k, c) in intArrayOf(RED, CREAM, 0xFF2FBFAD.toInt(), YELLOW, 0xFFFF8FB5.toInt()).withIndex()) p.paint(k + s * 5, c, .85f, if (k == 3) RED else C.WHITE, if (k == 0 || k == 3) Pattern.PLAIN else 0f, felt = .8f, bump = .2f, glow = if (s == 1) .10f else .04f) }.paint(10, CREAM, .8f))
        // Needles, what hangs from them (three lengths), the ball, the thread
        knit = Prop(Clay().apply { for (b in 0..1) { set(); lathe(b, 1, floatArrayOf(0f, -.75f, .035f, -.6f, .035f, .55f, 0f, .60f), nu = 8, soft = 2); set(0f, .62f, 0f); ball(b, 2, .09f, nu = 12, nv = 8) }
            for (b in 2..4) { set(); sheet(b, 3, 28, 24) { u, v, o -> val a = u * TAU; o[0] = .52f * edge(cos(a), .4f); o[1] = v; o[2] = (.06f + .015f * sin(v * 48f)) * sin(a) } }
            set(); ball(5, 0, .42f, nu = 24, nv = 16); for (k in 0..6) { set(rx = k * .8f, ry = k * 1.3f, rz = k * .5f); sheet(5, 0, 26, 5) { u, v, o -> val a = u * TAU; val b = v * TAU; o[0] = (.42f + .035f * cos(b)) * cos(a); o[1] = .035f * sin(b) + .06f * (k % 3 - 1); o[2] = (.42f + .035f * cos(b)) * sin(a) } }
            for (b in 6..7) { set(); lathe(b, 0, floatArrayOf(.05f, 0f, .05f, .5f, .05f, 1f), nu = 8, soft = 10) } }.fire(), 8, paints(4).paint(0, 0xFFF0202E.toInt(), .9f, felt = 1f, bump = .5f, glow = .06f).paint(3, 0xFFF0202E.toInt(), .9f, CREAM, Pattern.STRIPES, felt = 1f, bump = .5f).paint(1, BRASS, .2f, metal = 1f).paint(2, 0xFF2FBFAD.toInt(), .2f))

        val f = Puppets.FACES[0]
        helmet = Prop(Clay().apply { val n = f.n; fun hem(a: Float): Float { return mix(.02f, .985f, ease(-.05f, .72f, sin(a))) }
            fun at(a: Float, b: Float, k: Float, o: FloatArray) { val c = cos(a); val s = sin(a); val q = cos(b).coerceAtLeast(0f).pow(2 / n) * k; o[0] = f.w * q * edge(c, 2 / n); o[2] = f.d * q * edge(s, 2 / n); o[1] = f.top * sin(b).coerceAtLeast(0f).pow(2 / n) * (1 + (k - 1) * .8f) }
            set(); sheet(0, 0, 60, 18) { u, v, o -> val a = u * TAU; at(a, mix(hem(a) * 1.10f, TAU / 4, v), 1.075f, o) }
            sheet(0, 1, 60, 8) { u, v, o -> val a = u * TAU; val b = v * TAU; at(a, hem(a) * 1.10f + .055f * sin(b), 1.06f + .06f * cos(b), o) }
            for (s in intArrayOf(-1, 1)) { set(s * .345f, 1.17f, .66f, rx = -.62f, ry = s * .22f); sheet(0, 2, 28, 8) { u, v, o -> val a = u * TAU; val b = v * TAU; o[0] = (.27f + .06f * cos(b)) * cos(a); o[1] = (.23f + .06f * cos(b)) * sin(a); o[2] = .08f * sin(b) }; ball(0, 3, .26f, .22f, .09f, 20, 10) }
            set(); tube(0, 1, floatArrayOf(-.62f, 1.10f, .52f, -.92f, .92f, .05f, -.72f, .80f, -.62f, 0f, .75f, -.95f, .72f, .80f, -.62f, .92f, .92f, .05f, .62f, 1.10f, .52f), 8, 40) { .06f }
        }.fire(), 1, paints(4).paint(0, 0xFF6B351C.toInt(), .38f, bump = .14f).paint(1, CREAM, .9f, felt = 1f, bump = .4f).paint(2, BRASS, .2f, metal = 1f).paint(3, 0xFF8FE3FF.toInt(), .05f, bump = 0f, glow = .12f))
        hat = Prop(Clay().apply { lathe(0, 0, floatArrayOf(0f, .06f, .5f, .04f, .82f, .02f, .98f, .10f, 1.0f, .16f, .94f, .16f, .80f, .09f, .62f, .10f, .59f, .2f, .58f, .7f, .66f, 1.2f, .66f, 1.26f, .56f, 1.28f, 0f, 1.24f), 1f, .92f, nu = 44, soft = 4); lathe(0, 1, floatArrayOf(.56f, .12f, .615f, .13f, .62f, .24f, .615f, .36f, .56f, .37f), 1f, .92f, nu = 44, soft = 3) }.fire(), 1,
            paints(2).paint(0, 0xFF2B2350.toInt(), .35f, felt = .45f, bump = .08f).paint(1, YELLOW, .5f, felt = .6f))
        val g = Puppets.FACES[1]
        beard = Prop(Clay().apply { for (s in intArrayOf(-1, 1)) { fun q(x: Float, y: Float): FloatArray { return floatArrayOf(s * x, y, g.front(x, .05f) + .06f) }; set(); tube(0, 0, q(.05f, .10f) + q(.28f, .055f) + q(.52f, .06f) + q(.70f, .20f) + q(.66f, .33f) + q(.56f, .30f), 10, 26) { t -> .085f * (1 - t * .75f) * (.75f + .6f * sin(min(1f, t * 2.2f) * 3.14f)) + .012f } } }.fire(), 1, paints(1).paint(0, 0xFF3A2040.toInt(), .5f, felt = .5f, bump = .2f))
        silk = Prop(Clay().apply { for (b in 0..1) { set(); sheet(b, 0, 24, 18) { u, v, o -> val a = u * TAU; o[0] = .24f * edge(cos(a), .4f); o[1] = v; o[2] = .035f * sin(a) } } }.fire(), 2, paints(1).paint(0, C.WHITE, .5f, felt = .5f, bump = .1f))
        return listOf(plane, bag, chute, knit, helmet, hat, beard, silk, sheep, meadow, quilt, clouds, heaven, bolts)
    }
    private fun edge(k: Float, n: Float) = if (k < 0) -(-k).pow(n) else k.pow(n)
    /** A flat board with a round edge: half its span, thickness and depth; the second one stands. */
    private fun Clay.slab(b: Int, p: Int, x: Float, y: Float, z: Float) = sheet(b, p, 48, 12) { u, v, o -> val a = u * TAU; val c = (v - .5f) * TAU / 2; val r = cos(c).coerceAtLeast(0f).pow(.35f); o[0] = (x - z * .3f + z * .3f * r) * edge(cos(a), .42f) * r.pow(.3f); o[1] = y * sin(c); o[2] = z * r * edge(sin(a), .42f) }
    private fun Clay.slabUp(b: Int, p: Int, x: Float, y: Float, z: Float) = sheet(b, p, 36, 10) { u, v, o -> val a = u * TAU; val c = (v - .5f) * TAU / 2; val r = cos(c).coerceAtLeast(0f).pow(.35f); o[1] = y * r * edge(cos(a), .6f); o[0] = x * sin(c); o[2] = z * r * edge(sin(a), .6f) * (1.15f - .3f * edge(cos(a), .6f)) }
    /** Crooked, edge by edge. */
    private fun Clay.zig(b: Int, l: FloatArray, r: Float) { for (i in 0 until l.size / 3 - 1) { val o = i * 3; tube(b, 0, floatArrayOf(l[o], l[o + 1], l[o + 2], l[o + 3], l[o + 4], l[o + 5]), 6, 8) { r } } }
    private fun land(x: Float, z: Float) = .30f * sin(x * .7f + 1) * cos(z * .6f) + .16f * sin(z * 1.3f + x * .5f)
    private fun lawn(x: Float, z: Float) = .35f * sin(x * .16f + .6f) * cos(z * .13f) + 5.5f * ease(-10f, -44f, z) * (.7f + .3f * sin(x * .11f + 2)) + .03f * (x * .08f) * (x * .08f) * 10

    // ---- the plane's way through the air ----
    /** 0: the plane. It is worked out in [picture]; acting must not read it. */
    private val craft = Bones(1)
    private fun fall(t: Float) = drop(23.75f, TWANG, t)
    /** Up and down on the wool, once it holds. */
    private fun yoyo(t: Float) = if (t < TWANG) 0f else -1.55f * kotlin.math.exp(-2.3f * (t - TWANG)) * sin((t - TWANG) * 8.5f)
    private fun fly(t: Float) { val c = craft; c.reset(0); val s = shot(t); val sway = sin(t * 1.9f) * .06f + sin(t * 5.3f) * .015f
        when (s) {
            0 -> { val u = rush(0f, 2.3f, t); c.move(0, mix(-16f, 0f, u) + 5f * sin(t * 2.2f) * (1 - u), mix(12f, .3f, u), mix(-105f, 0f, u)); c.turnZ(0, .75f * sin(t * 2.4f + .4f) * (1 - .7f * u) + .5f * jolt(t, BOLT, .8f) * sin((t - BOLT) * 14f)); c.turnX(0, .12f + .2f * (1 - u)); c.turnY(0, .22f * (1 - u)) }
            1 -> { c.move(0, .2f * sin(t * 3.1f), .25f * sin(t * 4.3f), 0f); c.turnZ(0, .10f * sin(t * 2.6f) + .02f * sin(t * 23f)); c.turnX(0, .06f + .03f * sin(t * 3.7f)) }
            2 -> { c.move(0, .15f * sin(t * 1.3f), .2f * sin(t * 1.9f), 0f); c.turnZ(0, sway + .07f * jolt(t, PROP, .8f) * sin((t - PROP) * 15)); c.turnX(0, .03f * sin(t * 1.5f) + .06f * ease(PROP, 11.3f, t)) }
            3 -> { val u = ease(11.3f, 13.5f, t); c.move(0, 0f, .2f * sin(t * 2.1f) - .4f * u, 0f); c.turnX(0, .12f + .14f * u); c.turnZ(0, -.10f - .12f * u + sway + .16f * jolt(t, TAIL, .8f) * sin((t - TAIL) * 13)) }
            4 -> { c.move(0, .2f * sin(t * 1.7f), 1.2f + .2f * sin(t * 2.3f), 0f); c.turnZ(0, PI.toFloat() * (1 - .06f * (1 - spring(13.5f, 13.9f, t))) + sway * 1.3f); c.turnX(0, -.05f); c.move(0, 0f, -1.4f, 0f) }
            5 -> { c.move(0, .1f * sin(t * 1.7f), .15f * sin(t * 2.1f), 0f); c.turnZ(0, sway * .7f + 1.6f * (1 - rush(15.6f, 15.95f, t))); c.turnX(0, .04f) }
            6 -> { val u = t - 18.3f; c.move(0, 1.5f * u, -1.5f - 9f * drop(18.5f, 19.35f, t), 0f); c.turnX(0, mix(.15f, .75f, ease(18.3f, 19.2f, t))); c.turnZ(0, .3f * sin(t * 6f)) }
            7 -> c.move(0, 0f, -400f, 0f)
            8 -> { c.move(0, .3f * sin(t * 9f), .25f * sin(t * 11f), 0f); c.turnX(0, -.22f + .08f * sin(t * 7f)); c.turnZ(0, .16f * sin(t * 6.1f)); c.turnY(0, .20f * sin(t * 2.2f)) }
            else -> { val down = mix(34f, 0f, fall(t)) + yoyo(t); val u = drop(SNAP, THUD, t); val settle = ease(SNAP, THUD, t); c.move(0, .15f * sin((t - TWANG) * 2.1f) * (1 - settle), mix(10.9f, 4.1f, u) + down, -2.2f); c.turnZ(0, .07f * sin((t - TWANG) * 2.1f) * (1 - settle)); c.turnX(0, mix(.62f, .02f, u) + .05f * yoyo(t) - .12f * jolt(t, THUD, .4f) * sin((t - THUD) * 20f)); c.move(0, 0f, -2.6f, 3f) }
        } }
    /** Whose turn the bag is: -1 the pilot holds it, 1 the gentleman does. */
    private fun offer(t: Float): Float { val a = mix(-.42f, .32f, spring(5.95f, 6.35f, t)); val b = mix(a, -.36f, spring(8.02f, 8.35f, t)); val c = mix(b, .45f, spring(11.7f, 12.1f, t)); val d = mix(c, -.60f, spring(13.95f, 14.25f, t)); return if (t > 14.5f && t < 15.6f) d + .55f * abs(sin((t - 14.5f) * 7.5f)) else if (t >= 15.6f) .12f * sin(t * 3f) else d }

    // ---- acting ----
    override fun act(i: Int, a: Actor, t: Float) { a.here.jump(1f); a.tipX = 0f; a.tipZ = 0f; a.on = craft; when (i) { PILOT -> flier(a, t); GENT -> gentleman(a, t); else -> granny(a, t) } }
    /** Looks at the other man with his eyes, and leaves his face to the camera. */
    private fun Actor.eye(side: Float, k: Float = 1f) { yaw.to = mix(yaw.to, side * .38f, k); gazeX.to = mix(gazeX.to, side * .85f, k); gazeY.to = mix(gazeY.to, 0f, k); nod.to = mix(nod.to, 0f, k) }
    private fun Actor.rattle(t: Float, k: Float) { roll.to += .03f * k * sin(t * 31f); lean.to += .02f * k * sin(t * 23f + 1); squash.to += .012f * k * sin(t * 37f) }

    private fun flier(a: Actor, t: Float) { val s = shot(t); a.stand(-SX, 0f, .1f, 0f); val bx = offer(t); val inner = -SX + .2f
        fun give(k: Float = 1f) { a.hold(1, bx - .66f, 1.14f, 1.62f, .7f, .1f, k) }
        when (s) {
            0, 1 -> { // Fights with the stick, until it comes off
                val off = ease(STICK - .03f, STICK + .03f, t); a.watch(3f * sin(t * 1.7f), 3f, 14f, .5f); a.face(.02f, -.32f, .9f, 0f); val w = sin(t * 7f) * .22f * (1 - off)
                a.hold(0, -SX - .14f + w, .98f, 1.30f, .2f, 0f, 1 - off); a.hold(1, -SX + .18f + w, .92f, 1.35f, .2f, 0f, 1 - off); a.lean.to = -w * .5f; a.bow.to = -.08f; a.rattle(t, 1f)
                if (off > 0) { a.hold(1, inner + .3f, 1.62f, 1.25f, .2f, 0f, off); a.arm(0, 1.0f, .9f, .6f, 1.4f, 0f, off); a.watch(inner + .5f, 2.3f, 1.6f, off); a.face(.14f, .35f, 1.1f, 0f, off); a.squash.to = .06f * off } }
            2 -> { val polite = ease(5.7f, 6.1f, t); a.turned = .20f; a.eye(1f); a.face(.09f, .12f, .72f, .75f); a.lean.to = -.06f; give()
                a.arm(0, .20f, 1.02f, .92f, -1.15f, .2f, polite * during(t, 5.9f, 8.0f, .2f)); a.bow.to = .16f * during(t, 6.4f, 7.7f, .3f)
                if (t < 5.75f) { a.face(.13f, -.1f, 1.05f, .5f, 1 - polite); a.arm(0, 1.0f, 1.0f, .5f, 1.6f, 0f, 1 - polite); a.squash.v += if (t < 5.12f) .12f else 0f }
                if (t in 8.1f..10.3f) { a.arm(0, .75f, .9f, .6f, 2.2f); a.roll.to = -.10f; a.nod.to += .05f * sin(t * 6f) } }
            3 -> { a.turned = .22f; a.eye(1f); a.face(.11f, .16f, .8f, .7f); give(); val p = during(t, 11.5f, 13.3f, .15f); a.arm(0, .85f + .15f * sin(t * 5f), 1.45f + .1f * sin(t * 7f), .8f, .5f, .2f, p); a.bow.to = .10f * p; a.lean.to = -.06f; a.roll.to = .08f * sin(t * 4.5f) }
            4 -> { a.turned = .20f; a.eye(1f); a.face(.09f, .10f, .8f, .55f); give(); a.arm(0, .9f + .1f * sin(t * 6f), 1.9f, .5f, .3f); a.nod.to += .05f * sin(t * 6f) }
            5 -> { a.turned = .15f; val back = ease(15.95f, 16.3f, t); a.eye(1f, 1 - back); a.face(.05f, .05f, .8f, .3f); give(1 - ease(TAKE, TAKE + .2f, t))
                a.turned = mix(.15f, 1.15f, back); a.watch(0f, 3.3f, GZ, back); if (t > TAKE + .1f) { a.face(.15f, .3f, 1.1f, 0f); a.arm(1, .55f, 1.1f, .8f, 1.2f) }; a.arm(0, .9f, .7f, .4f, 2.4f) }
            6 -> { a.turned = .9f; a.watch(0f, 12f, -3f); a.nod.to -= .25f; a.arm(1, 1.0f, 1.9f, .5f, .4f); a.arm(0, 1.0f, .9f, .5f, 1.4f); a.face(.15f, .3f, 1.1f, 0f) }
            7 -> a.stand(-SX, 0f, 0f, 0f)
            8 -> { a.floor.jump(.3f); a.turned = .12f; a.nod.to = -.62f; a.bow.to = -.20f; a.yaw.to = .15f * sin(t * 3f); a.gazeY.to = .55f; a.face(.15f, .42f, 1.12f, 0f); a.arm(0, 1.25f, 1.9f + .3f * sin(t * 19f), .4f, .5f); a.hold(1, .1f, 1.5f, .5f, .6f); a.rattle(t, 1.6f); a.jaw.to = max(a.jaw.to, .0f) }
            else -> { val hung = ease(TWANG + .3f, TWANG + .6f, t); a.floor.jump(.62f * (1 - ease(SNAP, THUD, t))); a.turned = .18f; a.nod.to = -.30f; a.bow.to = -.05f; a.face(.15f, .4f, 1.1f, 0f); a.arm(0, 1.2f, 2.0f, .4f, .4f); a.arm(1, .95f, 1.7f, .6f, .6f); a.shut(1 - ease(TWANG + .1f, TWANG + .3f, t))
                if (hung > 0 && t < SNAP) { val p = during(t, 24.5f, 25.8f, .15f); a.eye(1f, hung); a.nod.to = mix(a.nod.to, -.15f, .6f); a.face(.07f, .10f, .74f, .8f, hung); a.arm(0, .24f, 1.05f, .95f, -1.1f, .2f, hung); a.arm(1, .75f, .8f, .9f, 1.8f, 0f, hung); a.arm(1, 1.0f, 1.35f, .95f, 1.3f, .1f, p); a.bow.to = .18f * during(t, 24.9f, 25.7f, .2f) - .04f; a.squash.to = .03f * yoyo(t) }
                if (t > SNAP) { a.nod.to = .02f; a.squash.to = -.34f * jolt(t, THUD, .5f) + .10f * during(t, SNAP, THUD, .02f); a.face(.05f, .2f, .5f, 0f); a.watch(0f, 2f, 12f); a.arm(0, 1.1f, 1.0f, .5f, 1.5f); a.arm(1, 1.1f, 1.0f, .5f, 1.5f); val again = ease(27.95f, 28.1f, t); a.eye(1f, again); a.face(.09f, .1f, .74f, .85f, again); a.arm(1, 1.0f, 1.3f, .95f, 1.3f, .1f, again); a.arm(0, .24f, 1.05f, .95f, -1.1f, .2f, again) } }
        }
        a.speak(jaws[PILOT], heat[PILOT], if (s == 1) 1f else .7f)
    }

    private fun gentleman(a: Actor, t: Float) { val s = shot(t); a.stand(SX, 0f, .1f, 0f); val bx = offer(t)
        fun give(k: Float = 1f) = a.hold(0, bx + .66f, 1.14f, 1.62f, .7f, .1f, k)
        when (s) {
            0, 1 -> { a.watch(-SX, 2.3f, 1.4f, if (s == 1) .7f else 0f); a.face(.12f, .4f, 1.05f, 0f); a.arm(1, .55f, 2.75f, .35f, -.7f); a.arm(0, .75f, 1.0f, .95f, .4f); a.rattle(t, 1.2f); a.lean.to = .06f * sin(t * 2.2f) }
            2 -> { a.turned = -.20f; a.eye(-1f); a.face(.11f, .22f, 1f, .1f); a.arm(1, .85f, .8f, .55f, 2.3f); a.arm(0, .70f, .95f, .85f, .9f, 0f, 1 - ease(8.4f, 8.7f, t)); if (t > 8.4f) give(ease(8.4f, 8.7f, t) * (1 - ease(10.2f, 10.4f, t)))
                if (t > 6.9f && t < 8.4f) { a.nod.to += .06f * sin(t * 7f); a.face(.13f, .30f, .9f, .6f); a.roll.to = .08f }
                val p = during(t, 8.15f, 10.2f, .15f); if (p > 0) { a.face(.10f, .18f, .62f, .85f, p); a.bow.to = .20f * during(t, 8.7f, 9.7f, .25f); a.arm(1, .22f, 1.05f, .92f, -1.15f, .2f, p); a.roll.to = .09f * sin(t * 4f) * p }
                // Off goes the propeller; he looks after it, and back to what matters
                val w = during(t, PROP + .12f, 11.05f, .1f); if (w > 0) { a.watch(3f, 2f + 9f * (t - PROP), 8f, w); a.face(.15f, .3f, 1.1f, 0f, w) } }
            3 -> { a.turned = .22f; a.eye(-1f); a.face(.12f, .25f, .85f, .55f); a.arm(1, .8f, 1.0f, .8f, 1.0f); give(ease(12.0f, 12.3f, t)); a.roll.to = -.06f * sin(t * 4f); val w = during(t, TAIL + .1f, TAIL + .55f, .1f); a.watch(3f, 3f, -6f, w * .6f) }
            4 -> { a.turned = -.20f; a.eye(-1f); a.face(.09f, .15f, .66f, .85f); give(); a.arm(1, .22f, 1.05f, .92f, -1.15f, .2f); a.roll.to = .08f * sin(t * 5f)
                // He lifts his hat to be even politer. Upside down, that was that
                val l = during(t, 14.35f, HAT + .1f, .15f); a.arm(1, .85f, 2.95f, .35f, -.5f, 0f, l); val w = ease(HAT + .1f, HAT + .3f, t); a.arm(1, .9f, 3.3f, .4f, .1f, 0f, w); a.watch(2f, 9f, 3f, w * .7f * (1 - ease(15.1f, 15.3f, t))) }
            5 -> { val back = ease(16.05f, 16.4f, t); a.eye(-1f, 1 - back); a.face(.05f, .1f, .8f, .3f); give(1 - ease(TAKE, TAKE + .2f, t)); a.turned = mix(-.15f, -1.15f, back); a.watch(0f, 3.3f, GZ, back); if (t > TAKE + .1f) { a.face(.15f, .3f, 1.1f, 0f); a.arm(0, .55f, 1.1f, .8f, 1.2f) }; a.arm(1, .9f, .7f, .4f, 2.4f) }
            6 -> { a.turned = -.9f; a.watch(0f, 12f, -3f); a.nod.to -= .25f; a.arm(0, 1.0f, 1.9f, .5f, .4f); a.arm(1, 1.0f, 1.0f, .5f, 1.4f); a.face(.15f, .3f, 1.1f, 0f) }
            7 -> a.stand(SX, 0f, 0f, 0f)
            8 -> { a.floor.jump(.3f); a.turned = -.12f; a.nod.to = -.62f; a.bow.to = -.20f; a.yaw.to = .12f * sin(t * 3.4f + 1); a.gazeY.to = .55f; a.face(.14f, .45f, 1.12f, 0f); a.arm(1, 1.25f, 1.9f + .3f * sin(t * 17f + 2), .4f, .5f); a.hold(0, -.1f, 1.5f, .5f, .6f); a.rattle(t, 1.6f) }
            else -> { val hung = ease(TWANG + .35f, TWANG + .7f, t); a.floor.jump(.62f * (1 - ease(SNAP, THUD, t))); a.turned = -.18f; a.nod.to = -.30f; a.bow.to = -.05f; a.face(.15f, .4f, 1.1f, 0f); a.arm(1, 1.2f, 2.0f, .4f, .4f); a.arm(0, .95f, 1.7f, .6f, .6f); a.shut(1 - ease(TWANG + .15f, TWANG + .35f, t))
                if (hung > 0 && t < SNAP) { val p = during(t, 26.1f, 27.2f, .15f); a.eye(-1f, hung); a.nod.to = mix(a.nod.to, -.15f, .6f); a.face(.08f, .12f, .74f, .8f, hung); a.arm(1, .24f, 1.05f, .95f, -1.1f, .2f, hung); a.arm(0, .75f, .8f, .9f, 1.8f, 0f, hung); a.arm(0, 1.0f, 1.35f, .95f, 1.3f, .1f, p); a.bow.to = .20f * during(t, 26.3f, 27.0f, .2f) - .04f; a.squash.to = .03f * yoyo(t) }
                if (t > SNAP) { a.nod.to = .02f; a.squash.to = -.34f * jolt(t, THUD, .5f) + .10f * during(t, SNAP, THUD, .02f); a.face(.05f, .2f, .5f, 0f); a.watch(0f, 2f, 12f); a.arm(0, 1.1f, 1.0f, .5f, 1.5f); a.arm(1, 1.1f, 1.0f, .5f, 1.5f); val again = ease(28.0f, 28.15f, t); a.eye(-1f, again); a.face(.09f, .1f, .74f, .85f, again); a.arm(0, 1.0f, 1.3f, .95f, 1.3f, .1f, again); a.arm(1, .24f, 1.05f, .95f, -1.1f, .2f, again) } }
        }
        a.speak(jaws[GENT], heat[GENT], if (s == 8) 1f else .7f)
    }

    /** How busy hand [i] is with something other than knitting. */
    private fun busy(i: Int, t: Float) = if (i == 0) during(t, 16.15f, 17.1f, .15f) else during(t, 19.6f, 20.8f, .15f)

    /** She knits. Whatever happens, she knits. */
    private fun granny(a: Actor, t: Float) { val s = shot(t); a.stand(0f, GY, GZ, 0f); a.face(.02f, .06f, .62f, .55f)
        val k = t * 8.5f; val still = if (s == 5) during(t, 16.0f, 30f, .2f) else 0f; val b = 1 - still
        val up = if (s == 5 || s == 7) .74f else 1.16f; a.arm(0, .30f + .05f * sin(k) * b, up + .06f * cos(k) * b, .92f, -.5f + .15f * sin(k) * b, .25f); a.arm(1, .30f + .05f * sin(k + 2) * b, up + .06f * cos(k + 2) * b, .92f, -.5f + .15f * sin(k + 2) * b, .25f); a.nod.to = .20f; a.gazeY.to = -.55f; a.roll.to += .03f * sin(t * 2f)
        when (s) {
            2 -> { val w = during(t, 9.0f, 9.7f, .12f) + during(t, PROP + .3f, 11.1f, .12f); a.nod.to = mix(.20f, .02f, w); a.gazeY.to = mix(-.55f, .1f, w); a.gazeX.to = mix(0f, -.7f, during(t, 9.0f, 9.7f, .12f)); a.face(.10f, .02f, .8f, .3f, w) }
            3 -> { val w = during(t, TAIL + .15f, TAIL + .75f, .1f); a.yaw.to = .7f * w; a.gazeX.to = w; a.nod.to = mix(.20f, 0f, w); a.gazeY.to = mix(-.55f, 0f, w) }
            5 -> { a.nod.to = .05f; a.watch(0f, 2.4f, 12f, .8f); a.gazeX.to = .7f * sin(t * 2.6f); a.face(.09f, .02f, .78f, .7f); a.arm(0, 1.05f, 1.35f + .12f * sin(t * 8f), .7f, .5f, .1f, busy(0, t))
                val g = ease(TAKE - .25f, TAKE, t); val home = ease(TAKE + .1f, TAKE + .5f, t); a.hold(1, mix(.45f, 1.15f, home), mix(1.9f, 2.65f, home), mix(.2f, -1.9f, home), 1f, .2f, g); a.bow.to = .32f * g * (1 - home); a.roll.to = .08f * sin(t * 4f) }
            6 -> { val u = (t - JUMP).coerceAtLeast(0f); val up = rush(JUMP, 19.6f, t); a.squash.to = -.16f * during(t, 18.32f, JUMP - .05f, .05f) + .12f * during(t, JUMP, JUMP + .3f, .05f); a.stand(0f, GY + 15f * up, GZ - 5f * up, 0f); a.tipX = -.55f * ease(0f, .5f, u); a.nod.to = 0f; a.gazeY.to = 0f; a.face(.06f, 0f, .8f, .9f) }
            7 -> { a.on = null; a.stand(.25f * sin(t * 1.3f), -1.6f + .12f * sin(t * 1.9f), 0f, -.08f + .10f * sin(t * .9f)); a.tipZ = .06f * sin(t * 1.3f); val p = during(t, 19.65f, 21.35f, .15f); a.nod.to = mix(.10f, -.02f, p); a.gazeY.to = mix(-.5f, -.1f, p); a.gazeX.to = .3f * p; a.face(.08f, .02f, .7f, .85f); a.arm(1, 1.15f, 1.95f + .1f * sin(t * 9f), .5f, .2f + .35f * sin(t * 9f), 0f, busy(1, t)); a.gait = .7f; a.pace = t * 3f }
            8 -> a.here.jump(0f)
            9 -> { a.on = null; a.gait = 0f; val d = rush(26.6f, 28.3f, t); a.here.jump(if (t > 26.2f) 1f else 0f); a.stand(5.4f + 1.2f * (1 - d), lawn(5.4f, 5f) + 13f * (1 - d), 5f, -.25f); a.gazeY.to = -.3f
                // First at the two of them, then at us
                a.watch(0f, 2.4f, 2f, during(t, 28.1f, 28.55f, .12f)); val us = ease(28.68f, 28.8f, t); a.face(-.02f, -.05f, .42f, 0f, us); a.nod.to = mix(a.nod.to, .02f, us); a.yaw.to = mix(a.yaw.to, .02f, us); a.gazeX.to = mix(a.gazeX.to, 0f, us); a.gazeY.to = mix(a.gazeY.to, .05f, us) }
        }
        a.speak(jaws[GRAN], heat[GRAN], .8f)
    }

    // ---- the picture ----
    private fun flash(t: Float): Float { var m = 0f; for (x in FLASHES) m += jolt(t, x, .28f) * (.55f + .45f * sin((t - x) * 70f)); return m.coerceIn(0f, 1f) }

    override fun picture(f: Frame, t: Float) { val s = shot(t); fly(t); for (i in 0 until cast.size) cast[i].pose()
        gent.bones.size(B.GEAR, 0f); for (k in 0..2) pilot.bones.size(B.GEAR + k, 0f)
        f.far = 900f; sky(f, t, s); camera(f, t, s); props(f, t, s); weather(f, t, s)
        if (t < .3f) f.fade = 1 - ease(0f, .3f, t); if (t > 29.4f) f.fade = ease(29.4f, 29.6f, t); f.flash = .5f * jolt(t, BOLT, .14f) + .25f * jolt(t, 19.35f, .25f)
    }

    private fun sky(f: Frame, t: Float, s: Int) { val l = flash(t)
        if (s == 7) { f.sky(0, 0xFF2456B8.toInt(), .6f, 0f); f.sky(1, 0xFFFF9A5C.toInt(), .75f, .42f); f.sky(2, 0xFFFF8A6A.toInt(), .6f, .2f); f.sky(5, 0xFFFFC8A0.toInt(), .7f, .30f); f.sky(6, 0xFFE8709A.toInt(), .6f, .45f); f.sun(.40f, .10f, -1f, .050f, 0xFFFFF0C0.toInt(), 5f, .25f); f.fog(0xFFFF9E78.toInt(), .62f, 55f, .008f) }
        else if (s == 9) { f.sky(0, 0xFF1F6FD0.toInt(), .55f, 0f); f.sky(1, 0xFF9AD4F5.toInt(), .60f, .55f); f.sky(2, 0xFF8FCBE8.toInt(), .5f, .1f); f.sky(5, 0xFFFFFFFF.toInt(), .6f, .30f); f.sky(6, 0xFFFFE2C8.toInt(), .6f, .15f); f.sun(-.6f, .55f, -.6f, .03f, 0xFFFFF0C0.toInt(), 0f, 0f); f.fog(0xFF9AD0F0.toInt(), .50f, 60f, .006f) }
        else if (s == 8) { f.sky(0, 0xFF5AA0E0.toInt(), .7f, 0f); f.sky(1, 0xFFBFE0F5.toInt(), .8f, .5f); f.sky(2, 0xFFBFE0F5.toInt(), .8f, .1f); f.fog(0xFF9FD0F0.toInt(), .50f, 90f, .0016f) }
        else { val k = 1 + 2.2f * l; f.sky(0, 0xFF141C4A.toInt(), .55f * k, 0f); f.sky(1, 0xFFE8734A.toInt(), .62f * k, .30f); f.sky(2, 0xFF2B2A66.toInt(), .55f * k, .35f); f.sky(5, 0xFF3A3F86.toInt(), .55f * k, .85f); f.sky(6, 0xFF8A3E78.toInt(), .5f * k, .6f); f.sun(0f, .1f, -1f, .02f, 0xFFFF9A5A.toInt(), 0f, 1.2f); f.fog(0xFF4A3F7E.toInt(), .42f * k, 34f, if (s == 4) .006f else .013f) }
        when (s) {
            7 -> { f.key(13f, 12f, 14f, 0f, 1.5f, 0f, 7f, 0xFFFFE6C0.toInt(), 1.9f); f.rim(4, -.9f, .3f, -.5f, 0xFFFF90C0.toInt(), 2.6f, 2f); f.rim(6, .92f, .35f, -.5f, 0xFFFFC060.toInt(), 4.0f, 1.6f); f.soft(0xFF7C9CFF.toInt(), .40f, 0xFFFF9870.toInt(), .34f, .5f, .1f, .8f, 0xFFFFC0A0.toInt(), .3f) }
            9 -> { f.key(-16f, 30f, 26f, 0f, 3f, 0f, 14f, 0xFFFFF0D0.toInt(), 1.75f); f.rim(4, -.9f, .45f, -.5f, 0xFFBFE8FF.toInt(), 1.8f, 2f); f.rim(6, .92f, .5f, -.5f, 0xFFFFE090.toInt(), 2.4f, 1.8f); f.soft(0xFF8CC0FF.toInt(), .34f, 0xFF7FBF4A.toInt(), .22f, .5f, .1f, .8f, 0xFFFFE0C0.toInt(), .22f) }
            8 -> { f.key(-10f, 28f, 18f, 0f, 1f, 0f, 9f, 0xFFFFF0D8.toInt(), 1.8f); f.rim(4, -.9f, .3f, -.5f, 0xFFBFE8FF.toInt(), 2.2f, 2f); f.rim(6, .92f, .35f, -.5f, 0xFFFFC890.toInt(), 2.4f, 1.8f); f.soft(0xFF8CB4FF.toInt(), .32f, 0xFF9FCB6A.toInt(), .25f, 0f, .6f, .8f, 0xFFFFE8D0.toInt(), .25f) }
            else -> { val wide = s == 0 || s == 6; f.key(-13f, 17f, 26f, 0f, 1.5f, 0f, if (wide) 14f else 7.5f, 0xFFFFE6D2.toInt(), 1.75f + 1.2f * l); f.rim(4, -.90f, .35f, -.55f, 0xFF45C8FF.toInt(), 3.0f + 5f * l, 1.8f); f.rim(6, .92f, .30f, -.50f, 0xFFFF7A3C.toInt(), 3.2f, 1.7f); f.soft(0xFF6A7BE8.toInt(), .38f + .8f * l, 0xFFB04A6A.toInt(), .30f, .5f, .1f, .7f, 0xFF8A7BFF.toInt(), .24f)
                // Lightning lights the cotton from inside; the engine burns a little
                f.lamp(0, 14f, 6f, -26f, 22f, 0xFFC8D8FF.toInt(), 5f * l); if (t > BOLT) f.lamp(1, 1.8f, -.4f, 5.4f, 2.6f, 0xFFFF8A2C.toInt(), (if (s in 2..5) .7f else 1.4f) * (1 + .3f * sin(t * 31f) * sin(t * 17f))) }
        }
        if (s != 7) for (i in 0..1) f.ball(craft.x(0, (i * 2 - 1) * SX, .5f, .1f), craft.y(0, (i * 2 - 1) * SX, .5f, .1f), craft.z(0, (i * 2 - 1) * SX, .5f, .1f), .75f)
        if (s == 9) { f.ball(-5.7f, 1.2f, 5.0f, 1.1f); f.ball(craft.x(0, 0f, -1f, 2f), craft.y(0, 0f, -1f, 2f), craft.z(0, 0f, -1f, 2f), 2.4f) }
        f.exposure = if (s == 4) 1.35f else if (s == 8) .86f else if (s == 9) .92f else 1.05f; f.vivid = 1.12f; f.glow = .07f
    }

    private fun camera(f: Frame, t: Float, s: Int) { when (s) {
        0 -> { val u = ease(.2f, 2.5f, t); f.look(7f, -3.5f, 24f, -3f, 6f, -40f, .40f); f.to(u, 5.5f, -1.2f, 21f, 0f, 2.6f, 0f, .40f); f.hand(t, .010f); f.shake(t, .035f * jolt(t, BOLT, .5f) + .004f); f.focus = 26f }
        1 -> { val u = ease(2.55f, 4.7f, t); f.look(-2.6f, 3.2f, 12.6f, -.9f, 2.25f, 0f, .29f); f.to(u, -2.2f, 3.0f, 11.2f, -1.1f, 2.25f, 0f, .27f); f.hand(t, .018f); f.shake(t, .006f + .012f * heat[PILOT]); f.blur = .014f }
        2 -> { val u = ease(5.1f, 10.2f, t); f.look(.8f, 4.5f, 15.0f, 0f, 2.55f, 0f, .245f); f.to(u, -.4f, 4.3f, 13.8f, 0f, 2.50f, 0f, .235f); 
            // Each gets his own picture for his line; and back in time to lose the propeller
            if (t > 5.86f && t <= 8.04f) { val v = ease(5.86f, 8.04f, t); f.look(3.9f, 3.4f, 11.8f, -1.2f, 2.45f, 0f, .205f); f.to(v, 3.4f, 3.3f, 10.8f, -1.2f, 2.45f, 0f, .195f) }
            if (t > 8.04f && t < 10.24f) { val v = ease(8.04f, 10.24f, t); f.look(-3.9f, 3.4f, 11.6f, 1.25f, 2.55f, 0f, .205f); f.to(v, -3.4f, 3.3f, 10.6f, 1.25f, 2.55f, 0f, .195f) }
            f.hand(t, .006f); f.shake(t, .02f * jolt(t, PROP, .4f)); f.blur = .012f }
        3 -> { val u = ease(11.3f, 13.5f, t); f.look(4.6f, 4.6f, 13.6f, -.4f, 2.7f, -.4f, .28f); f.to(u, 3.6f, 4.3f, 12.6f, -.4f, 2.6f, -.2f, .27f); f.hand(t, .010f); f.tilt += .10f; f.shake(t, .02f * jolt(t, TAIL, .4f)); f.blur = .012f }
        4 -> { val u = ease(13.5f, 15.6f, t); f.look(-1.6f, .2f, 13.4f, 0f, -.62f, 0f, .27f); f.to(u, .6f, 0f, 12.2f, .1f, -.72f, 0f, .265f); f.hand(t, .010f) }
        5 -> { val u = ease(15.7f, 17.0f, t); f.look(.3f, 4.6f, 10.5f, 0f, 3.0f, -2.4f, .25f); f.to(u, .1f, 4.4f, 9.0f, 0f, 3.05f, -2.6f, .235f); f.hand(t, .006f); f.blur = .018f }
        6 -> { val u = ease(18.3f, 19.35f, t); f.look(17f, 4f, 21f, 0f, 1.5f, -1f, .34f); f.to(u, 18f, 6f, 24f, 0f, 7.6f, -3f, .53f); f.hand(t, .012f); f.shake(t, .012f) }
        7 -> { val u = ease(19.35f, 21.5f, t); f.look(-3.4f, .6f, 17f, .2f, 1.9f, 0f, .30f); f.to(u, -1.2f, .9f, 13.0f, .1f, 1.2f, 0f, .27f); f.hand(t, .005f); f.blur = .008f }
        8 -> { val u = ease(21.5f, 23.3f, t); f.look(1.0f, 11.2f, 8.4f, .1f, 2.5f, .5f, .245f); f.to(u, -.8f, 9.8f, 7.2f, .05f, 2.65f, .5f, .245f); f.shake(t, .012f + .016f * u); f.hand(t, .02f); f.tilt += .14f * sin((t - 21.5f) * 1.6f); f.blast = .03f }
        else -> { val u = ease(23.8f, 25.4f, t); f.look(2.2f, 2.4f, 21f, -1.0f, 4.6f, 0f, .32f); f.to(u, .8f, 2.8f, 19.5f, -.4f, 4.9f, 0f, .315f); f.to(ease(24.35f, 25.0f, t), .6f, 5.4f, 18.5f, .12f, 7.75f, 0f, .19f); f.to(ease(SNAP - .12f, THUD + .25f, t), .8f, 3.6f, 22f, .4f, 4.3f, 0f, .355f); f.to(ease(28.4f, 29.5f, t), .5f, 3.4f, 21f, .25f, 3.4f, 0f, .295f); f.hand(t, .004f); f.shake(t, .02f * jolt(t, TWANG, .3f) + .035f * jolt(t, THUD, .5f) + .02f * jolt(t, WING, .3f) + .004f * jolt(t, PLOP, .2f)); f.blur = .004f }
    } }

    /** Something that left the plane at [since] seconds of age flies off: where to, and how it turns. */
    private fun Bones.gone(b: Int, u: Float, x: Float, y: Float, z: Float, rx: Float, ry: Float, rz: Float, px: Float, py: Float, pz: Float) { if (u <= 0) return; m[b * 12 + 3] += x * u; m[b * 12 + 7] += y * u; m[b * 12 + 11] += z * u; move(b, px, py, pz); turnX(b, rx * u); turnY(b, ry * u); turnZ(b, rz * u); move(b, -px, -py, -pz) }
    private fun Bones.none(b: Int) = size(b, 0f)

    private fun props(f: Frame, t: Float, s: Int) { val p = plane.bones; plane.seen = true
        for (b in 0..7) p.with(b, craft, 0)
        // What the storm takes: the upper wing, the stick, the propeller, the tail, and a bit more each time nobody looks
        if (t > BOLT + .08f) { if (s == 0) { val u = t - BOLT - .08f; p.gone(wing, u, 3f - 2 * u, 9f - 8 * u, 26f, -2.2f, .6f, 1.4f, 0f, 5.5f, 0f) } else if (t > WING - .45f) { val u = drop(WING - .45f, WING, t); p.move(wing, 0f, mix(20f, -.15f, u), 0f); p.turnZ(wing, .5f * (1 - u) - .04f + .07f * sin((t - WING) * 34) * jolt(t, WING, .5f)) } else p.none(wing) }
        p.move(stick, -SX + .02f, .17f, 1.38f); if (t < STICK) { p.turnZ(stick, -sin(t * 7f) * .22f); p.turnX(stick, .1f) } else if (s == 1) { p.reset(stick); val b = pilot.bones; p.with(stick, b, B.HAND + 1); p.move(stick, 0f, -.35f, .16f); p.size(stick, 1f) } else p.none(stick)
        p.move(prop, 0f, -.85f, 4.95f); if (t < PROP) { p.turnZ(prop, t * 37f) } else if (s == 2) { val u = t - PROP; p.gone(prop, u, 4.5f, 11f - 3 * u, 3.5f, 0f, 0f, 0f, 0f, 0f, 0f); p.turnX(prop, u * 1.2f); p.turnZ(prop, PROP * 37f + u * 21f) } else if (t > WING + .2f) { p.reset(prop); val u = drop(WING + .1f, WING + .4f, t); p.move(prop, 2.5f, mix(18f, 1.9f, u), 7.6f); p.turnZ(prop, -.2f + .25f * jolt(t, WING + .4f, .4f) * sin((t - WING - .4f) * 38f)); p.turnY(prop, .3f) } else p.none(prop)
        if (t > TAIL) { if (s == 3) p.gone(tail, t - TAIL, -12f, 9f - 4 * (t - TAIL), 3f, 1.6f, 1f, 3.4f, 0f, 1f, -8f) else p.none(tail) }
        if (t > 9.35f) { if (s == 2) p.gone(low, t - 9.35f, 17f, 7f, -20f, 3f, 1f, 5f, -6f, -1.5f, 0f) else p.none(low) }
        if (t > 14.9f) { if (s == 4) p.gone(low + 1, t - 14.9f, -9f, 3f, -20f, 2f, 1f, -5f, 6f, -1.5f, 0f) else p.none(low + 1) }

        // Above the weather only the propeller comes by, still at work
        if (s == 7) { for (b in 0..7) p.none(b); val u = (t - 20.0f) / 1.5f; if (u > 0) { p.reset(prop); p.move(prop, mix(-9.5f, 5.5f, u), mix(5.6f, -6.5f, u * (.35f + .65f * u)), -6f); p.turnY(prop, .5f); p.turnX(prop, .35f); p.turnZ(prop, -t * 11f) } }

        // Hats, helmet, moustache, scarf
        helmet.seen = s != 7; beard.seen = s != 7; helmet.bones.with(0, pilot.bones, B.HEAD); beard.bones.with(0, gent.bones, B.HEAD)
        val h = hat.bones; hat.seen = s != 7 && s != 8 && s != 5 && s != 6 && !(s == 9 && t < 23.35f)
        if (t < HAT || s < 4) { h.with(0, gent.bones, B.HEAD); h.move(0, -.02f, .98f + .16f * during(t, 14.45f, HAT, .1f), -.04f); h.turnZ(0, .10f); h.turnX(0, -.06f) }
        else if (s == 4) { h.reset(0); val u = t - HAT; h.move(0, craft.x(0, SX, 4.1f, .1f) + .5f * u, craft.y(0, SX, 4.1f, .1f) - 1.2f * u - 9f * u * u, .3f - 3 * u); h.turnZ(0, PI.toFloat() + u * 5f) }
        val w = silk.bones; silk.seen = s != 7; val wind = if (s == 9) .25f else if (s == 8) .6f else 1f
        for (b in 0..1) { w.with(b, craft, 0); val y = 1.36f; val e = sin(t * 11f) * .35f; val x0 = -SX - .25f; if (b == 0) w.reach(0, x0, y, -.35f, x0 - .9f, y + .5f * wind - (1 - wind) * .9f + e * .4f * wind, -.6f - 1.7f * wind) else w.reach(1, x0 - .9f, y + .5f * wind - (1 - wind) * .9f + e * .4f * wind, -.6f - 1.7f * wind, x0 - 1.5f, y + .7f * wind - (1 - wind) * 2f + .6f * sin(t * 11f - 1.4f) * wind, -.8f - 3.6f * wind); w.bend[b * 4 + 3] = .18f * sin(t * 13f - b * 1.6f) * wind }

        // The one parachute
        val g = bag.bones; bag.seen = t >= 5.1f && t < JUMP; g.with(0, craft, 0)
        if (s in 2..5) { val come = rush(5.12f, 5.45f, t); val up = 1.30f * during(t, 5.25f, 5.7f, .15f); val take = ease(TAKE, TAKE + .45f, t); g.move(0, mix(offer(t), 1.45f, take.pow(.6f)), mix(mix(-.4f, 1.24f, come) + up * .22f + .04f * sin(t * 5f), 2.75f, take) + .25f * sin(take * 3.14f), mix(1.28f, -1.9f, take)); g.turnZ(0, -offer(t) * .22f); g.turnX(0, -.12f); g.size(0, mix(1.22f, 1f, take)) } else { g.move(0, 0f, 2.4f, -3.9f); g.size(0, .9f) }
        val c = chute.bones; chute.seen = s == 6 && t > OPEN - .25f || s == 7 || s == 9 && gran.here.x > .5f
        if (chute.seen) { val o = if (s == 6) spring(OPEN - .1f, OPEN + .2f, t) else 1f; val b = gran.bones; c.reset(0); c.move(0, b.x(B.BODY, 0f, 1.2f, -.35f), b.y(B.BODY, 0f, 1.2f, -.35f), b.z(B.BODY, 0f, 1.2f, -.35f)); c.turnZ(0, .10f * sin(t * 1.3f + .6f)); c.turnX(0, .06f * sin(t * 1.1f)); val land = if (s == 9) ease(28.15f, 28.8f, t) else 0f; c.move(0, land * 1.5f, 4.7f * (1 - .3f * land), 0f); c.copy(0, 1); val br = 1 + .025f * sin(t * 3.1f); c.size(0, mix(.15f, 1f, o) * br, mix(1.6f, 1f, o) / br * (1 - .4f * land), mix(.15f, 1f, o) * br); c.size(1, mix(.15f, 1f, o)) }

        // Her knitting: needles, a very long scarf, the ball that stays behind, and the thread
        val n = knit.bones; knit.seen = s != 8 || true; val b = gran.bones; val on = gran.here.x > .5f
        for (i in 0..1) { val q = B.HAND + i; if (!on) { n.none(i); continue }; val z = i * 2 - 1f; n.reset(i); n.move(i, b.x(q, 0f, .30f, .12f), b.y(q, 0f, .30f, .12f), b.z(q, 0f, .30f, .12f)); if (s == 4) n.turnZ(i, PI.toFloat()); n.turnZ(i, z * mix(.95f + .12f * sin(t * 8.5f + i * 2), -.35f, busy(i, t))); n.turnX(i, .25f) }
        val one = (.5f + .5f * (busy(0, t) - busy(1, t))); val x0 = mix(b.x(B.HAND, 0f, .3f, .15f), b.x(B.HAND + 1, 0f, .3f, .15f), one); val y0 = mix(b.y(B.HAND, 0f, .3f, .15f), b.y(B.HAND + 1, 0f, .3f, .15f), one) - .05f; val z0 = mix(b.z(B.HAND, 0f, .3f, .15f), b.z(B.HAND + 1, 0f, .3f, .15f), one)
        var px = x0; var py = y0; var pz = z0
        for (k in 0..2) { val q = 2 + k; n.reset(q); if (!on) { n.none(q); continue }
            val e = sin(t * 7f - k * 1.3f); val nx: Float; val ny: Float; val nz: Float
            if (s == 7 || s == 9) { nx = px + .10f * e; ny = py - if (k == 0) .75f else .95f; nz = pz + if (k == 0) .28f else -.10f } else if (s == 6) { nx = px + .5f + .2f * e; ny = py - 1.0f; nz = pz - .8f } else { // over the side and off with the wind
                if (k > 0) { n.none(q); continue }; val lx = 4.2f + .3f * e; val ly = 3.2f + .8f * e; val lz = -7.2f; nx = craft.x(0, lx, ly, lz); ny = craft.y(0, lx, ly, lz); nz = craft.z(0, lx, ly, lz) }
            n.reach(q, px, py, pz, nx, ny, nz); n.bend[q * 4 + 3] = if (s < 6) -.55f - .25f * sin(t * 7f - 1f) else .10f * e; px = nx; py = ny; pz = nz }
        n.with(5, craft, 0); n.move(5, -1.02f, back(-1.0f, GZ + .4f) + .42f, GZ + .55f); n.turnX(5, if (t > JUMP) t * 14f * (1 - ease(TWANG - .1f, TWANG, t)) else sin(t * 2f) * .3f); if (s == 7) n.none(5)
        // From the needles to the ball; later it is all that holds the plane
        n.reset(6); n.none(7); val bx = craft.x(0, -1.0f, 2.9f, GZ + .3f); val by = craft.y(0, -1.0f, 2.9f, GZ + .3f); val bz = craft.z(0, -1.0f, 2.9f, GZ + .3f)
        if (s == 7) n.reach(6, x0, y0, z0, x0 - .8f, y0 - 30f, z0 - 3f) else if (s == 8) n.reach(6, bx, by, bz, bx - 1.5f, by + 40f, bz - 3f) else if (s == 9) { val cut = t > SNAP; if (!cut) n.reach(6, bx, by, bz, .3f, 46f, -5f) else { val u = t - SNAP; n.reach(6, bx, by, bz, bx + 1.5f * sin(u * 9f), by + 1.5f * (1 - u) + .3f, bz + .4f); n.reset(7); n.reach(7, .2f, 14f + 26f * u, -4f, .3f, 46f, -5f) }; n.bend[6 * 4 + 2] = if (t in TWANG..SNAP) .35f * sin((t - TWANG) * 60f) * jolt(t, TWANG, .8f) else 0f }
        else { n.reach(6, bx, by, bz, x0, y0, z0); n.bend[6 * 4 + 3] = 0f; n.bend[6 * 4 + 2] = .15f }

        // The sheep has seen worse; and gets a hat
        sheep.seen = s == 9; val e = sheep.bones; if (sheep.seen) { val sx = -5.7f; val sz = 5.0f; val y = lawn(sx, sz); val hit = jolt(t, PLOP, .25f); val up = ease(TWANG - .1f, TWANG + .3f, t); e.reset(0); e.move(0, sx, y - .05f, sz); e.turnY(0, .75f); e.size(0, 1 + .05f * hit, 1 - .10f * hit - .12f * jolt(t, THUD, .3f), 1 + .05f * hit)
            e.copy(0, 1); e.move(1, 1.45f, 2.05f, .25f); e.turnY(1, mix(.35f, .1f, up) - .75f * (1 - up) - .5f * spring(28.72f, 28.95f, t)); e.turnX(1, mix(.25f, -.28f, up) + .25f * hit); e.turnZ(1, .10f * sin(t * 1.7f)); e.copy(1, 2); e.move(2, .07f * sin(t * 9f) * (1 - during(t, TWANG - .2f, TWANG + .7f, .05f)), -.42f - .05f * abs(sin(t * 4.5f)) - .10f * during(t, TWANG, TWANG + .7f, .05f) - .10f * during(t, 29.0f, 29.35f, .04f), .12f)
            if (t < PLOP) { val u = drop(23.35f, PLOP, t); h.reset(0); h.move(0, mix(e.x(1, 0f, .85f, 0f) + 1.5f, e.x(1, 0f, .85f, 0f), u), mix(16f, e.y(1, 0f, .85f, 0f), u), e.z(1, 0f, .85f, 0f)); h.turnZ(0, (1 - u) * 5f); h.size(0, .62f) } else { h.with(0, e, 1); h.move(0, .02f, .80f + .3f * jolt(t, PLOP, .3f) * abs(sin((t - PLOP) * 18f)), -.02f); h.turnZ(0, -.16f); h.size(0, .62f) } }

        // Far below, and then not so far
        meadow.seen = s == 9; val m = quilt.bones; quilt.seen = s == 4 || s == 6 || s == 8 || s == 9; m.reset(0)
        when (s) { 4 -> { m.move(0, 20f, -95f, -150f - 30f * (t - 13.5f)); m.turnY(0, .5f); m.size(0, 40f) }; 6 -> { m.move(0, 0f, -100f, -60f); m.turnY(0, .3f); m.size(0, 40f) }; 8 -> { val u = (t - 21.5f) / 1.8f; m.move(0, 0f, mix(-300f, -75f, u * (.6f + .4f * u)), -30f); m.turnY(0, .8f * u); m.size(0, 26f) }; 9 -> { m.move(0, 10f, -7f, -150f); m.turnX(0, .16f); m.size(0, 17f, 26f, 17f) } }

        // Cotton: a gorge of it in the storm, a sea of it above, a few tufts in the end
        clouds.seen = s != 7 && s != 9; heaven.seen = s == 7 || s == 9; val q = clouds.bones
        for (i in 0 until CLOUDS) { q.reset(i); val r0 = luck(i * 1.7f); val r1 = luck(i * 2.9f + 1); val r2 = luck(i * 4.1f + 2); val side = if (i % 2 == 0) 1f else -1f
            when (s) {
                7 -> { val z = 12f - ((i * 7.3f + t * 3f) % 190f); q.move(i, (r0 - .5f) * (50f - z * 1.1f), -13f - 5f * r1 + z * .02f, z - 14f); q.turnY(i, r2 * 6f); q.size(i, 9f + 9f * r2 - z * .05f, 5f + 5f * r1, 9f) }
                9 -> { if (i < 9) { q.move(i, -75f + i * 19f + 6f * r0 + t * .6f, 34f + 22f * r1, -130f); q.size(i, 11f + 7f * r2, 7f, 6f) } else q.none(i) }
                8 -> { val y = -130f + ((i * 17f + (t - 21.5f) * 120f) % 160f); q.move(i, side * (15f + 34f * r0), y, -26f + 44f * r1); q.turnY(i, r2 * 6f); q.size(i, 7f + 6f * r2, 4f + 3f * r2, 7f); if (i > 13) q.none(i) }
                6 -> { val y = -46f + ((i * 13f + (t - 18.3f) * 46f) % 90f); q.move(i, -46f + 66f * r0, y, -34f - 40f * r1); q.turnY(i, r2 * 6f); q.size(i, 10f + 8f * r2, 7f + 4f * r1, 8f) }
                else -> { val z = 34f - ((i * 6.6f + t * 52f) % 185f); val roof = i % 4; val wide = 11f + 11f * r2 + (if (s == 4) 1.2f * (z + 26f).coerceAtLeast(0f) else .5f * (z + 8f).coerceAtLeast(0f)); q.move(i, if (roof == 3) (r0 - .5f) * 50f else side * (wide + 15f * r0), if (roof == 3) -19f - 8f * r1 - .4f * (z + 8f).coerceAtLeast(0f) else -9f + 26f * r1, z); q.turnY(i, r2 * 6f); q.turnZ(i, (r1 - .5f) * .2f); q.size(i, 8f + 8f * r2, 7f + 5f * r1, 8f + 4f * r0); if (s == 4 && roof == 3) q.move(i, 0f, -2f, 0f) }
            } }
        // Lightning: only for a blink
        val z = bolts.bones; bolts.seen = false; for (b2 in 0..1) z.reset(b2)
        for (i in FLASHES.indices) { val u = t - FLASHES[i]; if (u < 0 || u > .16f || u in .06f..0.085f) continue; bolts.seen = true
            if (i == 1) { z.move(0, craft.x(0, 3f, 5.7f, 0f), craft.y(0, 3f, 5.7f, 0f), craft.z(0, 3f, 5.7f, 0f)); z.turnZ(0, -.25f); z.none(1) } else { z.move(i % 2, if (i % 3 == 0) -24f else 20f, -14f, -62f); z.size(i % 2, 1.5f, 1.5f, 1.5f); z.turnY(i % 2, i * 1f); z.none(1 - i % 2) } }
    }

    private fun weather(f: Frame, t: Float, s: Int) { val q = f.puffs; val storm = s < 7
        if (storm) { // Rain, straight into the face
            for (i in 0 until if (s == 6) 40 else 70) { val u = (t * (1.5f + .5f * luck(i + 3f)) + luck(i * 1.3f)) % 1f; val x = (luck(i * 2.1f) - .5f) * 20f; val y = (luck(i * 3.7f) - .5f) * 14f + 3f; if (s != 6) q.add(Puffs.STREAK, x + 2f * u, y - 5f * u, 13f - 34f * u, .018f, 0xFFBFD4FF.toInt(), 1.5f, .38f * ease(0f, .2f, u) * (1 - u), 0f, .3f, .1f, -.25f, -1.9f) else q.add(Puffs.STREAK, x * 1.6f, y + 14f - 34f * u, 6f + 8f * luck(i + 9f), .03f, 0xFFBFD4FF.toInt(), 1.5f, .4f, 0f, .3f, -.2f, -2.6f, 0f) }
        }
        // The engine smokes from the moment it was hit
        if (t > BOLT && s != 7 && t < SNAP) { val x = craft.x(0, 1.7f, .7f, 4.2f); val y = craft.y(0, 1.7f, .7f, 4.2f); val z = craft.z(0, 1.7f, .7f, 4.2f); val calm = s == 9
            for (i in 0 until 20) { val u = (t * (if (calm) .55f else 1.25f) + i / 20f) % 1f; if (t - BOLT < u / 1.25f) continue; val k = luck(i * 3f); val n = kotlin.math.floor(t * (if (calm) .55f else 1.25f) + i / 20f); val j = luck(i + n * 7f) - .5f
                if (calm) q.add(Puffs.SMOKE, x + 1.9f * ease(0f, .3f, u) + .8f * j * u, y + 5f * u, z - 1f, .25f + .8f * u, 0xFF8A8298.toInt(), .8f, .45f * (1 - u) * ease(0f, .1f, u), k, .4f)
                else if (s == 8 || s == 6) q.add(Puffs.SMOKE, x + 5f * ease(0f, .4f, u) + 2 * j * u, y + 16f * u, z - (if (s == 6) 5f else 2f) * u, .3f + 1.7f * u, 0xFF4A4460.toInt(), .8f, .6f * (1 - u) * ease(0f, .06f, u), k, .4f)
                else { val sy = if (s == 4) -1f else 1f; q.add(Puffs.SMOKE, x + (5.2f + 1.5f * j) * ease(0f, .25f, u) * sy, y - .6f * sy + j * u + 1.2f * u, z - 24f * u, .22f + 1.7f * u, 0xFF4A4460.toInt(), .8f, .60f * (1 - u) * ease(0f, .06f, u), k, .4f) } }
            if (!calm) for (i in 0 until 8) { val u = (t * 3.1f + i / 8f) % 1f; q.add(Puffs.GLOW, x + .5f * u + .2f * sin(i * 3f + t * 20), y + .5f * u * (if (s == 4) -1 else 1), z - 1.6f * u, .34f * (1 - u) + .06f, if (u < .4f) 0xFFFFE08A.toInt() else 0xFFFF6A1E.toInt(), 3f, .7f * (1 - u), soft = .8f) } }
        // The air where the propeller is
        if (s == 0) q.add(Puffs.RING, craft.x(0, 0f, -.85f, 5.1f), craft.y(0, 0f, -.85f, 5.1f), craft.z(0, 0f, -.85f, 5.1f), 2.70f, 0xFFE8D0B0.toInt(), .55f, .13f, t * 5f % 1f, .55f)
        fun stars(at: Float, x: Float, y: Float, z: Float, k: Float, c: Int) { val u = t - at; if (u in 0f..0.35f) for (i in 0 until 10) { val a = i * .628f + at; val r = (.5f + 2f * rush(0f, .3f, u)) * k; q.add(Puffs.STREAK, x + cos(a) * r, y + sin(a) * r, z, .05f * k, c, 5f, 1 - u / .35f, 0f, .3f, cos(a) * .7f * k, sin(a) * .7f * k, 0f) } }
        fun cotton(at: Float, x: Float, y: Float, z: Float, n: Int, k: Float, c: Int, len: Float = .8f) { val u = t - at; if (u in 0f..len) for (i in 0 until n) { val a = i * TAU / n + at; val d = (.6f + 3.2f * rush(0f, len, u)) * k; q.add(Puffs.SMOKE, x + cos(a) * d, y + (.2f + 1.3f * luck(i + at) * u) * k, z + sin(a) * d * .7f, (.45f + .8f * u) * k, c, 1f, .85f * (1 - u / len), luck(i + at), .25f) } }
        when (s) {
            0 -> { val u = t - BOLT; val x = craft.x(0, 3f, 5.5f, 0f); val y = craft.y(0, 3f, 5.5f, 0f); val z = craft.z(0, 3f, 5.5f, 0f); stars(BOLT, x, y, z + 1f, 2.6f, 0xFFFFF0A0.toInt()); if (u in 0f..0.8f) for (i in 0 until 26) { val a = i * 2.4f; val k = luck(i * 1.9f); q.add(Puffs.GLOW, x + cos(a) * 9f * u * k, y + sin(a) * 9f * u * k - 6f * u * u, z + 8f * u * k, .22f * (1 - u), 0xFFFFC040.toInt(), 5f, 1 - u / .8f, soft = .2f) } }
            1 -> stars(STICK, craft.x(0, -SX, 1.0f, 1.6f), craft.y(0, -SX, 1.0f, 1.6f), 2f, .8f, 0xFFFFE9A0.toInt())
            2 -> { stars(PROP, craft.x(0, 0f, -.4f, 5.3f), craft.y(0, 0f, -.4f, 5.3f), 5.6f, .9f, 0xFFFFE9A0.toInt()); stars(5.3f, 0f, 2.0f, 1.0f, .8f, 0xFFFFE9A0.toInt()) }
            3 -> stars(TAIL, craft.x(0, 0f, 1f, -7f), craft.y(0, 0f, 1f, -7f), craft.z(0, 0f, 1f, -7f), 1.8f, 0xFFFFE9A0.toInt())
            7 -> for (i in 0 until 26) q.add(Puffs.GLOW, (luck(i * 5f) - .5f) * 18f + drift(t * .5f, i * 1f), -3f + luck(i * 5f + 1) * 9f + .6f * drift(t * .5f, i + 40f), -3f + luck(i * 5f + 2) * 10f, .05f + .06f * luck(i * 5f + 3), 0xFFFFE2A0.toInt(), 3f, .5f + .5f * sin(t * 2 + i * 9f))
            8 -> for (i in 0 until 44) { val a = i * 2.4f; val r = 6f + 9f * luck(i + 1f); val u = (t * (2f + luck(i + 3f)) + luck(i * 2f)) % 1f; q.add(Puffs.STREAK, cos(a) * r, -22f + 34f * u, sin(a) * r, .022f, 0xFFFFFFFF.toInt(), 1.6f, .4f * ease(0f, .2f, u), 0f, .3f, 0f, 3.2f, 0f) }
            9 -> { stars(TWANG, craft.x(0, -1f, 3f, GZ), craft.y(0, -1f, 3f, GZ), craft.z(0, 0f, 3f, GZ) + 1f, 1.1f, 0xFFFFF0A0.toInt()); stars(PLOP, -4.6f, 3.4f, 6.4f, .5f, 0xFFFFF0A0.toInt()); stars(SNAP, craft.x(0, -1f, 3f, GZ), craft.y(0, -1f, 3f, GZ), 0f, .8f, 0xFFFF6A5A.toInt()); cotton(TWANG, 0f, .3f, 4f, 12, .8f, 0xFFEFF6D8.toInt()); cotton(THUD, 0f, .3f, 2f, 18, 1.35f, 0xFFF2E6C8.toInt(), .9f); stars(WING, -2.8f, 8f, 3f, 1f, 0xFFFFE9A0.toInt()); stars(WING, 2.8f, 8f, 3f, 1f, 0xFFFFE9A0.toInt()); cotton(WING + .4f, 2.5f, .2f, 7.6f, 8, .5f, 0xFFF2E6C8.toInt(), .6f) }
        }
    }
}
