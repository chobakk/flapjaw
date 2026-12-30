package com.flapjaw.game.ui

import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import com.flapjaw.game.Shop
import com.flapjaw.game.T
import com.flapjaw.game.editor.ClipStore
import com.flapjaw.game.editor.ownVideo
import com.flapjaw.game.editor.poster
import com.flapjaw.game.mini.MiniScreen
import com.flapjaw.game.model.*
import com.flapjaw.game.play.Session
import com.flapjaw.game.play.address
import com.flapjaw.game.play.localPlayers
import com.flapjaw.game.scenes.SceneBook
import com.flapjaw.game.stage.*

/** Before the game: names on a shared phone, or the waiting room of several. */
class LobbyScreen(g: Game) : GameScreen(g) {
    override val color = if (g.shared) C.PINK else C.SKY
    /** The seats below show everybody too; the 3D cast stands above them. */
    override val show get() = Show(Place.DRESSING, color, st.players.map { Doll(it.color, it.kind, if (!it.connected) Mood.SULK else if (it.id == newest) Mood.WAVE else Mood.IDLE) })
    private var newest = -1
    private val memory = act.getSharedPreferences("flapjaw", 0)
    private lateinit var field: EditText

    init {
        if (g.shared && st.players.isEmpty()) memory.getString("names", "")!!.split('\n').filter { it.isNotBlank() }.forEach { session.addPlayer(it) }
    }

    override fun changed() { val last = st.players.lastOrNull()?.id ?: -1; if (last > newest) newest = last; super.changed(); cue() }

    override fun body(): View {
        val seats = slot({ st.players }) { Flow(act, act.dp(6), center = true).set((0 until MAX_PLAYERS).filter { g.shared || it <= st.players.size }.map { i -> seat(st.players.getOrNull(i)) }) }
        val rules = slot({ st.rules to session.isHost }) { rulesTicket() }
        val free = slot({ session.isHost }) { Shop.left(act).let { if (session.isHost && it < Int.MAX_VALUE) ticketRow(T("shop.title"), if (it > 0) T("shop.left", it) else T("shop.over"), C.LIME) { Shop.open(act) } else null } }
        val foot = slot({ Triple(session.isHost, st.players.isEmpty(), hostName) }) {
            hostButton(T("lobby.start"), "lobby.wait", enabled = g.shared || st.players.isNotEmpty()) {
                if (g.shared && field.text.isNotBlank()) add() // typed but not added yet
                if (st.players.isEmpty()) { focus(); return@hostButton toast(T("lobby.need")) }
                if (g.shared) memory.edit().putString("names", st.players.joinToString("\n") { it.name }).apply()
                val left = Shop.left(act)
                if (left == 0) return@hostButton Shop.open(act)
                if (st.rules.rounds > left) session.setRules(st.rules.copy(rounds = left)) // the game still ends with a winner
                session.advance()
            }
        }
        if (g.shared) {
            field = input(T("lobby.name")) {}.apply {
                imeOptions = EditorInfo.IME_ACTION_NEXT or EditorInfo.IME_FLAG_NO_EXTRACT_UI
                setOnEditorActionListener { _, _, _ -> add(); true }
            }
            val entry = slot({ st.players.size >= MAX_PLAYERS }) { if (st.players.size >= MAX_PLAYERS) text(T("lobby.full"), bold = true) else row(field.apply { (parent as? ViewGroup)?.removeView(this) }.stretch(), button(T("lobby.add"), C.MUSTARD) { add() }) }
            return page(head(T("lobby.who")), column(entry, *crowd(), seats, last(), free, rules, pad = 0, gap = 16), foot)
        }
        val code = LinearLayout(act).apply {
            orientation = LinearLayout.VERTICAL; setGravity(Gravity.CENTER_HORIZONTAL); clipChildren = false; background = Ticket(C.VELVET, act.dp(1).toFloat(), 5f, 14f, true, act.moves())
            setPadding(act.dp(20), act.dp(if (tall) 18 else 13), act.dp(20), act.dp(if (tall) 22 else 17)); rotation = -1.5f
            addView(Poster(act, st.code.toList().joinToString(" "), if (tall) 92 else 68, C.WHITE, center = true).apply { contentDescription = T("lobby.code", st.code.toList().joinToString(" ")) })
            addView(text(T("lobby.code.more"), 16, C.PAPER, bold = true).centered(), LinearLayout.LayoutParams(-1, -2).apply { topMargin = act.dp(if (tall) 8 else 4) })
            addView(text(T("door.wifi") + ". " + T("door.wifi.more"), 14, C.PAPER).centered())
            addView(slot({ session.address }) { session.address.ifEmpty { null }?.let { text(T("lobby.address", it), 14, C.PAPER).centered() } })
        }
        val chat = slot({ st.chat.lastOrNull() to st.chat.size }) {
            val last = st.chat.lastOrNull()
            ticketRow(T("lobby.chat"), if (last == null) T("lobby.chat.none") else "${last.name}: ${last.text}", C.LILAC, one = true) { act.go(ChatScreen(g)) }
        }
        return page(head(T("lobby.room")), column(code, *crowd(if (tall) 180 else 110), seats, row(chat, ticketRow(T("lobby.tables"), T("lobby.tables.more"), C.LIME) { act.go(MiniScreen(act, session)) }, gap = 8, even = true)
            .apply { for (i in 0..1) getChildAt(i).layoutParams.height = ViewGroup.LayoutParams.MATCH_PARENT; (chat.getChildAt(0).layoutParams).height = ViewGroup.LayoutParams.MATCH_PARENT }, last(), free, rules, pad = 0, gap = if (tall) 14 else 10), foot)
    }

