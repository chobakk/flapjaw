package com.flapjaw.game.editor

import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import com.flapjaw.game.MainActivity
import com.flapjaw.game.T
import com.flapjaw.game.audio.PcmPlayer
import com.flapjaw.game.audio.msToSamples
import com.flapjaw.game.model.Role
import com.flapjaw.game.stage.*
import com.flapjaw.game.ui.*
import java.io.File
import kotlin.concurrent.thread

/** A film of the player's own: who speaks when, on the [Timeline], and what the people are called. Everything here is optional: the film can be played as it is. [other] chooses another part of the video. */
class PeopleScreen(act: MainActivity, id: String, private val other: (() -> Unit)? = null) : Layered(act), Kept {
    override val color = C.SKY
    override val show get() = Show(Place.DRESSING, color, calm = true)
    /** Changes with every save, see [ClipStore]. */
    var id = ClipStore.open(id); private set
    private val dir get() = File(ClipStore.root(act), this.id)
    private val edit = Editing(ClipStore.draft(act, this.id) ?: Draft())
    private var saved: Draft? = edit.now.takeIf { !ClipStore.edited(act, this.id) }
    private val sound = FilmSound(this, { dir }, ::clip)
    private val line = Timeline(this, edit, sound, ::clip, ::quiet) { redraw() }
    private val player = PcmPlayer(act)
    /** The button whose sound is playing, and what turns it back. */
    private var on: View? = null; private var off = {}
    /** By the time in the film. */
    private val faces = HashMap<Int, Bitmap>()
    private val keeper = Runnable { keepDraft() }

    init { edit.onChange = { line.sync(); act.root.removeCallbacks(keeper); act.root.postDelayed(keeper, KEEP_MS) } }

    private fun clip() = ClipJson.clip(id, dir, edit.now)
    override fun keep(b: Bundle) = b.putString("film", id)

    override fun page(): View {
        val d = edit.now; if (d.lengthMs == 0) return column(bar(T("own.cast")), text(T("editor.gone")))
        val pics = ArrayList<Pair<Int, ImageView>>()
        val (film, buttons, now, tracks) = line.pieces(withUndo = true)
        val silent = d.roles.isNotEmpty() && d.roles.map { it.cues } == OwnVideo.turns(d.lengthMs, d.roles.size).map { it.cues }
        val people = d.roles.mapIndexed { i, r -> card(i, r, pics) }
        val number = panel(row(text(T("own.count"), 18, bold = true).stretch(), icon(Glyph.MINUS, T("editor.people_less")) { recount(d.roles.size - 1) }.usable(d.roles.size > 1),
            title(T.count(d.roles.size), 30), icon(Glyph.PLUS, T("editor.people_more")) { recount(d.roles.size + 1) }.usable(d.roles.size < MAX_ROLES), gap = 12), text(T("own.count_note"), 15), gap = 6)
        val name = panel(text(T("editor.title_label"), 17, bold = true), input(T("editor.title_hint"), d.title, TITLE_LEN) { v -> edit.set(edit.now.copy(title = v), "title") }, gap = 6)
        val hear = button(T("own.hear"), sp = 18) {}; hear.setOnClickListener { listen(hear, { hear.text = T("editor.stop") }, { hear.text = T("own.hear") }) { mix -> under(mix) } }
        val old = panel(toggle(T("own.hush"), T("own.hush_note"), d.hush) { hush(); edit.set(edit.now.copy(hush = it)) }, hear, gap = 8)
        val game = act.session; fun lobby() { while (act.top !is LobbyScreen && act.top !is HomeScreen) act.back() }
        val room = if (game != null) null else button(T("own.room"), sp = 17) { keepThen { act.go(OpenRoomScreen(act, it)) } }
        val more = listOfNotNull(room.takeIf { !tall }, other?.let { go -> button(T("own.other"), sp = 17) { keepThen(true) { go() } } }, button(T("own.fix"), sp = 17) { keepThen(true) { act.replace(EditorScreen(act, it)) } })
        val done = button(T("own.done"), C.LIME, if (tall) 19 else 17) { keepThen(true) { film -> if (game != null) { lobby(); act.top?.toast(T("own.kept")) } else { act.home(); act.go(ClipsScreen(act, own = true, kept = film)) } } }
        val play = if (game != null) button(T("own.use"), C.INK, if (tall) 28 else 18) { keepThen { film -> game.setRules(game.state.rules.copy(rounds = 1, clipIds = listOf(film))); lobby() } }
            else button(T("own.play"), C.INK, if (tall) 30 else 21, icon = if (tall) Glyph.MIC else -1) { keepThen { OwnVideo.play(act, it) } }
        val foot = if (tall) column(play, row(done, room, gap = 8, even = true).snug().sameHeight(), pad = 0, gap = 8) else row(done, play, gap = 8, even = true).snug().sameHeight()
        val note = text(T(if (silent) "own.silent" else "own.cast_note"), 16, bold = true)
        // The tracks need the width more than the page needs its margin
        val wide = column(film.size(h = if (tall) 196 else 120), buttons, now, tracks, line.addPerson(), pad = 0, gap = 10).also { it.layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { marginStart = -act.dp(8); marginEnd = -act.dp(8) } }
        return page(bar(T("own.cast")), column(note.takeIf { tall }, wide, note.takeIf { !tall }, *people.toTypedArray(), number, name, old,
            column(*more.chunked(2).map { row(*it.toTypedArray(), gap = 8, even = true).snug().sameHeight() }.toTypedArray(), pad = 0, gap = 8), pad = 0, gap = 14), foot).also { pictures(pics) }
    }
    /** A new page at the same place. */
    private fun redraw() {
        fun scroller(v: View = act.root): ScrollView? = v as? ScrollView ?: (v as? ViewGroup)?.let { g -> (0 until g.childCount).firstNotNullOfOrNull { scroller(g.getChildAt(it)) } }
        val y = scroller()?.scrollY ?: 0; refresh(); scroller()?.let { s -> s.post { s.scrollTo(0, y) } }
    }
    private fun View.usable(yes: Boolean) = apply { isEnabled = yes; alpha = if (yes) 1f else 0.45f }

