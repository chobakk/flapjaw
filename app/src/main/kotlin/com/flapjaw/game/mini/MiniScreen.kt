package com.flapjaw.game.mini

import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.text.SpannableString
import android.text.TextUtils
import android.text.style.ImageSpan
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import com.flapjaw.game.Edition
import com.flapjaw.game.MainActivity
import com.flapjaw.game.T
import com.flapjaw.game.play.Session
import com.flapjaw.game.play.localPlayers
import com.flapjaw.game.ui.C
import com.flapjaw.game.ui.Glyph
import com.flapjaw.game.ui.Screen
import com.flapjaw.game.ui.Ticket
import com.flapjaw.game.ui.dp
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

/** The tables, opened from the waiting room. Reads session.state.mini, sends session.mini(). */
class MiniScreen(act: MainActivity, private val session: Session) : Screen(act) {
    private companion object {
        const val WAIT_MS = 15_000L
        const val SPIN_MS = 3400L
        const val ROLL_MS = 900L
        val FILL = mapOf("cards" to C.TEAL, "wheel" to C.LILAC, "dice" to C.MUSTARD, "feed" to C.SKY, "pairs" to C.PINK)
    }

    private val art = Art(act)
    private val u = art.u
    private val ui = Handler(Looper.getMainLooper())
    private val openedIn = session.state.phase
    private var now = MiniState.parse(session.state.mini)
    private var game: String? = null
    private var help = false
    /** Who bets when several people share this phone. */
    private var picked = -1
    private var chip = 5

    /** The last change worth animating on a table, and how things stood before it. */
    private class Shift(val at: Long, val from: MiniState)
    private val shifts = HashMap<String, Shift>()
    private val touched = MiniState.GAMES.associateWithTo(HashMap()) { time() }
    private var roundAt = time()
    private var openedAt = 0L
    private val tapped = HashSet<Int>()

    private val changed = { sync() }
    private val again = Runnable { refresh() }
    private val missed = Runnable { for (id in table("feed").awaited) if (id in local) feed(id, -2) }

    override val color: Int get() {
        val g = game ?: return C.TEAL
        val turn = table(g).turn
        return if (local.size > 1 && turn in local) paintOf(turn) else FILL.getValue(g)
    }
    private val local get() = session.localPlayers.map { it.id }
    private fun time() = SystemClock.uptimeMillis()
    private fun table(g: String) = now.tables.getValue(g)
    private fun name(id: Int) = session.state.player(id)?.name ?: T("mini.someone")
    private fun names(ids: Collection<Int>) = ids.take(3).joinToString(", ") { name(it) } + if (ids.size > 3) " +${ids.size - 3}" else ""
    private fun paintOf(id: Int) = session.state.player(id)?.color ?: C.WHITE
    private fun send(id: Int, move: String) = session.mini(id, move)
    private fun signed(n: Int) = if (n > 0) "+$n" else if (n < 0) "−${-n}" else T("mini.even")

    override fun onShow() { session.listen(changed); sync() }
    override fun onHide() { session.unlisten(changed); ui.removeCallbacksAndMessages(null) }
    override fun backPressed(): Boolean {
        if (help) help = false else if (game != null) game = null else return false
        refresh(); return true
    }

    private fun sync() {
        // The real game moved on: hand over to whatever is underneath
        if (session.state.phase != openedIn) { ui.post { if (visible) act.back() }; return }
        val old = now
        now = MiniState.parse(session.state.mini)
        for (g in MiniState.GAMES) {
            val a = old.tables.getValue(g); val b = table(g)
            if (a.n == b.n) continue
            touched[g] = time()
            if (looks(a) != looks(b)) shifts[g] = Shift(time(), old)
            if (g == "feed" && a.house != b.house) { roundAt = time(); openedAt = 0; tapped.clear(); ui.removeCallbacks(missed) }
        }
        // Not before the wheel has stopped
        val calm = MiniState.GAMES.maxOf { lasts(it) - age(it) }.coerceAtLeast(0)
        for (id in local) if ((now.refills[id] ?: 0) > (old.refills[id] ?: 0)) { val s = T("mini.refill", name(id)); ui.postDelayed({ toast(s) }, calm) }
        refresh()
    }
    private fun looks(t: Table) = "${t.house}${t.up}${t.seats.map { "${it.id}${it.v}${it.k}" }}"

    /** How long the picture on a table keeps moving after its last change. */
    private fun lasts(g: String): Long {
        val f = shifts[g]?.from?.tables?.getValue(g) ?: return 0; val t = table(g)
        return when (g) {
            "wheel" -> if (t.house != f.house && t.house.isNotEmpty()) SPIN_MS else 0
            "cards" -> dealt(f, t).size.let { if (it == 0) 0 else it * step(it) + 250 }
            "dice" -> houseRollsAt(f, t).let { if (it >= 0) it + ROLL_MS else if (roller(f, t) != null) ROLL_MS else 0 }
            "pairs" -> if (t.up.size == 2) 1100 else 300
            else -> if (t.awaited.isEmpty() && t.seats.isNotEmpty()) 900 else 0
        }
    }
    private fun age(g: String) = shifts[g]?.let { time() - it.at } ?: 99_999L
    private fun busy(g: String) = age(g) < lasts(g)

