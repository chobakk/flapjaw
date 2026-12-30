package com.flapjaw.game.ui

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.*
import android.graphics.drawable.Drawable
import android.os.SystemClock
import android.text.InputFilter
import android.text.InputType
import android.util.TypedValue
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.*
import com.flapjaw.game.audio.Sfx
import com.flapjaw.game.MainActivity
import com.flapjaw.game.T
import com.flapjaw.game.stage.Place
import com.flapjaw.game.stage.Show

/**
 * The look: a warm puppet theatre at night. Pages are dark, lit from above and edged with red velvet; whatever can be read or pressed
 * lies on something real: enamel tickets in a brass rim, cards of warm paper, dark velvet. One golden marquee ticket per page is the main action.
 * Text asks the ticket it lies on for its colour ([bright]), so ink never lands on the dark. Blur is only ever drawn once, into a bitmap.
 */
object C {
    const val INK = 0xFF1C1633.toInt()
    const val WHITE = 0xFFFFFFFF.toInt()
    const val TOMATO = 0xFFF0442C.toInt()
    const val MUSTARD = 0xFFF7B32B.toInt()
    const val TEAL = 0xFF12A594.toInt()
    const val PINK = 0xFFFF9EB5.toInt()
    const val SKY = 0xFFA9DDF3.toInt()
    const val LILAC = 0xFFB9A5F0.toInt()
    const val LIME = 0xFFB7D843.toInt()
    /** Text straight on the dark, and what paper is made of. */
    const val PAPER = 0xFFFFF6E3.toInt()
    /** Dark cloth for panels that let the stage shine through a little. */
    const val VELVET = 0xFF2B1A4A.toInt()
    const val NIGHT = 0xFF10081F.toInt()
    /** One per seat, all readable with INK text on top. */
    val PLAYERS = intArrayOf(0xFFFF6B52.toInt(), 0xFF2FBFAD.toInt(), MUSTARD, PINK, 0xFF6EC4EA.toInt(), LILAC, LIME, 0xFFFF9A3D.toInt())
}

fun mix(a: Int, b: Int, t: Float): Int {
    fun ch(s: Int): Int { val x = a ushr s and 255; return (x + ((b ushr s and 255) - x) * t + 0.5f).toInt() shl s }
    return ch(24) or ch(16) or ch(8) or ch(0)
}
fun lit(c: Int, t: Float) = mix(c, C.WHITE, t)
fun dim(c: Int, t: Float) = mix(c, C.NIGHT, t)
fun Int.alpha(a: Float) = this and 0xFFFFFF or ((a * 255).toInt() shl 24)
/** Whether ink reads better on it than paper white. */
fun bright(c: Int): Boolean {
    fun ch(s: Int) = Math.pow((c ushr s and 255) / 255.0, 2.2)
    return 0.2126 * ch(16) + 0.7152 * ch(8) + 0.0722 * ch(0) > 0.18
}

object Fonts {
    private val loaded = HashMap<String, Typeface>()
    /** The FD fonts draw 0-9 as Persian digits, so every number in the app follows the language. */
    private fun font(c: Context, latin: String, persian: String): Typeface {
        val f = if (T.code == "fa") persian else latin
        return loaded.getOrPut(f) { Typeface.createFromAsset(c.assets, "fonts/$f.ttf") }
    }
    fun display(c: Context) = font(c, "Lalezar", "LalezarFD")
    fun body(c: Context) = font(c, "Vazirmatn-Medium", "Vazirmatn-FD-Medium")
    fun bold(c: Context) = font(c, "Vazirmatn-Bold", "Vazirmatn-FD-Bold")
}

fun Context.dp(v: Float): Int = (v * resources.displayMetrics.density + 0.5f).toInt()
fun Context.dp(v: Int): Int = dp(v.toFloat())

