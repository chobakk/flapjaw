package com.flapjaw.game.play

import com.flapjaw.game.model.*
import com.flapjaw.game.net.*
import org.json.JSONException
import org.json.JSONObject
import java.io.File
import java.util.Collections
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import kotlin.random.Random

/** The phone that owns the room. Without a [hub] it is the shared-phone game. */
class HostSession(gear: Gear, private val hub: Hub?, rnd: Random = Random.Default) : PhoneSession(gear), HubEvents {
    private val engine = Engine(gear.device, hub?.code ?: "", gear.clips, rnd)
    override val state get() = engine.state
    override val isHost get() = true
    val address: String get() = hub?.address.orEmpty()

    /** A guest's connection. [device] is empty until it said a proper hello, and again once it left or a newer line took over. */
    private inner class Peer(val id: Int) {
        @Volatile var device = ""
        val backlog = AtomicInteger()
        /** A little more than the phone allows itself: Wi-Fi delivers in lumps. [missed]: throws in a row that were too many. */
        val arm = Arm(8f); var missed = 0
        val sent = HashSet<Int>()
        val got = HashSet<Int>()
        /** Films it asked for; each is sent once per line. */
        val films = HashSet<String>()
        /** Parts being received or decoded. */
        val taking: MutableSet<Int> = Collections.newSetFromMap(ConcurrentHashMap<Int, Boolean>())
        val inbox = Inbox({ head, size -> expect(this, head, size) }, { head, out -> received(this, head, (out as Bytes).toByteArray()) })
    }
    private class Voice(val part: Int, val blob: Blob)

    private val peers = ConcurrentHashMap<Int, Peer>()
    private val keys = HashMap<String, String>()
    private val voices = ArrayList<Voice>()
    private val packs = HashMap<String, File>()
    private val wanted = HashMap<String, MutableSet<Int>>()
    private var shown: RoomState = engine.state
    private var nextFilm: Int? = null
    override val loading get() = nextFilm != null

    init { hub?.start(this) }

    private fun guests() = peers.values.filter { it.device.isNotEmpty() }

    /** Runs a change and, if it did change something, shows it to everyone. */
    private fun <R> change(f: Engine.() -> R): R {
        val r = engine.f()
        if (state !== shown) {
            shown = state
            forgetOldTakes(); voices.removeAll { it.part !in takes }
            if (state.phase != Phase.PREMIERE) nextFilm = null
            hub?.send(guests().map { it.id }, snapshot())
            advertise()
            tell()
        }
        return r
    }
    private fun snapshot() = JSONObject().put("t", "state").put("s", RoomJson.write(state))
    private fun hostName() = state.players.firstOrNull { it.device == device }?.name.orEmpty()
    private fun advertise() { hub?.advertise(hostName(), state.players.count { it.device.isNotEmpty() }) }

    // ---- this phone ----
    override fun addPlayer(name: String) = change { add(device, name) }
    override fun removePlayer(id: Int) = change { remove(device, id) }
    override fun renamePlayer(id: Int, name: String) = change { rename(device, id, name) }
    override fun chat(playerId: Int, text: String) = change { chat(device, playerId, text) }
    override fun mini(playerId: Int, move: String) = change { mini(device, playerId, move) }
    override fun vote(playerId: Int, votedPart: Int) = change { vote(device, playerId, votedPart) }
    override fun setRules(rules: Rules) = change { setRules(rules) }
    override fun advance() = change { advance() }
    override fun assign(partId: Int, playerId: Int) = change { assign(partId, playerId) }
    override fun startRecording() = change { startRecording() }
    override fun openVoting() = change { openVoting() }
    override fun skipWaiting() = change { skipWaiting() }

    override fun submit(partId: Int, performance: Performance) = change {
        if (!submit(device, partId, performance.timing)) return@change
        takes[partId] = performance
        if (hub != null) work {
            // When the encoder fails, one byte that is no voice: the other phones mumble this part and don't wait for it
            val bytes = runCatching { gear.encode(performance.pcm) }.getOrNull()?.takeIf { it.isNotEmpty() } ?: ByteArray(1)
            ui { publish(partId, bytes, performance) }
        }
    }

