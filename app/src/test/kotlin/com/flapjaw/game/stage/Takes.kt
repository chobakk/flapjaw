package com.flapjaw.game.stage

import com.flapjaw.game.ui.C
import java.io.File

/** Shoots the theatre for tools/glview/see.sh: arguments are the output file, then takes by name (none = all). */
object Takes {
    private const val CELL = 900
    private val shapes = arrayOfNulls<Solid>(8)
    fun shape(k: Int) = shapes[k] ?: Puppets.build(k).also { shapes[k] = it }
    fun doll(k: Int, m: Mood = Mood.IDLE, step: Int = 0, jaw: (() -> Float)? = null) = Doll(C.PLAYERS[k], k, m, step, jaw)
    private val rooms = HashMap<Place, Room>(); private val pier by lazy { Rooms.pier() }
    fun engine(gl: Gl) = Engine(gl, ::shape).apply { for (p in Place.values()) open(p, rooms.getOrPut(p) { Rooms.build(p) }); piers(pier, Thing(pier.solid, Bones(1), pier.paints)); start() }
    /** Like the pages do it: where the cast belongs, by place and shape of the screen. */
    private fun page(e: Engine, p: Place, w: Int, h: Int) { if (w > h) e.aim(0f, -.12f, .8f, .62f) else when (p) { Place.FOYER -> e.aim(0f, .02f, .92f, .37f); Place.CINEMA -> e.aim(0f, -.28f, .92f, .34f); Place.PODIUM -> e.aim(0f, .02f, .92f, .36f); Place.JURY -> e.aim(0f, .05f, .92f, .42f); else -> e.aim(0f, -.05f, .92f, .42f) } }
    private fun cast(p: Place, n: Int) = List(n) { val k = if (n == 1) 1 else (it * 3 + 2) % 8; doll(k, when (p) { Place.FOYER -> Mood.WAVE; Place.STUDIO -> Mood.LISTEN; Place.CINEMA -> Mood.TALK; Place.JURY -> if (it % 2 == 0) Mood.NERVOUS else Mood.IDLE; Place.PODIUM -> if (it == 1 || n == 1) Mood.CHEER else Mood.IDLE; else -> Mood.IDLE }, if (p == Place.PODIUM) intArrayOf(2, 1, 3, 0, 0, 0, 0, 0)[if (n == 1) 1 else it] else 0) }
    private val tints = intArrayOf(C.MUSTARD, C.TEAL, C.TOMATO, C.INK, C.LILAC, C.PINK)
    private fun places(size: String, w: Int, h: Int) { for (p in Place.values()) list["${p.name.lowercase()}-$size"] = { r, n -> r.canvas(w, h); val e = engine(r); e.level = 1; e.resize(w, h); page(e, p, w, h); for (k in listOf(1, 3, 8)) { e.show(Show(p, tints[p.ordinal], cast(p, k))); run(e, 2.6f); shot(r, e, "$n$k") } } }

