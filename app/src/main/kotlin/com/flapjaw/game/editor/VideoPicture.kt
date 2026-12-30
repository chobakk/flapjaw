package com.flapjaw.game.editor

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.os.SystemClock
import android.util.TypedValue
import android.view.Gravity
import android.view.Surface
import android.view.TextureView
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.FrameLayout
import android.widget.TextView
import com.flapjaw.game.T
import com.flapjaw.game.model.Clip
import com.flapjaw.game.ui.*
import java.io.File
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt

/** Player-made film. Silent; the sound comes from the mixer. Faces can't be moved, so [show] ignores the mouths. */
class VideoPicture(ctx: Context, private val clip: Clip) : Picture {
    private val offset = clip.dir?.let { ClipStore.offsetMs(ctx, it) } ?: 0
    private val pane = MoviePane(ctx, 0f) { it.setDataSource(File(clip.dir, "video.mp4").path) }
    private val label = TextView(ctx).apply {
        typeface = Fonts.display(ctx); setTextColor(C.INK); setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f); includeFontPadding = false; maxLines = 1
        setPadding(ctx.dp(12), ctx.dp(5), ctx.dp(15), ctx.dp(8)); visibility = View.GONE
    }
    /** Told the shape of the frame, first by the film's photo and then by the film. */
    var onShape: (Float) -> Unit = {}
        set(v) { field = v; clip.dir?.let { d -> val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }; BitmapFactory.decodeFile(File(d, "still.jpg").path, o); if (o.outHeight > 0) v(shape(o.outWidth.toFloat() / o.outHeight)) }; pane.onSize = { w, h -> v(shape(w.toFloat() / h)) } }
    private var tagged = ""
    override val view: View = FrameLayout(ctx).apply {
        addView(pane, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        addView(label, FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT, Gravity.TOP or Gravity.END).apply { setMargins(ctx.dp(8), ctx.dp(8), ctx.dp(8), 0) })
    }
    init { photo(ctx, clip) { pane.behind(it) } }
    override fun show(tMs: Int, running: Boolean, mouths: FloatArray?, focusRole: Int) {
        pane.show(tMs + offset, running)
        // Nobody is marked in a real picture, so it says whose turn it is: the name, with the seconds to go before a line
        val role = clip.roles.getOrNull(focusRole); val cue = role?.cues?.firstOrNull { it.endMs > tMs }
        label.visibility = if (cue != null) View.VISIBLE else View.GONE
        if (role == null || cue == null) return
        val left = (cue.startMs - tMs + 999) / 1000; val s = if (left in 1..9) "${role.name}  ${T.count(left)}" else role.name; val key = "$s$left"
        if (tagged != key) { tagged = key; label.text = s; label.background = Ticket(if (left > 0) C.WHITE else role.color, label.context.dp(1).toFloat(), 2f, 5f) }
    }
    override fun release() = pane.release()
}

/** How a running video is kept on an outside clock. Drift is video minus clock, in ms. */
object Follow {
    const val JUMP = 300
    /** Playback speed that closes the gap within about a second; [now] is the current one. */
    fun speed(drift: Int, now: Float): Float {
        if (abs(drift) < 12 || now == 1f && abs(drift) < 40) return 1f
        val s = ((1f - drift / 1000f) * 20).roundToInt() / 20f
        return if (s == 1f) (if (drift > 0) 0.95f else 1.05f) else s.coerceIn(0.75f, 1.25f)
    }
}

/** Shows a video letterboxed on ink, or on its own blurred colours, and keeps it on whatever time [show] was last told. A video that can't be played becomes a plain card. */
class MoviePane(ctx: Context, private val volume: Float, private val open: (MediaPlayer) -> Unit) : FrameLayout(ctx), TextureView.SurfaceTextureListener {
    private val tex = TextureView(ctx)
    private var mp: MediaPlayer? = null
    private var surface: Surface? = null
    private var ready = false; private var playing = false; private var seeking = false; private var primed = false; private var gone = false
    private var want = 0; private var run = false; private var shown = -1; private var length = 0; private var speed = 1f
    private var seekAt = 0L; private var lead = 120; private var checkAt = 0L
    private var vw = 4; private var vh = 3
    private var film: SurfaceTexture? = null; private var tries = 0
    /** The picture [show] asked for while not running is there. */
    val settled get() = ready && !seeking && !run && shown == want

    init { setBackgroundColor(C.INK); tex.isOpaque = false; tex.surfaceTextureListener = this; addView(tex, LayoutParams(MATCH_PARENT, MATCH_PARENT)) }

    var onSize: (Int, Int) -> Unit = { _, _ -> }
    /** How much wider than high it is where it may choose its height; 0 takes what it gets. */
    var frame = 0f
    /** Fills the sides of a video that has another shape than its frame. */
    fun behind(b: Bitmap) { background = Blur(b) }

    fun show(tMs: Int, running: Boolean) { want = tMs; run = running; follow() }

