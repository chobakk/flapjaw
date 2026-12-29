package com.flapjaw.game.scenes

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * A part of the set that never changes, covering l, t, r, b: painted once with all the care in the world, then shown as a picture.
 * [res] pixels per unit; [blur] in units puts it out of focus; [off] is how far it stands off what is behind it, for its own soft shadow; [solid] has no holes to look through.
 */
internal class Flat(val l: Float, val t: Float, val r: Float, val b: Float, private val res: Float = 1f, private val blur: Float = 0f, val off: Float = 0f, private val solid: Boolean = false, private val art: Pen.() -> Unit) {
    class Picture(val light: Light, val face: Bitmap, val shadow: Bitmap?)
    @Volatile private var made: Picture? = null
    private var used = 0

    /** Shared by the thumbnails, the stage and an export, which may run on different threads; one that is ready never waits for another that is being painted. */
    fun paint(light: Light): Picture {
        used = ++clock
        made?.let { if (it.light === light) return it }
        synchronized(shelf) {
            made?.let { if (it.light === light) return it }
            val face = print(light, if (blur > 0f) min(res, 3f / blur) else res, blur)
            // The shadow needs no detail, so a smaller picture of it is enough
            val shadow = if (off > 0f) print(light, 0.4f, off * 0.7f).also { b -> val w = b.width; val q = IntArray(w * b.height); b.getPixels(q, 0, w, 0, 0, w, b.height); for (i in q.indices) q[i] = light.drop.fade((q[i] ushr 24) / 255f * 0.5f); b.setPixels(q, 0, w, 0, 0, w, b.height) } else null
            made = Picture(light, face, shadow); painted++; if (this !in shelf) shelf.add(this)
            // Let go of the films nobody has looked at for a while
            while (held() > MOST && shelf.size > 1) { val old = shelf.minBy { it.used }; shelf.remove(old); old.made = null }
            return made ?: Picture(light, face, shadow)
        }
    }
    private fun bytes() = made?.let { it.face.byteCount + (it.shadow?.byteCount ?: 0) } ?: 0

    private fun print(light: Light, k: Float, blur: Float): Bitmap {
        val w = max(1, ((r - l) * k).toInt()); val h = max(1, ((b - t) * k).toInt())
        val m = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); val c = Canvas(m); c.scale(w / (r - l), h / (b - t)); c.translate(-l, -t)
        painter.begin(c, NONE, 0f, light); painter.slow = true; painter.art(); painter.plain()
        if (blur > 0f) soften(m, max(1, (blur * k).toInt()))
        // Without an alpha channel it is copied, not blended
        if (solid) m.setHasAlpha(false)
        return m
    }

    companion object {
        const val MOST = 24_000_000
        @Volatile private var clock = 0
        /** How many flats were ever painted; a film that runs a second time must not add to it. */
        @Volatile var painted = 0; private set
        fun held() = synchronized(shelf) { shelf.sumOf { it.bytes() } }
        private val shelf = ArrayList<Flat>(); private val painter = Pen(); private val NONE = FloatArray(0)

        /** Two passes of a box blur each way, with colours weighed by their alpha so that edges don't go dark. */
        private fun soften(m: Bitmap, r: Int) {
            val w = m.width; val h = m.height; var a = IntArray(w * h); var b = IntArray(w * h); m.getPixels(a, 0, w, 0, 0, w, h)
            repeat(2) { smear(a, b, w, h, r); smear(b, a, h, w, r) }
            m.setPixels(a, 0, w, 0, 0, w, h)
        }
        /** Blurs the rows of [a] and lays them down as the columns of [o]. */
        private fun smear(a: IntArray, o: IntArray, w: Int, h: Int, r: Int) {
            val n = 2 * r + 1
            for (y in 0 until h) {
                var sa = 0; var sr = 0; var sg = 0; var sb = 0
                fun add(x: Int, s: Int) { val q = a[y * w + x.coerceIn(0, w - 1)]; val k = q ushr 24; sa += s * k; sr += s * k * (q shr 16 and 255); sg += s * k * (q shr 8 and 255); sb += s * k * (q and 255) }
                for (x in -r..r) add(x, 1)
                for (x in 0 until w) { o[x * h + y] = if (sa == 0) 0 else Color.argb(sa / n, sr / sa, sg / sa, sb / sa); add(x + r + 1, 1); add(x - r, -1) }
            }
        }
    }
}

