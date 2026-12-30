package com.flapjaw.game.stage

import com.flapjaw.game.ui.C
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin

/** Everything that "The Perfect Heist" (Heist.kt) is modelled from: four burglars, and a museum with far too many things that can fall over. */
internal object HeistSet {
    /** Height of the ceiling with the round hole in it, the hole's size, and the back wall. */
    const val TOP = 15f; const val HOLE = 5.2f; const val BACK = -9f; const val WIDE = 22f
    /** The columns, from right to left as they fall, each with a vase on it; the pictures hang between them. */
    val COLUMNS = floatArrayOf(9.5f, 5.7f, 1.9f, -1.9f, -5.7f, -9.5f); const val CZ = -5.4f; const val CTALL = 6.6f
    val PICTURES = floatArrayOf(-7.6f, -3.8f, 0f, 3.8f, 7.6f); const val PY = 5.3f
    const val GOLD = 0xFFF0B24A.toInt(); const val CREAM = 0xFFFFF1D8.toInt(); const val RED = 0xFFE8302A.toInt(); const val NIGHT = 0xFF1D1A3C.toInt(); const val MARBLE = 0xFFE9E3F2.toInt()

    private fun edge(k: Float, n: Float) = if (k < 0) -(-k).pow(n) else k.pow(n)
    /** A ring lying level around the place that is set. */
    private fun Clay.hoop(b: Int, p: Int, r: Float, t: Float, sx: Float = 1f, sz: Float = 1f, nu: Int = 32, nv: Int = 8, tall: Float = t) = sheet(b, p, nu, nv) { u, v, o -> val a = u * TAU; val c = v * TAU; val q = r + t * cos(c); o[0] = q * cos(a) * sx; o[1] = tall * sin(c); o[2] = q * sin(a) * sz }

    // ---- the burglars ----
    /** A strip of black felt around the head, tied at the back; it follows the smile where the head does. */
    private fun Clay.mask(f: Face, lo: Float, hi: Float) { val e = 2 / f.n
        warp = { o -> val k = exp(-(o[1] / .42f).pow(2)); o[1] += f.smile * (o[0] / f.w).pow(2) * k - f.smile * .28f * k }
        set(); sheet(B.HEAD, P.INK, 60, 6) { u, v, o -> val a = u * TAU; val c = cos(a); val s = sin(a); val front = ease(-.45f, .30f, s); val w = v * 2 - 1; val notch = 1 - .55f * exp(-(c / .14f).pow(2)) * front
            val y = f.eyeY + if (w > 0) w * mix(.08f, hi, front) else w * mix(.08f, lo, front) * notch; val q = f.wide(y) * (1.012f + .034f * (1 - w * w * w * w)); o[0] = f.w * q * edge(c, e); o[1] = y; o[2] = f.d * q * edge(s, e) }
        warp = null; val z = -f.d * f.wide(f.eyeY) - .05f; set(0f, f.eyeY, z); ball(B.HEAD, P.INK, .11f, .10f, .08f, 12, 8); for (s in intArrayOf(-1, 1)) { set(s * .16f, f.eyeY - .16f, z, rz = s * .6f); box(B.HEAD, P.INK, .065f, .20f, .025f, .02f, 1) } }
    /** Legs that only show while somebody hangs, and the belt that the rope is hooked to. */
    private fun Clay.harness(leg: Int, wide: Float, y: Float) { for (i in 0..1) { set(); lathe(B.FOOT + i, leg, floatArrayOf(.10f, 0f, .15f, .06f, .15f, .4f, .17f, .75f, 0f, .8f), nu = 14, soft = 2) }
        set(0f, y, 0f); hoop(B.BODY, P.BRASS, wide, .05f, 1f, .86f, 36, 6, .07f); set(0f, y, wide * .86f + .03f); box(B.BODY, P.BRASS, .13f, .10f, .05f, .04f, 2) }
    private fun Clay.sole(b: Int, i: Int, p: Int) { set(0f, 0f, .10f, ry = (i * 2 - 1) * .14f); ball(b, p, .25f, .165f, .42f, 20, 12, 2.3f) }

    /** Tiny, with a hat as wide as he is tall and one sock too few. */
    fun boss() = Mesh(Puppets.own(1) { val f = Puppets.FACES[1]; mask(f, .33f, .33f); harness(P.SUIT, .82f, .52f)
        val g = B.GEAR; set(); sheet(g, P.GEAR, 48, 20) { u, v, o -> val a = u * TAU; val line = HAT; val t = v * (line.size / 2 - 1); val i = minOf(line.size / 2 - 2, t.toInt()); val q = ease(0f, 1f, t - i) * .35f + (t - i) * .65f; val r = mix(line[i * 2], line[i * 2 + 2], q); val y = mix(line[i * 2 + 1], line[i * 2 + 3], q); val brim = ease(.7f, 1.4f, r)
            o[0] = r * cos(a) * (1 + .05f * brim); o[2] = r * sin(a) * mix(.92f, .86f, brim); o[1] = y + brim * (.20f * cos(a) * cos(a) - .13f * ease(.2f, 1f, sin(a))) - (if (y > .6f) .13f * exp(-(o[0] / .16f).pow(2)) else 0f) }
        set(0f, .23f, 0f); hoop(g, P.COLLAR, .615f, .035f, 1f, .92f, 36, 6, .10f)
        set(); tube(g, P.COLLAR, floatArrayOf(.52f, .22f, .22f, .78f, .52f, .10f, .98f, .92f, -.10f, .92f, 1.28f, -.32f), 10, 20, .28f) { t -> .035f + .13f * sin((t * .92f + .08f) * 3.05f) }
        // The left foot is dressed. The other one is cold
        sole(B.FOOT, 0, P.TRIM); for (k in 0..1) { set(0f, .02f + k * .02f, .02f + k * .22f, rx = TAU / 4 - .1f); hoop(B.FOOT, P.PALE, .20f - .01f * k, .055f, 1.12f, .76f, 20, 8) }; set(0f, .22f, 0f); hoop(B.FOOT, P.PALE, .15f, .05f, nu = 18); set(0f, .33f, 0f); hoop(B.FOOT, P.TRIM, .15f, .06f, nu = 18)
        sole(B.FOOT + 1, 1, P.SKIN); for (k in 0..4) { set(-.20f + k * .10f + .03f, -.02f, .50f - .03f * k); ball(B.FOOT + 1, P.SKIN, if (k == 0) .085f else .062f, nu = 12, nv = 8) }; set(0f, .12f, 0f); lathe(B.FOOT + 1, P.SKIN, floatArrayOf(.13f, 0f, .12f, .25f, 0f, .27f), nu = 14, soft = 2) })
    private val HAT = floatArrayOf(0f, .05f, .60f, .04f, 1.05f, .02f, 1.36f, .05f, 1.42f, .09f, 1.36f, .12f, 1.05f, .09f, .66f, .11f, .61f, .20f, .58f, .50f, .50f, .82f, .36f, .92f, 0f, .90f)

