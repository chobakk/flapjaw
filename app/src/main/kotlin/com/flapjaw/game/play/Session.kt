package com.flapjaw.game.play

import com.flapjaw.game.model.*

/**
 * One game as seen from this phone. Host and guests use the same interface; the shared-phone game is a host with no guests.
 * Call everything on the main thread; listeners fire on the main thread.
 */
interface Session {
    val device: String
    val state: RoomState
    val isHost: Boolean
    /** Something the person must hear about ("connection lost"), as a T key; null when fine. */
    val problem: String?
    fun listen(l: () -> Unit)
    fun unlisten(l: () -> Unit)

    // Anyone, for the players sitting at this phone
    fun addPlayer(name: String): Int
    fun removePlayer(id: Int)
    fun renamePlayer(id: Int, name: String)
    fun chat(playerId: Int, text: String)
    /** Play a waiting-room move. See mini/. */
    fun mini(playerId: Int, move: String)
    fun submit(partId: Int, performance: Performance)
    /** votedPart must belong to someone else. */
    fun vote(playerId: Int, votedPart: Int)

    /** Throws something at the film that runs for everyone. False when there is none, or when this phone has just thrown a lot. */
    fun toss(t: Toss): Boolean
    /** Roses and tomatoes thrown at the film that was put on last, by everybody. */
    val tossed: Pair<Int, Int>
    /** Hears each throw that is counted, those of the other phones above all. */
    var onToss: ((Toss) -> Unit)?

    // Host only; ignored for guests
    fun setRules(rules: Rules)
    /** From LOBBY: casts round 1. From RESULTS: next round or FINAL. From FINAL: back to LOBBY. */
    fun advance()
    /** CASTING, when rules.casting is HOST: swap who voices what. */
    fun assign(partId: Int, playerId: Int)
    /** CASTING -> RECORDING */
    fun startRecording()
    /** PREMIERE: start a film for everyone. */
    fun showFilm(index: Int)
    /** PREMIERE -> VOTING (or RESULTS when nobody can vote) */
    fun openVoting()
    /** Don't wait for a missing player: their part gets mumbled / their vote is skipped. */
    fun skipWaiting()

    /** The performance for a part once it is on this phone, else null. */
    fun performance(partId: Int): Performance?
    /** The clip once it is on this phone, else null. */
    fun clip(id: String): Clip?
    fun leave()
}

val Session.localPlayers get() = state.players.filter { it.device == device }
