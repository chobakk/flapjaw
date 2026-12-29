package com.flapjaw.game.mini

import com.flapjaw.game.model.Player
import kotlin.random.Random

/**
 * Rules of every waiting-room game. Runs only on the host.
 *
 * A move is "<game> <verb> <numbers>". Moves of the player whose turn it is, and nudges, end with the table's n.
 *  cards  bet amount | back | deal | hit n | stand n | double n
 *  wheel  bet kind amount | back | spin
 *  dice   in | out | start | roll n | keep n
 *  feed   in | out | start | tap ms (-1 too early, -2 missed) | next
 *  pairs  in | out | start | flip card n
 *  cards, dice, feed, pairs   nudge n: move on without whoever is being waited for
 */
object MiniRules {
    const val START_CHIPS = 100
    const val ANTE = 10
    const val ROUNDS = 5
    val BETS = listOf(5, 10, 25, 50)
    private const val MAX_CHIPS = 99_995

    /** Which picture each wheel segment has. A bet returns 24 / (segments with that picture), so the wheel is exactly fair. */
    val WHEEL = listOf(0, 1, 0, 2, 0, 1, 0, 3, 0, 1, 0, 2, 0, 1, 0, 2, 0, 1, 0, 3, 0, 1, 0, 2)
    fun returns(kind: Int) = WHEEL.size / WHEEL.count { it == kind }

    /** How long the puppet's mouth stays open, shorter each round. */
    fun openMs(round: Int) = intArrayOf(1400, 1100, 900, 750, 600)[(round - 1).coerceIn(0, 4)]

    /** Next state for a move, or the same state if the move is not allowed. state "" means no table yet. */
    fun apply(state: String, playerId: Int, move: String, players: List<Player>, seed: Long): String {
        if (move.length > 40 || players.none { it.id == playerId }) return state
        val w = move.split(' ')
        if (w.size < 2) return state
        val a = w.drop(2).map { it.toIntOrNull() ?: return state }
        val s = MiniState.parse(state)
        val t = s.tables[w[0]] ?: return state
        val h = Hand(s, w[0], t, Random(seed))
        val before = t.n
        val ids = players.map { it.id }
        h.tidy(ids)
        // A nudge about someone who has left the room is done once they are tidied away
        if (!(w[1] == "nudge" && t.n != before) && !h.play(playerId, w[1], a)) return state
        t.n++
        for (id in ids) {
            if (s.chips(id) + s.staked(id) < ANTE) { s.chips[id] = START_CHIPS; s.refills[id] = (s.refills[id] ?: 0) + 1 }
        }
        return s.toString()
    }

    /** Best total without going over 21 if there is one. */
    fun total(cards: List<Int>): Int {
        val low = cards.sumOf { minOf(it % 13 + 1, 10) }
        return if (low <= 11 && cards.any { it % 13 == 0 }) low + 10 else low
    }
    fun natural(cards: List<Int>) = cards.size == 2 && total(cards) == 21

    fun diceScore(d: List<Int>) = d.sum() + when (d.toSet().size) { 1 -> 15; 2 -> 5; else -> 0 }

    private class Hand(val s: MiniState, val g: String, val t: Table, val r: Random) {
        fun tidy(ids: List<Int>) {
            for ((game, table) in s.tables) {
                val h = if (game == g) this else Hand(s, game, table, r)
                val gone = (table.bets.keys + table.seats.map { it.id }).filter { it !in ids }
                for (id in gone) { table.bets.remove(id); h.drop(id) }
                if (gone.isNotEmpty()) table.n++
            }
            s.chips.keys.retainAll(ids); s.refills.keys.retainAll(ids)
            for (id in ids) if (id !in s.chips) s.chips[id] = START_CHIPS
        }

