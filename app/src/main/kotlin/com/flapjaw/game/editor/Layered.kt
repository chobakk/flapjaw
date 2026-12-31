package com.flapjaw.game.editor

import android.content.Context
import android.graphics.*
import android.net.Uri
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.*
import com.flapjaw.game.MainActivity
import com.flapjaw.game.T
import com.flapjaw.game.audio.*
import com.flapjaw.game.model.Clip
import com.flapjaw.game.model.Role
import com.flapjaw.game.stage.Place
import com.flapjaw.game.stage.Show
import com.flapjaw.game.ui.*
import java.io.File
import kotlin.concurrent.thread

/** A screen that can lay a sheet or a progress card over its page. */
abstract class Layered(act: MainActivity) : Screen(act) {
    override val music get() = false
    /** Out of focus: videos and voices need the phone's power here. */
    override val show: Show get() = Show(Place.CINEMA, color, calm = true)
    /** A [task] is running. */
    protected var atWork = false; private set(on) { field = on; cue() }
    private var layer: FrameLayout? = null
    private var shade: View? = null
    private var stopJob: (() -> Unit)? = null
    private var canStop = true
    abstract fun page(): View
    final override fun content(): View = FrameLayout(act).also { layer = it; shade = null; it.addView(page(), FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT)) }

    fun sheet(box: View) {
        closeSheet(); val l = layer ?: return
        l.getChildAt(0).importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        val s = FrameLayout(act).apply { setBackgroundColor(C.NIGHT.alpha(0.82f)); isClickable = true; importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO }
        s.addView(scroll(FrameLayout(act).apply { addView(box, FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT, Gravity.CENTER).apply { val m = act.dp(16); setMargins(m, m, m, m) }) }))
        shade = s; l.addView(s); box.drop(); if (act.moves()) { s.alpha = 0f; s.animate().alpha(1f).setDuration(140) }
    }
    fun closeSheet() {
        shade?.let { act.hideKeyboard(); layer?.removeView(it); layer?.getChildAt(0)?.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_AUTO }; shade = null
    }
    fun confirm(question: String, yes: String, onYes: () -> Unit) =
        sheet(panel(title(question, 28), button(yes, C.INK) { closeSheet(); onYes() }, button(T("app.cancel")) { closeSheet() }, gap = 14))

    /** Goes on when the edits are [kept]; asks first when the phone is so full that they aren't. */
    protected fun leave(kept: Boolean, go: () -> Unit) = if (kept) go() else confirm(T("own.lose_ask"), T("own.lose_yes"), go)

    /**
     * Runs [work] off the main thread under a progress card with a cancel button. It reports (what it is doing, 0..1), and
     * that call throws [Cancelled] once the player has had enough. [then] gets null as result when it failed.
     * Work that must not be left half known, like saving, is not [stoppable].
     */
    fun <R : Any> task(label: String, work: (step: (String, Float) -> Unit) -> R, stoppable: Boolean = true, then: (R?, Throwable?) -> Unit) {
        val say = text(label, 19, bold = true); val bar = Bar(act)
        var off = false; canStop = stoppable; atWork = true
        sheet(panel(*listOfNotNull(say, bar.size(h = 28), if (stoppable) button(T("app.cancel")) { stopJob?.invoke() } else null).toTypedArray(), gap = 16))
        stopJob = { off = true; stopJob = null; atWork = false; closeSheet() }
        var last = 0L
        thread(name = "clip work", priority = Thread.NORM_PRIORITY - 1) {
            var r: R? = null; var bad: Throwable? = null
            // OutOfMemoryError is expected here on small phones with long clips, so catch more than exceptions
            try { r = work { s, f ->
                if (off) throw Cancelled()
                val now = System.nanoTime()
                if (now - last > 50_000_000) { last = now; act.runOnUiThread { say.text = s; bar.part = f } }
            } } catch (e: Throwable) { bad = e; if (e !is Cancelled) android.util.Log.w("flapjaw", "clip work", e) }
            act.runOnUiThread { if (!off) { stopJob = null; atWork = false; closeSheet(); then(r, bad) } }
        }
    }

    override fun backPressed(): Boolean {
        stopJob?.let { if (canStop) it(); return true }
        if (shade != null) { closeSheet(); return true }
        return false
    }
    override fun closed() { stopJob?.invoke() }

    /** Less padding, for several buttons in a row. */
    fun Button.snug(): Button = apply { setPadding(act.dp(6), act.dp(6), act.dp(9), act.dp(9)) }
    fun LinearLayout.snug(): LinearLayout = apply { for (i in 0 until childCount) (getChildAt(i) as? Button)?.snug() }

    /** Label, minus, value, plus. One tap is a tenth of a second; holding repeats. */
    fun stepper(label: String, less: String, more: String, value: () -> String, onStep: (Int) -> Unit): Pair<View, () -> Unit> {
        val v = text(value(), 19, bold = true).apply { gravity = Gravity.CENTER; textAlignment = View.TEXT_ALIGNMENT_GRAVITY; minWidth = act.dp(76) }
        fun b(kind: Int, desc: String, by: Int) = icon(kind, desc) { onStep(by); v.text = value() }.apply {
            setOnLongClickListener { b -> b.postOnAnimation(object : Runnable { override fun run() { if (b.isPressed && b.isAttachedToWindow) { onStep(by); v.text = value(); b.postDelayed(this, 60) } } }); true }
        }
        return row(text(label, 17, bold = true).stretch(), b(Glyph.MINUS, less, -100), v, b(Glyph.PLUS, more, 100), gap = 6) to { v.text = value() }
    }
}

