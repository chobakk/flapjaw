package com.flapjaw.game.ui

import android.content.Context
import android.graphics.*
import android.os.SystemClock
import android.util.SparseArray
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.ViewConfiguration
import com.flapjaw.game.model.Player
import com.flapjaw.game.model.Toss
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

/** The tomato, the rose and what becomes of them, each painted once into a bitmap: the only expensive part, so the many that fly cost little. */
private class Mess(u: Float, high: Int) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
    private fun paint(w: Int, h: Int, wide: Float, f: Canvas.() -> Unit) = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also { b -> Canvas(b).run { scale(w / wide, w / wide); f() }; b.setHasMipMap(true) }
    private fun ball(x: Float, y: Float, r: Float, vararg c: Int) = RadialGradient(x, y, r, c, null, Shader.TileMode.CLAMP)
    private fun Canvas.fill(path: Path, c: Int, s: Shader? = null) { p.style = Paint.Style.FILL; p.color = c; p.shader = s; drawPath(path, p); p.shader = null }
    private fun Canvas.oval(x: Float, y: Float, w: Float, h: Float, turn: Float, c: Int, s: Shader? = null) { save(); translate(x, y); rotate(turn); p.style = Paint.Style.FILL; p.color = c; p.shader = s; drawOval(-w, -h, w, h, p); p.shader = null; restore() }
    private fun Canvas.line(path: Path, w: Float, c: Int) { p.style = Paint.Style.STROKE; p.strokeWidth = w; p.color = c; drawPath(path, p) }

    val tomato = paint((92 * u).toInt(), (92 * u).toInt(), 100f) {
        val skin = Path().apply { moveTo(50f, 24f); cubicTo(66f, 12f, 95f, 24f, 95f, 55f); cubicTo(95f, 82f, 73f, 96f, 50f, 95f); cubicTo(27f, 96f, 5f, 82f, 5f, 55f); cubicTo(5f, 24f, 34f, 12f, 50f, 24f); close() }
        fill(skin, C.WHITE, ball(36f, 42f, 66f, 0xFFFF8A5C.toInt(), C.TOMATO, 0xFFD52A1C.toInt(), 0xFF8E1410.toInt()))
        line(Path().apply { moveTo(22f, 34f); quadTo(13f, 52f, 20f, 72f) }, 3f, 0x30FFD0A8); line(Path().apply { moveTo(80f, 38f); quadTo(86f, 58f, 76f, 78f) }, 3f, 0x26FF9A70)
        oval(30f, 42f, 11f, 6f, -38f, 0xC8FFFFFF.toInt()); oval(20f, 56f, 3f, 5f, 12f, 0x90FFFFFF.toInt())
        val star = Path().apply { for (i in 0 until 12) { val a = Math.PI * i / 6 - .3; val r = if (i % 2 == 0) 25f else 7f; val x = 50 + r * cos(a).toFloat(); val y = 25 + r * .52f * sin(a).toFloat(); if (i == 0) moveTo(x, y) else lineTo(x, y) }; close() }
        save(); translate(0f, 3f); fill(star, 0x70500808); restore(); fill(star, C.WHITE, LinearGradient(0f, 12f, 0f, 40f, 0xFF8FD04A.toInt(), 0xFF2F7D2B.toInt(), Shader.TileMode.CLAMP))
        line(Path().apply { moveTo(50f, 24f); quadTo(50f, 13f, 58f, 7f) }, 7f, 0xFF2F7D2B.toInt()); line(Path().apply { moveTo(49f, 22f); quadTo(49f, 13f, 57f, 7f) }, 2.5f, 0xFF8FD04A.toInt())
    }
    /** Upright; its middle is the middle of the bitmap. */
    val rose = paint((80 * u).toInt(), (136 * u).toInt(), 100f) {
        val stem = Path().apply { moveTo(50f, 50f); cubicTo(46f, 90f, 58f, 120f, 50f, 164f) }
        line(stem, 8f, 0xFF1F5C24.toInt()); save(); translate(-1.4f, 0f); line(stem, 3f, 0xFF63AE43.toInt()); restore()
        for (s in intArrayOf(-1, 1)) { save(); translate(if (s < 0) 50f else 53f, if (s < 0) 116f else 98f); scale(s.toFloat(), 1f)
            val leaf = Path().apply { moveTo(0f, 0f); cubicTo(10f, -24f, 32f, -26f, 44f, -20f); cubicTo(40f, -4f, 20f, 8f, 0f, 0f); close() }
            fill(leaf, C.WHITE, LinearGradient(0f, -24f, 0f, 6f, 0xFF7CC64A.toInt(), 0xFF256B2A.toInt(), Shader.TileMode.CLAMP)); line(Path().apply { moveTo(2f, -1f); quadTo(18f, -14f, 40f, -19f) }, 1.8f, 0x90D8F5A0.toInt()); restore() }
        for (i in 0..3) oval(50f + (i - 1.5f) * 13, 62f, 5f, 14f, (1.5f - i) * 26, 0xFF3C8C33.toInt())
        // Petals from the outside in, each with its lit edge
        fun petal(x: Float, y: Float, w: Float, h: Float, turn: Float, light: Int, deep: Int) { oval(x, y + 1.5f, w, h, turn, 0x60500020); oval(x, y, w, h, turn, light); oval(x, y + 2.4f, w - 1.6f, h - 2.2f, turn, C.WHITE, LinearGradient(0f, -h, 0f, h, mix(light, deep, .35f), deep, Shader.TileMode.CLAMP)) }
        val pale = 0xFFFFA9C4.toInt(); val pink = 0xFFF2447E.toInt(); val dark = 0xFFB3124C.toInt()
        for (i in 0..4) { val a = i * 1.2566f - 1.57f; petal(50 + 17 * cos(a), 37 + 14 * sin(a), 19f, 17f, a * 57.3f + 90, pale, pink) }
        for (i in 0..3) { val a = i * 1.5708f - .9f; petal(50 + 10 * cos(a), 35 + 8 * sin(a), 14f, 13f, a * 57.3f + 90, 0xFFFF86AC.toInt(), 0xFFDD2A66.toInt()) }
        petal(50f, 33f, 12f, 11f, 0f, 0xFFFF7BA5.toInt(), dark); line(Path().apply { moveTo(42f, 32f); cubicTo(42f, 23f, 58f, 23f, 58f, 33f); cubicTo(58f, 41f, 46f, 41f, 46f, 34f); cubicTo(46f, 29f, 54f, 29f, 53f, 34f) }, 2.2f, 0xFF7E0A34.toInt())
    }
    val petal = paint((18 * u).toInt(), (18 * u).toInt(), 20f) { fill(Path().apply { moveTo(10f, 19f); cubicTo(-3f, 10f, 2f, 0f, 9f, 3f); cubicTo(18f, -1f, 23f, 10f, 10f, 19f); close() }, C.WHITE, ball(9f, 6f, 15f, 0xFFFFC2D6.toInt(), 0xFFF2447E.toInt(), 0xFFB3124C.toInt())) }

    val splats = Array(3) { n -> val size = (high * .36f).toInt().coerceIn(24, 480); paint(size, size, 200f) {
        val r = Random(n * 7 + 3); val arms = 9 + n; val x = FloatArray(arms * 2); val y = FloatArray(arms * 2)
        // A few long tongues among short ones, and none of them where a flower would have it
        for (i in x.indices) { val a = (i + r.nextFloat() * .9f) * Math.PI / arms; val d = if (i % 2 == 0) 40 + 16 * r.nextFloat() else if (r.nextInt(3) == 0) 104f else 56 + 20 * r.nextFloat(); x[i] = 100 + d * cos(a).toFloat(); y[i] = 100 + d * sin(a).toFloat() }
        val body = Path().apply { val m = x.size; moveTo((x[m - 1] + x[0]) / 2, (y[m - 1] + y[0]) / 2); for (i in 0 until m) { val k = (i + 1) % m; quadTo(x[i], y[i], (x[i] + x[k]) / 2, (y[i] + y[k]) / 2) }; close()
            for (i in 0..8) { val a = r.nextFloat() * 6.28f; val d = 80 + 14 * r.nextFloat(); addCircle(100 + d * cos(a), 100 + d * sin(a), 1.6f + 3.4f * r.nextFloat(), Path.Direction.CW) } }
        save(); translate(0f, 4f); fill(body, 0x60200004); restore(); fill(body, 0xFF9C1710.toInt())
        save(); scale(.95f, .94f, 100f, 96f); fill(body, C.WHITE, ball(92f, 84f, 84f, 0xFFFF6A41.toInt(), 0xFFEE3B25.toInt(), 0xFFC4241A.toInt())); restore()
        // Skin that burst, wet pulp and the seeds in it
        save(); translate(100f, 100f); rotate(40f * n); for (i in 0..6) { val a = i * .9f + r.nextFloat(); val d = 6 + 27 * r.nextFloat(); val w = 7 + 11 * r.nextFloat(); val turn = 180 * r.nextFloat(); oval(d * cos(a), d * sin(a) + 2, w, w * .6f, turn, 0x60901008); oval(d * cos(a), d * sin(a), w, w * .6f, turn, 0xB0FF8A52.toInt()); oval(d * cos(a) - 1.5f, d * sin(a) - 1.5f, w * .6f, w * .3f, turn, 0x70FFD9A0) }
        for (i in 0..15) { val a = i * .449f + .4f * r.nextFloat(); val d = 8 + 38 * r.nextFloat(); oval(d * cos(a), d * sin(a) + 1, 3.1f, 1.9f, a * 57.3f, 0x80701008.toInt()); oval(d * cos(a), d * sin(a), 2.9f, 1.7f, a * 57.3f, 0xFFFFE3A0.toInt()) }; restore()
        oval(78f, 68f, 13f, 4.5f, -32f, 0xB0FFFFFF.toInt()); oval(96f, 58f, 4f, 2.4f, -10f, 0x90FFFFFF.toInt()); oval(126f, 124f, 9f, 2.6f, -36f, 0x50FFFFFF); oval(62f, 88f, 2.4f, 5f, 20f, 0x70FFFFFF)
    } }
}