        fun play(id: Int, verb: String, a: List<Int>): Boolean {
            if (verb == "nudge") return a == listOf(t.n) && t.awaited.isNotEmpty() && id !in t.awaited && nudge()
            if (!t.on) return idle(id, verb, a)
            if (g == "feed") return feed(id, verb, a)
            if (id != t.turn || a.lastOrNull() != t.n) return false
            val me = t.seat(id) ?: return false
            me.skips = 0
            if (g == "pairs") return verb == "flip" && a.size == 2 && flip(me, a[0])
            return a.size == 1 && when ("$g $verb") {
                "cards hit" -> { me.v += draw(); me.out = total(me.v) >= 21; next() }
                "cards stand" -> { me.out = true; next() }
                "cards double" -> me.v.size == 2 && pay(id, me.stake) && run { me.stake *= 2; me.v += draw(); me.out = true; next() }
                "dice roll" -> { roll(me); me.out = me.k == 3; next() }
                "dice keep" -> me.k > 0 && run { me.out = true; next() }
                else -> false
            }
        }

        /** Between games: joining, betting and starting. */
        private fun idle(id: Int, verb: String, a: List<Int>): Boolean {
            val mine = t.bets[id]
            when (verb) {
                "bet" -> {
                    val wheel = g == "wheel"
                    if (g != "cards" && !wheel || a.size != (if (wheel) 2 else 1) || a.last() !in BETS || wheel && a[0] !in 0..3 || !pay(id, a.last())) return false
                    val b = (mine ?: List(if (wheel) 4 else 1) { 0 }).toMutableList()
                    b[if (wheel) a[0] else 0] += a.last()
                    t.bets[id] = b
                }
                "back", "out" -> { if ((verb == "back") != (g == "cards" || g == "wheel") || mine == null) return false; earn(id, mine.sum()); t.bets.remove(id) }
                "in" -> return join(id)
                "deal", "spin", "start" -> {
                    if (verb != when (g) { "cards" -> "deal"; "wheel" -> "spin"; else -> "start" }) return false
                    if (mine == null && !join(id)) return false
                    begin()
                }
                else -> return false
            }
            return true
        }

        private fun join(id: Int): Boolean {
            if (g == "cards" || g == "wheel" || id in t.bets || g == "dice" && !pay(id, ANTE)) return false
            t.bets[id] = if (g == "dice") listOf(ANTE) else emptyList()
            return true
        }

        private fun begin() {
            t.seats.clear(); t.up.clear()
            t.bets.forEach { (id, b) -> t.seats += Seat(id, b.sum()) }
            t.on = true
            when (g) {
                "cards" -> {
                    t.house.clear(); t.house += draw()
                    repeat(2) { for (x in t.seats) x.v += draw() }
                    for (x in t.seats) x.out = total(x.v) == 21
                    t.bets.clear(); next()
                }
                "wheel" -> {
                    val seg = r.nextInt(WHEEL.size); val spins = t.house.getOrElse(1) { 0 }
                    t.house.clear(); t.house += seg; t.house += spins + 1
                    for (x in t.seats) { x.v += t.bets.getValue(x.id); x.won = x.v[WHEEL[seg]] * returns(WHEEL[seg]); earn(x.id, x.won) }
                    t.on = false
                }
                "dice" -> { t.house.clear(); t.up += ANTE * (t.seats.size + 1); t.turn = t.seats[0].id }
                "feed" -> feedRound(1)
                "pairs" -> { t.house.clear(); t.house += (0..15).shuffled(r); t.turn = t.seats[0].id }
            }
            t.bets.clear()
        }

        /** The hidden dealer's card is simply not dealt yet, so every card comes from those nobody can see. */
        private fun draw(): Int { val seen = t.house + t.seats.flatMap { it.v }; return ((0..51) - seen.toSet()).random(r) }
        private fun dice() = List(3) { r.nextInt(1, 7) }
        private fun roll(x: Seat) { x.v.clear(); x.v += dice(); x.k++ }
        private fun pay(id: Int, n: Int): Boolean { if (s.chips(id) < n) return false; s.chips[id] = s.chips(id) - n; return true }
        private fun earn(id: Int, n: Int) { s.chips[id] = (s.chips(id) + n).coerceAtMost(MAX_CHIPS) }

        /** cards and dice: seats finish in order, then the house plays. */
        private fun next(): Boolean {
            t.turn = t.seats.firstOrNull { !it.out }?.id ?: -1
            if (t.turn < 0) { if (g == "cards") dealer() else houseDice(); for (x in t.seats) earn(x.id, x.won); t.on = false }
            return true
        }

