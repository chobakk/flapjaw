// build.sh compiles tests as a stranger to main, so internals need this
@file:Suppress("INVISIBLE_MEMBER", "INVISIBLE_REFERENCE")

package com.flapjaw.game.audio

import com.flapjaw.game.model.Cue
import com.flapjaw.game.model.Role
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*

/** Prints a table of takes and what they get, and holds the borders between them. */
class TimingTest {
    /**
     * How loud real people talk, one hex digit for 20 ms (as Waves writes it), eight seconds each: the beginnings of LibriSpeech
     * 3080-5032-0008, 533-1066-0002, 1998-15444-0002, 3005-163389-0006, 2609-156975-0004, (c) 2014 Vassil Panayotov, CC BY 4.0, openslr.org/12. Only their loudness is here, not their voices.
     */
    private val people = listOf(
        "3179aa8366778787642222468899988753365556794101226beededcbaaa99986235531145528ccbaa9999987544563222210000000000000000000000000000000000000000000038abbdedcccbbabcca62111109ffffffedcbbaa85355666469877788888876566420000007887765554200000000000000000000000000000000000000000000000000ac59ccddda854567767677646458eefffffedddcbaaaaa99baa9aaaaacccdccbaaa99aba62143555656766210321344444446664100004555543300000",
        "dfffffb9bc866646526cfca9addefda6310006cca4244100000225566566420000013100000000000000000000000000000000006bcca46aba8863100033321034cfffb521000783138deb52158aa8669bccdddb9a88a97831000000788886310000000000000000000000000000039dddedcecabb97621000000000545763100000569989ceedccda73138742000000bfc8310000079bbbcb523310888631000218eddcca731001317db99973100016536cba965986679bc86210188731000000007bccb8752100",
        "000000000000000000000000007cc5211bcb521bddefffee8310a983100004d731006bc831007883101210bfffda985210047aba941038a731000297673100000098310037555654216666788952100000000000000000000000a83100acbc738aba7310000fffda865678310004a9ab521aa99987766665442000006866521000000000000000000000000000000006acddcdcc731000005762100069866778887477898bccba420000000000000000000085210052108bccdddfedfb52117521000077aa521000",
        "000000000000000000000000026acedbbba76533200007abb9888889accaaaa87555799a88852100352100000567aacc6210000000841952100000000000000000000000155642100000007effffffdecba74657732212579bbcbaa99987442100006655444221000047776444334643349aaabbaa985210000000000000000000000455523788842000762bccec876248aa941002345579aabbcccded94100007310043159baacca875221311000000246862588742100000005cfffd9a62424200005310000000",
        "000000000000000000129bdb85469bcccbbabcbbeec6348accba87325210005239efe743118a878762100000000011167521005bcca986210006bcecccccaaab9545898877973217efffffffddccccbbcb9767666a42210000000454762101521000000000000000000066631284cfffd947664bcceeaabbccdcccbcaa88531029831167aacccc988ab86313311100001a8a95237b94100047998875212010000000369b9baaa98898521044158a9897310000000000000000000000000000003599623abdccbbcc").map(Waves::read)
    private val cues = listOf(Cue(1000, 3800), Cue(6000, 8400), Cue(11200, 14000)); private val spans = cues.map { it.startMs / 20 until it.endMs / 20 }
    private val n = 800 // 16 seconds

