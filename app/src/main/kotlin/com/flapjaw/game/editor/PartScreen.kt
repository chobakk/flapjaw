package com.flapjaw.game.editor

import android.content.Context
import android.net.Uri
import android.os.SystemClock
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.Button
import android.widget.FrameLayout
import android.widget.TextView
import com.flapjaw.game.MainActivity
import com.flapjaw.game.Prefs
import com.flapjaw.game.T
import com.flapjaw.game.audio.msToSamples
import com.flapjaw.game.model.Cue
import com.flapjaw.game.model.MAX_CLIP_MS
import com.flapjaw.game.model.Role
import com.flapjaw.game.ui.*
import java.io.File
import java.io.IOException
import kotlin.concurrent.thread

const val MIN_PART_MS = 3000
/** The strip shows this much at a time; longer videos get a slider to move along. */
private const val WINDOW_MS = 270_000

/** Keeps a part inside the video and between the shortest and longest clip; the handle being moved ([moved]: 0 start, 1 end, 2 both) wins. */
fun fitPart(start: Int, end: Int, moved: Int, was: Pair<Int, Int>, total: Int): Pair<Int, Int> = when (moved) {
    0 -> { val s = start.coerceIn(0, maxOf(0, was.second - MIN_PART_MS)); s to minOf(was.second, s + MAX_CLIP_MS) }
    1 -> { val e = end.coerceIn(minOf(total, was.first + MIN_PART_MS), total); maxOf(was.first, e - MAX_CLIP_MS) to e }
    else -> { val len = was.second - was.first; val s = start.coerceIn(0, maxOf(0, total - len)); s to s + len }
}

/** Choose by hand which part of a video becomes the clip; [use] gets its start and end. */
class PartScreen(act: MainActivity, private val uri: Uri, private val info: VideoInfo, private val use: (Int, Int) -> Unit) : Layered(act) {
    override val color = C.TEAL
    private var part = 0 to minOf(info.durationMs, 45_000)
    private var from = 0
    @Volatile private var pane: MoviePane? = null
    @Volatile private var strip: PartStrip? = null
    @Volatile private var playing = false
    private var refreshTimes = {}
    private var play: Button? = null
    private var length: TextView? = null
    /** Goes up when the strip moves along the video, so readers of the old stretch stop. */
    @Volatile private var look = 0

