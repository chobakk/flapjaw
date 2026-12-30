package com.flapjaw.game.ui

import android.content.Context
import android.graphics.*
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.text.*
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.animation.OvershootInterpolator
import android.widget.*
import com.flapjaw.game.T
import com.flapjaw.game.audio.Sfx
import com.flapjaw.game.model.Player
import java.util.concurrent.Executors
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.sin

/** Sound work, one job at a time off the main thread. done gets null when the job failed, or was no longer [wanted] when its turn came. */
object Work {
    private val pool = Executors.newSingleThreadExecutor { Thread(it, "sound").apply { isDaemon = true } }
    fun <R : Any> run(job: () -> R, wanted: () -> Boolean = { true }, done: (R?) -> Unit) = pool.execute {
        // Throwable: a long film with eight voices can run a small phone out of memory
        val r = try { if (wanted()) job() else null } catch (e: Throwable) { Log.e("Flapjaw", "sound work failed", e); null }
        Handler(Looper.getMainLooper()).post { done(r) }
    }
}

/** Letters cut out of wood and gilded: a shaded face, a deep side below it, a soft shadow. Shrinks until it fits in [lines]. Drawn once into a bitmap. */
class Poster(ctx: Context, s: String, private val sp: Int, private val fill: Int = C.WHITE, private val lines: Int = 1, private val center: Boolean = false) : View(ctx) {
    var text = s
        set(v) { if (field != v) { field = v; contentDescription = v; pic = null; requestLayout(); invalidate() } }
    private val p = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Fonts.display(ctx); strokeJoin = Paint.Join.ROUND }
    private val u = ctx.dp(1).toFloat()
    private lateinit var l: StaticLayout
    private var pic: Bitmap? = null
    private val halo = ctx.dp(10); private val print = Paint(Paint.FILTER_BITMAP_FLAG)
    init { contentDescription = s; importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES }

    private fun lay(w: Int): StaticLayout {
        val against = T.rtl != TextDirectionHeuristics.FIRSTSTRONG_LTR.isRtl(text, 0, text.length)
        return StaticLayout.Builder.obtain(text, 0, text.length, p, w).setIncludePad(false).setLineSpacing(0f, if (TextDirectionHeuristics.ANYRTL_LTR.isRtl(text, 0, text.length)) 0.72f else 0.62f)
            .setAlignment(if (center) Layout.Alignment.ALIGN_CENTER else if (against) Layout.Alignment.ALIGN_OPPOSITE else Layout.Alignment.ALIGN_NORMAL).build()
    }

    /** The font keeps a lot of air around its letters, so the real edges of the first and the last line count. */
    private val box = Rect()
    private val inkTop: Int get() { p.getTextBounds(text, l.getLineStart(0), l.getLineEnd(0), box); return l.getLineBaseline(0) + box.top }
    private val inkEnd: Int get() { val n = l.lineCount - 1; p.getTextBounds(text, l.getLineStart(n), l.getLineEnd(n), box); return l.getLineBaseline(n) + box.bottom }
    private val stroke get() = maxOf(3.5f * u, p.textSize * 0.10f)
    private val deep get() = maxOf(2 * u, p.textSize * 0.085f)
    private val pad get() = (stroke / 2 + 2 * u).toInt()

    override fun onMeasure(w: Int, h: Int) {
        val one = resources.displayMetrics.scaledDensity; val full = if (MeasureSpec.getMode(w) == MeasureSpec.UNSPECIFIED) 4000 else MeasureSpec.getSize(w)
        var size = sp * one; var room: Int
        while (true) {
            p.textSize = size; room = maxOf(1, full - 2 * pad); l = lay(room)
            if (size < 15 * one || l.lineCount <= lines && text.split(' ').all { p.measureText(it) <= room }) break
            size *= 0.94f
        }
        if (MeasureSpec.getMode(w) != MeasureSpec.EXACTLY) l = lay(minOf(room, ceil((0 until l.lineCount).maxOf { l.getLineWidth(it) }).toInt() + 1))
        setMeasuredDimension(if (MeasureSpec.getMode(w) == MeasureSpec.EXACTLY) MeasureSpec.getSize(w) else l.width + 2 * pad, resolveSize((inkEnd - inkTop + 2 * pad + deep).toInt(), h)); pic = null
    }

    override fun onDraw(c: Canvas) {
        if (width == 0 || height == 0) return
        c.drawBitmap(pic ?: cut().also { pic = it }, -halo.toFloat(), -halo.toFloat(), print)
    }

    private fun cut(): Bitmap {
        val b = Bitmap.createBitmap(width + 2 * halo, height + 2 * halo, Bitmap.Config.ARGB_8888); val c = Canvas(b)
        c.translate(halo + pad.toFloat(), halo + (pad - inkTop).toFloat())
        val gilded = fill == C.WHITE; val side = if (gilded) 0xFFB3261E.toInt() else dim(fill, 0.35f)
        fun put(dy: Float, color: Int, w: Float) { p.style = if (w > 0) Paint.Style.FILL_AND_STROKE else Paint.Style.FILL; p.strokeWidth = w; p.color = color; c.translate(0f, dy); l.draw(c); c.translate(0f, -dy) }
        p.maskFilter = BlurMaskFilter(6 * u, BlurMaskFilter.Blur.NORMAL); put(deep + 3 * u, C.NIGHT.alpha(0.75f), stroke); p.maskFilter = null
        val steps = maxOf(2, (deep / (1.5f * u)).toInt())
        put(deep, 0xFF1A0B26.toInt(), stroke); put(0f, 0xFF1A0B26.toInt(), stroke)
        for (i in steps downTo 1) put(deep * i / steps, mix(side, 0xFF2A0A1E.toInt(), 0.65f * i / steps), stroke * 0.42f)
        // A thin light edge above the face, then the face itself: bright down to the middle, a crease, and warm below
        put(0f, if (gilded) 0xFFFFE9A8.toInt() else lit(fill, 0.55f), stroke * 0.34f)
        // The shading starts anew on every line, just above its tallest letter
        val high = (0 until l.lineCount).maxOf { p.getTextBounds(text, l.getLineStart(it), l.getLineEnd(it), box); -box.top }
        val top = l.getLineBaseline(0) - high - u; val line = if (l.lineCount > 1) (l.getLineBaseline(1) - l.getLineBaseline(0)).toFloat() else inkEnd - top
        p.shader = LinearGradient(0f, top, 0f, top + line, if (gilded) intArrayOf(C.WHITE, 0xFFFFF7DE.toInt(), 0xFFFFDF8E.toInt(), 0xFFFFC04A.toInt()) else intArrayOf(lit(fill, 0.6f), lit(fill, 0.22f), fill, dim(fill, 0.12f)), floatArrayOf(0f, 0.48f, 0.56f, 1f), if (l.lineCount > 1) Shader.TileMode.REPEAT else Shader.TileMode.CLAMP)
        put(0f, C.WHITE, 0f); p.shader = null
        return b
    }
}