    /** Long and thin, ears full of radio, a dish on top that never stops looking. */
    fun nerd() = Mesh(Puppets.own(5) { val f = Puppets.FACES[5]; mask(f, .34f, .32f); harness(P.SUIT, .80f, .55f); for (i in 0..1) { set(0f, 0f, .11f, ry = (i * 2 - 1) * .14f); ball(B.FOOT + i, P.SHOE, .23f, .15f, .48f, 20, 12, 2.4f) }
        for (s in intArrayOf(-1, 1)) { set(s * 1.03f, .34f, -.06f, rz = s * -TAU / 4); lathe(B.HEAD, P.GEAR, floatArrayOf(0f, -.10f, .30f, -.10f, .34f, .02f, .28f, .15f, 0f, .17f), nu = 22, soft = 3); set(s * 1.03f, .34f, -.06f, rz = s * -TAU / 4); lathe(B.HEAD, P.TRIM, floatArrayOf(.12f, .15f, .15f, .185f, 0f, .20f), nu = 16, soft = 2) }
        set(); tube(B.HEAD, P.INK, FloatArray(27) { i -> val a = (i / 3 / 8f - .5f) * 3.0f; when (i % 3) { 0 -> 1.09f * sin(a); 1 -> .30f + .87f * cos(a); else -> -.08f } }, 8, 26) { .055f }
        set(); tube(B.HEAD, P.INK, floatArrayOf(-1.05f, .20f, .10f, -1.08f, -.02f, .50f, -.80f, -.13f, .85f), 7, 14) { .028f }; set(-.76f, -.14f, .88f); ball(B.HEAD, P.INK, .09f, .07f, .07f, 12, 8)
        val g = B.GEAR + 5; set(); lathe(g, P.BRASS, floatArrayOf(0f, 0f, .16f, 0f, .15f, .07f, .035f, .10f, .03f, .52f, 0f, .53f), nu = 16, soft = 2); set(0f, .60f, .02f, rx = .95f); lathe(g, P.GEAR, floatArrayOf(0f, -.10f, .20f, -.05f, .38f, .08f, .44f, .20f, .40f, .21f, .20f, .04f, 0f, 0f), nu = 26, soft = 3); set(0f, .60f, .02f, rx = .95f); lathe(g, P.BRASS, floatArrayOf(.022f, 0f, .02f, .30f, 0f, .31f), nu = 8, soft = 1); set(0f, .60f + .32f * cos(.95f), .02f + .32f * sin(.95f)); ball(g, P.TRIM, .07f, nu = 12, nv = 8)
        // Pouches on the belt
        for (k in 0..3) { val a = floatArrayOf(-1.15f, -.62f, .62f, 1.15f)[k]; set(sin(a) * .84f, .50f, cos(a) * .72f, ry = a); box(B.BODY, if (k % 2 == 0) P.GEAR else P.INK, .13f, .15f, .08f, .04f, 2) } })

    /** As wide as a door and as brave as a mouse, in the smallest cap there is. */
    fun strong() = Mesh(Puppets.own(7) { val f = Puppets.FACES[7]; mask(f, .33f, .30f); harness(P.INK, .90f, .50f); for (i in 0..1) sole(B.FOOT + i, i, P.SHOE)
        for (i in 0..1) { val s = i * 2 - 1; set(0f, .42f, .02f); ball(B.ARM + i, P.SUIT, .30f, .30f, .27f, 18, 12); set(s * .60f, 1.02f, 0f); ball(B.BODY, P.SUIT, .36f, .33f, .36f, 18, 12) }
        val g = B.GEAR + 5; set(); lathe(g, P.GEAR, floatArrayOf(.50f, -.06f, .53f, .06f, .49f, .30f, .30f, .50f, 0f, .56f), nu = 28, soft = 4); set(0f, .0f, 0f); hoop(g, P.TRIM, .51f, .075f, nu = 30, tall = .10f); set(0f, .62f, 0f); ball(g, P.TRIM, .17f, nu = 16, nv = 10)
        // Somebody kissed it better
        for (k in 0..1) { set(.70f, .80f, .52f, rx = -.35f, ry = .75f, rz = .78f + k * TAU / 4); box(B.HEAD, P.PALE, .20f, .065f, .03f, .025f, 2) } })

