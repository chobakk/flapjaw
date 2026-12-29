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
import com.flapjaw.game.stage.*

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

    override val show get() = voter.let { v ->
        if (gate) Show(Place.DRESSING, color, listOf(Doll(v!!.color, v.kind, Mood.WAVE)))
        else if (v == null) Show(Place.JURY, color, st.players.map { Doll(it.color, it.kind, if (it.id in st.voted) Mood.IDLE else Mood.NERVOUS) })
        else Show(Place.JURY, color, st.ballot().mapNotNull { p -> st.player(p.playerId)?.let { Doll(it.color, it.kind, if (hearing == p.id) Mood.TALK else if (hearing >= 0) Mood.LISTEN else Mood.NERVOUS) } })
    }
    private var stamped = -1

    private fun pick() {
        hush(); chosen = -1
        voter = session.localPlayers.firstOrNull { p -> p.id !in st.voted && p.id !in sent && st.votesFor(p.id).isNotEmpty() }
        gate = voter != null && session.localPlayers.size > 1
    }
    private fun hush() { player.stop(); hearing = -1 }

    override fun changed() { val v = voter; if (v != null && v.id in st.voted || v == null && session.localPlayers.any { it.id !in st.voted && it.id !in sent && st.votesFor(it.id).isNotEmpty() }) { shut(); pick(); refresh(1) } else { super.changed(); cue() } }

    override fun body(): View {
        val v = voter ?: return waiting()
        if (gate) return handOver(v, T("vote.gate")) { gate = false; refresh(1) }
        val cards = st.ballot().map { p -> slot({ (chosen == p.id) to (hearing == p.id) }) { card(p, v) } }
        return page(head(""), column(Poster(act, T(if (st.rules.mode == GameMode.VERSUS) "vote.duel" else "vote.title", v.name), 50, C.WHITE, 3), text(T("vote.more")), *cards.toTypedArray(), *crowd(), pad = 0, gap = 10),
            slot({ chosen }) { button(if (chosen < 0) T("vote.pick") else T("vote.go", st.part(chosen)?.let { name(it.playerId) } ?: ""), C.INK, 28, enabled = chosen >= 0) { cast(v) } })
    }

    private fun card(p: Part, v: Player): View {
        val f = st.films.first { p in it.parts }; val role = session.clip(f.clipId)?.roles?.getOrNull(p.role); val own = p.playerId == v.id
        val who = st.player(p.playerId); val on = chosen == p.id; val fresh = on && stamped != p.id; if (on) stamped = p.id
        val card = panel(row(*listOfNotNull(who?.let { (if (wordy) 44 else 68).let { s -> face(it, chatter = hearing == p.id).size(s, s) } },
            column(title(who?.name ?: "", if (who?.name.orEmpty().split(' ').any { it.length > 9 }) 19 else 25), text(T("vote.as", role?.name ?: ""), 15), pad = 0, gap = 0).stretch(),
            if (own) text(T("vote.you"), 15, bold = true).size(-2) else if (session.performance(p.id) == null || role == null) null
            else button(T(if (hearing == p.id) "vote.stop" else "vote.hear"), C.SKY, 17) { if (hearing == p.id) { hush(); changed() } else hear(p, role) }).toTypedArray(), gap = 8),
            fill = if (on) C.MUSTARD else if (own) C.VELVET else C.WHITE).apply {
            setPadding(act.dp(12), act.dp(8), act.dp(12), act.dp(12)); isSelected = on
            if (!own) { isFocusable = true; setOnClickListener { buzz(); if (chosen != p.id) Sfx.play(Sfx.Kind.STAMP); chosen = p.id; changed() } }
        }
        return if (!on) card else FrameLayout(act).apply { clipChildren = false; addView(card); addView(Stamp(act, fresh), FrameLayout.LayoutParams(act.dp(50), act.dp(50), Gravity.START or Gravity.BOTTOM).apply { marginStart = act.dp(36); bottomMargin = act.dp(3) }) }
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
        if (voter?.id == v.id) { pick(); refresh(1) }
    }

    private fun waiting() = page(head(""), column(Poster(act, T("vote.wait"), 56, C.WHITE, 2), *crowd(),
        slot({ st.voted to st.players }) { panel(*st.players.map { p -> val done = p.id in st.voted; val sits = !done && st.votesFor(p.id).isEmpty()
            row(face(p).size(62, 62), title(p.name, 24).stretch(), tag(T(if (done) "vote.done" else if (sits) "vote.sits" else if (p.connected) "vote.thinking" else "wait.away"), if (done) C.LIME else C.WHITE, 15)) }.toTypedArray(), fill = C.VELVET, gap = 4) }, pad = 0),
        slot({ session.isHost }) { if (session.isHost) button(T("vote.skip"), sp = 20) { ask(T("vote.skip.ask"), T("vote.skip.more"), T("wait.skip.yes")) { session.skipWaiting() } } else null })

    override fun paused() { hush(); if (visible) super.changed() }
    override fun onHide() = hush()
}