/**
 * The mascot, and every player's face: the heads of the 3D puppets, photographed by tools/glview into assets/puppets/0..8.webp
 * (one a kind in its player's colour, 8 is the tomato mascot). Without its photo a puppet is drawn by hand, in a 100x100 box.
 */
object Puppet {
    private const val HEAD = 384; private const val EYE_X = 108; private const val EYE_Y = 122; private const val EYE_W = 212; private const val EYE_H = 150 // as in tools/glview/pack.js
    private class Sheet { @Volatile var pic: Bitmap? = null; @Volatile var tried = false }
    private val sheets = Array(10) { Sheet() }; private var assets: android.content.res.AssetManager? = null; private var shrink = 1
    private val photo = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG); private val from = Rect(); private val to = RectF()

    /** Before the first page: opens the pictures in the background, the mascot first. */
    fun load(c: Context) {
        assets = c.applicationContext.assets; shrink = if (c.getSystemService(android.app.ActivityManager::class.java).run { isLowRamDevice || memoryClass < 256 }) 2 else 1
        Thread({ for (i in 8 downTo 0) sheet(i); sheet(9) }, "faces").apply { isDaemon = true }.start()
    }
    /** Whoever needs a picture waits for that one only. */
    private fun sheet(i: Int): Bitmap? {
        val a = assets; val s = sheets[i]
        if (!s.tried && a != null) synchronized(s) { if (s.tried) return s.pic
            s.pic = try { a.open("puppets/$i.webp").use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = shrink; inScaled = false }) }?.apply { setHasMipMap(true) } } catch (e: java.io.IOException) { null }; s.tried = true }
        return s.pic
    }
    private fun Canvas.cut(b: Bitmap, x: Int, y: Int, w: Int, h: Int, l: Float, t: Float, k: Float) { val s = b.width / (3f * HEAD)
        from.set((x * s).toInt(), (y * s).toInt(), ((x + w) * s).toInt(), ((y + h) * s).toInt()); to.set(l, t, l + w * k, t + h * k); drawBitmap(b, from, to, photo) }

    /** The prize with its mouth shut (0) or open (1), or a rose (2), [size] wide around ([x], [y]): 9.webp, photographed like the heads. */
    fun prize(c: Canvas, cell: Int, x: Float, y: Float, size: Float) { val b = sheet(9) ?: return; photo.colorFilter = null; c.cut(b, cell * HEAD, 0, HEAD, HEAD, x - size / 2, y - size / 2, size / HEAD) }

    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeJoin = Paint.Join.ROUND; strokeCap = Paint.Cap.ROUND }
    private val path = Path()

    private fun Canvas.shape(fill: Int, build: Path.() -> Unit) {
        path.reset(); path.build()
        p.style = Paint.Style.FILL; p.color = fill; save(); translate(1.8f, 1.8f); drawPath(path, p); restore()
        p.style = Paint.Style.STROKE; p.color = C.INK; p.strokeWidth = 3f; drawPath(path, p)
    }
    private fun Canvas.dot(x: Float, y: Float, r: Float, color: Int) { p.style = Paint.Style.FILL; p.color = color; drawCircle(x, y, r, p) }
    private fun Canvas.line(vararg v: Float, w: Float = 3f, color: Int = C.INK) { p.style = Paint.Style.STROKE; p.strokeWidth = w; p.color = color; drawLines(v, p) }

    /** [kind] 0..7 changes the headgear so faces differ without colour. [look] -1..1 moves the eyes. The photos come in each kind's own colour; [color] tells the mascot from player 2. */
    fun draw(c: Canvas, x: Float, y: Float, size: Float, color: Int, kind: Int, jaw: Float, look: Float = 0f, blink: Boolean = false, shade: ColorFilter? = null) {
        photo.colorFilter = shade
        val b = sheet(if (kind == 1 && color == C.TOMATO) 8 else kind and 7)
        if (b != null) {
            val k = size * 1.28f / HEAD; val l = x - size * .14f; val t = y - size * .13f; val j = (jaw * 5 + .5f).toInt().coerceIn(0, 5)
            c.cut(b, j % 3 * HEAD, j / 3 * HEAD, HEAD, HEAD, l, t, k)
            val g = (look * 2 + 2.5f).toInt().coerceIn(0, 4); val e = if (blink) 4 else if (g < 2) g else if (g > 2) g - 1 else return
            return c.cut(b, e * EYE_W, 2 * HEAD, EYE_W, EYE_H, l + EYE_X * k, t + EYE_Y * k, k)
        }
        c.save(); c.translate(x, y); c.scale(size / 100f, size / 100f)
        val up = -jaw * 13f; val down = jaw * 15f
        // Mouth, only once it is open: shut, teeth would peek out under the lip
        if (jaw > 0.04f) {
        c.shape(C.INK) { moveTo(18f, 66f); arcTo(-50f, -2f, 86f, 134f, up, down - up, false); close() }
        c.save(); c.rotate(down, 18f, 66f)
        c.shape(C.TOMATO) { addOval(34f, 58f, 76f, 78f, Path.Direction.CW) }
        c.restore()
        c.save(); c.rotate(up, 18f, 66f)
        c.shape(C.WHITE) { addRect(60f, 60f, 70f, 74f, Path.Direction.CW) }
        c.shape(C.WHITE) { addRect(70f, 60f, 80f, 74f, Path.Direction.CW) }
        c.restore()
        }
        // Jaw
        c.save(); c.rotate(down, 18f, 66f)
        c.shape(color) { moveTo(12f, 67f); lineTo(86f, 67f); cubicTo(90f, 84f, 78f, 95f, 58f, 95f); lineTo(40f, 95f); cubicTo(20f, 95f, 10f, 84f, 12f, 67f); close() }
        c.restore()
        // Head
        c.save(); c.rotate(up, 18f, 66f)
        gear(c, kind, behind = true)
        c.shape(color) { moveTo(9f, 66f); cubicTo(4f, 34f, 22f, 12f, 50f, 12f); cubicTo(78f, 12f, 92f, 32f, 89f, 66f); close() }
        gear(c, kind, behind = false)
        if (blink) { c.line(33f, 41f, 53f, 41f, 61f, 39f, 79f, 39f) } else {
            c.shape(C.WHITE) { addCircle(43f, 40f, 11.5f, Path.Direction.CW) }
            c.shape(C.WHITE) { addCircle(69f, 38f, 10.5f, Path.Direction.CW) }
            c.dot(46f + look * 5, 41f, 5f, C.INK); c.dot(71f + look * 4, 39f, 4.6f, C.INK)
        }
        c.line(33f, 25f - jaw * 3, 47f, 23f - jaw * 4, 64f, 22f - jaw * 4, 76f, 25f - jaw * 3, w = 3.6f)
        c.shape(if (color == C.TOMATO || kind == 0) C.MUSTARD else C.TOMATO) { addCircle(88f, 53f, 7f, Path.Direction.CW) }
        c.restore()
        c.shape(C.WHITE) { addCircle(18f, 66f, 5f, Path.Direction.CW) }
        c.line(16f, 68f, 20f, 64f, w = 2.2f)
        c.restore()
    }

    private fun gear(c: Canvas, kind: Int, behind: Boolean) = when {
        behind && kind == 0 -> c.line(48f, 13f, 40f, 1f, 50f, 13f, 51f, -2f, 53f, 13f, 62f, 1f, w = 4.5f)
        !behind && kind == 1 -> { c.shape(C.INK) { addArc(28f, -6f, 72f, 36f, 180f, 180f); close() }; c.shape(C.TOMATO) { addRoundRect(20f, 12f, 80f, 19f, 3f, 3f, Path.Direction.CW) } }
        behind && kind == 2 -> { c.line(38f, 16f, 28f, 0f, 62f, 16f, 72f, 0f); c.shape(C.TOMATO) { addCircle(28f, 0f, 5f, Path.Direction.CW) }; c.shape(C.TOMATO) { addCircle(72f, 0f, 5f, Path.Direction.CW) } }
        !behind && kind == 3 -> c.shape(C.TEAL) { moveTo(50f, 12f); lineTo(30f, 1f); lineTo(30f, 23f); close(); moveTo(50f, 12f); lineTo(70f, 1f); lineTo(70f, 23f); close(); addCircle(50f, 12f, 5f, Path.Direction.CW) }
        behind && kind == 4 -> { c.shape(C.WHITE) { addOval(16f, -4f, 34f, 34f, Path.Direction.CW) }; c.shape(C.WHITE) { addOval(64f, -6f, 82f, 32f, Path.Direction.CW) } }
        behind && kind == 5 -> for (i in 0..5) c.dot(14f + i * 14f, 24f - 17f * sin((i + .5f) / 6 * 3.14f), 10f, C.INK)
        behind && kind == 6 -> c.shape(C.TOMATO) { moveTo(34f, 18f); lineTo(52f, -12f); lineTo(68f, 18f); close() }
        behind && kind == 7 -> c.shape(C.TEAL) { moveTo(20f, 28f); lineTo(18f, 8f); lineTo(32f, 14f); lineTo(36f, -4f); lineTo(49f, 8f); lineTo(58f, -6f); lineTo(66f, 10f); lineTo(80f, 2f); lineTo(80f, 28f); close() }
        else -> Unit
    }
}