    /** The films of the game before can be saved until the next one starts. */
    private fun last() = saves(g.reels)?.let { panel(title(T("lobby.films"), 25), it, fill = C.VELVET) }

    private fun ticketRow(head: String, more: String, fill: Int, one: Boolean = false, onTap: () -> Unit): View = panel(title(head, 25), text(more, 15).apply { if (one) { maxLines = 2; ellipsize = android.text.TextUtils.TruncateAt.END } }, fill = fill, gap = 0)
        .apply { isFocusable = true; setOnClickListener { v -> v.buzz(); onTap() } }

    private fun rulesTicket(): View {
        val r = st.rules
        val facts = listOfNotNull(T("rules.rounds.n", r.rounds), T(if (r.mode == GameMode.PARTY) "rules.party" else "rules.versus"),
            if (g.shared) null else T(if (r.recordMode == RecordMode.TOGETHER) "rules.together" else "rules.turns"),
            T(if (r.casting == Casting.RANDOM) "rules.random" else "rules.host"),
            if (r.secretNotes) T("rules.notes") else null, if (r.effects) T("rules.effects") else null, if (r.timing) T("rules.timing") else null,
            if (r.clipIds.isEmpty()) T("rules.films.all") else T("rules.films.n", r.clipIds.size))
        val top = title(T("rules.title"), 25)
        return panel(if (session.isHost) row(top.stretch(), tag(T("rules.change"), C.MUSTARD)) else top,
            Flow(act, act.dp(6)).set(facts.map { tag(it, C.SKY, 14) })).apply { if (session.isHost) { isFocusable = true; setOnClickListener { act.go(RulesScreen(g)) } } }
    }