/** Everybody's points. The bars grow from [before], after [delay] ms. */
private fun Screen.scores(players: List<Player>, delay: Long = 0, before: (Player) -> Int = { it.score }): LinearLayout { val top = players.maxOfOrNull { it.score } ?: 0
    return column(*players.sortedByDescending { it.score }.map { p ->
        row(face(p).size(52, 52), column(text(p.name, 16, bold = true), ScoreBar(act, p, before(p), top, delay), pad = 0, gap = 0).stretch()).apply { contentDescription = "${p.name}: ${p.score}" }
    }.toTypedArray(), pad = 0, gap = 6)
}

/** Votes turn over from last to first, the best one after a drum roll, then the scores grow. */
class ResultsScreen(g: Game) : GameScreen(g) {
    override val color = C.MUSTARD
    private var revealed = false
    private fun best() = (st.tally.values.maxOrNull() ?: 0).let { top -> st.ballot().filter { top > 0 && st.tally[it.id] == top } }
    override val show get() = best().map { it.playerId }.let { won -> Show(Place.JURY, color, st.players.map { p -> Doll(p.color, p.kind, if (!revealed) Mood.NERVOUS else if (p.id in won) Mood.CHEER else Mood.IDLE) }) }

    override fun body(): View {
        val parts = st.ballot().sortedByDescending { st.tally[it.id] ?: 0 }; val best = best()
        val cards = parts.map { p -> card(p, p in best) }
        val live = !revealed && act.moves(); val each = minOf(520L, 2200L / maxOf(1, parts.size)); val others = parts.size - best.size
        /** When a card turns over, counted from the last one. The winners wait for the cymbal at the end of the roll. */
        fun at(i: Int) = 350 + i * each + if (i >= others && best.isNotEmpty()) 1750 else 0
        val done = at(cards.size)
        val more = panel(title(T("results.scores"), 30), scores(st.players, if (live) done + 200 else 0) { p -> if (live) p.score - parts.filter { it.playerId == p.id }.sumOf { st.tally[it.id] ?: 0 } else p.score })
        if (live) {
            (cards.reversed() + more).forEachIndexed { i, v ->
                v.alpha = 0f; v.scaleX = 0.7f; v.scaleY = 0.7f; v.rotationX = 50f
                v.animate().alpha(1f).scaleX(1f).scaleY(1f).rotationX(0f).setStartDelay(at(i)).setDuration(340).setInterpolator(android.view.animation.OvershootInterpolator(1.8f)).withLayer()
                if (i < cards.size) act.root.postDelayed({ if (visible) { if (i < others) Sfx.play(Sfx.Kind.TICK) else v.buzz() } }, at(i) + 60)
            }
            if (best.isNotEmpty()) act.root.postDelayed({ if (visible) Sfx.play(Sfx.Kind.DRUMROLL) }, at(others) - 1700)
            act.root.postDelayed({ revealed = true; cue(); if (visible && best.isNotEmpty()) { act.world.burst(Burst.CONFETTI); act.world.burst(Burst.APPLAUSE) } }, at(others) + 150)
        } else revealed = true
        val mine = g.reels.filter { it.key.startsWith("${st.round}-") }
        return page(head(T("results.title", maxOf(1, st.round))), column(*crowd(150), *cards.toTypedArray(), more, *(if (mine.isEmpty()) emptyArray() else arrayOf<View>(button(T("results.watch"), C.VELVET, 19) { reels(mine) }, saves(mine)!!)), pad = 0, gap = 14),
            slot({ session.isHost to hostName }) { hostButton(T(if (st.round >= st.rules.rounds) "results.final" else "results.next"), "results.wait") { session.advance() } })
    }

