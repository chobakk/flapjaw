package com.flapjaw.game

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import org.robolectric.Robolectric
import org.robolectric.shadows.ShadowLooper
import java.io.File

/** Test helper: real app on a simulated 411x891dp phone, with PNG screenshots in build/shots. */
object Shot {
    fun app(): MainActivity = Robolectric.buildActivity(MainActivity::class.java).setup().get()
    fun save(v: View, name: String) {
        ShadowLooper.idleMainLooper()
        val b = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888); v.draw(Canvas(b)); png(b, name)
    }
    fun png(b: Bitmap, name: String) { File("build/shots").mkdirs(); File("build/shots/$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) } }
}