/** Soft shadows and glows: one small blurred bitmap, stretched in nine pieces and tinted. */
object Soft {
    private const val N = 96
    private val bmp by lazy { Bitmap.createBitmap(N, N, Bitmap.Config.ALPHA_8).also { Canvas(it).drawRoundRect(32f, 32f, 64f, 64f, 9f, 9f, Paint(Paint.ANTI_ALIAS_FLAG).apply { maskFilter = BlurMaskFilter(17f, BlurMaskFilter.Blur.NORMAL) }) } }
    private val p = Paint(Paint.FILTER_BITMAP_FLAG); private val from = Rect(); private val to = RectF()
    private val x = FloatArray(4); private val y = FloatArray(4); private val at = intArrayOf(0, N / 2 - 1, N / 2 + 1, N)
    /** Reaches [ext] beyond the box. Main thread. */
    fun draw(c: Canvas, l: Float, t: Float, r: Float, b: Float, ext: Float, color: Int) {
        val k = minOf(ext * 1.5f, (r - l) / 2 + ext, (b - t) / 2 + ext)
        x[0] = l - ext; x[1] = x[0] + k; x[3] = r + ext; x[2] = x[3] - k; y[0] = t - ext; y[1] = y[0] + k; y[3] = b + ext; y[2] = y[3] - k
        p.color = color
        for (i in 0..2) for (j in 0..2) if (x[i + 1] > x[i] && y[j + 1] > y[j]) { from.set(at[i], at[j], at[i + 1], at[j + 1]); to.set(x[i], y[j], x[i + 1], y[j + 1]); c.drawBitmap(bmp, from, to, p) }
    }
    fun spot(c: Canvas, x: Float, y: Float, r: Float, color: Int) = draw(c, x - r * 0.15f, y - r * 0.15f, x + r * 0.15f, y + r * 0.15f, r * 0.85f, color)
}

/** What a drawable needs and never uses here. */
abstract class Drawn : Drawable() {
    override fun setAlpha(a: Int) {}
    override fun setColorFilter(f: ColorFilter?) {}
    @Deprecated("platform") override fun getOpacity() = PixelFormat.TRANSLUCENT
}

val BRASS = intArrayOf(0xFFFFF0B8.toInt(), 0xFFF0BE55.toInt(), 0xFFB87722.toInt(), 0xFFF3CB6E.toInt(), 0xFF8A5314.toInt())

/**
 * A ticket with a bite out of each corner. The fill decides what it is made of: white is a card of warm paper, dark is velvet, any other colour is
 * enamel in a brass rim. [shift] is how thick it is. [grand] puts a band of marquee bulbs around it, and now and then light runs over it.
 */
