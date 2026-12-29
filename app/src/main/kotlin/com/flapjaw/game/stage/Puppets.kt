package com.flapjaw.game.stage

import com.flapjaw.game.ui.C
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** Moving parts of a puppet. HEAD and JAW share one space: y 0 is where the mouth splits, z looks at the audience. GEAR.. are six loose things on the head. */
object B {
    const val BODY = 0; const val HEAD = 1; const val JAW = 2; const val EYE = 3; const val LID = 5; const val LOW = 7; const val BROW = 9; const val TONGUE = 11
    const val ARM = 12; const val HAND = 14; const val FOOT = 16; const val TIE = 18; const val GEAR = 19; const val ALL = 25
}

/** Paints of a puppet. */
internal object P {
    const val SKIN = 0; const val PALE = 1; const val EYE = 2; const val MOUTH = 3; const val TONGUE = 4; const val TOOTH = 5; const val NOSE = 6; const val INK = 7; const val BRASS = 8
    const val GEAR = 9; const val TRIM = 10; const val SUIT = 11; const val COLLAR = 12; const val SHOE = 13
}

/** Proportions of a head: half width, half depth, crown above and chin below the mouth, squareness, eyes, nose, smile. [lid] is how far the upper lids are open at rest, 1 = wide awake. */
class Face(val w: Float, val d: Float, val top: Float, val chin: Float, val n: Float, val eyeX: Float, val eyeY: Float, val eye: Float, val noseY: Float, val nose: Float, val smile: Float, val lid: Float, val brow: Float) {
    /** How far the crown or chin reaches out at height y, 1 at the mouth. */
    fun wide(y: Float) = (1 - (abs(y) / if (y > 0) top else chin).coerceIn(0f, 1f).pow(n)).pow(1 / n)
    fun front(x: Float, y: Float) = d * (wide(y).pow(n) - (abs(x) / w).pow(n)).coerceAtLeast(0f).pow(1 / n)
    val eyeZ = front(eyeX, eyeY) - eye * .32f
}

/** The eight puppets. A new one needs a Face, a hat in gear(), a costume in body() and colours in paints(). */
object Puppets {
    val FACES = arrayOf(
        Face(.93f, .84f, 1.30f, .62f, 2.35f, .29f, .60f, .315f, .20f, .175f, 0.24f, .80f, .0f),
        Face(1.02f, .88f, 1.12f, .66f, 2.7f, .32f, .50f, .30f, .14f, .20f, 0.21f, .66f, .05f),
        Face(1.10f, .86f, 1.02f, .60f, 2.3f, .45f, .56f, .335f, .22f, .12f, 0.27f, .95f, .0f),
        Face(1.00f, .88f, 1.10f, .58f, 2.15f, .33f, .47f, .32f, .13f, .12f, 0.27f, .86f, .0f),
        Face(.90f, .84f, 1.18f, .66f, 2.3f, .30f, .56f, .29f, .16f, .13f, 0.23f, .84f, .0f),
        Face(1.03f, .90f, 1.06f, .62f, 2.2f, .35f, .45f, .30f, .12f, .15f, 0.25f, .74f, .0f),
        Face(1.00f, .86f, 1.16f, .60f, 2.5f, .34f, .54f, .33f, .15f, .22f, 0.30f, .92f, .0f),
        Face(1.08f, .90f, 1.04f, .72f, 2.9f, .33f, .46f, .28f, .12f, .16f, 0.18f, .58f, -.10f))
    /** Where the jaw hangs: the line the screws sit on. */
    const val HINGE = -.40f

    fun build(kind: Int): Solid = Clay().apply { val f = FACES[kind]; head(f, kind); features(f, kind); body(kind); limbs(kind); gear(f, kind); rest(f, kind) }.fire()

    /** A puppet of this kind without its hat, [fine] times smoother in the face; [more] puts horns, fur and the like on it, on any part. Paints P.GEAR and P.TRIM are free for them. */
    fun own(kind: Int, fine: Int = 1, more: Clay.() -> Unit): Solid = Clay().apply { val f = FACES[kind]; head(f, kind, fine); features(f, kind, fine); body(kind); limbs(kind); rest(f, kind); more() }.fire()

