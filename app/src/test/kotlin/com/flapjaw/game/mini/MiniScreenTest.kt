package com.flapjaw.game.mini

import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import com.flapjaw.game.MainActivity
import com.flapjaw.game.Shot
import com.flapjaw.game.model.*
import com.flapjaw.game.play.Session
import com.flapjaw.game.ui.C
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

/** A room on this phone. Players on device "far" are friends on other phones. */
class FakeRoom(vararg names: String, far: Int = 0) : Session {
    override val device = "here"
    override var state = RoomState(players = names.mapIndexed { i, n -> Player(i + 1, n, C.PLAYERS[i], if (i < names.size - far) "here" else "far") })
    override val isHost = true
    override val problem: String? = null
    val ls = ArrayList<() -> Unit>(); val sent = ArrayList<String>(); var seed = 11L
    fun set(s: RoomState) { state = s; ls.toList().forEach { it() } }
    override fun listen(l: () -> Unit) { ls += l }
    override fun unlisten(l: () -> Unit) { ls -= l }
    override fun mini(playerId: Int, move: String) { sent += "$playerId $move"; val n = MiniRules.apply(state.mini, playerId, move, state.players, seed++); if (n !== state.mini) set(state.copy(mini = n)) }
    /** "#" is the table's n. */
    fun play(id: Int, move: String) { val b = state.mini; mini(id, move.replace("#", "${table(move.substringBefore(' ')).n}")); check(b !== state.mini) { "$id $move refused in $b" } }
    fun table(g: String) = MiniState.parse(state.mini).tables.getValue(g)
    override fun addPlayer(name: String) = 0
    override fun removePlayer(id: Int) = set(state.copy(players = state.players.filter { it.id != id }))
    override fun renamePlayer(id: Int, name: String) {}
    override fun chat(playerId: Int, text: String) {}
    override fun submit(partId: Int, performance: Performance) {}
    override fun vote(playerId: Int, votedPart: Int) {}
    override fun setRules(rules: Rules) {}
    override fun advance() {}
    override fun assign(partId: Int, playerId: Int) {}
    override fun startRecording() {}
    override fun showFilm(index: Int) {}
    override fun openVoting() {}
    override fun skipWaiting() {}
    override fun performance(partId: Int): Performance? = null
    override fun clip(id: String): Clip? = null
    override fun leave() {}
}

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w360dp-h640dp-xhdpi")
class MiniScreenTest {
    private val eight = arrayOf("Maya", "Jonas", "Bartholomew Finch", "Li", "Amara", "Tom", "Søren", "Zoë")
    private lateinit var act: MainActivity
    private fun open(r: FakeRoom, g: String? = null) { act = Shot.app(); act.go(MiniScreen(act, r)); if (g != null) tap(T("mini.$g.name")) }
    private fun T(k: String, vararg a: Any) = com.flapjaw.game.T(k, *a)
    private fun pass(ms: Long) = ShadowLooper.idleMainLooper(ms, java.util.concurrent.TimeUnit.MILLISECONDS)
    private fun all(v: View = act.root): List<View> = listOf(v) + if (v is ViewGroup) (0 until v.childCount).flatMap { all(v.getChildAt(it)) } else emptyList()
    private fun find(s: String) = all().firstOrNull { it is TextView && it.text.toString() == s } ?: all().firstOrNull { it.contentDescription?.startsWith(s) == true }
    private fun tap(s: String) { val v = find(s) ?: fail("no \"$s\" among ${all().mapNotNull { (it as? TextView)?.text ?: it.contentDescription }}").let { return }; assertTrue("$s is off", v.isEnabled); generateSequence(v) { it.parent as? View }.first { it.hasOnClickListeners() }.performClick(); pass(20) }
    private fun shot(n: String) { pass(30); Shot.save(act.root, "mini-$n"); for (v in all()) if (v.hasOnClickListeners()) assertTrue("${v.contentDescription ?: (v as? TextView)?.text} is ${v.width}x${v.height}", v.width >= 96 && v.height >= 96) }

    @Test fun menu() { val r = FakeRoom("Maya", "Jonas", far = 1); r.play(2, "cards bet 5"); open(r); shot("menu"); tap("Big wheel"); act.onBackPressed(); assertNotNull(find("While you wait")) }

