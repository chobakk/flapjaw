package com.flapjaw.game.mini

import com.flapjaw.game.model.Player
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.random.Random

@RunWith(RobolectricTestRunner::class)
class MiniRulesTest {
    private fun people(vararg ids: Int) = ids.map { Player(it, "P$it", 0, "d") }
    private var seed = 1L
    /** Plays a move that must be allowed. "#" stands for the table's n. */
    private fun String.play(id: Int, move: String, ps: List<Player>, seed: Long = this@MiniRulesTest.seed++): String {
        val r = MiniRules.apply(this, id, move.replace("#", table(move.substringBefore(' ')).n.toString()), ps, seed)
        assertNotSame("$id: $move refused in $this", this, r)
        return r
    }
    private fun String.refuses(id: Int, move: String, ps: List<Player>) =
        assertSame("$id: $move allowed in $this", this, MiniRules.apply(this, id, move.replace("#", table(move.substringBefore(' ')).n.toString()), ps, 5))
    private fun String.table(g: String) = MiniState.parse(this).tables.getValue(g)
    private fun String.chips(id: Int) = MiniState.parse(this).chips(id)

    @Test fun totals() {
        assertEquals(21, MiniRules.total(listOf(0, 12))); assertTrue(MiniRules.natural(listOf(0, 12)))
        assertEquals(12, MiniRules.total(listOf(0, 13))); assertEquals(21, MiniRules.total(listOf(0, 9, 10)))
        assertEquals(30, MiniRules.total(listOf(9, 10, 11)))
        assertEquals(33, MiniRules.diceScore(listOf(6, 6, 6))); assertEquals(18, MiniRules.diceScore(listOf(6, 1, 6))); assertEquals(6, MiniRules.diceScore(listOf(1, 2, 3)))
    }

    @Test fun wheelIsFair() { for (k in 0..3) assertEquals(24, MiniRules.returns(k) * MiniRules.WHEEL.count { it == k }) }

    @Test fun refusesNonsense() {
        val ps = people(1, 2)
        for (m in listOf("", " ", "cards", "cards bet", "cards bet 7", "cards bet -5", "cards bet 5 5", "cards bet 99999999999", "cards deal", "cards hit 0", "cards back", "cards in", "cards nudge 0", "wheel bet 4 5",
            "wheel bet -1 5", "wheel spin", "wheel deal", "dice bet 5", "dice roll 0", "dice out", "feed tap 300", "feed next", "feed bet 5", "feed nudge 0", "pairs flip 0 0", "poker in", "cards bet x", "x".repeat(5000)))
            assertSame(m, "", MiniRules.apply("", 1, m, ps, 1))
        assertSame("", MiniRules.apply("", 9, "cards bet 5", ps, 1))
        val s = "".play(1, "cards bet 50", ps).play(1, "cards bet 50", ps)
        s.refuses(1, "cards bet 5", ps); s.refuses(2, "cards deal", ps)
        assertEquals(0, s.chips(1)); assertEquals(100, s.play(1, "cards back", ps).chips(1))
    }

    @Test fun cardsPayouts() {
        val ps = people(1, 2); val seen = HashSet<Int>()
        for (i in 0 until 600L) {
            var s = "".play(1, "cards bet 10", ps, i).play(2, "cards bet 10", ps, i).play(1, "cards deal", ps, i)
            var k = 0L
            while (s.table("cards").on) {
                val t = s.table("cards"); assertEquals("dealer hides the second card", 1, t.house.size)
                assertEquals(0, t.seats.sumOf { it.won })
                s = s.play(t.turn, if (MiniRules.total(t.seat(t.turn)!!.v) < 16) "cards hit #" else "cards stand #", ps, i * 100 + k++)
            }
            val t = s.table("cards"); val d = MiniRules.total(t.house)
            val all = t.house + t.seats.flatMap { it.v }; assertEquals(all.size, all.toSet().size)
            if (t.seats.any { MiniRules.total(it.v) <= 21 }) assertTrue(d >= 17)
            for (x in t.seats) {
                val m = MiniRules.total(x.v); val nat = MiniRules.natural(x.v); val dn = MiniRules.natural(t.house)
                val want = when { m > 21 -> 0; nat && dn -> 10; nat -> 30; dn -> 0; d > 21 -> 20; m > d -> 20; m == d -> 10; else -> 0 }
                assertEquals(want, x.won); assertEquals(90 + want, s.chips(x.id)); seen += want
            }
        }
        assertEquals(setOf(0, 10, 20, 30), seen)
    }