    // ---- pages ----

    override fun content(): View {
        ui.removeCallbacks(again)
        val g = game ?: return menu()
        if (help) return scroll(column(header(g), panel(text(T("mini.$g.help"), 18)), button(T("app.back"), C.INK) { help = false; refresh() }, pad = 16))
        val t = table(g)
        val parts = arrayListOf(header(g))
        if (session.problem != null) parts += text(T(session.problem!!), 16, bold = true)
        if (local.isEmpty()) parts += title(T("mini.nobody"), 26)
        when (g) { "cards" -> cards(t, parts); "wheel" -> wheel(t, parts); "dice" -> dice(t, parts); "feed" -> feed(t, parts); else -> pairs(t, parts) }
        val wait = listOf(if (busy(g)) age(g).let { lasts(g) - it } else -1, if (t.awaited.isEmpty()) -1 else touched.getValue(g) + WAIT_MS - time()).filter { it >= 0 }.minOrNull()
        if (wait != null) ui.postDelayed(again, wait + 1)
        return scroll(column(*parts.toTypedArray(), gap = 10, pad = 16))
    }

    private fun menu(): View {
        val chips = "cards" in Edition.MINI_GAMES
        val rows = Edition.MINI_GAMES.map { g ->
            val about = column(title(T("mini.$g.name"), 26), text(T("mini.$g.about"), 16), gap = 0, pad = 0)
            val t = table(g); val who = (if (t.on) t.seats.map { it.id } else emptyList<Int>()).union(t.bets.keys)
            if (who.isNotEmpty()) about.addView(text(T("mini.playing", names(who)), 14, bold = true))
            panel(row(Board(act, 60) { c, w, h -> icon(c, g, w, h); false }.size(60, 60), about.stretch(), gap = 14)).apply {
                isClickable = true; isFocusable = true; contentDescription = "${T("mini.$g.name")}. ${T("mini.$g.about")}"
                setOnClickListener { game = g; refresh() }
            }
        }
        val top = arrayListOf(header(null)); if (chips && local.isNotEmpty()) top += tags(local, picked = -1, value = { "${now.chips(it)}" })
        return scroll(column(*top.toTypedArray(), *rows.toTypedArray(), *(if (chips) arrayOf(text(T("mini.fun"), 15)) else emptyArray()), gap = 12, pad = 16))
    }

    private fun icon(c: Canvas, g: String, w: Float, h: Float) = when (g) {
        "cards" -> { c.save(); c.rotate(-10f, w / 2, h / 2); art.card(c, 12, w * 0.33f, h / 2, h * 0.8f); c.rotate(20f, w / 2, h / 2); art.card(c, 26, w * 0.66f, h / 2, h * 0.8f); c.restore() }
        "wheel" -> art.wheel(c, w / 2, h * 0.53f, w * 0.42f, 0f, 0f)
        "dice" -> { art.die(c, 5, w * 0.35f, h * 0.36f, w * 0.44f, -14f); art.die(c, 1, w * 0.64f, h * 0.68f, w * 0.44f, 12f) }
        "feed" -> art.puppet(c, 3, w / 2, h * 0.47f, w * 0.72f, 1f)
        else -> { art.puppet(c, 5, w * 0.27f, h * 0.55f, w * 0.48f, 0f); art.puppet(c, 5, w * 0.75f, h * 0.48f, w * 0.48f, 1f) }
    }

    private fun header(g: String?): View = (bar(T(if (g == null) "mini.title" else "mini.$g.name")) as LinearLayout).apply {
        (getChildAt(1) as TextView).textSize = 28f
        if (g != null) addView(icon(Glyph.QUESTION, T("mini.help"), if (help) C.INK else C.WHITE) { help = !help; refresh() })
    }

    // ---- shared pieces ----

    private class Icon(val px: Int, val paint: (Canvas, Float) -> Unit) : Drawable() {
        init { setBounds(0, 0, px, px) }
        override fun draw(c: Canvas) { c.save(); c.translate(bounds.left.toFloat(), bounds.top.toFloat()); paint(c, px.toFloat()); c.restore() }
        override fun setAlpha(a: Int) {}
        override fun setColorFilter(f: ColorFilter?) {}
        @Deprecated("platform") override fun getOpacity() = PixelFormat.TRANSLUCENT
    }
    private val chipIcon = Icon(act.dp(16)) { c, s -> art.symbolChip(c, s / 2, s / 2, s * 0.44f) }
    private val cakeIcon = Icon(act.dp(18)) { c, s -> art.pancake(c, s / 2, s / 2, s * 0.44f) }
    private val faceIcon = Icon(act.dp(18)) { c, s -> art.puppet(c, 0, s / 2, s * 0.55f, s * 0.8f, 0f) }

