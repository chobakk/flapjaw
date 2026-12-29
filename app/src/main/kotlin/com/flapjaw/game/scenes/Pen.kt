package com.flapjaw.game.scenes

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.ComposeShader
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Shader.TileMode.CLAMP
import android.graphics.Shader.TileMode.REPEAT
import android.util.SparseArray
import com.flapjaw.game.ui.C
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

// Poster inks that object C lacks: night scenes, wood, skin and the inside of a mouth
internal const val NIGHT = 0xFF2F2B6B.toInt()
internal const val DUSK = 0xFF57469E.toInt()
internal const val CREAM = 0xFFFFF0CC.toInt()
internal const val WOOD = 0xFFD98A45.toInt()
internal const val BROWN = 0xFFA8582E.toInt()
internal const val PEACH = 0xFFFFC08F.toInt()
internal const val TAN = 0xFFD8915A.toInt()
internal const val COCOA = 0xFF9A5B3C.toInt()
internal const val GULLET = 0xFFB01E30.toInt()
internal const val PINE = 0xFF0B7568.toInt()

// ---- time curves, all pure functions of seconds ----
internal fun ease(t: Float, a: Float, b: Float): Float { val x = ((t - a) / (b - a)).coerceIn(0f, 1f); return x * x * (3 - 2 * x) }
/** Like ease but overshoots and settles. */
internal fun spring(t: Float, a: Float, b: Float): Float {
    if (t <= a) return 0f
    val x = (t - a) / (b - a)
    return if (x > 3f) 1f else 1f - Math.exp(-4.5 * x).toFloat() * cos(x * 7f)
}
/** 0 -> 1 -> 0 with soft ends of [r] seconds. */
internal fun during(t: Float, a: Float, b: Float, r: Float = 0.25f) = ease(t, a, a + r) * (1 - ease(t, b - r, b))
internal fun wave(t: Float, hz: Float, phase: Float = 0f) = sin((t * hz + phase) * 2 * PI.toFloat())
internal fun mix(a: Float, b: Float, k: Float) = a + (b - a) * k
internal fun blink(t: Float, seed: Int): Float { val u = (t + seed * 1.37f) % (2.7f + seed % 3 * 0.6f); return if (u < 0.13f) 1f else 0f }
/** Dies out after [at]; multiply by an amplitude. */
internal fun jolt(t: Float, at: Float, dur: Float, hz: Float = 13f) = if (t < at || t > at + dur) 0f else (1 - (t - at) / dur) * wave(t - at, hz, 0.2f)
internal fun rnd(i: Int): Float { val s = sin(i * 127.1f + 11.7f) * 43758.547f; return s - floor(s) }
/** Swings up past the goal like something light on a thread; for cloth, feathers and hair that follow a move at [at]. */
internal fun follow(t: Float, at: Float, hz: Float = 2f, fade: Float = 3f) = if (t < at) 0f else sin((t - at) * hz * 2 * PI.toFloat()) * Math.exp(-(t - at) * fade.toDouble()).toFloat()

internal fun blend(a: Int, b: Int, k: Float): Int {
    val q = (k * 256).toInt(); val r = 256 - q
    return (a ushr 24) shl 24 or (((a shr 16 and 255) * r + (b shr 16 and 255) * q) shr 8 shl 16) or (((a shr 8 and 255) * r + (b shr 8 and 255) * q) shr 8 shl 8) or (((a and 255) * r + (b and 255) * q) shr 8)
}
/** What [a] looks like in light of colour [b]. */
internal fun lit(a: Int, b: Int) = (a ushr 24) shl 24 or ((a shr 16 and 255) * (b shr 16 and 255) / 255 shl 16) or ((a shr 8 and 255) * (b shr 8 and 255) / 255 shl 8) or ((a and 255) * (b and 255) / 255)
internal fun Int.fade(a: Float) = this and 0xFFFFFF or ((a.coerceIn(0f, 1f) * 255).toInt() shl 24)

/**
 * The light on a set. It hangs at ([x], [y]) of the picture, colours what faces it with [key] and leaves the rest in the light of [dusk].
 * [rim] catches the cut edges of the paper, [drop] is the colour of the shadows, [edge] how dark the corners of the picture get.
 */
