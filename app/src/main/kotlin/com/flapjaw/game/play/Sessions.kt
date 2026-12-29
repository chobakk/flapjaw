package com.flapjaw.game.play

import com.flapjaw.game.MainActivity
import java.io.Closeable

/** A room someone can walk into. address is host:port nearby, or empty for a relay room. */
data class RoomAd(val code: String, val hostName: String, val players: Int, val address: String = "")

object Sessions {
    /** Everyone on this phone. */
    fun local(act: MainActivity): Session = TODO()
    /** Open a room. internet=false: same Wi-Fi or hotspot. internet=true: through Prefs.server. onFail gets a T key. */
    fun host(act: MainActivity, internet: Boolean, onReady: (Session) -> Unit, onFail: (String) -> Unit) {}
    /** By 4-letter code (nearby first, then relay) or typed host:port. */
    fun join(act: MainActivity, codeOrAddress: String, onReady: (Session) -> Unit, onFail: (String) -> Unit) {}
    /** Watch rooms on this Wi-Fi until closed. */
    fun nearby(act: MainActivity, onChange: (List<RoomAd>) -> Unit): Closeable = Closeable {}
    fun publicRooms(act: MainActivity, onResult: (List<RoomAd>?) -> Unit) = onResult(null)
}
