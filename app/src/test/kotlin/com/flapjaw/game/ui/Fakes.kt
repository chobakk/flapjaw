package com.flapjaw.game.ui

import android.graphics.Canvas
import android.graphics.Paint
import com.flapjaw.game.MainActivity
import com.flapjaw.game.T
import com.flapjaw.game.audio.*
import com.flapjaw.game.model.*
import com.flapjaw.game.play.Session
import com.flapjaw.game.scenes.Scene
import com.flapjaw.game.scenes.SceneBook
import org.robolectric.RuntimeEnvironment

private class FakeScene(id: String, title: String, premise: String, roles: List<Role>, private val sky: Int) : Scene {
    override val clip = Clip(id, title, premise, 24_000, roles)
    override fun draw(c: Canvas, tMs: Int, mouths: FloatArray, focus: Int) {
        c.drawColor(sky); val p = Paint(1); p.color = 0xFF7A4B2A.toInt(); c.drawRect(0f, 440f, 800f, 600f, p)
        clip.roles.forEachIndexed { i, r -> val s = 780f / clip.roles.size; Puppet.draw(c, 10 + i * s, 420 - s * .8f, minOf(s, 330f), r.color, i + 1, mouths[i])
            if (i == focus) { p.color = C.INK; c.drawRect(10 + i * s + s * .3f, 40f, 10 + i * s + s * .5f, 80f, p) } }
    }
    override fun sound() = ShortArray(msToSamples(clip.lengthMs))
}

private fun set(owner: Any, field: String, v: Any) {
    val u = Class.forName("sun.misc.Unsafe").getDeclaredField("theUnsafe").apply { isAccessible = true }.get(null) as sun.misc.Unsafe
    val f = owner.javaClass.getDeclaredField(field)
    u.putObject(u.staticFieldBase(f), u.staticFieldOffset(f), v)
}

/** Until the other modules are merged the scene book and the effect rack are empty; fill them so pages have something to show. */
fun stock() {
    if (SceneBook.scenes.isEmpty()) set(SceneBook, "scenes", listOf(
        FakeScene("soup", "The Last Soup", "Two cooks, one bowl, and an inspector at the door.", listOf(
            Role("Chef Bombo", "Has never tasted his own food.", 0xFFFF6B52.toInt(), listOf(Cue(2500, 5200, "Swear the soup is fresh"), Cue(9000, 11000, "Blame the cat"), Cue(16000, 19000, "Beg for one more chance"))),
            Role("Inspector Pling", "Smells lies. And soup.", 0xFF2FBFAD.toInt(), listOf(Cue(5600, 8400, "Ask what is floating in it"), Cue(12000, 15000, "Read out the rules"))),
            Role("The Cat", "Knows everything.", C.LILAC, listOf(Cue(19500, 22000, "Tell the truth")))), 0xFFA9DDF3.toInt()),
        FakeScene("lift", "Stuck on Floor Nine and a Half", "A lift stops. Nobody will say who pressed the button.", listOf(
            Role("Mister Knees", "Late for his own wedding.", C.MUSTARD, listOf(Cue(1000, 4000, "Panic politely"))), Role("Grandma Volt", "Used to repair lifts.", C.PINK, listOf(Cue(5000, 9000, "Offer to climb out")))), C.LIME)))
    if (FxRack.all.isEmpty() || "chipmunk" in FxRack.all && T("fx.chipmunk") == "fx.chipmunk") {
        val names = listOf("Chipmunk", "Giant", "Robot", "Telephone", "Cave", "Radio", "Underwater", "Ghost", "Drunk", "Choir")
        if (FxRack.all.isEmpty()) set(FxRack, "all", names.map { it.lowercase() })
        @Suppress("UNCHECKED_CAST") (T.english() as MutableMap<String, String>).putAll(names.associateBy { "fx." + it.lowercase() })
    }
}

