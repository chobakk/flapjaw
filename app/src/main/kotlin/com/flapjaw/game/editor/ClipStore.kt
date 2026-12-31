package com.flapjaw.game.editor

import android.content.Context
import com.flapjaw.game.audio.Waves
import com.flapjaw.game.model.Clip
import com.flapjaw.game.model.ClipKind
import com.flapjaw.game.scenes.SceneBook
import java.io.DataOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.RandomAccessFile
import java.util.zip.Deflater
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/** Together 80 MB, the most a room sends to the other phones (net/Pipe.kt, MAX_FLAP). */
const val MAX_VIDEO_BYTES = 72L shl 20
private const val MAX_BED_BYTES = 7L shl 20
private const val MAX_JSON_BYTES = 256L shl 10
/** Ends a .flap file whose film brings its original sound along: behind the zip follow that sound, its length and this. 0.2.3 and older refuse a zip with a fourth file in it, but read no further than its end. */
private const val TALK = 0x464A5441
const val MAX_PACK_BYTES = MAX_VIDEO_BYTES + MAX_BED_BYTES + (1L shl 20)

/**
 * Every clip on this phone: the built-in scenes plus player-made videos in files/clips/<id>/.
 *
 * An id names one exact version of a clip: saving an edited clip gives it a new id. So a room or a friend's phone never
 * mixes two versions, and a clip that arrives with an id we already have never replaces anything.
 *
 * Besides clip.json, video.mp4 and bed.m4a a folder may hold draft.json (edits not saved yet; a folder with only that is
 * a clip still being made), mix.pcm and voice.pcm (the sound before and the voices found in it, see [Pcm.pack]), voices.bin (see [Heard];
 * these three only on the maker's phone), talk.m4a (the sound before, as it travels; see audio/Talk) and still.jpg.
 *
 * A clip goes only when the player deletes it.
 */
object ClipStore {
    private val packed = listOf("clip.json", "video.mp4", "bed.m4a")
    private val read = HashMap<File, Clip>()
    /** Opens a video and says whether it has a picture track we can show. Replaced in tests. */
    var canShow: (File) -> Boolean = { MediaKit.probe(it) != null }
    /** Writes sound as an AAC file. Replaced in tests. */
    var sound: (ShortArray, File, File) -> Unit = MediaKit::writeSound

    fun root(ctx: Context) = File(ctx.filesDir, "clips").apply { mkdirs() }

    /** What a game can choose from. */
    fun all(ctx: Context): List<Clip> = SceneBook.scenes.map { it.clip } + videos(ctx)
    fun get(ctx: Context, id: String): Clip? = SceneBook.scenes.firstOrNull { it.clip.id == id }?.clip ?: load(ctx, id)

    /** Player-made clips, the last one saved first. */
    @Synchronized fun videos(ctx: Context): List<Clip> = folders(ctx).mapNotNull { load(ctx, it.name) }.sortedByDescending { savedAt(it) }
    fun savedAt(c: Clip) = File(c.dir, "clip.json").lastModified()
    /** What a clip takes on the phone. */
    fun bytes(c: Clip) = c.dir?.listFiles().orEmpty().sumOf { it.length() }

    /** The ids that edited clips had before, until the game closes. */
    private val newer = java.util.concurrent.ConcurrentHashMap<String, String>()
    /** Where the clip that had this id is now. Only for the player's own pages: in a room an id means one exact version. */
    @Synchronized fun latest(id: String): String { var i = id; while (true) i = newer[i] ?: return i }

    /** The films that pages have open for editing, once for each page. */
    private val opened = ArrayList<String>()
    /** A game is on, and its films must stay as they are. */
    @Volatile var game = false
    /** Call before reading a film for editing. Until [close] only the page itself saves it. Returns the id it has now. */
    @Synchronized fun open(id: String) = latest(id).also { opened.add(it) }
    @Synchronized fun close(id: String) { opened.remove(latest(id)) }
    /** Nobody is in the middle of something with this film. */
    @Synchronized fun idle(id: String) = !game && id !in opened

    /** Clips started but never saved. */
    @Synchronized fun unfinished(ctx: Context): List<String> = folders(ctx).filter { File(it, "draft.json").exists() && !File(it, "clip.json").exists() }.map { it.name }

    private fun folders(ctx: Context) = root(ctx).listFiles().orEmpty().filter { it.isDirectory && safeId(it.name) }

    @Synchronized private fun load(ctx: Context, id: String): Clip? {
        if (!safeId(id)) return null
        val dir = File(root(ctx), id)
        finish(dir)
        val f = File(dir, "clip.json"); if (!f.exists()) { read.remove(dir); return null }
        return read.getOrPut(dir) { runCatching { ClipJson.clip(id, dir, ClipJson.read(f.readText()).second) }.getOrNull() ?: return null }
    }