/** False when the person turned animations off in the phone's settings. */
fun Context.moves() = android.provider.Settings.Global.getFloat(contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) != 0f

/** One puppet head. Set [jaw], or [chatter] to let it talk by itself. [spot] frames it in a brass porthole; null does so wherever it lies on the dark. */
class PuppetView(ctx: Context, private val color: Int, private val kind: Int, chatter: Boolean = false, private val spot: Boolean? = null) : View(ctx) {
    private val moves = ctx.moves()
    private val p = Paint(Paint.ANTI_ALIAS_FLAG); private val u = resources.displayMetrics.density
    private var framed = false; private var back: Shader? = null; private var rim: Shader? = null
    var jaw = 0f
        set(v) { if (abs(field - v) > 0.01f) { field = v; invalidate() } }
    var chatter = chatter
        set(v) { field = v; invalidate() }
    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }
    override fun onAttachedToWindow() { super.onAttachedToWindow(); framed = spot ?: !onPaper() }
    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        val r = minOf(minOf(w, h) / 2f, 120 * u).coerceAtLeast(1f); val x = w / 2f; val y = h / 2f
        back = RadialGradient(x, y - r * 0.45f, r * 1.6f, intArrayOf(0xFFFFF3CC.toInt(), 0xFFFFD98A.toInt(), lit(mix(color, 0xFF6B2A5E.toInt(), 0.55f), 0.1f)), floatArrayOf(0f, 0.42f, 1f), Shader.TileMode.CLAMP)
        rim = LinearGradient(x - r, y - r, x + r, y + r, BRASS, null, Shader.TileMode.CLAMP)
    }
    override fun onDraw(c: Canvas) {
        val t = if (moves) SystemClock.uptimeMillis() / 1000f + kind * 0.7f else kind * 0.7f + 0.35f
        val open = if (chatter) babble(t) else jaw
        val box = minOf(minOf(width, height).toFloat(), if (framed) 240 * u else 900 * u); val x = width / 2f; val y = height / 2f; val hop = if (chatter && moves) open * box * 0.02f else 0f
        if (framed) {
            val r = box / 2 - 4 * u
            Soft.draw(c, x - r * 0.7f, y - r * 0.6f, x + r * 0.7f, y + r * 0.8f, r * 0.5f, C.NIGHT.alpha(0.75f))
            p.shader = rim; c.drawCircle(x, y, r, p); p.shader = back; c.drawCircle(x, y, r - maxOf(2 * u, r * 0.06f), p); p.shader = null
        }
        val s = box * if (framed) 0.6f else 0.78f
        Soft.draw(c, x - s * 0.24f, y + s * 0.44f, x + s * 0.24f, y + s * 0.47f, s * 0.13f, 0xFF2A0A1E.toInt().alpha(0.55f))
        Puppet.draw(c, x - s / 2, y - s * 0.51f - hop, s, color, kind, open, if (chatter) sin(t * 0.9f) else 0f, chatter && t % 3.7f < 0.13f)
        if (chatter && moves) postInvalidateOnAnimation()
    }
}
/** Bursts of talk with rests between, so it does not look like a machine. */
fun babble(t: Float) = if (sin(t * 1.1f) + sin(t * 2.7f) > -0.5f) abs(sin(t * 7.3f) * 0.8f + sin(t * 11f) * 0.2f) else 0f

