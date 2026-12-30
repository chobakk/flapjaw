package com.flapjaw.game.play

import com.flapjaw.game.model.*
import com.flapjaw.game.ui.ballot
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.random.Random

/** roles with n lines each, the first role speaking last */
internal fun clip(id: String, roles: Int, lengthMs: Int = 1_000, kind: ClipKind = ClipKind.DRAWN) =
    Clip(id, id, "", lengthMs, List(roles) { r -> Role("r$r", "", 0, listOf(Cue((roles - r) * 100, (roles - r) * 100 + 80 + r))) }, kind)

// Needs nothing from Android, but Kotlin's Random would load the raw android.os.Build and spoil it for the Robolectric tests after this one.
@RunWith(RobolectricTestRunner::class)
class EngineTest {
    private val book = listOf(clip("a2", 2), clip("b2", 2), clip("c3", 3), clip("d3", 3), clip("e4", 4), clip("f4", 4))
    private val modes = GameMode.values().flatMap { m -> RecordMode.values().map { m to it } }

    private fun room(n: Int, rules: Rules = Rules(), clips: List<Clip> = book, seed: Int = 1) = Engine("host", "ABCD", { clips }, Random(seed), { s, id, m, _, _ -> if (m == "bad") error("bad") else "$s$id$m;" }).also { e ->
        // two people on the host's phone, then one phone each
        repeat(n) { e.add(if (it < 2) "host" else "p$it", "P$it") }
        e.setRules(rules)
    }
    private fun Engine.parts() = state.films.flatMap { it.parts }
    private fun Engine.submitAll() { var guard = 0; while (state.phase == Phase.RECORDING) { val p = state.part(state.openParts[0])!!; assertTrue(submit(state.player(p.playerId)!!.device, p.id)); assertTrue(guard++ < 20) } }
    private fun Engine.voteAll() { for (p in state.players) state.votesFor(p.id).firstOrNull()?.let { vote(p.device, p.id, it) } }

    @Test fun everyoneGetsOnePartInParty() {
        for (n in 1..8) for (seed in 0..30) {
            val e = room(n, Rules(rounds = 5), seed = seed)
            repeat(5) {
                e.advance()
                assertEquals(Phase.CASTING, e.state.phase)
                assertEquals((1..n).toList(), e.parts().map { it.playerId }.filter { it > 0 }.sorted())
                assertEquals("only one person alone needs a mumbled role", if (n == 1) 1 else 0, e.parts().count { it.playerId < 0 })
                assertEquals("no film twice in a round", e.state.films.size, e.state.films.map { it.clipId }.distinct().size)
                assertTrue(e.parts().all { (it.playerId > 0) == it.note.startsWith("note.") })
                e.startRecording(); e.submitAll(); e.showFilm(0); e.openVoting()
                assertEquals("two people have nobody else to vote for", if (n < 3) Phase.RESULTS else Phase.VOTING, e.state.phase)
                e.voteAll(); assertEquals(Phase.RESULTS, e.state.phase)
                assertEquals(if (n < 3) 0 else n, e.state.tally.values.sum())
                assertTrue(e.state.tally.keys.all { id -> e.state.part(id) != null })
            }
            e.advance(); assertEquals(Phase.FINAL, e.state.phase)
            assertEquals(if (n < 3) 0 else n * 5, e.state.players.sumOf { it.score })
            e.advance(); assertEquals(Phase.LOBBY, e.state.phase); assertEquals(0, e.state.players.sumOf { it.score })
        }
    }

    /** Two people start a VERSUS game, which nobody can judge; someone who walks in later can. */
    @Test fun lateGuestCanVoteInADuel() {
        val e = room(2, Rules(mode = GameMode.VERSUS)); e.advance(); e.startRecording(); e.submitAll()
        val late = e.add("p9", "Late"); e.openVoting(); assertEquals(Phase.VOTING, e.state.phase)
        assertEquals(e.state.votesFor(late), e.state.ballot().map { it.id })
    }

    @Test fun theFirstFilmIsActed() {
        val clips = book + listOf(clip("star3", 3), clip("star4", 4))
        for (mode in GameMode.values()) for (n in 1..8) for (seed in 0..20) {
            val e = Engine("host", "", { clips }, Random(seed), star = { it.id.startsWith("star") }); repeat(n) { e.add("host", "P$it") }; e.setRules(Rules(mode = mode)); e.advance()
            assertTrue("$mode $n", e.state.films.any { it.clipId.startsWith("star") })
            assertEquals((1..n).toList().size.takeIf { mode == GameMode.PARTY } ?: e.parts().count { it.playerId > 0 }, e.parts().count { it.playerId > 0 })
        }
    }

