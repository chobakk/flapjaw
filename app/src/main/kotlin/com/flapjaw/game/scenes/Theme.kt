package com.flapjaw.game.scenes

import kotlin.math.min

/** The theatre's music. One bar of 6/8 lasts exactly a second and all tunes keep the same phrases of eight bars, so one can take over from another on any beat.
 * [bars] must stay a multiple of eight. */
enum class Tune(val bars: Int, internal val gain: Float) { MAIN(80, 0.62f), CALM(32, 0.6f), TENSE(32, 0.66f), WIN(32, 0.68f) }

/** Our own dances in D minor: santur, tar, bass, clarinet, squeezebox and Persian hand drums. */
internal object Theme {
    /** Bars played once more after the last one. By then all that rang over the end is in the sound, so the loop goes on after the same bars at the start. */
    const val LEAD = 4

    // One text per bar, split evenly into eighths or sixteenths. Numbers are MIDI notes, .5 a quarter tone; "." holds the note before, "_" rests
    private val HOME = listOf("74 . 77 76 . 74", "81 . . 77 . .", "82 . 81 79 . 77", "81 . . . . _", "77 . 79 81 . 82", "79 . 77 76 . 74", "73 . 76 79 . 77", "76 . 73 69 . _")
    private val DONE = HOME.take(6) + listOf("76 77 76 73 . 76", "74 . . 74 _ _")
    private val AWAY = listOf("81 . 77 81 . 84", "79 . 76 79 . .", "82 . 79 82 . 86", "81 . 77 74 . .", "82 81 82 86 . 82", "79 . 82 79 . 77", "76 77 79 81 . 79", "76 . 73 69 . .")
    private val RUN = listOf("74 76 77 76 74 . 77 . 81 . 77 .", "72 74 76 74 72 . 76 . 79 . 76 .", "70 72 74 72 70 . 74 . 77 . 74 .", "69 70 73 70 69 . 73 . 76 . 79 .",
        "81 82 81 79 77 . 81 . 77 . 74 .", "79 81 79 77 76 . 79 . 76 . 72 .", "77 79 77 76 74 . 77 . 74 . 70 .", "73 74 76 77 79 . 76 . 73 . 69 .")
    /** Free singing over a drone, with the flattened second of Persian scales. */
    private val SONG = listOf("81 . . . . .", "79 . . 77 . .", "75.5 . . . . .", "77 . 75.5 74 . .", "79 . . . . 81", "82 . . 81 . 79", "77 . 75.5 74 . 75.5", "74 . . . . .")
    private val RIFF = listOf("50 . 50 62 . 57", "60 . 57 58 57 55", "50 . 50 62 . 63.5", "65 63.5 62 60 . 57")
    private val LOW = listOf("62 . . . . 64", "65 . . 69 . .", "70 . . 69 . 67", "69 . . . . .", "65 . . 67 . 69", "67 . . . . 65", "64 . . 65 . 64", "61 . . . . _")
    private val LOWDONE = LOW.take(6) + listOf("61 . . 64 . 61", "62 . . . . .")
    private val CREEP = listOf("62 _ 65 64 _ 62", "68 _ _ 69 _ _", "67 _ 66 67 _ 70", "69 . . _ _ _", "65 _ 64 65 _ 70", "67 _ 66 67 _ 62", "61 _ 64 67 _ 70", "69 _ 68 69 _ _")
    private val GLORY = listOf("77 . 81 79 . 77", "84 . . 81 . .", "86 . 84 82 . 81", "84 . . . . _", "81 . 82 84 . 86", "82 . 81 79 . 77", "76 . 79 82 . 81", "79 . 76 72 . _")
    private val GLORYDONE = GLORY.take(6) + listOf("79 81 79 76 . 79", "77 . . 77 _ _")
    private val PARADE = listOf("81 . 79 77 . 74", "77 . . 81 . .", "82 . 81 79 . 77", "79 . . 76 . .", "84 . 81 77 . 81", "82 . 86 82 . 77", "79 82 81 79 . 76", "72 74 76 79 . 82")

