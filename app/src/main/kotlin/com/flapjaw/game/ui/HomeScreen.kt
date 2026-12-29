package com.flapjaw.game.ui

import com.flapjaw.game.MainActivity
import com.flapjaw.game.T

class HomeScreen(act: MainActivity) : Screen(act) {
    override val color = C.MUSTARD
    override fun content() = column(title(T("app.name"), 84), text(T("home.tag")), gap(), button(T("home.play"), C.INK) {}, button("سلام") {}, input("Name") {})
}
