package com.flapjaw.game.ui

import android.content.Context
import android.graphics.*
import android.graphics.drawable.Drawable
import android.graphics.drawable.InsetDrawable
import android.text.InputFilter
import android.text.InputType
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.*
import com.flapjaw.game.audio.Sfx
import com.flapjaw.game.MainActivity
import com.flapjaw.game.T
import com.flapjaw.game.stage.Place
import com.flapjaw.game.stage.Show

/**
 * The look: hand-painted cinema billboard. One flat saturated colour fills each screen, ink outlines,
 * colour printed slightly off its outline, controls shaped like admission tickets. No gradients, blurs or grey.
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
    /** One per seat, all readable with INK text on top. */
    val PLAYERS = intArrayOf(0xFFFF6B52.toInt(), 0xFF2FBFAD.toInt(), MUSTARD, PINK, 0xFF6EC4EA.toInt(), LILAC, LIME, 0xFFFF9A3D.toInt())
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

/** Ticket stub: rectangle with a bite out of each corner, ink outline, fill printed off-register. */
class Ticket(private val fill: Int, private val u: Float, private val shift: Float = 3f, private val bite: Float = 8f) : Drawable() {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    override fun draw(c: Canvas) {
        val r = RectF(bounds).apply { inset(u * 1.5f, u * 1.5f); right -= shift * u; bottom -= shift * u }
        val b = minOf(bite * u, r.height() / 3)
        path.reset()
        path.moveTo(r.left + b, r.top); path.lineTo(r.right - b, r.top)
        path.arcTo(r.right - b, r.top - b, r.right + b, r.top + b, 180f, -90f, false)
        path.lineTo(r.right, r.bottom - b)
        path.arcTo(r.right - b, r.bottom - b, r.right + b, r.bottom + b, 270f, -90f, false)
        path.lineTo(r.left + b, r.bottom)
        path.arcTo(r.left - b, r.bottom - b, r.left + b, r.bottom + b, 0f, -90f, false)
        path.lineTo(r.left, r.top + b)
        path.arcTo(r.left - b, r.top - b, r.left + b, r.top + b, 90f, -90f, false)
        path.close()
        p.style = Paint.Style.FILL; p.color = fill
        c.save(); c.translate(shift * u, shift * u); c.drawPath(path, p); c.restore()
        p.style = Paint.Style.STROKE; p.strokeWidth = 2.5f * u; p.strokeJoin = Paint.Join.ROUND; p.color = C.INK
        c.drawPath(path, p)
    }
    override fun setAlpha(a: Int) { p.alpha = a }
    override fun setColorFilter(f: ColorFilter?) { p.colorFilter = f }
    @Deprecated("platform") override fun getOpacity() = PixelFormat.TRANSLUCENT
}