    private val list = linkedMapOf<String, (Recorder, String) -> Unit>(
        "home" to { r, n -> r.canvas(1080, 2340); val e = engine(r); e.level = 1; e.resize(1080, 2340); e.aim(0f, .02f, .92f, .34f); e.show(Show(Place.FOYER, C.MUSTARD, listOf(Doll(C.TOMATO, 1, Mood.WAVE)))); run(e, 2f); shot(r, e, n) },
        "row" to { r, n -> r.canvas(1500, 1000); val e = engine(r); e.level = 0; e.resize(1500, 1000); for (h in 0..1) { e.aim(0f, 0f, .98f, .9f); e.show(Show(Place.DRESSING, C.SKY, List(4) { doll(it + h * 4) })); run(e, 1.6f); shot(r, e, "$n$h") } },
        "moods" to { r, n -> r.canvas(800, 800); val e = engine(r); e.level = 0; e.resize(800, 800); for (m in Mood.values()) { val k = intArrayOf(0, 3, 4, 2, 7, 5, 6)[m.ordinal]; e.aim(0f, 0f, .9f, .9f); e.show(Show(Place.STUDIO, C.PLAYERS[(k + 3) % 8], listOf(doll(k, m)))); run(e, 2.3f); shot(r, e, "$n-${m.name.lowercase()}") } },
        "eight" to { r, n -> r.canvas(540, 1170); val e = engine(r); e.level = 1; e.resize(540, 1170); e.aim(0f, -.05f, .96f, .62f); val s = Show(Place.JURY, C.LILAC, List(8) { doll(it, Mood.values()[it % 7]) }); e.show(s); run(e, 2f); shot(r, e, n) },
        "podium" to { r, n -> r.canvas(540, 1170); val e = engine(r); e.level = 1; e.resize(540, 1170); e.aim(0f, -.15f, .95f, .45f); e.show(Show(Place.PODIUM, C.TOMATO, listOf(doll(6, Mood.CHEER, 2), doll(3, Mood.CHEER, 1), doll(7, Mood.SULK, 3)))); run(e, 2f); shot(r, e, n) },
        "close" to { r, n -> r.canvas(1000, 1000); val e = engine(r); e.level = 0; e.resize(1000, 1000); for (k in 0..7) { e.aim(0f, -.35f, 1.4f, 1.15f); e.show(Show(Place.DRESSING, C.PLAYERS[(k + 4) % 8], listOf(doll(k)))); run(e, 1.7f); shot(r, e, "$n$k") } },
        // Heads for assets/puppets: six openings of the jaw, then the eyes looking left to right and shut. view.js packs them
        "faces" to { r, _ -> r.canvas(CELL, CELL); val e = engine(r); e.cutout = true; e.level = 0; e.resize(CELL, CELL)
            for (k in 0..8) { val a = Actor(if (k == 8) C.TOMATO else C.PLAYERS[k], if (k == 8) 1 else k, 0)
                for (j in 0..5) { a.face(j * .19f, 0f, 0f); e.portrait(a); shot(r, e, "face$k-$j") }
                for ((i, g) in listOf(-1f, -.5f, .5f, 1f, 0f).withIndex()) { a.face(0f, g, if (i == 4) 1f else 0f); e.portrait(a); shot(r, e, "face$k-e$i") } } },
        "enter" to { r, n -> r.canvas(540, 900); val e = engine(r); e.resize(540, 900); e.aim(0f, -.1f, .95f, .6f); e.show(Show(Place.DRESSING, C.LIME, List(3) { doll(it + 4, if (it == 1) Mood.CHEER else Mood.WAVE) })); for (i in 0..5) { run(e, .12f); shot(r, e, "$n$i") } },
        "calm" to { r, n -> r.canvas(1500, 700); val e = engine(r); e.level = 0; e.resize(1500, 700); e.aim(0f, 0f, .98f, .9f); for (h in 0..1) { e.show(Show(Place.STUDIO, C.TEAL, List(if (h == 0) 4 else 3) { doll((it * 3 + h) % 8, Mood.values()[it + h * 4]) }, calm = true)); e.step(.016f, null); shot(r, e, "$n$h") } },
        "slow" to { r, n -> r.canvas(540, 1170); val e = engine(r); e.resize(540, 1170); e.aim(0f, -.15f, .95f, .45f); e.show(Show(Place.JURY, C.SKY, List(4) { doll(it) })); run(e, 1.5f); for (l in listOf(3, 5)) { e.level = l; shot(r, e, "$n$l") } },
        "poke" to { r, n -> r.canvas(600, 800); val e = engine(r); e.level = 0; e.resize(600, 800); e.aim(0f, 0f, .9f, .8f); e.show(Show(Place.FOYER, C.PINK, listOf(doll(4)))); run(e, 1.5f); e.poke(0f, 0f); for (i in 0..5) { run(e, .11f); shot(r, e, "$n$i") } },
        "travel" to { r, n -> r.canvas(360, 780); val e = engine(r); e.resize(360, 780); page(e, Place.FOYER, 1, 2); e.show(Show(Place.FOYER, C.MUSTARD, listOf(Doll(C.TOMATO, 1, Mood.WAVE)))); run(e, 2f); page(e, Place.DRESSING, 1, 2); e.show(Show(Place.DRESSING, C.TEAL, listOf(Doll(C.TOMATO, 1), doll(3), doll(4)))); for (i in 0..11) { run(e, .11f); shot(r, e, "$n${'a' + i}") } },
        "back" to { r, n -> r.canvas(360, 780); val e = engine(r); e.resize(360, 780); page(e, Place.PODIUM, 1, 2); e.show(Show(Place.PODIUM, C.PINK, cast(Place.PODIUM, 3))); run(e, 2f); e.show(Show(Place.DRESSING, C.TEAL, calm = true), moves = true); e.aim(0f, -.2f, .9f, .5f); for (i in 0..9) { run(e, .17f); shot(r, e, "$n$i") } },
        "curtain" to { r, n -> r.canvas(360, 780); val e = engine(r); e.resize(360, 780); page(e, Place.CINEMA, 1, 2); e.show(Show(Place.CINEMA, C.INK, cast(Place.CINEMA, 3))); run(e, 2f); for (shut in listOf(true, false)) { e.curtain(shut, true); for (i in 0..5) { run(e, .15f); shot(r, e, "$n${if (shut) 'a' else 'b'}$i") } } },
        "bursts" to { r, n -> r.canvas(360, 780); val e = engine(r); e.resize(360, 780); page(e, Place.PODIUM, 1, 2); e.show(Show(Place.PODIUM, C.PINK, cast(Place.PODIUM, 3))); run(e, 2f); for (b in Burst.values()) { e.burst(b); for (i in 0..3) { run(e, if (b == Burst.FLASH) .05f else .55f); shot(r, e, "$n-${b.name.lowercase()}$i") }; run(e, 7f) } },
        "menu" to { r, n -> r.canvas(540, 1170); val e = engine(r); e.resize(540, 1170); e.show(Show(Place.DRESSING, C.TEAL, calm = true), moves = false); e.aim(0f, -.2f, .9f, .5f); e.step(.016f, null); shot(r, e, n) })
    init { places("tall", 540, 1170); places("small", 360, 640); places("wide", 1000, 450) }

    private fun run(e: Engine, s: Float) { for (i in 0 until (s * 60).toInt()) e.step(1 / 60f, null) }
    private fun shot(r: Recorder, e: Engine, name: String) { e.draw(); r.snap(name); if (!e.cutout) println("$name: ${e.count} triangles") }

    @JvmStatic fun main(a: Array<String>) { val r = Recorder(File(a[0])); for ((n, f) in list) if (n in a.drop(1) || a.size == 1 && n != "faces") f(r, n); r.close(); println("${r.calls} calls, corners " + shapes.map { (it?.corners?.capacity() ?: 0) / 24 }) }
}