    private class Chord(val low: Int, vararg val notes: Int)
    private val DM = Chord(38, 62, 65, 69); private val GM = Chord(43, 62, 67, 70); private val BB = Chord(46, 62, 65, 70); private val AA = Chord(45, 61, 64, 69); private val F = Chord(41, 60, 65, 69); private val CC = Chord(48, 60, 64, 67)
    private val HOMES = listOf(DM, DM, GM, DM, BB, GM, AA, AA); private val DONES = listOf(DM, DM, GM, DM, BB, GM, AA, DM); private val AWAYS = listOf(F, CC, GM, DM, BB, GM, AA, AA)
    private val STAIRS = listOf(DM, CC, BB, AA, DM, CC, BB, AA)
    private val GLORIES = listOf(F, F, BB, F, DM, GM, CC, CC); private val GLORIESDONE = listOf(F, F, BB, F, DM, GM, CC, F); private val PARADES = listOf(DM, F, GM, CC, F, BB, CC, CC)

    /** Hands [out] one bar after the other, [LEAD] more than the tune has. Stops when it says no. */
    fun play(t: Tune, out: (ShortArray) -> Boolean) {
        val m = Players(); val room = Room(1.5f); val end = Master(t.gain, 0.46f)
        for (b in 0 until t.bars + LEAD) {
            val bar = b % t.bars; m.bar = bar; m.near.seed = bar * 131 + 7; m.far.seed = bar * 137 + 9
            when (t) { Tune.MAIN -> m.main(bar / 8, bar % 8); Tune.CALM -> m.calm(bar / 8, bar % 8); Tune.TENSE -> m.tense(bar / 8, bar % 8); Tune.WIN -> m.win(bar / 8, bar % 8) }
            val a = m.near.out; val f = m.far.out
            val pcm = ShortArray(RATE) { (end.run(a[it] + f[it] + room.run(a[it] * 0.10f + f[it] * 0.42f)) * 32767).toInt().toShort() }
            m.near.shift(RATE); m.far.shift(RATE)
            if (!out(pcm)) return
        }
    }

    private const val RATE = 48000

    /** Everybody on stage. [near] stands at the front, [far] further back in the hall. */
    private class Players {
        val near = Band(6000); val far = Band(6000); private val o = Orchestra(); var bar = 0

        /** Seconds from the bar line for a place in eighths. The first of three is held a touch longer: that makes it dance. */
        private fun time(e: Float): Float { val i = (e / 3).toInt(); val x = e - 3 * i; return i * 0.5f + 0.5f * (if (x < 1) x * 0.35f else if (x < 2) 0.35f + (x - 1) * 0.335f else 0.685f + (x - 2) * 0.315f) }
        /** Nobody hits every note alike. */
        private fun human(k: Int, voice: Int) = rnd(bar * 24 + k + voice * 4001)
        private inline fun line(s: String, voice: Int, each: (at: Float, midi: Float, dur: Float, vol: Float) -> Unit) {
            val w = s.split(' '); val e = 6f / w.size
            for (k in w.indices) { val midi = w[k].toFloatOrNull() ?: continue; var n = 1; while (k + n < w.size && w[k + n] == ".") n++
                val place = k * e; val h = human(k, voice)
                each(time(place) + h * 0.005f, midi, time(place + n * e) - time(place), (if (place == 0f) 1f else if (place == 3f) 0.93f else 0.78f) * (0.9f + 0.18f * h)) }
        }

