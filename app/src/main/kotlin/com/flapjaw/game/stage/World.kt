package com.flapjaw.game.stage

import android.view.View
import com.flapjaw.game.MainActivity

/** Rooms of the theatre. The camera travels between them when pages change. */
enum class Place { FOYER, DRESSING, STUDIO, CINEMA, JURY, PODIUM }
enum class Mood { IDLE, TALK, WAVE, CHEER, SULK, NERVOUS, LISTEN }
enum class Burst { CONFETTI, FIREWORKS, FLASH, APPLAUSE }

/** One 3D puppet. [kind] 0..7 is the headgear, as in Puppet. [step] lifts it onto a podium, 0 = floor. [jaw] is asked every frame, 0..1; null lets [mood] move the mouth. */
class Doll(val color: Int, val kind: Int, val mood: Mood = Mood.IDLE, val step: Int = 0, val jaw: (() -> Float)? = null)

/** What the 3D theatre behind the pages shows. [calm]: the page needs the phone's power (recording, editing, video), so nothing may move. */
class Show(val place: Place, val color: Int, val cast: List<Doll> = emptyList(), val calm: Boolean = false)

/** The 3D theatre behind every page. Main thread only. */
class World(private val act: MainActivity) {
    /** Lies under the pages. null where the phone can't draw it: pages then use their flat pictures. */
    val view: View? = null
    /** Animates towards [s]. [at] marks where on the page the cast belongs; null = anywhere behind the page. */
    fun show(s: Show, at: View? = null) {}
    fun burst(b: Burst) {}
    /** Draws the curtain over the 3D picture or opens it; [then] runs when it has arrived (at once without [view]). */
    fun curtain(shut: Boolean, then: () -> Unit = {}) = then()
    fun resume() {}
    fun pause() {}
}