/**
 * Roses and tomatoes on their way to the film and what is left of them, in a layer above the page. It is the same drawing with and without 3D, and nothing of it is part of the film, so saved videos stay clean.
 * [who] sits at the phone a throw came from, to show their faces; [hit] hears each landing.
 */
class Tosses(ctx: Context, private val who: (Int) -> List<Player>, private val hit: (Toss) -> Unit) : View(ctx) {
    private class One { var toss: Toss? = null; var born = 0L; var x = 0f; var y = 0f; var seed = 0f; var landed = 0L; var out = 0L }
    private val all = Array(40) { One() }; private var count = 0
    private val u = ctx.dp(1).toFloat(); private val moves = ctx.moves(); private val fly = if (moves) 520L else 0L; private val glide = if (moves) 900L else 0L
    private val pic = Rect(); private var mess: Mess? = null; private var made = 0; private val faces = SparseArray<Bitmap>(); private val colors = android.util.SparseIntArray()
    private val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG); private val box = RectF()
    /** What a finger holds: 0 the tomato, 1 the rose. */
    private val held = BooleanArray(2); private val hx = FloatArray(2); private val hy = FloatArray(2)
    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }

    /** Where the film is in this view. */
    fun over(l: Int, t: Int, r: Int, b: Int) { pic.set(l, t, r, b); if (b - t > made || b - t < made / 2) { made = b - t; mess = if (made > 0) Mess(u, made) else null } }
    fun sprite(rose: Boolean): Bitmap? = mess?.let { if (rose) it.rose else it.tomato }

    /** From [x], [y] in this view. With no room left the oldest that has landed makes some. */
    fun add(t: Toss, x: Float, y: Float) {
        val o = all.firstOrNull { it.toss == null } ?: all.filter { it.landed > 0 }.minByOrNull { it.landed } ?: return
        if (mess == null) return
        o.toss = t; o.born = SystemClock.uptimeMillis(); o.x = x; o.y = y; o.landed = 0; o.out = 0; o.seed = (count++ * .618f) % 1f
        if (faces.indexOfKey(t.by) < 0) who(t.by).take(3).let { l -> faces.put(t.by, if (l.isEmpty()) null else crowd(l)); colors.put(t.by, l.firstOrNull { it.id == t.by }?.color ?: 0) }
        invalidate()
    }
    fun clear() { for (o in all) o.toss = null; held.fill(false); invalidate() }
    val flying get() = all.count { it.toss != null && it.landed == 0L }
    val lying get() = all.count { it.toss != null && it.landed > 0 }

    /** The faces of the people at one phone, side by side in rings of their colours. */
    private fun crowd(l: List<Player>): Bitmap { val d = 38 * u; val b = Bitmap.createBitmap((d * (1 + .62f * (l.size - 1))).toInt(), d.toInt(), Bitmap.Config.ARGB_8888); val c = Canvas(b)
        l.forEachIndexed { i, w -> val x = d * .62f * i + d / 2; val r = d / 2 - u; p.color = w.color; p.alpha = 255; c.drawCircle(x, d / 2, r, p); p.color = C.PAPER; c.drawCircle(x, d / 2, r - 2.5f * u, p)
            c.save(); c.clipPath(Path().apply { addCircle(x, d / 2, r - 2.5f * u, Path.Direction.CW) }); Puppet.draw(c, x - d * .5f, d * .03f, d, w.color, w.kind, .8f); c.restore() }; return b }

    /** Shows what the finger holds and where it would land; [on] false lets go. */
    fun hold(rose: Boolean, on: Boolean, x: Float = 0f, y: Float = 0f) { val i = if (rose) 1 else 0; held[i] = on; hx[i] = x; hy[i] = y; invalidate() }
    /** Whether a finger here points at the film. */
    fun reaches(x: Float, y: Float) = x > pic.left - 8 * u && x < pic.right + 8 * u && y < pic.bottom + 8 * u && y > pic.top - 40 * u
    /** Whether something that flies through this place, seen from the trays, gets to the film. */
    fun meets(x: Float, y: Float) = !pic.isEmpty && x > pic.left - pic.width() * .3f && x < pic.right + pic.width() * .3f && y < pic.bottom
    /** Flicked upwards it always gets there, the harder the higher, in the direction of the flick. */
    fun along(x: Float, y: Float, vx: Float, vy: Float): PointF { val at = .85f - .75f * ((-vy / u - 500) / 3500).coerceIn(0f, 1f); return PointF(across(x + vx / vy * (pic.top + at * pic.height() - y)), at) }
    fun across(x: Float) = ((x - pic.left) / pic.width()).coerceIn(.05f, .95f)
    fun down(y: Float) = ((y - pic.top) / pic.height()).coerceIn(.07f, .9f)

    private fun hash(seed: Float, i: Int): Float { val v = sin(seed * 91.7f + i * 78.233f) * 4375.85f; return v - kotlin.math.floor(v) }
    private fun Canvas.sprite(b: Bitmap, x: Float, y: Float, w: Float, turn: Float, a: Float, flip: Float = 1f) { if (a <= 0f || w <= 0f) return; val h = w * b.height / b.width
        save(); translate(x, y); rotate(turn); scale(flip, 1f); p.alpha = (255 * minOf(1f, a)).toInt(); box.set(-w / 2, -h / 2, w / 2, h / 2); drawBitmap(b, null, box, p); p.alpha = 255; restore() }

    override fun onDraw(c: Canvas) {
        val m = mess ?: return; val now = SystemClock.uptimeMillis(); var busy = false
        for (o in all) { val t = o.toss ?: continue
            if (o.landed == 0L && now - o.born >= if (t.rose) glide else fly) { o.landed = o.born + if (t.rose) glide else fly; crowded(t.rose, o.landed); hit(t) }
            if (o.out == 0L && o.landed > 0 && now - o.landed > if (t.rose) 4200 else 2600) o.out = now
            if (o.out > 0 && now - o.out > OUT) o.toss = null else busy = true }
        if (!busy && !held[0] && !held[1]) return
        for (o in all) { val t = o.toss ?: continue; if (o.landed > 0 && !t.rose) splat(c, m, o, t, now) }
        for (o in all) { val t = o.toss ?: continue; if (o.landed > 0 && t.rose) lie(c, m, o, t, now) }
        for (o in all) { val t = o.toss ?: continue; if (o.landed == 0L) if (t.rose) rose(c, m, o, t, (now - o.born) / glide.toFloat()) else tomato(c, m, o, t, (now - o.born) / fly.toFloat()) }
        val stay = if (lying > 9) .9f else 1.9f
        for (o in all) { val t = o.toss ?: continue; if (o.landed > 0) face(c, o, t, now, stay) }
        for (i in 0..1) if (held[i]) hand(c, m, i == 1, hx[i], hy[i], now)
        if (busy) if (moves) postInvalidateOnAnimation() else postInvalidateDelayed(100)
    }
    /** The film must stay to be seen: the oldest goes when too much lies about. */
    private fun crowded(rose: Boolean, now: Long) { var n = 0; var old: One? = null
        for (o in all) if (o.toss?.rose == rose && o.landed > 0 && o.out == 0L) { n++; if (old == null || o.landed < old.landed) old = o }
        if (n > if (rose) 9 else 6) old?.out = now }

    /** What everything that flies is measured by: the height of a picture four to three. */
    private val size get() = minOf(pic.height().toFloat(), pic.width() * .75f)
    private fun atX(t: Toss) = pic.left + t.x * pic.width()
    private fun atY(t: Toss) = pic.top + t.y * pic.height()
    private fun gone(o: One, now: Long) = if (o.out == 0L) 0f else ((now - o.out) / OUT).coerceIn(0f, 1f)

    /** Big in front of the eye, small when it reaches the screen. */
    private fun tomato(c: Canvas, m: Mess, o: One, t: Toss, k: Float) {
        for (g in 3 downTo 0) { val q = k - g * .055f; if (q < 0f) continue; val e = 1 - (1 - q) * (1 - q) * .55f - (1 - q) * .45f
            val x = o.x + (atX(t) - o.x) * e; val y = o.y + (atY(t) - o.y) * e - sin(q * Math.PI.toFloat()) * size * .22f; val w = 78 * u + (size * .15f - 78 * u) * e
            if (g == 0) glow(c, t, x, y, w)
            c.sprite(m.tomato, x, y, w * (1 - .1f * g), (o.seed - .5f) * 60 + q * 620, if (g == 0) 1f else .26f - .06f * g) }
    }
    /** Light in the colour of whoever threw it. */
    private fun glow(c: Canvas, t: Toss, x: Float, y: Float, w: Float) { val k = colors.get(t.by); if (k != 0) Soft.spot(c, x, y, w * .95f, k.alpha(.85f)) }

    private fun splat(c: Canvas, m: Mess, o: One, t: Toss, now: Long) {
        val s = (now - o.landed) / 1000f; val g = gone(o, now); val a = 1 - g; val h = size; val w = h * .36f; val x = atX(t); val slide = if (moves) h * (.012f * s + .06f * g * g) else 0f; val y = atY(t) + slide
        val pop = if (moves) 1 - exp(-13 * s) * cos(24 * s) * .62f else 1f
        // Juice runs down, each thread at its own pace
        p.color = 0xFFC4241A.toInt(); p.alpha = (225 * a).toInt()
        for (i in 0..3) { val dx = (i - 1.5f + hash(o.seed, i) * .7f - .35f) * w * .16f; val run = if (moves) maxOf(0f, 1 - exp(-(s - .12f - .1f * i) * 1.1f)) else .6f; if (run <= 0f) continue
            val long = w * (.2f + .34f * hash(o.seed, i + 9)) * run; val r = w * (.014f + .012f * hash(o.seed, i + 5)); val top = y + w * .16f; val end = top + w * .1f + long
            c.drawRoundRect(x + dx - r, top, x + dx + r, end, r, r, p); c.drawCircle(x + dx, end - r, r * 1.55f, p) }
        c.sprite(m.splats[(o.seed * 2.99f).toInt()], x, y, w * pop, (o.seed - .5f) * 50, a, if (hash(o.seed, 40) > .5f) 1f else -1f)
        if (moves && s < .55f) { p.color = C.TOMATO; for (i in 0..8) { val v = i * .698f + hash(o.seed, i + 20); val d = w * (.35f + 1.5f * s * (.6f + hash(o.seed, i + 30))); p.alpha = (255 * (1 - s / .55f)).toInt(); c.drawCircle(x + d * cos(v), y + d * sin(v) * .8f + s * s * h * .9f, w * (.022f + .02f * hash(o.seed, i)) * (1 - s), p) } }
    }

    private fun footX(t: Toss, seed: Float) = pic.left + pic.width() * (t.x + (seed - .5f) * .16f).coerceIn(.08f, .92f)
    private fun footY(seed: Float) = pic.bottom - size * (.035f + .05f * seed)
    private fun lay(seed: Float) = (if (hash(seed, 3) > .5f) 90 else -90) + (hash(seed, 4) - .5f) * 44
    private fun long() = size * .19f

    /** One curve through the place that was aimed at, down to the foot of the screen. */
    private fun rose(c: Canvas, m: Mess, o: One, t: Toss, k: Float) {
        val ex = footX(t, o.seed); val ey = footY(o.seed); val cx = 2 * atX(t) - (o.x + ex) / 2; val cy = 2 * atY(t) - (o.y + ey) / 2
        val x = (1 - k) * (1 - k) * o.x + 2 * k * (1 - k) * cx + k * k * ex; val y = (1 - k) * (1 - k) * o.y + 2 * k * (1 - k) * cy + k * k * ey; val w = 74 * u + (long() - 74 * u) * minOf(1f, k * 1.35f)
        glow(c, t, x, y, w * 1.2f); val end = lay(o.seed); c.sprite(m.rose, x, y, w, end - (1 - k) * (if (end > 0) 460 else -460), 1f)
        for (i in 0..3) { val s = k - .2f - .17f * i; if (s <= 0f) continue; val q = k - s; val px = (1 - q) * (1 - q) * o.x + 2 * q * (1 - q) * cx + q * q * ex; val py = (1 - q) * (1 - q) * o.y + 2 * q * (1 - q) * cy + q * q * ey
            c.sprite(m.petal, px + sin(s * 11 + i) * 9 * u, py + s * size * .3f, 12 * u, s * 400 + i * 90, 1 - s, cos(s * 9 + i)) }
    }
    private fun lie(c: Canvas, m: Mess, o: One, t: Toss, now: Long) {
        val s = (now - o.landed) / 1000f; val x = footX(t, o.seed); val y = footY(o.seed); val bounce = if (moves && s < .4f) abs(sin(s / .4f * Math.PI.toFloat())) * (1 - s / .4f) * 22 * u else 0f
        c.sprite(m.rose, x, y - bounce, long(), lay(o.seed) + (if (bounce > 0) bounce * .5f / u else 0f), 1 - gone(o, now))
        if (moves && s < 2f) for (i in 0..6) { val v = -2.7f + .37f * i + hash(o.seed, i) * .3f; val d = long() * (1 - exp(-3 * s)) * (.6f + hash(o.seed, i + 7)); val fall = size * .1f * maxOf(0f, s - .25f)
            c.sprite(m.petal, x + d * cos(v) + sin(s * 5 + i) * 5 * u, minOf(y + 6 * u, y + d * sin(v) * 1.5f + fall), (8 + 6 * hash(o.seed, i + 3)) * u, s * 200 * (hash(o.seed, i + 5) - .5f) + i * 50, 2 - s, .35f + .65f * abs(cos(s * 4 + i))) }
    }

    /** Whose it was. */
    private fun face(c: Canvas, o: One, t: Toss, now: Long, stay: Float) {
        val b = faces.get(t.by) ?: return; val s = (now - o.landed) / 1000f; if (s > stay) return
        val pop = if (moves) minOf(1f, 1 - exp(-10 * s) * cos(15 * s)) else 1f; val a = minOf(1f, (stay - s) * 5); val side = size * if (t.rose) .02f else .15f
        val x = (if (t.rose) footX(t, o.seed) else atX(t) + if (t.x > .8f) -side else side).coerceIn(b.width / 2f, width - b.width / 2f); val y = (if (t.rose) footY(o.seed) - long() * .75f else atY(t) - side * .8f) - 4 * u
        c.sprite(b, x, maxOf(y, b.height / 2f), b.width * pop, 0f, a)
    }

    private fun hand(c: Canvas, m: Mess, rose: Boolean, x: Float, y: Float, now: Long) {
        if (reaches(x, y)) { val ax = pic.left + across(x) * pic.width(); val ay = pic.top + down(y) * pic.height(); val r = (19 + if (moves) 2 * sin(now / 90f) else 0f) * u
            p.style = Paint.Style.STROKE; for (i in 0..1) { p.color = if (i == 0) C.NIGHT.alpha(.6f) else if (rose) C.PINK else C.MUSTARD; p.strokeWidth = (if (i == 0) 6 else 3) * u; c.drawCircle(ax, ay, r, p); for (k in 0..3) { val dx = if (k == 0) 1 else if (k == 1) -1 else 0; val dy = if (k == 2) 1 else if (k == 3) -1 else 0; c.drawLine(ax + dx * r * .65f, ay + dy * r * .65f, ax + dx * r * 1.4f, ay + dy * r * 1.4f, p) } }; p.style = Paint.Style.FILL; if (moves) postInvalidateOnAnimation() }
        // Beside the thumb, or nobody could see it
        c.sprite(if (rose) m.rose else m.tomato, x, y + 34 * u, (if (rose) 44 else 58) * u, if (rose) 18f else -14f, .95f)
    }
    private companion object { const val OUT = 450f }
}

