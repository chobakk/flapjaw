package com.flapjaw.game.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.FrameLayout
import com.flapjaw.game.model.Clip
import com.flapjaw.game.model.ClipKind
import com.flapjaw.game.model.Role
import com.flapjaw.game.editor.VideoPicture
import com.flapjaw.game.scenes.Acted
import com.flapjaw.game.scenes.SceneBook
import java.util.concurrent.Executors

/** A picture that can show any moment of a clip. Follows an outside clock; never makes sound. */
interface Picture {
    val view: View
    /** Called every frame while running, and once for a still. mouths[role] is 0..1, or null to move mouths by the cues. */
    fun show(tMs: Int, running: Boolean, mouths: FloatArray?, focusRole: Int)
    fun release()
}

/** The frame around a picture that is [ratio] times as wide as high: like a cinema's, and 4:3 for one held upright. */
fun shape(ratio: Float) = if (ratio < 1f) 4 / 3f else ratio.coerceIn(4 / 3f, 16 / 9f)

/** Shows a clip at 4:3, or a video in its own shape, and runs it against [clock], which is the audio position in ms. */
class StageView(ctx: Context) : FrameLayout(ctx) {
    private var pic: Picture? = null
    private var clip: Clip? = null
    private var clock: (() -> Int)? = null
    private var mouths: ((Int, Int) -> Float)? = null
    private var focus = -1

    fun load(c: Clip) {
        pic?.release(); removeAllViews(); clip = c
        pic = if (c.kind == ClipKind.VIDEO) VideoPicture(context, c) else (SceneBook.scene(c.id) as? Acted)?.let { StagePicture(context, c, it) } ?: DrawnPicture(context, c)
        shape = 4 / 3f; (pic as? VideoPicture)?.let { v -> v.onShape = { r -> if (shape != r) { shape = r; requestLayout() } } }
        addView(pic!!.view, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        still(0)
    }
    private var shape = 4 / 3f
    /** Fills all the room there is instead of 4:3, for films that can. */
    var wide = false; set(on) { field = on && (clip?.kind == ClipKind.VIDEO || (pic as? StagePicture)?.wide == true); requestLayout() }
    fun still(tMs: Int, focusRole: Int = -1) { clock = null; pic?.show(tMs, false, null, focusRole) }
    /** mouths(role, tMs) gives mouth opening 0..1; leave null to follow the cues. */
    fun run(focusRole: Int = -1, mouths: ((Int, Int) -> Float)? = null, clock: () -> Int) {
        this.focus = focusRole; this.mouths = mouths; this.clock = clock; removeCallbacks(tick); postOnAnimation(tick)
    }
    fun halt() { clock = null }
    private val tick = object : Runnable {
        override fun run() {
            val k = clock ?: return; val c = clip ?: return
            val t = k().coerceIn(0, c.lengthMs)
            val m = mouths
            pic?.show(t, true, if (m == null) null else FloatArray(c.roles.size) { m(it, t) }, focus)
            if (isAttachedToWindow) postOnAnimation(this)
        }
    }
    override fun onMeasure(w: Int, h: Int) {
        val mw = MeasureSpec.getSize(w); val mh = MeasureSpec.getSize(h)
        val fitH = if (wide) mh else (mw / shape).toInt()
        val (fw, fh) = if (MeasureSpec.getMode(h) != MeasureSpec.UNSPECIFIED && fitH > mh) (mh * shape).toInt() to mh else mw to fitH
        super.onMeasure(MeasureSpec.makeMeasureSpec(fw, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(fh, MeasureSpec.EXACTLY))
    }
    override fun onDetachedFromWindow() { super.onDetachedFromWindow(); clock = null; pic?.release(); pic = null }
}

/**
 * Painting a set takes far longer than a frame lasts. A still is therefore taken in the background and shown when it is ready,
 * and when a film starts the sets it has not come to yet are painted ahead of it.
 */
class DrawnPicture(ctx: Context, private val clip: Clip) : Picture {
    private val scene = SceneBook.scene(clip.id)
    private var t = 0; private var mouths: FloatArray? = null; private var focus = -1
    private var ran = false; private var photo: Bitmap? = null; private var fresh = false; private var busy = false; @Volatile private var gone = false
    private val smooth = Paint(Paint.FILTER_BITMAP_FLAG)
    private fun Canvas.play(w: Int, h: Int, t: Int, m: FloatArray?, focus: Int) {
        save(); scale(w / 800f, h / 600f); clipRect(0f, 0f, 800f, 600f)
        scene.draw(this, t, m ?: FloatArray(clip.roles.size) { cueMouth(clip.roles[it], t) }, focus); restore()
    }
    override val view = object : View(ctx) {
        override fun onDraw(c: Canvas) {
            // A canvas without a graphics chip belongs to somebody who takes a picture of the screen now
            if (ran || !c.isHardwareAccelerated) return c.play(width, height, t, mouths, focus)
            photo.let { if (it == null) c.drawColor(clip.roles[0].color) else { c.drawBitmap(it, null, Rect(0, 0, width, height), smooth) } }
            if ((!fresh || photo?.width != width) && !busy && width > 0 && height > 0) expose(width, height)
        }
    }
    private fun expose(w: Int, h: Int) {
        busy = true; fresh = true; val t = t; val m = mouths; val f = focus
        PAINTER.execute { if (gone) return@execute; val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); Canvas(b).play(w, h, t, m, f); HOME.post { busy = false; if (!gone) photo = b; view.invalidate() } }
    }
    override fun show(tMs: Int, running: Boolean, mouths: FloatArray?, focusRole: Int) {
        t = tMs; this.mouths = mouths; focus = focusRole; fresh = false; view.invalidate()
        if (running && !ran) { ran = true; photo = null; PAINTER.execute { val c = Canvas(Bitmap.createBitmap(8, 6, Bitmap.Config.ARGB_8888)); for (i in 0..30) if (!gone) c.play(8, 6, clip.lengthMs * i / 30, null, -1) } }
    }
    override fun release() { gone = true; photo = null }
    private companion object { val HOME = Handler(Looper.getMainLooper()); val PAINTER = Executors.newSingleThreadExecutor { Thread(it, "sets").apply { isDaemon = true; priority = 3 } } }
}

/** Chattering mouth while a cue is on. */
fun cueMouth(r: Role, t: Int): Float {
    if (r.cues.none { t in it.startMs until it.endMs }) return 0f
    val s = t / 1000f
    return (0.45f + 0.35f * kotlin.math.sin(s * 23f) + 0.25f * kotlin.math.sin(s * 37f + 1f)).coerceIn(0f, 1f)
}