class Ticket(val fill: Int, private val u: Float, private val shift: Float = 3f, private val bite: Float = 8f, private val grand: Boolean = false, private val moves: Boolean = false) : Drawn() {
    val bright = bright(fill)
    private val paper = fill == C.WHITE
    private val face = if (paper) C.PAPER else fill
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeJoin = Paint.Join.ROUND }
    private val body = Path(); private val inner = Path(); private val gloss = Path(); private val line = Path()
    private var rimColor: Shader? = null; private var faceColor: Shader? = null; private var glossColor: Shader? = null; private var sweep: Shader? = null
    private val slide = Matrix(); private var bulbs = FloatArray(0); private val r = RectF()

    private fun shape(path: Path, by: Float) {
        val l = r.left + by; val t = r.top + by; val e = r.right - by; val m = r.bottom - by; val b = maxOf(0.5f, minOf(bite * u, r.height() / 3) - by * 0.15f)
        path.reset(); path.moveTo(l + b, t); path.lineTo(e - b, t)
        path.arcTo(e - b, t - b, e + b, t + b, 180f, -90f, false); path.lineTo(e, m - b)
        path.arcTo(e - b, m - b, e + b, m + b, 270f, -90f, false); path.lineTo(l + b, m)
        path.arcTo(l - b, m - b, l + b, m + b, 0f, -90f, false); path.lineTo(l, t + b)
        path.arcTo(l - b, t - b, l + b, t + b, 90f, -90f, false); path.close()
    }

    override fun onBoundsChange(b: Rect) {
        if (b.isEmpty) return
        r.set(b); r.inset(1.5f * u, 1.5f * u); r.bottom -= shift * u
        val rim = if (shift < 3f) 1.4f * u else 2f * u; val band = if (grand) rim + 8 * u else rim
        shape(body, 0f); shape(inner, band)
        val t = r.top; val m = r.bottom; val h = r.height()
        rimColor = LinearGradient(0f, t, r.width() * 0.12f, m, BRASS, floatArrayOf(0f, 0.22f, 0.55f, 0.78f, 1f), Shader.TileMode.CLAMP)
        faceColor = when {
            !bright -> LinearGradient(0f, t, 0f, m, lit(fill, 0.13f).alpha(0.94f), dim(fill, 0.35f).alpha(0.94f), Shader.TileMode.CLAMP)
            paper -> LinearGradient(0f, t, 0f, m, 0xFFFFFBF0.toInt(), 0xFFFBE8C6.toInt(), Shader.TileMode.CLAMP)
            else -> LinearGradient(0f, t, 0f, m, intArrayOf(lit(face, 0.30f), face, dim(face, 0.10f)), floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
        }
        // The shine ends in a shallow curve, like a lamp mirrored in enamel
        val deep = minOf(h * 0.46f, 30 * u)
        gloss.reset(); gloss.moveTo(r.left, t); gloss.lineTo(r.right, t); gloss.lineTo(r.right, t + deep * 0.7f); gloss.quadTo(r.centerX(), t + deep * 1.25f, r.left, t + deep * 0.7f); gloss.close()
        val inside = Path(); shape(inside, band + 1.2f * u); gloss.op(inside, Path.Op.INTERSECT)
        glossColor = LinearGradient(0f, t + band, 0f, t + band + deep, C.WHITE.alpha(if (!bright) 0.10f else 0.55f), C.WHITE.alpha(if (!bright) 0.02f else 0.08f), Shader.TileMode.CLAMP)
        line.reset(); if (h > 84 * u && !grand) shape(line, 6 * u)
        if (grand) {
            val w = 46 * u; sweep = LinearGradient(0f, 0f, w, w * 0.45f, intArrayOf(C.WHITE.alpha(0f), C.WHITE.alpha(0.75f), C.WHITE.alpha(0f)), null, Shader.TileMode.CLAMP)
            val i = rim + 4 * u; val x0 = r.left + i; val x1 = r.right - i; val y0 = t + i; val y1 = m - i; val e = minOf(bite * u, h / 3) + 6 * u
            val at = ArrayList<Float>()
            fun side(from: Float, to: Float, put: (Float) -> Unit) { val n = maxOf(1, (kotlin.math.abs(to - from) / (15 * u)).toInt()); for (k in 0..n) put(from + (to - from) * k / n) }
            side(x0 + e, x1 - e) { at += it; at += y0 }; side(y0 + e, y1 - e) { at += x1; at += it }; side(x1 - e, x0 + e) { at += it; at += y1 }; side(y1 - e, y0 + e) { at += x0; at += it }
            bulbs = at.toFloatArray()
        }
    }

    private fun Canvas.fill(path: Path, color: Int, s: Shader? = null) { p.style = Paint.Style.FILL; p.shader = s; p.color = color; drawPath(path, p); p.shader = null }
    private fun Canvas.edge(path: Path, w: Float, color: Int) { p.style = Paint.Style.STROKE; p.strokeWidth = w; p.color = color; drawPath(path, p) }

    override fun draw(c: Canvas) {
        if (r.isEmpty) return
        // Out of use: the lamp behind the enamel is off
        val off = (callback as? View)?.isEnabled == false
        val picked = state.contains(android.R.attr.state_selected); val small = shift < 3f; val far = if (small) 5 * u else 11 * u
        if (picked) Soft.draw(c, r.left, r.top, r.right, r.bottom, 13 * u, lit(face, 0.35f).alpha(0.95f))
        else if (grand && !off) Soft.draw(c, r.left, r.top, r.right, r.bottom, 15 * u, C.MUSTARD.alpha(0.55f))
        Soft.draw(c, r.left + u, r.top + 3 * u, r.right - u, r.bottom + shift * u + 2 * u, far, C.NIGHT.alpha(if (small) 0.5f else 0.7f))
        if (shift > 0) {
            val side = if (paper) 0xFFB98B52.toInt() else if (!bright) C.NIGHT else dim(face, 0.52f)
            c.save(); c.translate(0f, shift * u); c.edge(body, 1.6f * u, C.NIGHT.alpha(0.55f)); c.fill(body, dim(side, 0.25f)); c.translate(0f, -shift * u * 0.5f); c.fill(body, side); c.restore()
        }
        c.fill(body, C.WHITE, rimColor)
        if (grand) { c.edge(inner, 14 * u, 0xFF6E1420.toInt()); c.edge(body, 1.8f * u, BRASS[1]) }
        if (off) c.fill(inner, 0xFF7D6E99.toInt()) else c.fill(inner, C.WHITE, faceColor)
        c.edge(inner, u, dim(face, 0.55f).alpha(0.55f))
        if (!paper && !off) c.fill(gloss, C.WHITE, glossColor)
        if (!line.isEmpty) c.edge(line, u, if (bright) dim(if (paper) BRASS[2] else face, 0.2f).alpha(0.32f) else BRASS[1].alpha(0.35f))
        if (picked) c.edge(body, 2.5f * u, C.WHITE)
        if (off) c.fill(body, C.NIGHT.alpha(0.35f)) else if (grand) lights(c)
    }

    private fun lights(c: Canvas) {
        val now = if (moves) SystemClock.uptimeMillis() else 0L; val beat = (now / 420 % 2).toInt()
        p.style = Paint.Style.FILL
        for (i in 0 until bulbs.size / 2) {
            val x = bulbs[2 * i]; val y = bulbs[2 * i + 1]; val on = !moves || i % 2 == beat
            if (on) Soft.spot(c, x, y, 7 * u, 0xFFFFC94A.toInt().alpha(0.8f))
            p.color = if (on) 0xFFFFF6CF.toInt() else 0xFFB9792E.toInt(); c.drawCircle(x, y, 2.3f * u, p)
        }
        if (!moves) return
        val run = now % 4200; val v = callback as? View ?: return
        if (run < 700 && bright) {
            slide.setTranslate(r.left - 60 * u + (r.width() + 120 * u) * run / 700f, r.top); sweep!!.setLocalMatrix(slide); c.fill(inner, C.WHITE, sweep); v.postInvalidateOnAnimation()
        } else v.postInvalidateDelayed(minOf(420 - now % 420, 4200 - run))
    }
    override fun isStateful() = true
    override fun onStateChange(s: IntArray): Boolean { invalidateSelf(); return true }
}