    private fun seat(p: Player?): View {
        val w = minOf(act.dp(84), (act.root.width - act.dp(40 + 18)) / 4).coerceAtLeast(act.dp(66))
        // In 3D the players stand above their names
        val v = if (act.world.view != null) column(tag(p?.name ?: "+", p?.color ?: C.VELVET, 15).apply { gravity = Gravity.CENTER; textAlignment = View.TEXT_ALIGNMENT_CENTER; maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END; minHeight = act.dp(48) }, pad = 0)
        else if (p != null) who(p, 66, chatter = p.connected)
        else column(TextView(act).apply { text = "+"; typeface = Fonts.display(act); textSize = 34f; setTextColor(BRASS[0]); gravity = Gravity.CENTER; includeFontPadding = false; background = Dashes(act) }.size(66, 66).centred(), pad = 4, gap = 0)
        val mine = p != null && p.device == session.device
        v.layoutParams = ViewGroup.LayoutParams(w, if (p == null && act.world.view == null) act.dp(100) else ViewGroup.LayoutParams.WRAP_CONTENT)
        if (p == null) { v.contentDescription = T("lobby.add.more"); v.setOnClickListener { if (g.shared) focus() else naming("", T("lobby.add.more")) { session.addPlayer(it) } } }
        else if (mine) { v.contentDescription = T("lobby.edit", p.name); v.setOnClickListener { edit(p) } }
        else {
            if (!p.connected) v.alpha = 0.45f
            if (session.isHost) { v.contentDescription = T("lobby.remove", p.name); v.setOnClickListener { out(p) } }
        }
        return v
    }
    private fun <V : View> V.centred(): V = apply { (layoutParams as LinearLayout.LayoutParams).gravity = Gravity.CENTER }

    private fun focus() { field.requestFocus(); act.getSystemService(android.view.inputmethod.InputMethodManager::class.java).showSoftInput(field, 0) }
    private fun add() { val n = field.text.toString().trim(); if (n.isEmpty()) return focus(); field.setText(""); if (st.players.size == MAX_PLAYERS - 1) act.hideKeyboard(); session.addPlayer(n) }

    /** The host can send anyone out: a phone that went dead, or somebody who misbehaves. */
    private fun out(p: Player) = sheet { close ->
        panel(button(T("lobby.remove", p.name), C.PINK) { close(); session.removePlayer(p.id) }, button(T("app.cancel")) { close() }, gap = 12)
    }

    private fun edit(p: Player) = naming(p.name, T("lobby.rename"), remove = { session.removePlayer(p.id) }.takeIf { st.players.size > 1 && (g.shared || session.localPlayers.size > 1) }) { session.renamePlayer(p.id, it) }

    private fun naming(now: String, head: String, remove: (() -> Unit)? = null, done: (String) -> Unit) = sheet { close ->
        var n = now
        panel(*listOfNotNull(title(head, 30), input(T("lobby.name"), now) { n = it.trim() },
            button(T("ok"), C.INK) { if (n.isNotEmpty()) { close(); done(n) } },
            remove?.let { r -> button(T("lobby.remove", now), C.PINK) { close(); r() } }, button(T("app.cancel")) { close() }).toTypedArray(), gap = 12)
    }
}

/** The host sets the game up here; every tap counts at once. */
class RulesScreen(private val g: Game) : Screen(g.act) {
    override val color = C.LILAC
    private val rules get() = g.session.state.rules
    private var slots = emptyList<Slot>()
    private fun set(r: Rules) { g.session.setRules(r); slots.forEach { it.update() } }

