package com.flapjaw.game.editor

import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.*
import com.flapjaw.game.MainActivity
import com.flapjaw.game.T
import com.flapjaw.game.audio.Bed
import com.flapjaw.game.audio.samplesToMs
import com.flapjaw.game.model.Clip
import com.flapjaw.game.model.Role
import com.flapjaw.game.ui.*
import java.io.File
import kotlin.concurrent.thread

/** Who talks when, what they are called, the story and the sound of a player-made clip. */
class EditorScreen(act: MainActivity, private val id: String) : Layered(act) {
    override val color = C.PINK
    private val dir = File(ClipStore.root(act), id)
    private val edit = Editing(ClipStore.draft(act, id) ?: Draft())
    /** The film's own sound and the voices found in it. Clips from other players come without. */
    private class Sound(val mix: ShortArray, val voice: ShortArray)
    private var sound: Sound? = null
    private var peaks: FloatArray? = null
    private val hasSound = File(dir, "mix.pcm").exists()
    private var tab = 0
    private var stage: StageView? = null
    private var reel: Reel? = null
    private var tracks: Tracks? = null
    private var undo: Button? = null
    private var head = 0
    private var role = 0
    private var pick: Pick? = null
    private var saved = false
    private val tools = VoiceTools(this, dir, edit, { then -> soundThen { then(it.mix) } }) { set(it); pick = null; role = 0; refresh() }

    init { if (hasSound) loadSound() }

    private fun loadSound() = thread(name = "clip sound") {
        val s = try { Sound(Pcm.read(File(dir, "mix.pcm")), Pcm.read(File(dir, "voice.pcm"))) } catch (e: Throwable) { android.util.Log.w("flapjaw", "sound", e); return@thread }
        // Loud parts of the voices, 50 a second
        val p = FloatArray(samplesToMs(s.voice.size) / 20 + 1); s.voice.forEachIndexed { i, v -> val k = i / 960; val a = kotlin.math.abs(v.toInt()) / 32768f; if (k < p.size && a > p[k]) p[k] = a }
        act.runOnUiThread { sound = s; peaks = p; tracks?.apply { this.peaks = p; invalidate() } }
    }

    private fun clip() = ClipJson.clip(id, dir, edit.now)
    private fun set(d: Draft, key: String? = null) { edit.set(d, key); undo?.isEnabled = true; undo?.alpha = 1f }

