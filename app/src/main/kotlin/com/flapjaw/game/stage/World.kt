package com.flapjaw.game.stage

import android.app.ActivityManager
import android.content.Context
import android.graphics.drawable.ColorDrawable
import android.opengl.GLES30
import android.opengl.GLSurfaceView
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.Choreographer
import android.view.MotionEvent
import android.view.View
import android.view.ViewTreeObserver
import com.flapjaw.game.MainActivity
import com.flapjaw.game.ui.moves
import javax.microedition.khronos.egl.EGL10
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.egl.EGLContext
import javax.microedition.khronos.egl.EGLDisplay
import javax.microedition.khronos.opengles.GL10

/** Rooms of the theatre. The camera travels between them when pages change. */
enum class Place { FOYER, DRESSING, STUDIO, CINEMA, JURY, PODIUM }
enum class Mood { IDLE, TALK, WAVE, CHEER, SULK, NERVOUS, LISTEN }
enum class Burst { CONFETTI, FIREWORKS, FLASH, APPLAUSE }

/** One 3D puppet. [kind] 0..7 is the headgear, as in Puppet. [step] lifts it onto a podium, 0 = floor. [jaw] is asked every frame, 0..1; null lets [mood] move the mouth. */
class Doll(val color: Int, val kind: Int, val mood: Mood = Mood.IDLE, val step: Int = 0, val jaw: (() -> Float)? = null)

/** What the 3D theatre behind the pages shows. [calm]: the page needs the phone's power (recording, editing, video), so nothing may move. */
class Show(val place: Place, val color: Int, val cast: List<Doll> = emptyList(), val calm: Boolean = false)

/** The 3D theatre behind every page. Main thread only; the drawing itself is Engine, on the GL thread. */
class World(private val act: MainActivity) {
    /** Lies under the pages. null where the phone can't draw it: pages then use their flat pictures. */
    var view: View? = null; private set
    private val gl get() = view as Stage?
    private val prefs = act.getSharedPreferences("stage", 0); private val moves = act.moves()
    @Volatile private var now: Show? = null; private var at: View? = null; private val place = IntArray(4); private val seen = IntArray(4)
    /** Written by the main thread every frame, read by the GL thread. */
    private val jaws = FloatArray(8) { -1f }

    init {
        // A phone whose driver took the whole game down twice before the first pictures were out stays with the flat pages, until the next update of the game
        val made = act.packageManager.getPackageInfo(act.packageName, 0).lastUpdateTime
        val tries = if (prefs.getLong("made", 0) == made) prefs.getInt("tries", 0) else 0
        if (act.getSystemService(ActivityManager::class.java).deviceConfigurationInfo.reqGlEsVersion >= 0x30000 && tries < 2) {
            prefs.edit().putInt("tries", tries + 1).putLong("made", made).commit(); view = Stage(act)
            act.window.setBackgroundDrawable(ColorDrawable(0xFF16060C.toInt()))
        }
    }

    /** Animates towards [s]. [at] marks where on the page the cast belongs; null = anywhere behind the page. */
    fun show(s: Show, at: View? = null) {
        val v = gl ?: return; val still = Show(s.place, s.color, s.cast, s.calm || !moves)
        now = still; this.at = at; seen.fill(-1); jaws.fill(-1f)
        // The view is empty, so a finger on it means the puppet behind it. Scrolling still works: the touch isn't kept
        at?.setOnTouchListener { p, e -> if (e.action == MotionEvent.ACTION_DOWN) { p.getLocationInWindow(place); poke(place[0] + e.x, place[1] + e.y) }; false }
        v.later { show(still) }; talk(true)
        if (at == null) aim(0, 0, 0, 0) else if (at.width > 0 && at.isAttachedToWindow) look()
    }
    fun burst(b: Burst) {}
    /** Draws the curtain over the 3D picture or opens it; [then] runs when it has arrived (at once without [view]). */
    fun curtain(shut: Boolean, then: () -> Unit = {}) = then()

    // ---- a film acted in 3D, in a page's empty view: ui/StagePicture.kt ----
    /** The one film on now. Whoever asks last gets the stage. */
    var film: Showing? = null; private set
    private var filming = true; private val part = android.graphics.Rect()
    /** Whether films can be acted in 3D here; otherwise pages show their photos. */
    val films get() = filming && view != null
    /** Gets the shaders for films ready, which takes a moment. */
    fun warm() { gl?.reel { warm() } }
    fun film(s: Showing) { film = s; gl?.reel { put(s) } }
    fun end(s: Showing) { if (film === s) { film = null; gl?.reel { put(null) } } }
    /** Draws the film's next picture where [v] is. */
    fun roll(s: Showing, v: View) { val g = gl ?: return; if (film !== s || g.width == 0) return
        val kx = g.wide / g.width.toFloat(); val ky = g.high / g.height.toFloat(); g.getLocationInWindow(place); val x = place[0]; val y = place[1]; v.getLocationInWindow(place); val p = s.place
        p[0] = ((place[0] - x) * kx).toInt(); p[1] = ((place[1] - y) * ky).toInt(); p[2] = (v.width * kx).toInt(); p[3] = (v.height * ky).toInt()
        if (!v.getGlobalVisibleRect(part)) part.setEmpty(); p[4] = ((part.left - x) * kx).toInt(); p[5] = ((part.top - y) * ky).toInt(); p[6] = ((part.right - x) * kx).toInt(); p[7] = ((part.bottom - y) * ky).toInt(); g.requestRender() }
    /** A film this phone can't draw: photos from now on, but the theatre stays. */
    private fun noFilms(why: Throwable) { Log.w("Flapjaw", "no 3D films on this phone", why); Handler(Looper.getMainLooper()).post { filming = false; film = null } }

