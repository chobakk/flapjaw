package com.flapjaw.game.mini

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.*
import android.view.View
import com.flapjaw.game.ui.*
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/** A picture that redraws itself for as long as paint() says it is still moving. The big ones lie on a table of green felt. */
@SuppressLint("ViewConstructor")
class Board(ctx: Context, minDp: Int, private val paint: (Canvas, Float, Float) -> Boolean) : View(ctx) {
    private val u = resources.displayMetrics.density; private val edge = if (minDp >= 140) 9 * u else 0f
    init { minimumHeight = (minDp * u).toInt(); if (edge > 0) background = Felt(u) }
    override fun onDraw(c: Canvas) { c.translate(edge, edge * 0.8f); if (paint(c, width - 2 * edge, height - 2 * edge)) postInvalidateOnAnimation() }
}

/** The table: green cloth under a lamp, in a wooden rim with a line of brass. */
private class Felt(private val u: Float) : Drawn() {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG); private val r = RectF(); private var wood: Shader? = null; private var cloth: Shader? = null
    override fun onBoundsChange(b: Rect) {
        wood = LinearGradient(0f, 0f, 0f, b.height().toFloat(), 0xFF8A4A22.toInt(), 0xFF3B1710.toInt(), Shader.TileMode.CLAMP)
        cloth = RadialGradient(b.width() / 2f, b.height() * 0.35f, maxOf(b.width(), b.height(), 1) * 0.62f, 0xFF1F8F74.toInt(), 0xFF0C4A45.toInt(), Shader.TileMode.CLAMP)
    }
    override fun draw(c: Canvas) {
        val w = bounds.width().toFloat(); val h = bounds.height().toFloat()
        r.set(2 * u, u, w - 2 * u, h - 4 * u); Soft.draw(c, r.left, r.top + 3 * u, r.right, r.bottom + 3 * u, 6 * u, C.NIGHT.alpha(0.6f))
        p.style = Paint.Style.FILL; p.shader = wood; c.drawRoundRect(r, 14 * u, 14 * u, p)
        r.inset(5 * u, 5 * u); p.shader = cloth; c.drawRoundRect(r, 10 * u, 10 * u, p); p.shader = null
        p.style = Paint.Style.STROKE; p.strokeWidth = 1.4f * u; p.color = BRASS[1]; c.drawRoundRect(r, 10 * u, 10 * u, p)
    }
}

