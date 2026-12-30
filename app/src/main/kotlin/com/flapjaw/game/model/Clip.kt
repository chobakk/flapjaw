package com.flapjaw.game.model

import java.io.File

/** A stretch of time in which a role's mouth moves and its player should talk. */
data class Cue(val startMs: Int, val endMs: Int, val hint: String = "")

data class Role(val name: String, val blurb: String, val color: Int, val cues: List<Cue>)

enum class ClipKind { DRAWN, VIDEO }

/**
 * One muted film to dub. DRAWN clips are animated in code (scenes/). VIDEO clips live in [dir]:
 * clip.json, video.mp4 and bed.m4a (sound with the voices taken out).
 */
class Clip(
    val id: String,
    val title: String,
    val premise: String,
    val lengthMs: Int,
    val roles: List<Role>,
    val kind: ClipKind = ClipKind.DRAWN,
    val dir: File? = null,
    val author: String = "",
    /** How loud the voices in a video were; see audio/Waves. Only a clip that came from another phone brings it. */
    val voice: String = "",
)

/**
 * When the player of [role] is recorded: in the role's own lines, and a moment around them, so that a late last word
 * isn't cut. That moment ends where somebody else's line starts, but for a tenth of a second to fade in.
 */
fun Clip.micOpen(role: Int): List<IntRange> {
    val others = roles.filterIndexed { i, _ -> i != role }.flatMap { it.cues }; val open = ArrayList<IntRange>()
    for (q in roles[role].cues.sortedBy { it.startMs }) {
        val before = others.filter { it.startMs < q.startMs }.maxOfOrNull { it.endMs } ?: 0
        val after = others.filter { it.endMs > q.endMs }.minOfOrNull { it.startMs } ?: lengthMs
        val a = (q.startMs - (q.startMs - before).coerceIn(100, 250)).coerceAtLeast(0); val b = (q.endMs + (after - q.endMs).coerceIn(100, 400)).coerceAtMost(lengthMs)
        val last = open.lastOrNull()
        if (last != null && a <= last.last + 1) open[open.size - 1] = last.first..maxOf(last.last, b - 1) else open += a until b
    }
    return open
}

const val MAX_CLIP_MS = 210_000
const val MAX_PLAYERS = 8
