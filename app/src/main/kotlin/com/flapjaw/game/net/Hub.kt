package com.flapjaw.game.net

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import org.json.JSONObject
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.util.concurrent.ConcurrentHashMap
import kotlin.concurrent.thread

const val NSD_TYPE = "_flapjaw._tcp."

/** What the host hears. All calls come on network threads. */
interface HubEvents {
    fun onJson(peer: Int, o: JSONObject)
    fun onChunk(peer: Int, id: Int, frame: ByteArray)
    fun onGone(peer: Int)
    /** [Hub.address] changed. */
    fun onMoved()
}

/** The host's end: lets guests in, keeps their connections, and makes the room findable for as long as it is open. Opening blocks. */
class Hub(private val ctx: Context, val code: String) {
    private val lan = Lan(ctx)
    private val server = try { ServerSocket(Lan.PORT) } catch (_: Exception) { ServerSocket(0) }
    private val pipes = ConcurrentHashMap<Int, Pipe>()
    private val lock = lan.multicastLock()
    @Volatile private var closed = false
    @Volatile private var ears: DatagramSocket? = null
    val port: Int get() = server.localPort
    /** What a guest can type to get here. Follows the phone when it changes Wi-Fi or turns on its hotspot. */
    @Volatile var address = ownAddress(); private set
    /** What people looking around see. */
    @Volatile private var ad = ""

    init { advertise("", 0) }
    fun advertise(name: String, players: Int) { ad = JSONObject().put("t", "room").put("code", code).put("name", name).put("players", players).put("port", port).toString() }

    private fun ownAddress() = Lan.addresses().firstOrNull()?.let { Lan.show(it.second.address, port) }.orEmpty()

    fun start(events: HubEvents) {
        thread(name = "flapjaw-accept") {
            var next = 1
            while (!closed) {
                val s = try { server.accept() } catch (_: Exception) { if (closed) break; Thread.sleep(200); continue }
                if (pipes.size >= 24) { s.close(); continue }
                val id = next++
                try {
                    val pipe = Pipe(s, { o -> if (o.getString("t") == "peek") drop(id, JSONObject(ad)) else events.onJson(id, o) }, { b, f -> events.onChunk(id, b, f) }, { pipes.remove(id); events.onGone(id) }, MAX_GUEST_NEWS)
                    pipes[id] = pipe; pipe.start()
                    if (closed) pipe.finish() // came in while end() was hanging up on the others
                } catch (_: Exception) { pipes.remove(id); s.close() }
            }
        }
        thread(name = "flapjaw-answer") { answerShouts() }
        thread(name = "flapjaw-watch") {
            var beacon = register()
            while (!closed) {
                Thread.sleep(2_000)
                val now = ownAddress()
                if (now != address && !closed) { address = now; unregister(beacon); beacon = register(); events.onMoved() }
            }
            unregister(beacon)
        }
    }

    private fun answerShouts() {
        while (!closed) {
            try {
                DatagramSocket(null).use { s ->
                    s.reuseAddress = true; s.bind(InetSocketAddress(Lan.PORT)); ears = s
                    val p = DatagramPacket(ByteArray(64), 64)
                    while (!closed) {
                        p.length = 64; s.receive(p)
                        val from = p.address
                        if (String(p.data, 0, p.length) == Lan.PROBE && (from.isSiteLocalAddress || from.isLoopbackAddress || from.isLinkLocalAddress))
                            runCatching { lan.answer(InetSocketAddress(from, p.port), ad) }
                    }
                }
            } catch (_: Exception) { if (!closed) Thread.sleep(2_000) }
        }
    }

    // NSD is one of three ways to be found, so its failures don't matter much.
    private fun nsd() = ctx.getSystemService(Context.NSD_SERVICE) as? NsdManager
    private fun register(): NsdManager.RegistrationListener {
        val l = object : NsdManager.RegistrationListener {
            override fun onServiceRegistered(i: NsdServiceInfo) {}
            override fun onRegistrationFailed(i: NsdServiceInfo, e: Int) {}
            override fun onServiceUnregistered(i: NsdServiceInfo) {}
            override fun onUnregistrationFailed(i: NsdServiceInfo, e: Int) {}
        }
        val info = NsdServiceInfo().apply { serviceName = "Flapjaw $code"; serviceType = NSD_TYPE; setPort(server.localPort) }
        runCatching { nsd()?.registerService(info, NsdManager.PROTOCOL_DNS_SD, l) }
        return l
    }
    private fun unregister(l: NsdManager.RegistrationListener) { runCatching { nsd()?.unregisterService(l) } }

    fun send(peers: Collection<Int>, o: JSONObject) = peers.forEach { pipes[it]?.send(o) }
    fun send(peers: Collection<Int>, b: Blob) = peers.forEach { pipes[it]?.send(b) }
    fun pass(peers: Collection<Int>, o: JSONObject) = peers.forEach { pipes[it]?.pass(o) }
    /** Says [last] and hangs up. */
    fun drop(peer: Int, last: JSONObject? = null) { pipes[peer]?.let { if (last != null) it.send(last); it.finish() } }
    /** Says [last] to everyone and shuts the room. */
    fun end(last: JSONObject) {
        closed = true
        pipes.keys.forEach { drop(it, last) }
        runCatching { server.close() }; runCatching { ears?.close() }; runCatching { lock?.release() }
    }
}