/** What every film shares: the fibres of the paper, the grain of the film, beams and dark corners. */
internal object Paper {
    val fibre: Bitmap by lazy { Bitmap.createBitmap(IntArray(N * N) { val g = 249 + (rnd(it) * 7).toInt(); Color.rgb(g, g, g) }, N, N, Bitmap.Config.ARGB_8888).copy(Bitmap.Config.ARGB_8888, true).also { threads(it, 0x30FFFFFF, 0x0E302040) } }
    /** Only the threads, to lay over everything that moves. */
    val weave: Bitmap by lazy { Bitmap.createBitmap(N, N, Bitmap.Config.ARGB_8888).also { threads(it, 0x13FFFFFF, 0x0F302040) } }
    private const val N = 256
    private fun threads(m: Bitmap, light: Int, dark: Int) {
        val c = Canvas(m); val p = Paint(Paint.ANTI_ALIAS_FLAG); p.strokeCap = Paint.Cap.ROUND
        for (i in 0 until 420) {
            val x = rnd(i) * N; val y = rnd(i + 500) * N; val a = rnd(i + 900) * 6.283f; val s = 4f + 9 * rnd(i + 1300); p.strokeWidth = 0.7f + 0.9f * rnd(i + 1700); p.color = if (i % 3 == 0) light else dark
            // drawn over all edges, so that the tile repeats without a seam
            for (dx in -1..1) for (dy in -1..1) { val u = x + dx * N; val v = y + dy * N; if (u > -20 && u < N + 20 && v > -20 && v < N + 20) c.drawLine(u, v, u + kotlin.math.cos(a) * s, v + kotlin.math.sin(a) * s, p) }
        }
    }
    val grain: Bitmap by lazy {
        val n = 256; val r = java.util.Random(7); val q = IntArray(n * n) { val g = r.nextGaussian(); val a = min(40.0, abs(g) * 9).toInt(); if (g < 0) Color.argb(a, 20, 10, 40) else Color.argb(a, 255, 250, 235) }
        Bitmap.createBitmap(q, n, n, Bitmap.Config.ARGB_8888)
    }
    /** A round pool of light or smoke. */
    fun halo(color: Int, n: Int = 192): Bitmap = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888).also { m ->
        val p = Paint(); p.shader = android.graphics.RadialGradient(n / 2f, n / 2f, n / 2f, intArrayOf(color.fade(1f), color.fade(0.62f), color.fade(0.2f), color.fade(0f)), floatArrayOf(0f, 0.3f, 0.65f, 1f), android.graphics.Shader.TileMode.CLAMP); Canvas(m).drawPaint(p)
    }
    /** A beam of light: opens from an eighth of its height to all of it, left to right, and thins out on the way. */
    fun cone(color: Int): Bitmap {
        val w = 320; val h = 192
        return Bitmap.createBitmap(IntArray(w * h) {
            val u = it % w / (w - 1f); val v = abs(it / w - (h - 1) / 2f) / (h / 2f) / (0.12f + 0.88f * u)
            color.fade((1 - ease(v, 0.35f, 1f)) * (1 - ease(u, 0.45f, 1f)) * (0.55f + 0.45f * (1 - u)) * min(1f, u * 9))
        }, w, h, Bitmap.Config.ARGB_8888)
    }
    /** The dark corners of the picture. */
    fun lens(l: Light): Bitmap = Bitmap.createBitmap(IntArray(200 * 150) { val x = (it % 200 - 99.5f) / 135; val y = (it / 200 - 71f) / 135; l.drop.fade(ease(kotlin.math.hypot(x, y), 0.5f, 1.02f) * l.edge) }, 200, 150, Bitmap.Config.ARGB_8888)
}