    override fun page(): View {
        val p = MoviePane(act, 1f) { it.setDataSource(act, uri) }; pane = p; p.frame = shape(info.ratio)
        val s = PartStrip(act); strip = s
        s.contentDescription = T("editor.part_strip"); s.onChange = { a, b, m -> move(if (m == 0) s.near(a) else a, if (m == 1) s.near(b) else b, m) }
        val (row1, show1) = stepper(T("editor.start"), T("editor.start_less"), T("editor.start_more"), { clockText(part.first, true) }) { move(part.first + it, part.second, 0) }
        val (row2, show2) = stepper(T("editor.end"), T("editor.end_less"), T("editor.end_more"), { clockText(part.second, true) }) { move(part.first, part.second + it, 1) }
        val len = text("", 17, bold = true); length = len
        refreshTimes = { show1(); show2(); len.text = T("editor.length", clockText(part.second - part.first, true)) }
        val b = icon(Glyph.PLAY, T("editor.play")) { if (playing) halt() else run() }; play = b
        val page = column(bar(T("editor.choose_part")), FrameLayout(act).apply { minimumHeight = act.dp(200); addView(p, FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT, Gravity.CENTER)) }.fill(), row(b, len.stretch(), gap = 12), s, gap = 10); p.framed()
        if (info.durationMs > WINDOW_MS) page.addView(row(text(T("editor.along"), 15, bold = true), Slider(act, from.toFloat() / (info.durationMs - WINDOW_MS), T("editor.along")) { slide(it) }.stretch(), gap = 8))
        for (v in listOf(row1, row2, button(T("editor.use_part"), C.INK) { halt(); use(part.first, part.second) })) page.addView(v, android.widget.LinearLayout.LayoutParams(-1, -2).apply { topMargin = act.dp(8) })
        known?.let { s.cuts = it }; window(); refreshTimes(); p.show(part.first, false)
        return scroll(page) // only moves on small screens
    }

    private fun move(a: Int, b: Int, moved: Int) {
        halt(); part = fitPart(a, b, moved, part, info.durationMs)
        strip?.apply { start = part.first; end = part.second; invalidate() }
        refreshTimes(); pane?.show(if (moved == 1) part.second else part.first, false)
    }
    private fun slide(f: Float) {
        halt(); from = ((info.durationMs - WINDOW_MS) * f).toInt()
        // Bring the part along, so it is always in view
        part = fitPart(part.first.coerceIn(from, maxOf(from, from + WINDOW_MS - (part.second - part.first))), 0, 2, part, info.durationMs)
        window(); refreshTimes(); pane?.show(part.first, false)
    }

    /** Pictures and loudness for the stretch on the strip, filled in as they are read. */
    private fun window() {
        val s = strip ?: return; val a = from; val len = minOf(info.durationMs - a, WINDOW_MS); val n = ++look
        s.from = a; s.to = a + len; s.start = part.first; s.end = part.second; s.peaks = null; s.pics.fill(null); s.invalidate(); read = false
        fun still() { if (n != look) throw Cancelled() }
        thread(name = "strip") {
            Thread.sleep(250); if (n != look) return@thread // the slider is still moving
            try {
                MediaKit.frames(act, uri, s.pics.indices.map { a + (len.toLong() * (2 * it + 1) / (2 * s.pics.size)).toInt() }, 120, false) { i, b -> still(); s.post { if (n == look) { s.pics[i] = b; s.invalidate(); if (i == 0) pane?.behind(b) } } }
                if (info.hasSound) MediaKit.sound(act, uri, a, len, { rate -> SoundTrack(rate, len, false).also { t -> s.post { if (n == look) s.peaks = t.peaks } } }) { still(); s.postInvalidate() }
            } catch (e: Cancelled) {
            } catch (e: Throwable) { android.util.Log.w("flapjaw", "strip", e) } // the strip works without; big frames can run out of memory
            act.runOnUiThread { if (n == look) { read = true; cuts() } }
        }
    }

    /** Marks on the strip where the picture changes; the handles stick to them. Can take a while, and the strip works without. Never while something else needs a decoder: old phones have only one or two. */
    private fun cuts() {
        if (known != null || searching || !read || playing || pane == null) return; searching = true
        thread(name = "cuts", priority = Thread.NORM_PRIORITY - 1) {
            var c: IntArray? = null
            try { c = Scout.cuts(act, uri, info) { if (!read || playing || pane == null) throw Cancelled() } } catch (e: Cancelled) {} catch (e: Throwable) { android.util.Log.w("flapjaw", "cuts", e); c = IntArray(0) }
            act.runOnUiThread { searching = false; known = c; if (c == null) cuts() else strip?.let { it.cuts = c; it.invalidate() } }
        }
    }
    private var known: IntArray? = null; private var searching = false
    /** The strip has its pictures and sound. */
    @Volatile private var read = false

    private fun run() {
        val p = pane ?: return; val b = play ?: return; playing = true; b.foreground = Glyph(Glyph.PAUSE, C.INK, act.dp(1).toFloat()); b.contentDescription = T("editor.pause")
        val t0 = SystemClock.uptimeMillis()
        p.postOnAnimation(object : Runnable { override fun run() {
            if (!playing) return
            val t = part.first + (SystemClock.uptimeMillis() - t0).toInt()
            if (t >= part.second) { halt(); return }
            p.show(t, true); strip?.apply { head = t; invalidate() }; p.postOnAnimation(this)
        } })
    }
    private fun halt() {
        if (!playing) return; playing = false
        play?.apply { foreground = Glyph(Glyph.PLAY, C.INK, act.dp(1).toFloat()); contentDescription = T("editor.play") }
        strip?.apply { head = -1; invalidate() }; pane?.show(part.first, false); cuts()
    }

    override fun onHide() { halt(); look++; pane?.release(); pane = null }
    override fun paused() = halt()
}

class NoRoom : IOException()

/**
 * Turns a part of a video into an unfinished clip with suggested lines. Every step leaves a file in a folder of its own, so
 * that it goes on from there when Android ended the game in the middle and it is asked for the same part again.
 */
object Importer {
    /** Where the steps begin: picture, sound, people, voices. From how long they take for 40 s on a phone. */
    private val AT = floatArrayOf(0f, 0.08f, 0.1f, 0.32f)