    @Test fun doubleTakesOneCard() {
        val ps = people(1); var i = 0L
        while (true) {
            val s = "".play(1, "cards bet 25", ps, i).play(1, "cards deal", ps, i); i++
            if (!s.table("cards").on) continue
            val e = s.play(1, "cards double #", ps, i); val t = e.table("cards")
            assertFalse(t.on); assertEquals(3, t.seats[0].v.size); assertEquals(50, t.seats[0].stake); assertEquals(50 + t.seats[0].won, e.chips(1)); return
        }
    }

    @Test fun staleAndDoubleTapsDoNothing() {
        val ps = people(1, 2); var i = 0L; var s: String
        do { s = "".play(1, "cards bet 5", ps, i).play(2, "cards bet 5", ps, i).play(1, "cards deal", ps, i); i++ } while (s.table("cards").turn != 1)
        val n = s.table("cards").n
        s.refuses(2, "cards stand $n", ps); s.refuses(1, "cards nudge $n", ps); s.refuses(1, "cards bet 5", ps)
        s = MiniRules.apply(s, 1, "cards stand $n", ps, 1)
        s.refuses(1, "cards stand $n", ps); s.refuses(2, "cards stand $n", ps); s.refuses(1, "cards nudge $n", ps)
    }

    @Test fun wheelPays() {
        val ps = people(1, 2); val kinds = HashSet<Int>()
        for (i in 0 until 300L) {
            val s = "".play(1, "wheel bet 0 10", ps, i).play(1, "wheel bet 3 5", ps, i).play(2, "wheel bet 1 5", ps, i).play(2, "wheel spin", ps, i)
            val t = s.table("wheel"); val k = MiniRules.WHEEL[t.house[0]]; kinds += k
            assertEquals(85 + when (k) { 0 -> 20; 3 -> 60; else -> 0 }, s.chips(1)); assertEquals(95 + if (k == 1) 20 else 0, s.chips(2))
            assertTrue(t.bets.isEmpty()); assertFalse(t.on)
        }
        assertEquals(4, kinds.size)
    }

    @Test fun diceOnlyLastRollCounts() {
        val ps = people(1, 2); var house = 0; var split = 0
        for (i in 0 until 800L) {
            var s = "".play(2, "dice in", ps, i).play(1, "dice start", ps, i)
            s.refuses(2, "dice keep #", ps)
            s = s.play(2, "dice roll #", ps, i).play(2, "dice roll #", ps, i + 1).play(2, "dice keep #", ps, i)
            repeat(3) { k -> s = s.play(1, "dice roll #", ps, i + 7 + k) }
            val t = s.table("dice"); assertFalse(t.on)
            val best = t.seats.maxOf { MiniRules.diceScore(it.v) }; val won = t.seats.sumOf { it.won }
            if (MiniRules.diceScore(t.house) > best) { assertEquals(0, won); house++ } else {
                val w = t.seats.filter { it.won > 0 }; assertTrue(w.all { MiniRules.diceScore(it.v) == best })
                assertEquals(30, won); if (w.size == 2) split++
            }
            assertEquals(180 + won, s.chips(1) + s.chips(2))
        }
        assertTrue(house > 100); assertTrue(split > 5)
    }

