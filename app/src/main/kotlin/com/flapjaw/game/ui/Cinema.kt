package com.flapjaw.game.ui

import android.content.pm.ActivityInfo
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.os.SystemClock
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import com.flapjaw.game.T
import com.flapjaw.game.audio.*
import com.flapjaw.game.model.*
import com.flapjaw.game.play.contest
import com.flapjaw.game.play.loading
import com.flapjaw.game.stage.*
import java.io.File

/** The screen, with the cast below it moving their jaws to their own voices. */
class Cinema(private val s: Screen, private val clip: Clip, private val film: Film, cast: Map<Int, Player>, private val onSkip: () -> Unit) {
    private val player = PcmPlayer(s.act)
    private val stage = StageView(s.act).apply { load(clip) }
    private val faces = film.parts.mapNotNull { cast[it.playerId] }.distinct().associateWith { s.face(it) }
    /** The cast sits below the screen in 3D, unless a video needs the phone's power. */
    private val live = s.act.world.view != null && clip.kind == ClipKind.DRAWN
    /** The theatre may rest: a video needs the phone's power, or nobody sees the theatre. */
    val calm get() = clip.kind == ClipKind.VIDEO || full
    val dolls = if (!live) emptyList() else faces.map { (p, f) -> Doll(p.color, p.kind, Mood.IDLE) { f.jaw } }
    /** The front row where the 3D cast doesn't sit. */
    private var front: Balcony? = null
    private val rest: List<View>
    private val ribbon = Ribbon(s.act, clip.roles.indices.map { r -> film.parts.firstOrNull { it.role == r }?.let { cast[it.playerId] }?.color ?: C.PAPER })
    private val exit: View
    val view: FrameLayout
    var full = false; private set

    init {
        val act = s.act
        // In 3D the film hangs in the cinema's own golden frame
        if (live) s.filmView = stage else stage.framed()
        val title = s.title(clip.title, 26, C.WHITE).centered()
        val crew: View = if (live) s.column(s.onStage { View(act) }.apply { layoutParams = LinearLayout.LayoutParams(-1, 0, 1f) }, Flow(act, act.dp(6), center = true).set(faces.keys.map { s.tag(it.name, it.color, 15) }), pad = 0) else Balcony(act, faces.keys.toList(), FloatArray(faces.size)).also { front = it }
        val controls = s.row(s.button(T("cinema.full"), C.MUSTARD, 19, icon = Glyph.FULL) { full(true) }, s.button(T("cinema.skip"), C.VELVET, 19) { onSkip() }, even = true, gap = 8)
        rest = listOf(title, crew, controls).map { v -> FrameLayout(act).apply { val p = act.dp(16); setPadding(p, act.dp(8), p, act.dp(8)); clipChildren = false; clipToPadding = false; addView(v, FrameLayout.LayoutParams(-1, if (v === crew) -1 else -2, Gravity.CENTER)) } }
        ribbon.layoutParams = LinearLayout.LayoutParams(-1, act.dp(if (s.tall) 52 else 40)).apply { topMargin = act.dp(if (live) 14 else 8) }
        exit = s.square(Glyph.CLOSE, T("cinema.exit"), C.MUSTARD) { full(false) }.apply { visibility = View.GONE }
        val col = LinearLayout(act).apply {
            orientation = LinearLayout.VERTICAL; setGravity(Gravity.CENTER)
            addView(rest[0]); addView(stage, LinearLayout.LayoutParams(-1, -2).apply { marginStart = act.dp(16); marginEnd = act.dp(16) }); addView(ribbon); addView(rest[1], LinearLayout.LayoutParams(-1, 0, 1f)); addView(rest[2])
        }
        view = FrameLayout(act).apply { addView(col); addView(exit, FrameLayout.LayoutParams(act.dp(52), act.dp(52), Gravity.TOP or Gravity.END).apply { val m = act.dp(12); setMargins(m, m, m, m) }) }
    }