    /** A bald head alone, [fine] times smoother, to be a giant; [dent] touches every corner of its skin, [more] puts things on it. */
    fun giant(kind: Int, fine: Int, dent: (FloatArray) -> Unit, more: Clay.() -> Unit): Solid = Clay().apply { val f = FACES[kind]; head(f, kind, fine, dent); features(f, kind, minOf(2, fine)); rest(f, kind); more() }.fire()

    /** Half of the head: outer wall, a rounded lip, then the hollow of the mouth, all following the curve of the smile. */
    private fun Clay.half(f: Face, bone: Int, up: Boolean, fine: Int) {
        val lip = .055f; val tall = if (up) f.top else -f.chin; val hollow = if (up) .34f else .05f; val s = if (up) 1 else -1
        fun put(k: Float, y: Float, u: Float, o: FloatArray) {
            val a = u * TAU; val c = cos(a); val q = sin(a)
            o[0] = f.w * k * sign(c) * abs(c).pow(2 / f.n); o[1] = y; o[2] = f.d * k * sign(q) * abs(q).pow(2 / f.n)
        }
        set(); sheet(bone, P.SKIN, 56 * fine, 30 * fine) { u, v, o ->
            if (v < .8f) { val y = v / .8f; val a = (1 - y.pow(1.15f)) * TAU / 4; val h = abs(tall) - lip; put(cos(a).coerceAtLeast(0f).pow(2 / f.n), s * (lip + h * sin(a).coerceAtLeast(0f).pow(2 / f.n)), u, o) }
            else { val a = (v - .8f) / .2f * TAU / 4; put(1 - lip * (1 - cos(a)) * 1.1f, s * lip * (1 - sin(a)), u, o) }
        }
        // The lining starts under the lip so no light shows between them; it faces out of the mouth
        sheet(bone, P.MOUTH, 40 * fine, 9, round = false) { u, v, o -> val k = (if (up) 1 - v else v) * (1 - lip * 1.05f); put(k, s * (.004f + hollow * (1 - (k / (1 - lip)).pow(3))) * if (up) 1f else .9f, u, o) }
    }
    private fun sign(x: Float) = if (x < 0) -1f else 1f

    private fun Clay.head(f: Face, kind: Int, fine: Int = 1, dent: ((FloatArray) -> Unit)? = null) {
        // Everything near the mouth bends upwards to the sides
        warp = { o -> o[1] += f.smile * (o[0] / f.w).let { it * it } * exp(-(o[1] / .42f).let { it * it }) - f.smile * .28f * exp(-(o[1] / .42f).let { it * it }) }
        val smile = warp!!; if (dent != null) warp = { o -> smile(o); dent(o) }
        half(f, B.HEAD, true, fine); half(f, B.JAW, false, fine); warp = smile
        set(y = -.02f, z = f.d * .16f); sheet(B.TONGUE, P.TONGUE, 24, 14) { u, v, o ->
            val a = u * TAU; val b = (v - .5f) * TAU / 2; o[0] = f.w * .52f * cos(b) * cos(a); o[1] = .13f * sin(b); o[2] = f.d * .66f * cos(b) * sin(a)
            o[1] -= .05f * exp(-(o[0] / .07f).let { it * it }) * (if (o[1] > 0) 1f else 0f) - .05f * o[2]
        }
        // Two front teeth; the rabbit's hang over the lip
        val out = if (kind == 4) .035f else -.125f; val long = if (kind == 4) .17f else .145f
        for (s in intArrayOf(-1, 1)) { set(s * .112f, -long * .62f, f.front(.112f, 0f) + out, rx = .06f, rz = s * -.03f); box(B.HEAD, P.TOOTH, .104f, long, .045f, .042f) }
        warp = null
        for (s in intArrayOf(-1, 1)) { // Brass screws at the hinge, slot and all
            val x = f.w * (1 - (abs(HINGE) / f.d).pow(f.n)).pow(1 / f.n); val y = f.smile * ((x / f.w).pow(2) - .28f)
            set(s * (x - .02f), y, HINGE, rz = s * -TAU / 4); lathe(B.HEAD, P.BRASS, floatArrayOf(0f, -.06f, .15f, -.05f, .165f, .02f, .13f, .065f, .05f, .085f, 0f, .088f), nu = 20, soft = 3)
            set(s * (x + .062f), y, HINGE, rx = .6f); box(B.HEAD, P.INK, .012f, .02f, .10f, .008f, 1)
        }
    }

