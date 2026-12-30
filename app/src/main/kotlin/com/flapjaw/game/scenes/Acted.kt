package com.flapjaw.game.scenes

import android.content.Context
import android.content.res.AssetManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import com.flapjaw.game.T
import com.flapjaw.game.model.Clip
import com.flapjaw.game.model.Cue
import com.flapjaw.game.model.Role
import com.flapjaw.game.stage.Play
import com.flapjaw.game.ui.C
import com.flapjaw.game.ui.Puppet
import kotlin.math.abs
import kotlin.math.sin

/** Who speaks in a film acted in 3D: the name of the texts in scenes.json, the colour of the pointer and of the plate, the puppet's kind. */
internal class Part(val key: String, val color: Int, val kind: Int)

/**
 * A film acted by the 3D puppets, see stage/Director.kt. ui/StagePicture.kt shows it through the theatre behind the pages.
 * [draw] is for phones without 3D: photos of the film (assets/films, see [Stills]) with the speakers' heads coming up in front for their lines.
 */
internal open class Acted(private val id: String, private val lengthMs: Int, val play: () -> Play, private val cues: Array<IntArray>, private vararg val parts: Part, /** The moment that stands for the film where one is chosen. */ val poster: Int = lengthMs / 3, private val score: Band.() -> Unit) : Scene {
    override val clip get() = Clip(id, T("scenes.$id.title"), T("scenes.$id.premise"), lengthMs, parts.mapIndexed { r, v ->
        Role(T("scenes.$id.${v.key}"), T("scenes.$id.${v.key}.blurb"), v.color, List(cues[r].size / 2) { Cue(cues[r][it * 2], cues[r][it * 2 + 1], T("scenes.$id.${v.key}.${it + 1}")) }) })
    override fun sound(): ShortArray = Band(lengthMs).apply(score).print()

    private fun speaks(role: Int, t: Int): Boolean { val c = cues[role]; for (i in c.indices step 2) if (t >= c[i] - 150 && t < c[i + 1]) return true; return false }

    /** 0..1: how far the head of this role is up, for its lines. */
    private fun up(role: Int, t: Int): Float { val c = cues[role]; var m = 0f; for (i in c.indices step 2) m = maxOf(m, minOf((t - c[i] + 280) / 200f, (c[i + 1] + 280 - t) / 200f)); return m.coerceIn(0f, 1f).let { it * it * (3 - 2 * it) } }

    /** The pointer over the head of the role this player speaks: [x], [y] is where its tip hangs, on a picture 800 wide. */
    fun arrow(c: Canvas, role: Int, x: Float, y: Float, t: Int) { val on = speaks(role, t); val s = if (on) 1.25f + .12f * sin(t * .012f) else 1f; val h = y.coerceAtLeast(74f * s) - (if (on) 10f * abs(sin(t * .006f)) else 0f)
        synchronized(p) { val w = 27f * s; path.reset(); path.moveTo(x, h); path.lineTo(x - w, h - 34f * s); path.lineTo(x - w * .42f, h - 34f * s); path.lineTo(x - w * .42f, h - 64f * s); path.lineTo(x + w * .42f, h - 64f * s); path.lineTo(x + w * .42f, h - 34f * s); path.lineTo(x + w, h - 34f * s); path.close()
            p.style = Paint.Style.STROKE; p.strokeWidth = 11f; p.color = C.INK; c.drawPath(path, p); p.strokeWidth = 5f; p.color = C.WHITE; c.drawPath(path, p); p.style = Paint.Style.FILL; p.color = parts[role].color; c.drawPath(path, p) } }

    fun nearest(tMs: Int) = Stills.reel(id)?.near(tMs) ?: -1
    /** Photo [i], if it is open already. */
    fun photo(c: Canvas, i: Int) { if (Stills.has(id, i)) Stills.photo(id, i)?.let { b -> synchronized(p) { to.set(0f, 0f, 800f, 600f); c.drawBitmap(b, null, to, p) } } else c.drawColor(NIGHT) }

