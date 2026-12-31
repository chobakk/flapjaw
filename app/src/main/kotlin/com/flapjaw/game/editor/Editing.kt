package com.flapjaw.game.editor

import com.flapjaw.game.T
import com.flapjaw.game.model.Cue
import com.flapjaw.game.model.Role
import com.flapjaw.game.ui.C
import kotlin.math.abs

/** Edits are in the draft on the disk after this long, so that not even a crash takes them away. */
const val KEEP_MS = 600L

/** The draft being edited, with undo. */
class Editing(start: Draft) {
    var now = start; private set
    private val past = ArrayList<Draft>()
    private var lastKey: String? = null
    val canUndo get() = past.isNotEmpty()
    /** After every change, to keep it. */
    var onChange = {}

    /** Changes with the same [key] in a row (one drag, typing in one field) undo as one step. */
    fun set(d: Draft, key: String? = null) {
        if (d == now) return
        if (key == null || key != lastKey) { past += now; if (past.size > 100) past.removeAt(0) }
        lastKey = key; now = d; onChange()
    }
    /** The drag or typing is over. */
    fun settle() { lastKey = null }
    fun undo() { if (past.isNotEmpty()) now = past.removeAt(past.size - 1); lastKey = null; onChange() }
}

/** Points at one cue. */
data class Pick(val role: Int, val cue: Int)

fun Draft.cue(p: Pick?): Cue? = p?.let { roles.getOrNull(it.role)?.cues?.getOrNull(it.cue) }
fun Draft.withRole(i: Int, change: (Role) -> Role) = copy(roles = roles.mapIndexed { k, r -> if (k == i) change(r) else r })
private fun Draft.withCues(i: Int, cues: List<Cue>) = withRole(i) { it.copy(cues = cues.sortedBy { c -> c.startMs }) }

/** Stretches of a role's track with nothing on them. */
private fun Draft.gaps(role: Int, except: Int = -1): List<IntRange> {
    var from = 0; val out = ArrayList<IntRange>()
    roles[role].cues.forEachIndexed { i, c -> if (i != except) { if (c.startMs > from) out += from..c.startMs; from = c.endMs } }
    if (from < lengthMs) out += from..lengthMs
    return out
}

/** How long a new cue is at first. */
const val NEW_CUE_MS = 1500

/** New cue at [atMs], or a little before where not enough is left, as at the end of the film; null when that spot is taken or the track is full. */
fun Draft.addCue(role: Int, atMs: Int): Pair<Draft, Pick>? {
    if (roles[role].cues.size >= MAX_CUES) return null
    val g = gaps(role).firstOrNull { atMs in it && it.last - it.first >= MIN_CUE_MS } ?: return null
    val s = minOf(atMs, maxOf(g.first, g.last - if (g.last == lengthMs) NEW_CUE_MS else MIN_CUE_MS)); val c = Cue(s, minOf(s + NEW_CUE_MS, g.last))
    val d = withCues(role, roles[role].cues + c)
    return d to Pick(role, d.roles[role].cues.indexOf(c))
}

/** [role] speaks from [fromMs] to [toMs]: what they have there already becomes one line with it. Null when the track is full. */
fun Draft.markCue(role: Int, fromMs: Int, toMs: Int, hint: String = ""): Pair<Draft, Pick>? {
    val a = fromMs.coerceIn(0, lengthMs - MIN_CUE_MS); val b = toMs.coerceIn(a + MIN_CUE_MS, lengthMs)
    val (met, rest) = roles[role].cues.partition { it.startMs <= b && it.endMs >= a }; if (rest.size >= MAX_CUES) return null
    val c = Cue(minOf(a, met.minOfOrNull { it.startMs } ?: a), maxOf(b, met.maxOfOrNull { it.endMs } ?: b), (met.map { it.hint } + hint).firstOrNull { it.isNotEmpty() } ?: "")
    val d = withCues(role, rest + c)
    return d to Pick(role, d.roles[role].cues.indexOf(c))
}
/** The same words at the same time, but from [to]. */
fun Draft.giveCue(p: Pick, to: Int): Pair<Draft, Pick>? = cue(p)?.let { deleteCue(p).markCue(to, it.startMs, it.endMs, it.hint) }
/** One more person, who speaks first at [atMs]. */
fun Draft.addPerson(atMs: Int): Pair<Draft, Pick>? { if (roles.size >= MAX_ROLES) return null
    val r = Role(Voices.free(roles.map { it.name }), T("own.blurb"), C.PLAYERS.first { c -> roles.none { it.color == c } }, emptyList())
    return copy(roles = roles + r).markCue(roles.size, minOf(atMs, lengthMs - NEW_CUE_MS), atMs + NEW_CUE_MS) }

/** Puts a cue as near to [startMs] as fits on [toRole]'s track, hopping over the ones in the way. */
fun Draft.moveCue(p: Pick, startMs: Int, toRole: Int = p.role): Pair<Draft, Pick> {
    val c = cue(p) ?: return this to p
    val len = c.endMs - c.startMs
    if (toRole != p.role && roles[toRole].cues.size >= MAX_CUES) return this to p
    val s = gaps(toRole, if (toRole == p.role) p.cue else -1).filter { it.last - it.first >= len }.map { startMs.coerceIn(it.first, it.last - len) }.minByOrNull { abs(it - startMs) } ?: return this to p
    val moved = c.copy(startMs = s, endMs = s + len)
    val off = withCues(p.role, roles[p.role].cues - c); val d = off.withCues(toRole, off.roles[toRole].cues + moved)
    return d to Pick(toRole, d.roles[toRole].cues.indexOf(moved))
}

fun Draft.resizeCue(p: Pick, startMs: Int? = null, endMs: Int? = null): Draft {
    val c = cue(p) ?: return this; val all = roles[p.role].cues
    val lo = all.getOrNull(p.cue - 1)?.endMs ?: 0; val hi = all.getOrNull(p.cue + 1)?.startMs ?: lengthMs
    val n = c.copy(startMs = startMs?.coerceIn(lo, c.endMs - MIN_CUE_MS) ?: c.startMs, endMs = endMs?.coerceIn(c.startMs + MIN_CUE_MS, hi) ?: c.endMs)
    return withCues(p.role, all.toMutableList().also { it[p.cue] = n })
}
fun Draft.hintCue(p: Pick, hint: String) = cue(p)?.let { c -> withCues(p.role, roles[p.role].cues.map { if (it == c) it.copy(hint = hint) else it }) } ?: this
fun Draft.deleteCue(p: Pick) = cue(p)?.let { withCues(p.role, roles[p.role].cues - it) } ?: this
