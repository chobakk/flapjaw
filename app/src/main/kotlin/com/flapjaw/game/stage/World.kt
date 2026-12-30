package com.flapjaw.game.stage

import android.app.ActivityManager
import android.content.Context
import android.graphics.drawable.ColorDrawable
import android.opengl.GLES30
import android.opengl.GLSurfaceView
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.view.Choreographer
import android.view.MotionEvent
import android.view.View
import android.view.ViewTreeObserver
import com.flapjaw.game.MainActivity
import com.flapjaw.game.T
import com.flapjaw.game.audio.Sfx
import com.flapjaw.game.ui.buzz
import com.flapjaw.game.ui.moves
import javax.microedition.khronos.egl.EGL10
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.egl.EGLContext
import javax.microedition.khronos.egl.EGLDisplay
import javax.microedition.khronos.opengles.GL10

/** Rooms of the theatre. The camera travels between them when pages change. */
enum class Place { FOYER, DRESSING, STUDIO, CINEMA, JURY, PODIUM }
/** LIFT: catches the prize, see Rooms.prize, and holds it up. */
enum class Mood { IDLE, TALK, WAVE, CHEER, SULK, NERVOUS, LISTEN, LIFT }
enum class Burst { CONFETTI, FIREWORKS, FLASH, APPLAUSE }

/** One 3D puppet. [kind] 0..7 is the headgear, as in Puppet. [step] is its place on the podium: 1 the highest step, 3 the lowest, 0 = not on it. [jaw] is asked every frame, 0..1; null lets [mood] move the mouth. */
class Doll(val color: Int, val kind: Int, val mood: Mood = Mood.IDLE, val step: Int = 0, val jaw: (() -> Float)? = null)

/** What the 3D theatre behind the pages shows. [calm]: the page needs the phone's power (recording, editing, video), so nothing may move, once the camera has arrived. */
class Show(val place: Place, val color: Int, val cast: List<Doll> = emptyList(), val calm: Boolean = false)

/** Where [a] lies in the picture of [v]: middle, half width and half height, -1..1 with y up. null when [seen] says that this is no news. */
fun boxOf(a: View?, v: View, seen: IntArray): FloatArray? {
    if (a == null || a.width == 0 || v.width == 0 || !a.isAttachedToWindow) return null
    val q = IntArray(2); a.getLocationInWindow(q); val x = q[0]; val y = q[1]; if (seen[0] == x && seen[1] == y && seen[2] == a.width && seen[3] == a.height) return null
    seen[0] = x; seen[1] = y; seen[2] = a.width; seen[3] = a.height; v.getLocationInWindow(q); val w = v.width.toFloat(); val h = v.height.toFloat()
    return floatArrayOf((x - q[0] + a.width / 2f) / w * 2 - 1, 1 - (y - q[1] + a.height / 2f) / h * 2, a.width / w, a.height / h)
}

/** Where [v] lies in the picture of [g], [w] x [h] pixels: left, top, width, height, and the edges of what can be seen of it. See Showing.place. */
fun layOut(v: View, g: View, w: Int, h: Int, to: IntArray) {
    val kx = w / g.width.toFloat(); val ky = h / g.height.toFloat(); val q = IntArray(2); g.getLocationInWindow(q); val x = q[0]; val y = q[1]; v.getLocationInWindow(q); val r = android.graphics.Rect(); if (!v.getGlobalVisibleRect(r)) r.setEmpty()
    // Edge by edge, so that the picture fills exactly what the page keeps empty also when the screen is drawn smaller
    fun a(n: Int) = Math.round(n * kx)
    fun b(n: Int) = Math.round(n * ky)
    to[0] = a(q[0] - x); to[1] = b(q[1] - y); to[2] = a(q[0] - x + v.width) - to[0]; to[3] = b(q[1] - y + v.height) - to[1]
    to[4] = a(r.left - x); to[5] = b(r.top - y); to[6] = a(r.right - x); to[7] = b(r.bottom - y)
}