    /** Round, with a pot for a helmet and a bib for whatever may come. */
    fun hungry() = Mesh(Puppets.own(2) { val f = Puppets.FACES[2]; mask(f, .34f, .33f); harness(P.SUIT, .97f, .50f); for (i in 0..1) sole(B.FOOT + i, i, P.SHOE)
        set(0f, .64f, .06f); ball(B.BODY, P.SUIT, .98f, .62f, .84f, 34, 20)
        for (i in 0..6) for (j in 0..5) { set(); sheet(B.BODY, if ((i + j) % 2 == 0) P.PALE else P.COLLAR, 2, 2, round = false) { u, v, o -> val x = (i + u) / 7 - .5f; val y = (j + v) / 6; val h = 1.14f - .78f * (1 - y); val w = .66f + .42f * (1 - y); o[0] = x * w; o[1] = h; val q = 1 - (o[0] / 1.0f).pow(2) - ((h - .64f) / .64f).pow(2); o[2] = maxOf(.06f + .86f * q.coerceAtLeast(0f).pow(.5f), .50f - .10f * y) + .035f } }
        val g = B.GEAR + 5; set(); lathe(g, P.GEAR, floatArrayOf(.90f, .0f, .97f, -.01f, .985f, .04f, .93f, .07f, .92f, .42f, .84f, .62f, .60f, .70f, 0f, .72f), 1f, .90f, nu = 40, soft = 3)
        for (s in intArrayOf(-1, 1)) { set(); tube(g, P.INK, floatArrayOf(s * .92f, .30f, .16f, s * 1.22f, .32f, .14f, s * 1.22f, .32f, -.14f, s * .92f, .30f, -.16f), 9, 16) { .055f } }; set(0f, .76f, 0f); ball(g, P.INK, .11f, .09f, .11f, 14, 8) })

    // ---- the house ----
    fun hall() = Prop(Clay().apply {
        for (i in 0 until 22) for (j in 0 until 13) { set(); sheet(0, (i + j) % 2, 1, 1, round = false) { u, v, o -> o[0] = (i - 11 + u) * 2; o[1] = 0f; o[2] = 17f - (j + v) * 2 } }
        for (side in -1..1) { val far = if (side == 0) BACK else -WIDE; val half = if (side == 0) WIDE else 13f; val n = if (side == 0) 34 else 20; val ry = -side * TAU / 4; val mid = if (side == 0) 0f else 4f
            fun at(x: Float, y: Float, z: Float) { if (side == 0) set(x, y, far + z) else set(side * (WIDE - z), y, mid + x * side, ry = ry) }
            for (k in 0 until n) { at(0f, 0f, 0f); sheet(0, 2 + k % 2, 1, 3, round = false) { u, v, o -> o[0] = ((k + u) / n * 2 - 1) * half; o[1] = v * TOP; o[2] = 0f } }
            at(0f, .85f, .06f); box(0, 4, half, .85f, .10f, .05f, 1); at(0f, 1.78f, .10f); box(0, 5, half, .09f, .13f, .06f, 2); at(0f, .18f, .12f); box(0, 5, half, .07f, .13f, .05f, 1); at(0f, 13.4f, .10f); box(0, 5, half, .16f, .22f, .10f, 2); at(0f, 14.2f, .05f); box(0, 6, half, .7f, .10f, .05f, 1)
            for (k in 0 until n / 2) { at(((k + .5f) / (n / 2) * 2 - 1) * half, .98f, .15f); box(0, 7, half / n * 1.55f, .50f, .04f, .03f, 1) } }
        // The hole they came through
        set(0f, TOP, 0f); sheet(0, 6, 56, 3, round = false) { u, v, o -> val a = -u * TAU; val r = mix(HOLE, 31f, v * v); o[0] = r * cos(a); o[1] = 0f; o[2] = r * sin(a) }
        set(0f, TOP, 0f); hoop(0, 5, HOLE, .28f, nu = 56, nv = 10); set(0f, TOP - .05f, 0f); hoop(0, 5, HOLE + 1.6f, .10f, nu = 56, nv = 6); for (k in 0 until 16) { val a = (k + .5f) * TAU / 16; set(cos(a) * (HOLE + .85f), TOP - .06f, sin(a) * (HOLE + .85f), ry = -a); box(0, 5, .50f, .05f, .10f, .04f, 1) }
        dim(0, 2) { x, y, _ -> mix(.55f, 1f, ease(15f, 9f, y)) * mix(.7f, 1f, ease(WIDE, 13f, abs(x))) }; dim(0, 3) { x, y, _ -> mix(.55f, 1f, ease(15f, 9f, y)) * mix(.7f, 1f, ease(WIDE, 13f, abs(x))) }
        for (p in 0..1) dim(0, p) { x, _, z -> mix(.35f, 1f, ease(BACK, BACK + 2.5f, z)) * mix(.4f, 1f, ease(WIDE, 19f, abs(x))) }
    }.fire(), 1, paints(8).paint(0, 0xFFA9A2CC.toInt(), .13f, bump = .015f).paint(1, 0xFF2E2A58.toInt(), .10f, bump = .015f).paint(2, 0xFF1A6A86.toInt(), .8f, felt = .6f, bump = .12f).paint(3, 0xFF125474.toInt(), .8f, felt = .6f, bump = .12f).paint(4, 0xFF5A2440.toInt(), .35f, bump = .05f).paint(5, GOLD, .28f, metal = 1f, bump = .05f).paint(6, 0xFF3A3E78.toInt(), .8f, felt = .3f, bump = .1f).paint(7, 0xFF74304E.toInt(), .3f, bump = .04f), shades = false, grain = 1.6f)

