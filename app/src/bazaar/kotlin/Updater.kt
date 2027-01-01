package com.flapjaw.game.update

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.view.View
import com.flapjaw.game.Edition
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

/** Only Bazaar can do it. */
fun updateNow(act: MainActivity) {
    val page = Intent(Intent.ACTION_VIEW, Uri.parse("bazaar://details?id=" + Edition.PACKAGE)).setPackage("com.farsitel.bazaar")
    try { act.startActivity(page) } catch (e: ActivityNotFoundException) {} // without Bazaar there is nothing to open, and the game can go on
}

fun updateNotice(s: Screen): View? = null
fun updatePanel(s: Screen): View = s.run { panel(title(T("about.version", Updater.version(act)), 26)) }
