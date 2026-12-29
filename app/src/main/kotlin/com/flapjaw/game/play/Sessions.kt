package com.flapjaw.game.play

import android.content.Context
import android.os.Handler
import android.os.Looper
import com.flapjaw.game.MainActivity
import com.flapjaw.game.editor.ClipStore
import com.flapjaw.game.net.*
import java.io.Closeable
import java.io.IOException
import java.util.UUID
import kotlin.concurrent.thread

/** A room someone can walk into, at host:port. */
data class RoomAd(val code: String, val hostName: String, val players: Int, val address: String = "")

object Sessions {
    /** Letters that can't be mistaken for each other and don't spell anything. */
    private const val LETTERS = "BCDFGHJKLMNPQRSTVWXZ"

    /** Everyone on this phone. */
    fun local(act: MainActivity): Session = HostSession(gear(act), null)

    /** Open a room for phones on the same Wi-Fi or on this phone's hotspot. onFail gets a T key. */
    fun host(act: MainActivity, onReady: (Session) -> Unit, onFail: (String) -> Unit) {
        val gear = gear(act)
        thread(name = "flapjaw-open") {
            val hub = runCatching { Hub(act.applicationContext, List(4) { LETTERS.random() }.joinToString("")) }.getOrNull()
            Handler(Looper.getMainLooper()).post { if (hub == null) onFail("play.cantOpen") else enter(act, HostSession(gear, hub), onReady) }
        }
    }
    private fun enter(act: MainActivity, s: Session, onReady: (Session) -> Unit) { if (act.isDestroyed) s.leave() else onReady(s) }

    /** By 4-letter code or typed host:port. */
    fun join(act: MainActivity, codeOrAddress: String, onReady: (Session) -> Unit, onFail: (String) -> Unit) {
        val text = codeOrAddress.trim()
        if ('.' in text || '٫' in text || ':' in text) return knock(act, text, onReady, onFail)
        val code = text.uppercase(java.util.Locale.ROOT)
        if (!code.matches(Regex("[A-Z]{4}"))) return onFail("play.badCode")
        val main = Handler(Looper.getMainLooper())
        var search: Closeable? = null
        val giveUp = Runnable { search?.close(); onFail("play.notFound") }
        search = nearby(act) { ads -> ads.firstOrNull { it.code == code }?.let { search?.close(); main.removeCallbacks(giveUp); knock(act, it.address, onReady, onFail) } }
        main.postDelayed(giveUp, 8_000)
    }

    private fun knock(act: MainActivity, address: String, onReady: (Session) -> Unit, onFail: (String) -> Unit) {
        var at = Lan.parse(address) ?: return onFail("play.badAddress")
        val lan = Lan(act)
        // After a break the host may have a new address, so every other call looks for the room by its code.
        GuestSession(gear(act)) { tries, code ->
            if (tries % 2 == 1) at = lan.search().firstOrNull { it.code == code }?.let { Lan.parse(it.address) } ?: throw IOException("not here")
            lan.dial(at)
        }.start({ enter(act, it, onReady) }, onFail)
    }

    /** Watch rooms on this Wi-Fi until closed. */
    fun nearby(act: MainActivity, onChange: (List<RoomAd>) -> Unit): Closeable = Nearby(act.applicationContext, onChange)

    private fun gear(act: MainActivity): Gear {
        val ctx = act.applicationContext
        return Gear(act.prefs.device, key(ctx), ctx.cacheDir, { ClipStore.all(ctx) }, { ClipStore.get(ctx, it) }, { ClipStore.pack(ctx, it) }, { ClipStore.install(ctx, it) })
    }

    private fun key(ctx: Context): String {
        val p = ctx.getSharedPreferences("play", 0)
        return p.getString("key", null) ?: UUID.randomUUID().toString().also { p.edit().putString("key", it).apply() }
    }
}
