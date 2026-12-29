package com.flapjaw.game.ui

import android.content.Context
import android.graphics.*
import android.graphics.drawable.Drawable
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
import android.widget.*
import com.flapjaw.game.T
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

/** Billboard lettering: ink outline, colour printed slightly off it. Shrinks until it fits in [lines]. */
class Poster(ctx: Context, s: String, private val sp: Int, private val fill: Int = C.WHITE, private val lines: Int = 1, private val center: Boolean = false, private val ink: Int = C.INK) : View(ctx) {
    var text = s
        set(v) { if (field != v) { field = v; contentDescription = v; requestLayout(); invalidate() } }
    private val p = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Fonts.display(ctx); strokeJoin = Paint.Join.ROUND }
    private val u = ctx.dp(1).toFloat()
    private val pad = ctx.dp(5)
    private lateinit var l: StaticLayout
    init { contentDescription = s; importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES }

    private fun lay(w: Int): StaticLayout {
        val against = T.rtl != TextDirectionHeuristics.FIRSTSTRONG_LTR.isRtl(text, 0, text.length)
        return StaticLayout.Builder.obtain(text, 0, text.length, p, w).setIncludePad(false).setLineSpacing(0f, 0.68f)
            .setAlignment(if (center) Layout.Alignment.ALIGN_CENTER else if (against) Layout.Alignment.ALIGN_OPPOSITE else Layout.Alignment.ALIGN_NORMAL).build()
    }

    /** The font keeps a lot of air above and below its letters; Arabic script needs it, Latin does not. */
    private val trim get() = if (TextDirectionHeuristics.ANYRTL_LTR.isRtl(text, 0, text.length)) 0 else (p.textSize * 0.15f).toInt()

    override fun onMeasure(w: Int, h: Int) {
        val room = if (MeasureSpec.getMode(w) == MeasureSpec.UNSPECIFIED) 4000 else maxOf(1, MeasureSpec.getSize(w) - 2 * pad)
        val one = resources.displayMetrics.scaledDensity
        var size = sp * one
        while (true) {
            p.textSize = size; l = lay(room)
            if (size < 15 * one || l.lineCount <= lines && text.split(' ').all { p.measureText(it) <= room }) break
            size *= 0.94f
        }
        if (MeasureSpec.getMode(w) != MeasureSpec.EXACTLY) l = lay(minOf(room, ceil((0 until l.lineCount).maxOf { l.getLineWidth(it) }).toInt() + 1))
        setMeasuredDimension(if (MeasureSpec.getMode(w) == MeasureSpec.EXACTLY) MeasureSpec.getSize(w) else l.width + 2 * pad, resolveSize(l.height + 2 * pad - 2 * trim, h))
    }

    override fun onDraw(c: Canvas) {
        c.translate(pad.toFloat(), (pad - trim).toFloat())
        p.style = Paint.Style.STROKE; p.strokeWidth = maxOf(4 * u, p.textSize * 0.11f); p.color = ink; l.draw(c)
        p.style = Paint.Style.FILL; p.color = fill; c.translate(1.5f * u, 1.5f * u); l.draw(c)
    }
}

/**
 * The mascot, and every player's face: the heads of the 3D puppets, photographed by tools/glview into assets/puppets/0..8.webp
 * (one a kind in its player's colour, 8 is the tomato mascot). Without its photo a puppet is drawn by hand, in a 100x100 box.
 */
