package com.flapjaw.game.ui

import android.graphics.*
import com.flapjaw.game.T
import kotlin.math.cos
import kotlin.math.sin

/**
 * The game's signs: chunky shapes on a grid of 24, with a thin light edge below like letters pressed into enamel.
 * [box] is their size in dp, [lift] moves them off the middle to where the face of a [Ticket] is.
 */
class Glyph(private val kind: Int, private val color: Int, private val u: Float, private val box: Float = 24f, private val lift: Float = 1.5f) : Drawn() {
    companion object {
        const val PLAY = 0; const val PAUSE = 1; const val UNDO = 2; const val REDO = 3; const val MIC = 4; const val CAMERA = 5; const val DOOR = 6; const val KEY = 7; const val REEL = 8; const val QUESTION = 9
        const val GEAR = 10; const val SAVE = 11; const val FULL = 12; const val SPARK = 13; const val BALLOT = 14; const val BACK = 15; const val UP = 16; const val DOWN = 17; const val CLOSE = 18; const val PLUS = 19; const val MINUS = 20; const val LINK = 21; const val STAR = 22; const val NOTE = 23; const val HUSH = 24; const val BIN = 25; const val PEN = 26; const val NEAR = 27; const val FAR = 28
        /** [n]-pointed, around [x], [y]. */
        fun star(x: Float, y: Float, r: Float, n: Int = 5, deep: Float = 0.48f) = Path().apply {
            for (i in 0 until 2 * n) { val a = Math.PI * i / n - Math.PI / 2; val d = if (i % 2 == 0) r else r * deep; val px = x + d * cos(a).toFloat(); val py = y + d * sin(a).toFloat(); if (i == 0) moveTo(px, py) else lineTo(px, py) }; close() }
    }
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
    /** Filled, and drawn with a pen as wide as given. */
    private val solid = Path().apply { fillType = Path.FillType.EVEN_ODD }; private val lines = Path(); private var pen = 3f
    init { shape() }
    override fun getIntrinsicWidth() = (box * u).toInt()
    override fun getIntrinsicHeight() = (box * u).toInt()
    override fun isStateful() = true
    override fun onStateChange(s: IntArray): Boolean { invalidateSelf(); return true }

    private fun Path.poly(vararg v: Float) { moveTo(v[0], v[1]); for (i in 2 until v.size step 2) lineTo(v[i], v[i + 1]); close() }
    private fun Path.stroke(vararg v: Float) { moveTo(v[0], v[1]); for (i in 2 until v.size step 2) lineTo(v[i], v[i + 1]) }
    private fun Path.dot(x: Float, y: Float, r: Float) = addCircle(x, y, r, Path.Direction.CW)
    private fun Path.slab(l: Float, t: Float, r: Float, b: Float, c: Float) = addRoundRect(l, t, r, b, c, c, Path.Direction.CW)