    private fun Clay.features(f: Face, kind: Int, fine: Int = 1) {
        for (i in 0..1) { val s = i * 2 - 1
            set(); ball(B.EYE + i, P.EYE, 1f, nu = 32 * fine, nv = 20 * fine)
            // Lids: half a shell each, round at the rim
            val lid = floatArrayOf(0f, 1.09f, .42f, 1.005f, .77f, .77f, 1.0f, .43f, 1.09f, .07f, 1.085f, -.02f, 1.045f, -.05f, 1.0f, -.02f)
            lathe(B.LID + i, P.SKIN, lid, nu = 30 * fine, soft = 2 * fine)
            set(rx = TAU / 2); lathe(B.LOW + i, P.SKIN, lid, nu = 30 * fine, soft = 2 * fine)
            if (kind == 3) for (k in 0..2) { val a = s * (.35f + k * .36f); set()
                tube(B.LID + i, P.INK, floatArrayOf(sin(a) * 1.06f, 0f, cos(a) * 1.06f, sin(a) * 1.28f, .07f, cos(a) * 1.25f, sin(a * 1.12f) * 1.46f, .30f, cos(a) * 1.36f), 7, 12) { t -> .065f * (1 - t * .8f) } }
            // Brows are felt strips; a girl's thin arch, a tough one's bar
            val thick = floatArrayOf(.062f, .085f, .05f, .042f, .055f, .06f, .058f, .105f)[kind]; val arch = floatArrayOf(.10f, .07f, .11f, .12f, .09f, .10f, .13f, .02f)[kind]; val l = if (kind == 7) .27f else .23f
            set(); tube(B.BROW + i, P.INK, floatArrayOf(-l, -arch * .5f, 0f, -l * .4f, arch * .6f, .035f, l * .4f, arch * .6f, .035f, l, -arch * .5f, 0f), 10, 16) { t -> thick * (.62f + .5f * sin(t * 3.1f)) }
        }
        set(0f, f.noseY, f.front(0f, f.noseY) + f.nose * .45f); ball(B.HEAD, P.NOSE, f.nose * 1.12f, f.nose, f.nose, 26 * fine, 16 * fine)
        if (kind == 5) { // Round brass spectacles
            for (s in intArrayOf(-1, 1)) { set(s * f.eyeX, f.eyeY - .02f, f.eyeZ + f.eye * .80f)
                sheet(B.HEAD, P.BRASS, 36, 8) { u, v, o -> val a = u * TAU; val b = v * TAU; val r = f.eye * 1.05f + .026f * cos(b); o[0] = r * cos(a); o[1] = r * sin(a); o[2] = .026f * sin(b) } }
            set(); tube(B.HEAD, P.BRASS, floatArrayOf(-.05f, f.eyeY + .05f, f.eyeZ + f.eye * .84f, 0f, f.eyeY + .10f, f.eyeZ + f.eye * .95f, .05f, f.eyeY + .05f, f.eyeZ + f.eye * .84f), 8, 12) { .024f }
        }
    }

