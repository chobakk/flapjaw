package com.flapjaw.game.play

import com.flapjaw.game.model.*
import com.flapjaw.game.net.*
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.OutputStream
import java.net.Socket
import java.util.Collections
import java.util.concurrent.ConcurrentHashMap
import kotlin.concurrent.thread
import kotlin.random.Random

/**
 * A phone in someone else's room. Shows the host's snapshots, sends wishes, and calls again when the line drops.
 * [dial] blocks and gets the number of failed calls in a row and the code of the room we were in ("" at first).
 * [patience], in ns, is long enough for a phone call in the middle of a game.
 */
class GuestSession(gear: Gear, private val patience: Long = 300_000_000_000L, private val dial: (Int, String) -> Socket) : PhoneSession(gear) {
    override var state = RoomState(); private set
    override val isHost get() = false
    override val loading get() = state.phase == Phase.PREMIERE && state.films.any { f -> f.parts.any { it.done && it.id !in takes && it.id !in broken } }

    private var pipe: Pipe? = null
    private var onReady: ((Session) -> Unit)? = null
    private var onFail: ((String) -> Unit)? = null
    /** The room is closed for good. */
    @Volatile private var ended = false
    /** First snapshot on a new line still to come. */
    private var fresh = true
    @Volatile private var tries = 0
    @Volatile private var deadline = 0L
    /** Own takes the host has not confirmed yet. */
    private val unsent = HashMap<Int, Blob>()
    /** The same for votes: who for which part. */
    private val votes = HashMap<Int, Int>()
    private val broken = HashSet<Int>()
    /** Films this phone could not take in or can't show. */
    private val unplayable = HashSet<String>()
    private val asked: MutableSet<String> = Collections.newSetFromMap(ConcurrentHashMap<String, Boolean>())
    /** The newest snapshot as the network thread knows it, a little ahead of [state]. */
    @Volatile private var seen = state

    /** One of the two is called, once, on the main thread. */
    fun start(onReady: (Session) -> Unit, onFail: (String) -> Unit) {
        this.onReady = onReady; this.onFail = onFail
        thread(name = "flapjaw-dial") {
            try { arrived(dial(0, "")) } catch (_: Exception) { ui { end("play.noConnection") } }
        }
    }

    /** Someone may have left while the phone was still dialling. */
    private fun arrived(s: Socket) { main.post { if (over || ended) s.close() else attach(s) } }

    private fun attach(socket: Socket) {
        fresh = true; asked.clear()
        val inbox = Inbox(::expect, ::received)
        lateinit var p: Pipe
        p = Pipe(socket, { o -> heard(o, inbox) }, inbox::chunk, { inbox.drop(); ui { if (pipe === p) lost() } })
        pipe = p; p.start()
        p.send(JSONObject().put("t", "hello").put("v", PROTOCOL).put("device", device).put("key", gear.key).put("room", state.code).put("have", JSONArray(takes.keys.filter { state.part(it)?.done == true })))
    }

    private fun lost() {
        pipe = null
        if (ended) return
        if (onFail != null) return end("play.noConnection")
        // Lines that never brought a snapshot (another room at the old address) don't start the clock again
        if (problem == null) deadline = System.nanoTime() + patience
        problem = "play.reconnecting"; tell()
        val code = state.code
        thread(name = "flapjaw-redial") {
            while (!over && !ended && System.nanoTime() < deadline) {
                Thread.sleep(1_000)
                try { arrived(dial(tries++, code)); return@thread } catch (_: Exception) {}
            }
            ui { end("play.roomGone") }
        }
    }

    private fun end(key: String) {
        if (ended) return
        ended = true; problem = key; pipe?.close()
        val fail = onFail; onReady = null; onFail = null
        if (fail != null) { shut(); fail(key) } else tell()
    }

    /** Network thread. Anything malformed throws, which ends this line. */
    private fun heard(o: JSONObject, inbox: Inbox) {
        when (o.getString("t")) {
            "state" -> { val s = RoomJson.read(o.getJSONObject("s")); seen = s; ui { show(s) } }
            "blob" -> inbox.head(o)
            "toss" -> { val t = read(o); val n = o.getInt("n"); val c = o.getInt("roses") to o.getInt("tomatoes"); ui { if (showing && n == state.playCount) { count(c); onToss?.invoke(t) } } }
            "bye" -> ui { end(when (o.optString("why")) { "left" -> "play.hostLeft"; "full" -> "play.full"; "version" -> "play.version"; else -> "play.noConnection" }) }
        }
    }

