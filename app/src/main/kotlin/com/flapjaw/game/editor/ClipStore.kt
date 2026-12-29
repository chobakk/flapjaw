package com.flapjaw.game.editor

import android.content.Context
import com.flapjaw.game.model.Clip
import com.flapjaw.game.scenes.SceneBook
import java.io.File

/** Every clip on this phone: the built-in scenes plus player-made videos in files/clips/<id>/. */
object ClipStore {
    fun all(ctx: Context): List<Clip> = SceneBook.scenes.map { it.clip }
    fun get(ctx: Context, id: String): Clip? = all(ctx).firstOrNull { it.id == id }
    /** One .flap file (zip) holding a video clip, for sending to others. */
    fun pack(ctx: Context, clip: Clip): File = TODO()
    /** Checks and installs a .flap file from a stranger; null if it is not a valid clip. */
    fun install(ctx: Context, pack: File): Clip? = null
    fun delete(ctx: Context, id: String) {}
}