    private fun Clay.body(kind: Int) {
        val wide = floatArrayOf(.90f, 1.10f, .96f, 1.08f, .92f, 1.04f, 1.0f, 1.12f)[kind]
        set(); lathe(B.BODY, P.SUIT, if (kind == 3) floatArrayOf(0f, .24f, .5f, .22f, .92f, .17f, .95f, .22f, .74f, .52f, .52f, .92f, .40f, 1.18f, .27f, 1.36f, 0f, 1.40f)
            else floatArrayOf(0f, .13f, .42f, .13f, .66f, .22f, .74f, .48f, .67f, .82f, .52f, 1.10f, .32f, 1.32f, 0f, 1.40f), wide, wide * .84f, nu = 36, soft = 5)
        fun front(y: Float) = wide * .84f * when { y > 1f -> .58f; y > .7f -> .69f; else -> .74f }
        when (kind) {
            0 -> { set(0f, 1.24f, .02f); ring(B.TIE, P.COLLAR, .37f, .105f, 1f, .9f) }
            1 -> { // Waistcoat buttons, a white shirt front and a bow tie
                set(0f, .92f, front(.9f) - .115f, rx = -.32f); ball(B.BODY, P.PALE, .25f, .40f, .11f, 22, 12)
                for (k in 0..1) { set(0f, .55f - k * .22f, front(.5f) - k * .012f); ball(B.BODY, P.BRASS, .055f, .055f, .035f, 12, 8) }
                bow(B.TIE, P.COLLAR, 0f, 1.16f, .56f, .30f) }
            2 -> { set(0f, 1.20f, 0f); ring(B.TIE, P.COLLAR, .40f, .10f, 1f, .9f); set(0f, 1.33f, 0f); ring(B.TIE, P.COLLAR, .36f, .095f, 1f, .9f)
                set(0f, .66f, front(.6f) - .03f, rx = -.1f); star(B.BODY, P.TRIM, .23f, .06f) }
            3 -> { // Round white collar in two leaves, a pearl between
                for (s in intArrayOf(-1, 1)) { set(s * .22f, 1.17f, .33f, rx = .95f, ry = s * .45f, rz = s * -.25f); ball(B.TIE, P.PALE, .27f, .19f, .05f, 20, 10, 2.3f) }
                set(0f, 1.18f, .50f); ball(B.TIE, P.TRIM, .07f, nu = 14, nv = 10) }
            4 -> { // A knitted scarf with one loose end
                set(0f, 1.24f, .02f); ring(B.TIE, P.COLLAR, .40f, .14f, 1f, .9f)
                set(.20f, .92f, front(.8f) + .035f, rx = -.14f, rz = -.12f); box(B.TIE, P.COLLAR, .13f, .27f, .05f, .045f) }
            5 -> { // Pointed collar over a round jumper
                for (s in intArrayOf(-1, 1)) { set(s * .17f, 1.16f, .43f, rx = -.55f, ry = s * .35f, rz = s * .55f); box(B.TIE, P.PALE, .19f, .085f, .035f, .03f) }
                for (k in 0..2) { set(0f, .92f - k * .24f, front(.92f - k * .24f) + .01f); ball(B.BODY, P.BRASS, .05f, .05f, .03f, 12, 8) } }
            6 -> { // A ruff, and pompons down the front
                set(0f, 1.22f, .0f); sheet(B.TIE, P.COLLAR, 96, 8) { u, v, o -> val a = u * TAU; val b = v * TAU; val r = .52f + .25f * cos(b); o[0] = r * cos(a); o[2] = r * .92f * sin(a); o[1] = .045f * sin(b) + .075f * sin(a * 14) * ease(.3f, .75f, r) }
                for (k in 0..1) { set(0f, .80f - k * .32f, front(.7f)); fluff(B.BODY, P.TRIM, .105f) } }
            7 -> { // Jacket: open front, turned up collar, zip
                for (s in intArrayOf(-1, 1)) { set(s * .27f, 1.17f, .30f, rx = -.25f, ry = s * .75f, rz = s * -.35f); box(B.TIE, P.COLLAR, .20f, .19f, .055f, .05f)
                    for (k in 0..2) { set(s * (.47f + k * .06f), 1.06f - k * .13f, .42f - k * .01f); ball(B.BODY, P.BRASS, .036f, nu = 8, nv = 6) } }
                set(0f, .80f, front(.8f) - .06f, rx = -.13f); box(B.BODY, P.PALE, .15f, .42f, .07f, .05f) }
        }
    }
    private fun Clay.ring(bone: Int, paint: Int, r: Float, t: Float, sx: Float, sz: Float) = sheet(bone, paint, 36, 12) { u, v, o -> val a = u * TAU; val b = v * TAU; val q = r + t * cos(b); o[0] = q * cos(a) * sx; o[1] = t * sin(b); o[2] = q * sin(a) * sz }
    private fun Clay.star(bone: Int, paint: Int, r: Float, t: Float) = sheet(bone, paint, 40, 8) { u, v, o -> val a = u * TAU; val b = (v - .5f) * TAU / 2; val q = r * (.74f + .26f * cos(a * 5)) * cos(b).coerceAtLeast(0f).pow(.7f); o[0] = q * sin(a); o[1] = q * cos(a); o[2] = t * sin(b) }
    private fun Clay.fluff(bone: Int, paint: Int, r: Float) = sheet(bone, paint, if (r > .12f) 28 else 16, if (r > .12f) 18 else 10) { u, v, o -> val a = u * TAU; val b = (v - .5f) * TAU / 2; val q = r * (1 + .13f * sin(a * 7 + v * 9) * sin(b * 9) * cos(b)); o[0] = q * cos(b) * cos(a); o[1] = q * sin(b); o[2] = q * cos(b) * sin(a) }
    /** Two puffed loops with a fold, and the knot. */
    private fun Clay.bow(bone: Int, paint: Int, x: Float, y: Float, z: Float, w: Float) {
        for (s in intArrayOf(-1, 1)) { set(x, y, z, ry = s * -.18f); sheet(bone, paint, 26, 18) { u, v, o ->
            val a = u * TAU; val t = v; val h = w * (.20f + .56f * sin(t * 1.9f).coerceAtLeast(0f)) * if (t > .86f) sqrt((1 - ((t - .86f) / .14f).pow(2)).coerceAtLeast(0f)) else 1f; val fold = 1 - .22f * exp(-((a - TAU / 4) / .35f).pow(2)) * (1 - t * .7f)
            o[0] = s * t * w; o[1] = h * sin(a) * .98f; o[2] = h * .52f * cos(a) * fold } }
        set(x, y, z + w * .06f); ball(bone, paint, w * .19f, w * .25f, w * .20f, 16, 10, 2.4f)
    }

