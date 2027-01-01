package com.flapjaw.game.update

import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import com.flapjaw.game.MainActivity
import com.flapjaw.game.Report
import com.flapjaw.game.T
import com.flapjaw.game.ui.C
import com.flapjaw.game.ui.Screen
import com.flapjaw.game.ui.toggle

/** Makes itself anew when the update has news, for as long as it is on screen. */
private fun Screen.live(make: () -> View?): View = FrameLayout(act).apply {
    clipChildren = false; clipToPadding = false
    val draw = { removeAllViews(); val v = make(); if (v != null) addView(v); visibility = if (v == null) View.GONE else View.VISIBLE }
    draw()
    addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
        override fun onViewAttachedToWindow(v: View) { Updater.watch += draw }
        override fun onViewDetachedFromWindow(v: View) { Updater.watch -= draw; Updater.cancel() }
    })
}
private fun Screen.note() = if (Updater.note.isEmpty()) null else text(T(Updater.note), bold = true).apply { accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE }
private fun Screen.progress(r: Release, sp: Int) = text(T("about.fetching", r.version, Updater.percent), sp)

/** What the first page says about a newer version. */
fun updateNotice(s: Screen): View? = s.run { live {
    val r = Updater.found
    when {
        r == null -> null
        Updater.ready -> column(button(T("about.ready", r.version), C.PINK, 20, enabled = !Updater.installing) { Updater.install() }, note(), gap = 6, pad = 0)
        Updater.fetching -> progress(r, 15).apply { gravity = Gravity.CENTER; textAlignment = View.TEXT_ALIGNMENT_GRAVITY }
        else -> button(T("about.newVersion", r.version), C.PINK, 20) { act.go(AboutScreen(act)) }
    }
} }

/** Installs the newest version, or fetches it first. */
fun updateNow(act: MainActivity) { if (Updater.ready) Updater.install() else if (Updater.found != null) Updater.get() else Updater.check() }

/** The version and everything about its successor, for the About page. */
fun updatePanel(s: Screen): View = s.run { column(live {
    val r = Updater.found; val have = Updater.version(act)
    if (r == null) panel(title(T("about.version", have), 26), note(), if (Updater.note == "about.checking") null else button(T("about.check"), C.INK) { Updater.check() }, gap = 12)
    else panel(title(T("about.newVersion", r.version), 30), text(T("about.haveVersion", have), 15), if (r.notes.isBlank()) null else text(r.notes), Report.message?.let { text(it) },
        if (Updater.fetching) progress(r, 17) else null, if (Updater.fetching && Updater.wait.isNotEmpty()) text(T(Updater.wait), 15) else null, note(),
        if (Updater.ready) button(T("about.install"), C.INK, enabled = !Updater.installing) { Updater.install() } else if (!Updater.fetching) button(T("about.get"), C.INK) { Updater.get() } else null, gap = 12)
}, toggle(T("about.auto"), T("about.auto.more"), Updater.auto) { Updater.auto = it }, pad = 0) }
