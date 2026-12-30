package com.flapjaw.game.ui

import com.flapjaw.game.audio.FxSlot
import com.flapjaw.game.audio.RATE
import com.flapjaw.game.audio.msToSamples
import com.flapjaw.game.model.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.sin

/** The longest film a phone may be asked for: 3:30, six roles with effects, eight takes in store. */
class HeapTest {
    @Test fun longestFilmFitsAPhone() {
        // 256 MB is a common limit with largeHeap; leave 40 of them to the rest of the app and to the film before this one 20
        val p = ProcessBuilder(System.getProperty("java.home") + "/bin/java", "-Xmx196m", "-XX:+UseSerialGC", "-XX:MaxNewSize=6m", "-cp", System.getProperty("java.class.path"), Longest::class.java.name)
            .redirectErrorStream(true).start()
        val said = p.inputStream.bufferedReader().readText()
        assertEquals(said, 0, p.waitFor()); println(said)
    }
}

object Longest {
    @JvmStatic fun main(a: Array<String>) {
        val roles = List(6) { r -> Role("$r", "", 0, listOf(Cue(r * 30_000, r * 30_000 + 25_000))) }
        val clip = Clip("x", "", "", MAX_CLIP_MS, roles)
        val takes = (0 until 8).associateWith { r -> Performance(ShortArray(msToSamples(MAX_CLIP_MS)) { if (it / RATE / 30 == r) (4000 * sin(it / 40.0) * sin(it / 9000.0)).toInt().toShort() else (it % 5).toShort() }, listOf(FxSlot("echo"), FxSlot("jet"))) }
        val film = Film(0, "x", roles.indices.map { Part(it, 0, it, it) })
        val (pcm, mouths) = mixFilm(clip, film, takes) { val own = ShortArray(msToSamples(MAX_CLIP_MS)); val bed = ShortArray(own.size); own[0] = bed[1]; own } // both at once, as in Talk.bed
        check(pcm.size == msToSamples(MAX_CLIP_MS) && mouths.size == 6 && mouths.all { m -> m.any { it > 0.5f } })
        println("mixed ${pcm.size} samples")
    }
}
