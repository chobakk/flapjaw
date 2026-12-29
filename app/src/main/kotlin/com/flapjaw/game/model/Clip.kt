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
)

const val MAX_CLIP_MS = 210_000
const val MAX_PLAYERS = 8
