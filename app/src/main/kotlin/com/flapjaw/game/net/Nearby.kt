package com.flapjaw.game.net

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.Handler
import android.os.Looper
import com.flapjaw.game.play.RoomAd
import java.io.Closeable
import java.util.concurrent.ConcurrentHashMap
import kotlin.concurrent.thread

private const val FORGET_MS = 8_000L

/** Keeps looking for rooms on this Wi-Fi. onChange comes on the main thread. */
class Nearby(ctx: Context, private val onChange: (List<RoomAd>) -> Unit) : Closeable {
    private val lan = Lan(ctx)
    private val lock = lan.multicastLock()
    private val nsd = ctx.getSystemService(Context.NSD_SERVICE) as? NsdManager
    private val main = Handler(Looper.getMainLooper())
    private val addresses = ConcurrentHashMap<String, String>()
    private val queue = ArrayDeque<NsdServiceInfo>()
    private var resolving = false
    @Volatile private var closed = false

    private val listener = object : NsdManager.DiscoveryListener {
        override fun onDiscoveryStarted(t: String) {}
        override fun onDiscoveryStopped(t: String) {}
        override fun onStartDiscoveryFailed(t: String, e: Int) {}
        override fun onStopDiscoveryFailed(t: String, e: Int) {}
        override fun onServiceFound(i: NsdServiceInfo) { main.post { queue.add(i); resolveNext() } }
        override fun onServiceLost(i: NsdServiceInfo) { addresses.remove(i.serviceName) }
    }

    init {
        runCatching { nsd?.discoverServices(NSD_TYPE, NsdManager.PROTOCOL_DNS_SD, listener) }
        thread(name = "flapjaw-nearby") {
            val heard = java.util.TreeMap<String, Pair<RoomAd, Long>>(); var last: List<RoomAd>? = null
            while (!closed) {
                val found = lan.search(addresses.values); val now = System.nanoTime() / 1_000_000
                found.forEach { heard[it.code] = it to now }
                // One missed answer must not make a room blink.
                heard.values.removeAll { now - it.second > FORGET_MS }
                val ads = heard.values.map { it.first }
                if (ads != last) { last = ads; main.post { if (!closed) onChange(ads) } }
                Thread.sleep(if (ads.isEmpty()) 300 else 1_500)
            }
        }
    }

    /** Android resolves only one service at a time. */
    private fun resolveNext() {
        if (resolving || closed) return
        val i = queue.removeFirstOrNull() ?: return
        resolving = true
        fun done() { main.post { resolving = false; resolveNext() } }
        runCatching {
            nsd!!.resolveService(i, object : NsdManager.ResolveListener {
                override fun onServiceResolved(r: NsdServiceInfo) { r.host?.let { addresses[i.serviceName] = Lan.show(it, r.port) }; done() }
                override fun onResolveFailed(r: NsdServiceInfo, e: Int) = done()
            })
        }.onFailure { done() }
    }

    override fun close() {
        if (closed) return
        closed = true
        runCatching { nsd?.stopServiceDiscovery(listener) }; runCatching { lock?.release() }
    }
}
