package com.flapjaw.game.play

import com.flapjaw.game.MainActivity
import com.flapjaw.game.model.RoomState
import java.io.Closeable

/** A room someone can walk into. address is host:port. */
data class RoomAd(val code: String, val hostName: String, val players: Int, val address: String = "")

object Sessions {
    /** Everyone on this phone. */
    fun local(act: MainActivity): Session = TODO()
    /** Open a room for phones on the same Wi-Fi or hotspot. onFail gets a T key. */
    fun host(act: MainActivity, onReady: (Session) -> Unit, onFail: (String) -> Unit) {}
    /** By 4-letter code or typed host:port. */
    fun join(act: MainActivity, codeOrAddress: String, onReady: (Session) -> Unit, onFail: (String) -> Unit) {}
    /** Watch rooms on this Wi-Fi until closed. */
    fun nearby(act: MainActivity, onChange: (List<RoomAd>) -> Unit): Closeable = Closeable {}
}

// Stand-ins with the signatures of the play branch (PhoneSession.kt, Engine.kt), gone once it is merged.
val Session.address: String get() = ""
val Session.loading: Boolean get() = false
fun RoomState.votesFor(playerId: Int): List<Int> {
    val duel = films.any { it.duelRole >= 0 }
    val stars = films.flatMap { f -> f.parts.filter { it.done && (!duel || it.role == f.duelRole) } }
    fun plays(id: Int) = stars.any { it.playerId == id }
    if (duel && plays(playerId) && players.any { (it.connected || it.id in voted) && !plays(it.id) }) return emptyList()
    return stars.filter { it.playerId != playerId }.map { it.id }
}