    /** Comes out from behind the curtain, which opens from the middle: the same way as Engine's rail. */
    fun unveil() { if (!live || !s.act.moves()) return
        android.animation.ValueAnimator.ofFloat(-0.05f, 1f).apply { duration = 1050; interpolator = null
            addUpdateListener { val t = maxOf(0f, it.animatedValue as Float); val x = (stage.width * 0.62f * (1 - (1 + 7 * t) * kotlin.math.exp(-7 * t)) - stage.width * 0.05f).toInt(); stage.clipBounds = if (it.animatedFraction < 1f) Rect(stage.width / 2 - maxOf(0, x), 0, stage.width / 2 + maxOf(0, x), stage.height) else null }
            start() }
    }

    fun play(pcm: ShortArray, mouths: List<FloatArray>, onEnd: () -> Unit) {
        val byPlayer = faces.map { (p, f) -> f to film.parts.filter { it.playerId == p.id }.map { it.role } }
        player.play(pcm, onEnd); ribbon.waves = mouths
        // The stage asks for the time every frame, so the faces below move on the same beat
        stage.run(-1, { role, t -> mouths.getOrNull(role)?.at(t) ?: 0f }) {
            player.positionMs.also { t -> byPlayer.forEachIndexed { i, (f, roles) -> f.jaw = roles.maxOf { r -> mouths.getOrNull(r)?.at(t) ?: 0f }; front?.jaws?.set(i, f.jaw) }; front?.invalidate(); ribbon.show(t) }
        }
    }
    fun stop() { stage.halt(); player.stop(); full(false) }

    fun full(on: Boolean) {
        if (full == on) return
        full = on; stage.wide = on; stage.layoutParams = (stage.layoutParams as LinearLayout.LayoutParams).apply { val m = if (on) 0 else s.act.dp(16); marginStart = m; marginEnd = m }; if (!live) if (on) stage.foreground = null else stage.framed()
        s.act.requestedOrientation = if (on) ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE else ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        s.act.window.decorView.systemUiVisibility = if (on) View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION else 0
        (rest + ribbon).forEach { it.visibility = if (on) View.GONE else View.VISIBLE }; exit.visibility = if (on) View.VISIBLE else View.GONE; s.cue()
    }
}

fun Screen.credits(clip: Clip, film: Film, cast: Map<Int, Player>): View = column(Poster(act, clip.title, 50, C.WHITE, 2, true), panel(*film.parts.map { p ->
    val who = cast[p.playerId]
    val role = title(clip.roles.getOrNull(p.role)?.name ?: "", 22); val by = if (who == null) arrayOf<View>(text(T("credits.nobody"), 15)) else arrayOf(tag(who.name, who.color).apply { if (wordy) stretch() }, face(who).size(48, 48))
    if (wordy) column(role, row(*by, gap = 6), pad = 0, gap = 2) else row(role.stretch(), *by, gap = 6)
}.toTypedArray(), fill = C.VELVET, gap = 4), pad = 0, gap = 14)

/** The cast takes a bow in what room is left. */
fun Screen.bow(cast: Collection<Player>): View = onStage { Balcony(act, cast.toList()) }.apply { minimumHeight = act.dp(130) }.fill()

