package com.flapjaw.game.play

import com.flapjaw.game.mini.MiniRules
import com.flapjaw.game.model.*
import com.flapjaw.game.scenes.SceneBook
import com.flapjaw.game.ui.C
import kotlin.random.Random

const val NOTE_COUNT = 40
const val MAX_NAME = 16
const val MAX_CHAT = 200
private const val CHAT_KEPT = 50
private const val MAX_MOVE = 4_000
private const val MAX_MINI = 60_000

/** The part and, for a supporting role in VERSUS, the same role in the rival film: one recording serves both. */
fun RoomState.twins(partId: Int): List<Part> {
    val film = films.firstOrNull { f -> f.parts.any { it.id == partId } } ?: return emptyList()
    val part = film.parts.first { it.id == partId }
    return if (film.duelRole < 0 || part.role == film.duelRole) listOf(part) else films.flatMap { it.parts }.filter { it.role == part.role }
}

/** Part ids this player may vote for; empty when they sit this vote out. */
fun RoomState.votesFor(playerId: Int): List<Int> {
    val duel = films.any { it.duelRole >= 0 }
    val stars = films.flatMap { f -> f.parts.filter { it.done && (!duel || it.role == f.duelRole) } }
    fun plays(id: Int) = stars.any { it.playerId == id }
    if (duel && plays(playerId) && players.any { (it.connected || it.id in voted) && !plays(it.id) }) return emptyList()
    return stars.filter { it.playerId != playerId }.map { it.id }
}

/** Whether somebody has a choice to make; when two people dubbed one film each could only vote for the other. */
fun RoomState.contest() = players.any { votesFor(it.id).size > 1 }

/**
 * The rules of the game. Lives on the host and owns the truth: each call swaps [state] for the next snapshot or,
 * when it is not allowed, leaves it alone. [by] is the phone that asks; a phone can only act for its own players.
 */
