package com.flapjaw.game.play

import android.os.Looper
import com.flapjaw.game.Shot
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import java.time.Duration

/** One of two phones on a make-believe hotspot. Skipped unless run by app/src/test/two_phones.py, which also plays the weather. */
@RunWith(RobolectricTestRunner::class)
class TwoPhonesTest {
    private val role: String? = System.getenv("FLAPJAW_PHONE")
    private fun note(s: String) { println("$role: $s"); System.out.flush() }
    private fun wait(what: String, seconds: Int, until: () -> Boolean) {
        val end = System.nanoTime() + seconds * 1_000_000_000L
        while (!until()) { if (System.nanoTime() > end) fail("waited for $what"); shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(5)); Thread.sleep(5) }
    }

    @Test fun phone() {
        assumeTrue(role != null)
        val act = Shot.app(); var s: Session? = null; var why = ""
        if (role == "host") {
            Sessions.host(act, { s = it }, { why = it }); wait("room", 20) { s != null || why != "" }; val h = s!!
            h.addPlayer("Ana"); note("room ${h.state.code} ${h.address}")
            var on: Boolean? = null; var at = h.address
            wait("the end", 250) {
                val now = h.state.players.getOrNull(1)?.connected
                if (now != on) { on = now; note(if (now == true) "guest in" else "guest out") }
                if (h.address != at) { at = h.address; note("now at $at") }
                h.state.chat.any { it.text == "bye" }
            }
            h.leave(); Thread.sleep(500)
        } else {
            Sessions.join(act, System.getenv("FLAPJAW_CODE")!!, { s = it }, { why = it }); wait("way in", 40) { s != null || why != "" }; assertEquals("", why); val g = s!!
            val id = g.addPlayer("Cy"); note("joined")
            var bad: String? = null; val end = System.nanoTime() + System.getenv("FLAPJAW_SECONDS")!!.toLong() * 1_000_000_000
            wait("the show", 250) { if (g.problem != bad) { bad = g.problem; note(bad ?: "all fine") }; System.nanoTime() > end && bad == null }
            g.chat(id, "bye"); wait("goodbye", 20) { g.problem == "play.hostLeft" }; note("host left")
        }
    }
}