    private fun follow() {
        val p = mp ?: return; if (!ready || seeking) return
        try {
            if (!run) {
                if (playing) { p.pause(); playing = false }
                primed = false
                if (shown != want) seek(p, want)
                return
            }
            shown = -1
            if (want >= length - 30) { if (playing) { p.pause(); playing = false }; return } // hold the last frame; start() here would begin again from 0
            if (!playing) {
                if (!primed && abs(p.currentPosition - want) > 40) { seek(p, want + lead); return }
                p.start(); playing = true; speed = 1f; return
            }
            val now = SystemClock.uptimeMillis(); if (now < checkAt) return
            checkAt = now + 100
            val drift = p.currentPosition - want
            if (abs(drift) > Follow.JUMP) { if (now - seekAt > 1500) seek(p, want + lead); return }
            val s = Follow.speed(drift, speed)
            if (s != speed) { speed = s; p.playbackParams = p.playbackParams.setSpeed(s) }
        } catch (e: IllegalStateException) { fail() }
    }

    private fun seek(p: MediaPlayer, ms: Int) {
        seeking = true; seekAt = SystemClock.uptimeMillis(); shown = if (run) -1 else ms
        val to = min(ms, maxOf(0, length - 1)).coerceAtLeast(0).toLong()
        // API 26: seekTo(long, SEEK_CLOSEST) lands on the exact frame; the older call only on key frames
        if (exact != null) exact.invoke(p, to, 3) else p.seekTo(to.toInt())
    }

    private fun fail() {
        close(); if (gone) return
        // Old phones have a decoder or two, which can be busy for a moment
        if (tries < 2) { tries++; postDelayed({ film?.let { if (mp == null) begin(it) } }, 1000L * tries); return }
        gone = true; removeAllViews()
        addView(TextView(context).apply {
            text = T("editor.video_bad"); typeface = Fonts.body(context); setTextColor(C.INK); setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f); gravity = Gravity.CENTER
            background = Ticket(C.PINK, context.dp(1).toFloat()); setPadding(context.dp(18), context.dp(14), context.dp(20), context.dp(18))
        }, LayoutParams(MATCH_PARENT, WRAP_CONTENT, Gravity.CENTER).apply { val m = context.dp(24); setMargins(m, m, m, m) })
    }

    private fun close() {
        mp?.apply { setOnPreparedListener(null); setOnErrorListener(null); setOnSeekCompleteListener(null); setOnCompletionListener(null); setOnVideoSizeChangedListener(null); release() }
        mp = null; surface?.release(); surface = null; ready = false; playing = false; seeking = false; primed = false; shown = -1
    }
    fun release() { gone = true; close() }

    override fun onSurfaceTextureAvailable(st: SurfaceTexture, w: Int, h: Int) { film = st; begin(st) }
    private fun begin(st: SurfaceTexture) {
        if (gone) return
        val s = Surface(st); val p = MediaPlayer(); surface = s; mp = p
        p.setOnErrorListener { _, _, _ -> fail(); true }
        p.setOnVideoSizeChangedListener { _, a, b -> if (a > 0 && b > 0) { vw = a; vh = b; requestLayout(); onSize(a, b) } }
        p.setOnPreparedListener { ready = true; length = it.duration; it.setVolume(volume, volume); follow() }
        p.setOnSeekCompleteListener {
            seeking = false
            if (run) { primed = true; lead = ((lead + (SystemClock.uptimeMillis() - seekAt).toInt()) / 2).coerceIn(0, 600) }
            if (playing) checkAt = SystemClock.uptimeMillis() + 300
            follow()
        }
        // The picture can end before the clip does; remember where, so it isn't started over
        p.setOnCompletionListener { playing = false; primed = false; if (run) length = min(length, want) }
        try { open(p); p.setSurface(s); p.prepareAsync() } catch (e: Exception) { fail() }
    }
    override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean { film = null; close(); return true }
    override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, w: Int, h: Int) {}
    override fun onSurfaceTextureUpdated(st: SurfaceTexture) {}

    override fun onMeasure(w: Int, h: Int) {
        super.onMeasure(w, if (frame > 0 && MeasureSpec.getMode(h) != MeasureSpec.EXACTLY) MeasureSpec.makeMeasureSpec((MeasureSpec.getSize(w) / frame).toInt().let { if (MeasureSpec.getMode(h) == MeasureSpec.AT_MOST) min(it, MeasureSpec.getSize(h)) else it }, MeasureSpec.EXACTLY) else h)
        if (tex.parent != null) { val (a, b) = fit(); tex.measure(MeasureSpec.makeMeasureSpec(a, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(b, MeasureSpec.EXACTLY)) }
    }
    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        super.onLayout(changed, l, t, r, b)
        if (tex.parent != null) { val (w, h) = fit(); val x = (r - l - w) / 2; val y = (b - t - h) / 2; tex.layout(x, y, x + w, y + h) }
    }
    private fun fit(): Pair<Int, Int> { val w = measuredWidth; val h = measuredHeight; return if (w * vh > h * vw) h * vw / vh to h else w to w * vh / vw }

    private companion object {
        val exact = runCatching { MediaPlayer::class.java.getMethod("seekTo", Long::class.javaPrimitiveType, Int::class.javaPrimitiveType) }.getOrNull()
    }
}