    private fun card(i: Int, r: Role, pics: ArrayList<Pair<Int, ImageView>>): View {
        val long = r.cues.maxByOrNull { it.endMs - it.startMs }; val at = long?.let { (it.startMs + it.endMs) / 2 } ?: 0
        val pic = still(faces[at], portrait = true).framed(r.color); if (at !in faces) pics += at to pic
        val hear = icon(Glyph.PLAY, T("own.listen", r.name)) {}; fun mark(kind: Int, s: String) { hear.foreground = Glyph(kind, C.INK, act.dp(1).toFloat()); hear.contentDescription = s }
        hear.setOnClickListener { if (edit.now.roles[i].cues.isEmpty()) toast(T("editor.need_lines", edit.now.roles[i].name))
            else listen(hear, { mark(Glyph.PAUSE, T("editor.stop")) }, { mark(Glyph.PLAY, T("own.listen", edit.now.roles.getOrNull(i)?.name ?: "")) }) { Voices.sample(it, edit.now.roles[i].cues) } }
        val face = FrameLayout(act).apply { addView(pic, FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT, Gravity.CENTER)); addView(hear, FrameLayout.LayoutParams(act.dp(52), act.dp(52), Gravity.CENTER)) }.size(if (wordy) 110 else 140)
        val more = if (edit.now.roles.size < 2) null else row(
            button(T("own.same"), C.VELVET, 14) { same(i) }.apply { contentDescription = T("editor.merge_with", r.name); minHeight = act.dp(50); minimumHeight = act.dp(50); setPadding(act.dp(6), act.dp(4), act.dp(6), act.dp(8)) }.stretch(),
            square(Glyph.BIN, T("own.person_away", r.name), C.VELVET) { change(edit.now.copy(roles = edit.now.roles.filterIndexed { k, _ -> k != i })); toast(T("own.person_gone", r.name)) }, gap = 6)
        val name = input(T("editor.name"), r.name, NAME_LEN) { v -> edit.set(edit.now.withRole(i) { it.copy(name = v) }, "name$i") }
        return owned(panel(row(face, column(name, more, pad = 0, gap = 10).stretch(), gap = 12)).apply { setPadding(act.dp(14), act.dp(12), act.dp(14), act.dp(16)) }, r.color)
    }

    /** The moment of each person's longest line: whoever is in the picture then is mostly the one who talks. */
    private fun pictures(want: List<Pair<Int, ImageView>>) {
        if (want.isEmpty()) return
        val film = File(dir, "video.mp4"); val offset = edit.now.offsetMs
        thread(name = "faces") { try { MediaKit.frames(act, Uri.fromFile(film), want.map { it.first + offset }, 320, true) { k, b -> act.runOnUiThread { faces[want[k].first] = b; want[k].second.setImageBitmap(b) } }
        } catch (e: Throwable) { android.util.Log.w("flapjaw", "faces", e) } }
    }

    // ---- listening ----
    private fun hush() { line.stop(); quiet() }
    private fun quiet() { val was = on; on = null; player.stop(); if (was != null) off() }
    /** Plays what [part] makes of the film's own sound, or stops it. */
    private fun listen(b: View, start: () -> Unit, stop: () -> Unit, part: (ShortArray) -> ShortArray) {
        val again = on === b; hush(); if (again) return
        on = b; off = stop; start()
        sound.then { mix -> Work.run({ part(mix) }, { on === b }) { r -> if (on === b) { if (r == null) { hush(); toast(T("editor.no_play")) } else player.play(r) { if (on === b) hush() } } } }
    }
    /** The first ten seconds with lines as they will sound under the players' voices. */
    private fun under(mix: ShortArray): ShortArray { val d = edit.now; val a = ((d.roles.flatMap { it.cues }.minOfOrNull { it.startMs } ?: 0) - 500).coerceAtLeast(0)
        return Pcm.bed(mix, Pcm.read(File(dir, "voice.pcm")), d).let { it.copyOfRange(msToSamples(a), minOf(it.size, msToSamples(a + 10_000))) } }

    // ---- corrections ----
    private fun change(d: Draft) { hush(); act.hideKeyboard(); edit.set(d); redraw() }
    private fun same(i: Int) { hush()
        sheet(panel(title(T("editor.merge_with", edit.now.roles[i].name), 26), *edit.now.roles.withIndex().filter { it.index != i }.map { (k, r) -> button(r.name, r.color, 20) { closeSheet(); change(edit.now.mergeRoles(i, k)) } }.toTypedArray(),
            button(T("app.cancel"), sp = 19) { closeSheet() }, gap = 10)) }

    private fun recount(n: Int) {
        hush(); act.hideKeyboard(); val d = tidied(); val folder = dir
        task(T("editor.step_who"), { step -> val h = Voices.heard(act, folder) { step(T("editor.step_who"), it) }
            if (h.size == 0) OwnVideo.turns(d.lengthMs, n) else Voices.roles(h, n, d.lengthMs) }) { r, _ -> when {
            r == null -> toast(T("editor.find_failed"))
            r.size == d.roles.size || r.isEmpty() -> toast(T("own.only", people(d.roles.size)))
            else -> change(d.copy(roles = r.map { it.copy(blurb = T("own.blurb")) }.namedLike(d.roles)))
        } }
    }

    // ---- keeping ----
    /** Fields left empty get their old or a plain name back, so the film can always be played. */
    private fun tidied(): Draft { val d = edit.now; val names = ArrayList<String>()
        for (r in d.roles) names += clean(r.name, NAME_LEN).ifEmpty { Voices.free(names + d.roles.map { it.name }) }
        return d.copy(title = clean(d.title, TITLE_LEN).ifEmpty { ClipStore.get(act, id)?.title ?: T("own.film", 1) }, roles = d.roles.mapIndexed { i, r -> r.copy(name = names[i]) }) }

    /** Goes on once everything is saved. [anyway]: also when that fails or somebody has no window yet, with the changes kept as a draft. */
    private fun keepThen(anyway: Boolean = false, then: (String) -> Unit) {
        hush(); act.hideKeyboard(); edit.settle(); val d = tidied(); val kept = keepDraft(); if (d == saved) return then(id)
        val why = if (d.roles.isEmpty()) T("editor.need_voice") else d.roles.firstOrNull { it.cues.isEmpty() }?.let { T("editor.need_lines", it.name) }
        if (why != null) return if (anyway) leave(kept) { then(id) } else toast(why)
        task(T("editor.saving"), { _ -> OwnVideo.save(act, id, d) }, stoppable = false) { c, _ -> if (c != null) { id = c.id; saved = d; edit.set(d); OwnVideo.follow(act); then(id) } else { toast(T("editor.not_saved")); if (anyway) leave(kept) { then(id) } } }
    }
    override fun backPressed(): Boolean {
        if (super.backPressed()) return true
        if (edit.now.lengthMs == 0) return false
        keepThen(true) { act.back(); act.top?.toast(T("own.kept")) }; return true
    }
    /** What isn't saved yet goes to the disk at once, and a change that was undone goes from there. False when the phone has no room even for that. */
    private fun keepDraft(): Boolean { act.root.removeCallbacks(keeper); return edit.now.lengthMs == 0 ||
        runCatching { if (tidied() == saved) ClipStore.dropDraft(act, id) else ClipStore.keepDraft(act, id, edit.now, sure = false) }.isSuccess }
    override fun paused() { hush(); keepDraft() }
    override fun onHide() { hush(); keepDraft(); sound.free() }
    /** Mostly saved by now; not when another app's film or video pushed this page away. */
    override fun closed() { super.closed(); val was = id; ClipStore.close(was); val app = act.applicationContext; if (!act.isDestroyed && ClipStore.edited(app, was)) thread(name = "draft") { runCatching { OwnVideo.settle(app, was) } } }
}