    /** Somebody's words cut in three and laid into the lines, whatever the film does there. */
    private fun placed(who: FloatArray) = FloatArray(n).also { out -> var k = 0; for (s in spans) for (i in s) out[i] = who[k++ % who.size] }
    /** The same, but beginning and ending with each line. */
    private fun fitted(who: FloatArray) = FloatArray(n).also { out -> var k = 0; for (s in spans) { val len = s.last - s.first + 1; val part = (k until k + len).map { who[it % who.size] }.dropWhile { it <= 0.1f }.dropLastWhile { it <= 0.1f }; k += len; for (i in s) out[i] = part[(i - s.first) * part.size / len] } }
    /** Somebody's words, said while the [film] talks and held while it pauses for 200 ms or more. */
    private fun dubbed(film: FloatArray, who: FloatArray) = FloatArray(n).also { out -> var k = 0; var i = 0; val words = who.filter { it > 0.1f }
        while (i < n) { var j = i; while (j < n && film[j] <= 0.1f) j++; val pause = j - i >= 10; if (j > i) { if (!pause) for (x in i until j) out[x] = words[k++ % words.size]; i = j; continue }; out[i++] = words[k++ % words.size] } }
    private fun later(w: FloatArray, ms: Int) = FloatArray(n) { w.getOrElse(it - ms / 20) { 0f } }
    /** A take with that loudness, in a room that is never quite silent. */
    private fun take(w: FloatArray, level: Float = 0.2f, room: Float = 0.0004f): ShortArray { val noise = Noise(5); return ShortArray(n * FRAME) { toShort(noise.next() * (w[it / FRAME].pow(1 / 0.6f) * level + room)) } }

    @Test fun table() {
        val drawn = (1..5).map { Mixer.mouth(Mumble.voice(Role("r$it", "", 0, cues), n * 20, it)).copyOf(n) }; val real = people.map(::placed); val bad = ArrayList<String>()
        /** [own]: whose words are heard, never the film's own. */
        fun row(what: String, low: Int, high: Int, films: List<FloatArray>, known: Boolean = true, make: (FloatArray, FloatArray) -> ShortArray) {
            val all = films.indices.flatMap { f -> listOf(1, 2).map { Timing.of(if (known) films[f] else null, cues, make(films[f], people[(f + it) % people.size])).score } }
            val mean = all.average().roundToInt(); println("%-58s %3d   %3d to %3d".format(what, mean, all.minOrNull(), all.maxOrNull())); if (mean !in low..high) bad += "$what: $mean, not in $low..$high"
        }
        println("\n%-58s mean  lowest to highest".format("take"))
        for ((name, films) in listOf("real line" to real, "mumbled line" to drawn)) {
            row("$name: itself", 97, 100, films) { f, _ -> take(f) }
            row("$name: itself, whispered", 97, 100, films) { f, _ -> take(f, 0.012f, 0.0002f) }
            row("$name: itself, shouted", 97, 100, films) { f, _ -> take(f, 1f) }
            row("$name: itself, in a loud room", 75, 100, films) { f, _ -> take(f, room = 0.05f) }
            row("$name: itself, 100 ms late", 95, 100, films) { f, _ -> take(later(f, 100)) }
            row("$name: itself, 100 ms early", 95, 100, films) { f, _ -> take(later(f, -100)) }
            row("$name: other words, pausing with it", 75, 100, films) { f, w -> take(dubbed(f, w)) }
            row("$name: the same, 100 ms late and soft", 75, 100, films) { f, w -> take(later(dubbed(f, w), 100), 0.03f) }
            row("$name: other words in their own rhythm, in place", 40, 80, films) { _, w -> take(fitted(w)) }
            row("$name: itself, 400 ms late", 10, 45, films) { f, _ -> take(later(f, 400)) }
            row("$name: itself, 800 ms late", 0, 15, films) { f, _ -> take(later(f, 800)) }
            row("$name: talking all the way through", 0, 25, films) { _, w -> val words = w.filter { it > 0.1f }; take(FloatArray(n) { words[it % words.size] }) }
            row("$name: a hum all the way through", 0, 10, films) { _, _ -> ShortArray(n * FRAME) { (6000 * sin(it / 40.0)).toInt().toShort() } }
            row("$name: a quiet room", 0, 5, films) { f, _ -> take(FloatArray(f.size)) }
            row("$name: a loud fan", 0, 10, films) { f, _ -> take(FloatArray(f.size), room = 0.06f) }
            row("$name: nothing at all", 0, 0, films) { _, _ -> ShortArray(n * FRAME) }
        }
        row("no wave: other words in the right place", 80, 100, real, false) { _, w -> take(FloatArray(n) { i -> if (spans.any { i in it }) maxOf(0.4f, w[i % w.size]) else 0f }) }
        row("no wave: the same, 400 ms late", 10, 60, real, false) { _, w -> take(later(FloatArray(n) { i -> if (spans.any { i in it }) maxOf(0.4f, w[i % w.size]) else 0f }, 400)) }
        row("no wave: talking all the way through", 0, 25, real, false) { _, w -> val words = w.filter { it > 0.1f }; take(FloatArray(n) { words[it % words.size] }) }
        row("no wave: a hum all the way through", 0, 10, real, false) { _, _ -> ShortArray(n * FRAME) { (6000 * sin(it / 40.0)).toInt().toShort() } }
        assertEquals(emptyList<String>(), bad)
    }

