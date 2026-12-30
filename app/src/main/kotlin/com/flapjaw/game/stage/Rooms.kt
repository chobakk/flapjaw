package com.flapjaw.game.stage

import com.flapjaw.game.ui.C
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

/** What the lens sees, so that rooms can fit themselves to any screen: at depth z the picture reaches from [low] to [top] and [half] to either side of [mid]. */
class Sight {
    /** Eye: distance, height. At z 0: half width, middle, upper and lower edge. The cast: half width, half height, and how much bigger than a single puppet it is. */
    var d = 16f; var ey = 3f; var w = 2.5f; var m = 0f; var up = 7f; var down = -2f; var wide = 1.5f; var tall = 1.9f; var size = 1f; var t = 0f; var wall = 30f
    /** Where the winner stands: x, z. */
    var cup = 0f; var cupZ = 0f
    /** Just behind the last row: light that is to be seen as a beam falls there, so that it doesn't fog the faces. */
    var back = -1f
    /** Colour of the page, linear. */
    val tint = FloatArray(3)
    /** Where the page shows its film (middle, half size, -1..1 of the picture), and how far the cinema's screen has come there, 0..1. How loud the voices are. */
    val film = FloatArray(4); var filmed = 0f; var loud = 0f; /** The microphone is on, 0..1. */ var live = 0f; val see = FloatArray(16); private val o = FloatArray(2)
    /** The point at depth z behind the spot ([px], [py]) of the picture. */
    fun at(px: Float, py: Float, z: Float): FloatArray { val s = see
        val a = s[0] - px * s[3]; val b = s[4] - px * s[7]; val e = -(s[8] - px * s[11]) * z - s[12] + px * s[15]; val c = s[1] - py * s[3]; val d = s[5] - py * s[7]; val f = -(s[9] - py * s[11]) * z - s[13] + py * s[15]
        val k = a * d - b * c; o[0] = (e * d - b * f) / k; o[1] = (a * f - e * c) / k; return o }
    fun half(z: Float) = w * (d - z) / d
    fun mid(z: Float) = m * (d - z) / d
    fun top(z: Float) = ey + (up - ey) * (d - z) / d
    fun low(z: Float) = ey + (down - ey) * (d - z) / d
}

/** One room. [air] is its light, see uAir in Shaders; [beams] are 3 vec4 each, see uBeam in Air. [fit] puts bones, lamps and beams where the picture needs them, in the room's own space. */
class Room(val floor: Thing, val body: List<Thing>, beams: Int, private val fit: Room.(Sight) -> Unit) {
    val air = FloatArray(32); val beams = FloatArray(beams * 12)
    fun set(i: Int, x: Float, y: Float, z: Float, w: Float = 0f) { air[i * 4] = x; air[i * 4 + 1] = y; air[i * 4 + 2] = z; air[i * 4 + 3] = w }
    fun beam(i: Int, ax: Float, ay: Float, az: Float, ar: Float, bx: Float, by: Float, bz: Float, br: Float, r: Float, g: Float, b: Float, short: Float = 1.2f) { floatArrayOf(ax, ay, az, ar, bx, by, bz, br, r, g, b, short).copyInto(beams, i * 12) }
    val b get() = body[0].bones
    /** [x]: how far the room is from the camera's middle. */
    fun pose(f: Sight, x: Float) {
        floor.bones.put(0, sx = f.wall, sy = 1f, sz = 1f); for (t in body) for (i in 0 until t.bones.n) t.bones.reset(i); fit(f)
        air[0] = x; air[12] += x; air[20] += x; for (i in beams.indices step 4) if (i % 12 < 8) beams[i] += x
        for (t in body) t.bones.slide(x); floor.bones.slide(x)
    }
}
fun Bones.put(b: Int, x: Float = 0f, y: Float = 0f, z: Float = 0f, sx: Float = 1f, sy: Float = sx, sz: Float = sx) { reset(b); move(b, x, y, z); size(b, sx, sy, sz) }
fun Bones.slide(x: Float) { for (i in 0 until n) m[i * 12 + 3] += x }

/**
 * The rooms of Place, side by side in one long house with a brick pier between them, open to the audience like a doll's house.
 * To change one: model with Clay (a part that moves or fits itself to the screen gets its own bone), give it paint(), place it in the room's fit.
 */
object Rooms {
    private const val GOLD = 0xFFF2B143.toInt(); private const val BULB = 0xFFFFC773.toInt(); private const val WOOD = 0xFF7E401E.toInt(); private const val DARK = 0xFF1A1020.toInt()

    /** One paint: colour, roughness, second colour, pattern, felt, metal, bump, glow. */
    private fun FloatArray.paint(i: Int, c: Int, rough: Float, second: Int = c, pattern: Float = 0f, felt: Float = 0f, metal: Float = 0f, bump: Float = if (metal > 0) .008f else .05f, glow: Float = 0f) = apply {
        val o = i * 12; for (k in 0..2) { this[o + k] = light(c, 16 - k * 8); this[o + 4 + k] = light(second, 16 - k * 8) }
        this[o + 3] = rough; this[o + 7] = pattern; this[o + 8] = felt; this[o + 9] = metal; this[o + 10] = bump; this[o + 11] = glow
    }
    private val RED = floatArrayOf(.80f, .008f, .004f)
    private fun FloatArray.dye(i: Int, c: FloatArray, k: Float, second: Float = k) { for (n in 0..2) { this[i * 12 + n] = c[n] * k; this[i * 12 + 4 + n] = c[n] * second } }
    private fun shade(c: Int, k: Float) = (255 shl 24) or (((c shr 16 and 255) * k).toInt() shl 16) or (((c shr 8 and 255) * k).toInt() shl 8) or ((c and 255) * k).toInt()

    // ---- shapes the rooms share ----
    private val boards by lazy { Clay().apply { sheet(0, 0, 8, 8, round = false) { u, v, o -> o[0] = u - .5f; o[1] = 0f; o[2] = mix(70f, -9f, v) } }.fire() }
    /** Ends where the stage does: behind that lie the stalls. */
    private val short by lazy { Clay().apply { sheet(0, 0, 8, 8, round = false) { u, v, o -> o[0] = u - .5f; o[1] = 0f; o[2] = mix(2.5f, -9f, v) } }.fire() }
    private val cloth by lazy { Clay().apply { sheet(0, 0, 360, 10, round = false) { u, v, o ->
        val x = (u - .5f) * 44; val h = v * 26; val drop = 1 - v * .35f
        o[0] = x + .10f * sin(x * 5.3f + 1); o[1] = h; o[2] = (.55f * sin(x * 2.9f + .5f * sin(x * .8f)) + .20f * sin(x * 6.7f + 2)) * drop + .06f * abs(sin(x * 1.7f + h * .3f))
    }; dim(0, 0) { _, _, z -> .30f + .70f * ease(-.6f, .45f, z) } }.fire() }
    private fun Clay.wall(bone: Int, paint: Int) { set(); sheet(bone, paint, 10, 6, round = false) { u, v, o -> o[0] = u - .5f; o[1] = v; o[2] = 0f } }
    private fun floor(c: Int, rough: Float = .24f, solid: Solid = boards) = Thing(solid, Bones(1), FloatArray(12).paint(0, c, rough, pattern = Pattern.WOOD, bump = .02f), shades = false, clear = true)
    private fun drapes(c: Int, sheen: Int, pattern: Float = Pattern.VELVET) = Thing(cloth, Bones(1), FloatArray(12).paint(0, c, .8f, sheen, pattern, felt = 1f, bump = .10f), shades = false)
    private fun Room.hang(t: Thing, f: Sight, z: Float = -7.2f) = t.bones.put(0, 0f, 0f, z, f.wall / 43f, 1f, 1f)

