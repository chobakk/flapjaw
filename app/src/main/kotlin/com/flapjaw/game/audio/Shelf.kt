package com.flapjaw.game.audio

import android.util.Log
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.ShortBuffer
import java.nio.channels.FileChannel
import kotlin.math.min

/**
 * Keeps a long voice in a nameless file: eight voices of a 3:30 clip are 160 MB, and many phones give an app 256.
 * The file goes away together with this object or the app.
 */
class Shelf(pcm: ShortArray) {
    private val size = pcm.size
    private val filed: ShortBuffer? = if (size <= SMALL) null else try { file(pcm) } catch (e: IOException) { Log.w("flapjaw", "no room for a voice on disk", e); null }
    private val kept: ShortArray? = if (filed == null) pcm else null

    /** A new array each time for a long voice, so don't hold on to it. */
    fun read(): ShortArray = kept ?: ShortArray(size).also { filed!!.duplicate().get(it) }

    private fun file(pcm: ShortArray): ShortBuffer {
        val f = File.createTempFile("voice", null)
        try {
            RandomAccessFile(f, "rw").use { r ->
                val b = ByteBuffer.allocateDirect(1 shl 16).order(ByteOrder.nativeOrder()); var at = 0
                // Written, not mapped for writing: a mapped page that the disk has no room for would kill the app
                while (at < size) {
                    val n = min(b.capacity() / 2, size - at)
                    b.clear(); b.asShortBuffer().put(pcm, at, n); b.limit(2 * n); at += n
                    while (b.hasRemaining()) r.channel.write(b)
                }
                return r.channel.map(FileChannel.MapMode.READ_ONLY, 0, 2L * size).order(ByteOrder.nativeOrder()).asShortBuffer()
            }
        } finally { f.delete() }
    }

    private companion object { const val SMALL = 45 * RATE }
}
