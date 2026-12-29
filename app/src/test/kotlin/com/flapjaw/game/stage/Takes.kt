package com.flapjaw.game.stage

import com.flapjaw.game.ui.C
import java.io.File

/** Shoots the theatre for tools/glview/see.sh: arguments are the output file, then takes by name (none = all). */
object Takes {
    private val shapes = arrayOfNulls<Solid>(8)
    fun shape(k: Int) = shapes[k] ?: Puppets.build(k).also { shapes[k] = it }
    fun doll(k: Int, m: Mood = Mood.IDLE, step: Int = 0, jaw: (() -> Float)? = null) = Doll(C.PLAYERS[k], k, m, step, jaw)
    fun engine(gl: Gl) = Engine(gl, ::shape).apply { start(); set += Rooms.stage() }

    private val list = linkedMapOf<String, (Recorder, String) -> Unit>(
        "home" to { r, n -> r.canvas(540, 1170); val e = engine(r); e.level = 0; e.resize(540, 1170); e.aim(0f, -.1f, .8f, .42f); e.show(Show(Place.FOYER, C.MUSTARD, listOf(Doll(C.TOMATO, 1, Mood.WAVE)))); run(e, 2f); shot(r, e, n) },
        "row" to { r, n -> r.canvas(1500, 1000); val e = engine(r); e.level = 0; e.resize(1500, 1000); for (h in 0..1) { e.aim(0f, 0f, .98f, .9f); e.show(Show(Place.DRESSING, C.SKY, List(4) { doll(it + h * 4) })); run(e, 1.6f); shot(r, e, "$n$h") } },
        "moods" to { r, n -> r.canvas(800, 800); val e = engine(r); e.level = 0; e.resize(800, 800); for (m in Mood.values()) { val k = intArrayOf(0, 3, 4, 2, 7, 5, 6)[m.ordinal]; e.aim(0f, 0f, .9f, .9f); e.show(Show(Place.STUDIO, C.PLAYERS[(k + 3) % 8], listOf(doll(k, m)))); run(e, 2.3f); shot(r, e, "$n-${m.name.lowercase()}") } },
        "eight" to { r, n -> r.canvas(540, 1170); val e = engine(r); e.level = 1; e.resize(540, 1170); e.aim(0f, -.05f, .96f, .62f); val s = Show(Place.JURY, C.LILAC, List(8) { doll(it, Mood.values()[it % 7]) }); e.show(s); run(e, 2f); shot(r, e, n) },
        "podium" to { r, n -> r.canvas(540, 1170); val e = engine(r); e.level = 1; e.resize(540, 1170); e.aim(0f, -.15f, .95f, .45f); e.show(Show(Place.PODIUM, C.TOMATO, listOf(doll(6, Mood.CHEER, 2), doll(3, Mood.CHEER, 3), doll(7, Mood.SULK, 1)))); run(e, 2f); shot(r, e, n) },
        "close" to { r, n -> r.canvas(1000, 1000); val e = engine(r); e.level = 0; e.resize(1000, 1000); for (k in 0..7) { e.aim(0f, -.35f, 1.4f, 1.15f); e.show(Show(Place.DRESSING, C.PLAYERS[(k + 4) % 8], listOf(doll(k)))); run(e, 1.7f); shot(r, e, "$n$k") } },
        "poke" to { r, n -> r.canvas(600, 800); val e = engine(r); e.level = 0; e.resize(600, 800); e.aim(0f, 0f, .9f, .8f); e.show(Show(Place.FOYER, C.PINK, listOf(doll(4)))); run(e, 1.5f); e.poke(0f, 0f); for (i in 0..5) { run(e, .11f); shot(r, e, "$n$i") } })

    private fun run(e: Engine, s: Float) { for (i in 0 until (s * 60).toInt()) e.step(1 / 60f, null) }
    private fun shot(r: Recorder, e: Engine, name: String) { e.draw(); r.snap(name) }

    @JvmStatic fun main(a: Array<String>) { val r = Recorder(File(a[0])); for ((n, f) in list) if (a.size == 1 || n in a.drop(1)) f(r, n); r.close(); println("${r.calls} calls, corners " + shapes.map { (it?.corners?.capacity() ?: 0) / 24 }) }
}
