package com.flapjaw.game.editor

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import com.flapjaw.game.MainActivity
import com.flapjaw.game.T
import com.flapjaw.game.model.Cue
import com.flapjaw.game.model.Clip
import com.flapjaw.game.model.MAX_CLIP_MS
import com.flapjaw.game.model.Role
import com.flapjaw.game.model.Rules
import com.flapjaw.game.play.Sessions
import com.flapjaw.game.ui.C
import com.flapjaw.game.ui.Game
import com.flapjaw.game.ui.Screen
import java.io.File
import java.io.IOException
import kotlin.math.min

class NotVideo : IOException()
class TooShort : IOException()

/** From any video to a film ready to dub, without asking for anything on the way. The pages are [FindScreen] and [PeopleScreen]. */
object OwnVideo {
    // These three need the phone's codecs. Replaced in tests.
    var open: (Context, Uri, () -> Unit) -> Pair<Uri, VideoInfo> = { ctx, picked, step -> val uri = MediaKit.local(ctx, picked, step); uri to (MediaKit.probe(ctx, uri) ?: throw NotVideo()) }
    var scenes: (Context, Uri, VideoInfo, (Int, Float) -> Unit) -> List<Scene> = Scout::scenes
    /** Cuts out from..to, finds the people and saves it as a film with a title. Slow; the last argument gets 0..1 and may throw [Cancelled]. */
    var make: (MainActivity, Uri, VideoInfo, IntRange, String, (Float) -> Unit) -> Clip = { act, uri, info, part, name, step ->
        val id = Importer.run(act, uri, info, part.first, part.last) { _, f -> step(f * 0.9f) }; var done = false
        try {
            step(0.9f); val dir = File(ClipStore.root(act), id); val d = dress(ClipStore.draft(act, id) ?: throw IOException("no draft"), title(name, ClipStore.videos(act).map { it.title }))
            val bed = File(dir, "bed.part"); MediaKit.writeSound(Pcm.bed(Pcm.read(File(dir, "mix.pcm")), Pcm.read(File(dir, "voice.pcm")), d), bed, act.cacheDir)
            step(1f); ClipStore.save(act, id, d, bed).also { done = true }
        } finally { if (!done) ClipStore.delete(act, id) }
    }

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
        val n = if (ms <= 75_000) 1 else min(4, 1 + ms / 60_000); val len = if (n == 1) min(ms, MAX_CLIP_MS) else 45_000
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
    fun play(act: MainActivity, id: String) = Game(act, Sessions.local(act).apply { setRules(Rules(rounds = 1, clipIds = listOf(id))) }, shared = true).open()
}

/** Asks for a video and goes on with it. */
fun Screen.pickVideo(then: (Uri) -> Unit = { act.go(FindScreen(act, it)) }) =
    act.launch(Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("video/*")) { i -> i?.data?.let(then) }
