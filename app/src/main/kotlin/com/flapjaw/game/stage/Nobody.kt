package com.flapjaw.game.stage

import com.flapjaw.game.ui.C
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * "Nobody Lives Here": a captain and his rabbit claim an empty planet, which turns out to be somebody's head.
 * The planet is a puppet head [S] times life size; its crown is the ground at height 0, its face looks along +z.
 */
class Nobody : Play(*CUES) {
    companion object {
        /** The captain, the rabbit, the planet. */
        val CUES = arrayOf(intArrayOf(2700, 5100, 7900, 9800, 16050, 17500, 23500, 24900), intArrayOf(5500, 7500, 14300, 15900, 21400, 22900), intArrayOf(12150, 14000, 18700, 21200, 25300, 26750)); const val LENGTH = 27_000
        private const val CAP = 0; private const val CADET = 1; private const val PLANET = 2
        /** How much bigger the planet's head is than the captain's. */
        private const val S = 16f
        private val HITS = floatArrayOf(8.4f, 9.05f, 9.75f)
        private const val LAND = 1.7f; private const val WAKE = 12f; private const val POP = 17.35f; private const val TICKLE = 18.6f; private const val CHOO = 21f; private const val BLOW = .44f; private const val SPLAT = 22.05f; private const val DOWN = 23.15f; private const val AGAIN = 24.45f; private const val EYES = 25f
        private const val FX = .1f; private const val FZ = 6.2f; private const val POLE = 4.2f
        private const val TAN = 0xFFFF9438.toInt(); private const val CRYSTAL = 0xFFE0338E.toInt(); private const val CREAM = 0xFFFFF1D8.toInt(); private const val SUIT = 0xFFF4EFE4.toInt(); private const val ROCKS = 14; private const val SKY = 140f
    }
    private val face = Puppets.FACES[7]
    private val cap = Actor(0xFF1FC4AE.toInt(), 1, 0).apply { dress(paints, 0xFFF2B632.toInt()) }
    private val cadet = Actor(0xFF7CCBF0.toInt(), 4, 3).apply { scale = .8f; dress(paints, 0xFFE8402A.toInt()) }
    private val planet = Actor(TAN, 7, 5).apply { scale = S; headOnly = true
        paints.paint(P.SKIN, TAN, .62f, felt = .25f, bump = .20f).paint(P.GEAR, CRYSTAL, .10f, bump = .01f, glow = .10f).paint(P.TRIM, 0xFFFF7AB8.toInt(), .10f, bump = .01f, glow = .16f).paint(P.NOSE, 0xFFE8402A.toInt(), .35f, bump = .12f).paint(P.INK, 0xFF3A1D4A.toInt(), .8f, felt = 1f, bump = .3f) }
    init { cast.add(cap); cast.add(cadet); cast.add(planet) }
    override val cuts = floatArrayOf(2.5f, 5.3f, 7.7f, 14.1f, 16f, 17.9f, CHOO + BLOW, 22.95f)
    private fun dress(p: FloatArray, trim: Int) { p.paint(P.SUIT, SUIT, .7f, felt = .8f, bump = .2f).paint(P.SHOE, trim, .3f).paint(P.COLLAR, trim, .6f, 0xFFFFD98A.toInt(), if (trim == 0xFFE8402A.toInt()) Pattern.KNIT else 0f, felt = .8f, bump = .2f) }

    // ---- the set ----
    private lateinit var head: Mesh; private lateinit var rocket: Prop; private lateinit var flag: Prop; private lateinit var hammer: Prop; private lateinit var giants: Prop; private lateinit var rocks: Prop
    private lateinit var glassA: Prop; private lateinit var glassB: Prop; private lateinit var packA: Prop; private lateinit var packB: Prop
    override fun body(i: Int) = if (i == PLANET) head else null
    override fun crown(i: Int) = if (i == PLANET) 1.05f else 1.75f
    override fun grain(i: Int) = if (i == PLANET) 3.2f else 1f

    /** x, y, z on the head, width, depth. */
    private val craters = floatArrayOf(.50f, 0f, .30f, .17f, .07f, -.62f, 0f, .42f, .13f, .05f, .20f, 0f, .62f, .07f, .03f, -.30f, 0f, .08f, .12f, .05f, .78f, .62f, 0f, .15f, .06f, -.70f, .74f, 0f, .10f, .04f, .86f, .20f, 0f, .09f, .035f, -.84f, .26f, 0f, .14f, .05f, .06f, .90f, 0f, .06f, .025f, -.30f, -.44f, 0f, .10f, .04f, .52f, -.36f, 0f, .13f, .05f).also { c ->
        for (i in c.indices step 5) if (c[i + 1] == 0f) c[i + 1] = lift(c[i] * S, c[i + 2] * S) / S + face.top else c[i + 2] = -1f }
    private fun dent(o: FloatArray) { for (i in craters.indices step 5) { val cx = craters[i]; val cy = craters[i + 1]; val cz = if (craters[i + 2] < 0) face.front(cx, cy) else craters[i + 2]; val r = craters[i + 3]
        val dx = o[0] - cx; val dy = o[1] - cy; val dz = o[2] - cz; val d = sqrt(dx * dx + dy * dy + dz * dz) / r; if (d > 1.7f) continue
        val l = sqrt(cx * cx + cy * cy + cz * cz); val k = craters[i + 4] / l * (.45f * exp(-((d - 1.05f) / .24f).pow(2)) - (1 - min1(d * d)).pow(1.4f)); o[0] += cx * k; o[1] += cy * k; o[2] += cz * k } }
    private fun min1(x: Float) = if (x > 1) 1f else x
    /** Height of the ground at a place on the crown. */
    private fun lift(x: Float, z: Float): Float { val k = ((abs(x) / S / face.w).pow(face.n) + (abs(z) / S / face.d).pow(face.n)).coerceAtMost(1f); return S * (face.top - .055f) * ((1 - k).pow(1 / face.n) - 1) }