object Puppet {
    private const val HEAD = 384; private const val EYE_X = 108; private const val EYE_Y = 122; private const val EYE_W = 212; private const val EYE_H = 150 // as in tools/glview/pack.js
    private val sheets = arrayOfNulls<Bitmap>(9); private val tried = BooleanArray(9); private var assets: android.content.res.AssetManager? = null; private var shrink = 1
    private val photo = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG); private val from = Rect(); private val to = RectF()

    /** Before the first page: opens the pictures in the background, the mascot first. */
    fun load(c: Context) {
        assets = c.applicationContext.assets; shrink = if (c.getSystemService(android.app.ActivityManager::class.java).isLowRamDevice) 2 else 1
        Thread({ for (i in 8 downTo 0) sheet(i) }, "faces").apply { isDaemon = true }.start()
    }
    @Synchronized private fun sheet(i: Int): Bitmap? {
        val a = assets
        if (!tried[i] && a != null) { tried[i] = true
            sheets[i] = try { a.open("puppets/$i.webp").use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = shrink; inScaled = false }) }?.apply { setHasMipMap(true) } } catch (e: java.io.IOException) { null } }
        return sheets[i]
    }
    private fun Canvas.cut(b: Bitmap, x: Int, y: Int, w: Int, h: Int, l: Float, t: Float, k: Float) { val s = b.width / (3f * HEAD)
        from.set((x * s).toInt(), (y * s).toInt(), ((x + w) * s).toInt(), ((y + h) * s).toInt()); to.set(l, t, l + w * k, t + h * k); drawBitmap(b, from, to, photo) }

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
    fun draw(c: Canvas, x: Float, y: Float, size: Float, color: Int, kind: Int, jaw: Float, look: Float = 0f, blink: Boolean = false) {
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

/** One puppet head. Set [jaw], or [chatter] to let it talk by itself. [spot] puts it in a spotlight, for backgrounds its colour would drown in. */
class PuppetView(ctx: Context, private val color: Int, private val kind: Int, chatter: Boolean = false, private val spot: Boolean = false) : View(ctx) {
    private val moves = ctx.moves()
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    var jaw = 0f
        set(v) { if (abs(field - v) > 0.01f) { field = v; invalidate() } }
    var chatter = chatter
        set(v) { field = v; invalidate() }
    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }
    override fun onDraw(c: Canvas) {
        val t = SystemClock.uptimeMillis() / 1000f + kind * 0.7f
        val open = if (chatter) chat(t) else jaw
        val box = minOf(width, height).toFloat()
        if (spot) {
            val u = resources.displayMetrics.density; val r = box / 2 - 4 * u
            p.style = Paint.Style.FILL; p.color = C.WHITE; c.drawCircle(width / 2f + 2 * u, height / 2f + 2 * u, r, p)
            p.style = Paint.Style.STROKE; p.strokeWidth = 2.5f * u; p.color = C.INK; c.drawCircle(width / 2f, height / 2f, r, p)
        }
        val s = box * if (spot) 0.6f else 0.78f
        Puppet.draw(c, (width - s) / 2, height / 2f - s * 0.51f, s, color, kind, open, if (chatter) sin(t * 0.9f) else 0f, chatter && t % 3.7f < 0.13f)
        if (chatter && moves) postInvalidateOnAnimation()
    }
    /** Bursts of talk with rests between, so it does not look like a machine. */
    private fun chat(t: Float) = if (sin(t * 1.1f) + sin(t * 2.7f) > -0.5f) abs(sin(t * 7.3f) * 0.8f + sin(t * 11f) * 0.2f) else 0f
}

val Player.kind get() = maxOf(0, C.PLAYERS.indexOf(color))
fun Screen.face(p: Player, chatter: Boolean = false, spot: Boolean = color == C.INK) = PuppetView(act, p.color, p.kind, chatter, spot)
val Screen.tall get() = act.resources.configuration.screenHeightDp > 720

/** A face with its name on a ticket below. */
fun Screen.who(p: Player, dp: Int, chatter: Boolean = false, face: PuppetView = face(p, chatter)): LinearLayout {
    val mid = { v: View -> (v.layoutParams as LinearLayout.LayoutParams).gravity = Gravity.CENTER }
    return column(face.size(dp, dp).also(mid), tag(p.name, p.color, 15).apply { maxLines = 1; ellipsize = TextUtils.TruncateAt.END }.size(-2).also(mid), gap = 0, pad = 0)
}

/** Lays children out like words in a paragraph. */
class Flow(ctx: Context, private val gap: Int = ctx.dp(8), private val center: Boolean = false) : ViewGroup(ctx) {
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
    init { update() }
    fun update() {
        val k = key(); if (k == last) return
        last = k; removeAllViews()
        val v = make(); visibility = if (v == null) GONE else VISIBLE
        if (v != null) addView(v, LayoutParams(MATCH_PARENT, WRAP_CONTENT))
    }
}