    private fun Clay.limbs(kind: Int) {
        for (i in 0..1) { val s = i * 2 - 1
            set(); lathe(B.ARM + i, P.SUIT, floatArrayOf(0f, -.03f, .15f, 0f, .165f, .2f, .15f, .6f, .16f, .97f, 0f, 1.0f), nu = 16, soft = 5)
            set(0f, -.015f, 0f); ring(B.HAND + i, if (kind == 7 || kind == 2) P.TRIM else P.PALE, .125f, .062f, 1f, .92f)
            // A mitten with three soft fingers and a thumb, palm to the audience
            set(0f, .18f, 0f); ball(B.HAND + i, P.SKIN, .185f, .20f, .125f, 20, 12, 2.3f)
            for (k in -1..1) { set(k * .115f, .32f - abs(k) * .025f, 0f, rz = k * -.22f); ball(B.HAND + i, P.SKIN, .082f, .15f, .088f, 14, 10) }
            set(s * -.20f, .17f, .035f, rz = s * .85f); ball(B.HAND + i, P.SKIN, .075f, .14f, .08f, 14, 10)
            set(0f, .0f, .07f, ry = s * .14f); lathe(B.FOOT + i, P.SHOE, floatArrayOf(0f, -.12f, .20f, -.12f, .25f, -.05f, .22f, .06f, .12f, .15f, 0f, .17f), .92f, 1.35f, 2.2f, 24, 3)
        }
    }

