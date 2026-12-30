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
        val source = if (clip.kind == ClipKind.VIDEO) File(clip.dir, "bed.m4a") else File(ctx.packageCodePath); val key = key(clip, source)
        last?.let { if (it.first == key) it.second.get()?.let { pcm -> return pcm } }
        // not cached, so a read that failed for a passing reason is tried again
        val pcm = load(ctx, clip, source) ?: return ShortArray(msToSamples(clip.lengthMs))
        last = key to SoftReference(pcm)
        return pcm
    }

    /** An app update or a re-edited clip makes a new key; hashed, because clip ids can come from strangers */
    private fun key(clip: Clip, source: File) = UUID.nameUUIDFromBytes("${clip.id}|${clip.kind}|${clip.lengthMs}|${source.name}|${source.lastModified()}|${source.length()}".toByteArray()).toString()

    /** The clip's sound from [source], decoded only the first time. Null when it can't be read. */
    @Synchronized internal fun load(ctx: Context, clip: Clip, source: File): ShortArray? {
        val n = msToSamples(clip.lengthMs); val dir = File(ctx.cacheDir, "bed").apply { mkdirs() }; val file = File(dir, key(clip, source))
        return read(file, n) ?: run {
            val made = if (clip.kind == ClipKind.VIDEO) MediaSound.load(ctx, Uri.fromFile(source), clip.lengthMs) else SceneBook.scene(clip.id).sound()
            if (made == null) return null
            (if (made.size == n) made else made.copyOf(n)).also { write(file, it); prune(dir) }
        }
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
