package com.flapjaw.game.ui

import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import com.flapjaw.game.T
import com.flapjaw.game.audio.*
import com.flapjaw.game.editor.FindScreen
import com.flapjaw.game.editor.OwnVideo
import com.flapjaw.game.model.*
import com.flapjaw.game.play.localPlayers
import com.flapjaw.game.play.votesFor

/** Parts that can get votes this round. */
fun RoomState.ballot(): List<Part> = films.flatMap { f -> f.parts.filter { it.playerId >= 0 && (f.duelRole < 0 || it.role == f.duelRole) } }

/** Just the spoken stretches of a take, one after the other. */
fun spoken(pcm: ShortArray, cues: List<Cue>): ShortArray {
    var end = 0; var out = ShortArray(0)
    for (q in cues.sortedBy { it.startMs }) {
        val a = maxOf(end, msToSamples(maxOf(0, q.startMs - 200))); val b = minOf(pcm.size, msToSamples(q.endMs + 400))
        if (b > a) { out += pcm.copyOfRange(a, b); end = b }
    }
    return if (out.isEmpty()) pcm else out
}

/** Secret, and one voter at a time when several share the phone. */
class VoteScreen(g: Game) : GameScreen(g) {
    var voter: Player? = null; private set
    private var gate = false
    private var chosen = -1
    private var hearing = -1
    private val sent = HashSet<Int>()
    private val player = PcmPlayer(act)
    init { pick() }
    override val color get() = if (gate) voter!!.color else if (voter != null) C.LILAC else C.SKY

    private fun pick() {
        hush(); chosen = -1
        voter = session.localPlayers.firstOrNull { p -> p.id !in st.voted && p.id !in sent && st.votesFor(p.id).isNotEmpty() }
        gate = voter != null && session.localPlayers.size > 1
    }
    private fun hush() { player.stop(); hearing = -1 }

    override fun changed() { val v = voter; if (v != null && v.id in st.voted || v == null && session.localPlayers.any { it.id !in st.voted && it.id !in sent && st.votesFor(it.id).isNotEmpty() }) { shut(); pick(); refresh() } else super.changed() }

    override fun body(): View {
        val v = voter ?: return waiting()
        if (gate) return handOver(v, T("vote.gate")) { gate = false; refresh() }
        val cards = st.ballot().map { p -> slot({ (chosen == p.id) to (hearing == p.id) }) { card(p, v) } }
        return page(head(""), column(Poster(act, T(if (st.rules.mode == GameMode.VERSUS) "vote.duel" else "vote.title", v.name), 50, C.WHITE, 3), text(T("vote.more")), *cards.toTypedArray(), pad = 0, gap = 10),
            slot({ chosen }) { button(if (chosen < 0) T("vote.pick") else T("vote.go", st.part(chosen)?.let { name(it.playerId) } ?: ""), C.INK, 28, enabled = chosen >= 0) { cast(v) } })
    }

    private fun card(p: Part, v: Player): View {
        val f = st.films.first { p in it.parts }; val role = session.clip(f.clipId)?.roles?.getOrNull(p.role); val own = p.playerId == v.id
        val who = st.player(p.playerId)
        return panel(row(*listOfNotNull(who?.let { face(it, chatter = hearing == p.id).size(68, 68) },
            column(title(who?.name ?: "", if (who?.name.orEmpty().split(' ').any { it.length > 9 }) 19 else 25), text(T("vote.as", role?.name ?: ""), 15), pad = 0, gap = 0).stretch(),
            if (own) text(T("vote.you"), 15, bold = true).size(-2) else if (session.performance(p.id) == null || role == null) null
            else button(T(if (hearing == p.id) "vote.stop" else "vote.hear"), C.SKY, 17) { if (hearing == p.id) { hush(); changed() } else hear(p, role) }).toTypedArray(), gap = 8),
            fill = if (chosen == p.id) C.MUSTARD else C.WHITE).apply {
            setPadding(act.dp(10), act.dp(8), act.dp(14), act.dp(11)); isSelected = chosen == p.id
            if (own) alpha = 0.55f else { isFocusable = true; setOnClickListener { chosen = p.id; changed() } }
        }
    }

    private fun hear(p: Part, role: Role) {
        hush(); val perf = session.performance(p.id) ?: return; hearing = p.id; changed()
        Work.run({ spoken(FxRack.apply(perf.pcm, perf.fx), role.cues) }) { s ->
            if (hearing != p.id || !g.front || !visible) return@run
            if (s == null) { hush(); changed(); toast(T("busy.fail")) } else player.play(s) { if (hearing == p.id) { hearing = -1; if (visible) changed() } }
        }
    }

    private fun cast(v: Player) {
        val c = chosen; hush(); sent += v.id
        session.vote(v.id, c)
        if (voter?.id == v.id) { pick(); refresh() }
    }

    private fun waiting() = page(head(""), column(Poster(act, T("vote.wait"), 56, C.WHITE, 2),
        slot({ st.voted to st.players }) { column(*st.players.map { p -> val done = p.id in st.voted; val sits = !done && st.votesFor(p.id).isEmpty()
            row(face(p).size(62, 62), title(p.name, 24).stretch(), tag(T(if (done) "vote.done" else if (sits) "vote.sits" else if (p.connected) "vote.thinking" else "wait.away"), if (done) C.LIME else C.WHITE, 15)) }.toTypedArray(), pad = 0, gap = 4) }, pad = 0),
        slot({ session.isHost }) { if (session.isHost) button(T("vote.skip"), sp = 20) { ask(T("vote.skip.ask"), T("vote.skip.more"), T("wait.skip.yes")) { session.skipWaiting() } } else null })

