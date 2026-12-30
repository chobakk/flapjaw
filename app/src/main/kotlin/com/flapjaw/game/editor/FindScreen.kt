package com.flapjaw.game.editor

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.net.Uri
import android.os.Bundle
import android.os.PowerManager
import android.os.SystemClock
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.flapjaw.game.MainActivity
import com.flapjaw.game.T
import com.flapjaw.game.audio.Sfx
import com.flapjaw.game.model.Clip
import com.flapjaw.game.model.Cue
import com.flapjaw.game.stage.*
import com.flapjaw.game.ui.*
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import kotlin.concurrent.thread

/** A page that comes back after Android closed the game in the background. */
interface Kept { fun keep(b: Bundle) }

/** The player's own video: finds its best scenes, shows them, and turns the chosen one into a film. */
class FindScreen(act: MainActivity, private val picked: Uri) : Layered(act), Kept {
    override val color get() = if (step == Step.TROUBLE) C.PINK else if (step == Step.SCENES) C.TEAL else C.LILAC
    /** The mascot is sorry when it didn't work, and there is nothing else to do for the phone. */
    override val show get() = if (step == Step.TROUBLE) Show(Place.CINEMA, color, listOf(Doll(C.TOMATO, 1, Mood.SULK))) else super.show
    private enum class Step { LOOK, SCENES, MAKE, TROUBLE }
    private var step = Step.LOOK
    /** What can be read again and again: [picked] itself or a copy of it. */
    @Volatile private var uri: Uri? = null
    @Volatile private var info: VideoInfo? = null
    private var scenes = emptyList<Scene>()
    private var half = false
    @Volatile private var stills = emptyArray<Bitmap?>()
    /** A few pictures to look at while waiting. */
    private var early = emptyList<Bitmap>()
    private var why: Throwable? = null
    private val made = HashMap<IntRange, PeopleScreen>()
    private var latest: PeopleScreen? = null

    override fun keep(b: Bundle) { b.putString("video", picked.toString()); if (step == Step.MAKE) b.putStringArray("had", ClipStore.videos(act).map { it.id }.toTypedArray()) }
    /** Also back from choosing a part by hand, which ended the search. */
    override fun onShow() = if (Making.now != null) attend() else if (step == Step.MAKE) toScenes() else if (step == Step.LOOK && !busy) look() else Unit

    // ---- work ----
    /** Goes up with every job, so an older one stops. */
    @Volatile private var turn = 0
    /** The game was in the background during this job: Android may have taken the decoders away. */
    @Volatile private var away = false
    private var busy = false
    private var list: Todo? = null
    /** Bytes of a video that has to be fetched first, else 0. That is one more step in front. */
    @Volatile private var fetched = 0L

