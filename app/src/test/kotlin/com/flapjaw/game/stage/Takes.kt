package com.flapjaw.game.stage

import com.flapjaw.game.ui.C
import com.flapjaw.game.ui.FinalScreen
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
        "moods" to { r, n -> r.canvas(800, 800); val e = engine(r); e.level = 0; e.resize(800, 800); for (m in Mood.values()) { val k = intArrayOf(0, 3, 4, 2, 7, 5, 6, 1)[m.ordinal]; e.aim(0f, 0f, .9f, .9f); e.show(Show(Place.STUDIO, C.PLAYERS[(k + 3) % 8], listOf(doll(k, m)))); run(e, 2.3f); shot(r, e, "$n-${m.name.lowercase()}") } },
        "eight" to { r, n -> r.canvas(540, 1170); val e = engine(r); e.level = 1; e.resize(540, 1170); e.aim(0f, -.05f, .96f, .62f); val s = Show(Place.JURY, C.LILAC, List(8) { doll(it, Mood.values()[it % 7]) }); e.show(s); run(e, 2f); shot(r, e, n) },
        "podium" to { r, n -> r.canvas(540, 1170); val e = engine(r); e.level = 1; e.resize(540, 1170); e.aim(0f, -.15f, .95f, .45f); e.show(Show(Place.PODIUM, C.TOMATO, listOf(doll(6, Mood.CHEER, 2), doll(3, Mood.CHEER, 1), doll(7, Mood.SULK, 3)))); run(e, 2f); shot(r, e, n) },
        "close" to { r, n -> r.canvas(1000, 1000); val e = engine(r); e.level = 0; e.resize(1000, 1000); for (k in 0..7) { e.aim(0f, -.35f, 1.4f, 1.15f); e.show(Show(Place.DRESSING, C.PLAYERS[(k + 4) % 8], listOf(doll(k)))); run(e, 1.7f); shot(r, e, "$n$k") } },
        // Heads for assets/puppets: six openings of the jaw, then the eyes looking left to right and shut. view.js packs them
        "faces" to { r, _ -> r.canvas(CELL, CELL); val e = engine(r); e.cutout = true; e.level = 0; e.resize(CELL, CELL)
            for (k in 0..8) { val a = Actor(if (k == 8) C.TOMATO else C.PLAYERS[k], if (k == 8) 1 else k, 0)
                for (j in 0..5) { a.face(j * .19f, 0f, 0f); e.portrait(a); shot(r, e, "face$k-$j") }
                for ((i, g) in listOf(-1f, -.5f, .5f, 1f, 0f).withIndex()) { a.face(0f, g, if (i == 4) 1f else 0f); e.portrait(a); shot(r, e, "face$k-e$i") } } },
        "jewels" to { r, _ -> r.canvas(CELL, CELL); val e = engine(r); e.cutout = true; e.level = 0; e.resize(CELL, CELL); for ((i, o) in listOf(0f, 1f, -1f).withIndex()) { e.jewel(o); shot(r, e, "jewel$i") } },
        // The launcher's icon: the mascot alone
        "icon" to { r, n -> r.canvas(1024, 1024); val e = engine(r); e.cutout = true; e.level = 0; e.resize(1024, 1024); val a = Actor(C.TOMATO, 1, 0); a.face(.8f, 0f, 0f); e.portrait(a); shot(r, e, n)
            e.aim(0f, 0f, 1.2f, 1.2f); e.show(Show(Place.FOYER, C.MUSTARD, listOf(Doll(C.TOMATO, 1, Mood.WAVE) { .8f }))); run(e, 2f); shot(r, e, n + "wave") },
        "enter" to { r, n -> r.canvas(540, 900); val e = engine(r); e.resize(540, 900); e.aim(0f, -.1f, .95f, .6f); e.show(Show(Place.DRESSING, C.LIME, List(3) { doll(it + 4, if (it == 1) Mood.CHEER else Mood.WAVE) })); for (i in 0..5) { run(e, .12f); shot(r, e, "$n$i") } },
        "calm" to { r, n -> r.canvas(1500, 700); val e = engine(r); e.level = 0; e.resize(1500, 700); e.aim(0f, 0f, .98f, .9f); for (h in 0..1) { e.show(Show(Place.STUDIO, C.TEAL, List(if (h == 0) 4 else 3) { doll((it * 3 + h) % 8, Mood.values()[it + h * 4]) }, calm = true)); e.step(.016f, null); shot(r, e, "$n$h") } },
        "slow" to { r, n -> r.canvas(540, 1170); val e = engine(r); e.resize(540, 1170); e.aim(0f, -.15f, .95f, .45f); e.show(Show(Place.JURY, C.SKY, List(4) { doll(it) })); run(e, 1.5f); for (l in listOf(3, 5)) { e.level = l; shot(r, e, "$n$l") } },
        // A film in a page of the premiere, with the theatre around it, then the whole screen
        "reel" to { r, n -> r.canvas(540, 1170); val e = engine(r); e.resize(540, 1170); e.aim(0f, -.3f, .95f, .35f); e.show(Show(Place.CINEMA, C.INK, List(3) { doll(it + 1) })); run(e, 1.5f); val p = films.getValue("nobody")().apply { build() }; val q = Projector(r, ::shape); val s = Showing(p, 3); q.put(s)
            for ((i, at) in listOf(3900, 12600, 25200).withIndex()) { s.ms = at; intArrayOf(0, 150, 540, 405, 0, 150, 540, 555).copyInto(s.place); for (k in 0 until 40) { q.stale = k == 39; q.show(540, 1170, 1, false, .03f) { e.draw() } }; r.snap("$n$i") } },
        "poke" to { r, n -> r.canvas(600, 800); val e = engine(r); e.level = 0; e.resize(600, 800); e.aim(0f, 0f, .9f, .8f); e.show(Show(Place.FOYER, C.PINK, listOf(doll(4)))); run(e, 1.5f); e.poke(0f, 0f); for (i in 0..5) { run(e, .11f); shot(r, e, "$n$i") } },
        "travel" to { r, n -> r.canvas(360, 780); val e = engine(r); e.resize(360, 780); page(e, Place.FOYER, 1, 2); e.show(Show(Place.FOYER, C.MUSTARD, listOf(Doll(C.TOMATO, 1, Mood.WAVE)))); run(e, 2f); page(e, Place.DRESSING, 1, 2); e.show(Show(Place.DRESSING, C.TEAL, listOf(Doll(C.TOMATO, 1), doll(3), doll(4)))); for (i in 0..11) { run(e, .11f); shot(r, e, "$n${'a' + i}") } },
        "back" to { r, n -> r.canvas(360, 780); val e = engine(r); e.resize(360, 780); page(e, Place.PODIUM, 1, 2); e.show(Show(Place.PODIUM, C.PINK, cast(Place.PODIUM, 3))); run(e, 2f); e.show(Show(Place.DRESSING, C.TEAL, calm = true), moves = true); e.aim(0f, -.2f, .9f, .5f); for (i in 0..9) { run(e, .17f); shot(r, e, "$n$i") } },
        "curtain" to { r, n -> r.canvas(360, 780); val e = engine(r); e.resize(360, 780); page(e, Place.CINEMA, 1, 2); e.show(Show(Place.CINEMA, C.INK, cast(Place.CINEMA, 3))); run(e, 2f); for (shut in listOf(true, false)) { e.curtain(shut, true); for (i in 0..5) { run(e, .15f); shot(r, e, "$n${if (shut) 'a' else 'b'}$i") } } },
        "bursts" to { r, n -> r.canvas(360, 780); val e = engine(r); e.resize(360, 780); page(e, Place.PODIUM, 1, 2); e.show(Show(Place.PODIUM, C.PINK, cast(Place.PODIUM, 3))); run(e, 2f); for (b in Burst.values()) { e.burst(b); for (i in 0..3) { run(e, if (b == Burst.FLASH) .05f else .55f); shot(r, e, "$n-${b.name.lowercase()}$i") }; run(e, 7f) } },
        "menu" to { r, n -> r.canvas(540, 1170); val e = engine(r); e.resize(540, 1170); e.show(Show(Place.DRESSING, C.TEAL, calm = true), moves = false); e.aim(0f, -.2f, .9f, .5f); e.step(.016f, null); shot(r, e, n) })
    /** The prize giving as FinalScreen runs it, for [n] puppets of whom the first [won] share it; the last picture is the still version. */
    private fun award(size: String, w: Int, h: Int, n: Int, won: Int) { list["award-$size-$n-$won"] = { r, name -> r.canvas(w, h); val e = engine(r); e.level = 1; e.resize(w, h); page(e, Place.PODIUM, w, h)
        val order = List(n) { (it * 3 + 2) % 8 }.shuffled(java.util.Random(n * 7L)); val steps = List(n) { if (it < won) 1 else if (it < 3) it + 1 else 0 }.zip(order).sortedBy { it.second }
        fun show(told: Boolean, calm: Boolean = false) = e.show(Show(Place.PODIUM, C.PINK, steps.map { (s, k) -> if (told) doll(k, FinalScreen.mood(s, k), s) else doll(k, Mood.NERVOUS) }, calm))
        show(false); e.curtain(true, false); e.curtain(false, true); run(e, .1f); e.hunt(FinalScreen.HUNT / 1000f); var t = 0f; var told = false; val end = (FinalScreen.HUNT + FinalScreen.DARK) / 1000f
        fun now(a: Float) = t - a in 0f..1 / 59.9f
        for ((i, at) in floatArrayOf(.7f, 1.9f, end - .02f, end + .3f, end + .8f, end + 1.9f, end + 3.2f, end + 5.5f).withIndex()) {
            while (t < at) { t += 1 / 60f; if (!told && t > FinalScreen.HUNT / 1000f + .15f) { told = true; show(true) }; if (now(end)) { e.hunt(0f); e.burst(Burst.CONFETTI) }; if (now(end + .55f)) e.burst(Burst.APPLAUSE); if (now(end + 1.4f)) e.burst(Burst.FIREWORKS); e.step(1 / 60f, null) }
            shot(r, e, "$name-$i") }
        show(true, true); e.step(1 / 60f, null); shot(r, e, "$name-9") } }
    init { for ((n, won) in listOf(1 to 1, 2 to 1, 3 to 1, 8 to 1, 2 to 2, 4 to 3, 8 to 8)) { award("tall", 540, 1170, n, won); award("small", 360, 640, n, won) }; places("tall", 540, 1170); places("small", 360, 640); places("wide", 1000, 450) }

    private fun run(e: Engine, s: Float) { for (i in 0 until (s * 60).toInt()) e.step(1 / 60f, null) }
    private fun shot(r: Recorder, e: Engine, name: String) { e.draw(); r.snap(name); if (!e.cutout) println("$name: ${e.count} triangles") }

    // ---- films: name@1.5,3.2,8-9/6 shoots these moments (8-9/6: six between 8 and 9); SIZE=640x480 and VOICE=.7 (how loud, else by the cues) as environment ----
    val films: Map<String, () -> Play> = mapOf("nobody" to ::Nobody, "after" to ::AfterYou, "foglane" to ::FogLane,
        "tahdig" to ::Tahdig, "penalty" to ::Penalty, "heist" to ::Heist)
    /** The photos of each film for assets/films, see tools/glview/stills.sh: one or more for every line, spread over the whole film. */
    private val photos = mapOf("nobody" to ".6,1.6,2.1,3.1,3.9,4.7,5.8,6.6,7.4,8.3,9.0,9.5,10.6,11.4,12.6,13.6,14.6,15.4,16.6,17.1,17.5,18.3,19.1,20.4,21.06,21.6,22.03,22.5,23.4,24.2,25.2,26.4",
        "after" to ".8,1.8,2.3,3.2,4.2,4.9,5.6,6.4,7.2,8.6,9.3,10.0,10.6,11.8,12.5,13.2,14.0,14.7,15.1,16.4,17.2,17.8,18.6,19.15,19.9,20.8,22.0,22.8,23.7,24.15,25.2,26.6,27.35,28.25,29.1",
        "foglane" to ".7,1.7,2.3,3.2,4.1,5.1,6.2,7.0,7.9,9.1,9.9,10.9,11.6,12.5,13.2,14.3,15.3,16.4,17.3,18.3,19.3,20.1,20.8,21.7,22.7,23.6,24.5,25.6,26.3,27.4,28.1,28.6,29.4",
        "tahdig" to ".6,1.75,2.7,3.3,3.9,5.5,6.45,7.6,8.1,9.6,11.0,11.75,12.15,12.55,12.95,14.05,14.6,15.9,16.4,17.65,18.1,19.4,20.4,21.7,22.15,22.95,24.2,25.45,26.7,27.8,28.7,29.5,30.4,31.5,33.0,34.5,35.5,35.9,36.9,38.0,38.7,39.35",
        "penalty" to "1.5,3.0,3.9,5.4,7.0,7.9,9.0,9.95,11.2,12.2,13.4,14.95,16.0,17.4,18.8,20.2,21.6,22.10,22.8,23.8,25.2,26.4,27.7,28.7,30.2,31.1,32.2,33.5,34.95,35.85,36.2,37.5",
        "heist" to ".8,1.9,2.6,3.9,4.9,5.9,6.6,7.0,8.1,9.1,10.1,10.9,11.6,12.2,12.9,14.1,14.9,15.7,17.2,18.3,19.6,20.0,21.0,22.0,22.6,23.6,24.6,25.7,26.6,27.6,28.4,29.3,30.9,31.7,32.5,33.5,34.6,35.1,35.7")
    private fun film(r: Recorder, a: String) { val (name, list) = a.split('@'); val at = if (list == "photos") photos.getValue(name) else list; val marks = FloatArray(16); val lines = StringBuilder(); val p = films.getValue(name)().apply { val t = System.nanoTime(); build(); println("$name built in ${(System.nanoTime() - t) / 1_000_000} ms, corners ${set.sumOf { it.mesh.solid.corners.capacity() / 24 } + cast.indices.sumOf { i -> body(i)?.let { it.solid.corners.capacity() / 24 } ?: 0 }} = props ${set.map { it.mesh.solid.corners.capacity() / 24 }}") }
        val (w, h) = (System.getenv("SIZE") ?: "640x480").split('x').map { it.toInt() }; r.canvas(w, h); val e = Projector(r, ::shape)
        val times = at.split(',').flatMap { x -> if ('/' in x) { val (u, n) = x.split('/'); val (b, c) = u.split('-').map { it.toFloat() }; List(n.toInt()) { b + (c - b) * it / (n.toInt() - 1) } } else listOf(x.toFloat()) }
        for ((i, t) in times.withIndex()) { val j = FloatArray(8); val v = System.getenv("VOICE")?.toFloat() ?: .7f
            // The voices so far, so that heads and hands are where they would be
            var s = maxOf(0f, t - 1.5f); while (s < t) { for (k in 0 until p.roles) j[k] = v * p.said(k, s); p.reach(s, j); s += 1 / 60f }
            for (k in 0 until p.roles) j[k] = v * p.said(k, t); e.still(p, t, j, w, h, marks); r.snap("$name-%02d".format(i))
            lines.append((t * 1000 + .5f).toInt()); for (k in 0 until p.roles * 2) lines.append(' ').append(if (marks[k].isNaN()) "-" else (marks[k] * 1000).toInt().toString()); lines.append('\n') }
        if (list == "photos") File("build/glview/$name.txt").writeText(lines.toString()) }

    @JvmStatic fun main(a: Array<String>) { val r = Recorder(File(a[0])); for (x in a.drop(1)) if ('@' in x) film(r, x); for ((n, f) in list) if (n in a.drop(1) || a.size == 1 && n != "faces" && n != "jewels") f(r, n); r.close(); println("${r.calls} calls, corners " + shapes.map { (it?.corners?.capacity() ?: 0) / 24 }) }
}