    /** The editable side of a clip: unsaved edits if there are any, else what was saved. */
    @Synchronized fun draft(ctx: Context, id: String): Draft? {
        val dir = File(root(ctx), id)
        return listOf("draft.json", "clip.json").firstNotNullOfOrNull { n -> File(dir, n).takeIf { it.exists() }?.let { f -> runCatching { ClipJson.read(f.readText()).second }.getOrNull() } }
    }

    /** [sure] waits until it would survive a power cut too; not for the main thread. */
    @Synchronized fun keepDraft(ctx: Context, id: String, d: Draft, sure: Boolean = true) {
        val dir = File(root(ctx), id); if (dir.isDirectory) writeWhole(File(dir, "draft.json"), ClipJson.write(d, id).toByteArray(), sure)
    }
    /** What was last saved, without the edits since. */
    fun saved(ctx: Context, id: String): Draft? = runCatching { ClipJson.read(File(root(ctx), "$id/clip.json").readText()).second }.getOrNull()

    /** Edits of a finished clip that wait to be saved. */
    fun edited(ctx: Context, id: String) = File(root(ctx), "$id/draft.json").exists() && File(root(ctx), "$id/clip.json").exists()
    @Synchronized fun dropDraft(ctx: Context, id: String) { File(File(root(ctx), id), "draft.json").delete() }

    /** Saves edits. [bed] is the new sound, a file in the clip's folder that gets moved; null to keep the old one. Fails when it is not [allowed] at the last moment. Returns the clip under its new id. */
    fun save(ctx: Context, id: String, d: Draft, bed: File?, allowed: () -> Boolean = { true }): Clip {
        if (bed != null) RandomAccessFile(bed, "rw").use { it.fd.sync() } // can take long, and the pages wait for the lock
        return write(ctx, id, d, bed, allowed)
    }
    @Synchronized private fun write(ctx: Context, id: String, d: Draft, bed: File?, allowed: () -> Boolean): Clip {
        if (!allowed()) throw IOException("in use")
        val dir = File(root(ctx), id); val fresh = newClipId()
        if (bed != null) {
            if (!bed.renameTo(File(dir, "bed.m4a.new"))) throw IOException("rename sound")
        } else File(dir, "bed.m4a.new").delete()
        if (bed == null && !File(dir, "bed.m4a").exists()) throw IOException("no sound")
        writeWhole(File(dir, "clip.json.new"), ClipJson.write(d, fresh).toByteArray())
        finish(dir)
        File(dir, "draft.json").delete()
        File(ctx.cacheDir, "packs/$id.flap").delete()
        read.remove(dir)
        val to = File(root(ctx), fresh)
        val now = if (dir.renameTo(to)) fresh.also { newer[id] = it; java.util.Collections.replaceAll(opened, id, fresh) } else id
        return load(ctx, now) ?: throw IOException("not saved")
    }

    /** clip.json.new is written last, so once it exists the save is complete and only the renames may be missing. */
    private fun finish(dir: File) {
        val json = File(dir, "clip.json.new"); if (!json.exists()) return
        File(dir, "bed.m4a.new").let { if (it.exists()) it.renameTo(File(dir, "bed.m4a")) }
        json.renameTo(File(dir, "clip.json")); read.remove(dir)
    }

    private fun writeWhole(f: File, bytes: ByteArray, sure: Boolean = true) {
        val tmp = File(f.path + ".part")
        FileOutputStream(tmp).use { it.write(bytes); if (sure) it.fd.sync() }
        if (!tmp.renameTo(f)) throw IOException("rename ${f.name}")
    }

    /** One .flap file (zip) holding a video clip, for sending to others. Slow; the file may be cleaned up by the system later. */
    fun pack(ctx: Context, clip: Clip): File {
        require(clip.kind == ClipKind.VIDEO && safeId(clip.id))
        val out = File(File(ctx.cacheDir, "packs").apply { mkdirs() }, "${clip.id}.flap")
        // Ids never change meaning, see above; but an older version of the game packed less
        if (out.exists() && out.lastModified() > ctx.packageManager.getPackageInfo(ctx.packageName, 0).lastUpdateTime) return out
        val dir = clip.dir!!; val d = ClipJson.read(File(dir, "clip.json").readText()).second
        val voice = Waves.voice(d.voice, dir); val tmp = File.createTempFile("pack", null, out.parentFile)
        try {
            ZipOutputStream(tmp.outputStream().buffered()).use { z ->
                z.setLevel(Deflater.NO_COMPRESSION) // video and sound are compressed already
                z.putNextEntry(ZipEntry("clip.json")); z.write(ClipJson.write(d.copy(voice = voice), clip.id).toByteArray())
                for (n in listOf("video.mp4", "bed.m4a")) { z.putNextEntry(ZipEntry(n)); File(dir, n).inputStream().use { it.copyTo(z) } }
            }
            talk(ctx, dir, voice)?.takeIf { it.length() in 1..minOf(MAX_BED_BYTES, MAX_PACK_BYTES - tmp.length() - 8) }?.let { f ->
                DataOutputStream(FileOutputStream(tmp, true).buffered()).use { o -> f.inputStream().use { it.copyTo(o) }; o.writeInt(f.length().toInt()); o.writeInt(TALK) }
            }
            if (!tmp.renameTo(out)) throw IOException("rename")
            return out
        } finally { tmp.delete() }
    }