    @Test fun cardsAlone() {
        val r = FakeRoom("Maya"); open(r, "cards"); shot("cards-empty")
        tap("Bet 10"); tap("Bet 5"); shot("cards-bet"); assertEquals(listOf(15), r.table("cards").bets[1])
        while (true) { tap("Deal"); pass(300); if (r.seed == 14L) shot("cards-dealing"); pass(3000); if (r.table("cards").on) break; tap("Bet 10") }
        shot("cards-turn"); while (r.table("cards").on) { if (MiniRules.total(r.table("cards").seats[0].v) < 16) tap("Take a card") else tap("Stay"); pass(3000) }
        shot("cards-end"); tap("How to play"); shot("cards-help")
    }

    @Test fun cardsFull() {
        val r = FakeRoom(*eight); open(r, "cards")
        for (i in 1..8) r.play(i, "cards bet ${listOf(5, 10, 25, 50)[i % 4]}")
        shot("cards8-bets"); r.play(1, "cards deal"); pass(3000); shot("cards8-turn")
        while (r.table("cards").on) { val t = r.table("cards"); r.play(t.turn, if (MiniRules.total(t.seat(t.turn)!!.v) < 17) "cards hit #" else "cards stand #") }
        pass(5000); shot("cards8-end")
    }

    @Test fun wheel() {
        val r = FakeRoom("Maya", "Jonas", "Li", far = 1); open(r, "wheel"); r.play(3, "wheel bet 1 10"); tap("Popcorn"); tap("Bet 25"); tap("Star"); shot("wheel-bet")
        assertEquals(listOf(5, 0, 0, 25), r.table("wheel").bets[1])
        tap("Spin"); pass(700); shot("wheel-spin"); assertNotNull("chips must not tell", find("Maya, 70 chips")); pass(3500); shot("wheel-end")
    }

    @Test fun dice() {
        val r = FakeRoom("Maya", "Jonas"); open(r, "dice"); shot("dice-lobby"); tap("Maya"); tap("Jonas"); tap("Start"); shot("dice-turn")
        tap("Roll"); pass(350); shot("dice-rolling"); pass(1000); shot("dice-rolled"); r.play(1, "dice keep #"); r.play(2, "dice roll #"); pass(1500); r.play(2, "dice keep #"); pass(3000); shot("dice-end")
    }
    @Test fun diceFull() {
        val r = FakeRoom(*eight, far = 7); open(r, "dice"); for (i in 2..8) r.play(i, "dice in"); tap("Start")
        while (r.table("dice").turn != 1) r.play(r.table("dice").turn, if (r.table("dice").seat(r.table("dice").turn)!!.k == 0) "dice roll #" else "dice keep #")
        pass(1500); shot("dice8-turn"); tap("Roll"); pass(1500); r.play(1, "dice keep #"); pass(4000); shot("dice8-end")
    }

    @Test fun feedTimesTheTap() {
        val r = FakeRoom("Maya", "Jonas"); open(r, "feed"); shot("feed-lobby"); tap("Maya"); tap("Jonas"); tap("Start"); shot("feed-wait")
        val delay = r.table("feed").house[1]; pass(delay + 100L); shot("feed-open"); pass(150)
        press("Jonas"); assertNull(r.table("feed").seat(1)!!.v.firstOrNull()); pass(120); press("Maya")
        val t = r.table("feed"); val a = t.seat(2)!!.v[0]; val b = t.seat(1)!!.v[0]
        assertTrue("$a then $b", a in 80..400 && b > a); assertEquals(1, t.seat(2)!!.k); shot("feed-flying"); pass(1200); shot("feed-result")
        // Too early, and never
        tap("Next pancake"); press("Maya"); assertEquals(-1, r.table("feed").seat(1)!!.v[0]); repeat(160) { pass(50); Shot.save(act.root, "mini-broken") }; assertEquals(-2, r.table("feed").seat(2)!!.v[0]); shot("feed-nobody")
    }
    private fun press(s: String) { val v = all().last { it is android.widget.Button && it.text.toString() == s }; val at = android.os.SystemClock.uptimeMillis(); v.dispatchTouchEvent(MotionEvent.obtain(at, at, MotionEvent.ACTION_DOWN, 5f, 5f, 0)); pass(10) }
    @Test fun feedFull() { val r = FakeRoom(*eight); open(r, "feed"); for (i in 1..8) r.play(i, "feed in"); shot("feed8-lobby"); tap("Start"); pass(r.table("feed").house[1] + 100L); shot("feed8-open"); for (i in 1..8) r.play(i, "feed tap ${200 + i * 30}"); pass(2500); shot("feed8-result") }

