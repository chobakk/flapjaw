package com.flapjaw.game.ui

import android.content.Context
import android.graphics.*
import android.os.SystemClock
import android.view.View
import android.view.animation.AccelerateInterpolator
import android.widget.LinearLayout
import com.flapjaw.game.T
import com.flapjaw.game.audio.Sfx
import com.flapjaw.game.model.Clip
import com.flapjaw.game.model.Player
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

/** Darkens the 3D picture where a page keeps its words: at the top and the bottom, and everywhere on [calm] pages. */
class Scrim(private val calm: Boolean) : Drawn() {
    private val p = Paint()
    override fun onBoundsChange(b: Rect) { p.shader = LinearGradient(0f, 0f, 0f, b.height().toFloat(), (if (calm) floatArrayOf(0.72f, 0.62f, 0.62f, 0.78f) else floatArrayOf(0.62f, 0.10f, 0.20f, 0.80f)).map { C.NIGHT.alpha(it) }.toIntArray(), floatArrayOf(0f, 0.24f, if (calm) 0.55f else 0.72f, 1f), Shader.TileMode.CLAMP) }
    private val hole = Rect()
    /** A film acted in 3D lies below as well, and keeps its own light there. */
    fun open(r: Rect) { if (hole != r) { hole.set(r); invalidateSelf() } }
    override fun draw(c: Canvas) { c.save(); if (!hole.isEmpty) c.clipRect(hole, Region.Op.DIFFERENCE); c.drawRect(bounds, p); c.restore() }
}

/** The stage where there is no 3D: velvet curtains, three lamps, a wooden floor. Every page tints the light behind the one picture all share. */
class Backdrop(private val ctx: Context, private val color: Int) : Drawn() {
    companion object { private var set: Bitmap? = null; private var made = 0 to 0 }
    private val p = Paint(Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG); private var light: Shader? = null
    override fun onBoundsChange(b: Rect) {
        if (b.isEmpty) return
        val w = b.width().toFloat(); val h = b.height().toFloat(); val glow = FloatArray(3); Color.colorToHSV(if (color == C.INK) 0xFF4A2F86.toInt() else color, glow)
        // Deeper, not greyer: yellow goes to amber, lime to bottle green
        fun tone(v: Float) = Color.HSVToColor(floatArrayOf(glow[0] - (if (glow[0] in 30f..70f) 9 else 0), minOf(1f, glow[1] * 0.75f + 0.38f), v))
        light = RadialGradient(w / 2, h * 0.36f, maxOf(w, h) * 0.72f, intArrayOf(tone(0.60f), mix(tone(0.42f), 0xFF2A1145.toInt(), 0.35f), 0xFF1D0C33.toInt(), C.NIGHT), floatArrayOf(0f, 0.38f, 0.75f, 1f), Shader.TileMode.CLAMP)
        // The keyboard and the sheets change the height of a page often; the picture can be stretched for that
        val now = b.width() to (made.second.takeIf { made.first == b.width() && b.height() in it * 4 / 10..it * 11 / 10 } ?: b.height())
        if (set == null || made != now) { made = now; set = paint(now.first / 2, now.second / 2) }
    }
    override fun draw(c: Canvas) {
        p.shader = light; c.drawRect(bounds, p); p.shader = null
        set?.let { c.drawBitmap(it, null, bounds, p) }
    }