    /** Name tags in the players' colours, the chosen or current one in ink. */
    private fun tags(ids: List<Int>, picked: Int, value: (Int) -> String, icon: Icon = chipIcon, on: Set<Int> = setOf(picked), onTap: ((Int) -> Unit)? = null): View {
        val cols = if (ids.size in 5..6) 3 else minOf(4, ids.size)
        val room = (act.resources.displayMetrics.widthPixels - act.dp(32 + 6 * (cols - 1))) / cols - act.dp(20)
        fun tag(id: Int): View = text("", 15, if (id in on) paintOf(id) else C.INK, bold = true).apply {
            val v = value(id); val one = ids.size == 1; val who = if (one) name(id) else TextUtils.ellipsize(name(id), paint, room.toFloat(), TextUtils.TruncateAt.END)
            text = if (v.isEmpty()) who else SpannableString("$who${if (one) "   " else "\n"}\uFFFC $v").apply { val i = indexOf('\uFFFC'); setSpan(ImageSpan(icon, ImageSpan.ALIGN_BASELINE), i, i + 1, 0) }
            maxLines = 2; ellipsize = TextUtils.TruncateAt.END; gravity = Gravity.CENTER; textAlignment = View.TEXT_ALIGNMENT_GRAVITY; minHeight = act.dp(48)
            setPadding(act.dp(8), act.dp(4), act.dp(10), act.dp(6)); background = Ticket(if (id in on) C.INK else paintOf(id), u, bite = 6f)
            contentDescription = if (v.isEmpty()) name(id) else "${name(id)}, ${if (icon === chipIcon) T("mini.chips", v) else v}"
            if (onTap != null) { isClickable = true; isFocusable = true; isSelected = id in on; setOnClickListener { onTap(id) } }
        }
        return column(*ids.chunked(cols).map { r -> row(*(r.map { tag(it) } + List(cols - r.size) { View(act) }).toTypedArray(), gap = 6, even = true) }.toTypedArray(), gap = 6, pad = 0)
    }

    /** Chips as they stood before the picture started moving, so they don't give the result away. */
    private fun chipsShown(g: String, id: Int) = (if (busy(g)) shifts[g]!!.from else now).chips(id)

    private fun better(g: String): Int = local.let { if (table(g).turn in it) table(g).turn else if (picked in it) picked else it.firstOrNull() ?: -1 }
    private fun chipTags(g: String, on: Boolean) = tags(local, better(g), { "${chipsShown(g, it)}" }, onTap = if (on || local.size < 2) null else { id -> picked = id; refresh() },
        on = if (local.size > 1) setOf(better(g)) else emptySet())

    private fun chipRow(g: String, chosen: Int, onTap: (Int) -> Unit): View = row(*MiniRules.BETS.map { v ->
        val can = !busy(g) && now.chips(better(g)) >= v && better(g) >= 0
        Board(act, 56) { c, w, h ->
            if (v == chosen) art.panel(c, 2 * u, 2 * u, w - 4 * u, h - 4 * u, C.INK)
            art.chip(c, w / 2, h / 2, h * 0.38f, v); false
        }.apply { contentDescription = T("mini.bet", v); isEnabled = can; alpha = if (can) 1f else 0.35f; isSelected = v == chosen; isFocusable = true; setOnClickListener { onTap(v) } }.size(0, 58, 1f)
    }.toTypedArray(), gap = 6, even = true)

    private fun betsLine(t: Table, parts: MutableList<View>) { if (t.bets.isNotEmpty()) parts += text(T("mini.in", t.bets.entries.joinToString(", ") { "${name(it.key)} ${it.value.sum()}" }), 15, bold = true).apply { maxLines = 2; ellipsize = TextUtils.TruncateAt.END } }

    /** Who we are waiting for, and after a while a way to go on without them. */
    private fun waiting(g: String, t: Table, parts: MutableList<View>, say: Boolean = true) {
        val who = t.awaited
        if (who.isEmpty()) return
        if (say) parts += title(T("mini.waiting", names(who)), 26)
        val gone = who.none { session.state.player(it)?.connected == true }
        val by = local.firstOrNull { it !in who } ?: return
        if (gone || time() >= touched.getValue(g) + WAIT_MS) parts += button(T("mini.move_on", names(who)), sp = 19) { send(by, "$g nudge ${t.n}") }
        else if (say && t.seats.none { it.id in local }) parts += text(T("mini.next_time"))
    }

    /** Joining and starting, for the games without a bet to place. */
    private fun lobby(g: String, t: Table, parts: MutableList<View>, played: Boolean) {
        val inNow = local.filter { it in t.bets }
        fun toggle(id: Int) = send(id, if (id in t.bets) "$g out" else "$g in")
        val starter = inNow.firstOrNull() ?: local.singleOrNull()
        val start = button(T(if (played) "mini.start_again" else "mini.start"), C.INK, enabled = starter != null && !busy(g)) { send(starter!!, "$g start") }
        if (local.size > 1) { parts += text(T("mini.tap_names")); parts += tags(local, -1, { if (g == "dice") "${chipsShown(g, it)}" else "" }, on = inNow.toSet()) { toggle(it) } }
        val others = t.bets.keys - local.toSet()
        if (others.isNotEmpty()) parts += text(T("mini.in", names(others)), 15, bold = true)
        // Alone on this phone "I'm in" only matters when friends on other phones may start
        if (local.size == 1 && session.state.players.size > 1) parts += row(button(T(if (inNow.isEmpty()) "mini.join" else "mini.leave"), enabled = !busy(g)) { toggle(local[0]) }.stretch(), start.stretch())
        else parts += start
    }

