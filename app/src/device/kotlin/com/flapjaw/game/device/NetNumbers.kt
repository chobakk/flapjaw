package com.flapjaw.game.device

import com.flapjaw.game.editor.Nets
import java.nio.FloatBuffer
import kotlin.math.*

/** What the big networks make of a made-up wave. Asked by the tests on the computer and on the phone, so both have to agree. */
object NetNumbers {
    private class Ask(val net: String, val shapes: List<List<Int>>, val by: Float = 1f, vararg val want: Double)
    private val asks = listOf(
        Ask("voice", listOf(listOf(1, 60, 80)), 1f, 0.025372, 0.014892, -0.0016990, -0.046256),
        Ask("face", listOf(listOf(1, 3, 96, 160)), 120f, 0.65080, 0.53379, 0.63377, 0.72827),
        Ask("who", listOf(listOf(1, 3, 150, 150)), 0.4f, 0.11591, -0.10389, -0.16645, 0.0040474),
        Ask("lips-v", listOf(listOf(1, 25, 112, 112)), 120f, 0.52709, 0.16818, 0.52459, 0.25673),
        Ask("lips-a", listOf(listOf(1, 100, 13)), 5f, 0.99943, 0.0, 0.0024150, 0.0),
        Ask("lips-b", listOf(listOf(1, 25, 128), listOf(1, 25, 128)), 1f, 1.8246, -1.5178, -3.0363, 0.31053),
        Ask("unmix", listOf(listOf(1, 40, 1025, 2)), 0.01f, 0.15378, 0.00080349, 4.2768e-06, -5.1692e-07))

    private fun wave(n: Int, by: Float): FloatBuffer = Nets.floats(n).also { for (i in 0 until n) it.put(i, by * (sin(i * 0.37f) + sin(i * 0.0113f)).let { v -> v * v * v / 4 }) }

    /** What is wrong, by network; [seen] gets the numbers. Every network is asked for its loudness and for three numbers from its first output. */
    fun wrong(nets: Nets, seen: (String) -> Unit = {}): List<String> = asks.mapNotNull { a ->
        val out = nets[a.net].run(*Array(a.shapes.size) { k -> val s = a.shapes[k]; wave(s.fold(1, Int::times), a.by) to LongArray(s.size) { s[it].toLong() } }); nets.drop(a.net)
        val loud = sqrt(out.sumOf { (it * it).toDouble() } / out.size); val got = listOf(loud) + listOf(1, 4, 6).map { out[out.size * it / 7].toDouble() }
        seen("${a.net}: ${got.joinToString { "%.5g".format(java.util.Locale.US, it) }}")
        if (got.size == a.want.size && got.indices.all { abs(got[it] - a.want[it]) < 0.02 * a.want[0] }) null else "${a.net}: $got instead of ${a.want.toList()}"
    }
}