/** Flat paint rays behind the big moments. */
class Rays(private val base: Int, private val ray: Int, private val cy: Float) : Drawable() {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ray }
    override fun draw(c: Canvas) {
        c.drawColor(base)
        val b = bounds; val r = b.width() + b.height().toFloat(); val y = b.height() * cy; val x = b.exactCenterX()
        for (i in 0 until 12) c.drawArc(x - r, y - r, x + r, y + r, i * 30f + 7, 13f, true, p)
    }
    override fun setAlpha(a: Int) {}
    override fun setColorFilter(f: ColorFilter?) {}
    @Deprecated("platform") override fun getOpacity() = PixelFormat.OPAQUE
}

/** Ticket stubs raining down on a winner. */
class Confetti(ctx: Context) : View(ctx) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG); private val u = ctx.dp(1).toFloat(); private val moves = ctx.moves()
    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }
    override fun onDraw(c: Canvas) {
        val t = SystemClock.uptimeMillis() / 1000f
        for (i in 0 until 34) {
            val a = (i * 0.618f) % 1f; val speed = 55 + 60 * ((i * 0.37f) % 1f)
            val y = ((i * 0.271f % 1f) * (height + 60 * u) + t * speed * u) % (height + 60 * u) - 30 * u
            c.save(); c.translate(a * width + sin(t * 1.5f + i) * 14 * u, y); c.rotate(t * 70 + i * 40)
            p.style = Paint.Style.FILL; p.color = C.PLAYERS[i % 8]; c.drawRect(-9 * u, -5 * u, 9 * u, 5 * u, p)
            p.style = Paint.Style.STROKE; p.strokeWidth = 1.8f * u; p.color = C.INK; c.drawRect(-10 * u, -6 * u, 8 * u, 4 * u, p)
            c.restore()
        }
        if (moves) postInvalidateOnAnimation()
    }
}

/** Dashed outline for a seat nobody sits in. */
class Dashes(ctx: Context) : Drawable() {
    private val u = ctx.dp(1).toFloat()
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2.5f * u; color = C.INK; strokeCap = Paint.Cap.ROUND; pathEffect = DashPathEffect(floatArrayOf(6 * u, 7 * u), 0f) }
    override fun draw(c: Canvas) { val r = RectF(bounds).apply { inset(3 * u, 3 * u) }; c.drawRoundRect(r, 18 * u, 18 * u, p) }
    override fun setAlpha(a: Int) {}
    override fun setColorFilter(f: ColorFilter?) {}
    @Deprecated("platform") override fun getOpacity() = PixelFormat.TRANSLUCENT
}

private class TickBox(ctx: Context) : Drawable() {
    private val u = ctx.dp(1).toFloat(); private val off = Ticket(C.WHITE, u, 2.5f, 6f); private val on = Ticket(C.LIME, u, 2.5f, 6f)
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 4.5f * u; color = C.INK; strokeJoin = Paint.Join.ROUND; strokeCap = Paint.Cap.ROUND }
    private val ticked get() = state.contains(android.R.attr.state_checked)
    override fun getIntrinsicWidth() = (46 * u).toInt()
    override fun getIntrinsicHeight() = (36 * u).toInt()
    override fun isStateful() = true
    override fun onStateChange(s: IntArray): Boolean { invalidateSelf(); return true }
    override fun draw(c: Canvas) {
        (if (ticked) on else off).let { it.bounds = bounds; it.draw(c) }
        if (ticked) c.drawPath(Path().apply { moveTo(bounds.left + 13 * u, bounds.top + 17 * u); lineTo(bounds.left + 20 * u, bounds.top + 24 * u); lineTo(bounds.left + 32 * u, bounds.top + 10 * u) }, p)
    }
    override fun setAlpha(a: Int) {}
    override fun setColorFilter(f: ColorFilter?) {}
    @Deprecated("platform") override fun getOpacity() = PixelFormat.TRANSLUCENT
}

