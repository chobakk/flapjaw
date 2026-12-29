package com.flapjaw.game.net

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import com.flapjaw.game.play.RoomAd
import org.json.JSONObject
import java.io.DataInputStream
import java.io.IOException
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.InterfaceAddress
import java.net.NetworkInterface
import java.net.Socket
import java.net.SocketTimeoutException
import java.util.concurrent.ConcurrentHashMap
import kotlin.concurrent.thread

/** The Wi-Fi around this phone, which may be its own hotspot. Everything that touches the network blocks. */
class Lan(ctx: Context) {
    private val app = ctx.applicationContext
    private val cm = app.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    private fun wifis(): List<Network> = runCatching {
        cm.allNetworks.filter { n -> cm.getNetworkCapabilities(n)?.let { it.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) || it.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) } == true }
    }.getOrDefault(emptyList())

    /**
     * The network this address sits on. When a Wi-Fi has no internet (a hotspot without data) or a VPN is on, Android sends
     * everything elsewhere unless the socket is tied to the Wi-Fi. Null for our own hotspot, which needs no tying.
     */
    private fun networkOf(a: InetAddress) = wifis().firstOrNull { n -> cm.getLinkProperties(n)?.routes?.any { !it.isDefaultRoute && it.matches(a) } == true }

    fun dial(to: InetSocketAddress, timeoutMs: Int = 4_000): Socket {
        val s = Socket()
        try {
            // Some VPNs forbid this; then the normal way is the only one left.
            networkOf(to.address)?.let { runCatching { it.bindSocket(s) } }
            s.connect(to, timeoutMs)
            return s
        } catch (e: Exception) { s.close(); throw e as? IOException ?: IOException(e) }
    }

    private fun datagrams(towards: InetAddress) = DatagramSocket().also { s -> networkOf(towards)?.let { runCatching { it.bindSocket(s) } } }

    /** Answers someone's [PROBE]. From a new socket each time, since that has to be tied to where the question came from. */
    fun answer(to: InetSocketAddress, ad: String) { datagrams(to.address).use { s -> val b = ad.toByteArray(); s.send(DatagramPacket(b, b.size, to)) } }

    /** On a hotspot the gateway is the phone that shares it, and often that phone is the host. */
    fun gateways(): List<InetAddress> = wifis().flatMap { n -> cm.getLinkProperties(n)?.routes.orEmpty().filter { it.isDefaultRoute }.mapNotNull { it.gateway } }.filter { it is Inet4Address && !it.isAnyLocalAddress }.distinct()

    /**
     * One look around: shouts to everyone on the Wi-Fi and knocks at the gateway and at [known] addresses, because each way
     * fails on some phones and routers. Takes about a second.
     */
    fun search(known: Collection<String> = emptyList(), shoutTo: List<InetAddress> = addresses().mapNotNull { it.second.broadcast }): List<RoomAd> {
        val found = ConcurrentHashMap<String, RoomAd>()
        val asking = shoutTo.map { a -> thread { runCatching { shout(a) { found[it.code] = it } } } } +
            (known + gateways().map { show(it, PORT) }).distinct().map { a -> thread { peek(a)?.let { if (!found.containsKey(it.code)) found[it.code] = it } } }
        val end = System.nanoTime() + 1_600_000_000L
        asking.forEach { it.join(maxOf(1, (end - System.nanoTime()) / 1_000_000)) }
        return found.values.sortedBy { it.code }
    }

    private fun shout(to: InetAddress, onAd: (RoomAd) -> Unit) = datagrams(to).use { s ->
        s.broadcast = true
        val probe = PROBE.toByteArray(); val end = System.nanoTime() + 1_000_000_000L
        repeat(2) { round -> // these packets get lost easily
            s.send(DatagramPacket(probe, probe.size, to, PORT))
            while (true) {
                val left = (end - System.nanoTime()) / 1_000_000 - (1 - round) * 600
                if (left <= 0) break
                s.soTimeout = left.toInt()
                val p = DatagramPacket(ByteArray(512), 512)
                try { s.receive(p) } catch (_: SocketTimeoutException) { break }
                runCatching { onAd(ad(JSONObject(String(p.data, 0, p.length)), p.address)) }
            }
        }
    }

    /** Asks the room at one address about itself; null when nobody answers. */
    fun peek(address: String): RoomAd? = runCatching {
        val at = parse(address)!!
        dial(at, 1_200).use { s ->
            s.soTimeout = 1_200
            Pipe.writeFrame(s.getOutputStream(), Pipe.encode(JSONObject().put("t", "peek")))
            val input = DataInputStream(s.getInputStream())
            var f = Pipe.readFrame(input); while (f.isEmpty()) f = Pipe.readFrame(input)
            ad(JSONObject(f.decodeToString(1)), at.address)
        }
    }.getOrNull()

    private fun ad(o: JSONObject, from: InetAddress) =
        RoomAd(o.getString("code").also { require(it.matches(Regex("[A-Z]{4}"))) }, o.getString("name").take(16), o.getInt("players"), show(from, o.getInt("port")))

    /** Without this lock many phones throw away packets that are not addressed to them alone. Null if the phone won't. */
    fun multicastLock(): WifiManager.MulticastLock? = runCatching {
        (app.getSystemService(Context.WIFI_SERVICE) as WifiManager).createMulticastLock("flapjaw").apply { setReferenceCounted(false); acquire() }
    }.getOrNull()

    companion object {
        const val PORT = 47470
        const val PROBE = "flapjaw?"

        /** "192.168.1.5", "192.168.1.5:47470" or "[fe80::1%wlan0]:47470", typed with any digits. Null when it can't be one. */
        fun parse(text: String): InetSocketAddress? {
            val s = text.trim().map { if (it.isDigit()) '0' + Character.digit(it, 10) else if (it == '٫') '.' else it }.joinToString("")
            val m = Regex("""(?:\[([0-9a-fA-F:.%\w]+)]|(\d{1,3}(?:\.\d{1,3}){3}))(?::(\d{1,5}))?""").matchEntire(s) ?: return null
            val port = m.groupValues[3].ifEmpty { "$PORT" }.toInt()
            val host = m.groupValues[1].ifEmpty { m.groupValues[2] }
            if (port !in 1..65535 || (m.groupValues[2].isNotEmpty() && host.split('.').any { it.toInt() > 255 }) || (m.groupValues[1].isNotEmpty() && ':' !in host)) return null
            // A literal, so this never asks a name server.
            return runCatching { InetSocketAddress(InetAddress.getByName(host), port) }.getOrNull()
        }

        fun show(host: InetAddress, port: Int) = host.hostAddress.orEmpty().let { if (':' in it) "[$it]" else it } + if (port == PORT) "" else ":$port"

        /** This phone's own local IPv4 addresses by interface name, a hotspot first. Mobile data and VPN don't count. */
        fun addresses(): List<Pair<String, InterfaceAddress>> = runCatching {
            NetworkInterface.getNetworkInterfaces().toList()
                .filter { n -> n.isUp && !n.isLoopback && !n.isPointToPoint && listOf("rmnet", "ccmni", "tun", "ppp", "dummy", "docker").none { n.name.startsWith(it) } }
                .flatMap { n -> n.interfaceAddresses.filter { it.address is Inet4Address && it.address.isSiteLocalAddress }.map { n.name to it } }
                .sortedBy { (name, _) -> if (Regex("(ap|swlan|softap|wlan[1-9]).*").matches(name)) 0 else if (name.startsWith("wlan")) 1 else 2 }
        }.getOrDefault(emptyList())
    }
}