    private fun publish(id: Int, bytes: ByteArray, p: Performance) {
        if (takes[id] !== p) return
        voices += Voice(id, Blob(JSONObject().put("kind", "voice").put("part", id).put("fx", RoomJson.writeFx(p.fx)), bytes))
        spread()
    }

    /** Every phone gets every voice it doesn't have yet. */
    private fun spread() = voices.forEach { v -> hub?.send(guests().filter { it.sent.add(v.part) }.map { it.id }, v.blob) }

    /** Starts together: waits until all phones have the voices of this film, but no longer than ten seconds. */
    override fun showFilm(index: Int) {
        if (state.phase != Phase.PREMIERE || index !in state.films.indices) return
        nextFilm = index
        if (!showWhenReady()) {
            tell()
            val round = state.round
            main.postDelayed({ if (!over && nextFilm == index && state.round == round) { nextFilm = null; change { showFilm(index) } } }, 10_000)
        }
    }
    private fun showWhenReady(): Boolean {
        val i = nextFilm ?: return false
        val need = state.films[i].parts.filter { it.done }.map { it.id }
        if (guests().any { !it.got.containsAll(need) }) return false
        nextFilm = null; change { showFilm(i) }
        return true
    }

    /** To everyone, also to who threw it: the count is the host's. */
    override fun pass(t: Toss) { hub?.pass(guests().map { it.id }, write(t).put("roses", tossed.first).put("tomatoes", tossed.second)) }

    override fun leave() {
        if (over) return
        hub?.end(JSONObject().put("t", "bye").put("why", "left"))
        shut()
    }

    // ---- guests; the on... functions run on network threads ----
    override fun onMoved() = ui { tell() }

    override fun onJson(peer: Int, o: JSONObject) {
        val p = peers.getOrPut(peer) { Peer(peer) }
        if (o.getString("t") == "blob") { if (p.device.isNotEmpty()) p.inbox.head(o); return }
        // Too many throws end here, on their own phone's thread; a phone of ours never sends that many
        if (o.getString("t") == "toss" && !p.arm.throws()) { if (++p.missed > 500) hub?.drop(peer); return }
        p.missed = 0
        // Someone who floods the main thread gets thrown out instead.
        if (p.backlog.incrementAndGet() > 300) { hub?.drop(peer); return }
        ui { p.backlog.decrementAndGet(); try { heard(p, o) } catch (_: JSONException) { hub?.drop(peer) } }
    }
    override fun onChunk(peer: Int, id: Int, frame: ByteArray) { peers[peer]?.inbox?.chunk(id, frame) }
    override fun onGone(peer: Int) {
        val p = peers.remove(peer) ?: return
        p.inbox.drop()
        ui {
            val dev = p.device
            if (dev.isEmpty() || guests().any { it.device == dev }) return@ui
            change { phoneConnected(dev, false) }
            if (state.players.none { it.device == dev }) keys.remove(dev)
            showWhenReady()
        }
    }

    private fun bye(p: Peer, why: String) { hub?.drop(p.id, JSONObject().put("t", "bye").put("why", why)) }

    private fun heard(p: Peer, o: JSONObject) {
        val t = o.getString("t")
        if (t == "hello") { hello(p, o); return }
        // The line may be gone by now, but what was said before that still counts (a goodbye above all).
        val dev = p.device
        if (dev.isEmpty()) return
        when (t) {
            "add" -> change { add(dev, o.getString("name"), o.getInt("id")) }
            "remove" -> change { remove(dev, o.getInt("id")) }
            "rename" -> change { rename(dev, o.getInt("id"), o.getString("name")) }
            "chat" -> change { chat(dev, o.getInt("id"), o.getString("text")) }
            "mini" -> change { mini(dev, o.getInt("id"), o.getString("move")) }
            "vote" -> change { vote(dev, o.getInt("id"), o.getInt("part")) }
            "toss" -> read(o).let { if (showing && o.getInt("n") == state.playCount && state.player(it.by)?.device == dev) { count(it); pass(it); onToss?.invoke(it) } }
            "giveUp" -> change { giveUp(dev, o.getInt("part")) }
            "got" -> { o.getInt("part").let { if (state.part(it) != null) p.got += it }; showWhenReady() }
            "clip" -> sendClip(p, o.getString("id"))
            "leave" -> { p.device = ""; keys.remove(dev); hub?.drop(p.id); change { phoneLeft(dev) }; showWhenReady() }
        }
    }