    override fun model(): List<Prop> {
        head = Mesh(Puppets.giant(7, 3, ::dent) {
            val r = java.util.Random(4)
            for (k in 0..4) for (j in 0 until if (k in 1..3) 6 else 4) { val h = if (j == 0) floatArrayOf(.40f, .60f, .76f, .56f, .36f)[k] else .14f + .26f * r.nextFloat(); val a = r.nextFloat() * TAU; val q = if (j == 0) 0f else .10f + .10f * r.nextFloat()
                crystal(B.GEAR + k, if (j == 0 || j % 2 == 0) P.GEAR else P.TRIM, cos(a) * q * 1.3f, -.12f, sin(a) * q * .7f, if (j == 0) .135f else .045f + .04f * r.nextFloat(), h + .12f, cos(a) * q * 1.6f + (r.nextFloat() - .5f) * .1f, sin(a) * q * .9f, a) }
            dim(B.HEAD, P.SKIN) { x, y, z -> var s = 1f; for (i in craters.indices step 5) { val cz = if (craters[i + 2] < 0) face.front(craters[i], craters[i + 1]) else craters[i + 2]; val d = sqrt((x - craters[i]).pow(2) + (y - craters[i + 1]).pow(2) + (z - cz).pow(2)) / craters[i + 3]; s *= mix(.55f, 1f, ease(.2f, 1f, d)) }; s }
        })
        rocket = Prop(Clay().apply {
            lathe(0, 0, floatArrayOf(.0f, .9f, .75f, .95f, 1.25f, 1.7f, 1.6f, 3.1f, 1.55f, 4.5f, 1.22f, 5.7f, 1.0f, 6.2f), nu = 40, soft = 5)
            lathe(0, 1, floatArrayOf(1.02f, 6.1f, .98f, 6.35f, .72f, 7.0f, .36f, 7.7f, .16f, 8.0f, 0f, 8.05f), nu = 40, soft = 5); lathe(0, 1, floatArrayOf(1.50f, 2.2f, 1.56f, 2.22f, 1.63f, 2.6f, 1.55f, 2.62f), nu = 40, soft = 3)
            set(0f, 8.2f, 0f); ball(0, 2, .20f)
            set(); lathe(0, 3, floatArrayOf(.3f, .95f, .62f, .85f, .78f, .35f, .92f, .1f, .8f, .1f, .5f, .7f, 0f, .8f), nu = 28, soft = 3)
            for (k in 0..2) { val a = k * TAU / 3 + .5f; val c = cos(a); val s = sin(a); set(); tube(0, 1, floatArrayOf(c * 1.2f, 2.3f, s * 1.2f, c * 2.1f, 1.7f, s * 2.1f, c * 2.5f, .75f, s * 2.5f, c * 2.55f, .12f, s * 2.55f), 14, 18, 3.6f) { t -> .15f + .07f * sin(t * 3.1f) }; set(c * 2.55f, .1f, s * 2.55f); ball(0, 2, .34f, .16f, nu = 16, nv = 8) }
            set(.35f, 4.1f, 1.48f, rx = 1.57f - .12f, ry = 0f); sheet(0, 2, 32, 10) { u, v, o -> val a = u * TAU; val b = v * TAU; val q = .62f + .13f * cos(b); o[0] = q * cos(a); o[1] = .13f * sin(b); o[2] = q * sin(a) }
            set(.35f, 4.08f, 1.36f, rx = -.12f); ball(0, 4, .60f, .60f, .22f, 24, 12)
            for (k in 0..6) { val a = k * TAU / 7; set(cos(a) * 1.28f, 5.55f, sin(a) * 1.28f); ball(0, 2, .09f, nu = 10, nv = 6) }
            shade(0, 0f, .2f, 0f, 1.6f, .6f)
        }.fire(), 1, paints(5).paint(0, CREAM, .30f, bump = .03f).paint(1, 0xFFE8402A.toInt(), .22f, bump = .03f).paint(2, 0xFFF0B24A.toInt(), .25f, metal = 1f).paint(3, 0xFF4A4258.toInt(), .35f, metal = .8f).paint(4, 0xFF1B4C7A.toInt(), .06f, bump = 0f, glow = .15f))
        flag = Prop(Clay().apply {
            lathe(0, 0, floatArrayOf(0f, 0f, .03f, .1f, .07f, .5f, .075f, 2.5f, .07f, POLE, 0f, POLE), nu = 12, soft = 3); set(0f, POLE + .08f, 0f); ball(0, 1, .17f, nu = 16, nv = 10)
            fun wave(o: FloatArray) { o[2] += .07f * sin(o[1] * 8f + 1) * o[1].coerceIn(0f, 1f) }
            set(); warp = { wave(it) }; for (s in intArrayOf(-1, 1)) sheet(1, 2, 16, 26) { u, v, o -> val x = (u * 2 - 1) * s; val y = v * 2 - 1; o[0] = .36f * x * (1 - .05f * y.pow(8)); o[1] = .5f + .5f * y * (1 - .05f * x.pow(8)); o[2] = s * .020f * (1 - max(abs(x), abs(y)).pow(3)) }
            // His own portrait: hat, eyes and a very pleased smile, on both sides
            for (s in intArrayOf(-1, 1)) { fun disc(x: Float, y: Float, rx: Float, ry: Float, paint: Int, z: Float = .040f) { set(x, y, s * z); ball(1, paint, rx, ry, .012f, 36, 14) }
                disc(.05f, .5f, .24f, .24f, 3, .026f); disc(-.10f, .5f, .032f, .31f, 4); disc(-.19f, .5f, .11f, .18f, 4); disc(.0f, .41f, .055f, .045f, 4); disc(.0f, .59f, .055f, .045f, 4)
                set(0f, 0f, s * .042f); tube(1, 4, floatArrayOf(.10f, .36f, 0f, .19f, .44f, 0f, .19f, .56f, 0f, .10f, .64f, 0f), 6, 12) { .018f } }
            warp = null
        }.fire(), 2, paints(5).paint(0, 0xFFF0B24A.toInt(), .25f, metal = 1f).paint(1, 0xFFE8402A.toInt(), .2f).paint(2, 0xFFF7B32B.toInt(), .75f, felt = .9f, bump = .2f).paint(3, 0xFF1FC4AE.toInt(), .6f, felt = .6f).paint(4, C.INK, .6f, felt = .5f))
        hammer = Prop(Clay().apply { lathe(0, 0, floatArrayOf(0f, -.6f, .10f, -.55f, .11f, 0f, .09f, 2.2f, 0f, 2.25f), nu = 12, soft = 3)
            set(0f, 2.1f, 0f, rz = TAU / 4); lathe(0, 1, floatArrayOf(0f, -.85f, .50f, -.84f, .60f, -.72f, .56f, -.5f, .52f, 0f, .56f, .5f, .60f, .72f, .50f, .84f, 0f, .85f), nu = 28, soft = 3); for (s in intArrayOf(-1, 1)) { set(s * .52f, 2.1f, 0f, rz = TAU / 4); lathe(0, 2, floatArrayOf(.50f, -.1f, .60f, -.08f, .60f, .08f, .50f, .1f), nu = 28, soft = 3) }
        }.fire(), 1, paints(3).paint(0, 0xFF9A5B2C.toInt(), .5f, bump = .12f).paint(1, 0xFFE8402A.toInt(), .25f).paint(2, 0xFFF0B24A.toInt(), .25f, metal = 1f))
        giants = Prop(Clay().apply { ball(0, 0, 1f, nu = 56, nv = 36); for (up in 0..1) sheet(0, 1, 96, 6, round = false) { u, v, o -> val a = (if (up == 1) -u else u) * TAU; val q = mix(1.35f, 2.15f, v); o[0] = q * cos(a); o[1] = .004f * (up * 2 - 1); o[2] = -q * sin(a) }
            for ((i, m) in listOf(floatArrayOf(0f, 0f, 0f, 1f)).withIndex()) { set(m[0], m[1], m[2]); ball(1 + i, 2, m[3], nu = 28, nv = 18) } }.fire(), 2,
            paints(3).paint(0, 0xFF3FC7D8.toInt(), .8f, 0xFFB8F0E0.toInt(), Lens.BANDS, felt = .2f, bump = .04f).paint(1, 0xFFFFD9A0.toInt(), .6f, 0xFFE88A5A.toInt(), 0f, felt = .2f, glow = .10f).paint(2, 0xFFD9C8F5.toInt(), .8f, bump = .3f), shades = false)
        rocks = Prop(Clay().apply { for (b in 0 until ROCKS) { set(); sheet(b, b % 2, 12, 8) { u, v, o -> val a = u * TAU; val c = (v - .5f) * TAU / 2; val r = 1f + .22f * sin(a * 2 + b) * cos(c) + .16f * sin(c * 5 + b * 2); o[0] = r * cos(c) * cos(a); o[1] = .7f * r * sin(c); o[2] = r * cos(c) * sin(a) } } }.fire(), ROCKS,
            paints(2).paint(0, 0xFFE07A2C.toInt(), .8f, felt = .4f, bump = .3f).paint(1, 0xFFB5525A.toInt(), .8f, felt = .4f, bump = .3f))
        fun glass(ears: Boolean) = Prop(Clay().apply { set(0f, .40f, .02f); ball(0, 0, 1.44f, 1.50f, 1.36f, 40, 26, 2.15f); if (ears) for (i in 1..2) { set(0f, .55f, .03f); ball(i, 0, .36f, .92f, .30f, 22, 18, 2.4f) } }.fire(), 3, paints(1).paint(0, 0xFFBFE9FF.toInt(), .05f, pattern = Lens.GLASS, bump = 0f), shades = false, glass = true)
        glassA = glass(false); glassB = glass(true)
        fun pack(color: Int) = Prop(Clay().apply { set(0f, 1.24f, .02f); sheet(0, 0, 40, 10) { u, v, o -> val a = u * TAU; val b = v * TAU; val q = .80f + .13f * cos(b); o[0] = q * cos(a); o[1] = .11f * sin(b); o[2] = q * sin(a) }
            set(0f, .80f, -.72f); box(1, 1, .50f, .48f, .24f, .14f); for (s in intArrayOf(-1, 1)) { set(s * .30f, .85f, -.98f); ball(1, 2, .19f, .46f, .19f, 16, 12, 2.6f) }
            set(.42f, 1.2f, -.8f); lathe(1, 0, floatArrayOf(.03f, 0f, .025f, 1.5f, 0f, 1.5f), nu = 8, soft = 2); set(.42f, 2.75f, -.8f); ball(1, 3, .10f, nu = 14, nv = 8) }.fire(), 2,
            paints(4).paint(0, 0xFFF0B24A.toInt(), .22f, metal = 1f).paint(1, SUIT, .6f, felt = .5f, bump = .15f).paint(2, color, .25f).paint(3, 0xFFFF5A3C.toInt(), .3f, glow = 1.6f))
        packA = pack(0xFFF2B632.toInt()); packB = pack(0xFFE8402A.toInt())
        return listOf(rocket, flag, hammer, giants, rocks, packA, packB, glassA, glassB)
    }
    /** Six flat faces up to the shoulder, six to the tip, so that light breaks on every edge. */
    private fun Clay.crystal(bone: Int, paint: Int, x: Float, y: Float, z: Float, r: Float, h: Float, lx: Float, lz: Float, turn: Float) { set()
        for (k in 0..5) { val a0 = -(k * TAU / 6 + turn); val a1 = -((k + 1) * TAU / 6 + turn)
            fun at(u: Float, a: Float, b: Float, r0: Float, r1: Float, t0: Float, t1: Float, v: Float, o: FloatArray) { val q = mix(r0, r1, v); val t = mix(t0, t1, v); o[0] = x + lx * t + q * mix(cos(a), cos(b), u); o[1] = y + h * t; o[2] = z + lz * t + q * mix(sin(a), sin(b), u) }
            sheet(bone, paint, 1, 1, round = false) { u, v, o -> at(u, a0, a1, r * .82f, r, 0f, .72f, v, o) }; sheet(bone, paint, 1, 1, round = false) { u, v, o -> at(u, a0, a1, r, r * .06f, .72f, 1f, v, o) } } }

