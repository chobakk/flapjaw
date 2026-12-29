package com.flapjaw.game.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import com.flapjaw.game.Prefs
import com.flapjaw.game.scenes.Theme
import java.io.File
import java.nio.ByteBuffer
import kotlin.concurrent.thread
import kotlin.math.max

private fun track(usage: Int, bytes: Int, mode: Int) = AudioTrack.Builder()
    .setAudioAttributes(AudioAttributes.Builder().setUsage(usage).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
    .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(RATE).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
    .setTransferMode(mode).setBufferSizeInBytes(bytes).build()

/** The menu tune. Steps aside while a film or a recording runs, and never plays over somebody else's music. Main thread only. */
object Music {
    private const val LOUD = 1.4f // the tune is printed as quietly as a film, to leave room for voices
    private var tune: ShortArray? = null
    private var making = false
    private var wanted: Context? = null
    private var player: Loop? = null
    private var at = 0
    /** Another app was playing when we came: the player chose their own music. */
    private var shy = false

    /** [on]: the page in front of the player goes with music. */
    fun want(ctx: Context, on: Boolean) { wanted = if (on) ctx.applicationContext else null; update() }
    /** The app comes to the front. */
    fun arrive(ctx: Context) {
        val on = (ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager).isMusicActive
        // After a short moment away Android may still hear our own last notes, which says nothing about other apps
        if (!on || !Loop.ringing && SystemClock.elapsedRealtime() - Loop.ended > 2000) shy = on
    }
    /** A call or another app took the sound over; the tune waits until the app is opened again. */
    internal fun yield() { shy = true; player?.let { it.fading = true }; player = null }

    internal fun update() {
        val ctx = wanted?.takeIf { Prefs(it).sound && Focus.free }
        if (ctx == null) { player?.let { it.fading = true }; player = null; return }
        if (player != null || shy) return
        val am = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        if (am.mode != AudioManager.MODE_NORMAL) return
        val t = tune ?: return make(ctx)
        player = Loop(t, at).also { it.start() }
    }

    private fun make(ctx: Context) {
        if (making) return
        making = true
        thread(name = "tune", priority = Thread.MIN_PRIORITY) {
            val f = File(ctx.cacheDir, "tune-${File(ctx.packageCodePath).lastModified()}")
            val pcm = try {
                if (f.length() > 0) ShortArray((f.length() / 2).toInt()).also { ByteBuffer.wrap(f.readBytes()).asShortBuffer().get(it) }
                else Theme.print().also { p -> val tmp = File(f.path + ".tmp"); tmp.writeBytes(ByteArray(2 * p.size).also { ByteBuffer.wrap(it).asShortBuffer().put(p) }); tmp.renameTo(f) }
            } catch (e: Throwable) { Log.w("flapjaw", "tune", e); null } // no room or no memory: the game is fine without it
            Handler(Looper.getMainLooper()).post { if (pcm != null) { making = false; tune = pcm; update() } }
        }
    }

    private class Loop(val pcm: ShortArray, val from: Int) : Thread("music") {
        @Volatile var fading = false
        init { going.incrementAndGet() }
        override fun run() {
            var t: AudioTrack? = null
            try {
                t = track(AudioAttributes.USAGE_GAME, max(2 * FRAME * 4, AudioTrack.getMinBufferSize(RATE, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)), AudioTrack.MODE_STREAM); t.play()
                val piece = ShortArray(FRAME); var i = from % pcm.size; var g = 0f
                while (!(fading && g <= 0f)) {
                    // A quarter of a second in or out
                    for (k in piece.indices) { g = if (fading) max(0f, g - 4f / RATE) else minOf(1f, g + 4f / RATE); piece[k] = (pcm[i] * g * LOUD).toInt().coerceIn(-32768, 32767).toShort(); if (++i == pcm.size) i = 0 }
                    if (t.write(piece, 0, piece.size) <= 0) { Log.w("flapjaw", "music stopped"); break }
                    at = i
                }
            } catch (e: Exception) { Log.w("flapjaw", "music", e) } finally { t?.release(); ended = SystemClock.elapsedRealtime(); going.decrementAndGet(); }
        }
        companion object { private val going = java.util.concurrent.atomic.AtomicInteger()
            /** Coming back quickly starts the next one while the last still fades: count, or the old one's end hides the new one. */
            val ringing get() = going.get() > 0
            @Volatile var ended = -2001L }
    }
}

/** Short sounds of the interface. */
object Sfx {
    enum class Kind(val volume: Float) { TAP(0.35f), TICK(0.8f), FANFARE(0.8f) }
    private val tracks = java.util.concurrent.ConcurrentHashMap<Kind, AudioTrack>()
    @Volatile var on = false; private set

    /** Also called when the setting changes. */
    fun load(ctx: Context) {
        on = Prefs(ctx).sound
        if (on && tracks.isEmpty()) thread(name = "sfx") { for (k in Kind.values()) try {
            val pcm = when (k) { Kind.TAP -> Theme.tap(); Kind.TICK -> Theme.tick(); Kind.FANFARE -> Theme.fanfare() }.also { p -> for (i in p.indices) p[i] = (p[i] * 2.5f).toInt().coerceIn(-32768, 32767).toShort() }
            val t = track(AudioAttributes.USAGE_GAME, 2 * pcm.size, AudioTrack.MODE_STATIC); t.write(pcm, 0, pcm.size); t.setVolume(k.volume); tracks[k] = t
        } catch (e: Exception) { Log.w("flapjaw", "sound $k", e) } }
    }
    /** The app leaves the front. A button sound that still counts as playing would pass for another app's music on the way back. */
    fun hush() { for (t in tracks.values) try { t.stop() } catch (e: IllegalStateException) { Log.w("flapjaw", "sound", e) } }
    fun play(k: Kind) { val t = tracks[k]; if (on && t != null) try { t.stop(); t.reloadStaticData(); t.play() } catch (e: IllegalStateException) { Log.w("flapjaw", "sound $k", e) } }
}
