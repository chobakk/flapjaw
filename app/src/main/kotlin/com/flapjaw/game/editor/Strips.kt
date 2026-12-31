package com.flapjaw.game.editor

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.os.Bundle
import android.text.TextPaint
import android.text.TextUtils
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.accessibility.AccessibilityNodeInfo
import com.flapjaw.game.T
import com.flapjaw.game.ui.C
import com.flapjaw.game.ui.Fonts
import com.flapjaw.game.ui.Glyph
import com.flapjaw.game.ui.alpha
import com.flapjaw.game.ui.dp
import com.flapjaw.game.ui.trimmed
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
    protected val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFC9954A.toInt(); style = Paint.Style.STROKE; strokeWidth = 2.5f * u; strokeJoin = Paint.Join.ROUND }
    protected val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    protected val words = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = C.PAPER; textSize = 12f * resources.displayMetrics.scaledDensity; typeface = Fonts.bold(ctx) }
    protected val slop = ViewConfiguration.get(ctx).scaledTouchSlop
    init { trimmed(up = false) }

    /** Bars for the loudness between two x positions; [at] turns an x into a time. */
    protected fun wave(c: Canvas, peaks: FloatArray, x0: Float, x1: Float, mid: Float, half: Float, dim: Float = 1f, color: Int = C.PAPER, at: (Float) -> Int) {
        val w = 3 * u; var x = x0
        fill.color = color.alpha(dim)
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
        fill.color = C.VELVET; c.drawRect(l, top, r, bottom, fill)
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
        fill.color = 0xFF8A4A1E.toInt(); c.drawRect(a, mid, b, bottom, fill)
        peaks?.let { p -> wave(c, p, l + u, r, (mid + bottom) / 2, (bottom - mid) / 2 - 5 * u) { x -> ms(x - l) } }
        // What stays out lies in the dark
        fill.color = C.NIGHT.alpha(0.72f); if (a > l) c.drawRect(l, top, a, bottom, fill); if (r > b) c.drawRect(b, top, r, bottom, fill)
        c.drawLine(l, mid, r, mid, ink); c.drawRect(l, top, r, bottom, ink)
        if (head in from..to) { fill.color = C.TOMATO; c.drawRect(x(head) - 1.5f * u, top, x(head) + 1.5f * u, bottom, fill) }
        for ((i, e) in listOf(a, b).withIndex()) {
            val g = if (i == 0) RectF(e - 20 * u, top, e, bottom) else RectF(e, top, e + 20 * u, bottom)
            fill.color = C.MUSTARD; c.drawRoundRect(g, 5 * u, 5 * u, fill); fill.color = C.INK
            for (k in -1..1) c.drawRect(g.centerX() - 5 * u, g.centerY() + k * 7 * u - u, g.centerX() + 5 * u, g.centerY() + k * 7 * u + u, fill)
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

/** When everybody speaks: a ruler, then for each person their name, a plus and their windows over the loudness of the film's voices. */
class Tracks(ctx: Context, private val edit: Editing) : Strip(ctx) {
    var peaks: FloatArray? = null; set(v) { field = v; invalidate() }
    var head = 0; private set
    var pick: Pick? = null
    /** The draft or the pick changed. */
    var onEdit: () -> Unit = {}
    var onScrub: (Int) -> Unit = {}
    /** The plus of a person was tapped. */
    var onPlus: (Int) -> Unit = {}

    private val side = 56 * u; private val rulerH = maxOf(26 * u, words.textSize * 2); private val nameH = maxOf(22 * u, words.textSize * 1.6f); private val laneH = 50 * u; private val trackH = nameH + laneH + 6 * u
    /** Room before the first and after the last moment, for the handles there. */
    private val rim = 28 * u; private val grip = 26 * u
    private val plus = List(MAX_ROLES) { Glyph(Glyph.PLUS, C.INK, u, 22f, 0f) }
    private var pxPerMs = 0f; private var left = 0f
    private var mode = 0 // 1 scrub, 2 scroll, 3 cue, 4 cue start, 5 cue end, 6 pinch, 7 undecided, 8 plus
    /** The cue under the finger, while it could still be a scroll. */
    private var under: Pick? = null
    private var downX = 0f; private var downY = 0f; private var lastX = 0f; private var lastY = 0f; private var grabMs = 0; private var spread = 1f; private var moved = false
    private val span get() = width - side
    private fun fitScale() = (span - 2 * rim) / edit.now.lengthMs.coerceAtLeast(1)
    fun x(ms: Int) = side + rim + ms * pxPerMs - left
    private fun ms(x: Float) = ((x - side - rim + left) / pxPerMs).toInt()
    /** The middle of a person's windows. */
    fun y(i: Int) = trackTop(i) + nameH + laneH / 2
    private fun trackTop(i: Int) = rulerH + i * trackH

    override fun onMeasure(w: Int, h: Int) = setMeasuredDimension(MeasureSpec.getSize(w), (rulerH + edit.now.roles.size.coerceAtLeast(1) * trackH + 2 * u).toInt())
    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) { if (w != ow) { pxPerMs = max(fitScale(), 26 * u / 1000); moveHead(head, true) } }

    private fun scrollTo(v: Float) { left = v.coerceIn(0f, max(0f, edit.now.lengthMs * pxPerMs + 2 * rim - span)); invalidate() }
    fun zoom(by: Float, around: Float = x(head).coerceIn(side, width.toFloat())) {
        val t = (around - side - rim + left) / pxPerMs
        pxPerMs = (pxPerMs * by).coerceIn(fitScale(), max(fitScale(), 240 * u / 1000)); scrollTo(t * pxPerMs + rim - (around - side))
    }
    fun moveHead(ms: Int, follow: Boolean) {
        head = ms.coerceIn(0, edit.now.lengthMs)
        if (follow && pxPerMs > 0 && (x(head) < side || x(head) > width - rim)) scrollTo(head * pxPerMs + rim - span * 0.15f)
        invalidate()
    }

    override fun onDraw(c: Canvas) {
        val d = edit.now; val w = width.toFloat(); val a = x(0); val end = x(d.lengthMs)
        fill.color = C.VELVET; c.drawRect(0f, 0f, w, height.toFloat(), fill)
        c.save(); c.clipRect(side, 0f, w, height.toFloat())
        val every = listOf(500, 1000, 2000, 5000, 10_000, 30_000, 60_000).first { it * pxPerMs > 4.4f * words.textSize || it == 60_000 }
        ink.strokeWidth = 1.5f * u
        var t = max(0, ms(side)) / every * every
        while (t <= d.lengthMs && x(t) < w) { c.drawLine(x(t), rulerH - 9 * u, x(t), rulerH, ink); c.drawText(clockText(t, every < 1000), x(t) + 4 * u, rulerH - 9 * u, words); t += every }
        for (i in d.roles.indices) {
            val top = trackTop(i) + nameH; val low = top + laneH
            fill.color = C.NIGHT; c.drawRect(max(a, side), top, minOf(end, w), low, fill)
            peaks?.let { wave(c, it, max(side, a), minOf(w, end), top + laneH / 2, laneH / 2 - 5 * u, 0.38f) { x -> ms(x) } }
            // The chosen one last, so that its handles lie over the neighbours
            for (k in d.roles[i].cues.indices.sortedBy { pick == Pick(i, it) }) { val q = d.roles[i].cues[k]
                val chosen = pick == Pick(i, k); val r = RectF(x(q.startMs), top + 2 * u, x(q.endMs), low - 2 * u)
                if (r.right < side - rim || r.left > w + rim) continue
                if (chosen) for (g in listOf(RectF(r.left - grip, r.top, r.left + 4 * u, r.bottom), RectF(r.right - 4 * u, r.top, r.right + grip, r.bottom))) {
                    fill.color = C.MUSTARD.alpha(0.85f); c.drawRoundRect(g, 7 * u, 7 * u, fill); c.drawRoundRect(g, 7 * u, 7 * u, ink)
                    fill.color = C.INK; val m = if (g.left < r.left) (g.left + r.left) / 2 else (r.right + g.right) / 2; for (n in -1..1 step 2) c.drawRect(m + n * 3 * u - u, g.top + 13 * u, m + n * 3 * u + u, g.bottom - 13 * u, fill)
                }
                fill.color = d.roles[i].color; c.drawRoundRect(r, 6 * u, 6 * u, fill)
                val from = max(r.left, side); c.save(); c.clipRect(r)
                peaks?.let { wave(c, it, from, minOf(w, r.right), r.centerY(), laneH / 2 - 5 * u, 0.3f, C.INK) { x -> ms(x) } }
                words.color = C.INK; label(c, q.hint, from + 6 * u, r.centerY() + 5 * u, r.right - from - 10 * u); words.color = C.PAPER; c.restore()
                if (chosen) { ink.color = C.WHITE; ink.strokeWidth = 3 * u; c.drawRoundRect(r, 6 * u, 6 * u, ink); ink.color = BRASS_LINE; ink.strokeWidth = 1.5f * u }
            }
        }
        fill.color = C.TOMATO; val hx = x(head); c.drawRect(hx - 1.5f * u, 0f, hx + 1.5f * u, height.toFloat(), fill)
        // The time on the playhead, inside the view at both ends
        val s = clockText(head, true); val half = words.measureText(s) / 2 + 7 * u; val mid = hx.coerceIn(minOf(side + half, w - half), w - half)
        if (hx > side - half && hx < w + half) { c.drawRoundRect(mid - half, u, mid + half, rulerH - 3 * u, 7 * u, 7 * u, fill); words.color = C.INK; c.drawText(s, mid - half + 7 * u, (rulerH - 2 * u - words.ascent() - words.descent()) / 2, words); words.color = C.PAPER }
        c.restore()
        for (i in d.roles.indices) {
            val top = trackTop(i); fill.color = d.roles[i].color
            // The name is a tab on the box with the plus, so it is always in sight
            val room = TextUtils.ellipsize(d.roles[i].name, words, w * 0.7f, TextUtils.TruncateAt.END).toString(); words.color = C.INK
            c.drawPath(Path().apply { addRoundRect(0f, top, words.measureText(room) + 18 * u, top + nameH + 8 * u, 7 * u, 7 * u, Path.Direction.CW) }, fill); c.drawRoundRect(0f, top + nameH - u, side - 4 * u, top + nameH + laneH, 7 * u, 7 * u, fill); c.drawRect(0f, top + nameH / 2, 12 * u, top + nameH + 12 * u, fill)
            c.drawText(room, 9 * u, top + (nameH - words.ascent() - words.descent()) / 2, words); words.color = C.PAPER
            val m = ((side - 4 * u) / 2).toInt(); val y = y(i).toInt(); plus[i].setBounds(m - 1, y - 1, m + 1, y + 1); plus[i].draw(c)
        }
    }

    private fun trackAt(y: Float) = ((y - rulerH) / trackH).let { if (it < 0) -1 else it.toInt() }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = e.x; downY = e.y; lastX = e.x; moved = false; under = null; val t = trackAt(e.y); mode = if (e.x < side) 8 else 7
                val p = pick; val q = edit.now.cue(p)
                if (mode == 7 && q != null && p!!.role == t) {
                    // Each handle can be caught over 48dp, mostly outside the cue so short cues stay movable
                    val a = x(q.startMs); val b = x(q.endMs); val inside = minOf(12 * u, (b - a) / 4)
                    if (e.x in a - (48 * u - inside)..a + inside) { mode = 4; grabMs = ms(e.x) - q.startMs }
                    else if (e.x in b - inside..b + (48 * u - inside)) { mode = 5; grabMs = ms(e.x) - q.endMs }
                }
                if (mode == 7) {
                    if (e.y < rulerH) { mode = 1; scrub(e.x) }
                    else cueAt(t, e.x)?.let { under = it; grabMs = ms(e.x) - edit.now.cue(it)!!.startMs; if (it == p) mode = 3 }
                }
                // Until it is clear what is meant, the page may still scroll
                if (mode < 7) parent.requestDisallowInterceptTouchEvent(true)
            }
            MotionEvent.ACTION_POINTER_DOWN -> { edit.settle(); mode = 6; spread = gapOf(e); parent.requestDisallowInterceptTouchEvent(true) }
            MotionEvent.ACTION_MOVE -> when (mode) {
                1 -> scrub(e.x)
                2 -> { scrollTo(left + lastX - e.x); lastX = e.x }
                3, 4, 5 -> { lastX = e.x; lastY = e.y
                    if (!moved && (abs(e.x - downX) > slop || mode == 3 && abs(e.y - downY) > slop)) { moved = true; postOnAnimation(pull) }
                    if (moved) drag() }
                6 -> if (e.pointerCount > 1) { val s = gapOf(e); zoom(s / spread, (e.getX(0) + e.getX(1)) / 2); spread = s }
                7 -> if (abs(e.x - downX) > slop) { lastX = e.x; parent.requestDisallowInterceptTouchEvent(true); if (under == null) mode = 2 else { mode = 3; moved = true; lastY = e.y; choose(under); postOnAnimation(pull) } }
            }
            MotionEvent.ACTION_UP -> {
                // Between windows close to each other the handles lie over the neighbours: only touched, it means what is below
                if (mode in 4..5 && !moved) cueAt(trackAt(downY), downX)?.let { if (it != pick) { under = it; mode = 7 } }
                if (mode == 8 && abs(e.y - downY) < slop && trackAt(e.y) in edit.now.roles.indices) { onPlus(trackAt(e.y)); performClick() }
                if (mode == 7) { // a tap
                    if (under == null) scrub(e.x) else edit.now.cue(under)!!.let { if (head !in it.startMs..it.endMs) { moveHead(it.startMs, false); onScrub(head) } }
                    choose(under); performClick()
                }
                edit.settle(); mode = 0
            }
            MotionEvent.ACTION_CANCEL -> { edit.settle(); mode = 0 }
        }
        return true
    }
    override fun performClick(): Boolean { super.performClick(); return true }

    /** The window or the handle under the finger goes where the finger is. */
    private fun drag() { val p = pick ?: return; val t = snap(ms(lastX) - grabMs)
        when (mode) { 3 -> edit.now.moveCue(p, t, trackAt(lastY).coerceIn(0, edit.now.roles.size - 1)).let { (d, q) -> change(d, q) }
            4 -> change(edit.now.resizeCue(p, startMs = t), p); 5 -> change(edit.now.resizeCue(p, endMs = t), p) } }
    /** Dragged to the edge of what is in sight, the film moves on below the finger. */
    private val pull = object : Runnable { override fun run() {
        if (mode !in 3..5 || !moved || !isAttachedToWindow) return
        val was = left; if (lastX > width - rim && lastX > downX) scrollTo(left + 5 * u) else if (lastX < side + rim && lastX < downX) scrollTo(left - 5 * u)
        if (left != was) drag(); postOnAnimation(this)
    } }

    private fun choose(p: Pick?) { pick = p; onEdit(); invalidate() }
    private fun gapOf(e: MotionEvent) = max(10 * u, hypot(e.getX(0) - e.getX(1), e.getY(0) - e.getY(1)))
    private fun scrub(px: Float) { moveHead(ms(px.coerceIn(side, width.toFloat())), false); onScrub(head) }
    private fun change(d: Draft, p: Pick) { edit.set(d, "drag"); choose(p) }
    /** Catch the playhead, so a line can be lined up with what is on screen. */
    private fun snap(ms: Int) = if (abs(ms - head) * pxPerMs < 6 * u) head else ms

    private fun cueAt(t: Int, px: Float): Pick? {
        val cues = edit.now.roles.getOrNull(t)?.cues ?: return null
        // Thin cues may be touched a little beside themselves; the nearest wins
        val k = cues.indices.minByOrNull { max(0f, max(x(cues[it].startMs) - px, px - x(cues[it].endMs))) } ?: return null
        return if (max(x(cues[k].startMs) - px, px - x(cues[k].endMs)) <= 10 * u) Pick(t, k) else null
    }

    // ---- for TalkBack: every plus, and going from window to window ----
    private fun said(p: Pick): String = edit.now.cue(p)!!.let { T("own.window", edit.now.roles[p.role].name, clockText(it.startMs, true), clockText(it.endMs, true)) }
    override fun onInitializeAccessibilityNodeInfo(n: AccessibilityNodeInfo) {
        super.onInitializeAccessibilityNodeInfo(n); edit.now.roles.forEachIndexed { i, r -> n.addAction(AccessibilityNodeInfo.AccessibilityAction(ACTIONS + i, T("own.window_add", r.name))) }
        if (edit.now.roles.any { it.cues.isNotEmpty() }) { n.addAction(AccessibilityNodeInfo.AccessibilityAction(ACTIONS + MAX_ROLES, T("own.window_next"))); n.addAction(AccessibilityNodeInfo.AccessibilityAction(ACTIONS + MAX_ROLES + 1, T("own.window_before"))) }
    }
    override fun performAccessibilityAction(action: Int, b: Bundle?): Boolean {
        val k = action - ACTIONS; if (k !in 0..MAX_ROLES + 1) return super.performAccessibilityAction(action, b)
        if (k < MAX_ROLES) { if (k in edit.now.roles.indices) onPlus(k) }
        else edit.now.roles.flatMapIndexed { i, r -> r.cues.indices.map { Pick(i, it) } }.sortedBy { edit.now.cue(it)!!.startMs }.let { l -> if (l.isNotEmpty()) l[(l.indexOf(pick).let { at -> if (k == MAX_ROLES) at + 1 else maxOf(at, 0) - 1 } + l.size) % l.size].let { choose(it); moveHead(edit.now.cue(it)!!.startMs, true); onScrub(head) } }
        pick?.let { announceForAccessibility(said(it)) }; return true
    }
    private companion object { const val ACTIONS = 0x7F0F0000; const val BRASS_LINE = 0xFFC9954A.toInt() }
}
