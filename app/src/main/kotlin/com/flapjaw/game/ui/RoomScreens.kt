package com.flapjaw.game.ui

import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import com.flapjaw.game.MainActivity
import com.flapjaw.game.T
import com.flapjaw.game.model.MAX_PLAYERS
import com.flapjaw.game.play.RoomAd
import com.flapjaw.game.play.Session
import com.flapjaw.game.play.Sessions
import com.flapjaw.game.play.localPlayers
import com.flapjaw.game.stage.*
import java.io.Closeable

/** What opening and joining share: your name, a busy state, and an answer that may come after you left. */
abstract class DoorScreen(act: MainActivity) : Screen(act) {
    protected var working = ""
    private var gone = false
    private var name: EditText? = null
    protected fun nameField() = input(T("door.name"), act.prefs.name) { act.prefs.name = it.trim() }.also { name = it }

    protected fun enter(message: String, film: String? = null, connect: (onReady: (Session) -> Unit, onFail: (String) -> Unit) -> Unit) {
        if (act.prefs.name.isEmpty()) { name?.requestFocus(); return toast(T("door.name.first")) }
        working = message; refresh()
        connect({ s ->
            if (gone || !visible) s.leave() else {
                if (s.localPlayers.isEmpty()) s.addPlayer(act.prefs.name)
                if (film != null) s.setRules(s.state.rules.copy(rounds = 1, clipIds = listOf(film)))
                Game(act, s, shared = false).open()
            }
        }, { key -> working = ""; if (!gone) { refresh(); toast(T(key)) } })
    }
    protected fun waiting(): View = page(bar(""), column(gap(), busy(working), gap(), pad = 0))
    protected fun sameWifi() = panel(title(T("door.wifi"), 24), text(T("door.wifi.more"), 16), fill = C.VELVET, gap = 2)
    override fun closed() { gone = true }
}

/** [film] is the only one played in the new room. */
class OpenRoomScreen(act: MainActivity, private val film: String? = null) : DoorScreen(act) {
    override val color = C.TEAL
    override val show get() = Show(Place.FOYER, color, listOf(Doll(C.PLAYERS[4], 4, if (working.isEmpty()) Mood.WAVE else Mood.NERVOUS)))
    override fun content(): View = if (working.isNotEmpty()) waiting() else page(bar(T("home.open")), column(
        nameField(), onStage { PuppetView(act, C.PLAYERS[4], 4, chatter = true, spot = false) }.apply { minimumHeight = act.dp(230) }.fill(),
        sameWifi(), pad = 0, gap = 14), button(T("open.go"), C.INK, 28) { enter(T("open.busy"), film) { ok, no -> Sessions.host(act, ok, no) } })
}

class JoinRoomScreen(act: MainActivity) : DoorScreen(act) {
    override val color = C.LIME
    override val show get() = Show(Place.FOYER, color, calm = working.isEmpty())
    private var code = ""
    private var near: List<RoomAd> = emptyList()
    private var watch: Closeable? = null
    private var list: Slot? = null

    override fun content(): View {
        list = null
        if (working.isNotEmpty()) return waiting()
        val field = input(T("join.code"), code, 60) { code = latin(it.trim()) }.apply {
            // "Visible password" makes keyboards open with Latin letters, also on a Persian phone
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD or InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            typeface = Fonts.display(act); textSize = 34f; gravity = Gravity.CENTER; textAlignment = View.TEXT_ALIGNMENT_GRAVITY; textDirection = View.TEXT_DIRECTION_LTR
        }
        val rooms = Slot(act, { near }) { column(title(T("join.near"), 27), *(if (near.isEmpty()) listOf<View>(text(T("join.near.none"))) else near.map(::room)).toTypedArray(), pad = 0, gap = 8) }.also { list = it }
        return page(bar(T("home.join")), column(nameField(), rooms, title(T("join.type"), 27), field, text(T("join.code.more"), 15), sameWifi(), pad = 0),
            button(T("join.go"), C.INK, 28) { if (code.length < 4) toast(T("join.short")) else join(code) })
    }

    private fun room(r: RoomAd): View { val k = r.hostName.hashCode() and 7
        return panel(row(PuppetView(act, C.PLAYERS[k], k).size(56, 56), column(title(T("join.room", r.hostName), 23), text(T("join.count", r.players, MAX_PLAYERS), 15), pad = 0, gap = 0).stretch(), title(r.code, 23).size(-2)))
            .apply { isFocusable = true; setOnClickListener { join(r.address.ifEmpty { r.code }) } }
    }
    /** Persian and Arabic digits, as typed into an address. */
    private fun latin(s: String) = s.map { c -> if (c.isDigit()) '0' + Character.digit(c, 10) else if (c == '٫' || c == '٬') '.' else c }.joinToString("")
    private fun join(where: String) = enter(T("join.busy")) { ok, no -> Sessions.join(act, where, ok, no) }

    override fun onShow() { if (watch == null) watch = Sessions.nearby(act) { near = it; list?.update() } }
    override fun onHide() { watch?.close(); watch = null }
}
