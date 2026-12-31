package com.flapjaw.game.editor

import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.Button
import android.widget.FrameLayout
import com.flapjaw.game.T
import com.flapjaw.game.audio.Bed
import com.flapjaw.game.audio.samplesToMs
import com.flapjaw.game.model.Clip
import com.flapjaw.game.ui.*
import java.io.File
import kotlin.concurrent.thread

/** The sound of the film in [dir], read in the background when a page needs it. Clips from other players come without the one before the voices went. */
class FilmSound(private val s: Layered, private val dir: () -> File, private val clip: () -> Clip) {
    val own = File(dir(), "mix.pcm").exists()
    /** Loud parts of the voices, 50 a second; of the whole sound when hardly a voice was found. */
    var peaks: FloatArray? = null; private set
    private var mix: ShortArray? = null; private var loading = false; private var waiting: ((ShortArray) -> Unit)? = null

    fun load(ready: (FloatArray) -> Unit) {
        peaks?.let(ready); if (!own || loading || mix != null) return
        loading = true; val from = dir()
        thread(name = "clip sound") {
            fun loud(x: ShortArray) = FloatArray(samplesToMs(x.size) / 20 + 1).also { p -> x.forEachIndexed { i, v -> val k = i / 960; val a = kotlin.math.abs(v.toInt()) / 32768f; if (k < p.size && a > p[k]) p[k] = a } }
            var p: FloatArray? = null; var m: ShortArray? = null
            try { p = loud(Pcm.read(File(from, "voice.pcm"))); m = Pcm.read(File(from, "mix.pcm")); if (p.none { it > 0.02f }) p = loud(m) } catch (e: Throwable) { android.util.Log.w("flapjaw", "sound", e) } // also for lack of memory
            s.act.runOnUiThread { loading = false; mix = m; if (p != null) { peaks = p; ready(p) }; val w = waiting; waiting = null; if (m == null) { if (w != null) s.toast(T("editor.no_play")) } else w?.invoke(m) }
        }
    }
    /** Hands over the film's sound as soon as it is there. */
    fun then(go: (ShortArray) -> Unit) { val m = mix; if (m != null) go(m) else if (own) { waiting = go; load {} }
        else s.task(T("editor.mixing"), { _ -> Bed.of(s.act, clip()) }) { b, _ -> if (b != null) { mix = b; go(b) } else s.toast(T("editor.no_play")) } }
    fun forget() { waiting = null }
    /** Up to 20 MB, for as long as nobody looks at the film. */
    fun free() { forget(); mix = null }
}

/**
 * The film with a track for each person below it, on which the windows in which they speak are added, moved, given away
 * and taken out. The plus on a track adds one at the playhead; holding a person's button while the film runs marks what they say.
 * Part of [PeopleScreen] and of [EditorScreen], which put its pieces into their pages. [quiet] ends what else the page is playing; [rebuild] draws the page anew when people come or go.
 */
class Timeline(private val s: Layered, private val edit: Editing, private val sound: FilmSound, private val clip: () -> Clip, private val quiet: () -> Unit = {}, private val rebuild: () -> Unit) {
    private val act = s.act
    var pick: Pick? = null
    private var head = 0
    private var stage: StageView? = null; private var reel: Reel? = null; private var tracks: Tracks? = null
    /** Whose buttons are held down, and since when in the film. */
    private val holds = HashMap<Int, Int>(); private var marked = false
    private var pads = emptyList<Button>(); private var padBox: View? = null; private var pickBox: View? = null; private var said: android.widget.TextView? = null; private var undo: View? = null

    fun stop() { sound.forget(); reel?.stop() }