    private fun paint(w: Int, h: Int): Bitmap {
        val b = Bitmap.createBitmap(maxOf(1, w), maxOf(1, h), Bitmap.Config.ARGB_8888); val c = Canvas(b); val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG); val path = Path()
        val fw = w.toFloat(); val fh = h.toFloat(); val u = ctx.resources.displayMetrics.density / 2
        // Floor: boards running to the back
        val floor = fh * 0.88f
        p.shader = LinearGradient(0f, floor, 0f, fh, 0xFF7A4322.toInt(), 0xFF2E1420.toInt(), Shader.TileMode.CLAMP); c.drawRect(0f, floor, fw, fh, p); p.shader = null
        p.color = 0x55180818; p.strokeWidth = 1.2f * u; for (i in -9..9) c.drawLine(fw / 2 + i * fw * 0.07f, floor, fw / 2 + i * fw * 0.19f, fh, p)
        p.color = C.WHITE; p.shader = LinearGradient(0f, floor - 10 * u, 0f, floor + 8 * u, intArrayOf(0, 0xAA0C0418.toInt(), 0), null, Shader.TileMode.CLAMP); c.drawRect(0f, floor - 10 * u, fw, floor + 8 * u, p); p.shader = null
        // Light: three beams and the pool they make
        fun beam(x: Float, to: Float, wide: Float, a: Int) {
            path.reset(); path.moveTo(x - 5 * u, 0f); path.lineTo(x + 5 * u, 0f); path.lineTo(to + wide, floor + 14 * u); path.lineTo(to - wide, floor + 14 * u); path.close()
            p.color = C.WHITE; p.shader = LinearGradient(0f, 0f, 0f, floor, 0xFFFFE7A6.toInt().alpha(a / 255f), 0xFFFFD27A.toInt().alpha(a / 900f), Shader.TileMode.CLAMP); p.maskFilter = BlurMaskFilter(9 * u, BlurMaskFilter.Blur.NORMAL); c.drawPath(path, p); p.maskFilter = null; p.shader = null
        }
        beam(fw * 0.5f, fw * 0.5f, fw * 0.33f, 62); beam(fw * 0.14f, fw * 0.66f, fw * 0.17f, 50); beam(fw * 0.86f, fw * 0.34f, fw * 0.17f, 50)
        p.color = 0x66FFD98A; p.maskFilter = BlurMaskFilter(14 * u, BlurMaskFilter.Blur.NORMAL); c.drawOval(fw * 0.2f, floor + 4 * u, fw * 0.8f, floor + 26 * u, p); p.maskFilter = null
        val dust = java.util.Random(5); for (i in 0 until 70) { p.color = 0xFFFFF0C8.toInt().alpha(0.08f + 0.3f * dust.nextFloat()); c.drawCircle(fw * (0.15f + 0.7f * dust.nextFloat()), floor * dust.nextFloat(), u * (0.5f + 1.1f * dust.nextFloat()), p) }
        // Side curtains, tied back with brass
        for (left in booleanArrayOf(true, false)) {
            c.save(); if (!left) c.scale(-1f, 1f, fw / 2, 0f)
            val tie = fh * 0.60f; val foot = fh * 0.935f; val top = fw * 0.17f; val waist = fw * 0.055f; val hem = fw * 0.13f; val folds = 6
            p.color = 0x88080212.toInt(); p.maskFilter = BlurMaskFilter(8 * u, BlurMaskFilter.Blur.NORMAL); path.reset(); path.moveTo(0f, 0f); path.lineTo(top + 6 * u, 0f); path.cubicTo(top + 6 * u, tie * 0.6f, waist + 10 * u, tie * 0.8f, waist + 5 * u, tie); path.cubicTo(waist + 5 * u, tie * 1.1f, hem + 5 * u, foot * 0.9f, hem + 6 * u, foot); path.lineTo(0f, foot); path.close(); c.drawPath(path, p); p.maskFilter = null
            p.color = C.WHITE
            for (i in folds - 1 downTo 0) {
                val k = (i + 1f) / folds
                path.reset(); path.moveTo(-2f, 0f); path.lineTo(top * k, 0f); path.cubicTo(top * k, tie * 0.6f, waist * k + 5 * u * k, tie * 0.8f, waist * k, tie); path.cubicTo(waist * k, tie * 1.1f, hem * k, foot * 0.9f, hem * k, foot + (if (i % 2 == 0) 3 else 0) * u); path.lineTo(-2f, foot); path.close()
                val a = top * (k - 1f / folds); p.shader = LinearGradient(a, 0f, top * k, 0f, intArrayOf(0xFF5A0F22.toInt(), 0xFFC62A33.toInt(), 0xFF8A1828.toInt(), 0xFF430A1C.toInt()), floatArrayOf(0f, 0.42f, 0.75f, 1f), Shader.TileMode.CLAMP); c.drawPath(path, p); p.shader = null
            }
            // A band around the waist, rising to its hook at the wall, and a tassel
            c.save(); c.rotate(12f, waist, tie); p.color = C.WHITE; p.shader = LinearGradient(0f, tie - 11 * u, 0f, tie + 11 * u, BRASS, null, Shader.TileMode.CLAMP); c.drawRoundRect(-30 * u, tie - 11 * u, waist + 2 * u, tie + 11 * u, 9 * u, 9 * u, p)
            p.shader = null; p.color = 0x55401408; c.drawRect(-30 * u, tie + 5 * u, waist - 3 * u, tie + 7 * u, p); c.restore()
            val tx = waist - 7 * u; val ty = tie + 14 * u; p.color = 0xFFB87722.toInt(); p.strokeWidth = 1.6f * u
            for (i in -4..4) { p.color = if (i % 2 == 0) BRASS[1] else BRASS[2]; c.drawLine(tx + i * 1.1f * u, ty + 8 * u, tx + i * 1.7f * u, ty + 40 * u + (i % 2) * 2 * u, p) }
            p.color = C.WHITE; p.shader = RadialGradient(tx - 3 * u, ty + 2 * u, 14 * u, BRASS, null, Shader.TileMode.CLAMP); c.drawCircle(tx, ty + 6 * u, 7 * u, p); p.shader = null
            c.restore()
        }
        // Valance: swags with a gold fringe; page titles lie on it
        val drop = 35 * u; val n = 5; val each = fw / n
        for (i in 0 until n) {
            val l = i * each; val deep = drop + 13 * u
            path.reset(); path.moveTo(l - 1, 0f); path.lineTo(l + each + 1, 0f); path.lineTo(l + each + 1, drop); path.quadTo(l + each / 2, deep + 12 * u, l - 1, drop); path.close()
            p.color = 0x99080212.toInt(); p.maskFilter = BlurMaskFilter(6 * u, BlurMaskFilter.Blur.NORMAL); c.save(); c.translate(0f, 5 * u); c.drawPath(path, p); c.restore(); p.maskFilter = null
            p.color = C.WHITE; p.shader = LinearGradient(0f, 0f, 0f, deep + 6 * u, intArrayOf(0xFF4A0B1E.toInt(), 0xFF9A1B2B.toInt(), 0xFFC42C35.toInt(), 0xFF6E1222.toInt()), floatArrayOf(0f, 0.45f, 0.72f, 1f), Shader.TileMode.CLAMP); c.drawPath(path, p); p.shader = null
            c.save(); c.clipPath(path); p.style = Paint.Style.STROKE; p.strokeWidth = 3.5f * u; p.color = 0x3A1A0410
            for (q in 1..3) { path.reset(); path.moveTo(l - 1, drop * q / 4f); path.quadTo(l + each / 2, drop * q / 4f + 13 * u, l + each + 1, drop * q / 4f); c.drawPath(path, p) }
            c.restore(); p.color = 0xFFE9B64E.toInt(); p.strokeWidth = 2.2f * u; path.reset(); path.moveTo(l, drop); path.quadTo(l + each / 2, deep + 12 * u, l + each, drop); c.drawPath(path, p)
            p.strokeWidth = u; p.color = 0xFFB87722.toInt(); for (q in 1 until 16) { val s = q / 16f; val y = drop + 2 * s * (1 - s) * (deep + 12 * u - drop); c.drawLine(l + each * s, y, l + each * s, y + 4 * u, p) }
            p.style = Paint.Style.FILL
        }
        p.color = C.WHITE; p.shader = RadialGradient(fw / 2, fh * 0.45f, fh * 0.72f, intArrayOf(0, 0, 0xB0080212.toInt()), floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP); c.drawRect(0f, 0f, fw, fh, p)
        return b
    }
}

