package com.flapjaw.game.net

import com.flapjaw.game.MainActivity
import java.io.File

data class SharedClip(val id: String, val title: String, val author: String, val roles: Int, val lengthMs: Int, val bytes: Long, val downloads: Int)

/** Clip sharing on the relay server (Prefs.server). Callbacks on the main thread; null or false on failure. */
object Workshop {
    fun list(act: MainActivity, query: String, onResult: (List<SharedClip>?) -> Unit) {}
    fun download(act: MainActivity, id: String, into: File, onResult: (Boolean) -> Unit) {}
    fun upload(act: MainActivity, pack: File, onResult: (Boolean) -> Unit) {}
}
