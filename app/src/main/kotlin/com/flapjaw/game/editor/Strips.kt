package com.flapjaw.game.editor

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.text.TextPaint
import android.text.TextUtils
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import com.flapjaw.game.ui.C
import com.flapjaw.game.ui.Fonts
import com.flapjaw.game.ui.dp
import java.util.Locale
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max

/** 1:05, or 1:05.4 with [tenths]. */
fun clockText(ms: Int, tenths: Boolean = false): String =
    if (tenths) String.format(Locale.US, "%d:%02d.%d", ms / 60000, ms / 1000 % 60, ms / 100 % 10) else String.format(Locale.US, "%d:%02d", ms / 60000, ms / 1000 % 60)

/** Paints shared by the strips. Time always runs left to right, also in right-to-left languages, like in any video app. */
abstract class Strip(ctx: Context) : View(ctx) {
    protected val u = resources.displayMetrics.density
    protected val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = C.INK; style = Paint.Style.STROKE; strokeWidth = 2.5f * u; strokeJoin = Paint.Join.ROUND }
    protected val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    protected val words = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = C.INK; textSize = 12f * resources.displayMetrics.scaledDensity; typeface = Fonts.bold(ctx) }
    protected val slop = ViewConfiguration.get(ctx).scaledTouchSlop

    /** Bars for the loudness between two x positions; [at] turns an x into a time. */
    protected fun wave(c: Canvas, peaks: FloatArray, x0: Float, x1: Float, mid: Float, half: Float, at: (Float) -> Int) {
        val w = 3 * u; var x = x0
        fill.color = C.INK
        while (x < x1) {
            val a = at(x) / 20; val b = max(a, at(x + w) / 20 - 1); var p = 0f
            for (i in max(0, a)..b) if (i < peaks.size) p = max(p, peaks[i])
            val h = max(u * 0.75f, kotlin.math.sqrt(p) * half)
            c.drawRect(x, mid - h, x + w * 0.65f, mid + h, fill); x += w
        }
    }
    protected fun label(c: Canvas, s: String, x: Float, y: Float, room: Float) {
        if (room > 10 * u) c.drawText(TextUtils.ellipsize(s, words, room, TextUtils.TruncateAt.END).toString(), x, y, words)
    }
}

/** Picks a part of a video: pictures on top, loudness below, a handle at each end. Shows only [from]..[to] of the video. */
class PartStrip(ctx: Context) : Strip(ctx) {
    var from = 0; var to = 1
    var start = 0; var end = 0; var head = -1
    var peaks: FloatArray? = null
    val pics = arrayOfNulls<Bitmap>(8)
    /** start, end, which handle moved (0 start, 1 end, 2 both) */
    var onChange: (Int, Int, Int) -> Unit = { _, _, _ -> }
    /** Where the picture changes, in ms. */
    var cuts = IntArray(0)
    private var grab = -1; private var lastX = 0f
    private val pad = 24 * u
    private var loose = 0
    /** The cut close to [t], or [t] itself. */
    fun near(t: Int): Int { loose = t; return cuts.minByOrNull { abs(it - t) }?.takeIf { abs(it - t) < ms(7 * u) } ?: t }
    private fun x(ms: Int) = pad + (width - 2 * pad) * (ms - from) / (to - from).toFloat()
    private fun ms(dx: Float) = (dx / (width - 2 * pad) * (to - from)).toInt()

