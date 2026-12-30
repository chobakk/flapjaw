package com.flapjaw.game

import android.content.Context
import java.util.UUID

class Prefs(ctx: Context) {
    private val p = ctx.getSharedPreferences("flapjaw", 0)
    /** Persian until somebody picks another one, whatever the phone speaks. */
    var language: String
        get() = p.getString("language", "fa")!!
        set(v) = p.edit().putString("language", v).apply()
    /** The tunes in the menus. Whoever had switched off all sounds before the two were split hears no music either. */
    var music: Boolean
        get() = p.getBoolean("music", sound)
        set(v) = p.edit().putBoolean("music", v).apply()
    /** The interface's little sounds; films always have theirs. */
    var sound: Boolean
        get() = p.getBoolean("sound", true)
        set(v) = p.edit().putBoolean("music", music).putBoolean("sound", v).apply() // else the music would follow until its own switch is used
    /** Take the noise and the echo of the room out of every take. */
    var clean: Boolean
        get() = p.getBoolean("clean", true)
        set(v) = p.edit().putBoolean("clean", v).apply()
    /** Characters speak in films until somebody dubs them; else they mumble. */
    var talk: Boolean
        get() = p.getBoolean("talk", true)
        set(v) = p.edit().putBoolean("talk", v).apply()
    var name: String
        get() = p.getString("name", "")!!
        set(v) = p.edit().putString("name", v).apply()
    /** Shift voices earlier (+) in playback to cancel this phone's microphone delay. */
    var micDelayMs: Int
        get() = p.getInt("micDelay", 80)
        set(v) = p.edit().putInt("micDelay", v).apply()
    val device: String
        get() = p.getString("device", null) ?: UUID.randomUUID().toString().take(8).also { p.edit().putString("device", it).apply() }
}