/** A picture made so small that stretching it blurs it. It fills the sides of a picture that has another shape than its frame. */
class Blur(b: Bitmap) : Drawn() {
    private val small = Bitmap.createScaledBitmap(Bitmap.createScaledBitmap(b, 96, maxOf(1, 96 * b.height / b.width), true), 24, maxOf(1, 24 * b.height / b.width), true)
    private val p = Paint(Paint.FILTER_BITMAP_FLAG); private val to = RectF()
    override fun onBoundsChange(b: Rect) { val k = maxOf(b.width().toFloat() / small.width, b.height().toFloat() / small.height); val w = small.width * k / 2; val h = small.height * k / 2; to.set(b.exactCenterX() - w, b.exactCenterY() - h, b.exactCenterX() + w, b.exactCenterY() + h) }
    override fun draw(c: Canvas) { c.save(); c.clipRect(bounds); c.drawBitmap(small, null, to, p); c.drawColor(C.NIGHT.alpha(0.45f)); c.restore() }
}

/** A strip of enamel in the paper of a card, along the edge where reading starts: whose card it is. */
fun Screen.owned(card: LinearLayout, color: Int) = card.apply { setPaddingRelative(paddingStart + act.dp(12), paddingTop, paddingEnd, paddingBottom); foreground = object : Drawn() {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG); private val u = act.dp(1).toFloat(); private var enamel: Shader? = null
    override fun onBoundsChange(b: Rect) { enamel = LinearGradient(0f, 0f, 0f, b.height().toFloat(), lit(color, 0.35f), dim(color, 0.12f), Shader.TileMode.CLAMP) }
    override fun draw(c: Canvas) {
        val l = if (layoutDirection == View.LAYOUT_DIRECTION_RTL) bounds.right - 19 * u else bounds.left + 9 * u; val t = bounds.top + 13 * u; val b = bounds.bottom - 17 * u
        p.color = BRASS[2]; c.drawRoundRect(l - u, t - u, l + 11 * u, b + u, 5 * u, 5 * u, p); p.color = C.WHITE; p.shader = enamel; c.drawRoundRect(l, t, l + 10 * u, b, 4 * u, 4 * u, p); p.shader = null
        p.color = C.WHITE.alpha(0.45f); c.drawRoundRect(l + 2 * u, t + 3 * u, l + 4 * u, b - 3 * u, u, u, p)
    }
} }

/** A film still in a brass frame. */
fun Screen.still(c: Clip, atMs: Int, focus: Int = -1) = StageView(act).apply { load(c); still(atMs, focus); framed() }
/** In brass, or in a [color] of its own. */
fun <V : View> V.framed(color: Int = 0): V = apply { foreground = object : Drawn() {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }; private val u = resources.displayMetrics.density; private var brass: Shader? = null
    override fun onBoundsChange(b: Rect) { brass = LinearGradient(0f, 0f, b.width().toFloat(), b.height().toFloat(), BRASS, null, Shader.TileMode.CLAMP) }
    override fun draw(c: Canvas) {
        val w = bounds.width().toFloat(); val h = bounds.height().toFloat()
        p.shader = null; p.color = C.NIGHT.alpha(0.5f); p.strokeWidth = 8 * u; c.drawRect(0f, 0f, w, h, p)
        p.color = if (color == 0) C.WHITE else color; p.shader = if (color == 0) brass else null; p.strokeWidth = (if (color == 0) 5 else 6) * u; c.drawRect(0f, 0f, w, h, p)
    }
} }

