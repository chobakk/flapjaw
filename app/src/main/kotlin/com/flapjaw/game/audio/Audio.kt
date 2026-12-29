package com.flapjaw.game.audio

/** All sound in the app is mono 16-bit PCM at this rate. */
const val RATE = 48_000
fun msToSamples(ms: Int): Int = (ms.toLong() * RATE / 1000).toInt()
fun samplesToMs(n: Int): Int = (n.toLong() * 1000 / RATE).toInt()

/** An effect on the rack; amount 0..1. A stack holds up to [MAX_FX]. */
data class FxSlot(val fx: String, val amount: Float = 0.6f)
const val MAX_FX = 6
