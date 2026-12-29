package com.flapjaw.game.scenes

import android.graphics.Canvas
import com.flapjaw.game.T
import com.flapjaw.game.model.Clip
import com.flapjaw.game.model.Cue
import com.flapjaw.game.model.Role

/** One voice. [key] names its texts in scenes.json; [cues] are start and end times in ms, in pairs. */
internal class Voice(val key: String, val color: Int, vararg val cues: Int)

/** A film drawn in code: subclasses say what is on the picture at t seconds and what it sounds like. */
internal abstract class Film(private val id: String, private val lengthMs: Int, private vararg val voices: Voice) : Scene {
    // Built on every read so that a language switch shows at once
    override val clip get() = Clip(id, T("scenes.$id.title"), T("scenes.$id.premise"), lengthMs, voices.map { v ->
        Role(T("scenes.$id.${v.key}"), T("scenes.$id.${v.key}.blurb"), v.color, List(v.cues.size / 2) { Cue(v.cues[it * 2], v.cues[it * 2 + 1], T("scenes.$id.${v.key}.${it + 1}")) })
    })

    protected abstract val light: Light
    protected abstract fun Pen.play(t: Float)
    protected abstract fun Band.score()

    override fun draw(c: Canvas, tMs: Int, mouths: FloatArray, focus: Int) {
        val pen = PEN.get()!!; val t = tMs / 1000f
        c.save(); c.clipRect(0f, 0f, 800f, 600f)
        pen.begin(c, mouths, t, light); pen.play(t); pen.grain(t)
        if (focus in voices.indices) { val v = voices[focus]; pen.marker(focus, v.color, (0 until v.cues.size step 2).any { tMs in v.cues[it] - 150 until v.cues[it + 1] }, t) }
        c.restore()
    }

    override fun sound(): ShortArray = Band(lengthMs).apply { score(); hall(0.05f) }.print()

    companion object {
        /** Per thread, because thumbnails and exports may draw off the main thread. */
        val PEN = object : ThreadLocal<Pen>() { override fun initialValue() = Pen() }
    }
}