    // ---- acting ----
    private fun raise(t: Float): Float { var m = 0f; for (h in HITS) m = max(m, ease(h - .56f, h - .2f, t) * (1 - drop(h - .13f, h, t)) * (if (t > h) 0f else 1f)); return m }
    private fun blows(t: Float, len: Float): Float { var s = 0f; for (h in HITS) s += jolt(t, h, len); return s }
    /** He is too short for the pole, so he jumps for every blow. */
    private fun hop(t: Float): Float { var m = 0f; for (i in 0..2) { val h = HITS[i]; m = max(m, (POLE - sunk(h - .01f) - 1.55f) * rush(h - .36f, h - .08f, t) * (1 - drop(h + .02f, h + .24f, t))) }; return m }
    private fun sunk(t: Float): Float { var s = .85f; for (i in 0..2) s += (.25f + .13f * i) * ease(HITS[i], HITS[i] + .04f, t); return s }
    private fun inhale(t: Float) = .45f * ease(18.95f, 19.5f, t) * (1 - ease(19.5f, 19.7f, t)) + 1f * ease(19.75f, 20.7f, t) * (1 - ease(CHOO - .06f, CHOO + .02f, t))

    override fun act(i: Int, a: Actor, t: Float) { when (i) { CAP -> captain(a, t); CADET -> rabbit(a, t); else -> giant(a, t) } }