/** The leader of an old film around the number that counts down. */
class Leader(ctx: Context) : View(ctx) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG); private val u = ctx.dp(1).toFloat(); private var from = SystemClock.uptimeMillis(); private val moves = ctx.moves()
    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }
    override fun onMeasure(w: Int, h: Int) = setMeasuredDimension(MeasureSpec.getSize(w), if (MeasureSpec.getMode(h) == MeasureSpec.EXACTLY) MeasureSpec.getSize(h) else MeasureSpec.getSize(w) * 3 / 4)
    fun beat() { from = SystemClock.uptimeMillis(); invalidate() }
    override fun onDraw(c: Canvas) {
        val x = width / 2f; val y = height / 2f; val r = minOf(x, y) - 8 * u; val t = if (moves) ((SystemClock.uptimeMillis() - from) / 800f).coerceIn(0f, 1f) else 1f
        p.style = Paint.Style.FILL; p.color = C.NIGHT.alpha(0.62f); c.drawRect(0f, 0f, width.toFloat(), height.toFloat(), p)
        p.color = 0x55FFE7A6; c.drawArc(x - r, y - r, x + r, y + r, -90f, 360 * t, true, p)
        p.style = Paint.Style.STROKE; p.strokeWidth = u; p.color = 0x66FFF6E3; c.drawLine(0f, y, width.toFloat(), y, p); c.drawLine(x, 0f, x, height.toFloat(), p); c.drawCircle(x, y, r * 0.84f, p)
        p.strokeWidth = 5 * u; p.color = 0x66FFF6E3; c.drawCircle(x, y, r, p); p.color = C.MUSTARD; p.strokeCap = Paint.Cap.ROUND; c.drawArc(x - r, y - r, x + r, y + r, -90f, 360 * t, false, p)
        // A ring runs outwards on each beat
        p.strokeWidth = 3 * u * (1 - t); p.color = C.PAPER.alpha(0.8f * (1 - t)); if (t < 1f) { c.drawCircle(x, y, r * (0.5f + 0.7f * t), p); postInvalidateOnAnimation() }
    }
}
fun View.shake() { if (context.moves()) android.animation.ObjectAnimator.ofFloat(this, "translationX", 0f, -9f, 8f, -6f, 4f, -2f, 0f).apply { duration = 280 }.start() }

/** The red lamp over the studio door, [on] while the microphone listens and dark glass while it doesn't. */
class Lamp(ctx: Context, private val on: Boolean) : Drawn() {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG); private val u = ctx.dp(1).toFloat(); private val moves = on && ctx.moves(); private var glass: Shader? = null; private var brass: Shader? = null
    override fun onBoundsChange(b: Rect) {
        glass = LinearGradient(0f, b.top.toFloat(), 0f, b.bottom.toFloat(), if (on) intArrayOf(0xFFFF7A5C.toInt(), 0xFFE0241B.toInt(), 0xFF9A0F16.toInt()) else intArrayOf(0xFF4A3A58.toInt(), 0xFF2A2038.toInt(), 0xFF181226.toInt()), null, Shader.TileMode.CLAMP); brass = LinearGradient(0f, b.top.toFloat(), 0f, b.bottom.toFloat(), BRASS, null, Shader.TileMode.CLAMP)
    }
    override fun draw(c: Canvas) {
        val l = bounds.left.toFloat(); val t = bounds.top.toFloat(); val r = bounds.right.toFloat(); val b = bounds.bottom.toFloat()
        val a = if (moves) 0.6f + 0.4f * sin(SystemClock.uptimeMillis() / 260f) else 1f
        if (on) Soft.draw(c, l, t, r, b, 16 * u, 0xFFFF3B28.toInt().alpha(0.35f + 0.6f * a))
        p.color = C.WHITE; p.shader = brass; c.drawRoundRect(l, t, r, b, 9 * u, 9 * u, p); p.shader = glass; c.drawRoundRect(l + 2 * u, t + 2 * u, r - 2 * u, b - 2 * u, 7 * u, 7 * u, p); p.shader = null
        p.color = C.WHITE.alpha(0.22f); c.drawRoundRect(l + 5 * u, t + 4 * u, r - 5 * u, t + (b - t) * 0.42f, 5 * u, 5 * u, p)
        val x = if (T.rtl) r - 15 * u else l + 15 * u; val y = (t + b) / 2; p.color = C.WHITE
        if (on) c.drawCircle(x, y, 4 * u * (0.7f + 0.3f * a), p) else { p.style = Paint.Style.STROKE; p.strokeWidth = 1.5f * u; c.drawCircle(x, y, 3.5f * u, p); p.style = Paint.Style.FILL }
        if (moves) (callback as? View)?.postInvalidateDelayed(40)
    }
}

/** How loud the voice is right now, on a row of little lamps. The loudest moment stays a while. */
class Meter(ctx: Context) : View(ctx) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG); private val u = ctx.dp(1).toFloat(); private var peak = 0f
    var level = 0f
        set(v) { field = if (v > field) v else field + (v - field) * 0.25f; peak = maxOf(field, peak - 0.012f); invalidate() }
    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }
    override fun onDraw(c: Canvas) {
        val n = 26; val gap = 3 * u; val w = (width - 16 * u - gap * (n - 1)) / n; val h = height.toFloat(); val rtl = layoutDirection == LAYOUT_DIRECTION_RTL
        p.color = C.NIGHT.alpha(0.85f); c.drawRoundRect(0f, 0f, width.toFloat(), h, 6 * u, 6 * u, p)
        val on = (level * n + 0.5f).toInt(); val top = (peak * n).toInt()
        for (i in 0 until n) {
            val x = 8 * u + (if (rtl) n - 1 - i else i) * (w + gap); val k = if (i < n * 0.6f) C.LIME else if (i < n * 0.84f) C.MUSTARD else C.TOMATO; val lit = i < on || i == top && top > 0
            if (lit) Soft.draw(c, x, 6 * u, x + w, h - 6 * u, 4 * u, k.alpha(0.6f))
            p.color = if (lit) lit(k, 0.15f) else k.alpha(0.18f); c.drawRoundRect(x, 6 * u, x + w, h - 6 * u, 1.5f * u, 1.5f * u, p)
        }
    }
}

