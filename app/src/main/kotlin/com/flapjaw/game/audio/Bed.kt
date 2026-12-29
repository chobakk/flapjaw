package com.flapjaw.game.audio

import android.content.Context
import android.net.Uri
import android.util.Log
import com.flapjaw.game.model.Clip
import com.flapjaw.game.model.ClipKind
import com.flapjaw.game.scenes.SceneBook
import java.io.File
import java.io.IOException
import java.lang.ref.SoftReference
import java.nio.ByteBuffer
import java.util.UUID

object Bed {
    private const val FILES = 12
    private var last: Pair<String, SoftReference<ShortArray>>? = null

    /** The clip's sound without voices, clip.lengthMs long. Cached; off the main thread. Treat it as read-only. */
    @Synchronized fun of(ctx: Context, clip: Clip): ShortArray {
        val n = msToSamples(clip.lengthMs)
        val source = if (clip.kind == ClipKind.VIDEO) File(clip.dir, "bed.m4a") else File(ctx.packageCodePath)
        // An app update or a re-edited clip makes a new key; hashed, because clip ids can come from strangers
        val key = UUID.nameUUIDFromBytes("${clip.id}|${clip.kind}|$n|${source.lastModified()}|${source.length()}".toByteArray()).toString()
        last?.let { if (it.first == key) it.second.get()?.let { pcm -> return pcm } }
        val dir = File(ctx.cacheDir, "bed").apply { mkdirs() }; val file = File(dir, key)
        val pcm = read(file, n) ?: run {
            val made = if (clip.kind == ClipKind.VIDEO) MediaSound.load(ctx, Uri.fromFile(source), clip.lengthMs) else SceneBook.scene(clip.id).sound()
            // not cached, so a read that failed for a passing reason is tried again
            if (made == null) return ShortArray(n)
            (if (made.size == n) made else made.copyOf(n)).also { write(file, it); prune(dir) }
        }
        last = key to SoftReference(pcm)
        return pcm
    }

    private fun read(f: File, n: Int): ShortArray? {
        if (f.length() != 2L * n) return null
        return try { ShortArray(n).also { ByteBuffer.wrap(f.readBytes()).asShortBuffer().get(it) } } catch (e: Exception) { Log.w("flapjaw", "bed cache", e); null }
    }

    private fun write(f: File, pcm: ShortArray) {
        val tmp = File(f.path + ".tmp")
        try {
            tmp.writeBytes(ByteArray(2 * pcm.size).also { ByteBuffer.wrap(it).asShortBuffer().put(pcm) })
            if (!tmp.renameTo(f)) throw IOException("rename")
        } catch (e: IOException) { Log.w("flapjaw", "bed cache", e); tmp.delete() }
    }

    private fun prune(dir: File) { dir.listFiles().orEmpty().sortedByDescending { it.lastModified() }.drop(FILES).forEach { it.delete() } }
}