val Player.kind get() = maxOf(0, C.PLAYERS.indexOf(color))
fun Screen.face(p: Player, chatter: Boolean = false, spot: Boolean? = null) = PuppetView(act, p.color, p.kind, chatter, spot)
val Screen.tall get() = act.resources.configuration.screenHeightDp > 720
/** The text is so large that pictures have to make room for it. */
val Screen.wordy get() = act.resources.configuration.fontScale > 1.25f

/** A face with its name on a ticket below. */
fun Screen.who(p: Player, dp: Int, chatter: Boolean = false, face: PuppetView = face(p, chatter)): LinearLayout {
    val mid = { v: View -> (v.layoutParams as LinearLayout.LayoutParams).gravity = Gravity.CENTER }
    return column(face.size(dp, dp).also(mid), tag(p.name, p.color, 15).apply { maxLines = 1; ellipsize = TextUtils.TruncateAt.END }.size(-2).also(mid).also { (it.layoutParams as LinearLayout.LayoutParams).topMargin = -act.dp(dp * 0.1f) }, pad = 0, gap = 0)
}

/** Lays children out like words in a paragraph. */
class Flow(ctx: Context, private val gap: Int = ctx.dp(8), private val center: Boolean = false) : ViewGroup(ctx) {
    init { clipChildren = false; clipToPadding = false }
    private fun place(w: Int, put: Boolean): Int {
        var y = 0; var i = 0
        while (i < childCount) {
            var x = 0; var h = 0; val from = i
            while (i < childCount) {
                val v = getChildAt(i); if (i > from && x + v.measuredWidth > w) break
                x += v.measuredWidth + gap; h = maxOf(h, v.measuredHeight); i++
            }
            if (put) {
                var at = if (center) (w - x + gap) / 2 else 0
                for (k in from until i) getChildAt(k).let { v ->
                    val l = if (layoutDirection == LAYOUT_DIRECTION_RTL) w - at - v.measuredWidth else at
                    v.layout(l, y + (h - v.measuredHeight) / 2, l + v.measuredWidth, y + (h + v.measuredHeight) / 2); at += v.measuredWidth + gap
                }
            }
            y += h + gap
        }
        return maxOf(0, y - gap)
    }
    override fun onMeasure(w: Int, h: Int) {
        val room = MeasureSpec.getSize(w)
        for (i in 0 until childCount) getChildAt(i).let { v ->
            val want = v.layoutParams.width
            v.measure(if (want > 0) MeasureSpec.makeMeasureSpec(want, MeasureSpec.EXACTLY) else MeasureSpec.makeMeasureSpec(room, MeasureSpec.AT_MOST),
                if (v.layoutParams.height > 0) MeasureSpec.makeMeasureSpec(v.layoutParams.height, MeasureSpec.EXACTLY) else MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED))
        }
        setMeasuredDimension(room, place(room, false))
    }
    override fun onLayout(ch: Boolean, l: Int, t: Int, r: Int, b: Int) { place(r - l, true) }
    fun set(items: List<View>) = apply { removeAllViews(); items.forEach { addView(it, it.layoutParams ?: LayoutParams(WRAP_CONTENT, WRAP_CONTENT)) } }
}