        private fun dealer() {
            val standing = t.seats.filter { total(it.v) <= 21 }
            if (standing.isNotEmpty()) while (total(t.house) < 17) t.house += draw()
            val d = total(t.house)
            for (x in standing) x.won = x.stake * when {
                natural(t.house) -> if (natural(x.v)) 1 else 0
                natural(x.v) -> 3
                d > 21 || total(x.v) > d -> 2
                total(x.v) == d -> 1
                else -> 0
            }
        }

        /** The house has the same three rolls and stops as soon as it is ahead. Players win ties. */
        private fun houseDice() {
            val best = t.seats.maxOf { diceScore(it.v) }
            for (i in 1..3) { t.house.clear(); t.house += dice(); if (diceScore(t.house) > best) return }
            val winners = t.seats.filter { diceScore(it.v) == best }
            for (x in winners) x.won = t.up[0] / winners.size / 5 * 5
        }

        private fun feedRound(n: Int) {
            val delay = r.nextInt(1200, 4500)
            t.house.clear(); t.house += n; t.house += delay
            t.house += if (delay > 2200 && r.nextBoolean()) r.nextInt(600, delay - 800) else 0
            for (x in t.seats) { x.out = false; x.won = 0; x.v.clear() }
            t.turn = -1
        }

        private fun feed(id: Int, verb: String, a: List<Int>): Boolean {
            if (verb == "next") { if (a.isNotEmpty() || t.awaited.isNotEmpty()) return false; feedRound(t.house[0] + 1); return true }
            val me = t.seat(id)
            if (verb != "tap" || a.size != 1 || a[0] < -2 || me == null || me.out) return false
            // Nobody reacts in under 80 ms, that was a guess
            me.v += when { a[0] == -2 || a[0] > openMs(t.house[0]) -> -2; a[0] < 80 -> -1; else -> a[0] }
            me.out = true
            feedDone()
            return true
        }

        private fun feedDone() {
            if (t.awaited.isNotEmpty()) return
            val best = t.seats.map { it.v[0] }.filter { it >= 0 }.minOrNull()
            for (x in t.seats) if (x.v[0] == best) { x.k++; x.won = 1 }
            t.on = t.house[0] < ROUNDS
        }

        private fun flip(me: Seat, i: Int): Boolean {
            if (t.up.size == 2) t.up.clear()
            if (t.house.getOrElse(i) { 100 } >= 100 || i in t.up) return false
            t.up += i
            if (t.up.size < 2) return true
            me.k++
            if (t.house[t.up[0]] / 2 != t.house[i] / 2) { t.turn = after(me); return true }
            me.v += t.house[i] / 2
            for (u in t.up) t.house[u] += 100
            t.up.clear()
            if (t.house.all { it >= 100 }) { t.on = false; t.turn = -1 }
            return true
        }
        private fun after(x: Seat) = t.seats[(t.seats.indexOf(x) + 1) % t.seats.size].id

        private fun nudge(): Boolean {
            if (g == "feed") { t.awaited.forEach(::drop); return true }
            val x = t.seat(t.turn) ?: return false
            when (g) {
                "cards" -> { x.out = true; next() }
                "dice" -> { if (x.k == 0) roll(x); x.out = true; next() }
                // Skipped once, then out of the game, so a phone left on a table can't hold it forever
                "pairs" -> if (++x.skips > 1 || t.seats.size == 1) drop(x.id) else { if (t.up.size == 1) t.up.clear(); t.turn = after(x) }
            }
            return true
        }

        private fun drop(id: Int) {
            val i = t.seats.indexOfFirst { it.id == id }
            if (i < 0) return
            val x = t.seats.removeAt(i)
            if (!t.on) return
            if (t.seats.isEmpty()) { t.on = false; t.turn = -1; t.house.clear(); t.up.clear(); return }
            when (g) {
                "cards", "dice" -> next()
                "feed" -> if (!x.out) feedDone()
                "pairs" -> if (t.turn == id) { if (t.up.size == 1) t.up.clear(); t.turn = t.seats[i % t.seats.size].id }
            }
        }
    }
}
