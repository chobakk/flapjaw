package com.flapjaw.game.ui

import android.content.Context
import android.graphics.*
import android.os.SystemClock
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import com.flapjaw.game.T
import com.flapjaw.game.audio.Sfx
import com.flapjaw.game.audio.Timing
import com.flapjaw.game.stage.Burst
import kotlin.math.*

/** What the game says to a take's timing. It teases the clock, never the voice; [before] is what there was to beat. */
fun remark(t: Timing, before: Int): String = when {
    before in 0 until t.score -> T("timing.beat", T.count(t.score - before))
    t.score in 25..74 && t.late > 160 -> T("timing.late")
    t.score in 25..74 && t.late < -160 -> T("timing.early")
    // Always the same for the same take, also when the page is made again
    else -> T("timing.${if (t.score >= 85) "top" else if (t.score >= 65) "good" else if (t.score >= 35) "mid" else "low"}.${abs(t.score * 7 + t.late) % 3}")
}

/** The needle swings to the number, then the remark pops up beside it, over the page's [status]. [fresh]: this is the first time. */
fun Screen.verdict(t: Timing, before: Int, status: TextView, fresh: Boolean, landed: () -> Unit): View {
    val says = title(remark(t, before), if (tall) 27 else 22); val swing = fresh && act.moves()
    val dial = Dial(act, t.score, before, swing).size(if (tall) 132 else 110, if (tall) 86 else 72).apply { contentDescription = T("timing.is", T.count(t.score)) }
    status.textSize = if (tall) 16f else 14f; val row = row(dial, column(says, status, pad = 0, gap = 2).stretch(), gap = 14)
    if (fresh) {
        if (swing) { says.alpha = 0f; says.scaleX = 0.7f; says.scaleY = 0.7f }
        row.postDelayed({ if (row.isAttachedToWindow) { landed(); row.buzz()
            if (t.score >= 85) act.world.burst(Burst.CONFETTI)
            Sfx.play(if (t.score >= 65) Sfx.Kind.STAMP else Sfx.Kind.SQUEAK)
            if (swing) says.animate().alpha(1f).scaleX(1f).scaleY(1f).setStartDelay(0).setDuration(300).setInterpolator(android.view.animation.OvershootInterpolator(2.4f)) } }, if (swing) Dial.SWING else 0L)
    }
    return row
}

/** On the card of whoever sat best on the lines. */
fun Screen.medal(score: Int): View = LinearLayout(act).apply { setPadding(0, act.dp(4), 0, 0); addView(tag(T("results.timing", T.count(score)), C.LIME, 14)) }

/** An old brass instrument: the needle goes from the quiet side to the golden one, in reading direction. A red dot marks the best take so far. */
class Dial(ctx: Context, private val score: Int, private val before: Int, swing: Boolean) : View(ctx) {
    companion object { const val SWING = 900L }
    private val u = ctx.dp(1).toFloat(); private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }; private val start = if (swing) SystemClock.uptimeMillis() else -1L
    private val words = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Fonts.display(ctx); textAlign = Paint.Align.CENTER; color = C.INK }; private val name = T("timing.name")
    private var brass: Shader? = null; private var face: Shader? = null; private val body = Path(); private val inner = Path(); private val box = RectF()
    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        fun shape(path: Path, by: Float) { path.reset(); val r = minOf(w / 2f, h - 8 * u) - by; val y = h - 6 * u - 14 * u; path.addArc(w / 2f - r, y - r + 14 * u, w / 2f + r, y + r + 14 * u, 180f, 180f); path.close() }
        shape(body, 0f); shape(inner, 4 * u)
        brass = LinearGradient(0f, 0f, w * 0.2f, h.toFloat(), BRASS, null, Shader.TileMode.CLAMP); face = LinearGradient(0f, 0f, 0f, h.toFloat(), 0xFFFFFBF0.toInt(), 0xFFFBE0B4.toInt(), Shader.TileMode.CLAMP)
    }

    override fun onDraw(c: Canvas) {
        val x = width / 2f; val y = height - 6 * u; val r = minOf(x, height - 8 * u); val rtl = layoutDirection == LAYOUT_DIRECTION_RTL
        val t = if (start < 0) 1f else (SystemClock.uptimeMillis() - start) / SWING.toFloat()
        // Swings a little too far and comes back
        val k = if (start < 0) 1f else 1 - exp(-6.5f * t) * cos(9.5f * t); val now = (score * k).coerceIn(0f, 104f)
        fun turn(v: Float) = (if (rtl) 165f - v * 1.5f else 15f + v * 1.5f) * PI.toFloat() / 180
        fun px(v: Float, d: Float) = x - cos(turn(v)) * d
        fun py(v: Float, d: Float) = y - sin(turn(v)) * d
        Soft.draw(c, x - r * 0.8f, y - r * 0.6f, x + r * 0.8f, y + 2 * u, 12 * u, C.NIGHT.alpha(0.8f))
        p.style = Paint.Style.FILL; p.color = C.WHITE; p.shader = brass; c.drawPath(body, p); p.shader = face; c.drawPath(inner, p); p.shader = null
        // The scale: four stretches, and nothing red about the first
        p.style = Paint.Style.STROKE; p.strokeWidth = 8 * u; p.strokeCap = Paint.Cap.BUTT; val m = r - 12 * u; box.set(x - m, y - m, x + m, y + m)
        for ((a, b, color) in listOf(Triple(0f, 34f, C.LILAC), Triple(35f, 64f, C.SKY), Triple(65f, 84f, C.LIME), Triple(85f, 100f, C.MUSTARD))) { p.color = dim(color, 0.12f); val from = if (rtl) b else a; c.drawArc(box, 180 + turn(from) * 180 / PI.toFloat(), (b - a) * 1.5f, false, p) }
        p.strokeCap = Paint.Cap.ROUND
        if (before in 0..100) { p.style = Paint.Style.FILL; p.color = C.TOMATO; c.drawCircle(px(before.toFloat(), m), py(before.toFloat(), m), 4 * u, p); p.color = C.PAPER; c.drawCircle(px(before.toFloat(), m), py(before.toFloat(), m), 1.6f * u, p) }
        p.style = Paint.Style.STROKE; p.color = C.INK; p.strokeWidth = 3 * u; c.drawLine(px(now, r * 0.67f), py(now, r * 0.67f), px(now, m + u), py(now, m + u), p)
        words.textSize = r * 0.19f; c.drawText(name, x, y - r * 0.45f, words); words.textSize = r * 0.42f; c.drawText(T.count(now.roundToInt().coerceAtMost(100)), x, y - 4 * u, words)
        if (start >= 0 && t < 1.6f) postInvalidateOnAnimation()
    }
}
