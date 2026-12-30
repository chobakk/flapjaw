package com.flapjaw.game.editor

import com.flapjaw.game.model.*
import com.flapjaw.game.ui.C
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

const val MAX_ROLES = 6
const val MAX_CUES = 80
const val MIN_CUE_MS = 300
const val TITLE_LEN = 40
const val PREMISE_LEN = 160
const val NAME_LEN = 16
const val BLURB_LEN = 60
const val HINT_LEN = 60

fun newClipId() = UUID.randomUUID().toString().replace("-", "").take(16)
/** Ids become folder names, so nothing but letters, digits and dashes gets through. */
fun safeId(id: String) = id.length in 1..40 && id.all { it in 'a'..'z' || it in 'A'..'Z' || it in '0'..'9' || it == '-' }

/** What can be changed about a clip in the editor. */
data class Draft(
    val title: String = "",
    val premise: String = "",
    val roles: List<Role> = emptyList(),
    val lengthMs: Int = 0,
    /** How much of the separated voice to take out, 0..1. At 0.9 what is left can still be understood. */
    val strength: Float = 1f,
    /** Silence the film completely while somebody has a line. */
    val hush: Boolean = false,
    /** Where the clip starts inside video.mp4, which can only be cut at certain frames. */
    val offsetMs: Int = 0,
    val author: String = "",
    /** See Clip.voice. */
    val voice: String = "",
)

/** One line, no control characters or text-direction tricks, not cut inside a surrogate pair. */
fun clean(s: String, max: Int): String {
    val t = s.map { if (it == '\n' || it == '\t') ' ' else it }.filter { !it.isISOControl() && it !in '\u202A'..'\u202E' && it !in '\u2066'..'\u2069' }.joinToString("").trim()
    return if (t.length <= max) t else t.take(if (t[max - 1].isHighSurrogate()) max - 1 else max)
}

/** Sorted, inside the clip, long enough and never overlapping. */
fun tidy(cues: List<Cue>, lengthMs: Int): List<Cue> {
    var from = 0
    return cues.sortedBy { it.startMs }.mapNotNull { c ->
        val s = c.startMs.coerceIn(from, maxOf(from, lengthMs)); val e = c.endMs.coerceIn(0, lengthMs)
        if (e - s < MIN_CUE_MS) null else { from = e; Cue(s, e, clean(c.hint, HINT_LEN)) }
    }.take(MAX_CUES)
}

object ClipJson {
    fun write(d: Draft, id: String): String = JSONObject()
        .put("v", 1).put("id", id).put("title", d.title).put("premise", d.premise).put("author", d.author)
        .put("lengthMs", d.lengthMs).put("offsetMs", d.offsetMs).put("strength", d.strength.toDouble()).put("hush", d.hush)
        .put("roles", JSONArray(d.roles.map { r ->
            JSONObject().put("name", r.name).put("blurb", r.blurb).put("color", r.color)
                .put("cues", JSONArray(r.cues.map { JSONObject().put("s", it.startMs).put("e", it.endMs).put("hint", it.hint) }))
        })).apply { if (d.voice.isNotEmpty()) put("voice", d.voice) }.toString()

    /** Id and contents, with every value forced into range. Throws on anything that is not a clip description. */
    fun read(json: String): Pair<String, Draft> {
        val o = JSONObject(json)
        val len = o.getInt("lengthMs").coerceAtMost(MAX_CLIP_MS)
        require(len >= 1000)
        val rs = o.getJSONArray("roles")
        val roles = (0 until minOf(rs.length(), MAX_ROLES)).map { i ->
            val r = rs.getJSONObject(i); val cs = r.getJSONArray("cues")
            Role(
                clean(r.optString("name"), NAME_LEN), clean(r.optString("blurb"), BLURB_LEN), r.optInt("color").let { if (it in C.PLAYERS) it else C.PLAYERS[i] }, // names are printed on it in ink
                tidy((0 until minOf(cs.length(), MAX_CUES)).map { k -> cs.getJSONObject(k).let { Cue(it.getInt("s"), it.getInt("e"), it.optString("hint")) } }, len),
            )
        }
        return o.optString("id") to Draft(
            clean(o.optString("title"), TITLE_LEN), clean(o.optString("premise"), PREMISE_LEN), roles, len,
            o.optDouble("strength", 0.9).let { if (it.isNaN()) 0.9 else it.coerceIn(0.0, 1.0) }.toFloat(), o.optBoolean("hush"),
            o.optInt("offsetMs").coerceIn(0, 60_000), clean(o.optString("author"), NAME_LEN),
            o.optString("voice").take(len / 20 + 1),
        )
    }

    /** Playable only when every role has a name and a line. */
    fun playable(d: Draft) = d.title.isNotEmpty() && d.roles.isNotEmpty() && d.roles.all { it.name.isNotEmpty() && it.cues.isNotEmpty() }

    fun clip(id: String, dir: File, d: Draft) = Clip(id, d.title, d.premise, d.lengthMs, d.roles, ClipKind.VIDEO, dir, d.author, d.voice)
}
