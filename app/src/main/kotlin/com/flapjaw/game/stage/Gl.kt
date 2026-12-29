package com.flapjaw.game.stage

import android.opengl.GLES30 as G
import java.nio.Buffer
import java.nio.ByteBuffer

/** The GL calls the theatre uses, one to one. Tests put a recorder here and replay it in a browser (tools/glview), which shows the very same frames. */
interface Gl {
    fun getString(name: Int): String?
    fun getError(): Int
    fun createShader(type: Int): Int
    fun shaderSource(s: Int, src: String)
    fun compileShader(s: Int)
    fun shaderOk(s: Int): String?
    fun deleteShader(s: Int)
    fun createProgram(): Int
    fun attachShader(p: Int, s: Int)
    fun linkProgram(p: Int)
    fun programOk(p: Int): String?
    fun useProgram(p: Int)
    fun getUniformLocation(p: Int, name: String): Int
    fun uniform1i(at: Int, v: Int)
    fun uniform4fv(at: Int, count: Int, v: FloatArray)
    fun uniformMatrix4fv(at: Int, v: FloatArray)
    fun genBuffer(): Int
    fun bindBuffer(type: Int, b: Int)
    fun bufferData(type: Int, bytes: ByteBuffer, use: Int)
    fun deleteBuffer(b: Int)
    fun genVertexArray(): Int
    fun bindVertexArray(a: Int)
    fun deleteVertexArray(a: Int)
    fun enableVertexAttribArray(i: Int)
    fun vertexAttribPointer(i: Int, size: Int, type: Int, normal: Boolean, stride: Int, from: Int)
    fun vertexAttribIPointer(i: Int, size: Int, type: Int, stride: Int, from: Int)
    fun genTexture(): Int
    fun activeTexture(unit: Int)
    fun bindTexture(type: Int, t: Int)
    fun texParameteri(type: Int, name: Int, v: Int)
    fun texStorage2D(type: Int, levels: Int, format: Int, w: Int, h: Int)
    fun texSubImage2D(type: Int, w: Int, h: Int, format: Int, kind: Int, bytes: ByteBuffer)
    fun generateMipmap(type: Int)
    fun deleteTexture(t: Int)
    fun genFramebuffer(): Int
    fun bindFramebuffer(type: Int, f: Int)
    fun framebufferTexture2D(type: Int, slot: Int, kind: Int, t: Int)
    fun checkFramebufferStatus(type: Int): Int
    fun invalidateFramebuffer(type: Int, slot: IntArray)
    fun deleteFramebuffer(f: Int)
    fun drawBuffer(b: IntArray)
    fun viewport(x: Int, y: Int, w: Int, h: Int)
    fun scissor(x: Int, y: Int, w: Int, h: Int)
    /** What was drawn last, from the lower left corner, into the texture bound now. */
    fun copyTexSubImage2D(type: Int, w: Int, h: Int)
    fun clearColor(r: Float, g: Float, b: Float, a: Float)
    fun clear(mask: Int)
    fun enable(c: Int)
    fun disable(c: Int)
    fun depthMask(on: Boolean)
    fun cullFace(side: Int)
    fun blendFunc(from: Int, to: Int)
    fun polygonOffset(a: Float, b: Float)
    fun drawElements(mode: Int, count: Int, type: Int, from: Int)
    fun drawElementsInstanced(mode: Int, count: Int, type: Int, from: Int, times: Int)
    fun drawArrays(mode: Int, first: Int, count: Int)
    fun readPixels(x: Int, y: Int, w: Int, h: Int, into: ByteBuffer)
}