    override fun page(): View {
        if (edit.now.lengthMs == 0) return column(bar(T("editor.clips")), text(T("editor.gone")))
        val u = icon(Glyph.UNDO, T("editor.undo")) { edit.undo(); reel?.stop(); pick = null; role = role.coerceIn(0, maxOf(0, edit.now.roles.size - 1)); refresh() }
        u.isEnabled = edit.canUndo; u.alpha = if (edit.canUndo) 1f else 0.45f; undo = u
        val back = button(if (T.rtl) "→" else "←") { act.onBackPressed() }.apply { contentDescription = T("app.back") }.size(56, 56)
        val top = row(back, title(T("editor.edit_clip"), 22).stretch(), u, button(T("editor.save"), C.INK, 20) { save() }, gap = 8)
        val tabs = choice(listOf("editor.lines", "editor.voices", "editor.story", "editor.sound").map { T(it) }, tab) { reel?.stop(); tools.stop(); edit.settle(); tab = it; refresh() }.snug()
        stage = null; tracks = null
        val page = column(top, tabs, gap = 10, pad = 16)
        fun add(v: View, gap: Int = 10) = page.addView(v, (v.layoutParams as? LinearLayout.LayoutParams ?: LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT)).apply { topMargin = act.dp(gap) })
        when (tab) { 0 -> lines(::add); 1 -> add(scroll(voices()).fill()); 2 -> add(scroll(story()).fill()); else -> soundTab(::add) }
        return page
    }

    // ---- shared picture and playback ----
    private fun picture(add: (View, Int) -> Unit, onTick: (Int) -> Unit, onStop: () -> Unit): Reel {
        val s = StageView(act).apply { load(clip()); still(head) }; stage = s
        add(FrameLayout(act).apply { addView(s, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT, Gravity.CENTER)) }.fill(), 10)
        return Reel(s, { head = it; onTick(it) }, { s.still(head); onStop() }).also { reel = it }
    }
    private fun soundThen(then: (Sound) -> Unit) { val s = sound; if (s != null) then(s) else if (hasSound) toast(T("editor.sound_loading"))
        else task(T("editor.mixing"), { _ -> Sound(Bed.of(act, clip()), ShortArray(0)) }) { b, _ -> if (b != null) { sound = b; then(b) } else toast(T("editor.no_play")) } }

    // ---- lines ----
    private fun lines(add: (View, Int) -> Unit) {
        val time = text(clockText(head, true), 19, bold = true)
        val play = icon(Glyph.PLAY, T("editor.play")) {}
        val t = Tracks(act, edit); tracks = t
        t.contentDescription = T("editor.tracks"); t.peaks = peaks; t.role = role; t.pick = pick; t.moveHead(head, true)
        val r = picture(add, { time.text = clockText(it, true); t.moveHead(it, true) }, { play.foreground = Glyph(Glyph.PLAY, C.INK, act.dp(1).toFloat()); play.contentDescription = T("editor.play"); time.text = clockText(head, true); t.moveHead(head, false) })
        play.setOnClickListener {
            if (r.playing) r.stop() else soundThen { s ->
                if (head > edit.now.lengthMs - 200) head = 0
                play.foreground = Glyph(Glyph.PAUSE, C.INK, act.dp(1).toFloat()); play.contentDescription = T("editor.pause"); r.play(s.mix, head)
            }
        }
        add(row(play, time.stretch(), sign("−", T("editor.zoom_out")) { t.zoom(0.6f) }, sign("+", T("editor.zoom_in")) { t.zoom(1.6f) }, gap = 8), 10)
        val needed = 72 + 54 * edit.now.roles.size; val room = ((act.resources.configuration.screenHeightDp - 340) * 0.6f).toInt().coerceAtLeast(126)
        add(ScrollView(act).apply { isVerticalScrollBarEnabled = false; addView(t) }.size(h = minOf(needed, room)), 10)

        val newLine = button(T("editor.add_line"), sp = 18) {
            val got = edit.now.roles.getOrNull(t.role)?.let { edit.now.addCue(t.role, head) }
            if (got == null) toast(T("editor.no_space")) else { set(got.first); t.pick = got.second; t.onEdit(); t.invalidate() }
        }
        val change = button(T("editor.edit_line"), sp = 18) { t.pick?.let { lineSheet(t, it) } }
        val remove = button(T("editor.delete_line"), sp = 18) { t.pick?.let { set(edit.now.deleteCue(it)); t.pick = null; t.onEdit(); t.invalidate() } }
        val onPick = { pick = t.pick; role = t.role; val on = t.pick != null; for (b in listOf(change, remove)) { b.isEnabled = on; b.alpha = if (on) 1f else 0.45f }
            undo?.isEnabled = edit.canUndo; undo?.alpha = if (edit.canUndo) 1f else 0.45f }
        t.onEdit = onPick; t.onScrub = { if (r.playing) r.stop(); head = it; time.text = clockText(it, true); stage?.still(it) }
        onPick()
        add(row(newLine, change, remove, gap = 6, even = true).snug(), 10)
    }

    /** Everything about one line without dragging. */
    private fun lineSheet(t: Tracks, at: Pick) {
        reel?.stop(); var p = at
        fun cue() = edit.now.cue(p)!!
        val who = LinearLayout(act)
        fun fillWho() { who.removeAllViews(); edit.now.roles.forEachIndexed { i, r ->
            who.addView(button(r.name, if (i == p.role) C.INK else r.color, 18) { edit.now.moveCue(p, cue().startMs, i).let { (d, q) -> set(d); p = q }; fillWho() }.apply { isSelected = i == p.role }, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { marginEnd = act.dp(6) })
        }
            if (edit.now.roles.size < MAX_ROLES) who.addView(button(T("editor.new_voice"), sp = 18) {
                val d = edit.now.copy(roles = edit.now.roles + Role(Voices.free(edit.now.roles.map { it.name }), "", nextColor(0), emptyList()))
                d.moveCue(p, cue().startMs, d.roles.size - 1).let { (n, q) -> set(n); p = q }; fillWho()
            }) }
        fillWho()
        val hint = input(T("editor.hint"), cue().hint, HINT_LEN) { set(edit.now.hintCue(p, it), "hint") }
        val (a, _) = stepper(T("editor.start"), T("editor.start_less"), T("editor.start_more"), { clockText(cue().startMs, true) }) { set(edit.now.resizeCue(p, startMs = cue().startMs + it), "start") }
        val (b, _) = stepper(T("editor.end"), T("editor.end_less"), T("editor.end_more"), { clockText(cue().endMs, true) }) { set(edit.now.resizeCue(p, endMs = cue().endMs + it), "end") }
        sheet(panel(text(T("editor.who"), 17, bold = true), HorizontalScrollView(act).apply { isHorizontalScrollBarEnabled = false; addView(who) }, text(T("editor.hint_label"), 17, bold = true), hint, a, b,
            button(T("editor.done"), C.INK) { edit.settle(); act.root.requestFocus(); hideKeyboard(hint); closeSheet(); t.pick = p; t.role = p.role; t.onEdit(); t.invalidate() }, gap = 10))
    }
    private fun hideKeyboard(v: View) { (act.getSystemService(android.content.Context.INPUT_METHOD_SERVICE) as android.view.inputmethod.InputMethodManager).hideSoftInputFromWindow(v.windowToken, 0) }

    // ---- voices ----
    private fun voices(): View {
        val list = column(text(T("editor.voices_note"), 16), gap = 0, pad = 0)
        if (hasSound) list.addView(tools.finder(), LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = act.dp(12) })
        edit.now.roles.forEachIndexed { i, r ->
            list.addView(panel(
                row(input(T("editor.name"), r.name, NAME_LEN) { v -> set(edit.now.withRole(i) { it.copy(name = v) }, "name$i") }.stretch(),
                    button(T("editor.colour"), sp = 17) { set(edit.now.withRole(i) { it.copy(color = nextColor(it.color)) }); refresh() }.snug(), gap = 8),
                input(T("editor.blurb"), r.blurb, BLURB_LEN) { v -> set(edit.now.withRole(i) { it.copy(blurb = v) }, "blurb$i") },
                row(text(T("editor.line_count", r.cues.size), 16).stretch(), button(T("editor.remove_voice"), sp = 17) {
                    set(edit.now.copy(roles = edit.now.roles.filterIndexed { k, _ -> k != i })); pick = null; role = 0; refresh()
                }.snug(), gap = 8), tools.row(i, hasSound), fill = r.color), LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = act.dp(12) })
        }
        if (edit.now.roles.size < MAX_ROLES) list.addView(button(T("editor.add_voice"), sp = 20) {
            val used = edit.now.roles.map { it.name }; val n = (1..MAX_ROLES).first { T("editor.voice_n", it) !in used }
            set(edit.now.copy(roles = edit.now.roles + Role(T("editor.voice_n", n), "", nextColor(0), emptyList()))); role = edit.now.roles.size - 1; pick = null; refresh()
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
        val r = picture(add, {}, { hear.text = T("editor.hear"); whole.text = T("editor.preview") })
        fun start(preview: Boolean) {
            val was = trying; val on = r.playing; r.stop(); if (on && was == preview) return
            trying = preview
            soundThen { s ->
                val d = edit.now; val c = clip()
                task(T("editor.mixing"), { _ -> (if (hasSound) Pcm.bed(s.mix, s.voice, d) else s.mix).let { if (preview) trial(it, c) else it } }) { pcm, _ ->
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
    private fun save() {
        reel?.stop(); edit.settle()
        val d = edit.now.let { e -> e.copy(title = clean(e.title, TITLE_LEN), premise = clean(e.premise, PREMISE_LEN), roles = e.roles.map { r -> r.copy(name = clean(r.name, NAME_LEN), blurb = clean(r.blurb, BLURB_LEN), cues = tidy(r.cues, e.lengthMs)) }) }
        val (go, why) = when {
            d.roles.isEmpty() -> 1 to "editor.need_voice"
            d.roles.any { it.name.isEmpty() } -> 1 to "editor.need_name"
            d.roles.any { it.cues.isEmpty() } -> 0 to "editor.need_lines"
            d.title.isEmpty() -> 2 to "editor.need_title"
            else -> -1 to ""
        }
        if (go >= 0) { if (go == 0) role = d.roles.indexOfFirst { it.cues.isEmpty() }; tab = go; pick = null; refresh(); toast(if (go == 0) T(why, d.roles[role].name) else T(why)); return }
        val write = { s: Sound? ->
            task(T("editor.saving"), { _ ->
                ClipStore.save(act, id, d, s?.let { File(dir, "bed.part").also { f -> MediaKit.writeSound(Pcm.bed(it.mix, it.voice, d), f, act.cacheDir) } })
            }) { c, _ -> if (c == null) toast(T("editor.not_saved")) else { saved = true; toast(T("editor.saved")); act.replace(ClipScreen(act, c.id)) } }
        }
        if (hasSound) soundThen { write(it) } else write(null)
    }

    private fun keep() { if (!saved && edit.now.lengthMs > 0 && edit.now != ClipStore.draft(act, id)) runCatching { ClipStore.keepDraft(act, id, edit.now) } }
    override fun paused() { reel?.stop(); tools.stop(); keep() }
    override fun onHide() { reel?.stop(); tools.stop(); keep() }
}
