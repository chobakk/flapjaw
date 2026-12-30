package com.flapjaw.game.ui

import android.graphics.*
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import com.flapjaw.game.T
import com.flapjaw.game.model.*
import com.flapjaw.game.play.localPlayers
import com.flapjaw.game.scenes.SceneBook
import com.flapjaw.game.scenes.Stills
import com.flapjaw.game.stage.*

/** A round picture in a brass ring. */
private class Medal(private val b: Bitmap) : Drawn() {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    override fun draw(c: Canvas) {
        val x = bounds.exactCenterX(); val y = bounds.exactCenterY(); val r = minOf(x, y); val k = 2 * r / b.width
        p.shader = BitmapShader(b, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply { setLocalMatrix(Matrix().apply { setScale(k, k) }) }; p.style = Paint.Style.FILL; c.drawCircle(x, y, r * 0.96f, p)
        p.shader = null; p.style = Paint.Style.STROKE; p.strokeWidth = r * 0.09f; p.color = BRASS[1]; c.drawCircle(x, y, r * 0.94f, p)
    }
}

/** Who voices whom this round. */
class CastScreen(g: Game) : GameScreen(g) {
    override val color = C.TOMATO
    override val show get() = Show(Place.DRESSING, color, st.players.map { p -> Doll(p.color, p.kind, if (p.id == session.localPlayers.singleOrNull()?.id) Mood.CHEER else Mood.IDLE) })
    private val swaps get() = session.isHost && st.rules.casting == Casting.HOST

    override fun body(): View {
        val versus = st.rules.mode == GameMode.VERSUS
        val mine = slot({ listOf(st.films, st.players, st.films.map { session.clip(it.clipId) != null }) }) {
            val me = session.localPlayers.singleOrNull()
            val roles = st.films.flatMap { f -> f.parts.filter { it.playerId == me?.id }.mapNotNull { session.clip(f.clipId)?.roles?.getOrNull(it.role)?.name } }
            if (g.shared || me == null || roles.isEmpty()) null
            else panel(row(face(me, chatter = true, spot = true).size(96, 96), column(text(T("cast.you"), 18, bold = true), Poster(act, roles.joinToString(" + "), 44, me.color, 2), pad = 0, gap = 0).stretch()), fill = C.VELVET)
        }
        val films = st.films.map { f ->
            // The still stays put while the host swaps people below it
            val top = slot({ session.clip(f.clipId) != null }) {
                val c = session.clip(f.clipId)
                if (c == null) busy(T("film.coming")) else column(
                    FrameLayout(act).apply { addView(still(c, SceneBook.poster(c)), FrameLayout.LayoutParams(-1, act.dp(if (st.films.size > 1 || !tall) 150 else 236), Gravity.CENTER)) },
                    title(if (st.films.size > 1) T("film.n", f.index + 1, c.title) else c.title, 28), *(if (f.index == 0) arrayOf(text(c.premise, 15)) else emptyArray()), pad = 0, gap = 6)
            }
            val parts = slot({ Triple(st.films.getOrNull(f.index), st.players, session.clip(f.clipId) != null) }) {
                column(*(st.films.getOrNull(f.index) ?: f).parts.map { part(it, f) }.toTypedArray(), pad = 0, gap = 6)
            }
            panel(top, parts, gap = 10)
        }
        val duel = slot({ st.films }) {
            val f = st.films.firstOrNull { it.duelRole >= 0 }
            val names = st.films.mapNotNull { x -> x.parts.firstOrNull { it.role == x.duelRole && it.playerId >= 0 }?.let { name(it.playerId) } }
            if (!versus || f == null || names.size < 2) null
            else panel(title(T("cast.duel", names[0], names[1]), 28), text(T("cast.duel.more", session.clip(f.clipId)?.roles?.getOrNull(f.duelRole)?.name ?: "…")), fill = C.MUSTARD, gap = 2)
        }
        return page(head(T("cast.title", maxOf(1, st.round), st.rules.rounds)),
            column(mine, duel, *(if (swaps) arrayOf(text(T("cast.swap"), bold = true)) else emptyArray()), *films.toTypedArray(),
                *(if (tall && films.size == 1) crowd(if (st.films[0].parts.size > 3) 100 else 180) else emptyArray()), pad = 0, gap = 14),
            slot({ session.isHost to hostName }) { hostButton(T("cast.go"), "cast.wait", icon = Glyph.MIC) { session.startRecording() } })
    }

    private fun part(p: Part, f: Film): View {
        val role = session.clip(f.clipId)?.roles?.getOrNull(p.role)
        val player = st.player(p.playerId)
        val head = if (wordy) null else Stills.head(f.clipId, p.role)?.let { b -> View(act).apply { background = Medal(b) }.size(48, 48) }
        return row(head, column(title(role?.name ?: "…", 21), *(if (f.duelRole == p.role) arrayOf(text(T("cast.contested"), 13, bold = true)) else emptyArray()), pad = 0, gap = 0).stretch(),
            *(if (player == null) arrayOf<View>(tag(T("nobody"))) else arrayOf(tag(player.name, player.color).apply { maxWidth = act.dp(130); maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END }, face(player).size(48, 48))), gap = if (head == null) 4 else 8).apply {
            minimumHeight = act.dp(50)
            if (swaps) { isFocusable = true; contentDescription = T("cast.swap.one", role?.name ?: "", name(p.playerId)); setOnClickListener { choose(p, role) } }
        }
    }

    private fun choose(p: Part, role: Role?) = sheet { close ->
        panel(title(T("cast.who", role?.name ?: ""), 28), Flow(act, center = true).set(st.players.filter { it.device.isNotEmpty() }.map { q ->
            who(q, 74, chatter = q.id == p.playerId).apply { layoutParams = ViewGroup.LayoutParams(act.dp(88), -2); isFocusable = true; setOnClickListener { close(); session.assign(p.id, q.id) } }
        }), button(T("app.cancel")) { close() }, gap = 14)
    }
}