    private fun Clay.gear(f: Face, kind: Int) { val g = B.GEAR
        when (kind) {
            0 -> for (k in 0..2) { val s = k - 1f; set(); tube(g + k, P.INK, floatArrayOf(0f, -.10f, 0f, s * .03f, .16f, 0f, s * .12f, .36f, .02f, s * .27f, .50f + (1 - abs(s)) * .12f, .03f, s * .36f, .44f + (1 - abs(s)) * .2f, .05f), 10, 22) { t -> .068f * (1 - t * .45f) } }
            1 -> { set(); lathe(g, P.GEAR, floatArrayOf(0f, .06f, .55f, .04f, .82f, .03f, .93f, .10f, .90f, .135f, .80f, .09f, .62f, .10f, .585f, .16f, .575f, .34f, .52f, .54f, .34f, .68f, 0f, .72f), 1f, .92f, nu = 40, soft = 4)
                lathe(g, P.TRIM, floatArrayOf(.55f, .10f, .612f, .115f, .62f, .19f, .612f, .265f, .55f, .28f), 1f, .92f, nu = 40, soft = 3)
                set(.60f, .20f, .12f, ry = 1.35f, rz = .5f); bow(g, P.TRIM, .0f, 0f, 0f, .17f) }
            2 -> for (i in 0..1) { val s = i * 2 - 1f; set(); tube(g + i, P.INK, floatArrayOf(0f, -.10f, 0f, s * .05f, .18f, .02f, s * .14f, .40f, .04f, s * .30f, .60f, .06f), 10, 20) { .042f }
                set(s * .33f, .69f, .06f); ball(g + i, P.GEAR, .155f, nu = 22, nv = 14) }
            3 -> { bowAt(f); }
            4 -> for (i in 0..1) { val s = i * 2 - 1f; for (inner in 0..1) { set(z = inner * .045f, y = inner * .05f); sheet(g + i, if (inner == 0) P.GEAR else P.TRIM, 26, 24) { u, v, o ->
                val a = u * TAU; val t = v; val r = (if (inner == 0) .235f else .15f) * (sin((t * .93f + .07f).pow(.72f) * 3.1416f).coerceAtLeast(0f)).pow(.62f); val y = -.10f + t * if (inner == 0) 1.16f else .98f
                o[0] = r * cos(a) + s * .02f; o[1] = y; o[2] = (if (inner == 0) .42f else .30f) * r * sin(a) - (if (sin(a) > 0 && inner == 0) .055f * sin(a) * sin(t * 3.14f) else 0f) } } }
            5 -> { val spots = ArrayList<FloatArray>()
                for (row in 0..2) { val many = intArrayOf(8, 7, 4)[row]; for (k in 0 until many) { val a = (k - (many - 1) / 2f) / (many - 1) * floatArrayOf(3.5f, 3.0f, 2.2f)[row]; val y = f.top * floatArrayOf(.62f, .93f, 1.10f)[row]
                    val r = floatArrayOf(.93f, .60f, .27f)[row]; spots.add(floatArrayOf(sin(a) * f.w * r * 1.03f, y + .02f * sin(k * 2.1f), -.10f + cos(a) * f.d * r * if (row == 0) -.75f else .85f, .235f + .03f * sin(k * 3.7f + row))) } }
                for ((k, q) in spots.withIndex()) { val b = g + if (q[0] < -.3f) 0 else if (q[0] > .3f) 1 else 2; curl(b, q[0], q[1] - f.top * .75f, q[2], q[3], k) } }
            6 -> { set(); lathe(g, P.GEAR, floatArrayOf(0f, -.06f, .50f, -.05f, .53f, .0f, .47f, .10f, .25f, .56f, .07f, .93f, 0f, .96f), nu = 32, soft = 4)
                set(0f, 1.0f, 0f); fluff(g, P.TRIM, .165f); set(0f, 0f, 0f); for (k in 0 until 11) { val a = k / 11f * TAU; set(cos(a) * .52f, .0f, sin(a) * .52f); fluff(g, P.TRIM, .10f) } }
            7 -> for (k in 0..4) { val s = k - 2f; val h = floatArrayOf(.44f, .60f, .72f, .60f, .44f)[k]; set(sx = 1f, sy = h, sz = .8f); lathe(g + k, P.GEAR, floatArrayOf(0f, -.35f, .20f, -.30f, .235f, 0f, .16f, .42f, .075f, .82f, .03f, .98f, 0f, 1f), nu = 18, soft = 3) }
        }
    }
    private fun Clay.bowAt(f: Face) { set(); bow(B.GEAR, P.GEAR, 0f, .16f, .0f, .62f)
        for (s in intArrayOf(-1, 1)) { set(s * .14f, -.03f, .02f, rz = s * .55f, rx = -.15f); box(B.GEAR, P.GEAR, .10f, .20f, .035f, .03f) } }
    /** A snail of hair. */
    private fun Clay.curl(bone: Int, x: Float, y: Float, z: Float, r: Float, k: Int) { set(x, y, z, ry = x * .9f + if (z < -.3f) 3.14f * 0 else 0f, rx = -.35f)
        val dir = if (k % 2 == 0) 1 else -1; val path = FloatArray(27) { i -> val t = i / 3 / 8f; val a = dir * (t * 7.6f + k); val q = r * (1 - t * .86f); when (i % 3) { 0 -> cos(a) * q; 1 -> sin(a) * q; else -> t * r * .75f } }
        tube(bone, P.INK, path, 9, 28) { t -> r * .46f * (1 - t * .35f) }; ball(bone, P.INK, r * .8f, r * .8f, r * .55f, 12, 8) }

