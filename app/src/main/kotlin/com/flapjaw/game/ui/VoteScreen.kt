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
import com.flapjaw.game.play.contest
import com.flapjaw.game.play.localPlayers
import com.flapjaw.game.play.votesFor
import com.flapjaw.game.stage.*

/** Parts that can get votes this round. */
fun RoomState.ballot(): List<Part> = films.flatMap { it.parts }.filter { it.playerId >= 0 }

/** Whose voice sat best on the lines this round; nobody when there was no one to compare with. */
fun RoomState.onTime(): List<Part> = ballot().filter { it.timing >= 0 }.let { l -> if (l.size < 2) emptyList() else l.filter { p -> p.timing > 0 && l.none { it.timing > p.timing } } }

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
    private var chosen = -1
    private var hearing = -1
    private val sent = HashSet<Int>()
    private val player = PcmPlayer(act)
    init { pick() }
    override val color get() = if (voter != null) C.LILAC else C.SKY

    override val show get() = voter.let { v ->
        if (v == null) Show(Place.JURY, color, st.players.map { Doll(it.color, it.kind, if (it.id in st.voted) Mood.IDLE else Mood.NERVOUS) })
        else Show(Place.JURY, color, st.ballot().mapNotNull { p -> st.player(p.playerId)?.let { Doll(it.color, it.kind, if (hearing == p.id) Mood.TALK else if (hearing >= 0) Mood.LISTEN else Mood.NERVOUS) } })
    }
    private var stamped = -1

    private fun pick() {
        hush(); chosen = -1
        voter = session.localPlayers.firstOrNull { p -> p.id !in st.voted && p.id !in sent && st.votesFor(p.id).isNotEmpty() }
    }
    private fun hush() { player.stop(); hearing = -1 }

    override fun changed() { val v = voter; if (v != null && v.id in st.voted || v == null && session.localPlayers.any { it.id !in st.voted && it.id !in sent && st.votesFor(it.id).isNotEmpty() }) { shut(); pick(); refresh(1) } else { super.changed(); cue() } }

    override fun body(): View {
        val v = voter ?: return waiting()
        val cards = st.ballot().map { p -> slot({ (chosen == p.id) to (hearing == p.id) }) { card(p, v) } }
        return page(head(""), column(Poster(act, T("vote.title", v.name), 50, C.WHITE, 3, true),
            text(if (session.localPlayers.size > 1) T("vote.pass", v.name) else T("vote.more"), 17, bold = true).centered(), *cards.toTypedArray(), *(if (act.world.view == null && tall) arrayOf(bow(st.ballot().mapNotNull { st.player(it.playerId) })) else crowd()), pad = 0, gap = 10),
            slot({ chosen }) { button(if (chosen < 0) T("vote.pick") else T("vote.go", st.part(chosen)?.let { name(it.playerId) } ?: ""), C.INK, 28, enabled = chosen >= 0) { cast(v) } })
    }

    private fun card(p: Part, v: Player): View {
        val f = st.films.first { p in it.parts }; val role = session.clip(f.clipId)?.roles?.getOrNull(p.role); val own = p.playerId == v.id
        val who = st.player(p.playerId); val on = chosen == p.id; val fresh = on && stamped != p.id; if (on) stamped = p.id
        val card = panel(row(*listOfNotNull(who?.let { (if (wordy) 44 else 68).let { s -> face(it, chatter = hearing == p.id).size(s, s) } },
            column(title(who?.name ?: "", if (who?.name.orEmpty().split(' ').any { it.length > 9 }) 19 else 25), text(T("vote.as", role?.name ?: ""), 15), pad = 0, gap = 0).stretch(),
            if (own) text(T("vote.you"), 15, bold = true).size(-2) else if (session.performance(p.id) == null || role == null) null
            else button(T(if (hearing == p.id) "vote.stop" else "vote.hear"), C.SKY, 17, icon = if (hearing == p.id) Glyph.PAUSE else Glyph.PLAY) { if (hearing == p.id) { hush(); changed() } else hear(p, role) }).toTypedArray(), gap = 8),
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

    private fun waiting() = page(head(""), column(Poster(act, T("vote.wait"), 56, C.WHITE, 2, true), *crowd(),
        slot({ st.voted to st.players }) { panel(*st.players.map { p -> val done = p.id in st.voted
            row(face(p).size(62, 62), title(p.name, 24).stretch(), tag(T(if (done) "vote.done" else if (p.connected) "vote.thinking" else "wait.away"), if (done) C.LIME else C.WHITE, 15)) }.toTypedArray(), fill = C.VELVET, gap = 4) }, pad = 0),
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

/** What the winners of the round said, one after the other: their puppets say it again. */
private class Encore(private val s: GameScreen) {
    private val player = PcmPlayer(s.act); private var who = -1; private var mouth = FloatArray(0); private var run = 0
    /** For [Doll.jaw]: below 0 a puppet moves its mouth as it likes. */
    fun jaw(id: Int) = if (who == id) mouth.at(player.positionMs) else -1f
    fun can(parts: List<Part>) = parts.any { s.session.performance(it.id) != null }
    fun play(parts: List<Part>) { stop(); next(parts.filter { s.session.performance(it.id) != null }, run) }
    private fun next(l: List<Part>, me: Int) {
        val p = l.firstOrNull() ?: return; val perf = s.session.performance(p.id) ?: return next(l.drop(1), me)
        val role = s.st.films.firstOrNull { p in it.parts }?.let { s.session.clip(it.clipId) }?.roles?.getOrNull(p.role) ?: return next(l.drop(1), me)
        Work.run({ val v = spoken(FxRack.apply(perf.pcm, perf.fx), role.cues); v.copyOf(minOf(v.size, msToSamples(4000))).let { it to Mixer.mouth(it) } }, { run == me }) { r ->
            if (run != me || !s.g.front || !s.visible) return@run
            if (r == null) return@run next(l.drop(1), me)
            who = p.playerId; mouth = r.second; player.play(r.first) { if (run == me) { who = -1; next(l.drop(1), me) } }
        }
    }
    fun stop() { run++; who = -1; player.stop() }
}

/** Votes turn over from last to first, the best one after a drum roll, then the scores grow. */
class ResultsScreen(g: Game) : GameScreen(g) {
    override val color = C.MUSTARD
    private var revealed = false; private var sung = false
    private val encore = Encore(this)
    /** With two people there was nothing to vote on: the page only says who played whom. */
    private val counted = st.tally.isNotEmpty() || st.contest()
    private fun best() = (st.tally.values.maxOrNull() ?: 0).let { top -> st.ballot().filter { top > 0 && st.tally[it.id] == top } }
    override val show get() = best().map { it.playerId }.let { won -> Show(Place.JURY, color, st.players.map { p -> Doll(p.color, p.kind, if (!revealed) Mood.NERVOUS else if (!counted) Mood.CHEER else if (p.id in won) Mood.LIFT else Mood.IDLE) { encore.jaw(p.id) } }) }

    override fun body(): View {
        val parts = st.ballot().sortedByDescending { st.tally[it.id] ?: 0 }; val best = best()
        val live = !revealed && act.moves(); val each = minOf(520L, 2200L / maxOf(1, parts.size)); val others = parts.size - best.size
        /** When a card turns over, counted from the last one. The winners wait for the cymbal at the end of the roll. */
        fun at(i: Int) = 350 + i * each + if (i >= others && best.isNotEmpty()) 1750 else 0
        val cards = parts.mapIndexed { i, p -> card(p, p in best, if (live) at(parts.size - 1 - i) + 300 else -1) }
        val done = at(cards.size)
        val more = if (!counted) null else panel(title(T("results.scores"), 30), scores(st.players, if (live) done + 200 else 0) { p -> if (live) p.score - parts.filter { it.playerId == p.id }.sumOf { st.tally[it.id] ?: 0 } else p.score })
        if (live) {
            (cards.reversed() + listOfNotNull(more)).forEachIndexed { i, v ->
                v.alpha = 0f; v.scaleX = 0.7f; v.scaleY = 0.7f; v.rotationX = 50f
                v.animate().alpha(1f).scaleX(1f).scaleY(1f).rotationX(0f).setStartDelay(at(i)).setDuration(340).setInterpolator(android.view.animation.OvershootInterpolator(1.8f)).withLayer()
                if (i < cards.size) act.root.postDelayed({ if (visible && (!revealed || i >= others)) { if (i < others) Sfx.play(Sfx.Kind.TICK) else v.buzz() } }, at(i) + 60)
            }
            if (best.isNotEmpty()) act.root.postDelayed({ if (visible && !revealed) { Sfx.play(Sfx.Kind.DRUMROLL); act.world.hunt(1.55f) } }, at(others) - 1700)
            act.root.postDelayed({ reveal() }, at(others) + 150)
        } else revealed = true
        // Several phones in one room would talk over each other
        if (!sung && session.isHost && best.isNotEmpty()) act.root.postDelayed({ if (visible && !sung) { sung = true; encore.play(best) } }, (if (live) at(others) else 0) + 2800)
        val mine = g.reels.filter { it.key.startsWith("${st.round}-") }; val last = st.round >= st.rules.rounds
        val page = page(head(T("results.title", maxOf(1, st.round))), column(*crowd(if (tall) 190 else 150), *cards.toTypedArray(),
            if (encore.can(best)) button(T("results.hear"), C.LILAC, 19, icon = Glyph.PLAY) { sung = true; encore.play(best) } else null, more,
            if (mine.isEmpty()) null else button(T("results.watch"), C.VELVET, 19, icon = Glyph.REEL) { reels(mine) }, saves(mine), pad = 0, gap = 14),
            slot({ session.isHost to hostName }) { hostButton(T(if (!last) "results.next" else if (counted) "results.final" else "results.end"), "results.wait") { session.advance() } }); veil = null
        return if (!live || best.isEmpty()) page else FrameLayout(act).apply { addView(page); addView(veil { Sfx.hush(); reveal(); refresh() }.also { it.contentDescription = it.text; it.text = ""; veil = it }) /* its place is taken by the button */ }
    }
    private var veil: View? = null
    private fun reveal() {
        if (revealed) return; revealed = true; if (!visible) return // the lamp may be looking for the winner on the next page by now
        cue(); act.world.hunt(0f); veil?.gone()
        if (best().isNotEmpty()) { act.world.burst(Burst.CONFETTI); act.world.burst(Burst.APPLAUSE) }
    }

    /** [stamps]: ms until its votes are stamped on, below 0 when they are there already. */
    private fun card(p: Part, best: Boolean, stamps: Long): View {
        val f = st.films.first { p in it.parts }; val who = st.player(p.playerId); val n = st.tally[p.id] ?: 0
        val role = session.clip(f.clipId)?.roles?.getOrNull(p.role)?.name ?: ""
        val votes = if (!counted) null else Rosettes(act, n, if (best) 34 else 26, stamps).apply { contentDescription = T("results.votes", n) }.size(-2)
        return panel(row(who?.let { (if (wordy) 44 else if (best) 104 else 60).let { s -> face(it, chatter = best, spot = best).apply { if (best) foreground = Trophy }.size(s, s) } }, column(
            if (best) text(T("results.best"), 15, bold = true) else null, title(who?.name ?: T("nobody"), if (best) 36 else 24), text(T("vote.as", role), 15), if (p in st.onTime()) medal(p.timing) else null, pad = 0, gap = 0).stretch(), votes, gap = 8)).apply {
            if (best) { background = Ticket(C.MUSTARD, act.dp(1).toFloat(), 5f, 12f, true, act.moves()); setPadding(act.dp(18), act.dp(16), act.dp(18), act.dp(22)) }
        }
    }
    override fun paused() = encore.stop()
    override fun onHide() { encore.stop(); act.world.hunt(0f) }
}

/** Lies over a page that keeps a secret for a moment. A tap anywhere but on the way out ends the wait; then it goes away. */
private fun Screen.veil(skip: () -> Unit) = text(T("final.skip"), 16, C.PAPER, bold = true).apply {
    textAlignment = View.TEXT_ALIGNMENT_CENTER; gravity = Gravity.BOTTOM; setPadding(0, 0, 0, act.dp(40)); setOnClickListener { skip() }; setShadowLayer(4f * act.dp(1), 0f, 0f, C.NIGHT)
    layoutParams = FrameLayout.LayoutParams(-1, -1).apply { topMargin = act.dp(84) }
}
private fun View.gone() { (parent as? android.view.ViewGroup)?.removeView(this) }

/**
 * The prize giving: the curtain opens on a dark stage, one lamp looks for the winner, everything goes out, and then the light, the prize and the name come, in this order.
 * [HUNT] and [DARK] keep time with Props.suspense, the rest with Props.triumph. Ties stand on the same step and get a prize each.
 */
class FinalScreen(g: Game) : GameScreen(g) {
    companion object {
        const val OPEN = 900L; const val HUNT = 3000L; const val DARK = 450L; const val CATCH = 550L
        /** Losing by one vote hurts most. */
        fun mood(step: Int, kind: Int) = if (step == 1) Mood.LIFT else if (step == 2) Mood.SULK else if (kind % 2 == 0) Mood.WAVE else Mood.CHEER
    }
    private val best = st.players.maxOfOrNull { it.score } ?: 0
    private val winners = st.players.filter { it.score == best && best > 0 }
    /** The three steps, best first; a shared place is a shared step. */
    private val ranked = st.players.filter { best > 0 }.sortedByDescending { it.score }.map { p -> 1 + st.players.count { it.score > p.score } to p }.filter { it.first <= 3 }
    private val encore = Encore(this)
    /** What the winners said in the last round. */
    private val lines get() = st.ballot().filter { p -> winners.any { it.id == p.playerId } }
    /** The winner is known. Until then nothing on the page tells, not even its colour: [veiled] comes with the winner, [later] a moment after. [placed]: the cast has gone to its steps, in the dark. */
    private var crowned = !act.moves() || act.world.frozen; private var placed = crowned || winners.isEmpty(); private var told = false; private val veiled = ArrayList<View>(); private val later = ArrayList<View>()
    override val color get() = if (crowned) winners.firstOrNull()?.color ?: C.LIME else C.LILAC
    override val music get() = crowned || winners.isEmpty()
    override val show get() = Show(Place.PODIUM, color, st.players.map { p -> val step = ranked.firstOrNull { it.second.id == p.id }?.first ?: 0
        Doll(p.color, p.kind, if (!placed) Mood.NERVOUS else if (best == 0) Mood.CHEER else mood(step, p.kind), if (placed) step else 0) { encore.jaw(p.id) } })
    private var steps: Podium? = null; private var rain: FrameLayout? = null; private var tease: View? = null; private var veil: View? = null
    override fun onShow() {
        if (told) return; told = true
        if (crowned || winners.isEmpty()) return act.world.sweep(OPEN) { crown() }
        act.world.sweep(OPEN) { if (visible && !crowned) { act.world.hunt(HUNT / 1000f); Sfx.play(Sfx.Kind.SUSPENSE) } }
        act.root.postDelayed({ if (!crowned) { placed = true; cue() } }, OPEN + HUNT + 150); act.root.postDelayed({ if (!crowned) crown() }, OPEN + HUNT + DARK)
    }
    /** Light. [now]: somebody can't wait. */
    private fun crown(now: Boolean = false) {
        placed = true; crowned = true; if (!visible) return; cue(); act.world.hunt(0f)
        fun after(ms: Long, job: () -> Unit) = act.root.postDelayed({ if (visible) job() }, ms)
        val named = if (now || winners.isEmpty()) 0L else CATCH; veil?.gone(); tease?.visibility = View.INVISIBLE
        for (v in veiled) { v.visibility = View.VISIBLE; v.scaleX = 0.6f; v.scaleY = 0.6f; v.animate().alpha(1f).scaleX(1f).scaleY(1f).setStartDelay(named).setDuration(380).setInterpolator(android.view.animation.OvershootInterpolator(1.8f)).withLayer() }
        for (v in later) { v.visibility = View.VISIBLE; v.animate().alpha(1f).setStartDelay(if (now) 0 else named + 600).setDuration(300) }
        steps?.dark = false; rain?.run { if (childCount == 1) addView(Confetti(act), 0) }
        Sfx.play(if (winners.isEmpty()) Sfx.Kind.FANFARE else Sfx.Kind.TRIUMPH); act.tune(); act.world.burst(Burst.CONFETTI)
        after(CATCH) { act.root.buzz(); act.world.burst(Burst.APPLAUSE) }; after(1400) { act.world.burst(Burst.FIREWORKS) }
        if (session.isHost) after(4000) { encore.play(lines) }
    }
    override fun paused() = encore.stop()
    override fun onHide() { encore.stop(); act.world.hunt(0f) }

    override fun body(): View {
        val flat = act.world.view == null; val wait = !crowned && winners.isNotEmpty(); steps = null; rain = null
        val crowd = onStage { if (winners.isNotEmpty()) Podium(act, st.players, ranked, !crowned).also { steps = it } else Flow(act, 0, center = true).set(st.players.map { face(it, chatter = true).apply { layoutParams = android.view.ViewGroup.LayoutParams(act.dp(92), act.dp(92)) } }) }
        if (winners.isNotEmpty() || !flat) crowd.size(h = if (tall) 350 else 250)
        val head = when { winners.size == 1 -> T("final.one", winners[0].name); winners.size > 1 -> T("final.many", winners.joinToString(" + ") { it.name }); else -> T("final.none") }
        val name = Poster(act, head, if (tall) 54 else 46, C.WHITE, if (winners.size > 3) 3 else 2, true).apply { accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE }; val points = if (best == 0) null else panel(scores(st.players, 2300) { if (crowned) it.score else 0 })
        val top = FrameLayout(act).apply { clipChildren = false; addView(name, FrameLayout.LayoutParams(-1, -2, Gravity.CENTER)); tease = if (wait) Poster(act, T("final.tease"), 34, C.PAPER, 2, true).also { addView(it, FrameLayout.LayoutParams(-1, -2, Gravity.CENTER)) } else null }
        val more = OwnVideo.last(act)?.takeIf { g.shared }?.let { l -> button(T("own.more"), C.PINK, 20, icon = Glyph.CAMERA) { leave { act.go(FindScreen(act, l.picked)) } } }
        val rest = listOfNotNull(saves(g.reels), points, if (encore.can(lines)) button(T("results.hear"), C.LILAC, 20, icon = Glyph.PLAY) { encore.play(lines) } else null,
            if (g.reels.isEmpty()) null else button(T("final.watch"), C.SKY, 20, icon = Glyph.REEL) { reels(g.reels) }, more, button(T("final.leave"), C.VELVET, 20, icon = Glyph.DOOR) { leave() })
        val foot = slot({ session.isHost to hostName }) { hostButton(T("final.again"), "final.wait") { session.advance() } }
        veiled.clear(); later.clear()
        // Invisible, so that neither a finger nor TalkBack finds out first
        if (!crowned) { veiled += name; if (steps == null && flat) veiled += crowd; later += rest; later += foot; for (v in veiled + later) { v.alpha = 0f; v.visibility = View.INVISIBLE } }
        val page = page(head(""), column(top, crowd, *rest.toTypedArray(), pad = 0, gap = 12), foot); veil = null
        if (!flat && !wait) return page
        return FrameLayout(act).apply { if (flat) { rain = this; if (crowned) addView(Confetti(act)) }; addView(page); if (wait) addView(veil { Sfx.hush(); act.world.curtain(false); crown(now = true) }.also { veil = it }) }
    }
}