internal class Light(val x: Float, val y: Float, val key: Int, val warm: Float, val dusk: Int, val cool: Float, val rim: Int = key, val drop: Int = 0xFF140C2A.toInt(), val edge: Float = 0.6f)

/**
 * Scissors, paper and lamps. A shape is a piece of card: a shadow falls from it, its cut edge catches the light and its face
 * is shaded and shows its fibres. The w of a shape says how thick the card is and so how far it stands off; 0 is only printed on.
 * Transforms go through push/move/turn/size so that shadows fall away from the lamp whichever way a piece is turned,
 * and [mark] knows where a head is on the picture (a hardware canvas cannot be asked).
 * All shaders are made once per colour and light, so that drawing a frame makes nothing.
 */
internal class Pen {
    lateinit var c: Canvas
    lateinit var mouths: FloatArray
    val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { strokeJoin = Paint.Join.ROUND; strokeCap = Paint.Cap.ROUND }
    val path = Path()
    private val bones = Path()
    private val rect = RectF()
    /** a b c d e f of each level: x' = a x + c y + e, y' = b x + d y + f. */
    private val stack = FloatArray(32 * 6)
    private var top = 0
    private var t = 0f
    private val buf = FloatArray(4000)
    /** Head tops in picture coordinates, x then y for each role; NaN while a role is off the picture. */
    val marks = FloatArray(16)

    // ---- light ----
    private lateinit var light: Light
    /** The light of the film, which its flats are painted in once and for all. */
    private lateinit var base: Light
    private val rigs = HashMap<Light, SparseArray<Shader>>()
    private lateinit var tones: SparseArray<Shader>
    private val halos = SparseArray<Bitmap>(); private val fogs = SparseArray<Shader>(); private val cones = SparseArray<Bitmap>(); private val lenses = SparseArray<Bitmap>()
    private val add = PorterDuffXfermode(PorterDuff.Mode.ADD)
    /** Where the lamp is right now; a film may swing it. */
    var lampX = 0f; var lampY = 0f
    private var ox = 0f; private var oy = 0f
    /** Painting a [Flat], once: shadows may take their time. */
    var slow = false
    private var wash: Shader? = null
    /** Shapes that shine by themselves keep their plain colour while this is set. */
    var shining = false
    /** How much light the cut edges catch; far things in haze catch little. */
    var gleam = 0.6f
    private var camX = 400f; private var camY = 300f; private var camZ = 1f

    fun begin(c: Canvas, mouths: FloatArray, t: Float, l: Light) {
        this.c = c; this.mouths = mouths; this.t = t; top = 0; marks.fill(Float.NaN); camX = 400f; camY = 300f; camZ = 1f; gleam = 0.6f; shining = false
        stack[0] = 1f; stack[1] = 0f; stack[2] = 0f; stack[3] = 1f; stack[4] = 0f; stack[5] = 0f; base = l; lit(l)
    }
    fun lit(l: Light) { light = l; tones = rigs.getOrPut(l) { SparseArray() }; lampX = l.x; lampY = l.y }
    fun mouth(role: Int) = if (role < mouths.size) mouths[role].coerceIn(0f, 1f) else 0f
    private fun px(x: Float, y: Float) = stack[top] * x + stack[top + 2] * y + stack[top + 4]
    private fun py(x: Float, y: Float) = stack[top + 1] * x + stack[top + 3] * y + stack[top + 5]
    fun mark(role: Int, x: Float, y: Float) { marks[role * 2] = px(x, y); marks[role * 2 + 1] = py(x, y) }