        /** [roll]: long notes become a tremolo of the hammers, swelling and easing off. */
        fun santur(s: String, vol: Float, up: Int = 0, roll: Boolean = false) = line(s, 1) { at, m, dur, v ->
            if (roll && dur > 0.4f) { val n = (dur * 12 + 0.3f).toInt(); for (i in 0 until n) far.hit(at + i / 12f + human(i, 9) * 0.004f, o.santur(m + up), vol * v * (if (i == 0) 0.9f else (if (i % 2 == 0) 0.5f else 0.38f) * (0.7f + 0.6f * min(i, n - i) / n))) }
            else far.hit(at, o.santur(m + up), vol * v)
        }
        fun tar(s: String, vol: Float, up: Int = 0) = line(s, 2) { at, m, dur, v -> near.hit(at, o.tar(m + up), vol * v)
            // a quick second stroke on the way back of the plectrum
            if (dur > 0.45f && human(2, 3) > 0.4f) { near.hit(at + dur * 0.5f, o.tar(m + up), vol * v * 0.4f); near.hit(at + dur * 0.5f + 0.083f, o.tar(m + up), vol * v * 0.5f) } }
        /** Long notes get a turn, a flick to the neighbour above, as singers here do. */
        fun clarinet(s: String, vol: Float, up: Int = 0) = line(s, 4) { at, m0, dur, v -> val m = m0 + up; val a = at + 0.004f
            if (dur > 0.45f && human(1, 5) > 0.35f) { val h = dur * 0.55f; far.note(a, m, h, vol * v, Inst.CLARINET); far.note(a + h, m + 1.6f, 0.05f, vol * v * 0.8f, Inst.CLARINET); far.note(a + h + 0.055f, m, dur - h - 0.075f, vol * v * 0.95f, Inst.CLARINET) }
            else far.note(a, m, dur * 0.92f, vol * v, Inst.CLARINET)
            far.hiss(a, min(0.09f, dur), 1900f, 1500f, vol * 0.12f, 0.2f) }
        private fun reeds(at: Float, m: Float, dur: Float, vol: Float) { far.note(at, m - 0.06f, dur, vol, Inst.BELLOWS); far.note(at + 0.003f, m + 0.07f, dur, vol * 0.9f, Inst.BELLOWS) }
        fun squeezebox(s: String, vol: Float, up: Int = 0) = line(s, 6) { at, m, dur, v -> reeds(at, m + up, dur * 0.9f, vol * v) }
        fun trumpets(s: String, vol: Float, up: Int = 0) = line(s, 7) { at, m, dur, v -> for (d in floatArrayOf(-0.05f, 0.06f)) far.note(at, m + up + d, dur * 0.85f, vol * v * 0.6f, Inst.BRASS) }
        fun pad(c: Chord, vol: Float) { for (m in c.notes) reeds(0f, m.toFloat(), 0.97f, vol) }
        /** The off-beats of the squeezebox: oom-pah-pah's other two thirds. */
        fun chops(c: Chord, vol: Float) { for (e in floatArrayOf(2f, 5f)) for (m in c.notes) reeds(time(e), m.toFloat(), 0.1f, vol) }
        fun bass(c: Chord, vol: Float, walk: Boolean = true) { val r = c.low.toFloat(); near.hit(0f, o.bass(r), vol)
            if (walk) { near.hit(time(3f), o.bass(if (bar % 2 == 0) r + 7 - (if (r > 44) 12 else 0) else r), vol * 0.85f); if (bar % 4 == 3) near.hit(time(5f), o.bass(r + (if (r > 44) -5 else 7)), vol * 0.7f) } }
        fun strings(c: Chord, vol: Float, order: IntArray = intArrayOf(0, 1, 2, 1, 2, 1)) { for (k in order.indices) far.hit(time(k * 6f / order.size) + human(k, 8) * 0.005f, o.santur(c.notes[order[k] % 3] + 12f * (order[k] / 3)), vol * (if (k % 3 == 0) 1f else 0.7f) * (0.85f + 0.3f * human(k, 8))) }
        /** Twelve sixteenths. Goblet drum: D open, b rim, r finger. Frame drum: B open, j rings. c: hands. */
        fun drums(s: String, vol: Float) { for (k in s.indices) { val at = time(k * 0.5f) + human(k, 10) * 0.004f; val h = human(k, 11); val v = vol * (0.85f + 0.3f * h); val take = (h * 97).toInt() % 3; when (s[k]) {
            'D' -> near.hit(at, o.tom(), v); 'b' -> near.hit(at, o.bak(take), v * 0.62f); 'r' -> near.hit(at, o.finger(take), v * 0.4f)
            'B' -> near.hit(at, o.daf(), v * 0.95f); 'j' -> near.hit(at, o.jingle(take), v * 0.36f); 'c' -> far.hit(at, o.claps(take), v * 0.55f) } } }
        fun crash(vol: Float) = far.hit(0f, o.cymbal(), vol)