    fun run(ctx: Context, uri: Uri, info: VideoInfo, startMs: Int, endMs: Int, step: (String, Float) -> Unit): String {
        val len = endMs - startMs; val root = ClipStore.root(ctx); val job = "$uri $startMs $endMs"
        val had = root.listFiles().orEmpty().firstOrNull { f -> !File(f, "clip.json").exists() && runCatching { File(f, "job").readText() }.getOrNull() == job }
        val id = had?.name?.removePrefix(".new-") ?: newClipId(); val tmp = File(root, ".new-$id"); if (had != null && had != tmp) had.renameTo(tmp) // ended after the last step here
        fun file(name: String) = File(tmp, name)
        fun say(k: Int): (Float) -> Unit = { step(T(STEPS[k]), AT[k] + it.coerceIn(0f, 1f) * ((AT.getOrNull(k + 1) ?: 1f) - AT[k])) }
        try {
            // Three files of sound at once while the voices are taken out
            if (!file("cut").exists() && root.usableSpace < MAX_VIDEO_BYTES + msToSamples(len) * 6L) throw NoRoom()
            tmp.mkdirs(); file("job").writeText(job); val clip = file("video.mp4")
            // Ended again and again: probably for want of memory, so do without the big networks, and in the end without this film
            val tries = 1 + (runCatching { file("tries").readText().toInt() }.getOrNull() ?: 0); if (tries > 6) throw OutOfMemoryError(); file("tries").writeText("$tries"); val big = tries < 4
            if (file("draft.json").exists()) { if (!tmp.renameTo(File(root, id))) throw IOException("rename"); return id }
            if (!file("cut").exists()) {
                val at = MediaKit.picture(ctx, uri, info, startMs, endMs, clip, say(0)); if (!ClipStore.canShow(clip)) throw IOException("unreadable result")
                file("cut.part").writeText("$at"); file("cut.part").renameTo(file("cut"))
            }
            val offset = file("cut").readText().toInt()
            if (!file("mix.pcm").exists()) {
                val raw = MediaKit.sound(ctx, uri, startMs, len, { SoundTrack(it, len, true) }, say(1)); raw?.mono() // without sound it is silence
                Pcm.write(file("mix.part"), if (raw == null) ShortArray(msToSamples(len)) else Pcm.toAppRate(raw.l, raw.rate, msToSamples(len))); file("mix.part").renameTo(file("mix.pcm"))
            }
            var roles = if (info.hasSound) people(ctx, tmp, len, offset, big = big, step = say(2)) else emptyList()
            // A very long line is parted where the picture changes
            val long = roles.flatMap { it.cues }.filter { it.endMs - it.startMs > 8000 }.map { it.startMs + offset..it.endMs + offset }
            val seen = if (long.isEmpty()) null else MediaKit.probe(clip)
            if (seen != null) Eye(ctx, Uri.fromFile(clip), seen).cuts(long, 10_000) { say(2)(1f) }.let { c -> if (c.isNotEmpty()) roles = people(ctx, tmp, len, offset, c.map { it - offset }, big) {} }
            val (cues, byNet) = split(ctx, tmp, len, roles.flatMap { it.cues }.map { it.startMs..it.endMs }, big, say(3))
            if (roles.isEmpty()) roles = listOf(Role(T("editor.voice_n", 1), "", C.PLAYERS[0], cues))
            var draft = Draft(roles = roles, lengthMs = len, offsetMs = offset, author = clean(Prefs(ctx).name, NAME_LEN))
            // The old way hardly gets voices out from under loud music. Then silence is better than two people talking at once
            if (!byNet && roles.none { it.cues.isEmpty() } && Pcm.drop(Pcm.read(file("mix.pcm")), Pcm.read(file("voice.pcm")), draft) < 10) draft = draft.copy(hush = true)
            file("draft.part").writeText(ClipJson.write(draft, id)); file("draft.part").renameTo(file("draft.json"))
            if (!tmp.renameTo(File(root, id))) throw IOException("rename")
            return id
        } finally { tmp.deleteRecursively() }
    }
    /** When the film in [dir] is as good as saved: what was only needed to go on with it. */
    fun forget(dir: File) { for (n in listOf("job", "tries", "cut")) File(dir, n).delete() }
    private val STEPS = listOf("editor.step_picture", "editor.step_sound", "editor.step_who", "editor.step_voices")

    /** One role per person heard. Empty when that fails, also for lack of memory: the import goes on without. */
    fun people(ctx: Context, dir: File, len: Int, offsetMs: Int = 0, cuts: List<Int> = emptyList(), big: Boolean = true, step: (Float) -> Unit): List<Role> =
        try { Voices.roles(Voices.heard(ctx, dir, offsetMs, big, step), 0, len, cuts) } catch (e: Cancelled) { throw e } catch (e: Throwable) { android.util.Log.w("flapjaw", "telling voices apart", e); emptyList() }

    /** Writes voice.pcm and returns where somebody seems to talk, and whether the network took the voices out. [talk] is what is known about that, if anything. */
    private fun split(ctx: Context, dir: File, len: Int, talk: List<IntRange>, big: Boolean, step: (Float) -> Unit): Pair<List<Cue>, Boolean> {
        val mix = Pcm.read(File(dir, "mix.pcm")); val part = File(dir, "voice.part")
        val net = try { if (big) Nets(ctx).use { Unmix.voice(mix, it, part, step) } else null } catch (e: Cancelled) { throw e } catch (e: Throwable) { android.util.Log.w("flapjaw", "taking out the voices", e); null }; val voice = net ?: VoiceSplit.voice(mix, talk.ifEmpty { null }, step)
        Pcm.write(File(dir, "voice.pcm"), voice); part.delete()
        return (if (talk.isNotEmpty()) emptyList() else tidy(SpeechFinder.find(voice, mix).map { Cue(it.first, it.last) }, len)) to (net != null)
    }
}