    /** A pillow of a star, [n] points. */
    private fun Clay.star(bone: Int, paint: Int, n: Int, r: Float, inner: Float, deep: Float) = sheet(bone, paint, n * 2, 4) { u, v, o ->
        val i = (u * n * 2 + .5f).toInt(); val a = i * PI.toFloat() / n; val k = (if (i % 2 == 0) r else inner) * floatArrayOf(0f, .94f, 1f, .94f, 0f)[(v * 4 + .5f).toInt()]
        o[0] = sin(a) * k; o[1] = cos(a) * k; o[2] = floatArrayOf(-1f, -.35f, 0f, .35f, 1f)[(v * 4 + .5f).toInt()] * deep
    }
    private fun Clay.rod(bone: Int, paint: Int, r: Float, vararg p: Float, nu: Int = 8, nv: Int = 10) = tube(bone, paint, p, nu, nv) { r }
    private fun Clay.ring(bone: Int, paint: Int, r: Float, thick: Float, nu: Int = 32, nv: Int = 8, flat: Float = 1f) = sheet(bone, paint, nu, nv) { u, v, o -> val a = u * TAU; val b = v * TAU; val k = r + thick * cos(b); o[0] = k * cos(a); o[1] = k * sin(a); o[2] = thick * flat * sin(b) }
    private fun Clay.bulb(bone: Int, paint: Int, r: Float) = ball(bone, paint, r, nu = 8, nv = 6)
    /** Bulbs along the four sides of a frame [w] by [h] half, each waiting for its turn. */
    private fun Clay.bulbs(bone: Int, paint: Int, x: Float, y: Float, z: Float, w: Float, h: Float, r: Float, gap: Float, open: Boolean, blink: Boolean) {
        var n = 0; fun one(a: Float, b: Float) { turn = if (blink) 1 + n++ % 240 else 0; set(x + a, y + b, z); bulb(bone, paint, r) }
        val up = (2 * h / gap).toInt(); val over = (2 * w / gap).toInt()
        for (i in 0..up) one(-w, -h + 2 * h * i / up); for (i in 1 until over) one(-w + 2 * w * i / over, h); for (i in 0..up) one(w, h - 2 * h * i / up)
        if (!open) for (i in 1 until over) one(w - 2 * w * i / over, -h); turn = 0
    }
    private fun Clay.frame(bone: Int, paint: Int, x: Float, y: Float, z: Float, w: Float, h: Float, thick: Float, deep: Float, r: Float) {
        for (s in intArrayOf(-1, 1)) { set(x + s * w, y, z); box(bone, paint, thick, h + thick, deep, r); set(x, y + s * h, z); box(bone, paint, w, thick, deep, r) }
    }
    /** A tied-back curtain at one side of the picture, 1 wide and 1 tall; [s] -1 hangs left. */
    private fun Clay.drape(bone: Int, paint: Int, s: Int) { set(); sheet(bone, paint, 72, 24, round = false) { u, v, o ->
        val a = if (s < 0) u else 1 - u; val w = if (v > .34f) .36f + .64f * ((v - .34f) / .66f).pow(1.7f) else .36f + .16f * (1 - v / .34f).pow(.7f)
        val f = a * 7 * TAU; o[0] = s * (1 - a * w); o[1] = v - .10f * a * exp2(-((v - .42f) / .12f)); o[2] = (sin(f) + .3f * sin(f * 2 + 1)) * (.07f + .10f * w) + .12f * sin(a * 3f)
    }; dim(bone, paint) { _, _, z -> .14f + .86f * ease(-.10f, .22f, z) } }
    private fun exp2(x: Float) = 2f.pow(-x * x)

    /** The brick between two rooms, with a bulkhead lamp. */
    fun pier(): Thing { val c = Clay()
        c.set(0f, 13f, -2.8f); c.box(0, 0, .95f, 13f, 4.6f, .06f); c.set(0f, .3f, -2.8f); c.box(0, 1, 1.02f, .3f, 4.68f, .06f)
        for (x in floatArrayOf(-.55f, -.30f)) c.set().rod(0, 2, .07f, x, 0f, 1.95f, x, 8f, 1.95f, x, 26f, 1.95f, nv = 8)
        c.set(.3f, 3.6f, 1.95f); c.ball(0, 3, .22f, .30f, .22f, 14, 10); for (k in -1..1) c.set(.3f, 3.6f + k * .17f, 1.95f, rx = TAU / 4).ring(0, 2, .25f - abs(k) * .05f, .022f, 18, 6)
        return Thing(c.fire(), Bones(1), FloatArray(48).paint(0, 0xFF7A3324.toInt(), .85f, 0xFF3A2620.toInt(), Pattern.BRICK).paint(1, DARK, .5f).paint(2, GOLD, .3f, metal = 1f).paint(3, BULB, .4f, pattern = Pattern.GLOW, glow = 3.5f), shades = false) }

    fun build(p: Place): Room = when (p) { Place.FOYER -> foyer(); Place.DRESSING -> dressing(); Place.STUDIO -> studio(); Place.CINEMA -> cinema(); Place.JURY -> jury(); Place.PODIUM -> podium() }

