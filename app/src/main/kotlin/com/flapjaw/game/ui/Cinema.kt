package com.flapjaw.game.ui

import android.content.pm.ActivityInfo
import android.os.SystemClock
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import com.flapjaw.game.T
import com.flapjaw.game.audio.*
import com.flapjaw.game.model.*
import com.flapjaw.game.play.loading
import com.flapjaw.game.play.votesFor
import java.io.File

/** The screen, with the cast below it moving their jaws to their own voices. */
class Cinema(private val s: Screen, private val clip: Clip, private val film: Film, cast: Map<Int, Player>, private val onSkip: () -> Unit) {
    private val player = PcmPlayer(s.act)
    private val stage = StageView(s.act).apply { load(clip) }
    private val faces = film.parts.mapNotNull { cast[it.playerId] }.distinct().associateWith { s.face(it) }
    private val rest: List<View>
    private val exit: View
    val view: FrameLayout
    var full = false; private set

    init {
        val act = s.act
        val title = s.title(clip.title, 26, C.WHITE).centered()
        val crew = Flow(act, act.dp(6), center = true).set(faces.map { (p, f) -> s.who(p, if (faces.size > 3 || !s.tall) 72 else 108, face = f).apply { layoutParams = ViewGroup.LayoutParams(act.dp(if (faces.size > 3 || !s.tall) 76 else 116), -2) } })
        val controls = s.row(s.button(T("cinema.full"), C.MUSTARD, 19) { full(true) }, s.button(T("cinema.skip"), sp = 19) { onSkip() }, even = true, gap = 8)
        rest = listOf(title, crew, controls).map { v -> FrameLayout(act).apply { val p = act.dp(16); setPadding(p, act.dp(8), p, act.dp(8)); addView(v, FrameLayout.LayoutParams(-1, -2, Gravity.CENTER)) } }
        exit = s.square("×", T("cinema.exit"), C.MUSTARD) { full(false) }.apply { visibility = View.GONE }
        val col = LinearLayout(act).apply {
            orientation = LinearLayout.VERTICAL; setGravity(Gravity.CENTER)
            addView(rest[0]); addView(stage, LinearLayout.LayoutParams(-1, -2)); addView(rest[1], LinearLayout.LayoutParams(-1, 0, 1f)); addView(rest[2])
        }
        view = FrameLayout(act).apply { addView(col); addView(exit, FrameLayout.LayoutParams(act.dp(52), act.dp(52), Gravity.TOP or Gravity.END).apply { val m = act.dp(12); setMargins(m, m, m, m) }) }
    }

    fun play(pcm: ShortArray, mouths: List<FloatArray>, onEnd: () -> Unit) {
        val byPlayer = faces.map { (p, f) -> f to film.parts.filter { it.playerId == p.id }.map { it.role } }
        player.play(pcm, onEnd)
        // The stage asks for the time every frame, so the faces below move on the same beat
        stage.run(-1, { role, t -> mouths.getOrNull(role)?.at(t) ?: 0f }) {
            player.positionMs.also { t -> byPlayer.forEach { (f, roles) -> f.jaw = roles.maxOf { r -> mouths.getOrNull(r)?.at(t) ?: 0f } } }
        }
    }
    fun stop() { stage.halt(); player.stop(); full(false) }

    fun full(on: Boolean) {
        if (full == on) return
        full = on; stage.wide = on
        s.act.requestedOrientation = if (on) ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE else ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        s.act.window.decorView.systemUiVisibility = if (on) View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION else 0
        rest.forEach { it.visibility = if (on) View.GONE else View.VISIBLE }; exit.visibility = if (on) View.VISIBLE else View.GONE
    }
}

fun Screen.credits(clip: Clip, film: Film, cast: Map<Int, Player>): View = column(Poster(act, clip.title, 46, C.MUSTARD, 2, true), *film.parts.map { p ->
    val who = cast[p.playerId]
    row(title(clip.roles.getOrNull(p.role)?.name ?: "", 22, C.WHITE).stretch(), *(if (who == null) arrayOf<View>(text(T("credits.nobody"), 15, C.WHITE)) else arrayOf(tag(who.name, who.color), face(who).size(48, 48))), gap = 6)
}.toTypedArray(), pad = 0, gap = 4)

