package com.flapjaw.game.editor

import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.*
import com.flapjaw.game.MainActivity
import com.flapjaw.game.T
import com.flapjaw.game.model.Clip
import com.flapjaw.game.model.Role
import com.flapjaw.game.stage.*
import com.flapjaw.game.ui.*
import java.io.File

/** Who talks when, what they are called, the story and the sound of a player-made clip. */
class EditorScreen(act: MainActivity, film: String) : Layered(act) {
    private val id = ClipStore.open(film)
    override val color = C.PINK
    override val show get() = Show(Place.STUDIO, color, calm = true)
    private val dir = File(ClipStore.root(act), id)
    private val edit = Editing(ClipStore.draft(act, id) ?: Draft())
    private val sound = FilmSound(this, { dir }, ::clip)
    private val hasSound = sound.own
    private var tab = 0
    private var reel: Reel? = null
    private val line = Timeline(this, edit, sound, ::clip) { refresh() }
    private var undo: Button? = null
    private var saved = false
    private val tools = VoiceTools(this, dir, edit, sound::then) { set(it); refresh() }
    private val keeper = Runnable { keep() }

    init { edit.onChange = { undo?.isEnabled = edit.canUndo; act.root.removeCallbacks(keeper); act.root.postDelayed(keeper, KEEP_MS) } }

    private fun clip() = ClipJson.clip(id, dir, edit.now)
    private fun set(d: Draft, key: String? = null) = edit.set(d, key)
    private fun hush() { reel?.stop(); line.stop(); tools.stop() }

