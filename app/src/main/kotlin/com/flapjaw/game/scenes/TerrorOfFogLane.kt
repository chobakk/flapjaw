package com.flapjaw.game.scenes

import com.flapjaw.game.stage.FogLane
import com.flapjaw.game.ui.C

/** A shadow as tall as a house, and the very small thing that throws it. The acting is in stage/FogLane.kt; here is how it sounds: one tune of four notes, for the shadow, for the small one, and for his mother. */
internal object TerrorOfFogLane : Acted("foglane", FogLane.LENGTH, ::FogLane, FogLane.CUES, Part("lamplighter", C.TOMATO, 0), Part("terror", C.LILAC, 2), Part("mum", C.PINK, 3), score = {
    fun terror(at: Float, step: Float, v: Float, i: Inst, up: Int = 0) = tune(at, step, v, i, 38 + up, 41 + up, 44 + up, 43 + up)
    // Night: wind over the roofs, a clock far away, steps
    hiss(0f, 2.7f, 240f, 420f, .40f, .5f, true); hiss(1.2f, 4f, 420f, 230f, .30f, .5f, true); for (k in 0..1) { note(.25f + k * 1.1f, 57f, 1.4f, .22f, Inst.VIBES); note(.25f + k * 1.1f, 50f, 1.4f, .16f, Inst.PIANO) }
    tune(.3f, .29f, .13f, Inst.WAIL, 74, -1, 77, -1, 76, -1, 69); for (k in 0..3) block(.55f + k * .22f, if (k % 2 == 0) 62f else 59f, .14f)
    hiss(1.95f, .14f, 3000f, 6500f, .3f, .2f); pop(2.05f, .5f, 520f); ding(2.07f, 86f, .22f); ding(2.15f, 90f, .14f); chord(2.07f, .9f, .05f, Inst.ORGAN, 62, 66, 69)
    // He is not scared. He tiptoes and whistles, a little flat
    tune(2.65f, .18f, .26f, Inst.PLUCK, 50, 0, 57, 0, 49, 0, 57, 0, 48, 0, 57, 0); tune(2.65f, .18f, .07f, Inst.WAIL, 86, 88, 89, -1, 88, 86, 85, -1, 86, -1, 80); for (k in 0..11) hat(2.65f + k * .18f, .05f)
    block(4.76f, 70f, .7f); block(4.80f, 63f, .6f); crash(4.78f, .35f); squeak(4.88f, .2f, 700f, 1500f, .16f); note(5.19f, 91f, .4f, .28f, Inst.VIBES); note(5.27f, 87f, .3f, .16f, Inst.VIBES); block(5.2f, 88f, .5f)
    // The shadow climbs up the wall
    sweep(5.42f, .75f, 55f, 220f, .28f, Inst.REED, .5f, 7f); sweep(5.42f, .8f, 260f, 1100f, .12f, Inst.WAIL); hiss(5.42f, .8f, 200f, 1600f, .5f, .3f, true)
    for (r in 0..1) { terror(6.15f + r * 1.2f, .3f, .42f, Inst.TUBA); terror(6.15f + r * 1.2f, .3f, .13f, Inst.BRASS, 12) }; chord(6.15f, 2.3f, .10f, Inst.ORGAN, 26, 38, 45); for (k in 0..3) { kick(6.15f + k * .6f, .55f); snare(6.45f + k * .6f, .08f) }
    // Teeth and knees
    for (k in 0..23) block(8.62f + k * .072f, 86f + (k % 2) * 3, .09f); for (k in 0..11) note(8.6f + k * .15f, if (k % 2 == 0) 74f else 73f, .13f, .13f, Inst.HARPSI); terror(8.7f, .42f, .22f, Inst.BASS, 0)
    // Louder, closer ... and the air goes out of it
    for (r in 0..1) { terror(10.45f + r * .92f, .23f, .46f, Inst.TUBA, r); terror(10.45f + r * .92f, .23f, .16f, Inst.BRASS, 12 + r); kick(10.45f + r * .92f, .7f); kick(10.91f + r * .92f, .6f) }; chord(10.45f, 1.8f, .10f, Inst.ORGAN, 26, 38, 44); hiss(10.5f, 1.8f, 200f, 900f, .4f, .3f, true)
    sweep(12.28f, .5f, 196f, 58f, .30f, Inst.BRASS, .7f, 9f); terror(12.8f, .15f, .24f, Inst.VIBES, 48); for (k in 0..5) block(12.8f + k * .15f, 90f, .06f); squeak(13.42f, .1f, 1500f, 1900f, .08f)
    // The sweetest thing he ever saw
    tune(13.8f, .2f, .20f, Inst.VIBES, 77, 81, 84, 82, 81, 79, 77, 81, 86, 84); tune(13.8f, .2f, .24f, Inst.PLUCK, 53, 60, 65, 48, 60, 64, 53, 60, 65, 48); chord(13.8f, 2.0f, .04f, Inst.SQUEEZE, 65, 69, 72); for (h in floatArrayOf(15.2f, 15.44f, 15.68f)) squeak(h, .11f, 1300f, 2100f, .18f)
    // A very small rage
    for (k in 0..6) { val s = 16.1f + k * .2856f; pop(s, .22f, 640f); block(s, 80f, .22f); note(s, 50f, .1f, .22f, Inst.TUBA) }; tune(16.1f, .0952f, .13f, Inst.HARPSI, 74, 77, 80, 79, 77, 80, 74, 77, 80, 79, 77, 80, 75, 78, 81, 80, 78, 81)
    // Steps in the fog; the lamps go out one by one
    sweep(18f, 2.4f, 1175f, 1245f, .05f, Inst.WAIL, .3f, 5f); hiss(18f, 3f, 300f, 160f, .4f, .4f, true)
    for ((i, h) in floatArrayOf(18.25f, 18.95f, 19.6f, 20.2f).withIndex()) { val v = 1.0f + .15f * i; thud(h, v); sweep(h, .5f, 62f, 30f, .7f, Inst.TUBA); for (k in 0..3) note(h + .05f + k * .05f, 93f + (k * 5) % 7, .1f, .05f, Inst.VIBES); hiss(h + .05f, .3f, 5000f, 900f, .28f, .3f); sweep(h + .05f, .25f, 900f, 240f, .08f, Inst.PURE) }
    sweep(19.7f, 1.1f, 36f, 70f, .5f, Inst.REED, .8f, 6f); pop(20.55f, .5f, 280f); pop(20.61f, .5f, 320f); chord(20.57f, .4f, .10f, Inst.ORGAN, 38, 44, 50)
    // His tune again, as big as she is
    hiss(21f, 1.9f, 180f, 700f, .9f, .2f, true); sweep(21f, 1.4f, 41f, 34f, .6f, Inst.REED, 1.1f, 8f); terror(21f, .36f, .5f, Inst.TUBA, -5); terror(21f, .36f, .22f, Inst.BRASS, 7); terror(21f, .36f, .12f, Inst.BRASS, 19); kick(21f, 1f); crash(21f, .5f)
    // Lights on, and it was only somebody's mother
    for (k in 0..2) { val s = 22.32f + k * .13f; block(s, 78f + k * 4, .4f); ding(s, 77f + k * 4, .16f) }; sweep(22.45f, .4f, 90f, 175f, .22f, Inst.REED)
    fun home(at: Float, v: Float) { tune(at, .22f, .24f * v, Inst.VIBES, 77, -1, 81, 84, -1, 82, 81, -1, 79); tune(at, .22f, .10f * v, Inst.SQUEEZE, 65, -1, 69, 72, -1, 70, 69, -1, 67); tune(at, .22f, .34f * v, Inst.BASS, 41, 0, 0, 48, 0, 0, 41); for (k in intArrayOf(1, 2, 4, 5, 7, 8)) chord(at + k * .22f, .1f, .07f * v, Inst.PLUCK, 60, 65, 69) }
    home(23.1f, 1f)
    // The hat
    whoosh(25.18f, .2f, .3f, 1500f, 500f); pop(25.35f, .6f, 500f); boing(25.36f, .22f, 240f, .3f); block(25.55f, 74f, .25f); pop(25.80f, .4f, 620f); pop(25.91f, .4f, 760f); tune(25.62f, .27f, .22f, Inst.BRASS, 62, 61, 60, 59, -1); tune(25.62f, .27f, .20f, Inst.TUBA, 46, 45, 44, 43, -1)
    home(26.82f, .85f)
    // And one for him
    whoosh(28.22f, .32f, .6f, 2400f, 300f); thud(28.52f, 1.3f); boing(28.53f, .35f, 120f, .4f); hiss(28.52f, .5f, 900f, 300f, .5f, 0f); pop(28.87f, .5f, 460f)
    tune(28.92f, .14f, .26f, Inst.VIBES, 77, 81, 84, 82, 0, 89); tune(28.92f, .14f, .12f, Inst.SQUEEZE, 65, 69, 72, 70, 0, 77); tune(28.92f, .14f, .38f, Inst.TUBA, 41, 0, 48, 0, 0, 41); kick(29.62f, .8f); chord(29.62f, .22f, .10f, Inst.BRASS, 53, 60, 65, 69); ding(29.62f, 89f, .2f)
})