        private fun groove(n: Int, vol: Float) = drums(if (n == 7) "D-rrb-rrbrbb" else if (n % 2 == 0) "D-r-b-D-rrb-" else "D-b-rrD-r-br", vol)
        private fun rings(n: Int, vol: Float) = drums(if (n % 4 == 3) "B---j-B-jjjj" else "B---j---j-j-", vol)

        fun main(part: Int, n: Int) { when (part) {
            0 -> { santur(HOME[n], 0.5f); tar(HOME[n], 0.2f, -12); bass(HOMES[n], 0.6f); chops(HOMES[n], 0.035f); groove(n, 0.6f) }
            1 -> { santur(DONE[n], 0.5f); tar(DONE[n], 0.3f, -12); bass(DONES[n], 0.62f); chops(DONES[n], 0.045f); groove(n, 0.65f); rings(n, 0.5f) }
            2 -> { clarinet(AWAY[n], 0.19f); strings(AWAYS[n], 0.2f); bass(AWAYS[n], 0.6f); pad(AWAYS[n], 0.02f); drums(if (n == 7) "D-r-b-r-bbbb" else "D---b---r-b-", 0.5f) }
            3 -> { squeezebox(DONE[n], 0.1f); santur(DONE[n], 0.4f); bass(DONES[n], 0.64f); chops(DONES[n], 0.04f); groove(n, 0.65f); rings(n, 0.5f); drums("------c-----", 0.5f) }
            4 -> { tar(RIFF[n % 4], 0.62f); if (n % 4 == 0) near.hit(0f, o.bass(38f), 0.6f)
                drums(listOf("D-r-b-D-rrb-", "D-rrbrD-b-rr", "D-bbr-DrrbrD", "bbrbbrbbDrDr")[n % 4], 0.85f); if (n > 3) rings(n, 0.7f) else drums("j-----j-----", 0.4f) }
            5 -> { santur(SONG[n], 0.55f, roll = true); tar(RIFF[n % 4], 0.36f); if (n % 2 == 0) near.hit(0f, o.bass(38f), 0.6f); for (m in intArrayOf(50, 57)) reeds(0f, m.toFloat(), 0.97f, 0.03f)
                drums(if (n == 7) "D-b-D-bbrbbb" else "D-r-b---r-b-", 0.55f); drums("B-----j---j-", 0.5f) }
            6 -> { clarinet(AWAY[n], 0.17f); squeezebox(AWAY[n], 0.075f, -12); santur(AWAY[n], 0.24f, 0); strings(AWAYS[n], 0.17f, intArrayOf(0, 2, 1, 3, 2, 1)); bass(AWAYS[n], 0.64f); groove(n, 0.65f); rings(n, 0.5f) }
            7 -> { tar(RUN[n], 0.56f); santur(RUN[n], if (n < 4) 0.28f else 0.44f); bass(STAIRS[n], 0.62f); chops(STAIRS[n], 0.035f); groove(n, 0.6f); drums(if (n == 7) "c-c-c-cccccc" else "c-----c-----", 0.55f); if (n > 3) rings(n, 0.6f) }
            8 -> { if (n == 0) crash(0.22f); santur(HOME[n], 0.46f, roll = n == 3); clarinet(HOME[n], 0.15f, -12); squeezebox(HOME[n], 0.055f); bass(HOMES[n], 0.68f); chops(HOMES[n], 0.05f); groove(n, 0.75f); rings(n, 0.65f); drums("------c-----", 0.6f) }
            else -> { santur(DONE[n], 0.46f); tar(DONE[n], 0.34f, -12); clarinet(DONE[n], 0.16f); squeezebox(DONE[n], 0.05f, -12); bass(DONES[n], 0.68f); chops(DONES[n], 0.05f)
                if (n < 7) { groove(n, 0.75f); rings(n, 0.65f); drums("------c-----", 0.6f) } else { drums("D-----Dbrbbb", 0.85f); drums("B-----B-----", 0.8f); drums("c-----c-----", 0.6f) } }
        } }