    override fun paused() { hush(); if (visible) super.changed() }
    override fun onHide() = hush()
}

private fun Screen.scores(players: List<Player>): View = column(*players.sortedByDescending { it.score }.map { p ->
    row(face(p).size(58, 58), title(p.name, 25).stretch(), Poster(act, "%d".format(T.locale, p.score), 40, p.color)).apply { contentDescription = "${p.name}: ${p.score}" }
}.toTypedArray(), pad = 0, gap = 2)

/** Votes turn over from last to first, then the secret notes and scores. */
class ResultsScreen(g: Game) : GameScreen(g) {
    override val color = C.MUSTARD
    private var revealed = false

    override fun body(): View {
        val parts = st.ballot().sortedByDescending { st.tally[it.id] ?: 0 }
        val top = st.tally.values.maxOrNull() ?: 0
        val cards = parts.map { p -> card(p, top > 0 && st.tally[p.id] == top) }
        val more = column(title(T("results.scores"), 30), scores(st.players), pad = 0)
        val wait = 550L
        if (!revealed) for (i in cards.indices) act.root.postDelayed({ if (visible) Sfx.play(Sfx.Kind.TICK) }, 300 + i * wait)
        if (!revealed && act.moves()) (cards.reversed() + more).forEachIndexed { i, v ->
            v.alpha = 0f; v.scaleX = 0.7f; v.scaleY = 0.7f
            v.animate().alpha(1f).scaleX(1f).scaleY(1f).setStartDelay(300 + i * wait).setDuration(260).setInterpolator(android.view.animation.OvershootInterpolator())
        }
        revealed = true
        val mine = g.reels.filter { it.key.startsWith("${st.round}-") }
        return page(head(T("results.title", maxOf(1, st.round))), column(*cards.toTypedArray(), more, *(if (mine.isEmpty()) emptyArray() else arrayOf<View>(button(T("results.watch"), sp = 19) { reels(mine) }, saves(mine)!!)), pad = 0, gap = 12),
            slot({ session.isHost to hostName }) { hostButton(T(if (st.round >= st.rules.rounds) "results.final" else "results.next"), "results.wait") { session.advance() } })
    }

    private fun card(p: Part, best: Boolean): View {
        val f = st.films.first { p in it.parts }; val who = st.player(p.playerId); val n = st.tally[p.id] ?: 0
        val role = session.clip(f.clipId)?.roles?.getOrNull(p.role)?.name ?: ""
        val votes = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; setGravity(Gravity.CENTER); contentDescription = T("results.votes", n)
            addView(Poster(act, "%d".format(T.locale, n), if (best) 72 else 40, if (best) C.WHITE else C.PINK)) }
        return panel(row(*listOfNotNull(who?.let { face(it, chatter = best).size(if (best) 104 else 60, if (best) 104 else 60) }, column(
            *(if (best) arrayOf(text(T("results.best"), 15, bold = true)) else emptyArray()), title(who?.name ?: T("nobody"), if (best) 36 else 24), text(T("vote.as", role), 15), pad = 0, gap = 0).stretch(), votes).toTypedArray(), gap = 8),
            *(if (p.note.isEmpty()) emptyArray() else arrayOf<View>(text(T("results.note", T(p.note)), 15, bold = true))), fill = if (best) C.TOMATO else C.WHITE, gap = 6)
    }
}

class FinalScreen(g: Game) : GameScreen(g) {
    private val best = st.players.maxOfOrNull { it.score } ?: 0
    private val winners = st.players.filter { it.score == best && best > 0 }
    override val color = winners.firstOrNull()?.color ?: C.LIME
    init { Sfx.play(Sfx.Kind.FANFARE) }

    override fun body(): View {
        val stars = winners.ifEmpty { st.players }
        val size = if (stars.size == 1) 210 else if (stars.size == 2) 150 else 92
        val crowd = Flow(act, 0, center = true).set(stars.map { face(it, chatter = true, spot = stars.size == 1).apply { layoutParams = android.view.ViewGroup.LayoutParams(act.dp(size), act.dp(size)) } })
        val head = when { winners.size == 1 -> T("final.one", winners[0].name); winners.size > 1 -> T("final.many", winners.joinToString(" + ") { it.name }); else -> T("final.none") }
        val more = OwnVideo.last(act)?.takeIf { g.shared }?.let { l -> button(T("own.more"), C.PINK, 20) { leave { act.go(FindScreen(act, l.picked)) } } }
        val page = page(head(""), column(crowd, Poster(act, head, 74, C.WHITE, 3, true), panel(scores(st.players)),
            *(if (g.reels.isEmpty()) emptyArray() else arrayOf<View>(button(T("final.watch"), C.SKY, 20) { reels(g.reels) }, saves(g.reels)!!)), *listOfNotNull(more).toTypedArray(), button(T("final.leave"), sp = 20) { leave() }, pad = 0, gap = 10),
            slot({ session.isHost to hostName }) { hostButton(T("final.again"), "final.wait") { session.advance() } })
        return FrameLayout(act).apply { addView(Confetti(act)); addView(page) }
    }
}