    /** 0..5 the columns, 6..11 their vases; each stands on its own zero. */
    fun columns() = Prop(Clay().apply { for (b in 0..5) { set(0f, .22f, 0f); box(b, 0, .95f, .22f, .95f, .06f, 2); set(0f, .52f, 0f); hoop(b, 0, .66f, .14f, nu = 30); set(); sheet(b, 0, 56, 3) { u, v, o -> val a = u * TAU; val y = mix(.5f, CTALL - .75f, v); val r = .66f * (1 - .13f * v) * (1 - .055f * (.5f + .5f * cos(a * 14)).pow(2)); o[0] = r * cos(a); o[1] = y; o[2] = r * sin(a) }
            set(0f, CTALL - .72f, 0f); hoop(b, 1, .60f, .10f, nu = 30); set(); lathe(b, 0, floatArrayOf(.56f, CTALL - .66f, .62f, CTALL - .45f, .86f, CTALL - .25f, 0f, CTALL - .24f), nu = 30, soft = 3); set(0f, CTALL - .13f, 0f); box(b, 0, .92f, .13f, .92f, .05f, 2)
            // A crack for later, under a plaster
            val v = 6 + b; val fat = floatArrayOf(.62f, .50f, .70f, .55f, .66f, .52f)[b]; val tall = floatArrayOf(1.5f, 1.9f, 1.35f, 1.8f, 1.45f, 1.7f)[b]; val p = 2 + b % 4
            set(); lathe(v, p, floatArrayOf(0f, 0f, fat * .55f, .0f, fat * .60f, .08f, fat * .85f, tall * .30f, fat, tall * .55f, fat * .72f, tall * .80f, fat * .38f, tall * .90f, fat * .42f, tall, fat * .55f, tall * 1.06f, fat * .42f, tall * 1.07f, fat * .3f, tall * .9f, 0f, tall * .85f), nu = 30, soft = 3)
            for (s in intArrayOf(-1, 1)) tube(v, 1, floatArrayOf(s * fat * .40f, tall * .93f, 0f, s * fat * 1.15f, tall * .95f, 0f, s * fat * 1.25f, tall * .66f, 0f, s * fat * .93f, tall * .50f, 0f), 8, 16) { .055f } }
    }.fire(), 12, paints(6).paint(0, MARBLE, .30f, bump = .06f).paint(1, GOLD, .25f, metal = 1f).paint(2, 0xFFE8513A.toInt(), .14f, CREAM, Pattern.STRIPES, bump = .02f).paint(3, 0xFFFFF6EA.toInt(), .12f, 0xFF2458B8.toInt(), Pattern.DOTS, bump = .02f).paint(4, 0xFFFFB81F.toInt(), .14f, 0xFF1F8E8A.toInt(), Pattern.SWIRL, bump = .02f).paint(5, 0xFF2FBFAD.toInt(), .12f, 0xFF27306A.toInt(), Pattern.CHECK, bump = .02f), grain = 1.3f)

    /** Five old faces, 0..4 with their frames, 5..9 their eyes, which see everything. */
    fun pictures() = Prop(Clay().apply { for (b in 0..4) { val hx = 1.18f; val hy = 1.55f
        set(0f, 0f, .02f); box(b, 1 + b % 2, hx, hy, .05f, .03f, 1); for (s in intArrayOf(-1, 1)) { set(s * hx, 0f, .06f); box(b, 0, .14f, hy + .14f, .13f, .07f, 3); set(0f, s * hy, .06f); box(b, 0, hx + .14f, .14f, .13f, .07f, 3); for (q in intArrayOf(-1, 1)) { set(s * hx, q * hy, .10f); ball(b, 0, .24f, .24f, .15f, 10, 6) } }
        set(0f, -1.22f, .06f); ball(b, floatArrayOf(3f, 4f, 5f, 3f, 4f)[b].toInt(), .85f, .72f, .10f, 24, 12, 2.4f); val skin = 6 + b; set(0f, -.02f, .10f); ball(b, skin, .52f, if (b == 2) .50f else .62f, .12f, 28, 14, 2.4f); set(0f, -.12f, .22f); ball(b, 5, .10f, .09f, .06f, 12, 8)
        for (s in intArrayOf(-1, 1)) { set(s * .20f, .12f, .20f); ball(b, 12, .145f, .15f, .05f, 18, 10); set(s * .20f, .12f, .245f); ball(5 + b, 11, .062f, .07f, .025f, 12, 8) }
        set(); when (b) { // a general, a lady, a cat, a king, somebody's aunt
            0 -> for (s in intArrayOf(-1, 1)) { tube(b, 11, floatArrayOf(0f, -.24f, .22f, s * .25f, -.30f, .22f, s * .46f, -.14f, .20f), 8, 14) { t -> .075f * (1 - t * .7f) }; tube(b, 11, floatArrayOf(s * .34f, .34f, .20f, s * .08f, .26f, .22f), 6, 8) { .035f } }
            1 -> { for (k in 0..6) { val a = (k - 3) * .5f; set(sin(a) * .52f, .20f + cos(a) * .46f, .10f); ball(b, 11, .22f, .22f, .10f, 12, 8) }; for (k in -2..2) { set(k * .13f, -.62f + abs(k) * .05f, .18f); ball(b, 12, .06f, nu = 8, nv = 6) }; set(0f, -.32f, .21f); ball(b, 5, .12f, .05f, .03f, 12, 6) }
            2 -> { for (s in intArrayOf(-1, 1)) { set(s * .36f, .50f, .08f, rz = s * -.35f); lathe(b, skin, floatArrayOf(.18f, -.1f, .15f, .08f, 0f, .30f), 1f, .4f, nu = 14, soft = 2); set(); for (q in -1..1) tube(b, 12, floatArrayOf(s * .14f, -.18f, .23f, s * .62f, -.18f + q * .12f, .24f), 5, 8) { .012f } }; set(0f, -.32f, .21f); ball(b, 11, .10f, .03f, .03f, 12, 6) }
            3 -> { set(0f, .60f, .12f); for (k in -2..2) { set(k * .17f, .66f, .14f); lathe(b, 0, floatArrayOf(.09f, -.18f, .085f, .02f, 0f, .24f), 1f, .5f, nu = 10, soft = 2) }; set(0f, .52f, .14f); box(b, 0, .43f, .08f, .06f, .03f, 1); set(0f, -.46f, .18f); ball(b, 12, .36f, .26f, .07f, 16, 8); set(0f, -.32f, .24f); ball(b, 11, .10f, .035f, .02f, 10, 6) }
            else -> { set(0f, .66f, .10f); ball(b, 12, .34f, .30f, .12f, 18, 10); set(0f, .45f, .08f); ball(b, 12, .56f, .24f, .10f, 20, 10); set(0f, -.33f, .21f); ball(b, 11, .16f, .03f, .02f, 12, 6) } }
    } }.fire(), 10, paints(13).paint(0, GOLD, .28f, metal = 1f, bump = .08f).paint(1, 0xFF4E2A3E.toInt(), .8f, felt = .4f, bump = .2f).paint(2, 0xFF25485A.toInt(), .8f, felt = .4f, bump = .2f).paint(3, 0xFFB8323A.toInt(), .8f, felt = .4f).paint(4, 0xFF3E7A5A.toInt(), .8f, felt = .4f).paint(5, RED, .5f).paint(6, 0xFFE9A06A.toInt(), .6f, bump = .15f).paint(7, 0xFFFFC0A8.toInt(), .6f, bump = .15f).paint(8, 0xFFFF9A3D.toInt(), .8f, felt = .8f, bump = .2f).paint(9, 0xFFC98A6A.toInt(), .6f, bump = .15f).paint(10, 0xFFE8B8D8.toInt(), .6f, bump = .15f).paint(11, C.INK, .4f).paint(12, 0xFFFFF8EC.toInt(), .5f), shades = false)