    @Test fun feedRounds() {
        val ps = people(1, 2, 3)
        var s = "".play(1, "feed in", ps).play(2, "feed in", ps).play(3, "feed start", ps)
        s.refuses(1, "feed next", ps); s.refuses(1, "feed tap -3", ps)
        s = s.play(1, "feed tap 300", ps); s.refuses(1, "feed tap 200", ps)
        s = s.play(2, "feed tap 250", ps).play(3, "feed tap 20", ps)
        assertEquals(listOf(0, 1, 0), s.table("feed").seats.map { it.k }); assertEquals(-1, s.table("feed").seat(3)!!.v[0])
        s = s.play(3, "feed next", ps); assertEquals(2, s.table("feed").house[0])
        s = s.play(1, "feed tap 5000", ps); assertEquals(-2, s.table("feed").seat(1)!!.v[0])
        // 2 and 3 never answer: 1 moves on without them and finishes the match alone
        s = s.play(1, "feed nudge #", ps); assertEquals(listOf(1), s.table("feed").seats.map { it.id })
        for (r in 3..5) s = s.play(1, "feed next", ps).play(1, "feed tap 200", ps)
        assertFalse(s.table("feed").on); assertEquals(3, s.table("feed").seats[0].k); assertEquals(100, s.chips(1))
    }

    @Test fun pairsToTheEnd() {
        val ps = people(1, 2); var s = "".play(2, "pairs in", ps).play(1, "pairs start", ps)
        val h = s.table("pairs").house; assertEquals((0..15).toSet(), h.toSet())
        val first = h.indexOf(0); val other = h.indexOf(5)
        s = s.play(2, "pairs flip $first #", ps); s.refuses(2, "pairs flip $first #", ps); s.refuses(2, "pairs flip 16 #", ps); s.refuses(2, "pairs flip -1 #", ps)
        s = s.play(2, "pairs flip $other #", ps); assertEquals(1, s.table("pairs").turn); assertEquals(2, s.table("pairs").up.size)
        for (f in 0..7) { s = s.play(1, "pairs flip ${h.indexOf(f * 2)} #", ps).play(1, "pairs flip ${h.indexOf(f * 2 + 1)} #", ps); if (f < 7) assertEquals(1, s.table("pairs").turn) }
        val t = s.table("pairs"); assertFalse(t.on); assertEquals((0..7).toList(), t.seat(1)!!.v); assertEquals(8, t.seat(1)!!.k)
    }

    @Test fun leaverMidHand() {
        val ps = people(1, 2, 3); var i = 0L; var s: String
        do { s = "".play(1, "cards bet 5", ps, i).play(2, "cards bet 5", ps, i).play(3, "cards bet 5", ps, i).play(1, "cards deal", ps, i); i++ } while (s.table("cards").turn != 1)
        val left = s.play(3, "cards nudge #", people(2, 3))
        assertFalse(left.table("cards").seats.any { it.id == 1 }); assertNotEquals(1, left.table("cards").turn); assertFalse(1 in MiniState.parse(left).chips)
        assertEquals(100, left.play(1, "wheel bet 0 5", ps).chips(1) + 5)
        // A leaver's dice money stays in the pot
        s = "".play(1, "dice in", ps).play(2, "dice start", ps).play(1, "dice roll #", ps)
        s = s.play(2, "dice nudge #", people(2)); assertEquals(30, s.table("dice").up[0]); assertEquals(2, s.table("dice").turn)
        // The last player leaving closes the game
        s = "".play(1, "pairs start", ps); s = s.play(2, "pairs nudge #", people(2, 3)); assertFalse(s.table("pairs").on)
        s.play(2, "pairs start", people(2, 3))
    }