    // ---- twenty-one ----

    private fun cards(t: Table, parts: MutableList<View>) {
        if (local.isNotEmpty()) parts += chipTags("cards", t.on)
        val me = better("cards"); val seat = t.seat(t.turn); val still = busy("cards")
        parts += Board(act, if (t.seats.isEmpty()) 140 else 230) { c, w, h -> drawCards(c, w, h); busy("cards") }.fill().apply {
            contentDescription = (listOf(T("mini.cards.dealer", MiniRules.total(t.house))) + t.seats.map { "${name(it.id)}: ${MiniRules.total(it.v)}${if (t.on) "" else ", " + signed(it.won - it.stake)}" }).joinToString(". ")
        }
        if (t.on && seat != null && seat.id in local) {
            parts += title(T("mini.your_turn", name(seat.id)), 28)
            fun act(verb: String) = send(seat.id, "cards $verb ${t.n}")
            val two = arrayListOf<View>(button(T("mini.cards.stand"), enabled = !still) { act("stand") }.stretch())
            if (seat.v.size == 2 && now.chips(seat.id) >= seat.stake) two += button(T("mini.cards.double"), enabled = !still) { act("double") }.stretch()
            parts += row(*two.toTypedArray())
            parts += button(T("mini.cards.hit"), C.INK, enabled = !still) { act("hit") }
            waiting("cards", t, parts, say = false)
        } else if (t.on) waiting("cards", t, parts)
        else if (me >= 0) {
            betsLine(t, parts)
            parts += title(T("mini.cards.bet", name(me)), 26)
            parts += chipRow("cards", -1) { send(me, "cards bet $it") }
            val dealer = if (me in t.bets) me else local.firstOrNull { it in t.bets }
            parts += row(button(T("mini.take_back"), enabled = me in t.bets) { send(me, "cards back") }.stretch(), button(T("mini.cards.deal"), C.INK, enabled = dealer != null && !still) { send(dealer!!, "cards deal") }.stretch())
        }
    }

    /** Cards that came with the last change, in dealing order: seat index (-1 the dealer) to card index. */
    private fun dealt(f: Table, t: Table): List<Pair<Int, Int>> {
        if (!f.on && !t.on && f.house == t.house) return emptyList()
        val out = ArrayList<Pair<Int, Int>>()
        for (i in 0..11) for ((s, x) in t.seats.withIndex()) if (i < x.v.size && i >= (if (f.on) f.seat(x.id)?.v?.size ?: 0 else 0)) out += s to i
        for (i in (if (f.on) f.house.size else 0) until t.house.size) out += -1 to i
        return out
    }
    private fun step(cards: Int) = minOf(260L, 1500L / cards)

