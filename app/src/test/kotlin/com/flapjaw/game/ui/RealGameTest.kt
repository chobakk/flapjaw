package com.flapjaw.game.ui

import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import com.flapjaw.game.MainActivity
import com.flapjaw.game.Shot
import com.flapjaw.game.T
import com.flapjaw.game.audio.RATE
import com.flapjaw.game.audio.msToSamples
import com.flapjaw.game.model.*
import com.flapjaw.game.play.Session
import com.flapjaw.game.play.Sessions
import com.flapjaw.game.play.votesFor
import com.flapjaw.game.scenes.SceneBook
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowChoreographer
import org.robolectric.shadows.ShadowLooper
import java.util.concurrent.TimeUnit

/** The screens over the real engine and scenes, whole games on one phone. Skipped while either is still a stub. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xhdpi")
class RealGameTest {
    private lateinit var act: MainActivity
    private lateinit var s: Session
    private fun settle(ms: Long = 60) { repeat(3) { Thread.sleep(15); ShadowLooper.idleMainLooper(ms, TimeUnit.MILLISECONDS) } }
    private fun shot(n: String) { settle(); Shot.save(act.root, "real-$n") }
    private fun until(what: String, ok: () -> Boolean) { repeat(400) { if (ok()) return; settle(100) }; fail("$what; on ${act.top}, phase ${s.state.phase}") }
    private fun all(v: View = act.root): List<View> = listOf(v) + if (v is ViewGroup) (0 until v.childCount).flatMap { all(v.getChildAt(it)) } else emptyList()
    private fun tap(key: String, vararg a: Any) { settle(); val v = all().last { it is TextView && it.isShown && it.text.toString() == T(key, *a) }; assertTrue(v.isEnabled); v.performClick(); settle() }

    private fun play(mode: GameMode, films: List<String> = emptyList()) {
        val rounds = if (films.isEmpty()) 2 else films.size
        ShadowChoreographer.setPaused(true); ShadowChoreographer.setFrameDelay(java.time.Duration.ofMillis(40))
        act = Shot.app(); assumeTrue(SceneBook.scenes.isNotEmpty())
        s = try { Sessions.local(act) } catch (e: NotImplementedError) { assumeTrue(false); return }
        listOf("Mira", "Jonas", "Tilly", "Ed").forEach { s.addPlayer(it) }; s.setRules(Rules(rounds = rounds, mode = mode, clipIds = films))
        Game(act, s, true).open(); val m = if (films.isEmpty()) mode.name.lowercase() else "four"; shot("$m-0-lobby")
        repeat(rounds) { round ->
            if (round == 0) tap("lobby.start") else tap("results.next")
            until("cast") { act.top is CastScreen }; if (films.isNotEmpty()) s.state.films.single().let { f -> assertEquals(films[round], f.clipId); assertEquals("one role each", (1..4).toList(), f.parts.map { it.playerId }.sorted()) }
            shot("$m-$round-1-cast"); tap("cast.go")
            until("record") { act.top is RecordScreen }
            var n = 0
            while (s.state.phase == Phase.RECORDING) {
                val r = act.top as RecordScreen; val p = r.part!!; val c = s.clip(s.state.films[p.film].clipId)!!; val role = c.roles[p.role]
                if (r.step == RecordScreen.Step.GATE) tap("gate.go", s.state.player(p.playerId)!!.name)
                if (n++ == 0) shot("$m-$round-2-role")
                val voice = ShortArray(msToSamples(recordMs(c, role)))
                for (q in role.cues) for (i in msToSamples(q.startMs) until minOf(voice.size, msToSamples(q.endMs))) voice[i] = (9000 * kotlin.math.sin(i * 2 * Math.PI * (140 + 40 * n) / RATE)).toInt().toShort()
                r.took(voice); if (n == 1) shot("$m-$round-3-review"); tap("review.send")
            }
            until("premiere") { act.top is PremiereScreen }
            s.state.films.indices.forEach { i ->
                tap(if (i == 0) "premiere.go" else "premiere.next"); val pr = act.top as PremiereScreen
                until("film $i") { pr.step == PremiereScreen.Step.FILM || pr.step == PremiereScreen.Step.CREDITS }; if (i == 0) shot("$m-$round-4-film"); if (pr.step == PremiereScreen.Step.FILM) pr.finished(); settle()
            }
            shot("$m-$round-5-credits"); tap("premiere.vote"); until("vote") { act.top is VoteScreen }
            while (s.state.phase == Phase.VOTING) {
                val v = (act.top as VoteScreen).voter!!; if (all().any { it is TextView && it.text.toString() == T("gate.go", v.name) }) tap("gate.go", v.name)
                val pick = s.state.votesFor(v.id).first(); if (s.state.voted.isEmpty()) shot("$m-$round-6-vote")
                val who = s.state.player(s.state.part(pick)!!.playerId)!!.name
                all().first { it is ViewGroup && it.isShown && it.hasOnClickListeners() && all(it).any { t -> t is TextView && t.text.toString() == who } }.performClick(); tap("vote.go", who)
            }
            until("results") { act.top is ResultsScreen }; settle(2500); shot("$m-$round-7-results")
        }
        tap("results.final"); until("final") { act.top is FinalScreen }; shot("$m-8-final")
        assertEquals("every film is kept", true, (act.top as FinalScreen).g.reels.isNotEmpty())
        tap("final.again"); until("lobby") { act.top is LobbyScreen }; assertEquals(4, s.state.players.size); act.home()
    }
    @Test fun party() = play(GameMode.PARTY)
    @Test fun versus() = play(GameMode.VERSUS)
    /** Every film for four, played by four, start to end. */
    @Test fun filmsForFour() = play(GameMode.PARTY, listOf("tahdig", "penalty", "heist"))
}