    override fun onMeasure(w: Int, h: Int) = setMeasuredDimension(MeasureSpec.getSize(w), (132 * u).toInt())
    override fun onDraw(c: Canvas) {
        val l = pad; val r = width - pad; val top = 3 * u; val mid = 64 * u; val bottom = height - 3 * u
        fill.color = C.WHITE; c.drawRect(l, top, r, bottom, fill)
        val w = (r - l) / pics.size
        pics.forEachIndexed { i, b ->
            val box = RectF(l + i * w, top, l + (i + 1) * w, mid)
            if (b != null) {
                val s = max(box.width() / b.width, box.height() / b.height); c.save(); c.clipRect(box)
                c.drawBitmap(b, null, RectF(box.centerX() - b.width * s / 2, box.centerY() - b.height * s / 2, box.centerX() + b.width * s / 2, box.centerY() + b.height * s / 2), null); c.restore()
            }
            if (i > 0) c.drawLine(box.left, top, box.left, mid, ink)
        }
        for (t in cuts) if (t in from..to) { fill.color = C.TOMATO; c.drawRect(x(t) - u, mid - 9 * u, x(t) + u, mid, fill) }
        val a = x(start); val b = x(end)
        fill.color = C.MUSTARD; c.drawRect(a, mid, b, bottom, fill)
        peaks?.let { p -> wave(c, p, l + u, r, (mid + bottom) / 2, (bottom - mid) / 2 - 5 * u) { x -> ms(x - l) } }
        // What stays out is crossed off
        c.save(); c.clipRect(l, top, r, bottom)
        ink.strokeWidth = 1.5f * u
        for (part in listOf(l to a, b to r)) { c.save(); c.clipRect(part.first, top, max(part.first, part.second), bottom); var k = l - height; while (k < r) { c.drawLine(k, bottom, k + height, top, ink); k += 9 * u }; c.restore() }
        c.restore(); ink.strokeWidth = 2.5f * u
        c.drawLine(l, mid, r, mid, ink); c.drawRect(l, top, r, bottom, ink)
        if (head in from..to) { fill.color = C.TOMATO; c.drawRect(x(head) - 1.5f * u, top, x(head) + 1.5f * u, bottom, fill) }
        for ((i, e) in listOf(a, b).withIndex()) {
            val g = if (i == 0) RectF(e - 20 * u, top, e, bottom) else RectF(e, top, e + 20 * u, bottom)
            fill.color = C.TOMATO; c.drawRect(g, fill); c.drawRect(g, ink)
            for (k in -1..1) c.drawLine(g.centerX() - 4 * u, g.centerY() + k * 6 * u, g.centerX() + 4 * u, g.centerY() + k * 6 * u, ink)
        }
    }
    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                parent.requestDisallowInterceptTouchEvent(true); lastX = e.x
                val da = abs(e.x - (x(start) - 10 * u)); val db = abs(e.x - (x(end) + 10 * u))
                grab = if (minOf(da, db) <= 26 * u) (if (da <= db) 0 else 1) else if (e.x > x(start) && e.x < x(end)) 2 else -1
                loose = if (grab == 1) end else start
            }
            MotionEvent.ACTION_MOVE -> if (grab >= 0) {
                val d = ms(e.x - lastX); if (d == 0) return true
                lastX = e.x
                when (grab) { 0 -> onChange(loose + d, end, 0); 1 -> onChange(start, loose + d, 1); else -> onChange(start + d, end + d, 2) }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> grab = -1
        }
        return true
    }
}

/** The cue tracks: a ruler, the loudness of the voices found in the film, then one track per role. */
class Tracks(ctx: Context, private val edit: Editing) : Strip(ctx) {
    var peaks: FloatArray? = null
    var head = 0; private set
    var role = 0
    var pick: Pick? = null
    /** Something about the draft, the pick or the active role changed. */
    var onEdit: () -> Unit = {}
    var onScrub: (Int) -> Unit = {}

    private val names = 72 * u; private val rulerH = 26 * u; private val waveH = 38 * u; private val trackH = 54 * u
    private var pxPerMs = 0f; private var left = 0f
    private var mode = 0 // 1 scrub, 2 scroll, 3 cue, 4 cue start, 5 cue end, 6 pinch, 7 undecided
    private var downX = 0f; private var downY = 0f; private var lastX = 0f; private var grabMs = 0; private var spread = 1f; private var moved = false
    private val span get() = width - names
    private fun fitScale() = span / edit.now.lengthMs.coerceAtLeast(1)
    private fun x(ms: Int) = names + ms * pxPerMs - left
    private fun ms(x: Float) = ((x - names + left) / pxPerMs).toInt()
    private fun trackTop(i: Int) = rulerH + waveH + i * trackH

