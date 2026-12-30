package com.flapjaw.game.editor

import android.app.ActivityManager
import android.content.Context
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLExt
import android.opengl.GLES20
import android.view.Surface
import com.flapjaw.game.scenes.Acted
import com.flapjaw.game.stage.PhoneGl
import com.flapjaw.game.stage.Projector
import com.flapjaw.game.stage.Puppets
import java.io.IOException

/** Draws a film acted in 3D onto an encoder's [out] surface, picture by picture, with a set, a cast and an OpenGL of its own: the theatre on the screen goes on meanwhile. Use it on one thread. */
internal class Reshoot(film: Acted, out: Surface, private val w: Int, private val h: Int) {
    private val play = film.play().apply { build() }; private val projector = Projector(PhoneGl()) { Puppets.build(it) }; private val jaws = FloatArray(8)
    private val display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY); private var context = EGL14.EGL_NO_CONTEXT; private var window = EGL14.EGL_NO_SURFACE
    /** This chip knows no turns, so it gets a pause after every picture, or the pages would hang meanwhile. */
    private var rude = false

    init {
        try {
            val v = IntArray(2); need(EGL14.eglInitialize(display, v, 0, v, 1)); val c = arrayOfNulls<EGLConfig>(1); val none = EGL14.EGL_NONE
            need(EGL14.eglChooseConfig(display, intArrayOf(EGL14.EGL_RED_SIZE, 8, EGL14.EGL_GREEN_SIZE, 8, EGL14.EGL_BLUE_SIZE, 8, EGL14.EGL_RENDERABLE_TYPE, 0x40 /* GLES 3 */, 0x3142 /* recordable */, 1, none), 0, c, 0, 1, v, 0) && v[0] > 0)
            // The game's own pictures go first where the chip knows about turns
            val last = if ("EGL_IMG_context_priority" in EGL14.eglQueryString(display, EGL14.EGL_EXTENSIONS).orEmpty()) intArrayOf(0x3100, 0x3103) else IntArray(0)
            rude = last.isEmpty()
            context = EGL14.eglCreateContext(display, c[0], EGL14.EGL_NO_CONTEXT, intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 3) + last + none, 0); need(context != EGL14.EGL_NO_CONTEXT)
            window = EGL14.eglCreateWindowSurface(display, c[0], out, intArrayOf(none), 0)
            need(EGL14.eglMakeCurrent(display, window, window, context))
        } catch (e: Throwable) { release(); throw e }
    }

    /** The picture at [ms], to be shown at [atNs]. */
    fun shoot(ms: Int, mouths: FloatArray, atNs: Long) {
        val t = System.nanoTime(); mouths.copyInto(jaws, 0, 0, minOf(8, mouths.size)); projector.still(play, ms / 1000f, jaws, w, h)
        EGLExt.eglPresentationTimeANDROID(display, window, atNs); need(EGL14.eglSwapBuffers(display, window))
        if (rude) { GLES20.glFinish(); Thread.sleep(minOf(300, (System.nanoTime() - t) / 3_000_000)) }
    }

    fun release() {
        EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
        if (window != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(display, window); if (context != EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(display, context)
    }
    private fun need(ok: Boolean) { if (!ok) throw IOException("OpenGL ${EGL14.eglGetError()}") }

    companion object {
        /** Not where the theatre behind the pages has given up, see World. */
        fun can(c: Context) = c.getSystemService(ActivityManager::class.java).deviceConfigurationInfo.reqGlEsVersion >= 0x30000 && c.getSharedPreferences("stage", 0).getInt("tries", 0) < 2
    }
}