    @Test fun brokeGetsFreshChips() {
        val ps = people(1)
        for (i in 0 until 50L) {
            val s = "".play(1, "wheel bet 3 50", ps, i).play(1, "wheel bet 3 50", ps, i).play(1, "wheel spin", ps, i)
            if (s.table("wheel").seats[0].won == 0) { assertEquals(100, s.chips(1)); assertEquals(1, MiniState.parse(s).refills[1]); return }
        }
        fail()
    }

    /** Random moves, sensible and not, with people coming and going. */
    @Test fun fuzz() {
        var biggest = 0; val games = MiniState.GAMES
        for (run in 0 until 60) {
            val r = Random(run); var s = ""; var ids = (1..8).filter { r.nextInt(3) > 0 }.ifEmpty { listOf(1) }; var nextId = 9
            repeat(700) {
                if (r.nextInt(40) == 0 && ids.size > 1) ids = ids - ids.random(r)
                if (r.nextInt(40) == 0 && ids.size < 8) ids = ids + nextId++
                val ps = people(*ids.toIntArray()); val old = MiniState.parse(s); val g = games.random(r); val t = old.tables.getValue(g)
                val id = if (r.nextInt(3) > 0 && t.turn in ids) t.turn else (ids + 777).random(r)
                val verb = listOf("bet", "back", "deal", "hit", "stand", "double", "spin", "in", "out", "start", "roll", "keep", "tap", "next", "flip", "nudge").random(r)
                val arg = when (verb) { "bet" -> if (g == "wheel") " ${r.nextInt(-1, 5)} ${listOf(5, 10, 25, 50, 7).random(r)}" else " ${listOf(5, 10, 25, 50, -5).random(r)}"
                    "tap" -> " ${r.nextInt(-3, 1600)}"; "flip" -> " ${r.nextInt(-1, 17)} ${t.n}"; "hit", "stand", "double", "roll", "keep", "nudge" -> " ${t.n - r.nextInt(8) / 7}"; else -> "" }
                val new = MiniRules.apply(s, id, "$g $verb$arg", ps, r.nextLong())
                if (id == 777) assertSame(s, new)
                if (new === s) return@repeat
                val now = MiniState.parse(new); biggest = maxOf(biggest, new.length)
                assertEquals("reading back what was written", new, now.toString())
                assertEquals(ids.toSet(), now.chips.keys)
                for (x in ids) {
                    val had = old.chips(x) + old.staked(x); val has = now.chips(x) + now.staked(x)
                    assertTrue(now.chips(x) >= 0 && now.chips(x) % 5 == 0)
                    if ((now.refills[x] ?: 0) > (old.refills[x] ?: 0)) { assertEquals(100, now.chips(x)); continue }
                    // Chips only change hands when a game ends, and then by exactly what the table shows
                    val change = listOf("cards", "wheel", "dice").sumOf { q ->
                        val a = old.tables.getValue(q); val b = now.tables.getValue(q); val seat = b.seat(x)
                        val ended = seat != null && !b.on && (a.on || q == "wheel" && a.house != b.house || q == "cards" && b.n > a.n && verb == "deal")
                        if (ended) seat!!.won - seat.stake else 0
                    }
                    assertEquals("$g $verb by $id: $s -> $new", had + change, has)
                }
                for ((q, b) in now.tables) {
                    if (b.on) assertTrue("$q waits for nobody", b.seats.isNotEmpty() && (b.awaited.isNotEmpty() || q == "feed"))
                    if (b.turn >= 0) assertNotNull(b.seat(b.turn))
                    if (q == "cards" && b.on) assertEquals(1, b.house.size)
                }
                s = new
            }
            // One newcomer can always clear every table alone
            val ps = people(*(ids + 500).toIntArray())
            for (g in games) { var k = 0; while (s.table(g).on) { assertTrue("$g stuck", k++ < 40); s = s.play(500, if (s.table(g).awaited.isEmpty()) "$g next" else "$g nudge #", ps) } }
        }
        assertTrue("state is $biggest", biggest in 500..8000); println("biggest state $biggest")
    }
}
