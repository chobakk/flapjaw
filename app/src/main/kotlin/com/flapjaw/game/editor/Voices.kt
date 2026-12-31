package com.flapjaw.game.editor

import android.content.Context
import android.util.Log
import com.flapjaw.game.T
import com.flapjaw.game.audio.RATE
import com.flapjaw.game.audio.msToSamples
import com.flapjaw.game.model.Cue
import com.flapjaw.game.model.Role
import com.flapjaw.game.ui.C
import java.io.File
import java.io.IOException
import kotlin.math.*

/** Suggests the voices of a clip and their lines from its sound. Everything happens on this phone. */
object Voices {
    /**
     * What the networks make of the clip: from last time when there is something, else worked out from mix.pcm and video.mp4,
     * where the clip begins [offsetMs] in. Slow then. A film from an older version gets listened to anew.
     * Not [big]: with the small network alone, for want of memory; two sets of the big ones at once are too much for many phones.
     */
    fun heard(ctx: Context, dir: File, offsetMs: Int = ClipStore.offsetMs(ctx, dir), big: Boolean = Making.now == null, step: (Float) -> Unit): Talk {
        val f = File(dir, "voices.bin"); var old: Talk? = null
        if (f.exists()) try { Cast.read(f)?.let { return it }; old = Heard.read(f) } catch (e: Exception) { Log.w("flapjaw", "voices.bin", e) }
        step(0f)
        val x = toNetRate(Pcm.read(File(dir, "mix.pcm"))); val small = VoiceNet(ctx.assets.open("voices/model.bin")); val half = File(dir, "ears.bin"); val clip = File(dir, "video.mp4")
        val h = try { if (!big) null else Nets(ctx).use { nets -> Cast.of(small, nets, x, MediaKit.probe(clip)?.let { Frames(clip, it, offsetMs, x.size / (NET_RATE / FPS)) }, half, step) } }
            catch (e: Cancelled) { throw e } catch (e: Throwable) { Log.w("flapjaw", "the big networks", e); null } ?: old?.let { return it } ?: Speakers.listen(small, x, step)
        val part = File(dir, "voices.part"); h.write(part); if (!part.renameTo(f)) throw IOException("rename"); half.delete()
        return h
    }

    /** One role per person heard, in the order they first speak. Empty when nobody talks. [people] 0 means find out how many; long lines are parted at [cuts]. */
    fun roles(h: Talk, people: Int, lengthMs: Int, cuts: List<Int> = emptyList()): List<Role> { val (who, n) = h.sort(people); return roles(h, who, n, lengthMs, cuts) }
    /** The same when it is known whose each piece is. */
    fun roles(h: Talk, who: IntArray, n: Int, lengthMs: Int, cuts: List<Int>): List<Role> {
        val found = h.turns(who, n).mapIndexed { k, t -> Speakers.lines(t, lengthMs, cuts) to pitch(h, who, k) }.filter { it.first.isNotEmpty() }.sortedBy { it.first[0].startMs }
        // High and low only help when there is a difference
        val pitches = found.map { if (it.second == 0f) 0 else if (it.second < 150) -1 else if (it.second > 180) 1 else 0 }
        val names = ArrayList<String>()
        for (p in pitches) names += free(names, if (p == 0 || pitches.all { it == p }) "" else if (p > 0) T("editor.high_voice") else T("editor.low_voice"))
        return found.mapIndexed { i, (cues, _) -> Role(names[i], "", C.PLAYERS[i], cues) }
    }
    private fun pitch(h: Talk, who: IntArray, k: Int): Float {
        val p = who.indices.filter { who[it] == k && h.pitch[it] > 0 }.map { h.pitch[it] }.sorted()
        return if (p.size < 2) 0f else p[p.size / 2]
    }
    /** [name], or it with a number when taken; without a name the first free "Voice n". */
    fun free(taken: List<String>, name: String = ""): String =
        if (name.isEmpty()) (1..99).map { T("editor.voice_n", it) }.first { it !in taken }
        else (listOf(name) + (2..99).map { "${name.take(NAME_LEN - 3)} $it" }).first { it !in taken }

