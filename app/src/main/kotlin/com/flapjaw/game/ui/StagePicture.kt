package com.flapjaw.game.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.View
import com.flapjaw.game.MainActivity
import com.flapjaw.game.model.Clip
import com.flapjaw.game.scenes.Acted
import com.flapjaw.game.scenes.SceneBook
import com.flapjaw.game.scenes.Stills
import com.flapjaw.game.stage.Play
import com.flapjaw.game.stage.Showing
import java.lang.ref.SoftReference

/**
 * A film acted by the 3D puppets. While it runs, this view is empty and the theatre behind the pages draws the film there (World.film); it only draws the pointer.
 * Standing still, until the 3D film is ready, and while another picture has the stage, it shows a photo. Without 3D it shows photos with moving heads.
 */
internal class StagePicture(ctx: Context, private val clip: Clip, private val film: Acted) : Picture {
    private val world = (ctx as MainActivity).world
    private var t = 0; private var mouths: FloatArray? = null; private var focus = -1; private var running = false
    private var on: Showing? = null; private var live = false
    /** Whether it may fill a page that isn't 4:3. */
    val wide get() = world.films
    override val view = object : View(ctx) {
        override fun onDraw(c: Canvas) {
            val s = on
            if (live && s != null) { if (focus >= 0) { val x = s.marks[focus * 2]; val y = s.marks[focus * 2 + 1]; if (!x.isNaN()) { val k = height / 600f; c.save(); c.scale(k, k); film.arrow(c, focus, x * width / k, y * 600, t); c.restore() } }; return }
            c.save(); val k = minOf(width / 800f, height / 600f); c.translate((width - 800 * k) / 2, (height - 600 * k) / 2); c.scale(k, k); c.clipRect(0f, 0f, 800f, 600f)
            // Opening a photo takes longer than a frame lasts, so the page shows the last one until it is there
            val n = film.nearest(t); if (n >= 0 && c.isHardwareAccelerated && !Stills.has(clip.id, n)) { fetch(n); val old = shot; if (old >= 0) film.photo(c, old) else c.drawColor(C.NIGHT); c.restore(); return }
            shot = n
            if (running && !world.films || !film.photo(c, t, focus)) film.draw(c, t, mouths ?: FloatArray(clip.roles.size) { cueMouth(clip.roles[it], t) }, focus)
            c.restore()
        }
    }
    private var shot = -1; private var coming = -1
    private fun fetch(n: Int) { if (coming == n) return; coming = n; READER.execute { try { Stills.photo(clip.id, n) } catch (e: OutOfMemoryError) { Log.w("Flapjaw", "photo", e) }; view.post { if (Stills.has(clip.id, n)) coming = -1; view.invalidate() } } }
    override fun show(tMs: Int, running: Boolean, mouths: FloatArray?, focusRole: Int) {
        t = tMs; this.mouths = mouths; focus = focusRole; if (!running || !world.films) end(); this.running = running
        if (running && world.films) {
            var s = on
            if (s == null) reel(view.context, film, clip.id)?.let { p -> s = Showing(p, clip.roles.size).also { n -> on = n; n.onFirst = { view.post { if (on === n) { live = true; view.invalidate() } } }; world.film(n) } }
            // Another picture took the stage: a photo until this one starts anew
            if (s != null && world.film !== s) { live = false; shine() }
            else s?.let { for (r in clip.roles.indices) it.jaws[r] = mouths?.getOrNull(r) ?: cueMouth(clip.roles[r], tMs); it.ms = tMs; world.roll(it, view); shine(); if (live && focus < 0) return }
        }
        view.invalidate()
    }
    private fun end() { on?.let { world.end(it) }; on = null; live = false; shine() }
    private val part = Rect(); private val at = IntArray(2)
    /** The page's shade lies between the film and the eye, so it gets a hole where the film can be seen. */
    private fun shine() { var v = view.parent; while (v is View && v.background !is Scrim) v = v.parent; val page = v as? View ?: return
        if (live && view.getGlobalVisibleRect(part)) { page.getLocationInWindow(at); part.offset(-at[0], -at[1]) } else part.setEmpty(); (page.background as Scrim).open(part) }
    override fun release() = end()

    companion object {
        private val READER = java.util.concurrent.Executors.newSingleThreadExecutor { Thread(it, "photos").apply { isDaemon = true } }
        /** The last film's set and cast. Building one takes a second or two on a phone, so pages ask ahead with [warm]. Main thread only. */
        private var kept: Pair<String, SoftReference<Play>>? = null; private var making = ""
        fun warm(act: MainActivity, c: Clip) { val f = SceneBook.scenes.firstOrNull { it.clip.id == c.id } as? Acted ?: return; if (act.world.films) { act.world.warm(); reel(act, f, c.id) } }
        private fun reel(ctx: Context, f: Acted, id: String): Play? {
            kept?.takeIf { it.first == id }?.second?.get()?.let { return it }
            if (making != id) { making = id; Thread({
                val p = try { f.play().apply { build() } } catch (e: Throwable) { Log.w("Flapjaw", "no set for $id", e); null }
                Handler(Looper.getMainLooper()).post { if (p != null) kept = id to SoftReference(p); if (making == id && p != null) making = "" } }, "set").apply { isDaemon = true; priority = Thread.NORM_PRIORITY - 1 }.start() }
            return null
        }
    }
}
