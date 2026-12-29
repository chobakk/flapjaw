package com.flapjaw.game.scenes

import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import com.flapjaw.game.ui.C
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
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

/**
 * Scissors, ink and flat paper. Every shape is filled first, slightly off its outline, then outlined.
 * Transforms go through push/move/turn/size so that [mark] knows where a head is on the picture
 * (a hardware canvas cannot be asked).
 */
internal class Pen {
    lateinit var c: Canvas
    lateinit var mouths: FloatArray
    val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeJoin = Paint.Join.ROUND; strokeCap = Paint.Cap.ROUND }
    val path = Path()
    private val rect = RectF()
    private val stack = Array(24) { Matrix() }
    private var depth = 0
    private var mirror = 1f
    private val pt = FloatArray(2)
    private val buf = FloatArray(4000)
    /** Head tops in picture coordinates, x then y for each role; NaN while a role is off the picture. */
    val marks = FloatArray(16)

    fun begin(c: Canvas, mouths: FloatArray) { this.c = c; this.mouths = mouths; depth = 0; mirror = 1f; stack[0].reset(); marks.fill(Float.NaN) }
    fun mouth(role: Int) = if (role < mouths.size) mouths[role].coerceIn(0f, 1f) else 0f
    fun mark(role: Int, x: Float, y: Float) { pt[0] = x; pt[1] = y; stack[depth].mapPoints(pt); marks[role * 2] = pt[0]; marks[role * 2 + 1] = pt[1] }

    fun push() { c.save(); stack[depth + 1].set(stack[depth]); depth++ }
    fun pop() { c.restore(); depth-- }
    fun move(x: Float, y: Float) { c.translate(x, y); stack[depth].preTranslate(x, y) }
    fun turn(deg: Float, x: Float = 0f, y: Float = 0f) { c.rotate(deg, x, y); stack[depth].preRotate(deg, x, y) }
    fun size(sx: Float, sy: Float = sx, x: Float = 0f, y: Float = 0f) { c.scale(sx, sy, x, y); stack[depth].preScale(sx, sy, x, y) }
    inline fun at(x: Float, y: Float, deg: Float = 0f, s: Float = 1f, sy: Float = s, flip: Boolean = false, art: () -> Unit) {
        push(); move(x, y); if (deg != 0f) turn(deg); size(if (flip) -s else s, sy); if (flip) flipInk()
        art()
        if (flip) flipInk(); pop()
    }
    fun flipInk() { mirror = -mirror }
    /** Looks at (x, y) of the set, zoomed. */
    fun camera(x: Float, y: Float, zoom: Float, deg: Float = 0f) { move(400f, 300f); size(zoom); turn(deg); move(-x, -y) }

    // ---- shapes ----
    inline fun shape(color: Int, w: Float = 5f, build: Path.() -> Unit) { path.rewind(); path.build(); inkPath(color, w) }
    fun inkPath(color: Int, w: Float) {
        val dx = w * 0.8f * mirror; val dy = w * 0.6f
        p.style = Paint.Style.FILL; p.color = color
        c.translate(dx, dy); c.drawPath(path, p); c.translate(-dx, -dy)
        stroke(C.INK, w); if (w > 0f) c.drawPath(path, p)
    }
    fun stroke(color: Int, w: Float) { p.style = Paint.Style.STROKE; p.strokeWidth = w; p.color = color }
    fun poly(color: Int, w: Float, vararg q: Float) = shape(color, w) {
        moveTo(q[0], q[1]); for (i in 2 until q.size step 2) lineTo(q[i], q[i + 1]); close()
    }
    /** Smooth closed outline through the points. */
    fun blob(color: Int, w: Float, vararg q: Float) = shape(color, w) {
        val n = q.size
        moveTo(q[0], q[1])
        for (i in 0 until n step 2) {
            val a = (i - 2 + n) % n; val b = (i + 2) % n; val d = (i + 4) % n
            cubicTo(q[i] + (q[b] - q[a]) / 6, q[i + 1] + (q[b + 1] - q[a + 1]) / 6, q[b] - (q[d] - q[i]) / 6, q[b + 1] - (q[d + 1] - q[i + 1]) / 6, q[b], q[b + 1])
        }
        close()
    }
    fun ball(x: Float, y: Float, rx: Float, ry: Float, color: Int, w: Float = 5f) {
        val dx = w * 0.8f * mirror; val dy = w * 0.6f
        rect.set(x - rx + dx, y - ry + dy, x + rx + dx, y + ry + dy); p.style = Paint.Style.FILL; p.color = color; c.drawOval(rect, p)
        if (w > 0f) { rect.offset(-dx, -dy); stroke(C.INK, w); c.drawOval(rect, p) }
    }
    fun box(l: Float, t: Float, r: Float, b: Float, color: Int, w: Float = 5f, round: Float = 0f) {
        val dx = w * 0.8f * mirror; val dy = w * 0.6f
        rect.set(l + dx, t + dy, r + dx, b + dy); p.style = Paint.Style.FILL; p.color = color
        if (round > 0f) c.drawRoundRect(rect, round, round, p) else c.drawRect(rect, p)
        if (w > 0f) { rect.offset(-dx, -dy); stroke(C.INK, w); if (round > 0f) c.drawRoundRect(rect, round, round, p) else c.drawRect(rect, p) }
    }
    fun line(x0: Float, y0: Float, x1: Float, y1: Float, w: Float = 5f, color: Int = C.INK) { stroke(color, w); c.drawLine(x0, y0, x1, y1, p) }
    /** Open curve through a control point. */
    fun arc(x0: Float, y0: Float, cx: Float, cy: Float, x1: Float, y1: Float, w: Float = 5f, color: Int = C.INK) {
        path.rewind(); path.moveTo(x0, y0); path.quadTo(cx, cy, x1, y1); stroke(color, w); c.drawPath(path, p)
    }
    /** Grid of printed dots, the only shading there is. */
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
    fun pin(x: Float, y: Float, r: Float = 6f) = ball(x, y, r, r, C.MUSTARD, 3f)
    /** Two paper strips pinned at the elbow; the end always reaches (x1, y1). bend: which side the elbow goes. */
    fun limb(x0: Float, y0: Float, x1: Float, y1: Float, len: Float, bend: Float, thick: Float, color: Int, ink: Float = 9f) {
        val dx = x1 - x0; val dy = y1 - y0; val d = max(hypot(dx, dy), 0.01f)
        val h = if (len > d) sqrt(len * len - d * d) / 2 * bend else 0f
        val ex = (x0 + x1) / 2 - dy / d * h; val ey = (y0 + y1) / 2 + dx / d * h
        stroke(C.INK, thick + ink); c.drawLine(x0, y0, ex, ey, p); c.drawLine(ex, ey, x1, y1, p)
        val o = 1.6f
        stroke(color, thick); c.drawLine(x0 + o * mirror, y0 + o, ex + o * mirror, ey + o, p); c.drawLine(ex + o * mirror, ey + o, x1 + o * mirror, y1 + o, p)
        if (thick > 13f) pin(ex, ey, thick * 0.2f)
    }
    fun hand(x: Float, y: Float, r: Float, color: Int, thumb: Float = -50f) {
        val a = thumb * PI.toFloat() / 180
        ball(x + cos(a) * r, y + sin(a) * r, r * 0.45f, r * 0.45f, color, 4f)
        ball(x, y, r, r, color, 4f)
    }
    /** lx, ly: where it looks, -1..1. lid: 0 open .. 1 shut. */
    fun eye(x: Float, y: Float, r: Float, lx: Float, ly: Float, lid: Float, skin: Int) {
        ball(x, y, r, r, C.WHITE, 4f)
        val q = max(r * 0.4f, 4f); val far = r - q - 3f
        p.style = Paint.Style.FILL; p.color = C.INK; c.drawCircle(x + lx * far, y + ly * far, q, p)
        p.color = C.WHITE; c.drawCircle(x + lx * far + q * 0.3f, y + ly * far - q * 0.35f, q * 0.3f, p)
        if (lid > 0.02f) {
            val a = acos(1 - 2 * lid.coerceAtMost(1f)) * 180 / PI.toFloat()
            rect.set(x - r, y - r, x + r, y + r)
            p.style = Paint.Style.FILL; p.color = skin; c.drawArc(rect, 270 - a, 2 * a, false, p)
            stroke(C.INK, 4f); c.drawArc(rect, 270 - a, 2 * a, false, p)
            val h = r * sin(a * PI.toFloat() / 180); val y1 = y - r + 2 * r * lid; c.drawLine(x - h, y1, x + h, y1, p)
        }
    }
    /** Happy, shut, bent upwards. */
    fun glad(x: Float, y: Float, r: Float) = arc(x - r, y + r * 0.4f, x, y - r * 1.1f, x + r, y + r * 0.4f, 6f)
    fun brow(x: Float, y: Float, half: Float, deg: Float, w: Float = 8f, color: Int = C.INK) {
        val a = deg * PI.toFloat() / 180; line(x - cos(a) * half, y - sin(a) * half, x + cos(a) * half, y + sin(a) * half, w, color)
    }

    /**
     * The flapjaw: [head] is one closed drawing, cut along the line from the hinge (hx, hy) to the front lip (front, hy).
     * Everything above the cut swings up on the hinge as [open] goes 0..1. [inside] is something in its mouth.
     */
    fun flap(hx: Float, hy: Float, front: Float, open: Float, deg: Float = 36f, teeth: Int = 4, fang: Boolean = false, inside: (() -> Unit)? = null, head: () -> Unit) {
        val s = if (front > hx) 1f else -1f; val a = -s * deg * open; val wide = abs(front - hx)
        if (open > 0.02f) {
            val r = a * PI.toFloat() / 180
            val ux = hx + (front - hx) * cos(r); val uy = hy + (front - hx) * sin(r)
            shape(GULLET, 5f) { moveTo(hx, hy); lineTo(front, hy); quadTo((front + ux) / 2 + s * wide * 0.05f, (hy + uy) / 2, ux, uy); close() }
            val gap = abs(uy - hy)
            // tongue
            rect.set(minOf(hx + s * wide * 0.3f, hx + s * wide * 0.86f), hy - gap * 0.34f, maxOf(hx + s * wide * 0.3f, hx + s * wide * 0.86f), hy + gap * 0.34f)
            p.style = Paint.Style.FILL; p.color = C.PINK; c.drawOval(rect, p); stroke(C.INK, 4f); c.drawOval(rect, p)
            if (teeth > 0) {
                val tw = wide * 0.62f / teeth; val th = (if (fang) 1.15f else 0.8f) * tw.coerceAtMost(30f)
                for (up in 0..1) {
                    push(); if (up == 1) turn(a, hx, hy)
                    val y1 = if (up == 1) hy + th else hy - th * 0.8f
                    for (i in 0 until teeth) {
                        val x0 = hx + s * (wide * 0.95f - tw * i); val x1 = x0 - s * tw * 0.94f
                        if (fang) poly(C.WHITE, 3f, x0, hy, (x0 + x1) / 2, y1, x1, hy)
                        else box(minOf(x0, x1), minOf(hy, y1), maxOf(x0, x1), maxOf(hy, y1), C.WHITE, 3f, 3f)
                    }
                    pop()
                }
            }
            inside?.invoke()
        }
        push(); c.clipRect(-3000f, hy, 3000f, 3000f); head(); pop()
        push(); turn(a, hx, hy); push(); c.clipRect(-3000f, -3000f, 3000f, hy); head(); pop()
        if (open > 0.02f) line(hx, hy, front, hy, 5f)
        pop()
        line(hx, hy, front, hy, 5f)
        pin(hx, hy, 7f)
    }

    // ---- over the whole picture ----
    fun grain(t: Float) {
        val f = floor(t * 6).toInt() % 4
        c.save(); c.translate(-60f * rnd(f), -60f * rnd(f + 9))
        stroke(0x261C1633, 2.5f); c.drawPoints(SPECKS, 0, SPECKS.size / 2, p)
        stroke(0x48FFFFFF, 3f); c.drawPoints(SPECKS, SPECKS.size / 2, SPECKS.size / 2, p)
        c.restore()
    }
    /** Points at a role's head; bigger and in the role's colour while it should be talking. */
    fun marker(role: Int, color: Int, talking: Boolean, t: Float) {
        val x = marks[role * 2]; val y = marks[role * 2 + 1]
        if (x.isNaN()) return
        val s = if (talking) 1f else 0.62f; val hop = abs(wave(t, if (talking) 1.6f else 0.7f)) * 12f
        at(x.coerceIn(36f, 764f), (y - 12f - hop).coerceIn(52f, 590f), 0f, s) {
            poly(if (talking) color else C.WHITE, 6f, 0f, 0f, -30f, -30f, -13f, -30f, -13f, -50f, 13f, -50f, 13f, -30f, 30f, -30f)
        }
    }
    private companion object { val SPECKS = FloatArray(1400) { rnd(it + 1) * (if (it % 2 == 0) 870f else 670f) } }
}