/** A spot redrawn only when what it shows changes, so the rest of the page keeps its keyboard, scroll and running film. */
class Slot(ctx: Context, private val key: () -> Any?, private val make: () -> View?) : FrameLayout(ctx) {
    private var last: Any? = this
    init { clipChildren = false; clipToPadding = false; update() }
    fun update() {
        val k = key(); if (k == last) return
        last = k; removeAllViews()
        val v = make(); visibility = if (v == null) GONE else VISIBLE
        if (v != null) addView(v, LayoutParams(MATCH_PARENT, WRAP_CONTENT))
    }
}

/** Bits of coloured foil raining down on a winner, turning in the light. */
class Confetti(ctx: Context) : View(ctx) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG); private val u = ctx.dp(1).toFloat(); private val moves = ctx.moves()
    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }
    override fun onDraw(c: Canvas) {
        val t = if (moves) SystemClock.uptimeMillis() / 1000f else 3f; val h = height + 60 * u
        for (i in 0 until 46) {
            val near = 0.6f + 0.7f * ((i * 0.53f) % 1f); val y = ((i * 0.271f % 1f) * h + t * (50 + 60 * ((i * 0.37f) % 1f)) * near * u) % h - 30 * u
            val flip = sin(t * (2f + i % 3) + i); val k = C.PLAYERS[i % 8]
            c.save(); c.translate((i * 0.618f % 1f) * width + sin(t * 1.5f + i) * 16 * u, y); c.rotate(t * 50 + i * 40); c.scale(near, near * maxOf(0.12f, abs(flip)))
            p.color = if (flip > 0) lit(k, 0.35f * flip) else dim(k, 0.35f)
            if (i % 4 == 0) c.drawCircle(0f, 0f, 5 * u, p) else c.drawRect(-7 * u, -4.5f * u, 7 * u, 4.5f * u, p)
            c.restore()
        }
        if (moves) postInvalidateOnAnimation()
    }
}