    /** Where things sit on the head and the light their neighbours take away. */
    private fun Clay.rest(f: Face, kind: Int) {
        for (i in 0..1) { val s = i * 2 - 1; shade(B.HEAD, s * f.eyeX, f.eyeY, f.eyeZ, f.eye * 1.22f, .75f, P.SKIN); shade(B.BODY, s * .62f, .95f, .1f, .22f, .5f) }
        shade(B.HEAD, 0f, f.noseY, f.front(0f, f.noseY) + f.nose * .3f, f.nose * 1.25f, .8f, P.SKIN)
        if (kind == 1 || kind == 6) shade(B.HEAD, 0f, f.top + .02f, 0f, .62f, .7f, P.SKIN)
        // Under the chin, and what the head keeps from the shoulders
        dim(B.JAW, P.SKIN) { _, y, _ -> mix(.55f, 1f, ease(-f.chin, -f.chin * .35f, y)) }
        dim(B.BODY, P.SUIT) { _, y, _ -> mix(.45f, 1f, ease(1.36f, .85f, y)) * mix(.6f, 1f, ease(.12f, .4f, y)) }
        for (b in intArrayOf(B.HEAD, B.JAW)) { dim(b, P.MOUTH) { x, y, z -> mix(.35f, 1f, ease(-f.d * .7f, f.d * .9f, z)) * (if (y > .05f) .75f else 1f) * mix(1f, .8f, abs(x)) }
            blush(b, P.SKIN) { x, y, z -> if (z < 0) 0f else exp(-(((abs(x) - f.w * .70f) / .20f).pow(2) + ((y - .13f) / .16f).pow(2))) } }
        dim(B.TONGUE, P.TONGUE) { _, _, z -> mix(.35f, 1f, ease(-.4f, .5f, z)) }
        if (kind == 4) blush(B.HAND, P.SKIN) { _, _, _ -> 0f }
    }

    private val LOOSE = intArrayOf(3, 1, 2, 1, 2, 3, 1, 5)
    /** Where loose part [i] is fixed on the head, and how it leans: x, y, z, lean, nod. null = not worn. */
    fun pin(kind: Int, i: Int, o: FloatArray): Boolean { val f = FACES[kind]
        if (i >= LOOSE[kind]) return false
        o.fill(0f)
        when (kind) {
            0 -> { o[0] = (i - 1) * .10f; o[1] = f.top - .03f; o[3] = -(i - 1) * .22f }
            1 -> { o[0] = -.05f; o[1] = f.top - .24f; o[2] = -.04f; o[3] = .13f; o[4] = -.10f }
            2 -> { o[0] = (i * 2 - 1) * .34f; o[1] = f.top - .10f; o[3] = -(i * 2 - 1) * .14f }
            3 -> { o[0] = .34f; o[1] = f.top - .10f; o[2] = .12f; o[3] = -.34f; o[4] = -.05f }
            4 -> { o[0] = (i * 2 - 1) * .33f; o[1] = f.top - .10f; o[2] = -.06f; o[3] = -(i * 2 - 1) * .13f }
            5 -> { o[1] = f.top * .75f }
            6 -> { o[0] = -.16f; o[1] = f.top - .10f; o[3] = .20f; o[4] = -.05f }
            7 -> { val a = (i - 2) * .50f; o[0] = kotlin.math.sin(a) * .70f; o[1] = f.top * (.40f + .52f * cos(a)) + .02f; o[2] = -.05f; o[3] = -a * .85f }
        }
        return true
    }