    private fun drawCards(c: Canvas, w: Float, h: Float) {
        val t = table("cards")
        if (t.seats.isEmpty()) {
            val ch = minOf(h * 0.42f, w * 0.36f)
            art.puppet(c, 7, w / 2, h * 0.4f, minOf(h * 0.62f, w * 0.5f), 0f)
            c.save(); c.rotate(-12f, w * 0.17f, h * 0.6f); art.card(c, 13, w * 0.17f, h * 0.6f, ch); c.restore()
            c.save(); c.rotate(12f, w * 0.83f, h * 0.6f); art.card(c, 50, w * 0.83f, h * 0.6f, ch); c.restore()
            return
        }
        val e = age("cards"); val f = shifts["cards"]?.from?.tables?.getValue("cards")
        val fresh = if (f == null) emptyList() else dealt(f, t); val step = step(maxOf(1, fresh.size)); val moving = busy("cards")
        fun arrived(s: Int, i: Int): Float { val j = fresh.indexOf(s to i); return if (j < 0) 1f else ((e - j * step) / 220f).coerceIn(0f, 1f) }
        /** A hand fanned around x; returns where its last card's corner is. */
        fun hand(s: Int, v: List<Int>, x: Float, y: Float, ch: Float, maxW: Float, hidden: Boolean) {
            val cw = ch * 0.7f; val n = v.size + if (hidden) 1 else 0
            val gap = if (n < 2) 0f else minOf(cw * 0.62f, (maxW - cw) / (n - 1)); val x0 = x - gap * (n - 1) / 2
            for ((i, k) in v.withIndex()) {
                val q = arrived(s, i); val cx = x0 + i * gap; val seen = if (i == n - 1) 1f else gap / cw
                if (s < 0 && i == 1 && f?.on == true) { // The hidden card turns over where it lies
                    c.save(); c.scale(abs(cos(q * PI)).toFloat().coerceAtLeast(0.03f), 1f, cx, y); art.card(c, if (q < 0.5f) -1 else k, cx, y, ch, seen); c.restore()
                } else if (q > 0) { val z = (1 - q) * (1 - q); art.card(c, k, cx + (w * 0.9f - cx) * z, y + (-ch - y) * z, ch, seen) }
            }
            if (hidden && v.isNotEmpty() && arrived(s, 0) == 1f) art.card(c, -1, x0 + (n - 1) * gap, y, ch)
        }
        fun total(s: Int, v: List<Int>, x: Float, y: Float, r: Float) { val seen = v.filterIndexed { i, _ -> arrived(s, i) == 1f }; if (seen.isNotEmpty()) art.bubble(c, "${MiniRules.total(seen)}", x, y, r) }
        val dh = h * if (t.seats.size > 2) 0.32f else 0.38f
        val bust = !t.on && !moving && MiniRules.total(t.house) > 21
        art.puppet(c, 7, w * 0.16f, dh * 0.46f, minOf(dh * 0.72f, w * 0.26f), if (moving) abs(sin(e / 90f)) else if (bust) 1f else 0f)
        hand(-1, t.house, w * 0.68f, dh * 0.5f, dh * 0.8f, w * 0.56f, t.on)
        total(-1, t.house, w * 0.34f, dh * 0.5f, 15 * u)
        val n = t.seats.size; val cols = when { n <= 2 -> n; n <= 4 -> 2; n <= 6 -> 3; else -> 4 }; val rows = (n + cols - 1) / cols
        val cw = w / cols; val ch = (h - dh) / rows
        for ((i, x) in t.seats.withIndex()) {
            val row = i / cols; val inRow = if (row == rows - 1) n - row * cols else cols
            val cx = w / 2 + (i % cols - (inRow - 1) / 2f) * cw; val top = dh + row * ch
            if (x.id == t.turn) art.panel(c, cx - cw / 2 + 3 * u, top + u, cx + cw / 2 - 4 * u, top + ch - 5 * u, 0xFF35B596.toInt())
            val ph = minOf(24 * u, ch * 0.24f); val hh = minOf(ch - ph - 22 * u, 130 * u, cw * 0.95f)
            hand(i, x.v, cx, top + (ch - ph) / 2, hh, cw - 20 * u, false)
            val py = top + ch - ph / 2 - 8 * u; val pw = minOf(cw - ph - 10 * u, 170 * u)
            art.plate(c, name(x.id), cx, py, pw, ph, paintOf(x.id), ph * 1.1f)
            total(i, x.v, cx - pw / 2, py, ph * 0.58f); art.chip(c, cx + pw / 2, py, ph * 0.62f, x.stake)
            if (!t.on && !moving) { val net = x.won - x.stake; art.stamp(c, signed(net), cx, top + (ch - ph) / 2 + hh * 0.3f, minOf(ch * 0.2f, 30 * u), if (net > 0) C.LIME else if (net == 0) C.WHITE else C.PINK) }
        }
    }

    // ---- wheel ----

    private fun wheel(t: Table, parts: MutableList<View>) {
        if (local.isNotEmpty()) parts += chipTags("wheel", false)
        val me = better("wheel"); val still = busy("wheel"); val mine = t.bets[me]
        parts += Board(act, 150) { c, w, h -> drawWheel(c, w, h); busy("wheel") }.fill().apply { if (t.house.isNotEmpty() && !still) contentDescription = T("mini.wheel.${kindOf(t)}") }
        if (still) parts += title(T("mini.wheel.spinning"), 26)
        else if (t.bets.isEmpty() && t.seats.isNotEmpty() && t.house.isNotEmpty()) {
            parts += title(T("mini.wheel.${kindOf(t)}"), 28)
            parts += text(t.seats.joinToString("   ") { "${name(it.id)} ${signed(it.won - it.stake)}" }, 16, bold = true)
        } else { if (me >= 0) parts += title(T("mini.wheel.bet", name(me)), 26); betsLine(t, parts) }
        if (me < 0) return
        parts += row(*(0..3).map { k ->
            val on = mine?.getOrNull(k) ?: 0; val can = !still && now.chips(me) >= chip
            Board(act, 78) { c, w, h ->
                art.panel(c, 2 * u, 2 * u, w - 4 * u, h - 4 * u, art.kinds[k])
                art.symbol(c, k, w * 0.28f, h * 0.3f, h * 0.18f); art.text(c, "×${MiniRules.returns(k)}", w * 0.71f, h * 0.31f, h * 0.27f, maxW = w * 0.4f)
                if (on > 0) art.chip(c, w / 2, h * 0.73f, h * 0.2f, on); false
            }.apply { contentDescription = T("mini.wheel.spot", T("mini.wheel.$k"), MiniRules.returns(k), on); isFocusable = true; isEnabled = can; setOnClickListener { send(me, "wheel bet $k $chip") } }.size(0, 82, 1f)
        }.toTypedArray(), gap = 4, even = true)
        parts += chipRow("wheel", chip) { chip = it; refresh() }
        val spinner = if (mine != null) me else local.firstOrNull { it in t.bets }
        parts += row(button(T("mini.take_back"), enabled = mine != null) { send(me, "wheel back") }.stretch(), button(T("mini.wheel.spin"), C.INK, enabled = spinner != null && !still) { send(spinner!!, "wheel spin") }.stretch())
    }
    private fun kindOf(t: Table) = MiniRules.WHEEL[t.house[0].mod(MiniRules.WHEEL.size)]