    private fun captain(a: Actor, t: Float) {
        val j = jaws[CAP]; a.here.jump(if (t < 2.5f) 0f else 1f); a.tipX = 0f; a.tipZ = 0f; a.flat = 1f; a.on = ground; a.onBone = 0
        when {
            t < 5.3f -> { // Strides out of the rocket like a statue of himself
                a.turned = 0f; a.walk(t, 2.1f, 3.0f, -3.1f, 3.3f, -1.2f, 5.4f, lift(-1.2f, 5.4f)); val p = spring(2.9f, 3.3f, t); a.bow.to = -.10f * p; a.arm(1, 1.30f, 1.55f + .25f * sin(t * 3.1f) * p, .55f, .9f, 0f, p); a.arm(0, .98f, 1.35f, .55f, .3f, 0f, 1f); a.face(.08f, -.06f, .62f, .6f); a.watch(4f * sin(t * 1.4f), 5f, 20f, .5f * p); a.nod.to -= .12f * p }
            t < 7.7f -> { a.stand(-1.3f, lift(-1.3f, 5.4f), 5.4f, .1f); a.arm(0, .98f, 1.35f, .55f, .3f); a.arm(1, .72f, .86f, .42f, 4.0f); a.watch(-20f, 9f, 9f); a.face(.05f, -.05f, .5f, .5f) }
            t < 14.1f -> { val r = raise(t + .06f); val b = blows(t, .25f); val shock = ease(10.15f, 10.35f, t)
                a.stand(-1.75f + .45f * hop(t), lift(-1.75f, 5.3f) + hop(t), 5.3f, .30f * (1 - shock)); val low = 1 - ease(9.95f, 10.2f, t)
                a.arm(0, mix(.35f, 1.5f, r), mix(1.5f, 2.2f, r), mix(1.6f, .5f, r), mix(-.6f, .5f, r), 0f, low); a.arm(1, 1.25f, mix(1.0f, 2.2f, max(r, .3f * hop(t))), .5f, 1.2f, 0f, low)
                a.bow.to = mix(.20f, -.22f, r) * low; a.squash.to = .10f * r - .10f * b; a.watch(FX, 2.6f, FZ, .8f * low); a.face(.04f, -.22f, .8f, .4f)
                if (shock > 0) { a.watch(1.6f, .2f, 9f, shock); a.arm(0, 1.05f, .85f, .5f, 1.4f, 0f, shock); a.arm(1, 1.05f, .85f, .5f, 1.4f, 0f, shock); a.face(.14f, .35f, 1.05f, 0f, shock); a.shiver(t, shock * (1 - ease(10.9f, 11.2f, t))) }
                if (t > WAKE + .3f) { a.watch(0f, -8f, 16f); a.arm(0, .5f, 1.3f, .9f, .1f); a.arm(1, .5f, 1.3f, .9f, .1f); a.shiver(t, 1f) } }
            t < 16f -> { a.stand(-1.5f, lift(-1.5f, 5.3f), 5.3f, .25f); val p = during(t, 14.75f, 16f, .15f); a.face(.12f, .2f, 1f, .1f); a.watch(4f, 2.4f, 13f); a.show(1, 2.2f, 1.6f, 5.4f, p); a.arm(1, .5f, 1.2f, .9f, .1f, 0f, 1 - p); a.arm(0, .72f, 1.0f, .55f, 3.6f); a.bow.to = -.06f * p; a.nod.to += .1f * sin(t * 9f) * p }
            t < 17.9f -> { val pull = ease(16.55f, 16.9f, t); val out = ease(POP - .02f, POP + .08f, t); a.stand(-1.1f, lift(-1.1f, 5.9f), 5.9f, .35f)
                a.face(.13f, .30f, .95f, .9f * (1 - pull)); a.watch(0f, -1f, 22f, 1 - pull); a.arm(0, .72f, 1.02f, .85f, .9f); a.arm(1, .72f, 1.02f, .85f, .9f)
                if (pull > 0) { val strain = pull * (1 - out); a.watch(FX, 1.5f, FZ, pull); a.arm(0, .10f, .95f, 1.05f, 1.2f, 0f, pull); a.arm(1, .85f, 1.15f, .95f, 1.3f, 0f, pull); a.squash.to = -.16f * strain + .05f * sin(t * 31f) * strain; a.lean.to = .10f * strain; a.face(-.02f, -.3f, .4f, 0f, strain); a.shiver(t, 1.3f * strain) }
                if (out > 0) { a.tipX = -.55f * rush(POP, POP + .35f, t) * (1 - ease(17.75f, 17.9f, t) * .3f); a.arm(0, 1.2f, 2.1f, .5f, .3f); a.arm(1, 1.2f, 2.1f, .5f, .3f); a.watch(0f, 12f, 12f); a.face(.15f, .3f, 1.1f, 0f) } }
            t < cuts[6] -> { val w = inhale(t); a.stand(-2.4f, lift(-2.4f, 5f), 5f, 0f); a.arm(0, .6f, 1.9f, .5f, .2f); a.arm(1, .6f, 1.9f, .5f, .2f); a.shiver(t, 1f); a.watch(0f, -6f, 16f); a.face(.15f, .4f, 1.1f, 0f)
                if (t > CHOO) { val u = (t - CHOO) / BLOW; a.stand(-2.4f - 3 * u, 2f + 16f * u, 5f + 26 * u); a.tipZ = 5f * u } else a.lean.to = .1f * w }
            t < 22.95f -> { a.on = null; val u = ((t - cuts[6]) / (SPLAT - cuts[6])).coerceIn(0f, 1f); val hit = ease(SPLAT, SPLAT + .04f, t); val slide = ease(SPLAT + .25f, 23.1f, t)
                a.stand(mix(9f, .15f, u), SKY - 2.45f + mix(6f, 0f, u) + 7f * u * (1 - u) - 1.3f * slide, mix(-46f, 3.2f, u * u * (1.6f - .6f * u)), 0f); a.tipZ = (1 - u) * -15f + .28f + .10f * slide; a.flat = mix(1f, .30f, hit) + .12f * jolt(t, SPLAT + .04f, .3f) * sin((t - SPLAT) * 40f)
                a.arm(0, 1.35f, 2.2f, .4f, .4f); a.arm(1, 1.35f, 2.0f, .4f, .6f); a.face(.15f, .3f, 1.1f, 0f); if (hit > 0) { a.face(.0f, .3f, .55f, 0f); a.gazeX.to = .7f * sin(t * 9f) } }
            else -> { a.onBone = 1; val fall = drop(22.8f, DOWN, t); val up = ease(DOWN + .28f, DOWN + .5f, t); a.stand(0f, 16f * (1 - fall), 0f, .22f); a.flat = 1f
                a.squash.to = -.30f * jolt(t, DOWN, .5f); if (t < DOWN) { a.tipZ = .4f * (1 - fall); a.arm(0, 1.3f, 2.3f, .3f, .3f); a.arm(1, 1.3f, 2.3f, .3f, .3f); a.face(.15f, .3f, 1.1f, 0f) }
                else { val p = up * (1 - ease(EYES + .5f, EYES + .7f, t)); a.roll.to += .22f * sin(t * 13f) * jolt(t, DOWN, .9f); a.bow.to = -.09f * p; a.nod.to -= .10f * p; a.face(.07f, -.06f, .62f, .7f); a.arm(0, .75f, .85f, .42f, 4.0f)
                    val r = ease(AGAIN - .42f, AGAIN - .15f, t) * (1 - drop(AGAIN - .1f, AGAIN, t)); a.arm(1, 1.02f, mix(1.15f, 2.5f, r), .75f, .5f); a.watch(4f * sin(t * 2f), 4f, 20f, .4f)
                    if (t > EYES + .55f) { val k = ease(EYES + .55f, EYES + .75f, t); a.face(.15f, .4f, 1.1f, 0f, k); a.gazeX.to = .9f; a.shiver(t, k); a.arm(0, .3f, 1.15f, 1.0f, -.4f, 0f, k) } } }
        }
        a.speak(j, heat[CAP])
    }

    private fun rabbit(a: Actor, t: Float) {
        val j = jaws[CADET]; a.here.jump(if (t < 2.5f) 0f else 1f); a.tipX = 0f; a.tipZ = 0f; a.on = ground; a.onBone = 0; a.droop.to = .35f
        fun hold(k: Float = 1f) { a.arm(0, .22f, 1.12f, 1.0f, -.5f, .25f, k); a.arm(1, .22f, 1.12f, 1.0f, -.5f, .25f, k) }
        when {
            t < 5.3f -> { a.turned = 0f; a.walk(t, 3.4f, 4.7f, -5.2f, 6.2f, -3.9f, 5.2f, lift(-3.9f, 5.2f), .7f); hold(1 - during(t, 3.5f, 4.5f)); a.watch(6f * sin(t * 2.6f), 3f, 14f); a.face(.1f, .42f, 1.05f, 0f); a.shiver(t, .8f) }
            t < 7.7f -> { a.stand(2.2f, lift(2.2f, 5f), 5f, -.1f); val p = during(t, 6.1f, 7.5f, .2f); a.face(.13f, .45f, 1.08f, 0f); hold(); a.show(0, .6f, -1.5f, 7.5f, p); a.watch(1.6f, .4f, 11f, p); if (p < .5f) a.watch(-1f, 2f, 9f, .6f); a.squash.to = -.05f + .06f * sin((t - 5.3f) * 4.2f); a.shiver(t, .8f); a.droop.to = .1f }
            t < 14.1f -> { val b = blows(t, .5f); a.stand(3.7f, lift(3.7f, 4.9f) + .9f * b * (1 - b) * 1.6f, 4.9f, -.25f); hold(); a.watch(FX, 1.8f, FZ); a.face(.12f, .45f, 1.05f, 0f); a.shut(ease(.25f, .6f, raise(t)) * .0f + ease(.35f, .7f, b)); a.shiver(t, 1f)
                if (t > 10.2f) { a.watch(-1.4f, 2.4f, 6f); a.arm(0, .9f, 1.7f, .5f, .3f); a.arm(1, .9f, 1.7f, .5f, .3f); a.droop.to = -.3f } ; if (t > WAKE + .3f) { a.watch(0f, -8f, 16f); a.shut(.0f) } }
            t < 16f -> { a.stand(3.5f, lift(3.5f, 5.3f), 5.3f, -.25f); val p = during(t, 14.35f, 15.95f, .12f); a.face(.13f, .35f, 1.1f, .1f); a.watch(0f, -5f, 20f, 1 - p * .5f); a.show(0, -1.5f, 1.9f, 5.6f, p); a.arm(1, 1.2f, 1.7f + .2f * sin(t * 17f), .4f, .4f, 0f, p); a.squash.to = .05f + .05f * sin(t * 15f) * p; a.droop.to = -.2f }
            t < 17.9f -> { a.stand(3.6f, lift(3.6f, 4.9f), 4.9f, -.3f); hold(); a.watch(-.6f, 1.6f, 6f); a.face(.12f, .42f, 1.05f, 0f); a.shiver(t, .7f); if (t > POP) { a.watch(0f, 12f, 12f); a.arm(0, .9f, 1.8f, .5f, .3f); a.arm(1, .9f, 1.8f, .5f, .3f) } }
            t < cuts[6] -> { a.stand(2.4f, lift(2.4f, 5f), 5f, 0f); a.arm(0, .6f, 1.9f, .5f, .2f); a.arm(1, .6f, 1.9f, .5f, .2f); a.shiver(t, 1f); a.face(.15f, .4f, 1.1f, 0f); if (t > CHOO) { val u = (t - CHOO) / BLOW; a.stand(2.4f + 4 * u, 2f + 13f * u, 5f + 26 * u); a.tipZ = -6f * u } }
            t < 22.95f -> { a.on = null; val u = t - cuts[6]; a.stand(-2.7f + .5f * u, SKY - 1.2f + 1.0f * sin(u * 1.7f), -12f + 7.5f * rush(0f, 1.6f, u), 0f); a.tipZ = u * 5.4f; a.arm(0, 1.25f, 1.7f + .55f * sin(t * 23f), .3f, .6f); a.arm(1, 1.25f, 1.7f - .55f * sin(t * 23f), .3f, .6f); a.face(.15f, .45f, 1.1f, 0f); a.droop.to = -.4f; a.gait = 1f; a.pace = t * 20f }
            else -> { a.onBone = 2; a.gait = 0f; val fall = drop(23.1f, 23.75f, t); val on = t > 23.75f; val open = rush(EYES, EYES + .5f, t); a.stand(0f, 15f * (1 - fall), 0f, -.35f); if (!on) { a.tipZ = -2.5f * (1 - fall); a.arm(0, 1.2f, 2.1f, .3f, .3f); a.arm(1, 1.2f, 2.1f, .3f, .3f); a.face(.15f, .4f, 1.1f, 0f) }
                else { a.squash.to = -.28f * jolt(t, 23.75f, .5f); hold(1 - open); a.arm(0, 1.2f, 2.0f, .4f, .4f, 0f, open); a.arm(1, 1.2f, 2.0f, .4f, .4f, 0f, open); a.watch(-8f, 1.2f, 16f); a.face(.13f, .42f, 1.05f, 0f); a.shiver(t, .8f); a.droop.to = mix(.4f, -.3f, open) } }
        }
        a.speak(j, heat[CADET])
    }