/** Everybody's voice as a wave in their own colour, running past the middle while the film plays. */
class Ribbon(ctx: android.content.Context, private val colors: List<Int>) : View(ctx) {
    private val u = ctx.dp(1).toFloat(); private val p = Paint(Paint.ANTI_ALIAS_FLAG); private var t = 0
    var waves: List<FloatArray> = emptyList()
    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }
    fun show(ms: Int) { t = ms; invalidate() }
    override fun onDraw(c: Canvas) {
        val w = width.toFloat(); val mid = height / 2f; val half = mid - 4 * u; val perMs = u * 0.085f; val rtl = layoutDirection == LAYOUT_DIRECTION_RTL; val reach = (w / 2 / perMs).toInt()
        c.clipRect(0f, 0f, w, height.toFloat()); p.color = C.NIGHT.alpha(0.6f); c.drawRect(0f, 0f, w, height.toFloat(), p)
        // Always the same moments, 40 ms apart, so that the bars slide and don't flicker
        var ms = maxOf(0, t - reach) / 40 * 40
        while (ms <= t + reach) { val x = w / 2 + (ms - t) * perMs * if (rtl) -1 else 1; var quiet = true
            for (r in waves.indices) { val l = maxOf(waves[r].at(ms), waves[r].at(ms + 20)); if (l <= 0f) continue
                quiet = false; val y = maxOf(l * half, u); p.color = colors[r].alpha(if (ms <= t) 1f else 0.45f); c.drawRoundRect(x - 1.3f * u, mid - y, x + 1.3f * u, mid + y, 1.3f * u, 1.3f * u, p) }
            if (quiet) { p.color = C.PAPER.alpha(0.25f); c.drawCircle(x, mid, 0.8f * u, p) }
            ms += 40 }
        p.color = C.PAPER; c.drawRect(w / 2 - u, 0f, w / 2 + u, height.toFloat(), p)
    }
}

/** The mixed film: the bed, every voice with its effects, and a mumble where nobody recorded. Off the main thread. */
fun mixFilm(clip: Clip, film: Film, voices: Map<Int, Performance>, bed: () -> ShortArray): Pair<ShortArray, List<FloatArray>> {
    val mouths = MutableList(clip.roles.size) { FloatArray(0) }
    // A sequence, so that only one voice is in memory at a time
    val sound = film.parts.asSequence().filter { it.role in clip.roles.indices }.map { p ->
        val v = voices[p.id]?.let { FxRack.apply(it.pcm, it.fx) } ?: Mumble.voice(clip.roles[p.role], clip.lengthMs, p.id)
        mouths[p.role] = Mixer.mouth(v); v
    }
    return Mixer.mix(msToSamples(clip.lengthMs), sound, bed = bed) to mouths
}

/** Title card, film, credits; again for each film the host puts on. */
class PremiereScreen(g: Game) : GameScreen(g) {
    enum class Step { STANDBY, TITLE, FILM, CREDITS }
    override val color = C.INK
    override val music get() = false
    override val show get() = Show(Place.CINEMA, color, when (step) {
        Step.STANDBY -> listOf(Doll(C.TOMATO, 1, Mood.WAVE)); Step.TITLE -> emptyList(); Step.FILM -> cinema?.dolls.orEmpty()
        Step.CREDITS -> film?.let { cast(it).values }.orEmpty().map { Doll(it.color, it.kind, Mood.CHEER) }
    }, calm = step == Step.FILM && cinema?.calm == true)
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
    /** Films start on the full screen, as the last one ended. */
    private var wide = false

    private val film get() = st.films.getOrNull(index)
    private val clip get() = film?.let { session.clip(it.clipId) }
    private fun cast(f: Film) = f.parts.mapNotNull { st.player(it.playerId) }.associateBy { it.id }

    override fun onShow() { changed(); if (step == Step.STANDBY) prepare(st.filmOnScreen) }
    override fun changed() {
        val now = st.filmOnScreen to st.playCount
        if (now != shown && st.playCount > 0 && g.front) { shown = now; index = st.filmOnScreen; start() } else super.changed()
    }