    fun resume() { gl?.onResume(); talk(true) }
    fun pause() { gl?.onPause(); talk(false) }
    private fun talk(on: Boolean) { lips.off(); if (on && gl != null && now?.run { !calm && cast.any { it.jaw != null } } == true) lips.on() }

    /** Makes the puppet at this spot of the window jump. */
    fun poke(x: Float, y: Float) { val v = gl ?: return; if (now?.calm != false || v.width == 0) return
        v.getLocationInWindow(place); val px = (x - place[0]) / v.width * 2 - 1; val py = 1 - (y - place[1]) / v.height * 2; v.later { poke(px, py) } }

    /** Follows [at] when the page scrolls or gets its size. */
    private fun look() { val a = at ?: return; if (a.width == 0 || !a.isAttachedToWindow) return
        a.getLocationInWindow(place); val x = place[0]; val y = place[1]; if (seen[0] != x || seen[1] != y || seen[2] != a.width || seen[3] != a.height) aim(x, y, a.width, a.height) }
    private fun aim(x: Int, y: Int, w: Int, h: Int) { val v = gl ?: return; if (v.width == 0) return
        seen[0] = x; seen[1] = y; seen[2] = w; seen[3] = h; v.getLocationInWindow(place); val vw = v.width.toFloat(); val vh = v.height.toFloat()
        if (w == 0) v.later { aim(0f, -.2f, .9f, .5f) }
        else { val cx = (x - place[0] + w / 2f) / vw * 2 - 1; val cy = 1 - (y - place[1] + h / 2f) / vh * 2; v.later { aim(cx, cy, w / vw, h / vh) } } }

    private val lips = object : Choreographer.FrameCallback {
        fun on() = Choreographer.getInstance().postFrameCallback(this)
        fun off() = Choreographer.getInstance().removeFrameCallback(this)
        override fun doFrame(t: Long) { val s = now ?: return; for (i in 0 until minOf(8, s.cast.size)) jaws[i] = s.cast[i].jaw?.invoke()?.coerceIn(0f, 1f) ?: -1f; on() }
    }

    /** The phone can't after all: flat pages from now on. */
    private fun fail(why: Throwable) { Log.w("Flapjaw", "no 3D on this phone", why)
        Handler(Looper.getMainLooper()).post { val v = view ?: return@post; view = null; lips.off(); prefs.edit().putInt("tries", 2).apply(); (v.parent as? android.view.ViewGroup)?.removeView(v); if (!act.isDestroyed) act.top?.refresh() } }