    // ---- the stage: velvet, an arch of running bulbs, footlights ----
    private fun foyer(): Room {
        val c = Clay(); val r = 2.28f; val leg = 2.75f; val path = FloatArray(27) { i -> val k = i / 3; val a = (k - 1) / 6f * PI.toFloat(); when { k == 0 -> floatArrayOf(-r, 0f, 0f)[i % 3]; k == 8 -> floatArrayOf(r, 0f, 0f)[i % 3]; else -> floatArrayOf(-r * cos(a), leg + r * sin(a), 0f)[i % 3] } }
        fun rim(o: Float) = FloatArray(27) { i -> val k = i / 3; val a = (k - 1) / 6f * PI.toFloat(); val q = r + o; when { k == 0 -> floatArrayOf(-q, 0f, .1f)[i % 3]; k == 8 -> floatArrayOf(q, 0f, .1f)[i % 3]; else -> floatArrayOf(-q * cos(a), leg + q * sin(a), .1f)[i % 3] } }
        c.set().tube(0, 0, path, 14, 64, .45f) { .30f }; for (o in floatArrayOf(-.29f, .29f)) c.set().tube(0, 1, rim(o), 8, 64) { .065f }
        val far = 2 * leg + PI.toFloat() * r; val n = 34
        for (i in 0..n) { val s = far * i / n; val a = (s - leg) / r; c.turn = 1 + i; when { s < leg -> c.set(-r, s + .12f, .19f); s > far - leg -> c.set(r, far - s + .12f, .19f); else -> c.set(-r * cos(a), leg + r * sin(a), .19f) }; c.bulb(0, 2, .105f) }; c.turn = 0
        for (s in intArrayOf(-1, 1)) { c.set(s * r, .16f, 0f); c.box(0, 1, .46f, .16f, .34f, .05f) }
        c.set(0f, leg + r + .10f, .16f); c.star(0, 1, 5, .62f, .30f, .20f); c.set(0f, leg + r + .10f, .20f); c.star(0, 3, 5, .44f, .21f, .22f)
        for (i in 0..1) { val s = i * 2 - 1; c.drape(1 + i, 4, s)
            c.set(rx = TAU / 4).ring(3 + i, 1, .30f, .055f, 28, 8, 1.4f); c.set(0f, .10f, 0f, rx = TAU / 4).ring(3 + i, 1, .30f, .04f, 28, 8, 1.4f); c.set(s * -.12f, -.34f, .30f); c.lathe(3 + i, 1, floatArrayOf(0f, .30f, .10f, .26f, .13f, .16f, .06f, .08f, .13f, .02f, .17f, -.34f, 0f, -.36f), nu = 14, soft = 3) }
        c.set().sheet(5, 4, 180, 8, round = false) { u, v, o -> val q = (u * 5) % 1f; val sag = .50f + .50f * sin(q * PI.toFloat()); val fold = sin((1 - v) * TAU * 2.2f - .6f) * .07f * sin(q * PI.toFloat()); o[0] = u * 2 - 1; o[1] = -(1 - v) * sag; o[2] = fold + .10f * (1 - v) + if (q < .06f || q > .94f) .05f else 0f }
        c.set().sheet(5, 5, 180, 2, round = false) { u, v, o -> val q = (u * 5) % 1f; val sag = .50f + .50f * sin(q * PI.toFloat()); o[0] = u * 2 - 1; o[1] = -sag - (1 - v) * .13f + .02f; o[2] = .17f + .012f * sin(u * 900) }
        for (i in 0 until 5) { val x = (i - 2) * .92f; c.set(x, .02f, 0f); c.sheet(6, 1, 44, 8) { u, v, o -> val a = u * TAU; val t = v * TAU / 4; val k = cos(t).coerceAtLeast(0f) * (1 + .05f * cos(a * 11) * (1 - v)); o[0] = .32f * k * cos(a); o[1] = .30f * sin(t); o[2] = .24f * k * sin(a) }; c.set(x, .11f, -.21f); c.bulb(6, 2, .10f) }
        val velvet = drapes(0xFF1E1A60.toInt(), 0xFF5F56E8.toInt()) // blue behind the red puppet
        val p = FloatArray(72).paint(0, 0xFF6A0D22.toInt(), .3f).paint(1, GOLD, .26f, metal = 1f).paint(2, BULB, .3f, pattern = Pattern.GLOW, glow = 5.5f).paint(3, 0xFFFFE2A0.toInt(), .3f, glow = .9f).paint(4, 0xFF66081A.toInt(), .8f, 0xFFB01A24.toInt(), Pattern.VELVET, felt = 1f, bump = .12f).paint(5, GOLD, .5f, shade(GOLD, .5f), metal = .5f, felt = .6f)
        return Room(floor(WOOD), listOf(Thing(c.fire(), Bones(7), p, shades = false, twin = true), velvet), 2) { f ->
            hang(velvet, f); val s = minOf(f.size, f.top(-2.4f) * .88f / 5.8f).coerceAtLeast(.6f); b.put(0, 0f, 0f, -2.4f, s)
            val z = 1.4f; val span = (f.half(z) * .42f).coerceIn(1.5f, 3.2f); val high = maxOf(8f, f.top(z) * 1.06f)
            for (i in 0..1) { val e = i * 2 - 1; val x = f.mid(z) + e * (f.half(z) * 1.05f - span); b.put(1 + i, x, 0f, z, span, high, minOf(2.2f, span)); b.put(3 + i, x + e * span * .81f, high * .33f, z + .08f, span * .66f, .9f, minOf(2.2f, span) * .78f) }
            b.put(5, f.mid(1.9f), f.top(1.9f) + .06f, 1.9f, f.half(1.9f) * 1.08f, maxOf(.9f, f.top(1.9f) * .13f), 1f); b.put(6, 0f, 0f, 2.7f + .5f * (f.size - 1), minOf(f.half(2.7f) / 2.5f, maxOf(1f, f.wide / 1.7f)).coerceAtMost(1.35f), 1f, 1f)
            set(0, 0f, .40f, .06f); set(1, .10f, .075f, .13f); set(2, .16f, .06f, .035f); set(3, 0f, 3.2f * s, -.9f, 3.2f * s); set(4, 1.5f, .80f, .30f); set(5, 0f, .35f, 1.7f, 1.3f); set(6, .5f, .28f, .11f)
            val h = f.half(1f); val y = f.top(1f); beam(0, f.mid(1f) - h * .96f, y * 1.02f, f.back, .16f, .15f, .1f, f.back, 1.5f * s, .85f, .60f, .32f); beam(1, f.mid(1f) + h * .96f, y * 1.02f, f.back - .3f, .14f, -.15f, .1f, f.back - .3f, 1.4f * s, .30f + f.tint[0] * .55f, .22f + f.tint[1] * .55f, .2f + f.tint[2] * .55f)
        }
    }

    // ---- behind the scenes: brick, the mirror with its bulbs, costumes ----
    private fun dressing(): Room {
        val c = Clay(); c.wall(0, 0)
        c.set(0f, 1.42f, 0f); c.box(1, 1, 2.9f, .09f, .85f, .05f); for (s in intArrayOf(-1, 1)) { c.set(s * 2.15f, .68f, -.05f); c.box(1, 1, .66f, .68f, .72f, .05f); for (k in 0..2) { c.set(s * 2.15f, .28f + k * .42f, .68f); c.box(1, 2, .56f, .17f, .035f, .03f); c.set(s * 2.15f, .28f + k * .42f, .76f); c.ball(1, 3, .055f, nu = 10, nv = 6) } }
        c.frame(1, 1, 0f, 3.45f, -.5f, 2.05f, 1.75f, .24f, .13f, .06f); c.set(0f, 3.45f, -.5f).sheet(1, 4, 6, 6, round = false) { u, v, o -> o[0] = (u - .5f) * 3.9f; o[1] = (v - .5f) * 3.3f; o[2] = 0f }
        c.bulbs(1, 5, 0f, 3.45f, -.30f, 2.05f, 1.75f, .135f, .52f, open = true, blink = false)
        // Pots, brushes, a scent bottle, a wig block with its moustache
        for ((i, x) in floatArrayOf(-2.4f, -2.02f, 2.45f, 1.3f).withIndex()) { c.set(x, 1.51f, .25f - i * .1f); c.lathe(1, 6 + i % 2, floatArrayOf(0f, 0f, .17f, 0f, .18f, .20f, .14f, .27f, 0f, .28f), nu = 16, soft = 2); if (i < 2) for (k in 0..3) { val a = k * 1.7f + i; c.set().rod(1, if (k % 2 == 0) 3 else 7, .022f, x, 1.7f, .2f, x + .12f * cos(a), 2.25f + .1f * k, .2f + .1f * sin(a), nv = 7) } }
        c.set(1.85f, 1.51f, .1f); c.lathe(1, 8, floatArrayOf(0f, 0f, .20f, .02f, .12f, .10f, .12f, .24f, .30f, .42f, .34f, .70f, .22f, .98f, 0f, 1.04f), nu = 20, soft = 3); c.set(1.85f, 2.10f, .42f); c.ball(1, 9, .17f, .05f, .05f, 12, 6)
        // Left: playbills, a shelf of hat boxes
        for (k in 0..2) { val x = -4.1f - (k % 2) * 1.5f; val y = 3.0f + (k / 2) * 2.3f + (k % 2) * .5f; c.set(x, y, -.95f, rz = (k - 1) * .06f); c.box(2, 6 + k, .62f, .88f, .02f, .02f, 1); c.set(x, y + .12f, -.92f, rz = k * .3f); c.star(2, if (k == 1) 9 else 3, if (k == 0) 5 else 12, .42f, if (k == 0) .2f else .30f, .03f); c.set(x, y - .62f, -.92f); c.box(2, 9, .42f, .05f, .01f, .01f, 1) }
        c.set(-4.6f, 1.55f, -.55f); c.box(2, 1, 1.5f, .06f, .45f, .04f); for (k in 0..2) { c.set(-5.5f + k * .95f, 1.62f, -.5f); c.lathe(2, 10 + k % 2, floatArrayOf(0f, 0f, .40f, 0f, .40f, .46f, .43f, .47f, .43f, .60f, 0f, .62f), nu = 20, soft = 1) }
        // Right: the costume rail
        for (x in floatArrayOf(3.4f, 7.0f)) c.set().rod(3, 3, .06f, x, 0f, .2f, x, 2f, .2f, x, 4.1f, .2f); c.set().rod(3, 3, .055f, 3.4f, 4.05f, .2f, 5.2f, 4.05f, .2f, 7.0f, 4.05f, .2f)
        for (k in 0..6) { val x = 3.8f + k * .48f; c.set(x, 1.0f, .2f, ry = 1.0f + .12f * (k % 3)); val long = if (k % 2 == 0) 0f else .5f
            c.lathe(3, intArrayOf(9, 10, 7, 11, 6, 12, 9)[k], floatArrayOf(0f, long, .62f, long, .56f, .5f + long, .34f, 1.55f, .46f, 2.2f, .42f, 2.52f, .10f, 2.72f, 0f, 2.74f), sz = .34f, nu = 20, soft = 3); c.set(x, 4.0f, .2f, ry = 1.2f).ring(3, 3, .13f, .018f, 12, 6) }
        // A shaded lamp on a cord
        c.set().rod(4, 13, .025f, 0f, .4f, 0f, 0f, 4f, 0f, 0f, 9f, 0f, nv = 6); c.set(); c.lathe(4, 13, floatArrayOf(.62f, 0f, .56f, .08f, .20f, .36f, .10f, .52f, 0f, .54f), nu = 24, soft = 3); c.set(0f, .10f, 0f); c.ball(4, 5, .19f, nu = 12, nv = 8)
        val p = FloatArray(14 * 12).paint(0, 0xFF8A3E2C.toInt(), .85f, 0xFF4A322C.toInt(), Pattern.BRICK).paint(1, 0xFF6B3A24.toInt(), .35f, pattern = Pattern.PLANK).paint(2, 0xFF8A4C2C.toInt(), .3f, pattern = Pattern.PLANK).paint(3, GOLD, .28f, metal = 1f).paint(4, DARK, .6f, pattern = Pattern.MIRROR).paint(5, 0xFFFFD08A.toInt(), .3f, pattern = Pattern.GLOW, glow = 5f)
            .paint(6, C.TEAL, .3f).paint(7, C.TOMATO, .35f, felt = .3f).paint(8, 0xFFE7C39A.toInt(), .6f, felt = .4f).paint(9, 0xFF3B2A6A.toInt(), .8f, felt = 1f, bump = .2f).paint(10, C.PINK, .5f, C.WHITE, Pattern.STRIPES).paint(11, C.MUSTARD, .6f, C.TOMATO, Pattern.DOTS, felt = .5f).paint(12, C.SKY, .6f, 0xFF2A5FA8.toInt(), Pattern.STRIPES, felt = .5f).paint(13, 0xFF17382F.toInt(), .3f)
        return Room(floor(0xFF6A4226.toInt(), .4f), listOf(Thing(c.fire(), Bones(5), p, shades = false)), 1) { f ->
            val s = f.size.coerceAtMost(2.2f); b.put(0, 0f, 0f, -6.9f, f.wall, 26f, 1f); for (i in 1..3) b.put(i, 0f, 0f, -5.7f, s)
            // The sides step in on narrow screens so that something of them shows
            val room = f.half(-5.7f) / s; val x = minOf(0f, room - 5.6f).coerceAtLeast(-1.2f) * s; b.move(2, -x / s, 0f, 0f); b.move(3, x / s, 0f, 0f)
            val lx = f.mid(-3f) + f.half(-3f) * .62f; val ly = maxOf(f.tall * 2 + 1.2f, f.top(-3f) * .80f); b.put(4, lx, ly, -3f); b.turnZ(4, .05f * sin(f.t * .8f))
            set(0, 0f, .22f, .10f); set(1, .12f, .08f, .07f); set(2, .09f, .045f, .03f); set(3, 0f, 3.4f * s, -4.3f, 4.2f * s); set(4, 2.6f, 1.35f, .52f); set(5, lx, ly - .4f, -3f, 3.6f); set(6, 1.7f, 1.0f, .42f)
            beam(0, lx, ly + .1f, -3f, .45f, lx, ly - 5.5f, -3f, 2.8f, .42f, .26f, .11f, 1.8f)
        }
    }

