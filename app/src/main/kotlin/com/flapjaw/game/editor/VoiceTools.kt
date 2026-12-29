package com.flapjaw.game.editor

import android.view.Gravity
import android.view.View
import android.widget.Button
import com.flapjaw.game.T
import com.flapjaw.game.audio.PcmPlayer
import com.flapjaw.game.ui.C
import com.flapjaw.game.ui.dp
import java.io.File

/** The Voices tab's tools for finding out who talks and putting mistakes right. [mix] hands over the film's own sound; [apply] takes the changed draft. */
class VoiceTools(private val s: Layered, private val dir: File, private val edit: Editing, private val mix: ((ShortArray) -> Unit) -> Unit, private val apply: (Draft) -> Unit) {
    private val player = PcmPlayer(s.act)
    /** The button whose voice is playing. */
    private var on: Button? = null
    /** How many people to look for; 0 lets the game guess. */
    private var people = 0

    fun stop() { on?.text = T("editor.listen"); on = null; player.stop() }

    fun finder(): View = with(s) {
        val n = text("", 19, bold = true).apply { gravity = Gravity.CENTER; textAlignment = View.TEXT_ALIGNMENT_GRAVITY; minWidth = act.dp(76) }
        fun show(v: Int) { people = v.coerceIn(0, MAX_ROLES); n.text = if (people == 0) T("editor.people_any") else "$people" }
        show(people)
        panel(text(T("editor.find"), 19, bold = true), text(T("editor.find_note"), 15),
            row(text(T("editor.people"), 17, bold = true).stretch(), sign("−", T("editor.people_less")) { show(people - 1) }, n, sign("+", T("editor.people_more")) { show(people + 1) }, gap = 6),
            button(T("editor.find_go"), sp = 19) { find() })
    }

    /** Listen, merge and split for one voice; clips from other players come without the sound to listen to or split by. */
    fun row(i: Int, hasSound: Boolean): View = with(s) {
        val listen = button(T("editor.listen"), sp = 17) {}; listen.setOnClickListener { hear(i, listen) }
        val merge = button(T("editor.merge"), sp = 17, enabled = edit.now.roles.size > 1) { merge(i) }
        val split = button(T("editor.split"), sp = 17, enabled = edit.now.roles.size < MAX_ROLES) { split(i) }
        listen.isEnabled = edit.now.roles[i].cues.isNotEmpty(); listen.alpha = if (listen.isEnabled) 1f else 0.45f
        (if (hasSound) row(listen, merge, split, gap = 6, even = true) else row(merge, gap = 6, even = true)).snug()
    }

    private fun hear(i: Int, b: Button) {
        val again = on === b; stop(); if (again) return
        mix { pcm -> on = b; b.text = T("editor.stop"); player.play(Voices.sample(pcm, edit.now.roles[i].cues)) { stop() } }
    }

    private fun merge(i: Int) = with(s) {
        this@VoiceTools.stop(); val others = edit.now.roles.withIndex().filter { it.index != i }
        sheet(panel(title(T("editor.merge_with", edit.now.roles[i].name), 24),
            *others.map { (k, r) -> button(r.name, r.color, 19) { closeSheet(); apply(edit.now.mergeRoles(i, k)) } }.toTypedArray(), button(T("app.cancel"), sp = 19) { closeSheet() }, gap = 10))
    }

    private fun <R : Any> listenAgain(work: (Heard) -> R, then: (R) -> Unit) {
        stop(); s.task(T("editor.step_who"), { step -> work(Voices.heard(s.act, dir) { step(T("editor.step_who"), it) }) }) { r, _ ->
            if (r != null) then(r) else s.toast(T("editor.find_failed"))
        }
    }
    private fun find() = listenAgain({ Voices.roles(it, people, edit.now.lengthMs) }) { r ->
        if (r.isEmpty()) s.toast(T("editor.found_none")) else { apply(edit.now.copy(roles = r)); s.toast(T("editor.found", r.size)) }
    }
    private fun split(i: Int) {
        val d = edit.now
        listenAgain({ listOfNotNull(Speakers.split(it, d.roles[i].cues, d.lengthMs)) }) { r ->
            if (r.isEmpty()) s.toast(T("editor.split_not")) else {
                val n = d.splitRole(i, r[0], C.PLAYERS.first { c -> d.roles.none { it.color == c } }); apply(n); s.toast(T("editor.split_done", n.roles.last().name))
            }
        }
    }
}