    /** A third of the samples, with everything above 7.5 kHz taken out first. */
    fun toNetRate(x: ShortArray): FloatArray {
        val half = 36; val cut = 7500.0 / RATE
        val taps = FloatArray(2 * half + 1) { val d = it - half; ((if (d == 0) 2 * cut else sin(2 * PI * cut * d) / (PI * d)) * (0.5 + 0.5 * cos(PI * d / (half + 1))) / 32768).toFloat() }
        return FloatArray(x.size / (RATE / NET_RATE)) { o -> val m = o * (RATE / NET_RATE); var s = 0f; for (k in taps.indices) { val i = m + k - half; if (i >= 0 && i < x.size) s += x[i] * taps[k] }; s }
    }

    /** The longest lines of a role one after another, to hear who it is; about five seconds. */
    fun sample(mix: ShortArray, cues: List<Cue>): ShortArray {
        val pick = cues.sortedByDescending { it.endMs - it.startMs }.take(3).sortedBy { it.startMs }.map { it.startMs to min(it.endMs, it.startMs + 5000 / min(3, cues.size)) }
        val out = ShortArray(pick.sumOf { msToSamples(it.second - it.first) }); var at = 0; val soft = RATE / 50
        for ((a, b) in pick) {
            val from = msToSamples(a); val n = msToSamples(b) - from
            for (i in 0 until n) if (from + i < mix.size) out[min(at + i, out.size - 1)] = (mix[from + i] * min(1f, min(i, n - i) / soft.toFloat())).toInt().toShort()
            at += n
        }
        return out
    }
}

// ---- changes to a draft ----
/** These people under the names they had before: whoever has most of an old one's lines is that one. The others get a name and a colour nobody has. */
fun List<Role>.namedLike(old: List<Role>): List<Role> {
    fun both(a: Role, b: Role) = a.cues.sumOf { p -> b.cues.sumOf { q -> max(0, min(p.endMs, q.endMs) - max(p.startMs, q.startMs)) } }
    val was = HashMap<Int, Role>()
    for ((i, o) in indices.flatMap { i -> old.map { i to it } }.sortedByDescending { (i, o) -> both(this[i], o) }) if (i !in was && o !in was.values && both(this[i], o) > 0) was[i] = o
    val names = was.values.map { it.name }.toMutableList(); val colors = C.PLAYERS.filter { c -> was.values.none { it.color == c } }.iterator()
    return mapIndexed { i, r -> was[i]?.let { r.copy(name = it.name, blurb = it.blurb, color = it.color) } ?: r.copy(name = if (r.name in names) Voices.free(names) else r.name, color = colors.next()).also { names += it.name } }
}
/** All lines of [from] go to [to]; where the two overlap they become one line. */
fun Draft.mergeRoles(from: Int, to: Int): Draft {
    val all = ArrayList<Cue>()
    for (c in (roles[from].cues + roles[to].cues).sortedBy { it.startMs }) {
        val l = all.lastOrNull(); if (l != null && c.startMs < l.endMs) all[all.size - 1] = l.copy(endMs = max(l.endMs, c.endMs), hint = l.hint.ifEmpty { c.hint }) else all += c
    }
    return withRole(to) { it.copy(cues = tidy(all, lengthMs)) }.let { d -> d.copy(roles = d.roles.filterIndexed { i, _ -> i != from }) }
}
/** The role keeps the first share of the lines; a new voice gets the second. */
fun Draft.splitRole(i: Int, parts: List<List<Cue>>, color: Int): Draft =
    withRole(i) { it.copy(cues = parts[0]) }.let { d -> d.copy(roles = d.roles + Role(Voices.free(roles.map { it.name }), "", color, parts[1])) }