    /** 0 the face, 1 and 2 its hands, 3 what swings below. */
    fun clock() = Prop(Clay().apply { set(rx = TAU / 4); lathe(0, 1, floatArrayOf(0f, 0f, 1.35f, 0f, 1.35f, .10f, 0f, .10f), nu = 44, soft = 1); set(rx = TAU / 4); hoop(0, 0, 1.40f, .17f, nu = 44, nv = 10); for (k in 0..11) { val a = k * TAU / 12; set(sin(a) * 1.10f, cos(a) * 1.10f, .13f, rz = -a); box(0, 2, if (k % 3 == 0) .06f else .035f, .13f, .02f, .015f, 1) }
        for (b in 1..2) { set(0f, if (b == 1) .32f else .45f, .16f + b * .03f); box(b, 2, if (b == 1) .065f else .045f, if (b == 1) .42f else .60f, .02f, .015f, 1) }; set(0f, 0f, .24f); ball(0, 0, .10f, nu = 12, nv = 8)
        set(0f, -1.1f, -.05f); box(3, 0, .035f, 1.1f, .03f, .02f, 1); set(0f, -2.25f, -.02f, rx = TAU / 4); lathe(3, 0, floatArrayOf(0f, -.05f, .32f, -.05f, .36f, 0f, .32f, .06f, 0f, .08f), nu = 24, soft = 2) }.fire(), 4,
        paints(3).paint(0, GOLD, .25f, metal = 1f).paint(1, CREAM, .5f, glow = .10f).paint(2, C.INK, .5f), shades = false)

