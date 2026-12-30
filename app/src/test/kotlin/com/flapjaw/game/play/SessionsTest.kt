package com.flapjaw.game.play

import android.os.Looper
import com.flapjaw.game.Shot
import com.flapjaw.game.audio.FxSlot
import com.flapjaw.game.audio.msToSamples
import com.flapjaw.game.model.*
import com.flapjaw.game.net.*
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import java.io.File
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.nio.ByteBuffer
import java.time.Duration
import kotlin.random.Random

@RunWith(RobolectricTestRunner::class)
class SessionsTest {
    private val cache = createTempDir("play")
    private val video = clip("vid", 3, kind = ClipKind.VIDEO)
    private val videoBytes = Random(5).nextBytes(5_000_000)
    private val drawn = listOf(clip("a2", 2), clip("c3", 3))
    private val open = ArrayList<Session>()
    private val lines = HashMap<String, Socket>()
    private val lan = Lan(RuntimeEnvironment.getApplication())

    private fun wait(what: String, seconds: Int = 20, until: () -> Boolean) {
        val end = System.nanoTime() + seconds * 1_000_000_000L
        while (!until()) { if (System.nanoTime() > end) fail("waited for $what; " + open.joinToString("\n") { "${it.device} ${it.problem} ${it.state}" }); shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(4)); Thread.sleep(2) }
    }

    /** A phone whose "codec" is plain PCM. Only the host has the video clip at first. */
    private fun gear(name: String, host: Boolean = false, key: String = "key-of-$name"): Gear {
        val own = drawn.associateBy { it.id }.toMutableMap(); if (host) own[video.id] = video
        return Gear(name, key, cache, { own.values.toList() }, { own[it] },
            { File(cache, "pack").apply { writeBytes(videoBytes) } }, { f -> assertArrayEquals(videoBytes, f.readBytes()); video.also { own[it.id] = it } },
            { pcm -> ByteBuffer.allocate(pcm.size * 2).also { b -> pcm.forEach { b.putShort(it) } }.array() },
            { b -> require(b.size % 2 == 0); val s = ByteBuffer.wrap(b).asShortBuffer(); ShortArray(s.remaining()) { s.get(it) } })
    }
    private fun host(): Pair<HostSession, () -> Socket> { val hub = Hub(RuntimeEnvironment.getApplication(), "BCDF"); return HostSession(gear("host", true), hub).also { open += it } to { lan.dial(Lan.parse("127.0.0.1:${hub.port}")!!) } }
    private fun guest(name: String, key: String = "key-of-$name", dial: () -> Socket): GuestSession {
        val g = GuestSession(gear(name, key = key)) { _, _ -> dial().also { lines[name] = it } }
        var ready = false; var failed: String? = null
        g.start({ ready = true }, { failed = it }); open += g
        wait("$name to join") { ready || failed != null }
        failed?.let { throw IllegalStateException(it) }
        return g
    }
    private fun same(what: String) = wait("$what everywhere") { open.all { it.state == open[0].state } }

    /** What a player "says": recognisable, one second long. */
    private fun voice(part: Part) = Performance(ShortArray(msToSamples(1_000)) { (part.playerId % 1000 + part.role * 7 + it).toShort() }, listOf(FxSlot("robot", 0.25f)), part.playerId % 90 + 1)
    private fun record(s: Session) {
        for (id in s.state.openParts) { val p = s.state.part(id) ?: continue; if (s.localPlayers.any { it.id == p.playerId }) { wait("clip on ${s.device}") { s.clip(s.state.films[p.film].clipId) != null }; s.submit(id, voice(p)) } }
    }
    private fun voicesArrived(h: Session) {
        val parts = h.state.films.flatMap { it.parts }.filter { it.done }
        wait("voices on all phones") { open.all { s -> !s.loading && s.state == h.state && parts.all { s.performance(it.id) != null } } }
        for (s in open) for (p in parts) { val want = voice(p); val got = s.performance(p.id)!!; assertArrayEquals(want.pcm, got.pcm); assertEquals(want.fx, got.fx) }
        for (s in open) for (p in parts) assertEquals("the same number on every phone", voice(p).timing, s.state.part(p.id)!!.timing)
    }

    /** host with two people, a guest phone with two, another with one */
    private fun wholeGame(h: HostSession, join: (String) -> GuestSession) {
        h.addPlayer("Ana"); h.addPlayer("Bo")
        val a = join("a"); val b = join("b")
        val ids = listOf(a.addPlayer("Cy"), a.addPlayer("Di"), b.addPlayer("Ed"))
        wait("five players") { h.state.players.size == 5 }; assertEquals(ids.toSet(), h.state.players.drop(2).map { it.id }.toSet()); same("players")
        a.chat(ids[0], "hello"); a.renamePlayer(ids[1], "Dee"); b.chat(ids[0], "not mine"); wait("chat") { h.state.chat.isNotEmpty() && h.state.players.any { it.name == "Dee" } }
        a.setRules(Rules(rounds = 9)); a.advance()
        for (record in RecordMode.values()) {
            h.setRules(Rules(rounds = 2, recordMode = record, clipIds = listOf("vid", "a2")))
            repeat(2) { round ->
                h.advance(); assertEquals(round + 1, h.state.round); same("casting"); h.startRecording(); same("recording")
                wait("all parts") { open.forEach { if (h.state.phase == Phase.RECORDING) record(it) }; h.state.phase == Phase.PREMIERE }
                h.state.films.forEach { f -> h.showFilm(f.index); wait("film ${f.index}") { h.state.playCount == f.index + 1 && h.state.filmOnScreen == f.index }; voicesArrived(h) }
                h.openVoting(); same("voting")
                open.forEach { s -> s.localPlayers.forEach { p -> s.state.votesFor(p.id).firstOrNull()?.let { s.vote(p.id, it) } } }
                wait("results") { h.state.phase == Phase.RESULTS }; same("results")
                assertEquals(5, h.state.tally.values.sum())
            }
            h.advance(); assertEquals(Phase.FINAL, h.state.phase); same("final"); h.advance()
        }
        b.leave(); open -= b; wait("b is gone") { h.state.players.size == 4 }
        h.leave(); wait("a hears it") { a.problem == "play.hostLeft" }
    }

    @Test fun wholeGame() { val (h, dial) = host(); wholeGame(h) { guest(it, dial = dial) } }

    @Test fun lostLine() {
        val (h, dial) = host()
        h.addPlayer("Ana"); val a = guest("a", dial = dial); val id = a.addPlayer("Cy"); wait("Cy") { h.state.players.size == 2 }; same("lobby")
        h.setRules(Rules(clipIds = listOf("a2"))); h.advance(); h.startRecording(); same("recording")
        lines["a"]!!.close()
        wait("host notices") { h.state.player(id)!!.connected.not() }
        // Recorded while the line is down
        wait("guest notices") { a.problem == "play.reconnecting" }
        record(a); record(h)
        assertEquals(Phase.RECORDING, h.state.phase)
        wait("back with the voice") { h.state.phase == Phase.PREMIERE && a.problem == null }; same("premiere"); voicesArrived(h)
        assertTrue(h.state.player(id)!!.connected)
        // Someone else with the same name badge doesn't get the seat
        assertEquals("play.noConnection", assertThrows(IllegalStateException::class.java) { guest("a", key = "another-key", dial = dial) }.message); open.removeAt(open.size - 1)
        // A phone that comes late gets everything
        guest("late", dial = dial); same("late"); voicesArrived(h); h.leave()
    }

    /** The guest finds someone else's room at the old address: it must not walk in there with its old players. */
    @Test fun strangersRoomAtTheOldAddress() {
        val (h, dial) = host(); h.addPlayer("Ana"); val other = Hub(RuntimeEnvironment.getApplication(), "ZZZZ"); val o = HostSession(gear("other"), other)
        var stranger = false; val calls = ArrayList<Pair<Int, String>>()
        val g = GuestSession(gear("a")) { n, code -> calls += n to code; (if (stranger && calls.size < 5) lan.dial(Lan.parse("127.0.0.1:${other.port}")!!) else dial()).also { lines["a"] = it } }
        g.start({ it.addPlayer("Cy") }, { fail(it) }); open += g; wait("Cy") { h.state.players.size == 2 }
        stranger = true; lines["a"]!!.close()
        wait("home again") { calls.size == 5 && g.problem == null && h.state.players.all { it.connected } }
        assertEquals(listOf(0 to "", 0 to "BCDF", 1 to "BCDF", 2 to "BCDF", 3 to "BCDF"), calls); assertEquals("BCDF", g.state.code); assertTrue(o.state.players.isEmpty())
        o.leave(); h.leave()
    }

    /** A phone with 0.2.2 comes to our room in the middle of a round: it is told to update, whatever else it says is ignored, and the game goes on. */
    @Test fun olderGuest() {
        val (h, dial) = host(); val ana = h.addPlayer("Ana"); h.addPlayer("Bo"); h.setRules(Rules(clipIds = listOf("a2"))); h.advance(); h.startRecording(); val before = h.state; val part = before.films[0].parts.first { it.playerId == ana }.id
        val old = dial(); var answer: JSONObject? = null; val from = java.io.DataInputStream(old.getInputStream())
        old.say("""{"t":"hello","v":1,"device":"old","key":"12345678","room":"","have":[]}""")
        runCatching { for (m in listOf("""{"t":"add","id":5000,"name":"Cy"}""", """{"t":"got","parts":[$part]}""", """{"t":"blob","blob":1,"size":4,"kind":"voice","part":$part,"fx":[]}""", """{"t":"vote","id":$ana,"part":$part}""")) old.say(m) }
        kotlin.concurrent.thread { runCatching { while (answer == null) Pipe.readFrame(from).let { if (it.isNotEmpty()) answer = JSONObject(it.decodeToString(1)) } } }
        wait("the answer") { answer != null }; assertEquals("bye", answer!!.getString("t")); assertEquals("version", answer!!.getString("why"))
        repeat(50) { wait("quiet") { true } }; assertEquals(before, h.state); record(h); assertEquals(Phase.PREMIERE, h.state.phase); old.close(); h.leave()
    }

    /** We come to a host with 0.2.2 that plays versus with secret notes. It says goodbye at once; even its picture of that game would not hurt us. */
    @Test fun olderHost() {
        val bye = """{"t":"bye","why":"version"}"""
        val game = """{"t":"state","s":{"code":"BCDF","host":"old","phase":"RECORDING","round":1,"rules":{"rounds":2,"mode":"VERSUS","record":"TOGETHER","casting":"RANDOM","notes":true,"fx":true,"clips":[]},
            "players":[{"id":1,"name":"P0","color":-38062,"device":"old","on":true,"score":0},{"id":2,"name":"P1","color":-13647955,"device":"old","on":true,"score":0},{"id":3,"name":"P2","color":-543957,"device":"old","on":true,"score":0}],
            "films":[{"index":0,"clip":"a2","duel":0,"parts":[{"id":1,"role":0,"player":1,"note":"note.38","done":false},{"id":2,"role":1,"player":3,"note":"note.39","done":false}]},
            {"index":1,"clip":"a2","duel":0,"parts":[{"id":3,"role":0,"player":2,"note":"note.38","done":false},{"id":4,"role":1,"player":3,"note":"note.39","done":false}]}],
            "open":[1,2,3],"film":0,"plays":0,"voted":[],"tally":{},"chat":[],"mini":""}}"""
        for (says in listOf(listOf(bye), listOf(game, bye))) {
            val server = java.net.ServerSocket(0); var hello: JSONObject? = null; var failed = ""
            kotlin.concurrent.thread { val s = server.accept(); hello = JSONObject(Pipe.readFrame(java.io.DataInputStream(s.getInputStream())).decodeToString(1)); says.forEach { s.say(it) } }
            val g = GuestSession(gear("new")) { _, _ -> Socket("127.0.0.1", server.localPort) }; g.start({}, { failed = it })
            wait("the goodbye") { failed.ifEmpty { g.problem } == "play.version" }; assertNotEquals("0.2.2 turns away whoever doesn't say 1", 1, hello!!.getInt("v")); assertEquals(says.size == 2, failed.isEmpty())
            g.leave(); server.close()
        }
    }

    @Test fun roomTakesEightPhones() {
        val (h, dial) = host()
        repeat(7) { guest("g$it", dial = dial) }
        assertEquals("play.full", assertThrows(IllegalStateException::class.java) { guest("g7", dial = dial) }.message); open.removeAt(open.size - 1)
        h.leave()
    }

    private fun Socket.say(s: String) = Pipe.writeFrame(getOutputStream(), byteArrayOf(1) + s.toByteArray())
    private val badHello = """{"t":"hello","v":$PROTOCOL,"device":"liar","key":"12345678","room":"","have":[]}"""

    /** JSON nested so deep that the parser runs out of stack ended the app; a huge chat line fills the memory. */
    @Test fun poisonedJson() {
        val (h, dial) = host(); h.addPlayer("Ana"); val crashes = java.util.concurrent.CopyOnWriteArrayList<Throwable>()
        val old = Thread.getDefaultUncaughtExceptionHandler(); Thread.setDefaultUncaughtExceptionHandler { _, e -> crashes += e }
        try {
            val w = dial(); w.say("""{"t":""" + "[".repeat(19_000)); Thread.sleep(500)
            val deep = dial(); deep.say("[".repeat(290_000)); Thread.sleep(500); assertEquals(emptyList<Throwable>(), crashes)
            val v = dial(); v.say(badHello); v.say("""{"t":"add","id":5000,"name":"Eve"}"""); wait("Eve") { h.state.players.size == 2 }
            v.say("""{"t":"chat","id":5000,"text":"${"x".repeat(100_000)}"}"""); wait("Eve thrown out", 5) { !h.state.players[1].connected }; assertTrue(h.state.chat.isEmpty())
            listOf(w, deep, v).forEach { it.close() }
        } finally { Thread.setDefaultUncaughtExceptionHandler(old) }
        h.leave()
    }

    /** "NaN" can be read as a number but not written, so passing it on to the other phones threw on the host's main thread. */
    @Test fun effectThatIsNotANumber() {
        val (h, dial) = host(); h.addPlayer("Ana"); val w = dial(); w.say(badHello); w.say("""{"t":"add","id":5000,"name":"Eve"}"""); wait("Eve") { h.state.players.size == 2 }
        h.setRules(Rules(clipIds = listOf("a2"))); h.advance(); h.startRecording()
        val part = h.state.films[0].parts.first { it.playerId == 5000 }.id
        w.say("""{"t":"blob","blob":1,"size":4,"kind":"voice","part":$part,"fx":[{"fx":"robot","amount":"NaN"}]}"""); Pipe.writeFrame(w.getOutputStream(), byteArrayOf(2, 0, 0, 0, 1, 1, 2, 3, 4))
        wait("the voice") { h.state.part(part)!!.done }; assertEquals(emptyList<FxSlot>(), h.performance(part)!!.fx)
        w.close(); h.leave()
    }

    /** A phone with an older game says nothing about timing and gets a room it can still read; nonsense is cut to size. */
    @Test fun olderPhonesKnowNoTiming() {
        val (h, dial) = host(); h.addPlayer("Ana"); val w = dial(); w.say(badHello); w.say("""{"t":"add","id":5000,"name":"Eve"}"""); wait("Eve") { h.state.players.size == 2 }
        fun send(blob: Int, more: String): Int { val part = h.state.films[0].parts.first { it.playerId == 5000 }.id
            w.say("""{"t":"blob","blob":$blob,"size":4,"kind":"voice","part":$part,"fx":[]$more}"""); Pipe.writeFrame(w.getOutputStream(), byteArrayOf(2, 0, 0, 0, blob.toByte(), 1, 2, 3, 4)); wait("the voice") { h.state.part(part)!!.done }; return h.state.part(part)!!.timing }
        h.setRules(Rules(rounds = 3, clipIds = listOf("a2")))
        for ((i, c) in listOf("" to -1, ""","timing":5000""" to 100, ""","timing":"x"""" to -1).withIndex()) { h.advance(); h.startRecording(); assertEquals(c.second, send(i + 1, c.first)); record(h); wait("premiere") { h.state.phase == Phase.PREMIERE }; h.openVoting() }
        val o = RoomJson.write(h.state); o.getJSONObject("rules").remove("timing"); o.getJSONArray("films").objects { f -> f.getJSONArray("parts").objects { it.remove("timing") } }
        val s = RoomJson.read(o); assertTrue(s.rules.timing); assertTrue(s.films[0].parts.all { it.timing == -1 }); w.close(); h.leave()
    }

    /** The host's own encoder fails: its empty voice broke every guest's line, again after each reconnect. */
    @Test fun hostCannotEncode() {
        val hub = Hub(RuntimeEnvironment.getApplication(), "BCDF"); val fine = gear("host", true)
        val h = HostSession(Gear(fine.device, fine.key, fine.cache, fine.clips, fine.clip, fine.pack, fine.install, { ByteArray(0) }, fine.decode), hub); open += h
        h.addPlayer("Ana"); val g = guest("a") { lan.dial(Lan.parse("127.0.0.1:${hub.port}")!!) }; g.addPlayer("Cy"); wait("Cy") { h.state.players.size == 2 }
        var trouble = false; g.listen { if (g.problem != null) trouble = true }
        h.setRules(Rules(clipIds = listOf("a2"))); h.advance(); h.startRecording(); same("recording"); record(h); record(g)
        wait("premiere") { g.state.phase == Phase.PREMIERE }; h.showFilm(0); wait("film", 8) { g.state.playCount == 1 }
        assertFalse(trouble); assertFalse(g.loading); h.leave()
    }

    /** A vote cast while the line was dead got lost, while both phones went on waiting for the other. */
    @Test fun voteSurvivesALostLine() {
        val (h, dial) = host(); val both = listOf(h.addPlayer("Ana"), h.addPlayer("Bo")); val g = guest("a", dial = dial); val cy = g.addPlayer("Cy"); wait("Cy") { h.state.players.size == 3 }
        h.setRules(Rules(clipIds = listOf("a2"))); h.advance(); h.startRecording(); same("recording"); record(h); record(g)
        wait("premiere") { h.state.phase == Phase.PREMIERE }; h.openVoting(); same("voting")
        lines["a"]!!.close(); wait("both notice") { g.problem != null && !h.state.player(cy)!!.connected }
        g.vote(cy, g.state.votesFor(cy).first()); wait("the vote") { cy in h.state.voted }
        for (p in both) h.vote(p, h.state.votesFor(p).first()); same("results"); assertEquals(Phase.RESULTS, g.state.phase); assertTrue(g.state.players.sumOf { it.score } >= 3); h.leave()
    }

    /** A phone that can't show the film would never hand in its voice. */
    @Test fun filmThatWontPlayHere() {
        val (h, dial) = host(); h.addPlayer("Ana"); h.addPlayer("Bo")
        val g = GuestSession(gear("a").let { Gear(it.device, it.key, it.cache, it.clips, it.clip, it.pack, { null }, it.encode, it.decode) }) { _, _ -> dial() }; open += g
        g.start({ it.addPlayer("Cy") }, { fail(it) }); wait("Cy") { h.state.players.size == 3 }
        h.setRules(Rules(clipIds = listOf("vid"))); h.advance(); h.startRecording(); record(h)
        wait("premiere") { h.state.phase == Phase.PREMIERE }; assertEquals(1, h.state.films[0].parts.count { it.playerId < 0 }); assertNull(g.problem); h.leave()
    }

    /** The host opened a new room: the old address answers but turns us away. That must end some time. */
    @Test fun givesUpOnARoomThatIsGone() {
        val (h, dial) = host(); var stranger = false; val other = Hub(RuntimeEnvironment.getApplication(), "ZZZZ"); val o = HostSession(gear("other"), other)
        val g = GuestSession(gear("a"), 4_000_000_000) { _, _ -> (if (stranger) lan.dial(Lan.parse("127.0.0.1:${other.port}")!!) else dial()).also { lines["a"] = it } }
        var ready = false; g.start({ ready = true }, { fail(it) }); wait("in") { ready }
        stranger = true; lines["a"]!!.close(); wait("the end", 15) { g.problem == "play.roomGone" }
        g.leave(); o.leave(); h.leave()
    }

    /** A phone on bad Wi-Fi needs the newest snapshot, not the five hundred before it. */
    @Test fun slowPhoneSkipsOldNews() {
        val server = java.net.ServerSocket(0); val far = Socket("127.0.0.1", server.localPort); var gone = false
        val p = Pipe(server.accept(), {}, { _, _ -> }, { gone = true }); p.start()
        val pad = "x".repeat(50_000); repeat(700) { p.send(JSONObject().put("t", "state").put("n", it).put("pad", pad)) }
        val from = java.io.DataInputStream(far.getInputStream()); var last = -1; var count = 0
        while (last < 699) { val f = Pipe.readFrame(from); if (f.isNotEmpty()) { last = JSONObject(f.decodeToString(1)).getInt("n"); count++ } }
        assertFalse(gone); assertTrue("$count sent", count < 700); p.close(); far.close(); server.close()
    }

    /** A guest that lies: other people's players, wrong types, garbage, too much. The room must not care. */
    @Test fun liar() {
        val (h, dial) = host()
        val mine = h.addPlayer("Ana"); val good = guest("good", dial = dial); val goodId = good.addPlayer("Cy"); wait("Cy") { h.state.players.size == 2 }
        h.setRules(Rules(clipIds = listOf("a2"))); h.advance(); h.startRecording()
        val part = h.state.films[0].parts.first { it.playerId == mine }.id; val before = h.state
        fun frame(w: Socket, b: ByteArray) = Pipe.writeFrame(w.getOutputStream(), b)
        fun say(w: Socket, s: String) = frame(w, byteArrayOf(1) + s.toByteArray())
        val hello = """{"t":"hello","v":$PROTOCOL,"device":"liar","key":"12345678","room":"","have":[]}"""
        for (attack in listOf<(Socket) -> Unit>(
            { w -> say(w, """{"t":"chat","id":$mine,"text":"no hello"}""") },
            { w -> say(w, hello); listOf("""{"t":"remove","id":$mine}""", """{"t":"rename","id":$goodId,"name":"x"}""", """{"t":"vote","id":$mine,"part":$part}""", """{"t":"giveUp","part":$part}""",
                """{"t":"blob","blob":1,"size":4,"kind":"voice","part":$part,"fx":[]}""", """{"t":"clip","id":"c3"}""", """{"t":"nope"}""").forEach { say(w, it) }; frame(w, byteArrayOf(2, 0, 0, 0, 1, 1, 2, 3, 4)) },
            { w -> say(w, hello); say(w, """{"t":"add","id":"x"}""") }, { w -> say(w, "[") }, { w -> w.getOutputStream().write(byteArrayOf(127, 0, 0, 0)) }, { w -> say(w, "{}") }, { w -> frame(w, byteArrayOf(9, 9)) },
            { w -> say(w, hello); say(w, """{"t":"blob"}""") }, { w -> say(w, """{"t":"hello","v":$PROTOCOL,"device":"host","key":"12345678","room":"","have":[]}""") },
        )) { val w = dial(); runCatching { attack(w) }; Thread.sleep(150); wait("quiet") { true }; w.close() }
        wait("nothing changed") { h.state.players == before.players && h.state.films == before.films && h.state.chat.isEmpty() }
        assertNull(good.problem); good.chat(goodId, "still here"); wait("chat") { h.state.chat.size == 1 }
        h.leave()
    }

    /** Everybody sees every throw, knows who it was, and counts the same; a phone with 0.2.3 in the room, which has never heard of them, plays on. */
    @Test fun throwsReachEveryPhone() {
        val (h, dial) = host(); val ana = h.addPlayer("Ana"); val a = guest("a", dial = dial); val b = guest("b", dial = dial); val cy = a.addPlayer("Cy"); b.addPlayer("Di"); wait("three") { h.state.players.size == 3 }
        val old = dial(); old.say(badHello); old.say("""{"t":"add","id":5000,"name":"Eve"}"""); val heard = java.util.concurrent.CopyOnWriteArrayList<JSONObject>(); val from = java.io.DataInputStream(old.getInputStream())
        kotlin.concurrent.thread { runCatching { while (true) Pipe.readFrame(from).let { if (it.size > 1 && it[0] == 1.toByte()) heard += JSONObject(it.decodeToString(1)) } } }; wait("Eve") { h.state.players.size == 4 }; same("players")
        assertFalse("there is no film yet", h.toss(Toss(ana, true, .5f, .5f)))
        h.setRules(Rules(clipIds = listOf("a2"))); h.advance(); h.startRecording(); same("recording"); record(h); record(a); record(b); h.skipWaiting(); h.skipWaiting(); wait("premiere") { h.state.phase == Phase.PREMIERE }
        h.state.films.flatMap { it.parts }.filter { it.done }.forEach { old.say("""{"t":"got","part":${it.id}}""") }; h.showFilm(0); wait("the film") { open.all { it.state.playCount == 1 } }
        val seen = open.associateWith { s -> ArrayList<Toss>().also { l -> s.onToss = { l += it } } }
        assertTrue(a.toss(Toss(cy, false, .25f, .75f))); wait("the tomato") { open.all { it.tossed == 0 to 1 } }; assertTrue(h.toss(Toss(ana, true, .5f, .1f))); wait("the rose") { open.all { it.tossed == 1 to 1 } }
        for (s in listOf(h, b)) seen.getValue(s)[0].let { assertEquals(cy, it.by); assertFalse(it.rose); assertEquals(.25f, it.x, .002f); assertEquals(.75f, it.y, .002f) }; for (s in listOf(a, b)) assertEquals(ana, seen.getValue(s).last().by)
        assertFalse("only for the people at this phone", a.toss(Toss(ana, true, .5f, .5f)))
        // Two at one phone throw as much as one
        assertTrue((1..30).count { a.toss(Toss(cy, true, .5f, .5f)) } in 3..6); wait("all of them") { a.tossed == h.tossed && b.tossed == h.tossed }
        old.say("""{"t":"chat","id":5000,"text":"what a film"}"""); wait("Eve's words") { h.state.chat.size == 1 }; assertTrue(heard.any { it.getString("t") == "toss" }); assertTrue("small", heard.filter { it.getString("t") == "toss" }.all { it.toString().length < 160 })
        h.showFilm(0); wait("again") { open.all { it.state.playCount == 2 } }; assertEquals(0 to 0, a.tossed); old.close(); h.leave()
    }

    /** Somebody goes home while everything flies, and the next game, whose rounds and showings have the same numbers, starts counting at nothing. */
    @Test fun leavingInTheMiddleAndANewGame() {
        val (h, dial) = host(); val ana = h.addPlayer("Ana"); val a = guest("a", dial = dial); val b = guest("b", dial = dial); val cy = a.addPlayer("Cy"); val di = b.addPlayer("Di"); wait("three") { h.state.players.size == 3 }; same("players")
        h.setRules(Rules(rounds = 1, clipIds = listOf("a2")))
        fun film() { h.advance(); same("casting"); h.startRecording(); same("recording"); wait("premiere") { open.forEach { if (h.state.phase == Phase.RECORDING) record(it) }; h.state.phase == Phase.PREMIERE }; h.showFilm(0); wait("the film") { open.all { it.state.playCount == 1 } } }
        film(); for (i in 0..3) { h.toss(Toss(ana, true, .1f, .5f)); a.toss(Toss(cy, false, .5f, .5f)); b.toss(Toss(di, true, .9f, .5f)) }; b.leave(); open -= b
        wait("Di is gone") { h.state.player(di)?.device.isNullOrEmpty() }; wait("the same count") { h.tossed.second == 4 && a.tossed == h.tossed }; assertTrue("${h.tossed}", h.tossed.first in 4..8)
        h.openVoting(); h.skipWaiting(); if (h.state.phase == Phase.VOTING) h.skipWaiting(); assertEquals(Phase.RESULTS, h.state.phase); h.advance(); assertEquals(Phase.FINAL, h.state.phase); assertFalse("the film is over", h.toss(Toss(ana, true, .5f, .5f))); h.advance()
        film(); for (s in open) assertEquals(0 to 0, s.tossed); h.leave()
    }

    /** Somebody else's name, an earlier film, nonsense and a flood: the room counts what one arm can throw, and nobody else notices. */
    @Test fun floodOfTomatoes() {
        val (h, dial) = host(); val ana = h.addPlayer("Ana"); val good = guest("good", dial = dial); val cy = good.addPlayer("Cy"); wait("Cy") { h.state.players.size == 2 }
        h.setRules(Rules(clipIds = listOf("a2"))); h.advance(); h.startRecording(); same("recording"); record(h); record(good); wait("premiere") { h.state.phase == Phase.PREMIERE }; h.showFilm(0); wait("film") { good.state.playCount == 1 }
        fun toss(id: Int, n: Int = 1, x: String = "500") = """{"t":"toss","id":$id,"rose":false,"x":$x,"y":500,"n":$n}"""
        val w = dial(); w.say(badHello); w.say("""{"t":"add","id":5000,"name":"Eve"}"""); wait("Eve") { h.state.players.size == 3 }
        w.say(toss(ana)); w.say(toss(5000, 7)); w.say(toss(5000, x = "999999999")); wait("the only good one") { h.tossed == 0 to 1 && good.tossed == 0 to 1 }
        val t0 = System.nanoTime(); repeat(400) { w.say(toss(5000)) }; w.say("""{"t":"chat","id":5000,"text":"done"}"""); wait("Eve is done") { h.state.chat.size == 1 }
        val most = 9 + 3 * ((System.nanoTime() - t0) / 1_000_000_000 + 1); assertTrue("${h.tossed}", h.tossed.second in 2..most.toInt()); wait("the same there") { good.tossed == h.tossed }
        repeat(700) { runCatching { w.say(toss(5000)) } }; wait("Eve is shown the door") { h.state.player(5000)?.connected != true }; good.chat(cy, "peace"); wait("chat") { h.state.chat.size == 2 }; assertNull(good.problem)
        val bad = dial(); bad.say(badHello.replace("liar", "liar2")); bad.say(toss(5000, x = "\"a\"")); wait("quiet") { true }; Thread.sleep(200); good.chat(cy, "still here"); wait("chat") { h.state.chat.size == 3 }; w.close(); bad.close(); h.leave()
    }

    /** What is thrown while the line is stuck is never sent late, and the news goes first. */
    @Test fun lateThrowsAreDropped() {
        val server = java.net.ServerSocket(0); val far = Socket("127.0.0.1", server.localPort); val p = Pipe(server.accept(), {}, { _, _ -> }, {}); p.start()
        val pad = "x".repeat(250_000); repeat(60) { p.send(JSONObject().put("t", "news").put("pad", pad)) }; Thread.sleep(300)
        repeat(200) { p.pass(JSONObject().put("t", "toss").put("n", it)) }; Thread.sleep(1_000); p.pass(JSONObject().put("t", "toss").put("n", 999)); p.send(JSONObject().put("t", "last"))
        val from = java.io.DataInputStream(far.getInputStream()); val got = ArrayList<JSONObject>(); while (got.lastOrNull()?.getString("t") != "last") Pipe.readFrame(from).let { if (it.isNotEmpty()) got += JSONObject(it.decodeToString(1)) }
        assertEquals(61, got.count { it.getString("t") != "toss" }); assertEquals("nothing overtakes the news", 0, got.count { it.getString("t") == "toss" })
        p.pass(JSONObject().put("t", "toss").put("n", 1000)); var n = -1; while (n != 1000) Pipe.readFrame(from).let { if (it.isNotEmpty()) n = JSONObject(it.decodeToString(1)).getInt("n"); assertTrue("$n is late", n < 0 || n >= 999) }
        p.close(); far.close(); server.close()
    }

    /** Whoever hangs up while the other side is still talking is heard to the end. */
    @Test fun lastWords() {
        repeat(30) { val server = java.net.ServerSocket(0); val heard = java.util.Collections.synchronizedList(ArrayList<String>()); val gone = java.util.concurrent.CountDownLatch(2)
            val a = Pipe(Socket("127.0.0.1", server.localPort), {}, { _, _ -> }, { gone.countDown() }); val b = Pipe(server.accept(), { heard += it.getString("t"); Thread.sleep(1) }, { _, _ -> }, { gone.countDown() }); a.start(); b.start()
            for (i in 0..20) { a.send(JSONObject().put("t", "news")); b.send(JSONObject().put("t", "news")) }; a.send(JSONObject().put("t", "leave")); a.finish(); for (i in 0..200) b.send(JSONObject().put("t", "news"))
            assertTrue(gone.await(5, java.util.concurrent.TimeUnit.SECONDS)); assertEquals("leave", heard.last()); server.close() }
    }

    @Test fun brokenVoiceIsMumbled() {
        val (h, dial) = host(); h.addPlayer("Ana")
        val g = GuestSession(gear("a").let { Gear(it.device, it.key, it.cache, it.clips, it.clip, it.pack, it.install, { ByteArray(3) }, it.decode) }) { _, _ -> dial() }; open += g
        g.start({ it.addPlayer("Cy") }, { fail(it) }); wait("Cy") { h.state.players.size == 2 }
        h.setRules(Rules(clipIds = listOf("a2"))); h.advance(); h.startRecording(); same("recording"); record(h); record(g)
        wait("premiere") { h.state.phase == Phase.PREMIERE }; assertEquals(1, h.state.films[0].parts.count { it.playerId < 0 }); h.leave()
    }

    @Test fun roomsAnswerShoutsAndKnocks() {
        val (h, _) = host(); h.addPlayer("Zoé"); val port = (h.address.ifEmpty { "x" }).substringAfter(':', "${Lan.PORT}")
        val here = RoomAd("BCDF", "Zoé", 1, Lan.show(InetAddress.getByName("127.0.0.1"), port.toInt()))
        assertEquals(listOf(here), lan.search(shoutTo = listOf(InetAddress.getByName("127.255.255.255"))))
        assertEquals(listOf(here), lan.search(listOf("127.0.0.1:$port", "127.0.0.1:9"), emptyList()))
        h.leave(); assertEquals(emptyList<RoomAd>(), lan.search(listOf("127.0.0.1:$port"), listOf(InetAddress.getByName("127.255.255.255"))))
    }

    @Test fun addresses() {
        assertEquals(InetSocketAddress("192.168.1.5", Lan.PORT), Lan.parse(" ۱۹۲٫۱۶۸.۱.۵ ")); assertEquals(99, Lan.parse("10.0.0.1:99")!!.port); assertEquals(5, Lan.parse("[fe80::1]:5")!!.port)
        for (bad in listOf("10.0.0.300", "10.0.0.1:0", "10.0.0.1:99999", "example.com", "[abc]", "")) assertNull(bad, Lan.parse(bad))
    }

    /** The way the screens come in, with the real activity and its settings. */
    @Test fun throughTheFrontDoor() {
        val act = Shot.app()
        fun become(name: String) = act.getSharedPreferences("flapjaw", 0).edit().putString("device", name).commit()
        become("one")
        assertEquals("play.badCode", get("bad code") { r -> Sessions.join(act, "AB", r, r) })
        assertEquals("play.notFound", get("nobody") { r -> Sessions.join(act, "ABCD", r, r) }); assertEquals("play.badAddress", get("bad address") { r -> Sessions.join(act, "1.2.3", r, r) })
        val h = get<Session>("room") { r -> Sessions.host(act, r, r) }; h.addPlayer("Ana")
        become("two"); val g = get<Session>("guest") { r -> Sessions.join(act, "127.0.0.1", r, r) }
        assertEquals(h.state, g.state); assertFalse(g.isHost); h.leave(); wait("closed") { g.problem == "play.hostLeft" }; g.leave()
        val l = Sessions.local(act); assertTrue(l.isHost); assertEquals(1, l.addPlayer("Solo")); assertEquals("", l.address); l.leave()
    }
    private fun <R> get(what: String, f: ((Any?) -> Unit) -> Unit): R { var done = false; var r: Any? = null; f { r = it; done = true }; wait(what, 40) { done }; @Suppress("UNCHECKED_CAST") return r as R }

    @Test fun everyTextExists() {
        val texts = JSONObject(File("app/src/main/assets/lang/en/play.json").readText())
        for (f in listOf("play", "net").flatMap { File("app/src/main/kotlin/com/flapjaw/game/$it").listFiles()!!.toList() })
            Regex("\"(play\\.\\w+)\"").findAll(f.readText()).forEach { assertTrue("${it.value} in $f", texts.has(it.groupValues[1])) }
    }
}