    private fun drawWheel(c: Canvas, w: Float, h: Float) {
        val seg = 360f / MiniRules.WHEEL.size
        val to = table("wheel").house.firstOrNull() ?: 0; val from = shifts["wheel"]?.from?.tables?.getValue("wheel")?.house?.firstOrNull() ?: 0
        val moving = busy("wheel"); val q = if (moving) 1 - (1 - age("wheel") / SPIN_MS.toFloat()).pow(3) else 1f
        val turn = if (moving) -from * seg - q * (5 * 360 + (to - from).mod(MiniRules.WHEEL.size) * seg) else -to * seg
        val r = minOf(w * 0.47f, h * 0.46f)
        art.wheel(c, w / 2, h - r - 4 * u, r, turn, if (moving) 0.4f + 0.6f * abs(sin(age("wheel") / 120f)) else 0f)
    }

    // ---- dice ----

    private fun dice(t: Table, parts: MutableList<View>) {
        val still = busy("dice"); val seat = t.seat(t.turn)
        if (t.on && local.isNotEmpty()) parts += chipTags("dice", true)
        else if (local.size == 1) parts += chipTags("dice", false)
        parts += Board(act, 210) { c, w, h -> drawDice(c, w, h); busy("dice") }.fill().apply {
            contentDescription = t.seats.filter { it.k > 0 }.joinToString(". ") { "${name(it.id)}: ${MiniRules.diceScore(it.v)}" }
        }
        if (t.on && seat != null && seat.id in local) {
            parts += title(T("mini.your_turn", name(seat.id)), 28)
            val roll = button(T(if (seat.k == 0) "mini.dice.roll" else "mini.dice.again"), C.INK, enabled = !still) { send(seat.id, "dice roll ${t.n}") }
            parts += if (seat.k == 0) roll else row(button(T("mini.dice.keep", if (still) "" else MiniRules.diceScore(seat.v)), enabled = !still) { send(seat.id, "dice keep ${t.n}") }.stretch(), roll.stretch())
            waiting("dice", t, parts, say = false)
        } else if (t.on) waiting("dice", t, parts)
        else {
            val won = t.seats.filter { it.won > 0 }
            if (t.seats.isNotEmpty() && !still) parts += title(when (won.size) { 0 -> T("mini.dice.lost"); 1 -> T("mini.dice.won", name(won[0].id), won[0].won); else -> T("mini.dice.shared", names(won.map { it.id }), won[0].won) }, 26)
            else if (!still) parts += title(T("mini.dice.cost"), 26)
            lobby("dice", t, parts, t.seats.isNotEmpty())
        }
    }

    private fun roller(f: Table, t: Table) = if (!f.on) null else t.seats.firstOrNull { it.k > (f.seat(it.id)?.k ?: it.k) }
    /** When the house starts rolling, in ms after the last change; -1 if it doesn't. */
    private fun houseRollsAt(f: Table, t: Table): Long = if (t.on || t.house.isEmpty() || t.house == f.house) -1 else if (roller(f, t) != null) ROLL_MS + 700 else 300