    // ---- the dinosaur: looks to the left, its feet on zero ----
    /** The middle of each part, x and y; all of them lie in the plane z = 0. 0 skull, 1 jaw, 2 neck, 3 back, 4 and 5 ribs, 6 hip, 7 and 8 legs, 9 and 10 tail, 11 arms. */
    val REX = floatArrayOf(-3.1f, 7.6f, -3.0f, 6.9f, -1.75f, 6.35f, .2f, 5.1f, -.55f, 4.3f, .55f, 4.0f, 1.7f, 4.2f, 1.7f, 2.1f, 1.9f, 2.1f, 3.3f, 3.9f, 5.0f, 3.2f, -1.2f, 4.1f)
    fun rex() = Prop(Clay().apply { fun bone(b: Int, z: Float, r: Float, vararg p: Float) { set(); val n = p.size / 2; tube(b, 0, FloatArray(n * 3) { i -> when (i % 3) { 0 -> p[i / 3 * 2] - REX[b * 2]; 1 -> p[i / 3 * 2 + 1] - REX[b * 2 + 1]; else -> z } }, 9, 14) { t -> r * (1 + .55f * (2 * t - 1).pow(4)) } }
        fun knob(b: Int, x: Float, y: Float, z: Float, rx: Float, ry: Float = rx, rz: Float = rx, nu: Int = 14) { set(x - REX[b * 2], y - REX[b * 2 + 1], z); ball(b, 0, rx, ry, rz, nu, nu * 2 / 3) }
        // The skull: a big friendly box with buck teeth
        set(.38f, .28f, 0f); ball(0, 0, .74f, .66f, .62f, 28, 18, 2.4f); set(-.62f, .02f, 0f, rz = -.06f); ball(0, 0, .98f, .42f, .50f, 30, 18, 2.9f); for (s in intArrayOf(-1, 1)) { set(.10f, .42f, s * .50f); ball(0, 2, .30f, .30f, .16f, 18, 12); set(.05f, .42f, s * .63f); ball(0, 1, .13f, .14f, .06f, 12, 8); set(.03f, .42f, s * .69f); ball(0, 2, .06f, nu = 8, nv = 6); set(-1.38f, .20f, s * .26f); ball(0, 2, .10f, .08f, .08f, 10, 6); set(.12f, .82f, s * .42f, rz = -.2f); ball(0, 0, .34f, .10f, .16f, 14, 8)
            for (k in 0..5) { set(-1.35f + k * .24f, -.40f, s * .36f, rx = TAU / 2); lathe(0, 1, floatArrayOf(.085f, -.10f, .075f, .06f, 0f, if (k == 0) .34f else .22f), nu = 7, soft = 1) }
            for (k in 0..4) { set(-1.20f + k * .24f, .10f, s * .30f); lathe(1, 1, floatArrayOf(.07f, -.10f, .065f, .05f, 0f, .19f), nu = 7, soft = 1) } }
        set(-.45f, 0f, 0f, rz = -.04f); ball(1, 0, .98f, .17f, .42f, 26, 12, 2.9f); set(.52f, .24f, 0f, rz = .5f); ball(1, 0, .20f, .42f, .44f, 14, 10)
        for (k in 0..4) { val u = k / 4f; knob(2, mix(-2.45f, -.95f, u), mix(7.1f, 5.65f, u) - .22f * sin(u * 3.1f), 0f, .30f, .25f, .30f); knob(2, mix(-2.3f, -.75f, u), mix(7.45f, 6.05f, u) - .22f * sin(u * 3.1f), 0f, .13f, .24f, .08f, 10) }
        for (k in 0..5) { val u = k / 5f; knob(3, mix(-.8f, 1.35f, u), mix(5.35f, 4.75f, u) + .15f * sin(u * 3.1f), 0f, .26f, .24f, .28f); knob(3, mix(-.7f, 1.4f, u), mix(5.75f, 5.1f, u) + .15f * sin(u * 3.1f), 0f, .11f, .25f, .08f, 10) }
        for (b in 4..5) for (k in 0..2) for (s in intArrayOf(-1, 1)) { val x = (b - 4) * 1.02f - .95f + k * .34f; val big = 1.0f - .10f * abs((b - 4) * 3 + k - 2); set(); tube(b, 0, floatArrayOf(x - REX[b * 2], 5.25f - .28f * (x + .9f) - REX[b * 2 + 1], s * .12f, x + .05f - REX[b * 2], 4.95f - REX[b * 2 + 1], s * .82f * big, x - .05f - REX[b * 2], 4.0f - REX[b * 2 + 1], s * .92f * big, x - .30f - REX[b * 2], 3.35f - REX[b * 2 + 1], s * .30f), 8, 16) { .085f } }
        knob(6, 1.7f, 4.4f, 0f, .52f, .42f, .52f); for (s in intArrayOf(-1, 1)) { knob(6, 1.85f, 3.95f, s * .36f, .46f, .22f, .13f) }
        for (i in 0..1) { val z = if (i == 0) .62f else -.62f; val b = 7 + i; val q = i * .5f; bone(b, z, .19f, 1.75f, 3.95f, 1.15f + q, 2.35f); bone(b, z, .16f, 1.15f + q, 2.35f, 2.0f + q, 1.15f); bone(b, z, .13f, 2.0f + q, 1.15f, 1.35f + q, .25f); for (k in -1..1) { set(.95f + q - REX[b * 2], .15f - REX[b * 2 + 1], z + k * .22f, ry = k * .3f); ball(b, 0, .46f, .13f, .12f, 14, 8) } }
        for (k in 0..4) { val u = k / 4f; knob(9, 2.25f + 2.0f * u, 4.45f - .85f * u, 0f, .28f - .07f * u, .24f - .06f * u, .26f - .07f * u); knob(9, 2.3f + 2f * u, 4.8f - .9f * u, 0f, .09f, .20f - .06f * u, .07f, 8); knob(10, 4.55f + 1.7f * u, 3.5f - .42f * u + .5f * u * u, 0f, .20f - .10f * u, .17f - .08f * u, .18f - .09f * u, 10) }
        // Such small arms. He has one of them in his hand soon
        bone(11, .55f, .085f, -.95f, 4.55f, -1.35f, 4.0f, -1.75f, 4.25f); knob(11, -1.78f, 4.28f, .55f, .12f, .12f, .14f, 10)
    }.fire(), 12, paints(3).paint(0, 0xFFFFF0CF.toInt(), .55f, felt = .25f, bump = .16f).paint(1, C.WHITE, .2f).paint(2, 0xFF241A38.toInt(), .8f))