    @Test fun puppetsSpeakForTheirOwnColour() {
        val c = Clip("star", "", "", 1000, List(3) { Role("r$it", "", com.flapjaw.game.ui.C.PLAYERS[2 - it], listOf(Cue(100, 200))) })
        for (seed in 0..20) { val e = Engine("host", "", { listOf(c) }, Random(seed), star = { true }); repeat(3) { e.add("host", "P$it") }; e.advance(); assertEquals(listOf(3, 2, 1), e.parts().map { it.playerId }) }
    }

    @Test fun freshClipsComeFirst() {
        for (seed in 0..20) {
            val e = room(2, Rules(rounds = 4), listOf(clip("a", 2), clip("b", 2), clip("c", 2), clip("d", 2)), seed)
            val seen = List(4) { e.advance(); val id = e.state.films.single().clipId; e.startRecording(); e.submitAll(); e.openVoting(); e.voteAll(); id }
            assertEquals(4, seen.distinct().size)
        }
    }

    @Test fun pickedClipsAllPlayInOrder() {
        val e = room(2, Rules(rounds = 3, clipIds = listOf("d3", "b2", "a2", "gone")))
        val seen = List(3) { e.advance(); val f = e.state.films.single(); e.startRecording(); e.submitAll(); e.openVoting(); e.voteAll(); f }
        assertEquals(setOf("d3", "b2", "a2"), seen.map { it.clipId }.toSet())
        assertEquals(1, seen.first { it.clipId == "d3" }.parts.count { it.playerId < 0 })
        // One picked clip and too many people: play it more than once rather than leave someone out
        val many = room(7, Rules(clipIds = listOf("c3"))); many.advance()
        assertEquals(3, many.state.films.size); assertEquals(2, many.parts().count { it.playerId < 0 })
        assertTrue(many.state.films.all { f -> f.parts.any { it.playerId > 0 } })
    }

    @Test fun duelsRotateAndShareTheHelpers() {
        for (n in 2..8) for (seed in 0..20) {
            val rounds = 6
            val e = room(n, Rules(rounds = rounds, mode = GameMode.VERSUS), seed = seed); val fought = HashMap<Int, Int>()
            repeat(rounds) {
                e.advance()
                val (a, b) = e.state.films
                assertEquals(a.clipId, b.clipId); assertEquals(a.duelRole, b.duelRole)
                val rivals = listOf(a, b).map { it.parts[it.duelRole].playerId }
                assertEquals(2, rivals.distinct().size); rivals.forEach { fought[it] = (fought[it] ?: 0) + 1 }
                val help = a.parts.filter { it.role != a.duelRole }
                assertEquals(help.map { it.playerId to it.note }, b.parts.filter { it.role != b.duelRole }.map { it.playerId to it.note })
                val helpers = help.map { it.playerId }.filter { it > 0 }
                assertEquals(helpers.distinct(), helpers); assertTrue(helpers.none { it in rivals })
                assertEquals(minOf(n - 2, a.parts.size - 1), helpers.size)
                e.startRecording()
                assertEquals(2 + helpers.size, e.state.openParts.size)
                e.submitAll()
                assertTrue(e.parts().all { it.done == it.playerId > 0 })
                e.openVoting()
                for (p in e.state.players) assertEquals(n > 2 && p.id in rivals, e.state.votesFor(p.id).isEmpty())
                e.voteAll(); assertEquals(Phase.RESULTS, e.state.phase)
                assertEquals(n - 2, e.state.tally.values.sum())
            }
            assertTrue("$n $fought", fought.values.max() - (1..n).minOf { fought[it] ?: 0 } <= 1)
        }
    }

    @Test fun oneOpenPartAtATimeInTurns() {
        val e = room(4, Rules(recordMode = RecordMode.IN_TURNS, clipIds = listOf("e4"))); e.advance(); e.startRecording()
        val order = ArrayList<Int>()
        while (e.state.phase == Phase.RECORDING) { val p = e.state.part(e.state.openParts.single())!!; order += p.role; e.submit(e.state.player(p.playerId)!!.device, p.id) }
        assertEquals("last role speaks first in this clip", listOf(3, 2, 1, 0), order)
    }

    @Test fun timingIsKeptOnlyWhenTheRuleIsOn() {
        for (on in listOf(true, false)) { val e = room(4, Rules(mode = GameMode.VERSUS, timing = on)); e.advance(); e.startRecording()
            for (id in e.state.openParts) { val p = e.state.part(id)!!; e.submit(e.state.player(p.playerId)!!.device, id, 40 + p.playerId) }
            for (p in e.parts()) assertEquals("one recording, one number, in both films", if (on && p.playerId > 0) 40 + p.playerId else -1, p.timing); val before = e.state.players.map { it.score }
            e.openVoting(); e.voteAll(); assertEquals("points come from votes only", e.state.tally.values.sum(), e.state.players.sumOf { it.score } - before.sum()) }
    }