    private fun quiet() { run++; if (step == Step.FILM) cinema?.let { wide = it.full }; cinema?.stop(); cinema = null }
    private fun to(s: Step) {
        val played = step == Step.FILM && s == Step.CREDITS && g.front; quiet(); step = s
        // Shut before the film; after it the curtain falls and opens again on the cast taking its bow
        if (played) act.world.sweep { if (visible && step == Step.CREDITS) act.world.burst(Burst.APPLAUSE) } else act.world.curtain(s == Step.TITLE)
        refresh(if (s == Step.CREDITS) 1 else 0)
    }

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
            step = Step.FILM; act.world.curtain(false); refresh(); cinema?.unveil(); if (wide) cinema?.full(true)
            cinema?.play(l.second, l.third) { if (step == Step.FILM && index == l.first) finished() }
        } }, maxOf(0L, titleAt + 3000 - SystemClock.uptimeMillis()))
    }
    fun finished() { to(Step.CREDITS); if (index + 1 < st.films.size) { val next = index + 1; act.root.postDelayed({ if (step == Step.CREDITS && visible) prepare(next) }, 1500) } }

    override fun body(): View {
        val c = clip; val f = film
        return when (step) {
            Step.STANDBY -> page(head(""), column(*(if (act.world.view == null) arrayOf(gap(), PuppetView(act, C.TOMATO, 1, true, spot = true).size(210, 210).apply { (layoutParams as LinearLayout.LayoutParams).gravity = Gravity.CENTER })
                // The empty screen hangs beside the way out, and the film will take its place
                else arrayOf(View(act).size(if (tall) 290 else 200, 0, 1f).apply { filmView = this; (layoutParams as LinearLayout.LayoutParams).gravity = Gravity.CENTER }, onStage { View(act) }.apply { minimumHeight = act.dp(130) }.size(h = 0, weight = 1.4f))),
                Poster(act, T("premiere.title"), if (tall) 66 else 46, C.WHITE, 2, true), text(T(if (g.shared) "premiere.more.one" else "premiere.more"), 18, bold = true).centered(), *(if (act.world.view == null) arrayOf(gap()) else emptyArray()), pad = 0),
                slot({ Triple(session.isHost, hostName, called) }) { control(listOf(button(T("premiere.go"), C.INK, 28, icon = Glyph.PLAY) { show(st.filmOnScreen) }, button(T("premiere.wide"), C.VELVET, 19, icon = Glyph.FULL) { wide = true; show(st.filmOnScreen) })) })
            Step.TITLE -> scroll(column(gap(), column(text(if (st.films.size > 1) T("premiere.n", index + 1, st.films.size) else T("premiere.one"), 20, 0xFFFFD98A.toInt(), bold = true).centered(),
                Poster(act, c?.title ?: "…", 80, C.WHITE, 3, true), text(c?.premise ?: "", 18).centered(), pad = 30, gap = 18).apply { background = Ticket(C.VELVET, act.dp(1).toFloat(), 6f, 18f, true, act.moves()); drop() }, gap(),
                text(T("premiere.busy"), 15).centered(), pad = 20))
            Step.FILM -> if (c == null || f == null) View(act) else Cinema(this, c, f, cast(f)) { finished() }.also { cinema = it }.view
            Step.CREDITS -> page(head(""), column(*(if (note.isEmpty()) emptyArray() else arrayOf<View>(tag(note, C.PINK))), if (c != null && f != null) credits(c, f, cast(f)) else View(act), *listOfNotNull(saves(g.reels.filter { it.key == "${st.round}-$index" })).toTypedArray(), bow(f?.let { cast(it).values }.orEmpty()), pad = 0),
                slot({ listOf(session.isHost, hostName, st.films.size, called) }) { control(listOfNotNull(
                    if (index + 1 < st.films.size) button(T("premiere.next"), C.INK, 28, icon = Glyph.PLAY) { show(index + 1) } else button(T(if (st.contest()) "premiere.vote" else "premiere.on"), C.INK, 28, icon = if (st.contest()) Glyph.BALLOT else -1) { session.openVoting() },
                    if (st.films.size > 1) row(*st.films.filter { it.index <= index }.map { x -> button(T("premiere.again.n", x.index + 1), C.VELVET, 18) { show(x.index) } }.toTypedArray(), gap = 8, even = true)
                    else button(T("premiere.again"), C.VELVET, 19, icon = Glyph.REDO) { show(index) })) })
        }
    }
    private fun show(i: Int) { called = true; session.showFilm(i); if (called) changed() }
    private fun control(host: List<View>): View = if (called && session.loading) text(T("premiere.voices"), 18, bold = true).centered()
        else if (session.isHost) column(*host.toTypedArray(), pad = 0, gap = 8)
        else column(waitForHost("premiere.wait"), *(if (step == Step.CREDITS) arrayOf(button(T("premiere.here"), sp = 19, icon = Glyph.REDO) { start() }) else emptyArray()), pad = 0, gap = 8)

    override fun paused() { if (step == Step.TITLE || step == Step.FILM) to(Step.CREDITS) }
    override fun onHide() { quiet(); act.world.curtain(false) }
    override fun backPressed(): Boolean { if (cinema?.full == true) { cinema?.full(false); return true }; return super.backPressed() }
}