    fun push() { c.save(); System.arraycopy(stack, top, stack, top + 6, 6); top += 6 }
    fun pop() { c.restore(); top -= 6 }
    fun move(x: Float, y: Float) { c.translate(x, y); shift(x, y) }
    private fun shift(x: Float, y: Float) { val e = px(x, y); stack[top + 5] = py(x, y); stack[top + 4] = e }
    fun turn(deg: Float, x: Float = 0f, y: Float = 0f) {
        c.rotate(deg, x, y); shift(x, y)
        val r = deg * PI.toFloat() / 180; val co = cos(r); val si = sin(r); val a = stack[top]; val b = stack[top + 1]; val k = stack[top + 2]; val d = stack[top + 3]
        stack[top] = a * co + k * si; stack[top + 1] = b * co + d * si; stack[top + 2] = k * co - a * si; stack[top + 3] = d * co - b * si
        shift(-x, -y)
    }
    fun size(sx: Float, sy: Float = sx, x: Float = 0f, y: Float = 0f) {
        c.scale(sx, sy, x, y); shift(x, y); stack[top] *= sx; stack[top + 1] *= sx; stack[top + 2] *= sy; stack[top + 3] *= sy; shift(-x, -y)
    }
    inline fun at(x: Float, y: Float, deg: Float = 0f, s: Float = 1f, sy: Float = s, flip: Boolean = false, art: () -> Unit) {
        push(); move(x, y); if (deg != 0f) turn(deg); if (flip || s != 1f || sy != 1f) size(if (flip) -s else s, sy)
        art(); pop()
    }
    /** Looks at (x, y) of the set, zoomed. The camera breathes a little, which is what tells the planes apart. */
    fun camera(x: Float, y: Float, zoom: Float, deg: Float = 0f) {
        camX = x + 9f * wave(t, 0.06f, 0.1f); camY = y + 3f * wave(t, 0.045f); camZ = zoom
        move(400f, 300f); size(zoom); turn(deg); move(-camX, -camY)
    }
    /** What is drawn in here stands [depth] as near as the puppets do: 0 is the sky, over 1 is in front of them. */
    inline fun plane(depth: Float, art: () -> Unit) { push(); recede(depth); art(); pop() }
    fun recede(k: Float) { move(camX, camY); size(camZ.pow(k - 1)); move(-400f - (camX - 400f) * k, -300f - (camY - 300f) * k) }
    fun flat(f: Flat, depth: Float = 1f) = plane(depth) { put(f) }
    /** [f] where it stands, its soft shadow first. */
    fun put(f: Flat, a: Float = 1f) {
        val pic = f.paint(base)
        pic.shadow?.let { aim((f.l + f.r) / 2, (f.t + f.b) / 2, f.off); rect.set(f.l + ox, f.t + oy, f.r + ox, f.b + oy); airy(it, a) }
        rect.set(f.l, f.t, f.r, f.b); p.shader = null; p.style = Paint.Style.FILL; p.color = INK.fade(a); c.drawBitmap(pic.face, null, rect, p)
    }