/** The 3D theatre behind every page. Main thread only; the drawing itself is Engine, on the GL thread. */
class World(private val act: MainActivity) {
    /** Lies under the pages. null where the phone can't draw it: pages then use their flat pictures. */
    var view: View? = null; private set
    private val gl get() = view as? Stage // a test may lay something else there
    private val prefs = act.getSharedPreferences("stage", 0); private val lively get() = act.moves()
    /** Even the last level was too much here: from now on the theatre stands still and cuts instead of travelling, see Pace.tired. */
    private var tired = false
    private val moves: Boolean get() = lively && !tired
    @Volatile private var now: Show? = null; private var at: View? = null; private var pane: View? = null; private val place = IntArray(2); private val seen = IntArray(4); private val shown = IntArray(4)
    /** Written by the main thread every frame, read by the GL thread. */
    private val jaws = FloatArray(8) { -1f }
    /** Starts of the game that ended before the 3D was out, not counting this one. Leaving is no failure, so this start counts only while the game is in front. */
    private var before = 0; @Volatile private var proven = false
    private fun tries(n: Int) = prefs.edit().putInt("tries", n)

    init {
        // A phone whose driver took the whole game down twice before the first pictures were out stays with the flat pages, until the next update of the game
        val made = act.packageManager.getPackageInfo(act.packageName, 0).lastUpdateTime
        val tries = if (prefs.getLong("made", 0) == made) prefs.getInt("tries", 0) else 0
        if (act.getSystemService(ActivityManager::class.java).deviceConfigurationInfo.reqGlEsVersion >= 0x30000 && tries < 2) {
            before = tries; prefs.edit().putLong("made", made).apply(); view = Stage(act)
            act.window.setBackgroundDrawable(ColorDrawable(0xFF16060C.toInt()))
        }
    }

    /** What the page asked for, and whether the theatre stands still because nobody has touched the phone for a minute: it would only get warm. */
    private var asked: Show? = null; private var asleep = false
    private val doze = Runnable { val s = asked; if (s != null && !s.calm && s.cast.none { it.jaw != null }) { asleep = true; put(s, at, pane) } }
    /** Somebody is there. */
    fun touch() { if (gl == null) return; act.root.removeCallbacks(doze); act.root.postDelayed(doze, 60_000); if (asleep) { asleep = false; asked?.let { put(it, at, pane) } } }

    /** Animates towards [s]. [at] marks where on the page the cast belongs; null = anywhere behind the page. The cinema hangs its screen around [film]. */
    fun show(s: Show, at: View? = null, film: View? = null) { asked = s; asleep = false; put(s, at, film); touch() }
    private fun put(s: Show, at: View?, film: View?) {
        val v = gl ?: return; val still = Show(s.place, s.color, s.cast, s.calm || asleep || !moves)
        now = still; this.at = at; pane = film; seen.fill(-1); shown.fill(-1); jaws.fill(-1f)
        // The view is empty, so a finger on it means the puppet behind it. Scrolling still works: the touch isn't kept
        at?.setOnTouchListener { p, e -> if (e.action == MotionEvent.ACTION_DOWN) { p.getLocationInWindow(place); poke(place[0] + e.x, place[1] + e.y) }; false }
        val rtl = T.rtl; v.later { mirror = rtl; show(still, moves, at == null && film == null); if (film == null) film(0f, 0f, 0f, 0f); if (at == null) aim(0f, -.2f, .9f, .5f) }; talk(true); look()
    }
    /** The house goes dark and one lamp looks for a winner among the cast for [s] seconds, then even that goes out; 0 = light again. */
    fun hunt(s: Float) { if (moves) gl?.later { hunt(s) } }
    /** There is a theatre, but it stands still: a page then has nothing to wait for. */
    val frozen get() = view != null && !moves
    /** Fires once over the page's show, with its noise; only the noise where nothing may move. */
    fun burst(b: Burst) { Sfx.play(when (b) { Burst.FLASH -> Sfx.Kind.FLASH; Burst.APPLAUSE -> Sfx.Kind.APPLAUSE; else -> Sfx.Kind.POP }); if (moves) gl?.later { burst(b) } }

