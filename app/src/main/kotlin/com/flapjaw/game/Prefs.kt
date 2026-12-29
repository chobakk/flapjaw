package com.flapjaw.game

import android.content.Context
import java.util.Locale
import java.util.UUID

class Prefs(ctx: Context) {
    private val p = ctx.getSharedPreferences("flapjaw", 0)
    var language: String
        get() = p.getString("language", null) ?: Locale.getDefault().language
        set(v) = p.edit().putString("language", v).apply()
    var name: String
        get() = p.getString("name", "")!!
        set(v) = p.edit().putString("name", v).apply()
    /** Shift voices earlier (+) in playback to cancel this phone's microphone delay. */
    var micDelayMs: Int
        get() = p.getInt("micDelay", 80)
        set(v) = p.edit().putInt("micDelay", v).apply()
    /** wss:// address of the relay for internet rooms. Empty: internet play is off. */
    var server: String
        get() = p.getString("server", "")!!
        set(v) = p.edit().putString("server", v).apply()
    val device: String
        get() = p.getString("device", null) ?: UUID.randomUUID().toString().take(8).also { p.edit().putString("device", it).apply() }
}
