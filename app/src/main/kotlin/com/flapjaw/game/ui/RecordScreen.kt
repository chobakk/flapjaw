package com.flapjaw.game.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.net.Uri
import android.os.SystemClock
import android.text.TextPaint
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import com.flapjaw.game.T
import com.flapjaw.game.audio.*
import com.flapjaw.game.model.*
import com.flapjaw.game.play.localPlayers
import com.flapjaw.game.stage.*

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

/** The microphone's level as an opening mouth, and as the height of a wave; quiet rooms give nothing. */
private fun talk(level: Float) = ((level - 0.16f) * 2.2f).coerceIn(0f, 1f)

/** What to say in line [i] of a role. Films made from a video come without ideas, so one of ours is as good as any. */
fun Clip.hint(role: Int, i: Int) = roles[role].cues[i].hint.ifEmpty { T("tape.talk.${(role * 3 + i) % 8}") }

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
    /** How far the player's mouth is open right now. */
    private var loud = 0f
    /** The finished take is being heard. */
    private var playing = false
    override val show: Show get() {
        val p = me
        return if (step == Step.WAIT || p == null) Show(Place.DRESSING, color, st.players.map { q -> Doll(q.color, q.kind, if (st.films.any { f -> f.parts.any { it.playerId == q.id && !it.done } }) Mood.NERVOUS else Mood.CHEER) })
        else if (step == Step.GATE) Show(Place.DRESSING, color, listOf(Doll(p.color, p.kind, Mood.WAVE)))
        // A phone without room for the puppet shows none rather than half a face behind the buttons
        else if (step == Step.REVIEW && clip?.kind != ClipKind.VIDEO) Show(Place.STUDIO, color, if (tall) listOf(Doll(p.color, p.kind, if (playing) Mood.CHEER else Mood.LISTEN) { loud }) else emptyList(), calm = !tall)
        else Show(Place.STUDIO, color, listOf(Doll(p.color, p.kind, Mood.LISTEN) { loud }), calm = clip?.kind == ClipKind.VIDEO || step != Step.WATCH && step != Step.COUNT && step != Step.TAPE)
    }
    override val music get() = step == Step.GATE || step == Step.CARD || step == Step.WAIT

    /** The film as it sounds before anyone has recorded: its own noises, and everyone talking but [without]. */
    private class Guide(val key: Any, val pcm: ShortArray)
    private var guide: Guide? = null
    /** Made on the page before it's needed. [then] gets null when it can't be made; the picture runs without sound then. */
    private fun guide(c: Clip, without: Int, then: (ShortArray?) -> Unit) {
        StagePicture.warm(act, c)
        val key = c to without; guide?.takeIf { it.key == key }?.let { return then(it.pcm) }
        val own = part
        Work.run({ val kept = Talk.kept(act, c)
            Mixer.mix(msToSamples(c.lengthMs), c.roles.indices.asSequence().filter { it != without && it !in kept }.map { Talk.orMumble(act, c, it) }) { Talk.bed(act, c, kept.keys, if (without < 0) emptySet() else setOf(without)) } }, { part === own && guide?.key != key }) { pcm ->
            if (pcm != null) guide = Guide(key, pcm); then(guide?.takeIf { it.key == key }?.pcm) }
    }
    /** The film's own voices as waves. They also move the mouths in the picture, so that picture, sound and wave say the same. */
    private var waves: List<FloatArray> = emptyList()
    private fun waves(c: Clip) { val own = part; Work.run({ Waves.of(act, c) }, { part === own }) { w -> if (w != null && part === own) { waves = w; if (::strip.isInitialized) strip.film(waves.getOrNull(part!!.role)) } } }
    private fun mouth(c: Clip, i: Int, t: Int) = if (c.kind == ClipKind.DRAWN && i < waves.size) waves[i].at(t) else cueMouth(c.roles[i], t)
    /** With the film in their ears only, the microphone doesn't hear it. Bluetooth says the same of headphones and of a loudspeaker, so it doesn't count. */
    private fun headphones() = act.getSystemService(android.media.AudioManager::class.java).getDevices(android.media.AudioManager.GET_DEVICES_OUTPUTS).any {
        it.type in intArrayOf(android.media.AudioDeviceInfo.TYPE_WIRED_HEADSET, android.media.AudioDeviceInfo.TYPE_WIRED_HEADPHONES, 22, 26) } // USB and low-energy headsets, newer than our android.jar
    /** Headphones pulled out in the middle of a take: the film would go on aloud, into the microphone. */
    private val pulled = object : android.content.BroadcastReceiver() { override fun onReceive(c: Context, i: Intent) { if (step == Step.TAPE) player.stop() else if (step == Step.BOOTH && g.front) unplugged() } }

    private fun mine() = st.openParts.mapNotNull { st.part(it) }.filter { p -> !p.done && p.id !in sent && session.localPlayers.any { it.id == p.playerId } }

    private fun pick() {
        part = mine().let { all -> all.firstOrNull { it.playerId == holder } ?: all.firstOrNull() }
        note = ""
        val p = part; waves = emptyList()
        if (p != null) film = st.films.first { p in it.parts }
        seen = p != null && g.shared && film.clipId in g.watched
        step = when { p == null -> Step.WAIT; p.playerId != holder -> Step.GATE; else -> landing() }
    }
    private fun landing() = if (g.takes[part!!.id] != null) Step.REVIEW else Step.CARD

    private fun to(s: Step) { quiet(); step = s; hush = false; mixing = false; refresh(if (s == Step.WATCH || s == Step.COUNT || s == Step.TAPE) 0 else 1) }
    private fun quiet() { job++; playing = false; loud = 0f; act.world.live(false); recorder.cancel(); player.stop(); live?.close(); live = null }

    override fun changed() {
        val p = part
        if (p == null) { if (mine().isNotEmpty()) { pick(); refresh(1) } else { super.changed(); cue() } }
        // Skipped by the host, or the part went to someone else while this player was busy
        else if (mine().none { it.id == p.id && it.playerId == p.playerId }) { quiet(); shut(); pick(); refresh(1) }
        else if (clipLess && clip != null) refresh()
        else { super.changed(); if (step == Step.BOOTH) sound() }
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
        // One phone for everybody: how far the round is
        val all = st.films.flatMap { it.parts }.filter { q -> session.localPlayers.any { it.id == q.playerId } }.groupBy { it.playerId }
        return page(head(if (g.shared && all.size > 1) T("gate.n", 1 + all.count { (id, l) -> id != p.id && l.all { it.done || it.id in sent } }, all.size) else ""),
            column(Poster(act, T("gate.title", p.name), 64, C.WHITE, 3, true), onStage { face(p, chatter = true) }.apply { minimumHeight = act.dp(120) }.fill(), pad = 0), button(T("gate.go", p.name), C.INK, 28) { holder = p.id; to(landing()) })
    }

    private fun card(): View {
        val c = clip!!; val r = role; val p = part!!; val ears = headphones()
        waves(c); guide(c, if (seen && ears) p.role else -1) {} // in this order: a hasty player can do without the guide
        val still = still(c, r.cues.firstOrNull()?.let { (it.startMs + it.endMs) / 2 } ?: 0, p.role); val beside = !tall && !wordy
        return page(head(T("card.you", me?.name ?: "")), column(*(if (beside) arrayOf<View>(row(FrameLayout(act).apply { addView(still, FrameLayout.LayoutParams(-1, -2)) }.size(148), column(Poster(act, r.name, 40, C.WHITE, 2), text(r.blurb, 16, bold = true), pad = 0, gap = 4).stretch(), gap = 12))
                else arrayOf(FrameLayout(act).apply { addView(still, FrameLayout.LayoutParams(-1, act.dp(if (tall) 220 else 130), Gravity.CENTER)) }, Poster(act, r.name, 48, C.WHITE, 2))),
            panel(if (beside) null else text(r.blurb, 19, bold = true), text(c.premise, 16), if (ears) null else text(T("card.ears"), 14), fill = C.VELVET),
             *(if (note.isEmpty()) emptyArray() else arrayOf<View>(tag(note))), pad = 0, gap = 10),
            column(button(T(if (seen) "card.record" else "card.watch"), C.INK, 28, icon = if (seen) Glyph.MIC else Glyph.PLAY) { if (seen) roll() else to(Step.WATCH) },
                button(T(if (seen) "card.watch.again" else "card.record.now"), C.VELVET, 19, icon = if (seen) Glyph.REDO else Glyph.MIC) { if (seen) to(Step.WATCH) else roll() }, pad = 0, gap = 8))
    }

    private fun watched() { seen = true; g.watched += film.clipId }
    private fun roll() { val p = part; if (!headphones()) guide = null /* a long film needs the memory */; withMic { if (p != null && p.id == part?.id) to(Step.COUNT) } }

    /** Picture, cue strip and the line to say: used for watching, counting in and recording. */
    lateinit var strip: CueStrip; private set
    private fun tape(): View {
        val c = clip!!; val r = role; val focus = part!!.role
        val stage = StageView(act).apply { load(c); still(0, focus) }
        strip = CueStrip(act, c, focus).apply { film(waves.getOrNull(focus)) }
        // A tall phone has room for a big face over the line; a short one gets them side by side
        val label = text("", 18, bold = true); val line = title("", 34).apply { minLines = 2; maxLines = 3 }
        if (tall) { label.centered(); line.centered() }
        val meter = PuppetView(act, me?.color ?: C.MUSTARD, me?.kind ?: 0, spot = true); val vu = Meter(act); val doll = onStage { meter }
        val recording = step != Step.WATCH
        val open = c.micOpen(focus); fun live(t: Int) = open.any { t in it }
        fun lamp(lit: Boolean) = text(T(if (lit) "tape.on" else "tape.off"), 16, C.WHITE, bold = true).apply { background = Lamp(act, lit); setPaddingRelative(act.dp(26), act.dp(5), act.dp(14), act.dp(7)) }
        val on = lamp(true); val off = lamp(false)
        // The label counts down in whole seconds, so text is only set when it differs
        fun say(t: Int) {
            strip.show(t)
            if (recording) { val v = if (live(t)) View.VISIBLE else View.GONE; if (on.visibility != v || off.visibility == v) { act.world.live(step == Step.TAPE && live(t)); on.visibility = v; off.visibility = if (v == View.GONE) View.VISIBLE else View.GONE } }
            val cue = r.cues.firstOrNull { it.endMs > t }
            val a = when { recorder.plain != null -> T("busy.mix"); cue == null -> T("tape.done"); t >= cue.startMs -> T("tape.now"); else -> T("tape.in", (cue.startMs - t + 999) / 1000) }
            val b = cue?.let { c.hint(focus, r.cues.indexOf(it)) } ?: ""
            if (label.text != a) label.text = a; if (line.text.toString() != b) line.text = b
        }
        say(0); follow = ::say
        val picture = FrameLayout(act).apply { clipChildren = false; addView(stage.framed(), FrameLayout.LayoutParams(-1, -2, Gravity.CENTER)) }
        when (step) {
            Step.WATCH -> { val run = job; label.text = T("busy.sound"); line.text = ""
                fun over() { if (run == job) { watched(); to(Step.CARD) } }
                guide(c, -1) { pcm -> if (run != job || !g.front) return@guide
                    val start = SystemClock.uptimeMillis(); if (pcm != null) player.play(pcm) { over() }
                    stage.run(focus, { i, t -> mouth(c, i, t) }) { val t = if (pcm != null) player.positionMs else (SystemClock.uptimeMillis() - start).toInt().also { if (it >= c.lengthMs) stage.post { over() } }; say(minOf(t, c.lengthMs)); t } } }
            Step.COUNT -> { if (headphones()) guide(c, focus) {} // for whoever didn't come from the card, where it is made
                Focus.take(act, recorder, true) {} // now already, so that music has faded out when the recording starts; quiet() lets go
                val n = Poster(act, T.count(3), 170, center = true).apply { accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_ASSERTIVE }
                val ring = Leader(act); picture.addView(ring, FrameLayout.LayoutParams(-1, -1)); picture.addView(n, FrameLayout.LayoutParams(-2, -2, Gravity.CENTER)); val run = job
                fun tick(i: Int) { if (run != job) return; if (i == 0) return to(Step.TAPE); n.text = T.count(i); Sfx.play(Sfx.Kind.TICK); ring.beat(); picture.shake(); n.buzz()
                    if (act.moves()) { n.scaleX = 2.1f; n.scaleY = 2.1f; n.alpha = 0.3f; n.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(260).setInterpolator(android.view.animation.OvershootInterpolator(1.4f)).withLayer() }
                     n.postDelayed({ tick(i - 1) }, 800) }
                n.post { tick(3) }
            }
            else -> { val run = job
                recorder.start(recordMs(c, r), { if (run == job) took(it) }, { if (run == job) { if (it != null) took(it) else { note = T("rec.fail"); to(landing()) }; quiet() } }, act.prefs.clean) // quiet: no take must start playing into a call
                val film = if (headphones()) guide?.takeIf { it.key == c to focus }?.pcm else null; var rolling = false
                strip.mine = { t -> if (live(t)) talk(recorder.levelAt(t)) else 0f }
                stage.run(focus, { i, t -> mouth(c, i, t) }) { val t = recorder.positionMs; if (!rolling && t > 0 && film != null && run == job) { rolling = true; player.play(if (t < 40) film else film.copyOfRange(msToSamples(t).coerceAtMost(film.size), film.size)) {} }; loud = if (!live(t)) 0f else talk(recorder.level); meter.jaw = loud; vu.level = loud; say(t); t } }
        }
        if (step == Step.TAPE) for (v in arrayOf(on, off)) picture.addView(v, FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.START).apply { val m = act.dp(12); setMargins(m, m, m, m) })
        val low = if (tall) column(doll.apply { minimumHeight = act.dp(170) }.fill(), label, line, pad = 0, gap = 2) else row(if (doll === meter || wordy) doll.size(96, 96) else doll.size(136, 156), column(label, line, pad = 0, gap = 0).stretch(), gap = 8)
        val foot = if (recording) button(T("tape.over"), C.VELVET, 20, icon = Glyph.REDO) { to(Step.COUNT) } else button(T("tape.skip"), C.INK, if (tall) 26 else 20, icon = Glyph.MIC) { watched(); roll() }
        return LinearLayout(act).apply {
            orientation = LinearLayout.VERTICAL
            addView(picture); addView(strip, LinearLayout.LayoutParams(-1, act.dp(if (tall) 132 else 104)))
            if (step == Step.TAPE && tall) addView(vu, LinearLayout.LayoutParams(-1, act.dp(24)).apply { val m = act.dp(18); setMargins(m, act.dp(8), m, 0) })
            addView(scroll(FrameLayout(act).apply { val p = act.dp(18); setPadding(p, act.dp(8), p, 0); addView(low) }).fill())
            addView(FrameLayout(act).apply { val p = act.dp(18); setPadding(p, act.dp(6), p, act.dp(14)); addView(foot) })
        }
    }
    var follow: (Int) -> Unit = {}

    fun took(pcm: ShortArray) {
        val n = msToSamples(clip!!.lengthMs); val full = if (pcm.size == n) pcm else pcm.copyOf(n)
        val sat = if (st.rules.timing) Timing.of(waves.getOrNull(part!!.role), role.cues, full) else null // needs what is cut out next
        val quiet = Loudness(full).talk == 0f; keepOnly(full, clip!!.micOpen(part!!.role)) // whatever was said in between is gone here
        note = if (quiet) T("review.quiet") else if (Loudness(full).talk == 0f) T("review.missed") else ""
        g.takes[part!!.id] = Take(full, take?.fx.orEmpty(), sat.takeIf { note.isEmpty() }, take?.let { maxOf(it.before, it.timing?.score ?: -1) } ?: -1); landed = false
        to(Step.REVIEW)
    }

    /** The needle has shown this take's timing already. */
    private var landed = false
    /** The player's puppet beside a finished take, where the 3D one has no place. */
    private var face: PuppetView? = null
    /** Plays the take over the film from [from] ms for at most [len] ms. status gets a line to show, or "" when done. */
    private fun hear(stage: StageView, from: Int, len: Int, line: CueStrip? = null, status: (String) -> Unit) {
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
            playing = true; cue(); line?.mine = { r.second.at(it - from) }
            player.play(r.first) { if (run == job) { playing = false; loud = 0f; face?.jaw = 0f; cue(); stage.halt(); status("") } }
            stage.run(-1, { i, at -> if (i == focus) r.second.at(at - from) else mouth(c, i, at) }) { (from + player.positionMs).also { loud = r.second.at(it - from); face?.jaw = loud; line?.show(it) } }
        }
    }

    private fun review(): View {
        val c = clip!!
        val stage = StageView(act).apply { load(c); framed() }
        val status = text("", 17, bold = true).apply { accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE }
        strip = CueStrip(act, c, part!!.role, true).apply { film(waves.getOrNull(part!!.role)); hits = take!!.timing?.hits.orEmpty() }; if (waves.isEmpty()) waves(c)
        val play = { hear(stage, 0, recordMs(c, role), strip) { status.text = it } }
        val run = job
        stage.post { if (run == job && step == Step.REVIEW && g.front && stage.isAttachedToWindow) play() }
        val doll = if (!tall) emptyArray() else if (c.kind == ClipKind.DRAWN && act.world.view != null) crowd(170) else arrayOf<View>(PuppetView(act, me?.color ?: C.MUSTARD, me?.kind ?: 0, spot = true).also { face = it }.size(130, 130).apply { (layoutParams as LinearLayout.LayoutParams).gravity = Gravity.CENTER })
        return page(null, column(stage, strip.apply { layoutParams = LinearLayout.LayoutParams(-1, act.dp(if (tall) 84 else 62)) }, *(take!!.timing?.let { arrayOf(verdict(it, take!!.before, status, !landed) { landed = true }) } ?: arrayOf<View>(Poster(act, T("review.title"), 46, C.WHITE, 2, true), status.centered())),
            *(if (note.isEmpty()) emptyArray() else arrayOf<View>(tag(note))),
            row(button(T("review.play"), sp = 20, icon = Glyph.PLAY) { play() }, button(T("review.redo"), sp = 20, icon = Glyph.REDO) { roll() }, gap = 8, even = true).sameHeight(),
            *(if (st.rules.effects) arrayOf(button(if (take!!.fx.isEmpty()) T("review.fx") else T("review.fx.n", take!!.fx.size), C.LIME, icon = Glyph.SPARK) { to(Step.BOOTH) }) else emptyArray()), *doll, pad = 0, gap = 10),
            button(T("review.send"), C.INK, 28) { hand() })
    }

    private fun hand() {
        val p = part!!; val t = take!!
        quiet(); sent += p.id; late = false
        act.root.postDelayed({ late = true; if (visible) changed() }, 8000)
        session.submit(p.id, Performance(t.pcm, t.fx, t.timing?.score ?: -1))
        g.takes -= p.id // the session keeps it, and in less memory
        // The session usually moved us on already; if it is still travelling, move on by ourselves
        if (part?.id == p.id) { pick(); refresh(1) }
    }

    /** What plays in the booth, null while it is silent there. */
    private var live: LiveFx? = null
    /** The player switched the booth's sound off. */
    private var hush = false
    /** Taps add and remove effects instead of going from one to the next. */
    private var mixing = false
    /** Starts the booth's sound, unless it is on or not wanted; and what to do when the headphones come out. */
    private var sound: () -> Unit = {}; private var unplugged: () -> Unit = {}

    private fun booth(): View {
        val c = clip!!; val t = take!!; val focus = part!!.role
        val stage = StageView(act).apply { load(c); still(role.cues.firstOrNull()?.startMs ?: 0); framed() }
        lateinit var onOff: Button
        fun say() { val on = live != null; onOff.text = T(if (on) "booth.pause" else "booth.play"); if (!wordy) onOff.sign(if (on) Glyph.PAUSE else Glyph.PLAY) }
        // Cut off by a call or a pulled plug: news from the other players must not start it again
        var held = false
        fun stop() { quiet(); stage.halt(); held = true; say() }
        fun play() {
            if (live != null || hush || !g.front || !stage.isAttachedToWindow) return
            quiet(); held = false; var ms = 0; lateinit var l: LiveFx
            // A video needs a moment to find another place, so it leaves out only the long silences
            l = LiveFx(player, { Loop(t.pcm, Bed.of(act, c), if (c.kind == ClipKind.VIDEO) 3000 else 1000) }, onStart = {
                stage.run(-1, { i, at -> if (i == focus) l.mouth(ms) else mouth(c, i, at) }) { ms = player.positionMs; loud = l.mouth(ms); l.filmMs(ms) }
            }, onBack = { play() }) { failed -> stop(); if (failed) toast(T("busy.fail")) }
            live = l; l.want(t.fx); say()
        }
        onOff = button("", C.MUSTARD, 20) { hush = live != null; if (hush) stop() else play() }
        say(); sound = { if (!held) play() }; stage.post { play() }
        // Silent until they are back in, or until the button is pressed. Headphones without a wire don't tell, see headphones()
        unplugged = { stop(); val run = job; fun look() { stage.postDelayed({ if (run == job && stage.isAttachedToWindow) if (headphones()) play() else look() }, 700) }; look() }

        if (t.fx.size > 1) mixing = true
        val slots = ArrayList<Slot>(); val keys = ArrayList<Button>()
        // A lamp behind the enamel: bright and rimmed in white, or out
        fun light(b: Button, color: Int, on: Boolean) { val fill = if (on) color else dim(color, 0.55f); b.isSelected = on; b.background = Ticket(fill, act.dp(1).toFloat(), 4f); b.setTextColor(if (bright(fill)) C.INK else C.PAPER) }
        fun show() { keys.forEachIndexed { i, b -> light(b, if (i == 0) me?.color ?: C.MUSTARD else C.PLAYERS[(i - 1) % 8], if (i == 0) t.fx.isEmpty() else t.fx.any { it.fx == FxRack.all[i - 1] }) }; slots.forEach { it.update() } }
        fun set(fx: List<FxSlot>) { t.fx = fx; live?.want(fx); show() }
        fun tap(id: String) = when {
            t.fx.any { it.fx == id } -> set(t.fx.filter { it.fx != id })
            !mixing -> set(listOf(FxSlot(id)))
            t.fx.size >= MAX_FX -> toast(T("booth.full", MAX_FX))
            else -> set(t.fx + FxSlot(id))
        }
        fun amount(i: Int) = row(text(T("booth.little"), 14), slider(100, (t.fx[i].amount * 100).toInt(), T("booth.amount", T("fx.${t.fx[i].fx}"))) { v ->
            t.fx = t.fx.toMutableList().apply { this[i] = this[i].copy(amount = v / 100f) }; live?.want(t.fx, true) }.stretch(), text(T("booth.lots"), 14))
        // Without the tap's sound: the voice itself answers
        val big = tall && !wordy
        fun key(label: String, onTap: () -> Unit) { keys += button(label, sp = if (big) 21 else 18, sound = null, onTap = onTap).apply { val h = act.dp(if (big) 56 else 48); minHeight = h; minimumHeight = h; minWidth = act.dp(48); minimumWidth = act.dp(48); setPadding(act.dp(12), act.dp(8), act.dp(12), act.dp(12)) } }
        key(T("booth.own")) { set(emptyList()) }
        for (id in FxRack.all) key(T("fx.$id")) { tap(id) }
        lateinit var mix: Button
        mix = button(T("booth.mix"), sp = 17, sound = Sfx.Kind.TOGGLE) { mixing = !mixing; light(mix, C.LIME, mixing); if (!mixing && t.fx.size > 1) set(t.fx.takeLast(1)) else show() }.apply { setPadding(act.dp(8), act.dp(8), act.dp(8), act.dp(12)) }
        light(mix, C.LIME, mixing)
        slots += slot({ mixing to t.fx.map { it.fx } }) {
            if (!mixing) null else column(text(T(if (t.fx.size > 1) "booth.order" else "booth.mix.more"), 15), *t.fx.mapIndexed { i, s ->
                panel(row(title("${i + 1}. " + T("fx.${s.fx}"), 23).stretch(),
                    square(Glyph.UP, T("booth.up", T("fx.${s.fx}")), enabled = i > 0) { set(t.fx.toMutableList().apply { add(i - 1, removeAt(i)) }) },
                    square(Glyph.DOWN, T("booth.down", T("fx.${s.fx}")), enabled = i < t.fx.size - 1) { set(t.fx.toMutableList().apply { add(i + 1, removeAt(i)) }) },
                    square(Glyph.CLOSE, T("booth.remove", T("fx.${s.fx}")), C.PINK) { set(t.fx.toMutableList().apply { removeAt(i) }) }, gap = 4), amount(i), gap = 0)
            }.toTypedArray(), pad = 0, gap = 8)
        }
        // The one effect's amount stays in reach, and its room is kept when there is none; a bare View would take the whole page
        slots += slot({ mixing to t.fx.map { it.fx } }) { if (mixing) null else if (t.fx.isEmpty()) android.widget.Space(act).apply { minimumHeight = act.dp(48) } else amount(0) }
        show()
        return page(row(FrameLayout(act).apply { addView(stage) }.size(if (big) 196 else 168), column(onOff, mix, pad = 0, gap = 8).stretch()),
            column(Flow(act, act.dp(if (big) 8 else 6)).set(keys), slots[0], pad = 0, gap = 14), column(slots[1], button(T("booth.done"), C.INK, 26) { to(Step.REVIEW) }, pad = 0, gap = 6))
    }

    private fun waiting(): View {
        val list = slot({ listOf(st.films, st.openParts, st.players) }) {
            val parts = st.films.flatMap { it.parts }.filter { it.playerId >= 0 }
            panel(*st.players.filter { p -> parts.any { it.playerId == p.id } }.map { p ->
                val left = parts.filter { it.playerId == p.id && !it.done }; val now = left.any { it.id in st.openParts }
                row(face(p, chatter = now && p.connected).size(64, 64), title(p.name, 24).stretch(),
                    tag(T(when { left.isEmpty() -> "wait.done"; left.any { it.id in sent } -> "wait.sending"; !p.connected -> "wait.away"; now -> "wait.recording"; else -> "wait.next" }), if (left.isEmpty()) C.LIME else if (now) C.PINK else C.WHITE, 15))
            }.toTypedArray(), fill = C.VELVET, gap = 4)
        }
        // A voice can get lost with the connection; the take is still here, so offer it again
        val again = slot({ late && sent.any { st.part(it)?.done == false } }) { if (!late || sent.none { st.part(it)?.done == false }) null else button(T("wait.again"), sp = 19) {
            sent.filter { st.part(it)?.done == false }.forEach { id -> session.performance(id)?.let { session.submit(id, it) } }
        } }
        val foot = slot({ session.isHost to hostName }) { if (session.isHost) button(T("wait.skip"), sp = 20) { ask(T("wait.skip.ask"), T("wait.skip.more"), T("wait.skip.yes")) { session.skipWaiting() } } else null }
        return page(head(""), column(Poster(act, T("wait.title"), 58, C.WHITE, 2, true), text(T("wait.more"), 18).centered(), list, again, *crowd(), pad = 0, gap = 12), foot)
    }

    override fun paused() {
        when (step) { Step.WATCH -> to(Step.CARD); Step.COUNT, Step.TAPE -> recorder.plain?.let { took(it) } ?: run { note = T("rec.left"); to(landing()) }; else -> { quiet(); if (step == Step.REVIEW || step == Step.BOOTH) refresh() } }
    }
    override fun onShow() { act.registerReceiver(pulled, android.content.IntentFilter(android.media.AudioManager.ACTION_AUDIO_BECOMING_NOISY)) }
    override fun onHide() { quiet(); act.unregisterReceiver(pulled) }
    override fun backPressed(): Boolean {
        if (shut()) return true
        when (step) { Step.WATCH, Step.COUNT, Step.TAPE -> to(landing()); Step.BOOTH -> to(Step.REVIEW); else -> leave() }
        return true
    }
}

