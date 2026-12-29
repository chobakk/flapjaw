package com.flapjaw.game.scenes

import android.graphics.Bitmap
import android.graphics.Canvas
import com.flapjaw.game.Shot
import com.flapjaw.game.ui.cueMouth
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Contact sheets of the films in build/shots, to judge by eye. FILM=id picks one, AT=1.5,3,4.2 the moments. */
@RunWith(RobolectricTestRunner::class)
class SheetTest {
    @Test fun sheets() { Shot.app() // for the photos of films in 3D
        val only = System.getenv("FILM")?.split(",")
        for (s in SceneBook.scenes.filter { only == null || it.clip.id in only }) {
            val clip = s.clip
            val times = System.getenv("AT")?.split(",")?.map { (it.toFloat() * 1000).toInt() } ?: List(20) { clip.lengthMs * (2 * it + 1) / 40 }
            val cols = if (times.size > 6) 4 else 2; val w = if (cols == 4) 480 else 800; val h = w * 3 / 4
            val sheet = Bitmap.createBitmap(cols * w, (times.size + cols - 1) / cols * h, Bitmap.Config.ARGB_8888); val c = Canvas(sheet)
            times.forEachIndexed { i, t ->
                c.save(); c.translate(i % cols * w.toFloat(), i / cols * h.toFloat()); c.scale(w / 800f, h / 600f); c.clipRect(4, 4, 796, 596)
                s.draw(c, t, FloatArray(clip.roles.size) { cueMouth(clip.roles[it], t) }, System.getenv("FOCUS")?.toInt() ?: -1)
                c.restore()
            }
            Shot.png(sheet, "film_${clip.id}")
        }
    }
}