/** The phone's own GL. Only on the GL thread. */
class PhoneGl : Gl {
    private val one = IntArray(1)
    override fun getString(name: Int): String? = G.glGetString(name)
    override fun getError() = G.glGetError()
    override fun createShader(type: Int) = G.glCreateShader(type)
    override fun shaderSource(s: Int, src: String) = G.glShaderSource(s, src)
    override fun compileShader(s: Int) = G.glCompileShader(s)
    override fun shaderOk(s: Int): String? { G.glGetShaderiv(s, G.GL_COMPILE_STATUS, one, 0); return if (one[0] != 0) null else "shader: " + G.glGetShaderInfoLog(s) }
    override fun deleteShader(s: Int) = G.glDeleteShader(s)
    override fun createProgram() = G.glCreateProgram()
    override fun attachShader(p: Int, s: Int) = G.glAttachShader(p, s)
    override fun linkProgram(p: Int) = G.glLinkProgram(p)
    override fun programOk(p: Int): String? { G.glGetProgramiv(p, G.GL_LINK_STATUS, one, 0); return if (one[0] != 0) null else "program: " + G.glGetProgramInfoLog(p) }
    override fun useProgram(p: Int) = G.glUseProgram(p)
    override fun getUniformLocation(p: Int, name: String) = G.glGetUniformLocation(p, name)
    override fun uniform1i(at: Int, v: Int) = G.glUniform1i(at, v)
    override fun uniform4fv(at: Int, count: Int, v: FloatArray) = G.glUniform4fv(at, count, v, 0)
    override fun uniformMatrix4fv(at: Int, v: FloatArray) = G.glUniformMatrix4fv(at, 1, false, v, 0)
    override fun genBuffer(): Int { G.glGenBuffers(1, one, 0); return one[0] }
    override fun bindBuffer(type: Int, b: Int) = G.glBindBuffer(type, b)
    override fun bufferData(type: Int, bytes: ByteBuffer, use: Int) = G.glBufferData(type, bytes.remaining(), bytes, use)
    override fun deleteBuffer(b: Int) { one[0] = b; G.glDeleteBuffers(1, one, 0) }
    override fun genVertexArray(): Int { G.glGenVertexArrays(1, one, 0); return one[0] }
    override fun bindVertexArray(a: Int) = G.glBindVertexArray(a)
    override fun deleteVertexArray(a: Int) { one[0] = a; G.glDeleteVertexArrays(1, one, 0) }
    override fun enableVertexAttribArray(i: Int) = G.glEnableVertexAttribArray(i)
    override fun vertexAttribPointer(i: Int, size: Int, type: Int, normal: Boolean, stride: Int, from: Int) = G.glVertexAttribPointer(i, size, type, normal, stride, from)
    override fun vertexAttribIPointer(i: Int, size: Int, type: Int, stride: Int, from: Int) = G.glVertexAttribIPointer(i, size, type, stride, from)
    override fun genTexture(): Int { G.glGenTextures(1, one, 0); return one[0] }
    override fun activeTexture(unit: Int) = G.glActiveTexture(unit)
    override fun bindTexture(type: Int, t: Int) = G.glBindTexture(type, t)
    override fun texParameteri(type: Int, name: Int, v: Int) = G.glTexParameteri(type, name, v)
    override fun texStorage2D(type: Int, levels: Int, format: Int, w: Int, h: Int) = G.glTexStorage2D(type, levels, format, w, h)
    override fun texSubImage2D(type: Int, w: Int, h: Int, format: Int, kind: Int, bytes: ByteBuffer) = G.glTexSubImage2D(type, 0, 0, 0, w, h, format, kind, bytes as Buffer)
    override fun generateMipmap(type: Int) = G.glGenerateMipmap(type)
    override fun deleteTexture(t: Int) { one[0] = t; G.glDeleteTextures(1, one, 0) }
    override fun genFramebuffer(): Int { G.glGenFramebuffers(1, one, 0); return one[0] }
    override fun bindFramebuffer(type: Int, f: Int) = G.glBindFramebuffer(type, f)
    override fun framebufferTexture2D(type: Int, slot: Int, kind: Int, t: Int) = G.glFramebufferTexture2D(type, slot, kind, t, 0)
    override fun checkFramebufferStatus(type: Int) = G.glCheckFramebufferStatus(type)
    override fun invalidateFramebuffer(type: Int, slot: IntArray) = G.glInvalidateFramebuffer(type, slot.size, slot, 0)
    override fun deleteFramebuffer(f: Int) { one[0] = f; G.glDeleteFramebuffers(1, one, 0) }
    override fun drawBuffer(b: IntArray) = G.glDrawBuffers(b.size, b, 0)
    override fun viewport(x: Int, y: Int, w: Int, h: Int) = G.glViewport(x, y, w, h)
    override fun scissor(x: Int, y: Int, w: Int, h: Int) = G.glScissor(x, y, w, h)
    override fun copyTexSubImage2D(type: Int, w: Int, h: Int) = G.glCopyTexSubImage2D(type, 0, 0, 0, 0, 0, w, h)
    override fun clearColor(r: Float, g: Float, b: Float, a: Float) = G.glClearColor(r, g, b, a)
    override fun clear(mask: Int) = G.glClear(mask)
    override fun enable(c: Int) = G.glEnable(c)
    override fun disable(c: Int) = G.glDisable(c)
    override fun depthMask(on: Boolean) = G.glDepthMask(on)
    override fun cullFace(side: Int) = G.glCullFace(side)
    override fun blendFunc(from: Int, to: Int) = G.glBlendFunc(from, to)
    override fun polygonOffset(a: Float, b: Float) = G.glPolygonOffset(a, b)
    override fun drawElements(mode: Int, count: Int, type: Int, from: Int) = G.glDrawElements(mode, count, type, from)
    override fun drawElementsInstanced(mode: Int, count: Int, type: Int, from: Int, times: Int) = G.glDrawElementsInstanced(mode, count, type, from, times)
    override fun drawArrays(mode: Int, first: Int, count: Int) = G.glDrawArrays(mode, first, count)
    override fun readPixels(x: Int, y: Int, w: Int, h: Int, into: ByteBuffer) = G.glReadPixels(x, y, w, h, G.GL_RGBA, G.GL_UNSIGNED_BYTE, into)
}