    @Test fun turnsPassOverLostPhones() {
        val e = room(4, Rules(recordMode = RecordMode.IN_TURNS, clipIds = listOf("e4"))); e.advance(); e.startRecording()
        val lost = e.state.players.last()
        val hers = e.parts().first { it.playerId == lost.id }
        e.phoneConnected(lost.device, false)
        repeat(3) { val p = e.state.part(e.state.openParts.single())!!; assertNotEquals(hers.id, p.id); assertTrue(e.submit(e.state.player(p.playerId)!!.device, p.id)) }
        assertEquals(Phase.RECORDING, e.state.phase); assertEquals(listOf(hers.id), e.state.openParts)
        e.phoneConnected(lost.device, true); assertTrue(e.submit(lost.device, hers.id)); assertEquals(Phase.PREMIERE, e.state.phase)
    }

    @Test fun skippingTakesTheLostOnesFirst() {
        val e = room(4, Rules(clipIds = listOf("e4"))); e.advance(); e.startRecording()
        e.phoneConnected("p3", false); e.skipWaiting()
        assertEquals(Phase.RECORDING, e.state.phase); assertEquals(3, e.state.openParts.size)
        assertEquals(-1, e.parts().single { it.playerId < 0 }.playerId)
        e.skipWaiting(); assertEquals(Phase.PREMIERE, e.state.phase)
        e.openVoting(); assertEquals("nobody recorded, nobody to vote for", Phase.RESULTS, e.state.phase)
    }

    @Test fun phonesOnlyActForTheirOwn() {
        val e = room(4, Rules(clipIds = listOf("e4")))
        e.rename("p2", 1, "Hacked"); e.remove("p2", 1); e.chat("p2", 1, "hi"); e.mini("p2", 1, "x")
        assertEquals("P0", e.state.player(1)!!.name); assertTrue(e.state.chat.isEmpty()); assertEquals("", e.state.mini)
        e.advance(); e.startRecording()
        val mine = e.parts().first { it.playerId == 1 }
        assertFalse(e.submit("p2", mine.id)); assertFalse(e.submit("host", 999)); assertTrue(e.submit("host", mine.id)); assertFalse(e.submit("host", mine.id))
        e.submitAll(); e.openVoting()
        val s = e.state
        e.vote("p2", 1, s.votesFor(1)[0]); e.vote("host", 1, mine.id); e.vote("host", 1, 999); assertSame(s, e.state)
        e.vote("host", 1, s.votesFor(1)[0]); e.vote("host", 1, s.votesFor(1)[1]); assertEquals(listOf(1), e.state.voted)
    }

    @Test fun textIsBounded() {
        val e = room(1)
        repeat(70) { e.chat("host", 1, "$it\n" + "é".repeat(500)) }
        assertEquals(50, e.state.chat.size); assertTrue(e.state.chat.last().text.startsWith("69 é")); assertTrue(e.state.chat.all { it.text.length <= MAX_CHAT })
        assertEquals(-1, e.add("p", " \n ")); val cut = e.add("p", "x".repeat(15) + "😀"); assertEquals("x".repeat(15), e.state.player(cut)!!.name)
        assertEquals(-1, e.add("p", "x", 1)); assertEquals(-1, e.add("p", "x", -4)); assertEquals(77, e.add("p", "x", 77))
        repeat(9) { e.add("q", "q") }; assertEquals(8, e.state.players.size); assertEquals(8, e.state.players.map { it.color }.distinct().size)
        e.mini("host", 1, "ok"); e.mini("host", 1, "bad"); e.mini("host", 1, "x".repeat(5000)); assertEquals("1ok;", e.state.mini)
    }

    @Test fun notesDoNotRepeatUntilUsedUp() {
        val e = room(8, Rules(rounds = 5)); val seen = ArrayList<String>()
        repeat(5) { e.advance(); seen += e.parts().map { it.note }; e.startRecording(); e.submitAll(); e.openVoting(); e.voteAll() }
        assertEquals(40, seen.size); assertEquals(40, seen.distinct().size)
        val off = room(4, Rules(secretNotes = false)); off.advance(); assertTrue(off.parts().all { it.note == "" })
    }