    private fun drawDice(c: Canvas, w: Float, h: Float) {
        val t = table("dice"); val e = age("dice"); val moving = busy("dice"); val f = shifts["dice"]?.from?.tables?.getValue("dice")
        val houseAt = if (moving) houseRollsAt(f!!, t) else if (!t.on && t.house.isNotEmpty()) 0L else -1L
        val house = houseAt >= 0 && (!moving || e >= houseAt)
        val rolled = if (moving) roller(f!!, t) else null
        val seat = rolled ?: t.seat(t.turn)
        val v = if (house) t.house else seat?.v?.takeIf { it.size == 3 } ?: if (t.seats.isEmpty()) listOf(5, 1, 5) else listOf(0, 0, 0)
        val since = if (house) e - houseAt else e
        val tumbling = moving && since < ROLL_MS && (house || rolled != null)
        val top = if (t.seats.isEmpty()) h else h * 0.52f; val size = minOf(top * 0.42f, w * 0.22f)
        for (i in 0..2) {
            val q = if (tumbling) (since / (ROLL_MS - 200f + i * 100)).coerceAtMost(1f) else 1f; val left = (1 - q) * (1 - q)
            val face = if (q < 0.8f && tumbling) ((since / 70 + i * 2) % 6 + 1).toInt() else v[i]
            art.die(c, face, w / 2 + (i - 1) * size * 1.35f, top * 0.52f - abs(sin(q * PI * 2.5)).toFloat() * left * top * 0.5f, size, (i - 1) * 9f + left * 600)
        }
        if (t.seats.isEmpty()) return
        val label = if (house) T("mini.house") else if (seat != null) "${name(seat.id)} · ${T("mini.dice.count", maxOf(1, seat.k))}" else ""
        if (label.isNotEmpty()) art.plate(c, label, w / 2, 15 * u, w * 0.8f, 26 * u, if (house) C.WHITE else paintOf(seat!!.id))
        if (!tumbling && v[0] > 0) art.bubble(c, "${MiniRules.diceScore(v)}", w / 2, top - 22 * u, 17 * u)

        // Everyone's score so far, the house last
        val n = t.seats.size + 1; val rows = (n + 1) / 2; val rh = minOf((h - top - 26 * u) / rows, 38 * u); val cw = w / 2
        art.text(c, T("mini.dice.pot", t.up.firstOrNull() ?: 0), w / 2, top + 13 * u, 20 * u, C.PAPER, w)
        for (i in 0 until n) {
            val x = t.seats.getOrNull(i); val y = top + 26 * u + (i / 2 + 0.5f) * rh; val cx = cw * (i % 2) + cw / 2; val ph = minOf(26 * u, rh * 0.78f)
            val score = if (x == null) t.house.takeIf { it.size == 3 && house && !tumbling } else x.v.takeIf { it.size == 3 && !(tumbling && x === rolled) }
            art.plate(c, if (x == null) T("mini.house") else name(x.id), cx - 10 * u, y, cw - 72 * u, ph, if (x == null) C.WHITE else paintOf(x.id))
            if (score != null) art.text(c, "${MiniRules.diceScore(score)}", cx + cw / 2 - 26 * u, y, ph * 0.95f, C.PAPER)
            if (!t.on && !moving && (x?.won ?: 0) > 0) art.symbol(c, 3, cx - cw / 2 + 12 * u, y, 11 * u)
        }
    }

    // ---- say aah ----

    private fun feed(t: Table, parts: MutableList<View>) {
        val still = busy("feed"); val played = t.seats.isNotEmpty(); val open = t.awaited.isNotEmpty()
        val mine = t.seats.filter { it.id in local }
        // With a big crowd on one phone the buttons need the space
        if (played && !(open && mine.size > 4)) parts += tags(t.seats.map { it.id }, -1, { "${t.seat(it)?.k ?: 0}" }, cakeIcon)
        val round = t.house.firstOrNull() ?: 0
        val say = title(when {
            !played -> T("mini.feed.about")
            open -> T("mini.feed.wait")
            else -> t.seats.filter { it.won > 0 }.let { w -> if (w.isEmpty()) T("mini.feed.nobody") else T("mini.feed.first", names(w.map { it.id }), seconds(w[0].v[0])) }
        }, 26)
        parts += if (played) row(say.stretch(), text(T("mini.feed.round", round), 15, bold = true)) else say
        parts += Board(act, 150) { c, w, h -> drawFeed(c, w, h) }.fill()
        if (t.on && open) {
            val cols = if (mine.size <= 2) maxOf(1, mine.size) else if (mine.size in 5..6) 3 else minOf(4, mine.size)
            for (r in mine.chunked(cols)) parts += row(*r.map { pad(it, r.size) }.toTypedArray(), gap = 6, even = true)
            waiting("feed", t, parts, say = mine.none { !it.out })
        } else if (t.on) {
            if (mine.isNotEmpty()) parts += tags(mine.map { it.id }, -1, { id -> t.seat(id)!!.v.firstOrNull().let { if (it == -1) T("mini.feed.early") else if (it == -2 || it == null) T("mini.feed.late") else "${seconds(it)} s" } }, clear)
            val by = mine.firstOrNull()?.id ?: local.firstOrNull()
            if (by != null) parts += button(T("mini.feed.next"), C.INK, enabled = !still) { send(by, "feed next") }
        } else lobby("feed", t, parts, played)
    }
    private val clear = Icon(1) { _, _ -> }
    private fun seconds(ms: Int) = String.format(Locale.US, "%.2f", ms / 1000f)

    private fun pad(x: Seat, inRow: Int): View = button(if (local.size > 1) name(x.id) else T("mini.feed.tap"), paintOf(x.id), if (inRow > 2) 18 else 30, enabled = !x.out && x.id !in tapped) {
        if (x.id !in tapped) feed(x.id, sinceOpen(time())) // Screen readers click without a touch
    }.apply {
        minHeight = act.dp(92); maxLines = 1; ellipsize = TextUtils.TruncateAt.END; setPadding(act.dp(8), act.dp(8), act.dp(10), act.dp(10))
        setOnTouchListener { v, e -> if (e.actionMasked == MotionEvent.ACTION_DOWN && v.isEnabled) { v.isEnabled = false; feed(x.id, sinceOpen(e.eventTime)) }; true }
    }
    private fun sinceOpen(at: Long) = if (openedAt == 0L) -1 else (at - openedAt).toInt().coerceAtLeast(0)
    /** Each phone times its own players, so a slow connection costs nobody the round. */
    private fun feed(id: Int, ms: Int) { if (tapped.add(id)) send(id, "feed tap $ms") }