/** Lies on paper or bright enamel, so its text should be ink. */
fun View.onPaper(): Boolean { var v: Any? = this; while (v is View) { (v.background as? Ticket)?.let { return it.bright }; v = v.parent }; return false }

/** Text whose colour follows what it lies on, unless it was given one. [whole] keeps long words in one piece by making them smaller. */
class Words(ctx: Context, private val auto: Boolean, private val whole: Boolean) : TextView(ctx) {
    private var size = 0f
    override fun onAttachedToWindow() {
        super.onAttachedToWindow(); if (!auto) return
        val paper = onPaper(); val u = resources.displayMetrics.density
        setTextColor(if (paper) C.INK else C.PAPER); if (paper) setShadowLayer(0f, 0f, 0f, 0) else setShadowLayer(4 * u, 0f, 1.5f * u, C.NIGHT.alpha(0.9f))
    }
    override fun onMeasure(w: Int, h: Int) {
        if (size == 0f) size = textSize
        if (whole && MeasureSpec.getMode(w) != MeasureSpec.UNSPECIFIED) wholeWords(size, MeasureSpec.getSize(w) - paddingLeft - paddingRight)
        super.onMeasure(w, h)
    }
}

/** A long name or a large text setting would break words in two; smaller letters read better. [size] is the wanted size in pixels. */
private fun TextView.wholeWords(size: Float, room: Int) {
    val p = Paint(paint).apply { textSize = size }; val widest = text.split(' ').maxOf { p.measureText(it) }
    val fit = if (widest > room) maxOf(size * room / widest * 0.98f, minOf(size, context.dp(12).toFloat())) else size
    if (kotlin.math.abs(fit - textSize) > 0.5f) setTextSize(TypedValue.COMPLEX_UNIT_PX, fit)
}

/** Rows and columns let shadows out, so whatever is larger inside than outside has to keep to its own edges: [up] above and below, or else on the sides. */
fun <V : View> V.trimmed(up: Boolean): V = apply { addOnLayoutChangeListener { v, l, t, r, b, _, _, _, _ -> val w = r - l; val h = b - t; v.clipBounds = if (up) Rect(-w, 0, 2 * w, h) else Rect(0, -h, w, 2 * h) } }

/** Gives way under the finger and springs back. */
fun <V : View> V.springy(): V = apply {
    val moves = context.moves(); val down = context.dp(3).toFloat()
    setOnTouchListener { v, e ->
        if (v.isClickable && v.isEnabled) when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> if (moves) v.animate().scaleX(0.965f).scaleY(0.93f).translationY(down).setStartDelay(0).setDuration(60).setInterpolator(DecelerateInterpolator()) else v.translationY = down
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> if (moves) v.animate().scaleX(1f).scaleY(1f).translationY(0f).setStartDelay(0).setDuration(300).setInterpolator(OvershootInterpolator(3.5f)) else v.translationY = 0f
        }
        false
    }
}
fun View.buzz() { performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY) }