    private fun hello(p: Peer, o: JSONObject) {
        val dev = o.getString("device"); val key = o.getString("key")
        if (o.optInt("v") != PROTOCOL) return bye(p, "version")
        if (p.device.isNotEmpty() || peers[p.id] !== p) return
        // Addresses change hands: this phone is looking for the room it was in, which was another one.
        if (o.getString("room").let { it.isNotEmpty() && it != state.code }) { hub?.drop(p.id); return }
        if (!dev.matches(Regex("[\\w-]{1,64}")) || key.length !in 8..64 || dev == device || (keys[dev] ?: key) != key) return bye(p, "no")
        // The same phone on a new line: the old one is dead, we just haven't noticed yet.
        guests().filter { it.device == dev }.forEach { it.device = ""; peers.remove(it.id); hub?.drop(it.id) }
        if (guests().size >= MAX_PLAYERS - 1) return bye(p, "full")
        keys[dev] = key; p.device = dev
        val have = o.getJSONArray("have").ints().take(64)
        p.sent += have; p.got += have
        change { phoneConnected(dev, true) }
        hub?.send(listOf(p.id), snapshot())
        spread()
    }

    /** Asked before a voice comes in: only for a part of that phone that is still missing. */
    private fun expect(p: Peer, head: JSONObject, size: Long): Bytes? {
        val id = head.getInt("part"); val s = state; val part = s.part(id) ?: return null
        val ok = s.phase == Phase.RECORDING && !part.done && size <= MAX_VOICE && s.player(part.playerId)?.device == p.device
        return if (ok && p.taking.add(id)) Bytes() else null
    }
    private fun received(p: Peer, head: JSONObject, bytes: ByteArray) {
        val id = head.getInt("part")
        val fx = runCatching { RoomJson.readFx(head.getJSONArray("fx")) }.getOrDefault(emptyList())
        work {
            val pcm = decode(bytes)
            ui {
                p.taking.remove(id)
                val dev = p.device
                if (dev.isEmpty()) return@ui
                if (pcm == null) { change { giveUp(dev, id) }; return@ui }
                val take = Performance(fit(id, pcm), if (state.rules.effects) fx else emptyList(), head.optInt("timing", -1))
                change {
                    if (submit(dev, id, take.timing)) { takes[id] = take; p.sent += id; p.got += id; publish(id, bytes, take) }
                }
            }
        }
    }

    /** Phones ask at nearly the same moment, so wait a blink and send one copy to all of them. */
    private fun sendClip(p: Peer, id: String) {
        if (state.films.none { it.clipId == id } || !p.films.add(id)) return
        wanted[id]?.let { it += p.id; return }
        wanted[id] = hashSetOf(p.id)
        main.postDelayed({
            val to = wanted.remove(id).orEmpty(); val c = clip(id)
            // A film of ours that an older version of the game doesn't have: a byte that is no film makes that phone pass its parts on instead of waiting
            if (!over && c?.kind == ClipKind.DRAWN) hub?.send(to, Blob(JSONObject().put("kind", "clip").put("id", id), 1) { java.io.ByteArrayInputStream(ByteArray(1)) })
            if (!over && c?.kind == ClipKind.VIDEO) work {
                val f = packs[id]?.takeIf { it.exists() } ?: runCatching { gear.pack(c) }.getOrNull()?.also { packs[id] = it }
                if (f != null && f.length() in 1..MAX_FLAP) hub?.send(to, Blob(JSONObject().put("kind", "clip").put("id", id), f.length()) { f.inputStream() })
            }
        }, 300)
    }
}
