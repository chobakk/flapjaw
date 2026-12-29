package com.flapjaw.game.update

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.view.View
import android.widget.LinearLayout
import com.flapjaw.game.Edition
import com.flapjaw.game.MainActivity
import com.flapjaw.game.Shop
import com.flapjaw.game.T
import com.flapjaw.game.ui.C
import com.flapjaw.game.ui.LicenceScreen
import com.flapjaw.game.ui.Poster
import com.flapjaw.game.ui.Screen

class AboutScreen(act: MainActivity) : Screen(act) {
    override val color = C.SKY
    private var status = ""
    private var busy = false
    private lateinit var update: LinearLayout

    override fun content(): View {
        update = column(pad = 0)
        fillUpdate()
        return scroll(column(
            bar(T("about.title")),
            Poster(act, T("app.name"), 84),
            text(T("about.what")),
            update,
            *(if (Shop.SELLS) arrayOf(button(T("shop.title")) { Shop.open(act) }) else emptyArray()),
            panel(title(T("about.privacy"), 24), text(T("about.privacy.text"), 16)),
            panel(title(T("about.madeBy"), 24), text(T("about.maker")), text(T("about.fonts"), 15), text(T("about.voices"), 15), button(T("set.fonts"), sp = 18) { act.go(LicenceScreen(act)) }),
            *(if (Edition.UPDATES_ITSELF) arrayOf(button(T("about.releases")) { browse("https://github.com/${Updater.REPO}/releases") }) else emptyArray()),
            gap = 18,
        ))
    }

    private fun fillUpdate() {
        val r = Updater.found
        val views = ArrayList<View>()
        if (r == null) {
            views += title(T("about.version", Updater.version(act)), 26)
        } else {
            views += title(T("about.newVersion", r.version), 30)
            views += text(T("about.haveVersion", Updater.version(act)), 15)
            if (r.notes.isNotBlank()) views += text(r.notes)
        }
        if (status.isNotEmpty()) views += text(status, bold = true).apply { accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE }
        if (Edition.UPDATES_ITSELF && !busy) views += if (r == null) button(T("about.check"), C.INK) { check() } else button(T("about.install"), C.INK) { install(r) }
        update.removeAllViews()
        update.addView(panel(*views.toTypedArray(), gap = 12))
    }

    private fun say(s: String, working: Boolean) { status = s; busy = working; if (visible) fillUpdate() }

    private fun check() {
        say(T("about.checking"), true)
        Updater.check(act) { ok -> say(if (!ok) T("about.offline") else if (Updater.found == null) T("about.latest") else "", false) }
    }

    private fun install(r: Release) {
        say(T("about.downloading", 0), true)
        Updater.install(act, r, { p -> say(if (p < 100) T("about.downloading", p) else T("about.confirm"), p < 100) }) { say(T(it), false) }
    }

    private fun browse(url: String) {
        try { act.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) } catch (e: ActivityNotFoundException) { toast(url) }
    }

    override fun closed() = Updater.cancel()
}