    // ---- the studio: foam, the control room's window, tape, a big microphone ----
    private fun studio(): Room {
        val c = Clay(); c.wall(0, 0)
        c.frame(1, 1, 0f, 0f, 0f, 2.3f, 1.05f, .16f, .20f, .05f); c.set(0f, 0f, .02f).sheet(1, 2, 4, 4, round = false) { u, v, o -> o[0] = (u - .5f) * 4.6f; o[1] = (v - .5f) * 2.1f; o[2] = 0f }
        // Someone's desk in there, with its little lights
        c.set(0f, -.80f, .02f); c.box(1, 3, 2.1f, .25f, .05f, .03f); for (i in 0..15) { c.turn = 1 + i * 7; c.set(-1.9f + i * .25f, -.68f + (i % 3) * .07f, .10f); c.ball(1, 4 + i % 2, .035f, nu = 6, nv = 4) }; c.turn = 0
        c.set(-1.2f, .02f, 0f); c.ball(1, 3, .36f, .42f, .05f, 16, 10); c.set(-1.2f, -.55f, 0f); c.ball(1, 3, .62f, .35f, .05f, 16, 10); c.set(-1.2f, .08f, .03f).ring(1, 3, .43f, .05f, 20, 6)
        // The red lamp: recording
        c.set(); c.box(2, 3, 1.02f, .42f, .20f, .08f); c.set(0f, 0f, .10f); c.box(2, 5, .92f, .33f, .15f, .08f); c.set(0f, .07f, .27f); c.ball(2, 6, .085f, .14f, .03f, 12, 8, 3f); c.set(0f, .02f, .27f).tube(2, 6, floatArrayOf(-.15f, .05f, 0f, -.11f, -.10f, 0f, 0f, -.15f, 0f, .11f, -.10f, 0f, .15f, .05f, 0f), 6, 16) { .022f }; c.set().rod(2, 6, .022f, 0f, -.13f, .27f, 0f, -.23f, .27f, nv = 7)
        for (s in intArrayOf(-1, 1)) { for (k in 0..1) { val r = .20f + k * .14f; c.set(s * .20f, .03f, .27f).tube(2, 6, FloatArray(15) { i -> val a = (i / 3 - 2) * .42f; floatArrayOf(s * r * cos(a), r * sin(a), 0f)[i % 3] }, 6, 14) { .020f } }; c.set().rod(2, 7, .03f, s * .7f, .4f, 0f, s * .7f, 5f, 0f, s * .7f, 12f, 0f, nv = 6) }
        // The tape machine and its reels
        c.set(0f, 1.35f, 0f); c.box(3, 8, 1.15f, 1.35f, .5f, .08f); c.set(0f, 1.62f, .5f); c.box(3, 3, 1.03f, .92f, .03f, .03f); c.set(0f, .40f, .52f); c.box(3, 7, .9f, .20f, .02f, .02f); for (i in 0..4) { c.set(-.7f + i * .35f, .40f, .60f, rx = TAU / 4); c.lathe(3, 3, floatArrayOf(0f, -.05f, .09f, -.05f, .09f, .06f, 0f, .07f), nu = 12, soft = 1) }
        for (s in intArrayOf(-1, 1)) { c.set(s * .28f, .84f, .54f); c.box(3, 9, .20f, .12f, .02f, .02f) }
        for (i in 0..1) { c.set().ring(4 + i, 7, .46f, .035f, 28, 6); c.set(rx = TAU / 4); c.lathe(4 + i, 7, floatArrayOf(0f, -.02f, .16f, -.02f, .16f, .05f, 0f, .06f), nu = 16, soft = 1); for (k in 0..2) { c.set(rz = k * TAU / 3); c.move(0f, .29f); c.box(4 + i, 7, .055f, .17f, .02f, .02f) }; c.set(z = -.03f).ring(4 + i, 3, .31f, .10f, 24, 6, .3f) }
        // The microphone: a ribbed capsule in a sprung ring, on a boom
        c.set(); c.lathe(6, 7, floatArrayOf(0f, -.62f, .22f, -.60f, .30f, -.50f, .31f, -.30f, .27f, -.26f, .27f, -.18f, 0f, -.18f), sz = .80f, n = 3f, nu = 24, soft = 3); c.lathe(6, 10, floatArrayOf(0f, -.20f, .30f, -.20f, .33f, -.05f, .33f, .35f, .24f, .58f, 0f, .66f), sz = .80f, n = 3f, nu = 28, soft = 4)
        for (k in 0..4) { c.set(0f, -.06f + k * .115f, 0f, rx = TAU / 4, sy = .82f).ring(6, 7, .335f - (if (k == 4) .05f else 0f), .024f, 28, 6) }; for (x in floatArrayOf(-.14f, .14f)) c.set().rod(6, 7, .026f, x, -.2f, .27f, x, .25f, .29f, x * .8f, .60f, .16f, nv = 10)
        c.set(0f, -.05f, -.02f).ring(6, 3, .56f, .045f, 32, 8); for (k in 0..3) { val a = (k + .5f) * TAU / 4; c.set().rod(6, 11, .016f, cos(a) * .30f, sin(a) * .30f - .05f, 0f, cos(a) * .56f, sin(a) * .56f - .05f, 0f, nv = 7) }
        c.set().tube(6, 3, floatArrayOf(.50f, -.28f, 0f, .75f, -.10f, -.1f, 1.2f, .75f, -.2f, 2.6f, 2.5f, -.4f, 5f, 5.4f, -.6f), 10, 26) { .055f }; c.set(.68f, -.12f, -.07f); c.ball(6, 7, .11f, nu = 12, nv = 8)
        c.set().sheet(7, 12, 40, 3) { u, v, o -> val a = u * TAU; val k = floatArrayOf(0f, .93f, 1f, 1f)[(v * 3 + .5f).toInt()]; o[0] = cos(a) * k; o[1] = floatArrayOf(.035f, .035f, .025f, 0f)[(v * 3 + .5f).toInt()]; o[2] = sin(a) * k }
        for ((i, r) in floatArrayOf(.90f, .62f, .30f).withIndex()) c.set(y = .036f + i * .001f, rx = -TAU / 4).sheet(7, if (i == 1) 12 else 13, 40, 1) { u, v, o -> val a = -u * TAU; val k = r - .05f * (1 - v); o[0] = cos(a) * k; o[1] = sin(a) * k; o[2] = 0f }
        val p = FloatArray(14 * 12).paint(13, 0xFFF3DDB4.toInt(), .9f, felt = 1f, bump = .25f).paint(0, 0xFF37406B.toInt(), .9f, pattern = Pattern.FOAM, felt = .7f).paint(1, 0xFF7A4326.toInt(), .35f, pattern = Pattern.PLANK).paint(2, 0xFFE58A34.toInt(), .1f, glow = .42f).paint(3, 0xFF15121F.toInt(), .4f).paint(4, C.LIME, .4f, glow = 2.6f).paint(5, 0xFFE8160E.toInt(), .2f, glow = 1.7f).paint(6, 0xFFFFE9D8.toInt(), .4f, glow = 2.2f).paint(7, 0xFFC9CCD6.toInt(), .24f, metal = 1f)
            .paint(8, 0xFF8A4A28.toInt(), .3f, pattern = Pattern.PLANK).paint(9, 0xFFFFC866.toInt(), .4f, glow = 1.1f).paint(10, 0xFF6F7484.toInt(), .45f, 0xFF20222C.toInt(), Pattern.DOTS, metal = .7f).paint(11, C.TOMATO, .5f).paint(12, C.TEAL, .9f, felt = 1f, bump = .25f)
        return Room(floor(0xFF4E2C3C.toInt(), .3f), listOf(Thing(c.fire(), Bones(8), p)), 1) { f ->
            val s = f.size.coerceAtMost(2.2f); val top = f.tall * 2; b.put(0, 0f, 0f, -6.4f, f.wall, 26f, 1f); val wy = maxOf(3.1f * s, top * .80f); b.put(1, .5f * s, wy, -6.2f, s * 1.05f)
            val ry = maxOf(top + .55f, minOf(top + 1.5f, f.top(-3.6f) * .84f)); b.put(2, 0f, ry, -3.6f, s.coerceAtMost(1.5f)); val lx = f.mid(-5f) - maxOf(f.half(-5f) - .75f * s, f.wide + 1.2f); b.put(3, lx, 0f, -5f, s)
            for (i in 0..1) { b.put(4 + i, lx + (i - .5f) * 1.02f * s, 2.0f * s, -5f + .58f * s, s); b.turnZ(4 + i, -f.t * 1.4f) }
            val mx = minOf(f.wide * .74f + .1f, f.half(1.5f) * .80f); b.put(6, mx, 1.42f + .02f * sin(f.t * .7f), 1.55f, .92f); b.turnY(6, -.45f); b.turnZ(6, .10f); b.put(7, 0f, .004f, -.2f, maxOf(1.9f, f.wide * 1.15f), 1f, maxOf(1.5f, f.wide * .8f))
            body[0].paints.dye(12, f.tint, .30f); val on = .05f + f.live * (1.6f + .35f * sin(f.t * 2.4f)); body[0].paints[5 * 12 + 11] = on; body[0].paints.dye(5, RED, .06f + .94f * f.live); body[0].paints[6 * 12 + 11] = .15f + 2.05f * f.live
            set(0, 0f, .55f, .12f); set(1, .075f, .085f, .17f); set(2, .05f, .035f, .06f); set(3, .5f * s, wy - .6f, -4.4f, 3.0f * s); set(4, 1.25f, .62f, .22f); set(5, 0f, ry - .2f, -3.0f, 3.4f); set(6, on * 1.15f, .06f, .04f)
            beam(0, f.mid(0f) - f.half(0f) * .8f, f.top(0f) * 1.05f, f.back, .2f, 0f, .2f, f.back, 1.6f * s, .34f, .33f, .42f)
        }
    }

