package com.flapjaw.game.mini

import android.view.View
import com.flapjaw.game.MainActivity
import com.flapjaw.game.model.Player
import com.flapjaw.game.play.Session
import com.flapjaw.game.ui.C
import com.flapjaw.game.ui.Screen

/** Rules of every waiting-room game. Runs only on the host. */
object MiniRules {
    /** Next state for a move, or the same state if the move is not allowed. state "" means no table yet. */
    fun apply(state: String, playerId: Int, move: String, players: List<Player>, seed: Long): String = state
}

/** The tables, opened from the waiting room. Reads session.state.mini, sends session.mini(). */
class MiniScreen(act: MainActivity, private val session: Session) : Screen(act) {
    override val color = C.TEAL
    override fun content(): View = column(bar("Tables"))
}