    // ---- light and air ----
    private fun tone(color: Int): Shader = tones.get(color) ?: run {
        val l = light; val hi = blend(blend(color, WHITE, 0.08f), l.key, l.warm); val lo = lit(color, blend(WHITE, l.dusk, l.cool))
        LinearGradient(-60f, -210f, 50f, 60f, hi, lo, CLAMP).also { tones.put(color, it) }
    }
    /** Until [plain], shapes are filled with these colours from (x0, y0) to (x1, y1). Only for flats: it makes a new shader. */
    fun tint(x0: Float, y0: Float, x1: Float, y1: Float, vararg colors: Int) { wash = ComposeShader(BitmapShader(Paper.fibre, REPEAT, REPEAT), LinearGradient(x0, y0, x1, y1, colors, null, CLAMP), PorterDuff.Mode.MULTIPLY) }
    fun plain() { wash = null }
    private fun face(color: Int) { val flat = shining || color ushr 24 != 255; p.style = Paint.Style.FILL; p.color = if (flat) color else INK; p.shader = wash ?: if (flat) null else tone(color) }
    /** Sets ox, oy: [d] units away from the lamp, in the turned coordinates of the piece being drawn. */
    private fun aim(x: Float, y: Float, d: Float) {
        val dx = px(x, y) - lampX; val dy = py(x, y) - lampY; val a = stack[top]; val b = stack[top + 1]; val k = stack[top + 2]; val e = stack[top + 3]
        val s = if (a * e - b * k < 0) -1f else 1f
        val vx = (e * dx - k * dy) * s; val vy = (a * dy - b * dx) * s; val n = hypot(vx, vy)
        if (n < 1e-6f) { ox = 0f; oy = d } else { ox = vx / n * d; oy = vy / n * d }
    }
    /** A soft pool of light. */
    fun glow(x: Float, y: Float, r: Float, color: Int, a: Float = 1f, ry: Float = r) { p.xfermode = add; puff(x, y, r, ry, color, a); p.xfermode = null }
    /** A soft smudge: shade under feet, cheeks, smoke. */
    fun puff(x: Float, y: Float, rx: Float, ry: Float, color: Int, a: Float = 1f) {
        if (a <= 0.01f || rx <= 0f || ry <= 0f) return
        rect.set(x - rx, y - ry, x + rx, y + ry); airy(halos.get(color) ?: Paper.halo(color).also { if (halos.size() > 24) halos.clear(); halos.put(color, it) }, a)
    }
    /** Lays [b] over rect. So soft a picture needs no smoothing, which without a graphics chip is most of its cost. */
    private fun airy(b: Bitmap, a: Float) {
        p.shader = null; p.style = Paint.Style.FILL; p.color = INK.fade(a); p.isFilterBitmap = c.isHardwareAccelerated; c.drawBitmap(b, null, rect, p); p.isFilterBitmap = true
    }
    fun shade(x: Float, y: Float, rx: Float, ry: Float, a: Float = 0.5f) = puff(x, y, rx, ry, light.drop, a)
    /** Air over the picture from y0, where it is thickest, to y1, where it ends. */
    fun fog(y0: Float, y1: Float, color: Int, a: Float, l: Float = -300f, r: Float = 1100f) {
        if (a <= 0.01f) return
        p.shader = fogs.get(color) ?: LinearGradient(0f, 0f, 0f, 100f, color.fade(1f), color.fade(0f), CLAMP).also { fogs.put(color, it) }
        p.style = Paint.Style.FILL; p.color = INK.fade(a); c.save(); c.translate(0f, y0); c.scale(1f, (y1 - y0) / 100); c.drawRect(l, 0f, r, 100f, p); c.restore(); p.shader = null
    }
    /** A cone of light in dusty air, [w] wide where it ends at (x1, y1). */
    fun beam(x0: Float, y0: Float, x1: Float, y1: Float, w: Float, color: Int, a: Float) {
        if (a <= 0.01f) return
        c.save(); c.translate(x0, y0); c.rotate(kotlin.math.atan2(y1 - y0, x1 - x0) * 180 / PI.toFloat())
        rect.set(0f, -w / 2, hypot(x1 - x0, y1 - y0), w / 2); p.xfermode = add; airy(cones.get(color) ?: Paper.cone(color).also { if (cones.size() > 8) cones.clear(); cones.put(color, it) }, a); p.xfermode = null; c.restore()
    }
    /** Specks floating in the light. */
    fun dust(l: Float, t0: Float, r: Float, b: Float, count: Int, color: Int, a: Float, d: Float = 3.5f, seed: Int = 0, vx: Float = 7f, vy: Float = -5f) {
        for (i in 0 until count) { val k = i + seed; val v = 0.5f + rnd(k + 60); val x = rnd(k) * (r - l) + vx * v * t + 16 * wave(t, 0.09f + 0.1f * rnd(k + 9), rnd(k + 5)); val y = rnd(k + 31) * (b - t0) + vy * v * t
            buf[i * 2] = l + x - floor(x / (r - l)) * (r - l); buf[i * 2 + 1] = t0 + y - floor(y / (b - t0)) * (b - t0) }
        p.xfermode = add
        for (k in 0..2) { stroke(color.fade(a * (1 - k * 0.28f)), d * (0.6f + 0.5f * k)); c.drawPoints(buf, count / 3 * k * 2, count / 3 * 2, p) }
        p.xfermode = null
    }