    private fun giant(a: Actor, t: Float) {
        val j = jaws[PLANET]; a.stand(0f, -S * (1.24f + face.chin * .93f + face.top), -S * .08f, 0f)
        a.nod.to = 0f; a.roll.to = 0f; a.yaw.to = 0f; a.lean.to = 0f; a.bow.to = 0f; a.twist.to = 0f; a.squash.to = 0f; a.gazeX.to = 0f; a.gazeY.to = 0f
        val awake = if (t < 22f) ease(WAKE, WAKE + .1f, t) else ease(EYES, EYES + .1f, t)
        // Asleep: the ground goes up and down with every breath
        val sleep = 1 - awake; a.squash.to = .016f * sin((t - 5.3f) * 4.2f) * sleep; a.shut(sleep); if (sleep > .5f) a.face(0f, .05f, .6f, .5f)
        a.squash.v -= if (t < 11f) blows(t, .12f) * .05f else 0f
        val groan = during(t, 10.2f, WAKE, .1f); a.floor.x += .10f * sin(t * 61f) * groan; a.browA.to = mix(a.browA.to, -.35f, groan); for (i in 0..1) a.browY[i].to = mix(a.browY[i].to, -.03f, groan)
        if (awake > 0 && t < 22f) {
            a.face(.03f, -.28f, .86f, 0f); val peek = during(t, 12.35f, 17.9f, .2f); a.gazeY.to = 1.0f * peek; a.gazeX.to = -.25f * peek; a.browY[1].to = .10f * peek
            if (t > 17.6f) { val fly = flagAt(t, 1); val cross = ease(18.3f, TICKLE, t); a.gazeX.to = (flagAt(t, 0) / 9f) * (1 - cross); a.gazeY.to = mix((fly + 9f) / 6f, -.95f, cross).coerceIn(-1f, 1f); a.face(.08f, .15f, 1f, 0f)
                val w = inhale(t); a.nod.to = -.20f * w; a.squash.to = .05f * w; a.shut(ease(.35f, .9f, w)); a.face(.10f, .5f, 1f, 0f, w); a.puff.to = .8f * w; if (t in TICKLE..18.95f) a.roll.to = .02f * sin(t * 40f)
                if (t > CHOO - .02f) { a.nod.to = .16f; a.squash.to = -.10f; a.shut(1f); a.face(-.02f, -.5f, 1f, 0f) }
                a.jaw.to = max(a.jaw.to, if (t > CHOO - .02f) 1.1f else .45f * w) } }
        if (t > 22f && awake > 0) { val up = ease(EYES, EYES + .35f, t); val w = ease(25.6f, 26.75f, t); a.face(.03f + .07f * w, mix(-.1f, .5f, w), .95f, 0f); a.gazeY.to = -.45f * up; a.gazeX.to = 0f; a.nod.to = -.10f * w; a.puff.to = .6f * w; a.squash.to = .04f * w; a.jaw.to = max(a.jaw.to, .5f * w) }
        a.nod.to -= j * .03f; a.squash.to += j * .010f
    }

    // ---- the picture ----
    /** Frames to stand on: 0 the crown, 1 the tip of the nose, 2 an eyelid; upright and not scaled. */
    private val ground = Bones(3)
    private fun frameOn(b: Int, part: Int, x: Float, y: Float, z: Float, upright: Float) { val g = planet.bones; val m = ground.m; val o = b * 12; val p = part * 12
        for (c in 0..2) { val l = sqrt(g.m[p + c] * g.m[p + c] + g.m[p + 4 + c] * g.m[p + 4 + c] + g.m[p + 8 + c] * g.m[p + 8 + c]).coerceAtLeast(1e-5f); for (r in 0..2) m[o + r * 4 + c] = g.m[p + r * 4 + c] / l }
        m[o + 3] = g.x(part, x, y, z); m[o + 7] = g.y(part, x, y, z); m[o + 11] = g.z(part, x, y, z); if (upright != 0f) ground.turnX(b, upright) }

    /** The flag while it flutters from the crown down to the nose: x, y, z of its foot, and how it leans. */
    private fun flagAt(t: Float, k: Int): Float { val u = ((t - 17.75f) / (TICKLE - 17.75f)).coerceIn(0f, 1f); return when (k) { 0 -> 3.4f * sin(u * 9f) * (1 - u); 1 -> mix(3f, -12.6f, u * u * (3 - 2 * u)); 2 -> mix(14f, 17.2f, u); else -> 1.5f + .7f * cos(u * 9f) * (1 - u) } }

    override fun picture(f: Frame, t: Float) {
        val wide = t in 10.75f..14.1f || t in 17.9f..cuts[6] || t >= 22.95f; val space = t >= cuts[6] && t < 22.95f
        planet.pose(); frameOn(0, B.HEAD, 0f, face.top, 0f, 0f); frameOn(1, B.HEAD, 0f, face.noseY + face.nose * .94f, face.front(0f, face.noseY) + face.nose * .50f, 0f); frameOn(2, B.LID + 1, .10f, .72f, .80f, 0f)
        cap.pose(); cadet.pose()
        f.sky(0, 0xFF0B1440.toInt(), .55f, 1f); f.sky(1, 0xFF142A6E.toInt(), .7f, .8f); f.sky(2, 0xFF0A0F30.toInt(), .5f, .9f); f.sky(5, 0xFF1C8FB0.toInt(), .55f, .75f); f.sky(6, 0xFFC23A9A.toInt(), .50f, .70f); f.sun(-.7f, .62f, -.5f, .02f, 0xFFFFE2B0.toInt(), 0f, 0f)
        camera(f, t); lights(f, t, wide, space); props(f, t); air(f, t)
        if (t > 26.75f) f.fade = ease(26.75f, 26.88f, t); if (t < .25f) f.fade = 1 - ease(0f, .25f, t)
        f.flash = .55f * jolt(t, CHOO, .16f)
    }

