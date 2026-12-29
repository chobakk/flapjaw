package com.flapjaw.game.scenes

/** The menu tune: a jaunty 6/8 dance in D minor, 24 bars of plucked strings, squeezebox, bass and hand drums. */
internal object Theme {
    private const val STEP = 0.165f
    private const val BARS = 24
    const val MS = (STEP * 6 * BARS * 1000).toInt()

    // One line per bar: -1 holds the note before it, 0 rests
    private val A = listOf(
        intArrayOf(74, -1, 77, 76, -1, 74), intArrayOf(81, -1, -1, 77, -1, -1), intArrayOf(82, -1, 81, 79, -1, 77), intArrayOf(81, -1, -1, -1, 0, 0),
        intArrayOf(77, -1, 79, 81, -1, 82), intArrayOf(79, -1, 77, 76, -1, 74))
    private val END1 = listOf(intArrayOf(73, -1, 76, 79, -1, 77), intArrayOf(76, -1, 73, 69, -1, 0))
    private val END2 = listOf(intArrayOf(76, 77, 76, 73, -1, 76), intArrayOf(74, -1, -1, 74, 0, 0))
    private val B = listOf(
        intArrayOf(81, -1, 77, 81, -1, 84), intArrayOf(79, -1, 76, 79, -1, -1), intArrayOf(82, -1, 79, 82, -1, 86), intArrayOf(81, -1, 77, 74, -1, -1),
        intArrayOf(82, 81, 82, 86, -1, 82), intArrayOf(79, -1, 82, 79, -1, 77), intArrayOf(76, 77, 79, 81, -1, 79), intArrayOf(76, -1, 73, 69, -1, -1))
    private val DM = intArrayOf(62, 65, 69); private val GM = intArrayOf(62, 67, 70); private val BB = intArrayOf(62, 65, 70); private val AA = intArrayOf(61, 64, 69); private val F = intArrayOf(60, 65, 69); private val CC = intArrayOf(60, 64, 67)
    private val HOME = listOf(DM, DM, GM, DM, BB, GM, AA, AA)
    private val AWAY = listOf(F, CC, GM, DM, BB, GM, AA, AA)
    private val ROOT = mapOf(DM to 38, GM to 43, BB to 46, AA to 45, F to 41, CC to 48)

    /** One turn of the loop. Taken from the second of two, so that what rings over the end is there at the start. */
    fun print(): ShortArray {
        val tune = A + END1 + B + A + END2; val chords = HOME + AWAY + HOME.dropLast(1) + listOf(DM); val turn = STEP * 6 * BARS
        val all = Band(2 * MS + 100).apply { for (round in 0..1) for (bar in 0 until BARS) {
            val at = round * turn + bar * 6 * STEP; val c = chords[bar]; val low = ROOT.getValue(c).toFloat(); val b = bar in 8..15
            tune(at, STEP, 0.3f, if (b) Inst.VIBES else Inst.PLUCK, *tune[bar]); if (!b) tune(at, STEP, 0.09f, Inst.HARPSI, *tune[bar].map { if (it > 0) it - 12 else it }.toIntArray())
            note(at, low, STEP * 2.4f, 0.5f, Inst.BASS); note(at + 3 * STEP, low + if (bar % 2 == 0) 7 else 0, STEP * 2.2f, 0.42f, Inst.BASS)
            for (k in intArrayOf(2, 5)) chord(at + k * STEP, STEP * 0.7f, 0.07f, Inst.SQUEEZE, *c)
            kick(at, 0.5f); snare(at + 3 * STEP, 0.13f); hat(at + 2 * STEP, 0.09f); hat(at + 5 * STEP, 0.09f); block(at + 4 * STEP, 79f, 0.1f); if (bar % 4 == 3) { block(at + 4.5f * STEP, 84f, 0.12f); block(at + 5 * STEP, 88f, 0.12f) }
        } }.print()
        val n = all.size / 2 - 50 * 48
        return all.copyOfRange(n, 2 * n)
    }

    // ---- short sounds ----
    fun tap() = Band(90).apply { pop(0f, 0.6f, 380f) }.print()
    fun tick() = Band(260).apply { block(0.002f, 76f, 0.7f); note(0.002f, 81f, 0.12f, 0.3f, Inst.PURE) }.print()
    fun fanfare() = Band(1900).apply {
        for ((i, m) in intArrayOf(62, 66, 69).withIndex()) { note(i * 0.13f, m.toFloat(), 0.11f, 0.35f, Inst.BRASS); snare(i * 0.13f, 0.2f) }
        chord(0.4f, 1f, 0.22f, Inst.BRASS, 62, 66, 69, 74); note(0.4f, 38f, 0.9f, 0.5f, Inst.TUBA); kick(0.4f, 0.7f); hiss(0.4f, 1.2f, 6500f, 5200f, 0.3f, 0f)
    }.print()
}