/** Progress as a tube that fills with light. */
class Bar(ctx: Context) : View(ctx) {
    var part = 0f; set(v) { field = v.coerceIn(0f, 1f); invalidate() }
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }; private val u = ctx.dp(1).toFloat()
    override fun onDraw(c: Canvas) {
        val y = height / 2f; val a = 9 * u; val b = width - 9 * u; val from = if (layoutDirection == LAYOUT_DIRECTION_RTL) b else a
        p.color = BRASS[2]; p.strokeWidth = 18 * u; c.drawLine(a, y, b, y, p); p.color = C.INK; p.strokeWidth = 14 * u; c.drawLine(a, y, b, y, p)
        p.color = C.MUSTARD; p.strokeWidth = 8 * u; c.drawLine(from, y, from + (a + b - 2 * from) * part, y, p)
    }
}

class Slider(ctx: Context, value: Float, label: String, onChange: (Float) -> Unit) : SeekBar(ctx) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }; private val u = ctx.dp(1).toFloat()
    private val knob = Ticket(C.TOMATO, u, 2f, 5f)
    init {
        max = 100; progress = (value * 100).toInt(); contentDescription = label; background = null
        layoutDirection = LAYOUT_DIRECTION_LTR // low is left everywhere, like the time strips
        setPadding(ctx.dp(18), 0, ctx.dp(18), 0)
        setOnSeekBarChangeListener(object : OnSeekBarChangeListener {
            override fun onProgressChanged(b: SeekBar, v: Int, user: Boolean) { if (user) onChange(v / 100f) }
            override fun onStartTrackingTouch(b: SeekBar) {}
            override fun onStopTrackingTouch(b: SeekBar) {}
        })
    }
    override fun onMeasure(w: Int, h: Int) = setMeasuredDimension(MeasureSpec.getSize(w), context.dp(52))
    override fun onDraw(c: Canvas) {
        val y = height / 2f; val l = paddingLeft.toFloat(); val r = width - l; val x = l + (r - l) * progress / max
        p.color = BRASS[2]; p.strokeWidth = 13 * u; c.drawLine(l, y, r, y, p); p.color = C.INK; p.strokeWidth = 10 * u; c.drawLine(l, y, r, y, p); p.color = C.MUSTARD; p.strokeWidth = 5 * u; c.drawLine(l, y, x, y, p)
        knob.setBounds((x - 15 * u).toInt(), (y - 22 * u).toInt(), (x + 17 * u).toInt(), (y + 24 * u).toInt()); knob.draw(c)
    }
}

