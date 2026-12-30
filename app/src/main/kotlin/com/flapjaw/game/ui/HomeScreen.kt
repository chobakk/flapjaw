package com.flapjaw.game.ui

import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import com.flapjaw.game.MainActivity
import com.flapjaw.game.T
import com.flapjaw.game.audio.Sfx
import com.flapjaw.game.editor.ClipsScreen
import com.flapjaw.game.editor.ownVideo
import com.flapjaw.game.play.Sessions
import com.flapjaw.game.stage.*
import com.flapjaw.game.update.AboutScreen
import com.flapjaw.game.update.Updater

class HomeScreen(act: MainActivity) : Screen(act) {
    override val color = C.MUSTARD

    override val show get() = Show(Place.FOYER, color, listOf(Doll(C.TOMATO, 1, Mood.WAVE)))

    override fun onShow() = Updater.checkDaily(act) { refresh() }

    override fun content(): View {
        val sign = LinearLayout(act).apply {
            orientation = LinearLayout.VERTICAL; setGravity(Gravity.CENTER_HORIZONTAL); rotation = -3f; clipChildren = false; clipToPadding = false; setPadding(0, act.dp(if (tall) 52 else 18), 0, 0)
            addView(Poster(act, T("app.name"), if (tall) 116 else 92, C.WHITE, center = true))
            addView(tag(T("home.tag"), C.PINK, 17).apply { rotation = 2f }, LinearLayout.LayoutParams(-2, -2).apply { topMargin = act.dp(6) })
        }
        val small = row(
            button(T("home.clips"), C.VELVET, 18) { act.go(ClipsScreen(act)) },
            button(T("home.how"), C.VELVET, 18) { act.go(HowToScreen(act)) },
            button(T("home.settings"), C.VELVET, 18) { act.go(SettingsScreen(act)) }, gap = 8, even = true)
        // Longer languages wrap inside a ticket; keep the three the same height
        for ((i, k) in listOf(Glyph.REEL, Glyph.QUESTION, Glyph.GEAR).withIndex()) (small.getChildAt(i) as android.widget.Button).apply { sign(k, if (tall) 26 else 22, above = true); setPadding(act.dp(6), act.dp(6), act.dp(6), act.dp(10)); layoutParams.height = LinearLayout.LayoutParams.MATCH_PARENT }
        val news = Updater.found?.let { button(T("about.newVersion", it.version), C.PINK, 20) { act.go(AboutScreen(act)) } }
        // Only moves when large text needs more than the screen
        return scroll(column(
            sign, *listOfNotNull(news).toTypedArray(),
            FrameLayout(act).apply {
                clipChildren = false; minimumHeight = act.dp(110)
                addView(onStage { PuppetView(act, C.TOMATO, 1, chatter = true, spot = false).apply { setOnClickListener { Sfx.play(Sfx.Kind.SQUEAK); buzz() }; springy() } }, FrameLayout.LayoutParams(-1, -1))
                addView(music(), FrameLayout.LayoutParams(act.dp(56), act.dp(56), Gravity.BOTTOM or Gravity.END))
            }.fill(),
            button(T("home.play"), C.INK, if (tall) 32 else 28, icon = Glyph.MIC) { Game(act, Sessions.local(act), shared = true).open() }.apply { minHeight = act.dp(if (tall) 84 else 66) },
            button(T("own.title"), C.PINK, if (tall) 26 else 22, icon = Glyph.CAMERA) { ownVideo() },
            row(button(T("home.open"), C.SKY, if (tall) 19 else 17, icon = Glyph.DOOR) { act.go(OpenRoomScreen(act)) }, button(T("home.join"), C.LIME, if (tall) 19 else 17, icon = Glyph.KEY) { act.go(JoinRoomScreen(act)) }, gap = 8, even = true),
            small, gap = if (tall) 11 else 7, pad = 18))
    }
}

/** Switches the menus' tunes with one tap, and shows whether they are on. */
private fun Screen.music(): View {
    lateinit var b: android.widget.Button
    fun look() { val on = act.prefs.music; b.foreground = Glyph(if (on) Glyph.NOTE else Glyph.HUSH, C.PAPER, act.dp(1).toFloat(), 26f); b.contentDescription = T(if (on) "home.music.off" else "home.music.on") }
    b = icon(Glyph.NOTE, "", C.VELVET, sound = Sfx.Kind.TOGGLE) { act.music(!act.prefs.music); look() }
    look(); return b
}

/** Four steps, readable in twenty seconds. */
class HowToScreen(act: MainActivity) : Screen(act) {
    override val color = C.SKY
    override val show get() = Show(Place.FOYER, color, calm = true)
    override fun content(): View {
        val steps = (1..4).map { i ->
            panel(row(FrameLayout(act).apply {
                clipChildren = false; addView(PuppetView(act, C.PLAYERS[i - 1], i, chatter = true, spot = true), FrameLayout.LayoutParams(act.dp(88), act.dp(88)))
                addView(Poster(act, T.count(i), 38, C.WHITE), FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM or Gravity.START))
            }, column(title(T("how.$i"), 27), text(T("how.$i.more"), 16), pad = 0, gap = 2).stretch(), gap = 12)).apply { setPadding(act.dp(10), act.dp(8), act.dp(14), act.dp(12)) }
        }
        return page(bar(T("home.how")), column(*steps.toTypedArray(), text(T("how.again"), 16, bold = true), pad = 0, gap = 12),
            button(T("how.ok"), C.INK, 28) { act.back() })
    }
}