    override fun content(): View {
        fun pick(head: String, key: () -> Any, options: List<Pair<String, Rules>>, chosen: () -> Int) = Slot(act, key) {
            val now = chosen()
            panel(title(T(head), 25), choice(options.map { T(it.first) }, now) { i -> set(options[i].second.let { o -> when (head) {
                "rules.mode" -> rules.copy(mode = o.mode); "rules.record" -> rules.copy(recordMode = o.recordMode); else -> rules.copy(casting = o.casting) } }) }
                .apply { for (i in 0 until childCount) getChildAt(i).layoutParams.height = LinearLayout.LayoutParams.MATCH_PARENT }, text(T(if (options[now].second.mode == GameMode.VERSUS && g.session.state.players.size < 3) "rules.versus.need" else options[now].first + ".more"), 15), gap = 8)
        }
        val rounds = Slot(act, { rules.rounds }) {
            panel(row(title(T("rules.rounds"), 25).stretch(), square(Glyph.MINUS, T("rules.fewer"), enabled = rules.rounds > 1) { set(rules.copy(rounds = rules.rounds - 1)) },
                Poster(act, T.count(rules.rounds), 46, C.MUSTARD, center = true).size(54), square(Glyph.PLUS, T("rules.more"), enabled = rules.rounds < 8) { set(rules.copy(rounds = rules.rounds + 1)) }))
        }
        val again = Slot(act, { rules.clipIds.size in 1 until rules.rounds }) { if (rules.clipIds.size in 1 until rules.rounds) text(T("rules.repeat"), 16, bold = true) else null }
        val films = Slot(act, { rules.clipIds }) {
            val all = ClipStore.all(act).sortedByDescending { it.kind } // own videos first
            column(title(T("rules.films"), 25), button(T("own.title"), C.PINK, 20, icon = Glyph.CAMERA) { ownVideo() }, button(T("rules.films.all"), if (rules.clipIds.isEmpty()) C.MUSTARD else C.VELVET, 18) { set(rules.copy(clipIds = emptyList())) },
                Flow(act, act.dp(10)).set(all.mapIndexed { i, c -> film(c, i == 0 && !wordy) }), pad = 0, gap = 8)
        }
        slots = listOfNotNull(rounds, again,
            pick("rules.mode", { rules.mode }, listOf("rules.party" to Rules(), "rules.versus" to Rules(mode = GameMode.VERSUS))) { rules.mode.ordinal },
            if (g.shared) null else pick("rules.record", { rules.recordMode }, listOf("rules.together" to Rules(), "rules.turns" to Rules(recordMode = RecordMode.IN_TURNS))) { rules.recordMode.ordinal },
            pick("rules.casting", { rules.casting }, listOf("rules.random" to Rules(), "rules.host" to Rules(casting = Casting.HOST))) { rules.casting.ordinal },
            films)
        val ticks = listOf(toggle(T("rules.notes"), T("rules.notes.more"), rules.secretNotes) { set(rules.copy(secretNotes = it)) },
            toggle(T("rules.effects"), T("rules.effects.more"), rules.effects) { set(rules.copy(effects = it)) },
            toggle(T("rules.timing"), T("rules.timing.more"), rules.timing) { set(rules.copy(timing = it)) })
        return page(bar(T("rules.title")), column(*(slots.dropLast(1) + ticks + films).toTypedArray(), pad = 0, gap = 14), button(T("ok"), C.INK, 26) { act.back() })
    }

    /** [first]: as wide as the page, like the poster beside a cinema's door. */
    private fun film(c: Clip, first: Boolean): View {
        val on = c.id in rules.clipIds
        // As many next to each other as fit, edge to edge with the buttons above
        val room = act.resources.displayMetrics.widthPixels - act.dp(40); val n = maxOf(2, (room + act.dp(10)) / act.dp(164)); val w = if (first) room else (room - act.dp(10) * (n - 1)) / n
        // A film from a video would need a decoder each to be drawn, so it shows a photo
        val picture: View = if (c.kind == ClipKind.DRAWN) still(c, SceneBook.poster(c)) else poster(act, c)
        val facts = T("rules.films.roles", c.roles.size, clockText(c.lengthMs)); val wide = w - act.dp(23)
        val frame = FrameLayout(act).apply { addOnLayoutChangeListener { v, _, _, _, _, _, _, _, _ -> v.clipBounds = android.graphics.Rect(0, 0, v.width, v.height) }
            addView(picture, FrameLayout.LayoutParams(-1, wide * 3 / 4, Gravity.CENTER))
            if (SceneBook.acted(c)) addView(tag(T("film.3d"), C.MUSTARD, 13), FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.END).apply { val m = act.dp(7); setMargins(m, m, m, m) })
            if (first) addView(column(title(c.title, 30, C.PAPER), text(facts, 15, C.PAPER, bold = true), pad = 0, gap = 0).apply { setPadding(act.dp(14), act.dp(40), act.dp(14), act.dp(10)); background = android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(C.NIGHT.alpha(0f), C.NIGHT.alpha(0.75f), C.NIGHT.alpha(0.95f))) }, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM)) }
            .apply { layoutParams = LinearLayout.LayoutParams(-1, wide * (if (first) 9 else 12) / 16) }
        return panel(frame, if (first) null else text(c.title, 16, bold = true).apply { setLines(2); ellipsize = android.text.TextUtils.TruncateAt.END }, if (first) null else text(facts, 14),
            fill = if (on) C.MUSTARD else C.WHITE, gap = 3).apply {
            setPadding(act.dp(10), act.dp(10), act.dp(13), act.dp(12)); layoutParams = ViewGroup.LayoutParams(w, -2); isSelected = on; isFocusable = true
            contentDescription = c.title; setOnClickListener { set(rules.copy(clipIds = if (on) rules.clipIds - c.id else rules.clipIds + c.id)) }
        }
    }
}

