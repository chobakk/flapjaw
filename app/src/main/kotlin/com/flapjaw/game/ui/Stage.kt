package com.flapjaw.game.ui

import android.content.Context
import android.graphics.Canvas
import android.view.View
import android.widget.FrameLayout
import com.flapjaw.game.model.Clip
import com.flapjaw.game.model.ClipKind
import com.flapjaw.game.model.Role
import com.flapjaw.game.editor.VideoPicture
import com.flapjaw.game.scenes.Acted
import com.flapjaw.game.scenes.SceneBook

/** A picture that can show any moment of a clip. Follows an outside clock; never makes sound. */
interface Picture {
    val view: View
    /** Called every frame while running, and once for a still. mouths[role] is 0..1, or null to move mouths by the cues. */
    fun show(tMs: Int, running: Boolean, mouths: FloatArray?, focusRole: Int)
    fun release()
}

/** Shows a clip at 4:3 and runs it against [clock], which is the audio position in ms. */
class StageView(ctx: Context) : FrameLayout(ctx) {
    private var pic: Picture? = null
    private var clip: Clip? = null
    private var clock: (() -> Int)? = null
    private var mouths: ((Int, Int) -> Float)? = null
    private var focus = -1

    fun load(c: Clip) {
        pic?.release(); removeAllViews(); clip = c
        pic = if (c.kind == ClipKind.VIDEO) VideoPicture(context, c) else (SceneBook.scene(c.id) as? Acted)?.let { StagePicture(context, c, it) } ?: DrawnPicture(context, c)
        addView(pic!!.view, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        still(0)
    }
    /** Fills all the room there is instead of 4:3, for films that can. */
    var wide = false; set(on) { field = on && (pic as? StagePicture)?.wide == true; requestLayout() }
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
        val fitH = if (wide) mh else mw * 3 / 4
        val (fw, fh) = if (MeasureSpec.getMode(h) != MeasureSpec.UNSPECIFIED && fitH > mh) mh * 4 / 3 to mh else mw to fitH
        super.onMeasure(MeasureSpec.makeMeasureSpec(fw, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(fh, MeasureSpec.EXACTLY))
    }
    override fun onDetachedFromWindow() { super.onDetachedFromWindow(); clock = null; pic?.release(); pic = null }
}

class DrawnPicture(ctx: Context, private val clip: Clip) : Picture {
    private val scene = SceneBook.scene(clip.id)
    private var t = 0; private var mouths: FloatArray? = null; private var focus = -1
    override val view = object : View(ctx) {
        override fun onDraw(c: Canvas) {
            c.save(); c.scale(width / 800f, height / 600f); c.clipRect(0f, 0f, 800f, 600f)
            scene.draw(c, t, mouths ?: FloatArray(clip.roles.size) { cueMouth(clip.roles[it], t) }, focus)
            c.restore()
        }
    }
    override fun show(tMs: Int, running: Boolean, mouths: FloatArray?, focusRole: Int) { t = tMs; this.mouths = mouths; focus = focusRole; view.invalidate() }
    override fun release() {}
}

/** Chattering mouth while a cue is on. */
fun cueMouth(r: Role, t: Int): Float {
    if (r.cues.none { t in it.startMs until it.endMs }) return 0f
    val s = t / 1000f
    return (0.45f + 0.35f * kotlin.math.sin(s * 23f) + 0.25f * kotlin.math.sin(s * 37f + 1f)).coerceIn(0f, 1f)
}