private var rung = 0L
/** One point more. Several bars grow at once, but they share a bell. */
private fun ring() { val t = SystemClock.uptimeMillis(); if (t - rung > 70) { rung = t; Sfx.play(Sfx.Kind.SCORE) } }

/** A player's points as a bar that grows from [before] to the score, the number running along. */
class ScoreBar(ctx: Context, private val who: Player, private val before: Int, private val top: Int, delay: Long) : View(ctx) {
    private val u = ctx.dp(1).toFloat(); private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val words = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Fonts.display(ctx); textSize = 21 * resources.displayMetrics.scaledDensity; color = C.INK }
    private val start = if (ctx.moves()) SystemClock.uptimeMillis() + delay else -1L; private var fill: Shader? = null; private var said = -1; private var number = ""
    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }
    override fun onMeasure(w: Int, h: Int) = setMeasuredDimension(MeasureSpec.getSize(w), maxOf(30 * u, words.textSize * 1.45f).toInt())
    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) { fill = LinearGradient(0f, 0f, 0f, h.toFloat(), intArrayOf(lit(who.color, 0.45f), who.color, dim(who.color, 0.18f)), null, Shader.TileMode.CLAMP) }
    override fun onDraw(c: Canvas) {
        val now = SystemClock.uptimeMillis()
        val t = if (start < 0) 1f else 1 - (1 - ((now - start) / 900f).coerceIn(0f, 1f)).pow(3)
        val value = before + (who.score - before) * t; val n = (value + 0.5f).toInt(); if (n != said) { if (said >= 0) ring(); said = n; number = "%d".format(T.locale, n) }
        val w = width.toFloat(); val h = height.toFloat(); val rtl = layoutDirection == LAYOUT_DIRECTION_RTL; val r = 7 * u; val least = words.measureText(number) + 18 * u
        val len = least + (w - least) * if (top == 0) 0f else (value / top).coerceIn(0f, 1f)
        p.shader = null; p.color = C.NIGHT.alpha(0.16f); c.drawRoundRect(0f, 2 * u, w, h - 2 * u, r, r, p)
        val a = if (rtl) w - len else 0f; val b = a + len
        p.color = C.WHITE; p.shader = fill; c.drawRoundRect(a, 2 * u, b, h - 2 * u, r, r, p); p.shader = null
        p.color = C.WHITE.alpha(0.35f); c.drawRoundRect(a + 5 * u, 5 * u, b - 5 * u, h * 0.38f, 4 * u, 4 * u, p)
        c.drawText(number, if (rtl) a + 9 * u else b - 9 * u - words.measureText(number), h / 2 - (words.ascent() + words.descent()) / 2, words)
        if (t < 1f) postInvalidateOnAnimation()
    }
}

/** A rubber stamp with a star, slapped onto a chosen card. */
class Stamp(ctx: Context, fresh: Boolean) : View(ctx) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeJoin = Paint.Join.ROUND }; private val star = Path()
    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO; rotation = -14f; if (fresh && ctx.moves()) { scaleX = 2.4f; scaleY = 2.4f; alpha = 0f; animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(170).setInterpolator(AccelerateInterpolator(1.5f)) } }
    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) { val r = minOf(w, h) * 0.30f; star.reset(); for (i in 0 until 10) { val a = -Math.PI / 2 + i * Math.PI / 5; val q = if (i % 2 == 0) r else r * 0.46f; val x = w / 2 + (cos(a) * q).toFloat(); val y = h / 2 + (sin(a) * q).toFloat(); if (i == 0) star.moveTo(x, y) else star.lineTo(x, y) }; star.close() }
    override fun onDraw(c: Canvas) {
        val r = minOf(width, height) / 2f; val x = width / 2f; val y = height / 2f; p.color = 0xFFC4161C.toInt()
        p.style = Paint.Style.STROKE; p.strokeWidth = r * 0.12f; c.drawCircle(x, y, r * 0.88f, p); p.strokeWidth = r * 0.05f; c.drawCircle(x, y, r * 0.72f, p)
        p.style = Paint.Style.FILL; c.drawPath(star, p)
    }
}