    /** The cast below the film sees something fly at it, [x] 0..1 from the left of the picture. */
    fun startle(x: Float, rose: Boolean) { if (now?.calm == false) gl?.later { startle(x, rose) } }

    /** The microphone listens: a poked puppet would shake the phone into the recording. */
    private var mic = false
    /** The studio's red lamp. */
    fun live(on: Boolean) { mic = on; gl?.later { live(on) } }

    private var shut = false; private var pulls = 0; private var rang = -9999L
    /** Draws the curtain over the 3D picture or opens it. */
    fun curtain(shut: Boolean) { val v = gl ?: return; val now = SystemClock.uptimeMillis(); pulls++
        // One noise is long enough for shutting and opening again
        if (shut != this.shut && moves && now - rang > 1800) { rang = now; Sfx.play(Sfx.Kind.CURTAIN) }
        this.shut = shut; v.later { curtain(shut, moves) } }
    /** Shuts the curtain and opens it after [ms] on whatever is behind it by then; [then] runs as it opens, also where there is no curtain. */
    fun sweep(ms: Long = 900, then: () -> Unit = {}) { if (!moves) return then(); curtain(true); val mine = pulls
        act.root.postDelayed({ if (mine == pulls) curtain(false); then() }, ms) }

    // ---- a film acted in 3D, in a page's empty view: ui/StagePicture.kt ----
    /** The one film on now. Whoever asks last gets the stage. */
    var film: Showing? = null; private set
    private var filming = true
    /** Whether films can be acted in 3D here; otherwise pages show their photos. */
    val films get() = filming && view != null
    /** Gets the shaders for films ready, which takes a moment. */
    fun warm() { gl?.reel { want() } }
    fun film(s: Showing) { film = s; gl?.reel { put(s) } }
    fun end(s: Showing) { if (film === s) { film = null; gl?.reel { put(null) } } }
    /** Draws the film's next picture where [v] is. */
    fun roll(s: Showing, v: View) { val g = gl ?: return; if (film !== s || g.width == 0 || v.width == 0) return; s.place = IntArray(8).also { layOut(v, g, g.wide, g.high, it) }; g.requestRender() }
    /** A film this phone can't draw: photos from now on, but the theatre stays. */
    private fun noFilms(why: Throwable) { Log.w("Flapjaw", "no 3D films on this phone", why); Handler(Looper.getMainLooper()).post { filming = false; film = null } }

    /** How many films are being saved. That takes the graphics chip's time, so slow pictures say nothing about this phone meanwhile. */
    @Volatile var saving = 0
    fun resume() { val v = gl ?: return; if (!proven) tries(before + 1).commit(); v.retime(); v.onResume(); talk(true); touch() }
    fun pause() { val v = gl ?: return; if (!proven) tries(before).apply(); act.root.removeCallbacks(doze); v.onPause(); talk(false) }
    private fun talk(on: Boolean) { lips.off(); if (on && gl != null && now?.run { !calm && cast.any { it.jaw != null } } == true) lips.on() }

    /** Makes the puppet at this spot of the window jump and squeak. */
    fun poke(x: Float, y: Float) { val v = gl ?: return; if (now?.calm != false || mic || v.width == 0) return
        v.getLocationInWindow(place); val px = (x - place[0]) / v.width * 2 - 1; val py = 1 - (y - place[1]) / v.height * 2; v.later { if (poke(px, py)) v.post { Sfx.play(Sfx.Kind.SQUEAK); v.buzz() } } }

    /** Follows [at] and [pane] when the page scrolls or gets its size. */
    private fun look() { val v = gl ?: return; boxOf(at, v, seen)?.let { v.later { aim(it[0], it[1], it[2], it[3]) } }; boxOf(pane, v, shown)?.let { v.later { film(it[0], it[1], it[2], it[3]) } } }