    private fun <R : Any> start(s: Step, work: ((Int, Float) -> Unit) -> R, fail: (Throwable) -> Unit, done: (R) -> Unit) {
        val me = ++turn; step = s; away = false; busy = true; refresh()
        thread(name = "own video", priority = Thread.NORM_PRIORITY - 1) {
            var r: R? = null; var bad: Throwable? = null; var last = 0L; var now = -1
            // Goes on when somebody switches the screen off
            val awake = act.getSystemService(PowerManager::class.java).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "ververoo:video").apply { acquire(15 * 60_000L) }
            try { r = work { k, f ->
                if (me != turn) throw Cancelled()
                val t = SystemClock.uptimeMillis(); if (k != now || t - last > 50) { now = k; last = t; act.runOnUiThread { if (me == turn) show(k, f) } }
            } } catch (e: Throwable) { bad = e; if (e !is Cancelled) android.util.Log.w("flapjaw", "own video", e) // also out of memory
            } finally { if (awake.isHeld) awake.release() }
            act.runOnUiThread { if (me == turn) { busy = false; val got = r; when { got != null -> done(got); away -> start(s, work, fail, done); else -> fail(bad!!) } } }
        }
    }
    private fun show(k: Int, f: Float) {
        list?.show(k + if (step == Step.LOOK && fetched > 0) 1 else 0, f)
        note?.let { val s = if (k == FETCH) T("own.fetched", fetched shr 20) else patience(); if (it.text.toString() != s) it.text = s }
    }
    private fun stop() { turn++; busy = false }
    /** The scenes were found the last time already. */
    @Volatile private var known = false

    private fun look(again: Boolean = false) { if (info == null) fetched = 0; start(Step.LOOK, { say ->
        say(0, 0f); known = false; val old = if (again) null else OwnVideo.last(act)?.takeIf { it.picked == picked }
        if (old != null && old.uri != picked) { uri = old.uri; info = old.info }
        if (info == null) {
            val (u, i) = OwnVideo.open(act, picked) { n -> if (n > 0) { val first = fetched == 0L; fetched = n; if (first) act.runOnUiThread { if (step == Step.LOOK) refresh() } }; say(if (n > 0) FETCH else 0, 0f) }
            uri = u; if (i.durationMs < MIN_PART_MS) throw TooShort()
            info = i
        }
        val u = uri!!; val i = info!!; act.runOnUiThread { choices() }
        if (old != null && old.info.durationMs == i.durationMs) { known = true; return@start old }
        if (early.isEmpty()) photos(u, List(5) { (i.durationMs.toLong() * (2 * it + 1) / 10).toInt() }, false) { _, b -> say(0, 0f); act.runOnUiThread { early = early + b; if (early.size == 1) turnPage() } }
        val l = OwnVideo.scenes(act, u, i, say).filter { it.toMs - it.fromMs >= MIN_PART_MS }.take(6)
        if (Scout.half && away && !Scout.hurry) throw IOException("the decoders were taken away")
        Look(picked, u, i, l.ifEmpty { OwnVideo.plain(i.durationMs) }, Scout.half)
        // There is always something to choose from, whatever went wrong while looking for the best
    }, { e -> val i = info; if (i == null) trouble(e) else offer(Look(picked, uri!!, i, OwnVideo.plain(i.durationMs), true)) }) { offer(it, !again && !known) } }

    /** [first]: this video has just been searched for the first time. When it is one scene from end to end, there is nothing to ask. */
    private fun offer(l: Look, first: Boolean = false) {
        scenes = l.scenes; half = l.half; val pics = arrayOfNulls<Bitmap>(scenes.size); stills = pics; step = Step.SCENES
        val all = l.scenes.singleOrNull()?.takeIf { first && !l.half && it.fromMs == 0 && it.toMs == l.info.durationMs }
        if (all != null) make(0..all.toMs, null) else { refresh(); Sfx.play(Sfx.Kind.POP) }
        thread(name = "stills") { OwnVideo.remember(act, l); try { photos(l.uri, l.scenes.map { it.stillMs }, true) { k, b -> if (stills !== pics) throw Cancelled(); act.runOnUiThread { pics[k] = b; frames.getOrNull(k)?.setImageBitmap(b) } } } catch (e: Cancelled) {} }
    }
    /** To the scenes, or to looking for them when that was left for choosing by hand. */
    private fun toScenes() { if (scenes.isEmpty()) look() else { step = Step.SCENES; refresh() } }

    /** The page works without them, and pictures of a large video can run out of memory. */
    private fun photos(u: Uri, at: List<Int>, exact: Boolean, each: (Int, Bitmap) -> Unit) =
        try { MediaKit.frames(act, u, at, 480, exact, each) } catch (e: Cancelled) { throw e } catch (e: Throwable) { android.util.Log.w("flapjaw", "stills", e); Unit }

    private fun make(part: IntRange, still: Bitmap?) {
        closeSheet(); val u = uri ?: return; val i = info ?: return
        // Once made it is there; edits in between gave it a new id
        made[part]?.takeIf { ClipStore.get(act, it.id) != null }?.let { step = if (scenes.isEmpty()) Step.LOOK else Step.SCENES; return act.go(it) }
        shown = still ?: early.firstOrNull()
        if (Making.now == null) Making.begin(act, Making.Job(picked, u, i, part, OwnVideo.fileName(act, picked)))
        // Android 13 and later ask before a game may say that the film is ready
        if (android.os.Build.VERSION.SDK_INT >= 33) act.ask("android.permission.POST_NOTIFICATIONS") {}
        attend()
    }
    /** Shows the film being made, whoever began it. */
    private fun attend() {
        turn++; busy = false; step = Step.MAKE; Making.watcher = watcher; refresh(); Making.now?.let(watcher::far)
    }
    /** The film being made is from another video; this one has its turn after that. */
    private val second get() = Making.now?.let { it.picked != picked } == true
    private val watcher = object : Making.Watcher {
        override val here get() = act.front
        override fun far(j: Making.Job) { val k = (0..3).last { j.far >= OwnVideo.STEPS[it] }; show(k, (j.far - OwnVideo.STEPS[k]) / (OwnVideo.STEPS[k + 1] - OwnVideo.STEPS[k])) }
        override fun made(j: Making.Job, c: Clip) {
            step = if (scenes.isEmpty()) Step.LOOK else Step.SCENES; val p = PeopleScreen(act, c.id) { act.back(); byHand() }; if (j.picked == picked) made[j.part] = p; latest = p; act.go(p); Sfx.play(Sfx.Kind.FANFARE)
        }
        override fun failed(j: Making.Job, e: Throwable) = trouble(e)
    }
    private fun byHand() { val u = uri ?: return; val i = info ?: return; closeSheet(); if (step == Step.LOOK) stop(); act.go(PartScreen(act, u, i) { a, b -> step = Step.MAKE; act.back(); make(a..b, null) }) }
    private fun trouble(e: Throwable) { why = e; failed = step; step = Step.TROUBLE; refresh() }
    private var failed = Step.LOOK

    // ---- pages ----
    private var frames = emptyList<ImageView>()
    private var window: ImageView? = null
    private var shown: Bitmap? = null
    private var note: TextView? = null
    /** What a player who doesn't want to wait can do, from when it can be done. */
    private var hand: View? = null; private var enough: View? = null; private var since = 0L
    private fun choices() { if (info != null) { hand?.visibility = View.VISIBLE; if (since == 0L) since = SystemClock.uptimeMillis(); if (SystemClock.uptimeMillis() - since >= PATIENCE) enough?.visibility = View.VISIBLE else enough?.let { v -> v.postDelayed({ if (enough === v) choices() }, PATIENCE) } } }

    override fun page(): View { frames = emptyList(); window = null; list = null; note = null; hand = null; enough = null
        return when (step) { Step.LOOK, Step.MAKE -> working(); Step.SCENES -> choose(); Step.TROUBLE -> sorry() } }

    private fun patience() = if (step == Step.MAKE) MakingService.left(Making.now) + " " + T(if (second) "own.first" else "own.wait2") else T("own.wait")

    private fun working(): View {
        val making = step == Step.MAKE
        val todo = Todo(this, (if (making) listOf("own.make_cut", "own.make_who", "own.make_hush", "own.make_save") else listOfNotNull(if (fetched > 0) "own.step_fetch" else null, "own.step_look", "own.step_cuts", "own.step_people")).map { T(it) }); list = todo
        val pic = still(if (making) shown else early.firstOrNull()); window = pic
        // Somebody to keep you company in front of the screen
        val screen = FrameLayout(act).apply { addView(pic, FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT)); if (!tall) addView(PuppetView(act, C.TOMATO, 1, chatter = true, spot = true), FrameLayout.LayoutParams(act.dp(92), act.dp(92), Gravity.BOTTOM or Gravity.END)) }
        if (!making) turnPage()
        // Large text on a small phone: what is being done matters more than the picture
        val room = act.resources.configuration.run { screenHeightDp / fontScale > 420 }
        val wait = text(patience(), 16, bold = true); note = wait; val cancel = button(T("app.cancel"), sp = 20) { if (making && !second) { Making.stop(act); toScenes() } else if (scenes.isNotEmpty()) act.onBackPressed() else act.back() }
        val ways = if (making) null else {
            val now = button(T("own.enough"), C.MUSTARD, 18) {}; now.setOnClickListener { Scout.hurry = true; now.isEnabled = false; now.text = T("own.enough_wait") }
            hand = button(T("own.part"), sp = 18) { byHand() }.apply { visibility = View.GONE }; enough = now.apply { visibility = View.GONE }; choices(); column(now, hand!!, pad = 0, gap = 8)
        }
        return page(bar(T(if (making) "own.making" else "own.looking")), column(*listOfNotNull(if (room) screen else null, todo.view, wait, if (tall && room) PuppetView(act, C.TOMATO, 1, chatter = true, spot = true).size(168, 168).apply { (layoutParams as LinearLayout.LayoutParams).gravity = Gravity.CENTER } else null, if (room) null else ways).toTypedArray(), pad = 0, gap = 14), if (ways == null || !room) cancel else column(ways, cancel, pad = 0, gap = 8))
    }
    /** The next of the early pictures every second and a half. */
    private fun turnPage() { val w = window ?: return; if (step != Step.LOOK || early.isEmpty()) return
        w.setImageBitmap(early[(SystemClock.uptimeMillis() / 1500 % early.size).toInt()]); w.postDelayed({ if (window === w && w.isAttachedToWindow) turnPage() }, 1500) }

    private fun choose(): View {
        val pics = ArrayList<ImageView>()
        val cards = scenes.mapIndexed { i, s ->
            val facts = listOfNotNull(length(s.toMs - s.fromMs), if (s.talk.isEmpty()) null else people(s.people)).joinToString(" · ")
            val pic = still(stills.getOrNull(i)).also { pics += it }
            val top = FrameLayout(act).apply { addView(pic, FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT)); addView(playSign(), FrameLayout.LayoutParams(act.dp(64), act.dp(64), Gravity.CENTER))
                val whole = s.fromMs == 0 && s.toMs == info?.durationMs
                if (whole || i == 0 && scenes.size > 1 && s.score > 0) addView(tag(T(if (whole) "own.whole" else "own.best"), C.MUSTARD), FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT, Gravity.TOP or Gravity.START).apply { val m = act.dp(8); setMargins(m, m, m, m) })
                contentDescription = listOfNotNull(T("own.watch", i + 1), if (whole) T("own.whole") else null, facts).joinToString(", "); isFocusable = true; setOnClickListener { watch(i) } }
            panel(*listOfNotNull(top, text(facts, 17, bold = true), if (s.talk.isEmpty()) null else TalkStrip(act, s.talk, s.toMs - s.fromMs),
                button(T("own.play_scene"), if (i == 0) C.INK else C.MUSTARD, 22, icon = Glyph.SPARK) { make(s.fromMs..s.toMs, stills.getOrNull(i)) }).toTypedArray(), gap = 10)
        }
        frames = pics
        return page(bar(T("own.scenes")), column(text(T("own.scenes_note"), 17, bold = true), *cards.toTypedArray(), button(T("own.part"), sp = 19) { byHand() },
            *(if (half) arrayOf<View>(text(T("own.half"), 16, bold = true), button(T("own.look_again"), sp = 19) { look(again = true) }) else emptyArray()), pad = 0, gap = 16))
    }
    private fun playSign() = View(act).apply { background = Ticket(C.WHITE, act.dp(1).toFloat()); foreground = Glyph(Glyph.PLAY, C.INK, act.dp(1).toFloat()) }

    /** One scene with its own sound, over and over. */
    private fun watch(i: Int) {
        val s = scenes[i]; val u = uri ?: return; val v = info ?: return; val len = s.toMs - s.fromMs
        val pane = MoviePane(act, 1f) { it.setDataSource(act, u) }.apply { frame = shape(v.ratio); stills.getOrNull(i)?.let(::behind); framed() }
        val strip = if (s.talk.isEmpty()) null else TalkStrip(act, s.talk, len)
        sheet(panel(*listOfNotNull(if (v.ratio >= 1f) pane else pane.size(h = minOf(420, act.resources.configuration.screenHeightDp / 2)), strip,
            button(T("own.play_scene"), C.INK, 24, icon = Glyph.SPARK) { make(s.fromMs..s.toMs, stills.getOrNull(i)) }, button(T("own.back"), sp = 18) { closeSheet() }).toTypedArray(), gap = 12))
        // The clock starts when the first picture is there; until then the photo
        val cover = ImageView(act).apply { scaleType = ImageView.ScaleType.FIT_CENTER; setImageBitmap(stills.getOrNull(i)); importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO }; pane.addView(cover); var t0 = 0L
        pane.postOnAnimation(object : Runnable { override fun run() {
            if (!pane.isAttachedToWindow) return
            if (t0 == 0L) { pane.show(s.fromMs, false); if (pane.settled) { t0 = SystemClock.uptimeMillis(); pane.removeView(cover) } else { pane.postOnAnimation(this); return } }
            val t = ((SystemClock.uptimeMillis() - t0) % len).toInt(); pane.show(s.fromMs + t, true); strip?.head = t; pane.postOnAnimation(this)
        } })
    }

    private fun sorry(): View {
        val e = why; val making = failed == Step.MAKE
        val s = when (e) { is NoRoom -> "editor.no_room"; is TooBig -> "editor.too_big"; is OutOfMemoryError -> "editor.no_memory"; is TooShort -> "editor.too_short"; is SecurityException, is FileNotFoundException -> "own.gone"; is NotFetched -> "own.not_fetched"; is NoDecoder -> "own.no_decoder"
            else -> if (making) "editor.import_failed" else "editor.not_video" }
        val other = { pickVideo { act.replace(FindScreen(act, it)) } }
        return page(bar(T("own.trouble")), column(onStage { PuppetView(act, C.TOMATO, 1) }.size(if (act.world.view == null) 170 else MATCH_PARENT, if (tall) 280 else 170).apply { (layoutParams as LinearLayout.LayoutParams).gravity = Gravity.CENTER }, panel(text(T(s), 20, bold = true)), pad = 0, gap = 16),
            column(*(if (making) arrayOf(button(T("own.back"), C.INK, 24) { toScenes() }, button(T("own.another"), sp = 20) { other() })
                else arrayOf(button(T("own.another"), C.INK, 24) { other() }, button(T("own.again"), sp = 20) { look() })), pad = 0, gap = 8))
    }

    override fun backPressed(): Boolean {
        if (super.backPressed()) return true
        if (step == Step.MAKE) { act.back(); act.top?.toast(T("own.goes_on")); return true }
        if (step == Step.TROUBLE && failed == Step.MAKE || step == Step.LOOK && scenes.isNotEmpty()) { stop(); toScenes(); return true }
        // Cancel says what it does; Back can slip out, and the search would be lost
        if (step == Step.LOOK) { confirm(T("own.stop_ask"), T("own.stop_yes")) { act.back() }; return true }
        return false
    }
    override fun paused() { away = true; Making.now?.away = true; closeSheet() }
    override fun onHide() { if (Making.watcher === watcher) Making.watcher = null; closeSheet() }
    override fun closed() {
        super.closed(); stop(); stills = emptyArray(); uri?.let { if (it != picked && OwnVideo.last(act)?.uri != it && Making.now?.uri != it) File(it.path!!).delete() } // only our copy, see MediaKit.local
        if (act.isDestroyed) return // one of the films may be the page to come back to
        // Whoever leaves for now finds the film again; the ones it took the place of were never played nor changed
        latest?.id?.takeIf { ClipStore.isTry(act, it) && ClipStore.get(act, it) != null }?.let { ClipStore.setTry(act, it, false); toast(T("own.kept")) }
        made.values.map { it.id }.filter { ClipStore.isTry(act, it) }.let { l -> if (l.isNotEmpty()) thread(name = "tries") { l.forEach { ClipStore.delete(act.applicationContext, it) } } }
    }

    private companion object {
        /** The step before the others, see [fetched]. */
        const val FETCH = -1
        /** How long to wait before offering to stop with what there is. */
        const val PATIENCE = 30_000L
    }
}

