package com.flapjaw.game.stage

import com.flapjaw.game.ui.C
import java.io.File

/** Shoots the theatre for tools/glview/see.sh: arguments are the output file, then takes by name (none = all). */
object Takes {
    private const val CELL = 900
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
        // Heads for assets/puppets: six openings of the jaw, then the eyes looking left to right and shut. view.js packs them
        "faces" to { r, _ -> r.canvas(CELL, CELL); val e = engine(r); e.cutout = true; e.level = 0; e.resize(CELL, CELL)
            for (k in 0..8) { val a = Actor(if (k == 8) C.TOMATO else C.PLAYERS[k], if (k == 8) 1 else k, 0)
                for (j in 0..5) { a.face(j * .19f, 0f, 0f); e.portrait(a); shot(r, e, "face$k-$j") }
                for ((i, g) in listOf(-1f, -.5f, .5f, 1f, 0f).withIndex()) { a.face(0f, g, if (i == 4) 1f else 0f); e.portrait(a); shot(r, e, "face$k-e$i") } } },
        "enter" to { r, n -> r.canvas(540, 900); val e = engine(r); e.resize(540, 900); e.aim(0f, -.1f, .95f, .6f); e.show(Show(Place.DRESSING, C.LIME, List(3) { doll(it + 4, if (it == 1) Mood.CHEER else Mood.WAVE) })); for (i in 0..5) { run(e, .12f); shot(r, e, "$n$i") } },
        "calm" to { r, n -> r.canvas(1500, 700); val e = engine(r); e.level = 0; e.resize(1500, 700); e.aim(0f, 0f, .98f, .9f); for (h in 0..1) { e.show(Show(Place.STUDIO, C.TEAL, List(if (h == 0) 4 else 3) { doll((it * 3 + h) % 8, Mood.values()[it + h * 4]) }, calm = true)); e.step(.016f, null); shot(r, e, "$n$h") } },
        "slow" to { r, n -> r.canvas(540, 1170); val e = engine(r); e.resize(540, 1170); e.aim(0f, -.15f, .95f, .45f); e.show(Show(Place.JURY, C.SKY, List(4) { doll(it) })); run(e, 1.5f); for (l in listOf(3, 5)) { e.level = l; shot(r, e, "$n$l") } },
        // A film in a page of the premiere, with the theatre around it, then the whole screen
        "reel" to { r, n -> r.canvas(540, 1170); val e = engine(r); e.resize(540, 1170); e.aim(0f, -.3f, .95f, .35f); e.show(Show(Place.CINEMA, C.INK, List(3) { doll(it + 1) })); run(e, 1.5f); val p = films.getValue("nobody")().apply { build() }; val q = Projector(r, ::shape); val s = Showing(p, 3); q.put(s)
            for ((i, at) in listOf(3900, 12600, 25200).withIndex()) { s.ms = at; intArrayOf(0, 150, 540, 405, 0, 150, 540, 555).copyInto(s.place); for (k in 0 until 40) { q.stale = k == 39; q.show(540, 1170, 1, false, .03f) { e.draw() } }; r.snap("$n$i") } },
        "poke" to { r, n -> r.canvas(600, 800); val e = engine(r); e.level = 0; e.resize(600, 800); e.aim(0f, 0f, .9f, .8f); e.show(Show(Place.FOYER, C.PINK, listOf(doll(4)))); run(e, 1.5f); e.poke(0f, 0f); for (i in 0..5) { run(e, .11f); shot(r, e, "$n$i") } })

    private fun run(e: Engine, s: Float) { for (i in 0 until (s * 60).toInt()) e.step(1 / 60f, null) }
    private fun shot(r: Recorder, e: Engine, name: String) { e.draw(); r.snap(name) }

    // ---- films: name@1.5,3.2,8-9/6 shoots these moments (8-9/6: six between 8 and 9); SIZE=640x480 and VOICE=.7 (how loud, else by the cues) as environment ----
    val films: Map<String, () -> Play> = mapOf("nobody" to ::Nobody, "after" to ::AfterYou, "foglane" to ::FogLane,
        "tahdig" to ::Tahdig, "penalty" to ::Penalty, "heist" to ::Heist)
    /** The photos of each film for assets/films, see tools/glview/stills.sh: one or more for every line, spread over the whole film. */
    private val photos = mapOf("nobody" to ".6,1.6,2.1,3.1,3.9,4.7,5.8,6.6,7.4,8.3,9.0,9.5,10.6,11.4,12.6,13.6,14.6,15.4,16.6,17.1,17.5,18.3,19.1,20.4,21.06,21.6,22.03,22.5,23.4,24.2,25.2,26.4",
        "after" to ".8,1.8,2.3,3.2,4.2,4.9,5.6,6.4,7.2,8.6,9.3,10.0,10.6,11.8,12.5,13.2,14.0,14.7,15.1,16.4,17.2,17.8,18.6,19.15,19.9,20.8,22.0,22.8,23.7,24.15,25.2,26.6,27.35,28.25,29.1",
        "foglane" to ".7,1.7,2.3,3.2,4.1,5.1,6.2,7.0,7.9,9.1,9.9,10.9,11.6,12.5,13.2,14.3,15.3,16.4,17.3,18.3,19.3,20.1,20.8,21.7,22.7,23.6,24.5,25.6,26.3,27.4,28.1,28.6,29.4",
        "tahdig" to ".6,1.75,2.7,3.3,3.9,5.5,6.45,7.6,8.1,9.6,11.0,11.75,12.15,12.55,12.95,14.05,14.6,15.9,16.4,17.65,18.1,19.4,20.4,21.7,22.15,22.95,24.2,25.45,26.7,27.8,28.7,29.5,30.4,31.5,33.0,34.5,35.5,35.9,36.9,38.1,38.7",
        "penalty" to "1.5,3.0,3.9,5.4,7.0,7.9,9.0,9.95,11.2,12.2,13.4,14.95,16.0,17.4,18.8,20.2,21.6,22.10,22.8,23.8,25.2,26.4,27.7,28.7,30.2,31.1,32.2,33.5,34.95,35.85,36.2,37.5",
        "heist" to ".8,1.9,2.6,3.9,4.9,5.9,6.6,7.0,8.1,9.1,10.1,10.9,11.6,12.2,12.9,14.1,14.9,15.7,17.2,18.3,19.6,20.0,21.0,22.0,22.6,23.6,24.6,25.7,26.6,27.6,28.4,29.3,30.9,31.7,32.5,33.5,34.6,35.1")
    private fun film(r: Recorder, a: String) { val (name, list) = a.split('@'); val at = if (list == "photos") photos.getValue(name) else list; val marks = FloatArray(16); val lines = StringBuilder(); val p = films.getValue(name)().apply { val t = System.nanoTime(); build(); println("$name built in ${(System.nanoTime() - t) / 1_000_000} ms, corners ${set.sumOf { it.mesh.solid.corners.capacity() / 24 } + cast.indices.sumOf { i -> body(i)?.let { it.solid.corners.capacity() / 24 } ?: 0 }}") }
        val (w, h) = (System.getenv("SIZE") ?: "640x480").split('x').map { it.toInt() }; r.canvas(w, h); val e = Projector(r, ::shape)
        val times = at.split(',').flatMap { x -> if ('/' in x) { val (u, n) = x.split('/'); val (b, c) = u.split('-').map { it.toFloat() }; List(n.toInt()) { b + (c - b) * it / (n.toInt() - 1) } } else listOf(x.toFloat()) }
        for ((i, t) in times.withIndex()) { val j = FloatArray(8); val v = System.getenv("VOICE")?.toFloat() ?: .7f
            // The voices so far, so that heads and hands are where they would be
            var s = maxOf(0f, t - 1.5f); while (s < t) { for (k in 0 until p.roles) j[k] = v * p.said(k, s); p.reach(s, j); s += 1 / 60f }
            for (k in 0 until p.roles) j[k] = v * p.said(k, t); e.still(p, t, j, w, h, marks); r.snap("$name-%02d".format(i))
            lines.append((t * 1000 + .5f).toInt()); for (k in 0 until p.roles * 2) lines.append(' ').append(if (marks[k].isNaN()) "-" else (marks[k] * 1000).toInt().toString()); lines.append('\n') }
        if (list == "photos") File("build/glview/$name.txt").writeText(lines.toString()) }

    @JvmStatic fun main(a: Array<String>) { val r = Recorder(File(a[0])); for (x in a.drop(1)) if ('@' in x) film(r, x); for ((n, f) in list) if (n in a.drop(1) || a.size == 1 && n != "faces") f(r, n); r.close(); println("${r.calls} calls, corners " + shapes.map { (it?.corners?.capacity() ?: 0) / 24 }) }
}
