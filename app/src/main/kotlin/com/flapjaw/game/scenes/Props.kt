package com.flapjaw.game.scenes

import com.flapjaw.game.ui.C
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

// Things that turn up in more than one film

internal fun Pen.cloud(x: Float, y: Float, s: Float, color: Int = C.WHITE, w: Float = 6f) = at(x, y, 0f, s) { blob(color, w, -80f, 20f, -66f, -14f, -30f, -18f, 0f, -42f, 34f, -18f, 70f, -14f, 82f, 20f, 0f, 26f) }
/** A bead of sweat, a tear, a splash. */
internal fun Pen.bead(x: Float, y: Float, s: Float = 1f) = at(x, y, 0f, s) { blob(C.SKY, 3f, 0f, -13f, 7f, 3f, 0f, 11f, -7f, 3f); ball(-2.5f, 3f, 1.8f, 3f, C.WHITE, 0f) }
internal fun Pen.heart(x: Float, y: Float, s: Float, color: Int = C.TOMATO, deg: Float = 0f) = at(x, y, deg, s) { blob(color, 5f, 0f, 24f, -26f, -4f, -15f, -24f, 0f, -12f, 15f, -24f, 26f, -4f); ball(-13f, -10f, 4f, 5f, 0x99FFFFFF.toInt(), 0f) }
/** [points] tips, every other corner at [dent] of the radius. */
internal fun Pen.star(color: Int, w: Float, r: Float, points: Int = 5, dent: Float = 0.45f) = shape(color, w) {
    for (i in 0 until points * 2) { val a = i * PI.toFloat() / points - 1.5708f; val q = if (i % 2 == 0) r else r * dent; if (i == 0) moveTo(cos(a) * q, sin(a) * q) else lineTo(cos(a) * q, sin(a) * q) }; close()
}
/** Paper flower with five petals. */
internal fun Pen.flower(x: Float, y: Float, s: Float, color: Int) = at(x, y, 0f, s) { for (i in 0..4) { turn(72f); ball(0f, -9f, 6f, 8f, color, 3f) }; ball(0f, 0f, 5.5f, 5.5f, C.MUSTARD, 3f) }
/** Smoke, dust and steam: balls of light card that grow, drift and thin out. u is their age, 0..1. */
internal fun Pen.puffs(x: Float, y: Float, u: Float, r: Float, color: Int = C.WHITE, count: Int = 5, spread: Float = 1f, seed: Int = 0) {
    if (u <= 0f || u >= 1f) return
    for (i in 0 until count) { val a = (i + 0.5f) / count * PI.toFloat(); val d = r * spread * (0.5f + 2.2f * (1 - (1 - u) * (1 - u))) * (0.7f + 0.6f * rnd(i + seed))
        puff(x + cos(a) * d, y - sin(a) * d * 0.55f - 20 * u, r * (0.6f + 1.1f * u), r * (0.5f + 0.9f * u), color, (1 - u) * 0.95f) }
}
/** Bits thrown out of a point: angle and speed of each come from its number. */
internal fun Pen.sparks(x: Float, y: Float, u: Float, reach: Float, color: Int, count: Int = 12, w: Float = 5f, seed: Int = 0) {
    if (u <= 0f || u >= 1f) return
    for (i in 0 until count) { val a = (i + 0.7f * rnd(i + seed)) / count * 2 * PI.toFloat(); val d = reach * (1 - (1 - u) * (1 - u)) * (0.55f + 0.6f * rnd(i + seed + 40)); val k = reach * 0.16f * (1 - u)
        line(x + cos(a) * d, y + sin(a) * d + 90 * u * u, x + cos(a) * (d + k), y + sin(a) * (d + k) + 90 * u * u, w * (1 - u) + 1f, color) }
}
/** Rows of paper waves. The crests of a row all lean with [drift], in wave lengths; [deep] is how far down it shows before a nearer row hides it. */
internal fun Pen.sea(y: Float, drift: Float, color: Int, l: Float = -300f, w: Float = 7f, deep: Float = 600f) {
    val o = ((drift % 1f) + 1f) % 1f * 100 + l
    shape(color, w) { moveTo(o, y + deep); lineTo(o, y); for (i in 0..13) quadTo(o + i * 100 + 50, y + 34, o + i * 100 + 100, y); lineTo(o + 1400, y + deep); close() }
    path.rewind(); path.moveTo(o, y + 20); for (i in 0..13) path.quadTo(o + i * 100 + 50, y + 54, o + i * 100 + 100, y + 20)
    stroke(0x2EFFFFFF, 5f); c.drawPath(path, p)
    if (w < 8f) return
    path.rewind(); path.moveTo(o - 50, y + 62); for (i in 0..13) path.quadTo(o + i * 100, y + 92, o + i * 100 + 50, y + 62)
    stroke(0x1EFFFFFF, 5f); c.drawPath(path, p)
}
/** The path a light lays over water, below ([x], [y]). */
internal fun Pen.glitter(x: Float, y: Float, t: Float, color: Int, a: Float, rows: Int = 9) {
    if (a <= 0.01f) return
    for (i in 0 until rows) { val k = (0.35f + 0.65f * abs(wave(t, 0.35f + 0.1f * rnd(i), rnd(i + 3)))) * (26 + i * 9); val u = x + 14 * wave(t, 0.3f, i * 0.21f); line(u - k, y + i * 15, u + k, y + i * 15, 4.5f, color.fade(a * (1 - i * 0.07f))) }
}
/** A candle flame standing on (x, y), with its light. */
internal fun Pen.flame(x: Float, y: Float, s: Float, t: Float, seed: Int = 0, lean: Float = 0f) {
    val w = 3 * wave(t, 2.6f, rnd(seed)) + 2 * wave(t, 6.1f, rnd(seed + 4)) + lean; val h = 1 + 0.12f * wave(t, 5f, rnd(seed + 8))
    at(x, y, 0f, s) { glow(0f, -14f, 46f, 0xFFFF8A2B.toInt(), 0.6f); shining = true
        blob(0xFFFF8A2B.toInt(), 0f, w, -32f * h, 9f + w * 0.3f, -12f, 0f, 1f, -9f + w * 0.3f, -12f); blob(0xFFFFE680.toInt(), 0f, w * 0.6f, -21f * h, 5f, -8f, 0f, 0f, -5f, -8f); shining = false }
}
/** Velvet: upright folds from l to r inside [outline], lit from one side. For flats. */
internal inline fun Pen.velvet(l: Float, t: Float, r: Float, b: Float, folds: Int, hi: Int, mid: Int, lo: Int, outline: android.graphics.Path.() -> Unit) {
    val q = IntArray(folds * 4 + 1) { when (it % 4) { 0 -> lo; 1 -> mid; 2 -> hi; else -> mid } }
    tint(l, 0f, r, 24f, *q); shape(mid, 8f, outline); plain(); push(); c.clipPath(path); fog(b + 40, t + (b - t) * 0.45f, 0xFF1A0620.toInt(), 0.55f, l - 200, r + 200); fog(t - 30, t + 130, 0xFF1A0620.toInt(), 0.5f, l - 200, r + 200); pop()
}
