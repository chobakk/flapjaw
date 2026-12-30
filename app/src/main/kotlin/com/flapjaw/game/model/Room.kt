package com.flapjaw.game.model

import com.flapjaw.game.audio.FxSlot
import com.flapjaw.game.audio.Shelf

enum class RecordMode { TOGETHER, IN_TURNS }
enum class Casting { RANDOM, HOST }
enum class Phase { LOBBY, CASTING, RECORDING, PREMIERE, VOTING, RESULTS, FINAL }

data class Rules(
    val rounds: Int = 2,
    val recordMode: RecordMode = RecordMode.TOGETHER,
    val casting: Casting = Casting.RANDOM,
    val effects: Boolean = true,
    val timing: Boolean = true,
    /** Clip ids the host picked. Empty means shuffle everything that fits. */
    val clipIds: List<String> = emptyList(),
)

/** [device] names the phone the player sits at; several players can share one phone. */
data class Player(val id: Int, val name: String, val color: Int, val device: String, val connected: Boolean = true, val score: Int = 0)

/** One role in one film, voiced by one player. playerId -1: nobody, the app mumbles it. [timing]: how well the take sat on the line, 0..100, or -1 when nobody measured it. */
data class Part(val id: Int, val film: Int, val role: Int, val playerId: Int, val done: Boolean = false, val timing: Int = -1)

/** A performance of a clip. */
data class Film(val index: Int, val clipId: String, val parts: List<Part>)

/** Something player [by] throws at the running film: a rose or a tomato, to a place in the picture, 0..1 from its top left corner. */
class Toss(val by: Int, val rose: Boolean, val x: Float, val y: Float)

data class ChatLine(val playerId: Int, val name: String, val text: String)

/** Immutable snapshot, the only thing the screens read. */
data class RoomState(
    val code: String = "",
    val hostDevice: String = "",
    val rules: Rules = Rules(),
    val players: List<Player> = emptyList(),
    val phase: Phase = Phase.LOBBY,
    val round: Int = 0,
    val films: List<Film> = emptyList(),
    /** Part ids that may record right now (all undone parts in TOGETHER, one in IN_TURNS). */
    val openParts: List<Int> = emptyList(),
    /** PREMIERE: which film is on screen, and a counter that bumps each time the host (re)starts it. */
    val filmOnScreen: Int = 0,
    val playCount: Int = 0,
    /** Player ids who voted. */
    val voted: List<Int> = emptyList(),
    /** RESULTS: votes received this round, by part id. */
    val tally: Map<Int, Int> = emptyMap(),
    val chat: List<ChatLine> = emptyList(),
    /** Waiting-room game state as JSON, owned by mini/. Empty when no table is open. */
    val mini: String = "",
) {
    fun player(id: Int) = players.firstOrNull { it.id == id }
    fun part(id: Int) = films.flatMap { it.parts }.firstOrNull { it.id == id }
}

/** What a phone hands in for a part: the raw voice, already trimmed to the clip, plus the effects to put on it and its [Part.timing]. */
class Performance(pcm: ShortArray, val fx: List<FxSlot>, val timing: Int = -1) { private val shelf = Shelf(pcm); val pcm get() = shelf.read() }
