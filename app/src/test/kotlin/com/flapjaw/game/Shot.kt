package com.flapjaw.game

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import org.robolectric.Robolectric
import org.robolectric.RuntimeEnvironment
import org.robolectric.shadows.ShadowLooper
import java.io.File

/** Test helper: real app on a simulated 411x891dp phone, with PNG screenshots in build/shots. */
object Shot {
    /** No test asks the real GitHub for updates. The store's edition has nothing to ask. */
    init { runCatching { Class.forName("com.flapjaw.game.update.Updater").getDeclaredField("site").apply { isAccessible = true }.set(null, "http://127.0.0.1:9") } }
    /** In English and without menu music unless the test picked a language; the app itself starts in Persian. */
    fun app(): MainActivity { english(); return fresh() }
    fun build(i: android.content.Intent? = null): org.robolectric.android.controller.ActivityController<MainActivity> { english(); return if (i == null) org.robolectric.Robolectric.buildActivity(MainActivity::class.java) else org.robolectric.Robolectric.buildActivity(MainActivity::class.java, i) }
    fun english() { val p = RuntimeEnvironment.getApplication().getSharedPreferences("flapjaw", 0); if (!p.contains("language")) p.edit().putString("language", "en").putBoolean("sound", false).commit() }
    /** What the mascot is saying at the foot of the page. */
    fun toast(a: MainActivity): String? = (a.root.parent as android.view.View).findViewWithTag<android.view.ViewGroup>("toast")?.let { v -> (0 until v.childCount).map { v.getChildAt(it) }.filterIsInstance<android.widget.TextView>().first().text.toString() }
    /** Sound work waits until the returned latch is let go, so a film doesn't play (in no time, here) while its page is looked at. */
    fun hush() = java.util.concurrent.CountDownLatch(1).also { l -> com.flapjaw.game.ui.Work.run({ l.await() }) {} }
    fun fresh(): MainActivity {
        // A film in 3D that the test before was waiting for never came
        Class.forName("com.flapjaw.game.ui.StagePicture").getDeclaredField("making").apply { isAccessible = true }.set(null, "")
        return Robolectric.buildActivity(MainActivity::class.java).setup().get()
    }
    /** [wait] ms first, so that a page is pictured after its pieces have flown in. */
    fun save(v: View, name: String, wait: Long = 600) {
        repeat((wait / 50).toInt()) { ShadowLooper.idleMainLooper(50, java.util.concurrent.TimeUnit.MILLISECONDS) }; ShadowLooper.idleMainLooper()
        if (v.width == 0) { val m = v.resources.displayMetrics; v.measure(View.MeasureSpec.makeMeasureSpec(m.widthPixels, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(m.heightPixels, View.MeasureSpec.EXACTLY)); v.layout(0, 0, m.widthPixels, m.heightPixels) }
        val b = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888); v.draw(Canvas(b)); png(b, name)
    }
    fun png(b: Bitmap, name: String) { File("build/shots").mkdirs(); File("build/shots/$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) } }
}