/** The mixed film: the bed, every voice with its effects, and a mumble where nobody recorded. Off the main thread. */
fun mixFilm(clip: Clip, film: Film, voices: Map<Int, Performance>, bed: () -> ShortArray): Pair<ShortArray, List<FloatArray>> {
    val mouths = MutableList(clip.roles.size) { FloatArray(0) }
    // A sequence, so that only one voice is in memory at a time
    val sound = film.parts.asSequence().filter { it.role in clip.roles.indices }.map { p ->
        val v = voices[p.id]?.let { FxRack.apply(it.pcm, it.fx) } ?: Mumble.voice(clip.roles[p.role], clip.lengthMs, p.id)
        mouths[p.role] = Mixer.mouth(v); v
    }
    return Mixer.mix(msToSamples(clip.lengthMs), sound, bed) to mouths
}

/** Title card, film, credits; again for each film the host puts on. */
class PremiereScreen(g: Game) : GameScreen(g) {
    enum class Step { STANDBY, TITLE, FILM, CREDITS }
    override val color = C.INK
    override val music get() = false
    var step = Step.STANDBY; private set
    private var shown = 0 to 0
    private var cinema: Cinema? = null
    private var index = 0
    private var loaded: Triple<Int, ShortArray, List<FloatArray>>? = null
    private var making = -1
    private var titleAt = 0L
    private var run = 0
    private var note = ""
    /** The host pressed play, but voices are still travelling between the phones. */
    private var called = false

    private val film get() = st.films.getOrNull(index)
    private val clip get() = film?.let { session.clip(it.clipId) }
    private fun cast(f: Film) = f.parts.mapNotNull { st.player(it.playerId) }.associateBy { it.id }

    override fun onShow() { changed(); if (step == Step.STANDBY) prepare(st.filmOnScreen) }
    override fun changed() {
        val now = st.filmOnScreen to st.playCount
        if (now != shown && st.playCount > 0 && g.front) { shown = now; index = st.filmOnScreen; start() } else super.changed()
    }

    private fun quiet() { run++; cinema?.stop(); cinema = null }
    private fun to(s: Step) { quiet(); step = s; refresh() }

    private fun start() {
        note = ""; called = false; titleAt = SystemClock.uptimeMillis(); to(Step.TITLE); Sfx.play(Sfx.Kind.FANFARE)
        // A voice that was still on its way when the film was mixed early may be here by now
        if (loaded?.first == index && film?.let { voices(it).size <= heard } == true) roll() else { loaded = null; prepare(index) }
    }

    /** Collects the voices, waiting a while for those still on their way to this phone, then mixes. */
    private fun prepare(i: Int, since: Long = SystemClock.uptimeMillis()) {
        val f = st.films.getOrNull(i) ?: return
        if (loaded?.first == i || making == i) return
        asked = since; making = i
        val c = session.clip(f.clipId)
        c?.let { StagePicture.warm(act, it) }
        val voices = voices(f)
        val missing = c == null || f.parts.any { it.playerId >= 0 && it.id !in voices }
        if (missing && !session.isHost && SystemClock.uptimeMillis() - since < 12_000) {
            act.root.postDelayed({ if (making == i && asked == since && visible) { making = -1; prepare(i, since) } }, 400); return
        }
        if (c == null) return made(i, null, f, null)
        Work.run({
            val (pcm, mouths) = mixFilm(c, f, voices) { Bed.of(act, c) }
            val file = File(act.cacheDir, "reel-${st.round}-$i.aac")
            // Watching again later is a bonus; a full disk or a stubborn encoder must not stop the premiere
            try { file.delete(); Codec.encode(pcm).let { if (it.isNotEmpty()) file.writeBytes(it) } } catch (e: Throwable) { file.delete() }
            Triple(pcm, mouths, file)
        }) { r -> if (r != null) heard = voices.size; made(i, r, f, c) }
    }
    private var asked = 0L
    /** How many players' voices are in [loaded]. */
    private var heard = 0
    private fun voices(f: Film) = f.parts.mapNotNull { p -> session.performance(p.id)?.let { p.id to it } }.toMap()

    private fun made(i: Int, r: Triple<ShortArray, List<FloatArray>, File>?, f: Film, c: Clip?) {
        if (making == i) making = -1
        if (!visible) return
        if (r != null && c != null) {
            loaded = Triple(i, r.first, r.second)
            val key = "${st.round}-$i"
            if (r.third.exists()) { g.reels.removeAll { it.key == key }; g.reels += Reel(key, f, c, cast(f), r.second, r.third) }
        }
        if (step == Step.TITLE && i == index) { if (r == null) { note = T(if (c == null) "film.missing" else "busy.fail"); to(Step.CREDITS) } else roll() }
    }