    // Costume, its second colour and pattern; collar; hat, its trim; iris. One line per puppet
    private val WEAR = arrayOf(
        intArrayOf(0xFFF7F0DC.toInt(), 0xFF1F8E8A.toInt(), 1, 0xFF1F8E8A.toInt(), C.INK, C.MUSTARD, 0xFF7A4A1E.toInt()),
        intArrayOf(0xFF2B2350.toInt(), 0xFF453A78.toInt(), 0, C.MUSTARD, 0xFF241C42.toInt(), 0xFFE23A24.toInt(), 0xFF3E7A3A.toInt()),
        intArrayOf(0xFF2A7FA8.toInt(), C.WHITE, 0, 0xFFE8513A.toInt(), 0xFFF0442C.toInt(), 0xFFFFD36B.toInt(), 0xFF2A7A5A.toInt()),
        intArrayOf(0xFF7A3FA8.toInt(), 0xFFFFE3EC.toInt(), 2, C.WHITE, 0xFF0FA08E.toInt(), 0xFFFFE9C9.toInt(), 0xFF2F6FA8.toInt()),
        intArrayOf(0xFFE9643F.toInt(), 0xFFFFC46B.toInt(), 0, 0xFFF4B22E.toInt(), 0xFFF3F6FA.toInt(), 0xFFFF9EB5.toInt(), 0xFF6A4A2A.toInt()),
        intArrayOf(0xFF1F8F7E.toInt(), 0xFFF7B32B.toInt(), 7, C.WHITE, C.INK, C.WHITE, 0xFF5A3A8A.toInt()),
        intArrayOf(0xFFF0442C.toInt(), 0xFFFFD04A.toInt(), 9, 0xFFFFF4E2.toInt(), 0xFFE8402A.toInt(), 0xFFFFD04A.toInt(), 0xFF2D6FB0.toInt()),
        intArrayOf(0xFF2A2342.toInt(), C.WHITE, 0, 0xFF3A3158.toInt(), 0xFF10A896.toInt(), 0xFF6A5FA0.toInt(), 0xFF8A5A1A.toInt()))

    /** 12 floats a paint, as the shader reads them: colour + roughness, second colour + pattern, felt, metal, bump, glow. */
    fun paints(kind: Int, color: Int): FloatArray {
        val o = FloatArray(PAINTS * 12); val w = WEAR[kind]
        fun put(p: Int, c: Int, rough: Float, felt: Float = 0f, metal: Float = 0f, bump: Float = .05f, glow: Float = 0f, second: Int = C.WHITE, pattern: Float = 0f) {
            val i = p * 12; for (k in 0..2) { o[i + k] = light(c, 16 - k * 8); o[i + 4 + k] = light(second, 16 - k * 8) }
            o[i + 3] = rough; o[i + 7] = pattern; o[i + 8] = felt; o[i + 9] = metal; o[i + 10] = bump; o[i + 11] = glow
        }
        put(P.SKIN, color, .20f, .05f, bump = .06f); put(P.PALE, 0xFFFBF3E4.toInt(), .55f, .6f, bump = .16f)
        put(P.EYE, C.WHITE, .04f, bump = 0f, second = w[6], pattern = Pattern.EYE); put(P.MOUTH, 0xFF861426.toInt(), 1f, .3f, pattern = Pattern.MOUTH); put(P.TONGUE, 0xFFF0506C.toInt(), .24f, bump = .08f, pattern = Pattern.INNER); put(P.TOOTH, 0xFFFFF9EC.toInt(), .12f, bump = .01f)
        put(P.NOSE, if (color == C.TOMATO || kind == 0) C.MUSTARD else if (kind == 4) 0xFFFF7F9C.toInt() else 0xFFF0442C.toInt(), .14f, bump = .02f); put(P.INK, 0xFF2A2048.toInt(), if (kind == 5) .28f else .5f, if (kind == 5) .15f else .5f, bump = .12f)
        put(P.BRASS, 0xFFF0B24A.toInt(), .24f, metal = 1f, bump = .03f)
        val gloss = kind != 1 && kind != 4 && kind != 6
        put(P.GEAR, w[4], if (gloss) .24f else .6f, if (gloss) .1f else .75f, bump = if (gloss) .04f else .18f, second = w[5], pattern = if (kind == 6) Pattern.SWIRL else 0f, glow = if (kind == 2) .55f else 0f)
        put(P.TRIM, w[5], .5f, if (kind == 2 || kind == 3) .1f else .7f, bump = .14f)
        put(P.SUIT, w[0], .75f, .95f, bump = .22f, second = w[1], pattern = w[2].toFloat()); put(P.COLLAR, w[3], .7f, .9f, bump = .2f, second = w[0], pattern = if (kind == 4) Pattern.KNIT else 0f); put(P.SHOE, if (kind == 1 || kind == 7) 0xFF3A2A5A.toInt() else 0xFF7A3B22.toInt(), .2f, bump = .03f)
        return o
    }
}