    @Test fun hostSwapsRoles() {
        val e = room(4, Rules(casting = Casting.HOST, mode = GameMode.VERSUS, clipIds = listOf("f4"))); e.advance()
        val f = e.state.films; val a = f[0].parts[f[0].duelRole]
        val help = f[0].parts.first { it.role != a.role && it.playerId > 0 }
        val empty = f[0].parts.first { it.playerId < 0 }
        e.assign(a.id, help.playerId)
        assertEquals(help.playerId, e.state.part(a.id)!!.playerId)
        assertEquals("the helper is swapped in both films", listOf(a.playerId, a.playerId), e.state.twins(help.id).map { it.playerId })
        e.assign(empty.id, a.playerId)
        assertEquals(listOf(a.playerId, a.playerId), e.state.twins(empty.id).map { it.playerId }); assertTrue(e.state.part(empty.id)!!.note != "")
        assertEquals(listOf(-1, -1), e.state.twins(help.id).map { it.playerId }); assertEquals("", e.state.part(help.id)!!.note)
        val s = e.state; e.assign(a.id, 99); e.assign(999, 1); assertSame(s, e.state)
        val random = room(4); random.advance(); val r = random.state; random.assign(random.parts()[0].id, random.parts()[1].playerId); assertSame(r, random.state)
    }

    @Test fun leaversKeepWhatTheyRecorded() {
        val e = room(4, Rules(clipIds = listOf("e4"))); e.advance(); e.startRecording()
        val p = e.parts().first { it.playerId == 4 }; e.submit("p3", p.id)
        e.phoneLeft("p3"); e.phoneLeft("p2")
        assertNotNull(e.state.player(4)); assertNull(e.state.player(3)); assertEquals(4, e.state.part(p.id)!!.playerId)
        e.submitAll(); e.openVoting(); e.vote("host", 1, p.id); e.vote("host", 2, p.id)
        assertEquals(Phase.RESULTS, e.state.phase); assertEquals(2, e.state.player(4)!!.score)
        e.advance(); assertNull(e.state.player(4)); assertEquals(setOf(1, 2), e.parts().map { it.playerId }.filter { it > 0 }.toSet())
    }

    /** Random phones drop, come back and leave at random moments; pressing on always reaches the end. */
    @Test fun neverGetsStuck() {
        for ((mode, record) in modes) for (n in 1..8) for (seed in 0 until 60) {
            val rnd = Random(seed * 100 + n)
            val e = room(n, Rules(rounds = 3, mode = mode, recordMode = record, casting = if (seed % 2 == 0) Casting.HOST else Casting.RANDOM), if (seed % 3 == 0) book + clip("v1", 1) + clip("v5", 5) else book, seed)
            var steps = 0
            while (e.state.phase != Phase.FINAL) {
                assertTrue("$mode $record $n $seed stuck in ${e.state}", steps++ < 400)
                val phones = e.state.players.map { it.device }.filter { it != "host" && it.isNotEmpty() }.distinct()
                if (phones.isNotEmpty()) when (rnd.nextInt(12)) {
                    0, 1 -> e.phoneConnected(phones.random(rnd), false)
                    2, 3 -> e.phoneConnected(phones.random(rnd), true)
                    4 -> e.phoneLeft(phones.random(rnd))
                    5 -> e.add("new$steps", "New")
                    6 -> e.remove("host", e.state.players.random(rnd).id.takeIf { it > 2 } ?: 0)
                    7 -> e.state.films.flatMap { it.parts }.randomOrNull(rnd)?.let { e.assign(it.id, e.state.players.random(rnd).id) }
                }
                val s = e.state
                check(s)
                when (s.phase) {
                    Phase.LOBBY, Phase.RESULTS -> e.advance()
                    Phase.CASTING -> e.startRecording()
                    Phase.RECORDING -> {
                        val open = s.openParts.map { s.part(it)!! }.filter { s.player(it.playerId)!!.connected }
                        if (open.isEmpty() || rnd.nextInt(6) == 0) e.skipWaiting() else open.random(rnd).let { assertTrue(e.submit(s.player(it.playerId)!!.device, it.id)) }
                    }
                    Phase.PREMIERE -> if (s.playCount < s.films.size) e.showFilm(s.playCount) else e.openVoting()
                    Phase.VOTING -> { val v = s.players.first { it.connected && it.id !in s.voted && s.votesFor(it.id).isNotEmpty() }; e.vote(v.device, v.id, s.votesFor(v.id).random(rnd)); assertNotSame(s, e.state) }
                    Phase.FINAL -> {}
                }
            }
        }
    }

    private fun check(s: RoomState) {
        for (p in s.films.flatMap { it.parts }) if (p.playerId >= 0) assertNotNull("part without player in $s", s.player(p.playerId)) else assertFalse(p.done)
        assertTrue(s.players.size <= MAX_PLAYERS * 2); assertTrue(s.players.count { it.device.isNotEmpty() } <= MAX_PLAYERS)
        if (s.phase == Phase.RECORDING) assertTrue(s.openParts.isNotEmpty() && s.openParts.all { s.part(it)!!.let { p -> !p.done && p.playerId >= 0 } })
        if (s.rules.recordMode == RecordMode.IN_TURNS) assertTrue(s.openParts.size <= 1)
        if (s.phase >= Phase.PREMIERE) assertTrue(s.films.flatMap { it.parts }.all { it.done || it.playerId < 0 })
    }
}
