package com.flapjaw.game.audio

import android.content.Context
import com.flapjaw.game.model.Clip
import com.flapjaw.game.model.ClipKind
import java.io.File

/** How loud the voices of the film itself are, 0..1 for each 20 ms: what a player lays their own voice over. */
object Waves {
    private var last: Pair<Clip, List<FloatArray>>? = null

    /** One wave per role, or none for a film from somebody whose game was too old to send it along. Off the main thread. */
    @Synchronized fun of(ctx: Context, clip: Clip): List<FloatArray> {
        last?.let { if (it.first === clip) return it.second }
        // The mumbling here is the one the player hears while watching, hence the same seeds
        val made = if (clip.kind == ClipKind.DRAWN) clip.roles.mapIndexed { i, r -> Mixer.mouth(Mumble.voice(r, clip.lengthMs, i + 1)) }
            else read(voice(clip.voice, clip.dir)).let { all -> if (all.none { it > 0f }) emptyList() else clip.roles.map { r ->
                // Somebody who speaks softly gets a wave as tall as the others'
                val own = FloatArray(all.size); for (q in r.cues) for (i in q.startMs / 20 until minOf(all.size, q.endMs / 20)) own[i] = all[i]
                val top = maxOf(own.maxOrNull() ?: 0f, 0.3f); for (i in own.indices) own[i] /= top
                own
            } }
        last = clip to made
        return made
    }

    /** The voices of a film made from a video, one hex digit per 20 ms: [kept] with the film, or found in [dir] on the phone that made it. */
    fun voice(kept: String, dir: File?): String {
        val f = File(dir ?: return kept, "voice.pcm")
        return if (kept.isNotEmpty() || !f.exists()) kept else write(Mixer.mouth(com.flapjaw.game.editor.Pcm.read(f)))
    }
    fun write(wave: FloatArray) = String(CharArray(wave.size) { Character.forDigit((wave[it] * 15).toInt().coerceIn(0, 15), 16) })
    fun read(s: String) = FloatArray(s.length) { maxOf(0, Character.digit(s[it], 16)) / 15f }
}