/** One star for each vote, stamped on one after the other from [delay] ms on (below 0: they are there already), up to five and then the number. No votes: a ring left empty. */
class Rosettes(ctx: Context, private val n: Int, size: Int, delay: Long) : View(ctx) {
    private val u = ctx.dp(1).toFloat(); private val s = size * u; private val step = s - 8 * u; private val some = minOf(n, 5); private val start = if (delay < 0) -1L else SystemClock.uptimeMillis() + delay
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Fonts.display(ctx); textSize = 24 * resources.displayMetrics.scaledDensity }; private val number = if (n > 5) T.count(n) else ""
    private val star = Glyph.star(0f, 0f, s * 0.27f); private var brass = LinearGradient(-s / 2, -s / 2, s / 2, s / 2, BRASS, null, Shader.TileMode.CLAMP)
    override fun onMeasure(w: Int, h: Int) = setMeasuredDimension((s + step * maxOf(0, some - 1) + 4 * u + if (n > 5) p.measureText(number) + 6 * u else 0f).toInt(), (s + 4 * u).toInt())
    override fun onDraw(c: Canvas) {
        val rtl = layoutDirection == LAYOUT_DIRECTION_RTL; val y = height / 2f; fun at(i: Int) = (2 * u + s / 2 + i * step).let { if (rtl) width - it else it }
        if (n == 0) { p.style = Paint.Style.STROKE; p.strokeWidth = 2 * u; p.pathEffect = DashPathEffect(floatArrayOf(4 * u, 4 * u), 0f); p.color = C.INK.alpha(0.45f); c.drawCircle(at(0), y, s / 2 - 2 * u, p); return }
        val t = SystemClock.uptimeMillis() - start; p.style = Paint.Style.FILL; var going = false
        for (i in 0 until some) {
            val k = if (start < 0) 1f else ((t - i * 170) / 170f).coerceIn(0f, 1f); if (k < 1f) going = true; if (k == 0f) continue
            val z = 1 + 1.4f * (1 - k) * (1 - k); c.save(); c.translate(at(i), y); c.rotate(-14f + i * 9); c.scale(z, z)
            Soft.draw(c, -s * 0.3f, -s * 0.25f, s * 0.3f, s * 0.35f, s * 0.2f, C.NIGHT.alpha(0.5f * k))
            p.color = C.WHITE.alpha(k); p.shader = brass; c.drawCircle(0f, 0f, s / 2, p); p.shader = null; p.color = 0xFFC4161C.toInt().alpha(k); c.drawCircle(0f, 0f, s / 2 - 2 * u, p); p.color = C.PAPER.alpha(k); c.drawPath(star, p); c.restore()
        }
        if (n > 5 && !going) { p.color = C.INK; val w = p.measureText(number); c.drawText(number, if (rtl) 2 * u else width - w - 2 * u, y - (p.ascent() + p.descent()) / 2, p) }
        if (going) if (t < 0) postInvalidateDelayed(-t) else postInvalidateOnAnimation()
    }
}

/**
 * The players look over a velvet ledge that carries their names: the front row where no 3D cast sits. [jaws] are moved from outside by a film's voices,
 * and whoever speaks comes into the light; without them everybody chats.
 */
class Balcony(ctx: Context, private val cast: List<Player>, val jaws: FloatArray? = null) : View(ctx) {
    private val u = ctx.dp(1).toFloat(); private val p = Paint(Paint.ANTI_ALIAS_FLAG); private val moves = ctx.moves(); private var cloth: Shader? = null; private var brass: Shader? = null
    private val words = android.text.TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Fonts.bold(ctx); textSize = 14 * resources.displayMetrics.scaledDensity; color = C.INK }
    private val ledge = maxOf(30 * u, words.textSize * 2f); private val spoke = LongArray(cast.size); private val up = FloatArray(cast.size) { 1f }
    /** Something flew at the screen above, [x] 0..1 from the left: whoever sits there starts up. */
    fun startle(x: Float) { if (up.isNotEmpty() && moves) (x * up.size).toInt().coerceIn(0, up.size - 1).let { up[if (layoutDirection == LAYOUT_DIRECTION_RTL) up.size - 1 - it else it] = 1.25f } }
    init { contentDescription = cast.joinToString { it.name }; importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES }
    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        cloth = LinearGradient(0f, h - ledge, 0f, h.toFloat(), C.TOMATO, 0xFF5A0C1C.toInt(), Shader.TileMode.CLAMP); brass = LinearGradient(0f, h - ledge - 2 * u, 0f, h - ledge + 3 * u, BRASS, null, Shader.TileMode.CLAMP)
    }
    override fun onDraw(c: Canvas) {
        if (cast.isEmpty()) return
        val w = width.toFloat(); val h = height.toFloat(); val each = w / cast.size; val s = minOf(each * 1.18f, 190 * u, h - ledge); val top = h - ledge; val now = SystemClock.uptimeMillis(); val rtl = layoutDirection == LAYOUT_DIRECTION_RTL
        jaws?.forEachIndexed { i, j -> if (j > 0.05f) spoke[i] = now }
        val busy = jaws != null && spoke.any { now - it < 350 }
        for (i in cast.indices) {
            val who = cast[i]; val x = (i + 0.5f) * each; val at = if (rtl) w - x else x; val talks = busy && now - spoke[i] < 350; val t = if (moves) now / 1000f + who.kind * 0.7f else who.kind * 0.7f + 0.35f
            up[i] += ((if (talks) 1.08f else 1f) - up[i]) * if (moves) 0.2f else 1f; val z = s * up[i]
            if (talks) Soft.spot(c, at, top - s * 0.5f, s * 0.75f, 0xFFFFC94A.toInt())
            Soft.draw(c, at - s * 0.3f, top - 6 * u, at + s * 0.3f, top + 4 * u, s * 0.1f, C.NIGHT.alpha(0.7f))
            Puppet.draw(c, at - z / 2, top - z * 0.93f, z, who.color, who.kind, jaws?.get(i) ?: babble(t), if (jaws == null) sin(t * 0.9f) else 0f, t % 3.7f < 0.13f, if (busy && !talks) SHADE else null)
        }
        p.color = C.WHITE; p.shader = cloth; c.drawRect(0f, top, w, h, p); p.shader = null
        // Folds, then the rail
        for (i in 0..(w / (22 * u)).toInt()) { p.color = 0x2E1A0410; c.drawRect(i * 22 * u, top, i * 22 * u + 7 * u, h, p) }
        p.color = C.WHITE; p.shader = brass; c.drawRect(0f, top - 2 * u, w, top + 3 * u, p); p.shader = null
        words.textAlign = Paint.Align.CENTER; val high = words.textSize * 1.45f; val y = (top + 3 * u + h) / 2
        for (i in cast.indices) {
            val x = (i + 0.5f) * each; val at = if (rtl) w - x else x; val name = android.text.TextUtils.ellipsize(cast[i].name, words, each - 18 * u, android.text.TextUtils.TruncateAt.END).toString(); val half = words.measureText(name) / 2 + 7 * u
            p.color = cast[i].color; c.drawRoundRect(at - half, y - high / 2, at + half, y + high / 2, 5 * u, 5 * u, p); c.drawText(name, at, y - (words.ascent() + words.descent()) / 2, words)
        }
        if (jaws == null && moves) postInvalidateOnAnimation()
    }
    private companion object { val SHADE = LightingColorFilter(0xFFBFBFBF.toInt(), 0) }
}