fun T.count(i: Int): String = "%d".format(locale, i)
fun android.widget.TextView.centered() = apply { textAlignment = View.TEXT_ALIGNMENT_CENTER }
fun LinearLayout.sameHeight() = apply { for (i in 0 until childCount) getChildAt(i).layoutParams.height = LinearLayout.LayoutParams.MATCH_PARENT }

/**
 * The role's lines sliding towards a fixed "now" mark; below them, thinner, when the others talk. In each line stands the
 * film's voice as a dark wave, and the player's own draws itself over it in white. [slim] is the wave alone, for listening back.
 */
class CueStrip(ctx: Context, private val clip: Clip, private val role: Int, private val slim: Boolean = false) : View(ctx) {
    private val u = ctx.dp(1).toFloat()
    private val p = Paint(Paint.ANTI_ALIAS_FLAG); private val words = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Fonts.bold(ctx); textSize = 15 * resources.displayMetrics.scaledDensity; color = C.INK }
    private val cues = clip.roles[role].cues; private val others = clip.roles.indices.filter { it != role }
    private val foot = (if (slim) 11 else 34) * u; private val perMs = u * 0.085f; private var t = 0
    private var cloth: Shader? = null; private var waiting: Shader? = null; private var live: Shader? = null
    private var spoken: Shader? = null; private var hints = emptyList<String>()
    private val star = Glyph.star(0f, 0f, 7 * u)
    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }
    fun show(ms: Int) { t = ms; invalidate() }
    private var film: FloatArray? = null
    fun film(wave: FloatArray?) { film = wave; invalidate() }
    /** The player's voice at a time in ms, 0..1; asked for what has been, never for what comes. */
    var mine: ((Int) -> Float)? = null
    /** Beginnings and ends of lines, in ms, that the player met: a star lights up there. */
    var hits: List<Int> = emptyList()

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        val clamp = Shader.TileMode.CLAMP
        fun enamel(c: Int) = LinearGradient(0f, 14 * u, 0f, h - foot, intArrayOf(lit(c, 0.45f), c, dim(c, 0.15f)), null, clamp)
        cloth = LinearGradient(0f, 0f, 0f, h.toFloat(), 0xFF1A0D31.toInt(), 0xFF38215F.toInt(), clamp); waiting = enamel(C.MUSTARD); live = enamel(C.TOMATO); spoken = enamel(lit(C.TOMATO, 0.35f))
        hints = cues.mapIndexed { i, q -> TextUtils.ellipsize(clip.hint(role, i), words, maxOf(0f, (q.endMs - q.startMs) * perMs - 18 * u), TextUtils.TruncateAt.END).toString() }
    }

    /** One bar for every 40 ms, always at the same moments, so that they don't flicker while they slide. */
    private inline fun bars(c: Canvas, from: Int, to: Int, x: (Int) -> Float, mid: Float, half: Float, thick: Float, color: Int, loud: (Int) -> Float) {
        p.color = color; var ms = from / 40 * 40
        while (ms < to) { val l = maxOf(loud(ms), loud(ms + 20)); if (l > 0f && ms >= from) { val q = x(ms + 20); val y = maxOf(l * half, u); c.drawRoundRect(q - thick / 2, mid - y, q + thick / 2, mid + y, thick / 2, thick / 2, p) }; ms += 40 }
    }

    override fun onDraw(c: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); val rtl = layoutDirection == LAYOUT_DIRECTION_RTL; val now = w * 0.24f
        c.clipRect(0f, -20 * u, w, h + 20 * u) // the page doesn't clip, and the microphone sticks out on top
        p.style = Paint.Style.FILL; p.shader = cloth; c.drawRect(0f, 0f, w, h, p); p.shader = null
        // Time runs in reading direction
        fun x(ms: Int) = (now + (ms - t) * perMs).let { if (rtl) w - it else it }
        val at = x(t); val top = 14 * u; val low = h - foot
        // The words stand over the wave
        val mid = ((if (slim) top else top + 23 * u) + low) / 2; val half = low - mid - 3 * u; val back = (w / perMs).toInt(); val ahead = back
        // Seconds pass as faint pegs
        p.color = 0x2EFFF6E3; for (s in 0..clip.lengthMs / 1000) { val q = x(s * 1000); if (q in 0f..w) c.drawRect(q - u / 2, 5 * u, q + u / 2, h - 6 * u, p) }
        for (i in cues.indices) { val q = cues[i]
            val a = minOf(x(q.startMs), x(q.endMs)); val b = maxOf(x(q.startMs), x(q.endMs)); val on = t in q.startMs until q.endMs; val over = q.endMs <= t
            if (a > w || b < 0) continue
            if (on) Soft.draw(c, a, top, b, low, 12 * u, C.TOMATO)
            p.color = C.NIGHT; c.drawRoundRect(a, top + 3 * u, b, low + 4 * u, 7 * u, 7 * u, p)
            p.color = if (over) 0xFF6B5A8C.toInt() else C.WHITE; p.shader = if (over) null else if (on) live else waiting; c.drawRoundRect(a, top, b, low, 7 * u, 7 * u, p); p.shader = null
            if (on) { c.save(); c.clipRect(if (rtl) at else a, top, if (rtl) b else at, low); p.color = C.WHITE; p.shader = spoken; c.drawRoundRect(a, top, b, low, 7 * u, 7 * u, p); p.shader = null; c.restore() }
            p.color = C.WHITE.alpha(0.3f); c.drawRoundRect(a + 4 * u, top + 3 * u, b - 4 * u, top + 10 * u, 4 * u, 4 * u, p)
            film?.let { f -> bars(c, maxOf(q.startMs, t - back), minOf(q.endMs, t + ahead), ::x, mid, half, 3 * u, C.NIGHT.alpha(if (over) 0.55f else 0.5f)) { f.at(it) } }
        }
        mine?.let { m -> bars(c, maxOf(0, t - back), t, ::x, mid, half, 1.6f * u, C.PAPER, m) }
        for (ms in hits) { val q = x(ms); if (ms > t || q < -20 * u || q > w + 20 * u) continue; Soft.spot(c, q, top, 16 * u, C.MUSTARD); c.save(); c.translate(q, top); p.color = C.NIGHT; c.scale(1.35f, 1.35f); c.drawPath(star, p); c.scale(0.74f, 0.74f); p.color = 0xFFFFE27A.toInt(); c.drawPath(star, p); c.restore() }
        // Words only on what is still to come: a line that is on stands in large letters below
        if (!slim) for (i in cues.indices) { val q = cues[i]; val from = x(q.startMs); if (q.startMs <= t || from < 0 || from > w) continue
            words.textAlign = if (rtl) Paint.Align.RIGHT else Paint.Align.LEFT; c.drawText(hints[i], if (rtl) from - 9 * u else from + 9 * u, top + 19 * u, words)
        }
        if (!slim) for (row in others.indices) {
            val r = clip.roles[others[row]]; val y = h - 25 * u + row * 20 * u / others.size; val thick = minOf(8 * u, 20 * u / others.size - 2 * u)
            p.color = r.color; for (q in r.cues) c.drawRoundRect(minOf(x(q.startMs), x(q.endMs)), y, maxOf(x(q.startMs), x(q.endMs)), y + thick, thick / 2, thick / 2, p)
        }
        p.color = BRASS[2]; c.drawRect(0f, 0f, w, 2 * u, p); c.drawRect(0f, h - 2 * u, w, h, p)
        Soft.draw(c, at - u, 0f, at + u, h, 9 * u, 0xFFFFC94A.toInt().alpha(0.7f))
        p.color = C.PAPER; c.drawRect(at - 2 * u, 0f, at + 2 * u, h, p)
        // A microphone on its stand
        p.color = C.NIGHT; c.drawRoundRect(at - 9 * u, -4 * u, at + 9 * u, 19 * u, 9 * u, 9 * u, p); p.color = BRASS[1]; c.drawRoundRect(at - 7.5f * u, -4 * u, at + 7.5f * u, 17.5f * u, 7.5f * u, 7.5f * u, p)
        p.color = BRASS[4]; for (i in 0..2) c.drawRect(at - 5 * u, (2 + 4 * i) * u, at + 5 * u, (3.4f + 4 * i) * u, p)
    }
}