/** An empty seat: a brass ring waiting for a face. */
class Dashes(ctx: Context) : Drawn() {
    private val u = ctx.dp(1).toFloat()
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeWidth = 2.5f * u; strokeCap = Paint.Cap.ROUND }; private val gaps = DashPathEffect(floatArrayOf(7 * u, 7 * u), 0f)
    override fun draw(c: Canvas) {
        val r = minOf(bounds.width(), bounds.height()) / 2 - 4 * u; val x = bounds.exactCenterX(); val y = bounds.exactCenterY()
        p.style = Paint.Style.FILL; p.pathEffect = null; p.color = C.NIGHT.alpha(0.55f); c.drawCircle(x, y, r, p)
        p.style = Paint.Style.STROKE; p.pathEffect = gaps; p.color = BRASS[1]; c.drawCircle(x, y, r, p)
    }
}

/** A brass switch with a lamp in it. */
private class TickBox(ctx: Context) : Drawn() {
    private val u = ctx.dp(1).toFloat(); private val p = Paint(Paint.ANTI_ALIAS_FLAG); private var brass: Shader? = null
    override fun getIntrinsicWidth() = (58 * u).toInt()
    override fun getIntrinsicHeight() = (36 * u).toInt()
    override fun isStateful() = true
    override fun onStateChange(s: IntArray): Boolean { invalidateSelf(); return true }
    override fun onBoundsChange(b: Rect) { brass = LinearGradient(0f, b.top.toFloat(), 0f, b.bottom.toFloat(), BRASS, null, Shader.TileMode.CLAMP) }
    override fun draw(c: Canvas) {
        val on = state.contains(android.R.attr.state_checked); val l = bounds.left + 2 * u; val r = bounds.right - 2 * u; val y = bounds.exactCenterY(); val h = 14 * u
        p.shader = brass; c.drawRoundRect(l, y - h, r, y + h, h, h, p); p.shader = null
        p.color = if (on) 0xFF3F7A2A.toInt() else 0xFF3A2A55.toInt(); c.drawRoundRect(l + 2 * u, y - h + 2 * u, r - 2 * u, y + h - 2 * u, h, h, p)
        val x = if (on == T.rtl) l + h else r - h
        if (on) Soft.spot(c, x, y, 20 * u, C.LIME)
        p.shader = brass; c.drawCircle(x, y, 12 * u, p); p.shader = null; p.color = if (on) 0xFFF3FFC8.toInt() else 0xFFFFF6E3.toInt(); c.drawCircle(x, y, 9 * u, p)
        // Not by colour alone
        p.color = C.INK; p.strokeWidth = 2.6f * u; p.strokeCap = Paint.Cap.ROUND
        if (on) { c.drawLine(x - 4 * u, y, x - u, y + 3.5f * u, p); c.drawLine(x - u, y + 3.5f * u, x + 4.5f * u, y - 3.5f * u, p) } else c.drawLine(x - 3.5f * u, y, x + 3.5f * u, y, p)
    }
}

