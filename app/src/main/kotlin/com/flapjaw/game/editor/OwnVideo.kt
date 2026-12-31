package com.flapjaw.game.editor

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import com.flapjaw.game.MainActivity
import com.flapjaw.game.Shop
import com.flapjaw.game.T
import com.flapjaw.game.model.Cue
import com.flapjaw.game.model.Clip
import com.flapjaw.game.model.MAX_CLIP_MS
import com.flapjaw.game.model.Role
import com.flapjaw.game.model.Rules
import com.flapjaw.game.play.Sessions
import com.flapjaw.game.ui.*
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import kotlin.concurrent.thread
import kotlin.math.min

class NotVideo : IOException()
class TooShort : IOException()

/** From any video to a film ready to dub, without asking for anything on the way. The pages are [FindScreen] and [PeopleScreen]. */
object OwnVideo {
    // These four need the phone's codecs. Replaced in tests.
    /** The video as something that can be read again and again, and what it is like. The last argument gets the bytes when it has to be fetched first. */
    var open: (Context, Uri, (Long) -> Unit) -> Pair<Uri, VideoInfo> = { ctx, picked, step ->
        val uri = MediaKit.local(ctx, picked, step); val info = MediaKit.probe(ctx, uri)
        if (info == null || !MediaKit.canDecode(info.mime)) { if (uri != picked) File(uri.path!!).delete(); throw if (info == null) NotVideo() else NoDecoder() }
        uri to info
    }
    var scenes: (Context, Uri, VideoInfo, (Int, Float) -> Unit) -> List<Scene> = Scout::scenes
    /** Cuts out from..to, finds the people and saves it as a film with a title. Slow; the last argument gets 0..1 and may throw [Cancelled]. */
    var make: (Context, Uri, VideoInfo, IntRange, String, (Float) -> Unit) -> Clip = { ctx, uri, info, part, name, step ->
        val id = Importer.run(ctx, uri, info, part.first, part.last) { _, f -> step(f * MADE) }; var done = false
        try {
            step(MADE); val dir = File(ClipStore.root(ctx), id); val raw = ClipStore.draft(ctx, id) ?: throw IOException("no draft")
            // Under loud music the old voices hardly get quieter. Then silence is better than two people talking at once
            val hush = raw.roles.none { it.cues.isEmpty() } && Pcm.drop(Pcm.read(File(dir, "mix.pcm")), Pcm.read(File(dir, "voice.pcm")), raw) < 10
            val d = dress(raw, title(name, ClipStore.videos(ctx).map { it.title })).copy(hush = hush)
            val sound = bed(ctx, dir, d); step(1f); runCatching { makeStill(ctx, dir, d.roles, d.offsetMs) }
            runCatching { for (n in SOUNDS) Pcm.pack(File(dir, n)) } // no room for it now: [tidyUp] tries again
            ClipStore.save(ctx, id, d, sound).also { done = true }
        } finally { if (!done) ClipStore.delete(ctx, id) }
    }
    /** The share of the time that [Importer] takes. */
    private const val MADE = 0.97f
    /** Where the steps begin that the player gets to see: cutting, who talks, taking out, putting together. */
    val STEPS = floatArrayOf(0f, 0.1f * MADE, 0.32f * MADE, MADE, 1.01f)
    /** Writes the sound under the players' voices to a new file in the film's folder. */
    var bed: (Context, File, Draft) -> File = { ctx, dir, d -> File(dir, "bed.part").also { MediaKit.writeSound(Pcm.bed(Pcm.read(File(dir, "mix.pcm")), Pcm.read(File(dir, "voice.pcm")), d), it, ctx.cacheDir) } }

    /** One film is saved at a time: a page and [settle] may both want to. */
    private val saving = Any()
    /** Saves corrections, with a new sound where they change it and it can be made here. Slow. See [ClipStore.save]. */
    fun save(ctx: Context, id: String, d: Draft, allowed: () -> Boolean = { true }): Clip = synchronized(saving) {
        val dir = File(ClipStore.root(ctx), id); val was = ClipStore.saved(ctx, id); fun sound(x: Draft) = x.strength to if (x.hush) x.roles.flatMap { it.cues }.map { it.startMs to it.endMs }.toSet() else null
        try { ClipStore.save(ctx, id, d, if (was != null && sound(was) == sound(d) || !File(dir, "mix.pcm").exists()) null else bed(ctx, dir, d), allowed) }
        catch (e: Throwable) { File(dir, "bed.part").delete(); throw e } // a full phone needs the room
    }