    private val lips = object : Choreographer.FrameCallback {
        fun on() = Choreographer.getInstance().postFrameCallback(this)
        fun off() = Choreographer.getInstance().removeFrameCallback(this)
        override fun doFrame(t: Long) { val s = now ?: return; for (i in 0 until minOf(8, s.cast.size)) jaws[i] = s.cast[i].jaw?.invoke()?.coerceIn(0f, 1f) ?: -1f; on() }
    }

    /** The phone can't after all: flat pages from now on. */
    private fun fail(why: Throwable) { Log.w("Flapjaw", "no 3D on this phone", why)
        Handler(Looper.getMainLooper()).post { val v = view ?: return@post; view = null; lips.off(); act.root.removeCallbacks(doze); tries(if (why is OutOfMemoryError) before else 2).apply(); (v.parent as? android.view.ViewGroup)?.removeView(v); if (!act.isDestroyed) act.top?.run { paused(); refresh() } } } // paused: a take or a film must not start anew behind the player's back

    private inner class Stage(ctx: Context) : GLSurfaceView(ctx), GLSurfaceView.Renderer, ViewTreeObserver.OnPreDrawListener {
        // Shapes take a moment to model; a puppet comes on as soon as its own is ready
        @Volatile private var ready = arrayOfNulls<Solid>(8)
        val engine = Engine(PhoneGl()) { ready[it] }
        private val projector = Projector(PhoneGl()) { ready[it] }
        /** The size of what is drawn, which may be less than the view's. */
        @Volatile var wide = 0; @Volatile var high = 0
        @Volatile private var hz = 60f
        /** 60 pictures a second are plenty: fast screens get every second or third of theirs. */
        @Volatile private var beat = 1 / 60f
        /** Battery savers slow the screen down, so it's asked again each time the game comes to the front. */
        fun retime() { hz = act.windowManager.defaultDisplay.refreshRate.coerceIn(30f, 240f); beat = maxOf(1, (hz / 55).toInt()) / hz }
        // What counts is 60 a second, however fast the screen could be
        private val pace = Pace(1 / 60f); private var last = 0L; private var frames = 0; private var lit = 0; @Volatile private var dead = false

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
            Thread({ try { fun one(k: Int) { val s = Puppets.build(k); val r = ready.copyOf(); r[k] = s; ready = r; requestRender() }; fun room(p: Place) { val r = Rooms.build(p); later { open(p, r) } }
                one(1); room(Place.FOYER); room(Place.DRESSING); for (k in 0..7) if (k != 1) one(k); for (p in Place.values().drop(2)) room(p); val a = Rooms.pier(); val b = Thing(a.solid, Bones(1), a.paints); later { piers(a, b) } } catch (e: Throwable) { fail(e) } }, "clay").apply { isDaemon = true; priority = Thread.NORM_PRIORITY - 1 }.start()
        }
        /** On the GL thread, and then draws at least once. A change of page may cost a few slow frames; those don't count. */
        fun later(job: Engine.() -> Unit) { queueEvent { if (!dead) { engine.job(); pace.rest(); projector.stale = true } }; requestRender() }
        private val reels = ArrayList<Projector.() -> Unit>()
        /** The same for the projector, but only while a picture is drawn: in the background queued events run without the graphics chip. */
        fun reel(job: Projector.() -> Unit) { synchronized(reels) { reels.add(job) }; requestRender() }
        private fun reels() { val todo = synchronized(reels) { ArrayList(reels).also { reels.clear() } }; if (todo.isEmpty()) return; pace.rest()
            for (job in todo) try { projector.job() } catch (e: Throwable) { noFilms(e) } }
        /** A keyboard only covers the theatre: a new size would mean new pictures to draw into, just when somebody wants to type. */
        private var high0 = 0 to 0
        override fun onMeasure(w: Int, h: Int) { val a = MeasureSpec.getSize(w); val b = MeasureSpec.getSize(h); if (high0.first != a || high0.second < b) high0 = a to b; setMeasuredDimension(a, high0.second) }