/** A full-window page. build() is called each time it is shown, so read state there and call refresh() on change. */
abstract class Screen(val act: MainActivity) {
    abstract val color: Int
    abstract fun content(): View
    /** Whether the menu tune goes with this page. */
    open val music get() = true
    /** What the 3D theatre shows behind this page, and the empty view in the page where its cast belongs. */
    open val show: Show get() = Show(Place.DRESSING, color, calm = true)
    protected var spot: View? = null
    private var frame: FrameLayout? = null
    private fun fill(f: FrameLayout) { spot = null; if (act.world.view == null) f.setBackgroundColor(color); f.addView(content(), FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT)); act.world.show(show, spot) }
    var visible = false; private set
    fun build(): View = FrameLayout(act).also { frame = it; fill(it) }
    fun refresh() { val f = frame ?: return; if (visible) { act.hideKeyboard(); f.removeAllViews(); fill(f); act.tune() } }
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
    fun column(vararg v: View, gap: Int = 14, pad: Int = 20): LinearLayout = LinearLayout(act).apply {
        orientation = LinearLayout.VERTICAL; val p = act.dp(pad); setPadding(p, p, p, p)
        v.forEachIndexed { i, x -> addView(x, (x.layoutParams as? LinearLayout.LayoutParams ?: LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT)).apply { if (i > 0) topMargin = act.dp(gap) }) }
    }
    fun row(vararg v: View, gap: Int = 10, even: Boolean = false): LinearLayout = LinearLayout(act).apply {
        setGravity(Gravity.CENTER_VERTICAL)
        v.forEachIndexed { i, x -> addView(x, (x.layoutParams as? LinearLayout.LayoutParams ?: LinearLayout.LayoutParams(if (even) 0 else WRAP_CONTENT, WRAP_CONTENT, if (even) 1f else 0f)).apply { if (i > 0) marginStart = act.dp(gap) }) }
    }
    fun scroll(v: View): ScrollView = ScrollView(act).apply { isFillViewport = true; isVerticalScrollBarEnabled = false; addView(v) }
    fun <V : View> V.size(w: Int = MATCH_PARENT, h: Int = WRAP_CONTENT, weight: Float = 0f): V = apply {
        layoutParams = LinearLayout.LayoutParams(if (w > 0) act.dp(w) else w, if (h > 0) act.dp(h) else h, weight)
    }
    fun <V : View> V.fill(): V = apply { layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f) }
    fun <V : View> V.stretch(): V = apply { layoutParams = LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f) }
    fun gap(): View = View(act).fill()

    /** A long name or a large text setting would break words in two; smaller letters read better. [size] is the wanted size in pixels. */
    private fun TextView.wholeWords(size: Float, room: Int) {
        val p = Paint(paint).apply { textSize = size }; val widest = text.split(' ').maxOf { p.measureText(it) }
        val fit = if (widest > room) maxOf(size * room / widest * 0.98f, minOf(size, act.dp(12).toFloat())) else size
        if (kotlin.math.abs(fit - textSize) > 0.5f) setTextSize(TypedValue.COMPLEX_UNIT_PX, fit)
    }
    fun title(s: String, sp: Int = 44, color: Int = C.INK): TextView = object : TextView(act) {
        private var size = 0f
        override fun onMeasure(w: Int, h: Int) {
            if (size == 0f) size = textSize
            if (MeasureSpec.getMode(w) != MeasureSpec.UNSPECIFIED) wholeWords(size, MeasureSpec.getSize(w) - paddingLeft - paddingRight)
            super.onMeasure(w, h)
        }
    }.apply {
        text = s; typeface = Fonts.display(act); setTextColor(color); setTextSize(TypedValue.COMPLEX_UNIT_SP, sp.toFloat()); setLineSpacing(0f, 0.82f); includeFontPadding = false
        textAlignment = View.TEXT_ALIGNMENT_VIEW_START
    }
    fun text(s: String, sp: Int = 17, color: Int = C.INK, bold: Boolean = false): TextView = TextView(act).apply {
        text = s; typeface = if (bold) Fonts.bold(act) else Fonts.body(act); setTextColor(color); setTextSize(TypedValue.COMPLEX_UNIT_SP, sp.toFloat()); textAlignment = View.TEXT_ALIGNMENT_VIEW_START
    }
    /** Ticket button. Use one fill == C.INK button per screen for the main action; the rest C.WHITE. */
    fun button(label: String, fill: Int = C.WHITE, sp: Int = 22, enabled: Boolean = true, onTap: () -> Unit): Button = Button(act).apply {
        text = label; setAllCaps(false); typeface = Fonts.display(act); setTextSize(TypedValue.COMPLEX_UNIT_SP, sp.toFloat()); includeFontPadding = false
        setTextColor(if (fill == C.INK) C.WHITE else C.INK); background = Ticket(fill, act.dp(1).toFloat()); stateListAnimator = null
        minHeight = act.dp(56); minimumHeight = act.dp(56); setPadding(act.dp(18), act.dp(8), act.dp(20), act.dp(10))
        isEnabled = enabled; alpha = if (enabled) 1f else 0.45f
        isSoundEffectsEnabled = false; setOnClickListener { Sfx.play(Sfx.Kind.TAP); onTap() }
        setOnTouchListener { v, e -> when (e.action) { MotionEvent.ACTION_DOWN -> { v.translationX = act.dp(2).toFloat(); v.translationY = act.dp(2).toFloat() }; MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> { v.translationX = 0f; v.translationY = 0f } }; false }
    }
    fun input(hint: String, value: String = "", max: Int = 16, onChange: (String) -> Unit): EditText = EditText(act).apply {
        this.hint = hint; setText(value); setSelection(text.length); typeface = Fonts.body(act); setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f); setTextColor(C.INK); setHintTextColor(0x991C1633.toInt())
        background = Ticket(C.WHITE, act.dp(1).toFloat()); minHeight = act.dp(52); setPadding(act.dp(16), act.dp(8), act.dp(16), act.dp(10))
        filters = arrayOf(InputFilter.LengthFilter(max)); inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS; maxLines = 1
        addTextChangedListener(object : android.text.TextWatcher {
            override fun afterTextChanged(s: android.text.Editable) = onChange(s.toString())
            override fun beforeTextChanged(s: CharSequence, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence, a: Int, b: Int, c: Int) {}
        })
    }
    /** Ticket-shaped panel for grouped content. */
    fun panel(vararg v: View, fill: Int = C.WHITE, gap: Int = 8): LinearLayout = column(*v, gap = gap, pad = 16).apply { background = Ticket(fill, act.dp(1).toFloat()) }
    /** Pick one of a few options; the chosen one is ink. */
    fun choice(labels: List<String>, selected: Int, onPick: (Int) -> Unit): LinearLayout =
        row(*labels.mapIndexed { i, l -> button(l, if (i == selected) C.INK else C.WHITE, 17) { onPick(i) }.apply {
            isSelected = i == selected; setPadding(act.dp(6), act.dp(8), act.dp(9), act.dp(10))
            wholeWords(textSize, (act.resources.displayMetrics.widthPixels - act.dp(40)) / labels.size - act.dp(21))
        } }.toTypedArray(), gap = 6, even = true)
    /** A sign instead of words, in a box of fixed size; so it doesn't grow with the text size. */
    fun Button.glyph(label: String, size: Int = 22): Button = apply { contentDescription = label; setTextSize(TypedValue.COMPLEX_UNIT_DIP, size.toFloat()); setPadding(0, 0, act.dp(3), act.dp(4)) }
    fun back(): View = button(if (T.rtl) "→" else "←") { act.onBackPressed() }.glyph(T("app.back")).size(56, 56)
    /** Back arrow plus title. */
    fun bar(s: String): View = row(back(), title(s, 34).stretch(), gap = 14)
    fun toast(s: String) = Toast.makeText(act, s, Toast.LENGTH_LONG).show()
}
