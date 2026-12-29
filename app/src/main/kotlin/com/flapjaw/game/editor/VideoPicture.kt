package com.flapjaw.game.editor

import android.content.Context
import android.view.View
import com.flapjaw.game.model.Clip
import com.flapjaw.game.ui.Picture

class VideoPicture(ctx: Context, clip: Clip) : Picture {
    override val view = View(ctx)
    override fun show(tMs: Int, running: Boolean, mouths: FloatArray?, focusRole: Int) {}
    override fun release() {}
}