/** One finished film again, on this phone only. */
class ReplayScreen(act: com.flapjaw.game.MainActivity, private val reel: Reel) : Screen(act) {
    override val color = C.INK
    override val music get() = false
    private var cinema: Cinema? = null
    private var pcm: ShortArray? = null
    private var ended = false; private var failed = false
    override val show get() = Show(Place.CINEMA, color, if (ended) reel.cast.values.map { Doll(it.color, it.kind, Mood.CHEER) } else cinema?.dolls.orEmpty(), calm = cinema?.calm == true)

    override fun content(): View {
        val sound = pcm
        return if (failed) page(bar(""), text(T("busy.fail"), 18)) else if (sound == null) column(gap(), busy(T("busy.film")), gap())
        else if (ended) page(bar(""), column(credits(reel.clip, reel.film, reel.cast), bow(reel.cast.values), pad = 0), column(saves(listOf(reel))!!, button(T("premiere.again"), C.INK, 24, icon = Glyph.REDO) { play() }, pad = 0, gap = 8))
        else Cinema(this, reel.clip, reel.film, reel.cast) { end() }.also { cinema = it }.view
    }
    private fun play() { cinema?.stop(); ended = false; refresh(); pcm?.let { p -> val c = cinema; c?.play(p, reel.mouths) { if (cinema === c) end() } } }
    private fun end() { val played = cinema != null && act.root.isShown; cinema?.stop(); cinema = null; ended = true; refresh(); if (played) act.world.burst(Burst.APPLAUSE) }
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
    fun follow() { val s = label(); if (s != "${b.text}") b.text = s; if (r.saving >= 0f && r.video == null) b.postDelayed({ if (b.isAttachedToWindow) follow() }, 300) }
    fun start() {
        if (r.saving >= 0f) return
        val sound = try { r.file.readBytes() } catch (e: java.io.IOException) { return toast(T("save.fail")) } // now: the game deletes it when it ends
        r.saving = 0f; follow(); act.world.saving++
        val app = act.applicationContext
        movies.execute {
            val uri = try { com.flapjaw.game.editor.Movie.save(app, r.clip, r.mouths, sound) { r.saving = it } } catch (e: Throwable) { android.util.Log.w("flapjaw", "saving a film", e); null }
            r.video = uri; r.saving = -1f
            act.root.post { act.world.saving--; b.text = label(); if (!act.isFinishing) toast(if (uri != null) T("save.done") else T("save.fail")) }
        }
    }
    b = button(label(), C.LIME, 19, icon = Glyph.SAVE) {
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
fun Screen.saves(films: List<Reel>): View? = if (films.isEmpty()) null else if (films.size == 1) saveButton(films[0]) else button(T("save.many"), C.LIME, 19, icon = Glyph.SAVE) { sheet { close ->
    panel(title(T("save.many"), 30), *films.map { saveButton(it, true) }.toTypedArray(), button(T("app.cancel")) { close() }, gap = 10)
} }

/** Lets anyone pick a film of this game to see again. */
fun GameScreen.reels(only: List<Reel>) = if (only.size == 1) act.go(ReplayScreen(act, only[0])) else sheet { close ->
    panel(title(T("reels.title"), 30), *only.map { r -> button(r.clip.title + "  " + T("reels.round", r.key.substringBefore('-')), C.SKY, 19) { close(); act.go(ReplayScreen(act, r)) } }.toTypedArray(), button(T("app.cancel")) { close() }, gap = 10)
}