    @Test fun saysWhere() {
        val f = placed(people[0]); val good = Timing.of(f, cues, take(f)); assertEquals(6, good.hits.size); assertTrue("${good.late}", abs(good.late) < 40)
        val slow = Timing.of(f, cues, take(later(f, 300))); assertTrue("${slow.late}", slow.late > 160); val quick = Timing.of(f, cues, take(later(f, -300))); assertTrue("${quick.late}", quick.late < -160)
        // Only the last line was missed
        val two = Timing.of(f, cues, take(FloatArray(n) { if (it < 500) f[it] else 0f })); assertTrue("${two.hits}", two.hits.size == 4 && two.hits.all { it < 9000 }); assertTrue("${two.score}", two.score in 30..75); assertTrue("a line left out is not a late one: ${two.late}", two.late <= 160)
    }

    /** In a video of one's own a line can have no voice, or crumbs of one: saying it must not cost anything, and leaving it out must not pay. */
    @Test fun linesWithoutAVoice() {
        for (gone in spans) for (crumb in listOf(0f, 0.2f)) { val f = placed(people[1]).also { for (i in gone) it[i] = if (i < gone.first + 8) crumb else 0f }; val said = FloatArray(n) { if (it in gone) 0.8f else f[it] }
            val all = Timing.of(f, cues, take(said)).score; val less = Timing.of(f, cues, take(FloatArray(n) { if (it in gone) 0f else f[it] })).score; assertTrue("$all and $less", all >= 95 && less in 30..85) }
    }

    @Test fun shortAndLongLines() {
        fun on(q: Cue, from: Int, to: Int) = Timing.of(null, listOf(q), take(FloatArray(n) { if (it * 20 in from until to) 0.8f else 0f })).score
        // "No!", a little short of its place, and one note held for 14 seconds
        assertTrue("${on(Cue(2000, 2500), 2060, 2400)}", on(Cue(2000, 2500), 2060, 2400) >= 85); assertEquals(100, on(Cue(1000, 15_000), 1000, 15_000)); assertEquals(0, on(Cue(2000, 2500), 0, 16_000))
    }

    @Test fun oddFilms() {
        assertEquals(0, Timing.of(null, emptyList(), take(FloatArray(n) { 1f })).score); assertEquals(0, Timing.of(FloatArray(3), cues, ShortArray(10)).score)
        // A line from the very first to the very last moment, lines out of order and on top of each other, a wave that ends early
        val all = take(placed(people[1])); for (q in listOf(listOf(Cue(0, 16_000)), listOf(Cue(6000, 8400), Cue(1000, 3800), Cue(3000, 3900)), listOf(Cue(15_990, 40_000)))) assertTrue(Timing.of(people[2].copyOf(90), q, all).score in 0..100)
        // Two lines of one's own with a breath between them are both met
        val close = listOf(Cue(1000, 2500), Cue(2900, 4500)); val f = FloatArray(n) { i -> if (close.any { i * 20 in it.startMs until it.endMs }) 0.8f else 0f }; assertEquals(100, Timing.of(null, close, take(f)).score)
    }
}