    private fun camera(f: Frame, t: Float) { when {
        t < 2.5f -> { val u = rush(.1f, LAND + .1f, t); f.look(4.2f, 1.0f, 19f, -4.4f, max(13f, rocketY(t) + 4.5f), 3f, .40f); f.to(u, 2.6f, 1.3f, 17f, -2.6f, 3.6f, 3.5f, .36f); f.hand(t, .006f); f.shake(t, .03f * jolt(t, LAND, .6f) + .003f * (1 - u)); f.blur = .004f }
        t < 5.3f -> { val u = ease(2.5f, 5.6f, t); f.look(.8f, .9f, 15.5f, -2.0f, 2.35f, 5f, .30f); f.to(u, .3f, 1.0f, 14f, -1.5f, 2.3f, 5f, .28f); f.hand(t, .006f); f.blur = .02f }
        t < 7.7f -> { val u = ease(5.3f, 7.8f, t); val b = .6f * ground.y(0, 0f, 0f, 0f); f.look(4.6f, 2.6f + b, 12.2f, 1.9f, 1.55f + b, 5f, .29f); f.to(u, 4.0f, 2.4f + b, 11.6f, 1.9f, 1.6f + b, 5f, .26f); f.hand(t, .008f); f.blur = .02f }
        t < 10.75f -> { val u = ease(9.9f, 10.35f, t); f.look(3.0f, .45f, 14.2f, .3f, 2.75f, 5.6f, .37f); f.to(u, .5f, 1.9f, 16.5f, .7f, 1.9f, 5.2f, .27f); f.hand(t, .008f); f.shake(t, .035f * blows(t, .35f) + .012f * ease(10.2f, 10.4f, t)); f.blur = .016f * (1 - u) }
        t < 14.1f -> { val u = ease(10.75f, 12.0f, t); f.look(.5f, 1.9f, 16.5f, .7f, 1.9f, 5.2f, .27f); f.to(u, 0f, -10f, 62f, 0f, -9.3f, 6f, .40f); val v = ease(12.2f, 14.2f, t); if (t > 12.2f) f.to(v, 1.5f, -9.5f, 57f, 0f, -9.3f, 6f, .40f); f.shake(t, .010f * (1 - u) + .012f * jolt(t, WAKE, .5f)); f.hand(t, .003f) }
        t < 16f -> { val u = ease(14.1f, 16f, t); f.look(.2f, 1.7f, 15.8f, .85f, 1.85f, 5.2f, .30f); f.to(u, 1.4f, 1.7f, 14.9f, .95f, 1.85f, 5.2f, .30f); f.hand(t, .010f); f.blur = .016f }
        t < 17.9f -> { val u = ease(16f, 17.2f, t); f.look(1.6f, 1.6f, 14.2f, -.5f, 1.9f, 5.8f, .28f); f.to(u, 1.3f, 1.1f, 13.6f, -.4f, 2.0f, 5.8f, .28f); if (t > POP) f.to(rush(POP, 17.85f, t), 1.3f, .8f, 14.5f, -.2f, 3.4f, 6f, .36f); f.hand(t, .008f); f.blur = .016f }
        t < cuts[6] -> { val u = ease(18.9f, 20.9f, t); f.look(0f, -7f, 46f, 0f, -10.5f, 10f, .36f); f.to(u, 0f, -12.5f, 40f, 0f, -13f, 10f, .44f); f.shake(t, .003f * inhale(t) + .06f * jolt(t, CHOO, .8f)); f.hand(t, .004f); f.blast = .22f * jolt(t, CHOO, .7f) }
        t < 22.95f -> { f.look(0f, SKY + .4f, 8f, .15f, SKY + .4f, -5f, .42f); f.hand(t, .03f); f.shake(t, .02f * jolt(t, SPLAT, .4f)); f.tilt += .25f * sin(t * 1.1f); f.focus = 6f }
        else -> { val u = ease(24.95f, 25.6f, t); f.look(6.5f, -8.2f, 34f, 1.1f, -9.3f, 14f, .27f); f.to(u, .8f, -11f, 46f, 0f, -12.2f, 12f, .42f); if (t > 25.6f) f.to(ease(25.5f, 27.2f, t), .8f, -13f, 38f, 0f, -13f, 12f, .42f); f.hand(t, .004f); f.shake(t, .03f * jolt(t, DOWN, .4f) + .03f * jolt(t, AGAIN, .3f) + .012f * jolt(t, 23.75f, .3f)) }
    } }

    private fun lights(f: Frame, t: Float, wide: Boolean, space: Boolean) {
        if (space) f.key(-14f, SKY + 12f, 26f, 0f, SKY, 0f, 14f, 0xFFFFEFD8.toInt(), 1.9f) else if (wide) f.key(-34f, 30f, 62f, 0f, -9f, 6f, 30f, 0xFFFFEBCF.toInt(), 1.8f) else f.key(-16f, 20f, 30f, -.8f, 1.5f, 4.5f, if (t < 2.5f) 13f else 8f, 0xFFFFEBCF.toInt(), 2.0f)
        f.rim(4, -.90f, .35f, -.55f, 0xFF35D0FF.toInt(), 2.6f, 2f); f.rim(6, .92f, .40f, -.50f, 0xFFFF4FB0.toInt(), 2.6f, 1.8f); f.soft(0xFF5A6BE0.toInt(), .30f, 0xFFFF8A3C.toInt(), if (wide) .16f else .26f, .8f, .1f, .6f, 0xFF7A6BFF.toInt(), .22f)
        // The crystals and the rocket's fire throw their own light
        if (!space) f.lamp(0, 0f, 2.5f, 1.5f, 3.2f, CRYSTAL, .9f)
        if (t < 2.4f) { val h = rocketY(t); f.lamp(1, -5.2f, h + .2f, 4.6f, 3.4f, 0xFFFFA63C.toInt(), 5f * (1 - ease(LAND - .1f, LAND + .25f, t))) }
        if (!wide && !space) { for (i in 0..1) { val a = cast[i]; if (a.here.x > .5f) f.ball(a.bones.x(B.BODY, 0f, .55f, 0f), a.bones.y(B.BODY, 0f, .55f, 0f), a.bones.z(B.BODY, 0f, .55f, 0f), .80f * a.scale) }; f.ball(-5.2f, rocketY(t) + lift(-5.2f, 3.4f) + 1.4f, 3.4f, 1.7f) }
    }

    private fun rocketY(t: Float) = 30f * (1 - (t / LAND).coerceIn(0f, 1f)).pow(2)