/** Cards, chips, dice, the wheel and the puppets. */
class Art(private val ctx: Context) {
    val u = ctx.resources.displayMetrics.density
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeJoin = Paint.Join.ROUND; strokeCap = Paint.Cap.ROUND }
    val kinds = intArrayOf(C.MUSTARD, C.SKY, C.PINK, C.TOMATO)

    /** A piece lit from above, with a dark side below it and a soft shadow. line and off are in the canvas' own units. */
    private fun ink(c: Canvas, s: Path, fill: Int, line: Float = 2.2f * u, off: Float = 2f * u) {
        s.computeBounds(around, true)
        if (off > 0) { Soft.draw(c, around.left, around.top + off * 2, around.right, around.bottom + off * 2, off * 3, C.NIGHT.alpha(0.5f)); p.style = Paint.Style.FILL; p.color = dim(fill, 0.5f); c.save(); c.translate(0f, off * 1.3f); c.drawPath(s, p); c.restore() }
        p.shader = LinearGradient(0f, around.top, 0f, around.bottom, lit(fill, 0.25f), dim(fill, 0.12f), Shader.TileMode.CLAMP); flat(c, s, C.WHITE); p.shader = null
        stroke(c, line * 0.55f, s, dim(fill, 0.45f))
    }
    private fun flat(c: Canvas, s: Path, fill: Int, off: Float = 0f) {
        p.style = Paint.Style.FILL; p.color = fill
        c.save(); c.translate(off, off); c.drawPath(s, p); c.restore()
    }
    private val around = RectF()
    private fun stroke(c: Canvas, line: Float, s: Path, color: Int = C.INK) { p.style = Paint.Style.STROKE; p.strokeWidth = line; p.color = color; c.drawPath(s, p) }
    private fun path(f: Path.() -> Unit) = Path().apply(f)
    private fun oval(x: Float, y: Float, rx: Float, ry: Float = rx) = path { addOval(RectF(x - rx, y - ry, x + rx, y + ry), Path.Direction.CW) }
    private fun box(l: Float, t: Float, r: Float, b: Float, round: Float) = path { addRoundRect(RectF(l, t, r, b), round, round, Path.Direction.CW) }

    /** One line centred on x, y; shrinks to fit maxW. Sizes in px. */
    fun text(c: Canvas, s: String, x: Float, y: Float, size: Float, color: Int = C.INK, maxW: Float = Float.MAX_VALUE, display: Boolean = true) {
        p.style = Paint.Style.FILL; p.color = color; p.typeface = if (display) Fonts.display(ctx) else Fonts.bold(ctx); p.textAlign = Paint.Align.CENTER; p.textSize = size
        val w = p.measureText(s); if (w > maxW) p.textSize = size * maxOf(maxW / w * 0.97f, if (s.length > 2) 0.6f else 0f)
        var t = s; while (t.length > 2 && p.measureText(t) > maxW) t = t.dropLast(if (t.endsWith("…")) 2 else 1) + "…"
        c.drawText(t, x, y - (p.ascent() + p.descent()) / 2, p)
    }

    /** Name plate in the player's colour. edge: width covered by things stuck on its ends. */
    fun plate(c: Canvas, s: String, x: Float, y: Float, w: Float, h: Float, fill: Int, edge: Float = 0f) {
        ink(c, box(x - w / 2, y - h / 2, x + w / 2, y + h / 2, 3 * u), fill, 1.8f * u, 1.5f * u)
        text(c, s, x, y, h * 0.62f, maxW = w - 10 * u - edge, display = false)
    }

    fun panel(c: Canvas, l: Float, t: Float, r: Float, b: Float, fill: Int) {
        ink(c, box(l, t, r, b, 8 * u), if (fill == C.INK) C.VELVET else fill)
        if (fill == C.INK) { p.strokeWidth = 1.5f * u; p.color = BRASS[1]; c.drawPath(box(l + 2 * u, t + 2 * u, r - 2 * u, b - 2 * u, 6 * u), p) }
    }

    fun chip(c: Canvas, x: Float, y: Float, r: Float, value: Int) {
        val fill = when { value >= 50 -> C.LILAC; value >= 25 -> C.LIME; value >= 10 -> C.SKY; else -> C.PINK }
        ink(c, oval(x, y, r), fill, r * 0.09f, r * 0.08f)
        p.style = Paint.Style.STROKE; p.strokeWidth = r * 0.2f; p.color = C.PAPER
        for (i in 0 until 8) { val a = i * Math.PI.toFloat() / 4; c.drawLine(x + cos(a) * r * 0.8f, y + sin(a) * r * 0.8f, x + cos(a) * r * 0.96f, y + sin(a) * r * 0.96f, p) }
        flat(c, oval(x, y, r * 0.66f), C.WHITE); stroke(c, r * 0.06f, oval(x, y, r * 0.66f), dim(fill, 0.45f))
        text(c, "$value", x, y, r * 0.85f, maxW = r * 1.15f)
    }

    /** A blank chip, small enough to sit in a line of text. */
    fun symbolChip(c: Canvas, x: Float, y: Float, r: Float) { ink(c, oval(x, y, r), C.SKY, r * 0.2f, 0f); flat(c, oval(x, y, r * 0.45f), C.WHITE) }

    /** White number on an ink dot. */
    fun bubble(c: Canvas, s: String, x: Float, y: Float, r: Float) { flat(c, oval(x, y, r), C.INK); text(c, s, x, y, r * 1.25f, C.WHITE, r * 1.7f) }

    /** A result, slapped on at an angle. */
    fun stamp(c: Canvas, s: String, x: Float, y: Float, size: Float, fill: Int) {
        p.typeface = Fonts.display(ctx); p.textSize = size; val w = p.measureText(s) / 2 + size * 0.4f
        c.save(); c.rotate(-7f, x, y); ink(c, box(x - w, y - size * 0.62f, x + w, y + size * 0.62f, 3 * u), fill); text(c, s, x, y, size); c.restore()
    }

    /** The four pictures used on the wheel and as card suits: popcorn, ticket, lips, star. r is half the size. */
    fun symbol(c: Canvas, kind: Int, x: Float, y: Float, r: Float) {
        c.save(); c.translate(x, y); c.scale(r / 50, r / 50)
        val l = 7f
        when (kind) {
            0 -> {
                for ((dx, dy) in listOf(-20f to -18f, 20f to -18f, 0f to -30f)) ink(c, oval(dx, dy, 17f), C.WHITE, l, 0f)
                val cup = path { moveTo(-32f, -8f); lineTo(32f, -8f); lineTo(22f, 46f); lineTo(-22f, 46f); close() }
                flat(c, cup, C.WHITE)
                for (i in -1..1) flat(c, path { moveTo(i * 21f - 5, -8f); lineTo(i * 21f + 5, -8f); lineTo(i * 14f + 4, 46f); lineTo(i * 14f - 4, 46f); close() }, C.TOMATO)
                stroke(c, l * 0.55f, cup, dim(C.TOMATO, 0.45f))
            }
            1 -> {
                c.rotate(-18f)
                ink(c, path { moveTo(-44f, -26f); lineTo(44f, -26f); lineTo(44f, -9f); arcTo(35f, -9f, 53f, 9f, 270f, -180f, false); lineTo(44f, 26f); lineTo(-44f, 26f); lineTo(-44f, 9f); arcTo(-53f, -9f, -35f, 9f, 90f, -180f, false); close() }, C.WHITE, l, 0f)
                stroke(c, l * 0.8f, path { for (i in 0..2) { moveTo(16f, -15f + i * 13); lineTo(16f, -10f + i * 13) } }, C.TOMATO)
                stroke(c, l, path { moveTo(-24f, 0f); lineTo(0f, 0f) }, C.TOMATO)
            }
            2 -> {
                ink(c, path { moveTo(-46f, 0f); cubicTo(-28f, -34f, -10f, -30f, 0f, -18f); cubicTo(10f, -30f, 28f, -34f, 46f, 0f); cubicTo(24f, 40f, -24f, 40f, -46f, 0f); close() }, C.TOMATO, l, 0f)
                stroke(c, l, path { moveTo(-46f, 0f); cubicTo(-20f, 6f, -10f, -4f, 0f, 2f); cubicTo(10f, -4f, 20f, 6f, 46f, 0f) }, dim(C.TOMATO, 0.6f))
            }
            else -> ink(c, path {
                for (i in 0 until 10) { val a = -Math.PI / 2 + i * Math.PI / 5; val q = if (i % 2 == 0) 48f else 21f; val px = (cos(a) * q).toFloat(); val py = (sin(a) * q).toFloat() + 3; if (i == 0) moveTo(px, py) else lineTo(px, py) }
                close()
            }, C.MUSTARD, l, 0f)
        }
        c.restore()
    }

    /** A playing card h tall and 0.7h wide, centred. card -1 is face down. seen: how much of its width the next card leaves free. */
    fun card(c: Canvas, card: Int, x: Float, y: Float, h: Float, seen: Float = 1f) {
        val w = h * 0.7f
        val s = box(x - w / 2, y - h / 2, x + w / 2, y + h / 2, h * 0.09f)
        if (card < 0) {
            ink(c, s, 0xFF9C1730.toInt()); val i = h * 0.05f
            stroke(c, h * 0.016f, box(x - w / 2 + i, y - h / 2 + i, x + w / 2 - i, y + h / 2 - i, h * 0.06f), BRASS[1]); symbol(c, 2, x, y, w * 0.3f); return
        }
        ink(c, s, C.WHITE)
        val rank = card % 13
        val mid = x - w * (1 - seen) / 2
        text(c, when (rank) { 0 -> "A"; 10 -> "J"; 11 -> "Q"; 12 -> "K"; else -> "${rank + 1}" }, mid, y - h * 0.2f, h * 0.44f, maxW = w * seen * 0.92f)
        symbol(c, card / 13 % 4, mid, y + h * 0.22f, minOf(h * 0.19f, w * seen * 0.42f))
    }

    fun die(c: Canvas, value: Int, x: Float, y: Float, size: Float, turn: Float = 0f) {
        c.save(); c.translate(x, y); c.rotate(turn)
        val r = size / 2
        ink(c, box(-r, -r, r, r, r * 0.35f), C.WHITE)
        val at = when (value) { 1 -> "e"; 2 -> "ai"; 3 -> "aei"; 4 -> "acgi"; 5 -> "acegi"; else -> "acdfgi" }
        for (q in at) { val i = q - 'a'; flat(c, oval((i % 3 - 1) * r * 0.55f, (i / 3 - 1) * r * 0.55f, if (value == 1) r * 0.28f else r * 0.17f), if (value == 1) C.TOMATO else C.INK) }
        c.restore()
    }

    fun wheel(c: Canvas, x: Float, y: Float, r: Float, turn: Float, talking: Float) {
        val seg = 360f / MiniRules.WHEEL.size; val rim = RectF(x - r, y - r, x + r, y + r)
        Soft.spot(c, x, y + r * 0.06f, r * 1.2f, C.NIGHT.alpha(0.6f))
        c.save(); c.rotate(turn, x, y)
        for ((i, k) in MiniRules.WHEEL.withIndex()) {
            val slice = path { moveTo(x, y); arcTo(rim, -90 - seg / 2 + i * seg, seg); close() }
            flat(c, slice, if (i % 2 == 0) kinds[k] else dim(kinds[k], 0.1f)); stroke(c, 1.2f * u, slice, BRASS[2])
            c.save(); c.rotate(i * seg, x, y); symbol(c, k, x, y - r * 0.84f, r * 0.095f); c.restore()
        }
        c.restore()
        // A brass rim with lamps, on by turns while it runs
        p.shader = LinearGradient(x, y - r, x, y + r, BRASS, null, Shader.TileMode.CLAMP); stroke(c, r * 0.085f, oval(x, y, r), C.WHITE); p.shader = null
        for (i in 0 until 24) { val a = i * Math.PI.toFloat() / 12; val on = talking == 0f || i % 2 == (turn / 15).toInt().mod(2); val bx = x + cos(a) * r; val by = y + sin(a) * r
            if (on) Soft.spot(c, bx, by, r * 0.07f, 0xFFFFC94A.toInt().alpha(0.8f)); flat(c, oval(bx, by, r * 0.02f), if (on) 0xFFFFF6CF.toInt() else 0xFFB9792E.toInt()) }
        ink(c, oval(x, y, r * 0.56f), C.VELVET); stroke(c, 1.5f * u, oval(x, y, r * 0.52f), BRASS[1])
        puppet(c, 0, x, y - r * 0.02f, r * 0.74f, talking)
        ink(c, path { moveTo(x - r * 0.1f, y - r * 1.08f); lineTo(x + r * 0.1f, y - r * 1.08f); lineTo(x, y - r * 0.9f); close() }, C.WHITE)
    }

    fun pancake(c: Canvas, x: Float, y: Float, r: Float) {
        ink(c, oval(x, y + r * 0.14f, r, r * 0.5f), 0xFFE08A2E.toInt(), 2 * u, 0f)
        ink(c, oval(x, y, r, r * 0.5f), C.MUSTARD, 2 * u, 0f)
        ink(c, box(x - r * 0.24f, y - r * 0.26f, x + r * 0.24f, y + r * 0.08f, r * 0.06f), C.WHITE, 1.6f * u, 0f)
    }

    /** One of the eight puppets, size wide, jaw open 0..1. */
    fun puppet(c: Canvas, face: Int, x: Float, y: Float, size: Float, open: Float, blink: Boolean = false) {
        val f = face.mod(8); Soft.spot(c, x, y + size * 0.5f, size * 0.42f, C.NIGHT.alpha(0.4f))
        Puppet.draw(c, x - size / 2, y - size / 2, size, C.PLAYERS[f], f, open.coerceIn(0f, 1f), 0f, blink)
    }
}