    override fun onMeasure(w: Int, h: Int) = setMeasuredDimension(MeasureSpec.getSize(w), (rulerH + waveH + edit.now.roles.size.coerceAtLeast(1) * trackH + 4 * u).toInt())
    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) { if (w != ow) { pxPerMs = max(fitScale(), 26 * u / 1000); scrollTo(left) } }

    private fun scrollTo(v: Float) { left = v.coerceIn(0f, max(0f, edit.now.lengthMs * pxPerMs - span)); invalidate() }
    fun zoom(by: Float, around: Float = x(head).coerceIn(names, width.toFloat())) {
        val t = (around - names + left) / pxPerMs
        pxPerMs = (pxPerMs * by).coerceIn(fitScale(), max(fitScale(), 240 * u / 1000)); scrollTo(t * pxPerMs - (around - names))
    }
    fun moveHead(ms: Int, follow: Boolean) {
        head = ms.coerceIn(0, edit.now.lengthMs)
        if (follow && pxPerMs > 0 && (x(head) < names || x(head) > width - 24 * u)) scrollTo(head * pxPerMs - span * 0.15f)
        invalidate()
    }

    override fun onDraw(c: Canvas) {
        val d = edit.now; val end = x(d.lengthMs)
        fill.color = C.WHITE; c.drawRect(names, 0f, width.toFloat(), height.toFloat(), fill)
        c.save(); c.clipRect(names, 0f, width.toFloat(), height.toFloat())
        val every = listOf(500, 1000, 2000, 5000, 10_000, 30_000, 60_000).first { it * pxPerMs > 52 * u || it == 60_000 }
        ink.strokeWidth = 1.5f * u
        var t = ms(names) / every * every
        while (t <= d.lengthMs && x(t) < width) { c.drawLine(x(t), rulerH - 9 * u, x(t), rulerH, ink); c.drawText(clockText(t, every < 1000), x(t) + 4 * u, rulerH - 9 * u, words); t += every }
        peaks?.let { wave(c, it, max(names, x(0)), minOf(width.toFloat(), end), rulerH + waveH / 2, waveH / 2 - 3 * u) { x -> ms(x) } }
        for (i in d.roles.indices) {
            val top = trackTop(i); c.drawLine(names, top, width.toFloat(), top, ink)
            d.roles[i].cues.forEachIndexed { k, q ->
                val chosen = pick == Pick(i, k); val r = RectF(x(q.startMs), top + 7 * u, x(q.endMs), top + trackH - 8 * u)
                if (r.right < names - 30 * u || r.left > width + 30 * u) return@forEachIndexed
                if (chosen) for (g in listOf(RectF(r.left - 20 * u, r.top, r.left, r.bottom), RectF(r.right, r.top, r.right + 20 * u, r.bottom))) {
                    fill.color = C.INK; c.drawRect(g, fill)
                    fill.color = C.WHITE; for (n in -1..1 step 2) c.drawRect(g.centerX() + n * 3 * u - u, g.top + 11 * u, g.centerX() + n * 3 * u + u, g.bottom - 11 * u, fill)
                }
                fill.color = d.roles[i].color; c.drawRect(r.left + 2 * u, r.top + 2 * u, r.right + 2 * u, r.bottom + 2 * u, fill)
                ink.strokeWidth = (if (chosen) 3.5f else 2f) * u; c.drawRect(r, ink); ink.strokeWidth = 1.5f * u
                val from = max(r.left, names); c.save(); c.clipRect(r); label(c, q.hint, from + 6 * u, r.centerY() + 5 * u, r.right - from - 10 * u); c.restore()
            }
        }
        if (end < width) { c.drawLine(end, 0f, end, height.toFloat(), ink); fill.color = C.INK; c.drawRect(end, 0f, width.toFloat(), height.toFloat(), fill) }
        fill.color = C.TOMATO; val hx = x(head)
        c.drawRect(hx - 1.5f * u, 0f, hx + 1.5f * u, height.toFloat(), fill)
        c.drawPath(Path().apply { moveTo(hx - 8 * u, 0f); lineTo(hx + 8 * u, 0f); lineTo(hx, 12 * u); close() }, fill)
        c.restore()
        fill.color = C.WHITE; c.drawRect(0f, 0f, names, rulerH + waveH, fill)
        for (i in d.roles.indices) {
            val top = trackTop(i); val on = i == role
            fill.color = if (on) C.INK else d.roles[i].color; c.drawRect(0f, top, names, top + trackH, fill)
            if (on) { fill.color = d.roles[i].color; c.drawRect(0f, top, 8 * u, top + trackH, fill) }
            words.color = if (on) C.WHITE else C.INK; label(c, d.roles[i].name, 12 * u, top + trackH / 2 + 5 * u, names - 16 * u); words.color = C.INK
            c.drawLine(0f, top, names, top, ink)
        }
        ink.strokeWidth = 2.5f * u; c.drawLine(names, 0f, names, height.toFloat(), ink); c.drawLine(0f, u, width.toFloat(), u, ink); c.drawLine(0f, height - u, width.toFloat(), height - u, ink)
    }

    private fun trackAt(y: Float) = ((y - rulerH - waveH) / trackH).let { if (it < 0) -1 else it.toInt() }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = e.x; downY = e.y; lastX = e.x; moved = false; val t = trackAt(e.y); mode = 7
                if (e.x < names) { if (t in edit.now.roles.indices) { role = t; pick = null; mode = 0; onEdit(); invalidate() }; return true }
                val p = pick; val q = edit.now.cue(p)
                if (q != null && p!!.role == t) {
                    // Each handle can be caught over 48dp, mostly outside the cue so short cues stay movable
                    val a = x(q.startMs); val b = x(q.endMs); val inside = minOf(8 * u, (b - a) / 4)
                    if (e.x in a - (48 * u - inside)..a + inside) { mode = 4; grabMs = ms(e.x) - q.startMs }
                    else if (e.x in b - inside..b + (48 * u - inside)) { mode = 5; grabMs = ms(e.x) - q.endMs }
                }
                if (mode == 7) {
                    if (e.y < rulerH + waveH) { mode = 1; scrub(e.x) }
                    else cueAt(t, e.x)?.let { pick = it; role = t; mode = 3; grabMs = ms(e.x) - edit.now.cue(it)!!.startMs; onEdit() }
                }
                if (mode != 7) parent.requestDisallowInterceptTouchEvent(true)
                invalidate()
            }
            MotionEvent.ACTION_POINTER_DOWN -> { edit.settle(); mode = 6; spread = gapOf(e); parent.requestDisallowInterceptTouchEvent(true) }
            MotionEvent.ACTION_MOVE -> when (mode) {
                1 -> scrub(e.x)
                2 -> { scrollTo(left + lastX - e.x); lastX = e.x }
                3 -> if (abs(e.x - downX) > slop || abs(e.y - downY) > slop || moved) {
                    moved = true; val to = trackAt(e.y).coerceIn(0, edit.now.roles.size - 1)
                    val (d, p) = edit.now.moveCue(pick!!, snap(ms(e.x) - grabMs), to); change(d, p)
                }
                4 -> change(edit.now.resizeCue(pick!!, startMs = snap(ms(e.x) - grabMs)), pick!!)
                5 -> change(edit.now.resizeCue(pick!!, endMs = snap(ms(e.x) - grabMs)), pick!!)
                6 -> if (e.pointerCount > 1) { val s = gapOf(e); zoom(s / spread, (e.getX(0) + e.getX(1)) / 2); spread = s }
                7 -> if (abs(e.x - downX) > slop) { mode = 2; lastX = e.x; parent.requestDisallowInterceptTouchEvent(true) }
            }
            MotionEvent.ACTION_UP -> {
                if (mode == 7) { // a tap on an empty spot
                    val t = trackAt(e.y); if (t in edit.now.roles.indices) role = t
                    pick = null; scrub(e.x); onEdit(); performClick()
                }
                edit.settle(); mode = 0
            }
            MotionEvent.ACTION_CANCEL -> { edit.settle(); mode = 0 }
        }
        return true
    }
    override fun performClick(): Boolean { super.performClick(); return true }

    private fun gapOf(e: MotionEvent) = max(10 * u, hypot(e.getX(0) - e.getX(1), e.getY(0) - e.getY(1)))
    private fun scrub(px: Float) { moveHead(ms(px.coerceIn(names, width.toFloat())), false); onScrub(head) }
    private fun change(d: Draft, p: Pick) { edit.set(d, "drag"); pick = p; role = p.role; onEdit(); invalidate() }
    /** Catch the playhead, so a line can be lined up with what is on screen. */
    private fun snap(ms: Int) = if (abs(ms - head) * pxPerMs < 6 * u) head else ms

    private fun cueAt(t: Int, px: Float): Pick? {
        val cues = edit.now.roles.getOrNull(t)?.cues ?: return null
        // Thin cues may be touched a little beside themselves; the nearest wins
        val k = cues.indices.minByOrNull { max(0f, max(x(cues[it].startMs) - px, px - x(cues[it].endMs))) } ?: return null
        return if (max(x(cues[k].startMs) - px, px - x(cues[k].endMs)) <= 10 * u) Pick(t, k) else null
    }
}
