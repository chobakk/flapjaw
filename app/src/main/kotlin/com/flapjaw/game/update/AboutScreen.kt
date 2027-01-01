package com.flapjaw.game.update

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.view.View
import com.flapjaw.game.Edition
import com.flapjaw.game.MainActivity
import com.flapjaw.game.Report
import com.flapjaw.game.Shop
import com.flapjaw.game.T
import com.flapjaw.game.ui.C
import com.flapjaw.game.ui.FeedbackScreen
import com.flapjaw.game.ui.LicenceScreen
import com.flapjaw.game.ui.Poster
import com.flapjaw.game.ui.Screen

class AboutScreen(act: MainActivity) : Screen(act) {
    override val color = C.SKY

    override fun content(): View = scroll(column(
        bar(T("about.title")),
        Poster(act, T("app.name"), 84),
        text(T("about.what")),
        updatePanel(this),
        *(if (Shop.SELLS) arrayOf(button(T("shop.title")) { Shop.open(act) }) else emptyArray()),
        panel(title(T("about.privacy"), 24), text(T("about.privacy.text"), 16)),
        if (Report.on) button(T("report.feedback")) { act.go(FeedbackScreen(act)) } else null,
        panel(title(T("about.madeBy"), 24), text(T("about.maker")), text(T("about.fonts"), 15), text(T("about.voices"), 15), text(T("about.clean"), 15), text(T("about.talk"), 15), button(T("set.fonts"), sp = 18) { act.go(LicenceScreen(act)) }),
        *(if (Edition.UPDATES_ITSELF) arrayOf(button(T("about.releases")) { browse("https://github.com/${Updater.REPO}/releases") }) else emptyArray()),
        gap = 18,
    ))

    private fun browse(url: String) {
        try { act.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) } catch (e: ActivityNotFoundException) { toast(url) }
    }
}