    override fun page(): View {
        if (edit.now.lengthMs == 0) return column(bar(T("editor.clips")), text(T("editor.gone")))
        val u = icon(Glyph.UNDO, T("editor.undo")) { hush(); edit.undo(); refresh() }
        u.isEnabled = edit.canUndo; undo = u
        val top = row(back(), title(T("editor.edit_clip"), 22).stretch(), u, button(T("editor.save"), C.INK, 20) { save { act.replace(if (act.session != null) PeopleScreen(act, it) else ClipScreen(act, it)); act.top?.toast(T("editor.saved")) } }, gap = 8)
        val tabs = choice(listOf("editor.lines", "editor.voices", "editor.story", "editor.sound").map { T(it) }, tab) { hush(); edit.settle(); tab = it; refresh() }.snug()
        val page = column(top, tabs, gap = 10, pad = 16)
        fun add(v: View, gap: Int = 10) = page.addView(v, (v.layoutParams as? LinearLayout.LayoutParams ?: LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT)).apply { topMargin = act.dp(gap) })
        when (tab) { 0 -> lines(::add); 1 -> add(scroll(voices()).fill()); 2 -> add(scroll(story()).fill()); else -> soundTab(::add) }
        // Large text or many people on a small phone leave no room for the picture; then the page moves instead
        val big = act.resources.configuration.run { screenHeightDp / fontScale < 400 } || tab == 0 && !tall && edit.now.roles.size > 3
        return if (big && (tab == 0 || tab == 3)) scroll(page) else page
    }

    // ---- lines ----
    private fun lines(add: (View, Int) -> Unit) {
        val (film, buttons, now, tracks) = line.pieces(withUndo = false)
        val room = ((act.resources.configuration.screenHeightDp - 440) * 0.6f).toInt().coerceAtLeast(140)
        add(film.fill(), 10); add(buttons, 10); add(now, 8)
        tracks.measure(View.MeasureSpec.makeMeasureSpec(1000, View.MeasureSpec.EXACTLY), 0)
        add(ScrollView(act).trimmed(up = true).apply { isVerticalScrollBarEnabled = false; addView(tracks) }.size(h = minOf((tracks.measuredHeight / act.resources.displayMetrics.density).toInt() + 1, room)), 10)
    }

    // ---- voices ----
    private fun voices(): View {
        val list = column(text(T("editor.voices_note"), 16), gap = 0, pad = 0)
        if (hasSound) list.addView(tools.finder(), LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = act.dp(12) })
        edit.now.roles.forEachIndexed { i, r ->
            list.addView(owned(panel(
                row(input(T("editor.name"), r.name, NAME_LEN) { v -> set(edit.now.withRole(i) { it.copy(name = v) }, "name$i") }.stretch(),
                    button(T("editor.colour"), sp = 17) { set(edit.now.withRole(i) { it.copy(color = nextColor(it.color)) }); refresh() }.snug(), gap = 8),
                input(T("editor.blurb"), r.blurb, BLURB_LEN) { v -> set(edit.now.withRole(i) { it.copy(blurb = v) }, "blurb$i") },
                row(text(T("editor.line_count", r.cues.size), 16).stretch(), button(T("editor.remove_voice"), sp = 17) {
                    set(edit.now.copy(roles = edit.now.roles.filterIndexed { k, _ -> k != i })); refresh()
                }.snug(), gap = 8), tools.row(i, hasSound)), r.color), LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = act.dp(12) })
        }
        if (edit.now.roles.size < MAX_ROLES) list.addView(button(T("editor.add_voice"), sp = 20) {
            val used = edit.now.roles.map { it.name }; val n = (1..MAX_ROLES).first { T("editor.voice_n", it) !in used }
            set(edit.now.copy(roles = edit.now.roles + Role(T("editor.voice_n", n), "", nextColor(0), emptyList()))); refresh()
        }, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = act.dp(12); bottomMargin = act.dp(24) })
        return list
    }
    /** The next colour after [now] nobody has yet. */
    private fun nextColor(now: Int): Int {
        val used = edit.now.roles.map { it.color }; val at = C.PLAYERS.indexOf(now)
        return (1..C.PLAYERS.size).map { C.PLAYERS[(at + it) % C.PLAYERS.size] }.firstOrNull { it !in used } ?: now
    }

    // ---- story ----
    private fun story(): View = column(
        text(T("editor.title_label"), 17, bold = true), input(T("editor.title_hint"), edit.now.title, TITLE_LEN) { set(edit.now.copy(title = it), "title") },
        text(T("editor.premise_label"), 17, bold = true),
        input(T("editor.premise_hint"), edit.now.premise, PREMISE_LEN) { set(edit.now.copy(premise = it), "premise") }.apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES or InputType.TYPE_TEXT_FLAG_MULTI_LINE; maxLines = 6; minLines = 3; gravity = Gravity.TOP or Gravity.START; typeface = Fonts.body(act)
        }, gap = 10, pad = 0)

    // ---- sound ----
    private fun soundTab(add: (View, Int) -> Unit) {
        val hear = button(T("editor.hear"), sp = 18) {}; val whole = button(T("editor.preview"), sp = 18) {}
        var trying = false
        val s = StageView(act).apply { load(clip()); framed() }; add(FrameLayout(act).apply { addView(s, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT, Gravity.CENTER)) }.fill(), 10)
        val r = Reel(s, {}, { s.still(0); hear.text = T("editor.hear"); whole.text = T("editor.preview") }).also { reel = it }
        fun start(preview: Boolean) {
            val was = trying; val on = r.playing; r.stop(); if (on && was == preview) return
            trying = preview
            sound.then { mix ->
                val d = edit.now; val c = clip()
                task(T("editor.mixing"), { _ -> (if (hasSound) Pcm.bed(mix, Pcm.read(File(dir, "voice.pcm")), d) else mix).let { if (preview) trial(it, c) else it } }) { pcm, _ ->
                    if (pcm == null) toast(T("editor.no_play")) else { (if (preview) whole else hear).text = T("editor.stop"); r.play(pcm, 0) }
                }
            }
        }
        hear.setOnClickListener { start(false) }; whole.setOnClickListener { start(true) }
        add(row(hear, whole, gap = 8, even = true).snug(), 10)
        val box = if (!hasSound) column(text(T("editor.sound_fixed")), gap = 8, pad = 0) else column(
            text(T("editor.strength"), 18, bold = true),
            Slider(act, edit.now.strength, T("editor.strength")) { reel?.stop(); set(edit.now.copy(strength = it), "strength") },
            text(T("editor.strength_note"), 15),
            text(T("editor.hush"), 18, bold = true),
            choice(listOf(T("editor.hush_off"), T("editor.hush_on")), if (edit.now.hush) 1 else 0) { set(edit.now.copy(hush = it == 1)); reel?.stop(); refresh() }.snug(),
            text(T("editor.hush_note"), 15), gap = 6, pad = 0)
        add(scroll(box).size(h = if (hasSound) minOf(310, ((act.resources.configuration.screenHeightDp - 270) * 0.65f).toInt()) else WRAP_CONTENT), 12)
    }

    // ---- keeping and saving ----
    private fun tidied() = edit.now.let { e -> e.copy(title = clean(e.title, TITLE_LEN), premise = clean(e.premise, PREMISE_LEN), roles = e.roles.map { r -> r.copy(name = clean(r.name, NAME_LEN), blurb = clean(r.blurb, BLURB_LEN), cues = tidy(r.cues, e.lengthMs)) }) }
    private fun save(failed: () -> Unit = {}, then: (String) -> Unit) {
        hush(); edit.settle(); val d = tidied()
        val (go, why) = when {
            d.roles.isEmpty() -> 1 to "editor.need_voice"
            d.roles.any { it.name.isEmpty() } -> 1 to "editor.need_name"
            d.roles.any { it.cues.isEmpty() } -> 0 to "editor.need_lines"
            d.title.isEmpty() -> 2 to "editor.need_title"
            else -> -1 to ""
        }
        if (go >= 0) { tab = go; refresh(); toast(if (go == 0) T(why, d.roles.first { it.cues.isEmpty() }.name) else T(why)); return }
        task(T("editor.saving"), { _ -> OwnVideo.save(act, id, d) }, stoppable = false) { c, _ -> if (c == null) { toast(T("editor.not_saved")); failed() } else { saved = true; OwnVideo.follow(act); then(c.id) } }
    }
    /** What can be played is saved; the rest waits as a draft. */
    override fun backPressed(): Boolean {
        if (super.backPressed()) return true
        if (saved || edit.now.lengthMs == 0) return false
        val kept = keep(); fun out() = leave(kept) { saved = true; act.back() }
        if (kept && !ClipStore.edited(act, id)) return false
        if (ClipJson.playable(tidied())) save(::out) { act.back() } else out(); return true
    }
    /** False when the phone has no room even for that. */
    private fun keep(): Boolean { act.root.removeCallbacks(keeper); return saved || edit.now.lengthMs == 0 || runCatching { if (edit.now == ClipStore.saved(act, id)) ClipStore.dropDraft(act, id) else ClipStore.keepDraft(act, id, edit.now, sure = false) }.isSuccess }
    override fun paused() { hush(); keep() }
    override fun onHide() { hush(); keep(); sound.free() }
    override fun closed() { super.closed(); ClipStore.close(id) }
}
