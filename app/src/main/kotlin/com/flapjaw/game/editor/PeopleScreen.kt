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
import com.flapjaw.game.audio.PcmPlayer
import com.flapjaw.game.model.Role
import com.flapjaw.game.ui.*
import java.io.File
import kotlin.concurrent.thread

/** The people found in a new film. Everything here is optional: the film can be played as it is. [other] chooses another part of the video. */
class PeopleScreen(act: MainActivity, id: String, private val other: (() -> Unit)? = null) : Layered(act), Kept {
    override val color = C.SKY
    /** Changes with every save, see [ClipStore]. */
    var id = id; private set
    private val dir get() = File(ClipStore.root(act), id)
    private val edit = Editing(ClipStore.draft(act, id) ?: Draft())
    private var saved: Draft? = edit.now.takeIf { !File(dir, "draft.json").exists() }
    private val player = PcmPlayer(act)
    /** The person being heard. */
    private var on: Pair<View, Int>? = null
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
        val number = panel(row(text(T("own.count"), 18, bold = true).stretch(), sign("−", T("editor.people_less")) { recount(d.roles.size - 1) }.usable(d.roles.size > 1),
            title(T.count(d.roles.size), 30), sign("+", T("editor.people_more")) { recount(d.roles.size + 1) }.usable(d.roles.size < MAX_ROLES), gap = 12), text(T("own.count_note"), 15), gap = 6)
        val name = panel(text(T("editor.title_label"), 17, bold = true), input(T("editor.title_hint"), d.title, TITLE_LEN) { v -> edit.set(edit.now.copy(title = v), "title") }, gap = 6)
        val more = listOfNotNull(other?.let { go -> button(T("own.other"), sp = 18) { go() } }, button(T("own.fix"), sp = 18) { keepThen { act.replace(EditorScreen(act, it)) } })
        val game = act.session
        val foot = if (game != null) button(T("own.use"), C.INK, 28) { keepThen { film ->
                game.setRules(game.state.rules.copy(clipIds = listOf(film))); while (act.top !is LobbyScreen && act.top !is HomeScreen) act.back() } }
            else column(button(T("own.play"), C.INK, 30) { keepThen { OwnVideo.play(act, it) } }, button(T("own.room"), sp = 18) { keepThen { act.go(OpenRoomScreen(act, it)) } }, pad = 0, gap = 8)
        val head = bar(T("own.cast")).also { b -> if (undo != null) (b as android.widget.LinearLayout).addView(undo) }
        return page(head, column(text(T(if (silent) "own.silent" else "own.cast_note"), 17, bold = true), *people.toTypedArray(), number, name, row(*more.toTypedArray(), gap = 8, even = true).snug().sameHeight(), pad = 0, gap = 14), foot).also { pictures(pics) }
    }
    private fun View.usable(yes: Boolean) = apply { isEnabled = yes; alpha = if (yes) 1f else 0.45f }

    private fun card(i: Int, r: Role, pics: ArrayList<Pair<Int, ImageView>>): View {
        val long = r.cues.maxByOrNull { it.endMs - it.startMs }; val at = long?.let { (it.startMs + it.endMs) / 2 } ?: 0
        val pic = still(faces[at], portrait = true); if (at !in faces) pics += at to pic
        val hear = icon(Glyph.PLAY, T("own.listen", r.name)) {}; hear.setOnClickListener { listen(hear, i) }
        val face = FrameLayout(act).apply { addView(pic, FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT, Gravity.CENTER)); addView(hear, FrameLayout.LayoutParams(act.dp(48), act.dp(48), Gravity.BOTTOM or Gravity.END)) }.size(132)
        val same = if (edit.now.roles.size < 2) null else button(T("own.same"), sp = 17) { same(i) }.apply { contentDescription = T("editor.merge_with", r.name) }.snug()
        val name = input(T("editor.name"), r.name, NAME_LEN) { v -> edit.set(edit.now.withRole(i) { it.copy(name = v) }, "name$i") }
        return panel(*listOfNotNull(row(face, column(name, TalkStrip(act, listOf(r.cues), edit.now.lengthMs, listOf(r.color)), pad = 0, gap = 8).stretch(), gap = 10), same).toTypedArray(), fill = r.color, gap = 10)
    }

    /** The moment of each person's longest line: whoever is in the picture then is mostly the one who talks. */
    private fun pictures(want: List<Pair<Int, ImageView>>) {
        if (want.isEmpty()) return
        val film = File(dir, "video.mp4"); val offset = edit.now.offsetMs
        thread(name = "faces") { try { MediaKit.frames(act, Uri.fromFile(film), want.map { it.first + offset }, 320, true) { k, b -> act.runOnUiThread { faces[want[k].first] = b; want[k].second.setImageBitmap(b) } }
        } catch (e: Throwable) { android.util.Log.w("flapjaw", "faces", e) } }
    }

    // ---- listening ----
    private fun hush() { on?.let { (b, i) -> b.foreground = Glyph(Glyph.PLAY, C.INK, act.dp(1).toFloat()); b.contentDescription = T("own.listen", edit.now.roles.getOrNull(i)?.name ?: "") }; on = null; player.stop() }
    private fun listen(b: View, i: Int) {
        val again = on?.first === b; hush(); if (again) return
        on = b to i; b.foreground = Glyph(Glyph.PAUSE, C.INK, act.dp(1).toFloat()); b.contentDescription = T("editor.stop")
        val cues = edit.now.roles[i].cues; val had = mix; val file = File(dir, "mix.pcm")
        Work.run({ val all = had ?: Pcm.read(file); all to Voices.sample(all, cues) }, { on?.first === b }) { r ->
            if (on?.first !== b) return@run
            if (r == null) { hush(); toast(T("editor.no_play")) } else { mix = r.first; player.play(r.second) { if (on?.first === b) hush() } }
        }
    }

    // ---- corrections ----
    private fun change(d: Draft) { hush(); act.hideKeyboard(); edit.set(d); refresh() }
    private fun same(i: Int) { hush()
        sheet(panel(title(T("editor.merge_with", edit.now.roles[i].name), 26), *edit.now.roles.withIndex().filter { it.index != i }.map { (k, r) -> button(r.name, r.color, 20) { closeSheet(); change(edit.now.mergeRoles(i, k)) } }.toTypedArray(),
            button(T("app.cancel"), sp = 19) { closeSheet() }, gap = 10)) }

    private fun recount(n: Int) {
        hush(); act.hideKeyboard(); val d = edit.now; val folder = dir
        task(T("editor.step_who"), { step -> val h = Voices.heard(act, folder) { step(T("editor.step_who"), it) }
            if (h.size == 0) OwnVideo.turns(d.lengthMs, n) else Voices.roles(h, n, d.lengthMs) }) { r, _ -> when {
            r == null -> toast(T("editor.find_failed"))
            r.size == d.roles.size || r.isEmpty() -> toast(T("own.only", people(d.roles.size)))
            else -> change(d.copy(roles = r.map { it.copy(blurb = T("own.blurb")) }))
        } }
    }

    // ---- keeping ----
    /** Fields left empty get their old or a plain name back, so the film can always be played. */
    private fun tidied(): Draft { val d = edit.now; val names = ArrayList<String>()
        for (r in d.roles) names += clean(r.name, NAME_LEN).ifEmpty { Voices.free(names + d.roles.map { it.name }) }
        return d.copy(title = clean(d.title, TITLE_LEN).ifEmpty { ClipStore.get(act, id)?.title ?: T("own.film", 1) }, roles = d.roles.mapIndexed { i, r -> r.copy(name = names[i]) }) }

    private fun keepThen(then: (String) -> Unit) {
        hush(); edit.settle(); val d = tidied(); if (d == saved) return then(id)
        task(T("editor.saving"), { _ -> ClipStore.save(act, id, d, null) }, stoppable = false) { c, _ -> if (c == null) toast(T("editor.not_saved")) else { id = c.id; edit.set(d); saved = d; then(id) } }
    }
    override fun paused() { hush(); if (edit.now.lengthMs > 0 && tidied() != saved) runCatching { ClipStore.keepDraft(act, id, edit.now) } }
    override fun onHide() {
        hush(); mix = null
        // Closed by Android: paused() has kept it, and the page will come back for this id
        if (act.isDestroyed || edit.now.lengthMs == 0 || ClipStore.get(act, id) == null) return
        val d = tidied(); if (d != saved) runCatching { id = ClipStore.save(act, id, d, null).id; saved = d }
    }
}
