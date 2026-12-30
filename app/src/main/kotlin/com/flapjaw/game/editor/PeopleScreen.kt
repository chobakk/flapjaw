package com.flapjaw.game.editor

import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.FrameLayout
import android.widget.ImageView
import com.flapjaw.game.MainActivity
import com.flapjaw.game.T
import com.flapjaw.game.audio.Mixer
import com.flapjaw.game.audio.PcmPlayer
import com.flapjaw.game.audio.msToSamples
import com.flapjaw.game.model.Role
import com.flapjaw.game.stage.*
import com.flapjaw.game.ui.*
import java.io.File
import kotlin.concurrent.thread

/** The people found in a new film. Everything here is optional: the film can be played as it is. [other] chooses another part of the video. */
class PeopleScreen(act: MainActivity, id: String, private val other: (() -> Unit)? = null) : Layered(act), Kept {
    override val color = C.SKY
    /** Whose voice is being heard, and how it moves the mouth. */
    private var who = -1; private var mouth = FloatArray(0)
    /** The faces are still being read from the film. */
    private var looking = false
    private val front get() = act.world.view != null && tall && !wordy
    /** The film's people stand in front of the page as puppets, and speak when they are listened to. */
    override val show get() = if (!front || edit.now.lengthMs == 0) Show(Place.DRESSING, color, calm = true)
        else Show(Place.DRESSING, color, edit.now.roles.mapIndexed { i, r -> Doll(r.color, maxOf(0, C.PLAYERS.indexOf(r.color))) { if (who == i) mouth.at(player.positionMs) else 0f } }, calm = atWork || looking)
    /** Changes with every save, see [ClipStore]. */
    var id = id; private set
    private val dir get() = File(ClipStore.root(act), id)
    private val edit = Editing(ClipStore.draft(act, id) ?: Draft())
    private var saved: Draft? = edit.now.takeIf { !File(dir, "draft.json").exists() }
    private val player = PcmPlayer(act)
    /** The button whose sound is playing, and what turns it back. */
    private var on: View? = null; private var off = {}
    private var mix: ShortArray? = null
    /** By the time in the film. */
    private val faces = HashMap<Int, Bitmap>()

    override fun keep(b: Bundle) = b.putString("film", id)

    override fun page(): View {
        val d = edit.now; if (d.lengthMs == 0) return column(bar(T("own.cast")), text(T("editor.gone")))
        val pics = ArrayList<Pair<Int, ImageView>>()
        val undo = if (edit.canUndo) icon(Glyph.UNDO, T("editor.undo")) { hush(); edit.undo(); refresh() } else null
        val silent = d.roles.map { it.cues } == OwnVideo.turns(d.lengthMs, d.roles.size).map { it.cues }
        val people = d.roles.mapIndexed { i, r -> card(i, r, pics) }
        val number = panel(row(text(T("own.count"), 18, bold = true).stretch(), icon(Glyph.MINUS, T("editor.people_less")) { recount(d.roles.size - 1) }.usable(d.roles.size > 1),
            title(T.count(d.roles.size), 30), icon(Glyph.PLUS, T("editor.people_more")) { recount(d.roles.size + 1) }.usable(d.roles.size < MAX_ROLES), gap = 12), text(T("own.count_note"), 15), gap = 6)
        val name = panel(text(T("editor.title_label"), 17, bold = true), input(T("editor.title_hint"), d.title, TITLE_LEN) { v -> edit.set(edit.now.copy(title = v), "title") }, gap = 6)
        val hear = button(T("own.hear"), sp = 18) {}; hear.setOnClickListener { listen(hear, { hear.text = T("editor.stop") }, { hear.text = T("own.hear") }) { mix -> under(mix) } }
        // Without a refresh, which would jump to the top
        val old = panel(toggle(T("own.hush"), T("own.hush_note"), d.hush) { hush(); edit.set(edit.now.copy(hush = it)) }, hear, gap = 8)
        val more = listOfNotNull(other?.let { go -> button(T("own.other"), sp = 18) { if (tidied() == saved) go() else keepThen(true) { go() } } }, button(T("own.fix"), sp = 18) { keepThen { act.replace(EditorScreen(act, it)) } })
        val game = act.session
        val foot = if (game != null) button(T("own.use"), C.INK, 28, icon = Glyph.PLAY) { keepThen { film ->
                game.setRules(game.state.rules.copy(rounds = 1, clipIds = listOf(film))); while (act.top !is LobbyScreen && act.top !is HomeScreen) act.back() } }
            else column(button(T("own.play"), C.INK, 30, icon = Glyph.MIC) { keepThen { OwnVideo.play(act, it) } }, button(T("own.room"), sp = 18, icon = Glyph.DOOR) { keepThen { act.go(OpenRoomScreen(act, it)) } }, pad = 0, gap = 8)
        val head = bar(T("own.cast")).also { b -> if (undo != null) (b as android.widget.LinearLayout).addView(undo) }
        return page(if (front) column(head, onStage { View(act) }.size(h = 170), pad = 0, gap = 0) else head, column(text(T(if (silent) "own.silent" else "own.cast_note"), 17, bold = true), *people.toTypedArray(), number, old, name, row(*more.toTypedArray(), gap = 8, even = true).snug().sameHeight(), pad = 0, gap = 14), foot).also { pictures(pics) }
    }
    private fun View.usable(yes: Boolean) = apply { isEnabled = yes; alpha = if (yes) 1f else 0.45f }

