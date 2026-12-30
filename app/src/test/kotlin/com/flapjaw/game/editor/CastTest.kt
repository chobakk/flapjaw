package com.flapjaw.game.editor

import com.flapjaw.game.audio.RATE
import com.flapjaw.game.device.NetNumbers
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.io.RandomAccessFile
import java.nio.channels.FileChannel
import kotlin.math.*

/** Who speaks when, and the voices taken out, by the big networks; with made-up voices and faces only. */
class CastTest {
    private val nets = Nets { n -> RandomAccessFile("app/src/main/assets/nets/$n", "r").use { it.channel.map(FileChannel.MapMode.READ_ONLY, 0, it.length()) } }
    private val says = listOf(Triple(0, 1000, 4000), Triple(1, 5000, 8000), Triple(0, 9000, 12_000), Triple(1, 13_000, 17_500), Triple(2, 18_500, 23_000), Triple(0, 24_000, 28_000), Triple(2, 29_000, 32_000))
    private fun people(c: Talk, told: Int) = c.sort(told).let { (who, n) -> assertEquals(n, who.toSet().size); n }

    /** The same numbers as on a phone, see DeviceTests. */
    @Test fun networksGiveTheKnownNumbers() = nets.use { assertEquals("", NetNumbers.wrong(it, ::println).joinToString("\n")) }

    @Test fun asManyPeopleAsAskedFor() {
        val c = castOf(says); assertEquals(3, people(c, 0)); for (n in 1..6) assertEquals(n, people(c, n))
        assertEquals("nobody", 0, castOf(emptyList()).sort(3).second); assertEquals(1, people(castOf(listOf(Triple(0, 0, 200))), 4))
        // The one who talks most for longest needn't be the first to be parted, but nobody's pieces mix
        val (who, _) = c.sort(2); for (r in 0 until 7) assertEquals(1, who.indices.filter { c.pieces.run[it] == r }.map { who[it] }.toSet().size)
    }

    @Test fun twoTheEarTookForOne() {
        fun lone(vararg says: Triple<Int, Int, Int>) = castOf(says.toList()).pieces.let { p -> Cast(p, IntArray(p.size), emptyList(), null, FloatArray(p.size)) }
        val c = lone(Triple(0, 0, 4000), Triple(1, 5000, 9000), Triple(0, 10_000, 13_000)); val (who, n) = c.sort(0); assertEquals(2, n); assertEquals(listOf(true, false, true), listOf(0, 25, who.size - 1).map { who[it] == who[0] }); assertEquals("if the player says so", 1, people(c, 1))
        assertEquals("really one", 1, people(lone(Triple(0, 0, 4000), Triple(0, 5000, 9000)), 0)); assertEquals("a cough is nobody", 1, people(lone(Triple(0, 0, 9000), Triple(1, 10_000, 11_000)), 0))
    }

    @Test fun aCrowdSharesTheRolesThereAre() { val c = castOf(List(8) { Triple(it, it * 3000, it * 3000 + 2500) }); assertEquals(MAX_ROLES, people(c, 0)); assertEquals(8, people(c, 8)) }

    @Test fun whatIsSeenDecidesBetweenAlikeVoices() {
        // To the ear it is one person, but two faces take turns; the voice from outside the picture is somebody else
        val two = listOf(Triple(0, 0, 3000), Triple(0, 3500, 6500), Triple(0, 7000, 10_000), Triple(0, 10_500, 13_500), Triple(1, 14_000, 17_000)); val n = 75
        val face = IntArray(n) { if (it >= 60) -1 else it / 15 % 2 }
        val seen = Seen(Array(n) { i -> FloatArray(2) { if (face[i] < 0) 0f else if (it == face[i]) 4f else -4f } }, face, BooleanArray(n) { face[it] >= 0 }, arrayOf(floatArrayOf(6f, Seen.NEVER), floatArrayOf(Seen.NEVER, 6f)))
        assertEquals(2, people(castOf(two), 0)); val c = castOf(two, seen); val (who, k) = c.sort(0); assertEquals(3, k)
        for (i in 0 until 60) assertEquals("$i", who[face[i] * 15], who[i])
        // Kept as it was
        val f = File.createTempFile("cast", null); c.write(f); val g = Cast.read(f)!!; f.delete(); for (t in 0..4) assertArrayEquals(c.sort(t).first, g.sort(t).first); assertEquals(c.turns(who, k), g.turns(who, k)); assertArrayEquals(c.pitch, g.pitch, 0f)
        heardOf(5000, listOf(Triple(0, 0, 900))).write(f); assertNull("from an older version", Cast.read(f)); f.delete()
    }

    @Test fun aFilmOfOneBuzzingVoiceAndNoFaces() {
        val x = VoiceNetTest.talk; val half = File.createTempFile("ears", null).apply { delete() }; val far = ArrayList<Float>()
        val blank = Footage { each -> val p = Pic(160, 96); for (i in 0 until 250) each(i, p) }
        val c = nets.use { Cast.of(VoiceNetTest.net, it, x, blank, half) { f -> far += f } }; assertTrue("$far", far.zipWithNext().all { (a, b) -> b >= a - 1e-6f } && far.last() in 0.6f..1f)
        assertTrue(half.exists())
        // Ended while watching: what was heard is there, so the ear isn't asked again
        val d = nets.use { Cast.of(VoiceNetTest.net, it, FloatArray(x.size), null, half) }; half.delete(); assertEquals(c.size, d.size); assertArrayEquals(c.sort(0).first, d.sort(0).first)
        assertThrows(Cancelled::class.java) { nets.use { Cast.of(VoiceNetTest.net, it, x, null) { throw Cancelled() } } }
    }

    @Test fun takingOutGoesOnWhereItStopped() {
        val x = VoiceNetTest.talk; val mix = ShortArray(RATE * 9) { i -> (x[min(x.size - 1, i / 3)] * 9000 + 4000 * sin(i * 0.02) + 2000 * sin(i * 0.31)).toInt().toShort() }
        val f = File.createTempFile("voice", null).apply { delete() }
        nets.use { n ->
            val whole = Unmix.voice(mix, n); assertEquals(mix.size, whole.size); assertTrue("silent", whole.any { it.toInt() != 0 })
            assertThrows(Cancelled::class.java) { Unmix.voice(mix, n, f) { if (it > 0.5f) throw Cancelled() } }
            f.appendBytes(ByteArray(501)) // ended in the middle of writing
            var asked = 0; val rest = Unmix.voice(mix, n, f) { asked++ }; assertTrue("$asked", asked < 3); for (i in mix.indices) assertEquals("$i", whole[i].toInt(), rest[i].toInt())
            assertTrue(Unmix.voice(ShortArray(RATE), n).all { it.toInt() == 0 }); assertEquals(0, Unmix.voice(ShortArray(0), n).size)
        }; f.delete()
    }

    @Test fun facesAreFollowedAndCutsFound() {
        val still = MutableList(50) { 2f }; still[25] = 60f; assertEquals(listOf(0, 25, 50), Faces.cuts(still))
        // One face drifts to the right through the cut, another is only there before it
        fun box(x: Float) = floatArrayOf(x, 20f, x + 60, 90f, 0.9f) + FloatArray(10)
        val t = Faces.tracks(List(50) { i -> listOf(box(100f + i)) + if (i < 25) listOf(box(300f)) else emptyList() }, listOf(0, 25, 50))
        assertEquals(listOf(0 to 25, 0 to 25, 25 to 50), t.map { it.start to it.end }.sortedBy { it.first })
    }
}