    private fun roll() {
        val now = run
        act.root.postDelayed({ if (run == now && step == Step.TITLE && g.front) {
            // The next film may have been finished in the meantime and taken this one's place
            val l = loaded?.takeIf { it.first == index } ?: return@postDelayed prepare(index)
            step = Step.FILM; refresh()
            cinema?.play(l.second, l.third) { if (step == Step.FILM && index == l.first) finished() }
        } }, maxOf(0L, titleAt + 3000 - SystemClock.uptimeMillis()))
    }
    fun finished() { to(Step.CREDITS); if (index + 1 < st.films.size) { val next = index + 1; act.root.postDelayed({ if (step == Step.CREDITS && visible) prepare(next) }, 1500) } }

    override fun body(): View {
        val c = clip; val f = film
        return when (step) {
            Step.STANDBY -> page(head(""), column(gap(), PuppetView(act, C.TOMATO, 1, true, spot = true).size(210, 210).apply { (layoutParams as LinearLayout.LayoutParams).gravity = Gravity.CENTER },
                Poster(act, T("premiere.title"), 62, C.MUSTARD, 2, true), text(T(if (g.shared) "premiere.more.one" else "premiere.more"), 18, C.WHITE, bold = true).centered(), gap(), pad = 0),
                slot({ Triple(session.isHost, hostName, called) }) { control(listOf(button(T("premiere.go"), C.MUSTARD, 28) { show(st.filmOnScreen) })) })
            Step.TITLE -> column(gap(), text(if (st.films.size > 1) T("premiere.n", index + 1, st.films.size) else T("premiere.one"), 20, C.PINK, bold = true).centered(),
                Poster(act, c?.title ?: "…", 76, C.TOMATO, 3, true, C.WHITE), text(c?.premise ?: "", 18, C.WHITE).centered(), gap(),
                text(T("premiere.busy"), 15, C.WHITE).centered(), pad = 26)
            Step.FILM -> if (c == null || f == null) View(act) else Cinema(this, c, f, cast(f)) { finished() }.also { cinema = it }.view
            Step.CREDITS -> page(head(""), column(*(if (note.isEmpty()) emptyArray() else arrayOf<View>(tag(note, C.PINK))), if (c != null && f != null) credits(c, f, cast(f)) else View(act), *listOfNotNull(saves(g.reels.filter { it.key == "${st.round}-$index" })).toTypedArray(), pad = 0),
                slot({ listOf(session.isHost, hostName, st.films.size, called) }) { control(listOfNotNull(
                    if (index + 1 < st.films.size) button(T("premiere.next"), C.MUSTARD, 28) { show(index + 1) } else button(T(if (st.players.any { st.votesFor(it.id).isNotEmpty() }) "premiere.vote" else "premiere.on"), C.MUSTARD, 28) { session.openVoting() },
                    if (st.films.size > 1) row(*st.films.filter { it.index <= index }.map { x -> button(T("premiere.again.n", x.index + 1), sp = 18) { show(x.index) } }.toTypedArray(), gap = 8, even = true)
                    else button(T("premiere.again"), sp = 19) { show(index) })) })
        }
    }
    private fun show(i: Int) { called = true; session.showFilm(i); if (called) changed() }
    private fun control(host: List<View>): View = if (called && session.loading) text(T("premiere.voices"), 18, C.WHITE, bold = true).centered()
        else if (session.isHost) column(*host.toTypedArray(), pad = 0, gap = 8)
        else column(text(T("premiere.wait", hostName), 18, C.WHITE, bold = true).centered(), *(if (step == Step.CREDITS) arrayOf(button(T("premiere.here"), sp = 19) { start() }) else emptyArray()), pad = 0, gap = 8)

    override fun paused() { if (step == Step.TITLE || step == Step.FILM) to(Step.CREDITS) }
    override fun onHide() = quiet()
    override fun backPressed(): Boolean { if (cinema?.full == true) { cinema?.full(false); return true }; return super.backPressed() }
}

/** One finished film again, on this phone only. */
class ReplayScreen(act: com.flapjaw.game.MainActivity, private val reel: Reel) : Screen(act) {
    override val color = C.INK
    override val music get() = false
    private var cinema: Cinema? = null
    private var pcm: ShortArray? = null
    private var ended = false; private var failed = false