    private fun card(i: Int, r: Role, pics: ArrayList<Pair<Int, ImageView>>): View {
        val long = r.cues.maxByOrNull { it.endMs - it.startMs }; val at = long?.let { (it.startMs + it.endMs) / 2 } ?: 0
        val pic = still(faces[at], portrait = true).framed(r.color); if (at !in faces) pics += at to pic
        val hear = icon(Glyph.PLAY, T("own.listen", r.name)) {}; fun mark(kind: Int, s: String) { hear.foreground = Glyph(kind, C.INK, act.dp(1).toFloat()); hear.contentDescription = s }
        hear.setOnClickListener { listen(hear, { mark(Glyph.PAUSE, T("editor.stop")) }, { mark(Glyph.PLAY, T("own.listen", edit.now.roles.getOrNull(i)?.name ?: "")) }, i) { Voices.sample(it, edit.now.roles[i].cues) } }
        val face = FrameLayout(act).apply { addView(pic, FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT, Gravity.CENTER)); addView(hear, FrameLayout.LayoutParams(act.dp(52), act.dp(52), Gravity.CENTER)) }.size(if (wordy) 110 else 148)
        val same = if (edit.now.roles.size < 2) null else button(T("own.same"), C.VELVET, 15) { same(i) }.apply { contentDescription = T("editor.merge_with", r.name); minHeight = act.dp(48); minimumHeight = act.dp(48); setPadding(act.dp(10), act.dp(4), act.dp(12), act.dp(8)); sign(Glyph.LINK, 18); compoundDrawablePadding = act.dp(6); layoutParams = android.widget.LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { gravity = Gravity.END } }
        val name = input(T("editor.name"), r.name, NAME_LEN) { v -> edit.set(edit.now.withRole(i) { it.copy(name = v) }, "name$i") }
        return owned(panel(row(face, column(name, TalkStrip(act, listOf(r.cues), edit.now.lengthMs, listOf(r.color)), same, pad = 0, gap = 8).stretch(), gap = 12)).apply { setPadding(act.dp(14), act.dp(12), act.dp(14), act.dp(16)) }, r.color)
    }

    /** The moment of each person's longest line: whoever is in the picture then is mostly the one who talks. */
    private fun pictures(want: List<Pair<Int, ImageView>>) {
        if (want.isEmpty()) return
        val film = File(dir, "video.mp4"); val offset = edit.now.offsetMs; looking = true
        thread(name = "faces") { try { MediaKit.frames(act, Uri.fromFile(film), want.map { it.first + offset }, 320, true) { k, b -> act.runOnUiThread { faces[want[k].first] = b; want[k].second.setImageBitmap(b) } }
        } catch (e: Throwable) { android.util.Log.w("flapjaw", "faces", e) }; act.runOnUiThread { looking = false; cue() } }
    }

    // ---- listening ----
    private fun hush() { val was = on; on = null; who = -1; player.stop(); if (was != null) off() }
    /** Plays what [part] makes of the film's own sound, or stops it. [i]: the one who is heard. */
    private fun listen(b: View, start: () -> Unit, stop: () -> Unit, i: Int = -1, part: (ShortArray) -> ShortArray) {
        val again = on === b; hush(); if (again) return
        on = b; off = stop; start(); val had = mix; val file = File(dir, "mix.pcm")
        Work.run({ val all = had ?: Pcm.read(file); val it = part(all); Triple(all, it, Mixer.mouth(it)) }, { on === b }) { r ->
            if (on !== b) return@run
            if (r == null) { hush(); toast(T("editor.no_play")) } else { mix = r.first; who = i; mouth = r.third; player.play(r.second) { if (on === b) hush() } }
        }
    }
    /** The first ten seconds with lines as they will sound under the players' voices. */
    private fun under(mix: ShortArray): ShortArray { val d = edit.now; val a = (d.roles.flatMap { it.cues }.minOf { it.startMs } - 500).coerceAtLeast(0)
        return Pcm.bed(mix, Pcm.read(File(dir, "voice.pcm")), d).let { it.copyOfRange(msToSamples(a), minOf(it.size, msToSamples(a + 10_000))) } }

    // ---- corrections ----
    private fun change(d: Draft) { hush(); act.hideKeyboard(); edit.set(d); refresh() }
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

    /** Goes on once everything is saved; [anyway] also when that fails, with the changes kept as a draft. */
    private fun keepThen(anyway: Boolean = false, then: (String) -> Unit) {
        hush(); edit.settle(); val d = tidied(); if (d == saved) { ClipStore.setTry(act, id, false); return then(id) }
        task(T("editor.saving"), { _ -> OwnVideo.save(act, id, d) }, stoppable = false) { c, _ -> if (c != null) { id = c.id; edit.set(d); saved = d; then(id) } else { toast(T("editor.not_saved")); if (anyway) then(id) } }
    }
    override fun backPressed(): Boolean {
        if (super.backPressed()) return true
        if (edit.now.lengthMs == 0 || tidied() == saved) return false
        keepThen(true) { act.back() }; return true
    }
    private fun draft(): Draft? { hush(); if (edit.now.lengthMs == 0 || tidied() == saved) return null; ClipStore.setTry(act, id, false); return edit.now }
    override fun paused() { draft()?.let { runCatching { ClipStore.keepDraft(act, id, it, sure = false) } } }
    /** Mostly saved by now; not when another app's film or video pushes this page away. */
    override fun onHide() { mix = null; val d = draft() ?: return; val was = id; if (!act.isDestroyed) thread(name = "draft") { runCatching { ClipStore.keepDraft(act.applicationContext, was, d) } } }
}
