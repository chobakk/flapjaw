package com.flapjaw.game.update

import android.content.Context
import com.flapjaw.game.MainActivity

class Release(val version: String, val notes: String)

/** Bazaar installs the updates, so nothing here looks for one or can install one. */
object Updater {
    const val REPO = ""
    val found: Release? = null
    fun version(ctx: Context): String = ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName.orEmpty()
    fun check(ctx: Context, onResult: (Boolean) -> Unit) = onResult(false)
    fun install(act: MainActivity, r: Release, onProgress: (Int) -> Unit, onFail: (String) -> Unit) {}
    fun recall(ctx: Context) {}
    fun checkDaily(ctx: Context, onFound: () -> Unit) {}
    fun cancel() {}
    fun resumed(act: MainActivity) {}
    fun paused() {}
}