/** A yes/no rule with a line under it saying what it does. */
fun Screen.toggle(label: String, note: String, on: Boolean, onChange: (Boolean) -> Unit): View = CheckBox(act).apply {
    val s = SpannableStringBuilder(label).append("\n").append(note)
    val face = Fonts.display(act); s.setSpan(object : android.text.style.MetricAffectingSpan() {
        override fun updateMeasureState(p: TextPaint) { p.typeface = face; p.textSize *= 25 / 16f }
        override fun updateDrawState(p: TextPaint) = updateMeasureState(p)
    }, 0, label.length, 0)
    text = s; typeface = Fonts.body(act); textSize = 16f; setTextColor(C.INK); isChecked = on; gravity = Gravity.CENTER_VERTICAL; textAlignment = View.TEXT_ALIGNMENT_VIEW_START
    background = Ticket(C.WHITE, act.dp(1).toFloat()); buttonDrawable = null; setPadding(act.dp(16), act.dp(12), act.dp(14), act.dp(16)); compoundDrawablePadding = act.dp(14)
    setCompoundDrawablesRelativeWithIntrinsicBounds(null, null, TickBox(act), null)
    setOnCheckedChangeListener { v, now -> v.buzz(); onChange(now); Sfx.play(Sfx.Kind.TOGGLE) }
}

fun Screen.slider(max: Int, value: Int, label: String, onChange: (Int) -> Unit): SeekBar = SeekBar(act).apply {
    val u = act.dp(1).toFloat(); val bar = this
    this.max = max; progress = value; contentDescription = label; minimumHeight = act.dp(48); splitTrack = false
    progressDrawable = object : Drawn() {
        private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }
        // From left to right always: a SeekBar mirrors its bar for Persian by itself
        override fun draw(c: Canvas) {
            val y = bounds.exactCenterY(); val a = bounds.left.toFloat(); val b = bounds.right.toFloat(); val x = a + (b - a) * bar.progress / bar.max
            p.color = C.INK; p.strokeWidth = 10 * u; c.drawLine(a, y, b, y, p)
            p.color = C.MUSTARD; p.strokeWidth = 5 * u; c.drawLine(a, y, x, y, p)
        }
        override fun onLevelChange(l: Int): Boolean { invalidateSelf(); return true }
    }
    thumb = object : Drawn() {
        private val t = Ticket(C.TOMATO, u, 2.5f, 5f)
        override fun getIntrinsicWidth() = (30 * u).toInt()
        override fun getIntrinsicHeight() = (38 * u).toInt()
        override fun draw(c: Canvas) { t.bounds = bounds; t.draw(c) }
    }
    setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
        override fun onProgressChanged(s: SeekBar, v: Int, user: Boolean) { if (user) onChange(v) }
        override fun onStartTrackingTouch(s: SeekBar) { s.parent.requestDisallowInterceptTouchEvent(true) }
        override fun onStopTrackingTouch(s: SeekBar) {}
    })
}