        override fun onAttachedToWindow() { super.onAttachedToWindow(); viewTreeObserver.addOnPreDrawListener(this) }
        override fun onDetachedFromWindow() { viewTreeObserver.removeOnPreDrawListener(this); super.onDetachedFromWindow() }
        override fun onPreDraw(): Boolean { look(); return true }
        override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) { super.onSizeChanged(w, h, ow, oh); seen.fill(-1); shown.fill(-1)
            // The sharpest screens get a slightly smaller picture that the display chip enlarges for free
            val s = minOf(w, h); if (s > 1080) post { holder.setFixedSize((w * 1080L / s).toInt(), (h * 1080L / s).toInt()) } else if (s > 0) post { holder.setSizeFromLayout() } }

        /** [end]: what to do when even the last level crawls. */
        private inline fun judge(dt: Float, end: () -> Unit) { if (saving > 0) return pace.rest(); if (pace.frame(dt)) { engine.level = pace.level; Log.i("Flapjaw", "3D at level ${pace.level}") }; if (pace.tired) { pace.tired = false; end() } }
        private inline fun safe(job: () -> Unit) { if (!dead) try { job() } catch (e: Throwable) { dead = true; fail(e) } }
        override fun onSurfaceCreated(g: GL10?, c: EGLConfig?) = safe { frames = 0; engine.begin(); projector.lost() }
        override fun onSurfaceChanged(g: GL10?, w: Int, h: Int) = safe { engine.level = pace.level; engine.resize(w, h); pace.rest(); wide = w; high = h; projector.stale = true }
        override fun onDrawFrame(g: GL10?) = safe { reels()
            // One a picture, or the page would stand still until the last is made
            if (engine.warm()) { GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0); GLES30.glClearColor(.02f, .01f, .03f, 1f); GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT); requestRender(); return }
            // While it moves; a calm show still gets there first
            val calm = engine.still; var film = projector.showing
            // One of the film's shaders a picture too; the page shows a photo until all are there
            if (try { projector.warm() } catch (e: Throwable) { noFilms(e); projector.put(null); false }) { film = null; pace.rest(); requestRender() }
            if (!calm || film != null) { val wait = last + (beat * .97e9f).toLong() - System.nanoTime(); if (hz > 75 && wait > 1_000_000) Thread.sleep(wait / 1_000_000) }
            val t = System.nanoTime(); val real = (t - last) / 1e9f; val dt = real.coerceIn(0f, .1f); last = t
            if (film != null) {
                val first = film.onFirst != null
                try { projector.show(wide, high, pace.level, !calm, dt) { engine.step(minOf(.1f, if (calm) dt else dt * 2), jaws); engine.draw() } } catch (e: Throwable) { noFilms(e); projector.put(null); requestRender() }
                if (first && film.onFirst == null) { val e = GLES30.glGetError(); Log.i("Flapjaw", if (e == 0) "3D film on" else "GL error $e in a 3D film") }
                judge(real) { noFilms(Exception("too slow for them")); projector.put(null) }; return@safe }
            engine.step(dt, jaws); engine.draw(); frames++
            if (frames == 2) { val e = GLES30.glGetError(); check(e == 0) { "GL error $e" } }
            if (engine.bright && ++lit == 12 && engine.blank()) error("the picture stays black")
            if (frames == 1) { Log.i("Flapjaw", "3D on: ${GLES30.glGetString(GLES30.GL_RENDERER)}, $wide x $high"); postDelayed({ if (!dead) before = 0; proven = true; tries(0).apply() }, 1500) }
            if (!engine.still) { judge(real) { post { if (!tired) { Log.i("Flapjaw", "3D stands still from now on: too slow"); tired = true; now?.let { show(it, at, pane) } } } }; requestRender() }
        }
    }
}