    private val SOUNDS = listOf("mix.pcm", "voice.pcm")

    /** Saves edits that were left in a hurry, if the film can be played with them, and returns the film as it is then. Leaves alone what a page or a game has open. Slow. */
    fun settle(ctx: Context, film: String): Clip? = synchronized(saving) {
        val id = ClipStore.latest(film); val d = ClipStore.draft(ctx, id)
        if (d == null || !ClipStore.edited(ctx, id) || !ClipJson.playable(d) || !ClipStore.idle(id)) ClipStore.get(ctx, id)
        else save(ctx, id, d) { ClipStore.idle(id) && ClipStore.draft(ctx, id) == d }
    }
    /** After saving a film from inside a game: its rules go on with the film's new id. */
    fun follow(act: MainActivity) { val s = act.session ?: return; val r = s.state.rules; val ids = r.clipIds.map { ClipStore.latest(it) }; if (ids != r.clipIds) s.setRules(r.copy(clipIds = ids)) }
    /** For a new start of the game: edits from before it was closed, and films of older versions whose sound still takes all the room. */
    fun tidyUp(ctx: Context) { thread(name = "tidy", priority = Thread.MIN_PRIORITY) { for (c in ClipStore.videos(ctx)) try {
        val dir = (settle(ctx, c.id) ?: c).dir; for (n in SOUNDS) File(dir, n).let { if (it.exists()) Pcm.pack(it) }
    } catch (e: Throwable) { android.util.Log.w("flapjaw", "tidying up", e) } } } // it is tried again the next time

    // ---- the last search ----
    private var look: Look? = null
    private fun note(ctx: Context) = File(ctx.cacheDir, "scenes.json")
    /** What was found last, for another scene of the same video, also when Android closed the game in between. Null when that video can't be there any more. */
    @Synchronized fun last(ctx: Context): Look? = (look ?: runCatching { Look.read(note(ctx).readText()) }.getOrNull()?.also { look = it })?.takeIf { it.uri == it.picked || File(it.uri.path!!).exists() }
    @Synchronized fun remember(ctx: Context, l: Look) { look = l; runCatching { note(ctx).writeText(l.write()) } }
    /** For a new start of the game, when it may no longer open what was picked. */
    @Synchronized fun forget(ctx: Context) { look = null; note(ctx).delete(); val old = MediaKit.copies(ctx); if (old.isNotEmpty()) thread(name = "sweep") { old.forEach { it.delete() } } }

    /** What a new film gets so that it can be played at once. */
    fun dress(d: Draft, title: String) = d.copy(title = title, premise = T("own.premise"),
        roles = (if (d.roles.any { it.cues.isEmpty() }) turns(d.lengthMs, 2) else d.roles).map { it.copy(blurb = T("own.blurb")) })

    /** Nobody talks in the video: [people] take turns, so it can be dubbed all the same. */
    fun turns(lengthMs: Int, people: Int): List<Role> {
        val each = min(4000, lengthMs / people); val all = (0 until lengthMs / each).map { Cue(it * each + each / 8, (it + 1) * each - each / 8) }
        return (0 until people).map { p -> Role(T("editor.voice_n", p + 1), "", C.PLAYERS[p], all.filterIndexed { i, _ -> i % people == p }.take(MAX_CUES)) }
    }

    /** Evenly spaced parts, for when no scene stands out. A short video stays whole. */
    fun plain(ms: Int): List<Scene> {
        val n = if (ms <= Scout.WHOLE_MS) 1 else min(4, 1 + ms / 60_000); val len = if (n == 1) min(ms, MAX_CLIP_MS) else 45_000
        return (0 until n).map { val from = ((ms - len).toLong() * (2 * it + 1) / (2 * n)).toInt(); Scene(from, from + len, 0, emptyList(), from + len / 2, 0f) }
    }

