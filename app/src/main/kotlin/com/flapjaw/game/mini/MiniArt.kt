package com.flapjaw.game.mini

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.*
import android.view.View
import com.flapjaw.game.ui.BRASS
import com.flapjaw.game.ui.C
import com.flapjaw.game.ui.Fonts
import com.flapjaw.game.ui.Ticket
import com.flapjaw.game.ui.dim
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/** A picture that redraws itself for as long as paint() says it is still moving. The big ones lie on a table of green felt. */
@SuppressLint("ViewConstructor")
class Board(ctx: Context, minDp: Int, private val paint: (Canvas, Float, Float) -> Boolean) : View(ctx) {
    private val u = resources.displayMetrics.density; private val edge = if (minDp >= 140) 9 * u else 0f
    init { minimumHeight = (minDp * u).toInt(); if (edge > 0) background = Ticket(0xFF3DB795.toInt(), u, 4f, 12f) }
    override fun onDraw(c: Canvas) { c.translate(edge, edge * 0.8f); if (paint(c, width - 2 * edge, height - 2 * edge)) postInvalidateOnAnimation() }
}

/** Cards, chips, dice, the wheel and the puppets. */
class Art(private val ctx: Context) {
    val u = ctx.resources.displayMetrics.density
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeJoin = Paint.Join.ROUND; strokeCap = Paint.Cap.ROUND }
    val kinds = intArrayOf(C.MUSTARD, C.SKY, C.PINK, C.TOMATO)

    /** A flat piece with a dark side below it. line and off are in the canvas' own units. */
    private fun ink(c: Canvas, s: Path, fill: Int, line: Float = 2.2f * u, off: Float = 2f * u) {
        if (off > 0) { p.style = Paint.Style.FILL; p.color = dim(fill, 0.5f); c.save(); c.translate(0f, off * 1.5f); c.drawPath(s, p); p.style = Paint.Style.STROKE; p.strokeWidth = line; p.color = C.INK; c.drawPath(s, p); c.restore() }
        flat(c, s, fill)
        p.style = Paint.Style.STROKE; p.strokeWidth = line; p.color = C.INK; c.drawPath(s, p)
    }
    private fun flat(c: Canvas, s: Path, fill: Int, off: Float = 0f) {
        p.style = Paint.Style.FILL; p.color = fill
        c.save(); c.translate(off, off); c.drawPath(s, p); c.restore()
    }
    private fun stroke(c: Canvas, line: Float, s: Path) { p.style = Paint.Style.STROKE; p.strokeWidth = line; p.color = C.INK; c.drawPath(s, p) }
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
        p.strokeWidth = r * 0.16f; p.color = C.INK
        for (i in 0 until 8) { val a = i * Math.PI.toFloat() / 4; c.drawLine(x + cos(a) * r * 0.8f, y + sin(a) * r * 0.8f, x + cos(a) * r * 0.96f, y + sin(a) * r * 0.96f, p) }
        flat(c, oval(x, y, r * 0.66f), C.WHITE); stroke(c, r * 0.06f, oval(x, y, r * 0.66f))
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
                stroke(c, l, cup)
            }
            1 -> {
                c.rotate(-18f)
                ink(c, path { moveTo(-44f, -26f); lineTo(44f, -26f); lineTo(44f, -9f); arcTo(35f, -9f, 53f, 9f, 270f, -180f, false); lineTo(44f, 26f); lineTo(-44f, 26f); lineTo(-44f, 9f); arcTo(-53f, -9f, -35f, 9f, 90f, -180f, false); close() }, C.WHITE, l, 0f)
                stroke(c, l * 0.8f, path { for (i in 0..2) { moveTo(16f, -15f + i * 13); lineTo(16f, -10f + i * 13) } })
                stroke(c, l, path { moveTo(-24f, 0f); lineTo(0f, 0f) })
            }
            2 -> {
                ink(c, path { moveTo(-46f, 0f); cubicTo(-28f, -34f, -10f, -30f, 0f, -18f); cubicTo(10f, -30f, 28f, -34f, 46f, 0f); cubicTo(24f, 40f, -24f, 40f, -46f, 0f); close() }, C.TOMATO, l, 0f)
                stroke(c, l, path { moveTo(-46f, 0f); cubicTo(-20f, 6f, -10f, -4f, 0f, 2f); cubicTo(10f, -4f, 20f, 6f, 46f, 0f) })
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
        if (card < 0) { ink(c, s, C.LILAC); symbol(c, 2, x, y, w * 0.34f); return }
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
        flat(c, oval(x, y, r), C.INK, 3 * u)
        c.save(); c.rotate(turn, x, y)
        for ((i, k) in MiniRules.WHEEL.withIndex()) {
            val slice = path { moveTo(x, y); arcTo(rim, -90 - seg / 2 + i * seg, seg); close() }
            flat(c, slice, kinds[k]); stroke(c, 1.5f * u, slice)
            c.save(); c.rotate(i * seg, x, y); symbol(c, k, x, y - r * 0.84f, r * 0.095f); c.restore()
        }
        c.restore()
        stroke(c, 3 * u, oval(x, y, r))
        ink(c, oval(x, y, r * 0.56f), C.WHITE)
        puppet(c, 0, x, y - r * 0.02f, r * 0.74f, talking)
        ink(c, path { moveTo(x - r * 0.1f, y - r * 1.08f); lineTo(x + r * 0.1f, y - r * 1.08f); lineTo(x, y - r * 0.9f); close() }, C.WHITE)
    }

    fun pancake(c: Canvas, x: Float, y: Float, r: Float) {
        ink(c, oval(x, y + r * 0.14f, r, r * 0.5f), 0xFFE08A2E.toInt(), 2 * u, 0f)
        ink(c, oval(x, y, r, r * 0.5f), C.MUSTARD, 2 * u, 0f)
        ink(c, box(x - r * 0.24f, y - r * 0.26f, x + r * 0.24f, y + r * 0.08f, r * 0.06f), C.WHITE, 1.6f * u, 0f)
    }

    /** One of eight hand puppets, size wide, jaw open 0..1. */
    fun puppet(c: Canvas, face: Int, x: Float, y: Float, size: Float, open: Float, blink: Boolean = false) {
        val f = face.mod(8)
        val k = size / 100
        c.save(); c.translate(x, y); c.scale(k, k)
        val l = (min(2.6f * u, size * 0.035f)) / k; val off = l * 0.9f
        val fill = C.PLAYERS[f]; val w = floatArrayOf(38f, 38f, 42f, 33f)[f % 4]; val d = open.coerceIn(0f, 1f) * 32
        // Behind the head
        when (f) {
            0 -> for (e in intArrayOf(-1, 1)) { ink(c, oval(e * 34f, -36f, 14f), fill, l, off); flat(c, oval(e * 34f, -36f, 6f), C.PINK) }
            1 -> { stroke(c, l, path { moveTo(0f, -40f); quadTo(4f, -54f, 14f, -56f) }); ink(c, oval(16f, -56f, 7f), C.TOMATO, l, off) }
            2 -> stroke(c, l * 1.4f, path { for (i in -2..2) { moveTo(i * 3f, -44f); lineTo(i * 9f, -62f + Math.abs(i) * 4) } })
            3 -> for (e in intArrayOf(-1, 1)) ink(c, path { moveTo(e * 14f, -38f); quadTo(e * 22f, -62f, e * 42f, -58f); quadTo(e * 34f, -46f, e * 36f, -28f); close() }, C.WHITE, l, off)
            5 -> for (e in intArrayOf(-1, 1)) ink(c, path { moveTo(e * 8f, -36f); lineTo(e * 38f, -62f); lineTo(e * 38f, -20f); close() }, fill, l, off)
            7 -> for (i in -2..2) ink(c, oval(i * 12f, -42f - (2 - Math.abs(i)) * 5f, 9f), C.TOMATO, l, off)
        }
        if (d > 1) {
            flat(c, path { moveTo(-w, 10f); lineTo(w, 10f); lineTo(w - 1, 16 + d); lineTo(-w + 1, 16 + d); close() }, C.INK)
            flat(c, oval(0f, 14 + d, w * 0.55f, min(13f, d * 0.6f)), C.TOMATO)
        }
        ink(c, path { moveTo(-w, 13 + d); lineTo(w, 13 + d); cubicTo(w + 3, 46 + d, -w - 3, 46 + d, -w, 13 + d); close() }, fill, l, off)
        if (d > 6) for (i in -1..1) flat(c, box(i * w * 0.5f - 6, 11f, i * w * 0.5f + 6, 20f, 2f), C.WHITE)
        ink(c, when (f % 4) {
            0 -> path { moveTo(-38f, 12f); cubicTo(-46f, -64f, 46f, -64f, 38f, 12f); close() }
            1 -> path { moveTo(-38f, 12f); lineTo(-36f, -34f); quadTo(-35f, -42f, -27f, -42f); lineTo(27f, -42f); quadTo(35f, -42f, 36f, -34f); lineTo(38f, 12f); close() }
            2 -> path { moveTo(-42f, 12f); cubicTo(-32f, -8f, -28f, -48f, 0f, -48f); cubicTo(28f, -48f, 32f, -8f, 42f, 12f); close() }
            else -> path { moveTo(-33f, 12f); cubicTo(-60f, -20f, -42f, -44f, 0f, -44f); cubicTo(42f, -44f, 60f, -20f, 33f, 12f); close() }
        }, fill, l, off)
        fun eye(ex: Float, ey: Float, r: Float, px: Float = 0f) {
            if (blink) { stroke(c, l, path { moveTo(ex - r, ey); quadTo(ex, ey + r * 0.7f, ex + r, ey) }); return }
            ink(c, oval(ex, ey, r), C.WHITE, l, 0f); flat(c, oval(ex + px, ey + r * 0.15f, r * 0.45f), C.INK)
        }
        when (f) {
            0 -> { eye(-14f, -20f, 9f, 2f); eye(14f, -20f, 9f, -2f) }
            1 -> { for (e in intArrayOf(-1, 1)) ink(c, box(e * 15f - 13, -32f, e * 15f + 13, -10f, 4f), C.WHITE, l, 0f); for (e in intArrayOf(-1, 1)) flat(c, if (blink) box(e * 15f - 6, -21f, e * 15f + 6, -18f, 1f) else oval(e * 15f, -20f, 4.5f), C.INK) }
            2 -> { eye(-8f, -24f, 6f); eye(8f, -24f, 6f); ink(c, path { moveTo(0f, -8f); cubicTo(10f, -16f, 22f, -8f, 28f, -12f); cubicTo(24f, 4f, 8f, 4f, 0f, -3f); cubicTo(-8f, 4f, -24f, 4f, -28f, -12f); cubicTo(-22f, -8f, -10f, -16f, 0f, -8f); close() }, C.INK, l, 0f) }
            3 -> for (e in intArrayOf(-1, 1)) { eye(e * 17f, -20f, 11f); if (!blink) ink(c, path { moveTo(e * 17f - 11, -20f); arcTo(e * 17f - 11, -31f, e * 17f + 11, -9f, 180f, 180f, false); close() }, fill, l, 0f) }
            4 -> { for (e in intArrayOf(-1, 1)) { flat(c, if (blink) box(e * 13f - 5, -15f, e * 13f + 5, -12f, 1f) else oval(e * 13f, -14f, 4.5f), C.INK); stroke(c, l * 1.3f, path { moveTo(e * 7f, -24f); lineTo(e * 21f, -28f) }) } }
            5 -> { eye(-10f, -20f, 11f, 3f); eye(10f, -20f, 11f, 3f) }
            6 -> for (e in intArrayOf(-1, 1)) { eye(e * 15f, -14f, 9f); stroke(c, l, path { for (i in 0..2) { val a = Math.toRadians(-90.0 + e * (10 + i * 28)); moveTo(e * 15f + (cos(a) * 9).toFloat(), -14f + (sin(a) * 9).toFloat()); lineTo(e * 15f + (cos(a) * 15).toFloat(), -14f + (sin(a) * 15).toFloat()) } }) }
            7 -> { eye(-15f, -18f, 13f, 2f); eye(16f, -20f, 7f, -1f) }
        }
        when (f) {
            0, 3 -> ink(c, oval(0f, -3f, 9f, 6f), C.TOMATO, l, 0f)
            7 -> ink(c, path { moveTo(0f, -12f); lineTo(12f, 0f); lineTo(0f, 5f); close() }, C.SKY, l, 0f)
            1 -> ink(c, path { moveTo(0f, -8f); lineTo(8f, 5f); lineTo(-8f, 5f); close() }, C.MUSTARD, l, 0f)
            4 -> ink(c, oval(0f, -1f, 7f, 9f), C.MUSTARD, l, 0f)
            5 -> stroke(c, l, path { for (e in intArrayOf(-1, 1)) for (i in 0..1) { moveTo(e * 14f, -2f + i * 6); lineTo(e * 34f, -5f + i * 9) } })
        }
        when (f) {
            4 -> { ink(c, path { moveTo(-30f, -33f); cubicTo(-26f, -66f, 26f, -66f, 30f, -33f); close() }, C.TOMATO, l, off); ink(c, box(-34f, -38f, 34f, -29f, 4f), C.WHITE, l, 0f); ink(c, oval(0f, -60f, 7f), C.WHITE, l, 0f) }
            6 -> { for (i in 0 until 5) { val a = i * 2 * Math.PI / 5; ink(c, oval(24f + (cos(a) * 8).toFloat(), -38f + (sin(a) * 8).toFloat(), 6f), C.WHITE, l, 0f) }; ink(c, oval(24f, -38f, 5f), C.MUSTARD, l, 0f) }
        }
        c.restore()
    }
}
