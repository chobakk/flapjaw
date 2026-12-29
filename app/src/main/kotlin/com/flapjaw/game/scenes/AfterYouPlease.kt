package com.flapjaw.game.scenes

import com.flapjaw.game.stage.AfterYou
import com.flapjaw.game.ui.C
import kotlin.math.abs

/** One parachute, and two men too polite to take it. The acting is in stage/AfterYou.kt; here is how it sounds: a storm for a full orchestra, and a drawing-room waltz that doesn't care. */
internal object AfterYouPlease : Acted("after", AfterYou.LENGTH, ::AfterYou, AfterYou.CUES, Part("pilot", C.PLAYERS[0], 0), Part("gentleman", C.LIME, 1), Part("granny", C.LILAC, 5), score = {
    // The storm and the engine, which has had better days
    fun thunder(at: Float, v: Float) { crash(at, v * .7f); hiss(at + .05f, 1.5f, 420f, 60f, v, 0f); sweep(at, .9f, 70f, 34f, v * .5f, Inst.REED, 1.5f, 9f) }
    fun wind(a: Float, b: Float, v: Float) { var s = a; var k = 0; while (s < b) { hiss(s, 1.5f, if (k % 2 == 0) 420f else 760f, if (k % 2 == 0) 820f else 380f, v, .5f, true); s += .8f; k++ } }
    wind(0f, 18.6f, .30f); sweep(0f, 2.5f, 62f, 88f, .30f, Inst.REED, .7f, 27f); var e = 2.55f; while (e < 10.3f) { sweep(e, .24f, 84f, 78f, .13f, Inst.REED, .8f, 27f); if (rnd((e * 10).toInt()) > .8f) pop(e + .1f, .25f, 160f); e += .26f }
    // A tune for heroes
    for (k in 0..15) note(.05f + k * .155f, intArrayOf(38, 38, 45, 38, 41, 38, 45, 38)[k % 8].toFloat(), .13f, .34f, Inst.TUBA); for (k in 0..7) { kick(.05f + k * .31f, .45f); snare(.205f + k * .31f, .16f) }
    tune(.05f, .155f, .30f, Inst.BRASS, 62, -1, 62, 65, 69, -1, -1, 74, 72, 70, 0); chord(1.29f, .4f, .10f, Inst.ORGAN, 50, 58, 62); thunder(.45f, .4f)
    thunder(1.72f, 1.1f); sweep(1.8f, .5f, 900f, 2300f, .16f, Inst.WAIL); for (i in 0..3) block(1.8f + i * .05f, 74f - i * 5, .4f); whoosh(1.95f, .55f, .6f, 300f, 2200f)
    for (k in 0..14) note(2.6f + k * .14f, if (k % 4 < 2) 50f else 51f, .12f, .20f, Inst.BRASS); for (k in 0..3) kick(2.6f + k * .56f, .4f); chord(3.6f, .3f, .12f, Inst.BRASS, 50, 56, 59, 62); thunder(3.6f, .45f)
    pop(4.72f, 1f, 240f); squeak(4.76f, .14f, 700f, 1300f, .2f); block(4.95f, 60f, .3f)
    // Ta-da. From here the storm has to keep its voice down: there is company
    dip(5.1f, 18.25f, .35f, .12f)
    tune(5.12f, .06f, .18f, Inst.HARPSI, 65, 69, 72, 77, 81); ding(5.42f, 89f, .22f)
    // The waltz. Three to a bar, whatever falls off; [up] lifts it by a half tone when things get worse
    val b = .27f; val low = intArrayOf(41, 48, 43, 48, 41, 46)
    fun waltz(at: Float, bars: Int, v: Float, up: Int, line: IntArray, i: Inst) { for (k in 0 until bars) { val s = at + k * 3 * b; note(s, low[k % 6] + up + 0f, .2f, .30f * v, Inst.BASS); for (q in 1..2) chord(s + q * b, .1f, .085f * v, Inst.PLUCK, if (k % 6 == 1 || k % 6 == 3) 58 + up else 57 + up, 60 + up, if (k % 6 == 2) 67 + up else 65 + up) }
        tune(at, b, .17f * v, i, *IntArray(minOf(line.size, bars * 3)) { if (line[it] > 0) line[it] + up else line[it] }) }
    val air = intArrayOf(72, -1, 69, 70, -1, 67, 69, 67, 65, 64, -1, 67, 72, -1, 77, 76, 74, 72, 70, -1, 67, 65, -1, -1)
    waltz(5.75f, 5, 1f, 0, air, Inst.HARPSI); boing(6.55f, .16f, 260f, .3f); boing(8.8f, .16f, 300f, .3f); thunder(7.9f, .25f); block(9.35f, 66f, .4f); squeak(9.4f, .25f, 520f, 260f, .14f); whoosh(9.4f, .5f, .3f, 1200f, 300f)
    dip(9.95f, 10.33f, .5f); boing(10.35f, .6f, 190f, .7f); block(10.35f, 88f, .6f); for (k in 0..9) whoosh(10.4f + k * .065f, .07f, .34f - k * .025f, 500f + k * 120, 900f + k * 160); sweep(10.4f, .75f, 420f, 1500f, .16f, Inst.WAIL, .8f, 13f); sweep(10.42f, .7f, 78f, 26f, .3f, Inst.REED, .5f, 15f)
    // As if nothing had been
    waltz(11.35f, 1, 1f, 1, air, Inst.HARPSI); waltz(12.42f, 1, 1f, 1, intArrayOf(77, 76, 74), Inst.HARPSI); boing(11.75f, .16f, 320f, .3f); pop(12.15f, 1f, 200f); block(12.17f, 62f, .7f); squeak(12.2f, .2f, 900f, 420f, .18f); whoosh(12.2f, .7f, .4f, 1400f, 260f)
    // Upside down, and so is the tune
    sweep(13.3f, .35f, 300f, 900f, .2f, Inst.WAIL); thunder(13.52f, .3f); waltz(13.72f, 2, .9f, 2, intArrayOf(65, -1, 68, 67, -1, 70), Inst.HARPSI); boing(14f, .16f, 330f, .3f)
    sweep(14.78f, .75f, 1500f, 330f, .20f, Inst.WAIL, .5f, 5f); block(14.92f, 60f, .5f); whoosh(14.95f, .5f, .35f, 1200f, 300f); whoosh(15.45f, .5f, .6f, 260f, 1500f)
    // Granny has a tune of her own, and time
    tune(15.98f, .2f, .16f, Inst.VIBES, 69, 72, 77, 76, 72, 69, 70, 74); for (k in 0..3) note(15.98f + k * .4f, intArrayOf(41, 48, 43, 48)[k].toFloat(), .2f, .26f, Inst.BASS); for (k in 0..13) block(15.9f + k * .1f, if (k % 2 == 0) 96f else 91f, .05f)
    boing(17.35f, .3f, 240f, .4f); squeak(17.42f, .12f, 700f, 1500f, .16f); for (k in 0..2) block(17.72f + k * .11f, 88f + k * 3, .25f)
    thunder(18.32f, .4f); boing(18.45f, .6f, 130f, .5f); sweep(18.47f, .5f, 300f, 1500f, .22f, Inst.WAIL); hiss(18.88f, .3f, 240f, 1200f, 1.1f, .1f, true); thud(18.98f, .9f); sweep(18.6f, .75f, 700f, 240f, .18f, Inst.REED, .5f, 9f)
    dip(19.3f, 19.36f, .2f)
    // Above the weather
    chord(19.38f, 1.0f, .075f, Inst.ORGAN, 53, 60, 65, 69); chord(20.42f, 1.0f, .075f, Inst.ORGAN, 58, 62, 65, 70); tune(19.38f, .1f, .13f, Inst.VIBES, 65, 69, 72, 77, 81, 84, 81, 77, 0, 0, 70, 74, 77, 82, 86, 82, 77, 74); hiss(19.4f, 2.0f, 500f, 900f, .14f, .5f, true); tune(19.5f, .42f, .13f, Inst.SQUEEZE, 81, 79, 77, 74)
    for (k in 0..9) whoosh(20.1f + k * .13f, .12f, .05f + .10f * (1 - abs(k - 4.5f) / 5f), 700f, 1100f)
    // Down
    sweep(21.5f, 1.78f, 1900f, 210f, .26f, Inst.WAIL, .25f, 7f); hiss(21.5f, 1.8f, 300f, 3000f, .6f, .3f, true); var s = 21.55f; var gap = .13f; while (s < 23.2f) { snare(s, .08f + .13f * (s - 21.5f)); s += gap; gap = maxOf(.035f, gap * .92f) }; for (k in 0..11) note(21.5f + k * .145f, 38f + k, .13f, .30f, Inst.BRASS)
    dip(23.29f, 23.33f)
    // A meadow. Birds
    for ((k, a) in floatArrayOf(23.34f, 23.5f, 24.72f, 25.9f, 27.05f).withIndex()) for (i in 0..2) sweep(a + i * .06f, .05f, 2300f + 300 * k, 3000f + 240 * i, .07f)
    sweep(23.36f, .26f, 1300f, 420f, .12f, Inst.WAIL); pop(23.62f, .5f, 520f); sweep(23.72f, .3f, 1500f, 500f, .2f, Inst.WAIL); whoosh(23.75f, .3f, .6f, 1800f, 300f)
    boing(24.02f, 1.1f, 70f, 1.1f); note(24.02f, 41f, .5f, .5f, Inst.PLUCK); sweep(24.03f, 1.0f, 180f, 176f, .3f, Inst.PLUCK, 2.2f, 8f); for (k in 0..2) squeak(24.35f + k * .37f, .16f, 420f, 330f, .10f)
    sweep(24.32f, .34f, 470f, 420f, .16f, Inst.REED, 1.1f, 13f)
    waltz(24.6f, 3, .8f, 0, intArrayOf(72, -1, 69, 70, -1, 67, 69, 67, 65), Inst.VIBES); for (k in 0..3) squeak(25.0f + k * .6f, .2f, 300f, 250f, .06f)
    // The wool gives in, and everything comes home
    note(27.25f, 86f, .1f, .5f, Inst.PLUCK); squeak(27.26f, .08f, 1500f, 2600f, .2f); thud(27.42f, 1.2f); boing(27.44f, .4f, 110f, .4f); hiss(27.42f, .4f, 500f, 200f, .5f, 0f)
    whoosh(27.42f, .3f, .4f, 1800f, 400f); block(27.72f, 58f, .8f); crash(27.72f, .6f); for (i in 0..3) block(27.78f + i * .045f, 70f + i * 4, .25f); block(28.12f, 76f, .7f); boing(28.12f, .3f, 210f, .3f)
    chord(28.0f, .1f, .16f, Inst.HARPSI, 60, 64, 70); note(28.0f, 48f, .15f, .3f, Inst.BASS); chord(28.24f, .2f, .18f, Inst.HARPSI, 57, 60, 65, 77); note(28.24f, 41f, .2f, .35f, Inst.BASS)
    // Everybody looks at us. The sheep has the last word
    block(28.74f, 91f, .3f); block(28.86f, 86f, .3f); sweep(28.98f, .42f, 400f, 345f, .20f, Inst.REED, 1.2f, 15f); note(29.44f, 53f, .12f, .4f, Inst.PLUCK); note(29.44f, 41f, .12f, .35f, Inst.BASS)
})