fun clockText(ms: Int) = "%d:%02d".format(T.locale, ms / 60000, ms / 1000 % 60)

class ChatScreen(private val g: Game) : Screen(g.act) {
    override val color = C.LILAC
    private val session: Session get() = g.session
    private var speaker = 0
    private lateinit var lines: LinearLayout
    private var seen = emptyList<ChatLine>()
    private val listener = { more() }

    override fun content(): View {
        seen = emptyList(); lines = column(pad = 0)
        val mine = session.localPlayers
        val field = input(T("chat.hint"), max = 120) {}
        fun send() { val s = field.text.toString().trim(); val p = session.localPlayers.getOrNull(speaker) ?: return; if (s.isNotEmpty()) { session.chat(p.id, s); field.setText("") } }
        field.imeOptions = EditorInfo.IME_ACTION_SEND; field.setOnEditorActionListener { _, _, _ -> send(); true }
        val say = row(field.stretch(), button(T("chat.send"), C.INK, 20) { send() })
        lateinit var who: Slot
        who = Slot(act, { speaker }) { choice(mine.map { it.name }, speaker) { speaker = it; who.update() } }
        return page(bar(T("lobby.chat")), lines, if (mine.size < 2) say else column(who, say, pad = 0, gap = 8)).also { more() }
    }
    /** A bubble in its writer's colour; what this phone wrote stands on the other side. */
    private fun line(c: ChatLine): View {
        val p = session.state.player(c.playerId); val mine = session.localPlayers.any { it.id == c.playerId }; val face = (p?.let { face(it) } ?: View(act)).size(44, 44)
        val say = panel(text(c.name, 14, bold = true), text(c.text).apply { maxWidth = act.resources.displayMetrics.widthPixels * 78 / 100 - act.dp(94) }, fill = lit(p?.color ?: C.PAPER, 0.55f), gap = 0).size(-2)
        return row(*(if (mine) arrayOf(say, face) else arrayOf(face, say)), gap = 8).apply { setGravity(Gravity.CENTER_VERTICAL or if (mine) Gravity.END else Gravity.START) }
    }
    /** New lines are added below, so the keyboard stays up; everything is redrawn only when old lines fell off. */
    private fun more() {
        val chat = session.state.chat
        if (chat.take(seen.size) != seen || seen.isEmpty()) { lines.removeAllViews(); seen = emptyList() }
        for (c in chat.drop(seen.size)) lines.addView(line(c), LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = act.dp(8) })
        if (chat.isEmpty() && lines.childCount == 0) lines.addView(column(PuppetView(act, C.PLAYERS[3], 3, chatter = true, spot = true).size(130, 130).apply { (layoutParams as LinearLayout.LayoutParams).gravity = Gravity.CENTER }, title(T("lobby.chat.none"), 30).centered(), gap = 8))
        seen = chat
        // Not fullScroll(): that would take the focus out of the text field
        lines.post { (lines.parent?.parent as? android.widget.ScrollView)?.scrollTo(0, lines.height) }
    }
    override fun onShow() = session.listen(listener)
    override fun onHide() = session.unlisten(listener)
}