fun Screen.people(n: Int) = if (n == 0) T("own.quiet") else if (n == 1) T("own.people_1") else T("own.people_n", n)
/** "0:42" alone could be a time of day. */
fun Screen.length(ms: Int) = if (ms < 60_000) T("own.seconds", (ms + 500) / 1000) else T("own.minutes", clockText(ms))

/** A picture from a film in a brass frame, on ink: all of it in 16:9, or its middle filling 4:3 as a [portrait]. */
fun Screen.still(b: Bitmap?, portrait: Boolean = false): ImageView = object : ImageView(act) { override fun onMeasure(w: Int, h: Int) = MeasureSpec.getSize(w).let { setMeasuredDimension(it, if (portrait) it * 3 / 4 else it * 9 / 16) }
    override fun setImageBitmap(b: Bitmap?) { super.setImageBitmap(b); if (b != null && !portrait) background = Blur(b) } }.apply {
    setBackgroundColor(C.INK); cropToPadding = true; scaleType = if (portrait) ImageView.ScaleType.CENTER_CROP else ImageView.ScaleType.FIT_CENTER; setImageBitmap(b); importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO; framed()
}

/** Steps of a job: done, going on, still to come. */
class Todo(s: Screen, labels: List<String>) {
    private val marks = labels.map { Mark(s.act) }; private val far = FloatArray(labels.size); private var now = -1
    private val texts = labels.map { s.text(it, 19, bold = true) }
    val view: View = with(s) { panel(*labels.indices.map { row(marks[it].size(38, 38), texts[it].stretch(), gap = 12) }.toTypedArray(), gap = 10) }
    init { show(0, 0f) }
    fun show(k: Int, f: Float) {
        if (k !in far.indices) return
        far[k] = maxOf(far[k], f)
        if (k != now) { now = k; texts.forEachIndexed { i, t -> t.accessibilityLiveRegion = if (i == k) View.ACCESSIBILITY_LIVE_REGION_POLITE else View.ACCESSIBILITY_LIVE_REGION_NONE; t.alpha = if (i <= k) 1f else 0.6f } }
        marks.forEachIndexed { i, m -> m.set(if (i < k) 1f else far[i], i == k) }
    }
}

