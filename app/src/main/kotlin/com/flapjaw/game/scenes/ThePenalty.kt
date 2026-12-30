package com.flapjaw.game.scenes

import com.flapjaw.game.stage.Penalty
import com.flapjaw.game.ui.C

/** The last minute of the final, for four. The acting is in stage/Penalty.kt; here is how it sounds: a stadium that hums, claps and holds its breath, and one anthem that everybody bends his own way. */
internal object ThePenalty : Acted("penalty", Penalty.LENGTH, ::Penalty, Penalty.CUES, Part("striker", C.TOMATO, 7), Part("keeper", C.SKY, 2), Part("referee", C.LILAC, 5), Part("ball", C.WHITE, 0), poster = 34_950, score = {
    /** Thousands of throats, loudest in the middle. */
    fun roar(at: Float, dur: Float, v: Float) { hiss(at, dur, 620f, 760f, v, .12f, true); hiss(at, dur, 1250f, 1050f, v * .45f, 0f, true) }
    fun clap(at: Float, v: Float) { hiss(at, .09f, 1700f, 1100f, v, .1f); hiss(at + .012f, .07f, 2300f, 1500f, v * .6f, 0f) }
    /** The anthem, 16 steps. */
    fun anthem(at: Float, step: Float, v: Float, i: Inst, up: Int = 0) = tune(at, step, v, i, 62 + up, -1, 66 + up, 69 + up, -1, 67 + up, 66 + up, 64 + up, 71 + up, -1, 69 + up, 66 + up, -1, 64 + up, 62 + up, -1)
    fun drums(at: Float, step: Float, n: Int, v: Float) { for (k in 0 until n) { val s = at + k * step; if (k % 4 == 0) kick(s, v); if (k % 8 == 4 || k % 8 == 7) snare(s, v * .34f); block(s, if (k % 3 == 0) 79f else 74f, if (k % 8 in intArrayOf(0, 3, 6)) v * .28f else v * .08f); hat(s, v * .10f) } }
    /** Rockets over the stand. */
    fun bang(at: Float, v: Float) { thud(at, v); hiss(at + .03f, .6f, 5200f, 2400f, v * .35f, 0f) }
    // The hum of the place, never quite gone
    for (k in 0..12) if (k != 7) hiss(k * 2.9f - .4f, 4.4f, 430f, 520f, .20f, .1f, true)

    // From the roof down to the four of them
    roar(-.9f, 3.4f, .75f); anthem(.10f, .125f, .30f, Inst.BRASS); anthem(.10f, .125f, .16f, Inst.ORGAN, -12); tune(.10f, .25f, .40f, Inst.TUBA, 38, 38, 45, 45, 43, 43, 45, 45); drums(.10f, .125f, 16, .7f); chord(2.10f, .22f, .13f, Inst.BRASS, 62, 66, 69, 74); kick(2.10f, .9f); crash(2.1f, .3f)
    // He and his whistle
    tune(2.44f, .17f, .17f, Inst.VIBES, 81, -1, 78, 76, -1, 78, 74, -1, -1, 78, 81, -1); tune(2.44f, .51f, .15f, Inst.PLUCK, 50, 57, 54, 57); chord(2.44f, 1.8f, .035f, Inst.SQUEEZE, 62, 66, 69); ding(2.62f, 93f, .14f); ding(3.6f, 97f, .07f)
    // Hair first: a strut, the comb, a wink
    tune(4.45f, .16f, .30f, Inst.BASS, 38, 0, 0, 41, 42, 0, 45, 0, 38, 0, 0, 45, 42); for (k in 0..6) { hat(4.61f + k * .32f, .10f); block(4.45f + k * .32f, 72f, .10f) }; tune(4.77f, .16f, .10f, Inst.BRASS, 66, 0, 0, 0, 69, 66, 0, 0, 0, 0)
    for (k in 0..2) for (z in 0..5) block(4.62f + k * .604f + z * .03f, 94f + z, .10f); ding(5.80f, 90f, .22f); thud(4.42f, .5f)
    // Under a boot
    tune(6.55f, .12f, .14f, Inst.PLUCK, 62, 63, 62, 63, 62, 63, 65, 63, 62, 63, 62, 63, 61, 62, 61, 62); tune(6.55f, .48f, .20f, Inst.TUBA, 38, 37, 38, 34); for (h in floatArrayOf(6.56f, 8.32f)) squeak(h, .13f, 620f, 480f, .16f)
    // The goal is wide, and he is not
    boing(8.55f, .20f, 150f, .4f); boing(9.24f, .20f, 190f, .4f); sweep(9.86f, .34f, 520f, 300f, .13f, Inst.WAIL); for (k in 0..24) block(8.6f + k * .078f, 84f + (k % 2) * 4, .07f); chord(8.55f, 1.8f, .06f, Inst.ORGAN, 38, 45, 53)
    // Backwards, and backwards, and backwards
    tune(10.65f, .228f, .32f, Inst.TUBA, 50, 45, 49, 45, 47, 42, 45, 38, 43); tune(10.65f, .114f, .10f, Inst.PLUCK, 74, 71, 69, 66, 73, 69, 66, 64, 71, 67, 64, 62, 69, 66, 62, 57); for (k in 0..8) { block(10.65f + k * .228f, 66f, .24f); hiss(10.68f + k * .228f, .06f, 2600f, 1800f, .12f) }
    for (k in 0..7) block(12.70f + k * .196f, if (k % 2 == 0) 88f else 83f, .20f); tune(12.70f, .196f, .16f, Inst.BASS, 38, 0, 37, 0, 36, 0, 35, 0)
    // As far as a stadium goes
    whoosh(14.28f, .8f, .40f, 300f, 900f); chord(14.32f, .75f, .08f, Inst.ORGAN, 50, 57, 62, 66); tune(14.32f, .1f, .13f, Inst.VIBES, 74, 78, 81, 86); ding(14.9f, 98f, .3f)
    // Free!
    for (k in 0..3) { boing(15.13f + k * .436f, .13f, 260f + 30 * (k % 2), .25f) }; tune(15.14f, .109f, .15f, Inst.VIBES, 74, 78, 81, 0, 79, 81, 83, 0, 81, 78, 74, 0); tune(15.14f, .218f, .18f, Inst.PLUCK, 50, 57, 54, 57, 50, 57)
    sweep(16.25f, .6f, 40f, 58f, .45f, Inst.REED, .6f, 8f); for (k in 0..6) kick(16.3f + k * .075f, .12f + .05f * k)
    // He comes; everybody at once
    for (k in 0..16) kick(16.86f + k * .075f, .16f + .012f * k); tune(16.86f, .15f, .13f, Inst.HARPSI, 74, 75, 74, 75, 76, 77, 76, 77); sweep(17.95f, .2f, 300f, 900f, .12f, Inst.BRASS)
    roar(17.2f, 3.6f, .7f); for (k in 0..12) { kick(18.13f + k * .11f, if (k % 3 == 0) .7f else .34f) }; anthem(18.13f, .09f, .17f, Inst.BRASS); tune(18.13f, .18f, .30f, Inst.TUBA, 38, 38, 45, 45, 43, 43, 45, 45)
    for (k in 0..2) { val s = 19.62f + k * .4167f; ding(s, 91f + k * 3, .24f); sweep(s + .02f, .19f, 900f, 1500f, .07f); sweep(s + .21f, .19f, 1500f, 900f, .07f); clap(s, .18f) }; for (k in 0..8) kick(19.62f + k * .14f, .22f); whoosh(20.36f, .5f, .55f, 500f, 2200f)
    // Slower than anybody can stand: three heartbeats
    sweep(20.95f, 1.15f, 90f, 41f, .34f, Inst.REED); for (h in floatArrayOf(21.02f, 21.42f, 21.80f)) { thud(h, .75f); kick(h + .13f, .40f) }; squeak(21.36f, .12f, 800f, 640f, .10f); hiss(21.35f, .79f, 300f, 4200f, .42f, .3f, true); tune(21.0f, .2f, .06f, Inst.VIBES, 86, 85, 86, 85, 86)
    // Boot!
    thud(22.15f, 1.5f); crash(22.15f, .7f); clap(22.15f, .8f); boing(22.17f, .28f, 110f, .5f); roar(21.9f, 3.0f, .85f)
    hiss(22.2f, 1.4f, 500f, 2600f, .34f, .4f, true); sweep(22.2f, 1.2f, 180f, 760f, .08f, Inst.WAIL); for (k in 0..9) kick(22.3f + k * .125f, .30f)
    bang(22.95f, .26f); bang(23.5f, .30f); bang(23.95f, .28f)
    // Up here it is rather nice: the anthem as a waltz for the moon
    tune(23.45f, .145f, .19f, Inst.VIBES, 74, -1, 78, 81, -1, 79, 78, 76); tune(23.45f, .145f, .15f, Inst.PLUCK, 50, 62, 66, 45, 61, 64, 50, 62); chord(23.45f, 1.1f, .04f, Inst.SQUEEZE, 62, 66, 69)
    sweep(24.6f, .54f, 1900f, 420f, .20f); for (k in 0..6) hat(24.6f + k * .07f, .12f)
    // Smack
    thud(25.15f, 1.2f); clap(25.15f, 1f); for (k in 0..4) ding(25.2f + k * .07f, 88f + (k * 5) % 9, .08f)
    // The dance of the best keeper in the world, straight over the line
    for (k in 0..4) boing(25.7f + k * .413f, .09f, 200f, .2f); tune(25.7f, .1033f, .15f, Inst.SQUEEZE, 74, 78, 81, 0, 79, 78, 76, 0, 78, 79, 81, 0, 83, 81, 79, 0); tune(25.7f, .2067f, .26f, Inst.TUBA, 38, 45, 38, 45, 43, 47, 45, 33); for (k in 0..7) clap(25.80f + k * .2067f, .12f)
    // Oh
    sweep(27.42f, .22f, 420f, 160f, .22f, Inst.BRASS); block(27.68f, 76f, .30f); block(27.74f, 71f, .18f)
    // Goal, for everybody but her and the law
    roar(27.45f, 3.6f, 1.1f); crash(27.82f, .6f); hiss(27.86f, .7f, 2200f, 500f, .5f, .1f); drums(27.86f, .115f, 16, .55f); anthem(27.86f, .115f, .20f, Inst.BRASS); anthem(27.86f, .115f, .10f, Inst.ORGAN, -12); tune(27.86f, .23f, .32f, Inst.TUBA, 38, 45, 38, 45, 43, 47, 45, 45); bang(28.05f, .3f); bang(28.55f, .26f); bang(29.1f, .24f)
    // The law
    sweep(29.70f, .16f, 300f, 700f, .2f, Inst.BRASS); for (k in 0..3) { val s = 29.95f + k * .383f; thud(s, .55f); tune(s, .09f, .14f, Inst.REED, 38, 44, 43) }; chord(31.0f, .4f, .07f, Inst.BRASS, 50, 56, 59)
    // Again?
    for (k in 0..13) note(31.74f + k * .072f, if (k % 2 == 0) 74f else 75f, .07f, .10f, Inst.HARPSI); tune(31.80f, .24f, .22f, Inst.TUBA, 45, 44, 43, 42)
    // Again!
    for (k in 0..3) boing(33.02f + k * .331f, .15f, 280f, .25f); tune(33.02f, .1103f, .15f, Inst.VIBES, 81, 78, 81, 83, 81, 78, 81, 86, 83, 81, 78); tune(33.02f, .2206f, .17f, Inst.PLUCK, 50, 57, 54, 57, 50, 45)
    // Everything he has waited for
    for (k in 0..18) snare(34.28f + k * .037f, .05f + .007f * k); hiss(34.3f, .72f, 500f, 3400f, .55f, .35f, true); sweep(34.3f, .68f, 110f, 300f, .10f, Inst.REED); kick(35.0f, .6f)
    sweep(35.02f, .075f, 2300f, 2050f, .12f, Inst.PURE); for (h in floatArrayOf(35.2f, 35.32f)) block(h, 91f, .10f)
    hiss(35.36f, .40f, 400f, 5200f, 1.0f, .3f, true); sweep(35.36f, .37f, 80f, 420f, .22f, Inst.REED)
    for (f in floatArrayOf(2210f, 2330f, 2790f)) sweep(35.75f, .52f, f, f * 1.02f, .30f, Inst.PURE, .9f, 27f); hiss(35.75f, .75f, 2600f, 700f, .8f, .2f); thud(35.75f, 1.4f); crash(35.86f, .7f); sweep(35.95f, .7f, 200f, 60f, .22f, Inst.TUBA)
    // What grew on him, and where it belongs
    for (k in 0..4) block(35.95f + k * .07f, 82f - k * 3, .2f); sweep(36.12f, .32f, 500f, 1250f, .16f, Inst.WAIL); sweep(36.44f, .33f, 1250f, 330f, .16f, Inst.WAIL); pop(36.78f, .8f, 300f); thud(36.78f, .7f); boing(36.80f, .24f, 170f, .3f)
    roar(36.5f, 2.6f, .8f); ding(37.05f, 93f, .18f); ding(37.27f, 97f, .16f); tune(36.98f, .115f, .20f, Inst.BRASS, 62, 0, 66, 69, 0, 71, 74, -1); tune(36.98f, .115f, .12f, Inst.VIBES, 74, 0, 78, 81, 0, 83, 86, -1); tune(36.98f, .23f, .34f, Inst.TUBA, 38, 45, 43, 38); for (k in 0..3) clap(36.98f + k * .23f, .22f); kick(37.67f, .9f); chord(37.67f, .2f, .10f, Inst.BRASS, 50, 57, 62, 66)
})
