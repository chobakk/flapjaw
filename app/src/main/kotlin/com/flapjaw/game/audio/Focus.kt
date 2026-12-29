package com.flapjaw.game.audio

import android.content.Context
import android.media.AudioManager
import android.os.Handler
import android.os.Looper

/** While something of ours holds this, other apps' music pauses. Main thread only. */
internal object Focus : AudioManager.OnAudioFocusChangeListener {
    private val main = Handler(Looper.getMainLooper())
    private val holders = LinkedHashMap<Any, () -> Unit>()
    private var am: AudioManager? = null
    private var leaving = false
    private val leave = Runnable { leaving = false; am?.abandonAudioFocus(this); Music.update() }
    /** Nothing of ours needs the ear, and has not for a moment. */
    val free get() = holders.isEmpty() && !leaving

    /**
     * [lost] is called once if a call or another app takes over; until then hold on until [drop]. Recording also keeps
     * notification sounds away. A refusal, as during a call, changes nothing: the show goes on.
     */
    fun take(ctx: Context, who: Any, recording: Boolean, lost: () -> Unit) {
        main.removeCallbacks(leave); leaving = false; holders[who] = lost; Music.update()
        val m = ctx.applicationContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager; am = m
        m.requestAudioFocus(this, AudioManager.STREAM_MUSIC, if (recording) AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE else AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
    }

    /** Lets go a little later, so music doesn't blip between a recording and hearing it back. */
    fun drop(who: Any) { if (holders.remove(who) != null && holders.isEmpty()) { leaving = true; main.postDelayed(leave, 1500) } }

    override fun onAudioFocusChange(change: Int) {
        if (change != AudioManager.AUDIOFOCUS_LOSS && change != AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) return
        Music.yield(); val all = holders.values.toList(); holders.clear(); leave.run()
        all.forEach { it() }
    }
}