/** A round that fills like a clock and ends in a tick. */
class Mark(ctx: Context) : View(ctx) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeJoin = Paint.Join.ROUND; strokeCap = Paint.Cap.ROUND }; private val u = ctx.dp(1).toFloat(); private var far = 0f; private var on = false
    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }
    fun set(far: Float, on: Boolean) { if (this.far != far || this.on != on) { this.far = far; this.on = on; invalidate() } }
    override fun onDraw(c: Canvas) {
        val x = width / 2f; val y = height / 2f; val r = minOf(x, y) - 3 * u; val done = far >= 1f && !on
        p.style = Paint.Style.FILL; p.color = if (done) C.LIME else C.PAPER; c.drawCircle(x + 1.5f * u, y + 1.5f * u, r, p)
        if (on) { p.color = C.TOMATO; c.drawArc(RectF(x - r, y - r, x + r, y + r), -90f, 360 * far.coerceIn(0.04f, 1f), true, p) }
        p.style = Paint.Style.STROKE; p.color = BRASS[2]; p.strokeWidth = 2.5f * u; c.drawCircle(x, y, r, p)
        if (done) { p.color = C.INK; p.strokeWidth = 4 * u; c.drawPath(Path().apply { moveTo(x - 7 * u, y); lineTo(x - 2 * u, y + 6 * u); lineTo(x + 8 * u, y - 6 * u) }, p) }
    }
}