/** A yes/no rule with a line under it saying what it does. */
fun Screen.toggle(label: String, note: String, on: Boolean, onChange: (Boolean) -> Unit): View = CheckBox(act).apply {
    val s = SpannableStringBuilder(label).append("\n").append(note)
    s.setSpan(android.text.style.RelativeSizeSpan(1.18f), 0, label.length, 0)
    text = s; typeface = Fonts.body(act); textSize = 16f; setTextColor(C.INK); isChecked = on; textAlignment = View.TEXT_ALIGNMENT_VIEW_START
    background = null; buttonDrawable = null; setPadding(0, act.dp(4), 0, act.dp(4)); compoundDrawablePadding = act.dp(14)
    setCompoundDrawablesRelativeWithIntrinsicBounds(null, null, TickBox(act), null)
    setOnCheckedChangeListener { _, v -> onChange(v) }
}

fun Screen.slider(max: Int, value: Int, label: String, onChange: (Int) -> Unit): SeekBar = SeekBar(act).apply {
    val u = act.dp(1).toFloat()
    this.max = max; progress = value; contentDescription = label; minimumHeight = act.dp(48); splitTrack = false
    progressDrawable = object : Drawable() {
        private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = C.INK; strokeWidth = 5 * u; strokeCap = Paint.Cap.ROUND }
        override fun draw(c: Canvas) = c.drawLine(bounds.left.toFloat(), bounds.exactCenterY(), bounds.right.toFloat(), bounds.exactCenterY(), p)
        override fun setAlpha(a: Int) {}
        override fun setColorFilter(f: ColorFilter?) {}
        @Deprecated("platform") override fun getOpacity() = PixelFormat.TRANSLUCENT
    }
    thumb = object : Drawable() {
        private val t = Ticket(C.MUSTARD, u, 2.5f, 5f)
        override fun getIntrinsicWidth() = (30 * u).toInt()
        override fun getIntrinsicHeight() = (38 * u).toInt()
        override fun draw(c: Canvas) { t.bounds = bounds; t.draw(c) }
        override fun setAlpha(a: Int) {}
        override fun setColorFilter(f: ColorFilter?) {}
        @Deprecated("platform") override fun getOpacity() = PixelFormat.TRANSLUCENT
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
    background = Ticket(fill, act.dp(1).toFloat(), 2.5f, 5f); setPadding(act.dp(11), act.dp(4), act.dp(14), act.dp(7))
}

fun Screen.square(glyph: String, label: String, fill: Int = C.WHITE, enabled: Boolean = true, onTap: () -> Unit): Button =
    button(glyph, fill, 22, enabled, onTap).glyph(label).apply { minWidth = 0; minimumWidth = 0; minHeight = act.dp(48); minimumHeight = act.dp(48) }.size(50, 50)

/** Puppet and line of text while something slow happens. */
fun Screen.busy(s: String, color: Int = C.INK): View = column(PuppetView(act, C.PLAYERS[2], 2, true).size(110, 110).apply { (layoutParams as LinearLayout.LayoutParams).gravity = Gravity.CENTER },
    text(s, 18, color, bold = true).apply { textAlignment = View.TEXT_ALIGNMENT_CENTER; accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE }, pad = 8)

/** A ticket over the page. Tapping outside or going back closes it. */
fun Screen.sheet(build: (close: () -> Unit) -> LinearLayout) {
    shut()
    // The page below is out of reach for TalkBack too, and the area around the ticket is no nameless button
    act.root.getChildAt(0)?.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
    val shade = FrameLayout(act).apply { tag = "sheet"; setBackgroundColor(0xCC1C1633.toInt()); setOnClickListener { shut() }; importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO }
    val box = build { shut() }.apply { isClickable = true }
    val hold = scroll(FrameLayout(act).apply { addView(box, FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT, Gravity.CENTER)); setOnClickListener { shut() }; importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO })
    shade.addView(hold, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT).apply { val m = act.dp(22); setMargins(m, m, m, m) })
    act.root.addView(shade)
}
/** Closes an open sheet; false if there was none. */
fun Screen.shut(): Boolean {
    val s = act.root.findViewWithTag("sheet") ?: return false
    act.hideKeyboard(); act.root.removeView(s); act.root.getChildAt(0)?.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_AUTO
    return true
}

fun Screen.ask(question: String, note: String, yes: String, onYes: () -> Unit) = sheet { close ->
    panel(title(question, 30), text(note), button(yes, C.INK) { close(); onYes() }, button(T("app.cancel")) { close() }, gap = 14)
}