/**
 * A big round tray with a tomato or a rose. A tap throws it somewhere at the film; pulled or flicked, it goes where the finger points. [toss] gets the place in the picture and says whether the arm was fast enough.
 */
class Tray(ctx: Context, private val rose: Boolean, private val air: Tosses, private val toss: (Boolean, Float, Float) -> Boolean) : View(ctx) {
    private val u = ctx.dp(1).toFloat(); private val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG); private val box = RectF(); private val moves = ctx.moves()
    private var rim: Shader? = null; private var cloth: Shader? = null; private var speed: VelocityTracker? = null; private var x0 = 0f; private var y0 = 0f; private var pulled = false
    /** What a tap on the picture throws. */
    var armed = false; set(on) { if (field != on) { field = on; invalidate() } }
    init { setOnClickListener { go(.24f + .52f * Random.nextFloat(), .22f + .42f * Random.nextFloat()) }; isSoundEffectsEnabled = false }

    fun go(x: Float, y: Float): Boolean { val ok = toss(rose, x, y)
        if (!moves) return ok
        animate().cancel(); if (ok) { translationX = 0f; scaleX = .84f; scaleY = .84f; animate().scaleX(1f).scaleY(1f).setDuration(240).setInterpolator(android.view.animation.OvershootInterpolator(4f)) } else { translationX = 5 * u; animate().translationX(0f).setDuration(260).setInterpolator(android.view.animation.BounceInterpolator()) }
        return ok }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        // The tray may still be springing back from the last throw
        val x = left + translationX + pivotX + (e.x - pivotX) * scaleX; val y = top + pivotY + (e.y - pivotY) * scaleY
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> { x0 = e.x; y0 = e.y; pulled = false; isPressed = true; speed = VelocityTracker.obtain() }
            MotionEvent.ACTION_MOVE -> { if (hypot(e.x - x0, e.y - y0) > 1.5f * ViewConfiguration.get(context).scaledTouchSlop) pulled = true; if (pulled) air.hold(rose, true, x, y) }
        }
        speed?.addMovement(e)
        if (e.actionMasked == MotionEvent.ACTION_UP) if (!pulled) performClick() else { val v = speed; v?.computeCurrentVelocity(1000, 6000 * u); val vx = v?.xVelocity ?: 0f; val vy = v?.yVelocity ?: 0f; val tx = x + .16f * vx; val ty = y + .16f * vy
            // Held over the film it lands where the ring shows; flicked, where the swing takes it
            if (air.reaches(x, y)) go(air.across(x), air.down(y)) else if (vy < -500 * u) air.along(x, y, vx, vy).let { go(it.x, it.y) } else if (air.meets(tx, ty)) go(air.across(tx), air.down(ty)) }
        if (e.actionMasked == MotionEvent.ACTION_UP || e.actionMasked == MotionEvent.ACTION_CANCEL) { isPressed = false; air.hold(rose, false); speed?.recycle(); speed = null }
        return true
    }
    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        rim = LinearGradient(0f, 0f, w * .3f, h.toFloat(), BRASS, floatArrayOf(0f, .22f, .55f, .78f, 1f), Shader.TileMode.CLAMP); cloth = RadialGradient(w * .5f, h * .4f, maxOf(1f, w * .6f), if (rose) 0xFF7A2C6E.toInt() else 0xFF5B3A8E.toInt(), C.VELVET, Shader.TileMode.CLAMP) }
    override fun onLayout(ch: Boolean, l: Int, t: Int, r: Int, b: Int) { super.onLayout(ch, l, t, r, b)
        // Android's own way back starts at the edge of the screen, where this tray lies on the full screen. The call is newer than our android.jar
        if (android.os.Build.VERSION.SDK_INT >= 29) runCatching { View::class.java.getMethod("setSystemGestureExclusionRects", List::class.java).invoke(this, listOf(Rect(0, 0, r - l, b - t))) } }
    override fun drawableStateChanged() { super.drawableStateChanged(); invalidate() }
    override fun onDraw(c: Canvas) {
        val x = width / 2f; val y = height / 2f; val r = minOf(x, y) - 4 * u
        Soft.draw(c, x - r * .7f, y - r * .6f, x + r * .7f, y + r * .8f, 9 * u, C.NIGHT.alpha(.7f)); if (armed) for (i in 0..1) Soft.draw(c, x - r * .72f, y - r * .72f, x + r * .72f, y + r * .72f, r * .42f, if (rose) C.PINK else C.MUSTARD)
        p.color = C.WHITE; p.shader = rim; c.drawCircle(x, y, r, p); p.shader = cloth; c.drawCircle(x, y, r - (if (armed) 3.5f else 2.5f) * u, p); p.shader = null
        val b = air.sprite(rose) ?: return; val w = r * (if (rose) 1.2f else 1.42f) * if (isPressed) .9f else 1f; val h = w * b.height / b.width
        c.save(); c.translate(x, y); c.rotate(if (rose) 32f else -10f); box.set(-w / 2, -h / 2, w / 2, h / 2); c.drawBitmap(b, null, box, p); c.restore()
    }
}