    // ---- the treasure ----
    /** 0 the round step, 1 the pillar with its cushion (top at 0), 2 the plate for the label. */
    fun shrine() = Prop(Clay().apply { set(); lathe(0, 0, floatArrayOf(0f, 0f, 5.0f, 0f, 5.05f, .06f, 5.0f, .24f, 4.7f, .27f, 4.68f, .30f, 4.62f, .50f, 4.5f, .54f, 0f, .54f), nu = 64, soft = 2); set(0f, .29f, 0f); hoop(0, 1, 4.72f, .06f, nu = 64, nv = 6)
        set(0f, -.98f, 0f); box(1, 0, .62f, .72f, .62f, .05f, 2); set(0f, -1.60f, 0f); box(1, 1, .74f, .10f, .74f, .05f, 2); set(0f, -.24f, 0f); box(1, 1, .76f, .09f, .76f, .05f, 2)
        set(0f, 0f, 0f); sheet(1, 2, 32, 16) { u, v, o -> val a = u * TAU; val c = (v - .5f) * TAU / 2; val r = cos(c).coerceAtLeast(0f).pow(.6f); o[0] = .70f * r * edge(cos(a), .45f); o[2] = .70f * r * edge(sin(a), .45f); o[1] = .17f * sin(c) * (1 - .45f * exp(-(o[0] * o[0] + o[2] * o[2]) * 7f)) }; for (x in intArrayOf(-1, 1)) for (z in intArrayOf(-1, 1)) { set(x * .68f, -.05f, z * .68f); ball(1, 1, .10f, .13f, .10f, 10, 7) }
        set(0f, 0f, 0f, rx = -.5f); box(2, 1, 1.0f, .36f, .06f, .05f, 2); for (k in 0..3) { set(-.62f + k * .41f, .06f * cos(-.5f), .06f * sin(.5f) + .07f, rx = -.5f); ball(2, 3, .13f, .15f, .02f, 14, 6) }; set(0f, -.2f, .10f, rx = -.5f); box(2, 3, .7f, .03f, .015f, .01f, 1)
        set(); sheet(3, 2, 48, 18) { u, v, o -> val a = u * TAU; val r = .60f * (1 - (1 - v).pow(2.6f)).pow(1 / 2.6f) + .05f * v * v; val fold = 1 + .10f * v * v * sin(a * 9); o[0] = r * fold * cos(a); o[2] = r * fold * sin(a); o[1] = 1.02f * (1 - v.pow(2.4f)) + .03f * v * sin(a * 9 + 1) }; set(0f, 1.06f, 0f); ball(3, 1, .10f, .12f, .10f, 14, 8); set(0f, .42f, .60f, rx = -.12f); sheet(3, 1, 30, 5) { u, v, o -> val a = u * TAU; val c = (v - .5f) * TAU / 2; val q = .20f * (.70f + .30f * cos(a * 5)) * cos(c); o[0] = q * sin(a); o[1] = q * cos(a); o[2] = .03f * sin(c) }
    }.fire(), 4, paints(4).paint(0, 0xFFC9C2DE.toInt(), .22f, bump = .05f).paint(1, GOLD, .22f, metal = 1f).paint(2, 0xFF8A1E5A.toInt(), .7f, felt = 1f, bump = .2f).paint(3, C.INK, .4f))
    /** Two bells of glass, 1 wide and 1.9 high: one for the treasure, one for the ending. */
    fun jars() = Prop(Clay().apply { for (b in 0..1) { set(); lathe(b, b, floatArrayOf(1.0f, 0f, 1.0f, .5f, .99f, 1.15f, .84f, 1.58f, .5f, 1.80f, 0f, 1.86f), nu = 40, soft = 4); set(0f, 1.95f, 0f); ball(b, 0, .11f, nu = 16, nv = 10) } }.fire(), 2, paints(2).paint(0, 0xFFBFE9FF.toInt(), .05f, pattern = Lens.GLASS, bump = 0f).paint(1, 0xFFBFE9FF.toInt(), .34f, pattern = Lens.GLASS, bump = 0f), shades = false, glass = true)
    /** 0 as it lies there and hangs from a hand by its top, 1 as it is worn. */
    fun sock() = Prop(Clay().apply { set(); tube(0, 0, floatArrayOf(0f, 0f, 0f, 0f, -.35f, 0f, .0f, -.70f, .02f, .12f, -.98f, .02f, .48f, -1.06f, .0f, .72f, -1.04f, 0f), 18, 40, .62f) { t -> .20f + .03f * sin(t * 6f) }; set(.76f, -1.04f, 0f); ball(0, 1, .22f, .20f, .15f, 16, 10); set(.02f, -.95f, 0f, rz = .6f); ball(0, 1, .22f, .19f, .15f, 16, 10); set(); hoop(0, 1, .20f, .045f, 1f, .66f, 20, 8, .09f)
        // The hole that its toe always looked out of
        set(.60f, -.90f, .125f, rx = -.4f); ball(0, 2, .075f, .065f, .03f, 12, 8)
        sole(1, 1, 1); for (k in 0..1) { set(0f, .02f + k * .02f, .02f + k * .22f, rx = TAU / 4 - .1f); hoop(1, 2, .20f - .01f * k, .055f, 1.12f, .76f, 20, 8) }; set(0f, .22f, 0f); hoop(1, 2, .15f, .05f, nu = 18); set(0f, .33f, 0f); hoop(1, 1, .15f, .06f, nu = 18)
    }.fire(), 2, paints(3).paint(0, RED, .8f, C.WHITE, Pattern.STRIPES, felt = 1f, bump = .25f, glow = .05f).paint(1, RED, .8f, felt = 1f, bump = .25f, glow = .05f).paint(2, C.WHITE, .8f, felt = 1f, bump = .2f))