    private inner class Stage(ctx: Context) : GLSurfaceView(ctx), GLSurfaceView.Renderer, ViewTreeObserver.OnPreDrawListener {
        // Shapes take a moment to model; a puppet comes on as soon as its own is ready
        @Volatile private var ready = arrayOfNulls<Solid>(8)
        val engine = Engine(PhoneGl()) { ready[it] }
        private val projector = Projector(PhoneGl()) { ready[it] }
        /** The size of what is drawn, which may be less than the view's. */
        @Volatile var wide = 0; @Volatile var high = 0
        private val hz = act.windowManager.defaultDisplay.refreshRate.coerceIn(30f, 240f)
        /** 60 pictures a second are plenty: fast screens get every second or third of theirs. */
        private val beat = maxOf(1, (hz / 55).toInt()) / hz
        private val pace = Pace(beat); private var last = 0L; private var frames = 0; @Volatile private var dead = false

        init {
            importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
            preserveEGLContextOnPause = true; holder.setFormat(android.graphics.PixelFormat.RGBX_8888)
            // Eight bits a colour and as little else as there is; the ready-made choosers don't ask for GLES 3
            setEGLConfigChooser(object : EGLConfigChooser {
                override fun chooseConfig(e: EGL10, d: EGLDisplay): EGLConfig {
                    val list = arrayOfNulls<EGLConfig>(64); val n = IntArray(1); val v = IntArray(1)
                    for (kind in intArrayOf(0x40, 4)) if (e.eglChooseConfig(d, intArrayOf(EGL10.EGL_RED_SIZE, 8, EGL10.EGL_GREEN_SIZE, 8, EGL10.EGL_BLUE_SIZE, 8, 0x3040, kind, EGL10.EGL_NONE), list, 64, n) && n[0] > 0)
                        return list.take(n[0]).filterNotNull().minByOrNull { c -> intArrayOf(EGL10.EGL_RED_SIZE, EGL10.EGL_ALPHA_SIZE, EGL10.EGL_DEPTH_SIZE, EGL10.EGL_STENCIL_SIZE, EGL10.EGL_SAMPLES).sumOf { e.eglGetConfigAttrib(d, c, it, v); v[0] } }!!
                    error("no way to draw")
                }
            })
            // GLSurfaceView would throw on its own thread without a context; an old one fails at our shaders, where we can catch it
            setEGLContextFactory(object : EGLContextFactory {
                override fun createContext(e: EGL10, d: EGLDisplay, c: EGLConfig): EGLContext? {
                    for (v in 3 downTo 2) { val x = e.eglCreateContext(d, c, EGL10.EGL_NO_CONTEXT, intArrayOf(0x3098, v, EGL10.EGL_NONE)); if (x != null && x != EGL10.EGL_NO_CONTEXT) return x }
                    return null
                }
                override fun destroyContext(e: EGL10, d: EGLDisplay, c: EGLContext) { e.eglDestroyContext(d, c) }
            })
            setRenderer(this); renderMode = RENDERMODE_WHEN_DIRTY
            setOnTouchListener { _, e -> if (e.action == MotionEvent.ACTION_DOWN) { getLocationInWindow(place); poke(place[0] + e.x, place[1] + e.y) }; false }
            Thread({ try { val order = listOf(1) + (0..7).filter { it != 1 }; for (k in order) { val s = Puppets.build(k); val r = ready.copyOf(); r[k] = s; ready = r; requestRender() }
                val room = Rooms.stage(); later { set += room } } catch (e: Throwable) { fail(e) } }, "clay").apply { isDaemon = true; priority = Thread.NORM_PRIORITY - 1 }.start()
        }
        /** On the GL thread, and then draws at least once. A change of page may cost a few slow frames; those don't count. */
        fun later(job: Engine.() -> Unit) { queueEvent { if (!dead) { engine.job(); pace.rest(); projector.stale = true } }; requestRender() }
        /** The same for the projector. */
        fun reel(job: Projector.() -> Unit) { queueEvent { if (!dead) try { projector.job(); pace.rest() } catch (e: Throwable) { noFilms(e) } }; requestRender() }

        override fun onAttachedToWindow() { super.onAttachedToWindow(); viewTreeObserver.addOnPreDrawListener(this) }
        override fun onDetachedFromWindow() { viewTreeObserver.removeOnPreDrawListener(this); super.onDetachedFromWindow() }
        override fun onPreDraw(): Boolean { look(); return true }
        override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) { super.onSizeChanged(w, h, ow, oh); seen.fill(-1); post { if (at == null) aim(0, 0, 0, 0) }
            // The sharpest screens get a slightly smaller picture that the display chip enlarges for free
            val s = minOf(w, h); if (s > 1080) post { holder.setFixedSize((w * 1080L / s).toInt(), (h * 1080L / s).toInt()) } else if (s > 0) post { holder.setSizeFromLayout() } }

        private inline fun safe(job: () -> Unit) { if (!dead) try { job() } catch (e: Throwable) { dead = true; fail(e) } }
        override fun onSurfaceCreated(g: GL10?, c: EGLConfig?) = safe { frames = 0; engine.start(); projector.lost() }
        override fun onSurfaceChanged(g: GL10?, w: Int, h: Int) = safe { engine.level = pace.level; engine.resize(w, h); pace.rest(); wide = w; high = h; projector.stale = true }
        override fun onDrawFrame(g: GL10?) = safe {
            val calm = now?.calm ?: true
            val film = projector.showing
            if (!calm || film != null) { val wait = last + (beat * .97e9f).toLong() - System.nanoTime(); if (hz > 75 && wait > 1_000_000) Thread.sleep(wait / 1_000_000) }
            val t = System.nanoTime(); val dt = ((t - last) / 1e9f).coerceIn(0f, .1f); last = t
            if (film != null) {
                try { projector.show(wide, high, pace.level, !calm, dt) { engine.step(minOf(.1f, if (calm) dt else dt * 2), jaws); engine.draw() } } catch (e: Throwable) { noFilms(e); projector.put(null); requestRender() }
                if (pace.frame(dt)) engine.level = pace.level; return@safe }
            engine.step(dt, jaws); engine.draw(); frames++
            if (frames == 2) { val e = GLES30.glGetError(); check(e == 0) { "GL error $e" } }
            if (frames == 12 && engine.blank()) error("the picture stays black")
            if (frames == 1) postDelayed({ if (!dead) prefs.edit().putInt("tries", 0).apply() }, 1500)
            if (!calm) { if (pace.frame(dt)) engine.level = pace.level; requestRender() }
        }
    }
}