    private fun show(s: RoomState) {
        if (ended) return
        state = s; problem = null
        forgetOldTakes()
        unsent.keys.retainAll { id -> s.part(id)?.let { !it.done && it.playerId >= 0 } == true }
        votes.entries.removeAll { (p, part) -> s.phase != Phase.VOTING || p in s.voted || s.part(part) == null }
        tries = 0
        if (fresh) { fresh = false; unsent.values.forEach { pipe?.send(it) }; votes.forEach { (p, part) -> sayVote(p, part) } }
        passOn()
        s.films.map { it.clipId }.distinct().forEach { if (it !in unplayable && clip(it) == null && asked.add(it)) say("clip") { put("id", it) } }
        val ready = onReady; onReady = null; onFail = null
        ready?.invoke(this)
        tell()
    }

    /** Nobody here can speak to a film this phone can't show, so the app mumbles and the room doesn't wait. */
    private fun passOn() {
        if (state.phase != Phase.RECORDING) return
        state.films.filter { it.clipId in unplayable }.flatMap { it.parts }.filter { !it.done && state.player(it.playerId)?.device == device }.forEach { p -> say("giveUp") { put("part", p.id) } }
    }
    private fun noFilm(id: String) { unplayable += id; passOn() }

    private fun expect(head: JSONObject, size: Long): OutputStream? = when (head.getString("kind")) {
        "voice" -> if (size <= MAX_VOICE && seen.part(head.getInt("part")) != null) Bytes() else null
        "clip" -> head.getString("id").let { id -> when {
            size > MAX_FLAP || id !in asked -> null
            gear.cache.usableSpace <= size * 3 -> { ui { noFilm(id) }; null }
            else -> Download(File.createTempFile("clip", ".flap", gear.cache))
        } }
        else -> null
    }

    private fun received(head: JSONObject, out: OutputStream) {
        if (out is Download) work {
            val c = runCatching { gear.install(out.file) }.getOrNull(); out.file.delete()
            ui { head.getString("id").let { if (c != null) keepClip(it, c) else noFilm(it) }; tell() }
        }
        else {
            val id = head.getInt("part"); val fx = RoomJson.readFx(head.getJSONArray("fx"))
            work {
                val pcm = decode((out as Bytes).toByteArray())
                ui {
                    if (pcm == null) broken += id else takes[id] = Performance(fit(id, pcm), fx)
                    forgetOldTakes()
                    say("got") { put("part", id) }
                    tell()
                }
            }
        }
    }

    private fun say(t: String, f: JSONObject.() -> Unit) { pipe?.send(JSONObject().put("t", t).apply(f)) }

    /** The id is this phone's own pick, so it is known at once; the player shows up in [state] when the host agrees. */
    override fun addPlayer(name: String): Int {
        if (pipe == null || state.players.count { it.device.isNotEmpty() } >= MAX_PLAYERS || clean(name, MAX_NAME).isEmpty()) return -1
        val id = Random.nextInt(1_000, Int.MAX_VALUE)
        say("add") { put("id", id); put("name", name) }
        return id
    }
    override fun removePlayer(id: Int) = say("remove") { put("id", id) }
    override fun renamePlayer(id: Int, name: String) = say("rename") { put("id", id); put("name", name) }
    override fun chat(playerId: Int, text: String) = say("chat") { put("id", playerId); put("text", text) }
    override fun mini(playerId: Int, move: String) = say("mini") { put("id", playerId); put("move", move) }
    override fun vote(playerId: Int, votedPart: Int) { votes[playerId] = votedPart; sayVote(playerId, votedPart) }
    private fun sayVote(playerId: Int, part: Int) = say("vote") { put("id", playerId); put("part", part) }

    override fun submit(partId: Int, performance: Performance) {
        val part = state.part(partId) ?: return
        if (part.done || state.player(part.playerId)?.device != device) return
        takes[partId] = performance
        work {
            val bytes = runCatching { gear.encode(performance.pcm) }.getOrNull()
            ui {
                if (bytes == null || bytes.isEmpty()) { say("giveUp") { put("part", partId) }; return@ui }
                val b = Blob(JSONObject().put("kind", "voice").put("part", partId).put("fx", RoomJson.writeFx(performance.fx)).put("timing", performance.timing), bytes)
                unsent[partId] = b
                if (!fresh) pipe?.send(b)
            }
        }
    }

    override fun pass(t: Toss) { pipe?.pass(write(t)) }

    // The host decides these.
    override fun setRules(rules: Rules) {}
    override fun advance() {}
    override fun assign(partId: Int, playerId: Int) {}
    override fun startRecording() {}
    override fun showFilm(index: Int) {}
    override fun openVoting() {}
    override fun skipWaiting() {}

    override fun leave() {
        if (over) return
        say("leave") {}; pipe?.finish(); shut()
    }
}