    // ---- shapes ----
    inline fun shape(color: Int, w: Float = 5f, build: Path.() -> Unit) { path.rewind(); path.build(); cut(color, w, 0f, 0f) }
    /** Puts [path] on the picture as a piece of card. (x, y) is any point of it, for the way its shadow falls. */
    fun cut(color: Int, w: Float, x: Float, y: Float) {
        if (w > 0f) {
            aim(x, y, 1f); p.style = Paint.Style.FILL; p.shader = null
            if (slow) { p.color = light.drop.fade(0.085f); for (i in 1..6) dropped(w * 0.5f * i) }
            else { if (w >= 7f) { p.color = light.drop.fade(0.16f); dropped(w * 2.1f) }; p.color = light.drop.fade(0.34f); dropped(w * 1.05f) }
            p.color = blend(color, light.rim, gleam); dropped(-1.1f - w * 0.09f)
        }
        face(color); c.drawPath(path, p); p.shader = null
    }
    private fun dropped(d: Float) { c.translate(ox * d, oy * d); c.drawPath(path, p); c.translate(-ox * d, -oy * d) }
    fun stroke(color: Int, w: Float) { p.style = Paint.Style.STROKE; p.strokeWidth = w; p.color = color }
    fun poly(color: Int, w: Float, vararg q: Float) {
        path.rewind(); path.moveTo(q[0], q[1]); for (i in 2 until q.size step 2) path.lineTo(q[i], q[i + 1]); path.close(); cut(color, w, q[0], q[1])
    }
    /** Smooth closed outline through the points. */
    fun blob(color: Int, w: Float, vararg q: Float) {
        val n = q.size
        path.rewind(); path.moveTo(q[0], q[1])
        for (i in 0 until n step 2) {
            val a = (i - 2 + n) % n; val b = (i + 2) % n; val d = (i + 4) % n
            path.cubicTo(q[i] + (q[b] - q[a]) / 6, q[i + 1] + (q[b + 1] - q[a + 1]) / 6, q[b] - (q[d] - q[i]) / 6, q[b + 1] - (q[d + 1] - q[i + 1]) / 6, q[b], q[b + 1])
        }
        path.close(); cut(color, w, q[0], q[1])
    }
    fun ball(x: Float, y: Float, rx: Float, ry: Float, color: Int, w: Float = 5f) {
        rect.set(x - rx, y - ry, x + rx, y + ry)
        if (w > 0f) {
            aim(x, y, 1f); p.style = Paint.Style.FILL; p.shader = null
            if (slow) { p.color = light.drop.fade(0.085f); for (i in 1..6) oval(w * 0.5f * i) } else { p.color = light.drop.fade(0.34f); oval(w * 1.05f) }
            if (rx > 5f) { p.color = blend(color, light.rim, gleam); oval(-1.1f - w * 0.09f) }
        }
        face(color); c.drawOval(rect, p); p.shader = null
    }
    private fun oval(d: Float) { rect.offset(ox * d, oy * d); c.drawOval(rect, p); rect.offset(-ox * d, -oy * d) }
    fun box(l: Float, t: Float, r: Float, b: Float, color: Int, w: Float = 5f, round: Float = 0f) {
        rect.set(l, t, r, b)
        if (w > 0f) {
            aim((l + r) / 2, (t + b) / 2, 1f); p.style = Paint.Style.FILL; p.shader = null
            if (slow) { p.color = light.drop.fade(0.085f); for (i in 1..6) slab(w * 0.5f * i, round) }
            else { if (w >= 7f) { p.color = light.drop.fade(0.16f); slab(w * 2.1f, round) }; p.color = light.drop.fade(0.34f); slab(w * 1.05f, round) }
            p.color = blend(color, light.rim, gleam); slab(-1.1f - w * 0.09f, round)
        }
        face(color); slab(0f, round); p.shader = null
    }
    private fun slab(d: Float, round: Float) { rect.offset(ox * d, oy * d); if (round > 0f) c.drawRoundRect(rect, round, round, p) else c.drawRect(rect, p); rect.offset(-ox * d, -oy * d) }
    fun line(x0: Float, y0: Float, x1: Float, y1: Float, w: Float = 5f, color: Int = INK) { stroke(color, w); c.drawLine(x0, y0, x1, y1, p) }
    /** A round stick: dark below, bright along the top. */
    fun rod(x0: Float, y0: Float, x1: Float, y1: Float, w: Float, color: Int) {
        aim(x0, y0, 1f); val s = w * 0.9f
        stroke(light.drop.fade(0.3f), w); c.drawLine(x0 + ox * s, y0 + oy * s, x1 + ox * s, y1 + oy * s, p)
        stroke(blend(color, INK, 0.4f), w); c.drawLine(x0, y0, x1, y1, p); val u = -w * 0.14f; stroke(color, w * 0.66f); c.drawLine(x0 + ox * u, y0 + oy * u, x1 + ox * u, y1 + oy * u, p)
        val v = -w * 0.26f; stroke(blend(color, light.rim, 0.7f), w * 0.18f); c.drawLine(x0 + ox * v, y0 + oy * v, x1 + ox * v, y1 + oy * v, p)
    }
    /** Open curve through a control point. */
    fun arc(x0: Float, y0: Float, cx: Float, cy: Float, x1: Float, y1: Float, w: Float = 5f, color: Int = INK) {
        path.rewind(); path.moveTo(x0, y0); path.quadTo(cx, cy, x1, y1); stroke(color, w); c.drawPath(path, p)
    }
    /** Grid of printed dots. */
    fun dots(l: Float, t: Float, r: Float, b: Float, step: Float, d: Float, color: Int) {
        var n = 0; var y = t; var odd = false
        while (y <= b && n < buf.size - 1) {
            var x = if (odd) l + step / 2 else l
            while (x <= r && n < buf.size - 1) { buf[n++] = x; buf[n++] = y; x += step }
            y += step * 0.6f; odd = !odd
        }
        stroke(color, d); c.drawPoints(buf, 0, n, p)
    }