    // ---- what they brought ----
    /** 0..5 the sandwich, layer by layer, 6 the gadget, 7 its lamp, 8 the bear. */
    fun luggage() = Prop(Clay().apply {
        for (b in 0..5 step 5) { set(); sheet(b, 0, 28, 14) { u, v, o -> val a = u * TAU; val c = (v - .5f) * TAU / 2; val r = cos(c).coerceAtLeast(0f).pow(.5f); o[0] = .60f * r * edge(cos(a), .7f); o[2] = .46f * r * edge(sin(a), .7f); o[1] = sin(c) * if (b == 5 && c > 0) .26f else .09f } }; for (k in 0..13) { val a = k * 2.4f; val r = .09f + .030f * k; set(cos(a) * r, .235f - .28f * r * r, sin(a) * r * .75f, rx = .3f, ry = k * 1f); ball(5, 5, .035f, .018f, .022f, 6, 4) }
        set(); sheet(1, 1, 44, 8) { u, v, o -> val a = u * TAU; val c = v * TAU; val r = .52f + .16f * cos(c); o[0] = r * cos(a); o[2] = r * .76f * sin(a); o[1] = .03f * sin(c) + .06f * sin(a * 9) * ease(.4f, .68f, r) }
        for (k in 0..2) { set(-.30f + k * .30f, 0f, .06f * (k % 2)); lathe(2, 2, floatArrayOf(0f, -.05f, .23f, -.05f, .26f, 0f, .23f, .05f, 0f, .05f), nu = 20, soft = 2) }; set(0f, 0f, 0f, ry = .5f); box(3, 3, .50f, .035f, .44f, .03f, 2); for (k in 0..2) { set(-.28f + k * .28f, 0f, 0f); lathe(4, 4, floatArrayOf(0f, -.035f, .27f, -.035f, .29f, 0f, .27f, .035f, 0f, .035f), nu = 20, soft = 2) }
        set(); box(6, 6, .30f, .20f, .10f, .07f, 3); set(-.08f, .02f, .10f); box(6, 7, .15f, .12f, .02f, .015f, 1); for (k in 0..2) { set(.18f, .10f - k * .10f, .11f); ball(6, if (k == 1) 3 else 2, .038f, nu = 10, nv = 6) }; set(.22f, .18f, 0f); lathe(6, 9, floatArrayOf(.022f, 0f, .015f, .26f, 0f, .27f), nu = 7, soft = 1); set(); ball(7, 8, .075f, nu = 12, nv = 8)
        set(0f, 0f, 0f); ball(8, 10, .24f, .27f, .21f, 18, 12); set(0f, .40f, .02f); ball(8, 10, .22f, .20f, .19f, 18, 12); set(0f, .36f, .19f); ball(8, 11, .09f, .075f, .06f, 12, 8); set(0f, .40f, .25f); ball(8, 12, .035f, nu = 8, nv = 6); set(0f, .0f, .13f); ball(8, 11, .15f, .17f, .10f, 14, 8)
        for (s in intArrayOf(-1, 1)) { set(s * .16f, .56f, 0f); ball(8, 10, .085f, .085f, .05f, 12, 8); set(s * .075f, .45f, .19f); ball(8, 12, .028f, nu = 8, nv = 6); set(s * .26f, .08f, .06f, rz = s * 1.0f); ball(8, 10, .08f, .17f, .08f, 10, 7); set(s * .13f, -.24f, .12f); ball(8, 10, .10f, .09f, .15f, 10, 7) }
    }.fire(), 9, paints(13).paint(0, 0xFFE0923F.toInt(), .55f, bump = .14f).paint(1, 0xFF6FCB3A.toInt(), .4f, bump = .1f).paint(2, 0xFFE8302A.toInt(), .2f).paint(3, 0xFFFFC52B.toInt(), .35f).paint(4, 0xFFE8788A.toInt(), .4f, C.WHITE, 0f, bump = .1f).paint(5, 0xFFFFF1C8.toInt(), .5f).paint(6, 0xFFFF8A2E.toInt(), .25f).paint(7, 0xFF58FFB0.toInt(), .2f, glow = 1.0f).paint(8, 0xFFFF3A3A.toInt(), .2f, glow = 2f).paint(9, 0xFFD8DCE8.toInt(), .25f, metal = 1f).paint(10, 0xFFA8683A.toInt(), .9f, felt = 1f, bump = .35f).paint(11, 0xFFF2D2A0.toInt(), .9f, felt = 1f, bump = .3f).paint(12, C.INK, .2f))
    /** Hooked on at 0 and very long, so that nobody ever sees where it ends. */
    fun ropes() = Prop(Clay().apply { for (b in 0..3) { set(); lathe(b, 0, floatArrayOf(0f, 0f, .06f, .02f, .06f, 6f, .06f, 14f, .06f, 24f), nu = 10, soft = 1); set(0f, .05f, 0f); ball(b, 1, .13f, .17f, .10f, 12, 8) } }.fire(), 4, paints(2).paint(0, 0xFFF2D9A0.toInt(), .7f, 0xFFB07A3C.toInt(), Pattern.SWIRL, felt = .6f, bump = .2f).paint(1, GOLD, .25f, metal = 1f))
    const val BEAMS = 15
    fun lasers() = Prop(Clay().apply { for (b in 0 until BEAMS) { set(); lathe(b, 0, floatArrayOf(.022f, 0f, .022f, 1f), nu = 6, soft = 1) } }.fire(), BEAMS, paints(1).paint(0, 0xFFFF1838.toInt(), .5f, glow = 7f), shades = false)
    fun moon() = Prop(Clay().apply { ball(0, 0, 1f, nu = 48, nv = 30) }.fire(), 1, paints(1).paint(0, 0xFFFFF0CC.toInt(), 1f, pattern = Lens.MOON, glow = 1.6f), shades = false)
    /** The morning after: 0 a red cord on brass posts, 1..5 visitors from behind, some with a telephone, 6 plasters for the columns. */
    fun visitors() = Prop(Clay().apply { for (k in 0..4) { val x = (k - 2) * 3.0f; set(x, 0f, 0f); lathe(0, 0, floatArrayOf(0f, 0f, .34f, .0f, .32f, .08f, .07f, .14f, .06f, 1.35f, .14f, 1.42f, .12f, 1.56f, 0f, 1.62f), nu = 16, soft = 2); if (k < 4) { set(); tube(0, 1, floatArrayOf(x, 1.36f, 0f, x + .7f, .98f, 0f, x + 1.5f, .84f, 0f, x + 2.3f, .98f, 0f, x + 3f, 1.36f, 0f), 9, 20) { .085f } } }
        for (b in 1..5) { set(0f, 0f, 0f); ball(b, 2, .62f, .60f, .55f, 18, 11, 2.3f); set(0f, -1.3f, 0f); ball(b, 3 + b % 3, 1.0f, .85f, .6f, 18, 9, 2.4f); if (b == 1) for (s in intArrayOf(-1, 1)) { set(s * .5f, .45f, 0f); ball(b, 2, .26f, nu = 14, nv = 9) }; if (b == 3) { set(0f, .62f, 0f); ball(b, 2, .30f, .26f, .28f, 14, 9) }; if (b == 5) { set(0f, .42f, 0f); lathe(b, 4, floatArrayOf(0f, 0f, .85f, .02f, .84f, .06f, .5f, .08f, .42f, .42f, 0f, .46f), nu = 22, soft = 2) }
            if (b % 2 == 0) { set(.62f, .62f, -.35f); box(b, 6, .24f, .42f, .05f, .04f, 2); set(.62f, .10f, -.2f); ball(b, 2, .19f, .24f, .16f, 12, 8) } }
        for (i in 0..5) for (k in 0..1) { set(COLUMNS[i] + .05f, 2.3f + 1.3f * ((i * 2) % 3), CZ + .70f, rz = .8f + k * TAU / 4); box(6, 7, .62f, .17f, .05f, .04f, 2) }
    }.fire(), 7, paints(8).paint(0, GOLD, .22f, metal = 1f).paint(1, 0xFFC8203A.toInt(), .6f, felt = 1f, bump = .2f).paint(2, 0xFF3A2440.toInt(), .8f, felt = .5f).paint(3, 0xFF2F6FA8.toInt(), .8f, felt = .8f).paint(4, 0xFFE8763A.toInt(), .8f, felt = .8f).paint(5, 0xFF3E8A5A.toInt(), .8f, felt = .8f).paint(6, 0xFF20242E.toInt(), .3f).paint(7, 0xFFFFD0A0.toInt(), .7f, felt = .4f))
}