    private fun card(p: Part, best: Boolean): View {
        val f = st.films.first { p in it.parts }; val who = st.player(p.playerId); val n = st.tally[p.id] ?: 0
        val role = session.clip(f.clipId)?.roles?.getOrNull(p.role)?.name ?: ""
        val votes = Poster(act, T.count(n), if (best) 74 else 42, if (best) C.WHITE else C.PINK).apply { contentDescription = T("results.votes", n) }.size(-2)
        return panel(row(*listOfNotNull(who?.let { (if (wordy) 44 else if (best) 104 else 60).let { s -> face(it, chatter = best, spot = best).size(s, s) } }, column(
            *(if (best) arrayOf(text(T("results.best"), 15, bold = true)) else emptyArray()), title(who?.name ?: T("nobody"), if (best) 36 else 24), text(T("vote.as", role), 15), pad = 0, gap = 0).stretch(), votes).toTypedArray(), gap = 8),
            *(if (p.note.isEmpty()) emptyArray() else arrayOf<View>(text(T("results.note", T(p.note)), 15, bold = true))), gap = 6).apply {
            if (best) { background = Ticket(C.MUSTARD, act.dp(1).toFloat(), 5f, 12f, true, act.moves()); setPadding(act.dp(18), act.dp(16), act.dp(18), act.dp(22)) }
        }
    }
}

class FinalScreen(g: Game) : GameScreen(g) {
    private val best = st.players.maxOfOrNull { it.score } ?: 0
    private val winners = st.players.filter { it.score == best && best > 0 }
    /** The three steps, best first; a shared place is a shared step. */
    private val ranked = st.players.filter { best > 0 }.sortedByDescending { it.score }.map { p -> 1 + st.players.count { it.score > p.score } to p }.filter { it.first <= 3 }
    override val color = winners.firstOrNull()?.color ?: C.LIME
    override val show get() = Show(Place.PODIUM, color, st.players.map { p -> val step = ranked.firstOrNull { it.second.id == p.id }?.first ?: 0; Doll(p.color, p.kind, if (step == 1 || best == 0) Mood.CHEER else Mood.IDLE, step) })
    /** The winner is known: after a drum roll behind the shut curtain, and only once. */
    private var crowned = !act.moves(); private var told = false; private val veiled = ArrayList<View>()
    override fun onShow() {
        if (told) return; told = true; if (!crowned) Sfx.play(Sfx.Kind.DRUMROLL)
        act.world.sweep(1700) { crowned = true; if (visible) {
            for (v in veiled) { v.scaleX = 0.6f; v.scaleY = 0.6f; v.animate().alpha(1f).scaleX(1f).scaleY(1f).setStartDelay(0).setDuration(380).setInterpolator(android.view.animation.OvershootInterpolator(1.8f)).withLayer() }
            Sfx.play(Sfx.Kind.FANFARE); act.world.burst(Burst.CONFETTI); act.root.postDelayed({ if (visible) act.world.burst(Burst.FIREWORKS) }, 900) } }
    }

    override fun body(): View {
        val stars = winners.ifEmpty { st.players }; val steps = ranked.size in 1..3 && winners.isNotEmpty()
        val size = if (stars.size == 1) 210 else if (stars.size == 2) 150 else 92
        val crowd = onStage { if (steps) Podium(act, ranked) else Flow(act, 0, center = true).set(stars.map { face(it, chatter = true).apply { layoutParams = android.view.ViewGroup.LayoutParams(act.dp(size), act.dp(size)) } }) }
        if (steps || act.world.view != null) crowd.size(h = if (tall) 290 else 220)
        val head = when { winners.size == 1 -> T("final.one", winners[0].name); winners.size > 1 -> T("final.many", winners.joinToString(" + ") { it.name }); else -> T("final.none") }
        veiled.clear(); val name = Poster(act, head, 78, C.WHITE, 3, true); val points = panel(scores(st.players, 2300) { if (crowned) it.score else 0 })
        // Without 3D there is no curtain in front of the podium
        if (!crowned) for (v in listOfNotNull(name, points, crowd.takeIf { act.world.view == null })) { v.alpha = 0f; veiled += v }
        val more = OwnVideo.last(act)?.takeIf { g.shared }?.let { l -> button(T("own.more"), C.PINK, 20) { leave { act.go(FindScreen(act, l.picked)) } } }
        val page = page(head(""), column(name, crowd, points,
            *(if (g.reels.isEmpty()) emptyArray() else arrayOf<View>(button(T("final.watch"), C.SKY, 20) { reels(g.reels) }, saves(g.reels)!!)), *listOfNotNull(more).toTypedArray(), button(T("final.leave"), C.VELVET, 20) { leave() }, pad = 0, gap = 12),
            slot({ session.isHost to hostName }) { hostButton(T("final.again"), "final.wait") { session.advance() } })
        return if (act.world.view != null) page else FrameLayout(act).apply { addView(Confetti(act)); addView(page) }
    }
}
