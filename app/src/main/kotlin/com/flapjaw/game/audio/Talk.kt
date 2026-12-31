package com.flapjaw.game.audio

import android.content.Context
import com.flapjaw.game.Prefs
import com.flapjaw.game.T
import com.flapjaw.game.editor.Pcm
import com.flapjaw.game.model.Clip
import com.flapjaw.game.model.ClipKind
import com.flapjaw.game.model.micOpen
import java.io.File
import java.lang.ref.SoftReference

/**
 * The film's own voices, heard before anybody dubs it and afterwards in roles nobody recorded. A drawn film has a file for each role
 * in assets/talk; in a video people talk in its original sound, which then takes the place of the bed, see [bed]. Off the main thread.
 */
object Talk {
    private val FADE = 1f / msToSamples(20)
    /** The voices of the last film: the wave needs them first, then the sound, and an old phone takes seconds for each. */
    private val last = HashMap<String, SoftReference<ShortArray>>(); private var film = ""

    /** What [role] says in a drawn film in the app's language, clip.lengthMs long and silent outside the role's lines. Null when there is nothing, or when films shall not talk. */
    fun voice(act: Context, clip: Clip, role: Int): ShortArray? {
        if (clip.kind != ClipKind.DRAWN || !Prefs(act).talk) return null
        val dir = "talk/${if (T.code == "fa") "fa" else "en"}/${clip.id}"; val name = act.assets.list(dir).orEmpty().firstOrNull { it.substringBefore('.') == "$role" } ?: return null
        synchronized(last) { if (film != dir) { last.clear(); film = dir }; last[name]?.get() }?.let { return it.clone() }
        return MediaSound.load(clip.lengthMs) { ex -> act.assets.openFd("$dir/$name").use { ex.setDataSource(it.fileDescriptor, it.startOffset, it.length) } }?.copyOf(msToSamples(clip.lengthMs))
            // With no sound at all between the lines, Loudness would take the soft ends of words for the room: they'd be turned down, and missing in the wave
            ?.also { v -> for (i in v.indices) if (v[i].toInt() == 0) v[i] = if (i and 1 == 0) 1 else -1; synchronized(last) { if (film == dir) last[name] = SoftReference(v.clone()) } }
    }
    /** The same, mumbled where there is no voice. */
    fun orMumble(act: Context, clip: Clip, role: Int): ShortArray = voice(act, clip, role) ?: Mumble.voice(clip.roles[role], clip.lengthMs, role + 1)

    /** The roles of a video whose own voice is still there, each with its wave: they talk in [bed] and need no other voice. */
    fun kept(act: Context, clip: Clip): Map<Int, FloatArray> {
        if (clip.kind != ClipKind.VIDEO || !Prefs(act).talk) return emptyMap()
        val talking = Waves.of(act, clip).withIndex().filter { (_, w) -> w.any { it > 0f } }.associate { it.index to it.value }
        return if (talking.isEmpty() || original(act, clip) == null) emptyMap() else talking
    }

    /** The sound under the players' voices. In a video the roles [kept] go on talking in their lines, except where one of the [dubbed] roles has a line: there the original would let two voices be heard for one. */
    fun bed(act: Context, clip: Clip, kept: Set<Int>, dubbed: Set<Int>): ShortArray {
        val own = (if ((kept - dubbed).isEmpty()) null else original(act, clip)) ?: return Bed.of(act, clip)
        if (dubbed.isEmpty()) return own
        val on = BooleanArray(clip.lengthMs)
        for (r in kept - dubbed) for (m in clip.micOpen(r)) on.fill(true, m.first, m.last + 1)
        // The fade is over when the other line begins
        for (r in dubbed) for (q in clip.roles[r].cues) on.fill(false, (q.startMs - 20).coerceIn(0, on.size), q.endMs.coerceIn(0, on.size))
        // A loudly made video must not shout the players down
        val soft = minOf(1f, Mixer.VOICE / maxOf(Loudness(own).talk, 0.01f)); val bed = Bed.of(act, clip); var g = 0f
        for (i in own.indices) { g = if (on[i / (RATE / 1000)]) minOf(1f, g + FADE) else maxOf(0f, g - FADE); own[i] = (bed[i] + (own[i] * soft - bed[i]) * g).toInt().toShort() }
        return own
    }

    /** A video's sound with its voices: as it was cut out, on the phone that made the film, or as it came along with it. The array is the caller's. */
    private fun original(act: Context, clip: Clip): ShortArray? {
        val mix = File(clip.dir, "mix.pcm")
        return if (mix.exists()) Pcm.read(mix).copyOf(msToSamples(clip.lengthMs)) else File(clip.dir, "talk.m4a").takeIf { it.exists() }?.let { Bed.load(act, clip, it) }
    }
}