    // ---- names ----
    private val machine = "vid video img image mov movie dsc dscn pxl wa mvi gopr clip untitled document file screen recording screenrecorder record rec trim trimmed inshot telegram whatsapp instagram snapchat signal tiktok at edit export final copy new mp4 lv ssstik snaptik savefrom download ویدیو فیلم".split(' ').toSet()
    /** The file's name when a person seems to have given it, else "Our film 1"; never one that is [taken]. */
    fun title(file: String, taken: List<String>): String {
        val words = file.substringBeforeLast('.').split(Regex("[\\s_.+()\\[\\]–-]+")).filter { it.isNotEmpty() }
        // Letters mixed with digits, very long ones and long numbers come from cameras and apps
        fun human(w: String) = w.length <= 14 && w.all { it.isLetter() || !it.isLetterOrDigit() } && w.any { it.isLetter() }
        val named = words.any { human(it) && it.length > 1 && it.lowercase() !in machine }
        var s = if (named) clean(words.filter { human(it) || it.length <= 4 && it.all(Char::isDigit) }.joinToString(" "), 200) else ""
        if (s.length > TITLE_LEN - 4) s = clean(s.take(TITLE_LEN - 3), TITLE_LEN - 4).let { if (' ' in it) it.substringBeforeLast(' ') else it }
        return if (s.isEmpty()) (1..9999).map { T("own.film", it) }.first { it !in taken } else (listOf(s) + (2..9999).map { "$s $it" }).first { it !in taken }
    }
    fun fileName(ctx: Context, uri: Uri): String = runCatching {
        ctx.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { if (it.moveToFirst()) it.getString(0) else null }
    }.getOrNull().orEmpty()

    /** The game on this phone with exactly this film. */
    fun play(act: MainActivity, id: String) = Game(act, Sessions.local(act).apply { setRules(Rules(rounds = 1, clipIds = listOf(ClipStore.latest(id)))) }, shared = true).open()
}

/** What was found in a video. [uri] is [picked] or our copy of it, see [MediaKit.local]. */
class Look(val picked: Uri, val uri: Uri, val info: VideoInfo, val scenes: List<Scene>, /** see [Scout.half] */ val half: Boolean) {
    fun write(): String = JSONObject().put("picked", "$picked").put("uri", "$uri").put("half", half).put("ms", info.durationMs).put("w", info.width).put("h", info.height).put("turn", info.rotation).put("mime", info.mime).put("sound", info.hasSound)
        .put("scenes", JSONArray(scenes.map { s -> JSONObject().put("from", s.fromMs).put("to", s.toMs).put("still", s.stillMs).put("score", s.score.toDouble()).put("talk", JSONArray(s.talk.map { l -> JSONArray(l.flatMap { listOf(it.startMs, it.endMs) }) })) })).toString()
    companion object {
        fun read(s: String): Look { val o = JSONObject(s); val a = o.getJSONArray("scenes")
            return Look(Uri.parse(o.getString("picked")), Uri.parse(o.getString("uri")), VideoInfo(o.getInt("ms"), o.getInt("w"), o.getInt("h"), o.getInt("turn"), o.getString("mime"), o.getBoolean("sound")), (0 until a.length()).map { a.getJSONObject(it) }.map { x ->
                val t = x.getJSONArray("talk"); val talk = (0 until t.length()).map { t.getJSONArray(it) }.map { l -> (0 until l.length() / 2).map { Cue(l.getInt(2 * it), l.getInt(2 * it + 1)) } }
                Scene(x.getInt("from"), x.getInt("to"), talk.size, talk, x.getInt("still"), x.getDouble("score").toFloat()) }, o.getBoolean("half")) }
    }
}

/** Your own video: the films made so far, another scene of the last video, or a new one. */
fun Screen.ownVideo() {
    Making.now?.let { return act.go(FindScreen(act, it.picked)) }
    val l = OwnVideo.last(act)
    if (act.session == null && (l != null || ClipStore.videos(act).isNotEmpty())) return act.go(ClipsScreen(act, own = true))
    if (Shop.left(act) == 0) return Shop.open(act) // before the work, not after it
    if (l == null) return pickVideo()
    sheet { close -> panel(title(T("own.title"), 30), button(T("own.more"), C.INK, 24) { close(); act.go(FindScreen(act, l.picked)) }, button(T("own.another")) { close(); pickVideo() }, button(T("app.cancel"), sp = 19) { close() }, gap = 14) }
}
/** Asks for a video and goes on with it. */
fun Screen.pickVideo(then: (Uri) -> Unit = { act.go(FindScreen(act, it)) }) =
    act.launch(Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("video/*")) { i -> i?.data?.let(then) }