    override fun content(): View {
        val sound = pcm
        return if (failed) page(bar(""), text(T("busy.fail"), 18, C.WHITE)) else if (sound == null) column(gap(), busy(T("busy.film"), C.WHITE), gap())
        else if (ended) page(bar(""), credits(reel.clip, reel.film, reel.cast), column(saves(listOf(reel))!!, button(T("premiere.again"), C.MUSTARD, 24) { play() }, pad = 0, gap = 8))
        else Cinema(this, reel.clip, reel.film, reel.cast) { end() }.also { cinema = it }.view
    }
    private fun play() { cinema?.stop(); ended = false; refresh(); pcm?.let { p -> val c = cinema; c?.play(p, reel.mouths) { if (cinema === c) end() } } }
    private fun end() { cinema?.stop(); cinema = null; ended = true; refresh() }
    override fun onShow() { StagePicture.warm(act, reel.clip); if (pcm == null) Work.run({ Codec.decode(reel.file.readBytes()) }) { if (visible) { pcm = it?.takeIf { x -> x.isNotEmpty() }; failed = pcm == null; if (failed) refresh() else play() } } }
    override fun onHide() { cinema?.stop(); cinema = null }
    override fun paused() { if (cinema != null) end() }
    override fun backPressed(): Boolean = (cinema?.full == true).also { if (it) cinema?.full(false) }
}

/** Saves go on while the game moves to the next page, so that nobody has to wait for them. One at a time. */
private val movies = java.util.concurrent.Executors.newSingleThreadExecutor { Thread(it, "movie").apply { isDaemon = true } }

/** Puts a film in the phone's gallery and says how far it is. Once there, it offers to send it on. */
fun Screen.saveButton(r: Reel, named: Boolean = false): View {
    fun label() = (if (named) r.clip.title + ": " else "") + when { r.video != null -> T("save.share"); r.saving >= 0f -> T("save.busy", (r.saving * 100).toInt()); else -> T("save.do") }
    lateinit var b: android.widget.Button
    fun follow() { b.text = label(); if (r.saving >= 0f && r.video == null) b.postDelayed({ if (b.isAttachedToWindow) follow() }, 300) }
    fun start() {
        if (r.saving >= 0f) return
        val sound = try { r.file.readBytes() } catch (e: java.io.IOException) { return toast(T("save.fail")) } // now: the game deletes it when it ends
        r.saving = 0f; follow()
        val app = act.applicationContext
        movies.execute {
            val uri = try { com.flapjaw.game.editor.Movie.save(app, r.clip, r.mouths, sound) { r.saving = it } } catch (e: Throwable) { android.util.Log.w("flapjaw", "saving a film", e); null }
            r.video = uri; r.saving = -1f
            act.root.post { b.text = label(); if (!act.isFinishing) toast(if (uri != null) T("save.done") else T("save.fail")) }
        }
    }
    b = button(label(), C.LIME, 19) {
        val done = r.video
        if (done != null) act.startActivity(android.content.Intent.createChooser(android.content.Intent(android.content.Intent.ACTION_SEND).setType("video/mp4").putExtra(android.content.Intent.EXTRA_STREAM, done)
            .addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION).apply { clipData = android.content.ClipData.newRawUri(r.clip.title, done) }, null))
        else if (android.os.Build.VERSION.SDK_INT >= 29) start()
        else act.ask(android.Manifest.permission.WRITE_EXTERNAL_STORAGE) { if (it) start() else toast(T("save.no")) }
    }
    b.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener { override fun onViewAttachedToWindow(v: View) = follow(); override fun onViewDetachedFromWindow(v: View) {} })
    return b
}

/** The save button of the only film, or one that lists them all. */
fun Screen.saves(films: List<Reel>): View? = if (films.isEmpty()) null else if (films.size == 1) saveButton(films[0]) else button(T("save.many"), C.LIME, 19) { sheet { close ->
    panel(title(T("save.many"), 30), *films.map { saveButton(it, true) }.toTypedArray(), button(T("app.cancel")) { close() }, gap = 10)
} }

/** Lets anyone pick a film of this game to see again. */
fun GameScreen.reels(only: List<Reel>) = if (only.size == 1) act.go(ReplayScreen(act, only[0])) else sheet { close ->
    panel(title(T("reels.title"), 30), *only.map { r -> button(r.clip.title + "  " + T("reels.round", r.key.substringBefore('-')), C.SKY, 19) { close(); act.go(ReplayScreen(act, r)) } }.toTypedArray(), button(T("app.cancel")) { close() }, gap = 10)
}