/** Plays sound with the picture on its clock. */
class Reel(private val stage: StageView, private val onTick: (Int) -> Unit, private val onStop: () -> Unit) {
    private val player = PcmPlayer(stage.context); private var from = 0
    var playing = false; private set
    /** [pcm] is the sound of the whole clip. */
    fun play(pcm: ShortArray, fromMs: Int, toMs: Int = samplesToMs(pcm.size)) {
        stop(); from = fromMs; playing = true
        val to = if (toMs >= samplesToMs(pcm.size)) pcm.size else msToSamples(toMs)
        player.play(if (fromMs == 0 && to == pcm.size) pcm else pcm.copyOfRange(msToSamples(fromMs).coerceAtMost(to), to)) { if (playing) stop() }
        stage.run { from + player.positionMs }; stage.postOnAnimation(tick)
    }
    fun stop() { if (!playing) return; playing = false; player.stop(); stage.halt(); onStop() }
    private val tick = object : Runnable { override fun run() { if (playing) { onTick(from + player.positionMs); stage.postOnAnimation(this) } } }
}

/** The film as it will sound in the game, with nonsense where the players go. Slow. */
fun trial(bed: ShortArray, clip: Clip): ShortArray = Mixer.mix(bed.size, clip.roles.asSequence().mapIndexed { i, r -> Mumble.voice(r, clip.lengthMs, i + 1) }) { bed }

/** Pictures read before; lists are drawn anew with every tap. */
private val posters = object : android.util.LruCache<String, Bitmap>(8 shl 20) { override fun sizeOf(id: String, b: Bitmap) = b.byteCount }
private val posterWork = java.util.concurrent.Executors.newSingleThreadExecutor { Thread(it, "poster").apply { isDaemon = true } }

private fun firstLine(roles: List<Role>) = roles.flatMap { it.cues }.minByOrNull { it.startMs }?.let { (it.startMs + it.endMs) / 2 } ?: 0
/** Makes still.jpg for the film in [dir]. Slow. */
fun makeStill(ctx: Context, dir: File, roles: List<Role>, offsetMs: Int) = MediaKit.frames(ctx, Uri.fromFile(File(dir, "video.mp4")), listOf(firstLine(roles) + offsetMs), 320, true) { _, b ->
    // Under another name first, so a half-written picture is never picked up
    runCatching { val t = File.createTempFile("still", null, dir); t.outputStream().use { b.compress(Bitmap.CompressFormat.JPEG, 85, it) }; t.renameTo(File(dir, "still.jpg")) }
}

/** The photo of a film made from a video, once it is there. Made once and kept next to the clip. */
fun photo(ctx: Context, clip: Clip, then: (Bitmap) -> Unit) {
    val dir = clip.dir ?: return; posters.get(clip.id)?.let { return then(it) }
    val main = android.os.Handler(android.os.Looper.getMainLooper())
    posterWork.execute {
        // The film can be deleted while this runs, and a large one can run out of memory
        val b = try { val f = File(dir, "still.jpg"); if (!f.exists()) makeStill(ctx, dir, clip.roles, ClipStore.offsetMs(ctx, dir)); f.readBytes().let { BitmapFactory.decodeByteArray(it, 0, it.size) } } catch (e: Throwable) { null }
        if (b != null) main.post { posters.put(clip.id, b); then(b) }
    }
}

/** One picture from a clip, for lists. */
fun poster(ctx: Context, clip: Clip): View {
    val at = firstLine(clip.roles)
    if (clip.dir == null) return StageView(ctx).apply { load(clip); still(at); framed() }
    return object : ImageView(ctx) { override fun onMeasure(w: Int, h: Int) = setMeasuredDimension(MeasureSpec.getSize(w), MeasureSpec.getSize(w) * 3 / 4) }.apply {
        setBackgroundColor(C.INK); cropToPadding = true // the cards around don't cut off what sticks out of them
        photo(ctx, clip) { b -> scaleType = if (b.width >= b.height) ImageView.ScaleType.CENTER_CROP else ImageView.ScaleType.FIT_CENTER; background = Blur(b); setImageBitmap(b) }
        framed()
    }
}