        fun calm(part: Int, n: Int) { val soft = intArrayOf(0, 1, 2, 3, 2, 1); when (part) {
            0 -> { strings(HOMES[n], 0.28f, soft); clarinet(LOW[n], 0.16f); bass(HOMES[n], 0.42f, false); drums("----r-----r-", 0.45f) }
            1 -> { strings(AWAYS[n], 0.2f, soft); pad(AWAYS[n], 0.028f); if (n % 2 == 0) santur(AWAY[n], 0.3f) else tar(AWAY[n], 0.3f, -12); bass(AWAYS[n], 0.45f, false); drums("D---r---r-r-", 0.36f) }
            2 -> { santur(SONG[n], 0.36f, roll = true); for (m in intArrayOf(50, 57)) reeds(0f, m.toFloat(), 0.97f, 0.035f); if (n % 2 == 0) near.hit(0f, o.bass(38f), 0.45f); drums("D-----r-r-b-", 0.36f) }
            else -> { strings(DONES[n], 0.22f, soft); clarinet(LOWDONE[n], 0.14f); tar(LOWDONE[n], 0.24f); pad(DONES[n], 0.02f); bass(DONES[n], 0.45f, false); drums("D---r---r-b-", 0.36f) }
        } }

        /** Creeping about behind the curtain: a heartbeat, a clock and strings that nearly give it away. */
        fun tense(part: Int, n: Int) {
            val c = HOMES[n]; for (k in 0..5) near.block(time(k.toFloat()), if (k % 3 == 0) 91f else 86f, if (k % 3 == 0) 0.075f else 0.045f)
            drums("D-D---------", 0.6f); near.hit(0f, o.bass(c.low.toFloat()), 0.5f); near.hit(time(3f), o.bass(c.low + 1f - (if (n % 2 == 0) 0f else 2f)), 0.36f)
            when (part) {
                0 -> tar(CREEP[n], 0.5f)
                1 -> { tar(CREEP[n], 0.42f); santur(CREEP[n], 0.2f, 12); if (n % 4 == 3) clarinet("_ _ _ 74 73 .", 0.16f); drums("------r-r-b-", 0.5f) }
                2 -> { for (k in 0..11) far.hit(k / 12f, o.santur(c.notes[k % 2 * 2] + 12f), (0.09f + 0.02f * n) * (if (k % 2 == 0) 1f else 0.75f)); clarinet(LOW[n], 0.16f); tar(CREEP[n], 0.26f); drums("--r-b---rrb-", 0.55f) }
                else -> { tar(CREEP[n], 0.46f); clarinet(CREEP[n], 0.13f); pad(c, 0.014f + 0.003f * n); drums(if (n == 7) "rrrrrrrrbbbb" else "--r-b---r-br", 0.55f); drums("j-----------", 0.6f) }
            }
        }

        fun win(part: Int, n: Int) { val c = when (part) { 0 -> GLORIES; 1, 3 -> GLORIESDONE; else -> PARADES }[n]
            bass(c, 0.68f); chops(c, 0.05f); groove(n, 0.75f); rings(n, 0.7f); drums("c-----c---c-", 0.62f); if (n == 0) crash(0.26f)
            when (part) {
                0 -> { trumpets(GLORY[n], 0.2f, -12); santur(GLORY[n], 0.42f) }
                1 -> { santur(GLORYDONE[n], 0.46f); clarinet(GLORYDONE[n], 0.18f); squeezebox(GLORYDONE[n], 0.06f, -12) }
                2 -> { clarinet(PARADE[n], 0.2f); tar(PARADE[n], 0.34f, -12); strings(c, 0.2f); if (n % 2 == 1) trumpets("_ _ _ ${c.notes[2]} ${c.notes[2]} ${c.notes[2]}", 0.13f) }
                else -> { trumpets(GLORYDONE[n], 0.17f, -12); trumpets(GLORYDONE[n], 0.07f); santur(GLORYDONE[n], 0.44f, roll = n == 3); squeezebox(GLORYDONE[n], 0.05f) }
            }
        }
    }
}
