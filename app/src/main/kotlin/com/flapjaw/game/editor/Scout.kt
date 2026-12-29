package com.flapjaw.game.editor

import android.content.Context
import android.net.Uri
import com.flapjaw.game.model.Cue

/** A stretch of a video worth dubbing. [talk] holds each person's turns, counted from [fromMs]; [stillMs] is a time in the video. */
class Scene(val fromMs: Int, val toMs: Int, val people: Int, val talk: List<List<Cue>>, val stillMs: Int, val score: Float)

/** Stand-in, to be replaced: finds nothing, so [OwnVideo.plain] offers evenly spaced parts. */
object Scout {
    /** Best first. [step] gets what is being done (0 looking at the picture, 1 finding cuts, 2 listening for people) with 0..1 for how far that is, and may throw [Cancelled]. */
    fun scenes(ctx: Context, uri: Uri, info: VideoInfo, step: (Int, Float) -> Unit): List<Scene> { for (k in 0..2) step(k, 1f); return emptyList() }
    fun cuts(ctx: Context, uri: Uri, info: VideoInfo, step: (Float) -> Unit): IntArray { step(1f); return IntArray(0) }
}
