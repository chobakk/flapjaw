package com.flapjaw.game.scenes

import android.graphics.Canvas
import com.flapjaw.game.model.Clip

/** Draws an animated clip on an 800x600 canvas. Must be a pure function of its arguments. */
interface Scene {
    val clip: Clip
    /** focus: role to point out while its player records, -1 for none. */
    fun draw(c: Canvas, tMs: Int, mouths: FloatArray, focus: Int)
    /** Music and sound effects without voices, exactly clip.lengthMs long. Slow; call off the main thread. */
    fun sound(): ShortArray
}

object SceneBook {
    val scenes: List<Scene> = listOf(LastCrispyPiece, ThePenalty, PerfectHeist, NobodyLivesHere, AfterYouPlease, TerrorOfFogLane, Rent, Driving, Hug, HighNote, RightOfWay, Lift, Sofa, Viewing, Cookies, Portrait)
    fun scene(id: String): Scene = scenes.first { it.clip.id == id }
    fun acted(c: Clip) = scenes.any { it is Acted && it.clip.id == c.id }
    fun poster(c: Clip) = (scenes.firstOrNull { it.clip.id == c.id } as? Acted)?.poster ?: (c.lengthMs / 3)
}
