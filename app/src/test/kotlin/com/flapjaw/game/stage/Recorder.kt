package com.flapjaw.game.stage

import android.opengl.GLES30 as G
import java.io.File
import java.io.Writer
import java.nio.ByteBuffer
import java.util.Base64

/** Writes every GL call to a file, one JSON list a line, for tools/glview/view.js. Answers like a phone that can do everything. */
class Recorder(f: File) : Gl {
    private val w: Writer = f.apply { parentFile!!.mkdirs() }.bufferedWriter(); private var next = 1
    var calls = 0; private set
    private fun arg(a: Any?): String = when (a) {
        is String -> buildString { append('"'); for (c in a) when (c) { '"' -> append("\\\""); '\\' -> append("\\\\"); '\n' -> append("\\n"); else -> append(c) }; append('"') }
        is FloatArray -> a.joinToString(",", "[", "]") { check(!it.isNaN() && !it.isInfinite()) { "a number got lost" }; it.toString() }
        is IntArray -> a.joinToString(",", "[", "]")
        is ByteBuffer -> { val b = ByteArray(a.remaining()); a.duplicate().get(b); "\"" + Base64.getEncoder().encodeToString(b) + "\"" }
        else -> a.toString()
    }
    private fun log(name: String, vararg a: Any?) { calls++; w.write(a.joinToString(",", "[\"$name\"" + if (a.isEmpty()) "" else ",", "]\n") { arg(it) }) }
    private fun make(name: String, vararg a: Any?): Int { val id = next++; log(name, id, *a); return id }
    /** Size of the picture that follows. */
    fun canvas(width: Int, height: Int) = log("canvas", width, height)
    /** Save what is on the screen now as name.png. */
    fun snap(name: String) = log("snap", name)
    fun close() = w.close()
    override fun getString(name: Int): String? = if (name == G.GL_EXTENSIONS) "GL_EXT_color_buffer_float" else "recorder"
    override fun getError() = 0
    override fun createShader(type: Int) = make("createShader", type)
    override fun shaderSource(s: Int, src: String) = log("shaderSource", s, src)
    override fun compileShader(s: Int) = log("compileShader", s)
    override fun shaderOk(s: Int): String? { log("shaderOk", s); return null }
    override fun deleteShader(s: Int) = log("deleteShader", s)
    override fun createProgram() = make("createProgram")
    override fun attachShader(p: Int, s: Int) = log("attachShader", p, s)
    override fun linkProgram(p: Int) = log("linkProgram", p)
    override fun programOk(p: Int): String? { log("programOk", p); return null }
    override fun useProgram(p: Int) = log("useProgram", p)
    override fun getUniformLocation(p: Int, name: String) = make("getUniformLocation", p, name)
    override fun uniform1i(at: Int, v: Int) = log("uniform1i", at, v)
    override fun uniform4fv(at: Int, count: Int, v: FloatArray) = log("uniform4fv", at, count, v)
    override fun uniformMatrix4fv(at: Int, v: FloatArray) = log("uniformMatrix4fv", at, v)
    override fun genBuffer() = make("genBuffer")
    override fun bindBuffer(type: Int, b: Int) = log("bindBuffer", type, b)
    override fun bufferData(type: Int, bytes: ByteBuffer, use: Int) = log("bufferData", type, bytes, use)
    override fun deleteBuffer(b: Int) = log("deleteBuffer", b)
    override fun genVertexArray() = make("genVertexArray")
    override fun bindVertexArray(a: Int) = log("bindVertexArray", a)
    override fun deleteVertexArray(a: Int) = log("deleteVertexArray", a)
    override fun enableVertexAttribArray(i: Int) = log("enableVertexAttribArray", i)
    override fun vertexAttribPointer(i: Int, size: Int, type: Int, normal: Boolean, stride: Int, from: Int) = log("vertexAttribPointer", i, size, type, normal, stride, from)
    override fun vertexAttribIPointer(i: Int, size: Int, type: Int, stride: Int, from: Int) = log("vertexAttribIPointer", i, size, type, stride, from)
    override fun genTexture() = make("genTexture")
    override fun activeTexture(unit: Int) = log("activeTexture", unit)
    override fun bindTexture(type: Int, t: Int) = log("bindTexture", type, t)
    override fun texParameteri(type: Int, name: Int, v: Int) = log("texParameteri", type, name, v)
    override fun texStorage2D(type: Int, levels: Int, format: Int, w: Int, h: Int) = log("texStorage2D", type, levels, format, w, h)
    override fun texSubImage2D(type: Int, w: Int, h: Int, format: Int, kind: Int, bytes: ByteBuffer) = log("texSubImage2D", type, w, h, format, kind, bytes)
    override fun generateMipmap(type: Int) = log("generateMipmap", type)
    override fun deleteTexture(t: Int) = log("deleteTexture", t)
    override fun genFramebuffer() = make("genFramebuffer")
    override fun bindFramebuffer(type: Int, f: Int) = log("bindFramebuffer", type, f)
    override fun framebufferTexture2D(type: Int, slot: Int, kind: Int, t: Int) = log("framebufferTexture2D", type, slot, kind, t)
    override fun checkFramebufferStatus(type: Int): Int { log("checkFramebufferStatus", type); return G.GL_FRAMEBUFFER_COMPLETE }
    override fun invalidateFramebuffer(type: Int, slot: IntArray) = log("invalidateFramebuffer", type, slot)
    override fun deleteFramebuffer(f: Int) = log("deleteFramebuffer", f)
    override fun drawBuffer(b: IntArray) = log("drawBuffer", b)
    override fun viewport(x: Int, y: Int, w: Int, h: Int) = log("viewport", x, y, w, h)
    override fun scissor(x: Int, y: Int, w: Int, h: Int) = log("scissor", x, y, w, h)
    override fun copyTexSubImage2D(type: Int, w: Int, h: Int) = log("copyTexSubImage2D", type, w, h)
    override fun clearColor(r: Float, g: Float, b: Float, a: Float) = log("clearColor", r, g, b, a)
    override fun clear(mask: Int) = log("clear", mask)
    override fun enable(c: Int) = log("enable", c)
    override fun disable(c: Int) = log("disable", c)
    override fun depthMask(on: Boolean) = log("depthMask", on)
    override fun cullFace(side: Int) = log("cullFace", side)
    override fun blendFunc(from: Int, to: Int) = log("blendFunc", from, to)
    override fun polygonOffset(a: Float, b: Float) = log("polygonOffset", a, b)
    override fun drawElements(mode: Int, count: Int, type: Int, from: Int) = log("drawElements", mode, count, type, from)
    override fun drawElementsInstanced(mode: Int, count: Int, type: Int, from: Int, times: Int) = log("drawElementsInstanced", mode, count, type, from, times)
    override fun drawArrays(mode: Int, first: Int, count: Int) = log("drawArrays", mode, first, count)
    /** Something grey, as if a picture had been there. */
    override fun readPixels(x: Int, y: Int, w: Int, h: Int, into: ByteBuffer) { for (i in 0 until into.capacity()) into.put(i, 99) }
}