    private fun Bones.on(b: Int, spot: Int, x: Float, y: Float, z: Float) { with(b, ground, spot); move(b, x, y, z) }
    private fun props(f: Frame, t: Float) {
        // Rocket: comes down on its tail, sits down with a groan, and later gets the full sneeze
        val r = rocket.bones; val sit = -.22f * jolt(t, LAND, .35f) * cos((t - LAND) * 16f); rocket.seen = t < cuts[6] || t > 22.95f
        if (t < 22f) { r.on(0, 0, -5.2f, lift(-5.2f, 3.4f) - .1f + rocketY(t), 3.4f); r.turnZ(0, .05f * sin(t * 3f) * (1 - ease(1.2f, LAND, t)) + .02f); r.size(0, 1 - sit * .5f, 1 + sit, 1 - sit * .5f); if (t > CHOO) { val u = (t - CHOO) / BLOW; r.move(0, -5f * u, 12f * u, 14 * u); r.turnZ(0, 2f * u) } }
        else { r.on(0, 0, 4.4f, 1.5f, 1f); r.turnZ(0, 2.65f); r.move(0, 0f, -7.4f, 0f) }
        // The flag: on his shoulder, in the ground, in the air, on the nose
        val g = flag.bones; val b = cap.bones; flag.seen = t !in 0f..2.5f; val flutter = .16f * sin(t * 7f); var stir = 1f
        when {
            t < 7.7f -> { val h = B.HAND; val x = b.x(h, 0f, .2f, .1f); val y = b.y(h, 0f, .2f, .1f); val z = b.z(h, 0f, .2f, .1f); g.reset(0); g.move(0, x, y - 1.35f, z); g.turnZ(0, .10f + cap.lean.x) }
            t < POP -> { g.on(0, 0, FX, lift(FX, FZ) - sunk(max(t, HITS[0] - 1)) , FZ); g.turnZ(0, .04f * sin(t * 40f) * blows(t, .3f) + .05f * sin(t * 37f) * during(t, 16.9f, POP, .05f)); g.move(0, 0f, .5f * ease(16.9f, POP, t), 0f) }
            t < 17.9f -> { val u = (t - POP); g.on(0, 0, FX + 1.5f * u, 9f * u - 6f * u * u, FZ + 7f * u); g.move(0, 0f, 1.5f, 0f); g.turnZ(0, -9f * u); g.move(0, 0f, -1.5f, 0f) }
            t < cuts[6] -> { g.reset(0); val k = drop(CHOO, CHOO + BLOW, t); g.move(0, flagAt(t, 0) + 4 * k, flagAt(t, 1) + 6 * k + .25f * inhale(t), flagAt(t, 2) + 26 * k); g.turnZ(0, flagAt(t, 3) + .10f * sin(t * 24f) * ease(TICKLE, TICKLE + .1f, t) + 9 * k); g.move(0, 0f, -POLE * .55f, 0f); stir = 2.2f }
            t < 22.95f -> { g.reset(0); val u = t - cuts[6]; g.move(0, 5.5f - 5 * u, SKY + 3f - .6f * u, -10f + 3 * u); g.turnZ(0, u * 7f); g.move(0, 0f, -2f, 0f) }
            t < AGAIN -> { val h = B.HAND + 1; g.reset(0); g.move(0, b.x(h, 0f, .2f, .1f), b.y(h, 0f, .2f, .1f) - 1.35f, b.z(h, 0f, .2f, .1f)); g.turnZ(0, -.12f) }
            else -> { g.on(0, 1, 1.35f, -.75f, .95f); g.turnZ(0, -.16f + .12f * sin((t - AGAIN) * 38f) * jolt(t, AGAIN, .5f)) }
        }
        g.copy(0, 1); g.move(1, 0f, POLE - .85f, 0f); g.turnY(1, if (t < 7.7f) 3.0f else if (t > 22.95f) -.75f else 0f); g.turnZ(1, -TAU / 4 - .10f); g.size(1, 2f, 2.5f, 2f); g.bend[4] = -.03f; g.bend[5] = flutter * stir; g.bend[7] = .09f * sin(t * 9f + 2f) * stir
        // The hammer
        val m = hammer.bones; hammer.seen = t in 7.7f..14.1f; if (hammer.seen) { val u = raise(t); val drop = ease(10.1f, 10.32f, t); val x = b.x(B.HAND, 0f, .15f, .1f); val y = b.y(B.HAND, 0f, .15f, .1f); val z = b.z(B.HAND, 0f, .15f, .1f)
            if (drop < .01f) { m.reset(0); m.move(0, x, y, z); m.turnZ(0, mix(-1.30f, .75f, u)) } else { m.on(0, 0, -2.9f, .55f + 1.2f * (1 - drop), 6.6f); m.turnY(0, .5f); m.turnZ(0, mix(-1.3f, 1.57f, drop)) } }
        // Far worlds
        val p = giants.bones; p.reset(0); p.move(0, 74f, 46f, -190f); p.turnZ(0, .42f); p.turnX(0, .34f); p.turnY(0, t * .03f); p.size(0, 30f); p.reset(1); p.move(1, -58f, 66f, -150f); p.size(1, 6f)
        // Pebbles jump with every blow, and all go with the wind in the end
        val s = rocks.bones; for (i in 0 until ROCKS) { val x = (luck(i * 3f) - .5f) * 17f; val z = 3.6f + luck(i * 3f + 1) * 5.6f; val near = abs(x + 5.2f) < 2.2f; val k = .10f + .17f * luck(i * 3f + 2)
            val hop = abs(sin(t * (9f + luck(i + 50f) * 5))) * (.5f * blows(t, .4f) + .35f * during(t, 10.2f, 11.8f, .1f)) + 3f * inhale(t) * luck(i + 9f); s.on(i, 0, x, lift(x, z) + hop + .04f, z); if (t > CHOO) s.move(i, 0f, 90f * (t - CHOO), 0f); s.turnY(i, i * 1.7f); s.turnZ(i, hop * 2); s.size(i, if (near || abs(x) < 3 && z in 4.2f..7.2f || t > 22f) 0f else k) }
        // Helmets and packs
        for (i in 0..1) { val a = if (i == 0) cap else cadet; val g2 = if (i == 0) glassA else glassB; val k = if (i == 0) packA else packB; val on = a.here.x > .5f; g2.seen = on; k.seen = on
            g2.bones.with(0, a.bones, B.HEAD); g2.bones.turnX(0, max(0f, a.jaw.x) * .12f); if (i == 1) for (e in 0..1) { g2.bones.with(1 + e, a.bones, B.GEAR + e); System.arraycopy(a.bones.bend, (B.GEAR + e) * 4, g2.bones.bend, (1 + e) * 4, 4) }
            k.bones.with(0, a.bones, B.TIE); k.bones.with(1, a.bones, B.BODY) }
    }