    // ---- puppet parts ----
    /** Brass paper fastener. */
    fun pin(x: Float, y: Float, r: Float = 6f) {
        ball(x, y, r, r, MUSTARD, 3f); p.style = Paint.Style.FILL; p.color = 0xCCFFF6D0.toInt(); c.drawCircle(x - r * 0.3f, y - r * 0.35f, r * 0.3f, p)
    }
    /** Two paper strips pinned at the elbow; the end always reaches (x1, y1). bend: which side the elbow goes. */
    fun limb(x0: Float, y0: Float, x1: Float, y1: Float, len: Float, bend: Float, thick: Float, color: Int, ink: Float = 9f) {
        val dx = x1 - x0; val dy = y1 - y0; val d = max(hypot(dx, dy), 0.01f)
        val h = if (len > d) sqrt(len * len - d * d) / 2 * bend else 0f
        val ex = (x0 + x1) / 2 - dy / d * h; val ey = (y0 + y1) / 2 + dx / d * h
        bones.rewind(); bones.moveTo(x0, y0); bones.lineTo(ex, ey); bones.lineTo(x1, y1)
        aim(ex, ey, 1f); val w = thick + 3f; val s = ink * 0.7f
        stroke(light.drop.fade(0.34f), w); c.translate(ox * s, oy * s); c.drawPath(bones, p)
        val u = -s - 1.4f; stroke(blend(color, light.rim, gleam), w); c.translate(ox * u, oy * u); c.drawPath(bones, p); c.translate(ox * 1.4f, oy * 1.4f)
        stroke(INK, w); p.shader = tone(color); c.drawPath(bones, p); p.shader = null
        if (thick > 13f) pin(ex, ey, thick * 0.2f)
    }
    fun hand(x: Float, y: Float, r: Float, color: Int, thumb: Float = -50f) {
        val a = thumb * PI.toFloat() / 180
        ball(x, y, r, r, color, 4f)
        ball(x + cos(a) * r * 0.9f, y + sin(a) * r * 0.9f, r * 0.5f, r * 0.5f, color, 3f)
    }
    /** lx, ly: where it looks, -1..1. lid: 0 open .. 1 shut. */
    fun eye(x: Float, y: Float, r: Float, lx: Float, ly: Float, lid: Float, skin: Int) {
        ball(x, y, r, r, WHITE, 4f)
        val q = max(r * 0.4f, 4f); val iris = if (r > 11f) q * 1.32f else q; val far = r - iris - 1.5f; val ix = x + lx * far; val iy = y + ly * far
        p.style = Paint.Style.FILL
        if (iris > q) { p.color = 0xFF6A3E8C.toInt(); c.drawCircle(ix, iy, iris, p) }
        p.color = INK; c.drawCircle(ix, iy, q, p)
        p.color = WHITE; c.drawCircle(ix + q * 0.35f, iy - q * 0.4f, q * 0.36f, p); if (iris > q) { p.color = 0x99FFFFFF.toInt(); c.drawCircle(ix - q * 0.5f, iy + q * 0.55f, q * 0.2f, p) }
        rect.set(x - r, y - r, x + r, y + r)
        // the lid's shadow on the ball, then the lid
        val low = (lid + 0.17f).coerceAtMost(1f); var a = acos(1 - 2 * low) * 180 / PI.toFloat()
        p.color = light.drop.fade(0.24f); c.drawArc(rect, 270 - a, 2 * a, false, p)
        if (lid > 0.02f) {
            rect.inset(-1.5f, -1.5f); a = acos(1 - 2 * lid.coerceAtMost(1f)) * 180 / PI.toFloat()
            p.color = INK; p.shader = tone(blend(skin, INK, 0.12f)); c.drawArc(rect, 270 - a, 2 * a, false, p); p.shader = null
            val h = r * sin(a * PI.toFloat() / 180); val y1 = y - r + 2 * r * lid; stroke(INK, 3.5f)
            if (lid > 0.95f) { path.rewind(); path.moveTo(x - r * 0.8f, y + r * 0.35f); path.quadTo(x, y + r * 1.05f, x + r * 0.8f, y + r * 0.35f); c.drawPath(path, p) } else c.drawLine(x - h, y1, x + h, y1, p)
        }
    }
    /** Happy, shut, bent upwards. */
    fun glad(x: Float, y: Float, r: Float) = arc(x - r, y + r * 0.4f, x, y - r * 1.1f, x + r, y + r * 0.4f, 6f)
    fun brow(x: Float, y: Float, half: Float, deg: Float, w: Float = 8f, color: Int = INK) {
        val a = deg * PI.toFloat() / 180; val dx = cos(a) * half; val dy = sin(a) * half
        line(x - dx + 1, y - dy + 3, x + dx + 1, y + dy + 3, w, light.drop.fade(0.28f)); line(x - dx, y - dy, x + dx, y + dy, w, color)
    }