/** A full-window page. build() is called each time it is shown, so read state there and call refresh() on change. */
abstract class Screen(val act: MainActivity) {
    abstract val color: Int
    abstract fun content(): View
    /** Whether the menu tune goes with this page. */
    open val music get() = true
    /** What the 3D theatre shows behind this page, and the empty view in the page where its cast belongs. */
    open val show: Show get() = Show(Place.DRESSING, color, calm = true)
    protected var spot: View? = null
    /** The page's film: the cinema hangs its screen there. */
    var filmView: View? = null
    private var frame: FrameLayout? = null
    private fun fill(f: FrameLayout, from: Int) {
        spot = null; filmView = null; f.background = if (act.world.view == null) Backdrop(act, color) else Scrim(show.calm)
        val page = content(); f.addView(page, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT)); act.world.show(show, spot, filmView)
        if (from != 0 && act.moves()) enter(page, from)
    }
    var visible = false; private set
    /** [from]: the side the page comes from, 1 going on, -1 going back. */
    fun build(from: Int = 1): View = FrameLayout(act).also { frame = it; fill(it, from) }
    /** [from] 0 redraws in place, 1 brings the page in like a new one. */
    fun refresh(from: Int = 0) { val f = frame ?: return; if (visible) { act.hideKeyboard(); f.removeAllViews(); fill(f, from); act.tune() } }
    /** Tells the 3D theatre that the cast changed while the page stayed. */
    fun cue() { if (visible) act.world.show(show, spot, filmView) }
    /** Room for the 3D cast, or the [flat] picture where there is no 3D. */
    fun onStage(flat: () -> View): View = if (act.world.view == null) flat() else View(act).also { spot = it; it.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO }

    /** The pieces of a page arrive one after the other. They can be tapped on their way. */
    private fun enter(page: View, from: Int) {
        if (from > 0) Sfx.play(Sfx.Kind.WHOOSH)
        val all = ArrayList<View>()
        fun pieces(v: View) {
            val opens = v is ViewGroup && v.background == null && v.childCount > 0 && (v is ScrollView || v is LinearLayout && v.orientation == LinearLayout.VERTICAL || (v is Slot || v.javaClass == FrameLayout::class.java) && v.childCount == 1)
            if (opens) for (i in 0 until (v as ViewGroup).childCount) pieces(v.getChildAt(i)) else if (v.visibility == View.VISIBLE && v.alpha > 0f) all += v
        }
        pieces(page); val x = act.dp(26f * from * if (T.rtl) -1 else 1).toFloat(); val y = act.dp(14).toFloat()
        // Without a layer: a long list or text would become one picture of 35,000 lines, and some phones die of that
        all.forEachIndexed { i, v -> val a = v.alpha
            v.alpha = 0f; v.translationX = x; v.translationY = y
            v.animate().alpha(a).translationX(0f).translationY(0f).setStartDelay(minOf(i, 9) * 26L).setDuration(260).setInterpolator(DecelerateInterpolator(2f))
        }
    }
    fun shown() { visible = true; onShow() }
    fun hide() { if (visible) { visible = false; onHide() } }
    open fun onShow() {}
    open fun onHide() {}
    /** Popped for good. */
    open fun closed() {}
    open fun paused() {}
    /** Return true if handled. */
    open fun backPressed() = false

    // ---- building blocks ----
    /** What is null is left out. */
    fun column(vararg v: View?, gap: Int = 14, pad: Int = 20): LinearLayout = LinearLayout(act).apply {
        orientation = LinearLayout.VERTICAL; val p = act.dp(pad); setPadding(p, p, p, p); clipChildren = false; clipToPadding = false
        v.filterNotNull().forEachIndexed { i, x -> addView(x, (x.layoutParams as? LinearLayout.LayoutParams ?: LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT)).apply { if (i > 0) topMargin = act.dp(gap) }) }
    }
    fun row(vararg v: View?, gap: Int = 10, even: Boolean = false): LinearLayout = LinearLayout(act).apply {
        setGravity(Gravity.CENTER_VERTICAL); clipChildren = false; clipToPadding = false
        v.filterNotNull().forEachIndexed { i, x -> addView(x, (x.layoutParams as? LinearLayout.LayoutParams ?: LinearLayout.LayoutParams(if (even) 0 else WRAP_CONTENT, WRAP_CONTENT, if (even) 1f else 0f)).apply { if (i > 0) marginStart = act.dp(gap) }) }
    }
    fun scroll(v: View): ScrollView = ScrollView(act).trimmed(up = true).apply { isFillViewport = true; isVerticalScrollBarEnabled = false; isVerticalFadingEdgeEnabled = true; setFadingEdgeLength(act.dp(22)); addView(v) }
    fun <V : View> V.size(w: Int = MATCH_PARENT, h: Int = WRAP_CONTENT, weight: Float = 0f): V = apply {
        layoutParams = LinearLayout.LayoutParams(if (w > 0) act.dp(w) else w, if (h > 0) act.dp(h) else h, weight)
    }
    fun <V : View> V.fill(): V = apply { layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f) }
    fun <V : View> V.stretch(): V = apply { layoutParams = LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f) }
    fun gap(): View = View(act).fill()

    /** Text without a colour takes the one that reads best on what it lies on. */
    fun title(s: String, sp: Int = 44, color: Int = 0): TextView = Words(act, color == 0, true).apply {
        text = s; typeface = Fonts.display(act); setTextColor(color); setTextSize(TypedValue.COMPLEX_UNIT_SP, sp.toFloat()); setLineSpacing(0f, 0.82f); includeFontPadding = false
        textAlignment = View.TEXT_ALIGNMENT_VIEW_START
    }
    fun text(s: String, sp: Int = 17, color: Int = 0, bold: Boolean = false): TextView = Words(act, color == 0, false).apply {
        text = s; typeface = if (bold) Fonts.bold(act) else Fonts.body(act); setTextColor(color); setTextSize(TypedValue.COMPLEX_UNIT_SP, sp.toFloat()); textAlignment = View.TEXT_ALIGNMENT_VIEW_START
    }
    /** Ticket button. Use one fill == C.INK button per screen for the main action: it turns to gold, large ones with bulbs around them. The rest C.WHITE. */
    fun button(label: String, fill: Int = C.WHITE, sp: Int = 22, enabled: Boolean = true, sound: Sfx.Kind? = Sfx.Kind.TAP, icon: Int = -1, onTap: () -> Unit): Button = Button(act).apply {
        val main = fill == C.INK; val grand = main && sp >= 24
        text = label; setAllCaps(false); typeface = Fonts.display(act); setTextSize(TypedValue.COMPLEX_UNIT_SP, sp.toFloat()); includeFontPadding = false; setLineSpacing(0f, 0.9f)
        setTextColor(ColorStateList(arrayOf(intArrayOf(-android.R.attr.state_enabled), intArrayOf()), intArrayOf(0xFFD9CFE8.toInt(), if (main || bright(fill)) C.INK else C.PAPER))); background = Ticket(if (main) C.MUSTARD else fill, act.dp(1).toFloat(), if (grand) 5f else 4f, if (grand) 11f else 8f, grand, act.moves() && enabled); stateListAnimator = null
        val h = act.dp(if (grand) 66 else 56); minHeight = h; minimumHeight = h
        if (grand) setPadding(act.dp(20), act.dp(13), act.dp(20), act.dp(17)) else setPadding(act.dp(18), act.dp(8), act.dp(18), act.dp(12))
        if (icon >= 0 && !wordy) sign(icon, if (grand) 32 else 26)
        isEnabled = enabled
        isSoundEffectsEnabled = false; setOnClickListener { sound?.let(Sfx::play); buzz(); onTap() }; springy()
    }
    fun input(hint: String, value: String = "", max: Int = 16, onChange: (String) -> Unit): EditText = EditText(act).apply {
        this.hint = hint; setText(value); setSelection(text.length); typeface = Fonts.body(act); setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f); setTextColor(C.INK); setHintTextColor(0x991C1633.toInt())
        background = Ticket(C.WHITE, act.dp(1).toFloat()); minHeight = act.dp(54); setPadding(act.dp(16), act.dp(8), act.dp(16), act.dp(11))
        filters = arrayOf(InputFilter.LengthFilter(max)); inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS; maxLines = 1
        addTextChangedListener(object : android.text.TextWatcher {
            override fun afterTextChanged(s: android.text.Editable) = onChange(s.toString())
            override fun beforeTextChanged(s: CharSequence, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence, a: Int, b: Int, c: Int) {}
        })
    }
    /** Ticket-shaped panel for grouped content. */
    fun panel(vararg v: View?, fill: Int = C.WHITE, gap: Int = 8): LinearLayout = column(*v, gap = gap, pad = 16).apply { background = Ticket(fill, act.dp(1).toFloat()); setPadding(paddingLeft, paddingTop, paddingRight, paddingBottom + act.dp(2)); springy() }
    /** Pick one of a few options; the chosen one is lit. */
    fun choice(labels: List<String>, selected: Int, onPick: (Int) -> Unit): LinearLayout =
        row(*labels.mapIndexed { i, l -> button(l, if (i == selected) C.MUSTARD else C.VELVET, 17, sound = Sfx.Kind.TOGGLE) { onPick(i) }.apply {
            isSelected = i == selected; setPadding(act.dp(6), act.dp(8), act.dp(6), act.dp(12))
            wholeWords(textSize, (act.resources.displayMetrics.widthPixels - act.dp(40)) / labels.size - act.dp(21))
        } }.toTypedArray(), gap = 8, even = true)
    /** A sign beside the words, in their colour, or [above] them. */
    fun Button.sign(kind: Int, size: Int = 26, above: Boolean = false): Button = apply {
        val g = Glyph(kind, currentTextColor.let { if (isEnabled) it else C.INK }, act.dp(1).toFloat(), size.toFloat(), 0f); compoundDrawablePadding = act.dp(if (above) 4 else 10)
        if (above) setCompoundDrawablesRelativeWithIntrinsicBounds(null, g, null, null) else setCompoundDrawablesRelativeWithIntrinsicBounds(g, null, null, null)
    }
    /** A sign instead of words, in a box of fixed size; so it doesn't grow with the text size. */
    fun icon(kind: Int, label: String, fill: Int = C.WHITE, enabled: Boolean = true, size: Float = 22f, sound: Sfx.Kind? = Sfx.Kind.TAP, onTap: () -> Unit): Button = button("", fill, enabled = enabled, sound = sound, onTap = onTap).apply {
        contentDescription = label; minWidth = 0; minimumWidth = 0; setPadding(0, 0, 0, 0); foreground = Glyph(kind, if (fill == C.INK || bright(fill)) C.INK else C.PAPER, act.dp(1).toFloat(), size) }.size(56, 56)
    fun back(): View = icon(Glyph.BACK, T("app.back"), size = 26f, sound = null) { act.onBackPressed() }
    /** Back arrow plus title. */
    fun bar(s: String): View = row(back(), title(s, 34).stretch(), gap = 14)
    /** The mascot says something short. It stays when the page changes, and a tap sends it away. */
    fun toast(s: String) {
        if (!act.front) return Toast.makeText(act, s, Toast.LENGTH_LONG).show()
        val host = act.root.parent as ViewGroup; host.findViewWithTag("toast")?.let { host.removeView(it) }
        val v = row(PuppetView(act, C.TOMATO, 1, spot = false).apply { jaw = 0.8f }.size(44, 44), text(s, 16, C.PAPER, bold = true).stretch(), gap = 8).apply {
            tag = "toast"; background = Ticket(C.VELVET, act.dp(1).toFloat(), 4f); setPadding(act.dp(12), act.dp(10), act.dp(16), act.dp(14)); layoutDirection = act.root.layoutDirection; accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE }
        fun gone() { if (v.parent != null) host.removeView(v) }
        v.setOnClickListener { gone() }; v.postDelayed({ if (!act.moves()) gone() else v.animate().alpha(0f).setStartDelay(0).setDuration(200).withEndAction { gone() } }, 3500)
        // Above the main action of a page, which stays in reach
        host.addView(v, FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT, Gravity.BOTTOM).apply { val m = act.dp(20); setMargins(m, m, m, act.dp(24 + 84)) })
        if (act.moves()) { v.translationY = act.dp(24).toFloat(); v.alpha = 0f; v.animate().translationY(0f).alpha(1f).setDuration(260).setInterpolator(OvershootInterpolator()) }
    }
}
