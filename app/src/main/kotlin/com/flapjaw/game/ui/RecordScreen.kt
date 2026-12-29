package com.flapjaw.game.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.net.Uri
import android.os.SystemClock
import android.text.TextPaint
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import com.flapjaw.game.T
import com.flapjaw.game.audio.*
import com.flapjaw.game.model.*
import com.flapjaw.game.play.localPlayers
import kotlin.math.abs

/** Asks for the microphone when it is needed, and shows the way to the phone's settings when it was refused for good. */
fun Screen.withMic(then: () -> Unit) {
    val p = Manifest.permission.RECORD_AUDIO
    if (act.checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED) return then()
    sheet { close ->
        panel(title(T("mic.need"), 30), text(T("mic.need.more")), button(T("mic.allow"), C.INK) {
            close()
            act.ask(p) { ok -> when {
                ok -> then()
                act.shouldShowRequestPermissionRationale(p) -> toast(T("mic.no"))
                else -> sheet { shut -> panel(title(T("mic.off"), 30), text(T("mic.off.more")), button(T("mic.settings"), C.INK) {
                    shut(); act.startActivity(Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", act.packageName, null)))
                }, button(T("app.cancel")) { shut() }, gap = 14) }
            } }
        }, button(T("app.cancel")) { close() }, gap = 14)
    }
}

/** Mouth opening at a moment, from the 20 ms steps of Mixer.mouth. */
fun FloatArray.at(tMs: Int) = getOrElse(tMs / 20) { 0f }

/** Recording stops shortly after the role's last line, so nobody sits through a minute of silence. */
fun recordMs(clip: Clip, role: Role) = minOf(clip.lengthMs, (role.cues.maxOfOrNull { it.endMs } ?: clip.lengthMs) + 2000)

/** Everyone sitting at this phone records their parts, one after the other. */
class RecordScreen(g: Game) : GameScreen(g) {
    enum class Step { GATE, CARD, WATCH, COUNT, TAPE, REVIEW, BOOTH, WAIT }

    var step = Step.WAIT; private set
    var part: Part? = null; private set
    private val sent = HashSet<Int>()
    private var late = false
    private var seen = false
    private var note = ""
    private val recorder = Recorder(act); private val player = PcmPlayer(act)
    private var job = 0
    /** Last person who held the phone; the next one gets the hand-over page. */
    private var holder = session.localPlayers.singleOrNull()?.id ?: -1

    /** Kept from when the part was picked: the state can already be a round further when a late callback comes in. */
    private lateinit var film: Film
    private var clipLess = false
    private val clip get() = session.clip(film.clipId)
    private val role get() = clip!!.roles[part!!.role]
    private val me get() = part?.let { st.player(it.playerId) }
    private val take get() = g.takes[part!!.id]

    init { pick() }

    override val color get() = part?.let { st.player(it.playerId)?.color } ?: C.SKY
    override val music get() = step == Step.GATE || step == Step.CARD || step == Step.WAIT

    /** The film as it sounds before anyone has recorded: its own noises, and everyone mumbling their lines but [without]. */
    private class Guide(val key: Any, val pcm: ShortArray)
    private var guide: Guide? = null
    /** Made on the page before it's needed. [then] gets null when it can't be made; the picture runs without sound then. */
    private fun guide(c: Clip, without: Int, then: (ShortArray?) -> Unit) {
        StagePicture.warm(act, c)
        val key = c to without; guide?.takeIf { it.key == key }?.let { return then(it.pcm) }
        val own = part
        Work.run({ val bed = Bed.of(act, c); Mixer.mix(bed.size, c.roles.asSequence().mapIndexedNotNull { i, r -> if (i == without) null else Mumble.voice(r, c.lengthMs, i + 1) }) { bed } }, { part === own && guide?.key != key }) { pcm ->
            if (pcm != null) guide = Guide(key, pcm); then(guide?.takeIf { it.key == key }?.pcm) }
    }
    /** With the film in their ears only, the microphone doesn't hear it. */
    private fun headphones() = act.getSystemService(android.media.AudioManager::class.java).getDevices(android.media.AudioManager.GET_DEVICES_OUTPUTS).any {
        it.type in intArrayOf(android.media.AudioDeviceInfo.TYPE_WIRED_HEADSET, android.media.AudioDeviceInfo.TYPE_WIRED_HEADPHONES, android.media.AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, 22) } // 22: USB headset, newer than our android.jar

    private fun mine() = st.openParts.mapNotNull { st.part(it) }.filter { p -> !p.done && p.id !in sent && session.localPlayers.any { it.id == p.playerId } }

    private fun pick() {
        part = mine().let { all -> all.firstOrNull { it.playerId == holder } ?: all.firstOrNull() }
        seen = false; note = ""
        val p = part
        if (p != null) film = st.films.first { p in it.parts }
        step = when { p == null -> Step.WAIT; p.playerId != holder -> Step.GATE; else -> landing() }
    }
    private fun landing() = if (g.takes[part!!.id] != null) Step.REVIEW else Step.CARD

    private fun to(s: Step) { quiet(); step = s; refresh() }
    private fun quiet() { job++; recorder.cancel(); player.stop() }

    override fun changed() {
        val p = part
        if (p == null) { if (mine().isNotEmpty()) { pick(); refresh() } else super.changed() }
        // Skipped by the host, or the part went to someone else while this player was busy
        else if (mine().none { it.id == p.id && it.playerId == p.playerId }) { quiet(); shut(); pick(); refresh() }
        else if (clipLess && clip != null) refresh()
        else super.changed()
    }

    override fun body(): View {
        if (step == Step.WAIT) return waiting()
        if (step == Step.GATE) return gate()
        clipLess = clip == null
        if (clipLess) return page(head(""), busy(T("film.coming")))
        return when (step) { Step.CARD -> card(); Step.REVIEW -> review(); Step.BOOTH -> booth(); else -> tape() }
    }

    private fun gate(): View {
        val p = me ?: return page(head(""), busy(""))
        return handOver(p, T("gate.more")) { holder = p.id; to(landing()) }
    }

    private fun card(): View {
        val c = clip!!; val r = role; val p = part!!; val ears = headphones()
        guide(c, if (seen && ears) p.role else -1) {}
        val still = StageView(act).apply { load(c); still(r.cues.firstOrNull()?.let { (it.startMs + it.endMs) / 2 } ?: 0, p.role) }
        return page(head(T("card.you", me?.name ?: "")), column(FrameLayout(act).apply { addView(still, FrameLayout.LayoutParams(-1, act.dp(if (tall) 220 else 130), Gravity.CENTER)) },
            Poster(act, r.name, 56, C.WHITE, 2),
            *(if (p.note.isEmpty()) emptyArray() else arrayOf<View>(panel(title(T("card.note"), 22), text(T(p.note), 20, bold = true), text(T("card.note.more"), 14), fill = C.WHITE, gap = 4).apply { rotation = -1.2f })), text(r.blurb, 20, bold = true), text(c.premise),
            *(if (ears) emptyArray() else arrayOf<View>(text(T("card.ears"), 14))), *(if (note.isEmpty()) emptyArray() else arrayOf<View>(tag(note))), pad = 0, gap = 10),
            column(button(T(if (seen) "card.record" else "card.watch"), C.INK, 28) { if (seen) roll() else to(Step.WATCH) },
                button(T(if (seen) "card.watch.again" else "card.record.now"), sp = 19) { if (seen) to(Step.WATCH) else roll() }, pad = 0, gap = 8))
    }

    private fun roll() { val p = part; if (!headphones()) guide = null /* a long film needs the memory */; withMic { if (p != null && p.id == part?.id) to(Step.COUNT) } }

    /** Picture, cue strip and the line to say: used for watching, counting in and recording. */
    lateinit var strip: CueStrip; private set
    private fun tape(): View {
        val c = clip!!; val r = role; val focus = part!!.role
        val stage = StageView(act).apply { load(c); still(0, focus) }
        strip = CueStrip(act, c, focus)
        // A tall phone has room for a big face over the line; a short one gets them side by side
        val label = text("", 18, bold = true); val line = title("", 34).apply { minLines = 2; maxLines = 3 }
        if (tall) { label.centered(); line.centered() }
        val meter = PuppetView(act, me?.color ?: C.MUSTARD, me?.kind ?: 0, spot = true)
        val recording = step != Step.WATCH
        val open = c.micOpen(focus); fun live(t: Int) = open.any { t in it }
        val on = tag(T("tape.on"), C.TOMATO); val off = tag(T("tape.off"))
        // The label counts down in whole seconds, so text is only set when it differs
        fun say(t: Int) {
            strip.show(t)
            if (recording) { val v = if (live(t)) View.VISIBLE else View.GONE; if (on.visibility != v) { on.visibility = v; off.visibility = if (v == View.GONE) View.VISIBLE else View.GONE } }
            val cue = r.cues.firstOrNull { it.endMs > t }
            val a = when { cue == null -> T("tape.done"); t >= cue.startMs -> T("tape.now"); else -> T("tape.in", (cue.startMs - t + 999) / 1000) }
            val b = cue?.hint?.ifEmpty { T("tape.talk") } ?: ""
            if (label.text != a) label.text = a; if (line.text.toString() != b) line.text = b
        }
        say(0); follow = ::say
        val picture = FrameLayout(act).apply { addView(stage, FrameLayout.LayoutParams(-1, -2, Gravity.CENTER)) }
        when (step) {
            Step.WATCH -> { val run = job; label.text = T("busy.sound"); line.text = ""
                fun over() { if (run == job) { seen = true; to(Step.CARD) } }
                guide(c, -1) { pcm -> if (run != job || !g.front) return@guide
                    val start = SystemClock.uptimeMillis(); if (pcm != null) player.play(pcm) { over() }
                    stage.run(focus) { val t = if (pcm != null) player.positionMs else (SystemClock.uptimeMillis() - start).toInt().also { if (it >= c.lengthMs) stage.post { over() } }; say(minOf(t, c.lengthMs)); t } } }
            Step.COUNT -> {
                Focus.take(act, recorder, true) {} // now already, so that music has faded out when the recording starts; quiet() lets go
                val n = Poster(act, T.count(3), 190, me?.color ?: C.MUSTARD, center = true).apply { accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_ASSERTIVE }
                picture.addView(n, FrameLayout.LayoutParams(-2, -2, Gravity.CENTER)); val run = job
                fun tick(i: Int) { if (run != job) return; if (i == 0) return to(Step.TAPE); n.text = T.count(i); Sfx.play(Sfx.Kind.TICK); n.scaleX = 1.3f; n.scaleY = 1.3f; n.animate().scaleX(1f).scaleY(1f).setDuration(250); n.postDelayed({ tick(i - 1) }, 800) }
                n.post { tick(3) }
            }
            else -> { val run = job
                recorder.start(recordMs(c, r), { if (run == job) took(it) }, { if (run == job) { note = T("rec.fail"); to(landing()); quiet() } }) // quiet: an older take must not start playing into a call
                val film = if (headphones()) guide?.takeIf { it.key == c to focus }?.pcm else null; var rolling = false
                stage.run(focus) { val t = recorder.positionMs; if (!rolling && t > 0 && film != null && run == job) { rolling = true; player.play(if (t < 40) film else film.copyOfRange(msToSamples(t).coerceAtMost(film.size), film.size)) {} }; meter.jaw = if (!live(t)) 0f else ((recorder.level - 0.16f) * 2.2f).coerceIn(0f, 1f); say(t); t } }
        }
        if (step == Step.TAPE) for (v in arrayOf(on, off)) picture.addView(v, FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.START).apply { val m = act.dp(12); setMargins(m, m, m, m) })
        val low = if (tall) column(meter.size(180, 180).apply { (layoutParams as LinearLayout.LayoutParams).gravity = Gravity.CENTER }, label, line, pad = 0, gap = 2) else row(meter.size(96, 96), column(label, line, pad = 0, gap = 0).stretch(), gap = 8)
        val foot = if (recording) button(T("tape.over"), sp = 20) { to(Step.COUNT) } else button(T("tape.skip"), C.INK) { seen = true; roll() }
        return LinearLayout(act).apply {
            orientation = LinearLayout.VERTICAL
            addView(picture); addView(strip, LinearLayout.LayoutParams(-1, act.dp(104)))
            addView(scroll(FrameLayout(act).apply { val p = act.dp(18); setPadding(p, act.dp(8), p, 0); addView(low) }).fill())
            addView(FrameLayout(act).apply { val p = act.dp(18); setPadding(p, act.dp(6), p, act.dp(14)); addView(foot) })
        }
    }
    var follow: (Int) -> Unit = {}

    fun took(pcm: ShortArray) {
        val n = msToSamples(clip!!.lengthMs); val full = if (pcm.size == n) pcm else pcm.copyOf(n)
        val quiet = Loudness(full).talk == 0f; keepOnly(full, clip!!.micOpen(part!!.role)) // whatever was said in between is gone here
        note = if (quiet) T("review.quiet") else if (Loudness(full).talk == 0f) T("review.missed") else ""
        g.takes[part!!.id] = Take(full, take?.fx.orEmpty())
        to(Step.REVIEW)
    }

    /** Plays the take over the film from [from] ms for at most [len] ms. status gets a line to show, or "" when done. */
    private fun hear(stage: StageView, from: Int, len: Int, status: (String) -> Unit) {
        quiet(); val run = job; val c = clip!!; val focus = part!!.role; val t = take!!; val fx = t.fx
        val a = msToSamples(from); val b = msToSamples(minOf(c.lengthMs, from + len))
        status(T("busy.mix")); stage.still(from, -1)
        Work.run({
            val voice = FxRack.apply(t.pcm.copyOfRange(a, b), fx)
            Mixer.mix(Bed.of(act, c).copyOfRange(a, b), listOf(voice)) to Mixer.mouth(voice)
        }, { run == job }) { r ->
            if (run != job || !g.front) return@run
            if (r == null) return@run status(T("busy.fail"))
            status(T("review.playing"))
            player.play(r.first) { if (run == job) { stage.halt(); status("") } }
            stage.run(-1, { i, at -> if (i == focus) r.second.at(at - from) else cueMouth(c.roles[i], at) }) { from + player.positionMs }
        }
    }

    private fun review(): View {
        val c = clip!!
        val stage = StageView(act).apply { load(c) }
        val status = text("", 17, bold = true).apply { accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE }
        val play = { hear(stage, 0, recordMs(c, role)) { status.text = it } }
        val run = job
        stage.post { if (run == job && step == Step.REVIEW && g.front && stage.isAttachedToWindow) play() }
        return page(null, column(stage, status, Poster(act, T("review.title"), 46, C.WHITE, 2),
            *(if (note.isEmpty()) emptyArray() else arrayOf<View>(tag(note))),
            row(button(T("review.play"), sp = 20) { play() }, button(T("review.redo"), sp = 20) { roll() }, gap = 8, even = true).sameHeight(),
            *(if (st.rules.effects) arrayOf(button(if (take!!.fx.isEmpty()) T("review.fx") else T("review.fx.n", take!!.fx.size), C.LIME) { to(Step.BOOTH) }) else emptyArray()), pad = 0, gap = 10),
            button(T("review.send"), C.INK, 28) { hand() })
    }

    private fun hand() {
        val p = part!!; val t = take!!
        quiet(); sent += p.id; late = false
        act.root.postDelayed({ late = true; if (visible) changed() }, 8000)
        session.submit(p.id, Performance(t.pcm, t.fx))
        g.takes -= p.id // the session keeps it, and in less memory
        // The session usually moved us on already; if it is still travelling, move on by ourselves
        if (part?.id == p.id) { pick(); refresh() }
    }

    private fun booth(): View {
        val c = clip!!; val t = take!!
        val stage = StageView(act).apply { load(c); still(role.cues.firstOrNull()?.startMs ?: 0) }
        val status = text(T("booth.try.more"), 14, bold = true)
        val rack = ArrayList<Slot>()
        fun set(fx: List<FxSlot>) { quiet(); stage.halt(); t.fx = fx; rack.forEach { it.update() } }
        // Preview only the first lines: the whole film through six effects would take too long
        val first = maxOf(0, (role.cues.firstOrNull()?.startMs ?: 0) - 300)
        rack += slot({ t.fx.map { it.fx } }) {
            if (t.fx.isEmpty()) text(T("booth.none"), 17) else column(*t.fx.mapIndexed { i, s ->
                panel(row(title("${i + 1}. " + T("fx.${s.fx}"), 23).stretch(),
                    square("↑", T("booth.up", T("fx.${s.fx}")), enabled = i > 0) { set(t.fx.toMutableList().apply { add(i - 1, removeAt(i)) }) },
                    square("↓", T("booth.down", T("fx.${s.fx}")), enabled = i < t.fx.size - 1) { set(t.fx.toMutableList().apply { add(i + 1, removeAt(i)) }) },
                    square("×", T("booth.remove", T("fx.${s.fx}")), C.PINK) { set(t.fx.toMutableList().apply { removeAt(i) }) }, gap = 4),
                    row(text(T("booth.little"), 14), slider(100, (s.amount * 100).toInt(), T("booth.amount", T("fx.${s.fx}"))) { v -> t.fx = t.fx.toMutableList().apply { this[i] = this[i].copy(amount = v / 100f) } }.stretch(), text(T("booth.lots"), 14)), gap = 0)
            }.toTypedArray(), pad = 0, gap = 8)
        }
        rack += slot({ t.fx.size >= MAX_FX }) {
            if (t.fx.size >= MAX_FX) text(T("booth.full", MAX_FX), bold = true)
            else column(title(T("booth.add"), 25), Flow(act, act.dp(6)).set(FxRack.all.mapIndexed { i, id -> button(T("fx.$id"), C.PLAYERS[i % 8], 18) { set(t.fx + FxSlot(id)) }.apply { minHeight = act.dp(48); minimumHeight = act.dp(48); minWidth = 0; minimumWidth = 0 } }), pad = 0, gap = 6)
        }
        return page(row(FrameLayout(act).apply { addView(stage) }.size(168), column(button(T("booth.try"), C.MUSTARD, 22) { hear(stage, first, 9000) { status.text = it.ifEmpty { T("booth.try.more") } } }, status, pad = 0, gap = 4).stretch()),
            column(*rack.toTypedArray(), pad = 0, gap = 14), button(T("booth.done"), C.INK, 26) { to(Step.REVIEW) })
    }

    private fun waiting(): View {
        val list = slot({ listOf(st.films, st.openParts, st.players) }) {
            val parts = st.films.flatMap { it.parts }.filter { it.playerId >= 0 }
            column(*st.players.filter { p -> parts.any { it.playerId == p.id } }.map { p ->
                val left = parts.filter { it.playerId == p.id && !it.done }; val now = left.any { it.id in st.openParts }
                row(face(p, chatter = now && p.connected).size(64, 64), title(p.name, 24).stretch(),
                    tag(T(when { left.isEmpty() -> "wait.done"; left.any { it.id in sent } -> "wait.sending"; !p.connected -> "wait.away"; now -> "wait.recording"; else -> "wait.next" }), if (left.isEmpty()) C.LIME else if (now) C.PINK else C.WHITE, 15))
            }.toTypedArray(), pad = 0, gap = 4)
        }
        // A voice can get lost with the connection; the take is still here, so offer it again
        val again = slot({ late && sent.any { st.part(it)?.done == false } }) { if (!late || sent.none { st.part(it)?.done == false }) null else button(T("wait.again"), sp = 19) {
            sent.filter { st.part(it)?.done == false }.forEach { id -> session.performance(id)?.let { session.submit(id, it) } }
        } }
        val foot = slot({ session.isHost to hostName }) { if (session.isHost) button(T("wait.skip"), sp = 20) { ask(T("wait.skip.ask"), T("wait.skip.more"), T("wait.skip.yes")) { session.skipWaiting() } } else null }
        return page(head(""), column(Poster(act, T("wait.title"), 58, C.WHITE, 2), text(T("wait.more"), 18), list, again, pad = 0, gap = 12), foot)
    }

    override fun paused() {
        when (step) { Step.WATCH -> to(Step.CARD); Step.COUNT, Step.TAPE -> { note = T("rec.left"); to(landing()) }; else -> { quiet(); if (step == Step.REVIEW || step == Step.BOOTH) refresh() } }
    }
    override fun onHide() = quiet()
    override fun backPressed(): Boolean {
        if (shut()) return true
        when (step) { Step.WATCH, Step.COUNT, Step.TAPE -> to(landing()); Step.BOOTH -> to(Step.REVIEW); else -> leave() }
        return true
    }
}

