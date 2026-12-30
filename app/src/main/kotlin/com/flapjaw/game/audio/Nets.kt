package com.flapjaw.game.audio

import java.io.DataInputStream
import java.io.InputStream
import kotlin.math.exp

/** What the neural networks in plain Kotlin share: reading their numbers, and the arithmetic nearly all their time goes to. */
internal class Weights(input: InputStream, mark: Int) {
    private val raw = DataInputStream(input.buffered(1 shl 16)).also { require(it.readInt() == mark) { "not the right model" } }
    /** The next [n] numbers. They are kept as 16-bit floats, low byte first. */
    fun read(n: Int): FloatArray { val b = ByteArray(2 * n); raw.readFully(b); return FloatArray(n) { half(b[2 * it].toInt() and 255 or (b[2 * it + 1].toInt() shl 8)) } }
    private fun half(h: Int): Float {
        val e = h shr 10 and 31; val m = h and 1023; val s = h and 0x8000 shl 16
        return if (e == 0) (if (s != 0) -m else m) * 5.9604645e-8f else Float.fromBits(s or (e + 112 shl 23) or (m shl 13))
    }
    fun end() = raw.use { require(it.read() < 0) { "the model has another shape" } }
}

internal fun lines(w: FloatArray, len: Int) = Array(w.size / len) { w.copyOfRange(it * len, it * len + len) }

/**
 * Nearly all the time goes here: y += eight rows, weighted. Every row is an array of its own and read at the same place
 * as y, because in this form both ART and desktop Java can use vector instructions.
 */
private fun add8(y: FloatArray, x: Array<FloatArray>, w: FloatArray, k: Int, n: Int) {
    val a = x[k]; val b = x[k + 1]; val c = x[k + 2]; val d = x[k + 3]; val e = x[k + 4]; val f = x[k + 5]; val g = x[k + 6]; val h = x[k + 7]
    val s = w[k]; val t = w[k + 1]; val u = w[k + 2]; val v = w[k + 3]; val o = w[k + 4]; val p = w[k + 5]; val q = w[k + 6]; val r = w[k + 7]
    for (i in 0 until n) y[i] += s * a[i] + t * b[i] + u * c[i] + v * d[i] + o * e[i] + p * f[i] + q * g[i] + r * h[i]
}
internal fun add1(y: FloatArray, x: FloatArray, w: Float, n: Int) { for (i in 0 until n) y[i] += w * x[i] }
/** y += the first [k] rows of x, weighted. */
internal fun sum(y: FloatArray, x: Array<FloatArray>, w: FloatArray, k: Int, n: Int = y.size) {
    var i = 0; while (i + 8 <= k) { add8(y, x, w, i, n); i += 8 }; while (i < k) { add1(y, x[i], w[i], n); i++ }
}

/** 1 / (1 + e^-x) from a table: exact to 1e-6, and much faster than exp. */
private val curve = FloatArray(16 * 256 * 2 + 2) { (1 / (1 + exp(16 - it / 256.0))).toFloat() }
internal fun sigmoid(x: Float): Float { val p = (x + 16f) * 256f; if (p <= 0f) return 0f; if (p >= 8192f) return 1f; val i = p.toInt(); val a = curve[i]; return a + (curve[i + 1] - a) * (p - i) }