    private fun shape() { when (kind) {
        PLAY -> { solid.poly(6f, 3.5f, 20.5f, 12f, 6f, 20.5f) }
        PAUSE -> { solid.slab(4f, 3f, 10f, 21f, 1.5f); solid.slab(14f, 3f, 20f, 21f, 1.5f) }
        UNDO, REDO -> { pen = 3.4f; lines.addArc(4.5f, 5f, 20.5f, 20.5f, -120f, 235f); solid.poly(0.5f, 7.5f, 10f, 1f, 10.5f, 12f) }
        MIC -> { pen = 2.4f; solid.slab(7.8f, 0.8f, 16.2f, 14.6f, 4.2f); lines.addArc(4.2f, 3.6f, 19.8f, 18.4f, 8f, 164f); lines.stroke(12f, 18.6f, 12f, 22f); lines.stroke(7.8f, 22.4f, 16.2f, 22.4f) }
        CAMERA -> { solid.slab(1f, 9f, 16.4f, 21.5f, 2.4f); solid.poly(17.8f, 14f, 23.2f, 10f, 23.2f, 20.5f, 17.8f, 16.6f); solid.dot(5f, 5f, 3.2f); solid.dot(12.6f, 5f, 3.2f) }
        DOOR -> { pen = 2.4f; solid.moveTo(5f, 21f); solid.lineTo(5f, 8f); solid.arcTo(5f, 1f, 19f, 15f, 180f, 180f, false); solid.lineTo(19f, 21f); solid.close(); solid.dot(15.4f, 13f, 1.7f); lines.stroke(2.2f, 22.4f, 21.8f, 22.4f) }
        KEY -> { pen = 3.4f; solid.dot(7.4f, 7.4f, 6.6f); solid.dot(6.4f, 6.4f, 2.3f); lines.stroke(11.6f, 11.6f, 21.4f, 21.4f); lines.stroke(17f, 17f, 20.2f, 13.8f) }
        REEL -> { solid.dot(12f, 12f, 11f); solid.dot(12f, 12f, 1.5f); for (i in 0 until 5) { val a = Math.PI * 2 * i / 5 - Math.PI / 2; solid.dot(12 + 6.3f * cos(a).toFloat(), 12 + 6.3f * sin(a).toFloat(), 2.6f) } }
        QUESTION -> { pen = 4f; lines.addArc(5.5f, 2.5f, 18.5f, 14.5f, 185f, 235f); lines.lineTo(12f, 16f); solid.dot(12f, 21.8f, 2.4f) }
        GEAR -> { for (i in 0 until 32) { val r = if (i % 4 < 2) 11.4f else 8.6f; val a = Math.PI * 2 * (i + 0.5) / 32; val x = 12 + r * cos(a).toFloat(); val y = 12 + r * sin(a).toFloat(); if (i == 0) solid.moveTo(x, y) else solid.lineTo(x, y) }; solid.close(); solid.dot(12f, 12f, 3.7f) }
        SAVE -> { pen = 3.4f; lines.stroke(12f, 2.5f, 12f, 9f); solid.poly(5.2f, 8.5f, 18.8f, 8.5f, 12f, 16.4f); lines.stroke(2.8f, 15.5f, 2.8f, 21.5f, 21.2f, 21.5f, 21.2f, 15.5f) }
        FULL -> { pen = 3.4f; lines.stroke(2.5f, 9f, 2.5f, 3.5f, 9f, 3.5f); lines.stroke(15f, 3.5f, 21.5f, 3.5f, 21.5f, 9f); lines.stroke(21.5f, 15f, 21.5f, 20.5f, 15f, 20.5f); lines.stroke(9f, 20.5f, 2.5f, 20.5f, 2.5f, 15f) }
        SPARK -> { solid.addPath(star(10f, 13.5f, 10f, 4, 0.3f)); solid.addPath(star(20f, 4.5f, 4.4f, 4, 0.34f)) }
        BALLOT -> { pen = 1.4f; solid.slab(1.5f, 13f, 22.5f, 23f, 2f); solid.slab(6f, 14.6f, 18f, 16.4f, 0.9f); solid.slab(6.5f, 1f, 17.5f, 11.6f, 1.4f); solid.addPath(star(12f, 6.6f, 3.8f)) }
        BACK -> { pen = 5f; lines.stroke(12f, 12f, 21.5f, 12f); solid.poly(1.5f, 12f, 12.5f, 3f, 12.5f, 21f) }
        UP -> { pen = 4.5f; lines.stroke(12f, 21f, 12f, 4f); lines.stroke(4.5f, 11f, 12f, 3.5f, 19.5f, 11f) }
        DOWN -> { pen = 4.5f; lines.stroke(12f, 3f, 12f, 20f); lines.stroke(4.5f, 13f, 12f, 20.5f, 19.5f, 13f) }
        CLOSE -> { pen = 4.8f; lines.stroke(4.5f, 4.5f, 19.5f, 19.5f); lines.stroke(19.5f, 4.5f, 4.5f, 19.5f) }
        PLUS -> { pen = 4.8f; lines.stroke(12f, 3f, 12f, 21f); lines.stroke(3f, 12f, 21f, 12f) }
        MINUS -> { pen = 4.8f; lines.stroke(3f, 12f, 21f, 12f) }
        LINK -> { pen = 3f; val m = Matrix().apply { setRotate(-45f, 12f, 12f) }; lines.slab(-1.5f, 7.6f, 13.5f, 16.4f, 4.4f); lines.slab(10.5f, 7.6f, 25.5f, 16.4f, 4.4f); lines.transform(m) }
        STAR -> solid.addPath(star(12f, 12.8f, 11.5f))
        BIN -> { pen = 2.6f; lines.stroke(2.8f, 6f, 21.2f, 6f); lines.stroke(8.6f, 5.4f, 9.4f, 2.4f, 14.6f, 2.4f, 15.4f, 5.4f); solid.poly(4.4f, 8.8f, 19.6f, 8.8f, 18f, 22.6f, 6f, 22.6f); for (x in listOf(8.2f, 11.2f, 14.2f)) solid.slab(x, 11.4f, x + 1.6f, 20f, 0.8f) }
        PEN -> { solid.poly(1.6f, 22.4f, 3.2f, 15.6f, 8.4f, 20.8f); solid.poly(4.6f, 14.2f, 14.4f, 4.4f, 19.6f, 9.6f, 9.8f, 19.4f); solid.poly(15.8f, 3f, 18.2f, 0.8f, 23.2f, 5.8f, 21f, 8.2f) }
        NEAR, FAR -> { pen = 3f; lines.addCircle(10f, 10f, 8.4f, Path.Direction.CW); lines.stroke(16.6f, 16.6f, 22f, 22f); lines.stroke(6f, 10f, 14f, 10f); if (kind == NEAR) lines.stroke(10f, 6f, 10f, 14f) }
        NOTE, HUSH -> {
            solid.fillType = Path.FillType.WINDING; solid.poly(7.6f, 4.2f, 21.6f, 1.2f, 21.6f, 6f, 7.6f, 9f); solid.poly(7.6f, 6f, 10.2f, 6f, 10.2f, 19.4f, 7.6f, 19.4f); solid.poly(19f, 3f, 21.6f, 3f, 21.6f, 16.6f, 19f, 16.6f)
            solid.addOval(1.6f, 15.8f, 10.2f, 22.6f, Path.Direction.CW); solid.addOval(13f, 13f, 21.6f, 19.8f, Path.Direction.CW)
            if (kind == HUSH) { pen = 3f; lines.stroke(2f, 2f, 22f, 22f); solid.op(Path().apply { poly(-2.4f, 2.4f, 2.4f, -2.4f, 26.4f, 21.6f, 21.6f, 26.4f) }, Path.Op.DIFFERENCE) }
        }
    } }

    override fun draw(c: Canvas) {
        val k = box * u / 24; val off = state.isNotEmpty() && android.R.attr.state_enabled !in state; val dark = bright(color).not()
        c.save(); c.translate(bounds.exactCenterX() - lift * u, bounds.exactCenterY() - lift * u); c.scale(if (kind == REDO || T.rtl && (kind == BACK || kind == QUESTION)) -k else k, k); c.translate(-12f, -12f)
        fun put(color: Int) { p.color = color; p.style = Paint.Style.FILL; c.drawPath(solid, p); p.style = Paint.Style.STROKE; p.strokeWidth = pen; c.drawPath(lines, p) }
        // Light catches the lower edge of what is pressed in; on dark cloth it is the other way round
        if (!off) { c.translate(0f, u / k); put(if (dark) C.WHITE.alpha(0.5f) else C.NIGHT.alpha(0.55f)); c.translate(0f, -u / k) }
        put(if (off) 0xFFD9CFE8.toInt() else color); c.restore()
    }
}