    /** Only the photo nearest to [tMs], on 800 x 600; false where there is none. */
    fun photo(c: Canvas, tMs: Int, focus: Int): Boolean { val r = Stills.reel(id) ?: return false; val i = r.near(tMs); val b = Stills.photo(id, i) ?: return false; synchronized(p) { to.set(0f, 0f, 800f, 600f); c.drawBitmap(b, null, to, p) }
        if (focus in parts.indices) { val m = r.marks[i]; if (!m[focus * 2].isNaN()) arrow(c, focus, m[focus * 2] * 800, m[focus * 2 + 1] * 600, tMs) }; return true }

    override fun draw(c: Canvas, tMs: Int, mouths: FloatArray, focus: Int) {
        c.save(); c.clipRect(0f, 0f, 800f, 600f); if (!photo(c, tMs, -1)) c.drawColor(NIGHT)
        val s = 168f; val gap = 24f; var x = 400f - (parts.size * s + (parts.size - 1) * gap) / 2
        for ((r, v) in parts.withIndex()) { val m = mouths.getOrElse(r) { 0f }; val y = 600f - s * (.42f + .66f * up(r, tMs))
            synchronized(p) { p.style = Paint.Style.FILL; p.color = C.INK; c.drawCircle(x + s / 2, y + s / 2, s * .60f, p); p.color = v.color; c.drawCircle(x + s / 2, y + s / 2, s * .56f, p) }
            Puppet.draw(c, x + s * .04f, y + s * .02f, s * .92f, v.color, v.kind, m); if (r == focus) arrow(c, r, x + s / 2, y - 14f, tMs); x += s + gap }
        c.restore()
    }
    private companion object { val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { strokeJoin = Paint.Join.ROUND }; val path = android.graphics.Path(); val to = RectF() }
}

/**
 * Photos of the films acted in 3D, made by tools/glview/stills.sh: assets/films/ID/N.webp, and marks.txt with one line a photo:
 * its time in ms, then x and y of every role's head in thousandths of the picture, or - - while it is out of sight.
 */
object Stills {
    class Reel(val at: IntArray, val marks: Array<FloatArray>) { fun near(t: Int): Int { var n = 0; for (i in at.indices) if (abs(at[i] - t) < abs(at[n] - t)) n = i; return n } }
    private var assets: AssetManager? = null; private val reels = HashMap<String, Reel?>()
    private val kept = object : LinkedHashMap<String, Bitmap>(8, .75f, true) { override fun removeEldestEntry(e: MutableMap.MutableEntry<String, Bitmap>) = size > 8 }
    fun load(c: Context) { assets = c.applicationContext.assets }
    @Synchronized fun reel(id: String): Reel? { val a = assets ?: return null
        return reels.getOrPut(id) { try { val l = a.open("films/$id/marks.txt").bufferedReader().use { it.readLines() }.filter { it.isNotBlank() }.map { it.split(' ') }
            Reel(IntArray(l.size) { l[it][0].toInt() }, Array(l.size) { i -> FloatArray(l[i].size - 1) { l[i][it + 1].toFloatOrNull()?.div(1000) ?: Float.NaN } }) } catch (e: java.io.IOException) { null } } }
    /** The head of a role, cut out of one of the photos: films/ID/rN.webp. */
    fun head(id: String, role: Int): Bitmap? = try { assets?.open("films/$id/r$role.webp")?.use { BitmapFactory.decodeStream(it) } } catch (e: java.io.IOException) { null }
    fun has(id: String, i: Int) = synchronized(kept) { "$id/$i" in kept }
    fun photo(id: String, i: Int): Bitmap? { val a = assets ?: return null; val k = "$id/$i"
        synchronized(kept) { kept[k] }?.let { return it }
        return try { a.open("films/$k.webp").use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inScaled = false; inPreferredConfig = Bitmap.Config.RGB_565 }) }?.also { synchronized(kept) { kept[k] = it } } } catch (e: java.io.IOException) { null } }
}
