package com.flapjaw.game.stage

import kotlin.math.abs
import kotlin.math.sin

/**
 * What stands around the puppets. A room is a list of Things: model with Clay (one Clay can hold many parts, each on its own
 * bone), give it paints(), and add it to Engine.set on the GL thread; move its bones in every frame if it should move.
 * Light and mood of a place belong in Engine.light. See-through things (beams, dust) would be drawn after Engine's solids,
 * into the same picture: finish their shader with squeeze() from Shaders.OPEN.
 */
object Rooms {
    /** One paint: colour, roughness, second colour, pattern, felt, metal, bump, glow. */
    private fun FloatArray.paint(i: Int, c: Int, rough: Float, second: Int = c, pattern: Float = 0f, felt: Float = 0f, metal: Float = 0f, bump: Float = .05f, glow: Float = 0f) = apply {
        val o = i * 12; for (k in 0..2) { this[o + k] = light(c, 16 - k * 8); this[o + 4 + k] = light(second, 16 - k * 8) }
        this[o + 3] = rough; this[o + 7] = pattern; this[o + 8] = felt; this[o + 9] = metal; this[o + 10] = bump; this[o + 11] = glow
    }

    /** Boards and a velvet curtain. */
    fun stage(): List<Thing> {
        val floor = Clay().apply { sheet(0, 0, 8, 8, round = false) { u, v, o -> o[0] = (u - .5f) * 60; o[1] = 0f; o[2] = mix(70f, -9f, v) } }.fire()
        val cloth = Clay().apply { sheet(0, 0, 420, 14, round = false) { u, v, o ->
            val x = (u - .5f) * 44; val h = v * 26; val drop = 1 - v * .35f
            o[0] = x + .10f * sin(x * 5.3f + 1); o[1] = h
            o[2] = -7.2f + (.55f * sin(x * 2.9f + .5f * sin(x * .8f)) + .20f * sin(x * 6.7f + 2)) * drop + .06f * abs(sin(x * 1.7f + h * .3f))
        } }.fire()
        return listOf(Thing(floor, Bones(1), FloatArray(12).paint(0, 0xFF7E401E.toInt(), .24f, pattern = Pattern.WOOD, bump = .02f), shades = false, clear = true),
            Thing(cloth, Bones(1), FloatArray(12).paint(0, 0xFF8E1022.toInt(), .8f, 0xFFF0363A.toInt(), Pattern.VELVET, felt = 1f, bump = .10f), shades = false))
    }

    /** A box for each puppet that stands higher: the back rows and the winners. Engine puts its top (bones 8..15) under their feet and stretches the rest (0..7) down to the boards. */
    fun risers(): Thing {
        val c = Clay(); for (b in 0 until 8) { c.set(0f, -.51f, 0f); c.box(b, 0, 1.12f, .5f, .82f, .03f); c.set(0f, -.10f, 0f); c.box(b + 8, 1, 1.17f, .10f, .87f, .05f) }
        return Thing(c.fire(), Bones(16), FloatArray(24).paint(0, 0xFF6E1F3C.toInt(), .5f, bump = .05f).paint(1, 0xFFE2A23C.toInt(), .3f, metal = .8f))
    }
}
