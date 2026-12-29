package com.flapjaw.game.audio

import android.content.Context
import com.flapjaw.game.model.Clip
import com.flapjaw.game.model.Role

/** Records exactly lengthMs from the microphone. Position is the clock the picture follows while recording. */
class Recorder(private val ctx: Context) {
    val positionMs: Int get() = 0
    /** 0..1 for a meter */
    val level: Float get() = 0f
    /** Callbacks on the main thread. onDone gets a take of exactly lengthMs, already shifted by Prefs.micDelayMs. */
    fun start(lengthMs: Int, onDone: (ShortArray) -> Unit, onFail: () -> Unit) {}
    /** Abandon. No callback. */
    fun cancel() {}
}

/** Plays one finished buffer. Position is what is audible now, so the picture stays in sync. */
class PcmPlayer {
    val positionMs: Int get() = 0
    fun play(pcm: ShortArray, onEnd: () -> Unit) {}
    fun stop() {}
}

object FxRack {
    /** The 17 effect ids; names are T("fx.<id>"). */
    val all: List<String> = emptyList()
    /** Runs a stack in order. Same length out as in. Slow; off the main thread. */
    fun apply(pcm: ShortArray, stack: List<FxSlot>): ShortArray = pcm
}

object Mixer {
    /** Bed plus finished voices, ducked and limited, as long as the bed. */
    fun mix(bed: ShortArray, voices: List<ShortArray>): ShortArray = bed
    /** Mouth opening 0..1 for each 20 ms of a voice. */
    fun mouth(voice: ShortArray): FloatArray = FloatArray(0)
}

/** Voices travel and are stored as AAC. decode(encode(x)) keeps length and timing. */
object Codec {
    fun encode(pcm: ShortArray): ByteArray = ByteArray(0)
    fun decode(bytes: ByteArray): ShortArray = ShortArray(0)
}

object Mumble {
    /** Nonsense voice on a role's cues, for parts nobody recorded. Different per seed. */
    fun voice(role: Role, lengthMs: Int, seed: Int): ShortArray = ShortArray(msToSamples(lengthMs))
}

object Bed {
    /** The clip's sound without voices, clip.lengthMs long. Cached; off the main thread. */
    fun of(ctx: Context, clip: Clip): ShortArray = ShortArray(msToSamples(clip.lengthMs))
}
