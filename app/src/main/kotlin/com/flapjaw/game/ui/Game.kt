package com.flapjaw.game.ui

import android.app.Activity
import android.app.Application
import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import com.flapjaw.game.MainActivity
import com.flapjaw.game.Shop
import com.flapjaw.game.T
import com.flapjaw.game.audio.FxSlot
import com.flapjaw.game.audio.Timing
import com.flapjaw.game.model.*
import com.flapjaw.game.play.Session
import java.io.File

/** A recording kept on this phone until the game has it. [before]: the best timing of the takes before it, or -1. */
class Take(val pcm: ShortArray, var fx: List<FxSlot> = emptyList(), val timing: Timing? = null, val before: Int = -1)

/** A finished film kept for watching again: sound as a small AAC file, plus the mouths. */
class Reel(val key: String, val film: Film, val clip: Clip, val cast: Map<Int, Player>, val mouths: List<FloatArray>, val file: File) {
    /** The video in the gallery, once saved, and how far the saving is: 0..1, below 0 when it isn't running. */
    @Volatile var video: android.net.Uri? = null; @Volatile var saving = -1f
}

/** Runs one session on screen: shows the page for the current phase and moves on whenever the state does. */
class Game(val act: MainActivity, val session: Session, val shared: Boolean) : Application.ActivityLifecycleCallbacks {
    val takes = HashMap<Int, Take>()
    /** The films of this game, and those of the last one until a new one starts: they may not be saved yet. */
    val reels = ArrayList<Reel>()
    /** Films this phone has shown in this round; whoever sits around it has seen them. */
    val watched = HashSet<String>()
    /** False while the app is in the background: nothing may start playing then. */
    var front = true; private set
    var swapping = false; private set
    private var over = false
    private var moving = false
    private lateinit var screen: GameScreen
    private lateinit var showing: Any
    private val listener = { changed() }

    private fun key() = session.state.let { if (it.phase == Phase.LOBBY) it.phase else it.phase to it.round }

    fun open() {
        act.session = session; act.application.registerActivityLifecycleCallbacks(this)
        act.home(); showing = key(); screen = make(); act.go(screen)
        session.listen(listener) // last: the lobby adds the names from last time while it is being made
    }

    private fun make(): GameScreen = when (session.state.phase) {
        Phase.LOBBY -> { takes.clear(); LobbyScreen(this) }
        Phase.CASTING -> { takes.clear(); watched.clear(); if (session.state.round <= 1) { reels.forEach { it.file.delete() }; reels.clear() }; CastScreen(this) }
        Phase.RECORDING -> RecordScreen(this)
        Phase.PREMIERE -> { takes.clear(); if (session.isHost) Shop.played(act); PremiereScreen(this) }
        Phase.VOTING -> VoteScreen(this)
        Phase.RESULTS -> ResultsScreen(this)
        Phase.FINAL -> FinalScreen(this)
    }

    private fun changed() {
        if (over) return
        if (key() == showing) { if (!moving && screen.visible) screen.changed(); return }
        if (moving) return
        // Posted so that a page lying on top (tables, chat) hears about the change first and nobody pops twice
        moving = true
        act.root.post {
            moving = false
            if (over) return@post
            if (key() == showing) { if (screen.visible) screen.changed(); return@post }
            swapping = true
            while (act.top !== screen) act.back()
            showing = key(); screen = make(); act.replace(screen)
            swapping = false
            if (session.state.phase == Phase.CASTING && session.state.round <= 1) act.world.sweep()
        }
    }

    fun end() {
        if (over) return
        over = true
        session.unlisten(listener); act.application.unregisterActivityLifecycleCallbacks(this)
        reels.forEach { it.file.delete() }
        session.leave(); act.session = null
    }

    override fun onActivityResumed(a: Activity) { if (a === act) { front = true; if (!over && !moving && screen.visible) screen.changed() } }
    override fun onActivityPaused(a: Activity) { if (a === act) front = false }
    override fun onActivityCreated(a: Activity, b: Bundle?) {}
    override fun onActivityStarted(a: Activity) {}
    override fun onActivityStopped(a: Activity) {}
    override fun onActivitySaveInstanceState(a: Activity, b: Bundle?) {}
    override fun onActivityDestroyed(a: Activity) {}
}

/** A page of a running game. Put whatever depends on the state in a [slot]; it redraws itself when its key changes. */
abstract class GameScreen(val g: Game) : Screen(g.act) {
    val session get() = g.session
    val st get() = g.session.state
    private val slots = ArrayList<Slot>()

    abstract fun body(): View
    final override fun content(): View {
        slots.clear()
        val trouble = slot({ session.problem }) { session.problem?.let { p -> column(tag(T(p), C.MUSTARD).apply { accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE }, pad = 8) } }
        return LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; addView(trouble.size()); addView(body().fill()) }
    }
    fun slot(key: () -> Any?, make: () -> View?) = Slot(act, key, make).also { slots += it }
    open fun changed() { slots.toList().forEach { it.update() } }

    override fun backPressed(): Boolean { if (!shut()) leave(); return true }
    fun leave(then: () -> Unit = {}) = ask(T("leave.ask"), T(if (session.isHost && !g.shared) "leave.host" else "leave.more"), T("leave.yes")) { act.home(); then() }
    override fun closed() { if (!g.swapping) g.end() }

    val hostName get() = st.players.firstOrNull { it.device == st.hostDevice }?.name ?: T("host")
    fun waitForHost(key: String): View = text(T(key, hostName), 18, bold = true).apply { textAlignment = View.TEXT_ALIGNMENT_CENTER; minHeight = act.dp(56); gravity = android.view.Gravity.CENTER; background = Ticket(C.VELVET, act.dp(1).toFloat()); setPadding(act.dp(16), act.dp(10), act.dp(16), act.dp(14)) }
    /** Main button for the host, a line about the host for everyone else. */
    fun hostButton(label: String, waiting: String, enabled: Boolean = true, icon: Int = -1, onTap: () -> Unit): View =
        if (session.isHost) button(label, C.INK, 28, enabled, icon = icon, onTap = onTap) else waitForHost(waiting)

    /** Where the 3D cast stands on a page that is a list otherwise: at least [h] dp high, and all the room that is left. Nothing without 3D. */
    fun crowd(h: Int = 180): Array<View> = if (act.world.view == null) emptyArray() else arrayOf(onStage { View(act) }.apply { minimumHeight = act.dp(h) }.fill())

    /** Title of a film page, with the way out in the corner. */
    fun head(s: String): View = bar(s)
    fun name(id: Int) = st.player(id)?.name ?: T("nobody")
}
