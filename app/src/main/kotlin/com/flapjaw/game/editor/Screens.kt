package com.flapjaw.game.editor

import com.flapjaw.game.MainActivity
import com.flapjaw.game.ui.C
import com.flapjaw.game.ui.Screen

/** My clips: list, new from a phone video, edit, share, import, and the way into the workshop. */
class ClipsScreen(act: MainActivity) : Screen(act) {
    override val color = C.LILAC
    override fun content() = column(bar("Clips"))
}