/** The prize beside a winner's face, small. */
object Trophy : Drawn() { override fun draw(c: Canvas) { val s = bounds.width() * 0.46f; Puppet.prize(c, 0, bounds.right - s * 0.42f, bounds.bottom - s * 0.5f, s) } }

/**
 * The prize giving for phones without 3D. While it is [dark] one lamp looks for the winner among [all], and nobody can tell who that is, see FinalScreen. Then three wooden steps with
 * their winners, [ranked] best first: step 1..3 and who stands on it; or, when a place is shared by too many, the winners alone.
 */
class Podium(ctx: Context, private val all: List<Player>, private val ranked: List<Pair<Int, Player>>, dark: Boolean = false) : View(ctx) {
    var dark = dark; set(v) { if (field != v) { field = v; from = SystemClock.uptimeMillis(); invalidate() } }
    private val p = Paint(Paint.ANTI_ALIAS_FLAG); private val u = ctx.dp(1).toFloat(); private val moves = ctx.moves(); private var from = SystemClock.uptimeMillis()
    private val words = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Fonts.display(ctx); textAlign = Paint.Align.CENTER; color = 0xFF5A2A12.toInt() }
    private val side = Path(); private var wood: Shader? = null; private var glow: Shader? = null; private val ray = Path(); private var light: Shader? = null
    /** Second, first, third from left to right, as on any podium. */
    private val order = listOf(1, 0, 2).filter { it < ranked.size }; private val stairs = ranked.size <= 3; private val stars = ranked.filter { it.first == 1 }.map { it.second }
    /** Where the lamp stops, never twice in a row at the same puppet; below 0 beside the stage. */
    private val stops = IntArray((FinalScreen.HUNT / HALT).toInt()).also { l -> for (i in l.indices) l[i] = if (all.size == 1) i % 2 - 1 else if (i == 0) all.indices.random() else (l[i - 1] + (1 until all.size).random()) % all.size }
    private var x = 0f; private var y = 0f; private var s = 0f
    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }
    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        wood = LinearGradient(0f, h * 0.5f, 0f, h.toFloat(), 0xFFF2B661.toInt(), 0xFF9A5526.toInt(), Shader.TileMode.CLAMP)
        glow = RadialGradient(w / 2f, h * 0.35f, maxOf(1f, h * 0.6f), 0x88FFE7A6.toInt(), 0x00FFE7A6, Shader.TileMode.CLAMP)
        light = LinearGradient(0f, -h * 1.2f, 0f, 0f, 0x10FFE7A6, 0xAAFFE7A6.toInt(), Shader.TileMode.CLAMP)
    }
    /** Puts [x], [y] (its feet) and [s] where number [i] of [n] stands, in one row or two, with [head] times its size free above it. */
    private fun place(i: Int, n: Int, head: Float) {
        val rows = if (n > 4) 2 else 1; val per = (n + rows - 1) / rows; val r = i / per; val here = minOf(per, n - r * per); s = minOf(width / per.toFloat(), (height - 14 * u) / rows / (1 + head), 190 * u)
        x = width / 2f + (i % per - (here - 1) / 2f) * s * (if (layoutDirection == LAYOUT_DIRECTION_RTL) -1 else 1); y = height - 10 * u - (rows - 1 - r) * s * (1 + head)
    }
    private fun ground(c: Canvas) = Soft.draw(c, x - s * 0.26f, y - 3 * u, x + s * 0.26f, y + 2 * u, s * 0.12f, 0xFF120418.toInt().alpha(0.7f))
    override fun onDraw(c: Canvas) {
        val t = if (moves) (SystemClock.uptimeMillis() - from) / 1000f else 9f
        if (dark) hunt(c, t - FinalScreen.OPEN / 1000f) else {
            p.color = C.WHITE; p.shader = glow; c.drawRect(0f, 0f, width.toFloat(), height.toFloat(), p); p.shader = null
            if (stairs) steps(c, t) else for (i in stars.indices) { place(i, stars.size, 0.45f); ground(c); star(c, stars[i], t + i * 0.09f) }
            roses(c, t)
        }
        if (moves) postInvalidateOnAnimation()
    }
    private fun hunt(c: Canvas, t: Float) {
        val on = t >= 0 && t < FinalScreen.HUNT / 1000f; val k = (t * 1000 / HALT).toInt().coerceIn(0, stops.size - 1); val n = all.size; var lx = 0f; var ly = 0f; var ls = 0f
        if (on) { val a = stops[k]; val b = if (k == 0) -1 else stops[k - 1]; fun at(i: Int) { place(maxOf(i, 0), n, 0f); if (i < 0) x = width * 1.4f }
            // It rushes over, a little too far and back
            val q = 1 - ((t * 1000 % HALT) / 230f).coerceAtMost(1f); val e = q * q * cos(q * 4.2f); at(b); val bx = x; val by = y; at(a); lx = x + (bx - x) * e; ly = y + (by - y) * e; ls = s
            c.save(); c.translate(lx, ly); ray.rewind(); ray.moveTo(-ls * 0.06f, -height * 1.2f); ray.lineTo(ls * 0.06f, -height * 1.2f); ray.lineTo(ls * 0.55f, 0f); ray.lineTo(-ls * 0.55f, 0f); ray.close(); p.color = C.WHITE; p.shader = light; c.drawPath(ray, p); p.shader = null
            p.color = 0xCCFFE7A6.toInt(); c.drawOval(-ls * 0.55f, -ls * 0.09f, ls * 0.55f, ls * 0.09f, p); c.restore() }
        for (i in 0 until n) { place(i, n, 0f); val who = all[i]; val here = on && abs(x - lx) < s * 0.4f && abs(y - ly) < s * 0.4f; val shake = if (here) 0f else sin(t * 47 + i) * 0.7f * u; if (here) ground(c)
            Puppet.draw(c, x - s / 2 + shake, y - s * 0.98f, s, who.color, who.kind, if (here) 0.6f + 0.3f * sin(t * 9) else 0.15f, if (here) 0f else sin(t * 3.7f + i), !here && (t + i * 0.7f) % 2.3f < 0.12f, if (here) null else GLOOM) }
    }
    private fun steps(c: Canvas, t: Float) {
        val h = height.toFloat(); val each = minOf(width / 3f, h * 0.52f); val left = (width - each * order.size) / 2
        for (i in order.indices) {
            val (step, who) = ranked[order[i]]; x = left + each * (i + 0.5f); val w = each * 0.94f
            val up = (t / 0.4f).coerceIn(0f, 1f).let { 1 - (1 - it).pow(3) + 0.12f * sin(it * 3.1416f) }; val high = h * (0.44f - 0.10f * step) * up; val top = h - high - 4 * u; val d = 9 * u
            Soft.draw(c, x - w / 2, h - 10 * u, x + w / 2, h - 4 * u, 9 * u, C.NIGHT.alpha(0.8f))
            p.color = C.WHITE; p.shader = wood; c.drawRect(x - w / 2, top, x + w / 2, h - 4 * u, p); p.shader = null
            side.rewind(); side.moveTo(x - w / 2, top); side.lineTo(x - w / 2 + d, top - d); side.lineTo(x + w / 2 - d, top - d); side.lineTo(x + w / 2, top); side.close(); p.color = 0xFFFFDC9A.toInt(); c.drawPath(side, p)
            p.color = BRASS[1]; c.drawRect(x - w / 2, top, x + w / 2, top + 3 * u, p); p.color = 0x33401408; c.drawRect(x - w / 2, h - 12 * u, x + w / 2, h - 4 * u, p)
            words.textSize = minOf(high * 0.62f, each * 0.5f); if (up > 0.3f) c.drawText(PLACES[step - 1], x, top + high / 2 - (words.ascent() + words.descent()) / 2, words)
            s = each * (if (step == 1) 0.98f else 0.78f); y = top; ground(c); if (step == 1) star(c, who, t) else Puppet.draw(c, x - s / 2, y - s * 0.98f, s, who.color, who.kind, 0.15f, 0f, t % 3.1f < 0.12f)
        }
    }
    /** A winner at [x], [y] with the prize on its head, or on the prize's way there. */
    private fun star(c: Canvas, who: Player, t: Float) {
        val got = t > FALL; val joy = if (got && moves) abs(sin(t * 4.2f)) * s * 0.05f else 0f; val k = s * 0.62f; val on = maxOf(k * 0.44f, y - s * 0.90f - k * 0.40f - joy); val fly = (1 - t / FALL).coerceAtLeast(0f)
        Puppet.draw(c, x - s / 2, y - s * 0.98f - joy, s, who.color, who.kind, if (got) abs(sin(t * 6f)) * 0.9f else 0.5f, 0f, got && t % 3.1f < 0.12f)
        c.save(); c.translate(x, on - fly * (2 - fly) * height * 1.1f); c.rotate(fly * 420 + if (moves && got) 7 * sin(t * 4.2f + 1) else 0f, 0f, k * 0.4f); Puppet.prize(c, if (sin(t * 11f) > 0.2f) 1 else 0, 0f, 0f, k); c.restore()
    }
    private fun roses(c: Canvas, t: Float) { for (i in 0 until 7) { val a = ((t - 1.1f - i * 0.21f) / 0.9f).coerceIn(0f, 1f); if (a == 0f) continue
        val e = if (i % 2 == 0) -1f else 1f; val to = width / 2f + e * width * (0.08f + 0.40f * (i * 0.37f % 1f)); c.save(); c.translate(to + (1 - a) * e * width * 0.4f, height - 12 * u - 4 * a * (1 - a) * height * 0.55f); c.rotate(e * (20 * (i % 3) + (1 - a) * 500)); Puppet.prize(c, 2, 0f, 0f, 46 * u); c.restore() } }
    private val PLACES = Array(3) { "%d".format(T.locale, it + 1) }
    private companion object { const val FALL = FinalScreen.CATCH / 1000f; const val HALT = 1000 * com.flapjaw.game.stage.Engine.HALT; val GLOOM = LightingColorFilter(0xFF42345E.toInt(), 0) }
}
