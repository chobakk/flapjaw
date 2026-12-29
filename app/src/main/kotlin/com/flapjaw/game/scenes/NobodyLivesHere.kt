package com.flapjaw.game.scenes

import com.flapjaw.game.stage.Nobody
import com.flapjaw.game.ui.C

/** A commander claims an empty planet, which turns out to be somebody's head. The acting is in stage/Nobody.kt; here is how it sounds. */
internal object NobodyLivesHere : Acted("nobody", Nobody.LENGTH, ::Nobody, Nobody.CUES, Part("commander", C.TEAL, 1), Part("cadet", C.SKY, 4), Part("planet", C.MUSTARD, 7), score = {
    // Down comes the rocket
    hiss(0f, 1.75f, 260f, 900f, .7f, .1f, true); sweep(0f, 1.7f, 1300f, 210f, .20f, Inst.WAIL); sweep(.2f, 1.5f, 48f, 62f, .5f, Inst.REED, 1f, 19f)
    thud(1.7f, 1.2f); crash(1.72f, .5f); boing(1.8f, .35f, 95f, .6f); for (i in 0..2) squeak(2.0f + i * .16f, .1f, 760f - i * 90, 640f - i * 90, .13f)
    // The commander's own march: far too grand for two people and a flag
    val b = .3f
    fun march(at: Float, bars: Int, v: Float) { val low = intArrayOf(46, 41, 48, 41); for (k in 0 until bars) { val s = at + k * 4 * b; note(s, low[k % 4].toFloat(), .2f, .42f * v, Inst.TUBA); note(s + 2 * b, low[k % 4] - 5f, .2f, .36f * v, Inst.TUBA)
        for (q in 0..1) { chord(s + b + q * 2 * b, .1f, .10f * v, Inst.BRASS, 62, 65, if (k % 4 == 2) 67 else 70); snare(s + b + q * 2 * b, .18f * v) }; kick(s, .35f * v); for (q in 0..2) snare(s + 3.5f * b + q * b / 6, .10f * v) } }
    march(2.5f, 2, 1f); tune(2.5f, b, .30f, Inst.BRASS, 65, 70, 69, 70, 74, -1, 72, 70, 77); ding(4.9f, 89f, .18f)
    // The ground breathes; nobody but the rabbit hears it
    for (k in 0..2) hiss(5.35f + k * 1.5f, 1.1f, if (k % 2 == 0) 240f else 330f, if (k % 2 == 0) 420f else 200f, .42f, .25f, true)
    tune(5.4f, .19f, .26f, Inst.PLUCK, 46, 0, 53, 52, 0, 51, 50, 0, 46, 0, 53, 54); tune(5.4f, .38f, .10f, Inst.REED, 70, -1, 69, -1, 68, 67)
    march(7.75f, 2, .55f)
    // Three blows, each deeper
    for ((i, h) in floatArrayOf(8.4f, 9.05f, 9.75f).withIndex()) { whoosh(h - .3f, .3f, .3f, 500f, 1500f); block(h, 82f - i * 4, .8f); thud(h, 1.0f + .15f * i); note(h, 86f - i * 3, .8f, .30f, Inst.VIBES); boing(h + .06f, .25f, 130f - 20 * i, .4f) }
    dip(10.02f, 10.2f)
    // The whole planet growls
    sweep(10.2f, 1.8f, 34f, 58f, .8f, Inst.REED, 1.2f, 9f); hiss(10.2f, 1.9f, 90f, 260f, .8f, .1f, true); for (i in 0..8) block(10.4f + i * .17f, 60f + rnd(i) * 20, .16f)
    for ((i, m) in intArrayOf(46, 53, 58, 61, 64).withIndex()) note(10.7f + i * .22f, m.toFloat(), 12f - 10.7f - i * .22f, .13f, Inst.BRASS)
    pop(12f, .7f, 300f); pop(12.06f, .7f, 340f); kick(12f, 1f); chord(12f, 1.0f, .22f, Inst.BRASS, 34, 46, 58, 61, 64); chord(12f, 1.9f, .12f, Inst.ORGAN, 34, 41, 46)
    for (k in 0..3) { note(12.55f + k * .4f, if (k % 2 == 0) 34f else 33f, .3f, .42f, Inst.TUBA) }
    // Blame
    tune(14.1f, .1f, .16f, Inst.HARPSI, 70, 74, 70, 74, 71, 75, 71, 75, 72, 76, 72, 76, 73, 77, 73, 77, 74, 78, 74); for (k in 0..4) note(14.1f + k * .4f, 46f + k, .2f, .3f, Inst.BASS); squeak(15.9f, .12f, 900f, 1300f, .15f)
    // Out with the flag
    tune(16.05f, .24f, .17f, Inst.REED, 65, 0, 64, 0, 63, 0); for (i in 0..4) squeak(16.75f + i * .12f, .1f, 420f + i * 90, 520f + i * 110, .2f); sweep(16.7f, .65f, 90f, 330f, .3f, Inst.REED, .8f, 21f)
    pop(17.35f, 1.1f, 180f); boing(17.37f, .5f, 220f, .5f); sweep(17.4f, .4f, 500f, 1500f, .2f, Inst.WAIL)
    // It flutters down, and tickles
    sweep(17.8f, .8f, 1500f, 620f, .15f, Inst.WAIL, 1.6f, 3.2f); tune(17.85f, .085f, .15f, Inst.VIBES, 94, 91, 89, 86, 89, 86, 82, 79, 77)
    tune(18.6f, .05f, .16f, Inst.VIBES, 89, 90, 89, 90, 89, 90, 89, 90)
    hiss(18.95f, .6f, 400f, 1500f, .5f, .5f, true); sweep(18.95f, .55f, 160f, 330f, .2f, Inst.REED); note(19.55f, 58f, .15f, .2f, Inst.TUBA)
    hiss(19.7f, 1.3f, 300f, 3200f, .9f, .4f, true); sweep(19.7f, 1.25f, 140f, 720f, .26f, Inst.REED, .4f, 8f); var s = 19.8f; var gap = .13f; while (s < 20.95f) { snare(s, .08f + .2f * (s - 19.8f)); s += gap; gap = maxOf(.035f, gap * .9f) }
    dip(20.93f, 20.99f)
    crash(21f, 1.5f); thud(21f, 1.6f); hiss(21f, 1.0f, 2400f, 300f, 1.5f, 0f); sweep(21f, .5f, 300f, 60f, .7f, Inst.REED); chord(21f, .5f, .2f, Inst.BRASS, 46, 53, 58, 62, 65)
    // Head over heels between the stars
    for (k in 0..1) sweep(21.45f + k * .3f, .32f, if (k == 0) 700f else 1150f, if (k == 0) 1150f else 800f, .22f, Inst.WAIL, .8f, 7f); whoosh(21.7f, .36f, .5f, 300f, 2400f); chord(21.45f, 1.4f, .05f, Inst.ORGAN, 58, 64, 70)
    thud(22.05f, 1.3f); splash(22.05f, .6f); block(22.05f, 58f, .7f); squeak(22.35f, .55f, 1150f, 640f, .22f)
    sweep(22.85f, .3f, 1300f, 420f, .2f, Inst.WAIL); boing(23.15f, .55f, 150f, .5f); thud(23.15f, .5f); pop(23.75f, .4f, 500f); boing(23.75f, .25f, 260f, .3f)
    // The march again, as small as he is
    tune(23.45f, .2f, .20f, Inst.VIBES, 77, 82, 81, 82, 0, 0, 84, 82); for (k in 0..3) block(23.45f + k * .4f, 70f, .10f); block(24.45f, 88f, .6f); pop(24.45f, .4f, 600f)
    pop(25f, .7f, 260f); pop(25.05f, .7f, 300f); kick(25f, .9f); chord(25f, .8f, .2f, Inst.BRASS, 34, 46, 58, 61, 64); note(25.3f, 34f, .3f, .4f, Inst.TUBA)
    hiss(25.55f, 1.25f, 300f, 3400f, .9f, .4f, true); sweep(25.55f, 1.2f, 140f, 800f, .28f, Inst.REED, .4f, 8f); s = 25.7f; gap = .13f; while (s < 26.72f) { snare(s, .08f + .2f * (s - 25.7f)); s += gap; gap = maxOf(.035f, gap * .9f) }
    dip(26.76f, 27f)
})