    // ---- the cinema: a screen over the stage, a projector, heads in the stalls ----
    private fun cinema(): Room {
        val c = Clay(); c.set().sheet(0, 0, 2, 2, round = false) { u, v, o -> o[0] = u * 2 - 1; o[1] = v * 2 - 1; o[2] = 0f }
        for (b in 1..4) { c.set(); c.box(b, 1, 1f, 1f, .22f, .08f, 4); c.set(0f, 0f, .16f); c.box(b, 2, if (b < 3) 1f else .35f, if (b < 3) .35f else 1f, .16f, .05f, 3) }
        c.set(0f, -4f, 0f); c.box(5, 3, 1f, 4f, .10f, .05f); c.set(0f, -.03f, .04f); c.box(5, 1, 1f, .06f, .14f, .04f)
        // Seats, and who is in them
        for (i in -5..5) { c.set(i * 1.16f, 0f, 0f); c.ball(6, 4, .53f, .62f, .15f, 14, 10, 4.5f); c.set(i * 1.16f, .52f, .02f); c.box(6, 1, .20f, .05f, .10f, .03f, 2) }
        for (i in 0..4) { c.set(); c.ball(7 + i, 5, .46f, .44f, .42f, 18, 12, 2.4f)
            when (i) { 0 -> { c.set(0f, .30f, 0f, rz = .12f); c.lathe(7, 6, floatArrayOf(0f, .52f, .22f, .52f, .34f, .40f, .35f, .06f, .55f, .02f, .55f, -.03f, 0f, -.04f), nu = 20, soft = 2) }
                1 -> for (s in intArrayOf(-1, 1)) { c.set(s * .20f, .62f, 0f, rz = -s * .22f); c.ball(8, 5, .11f, .40f, .08f, 12, 8) }
                2 -> for (k in -2..2) { c.set(sin(k * .45f) * .42f, .10f + cos(k * .45f) * .42f, 0f, rz = -k * .45f); c.lathe(9, 6, floatArrayOf(.10f, 0f, .06f, .18f, 0f, .36f), nu = 8, soft = 1) }
                3 -> { c.set(0f, .34f, 0f); c.lathe(10, 6, floatArrayOf(.30f, 0f, .16f, .40f, 0f, .80f), nu = 16, soft = 1); c.set(0f, 1.14f, 0f); c.ball(10, 5, .10f, nu = 10, nv = 6) }
                else -> for (k in 0..6) { val a = k * TAU / 7; c.set(cos(a) * .30f, .26f + .10f * (k % 2), sin(a) * .22f); c.ball(11, 6, .22f, nu = 10, nv = 7) } } }
        // The projector
        c.set(); c.box(12, 7, .62f, .42f, .34f, .08f); c.set(-.78f, .05f, 0f, rz = TAU / 4); c.lathe(12, 1, floatArrayOf(0f, -.2f, .16f, -.2f, .17f, .10f, .24f, .30f, .20f, .32f, .12f, .24f, 0f, .24f), nu = 18, soft = 2); c.set(-1.04f, .05f, 0f); c.ball(12, 8, .14f, nu = 12, nv = 8); for (k in 0..2) { val a = k * TAU / 3 + .5f; c.set().rod(12, 7, .05f, 0f, -.3f, 0f, cos(a) * .7f, -2.6f, sin(a) * .7f, nv = 7) }
        for (b in 13..14) { c.set().ring(b, 7, .50f, .05f, 28, 6); c.set().ring(b, 5, .33f, .13f, 24, 6, .4f); for (k in 0..2) { c.set(rz = k * TAU / 3); c.move(0f, .26f); c.box(b, 7, .05f, .24f, .03f, .02f) } }
        // Fans of plaster light at the sides
        for (i in 0..1) { c.set(); c.lathe(15 + i, 1, floatArrayOf(0f, -.75f, .10f, -.7f, .20f, -.1f, .42f, .25f, .40f, .28f, .15f, .10f, 0f, .10f), sz = .55f, nu = 18, soft = 3); c.set(0f, .22f, 0f); c.ball(15 + i, 8, .24f, .12f, .14f, 10, 6) }
        val drape = drapes(0xFF3A1238.toInt(), 0xFFB0307A.toInt())
        val p = FloatArray(9 * 12).paint(0, DARK, .9f, pattern = Pattern.LEADER, glow = .42f).paint(1, GOLD, .3f, metal = 1f).paint(2, 0xFF5A0E24.toInt(), .4f).paint(3, 0xFF4A1426.toInt(), .4f, pattern = Pattern.PLANK).paint(4, 0xFF5A1026.toInt(), .8f, 0xFFD8405A.toInt(), Pattern.VELVET, felt = 1f, bump = .1f).paint(5, 0xFF3A2A52.toInt(), .95f, 0xFFB08AE8.toInt(), Pattern.VELVET, felt = 1f).paint(6, 0xFF281C3E.toInt(), .95f, 0xFF9A78D8.toInt(), Pattern.VELVET, felt = 1f).paint(7, 0xFF2C2A3A.toInt(), .35f, metal = .5f).paint(8, 0xFFFFE3B0.toInt(), .3f, pattern = Pattern.GLOW, glow = 5f)
        return Room(floor(0xFF4E2030.toInt(), .22f, short), listOf(Thing(c.fire(), Bones(17), p, shades = false), drape), 1) { f ->
            hang(drape, f, -7.0f); val z = -5.2f; val low = f.tall * 2 + .75f + .3f * (f.size - 1); val high = maxOf(low + 2.2f, f.top(z) - .35f); var hh = (high - low) / 2; var hw = minOf(f.half(z) * .93f, hh * 2.3f); var x = f.mid(z); var y = low + hh
            // Around the film of the page, where there is one
            if (f.filmed > 0) { val q = f.film; val k = f.filmed; val l = f.at(q[0] - q[2], q[1], z)[0]; val r = f.at(q[0] + q[2], q[1], z)[0]; val t = f.at(q[0], q[1] + q[3], z)[1]; val u = f.at(q[0], q[1] - q[3], z)[1]; hw = mix(hw, (r - l) / 2, k); hh = mix(hh, (t - u) / 2, k); x = mix(x, (l + r) / 2, k); y = mix(y, (t + u) / 2, k) }
            b.put(0, x, y, z, hw, hh, 1f); body[0].paints[10] = hw / hh / 20; val g = .15f
            b.put(1, x, y + hh, z, hw + g, g, 1f); b.put(2, x, y - hh, z, hw + g, g, 1f); b.put(3, x - hw, y, z, g, hh, 1f); b.put(4, x + hw, y, z, g, hh, 1f); b.put(5, 0f, 0f, 2.5f, f.wall / 2, 1f, 1f)
            // The stalls lie below the stage, but whoever sits there still has to show at the lower edge, and below everyone's feet
            val sz = 4.6f; val feet = f.ey * sz / f.d; val k = (f.half(sz) / 2.6f).coerceIn(.85f, 1.3f); val sy = minOf(f.low(sz) + .30f, feet - 1.05f * k); b.put(6, f.mid(sz), sy, sz, k)
            for (i in 0..4) { val bob = sin(f.t * (1.1f + i * .23f) + i * 2) ; b.put(7 + i, f.mid(sz) + (i - 2) * 1.16f * k + .10f * sin(i * 5f), sy + .62f * k + .03f * bob + .13f * f.loud * abs(sin(f.t * (8 + i * .7f) + i)), sz - .28f, k * .84f); b.turnZ(7 + i, .07f * sin(f.t * .7f + i * 1.7f)) }
            val pz = 1.6f; val px = f.mid(pz) + maxOf(f.half(pz) - .30f, f.wide + 1.1f); val py = 1.55f; b.put(12, px, py, pz, .62f); b.turnY(12, -.75f); b.turnZ(12, -.30f); for (i in 0..1) { b.copy(12, 13 + i); b.move(13 + i, -.42f + i * .92f, .80f, 0f); b.turnZ(13 + i, f.t * 2.2f) }
            for (i in 0..1) b.put(15 + i, f.mid(-6f) + (i * 2 - 1) * f.half(-6f) * .84f, f.tall * 1.25f, -6f, f.size.coerceAtMost(1.6f))
            // Light from a moving picture is never still
            val q = .85f + .10f * sin(f.t * 7.3f) * sin(f.t * 3.1f) + .06f * sin(f.t * 1.3f); body[0].paints[11] = .42f * q
            set(0, 0f, .30f, .10f); set(1, .06f, .05f, .12f); set(2, .055f, .03f, .06f); set(3, x, y - hh * .7f, z + 2.2f, 4.2f); set(4, 1.15f * q, .95f * q, .72f * q); set(5, f.mid(-5f) + f.half(-6f) * .84f, f.tall * 1.3f + .5f, -5.2f, 1.7f); set(6, 1.5f, .75f, .3f)
            beam(0, px - .5f, py + .25f, pz - .4f, .09f, x, y, z + .3f, hh * .95f, .42f * q, .34f * q, .24f * q, 1.3f)
        }
    }