    /**
     * The flapjaw: [head] is one closed drawing, cut along the line from the hinge (hx, hy) to the front lip (front, hy).
     * As [open] goes 0..1 everything above the cut swings up on the hinge, and the jaw below gives a little too. [inside] is something in its mouth.
     */
    fun flap(hx: Float, hy: Float, front: Float, open: Float, deg: Float = 36f, teeth: Int = 4, fang: Boolean = false, inside: (() -> Unit)? = null, head: () -> Unit) {
        val s = if (front > hx) 1f else -1f; val a = -s * deg * 0.9f * open; val low = s * deg * 0.16f * open; val wide = abs(front - hx)
        if (open > 0.02f) {
            val r = a * PI.toFloat() / 180; val q = low * PI.toFloat() / 180
            val ux = hx + (front - hx) * cos(r); val uy = hy + (front - hx) * sin(r); val vx = hx + (front - hx) * cos(q); val vy = hy + (front - hx) * sin(q)
            shape(GULLET, 0f) { moveTo(hx, hy); lineTo(vx, vy); quadTo((vx + ux) / 2 + s * wide * 0.05f, (vy + uy) / 2, ux, uy); close() }
            val gap = abs(uy - vy)
            shade(hx + s * wide * 0.22f, hy - gap * 0.12f, wide * 0.5f, gap * 0.42f, 0.8f)
            // the tongue lifts with the voice and shines
            val tx = hx + s * wide * 0.56f; val ty = hy + gap * 0.02f
            rect.set(tx - wide * 0.3f, ty - gap * 0.36f, tx + wide * 0.3f, ty + gap * 0.36f); face(PINK); c.drawOval(rect, p); p.shader = null
            if (gap > 16f) { stroke(0x55B01E30, 3f); c.drawLine(tx - wide * 0.18f, ty - gap * 0.06f, tx + wide * 0.16f, ty - gap * 0.06f, p); stroke(0xBBFFFFFF.toInt(), max(gap * 0.055f, 2.5f)); c.drawLine(tx + s * wide * 0.1f, ty - gap * 0.24f, tx + s * wide * 0.18f, ty - gap * 0.2f, p) }
            if (teeth > 0) {
                val tw = wide * 0.62f / teeth; val th = (if (fang) 1.15f else 0.8f) * tw.coerceAtMost(30f)
                for (up in 0..1) {
                    push(); turn(if (up == 1) a else low, hx, hy)
                    val y1 = if (up == 1) hy + th else hy - th * 0.8f
                    path.rewind()
                    for (i in 0 until teeth) {
                        val x0 = hx + s * (wide * 0.95f - tw * i); val x1 = x0 - s * tw * 0.9f
                        if (fang) { path.moveTo(x0, hy); path.lineTo((x0 + x1) / 2, y1); path.lineTo(x1, hy); path.close() }
                        else path.addRoundRect(minOf(x0, x1), minOf(hy, y1), maxOf(x0, x1), maxOf(hy, y1), 4f, 4f, Path.Direction.CW)
                    }
                    cut(WHITE, 3f, front, hy); pop()
                }
            }
            inside?.invoke()
        }
        push(); if (low != 0f) turn(low, hx, hy); c.clipRect(-3000f, hy, 3000f, 3000f); head(); pop()
        push(); turn(a, hx, hy); push(); c.clipRect(-3000f, -3000f, 3000f, hy); head(); pop()
        if (open > 0.02f) line(hx, hy, front, hy, 4f, 0xFF7A1226.toInt())
        pop()
        if (open > 0.02f) { push(); turn(low, hx, hy); line(hx, hy, front, hy, 4f, 0xFF7A1226.toInt()); pop() } else line(hx, hy, front, hy, 4f)
        pin(hx, hy, 7f)
    }

