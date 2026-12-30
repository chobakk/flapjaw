package com.flapjaw.game.update

import android.content.Context
import android.view.View
import com.flapjaw.game.MainActivity
import com.flapjaw.game.T
import com.flapjaw.game.ui.Screen

/** Bazaar installs the updates, so nothing here looks for one, fetches one or can install one. */
object Updater {
    const val REPO = ""
    fun version(ctx: Context): String = ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName.orEmpty()
    fun recall(ctx: Context) {}
    fun resumed(act: MainActivity) {}
    fun paused() {}
}

fun updateNotice(s: Screen): View? = null
fun updatePanel(s: Screen): View = s.run { panel(title(T("about.version", Updater.version(act)), 26)) }