/** Who talks when, one row for each person. */
class TalkStrip(ctx: Context, private val talk: List<List<Cue>>, private val length: Int, private val colors: List<Int> = C.PLAYERS.toList()) : Strip(ctx) {
    var head = -1; set(v) { field = v; invalidate() }
    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }
    override fun onMeasure(w: Int, h: Int) = setMeasuredDimension(MeasureSpec.getSize(w), ((if (talk.size == 1) 22 else 8 + 13 * talk.size) * u).toInt())
    override fun onDraw(c: Canvas) {
        val l = 2 * u; val r = width - 2 * u; val b = height - 2 * u; val h = (b - l - 4 * u) / talk.size; fun x(ms: Int) = l + (r - l) * ms.coerceIn(0, length) / length
        fill.color = C.VELVET; c.drawRect(l, l, r, b, fill)
        talk.forEachIndexed { i, cues -> val y = l + 2 * u + i * h; fill.color = colors[i % colors.size]; for (q in cues) c.drawRect(x(q.startMs), y + u, maxOf(x(q.endMs), x(q.startMs) + 2 * u), y + h - u, fill) }
        c.drawRect(l, l, r, b, ink)
        if (head >= 0) { fill.color = C.PAPER; c.drawRect(x(head) - 1.5f * u, l, x(head) + 1.5f * u, b, fill) }
    }
}