/** A small honest engine: enough rules to walk every phase, and poke() to change anything under the screens. */
class FakeSession(act: MainActivity, override val isHost: Boolean, code: String, remote: List<String> = emptyList()) : Session {
    override val device = act.prefs.device
    override var problem: String? = null
    override var state = RoomState(code = code, hostDevice = if (isHost) device else "far", players = remote.mapIndexed { i, n -> Player(i + 1, n, C.PLAYERS[i], "far") })
    val voices = HashMap<Int, Performance>(); val votes = HashMap<Int, Int>(); val calls = ArrayList<String>(); var left = false
    private val ears = ArrayList<() -> Unit>()
    val listeners get() = ears.size
    fun poke(f: (RoomState) -> RoomState) { state = f(state); ears.toList().forEach { it() } }
    override fun listen(l: () -> Unit) { ears += l }
    override fun unlisten(l: () -> Unit) { ears -= l }
    override fun addPlayer(name: String): Int { val id = (state.players.maxOfOrNull { it.id } ?: 0) + 1; val c = C.PLAYERS.first { c -> state.players.none { it.color == c } }; poke { it.copy(players = it.players + Player(id, name, c, device)) }; return id }
    override fun removePlayer(id: Int) = poke { s -> s.copy(players = s.players.filter { it.id != id }) }
    override fun renamePlayer(id: Int, name: String) = poke { s -> s.copy(players = s.players.map { if (it.id == id) it.copy(name = name) else it }) }
    override fun chat(playerId: Int, text: String) = poke { it.copy(chat = it.chat + ChatLine(playerId, it.player(playerId)!!.name, text)) }
    override fun mini(playerId: Int, move: String) {}
    override fun submit(partId: Int, performance: Performance) { calls += "submit $partId"; voices[partId] = performance; done(partId, performance.timing) }
    fun done(partId: Int, timing: Int = -1) {
        poke { s -> val films = s.films.map { f -> f.copy(parts = f.parts.map { if (it.id == partId) it.copy(done = true, timing = timing) else it }) }; s.copy(films = films, openParts = s.openParts - partId) }
        if (state.films.flatMap { it.parts }.all { it.done || it.playerId < 0 }) poke { it.copy(phase = Phase.PREMIERE, openParts = emptyList(), filmOnScreen = 0, playCount = 0) }
    }
    override fun vote(playerId: Int, votedPart: Int) {
        calls += "vote $playerId $votedPart"; votes[playerId] = votedPart; poke { it.copy(voted = it.voted + playerId) }
        if (state.voted.size == state.players.size) count()
    }
    private fun count() { val t = votes.values.groupingBy { it }.eachCount(); votes.clear()
        poke { s -> s.copy(phase = Phase.RESULTS, tally = t, players = s.players.map { p -> p.copy(score = p.score + s.films.flatMap { it.parts }.filter { it.playerId == p.id }.sumOf { t[it.id] ?: 0 }) }) } }
    override fun setRules(rules: Rules) { if (isHost) poke { it.copy(rules = rules) } }
    fun cast(films: Int = 1) = play(SceneBook.scenes[state.round % SceneBook.scenes.size].clip, films)
    fun play(clip: Clip, films: Int = 1) = poke { s -> var id = s.round * 100; var next = 0; val n = s.players.size
        fun film(i: Int) = Film(i, clip.id, clip.roles.indices.map { r -> Part(id++, i, r, if (next < n) s.players[next++].id else -1) })
        s.copy(phase = Phase.CASTING, round = s.round + 1, films = List(films) { film(it) }, voted = emptyList(), tally = emptyMap())
    }
    override fun advance() { calls += "advance"; when (state.phase) { Phase.LOBBY -> cast(); Phase.RESULTS -> if (state.round >= state.rules.rounds) poke { it.copy(phase = Phase.FINAL) } else cast(); else -> poke { it.copy(phase = Phase.LOBBY, round = 0, films = emptyList()) } } }
    override fun assign(partId: Int, playerId: Int) { calls += "assign $partId $playerId" }
    override fun startRecording() = poke { s -> s.copy(phase = Phase.RECORDING, openParts = s.films.flatMap { it.parts }.filter { it.playerId >= 0 }.map { it.id }) }
    override fun showFilm(index: Int) = poke { it.copy(filmOnScreen = index, playCount = it.playCount + 1) }
    override fun openVoting() = poke { it.copy(phase = Phase.VOTING) }
    override fun skipWaiting() { calls += "skip"; if (state.phase == Phase.RECORDING) state.openParts.forEach { done(it) } else count() }
    override fun performance(partId: Int) = voices[partId]
    override fun clip(id: String) = SceneBook.scenes.firstOrNull { it.clip.id == id }?.clip ?: com.flapjaw.game.editor.ClipStore.get(RuntimeEnvironment.getApplication(), id)
    override var tossed = 0 to 0; override var onToss: ((Toss) -> Unit)? = null
    override fun toss(t: Toss): Boolean { calls += "toss ${t.by} ${t.rose}"; tossed = if (t.rose) tossed.first + 1 to tossed.second else tossed.first to tossed.second + 1; return true }
    override fun leave() { left = true }
}