    private fun drawFeed(c: Canvas, w: Float, h: Float): Boolean {
        val t = table("feed"); val size = minOf(w * 0.7f, h * 0.62f); val y = h * 0.46f
        val e = time() - roundAt; var open = 0f; var moving = false; var blink = false
        var cake: Pair<Float, Float>? = null
        if (t.awaited.isNotEmpty() && t.house.size == 3) {
            moving = true
            val window = MiniRules.openMs(t.house[0])
            if (openedAt == 0L && e >= t.house[1]) { openedAt = time(); ui.postDelayed(missed, window + 120L) }
            if (openedAt > 0) open = if (time() - openedAt < window) 1f else 0f
            else { val k = e - t.house[2]; if (t.house[2] > 0 && k in 0..260) open = 0.3f * sin(k / 260f * PI).toFloat(); blink = e % 1700 < 130 }
        } else if (t.seats.any { it.won > 0 }) {
            val k = age("feed"); moving = k < 1900
            if (k < 300) { open = 1f; cake = w / 2 to h - (h - y - size * 0.25f) * k / 300f } else if (moving) open = 0.35f * abs(sin(k / 110f))
        } else if (t.seats.isEmpty()) { open = 1f; cake = w * 0.84f to h * 0.74f }
        art.puppet(c, if (t.seats.isEmpty()) 3 else t.house.sum() % 8, w / 2, y, size, open, blink)
        cake?.let { art.pancake(c, it.first, it.second, size * 0.17f) }
        return moving
    }

    // ---- open and shut ----

    private fun pairs(t: Table, parts: MutableList<View>) {
        val still = busy("pairs"); val solo = t.seats.size == 1; val played = t.seats.isNotEmpty()
        if (played && !solo) parts += tags(t.seats.map { it.id }, t.turn, { "${t.seat(it)?.v?.size ?: 0}" }, faceIcon)
        val best = t.seats.maxOfOrNull { it.v.size } ?: 0; val top = t.seats.filter { it.v.size == best }
        parts += title(when {
            !played -> T("mini.pairs.about")
            t.on && solo -> T("mini.pairs.tries", t.seats[0].k)
            t.on -> if (t.turn in local) T("mini.your_turn", name(t.turn)) else T("mini.waiting", name(t.turn))
            solo -> T("mini.pairs.solo", t.seats[0].k)
            top.size == 1 -> T("mini.pairs.won", name(top[0].id), best)
            else -> T("mini.pairs.tie", names(top.map { it.id }))
        }, 26)
        if (t.house.size == 16) parts += column(*(0..3).map { r -> row(*(0..3).map { cell(t, r * 4 + it, still) }.toTypedArray(), gap = 6).size(-1, 0, 1f) }.toTypedArray(), gap = 6, pad = 0).fill().apply { minimumHeight = act.dp(230) }
        else parts += Board(act, 220) { c, w, h -> val s = minOf(w * 0.4f, h * 0.7f); art.puppet(c, 5, w * 0.27f, h * 0.48f, s, 0f); art.puppet(c, 5, w * 0.73f, h * 0.42f, s, 1f); false }.fill()
        if (t.on) waiting("pairs", t, parts, say = false) else lobby("pairs", t, parts, played)
    }

    private fun cell(t: Table, i: Int, still: Boolean): View {
        fun up(q: Table?) = q != null && q.house.size == 16 && (q.house[i] >= 100 || i in q.up)
        val k = t.house[i] % 100; val f = shifts["pairs"]?.from?.tables?.getValue("pairs")?.takeIf { it.on }
        val isUp = up(t); val was = if (shifts["pairs"] == null) isUp else up(f)
        val owner = t.seats.firstOrNull { t.house[i] >= 100 && k / 2 in it.v }
        return Board(act, 50) { c, w, h ->
            val q = if (was == isUp) 1f else (age("pairs") / 260f).coerceAtMost(1f)
            c.save(); c.scale(abs(cos(q * PI)).toFloat().coerceAtLeast(0.03f), 1f, w / 2, h / 2)
            if (if (q < 0.5f) was else isUp) { art.panel(c, 2 * u, 2 * u, w - 4 * u, h - 4 * u, if (t.house[i] < 100) C.WHITE else if (owner == null) C.LIME else if (t.seats.size == 1) C.LIME else paintOf(owner.id)); art.puppet(c, k / 2, w / 2, h * 0.47f, minOf(w * 0.74f, h * 0.68f), (k % 2).toFloat()) }
            else { art.panel(c, 2 * u, 2 * u, w - 4 * u, h - 4 * u, C.INK); art.symbol(c, 2, w / 2, h / 2, minOf(w, h) * 0.24f) }
            c.restore(); q < 1f
        }.apply {
            contentDescription = if (isUp) T(if (k % 2 == 1) "mini.pairs.open" else "mini.pairs.shut", i + 1, k / 2 + 1) else T("mini.pairs.down", i + 1)
            isFocusable = true; isEnabled = t.on && t.turn in local && !still && (!isUp || t.up.size == 2 && i in t.up)
            setOnClickListener { send(t.turn, "pairs flip $i ${t.n}") }
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f)
        }
    }
}