    /** The film, the row with its buttons, what can be done now, and the tracks. */
    fun pieces(withUndo: Boolean): List<View> = with(s) {
        pick = pick?.takeIf { edit.now.cue(it) != null }; head = head.coerceIn(0, edit.now.lengthMs); holds.clear()
        val film = StageView(act).apply { load(clip()); still(head); framed() }; stage = film
        val t = Tracks(act, edit); tracks = t; t.contentDescription = T("editor.tracks"); t.pick = pick; t.moveHead(head, true); sound.load { if (tracks === t) t.peaks = it }
        val play = icon(Glyph.PLAY, T("editor.play")) {}
        fun sign(kind: Int, words: String) { play.foreground = Glyph(kind, C.INK, act.dp(1).toFloat()); play.contentDescription = T(words) }
        val r = Reel(film, ::follow, { ended(); sign(Glyph.PLAY, "editor.play"); film.still(head); t.moveHead(head, false); sync() }); reel = r
        run = { from, to -> quiet(); sound.then { mix -> if (reel === r && film.isAttachedToWindow) { head = from; sign(Glyph.PAUSE, "editor.pause"); r.play(mix, from, to) } } }
        play.setOnClickListener { if (r.playing) r.stop() else { choose(null); start() } }
        t.onScrub = { r.stop(); head = it; film.still(it); t.moveHead(it, false) } // stopping puts the red line back where the film was
        t.onEdit = { if (r.playing) r.stop(); pick = t.pick; sync() }
        t.onPlus = { i -> r.stop(); val got = edit.now.addCue(i, head)
            if (got != null) { edit.set(got.first); choose(got.second) } else { toast(T("own.window_there", edit.now.roles[i].name)); choose(edit.now.roles[i].cues.indexOfFirst { head in it.startMs..it.endMs }.takeIf { it >= 0 }?.let { Pick(i, it) }) } }
        val back = if (!withUndo) null else icon(Glyph.UNDO, T("editor.undo")) { stop(); val was = edit.now; edit.undo(); if (was.people() == edit.now.people()) { choose(null) } else { pick = null; rebuild() } }; undo = back
        listOf(FrameLayout(act).apply { addView(film, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT, Gravity.CENTER)) },
            row(play, back, View(act).size(0, 1, 1f), icon(Glyph.FAR, T("editor.zoom_out")) { t.zoom(0.6f) }, icon(Glyph.NEAR, T("editor.zoom_in")) { t.zoom(1.6f) }, gap = 8),
            FrameLayout(act).apply { clipChildren = false; addView(holding()); addView(chosen()) }, t).also { sync() }
    }
    internal fun follow(ms: Int) { head = ms; mark(ms - LATE_MS); tracks?.moveHead(ms, true) }
    private var run: (Int, Int) -> Unit = { _, _ -> }
    private fun start() { rewind(); run(head, edit.now.lengthMs) }
    private fun rewind() { if (head > edit.now.lengthMs - 200) head = 0 }
    /** What the page around shows of a draft. */
    private fun Draft.people() = copy(roles = roles.map { it.copy(cues = emptyList()) })

    // ---- marking while they speak ----
    private fun holding(): View = with(s) {
        pads = edit.now.roles.mapIndexed { i, r -> button(r.name, r.color, 18, sound = null) { if (i in holds) release(i) else press(i) }.apply {
            setPadding(act.dp(8), act.dp(8), act.dp(8), act.dp(12)); typeface = Fonts.bold(act); maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END; contentDescription = T("own.hold_who", r.name)
            setOnTouchListener { v, e -> when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { v.parent.requestDisallowInterceptTouchEvent(true); v.buzz(); press(i) }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> release(i) }; true } } }
        column(*(listOf(text(T(if (pads.isEmpty()) "editor.need_voice" else "own.hold"), 16, bold = true)) + pads.chunked(if (wordy) 2 else 3).map { row(*it.toTypedArray(), gap = 8, even = true) }).toTypedArray(), pad = 0, gap = 6).also { padBox = it }
    }
    private fun press(i: Int) {
        if (holds.isEmpty()) { edit.settle(); marked = false }
        val on = reel?.playing == true; if (!on) rewind(); pick = null; tracks?.pick = null; holds[i] = if (on) maxOf(0, head - LATE_MS) else head; pads[i].isSelected = true; pads[i].isPressed = true
        if (!on) start()
    }
    private fun release(i: Int) {
        pads.getOrNull(i)?.run { isPressed = false; isSelected = false }; if (i !in holds) return // the film ended first
        mark(head - LATE_MS); holds.remove(i); if (holds.isNotEmpty()) return
        edit.settle(); if (!marked) s.toast(T("own.hold_more")); sync()
    }
    /** The film stopped under the fingers. Whoever was still speaking at its end speaks up to there. */
    private fun ended() { if (holds.isEmpty()) return; if (head > edit.now.lengthMs - 2 * LATE_MS) mark(edit.now.lengthMs); holds.clear(); edit.settle() }
    private fun mark(to: Int) { for ((i, from) in holds) { if (to - from >= MIN_CUE_MS) edit.now.markCue(i, from, to)?.let { edit.set(it.first, "hold"); marked = true } } }

    // ---- one window ----
    private fun chosen(): View = with(s) {
        val name = text("", 16, bold = true).apply { maxLines = if (wordy) 2 else 1; ellipsize = android.text.TextUtils.TruncateAt.END; accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE }; said = name
        fun b(words: String, kind: Int, go: (Pick) -> Unit) = button(T(words), sp = 15) { pick?.let(go) }.apply { sign(kind, 20, above = true); setPadding(act.dp(3), act.dp(7), act.dp(3), act.dp(9)) }
        val all = listOf(b("own.window_hear", Glyph.PLAY) { p -> val q = edit.now.cue(p)!!; if (reel?.playing == true) reel?.stop() else run(q.startMs, q.endMs) },
            b("own.window_give", Glyph.LINK, ::give), b("own.window_exact", Glyph.PEN, ::exact), b("editor.delete", Glyph.BIN) { p -> reel?.stop(); edit.set(edit.now.deleteCue(p)); choose(null) })
        column(*(listOf<View>(name) + all.chunked(if (wordy) 2 else 4).map { row(*it.toTypedArray(), gap = 6, even = true).sameHeight() }).toTypedArray(), pad = 0, gap = 6).also { pickBox = it }
    }
    private fun choose(p: Pick?) { pick = p; tracks?.let { it.pick = p; it.invalidate() }; sync() }
    /** Shows the draft as it is now, without a new page. */
    fun sync() {
        val q = edit.now.cue(pick); undo?.isEnabled = edit.canUndo; tracks?.invalidate()
        // Both keep their room, so nothing jumps under the finger
        padBox?.visibility = if (q == null) View.VISIBLE else View.INVISIBLE; pickBox?.visibility = if (q == null) View.INVISIBLE else View.VISIBLE
        edit.now.roles.forEachIndexed { i, r -> pads.getOrNull(i)?.let { if (it.text.toString() != r.name) it.text = r.name } }
        if (q != null) T("own.window", edit.now.roles[pick!!.role].name, clockText(q.startMs, true), clockText(q.endMs, true)).let { if (said?.text.toString() != it) said?.text = it }
    }

    private fun give(p: Pick) = with(s) {
        reel?.stop(); sheet(panel(title(T("editor.who"), 28), *edit.now.roles.withIndex().filter { it.index != p.role }.map { (i, r) -> button(r.name, r.color, 20) { closeSheet(); edit.now.giveCue(p, i)?.let { edit.set(it.first); choose(it.second) } } }.toTypedArray(),
            if (edit.now.roles.size < MAX_ROLES) button(T("own.person_add"), sp = 20, icon = Glyph.PLUS) { closeSheet(); val at = edit.now.cue(p)!!.startMs; edit.now.addPerson(at)?.let { (d, q) -> edit.set(d.copy(roles = d.roles.mapIndexed { i, r -> if (i == q.role) r.copy(cues = emptyList()) else r }).giveCue(p, q.role)!!.first); pick = Pick(q.role, 0); rebuild() } } else null,
            button(T("app.cancel"), sp = 19) { closeSheet() }, gap = 10))
    }
    /** Start and end by tenths of a second, and a hint for the player. */
    private fun exact(p: Pick) = with(s) {
        reel?.stop(); fun cue() = edit.now.cue(p)!!
        val hint = input(T("editor.hint"), cue().hint, HINT_LEN) { edit.set(edit.now.hintCue(p, it), "hint") }
        val (a, _) = stepper(T("editor.start"), T("editor.start_less"), T("editor.start_more"), { clockText(cue().startMs, true) }) { edit.set(edit.now.resizeCue(p, startMs = cue().startMs + it), "start") }
        val (b, _) = stepper(T("editor.end"), T("editor.end_less"), T("editor.end_more"), { clockText(cue().endMs, true) }) { edit.set(edit.now.resizeCue(p, endMs = cue().endMs + it), "end") }
        sheet(panel(a, b, text(T("editor.hint_label"), 17, bold = true), hint, button(T("editor.done"), C.INK) { edit.settle(); closeSheet(); choose(p) }, gap = 10))
    }

    // ---- people ----
    fun addPerson(): View = with(s) { button(T("own.person_add"), sp = 19, enabled = edit.now.roles.size < MAX_ROLES, icon = Glyph.PLUS) { stop(); edit.now.addPerson(head)?.let { (d, p) -> edit.set(d); pick = p; rebuild() } } }

    private companion object {
        /** A finger comes this much after what the ear heard, both when it goes down and when it lets go. */
        const val LATE_MS = 200
    }
}
