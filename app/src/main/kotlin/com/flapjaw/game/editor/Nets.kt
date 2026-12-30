package com.flapjaw.game.editor

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.content.Context
import java.io.Closeable
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.channels.FileChannel

/**
 * The big networks in assets/nets, made by tools/film-nets.py and run by ONNX Runtime, whose memory is not in the Java heap.
 * Each is loaded when it is first asked for; [close] or [drop] gives its memory back. [read] finds a file by its name.
 */
class Nets(private val read: (String) -> ByteBuffer) : Closeable {
    constructor(ctx: Context) : this({ n -> ctx.assets.openFd("nets/$n").use { f -> FileInputStream(f.fileDescriptor).channel.use { it.map(FileChannel.MapMode.READ_ONLY, f.startOffset, f.length) } } })

    private val open = HashMap<String, Net>()
    operator fun get(name: String): Net = open.getOrPut(name) { Net(read("$name.onnx")) }
    fun drop(name: String) { open.remove(name)?.close() }
    override fun close() { for (n in open.values) n.close(); open.clear() }
    /** The numbers in mean.bin. */
    fun mean(): FloatArray { val b = read("mean.bin").order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer(); return FloatArray(b.remaining()).also { b.get(it) } }

    companion object {
        /** Half the cores: the others are slow ones, and a hot phone slows all of them down. */
        val THREADS = (Runtime.getRuntime().availableProcessors() / 2).coerceIn(1, 3)
        fun floats(n: Int): FloatBuffer = ByteBuffer.allocateDirect(4 * n).order(ByteOrder.nativeOrder()).asFloatBuffer()
    }
}

/** One network. Its threads are as important as the one that made it. */
class Net(model: ByteBuffer) : Closeable {
    private val env = OrtEnvironment.getEnvironment()
    private val s: OrtSession = OrtSession.SessionOptions().use { o ->
        o.setIntraOpNumThreads(Nets.THREADS); o.setInterOpNumThreads(1); o.addConfigEntry("session.intra_op.allow_spinning", "0")
        // Slightly slower, but gives back what it doesn't need at the moment
        o.setCPUArenaAllocator(false); o.setMemoryPatternOptimization(false)
        env.createSession(model, o)
    }
    private val names = s.inputNames.toList()

    /** All outputs. [x] are the inputs with their shapes, in the network's order. */
    fun all(vararg x: Pair<FloatBuffer, LongArray>, more: Map<String, OnnxTensor> = emptyMap()): List<FloatArray> {
        val t = x.mapIndexed { i, (b, shape) -> names[i] to OnnxTensor.createTensor(env, b, shape) }
        try { return s.run(t.toMap() + more).use { r -> r.map { (_, v) -> (v as OnnxTensor).floatBuffer.array() } } } finally { for (p in t) p.second.close() }
    }
    fun run(vararg x: Pair<FloatBuffer, LongArray>): FloatArray = all(*x)[0]
    override fun close() = s.close()
}