    private fun air(f: Frame, t: Float) { val q = f.puffs
        // Glitter that hangs over the ground
        if (t < 17.9f) for (i in 0 until 26) { val x = (luck(i * 5f) - .5f) * 20f + drift(t * .4f, i * 1f); val y = .4f + luck(i * 5f + 1) * 7f + .5f * drift(t * .5f, i + 40f); val z = -1f + luck(i * 5f + 2) * 13f; q.add(Puffs.GLOW, x, y, z, .05f + .05f * luck(i * 5f + 3), 0xFFFFC98A.toInt(), 3f, .5f + .5f * sin(t * 2 + i * 9f)) }
        if (t < 2.6f) { val h = rocketY(t) + lift(-5.2f, 3.4f); val on = 1 - ease(LAND - .05f, LAND + .12f, t)
            for (i in 0 until 16) { val u = ((t * 3.4f + i / 16f) % 1f); val w = 3.4f * on; q.add(Puffs.GLOW, -5.2f + (luck(i + 1f) - .5f) * .5f * u, max(h + .3f - u * w, lift(-5.2f, 3.4f) + .2f), 3.4f + (luck(i + 2f) - .5f) * .5f * u, (1.1f - .6f * u) * on, if (u < .3f) 0xFFFFF3C0.toInt() else 0xFFFF7A1E.toInt(), 3.4f, .8f * (1 - u), soft = .8f) }
            // Its breath reaches the ground first, then rolls away in a ring
            for (i in 0 until 60) { val born = LAND - .62f + luck(i * 2f) * .75f; val u = t - born; if (u <= 0) continue; val a = i * 2.4f; val d = 1.0f + 7.5f * (1 - exp(-1.9f * u)) * (.6f + .5f * luck(i + 3f)); val x = -5.2f + cos(a) * d; val z = 3.4f + sin(a) * d; q.add(Puffs.SMOKE, x, lift(x, z) + .4f + .9f * u * luck(i + 5f), z, .55f + 1.25f * (1 - exp(-2.2f * u)), 0xFFFFDDB8.toInt(), 1.15f, .95f * (1 - ease(.5f, 1.35f, u)), luck(i + 7f), .25f) } }
        // Blows on the pole
        for (n in 0..2) { val u = t - HITS[n]; if (u in 0f..0.6f) { val y = lift(FX, FZ) + POLE - sunk(t) + .2f; q.add(Puffs.RING, FX, .15f, FZ, 6.5f * rush(0f, .5f, u) * (.7f + .25f * n), 0xFFFFD9A8.toInt(), 1.2f, .55f * (1 - u / .5f), .2f * n, .5f, 1f)
            for (i in 0 until 9) { val a = i * .698f + n; val s = 2.2f * rush(0f, .4f, u); q.add(Puffs.STREAK, FX + cos(a) * s * .7f, y + sin(a) * s * .7f, FZ + .4f, .05f, 0xFFFFE9A0.toInt(), 5f, 1 - u / .35f, 0f, .3f, cos(a) * .7f * (1 - u * 2), sin(a) * .7f * (1 - u * 2), 0f) } } }
        // The planet wakes: dust shakes loose along brows and lids
        if (t in 10.2f..13.6f) for (i in 0 until 44) { val born = 10.25f + luck(i * 2.2f) * 1.9f; val u = t - born; if (u !in 0f..1.6f) continue; val x = (luck(i * 1.3f) - .5f) * 26f; val z = if (i % 2 == 0) 13.2f else 5f + luck(i + 3f) * 7f; q.add(Puffs.SMOKE, x, (if (i % 2 == 0) -4.5f - 6f * luck(i + 8f) else lift(x, z)) - 2.2f * u * u, z + 1.5f + u, .5f + 1.1f * u, 0xFFFFB478.toInt(), .8f, .6f * (1 - u / 1.6f), luck(i + 7f), .4f) }
        // Ah: everything loose goes in ...
        val w = inhale(t); if (w > .02f) for (i in 0 until 46) { val u = ((t * (1.1f + luck(i + 1f)) + luck(i * 2f)) % 1f); val a = i * 2.4f; val d = 24f * (1 - u) * (1 - u) + .5f; val x = cos(a) * d; val y = -17.5f + sin(a) * d * .8f; val z = 14f + 14f * (1 - u); q.add(Puffs.STREAK, x, y, z, .10f, 0xFFFFE6C8.toInt(), 1.8f, w * .8f * ease(0f, .2f, u), 0f, .3f, cos(a) * 2.6f, sin(a) * 2.0f, 1.8f) }
        // ... CHOO: everything comes out
        if (t in CHOO..cuts[6]) { val u = t - CHOO; for (i in 0 until 64) { val a = i * 2.4f; val k = luck(i * 3f); val v = u - .10f * luck(i + 6f); if (v <= 0) continue; val r = (3f + 34f * luck(i + 2f)) * v; q.add(Puffs.SMOKE, cos(a) * r, -17f + sin(a) * r * .8f, 14f + (26f + 50f * k) * v, .8f + 11f * v * (.5f + luck(i + 4f)), 0xFFFFF6EA.toInt(), 1.7f, .9f * ease(0f, .05f, v), luck(i + 7f), .3f) }
            for (i in 0 until 40) { val a = i * 1.7f; val r = 4f + 70f * u * (.4f + luck(i + 1f)); q.add(Puffs.STREAK, cos(a) * r, -16f + sin(a) * r, 16f + 40f * u, .14f, 0xFFFFFFFF.toInt(), 3f, .8f, 0f, .3f, cos(a) * 5, sin(a) * 5, 7f) } }
        // Thrown through space
        if (t in cuts[6]..22.95f) { for (i in 0 until 46) { val a = i * 2.4f; val r = 3.5f + 11f * luck(i + 1f); val z = -60f + ((luck(i * 2f) + t * (.9f + luck(i + 3f) * .8f)) % 1f) * 66f; q.add(Puffs.STREAK, cos(a) * r, SKY + sin(a) * r, z, .05f, if (i % 3 == 0) 0xFFFFB0D8.toInt() else 0xFFBFE8FF.toInt(), 3f, .7f, 0f, .3f, 0f, 0f, 5f) }
            val u = t - SPLAT; if (u in 0f..0.35f) for (i in 0 until 10) { val a = i * .628f + .2f; val s = 1.6f + 3.2f * rush(0f, .3f, u); q.add(Puffs.STREAK, 1.25f + cos(a) * s * .8f, SKY + .5f + sin(a) * s * .8f, 4.6f, .06f, 0xFFFFF2C0.toInt(), 5f, 1 - u / .35f, 0f, .3f, cos(a) * .8f, sin(a) * .8f, 0f) } }
        // Down on the nose, and the flag again
        fun ring(at: Float, x: Float, y: Float, z: Float, k: Float) { val u = t - at; if (u in 0f..0.8f) for (i in 0 until 18) { val a = i * .349f; val r = luck(i * 2f + at); val d = (.7f + (1.1f + .9f * r) * rush(0f, .7f, u)) * k; q.add(Puffs.SMOKE, x + cos(a) * d, y + .15f + (.3f + .9f * r) * u, z + .5f + sin(a) * d * .8f, (.40f + (.5f + .5f * r) * rush(0f, .5f, u)) * k, 0xFFFFD0A8.toInt(), .95f, .7f * (1 - u / .8f), luck(i + at), .5f) } }
        if (t > 22.95f) { ring(DOWN, ground.x(1, 0f, 0f, 0f), ground.y(1, 0f, 0f, 0f), ground.z(1, 0f, 0f, 0f), 1f); ring(23.75f, ground.x(2, 0f, 0f, 0f), ground.y(2, 0f, 0f, 0f), ground.z(2, 0f, 0f, 0f), .8f)
            val u = t - AGAIN; if (u in 0f..0.35f) for (i in 0 until 9) { val a = i * .698f; val s = .6f + 2f * rush(0f, .3f, u); q.add(Puffs.STREAK, ground.x(1, 1.35f, -.3f, .8f) + cos(a) * s * .7f, ground.y(1, 1.35f, -.3f, .8f) + sin(a) * s * .7f, ground.z(1, 1.35f, 0f, 1.2f), .05f, 0xFFFFE9A0.toInt(), 5f, 1 - u / .35f, 0f, .3f, cos(a) * .6f, sin(a) * .6f, 0f) }
            val v = ease(25.6f, 26.7f, t); if (v > .02f) for (i in 0 until 30) { val s = ((t * (1.1f + luck(i + 1f)) + luck(i * 2f)) % 1f); val a = i * 2.4f; val d = 20f * (1 - s) * (1 - s) + .5f; q.add(Puffs.STREAK, cos(a) * d, -17.5f + sin(a) * d * .8f, 14f + 12f * (1 - s), .10f, 0xFFFFE6C8.toInt(), 1.8f, v * .7f * ease(0f, .2f, s), 0f, .3f, cos(a) * 2.6f, sin(a) * 2f, 1.8f) } }
    }
}
