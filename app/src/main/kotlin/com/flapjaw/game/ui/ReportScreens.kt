package com.flapjaw.game.ui

import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.EditText
import com.flapjaw.game.MainActivity
import com.flapjaw.game.Report
import com.flapjaw.game.T
import com.flapjaw.game.stage.*
import com.flapjaw.game.update.updateNow
import com.flapjaw.game.update.updatePanel

/** What the developer's answer puts over the first page; never over a game or a film being made. */
fun MainActivity.gate() {
    val t = top
    if (Report.blocked) { if (t is HomeScreen || t is NewsScreen || t is NeededScreen) go(BlockedScreen(this)) else (t as? BlockedScreen)?.refresh() }
    else if (t is BlockedScreen) home()
    else if (t is HomeScreen) { if (Report.required && !later) go(NeededScreen(this)) else Report.news.firstOrNull()?.let { go(NewsScreen(this, it)) } }
}

class BlockedScreen(act: MainActivity) : Screen(act) {
    override val color = C.TOMATO
    override val show get() = Show(Place.FOYER, color, calm = true)
    override fun content(): View = scroll(column(gap(), panel(title(T("report.blocked"), 30), text(T("report.blocked.code", Report.device().take(8)), 16)), gap()))
    override fun backPressed(): Boolean { act.finish(); return true }
}

class NewsScreen(act: MainActivity, private val news: Report.News) : Screen(act) {
    override val color = C.SKY
    override val show get() = Show(Place.FOYER, color, calm = true)
    // Seen once it is on screen, however it is left
    override fun onShow() = Report.seen(news.id)
    override fun content(): View = scroll(column(gap(), panel(title(news.title, 30), if (news.body.isEmpty()) null else text(news.body)), gap(), button(T("how.ok"), C.INK, 28) { act.back() }))
}

/** Nobody is locked out: once the update was tried, whatever came of it, the game can go on. */
class NeededScreen(act: MainActivity) : Screen(act) {
    override val color = C.MUSTARD
    override val show get() = Show(Place.FOYER, color, calm = true)
    private var tried = false
    override fun content(): View = scroll(column(gap(),
        panel(title(T("report.needed"), 30), text(Report.message ?: T("report.needed.more"))),
        if (tried) updatePanel(this) else button(T("about.install"), C.INK, 28) { tried = true; updateNow(act); refresh() },
        if (tried) button(T("report.later"), C.VELVET, 18) { act.later = true; act.back() } else null, gap()))
    override fun backPressed(): Boolean { act.finish(); return true }
}

class FeedbackScreen(act: MainActivity) : Screen(act) {
    override val color = C.SKY
    private var words = ""; private var contact = ""; private var busy = false
    override fun content(): View = page(bar(T("report.feedback")), column(
        input(T("report.feedback.text"), words, 4000) { words = it }.many(), input(T("report.feedback.contact"), contact, 200) { contact = it }, text(T("report.feedback.more"), 15), pad = 0),
        button(T("chat.send"), C.INK, 28, enabled = !busy) {
            if (words.isBlank()) toast(T("report.feedback.empty")) else {
                busy = true; refresh()
                Report.feedback(words, contact) { sent -> toast(T(if (sent) "report.feedback.sent" else "report.feedback.waits")); if (act.top === this) act.back() }
            }
        })
    private fun EditText.many() = apply { inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES; maxLines = 8; minLines = 5; gravity = Gravity.TOP or Gravity.START }
}
