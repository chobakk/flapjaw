package com.flapjaw.game.scenes

import com.flapjaw.game.stage.Heist
import com.flapjaw.game.ui.C

/** Four burglars, one treasure, and nobody who can be quiet. The acting is in stage/Heist.kt; here is how it sounds: on tiptoe, over a clock that never stops, until everything falls over that can. */
internal object PerfectHeist : Acted("heist", Heist.LENGTH, ::Heist, Heist.CUES, Part("boss", C.LILAC, 1), Part("nerd", C.TEAL, 5), Part("strong", C.PINK, 7), Part("hungry", C.MUSTARD, 2), poster = 2_600, score = {
    // The museum clock: the only one who keeps his nerve
    var s = .1f; var k = 0; while (s < 32.2f) { block(s, if (k % 2 == 0) 79f else 74f, .10f); s += .5f; k++ }
    fun tummy(at: Float, v: Float) { sweep(at, .28f, 62f, 96f, v, Inst.REED, 2.2f, 15f); sweep(at + .22f, .26f, 104f, 48f, v, Inst.REED, 2.6f, 19f); for (i in 0..3) pop(at + .06f + i * .09f, .2f * v, 130f + 40 * i) }
    // Four heads around a hole in the roof
    squeak(0f, .22f, 300f, 520f, .16f); hiss(0f, 1.6f, 380f, 620f, .22f, .5f, true); for (i in 0..3) { pop(.12f + i * .13f, .35f, 300f + i * 70); note(.12f + i * .13f, 60f + intArrayOf(0, 3, 7, 11)[i], .15f, .28f, Inst.PLUCK) }
    for (i in 0..3) { whoosh(.95f + i * .07f, .4f, .16f, 1400f, 400f); sweep(1.45f + i * .055f, .47f, 1500f - i * 120, 480f - i * 40, .08f, Inst.WAIL); boing(1.92f + i * .055f, .16f, 210f - i * 22, .25f); sweep(2.22f + i * .055f, .3f, 1100f - i * 100, 420f - i * 40, .07f, Inst.WAIL); boing(2.56f + i * .055f, .18f, 190f - i * 20, .3f) }
    // On tiptoe
    fun sneak(at: Float, bars: Int, v: Float, up: Int = 0) { val low = intArrayOf(36, 43, 39, 42, 36, 43, 41, 42); for (q in 0 until bars * 4) { note(at + q * .25f, low[q % 8] + 12f + up, .14f, .34f * v, Inst.PLUCK); if (q % 2 == 1) brush(at + q * .25f, .07f * v) } }
    sneak(2.9f, 4, 1f); tune(3.15f, .125f, .13f, Inst.VIBES, 72, 0, 75, 0, 78, 79, 0, 0, 78, 0, 75, 0, 72, 0, 0, 0, 72, 0, 75, 0, 80, 79, 0, 0, 78)
    for (i in 0..6) sweep(5.0f + i * .24f, .05f, 1900f, 1900f, .06f)
    // It beeps. It was not supposed to beep
    for (i in 0..1) sweep(6.72f + i * .1f, .07f, 2500f, 2500f, .22f); for (i in 0..14) sweep(6.72f + .03f * i, .16f, 2600f - 90 * i, 500f + 40 * i, .075f, Inst.BRASS); chord(6.76f, .5f, .13f, Inst.BRASS, 48, 54, 60, 63)
    sweep(7.3f, 3.7f, 98f, 98f, .045f, Inst.REED, .3f, 27f); for (i in 0..11) note(7.3f + i * .14f, if (i % 2 == 0) 60f else 59f, .12f, .11f, Inst.PLUCK); for (i in 0..5) block(7.4f + i * .25f, 92f, .05f)
    dip(8.88f, 9.36f, .3f); tummy(8.95f, .55f)
    hiss(9.3f, 1.6f, 5200f, 6400f, .10f, .1f, true); for (i in 0..6) pop(9.4f + i * .21f + .06f * rnd(i), .09f, 900f); sneak(9.45f, 1, .7f, 1); tune(9.45f, .25f, .10f, Inst.REED, 61, 0, 60, 0, 57, -1)
    // Shh. Shh! SHH!
    for ((i, h) in floatArrayOf(10.98f, 12.22f, 13.47f).withIndex()) { whoosh(h, .22f, .25f + .1f * i, 900f, 2600f); chord(h + .02f, .16f, .12f + .05f * i, Inst.HARPSI, 60 + i * 2, 63 + i * 2, 66 + i * 2); note(h + .02f, 36f + i * 2, .3f, .3f + .08f * i, Inst.TUBA); for (q in 1..4) note(h + q * .24f, 48f + i * 2 + q % 2, .1f, .12f + .04f * i, Inst.PLUCK) }
    kick(14.77f, .6f); sweep(14.8f, 1.85f, 65f, 196f, .20f, Inst.REED, .5f, 13f); hiss(14.9f, 1.75f, 300f, 2400f, .40f, .3f, true); for (i in 0..21) note(15.0f + i * .075f, 91f + (i * 5) % 7, .05f, .03f + .003f * i, Inst.VIBES)
    // Nothing. The clock. And then he comes back
    dip(16.62f, 17.42f, 0f); for (i in 0..1) block(16.8f + i * .3f, 79f - i * 5, .28f); whoosh(17.05f, .4f, .3f, 300f, 1100f)
    fun clong(at: Float, v: Float) { note(at, 67f, .5f, .45f * v, Inst.VIBES); note(at, 73.4f, .4f, .25f * v, Inst.VIBES); block(at, 70f, .8f * v); thud(at, .45f * v) }
    clong(17.45f, 1f); block(18.25f, 62f, .8f); thud(18.25f, .5f); squeak(18.27f, .14f, 700f, 420f, .15f); clong(19.05f, .9f); for (i in 0..1) { squeak(17.62f + i * .8f, .2f, 260f, 340f, .07f); whoosh(17.62f + i * .8f, .5f, .16f, 700f, 300f) }
    tune(17.65f, .2f, .12f, Inst.HARPSI, 60, 0, 63, 0, 66, 0, 69); sweep(19.1f, .78f, 420f, 1250f, .15f, Inst.WAIL, .5f, 7f); whoosh(19.1f, .8f, .4f, 300f, 1500f)
    // How do you do, says the dinosaur
    thud(19.9f, 1f); fun bones(at: Float, n: Int, step: Float, v: Float) { for (i in 0 until n) block(at + i * step, 72f + (i * 7) % 17, v) }; bones(19.92f, 9, .045f, .4f); block(20.3f, 66f, .5f)
    tune(20.45f, .16f, .12f, Inst.PLUCK, 60, 0, 63, 0, 60, 0, 66, 0); s = 20.7f; var gap = .13f; k = 0; while (s < 21.8f) { block(s, 74f + (k++ * 5) % 13, .06f + .16f * (s - 20.7f)); s += gap; gap = maxOf(.032f, gap * .92f) }
    crash(21.87f, .7f); bones(21.88f, 22, .04f, .45f); sweep(21.95f, .3f, 300f, 900f, .16f, Inst.WAIL); block(22.32f, 60f, .9f); squeak(22.15f, .35f, 210f, 130f, .3f)
    for (i in 0..5) { val h = 22.72f + .11f * i; thud(h, .8f + .1f * i); note(h - .3f, 48f - i, .2f, .30f, Inst.TUBA); crash(h + .12f, .3f, glass = true) }
    // The sandwich, in memoriam
    dip(23.5f, 24.4f, .5f, .2f); chord(23.0f, 1.3f, .09f, Inst.SQUEEZE, 55, 60, 63, 67); tune(23.0f, .22f, .15f, Inst.SQUEEZE, 79, -1, 80, 79, 75, -1); hiss(23.3f, 1.2f, 200f, 120f, .5f, .1f, true)
    note(24.45f, 88f, .1f, .5f, Inst.PLUCK); for (i in 0..3) { note(24.45f + i * .055f, 84f - i * 5, .1f, .35f, Inst.PLUCK); sweep(24.5f + i * .055f, .5f, 1500f - i * 220, 260f, .11f, Inst.WAIL) }
    dip(25.0f, 25.04f); thud(25.05f, 1.6f); crash(25.05f, 1.2f); hiss(25.05f, 1.3f, 1500f, 200f, 1.0f, 0f)
    // The glass rolls off, four heads come up
    for (i in 0..5) note(25.3f + i * .07f, 96f - i, .1f, .10f, Inst.VIBES); crash(25.82f, .22f, glass = true); for (i in 0..3) pop(25.6f + i * .13f, .4f, 340f + i * 60)
    // The most precious thing in the world
    ding(26.0f, 91f, .28f); tune(26.0f, .06f, .12f, Inst.VIBES, 72, 76, 79, 84, 88, 91); chord(26.0f, 1.62f, .055f, Inst.ORGAN, 48, 60, 64, 67, 72); tune(26.15f, .21f, .14f, Inst.SQUEEZE, 76, -1, 79, 84, -1, 83, 79)
    dip(27.68f, 27.74f); squeak(27.7f, .16f, 1500f, 260f, .3f); for (i in 0..3) { note(27.95f + i * .24f, 48f - i, .14f, .3f, Inst.TUBA); chord(27.95f + i * .24f, .1f, .07f, Inst.HARPSI, 60 - i, 63 - i, 66 - i) }
    // Steps. A bunch of keys. Art
    for (i in 0..2) { val h = 28.95f + i * .33f; thud(h, .7f + .1f * i); for (q in 0..2) note(h + .05f + q * .04f, 98f + q * 3, .05f, .05f, Inst.VIBES) }; hiss(29.45f, .35f, 600f, 3000f, .7f, .2f, true); for (i in 0..3) block(29.68f + i * .03f, 70f + i * 3, .4f)
    for (i in 0..4) { val h = 30.0f + i * .42f; thud(h, .30f); for (q in 0..1) note(h + .06f + q * .05f, 98f + q * 4, .05f, .035f, Inst.VIBES) }; sweep(29.8f, 2.4f, 65f, 66f, .10f, Inst.REED, .3f, 11f); for (i in 0..15) note(29.9f + i * .1f, if (i % 2 == 0) 72f else 71f, .09f, .05f, Inst.HARPSI)
    squeak(31.33f, .22f, 420f, 640f, .16f); note(31.62f, 78f, .5f, .2f, Inst.VIBES); block(32.0f, 60f, .3f)
    // Morning. The new exhibit is a great success
    fun click(at: Float) { block(at, 98f, .4f); hiss(at, .12f, 5000f, 7000f, .4f, .1f); sweep(at + .05f, .3f, 1800f, 3600f, .025f) }
    dip(32.24f, 32.29f); click(32.3f); click(32.72f); click(34.92f); click(35.2f)
    chord(32.32f, .3f, .13f, Inst.BRASS, 60, 64, 67, 72); note(32.32f, 48f, .3f, .4f, Inst.TUBA); tune(32.32f, .15f, .17f, Inst.HARPSI, 79, 84, 88, 0, 86, 84, 83, 86, 91, 0, 88, 84, 79, 0); for (i in 0..6) { note(32.32f + i * .3f, if (i % 2 == 0) 48f else 43f, .14f, .26f, Inst.BASS); chord(32.47f + i * .3f, .08f, .05f, Inst.PLUCK, 60, 64, 67) }
    dip(34.33f, 34.4f); tummy(34.4f, .9f); for (i in 0..1) block(35.02f + i * .3f, 88f - 4 * i, .14f); chord(35.55f, .12f, .16f, Inst.HARPSI, 59, 62, 67, 71); note(35.55f, 43f, .14f, .35f, Inst.BASS); chord(35.81f, .3f, .18f, Inst.HARPSI, 60, 64, 67, 84); note(35.81f, 36f, .3f, .45f, Inst.TUBA)
})