// ---- page building ----

/** Fixed top, scrolling middle, and the main action always in reach at the bottom. */
fun Screen.page(head: View?, body: View, foot: View? = null): LinearLayout = LinearLayout(act).apply {
    orientation = LinearLayout.VERTICAL
    val side = act.dp(20)
    fun pad(v: View, top: Int, bottom: Int) = FrameLayout(act).apply { setPadding(side, act.dp(top), side, act.dp(bottom)); clipToPadding = false; clipChildren = false; addView(v) }
    if (head != null) addView(pad(head, 16, 6))
    addView(scroll(pad(body, 8, 16)).fill())
    if (foot != null) addView(pad(foot, 8, 16))
}

/** Small ticket stuck on something: a player's name, a rule, a label. */
fun Screen.tag(s: String, fill: Int = C.WHITE, sp: Int = 16): TextView = text(s, sp, bold = true).apply {
    background = Ticket(fill, act.dp(1).toFloat(), 2.5f, 5f); setPadding(act.dp(12), act.dp(4), act.dp(12), act.dp(7))
}

fun Screen.square(kind: Int, label: String, fill: Int = C.WHITE, enabled: Boolean = true, onTap: () -> Unit): Button =
    icon(kind, label, fill, enabled, 18f, onTap = onTap).apply { minHeight = act.dp(48); minimumHeight = act.dp(48) }.size(50, 50)

/** Puppet and line of text while something slow happens. */
fun Screen.busy(s: String, color: Int = 0): View = column(PuppetView(act, C.PLAYERS[2], 2, true).size(130, 130).apply { (layoutParams as LinearLayout.LayoutParams).gravity = Gravity.CENTER },
    text(s, 18, color, bold = true).apply { textAlignment = View.TEXT_ALIGNMENT_CENTER; accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE }, pad = 8)

/** A ticket over the page. Tapping outside or going back closes it. */
fun Screen.sheet(build: (close: () -> Unit) -> LinearLayout) {
    shut()
    // The page below is out of reach for TalkBack too, and the area around the ticket is no nameless button
    act.root.getChildAt(0)?.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
    val shade = FrameLayout(act).apply { tag = "sheet"; setBackgroundColor(C.NIGHT.alpha(0.82f)); setOnClickListener { shut() }; importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO }
    val box = build { shut() }.apply { isClickable = true }
    val hold = scroll(FrameLayout(act).apply { addView(box, FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT, Gravity.CENTER)); setOnClickListener { shut() }; importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO })
    shade.addView(hold, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT).apply { val m = act.dp(22); setMargins(m, m, m, m) })
    act.root.addView(shade); box.drop()
    if (act.moves()) { shade.alpha = 0f; shade.animate().alpha(1f).setDuration(140) }
}
/** Falls into place like a sign let down on a rope. */
fun View.drop() { if (context.moves()) { translationY = -context.dp(70).toFloat(); rotation = -2.5f; animate().translationY(0f).rotation(0f).setDuration(380).setInterpolator(OvershootInterpolator(1.6f)).withLayer() } }
/** Closes an open sheet; false if there was none. */
fun Screen.shut(): Boolean {
    val s = act.root.findViewWithTag("sheet") ?: return false
    act.hideKeyboard(); act.root.removeView(s); act.leave(s, 0); act.root.getChildAt(0)?.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_AUTO
    return true
}

fun Screen.ask(question: String, note: String, yes: String, onYes: () -> Unit) = sheet { close ->
    panel(title(question, 30), text(note), button(yes, C.INK) { close(); onYes() }, button(T("app.cancel")) { close() }, gap = 14)
}