/** On a shared phone nothing secret shows until the right person says they hold it. */
fun GameScreen.handOver(p: Player, more: String, onTap: () -> Unit): View = page(head(""), column(Poster(act, T("gate.title", p.name), 64, C.WHITE, 3, true), face(p, chatter = true, spot = true).fill(),
    text(more, 18, bold = true).centered(), pad = 0), button(T("gate.go", p.name), C.INK, 28, onTap = onTap))

fun T.count(i: Int): String = "%d".format(locale, i)
fun android.widget.TextView.centered() = apply { textAlignment = View.TEXT_ALIGNMENT_CENTER }
fun LinearLayout.sameHeight() = apply { for (i in 0 until childCount) getChildAt(i).layoutParams.height = LinearLayout.LayoutParams.MATCH_PARENT }

/** The role's lines sliding towards a fixed "now" mark; below them, thinner, when the others talk. */
class CueStrip(ctx: Context, private val clip: Clip, private val role: Int) : View(ctx) {
    private val u = ctx.dp(1).toFloat()
    private val p = Paint(Paint.ANTI_ALIAS_FLAG); private val words = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Fonts.bold(ctx); textSize = 17 * resources.displayMetrics.scaledDensity; color = C.INK }
    private var t = 0
    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }
    fun show(ms: Int) { t = ms; invalidate() }

    override fun onDraw(c: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); val rtl = layoutDirection == LAYOUT_DIRECTION_RTL
        p.style = Paint.Style.FILL; p.color = C.WHITE; c.drawRect(0f, 0f, w, h, p)
        val now = w * 0.24f; val perMs = u * 0.085f
        // Time runs in reading direction
        fun x(ms: Int) = (now + (ms - t) * perMs).let { if (rtl) w - it else it }
        val cues = clip.roles[role].cues
        cues.forEachIndexed { i, q ->
            val a = minOf(x(q.startMs), x(q.endMs)); val b = maxOf(x(q.startMs), x(q.endMs))
            val on = t in q.startMs until q.endMs
            val next = cues.getOrNull(i + 1)?.let { x(it.startMs) } ?: if (rtl) -w else 2 * w
            val room = abs(next - x(q.startMs)) - 18 * u
            if (b < -room && !rtl || a > w + room && rtl || a > w && !rtl || b < 0 && rtl) return@forEachIndexed
            val r = RectF(a, 14 * u, b, h - 34 * u)
            p.style = Paint.Style.FILL; p.color = if (on) C.TOMATO else if (q.endMs <= t) C.WHITE else C.MUSTARD
            c.save(); c.translate(2.5f * u, 2.5f * u); c.drawRoundRect(r, 5 * u, 5 * u, p); c.restore()
            p.style = Paint.Style.STROKE; p.strokeWidth = 2.5f * u; p.color = C.INK; c.drawRoundRect(r, 5 * u, 5 * u, p)
            val s = TextUtils.ellipsize(q.hint, words, maxOf(0f, room), TextUtils.TruncateAt.END).toString()
            words.textAlign = if (rtl) Paint.Align.RIGHT else Paint.Align.LEFT
            c.drawText(s, if (rtl) b - 8 * u else a + 8 * u, r.centerY() + 6 * u, words)
        }
        p.style = Paint.Style.FILL
        val others = clip.roles.indices.filter { it != role }
        others.forEachIndexed { row, k ->
            val y = h - 27 * u + row * 20 * u / others.size
            p.color = clip.roles[k].color
            for (q in clip.roles[k].cues) c.drawRect(minOf(x(q.startMs), x(q.endMs)), y, maxOf(x(q.startMs), x(q.endMs)), y + minOf(8 * u, 20 * u / others.size - 2 * u), p)
        }
        p.color = C.INK; c.drawRect(0f, 0f, w, 2.5f * u, p); c.drawRect(0f, h - 2.5f * u, w, h, p)
        val at = x(t); c.drawRect(at - 2 * u, 0f, at + 2 * u, h, p)
        c.drawPath(Path().apply { moveTo(at - 9 * u, 0f); lineTo(at + 9 * u, 0f); lineTo(at, 13 * u); close() }, p)
    }
}