    // ---- the jury: one hard lamp, a wheel of brass, a table with scores ----
    private fun jury(): Room {
        val c = Clay()
        c.set(); c.star(0, 0, 20, 3.1f, 1.75f, .10f); c.set(z = .05f).ring(0, 1, 1.72f, .10f, 48, 8); c.set(z = .08f).ring(0, 1, 3.12f, .07f, 60, 8); for (i in 0 until 20) { c.turn = 1 + i; val a = i * TAU / 20; c.set(sin(a) * 1.72f, cos(a) * 1.72f, .18f); c.bulb(0, 2, .085f) }; c.turn = 0
        c.set(z = .10f, rx = TAU / 4); c.lathe(1, 3, floatArrayOf(0f, .0f, 1.62f, 0f, 1.62f, .04f, 0f, .10f), nu = 40, soft = 2); c.set(z = .16f); c.star(1, 0, 5, 1.15f, .55f, .22f)
        // The lamp over their heads
        c.set(); c.lathe(2, 4, floatArrayOf(1.05f, 0f, .98f, .10f, .55f, .48f, .22f, .66f, .18f, .92f, 0f, .95f), nu = 36, soft = 3); c.set(0f, .03f, 0f).also { it.lathe(2, 1, floatArrayOf(1.0f, -.03f, 1.08f, -.02f, 1.08f, .04f, 1.0f, .05f, 1.0f, -.03f), nu = 36, soft = 2) }; c.set(0f, .10f, 0f); c.ball(2, 2, .42f, .16f, .42f, 18, 8); c.set().rod(2, 4, .04f, 0f, .9f, 0f, 0f, 5f, 0f, 0f, 10f, 0f, nv = 7)
        // The table: cloth, top, edge; its middle stretches with the cast
        c.set().sheet(3, 5, 96, 6, round = false) { u, v, o -> o[0] = u * 2 - 1; o[1] = v * .74f; o[2] = .62f + (.05f + .05f * (1 - v)) * sin(u * 26 * TAU) + .04f * (1 - v) }; c.set(0f, .80f, .1f); c.box(3, 6, 1.02f, .06f, .72f, .04f); c.set(0f, .80f, .82f); c.box(3, 1, 1.02f, .045f, .025f, .02f)
        c.set(0f, .40f, .74f); c.star(4, 1, 5, .27f, .13f, .07f)
        // On it: scores on sticks, a bell, a hammer
        for (i in 0..2) { val x = i * .44f; val y = 1.36f + (i % 2) * .16f; c.set().rod(5, 6, .025f, x, .84f, .1f, x, y, .1f, nv = 7); c.set(x, y + .10f, .12f, rx = TAU / 4, ry = 0f, rz = (i - 1) * -.12f); c.lathe(5, 7 + i, floatArrayOf(0f, -.03f, .235f, -.03f, .25f, 0f, .235f, .03f, 0f, .03f), nu = 24, soft = 1); c.set(x, y + .10f, .16f, rz = (i - 1) * -.12f); c.star(5, 1, 5, .14f, .065f, .03f) }
        c.set(0f, .86f, .25f); c.lathe(6, 1, floatArrayOf(0f, 0f, .30f, 0f, .30f, .04f, .25f, .09f, .20f, .22f, 0f, .27f), nu = 24, soft = 3); c.set(0f, 1.15f, .25f); c.ball(6, 1, .05f, nu = 10, nv = 6)
        c.set(-.62f, .98f, .35f, rz = TAU / 4, ry = .5f); c.lathe(6, 6, floatArrayOf(0f, -.17f, .10f, -.17f, .11f, -.12f, .085f, -.09f, .085f, .09f, .11f, .12f, .10f, .17f, 0f, .17f), nu = 16, soft = 2); c.set().rod(6, 6, .028f, -.62f, .98f, .35f, -.95f, .90f, .62f, nv = 7)
        val drape = drapes(0xFF2A1450.toInt(), 0xFF7A48D8.toInt())
        val p = FloatArray(10 * 12).paint(0, GOLD, .34f, metal = 1f).paint(1, 0xFFFFC95E.toInt(), .2f, metal = 1f).paint(2, BULB, .3f, pattern = Pattern.GLOW, glow = 5f).paint(3, 0xFF3A1458.toInt(), .25f).paint(4, 0xFF171226.toInt(), .25f).paint(5, C.TOMATO, .8f, C.PINK, Pattern.VELVET, felt = 1f, bump = .1f).paint(6, 0xFF6B3520.toInt(), .25f, pattern = Pattern.PLANK).paint(7, C.TEAL, .3f).paint(8, C.TOMATO, .3f).paint(9, 0xFF6EC4EA.toInt(), .3f)
        return Room(floor(0xFF5A1C3C.toInt(), .20f), listOf(Thing(c.fire(), Bones(7), p, shades = false, twin = true), drape), 1) { f ->
            hang(drape, f, -7.4f); val s = f.size.coerceAtMost(2.3f); val y = maxOf(f.tall * 1.45f, 2.9f); for (i in 0..1) { b.put(i, 0f, y, -5.9f + i * .1f, s) }; b.turnZ(0, f.t * -.10f); b.turnZ(1, .06f * sin(f.t * .5f))
            val ly = maxOf(f.tall * 2 + .5f, minOf(f.tall * 2 + 2.6f, f.top(-.5f) * .90f)); b.put(2, 0f, ly, f.back, s.coerceAtMost(1.5f)); b.turnZ(2, .025f * sin(f.t * .9f))
            val w = maxOf(1.7f, minOf(f.wide * 1.02f, f.half(1.7f) * .96f)); b.put(3, 0f, 0f, 1.35f, w, 1f, .62f); b.put(4, 0f, 0f, 1.35f, 1f, 1f, .72f); b.put(5, -w + .30f, 0f, 1.2f, .92f); b.put(6, w - .52f, 0f, 1.2f, .92f)
            body[0].paints.dye(5, f.tint, .40f, .9f)
            set(0, 0f, .60f, .10f); set(1, .06f, .045f, .12f); set(2, .055f, .03f, .06f); set(3, 0f, y, -4.2f, 2.8f * s); set(4, 1.0f, .55f, .22f); set(5, 0f, ly - .5f, .2f, 3.0f * s); set(6, 1.5f, 1.15f, .75f)
            beam(0, 0f, ly + .02f, f.back, .95f * s.coerceAtMost(1.5f), 0f, -.4f, f.back, maxOf(2.5f, f.wide * 1.25f), .52f, .42f, .28f, .7f)
        }
    }

