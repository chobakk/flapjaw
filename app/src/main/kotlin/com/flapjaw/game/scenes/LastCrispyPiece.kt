package com.flapjaw.game.scenes

import com.flapjaw.game.stage.Tahdig
import com.flapjaw.game.ui.C

/** One piece of crispy rice and four people who swear they are full. The acting is in stage/Tahdig.kt; here is how it sounds: a family dinner in six-eight, a duel, a spy film and an opera, all over the same few notes. */
internal object LastCrispyPiece : Acted("tahdig", Tahdig.LENGTH, ::Tahdig, Tahdig.CUES, Part("grandma", C.PINK, 5), Part("dad", C.PLAYERS[0], 7), Part("teen", C.LIME, 0), Part("kid", C.TOMATO, 2), poster = 28_700, score = {
    val step = .15f
    // Six to a bar on a goblet drum: dum . tek dum tek tek
    fun drum(at: Float, bars: Int, v: Float) { for (k in 0 until bars) { val s = at + k * 6 * step; kick(s, .55f * v); block(s + 2 * step, 79f, .16f * v); kick(s + 3 * step, .34f * v); block(s + 4 * step, 82f, .20f * v); block(s + 5 * step, 79f, .13f * v); hat(s + 3 * step, .05f * v) } }
    fun oom(at: Float, v: Float, low: Int, vararg up: Int) { note(at, low.toFloat(), .3f, .34f * v, Inst.BASS); for (q in intArrayOf(2, 3, 5)) chord(at + q * step, .1f, .07f * v, Inst.PLUCK, *up) }
    // Steam, a clock, and a light from above
    tune(.12f, step, .20f, Inst.HARPSI, 62, 63, 66, 67, 69, -1, 70, 69, 67, 66, 0); chord(.12f, 1.4f, .07f, Inst.ORGAN, 50, 57, 62); drum(.12f, 2, .5f)
    whoosh(.7f, 1.0f, .22f, 300f, 1500f); tune(1.66f, .05f, .15f, Inst.VIBES, 74, 78, 81, 86, 90, 93); ding(1.76f, 98f, .16f)
    // Please, I couldn't. Everybody has an instrument of his own, all of them lie in the same key
    drum(2.3f, 9, .75f); for ((k, l) in intArrayOf(38, 43, 38, 36, 38, 43, 39, 36, 38).withIndex()) { val s = 2.3f + k * .9f; when (l) { 38 -> oom(s, .8f, l, 54, 57, 62); 43 -> oom(s, .8f, l, 55, 58, 62); 39 -> oom(s, .8f, l, 55, 58, 63); else -> oom(s, .8f, l, 55, 60, 63) } }
    tune(2.3f, step, .13f, Inst.HARPSI, 74, -1, 75, 74, -1, 69, 70, -1, 69, 67, 66, -1); tune(4.45f, step, .20f, Inst.TUBA, 50, -1, 51, 50, -1, 45, 46, -1, 45, 43, 42, -1); tune(6.65f, step, .12f, Inst.PLUCK, 81, 0, 0, 82, 81, 0, 79, 0, 0, 78, 75, 0); tune(8.65f, step, .13f, Inst.VIBES, 86, -1, 87, 86, -1, 81, 82, -1, 81, 79, 78, -1)
    sweep(6.32f, .30f, 74f, 46f, .75f, Inst.REED, 2.2f, 15f); sweep(8.62f, .24f, 300f, 900f, .16f, Inst.WAIL); for (i in 0..1) squeak(8.0f + i * .12f, .06f, 1400f, 1900f, .06f)
    // High noon at the dinner table
    dip(10.5f, 10.6f, .2f); for ((k, f) in floatArrayOf(420f, 700f, 380f).withIndex()) hiss(10.4f + k * .85f, 1.5f, f, f * 1.7f, .38f, .55f, true); for (k in 0..4) block(10.62f + k * .5f, if (k % 2 == 0) 88f else 84f, .26f)
    tune(10.75f, .125f, .22f, Inst.WAIL, 74, -1, 75, 74, 81, -1, -1, 79, 78, -1, 75, 78, 74, -1, -1, -1, -1, 0)
    for (k in 0..1) { hiss(10.95f + k * .35f, .10f, 2400f, 3800f, .22f); block(10.95f + k * .35f, 62f, .16f) }
    for (k in 0..3) { val s = 11.5f + k * .4f; note(s, 38f + (if (k == 3) 1 else 0), .3f, .55f, Inst.HARPSI); note(s + .03f, 45f, .25f, .30f, Inst.PLUCK); kick(s, .7f); whoosh(s - .08f, .16f, .3f, 500f, 2600f); squeak(s + .15f, .07f, 700f + 160 * k, 1000f + 200 * k, .10f) }
    snare(13.12f, .7f); squeak(13.16f, .2f, 600f, 1500f, .24f); boing(13.2f, .22f, 230f, .4f)
    // Spies. The hands walk on tiptoe
    dip(13.0f, 13.1f, .3f); val low = intArrayOf(38, 0, 38, 41, 0, 42, 0, 39, 38, 0, 36, 38, 0, 45, 0, 44); for (k in 0 until 42) { val s = 13.35f + k * .16f; val m = low[k % 16]; if (m > 0) note(s, m.toFloat(), .13f, .36f, Inst.BASS); if (k % 4 == 2) { snare(s, .10f); block(s, 91f, .16f) }; if (k % 2 == 1) hat(s, .05f) }
    for ((k, s) in floatArrayOf(13.35f, 15.1f, 16.9f, 18.6f).withIndex()) { chord(s, .5f, .06f, Inst.VIBES, 62 + k, 66 + k, 69 + k, 73 + k); tune(s + .8f, .08f, .07f, Inst.VIBES, 81 + k, 0, 78 + k, 81 + k) }
    snare(15.06f, .2f); for (k in 0..7) hat(15.62f + k * .115f, .20f, .06f); squeak(14.95f, .10f, 900f, 500f, .12f); whoosh(17.16f, .22f, .35f, 1800f, 400f); squeak(17.2f, .12f, 1500f, 700f, .10f); for (k in 0..3) block(17.7f + k * .08f, 86f + k, .13f)
    ding(18.56f, 74f, .30f); block(18.56f, 70f, .5f); pop(19.15f, .22f, 500f); pop(19.6f, .22f, 640f)
    // Lights out
    dip(20.12f, 20.2f); block(20.16f, 96f, .7f); block(20.19f, 84f, .5f); sweep(20.2f, 1.15f, 64f, 52f, .22f, Inst.REED, .3f, 5f); for (k in 0..8) squeak(20.24f + k * .13f, .035f, 3900f, 4000f, .025f)
    thud(20.5f, .8f); squeak(20.72f, .16f, 500f, 1100f, .22f); ding(20.9f, 82f, .22f); block(20.9f, 60f, .6f); boing(21.12f, .35f, 200f, .2f); for (k in 0..6) whoosh(20.36f + k * .13f, .1f, .14f, 700f, 1500f)
    // Lights on. Oh
    block(21.35f, 98f, .8f); sweep(21.36f, .30f, 118f, 121f, .16f, Inst.REED, .5f, 31f); chord(21.38f, .34f, .13f, Inst.BRASS, 50, 56, 59, 65); pop(21.62f, .3f, 700f); pop(21.80f, .3f, 520f); sweep(21.84f, .22f, 210f, 330f, .30f, Inst.REED, 1.4f, 29f); block(22.0f, 100f, .7f); sweep(22.0f, .2f, 1500f, 420f, .28f, Inst.WAIL)
    crash(22.2f, 1.0f); crash(22.24f, .55f, true); boing(22.2f, .5f, 85f, .5f)
    // An opera about rice: everything falls slowly, and everyone sings
    for ((k, s) in floatArrayOf(22.32f, 23.58f, 24.83f, 26.08f).withIndex()) { val c = when (k) { 0 -> intArrayOf(43, 55, 58, 62); 1 -> intArrayOf(38, 54, 57, 62); 2 -> intArrayOf(39, 55, 58, 63); else -> intArrayOf(36, 55, 60, 63) }
        chord(s, 1.16f, .085f, Inst.ORGAN, *c); note(s, c[0].toFloat(), 1f, .30f, Inst.TUBA); whoosh(s - .10f, .5f, .5f, 180f, 900f); for (q in 0..1) { kick(s + q * .62f, .55f); kick(s + .17f + q * .62f, .34f) }; for (q in 0..5) note(s + .08f + q * .19f, c[1 + q % 3] + 24f, .3f, .05f, Inst.HARPSI) }
    tune(22.34f, .207f, .13f, Inst.WAIL, 79, -1, -1, 81, 82, -1, 81, -1, -1, 79, 78, -1, 79, -1, -1, 82, 87, -1, 84, -1, -1, 82, 79, -1)
    chord(27.22f, 1.85f, .08f, Inst.ORGAN, 38, 54, 57, 62, 66); tune(27.24f, .155f, .17f, Inst.WAIL, 81, -1, 82, 81, -1, 79, 78, -1, 81, -1, 86, -1); tune(27.24f, .155f, .15f, Inst.BRASS, 62, -1, 63, 62, -1, 66, 67, -1, 69, 70, 72, 74); for (k in 0..23) kick(27.3f + k * .075f, .10f + .020f * k); hiss(27.4f, 1.72f, 300f, 4200f, .5f, .3f, true); for (k in 0..11) ding(27.4f + k * .14f, 91f + (k * 5) % 12, .035f)
    // Ding dong
    dip(29.07f, 29.09f, 0f, .02f); ding(29.1f, 81f, .60f); ding(29.42f, 77f, .60f); squeak(29.68f, .05f, 800f, 900f, .10f); for (k in 0..2) sweep(29.76f + k * .09f, .07f, 260f + 60 * k, 330f + 60 * k, .18f, Inst.REED, 1.2f, 31f)
    chord(29.88f, .75f, .06f, Inst.ORGAN, 62, 66, 69, 74); tune(29.88f, .05f, .10f, Inst.HARPSI, 62, 66, 69, 74, 78, 81, 86, 90); ding(30.35f, 93f, .14f)
    // Three seconds to tidy up, and nothing ever happened
    whoosh(30.55f, .3f, .7f, 500f, 2600f); for (i in 0..5) block(30.6f + i * .045f, 70f + (i * 7) % 16, .3f); ding(30.86f, 86f, .10f); for (i in 0..5) hat(30.9f + i * .06f, .07f)
    drum(30.92f, 4, .6f); oom(30.92f, .75f, 38, 54, 57, 62); oom(31.82f, .75f, 43, 55, 58, 62); oom(32.72f, .75f, 39, 55, 58, 63); oom(33.62f, .75f, 38, 54, 57, 62); tune(30.92f, step, .11f, Inst.VIBES, 86, -1, 87, 86, -1, 81, 82, -1, 81, 79, 78, -1, 79, -1, 82, 81, -1, 79, 78, -1, 75, 74, -1, -1)
    for (k in 0..5) squeak(32.6f + k * .11f, .08f, 380f + 25 * k, 430f + 25 * k, .09f); hiss(32.6f, .65f, 900f, 1500f, .16f, .3f, true); chord(34.52f, .5f, .06f, Inst.PLUCK, 54, 57, 62)
    // He eats it. All of it. At once
    dip(35.04f, 35.1f); for (k in 0..9) kick(35.12f + k * .042f, .08f + .02f * k); sweep(35.14f, .40f, 330f, 1250f, .20f, Inst.WAIL)
    hiss(35.62f, .30f, 5200f, 1600f, 1.3f, 0f); for (i in 0..13) block(35.61f + i * .021f + .012f * rnd(i), 76f + 20 * rnd(i + 9), .7f - .035f * i); thud(35.62f, .45f)
    for (k in 0..4) { val s = 35.98f + k * .21f; hiss(s, .10f, 3600f, 1500f, .30f - .04f * k, 0f); for (i in 0..2) block(s + i * .02f, 74f + 14 * rnd(k * 3 + i), .20f - .03f * k) }
    // The saddest fiddle in the world, for a six-year-old
    tune(36.22f, .165f, .11f, Inst.WAIL, 81, -1, 79, 78, -1, 75, 74, -1, -1); chord(36.22f, 1.3f, .05f, Inst.ORGAN, 50, 57, 62); squeak(37.32f, .09f, 1200f, 1500f, .07f); boing(37.58f, .10f, 420f, .2f)
    // And his family
    val up = floatArrayOf(37.70f, 37.92f, 38.14f, 38.36f); for ((k, s) in up.withIndex()) { pop(s, .8f, 330f + 70 * k); boing(s, .22f, 190f + 40 * k, .3f); note(s, intArrayOf(74, 78, 81, 86)[k].toFloat(), .3f, .22f, Inst.HARPSI); note(s, intArrayOf(38, 42, 45, 50)[k].toFloat(), .2f, .32f, Inst.BASS) }
    for (k in 0..3) { val f = floatArrayOf(520f, 610f, 440f, 700f)[k]; sweep(38.62f + k * .02f, .12f, f, f * 1.5f, .07f, Inst.REED, .3f, 9f); sweep(38.74f + k * .02f, .16f, f * 1.5f, f * .9f, .07f, Inst.REED, .3f, 9f) }
    for (k in 0..1) ding(38.63f + k * .13f, 100f + k, .07f)
    // Nobody says a word. Then the full stop
    for (k in 0..2) block(38.98f + k * .15f, 88f - 4 * (k % 2), .14f); chord(39.42f, .1f, .13f, Inst.HARPSI, 62, 66, 69, 72); note(39.42f, 45f, .1f, .4f, Inst.BASS); chord(39.57f, .26f, .15f, Inst.HARPSI, 62, 66, 69, 74); note(39.57f, 38f, .28f, .45f, Inst.BASS); snare(39.57f, .2f)
})