    @Test fun pairs() {
        val r = FakeRoom("Maya", "Jonas"); open(r, "pairs"); shot("pairs-lobby"); tap("Maya"); tap("Jonas"); tap("Start"); pass(400); shot("pairs-start")
        val h = r.table("pairs").house
        tap("Card ${h.indexOf(6) + 1},"); pass(400); tap("Card ${h.indexOf(7) + 1},"); pass(400); assertEquals(1, r.table("pairs").turn)
        tap("Card ${h.indexOf(0) + 1},"); pass(120); shot("pairs-flipping"); pass(400); tap("Card ${h.indexOf(5) + 1},"); pass(500); shot("pairs-miss"); pass(1000); assertEquals(2, r.table("pairs").turn)
        for (f in 0..7) if (f != 3) { tap("Card ${h.indexOf(f * 2) + 1},"); pass(400); tap("Card ${h.indexOf(f * 2 + 1) + 1},"); pass(400) }
        assertFalse(r.table("pairs").on); shot("pairs-end")
    }

    @Test fun brokeIsToldAfterTheSpin() {
        val r = FakeRoom("Maya"); open(r, "wheel"); while (MiniState.parse(r.state.mini).refills[1] == null) { pass(4000); org.robolectric.shadows.ShadowToast.reset(); r.play(1, "wheel bet 3 50"); r.mini(1, "wheel bet 3 50"); r.play(1, "wheel spin") }
        pass(1000); assertNull(org.robolectric.shadows.ShadowToast.getTextOfLatestToast()); pass(3000); assertEquals(T("mini.refill", "Maya"), org.robolectric.shadows.ShadowToast.getTextOfLatestToast())
    }

    @Test fun goesOnWithoutSomeone() {
        val r = FakeRoom("Maya", "Jonas", "Li", far = 2); open(r, "pairs"); r.play(2, "pairs in"); r.play(3, "pairs in"); tap("I'm in"); r.play(2, "pairs start"); pass(500)
        assertEquals(2, r.table("pairs").turn); assertNull(find("Go on without Jonas")); pass(14_000); assertNull(find("Go on without Jonas")); pass(1500); shot("nudge")
        tap("Go on without Jonas"); assertEquals(3, r.table("pairs").turn)
        // Someone who has left doesn't cost 15 seconds
        r.removePlayer(3); pass(20); tap("Go on without Someone"); assertEquals(1, r.table("pairs").turn)
    }

    @Test fun leavesWhenTheGameStarts() { val r = FakeRoom("Maya"); open(r, "cards"); r.set(r.state.copy(phase = Phase.CASTING)); pass(20); assertNull(find("Twenty-one")); assertTrue(r.ls.isEmpty()) }

    @Test fun survivesBrokenState() {
        val r = FakeRoom("Maya", "Jonas", far = 1)
        for (g in MiniState.GAMES) for (s in listOf("{", "{}", "{\"chips\":[],\"$g\":{\"n\":5,\"on\":true,\"turn\":2,\"bets\":[[9]],\"seats\":[[2,5,1,0,0,0],[9,5,1,1,5,0,999]],\"house\":[77],\"up\":[]}}")) {
            open(r, g); r.set(r.state.copy(mini = s)); pass(50); Shot.save(act.root, "mini-broken"); r.set(r.state.copy(mini = ""))
        }
    }

    /** Every table in a right-to-left language whose words are 40% longer. */
    @Test @Config(qualifiers = "w360dp-h740dp-xhdpi") fun longAndRightToLeft() {
        act = Shot.app()
        val long = com.flapjaw.game.T.english().filterKeys { it.startsWith("mini.") }.mapValues { (_, v) -> v + " " + "نمایش ".repeat(maxOf(1, (v.replace(Regex("\\{\\d\\}"), "").length * 0.4 / 6).toInt())).trim() }
        com.flapjaw.game.T.userFile(act, "fa").writeText(org.json.JSONObject(long).toString()); act.prefs.language = "fa"
        val r = FakeRoom("مایا", "Jonas", "لی")
        for (g in listOf("cards", "wheel", "dice")) {
            open(r, g); shot("rtl-$g")
            if (g != "wheel") { for (i in 1..3) r.play(i, if (g == "dice") "dice in" else "cards bet 10"); r.play(1, if (g == "dice") "dice start" else "cards deal"); if (g == "dice") r.play(1, "dice roll #"); pass(4000); shot("rtl-$g-turn") }
        }
        open(r); shot("rtl-menu")
    }
}