    // ---- the podium: stars and columns of bulbs ----
    private fun podium(): Room {
        val c = Clay()
        for (i in 0..1) { c.set(0f, 3.6f, 0f); c.box(i, 0, .34f, 3.6f, .34f, .05f); for (y in floatArrayOf(.16f, 7.1f)) { c.set(0f, y, 0f); c.box(i, 1, .46f, .16f, .46f, .05f) }; for (s in intArrayOf(-1, 1)) c.set().rod(i, 1, .04f, s * .32f, .3f, .32f, s * .32f, 3.6f, .32f, s * .32f, 7f, .32f, nv = 8)
            for (k in 0..15) { c.turn = 1 + k; c.set(0f, .62f + k * .41f, .37f); c.bulb(i, 2, .115f) }; c.turn = 0; c.set(0f, 7.72f, 0f); c.star(i, 1, 5, .52f, .25f, .17f) }
        // Floor lamps that throw the beams
        for (i in 0..1) { c.set(); c.lathe(2 + i, 5, floatArrayOf(0f, -.42f, .20f, -.38f, .26f, -.1f, .30f, .28f, .26f, .28f, .20f, .10f, 0f, .10f), nu = 20, soft = 2); c.set(0f, .16f, 0f); c.ball(2 + i, 2, .19f, .08f, .19f, 12, 6) }
        val sky = drapes(0xFF17185A.toInt(), 0xFF3A46C8.toInt(), Pattern.STARS)
        val p = FloatArray(6 * 12).paint(0, 0xFF8A1238.toInt(), .3f).paint(1, 0xFFFFC04A.toInt(), .18f, metal = 1f).paint(2, BULB, .3f, pattern = Pattern.GLOW, glow = 5.5f).paint(3, 0xFF3A1A2E.toInt(), .25f).paint(4, 0xFFFFF0C0.toInt(), .3f, glow = .8f).paint(5, 0xFF1C1830.toInt(), .3f, metal = .5f)
        return Room(floor(0xFF5E1A4C.toInt(), .18f), listOf(Thing(c.fire(), Bones(4), p, shades = false, twin = true), sky), 4) { f ->
            hang(sky, f); val s = f.size.coerceAtMost(1.9f); for (i in 0..1) { val e = i * 2 - 1; b.put(i, f.mid(-3.6f) + e * maxOf(f.half(-3.6f) - .55f * s, minOf(f.wide + .9f, f.half(-3.6f))), 0f, -3.6f, s) }
            val y = f.tall * 2 - 1.16f
            set(0, 0f, .55f, .12f); set(1, .10f, .085f, .20f); set(2, .10f, .05f, .08f); set(3, f.cup, y + .5f, f.cupZ + 1.6f, 2.8f * s); set(4, 1.5f, .95f, .36f); set(5, 0f, 3.2f, -4.6f, 4.0f * s); set(6, .55f + f.tint[0] * .6f, .32f + f.tint[1] * .6f, .3f + f.tint[2] * .6f)
            for (i in 0..1) { val e = i * 2 - 1; val x = f.mid(-4.6f) + e * f.half(-4.6f) * .55f; val a = .34f * sin(f.t * .62f + i * 2.1f) - e * .16f; b.put(2 + i, x, .45f, -4.6f, s); b.turnZ(2 + i, -a); val l = maxOf(11f, f.top(-4.6f) * 1.15f)
                beam(i, x + sin(a) * .3f, .45f + .3f, -4.6f, .20f, x + sin(a) * l, .45f + cos(a) * l, -4.9f, l * .15f, .16f + f.tint[0] * .5f, .14f + f.tint[1] * .5f, .18f + f.tint[2] * .5f, .9f)
                val w = f.half(1f); val q = .10f * sin(f.t * .8f + i * 1.9f); beam(2 + i, f.mid(1f) + e * w * .98f, f.top(1f), f.back, .15f, f.cup - e * .2f + q * 8, .2f, f.back, 1.7f * s, .62f, .46f, .25f) }
        }
    }