    // ---- over the whole picture ----
    /** The lens and the film stock: dark corners, and grain that changes twelve times a second. */
    fun grain(t: Float) {
        val f = floor(t * 12).toInt() % 97; p.style = Paint.Style.FILL; p.color = INK
        val k = light.drop xor (light.edge * 100).toInt()
        rect.set(0f, 0f, 800f, 600f); airy(lenses.get(k) ?: Paper.lens(light).also { lenses.put(k, it) }, 1f); p.color = INK
        val x = floor(250 * rnd(f)); val y = floor(250 * rnd(f + 9)); p.shader = grain; c.save(); c.translate(-x, -y); c.drawRect(x, y, x + 800f, y + 600f, p); c.restore()
        // fibres that move with the set; to give each shape its own costs three times as much
        val u = (camX + 1000) % 256; val v = (camY + 1000) % 256; p.shader = weave; c.save(); c.translate(-floor(u), -floor(v)); c.drawRect(u, v, u + 801f, v + 601f, p); c.restore(); p.shader = null
    }
    private val grain = BitmapShader(Paper.grain, REPEAT, REPEAT); private val weave = BitmapShader(Paper.weave, REPEAT, REPEAT)
    /** Points at a role's head; bigger and in the role's colour while it should be talking. */
    fun marker(role: Int, color: Int, talking: Boolean, t: Float) {
        val x = marks[role * 2]; val y = marks[role * 2 + 1]
        if (x.isNaN()) return
        val s = if (talking) 1f else 0.62f; val hop = abs(wave(t, if (talking) 1.6f else 0.7f)) * 12f; val mx = x.coerceIn(36f, 764f); val my = (y - 12f - hop).coerceIn(52f, 590f)
        if (talking) glow(mx, my - 26, 80f, color, 0.7f)
        at(mx, my, 0f, s) {
            poly(if (talking) color else WHITE, 7f, 0f, 0f, -30f, -30f, -13f, -30f, -13f, -50f, 13f, -50f, 13f, -30f, 30f, -30f)
        }
    }
    private companion object { const val INK = C.INK; const val WHITE = C.WHITE; const val MUSTARD = C.MUSTARD; const val PINK = C.PINK }
}