    /** Encodes a video's sound with its voices to send it; null when nobody talks in it. The film goes without when that fails. */
    private fun talk(ctx: Context, dir: File, voice: String): File? {
        val f = File(dir, "talk.m4a"); val mix = File(dir, "mix.pcm")
        if (!f.exists() && mix.exists() && voice.any { it != '0' }) try {
            val tmp = File.createTempFile("talk", null, ctx.cacheDir); try { sound(Pcm.read(mix), tmp, ctx.cacheDir); tmp.renameTo(f) } finally { tmp.delete() }
        } catch (e: Throwable) { android.util.Log.w("flapjaw", "original sound", e) } // also for lack of memory
        return f.takeIf { it.exists() }
    }

    /** Checks and installs a .flap file from a stranger; null if it is not a valid clip. Slow. */
    fun install(ctx: Context, pack: File): Clip? {
        if (pack.length() !in 1..MAX_PACK_BYTES) return null
        val tmp = File(root(ctx), ".in-${newClipId()}").apply { mkdirs() }
        try {
            // Entry names must match the list exactly and are never used as a path
            val seen = HashSet<String>()
            ZipInputStream(pack.inputStream().buffered()).use { z ->
                while (true) {
                    val e = z.nextEntry ?: break
                    if (e.name !in packed || !seen.add(e.name)) return null
                    if (!copy(z, File(tmp, e.name), when (e.name) { "video.mp4" -> MAX_VIDEO_BYTES; "bed.m4a" -> MAX_BED_BYTES; else -> MAX_JSON_BYTES })) return null
                }
            }
            if (seen.size != packed.size) return null
            val (id, d) = ClipJson.read(File(tmp, "clip.json").readText())
            if (!safeId(id) || SceneBook.scenes.any { it.clip.id == id } || !ClipJson.playable(d) || !canShow(File(tmp, "video.mp4"))) return null
            writeWhole(File(tmp, "clip.json"), ClipJson.write(d, id).toByteArray())
            RandomAccessFile(pack, "r").use { f ->
                val end = f.length() - 8; f.seek(end); val n = f.readInt()
                if (f.readInt() == TALK && n in 1..minOf(MAX_BED_BYTES, end)) { f.seek(end - n); File(tmp, "talk.m4a").writeBytes(ByteArray(n).also { f.readFully(it) }) }
            }
            synchronized(this) {
                load(ctx, id)?.let { return it }
                val to = File(root(ctx), id)
                if (to.exists() || !tmp.renameTo(to)) return null
                return load(ctx, id)
            }
        } catch (e: Exception) { return null
        } catch (e: StackOverflowError) { return null // JSON nested to blow the parser
        } finally { tmp.deleteRecursively() }
    }

    /** False when the input is empty or longer than [max]. */
    fun copy(from: InputStream, to: File, max: Long): Boolean {
        val buf = ByteArray(1 shl 16); var n = 0L
        to.outputStream().use { o ->
            while (true) { val k = from.read(buf); if (k < 0) break; n += k; if (n > max) return false; o.write(buf, 0, k) }
        }
        return n > 0
    }

    @Synchronized fun delete(ctx: Context, id: String) {
        if (!safeId(id)) return
        val dir = File(root(ctx), id); read.remove(dir)
        // Out of sight in one step, even if removing the files gets interrupted
        val gone = File(root(ctx), ".gone-$id")
        (if (dir.renameTo(gone)) gone else dir).deleteRecursively()
        File(ctx.cacheDir, "packs/$id.flap").delete()
    }

    /** Clears what interrupted imports and deletes left behind, unless one is running. */
    fun sweep(ctx: Context) { if (Making.now == null) root(ctx).listFiles().orEmpty().filter { it.name.startsWith(".") && it.lastModified() < System.currentTimeMillis() - 3_600_000 }.forEach { it.deleteRecursively() } }

    fun offsetMs(ctx: Context, dir: File): Int = draft(ctx, dir.name)?.offsetMs ?: 0
}