    /** The Golden Jaw, for whoever wins: a cup that is a big mouth. Part 0 is the foot and the lower jaw with its two ears and a tongue that hangs out, part 1 the lid with the eyes and two teeth; see Actor.carry. About 2 high. */
    fun prize(): Thing {
        val c = Clay(); c.set(0f, .11f, 0f); c.box(0, 1, .34f, .11f, .34f, .04f); c.set(0f, .25f, 0f); c.box(0, 0, .24f, .05f, .24f, .03f)
        c.set(); c.lathe(0, 0, floatArrayOf(0f, .28f, .15f, .29f, .10f, .40f, .14f, .48f, .36f, .60f, .52f, .84f, .57f, 1.05f, .61f, 1.09f, .57f, 1.12f, .52f, 1.08f), nu = 36, soft = 4); c.lathe(0, 2, floatArrayOf(.54f, 1.09f, .44f, .90f, 0f, .80f), nu = 28, soft = 3)
        for (s in intArrayOf(-1, 1)) c.set().tube(0, 0, floatArrayOf(s * .53f, .98f, 0f, s * .80f, 1.10f, 0f, s * .92f, .86f, 0f, s * .70f, .64f, 0f, s * .40f, .62f, 0f), 10, 22) { .055f }
        c.set().tube(0, 3, floatArrayOf(0f, .92f, -.15f, 0f, 1.08f, .25f, 0f, 1.13f, .52f, 0f, 1.03f, .70f, 0f, .84f, .71f), 14, 22, .42f) { t -> .17f + .03f * t }
        c.set(0f, .56f, .40f, rx = .55f); c.star(0, 4, 5, .13f, .06f, .05f)
        c.set(); c.lathe(1, 0, floatArrayOf(.52f, 1.16f, .57f, 1.13f, .61f, 1.16f, .59f, 1.24f, .54f, 1.44f, .40f, 1.62f, .20f, 1.72f, 0f, 1.74f), nu = 36, soft = 4); c.set(rx = TAU / 2, y = 2.36f); c.lathe(1, 2, floatArrayOf(.55f, 1.18f, .44f, 1.08f, 0f, 1.0f), nu = 28, soft = 3)
        for (s in intArrayOf(-1, 1)) { c.set(s * .105f, 1.08f, .53f); c.box(1, 4, .098f, .115f, .04f, .035f); c.set(s * .23f, 1.62f, .36f); c.ball(1, 4, .215f, nu = 20, nv = 14); c.set(s * .20f, 1.63f, .515f); c.ball(1, 5, .10f, .11f, .075f, 14, 10) }
        c.set(0f, 1.76f, -.05f); c.lathe(1, 0, floatArrayOf(0f, -.04f, .10f, -.02f, .06f, .06f, 0f, .08f), nu = 14, soft = 2); c.set(0f, 1.97f, -.05f); c.star(1, 0, 5, .20f, .095f, .07f)
        return Thing(c.fire(), Bones(2), FloatArray(72).paint(0, 0xFFFFBE3C.toInt(), .16f, metal = 1f).paint(1, 0xFF4A1230.toInt(), .2f).paint(2, 0xFF7A0F22.toInt(), .8f).paint(3, 0xFFF0506C.toInt(), .25f).paint(4, 0xFFFFF9EC.toInt(), .12f).paint(5, 0xFF150F24.toInt(), .08f))
    }
    /** Eight roses that fly in for the winner, each on its own bone: bloom at the origin, stem along -y. */
    fun roses(): Thing {
        val c = Clay(); for (b in 0 until 8) { val p = b % 2
            // Petals in rings, each a cup inside the next: the outer ones roll over at the rim, the heart stays shut
            for (k in 0..3) { val r = .235f - k * .052f; val n = 5 - k / 2; c.set(ry = k * 1.1f, y = -.05f); c.sheet(b, p, 20 - k * 3, 5, round = false) { u, v, o -> val a = u * TAU; val lobe = abs(cos(a * n / 2)).pow(.6f); val w = r * (sin(.25f + v * 1.75f) + (if (k < 2) .30f else -.16f) * v * v * lobe); o[0] = w * cos(a); o[1] = v * (.17f + k * .035f) * (.72f + .28f * lobe) - (if (k == 0) .05f else 0f) * v * v; o[2] = w * sin(a) } }
            c.dim(b, p) { x, y, z -> .34f + .66f * ease(.0f, .24f, y - .10f + (x * x + z * z) * 3) }
            c.set(y = .06f); c.ball(b, p, .035f, .07f, .035f, 6, 4); c.set(y = -.05f); c.lathe(b, 2, floatArrayOf(.11f, .03f, .07f, -.03f, 0f, -.06f), nu = 10, soft = 1)
            c.set().rod(b, 2, .022f, 0f, -.05f, 0f, .03f, -.45f, 0f, 0f, -.85f, .02f, nu = 6, nv = 3); c.set(.11f, -.42f, 0f, rz = -.9f); c.ball(b, 2, .05f, .13f, .015f, 6, 4) }
        return Thing(c.fire(), Bones(8), FloatArray(36).paint(0, 0xFFD01230.toInt(), .5f, felt = .5f).paint(1, 0xFFE8285A.toInt(), .5f, felt = .5f).paint(2, 0xFF2E7A34.toInt(), .5f))
    }

    /** A box for each puppet that stands higher: the back rows and the winners. Engine puts its top (bones 8..15) under their feet and stretches the rest (0..7) down to the boards. */
    fun risers(): Thing {
        val c = Clay(); for (b in 0 until 8) { c.set(0f, -.51f, 0f); c.box(b, 0, 1.12f, .5f, .82f, .03f); c.set(0f, -.10f, 0f); c.box(b + 8, 1, 1.17f, .10f, .87f, .05f); c.set(0f, -.235f, .01f); c.box(b + 8, 2, 1.13f, .028f, .83f, .02f) }
        c.set(0f, -.60f, .86f); c.star(16, 1, 5, .30f, .145f, .07f)
        return Thing(c.fire(), Bones(17), FloatArray(36).paint(0, 0xFF6E1F3C.toInt(), .5f, bump = .05f).paint(1, 0xFFE2A23C.toInt(), .3f, metal = .8f).paint(2, BULB, .4f, glow = 2.6f))
    }
}
