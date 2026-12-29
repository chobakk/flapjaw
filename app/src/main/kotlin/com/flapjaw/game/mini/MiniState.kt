package com.flapjaw.game.mini

import org.json.JSONArray
import org.json.JSONObject

/** One player's place in a running or just finished game. What v and k hold depends on the game, see [Table]. */
class Seat(val id: Int, var stake: Int = 0, val v: MutableList<Int> = ArrayList(), var k: Int = 0, var out: Boolean = false, var won: Int = 0, var skips: Int = 0)

/**
 * The same shape serves all five games:
 *  cards  seat.v = cards 0..51, out = finished; house = dealer's cards (only the shown one while on)
 *  wheel  seat.v = bets per kind, seats = last spin; house = segment, spin number
 *  dice   seat.v = last roll, k = rolls used; house = its last roll, up = the pot
 *  feed   seat.v = last tap in ms, -1 too early or -2 missed; k = treats; house = round 1..5, delay, fake-out time or 0
 *  pairs  seat.v = faces found, k = tries; house = 16 cards as face*2+open, +100 once found; up = cards turned over
 */
class Table(
    /** Goes up with every change. Turn moves quote it, so a double tap or a late nudge can't hit the next turn. */
    var n: Int = 0,
    var on: Boolean = false,
    var turn: Int = -1,
    /** Who is in for the next game, with what they put down. */
    val bets: LinkedHashMap<Int, List<Int>> = LinkedHashMap(),
    val seats: MutableList<Seat> = ArrayList(),
    val house: MutableList<Int> = ArrayList(),
    val up: MutableList<Int> = ArrayList(),
) {
    fun seat(id: Int) = seats.firstOrNull { it.id == id }
    /** Everybody the game is waiting for right now. */
    val awaited get() = if (!on) emptyList() else if (turn >= 0) listOf(turn) else seats.filter { !it.out }.map { it.id }
}

class MiniState(val chips: LinkedHashMap<Int, Int> = LinkedHashMap(), val refills: HashMap<Int, Int> = HashMap(), val tables: Map<String, Table> = GAMES.associateWith { Table() }) {
    fun chips(id: Int) = chips[id] ?: MiniRules.START_CHIPS
    /** Chips a player has on the tables right now. */
    fun staked(id: Int) = tables.entries.sumOf { (g, t) ->
        if (g == "feed" || g == "pairs") 0 else (t.bets[id]?.sum() ?: 0) + (if (t.on) t.seat(id)?.stake ?: 0 else 0)
    }

    override fun toString(): String {
        val o = JSONObject().put("chips", JSONArray(chips.map { JSONArray(listOf(it.key, it.value, refills[it.key] ?: 0)) }))
        for ((g, t) in tables) if (t.n > 0) o.put(g, JSONObject().put("n", t.n).put("on", t.on).put("turn", t.turn)
            .put("bets", JSONArray(t.bets.map { JSONArray(listOf(it.key) + it.value) }))
            .put("seats", JSONArray(t.seats.map { JSONArray(listOf(it.id, it.stake, it.k, if (it.out) 1 else 0, it.won, it.skips) + it.v) }))
            .put("house", JSONArray(t.house)).put("up", JSONArray(t.up)))
        return o.toString()
    }

    companion object {
        val GAMES = listOf("cards", "wheel", "dice", "feed", "pairs")

        /** Never throws: guests get this over the network, and a broken table is just an empty one. */
        fun parse(s: String): MiniState = if (s.isEmpty()) MiniState() else runCatching { read(JSONObject(s)) }.getOrElse { MiniState() }

        private fun read(o: JSONObject): MiniState {
            val chips = LinkedHashMap<Int, Int>(); val refills = HashMap<Int, Int>()
            for (c in o.getJSONArray("chips").lists()) { chips[c[0]] = c[1]; refills[c[0]] = c[2] }
            return MiniState(chips, refills, GAMES.associateWith { g ->
                val t = o.optJSONObject(g) ?: return@associateWith Table()
                Table(t.getInt("n"), t.getBoolean("on"), t.getInt("turn"),
                    t.getJSONArray("bets").lists().associateTo(LinkedHashMap()) { it[0] to it.drop(1) },
                    t.getJSONArray("seats").lists().mapTo(ArrayList()) { Seat(it[0], it[1], it.drop(6).toMutableList(), it[2], it[3] == 1, it[4], it[5]) },
                    t.getJSONArray("house").ints(), t.getJSONArray("up").ints())
            })
        }
        private fun JSONArray.ints() = (0 until length()).mapTo(ArrayList()) { getInt(it) }
        private fun JSONArray.lists() = (0 until length()).map { getJSONArray(it).ints() }
    }
}
