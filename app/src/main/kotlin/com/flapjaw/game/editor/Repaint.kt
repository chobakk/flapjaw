package com.flapjaw.game.editor

import android.graphics.SurfaceTexture
import android.opengl.*
import android.view.Surface
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.Semaphore
import java.util.concurrent.TimeUnit

/**
 * Paints decoded pictures onto an encoder's [out] surface with OpenGL. A decoder that draws there by itself gave a film
 * that never moves on Android 8. Use it on one thread, and not the main one: that one says when a picture has arrived.
 */
internal class Repaint(out: Surface, w: Int = 0, h: Int = 0) {
    private val display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
    private var context = EGL14.EGL_NO_CONTEXT; private var window = EGL14.EGL_NO_SURFACE
    private val arrived = Semaphore(0); private var picture: SurfaceTexture? = null; private val turn = FloatArray(16); private var turnAt = 0
    /** Where the decoder draws, or a canvas; a canvas needs the size said beforehand. */
    val input: Surface

    init {
        try {
            val v = IntArray(2); need(EGL14.eglInitialize(display, v, 0, v, 1))
            val c = arrayOfNulls<EGLConfig>(1); val none = EGL14.EGL_NONE
            need(EGL14.eglChooseConfig(display, intArrayOf(EGL14.EGL_RED_SIZE, 8, EGL14.EGL_GREEN_SIZE, 8, EGL14.EGL_BLUE_SIZE, 8, EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT, 0x3142 /* recordable */, 1, none), 0, c, 0, 1, v, 0) && v[0] > 0)
            context = EGL14.eglCreateContext(display, c[0], EGL14.EGL_NO_CONTEXT, intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, none), 0)
            window = EGL14.eglCreateWindowSurface(display, c[0], out, intArrayOf(none), 0)
            need(EGL14.eglMakeCurrent(display, window, window, context))
            val p = GLES20.glCreateProgram()
            shader(p, GLES20.GL_VERTEX_SHADER, "attribute vec4 at; uniform mat4 turn; varying vec2 spot; void main() { gl_Position = at; spot = (turn * vec4(at.xy * 0.5 + 0.5, 0.0, 1.0)).xy; }")
            shader(p, GLES20.GL_FRAGMENT_SHADER, "#extension GL_OES_EGL_image_external : require\nprecision mediump float; varying highp vec2 spot; uniform samplerExternalOES film; void main() { gl_FragColor = texture2D(film, spot); }")
            GLES20.glLinkProgram(p); GLES20.glGetProgramiv(p, GLES20.GL_LINK_STATUS, v, 0); need(v[0] != 0); GLES20.glUseProgram(p)
            val corners = ByteBuffer.allocateDirect(32).order(ByteOrder.nativeOrder()).asFloatBuffer().apply { put(floatArrayOf(-1f, -1f, 1f, -1f, -1f, 1f, 1f, 1f)); position(0) }
            val at = GLES20.glGetAttribLocation(p, "at"); GLES20.glEnableVertexAttribArray(at); GLES20.glVertexAttribPointer(at, 2, GLES20.GL_FLOAT, false, 0, corners)
            turnAt = GLES20.glGetUniformLocation(p, "turn")
            GLES20.glGenTextures(1, v, 0); GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, v[0])
            for (k in intArrayOf(GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_TEXTURE_MAG_FILTER)) GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, k, GLES20.GL_LINEAR)
            for (k in intArrayOf(GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_TEXTURE_WRAP_T)) GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, k, GLES20.GL_CLAMP_TO_EDGE)
            val t = SurfaceTexture(v[0]); picture = t; if (w > 0) t.setDefaultBufferSize(w, h); t.setOnFrameAvailableListener { arrived.release() }; input = Surface(t)
        } catch (e: Throwable) { release(); throw e }
    }

    /** Call after the decoder was told to draw one picture: passes it on, to be shown at [atNs]. */
    fun pass(atNs: Long) {
        if (!arrived.tryAcquire(3, TimeUnit.SECONDS)) throw IOException("no picture came")
        val t = picture!!; t.updateTexImage(); t.getTransformMatrix(turn); GLES20.glUniformMatrix4fv(turnAt, 1, false, turn, 0)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        EGLExt.eglPresentationTimeANDROID(display, window, atNs); need(EGL14.eglSwapBuffers(display, window))
    }

    fun release() {
        picture?.release(); EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
        if (window != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(display, window); if (context != EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(display, context)
    }

    private fun shader(p: Int, kind: Int, text: String) { val s = GLES20.glCreateShader(kind); GLES20.glShaderSource(s, text); GLES20.glCompileShader(s); GLES20.glAttachShader(p, s) }
    private fun need(ok: Boolean) { if (!ok) throw IOException("OpenGL ${EGL14.eglGetError()}") }
}