class Engine(
    private val host: String,
    code: String,
    private val clips: () -> List<Clip>,
    private val rnd: Random = Random.Default,
    private val miniRules: (String, Int, String, List<Player>, Long) -> String = MiniRules::apply,
    /** The films acted in 3D, the best the game has to show. */
    private val star: (Clip) -> Boolean = SceneBook::acted,
) {
    @Volatile var state = RoomState(code = code, hostDevice = host); private set

    private var nextPlayer = 1
    private var nextPart = 1
    private val used = HashMap<String, Int>()
    private val duels = HashMap<Int, Int>()
    private val met = HashMap<Set<Int>, Int>()
    private val helped = HashMap<Int, Int>()
    private val votes = LinkedHashMap<Int, Int>()
    private val notes = ArrayList<Int>()
    private var firstCue = emptyMap<Int, Int>()

    private fun own(by: String, id: Int) = state.player(id)?.takeIf { it.device == by }

    // ---- people ----

    /** wanted: an id the phone picked itself, so it knows it before the host answers. 0: pick one here. Returns -1 when refused. */
    fun add(by: String, name: String, wanted: Int = 0): Int {
        val s = state
        if (s.players.count { it.device.isNotEmpty() } >= MAX_PLAYERS || wanted < 0 || s.player(wanted) != null) return -1
        val clean = clean(name, MAX_NAME); if (clean.isEmpty()) return -1
        val id = if (wanted > 0) wanted else { while (s.player(nextPlayer) != null) nextPlayer++; nextPlayer++ }
        val color = C.PLAYERS.firstOrNull { c -> s.players.none { it.color == c } } ?: C.PLAYERS[s.players.size % C.PLAYERS.size]
        state = s.copy(players = s.players + Player(id, clean, color, by))
        return id
    }

    fun rename(by: String, id: Int, name: String) {
        own(by, id) ?: return
        val clean = clean(name, MAX_NAME); if (clean.isEmpty()) return
        state = state.copy(players = state.players.map { if (it.id == id) it.copy(name = clean) else it })
    }

    fun remove(by: String, id: Int) { if (by == host || own(by, id) != null) { drop(id); settle() } }

    /** Someone left for good. What they recorded or won stays until the next casting, with no phone behind it. */
    private fun drop(id: Int) {
        val s = state; val p = s.player(id) ?: return
        val parts = s.films.flatMap { it.parts }.filter { it.playerId == id }
        val keep = s.phase != Phase.LOBBY && (p.score > 0 || parts.any { it.done })
        state = s.copy(players = if (keep) s.players.map { if (it.id == id) it.copy(device = "", connected = false) else it } else s.players - p)
        mumble(parts.filter { !it.done }.map { it.id })
    }

    fun phoneLeft(device: String) { state.players.filter { it.device == device }.forEach { drop(it.id) }; settle() }

    fun phoneConnected(device: String, on: Boolean) {
        state = state.copy(players = state.players.map { if (it.device == device) it.copy(connected = on) else it })
        settle()
    }

    fun chat(by: String, playerId: Int, text: String) {
        val p = own(by, playerId) ?: return
        val clean = clean(text, MAX_CHAT); if (clean.isEmpty()) return
        state = state.copy(chat = (state.chat + ChatLine(p.id, p.name, clean)).takeLast(CHAT_KEPT))
    }

    fun mini(by: String, playerId: Int, move: String) {
        own(by, playerId) ?: return
        if (move.length > MAX_MOVE) return
        // The move is a stranger's text; a crash in there must not take the room down.
        val next = runCatching { miniRules(state.mini, playerId, move, state.players, rnd.nextLong()) }.getOrNull() ?: return
        if (next.length <= MAX_MINI) state = state.copy(mini = next)
    }

    // ---- rounds (host) ----

    fun setRules(r: Rules) {
        if (state.phase == Phase.LOBBY) state = state.copy(rules = r.copy(rounds = r.rounds.coerceIn(1, 20), clipIds = r.clipIds.distinct().take(200)))
    }

    fun advance() {
        val s = state
        when (s.phase) {
            Phase.LOBBY -> { duels.clear(); met.clear(); helped.clear(); cast(1, s.players.map { it.copy(score = 0) }) }
            Phase.RESULTS -> if (s.round < s.rules.rounds) cast(s.round + 1, s.players) else state = s.copy(phase = Phase.FINAL)
            Phase.FINAL -> state = s.copy(phase = Phase.LOBBY, round = 0, films = emptyList(), voted = emptyList(), tally = emptyMap(),
                players = s.players.filter { it.device.isNotEmpty() }.map { it.copy(score = 0) })
            else -> {}
        }
    }

    private fun cast(round: Int, everyone: List<Player>) {
        val players = everyone.filter { it.device.isNotEmpty() }
        val ids = players.filter { it.connected }.map { it.id }
        val all = clips().filter { it.roles.isNotEmpty() }
        val byId = all.associateBy { it.id }
        val pool = state.rules.clipIds.mapNotNull { byId[it] }.ifEmpty { all }
        if (ids.isEmpty() || pool.isEmpty()) return
        val films = if (state.rules.mode == GameMode.VERSUS && ids.size > 1) versus(ids, pool) else party(ids, pool)
        films.map { it.clipId }.distinct().forEach { used[it] = (used[it] ?: 0) + 1 }
        firstCue = films.flatMap { f -> f.parts.map { p -> p.id to (byId.getValue(f.clipId).roles[p.role].cues.minOfOrNull { it.startMs } ?: Int.MAX_VALUE) } }.toMap()
        votes.clear()
        state = state.copy(phase = Phase.CASTING, round = round, players = players, films = films, openParts = emptyList(),
            filmOnScreen = 0, playCount = 0, voted = emptyList(), tally = emptyMap())
    }

    private fun part(film: Int, role: Int, player: Int, note: String = if (player >= 0) note() else "") = Part(nextPart++, film, role, player, note)

    private fun party(ids: List<Int>, pool: List<Clip>): List<Film> {
        val chosen = split(ids.size, pool)
        val voiced = chosen.map { it.roles.indices.toMutableSet() }
        repeat(chosen.sumOf { it.roles.size } - ids.size) {
            val f = voiced.indices.maxByOrNull { voiced[it].size }!!
            voiced[f].remove(voiced[f].minByOrNull { talk(chosen[f].roles[it]) }!!)
        }
        val left = ids.shuffled(rnd).toMutableList()
        // An acted film's puppets have the colours of the players' puppets: whoever is on the screen should speak for himself
        val same = chosen.map { c -> if (star(c)) c.roles.map { r -> left.firstOrNull { state.player(it)?.color == r.color } } else emptyList() }
            .mapIndexed { i, l -> l.mapIndexed { r, p -> p?.takeIf { r in voiced[i] && left.remove(it) } } }
        return chosen.mapIndexed { i, c -> Film(i, c.id, c.roles.indices.map { r -> part(i, r, same[i].getOrNull(r) ?: if (r in voiced[i]) left.removeAt(0) else -1) }) }
    }

    /**
     * Cheapest set of clips with a role for each of n people (a knapsack). From worst to least bad: the same clip twice in
     * one round, a role nobody plays, a clip seen in an earlier round. Clips the host picked all get their turn first, in order.
     */
    private fun split(n: Int, pool: List<Clip>): List<Clip> {
        class Way(val cost: Int, val clips: List<Int>)
        val picked = state.rules.clipIds.isNotEmpty()
        val top = n + pool.maxOf { it.roles.size } - 1; val debut = debut(pool)
        val best = arrayOfNulls<Way>(top + 1); best[0] = Way(0, emptyList())
        pool.forEachIndexed { i, c ->
            val size = c.roles.size
            val once = 1 + seen(c, pool) * (if (picked) 100_000 else 100) + (if (picked) i else rnd.nextInt(3)) + (if (debut && !star(c)) 30_000 else 0)
            repeat((n + size - 1) / size) { copy ->
                val cost = once + copy * 1_000_000
                for (s in top downTo size) best[s - size]?.let { w -> if (w.cost + cost < (best[s]?.cost ?: Int.MAX_VALUE)) best[s] = Way(w.cost + cost, w.clips + i) }
            }
        }
        val way = (n..top).filter { best[it] != null }.minByOrNull { best[it]!!.cost + (it - n) * 10_000 }!!
        return best[way]!!.clips.let { if (picked) it.sorted() else it.shuffled(rnd) }.map { pool[it] }
    }

    /** The first film anybody sees here is one of the acted ones, even when a role in it stays without a player. */
    private fun debut(pool: List<Clip>) = state.rules.clipIds.isEmpty() && pool.any(star) && pool.none { star(it) && it.id in used }

    /** How many more times this clip was shown than the freshest one; capped so costs can't overflow. */
    private fun seen(c: Clip, pool: List<Clip>) = ((used[c.id] ?: 0) - pool.minOf { used[it.id] ?: 0 }).coerceAtMost(9)

    private fun versus(ids: List<Int>, pool: List<Clip>): List<Film> {
        val mixed = ids.shuffled(rnd)
        val pair = mixed.flatMapIndexed { i, a -> mixed.drop(i + 1).map { listOf(a, it) } }
            .minByOrNull { (a, b) -> ((duels[a] ?: 0) + (duels[b] ?: 0)) * 100 + (met[setOf(a, b)] ?: 0) }!!
        pair.forEach { duels[it] = (duels[it] ?: 0) + 1 }
        met[pair.toSet()] = (met[pair.toSet()] ?: 0) + 1

        val picked = state.rules.clipIds.isNotEmpty(); val debut = debut(pool)
        val clip = (if (picked) pool else pool.shuffled(rnd)).minByOrNull { seen(it, pool) * 100 + (if (picked) 0 else kotlin.math.abs(it.roles.size + 1 - ids.size)) + if (debut && !star(it)) 50 else 0 }!!
        val byTalk = clip.roles.indices.sortedByDescending { talk(clip.roles[it]) }
        val duelRole = byTalk.filter { talk(clip.roles[it]) * 2 >= talk(clip.roles[byTalk[0]]) }.random(rnd)
        val helpers = (mixed - pair.toSet()).sortedBy { helped[it] ?: 0 }.take(clip.roles.size - 1).shuffled(rnd)
        helpers.forEach { helped[it] = (helped[it] ?: 0) + 1 }
        val support = (byTalk - duelRole).zip(helpers).toMap()
        val say = clip.roles.indices.map { if (it == duelRole || it in support) note() else "" }
        return pair.mapIndexed { f, rival -> Film(f, clip.id, clip.roles.indices.map { r -> part(f, r, if (r == duelRole) rival else support[r] ?: -1, say[r]) }, duelRole) }
    }

    private fun talk(r: Role) = r.cues.sumOf { it.endMs - it.startMs }

    private fun note(): String {
        if (!state.rules.secretNotes) return ""
        if (notes.isEmpty()) notes += (0 until NOTE_COUNT).shuffled(rnd)
        return "note.${notes.removeAt(notes.size - 1)}"
    }

    fun assign(partId: Int, playerId: Int) {
        val s = state
        if (s.phase != Phase.CASTING || s.rules.casting != Casting.HOST || s.player(playerId)?.device.isNullOrEmpty()) return
        val to = s.twins(partId).ifEmpty { return }
        val from = s.films.flatMap { it.parts }.firstOrNull { it.playerId == playerId }?.let { s.twins(it.id) }.orEmpty()
        val out = to[0].playerId
        if (out == playerId) return
        val note = to[0].note.ifEmpty { from.firstOrNull()?.note ?: note() }
        edit { p -> when {
            to.any { it.id == p.id } -> p.copy(playerId = playerId, note = note)
            from.any { it.id == p.id } -> p.copy(playerId = out, note = if (out < 0) "" else p.note)
            else -> p
        } }
    }

    fun startRecording() { if (state.phase == Phase.CASTING) { state = state.copy(phase = Phase.RECORDING); settle() } }

    /** Marks a part as handed in. False when the room does not want it (any more). Any own part counts, open or not, so a take that was cut off by a lost connection still gets in. */
    fun submit(by: String, partId: Int, timing: Int = -1): Boolean {
        val p = state.part(partId) ?: return false
        if (state.phase != Phase.RECORDING || p.done || own(by, p.playerId) == null) return false
        val ids = state.twins(partId).map { it.id }
        edit { if (it.id in ids) it.copy(done = true, timing = if (state.rules.timing) timing.coerceIn(-1, 100) else -1) else it }
        settle()
        return true
    }

    /** The take can't be used (broken file): the app mumbles instead, so nobody waits for it. */
    fun giveUp(by: String, partId: Int) {
        val p = state.part(partId) ?: return
        if (state.phase == Phase.RECORDING && !p.done && own(by, p.playerId) != null) { mumble(listOf(partId)); settle() }
    }

    fun showFilm(index: Int) {
        if (state.phase == Phase.PREMIERE && index in state.films.indices) state = state.copy(filmOnScreen = index, playCount = state.playCount + 1)
    }

    fun openVoting() {
        if (state.phase != Phase.PREMIERE) return
        if (!state.contest()) { state = state.copy(phase = Phase.RESULTS, voted = emptyList()); return }
        state = state.copy(phase = Phase.VOTING, voted = emptyList())
        settle()
    }

    fun vote(by: String, playerId: Int, partId: Int) {
        val s = state
        if (s.phase != Phase.VOTING || own(by, playerId) == null || playerId in s.voted || partId !in s.votesFor(playerId)) return
        votes[playerId] = partId
        state = s.copy(voted = s.voted + playerId)
        settle()
    }

    /** First press gives up on people whose phone is gone; if everybody is here, on whoever is still open. */
    fun skipWaiting() {
        when (state.phase) {
            Phase.RECORDING -> {
                val waiting = waiting()
                mumble(waiting.filter { state.player(it.playerId)?.connected != true }.map { it.id }.ifEmpty { state.openParts })
                settle()
            }
            Phase.VOTING -> count()
            else -> {}
        }
    }

    // ---- keeping things moving ----

    private fun edit(f: (Part) -> Part) { state = state.copy(films = state.films.map { it.copy(parts = it.parts.map(f)) }) }

    private fun mumble(partIds: List<Int>) {
        val ids = partIds.flatMap { state.twins(it) }.map { it.id }.toSet()
        if (ids.isNotEmpty()) edit { if (it.id in ids) it.copy(playerId = -1, note = "") else it }
    }

    /** Parts still to record, one entry per recording, in the order they are spoken. */
    private fun waiting() = state.films.flatMap { it.parts }.filter { it.playerId >= 0 && !it.done && state.twins(it.id)[0].id == it.id }
        .sortedWith(compareBy({ it.film }, { firstCue[it.id] }))

    /** Moves on by itself once nothing is left to wait for. */
    private fun settle() {
        if (state.phase == Phase.RECORDING) {
            val wait = waiting()
            state = if (wait.isEmpty()) state.copy(phase = Phase.PREMIERE, openParts = emptyList(), filmOnScreen = 0, playCount = 0)
            else state.copy(openParts = if (state.rules.recordMode == RecordMode.TOGETHER) wait.map { it.id } else {
                val here = wait.filter { state.player(it.playerId)?.connected == true }
                // Whoever is recording now keeps the turn even if someone earlier comes back.
                listOf((here.firstOrNull { it.id in state.openParts } ?: here.firstOrNull() ?: wait[0]).id)
            })
        }
        if (state.phase == Phase.VOTING && state.players.none { it.connected && it.id !in state.voted && state.votesFor(it.id).isNotEmpty() }) count()
    }

    private fun count() {
        val s = state
        val tally = votes.values.groupingBy { it }.eachCount()
        val points = tally.entries.groupBy({ s.part(it.key)!!.playerId }, { it.value })
        state = s.copy(phase = Phase.RESULTS, tally = tally, players = s.players.map { it.copy(score = it.score + (points[it.id]?.sum() ?: 0)) })
    }
}

/** One line of plain text, cut to size without splitting a surrogate pair. */
internal fun clean(s: String, max: Int): String {
    val t = s.take(max * 4).map { if (it.isISOControl() || it == '\u2028' || it == '\u2029') ' ' else it }.joinToString("").trim()
    return if (t.length <= max) t else t.substring(0, if (t[max - 1].isHighSurrogate()) max - 1 else max).trim()
}
