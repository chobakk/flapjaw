package com.flapjaw.game.stage

import android.opengl.GLES30 as G
import com.flapjaw.game.ui.C
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/** 4x4 by columns, as GL wants them: looking from [e] at [c]; frustum with the picture's middle moved to ([px], [py]) of the screen, -1..1. */
object Mat {
    private val a = FloatArray(16); private val b = FloatArray(16)
    fun camera(o: FloatArray, ex: Float, ey: Float, ez: Float, cx: Float, cy: Float, cz: Float, tall: Float, aspect: Float, near: Float, far: Float, px: Float = 0f, py: Float = 0f, a: FloatArray = this.a, b: FloatArray = this.b) {
        var fx = cx - ex; var fy = cy - ey; var fz = cz - ez; val l = sqrt(fx * fx + fy * fy + fz * fz); fx /= l; fy /= l; fz /= l
        val sl = sqrt(fx * fx + fz * fz); val sx = -fz / sl; val sz = fx / sl; val ux = -sz * fy; val uy = sz * fx - sx * fz; val uz = sx * fy
        a[0] = sx; a[4] = 0f; a[8] = sz; a[1] = ux; a[5] = uy; a[9] = uz; a[2] = -fx; a[6] = -fy; a[10] = -fz; a[3] = 0f; a[7] = 0f; a[11] = 0f; a[15] = 1f
        a[12] = -(sx * ex + sz * ez); a[13] = -(ux * ex + uy * ey + uz * ez); a[14] = fx * ex + fy * ey + fz * ez
        b.fill(0f); b[0] = 1 / (tall * aspect); b[5] = 1 / tall; b[8] = -px; b[9] = -py; b[10] = (far + near) / (near - far); b[11] = -1f; b[14] = 2 * far * near / (near - far)
        for (c in 0..3) for (r in 0..3) o[c * 4 + r] = b[r] * a[c * 4] + b[4 + r] * a[c * 4 + 1] + b[8 + r] * a[c * 4 + 2] + b[12 + r] * a[c * 4 + 3]
    }
}

/** Something to draw: a shape, where its bones are, and its paints. Rooms make theirs with Clay and add them to Engine.set. [shades]: throws a shadow. [clear]: mirrors the cast, the boards only. */
class Thing(val solid: Solid, val bones: Bones, val paints: FloatArray, val shades: Boolean = true, val clear: Boolean = false) { var array = 0; var buffers = IntArray(2); var seen = true }

/** Light on the stage. Colours are linear and may be far above 1. See uL in Shaders. */
class Lamps {
    val v = FloatArray(48)
    fun put(i: Int, x: Float, y: Float, z: Float, w: Float) { v[i * 4] = x; v[i * 4 + 1] = y; v[i * 4 + 2] = z; v[i * 4 + 3] = w }
    fun aim(i: Int, x: Float, y: Float, z: Float, w: Float) { val l = sqrt(x * x + y * y + z * z); put(i, x / l, y / l, z / l, w) }
    /** Colour from the palette, times how strong it is. */
    fun tint(i: Int, c: Int, k: Float, w: Float = 0f) = put(i, light(c, 16) * k, light(c, 8) * k, light(c, 0) * k, w)
}

/** How much a phone can take, best first: share of the screen drawn, longest short side, size of the shadow picture (0 = none), glow, mirrored cast in the boards. */
class Level(val share: Float, val cap: Int, val shade: Int, val glow: Boolean, val mirror: Boolean)

/**
 * Draws the theatre. GL thread only (or a test); knows nothing of Android but the GL numbers.
 * A frame: [step] moves time, [draw] does shadow picture, big picture (squeezed light, see Shaders), glow, last pass.
 */
class Engine(private val gl: Gl, private val shape: (Int) -> Solid?) {
    companion object {
        val LEVELS = arrayOf(Level(1f, 900, 1024, true, true), Level(.75f, 900, 1024, true, true), Level(.62f, 760, 1024, true, false), Level(.5f, 640, 512, true, false), Level(.4f, 560, 512, false, false), Level(.4f, 480, 0, false, false))
        private const val SQUARE = 128
        /** Room for one puppet to the side; its height with a hat on; how far back and up the next row stands; a step of the podium. */
        private const val GAP = 2.35f; private const val TALL = 3.75f; private const val DEEP = 1.7f; private const val RISE = 2.2f; private const val STEP = .55f
    }
    val lamps = Lamps(); private val risers = Rooms.risers(); val set = arrayListOf(risers); val cast = ArrayList<Actor>()
    private val leaving = ArrayList<Actor>(); private val shapes = arrayOfNulls<Thing>(8)
    var level = 1; set(v) { if (field != v) { field = v; targets() } }
    /** A cut-out on a clear background, for the sprites. */
    var cutout = false
    private var w = 1; private var h = 1; private var bw = 1; private var bh = 1; private var time = 0f
    private val see = FloatArray(16); private val lit = FloatArray(16); private val flip = FloatArray(16); private val spots = FloatArray(32); private val px = FloatArray(4)

    // ---- programs ----
    private class Prog(val id: Int) { val at = HashMap<String, Int>() }
    private lateinit var solid: Prog; private lateinit var shade: Prog; private lateinit var down: Prog; private lateinit var up: Prog; private lateinit var last: Prog
    private var empty = 0; private var noise = 0; private var format = G.GL_RGBA8
    private fun prog(v: String, f: String, vararg names: String): Prog {
        val p = gl.createProgram()
        for ((type, src) in arrayOf(G.GL_VERTEX_SHADER to v, G.GL_FRAGMENT_SHADER to f)) { val s = gl.createShader(type); gl.shaderSource(s, src); gl.compileShader(s); gl.shaderOk(s)?.let { error(it) }; gl.attachShader(p, s); gl.deleteShader(s) }
        gl.linkProgram(p); gl.programOk(p)?.let { error(it) }
        return Prog(p).apply { for (n in names) at[n] = gl.getUniformLocation(p, n) }
    }

    /** With a fresh GL context: everything from before is gone. Throws when the phone can't. */
    fun start() {
        for (t in set) t.array = 0; for (t in shapes) t?.array = 0; glow = null; rise = null; big = null; dark = null
        val more = gl.getString(G.GL_EXTENSIONS).orEmpty()
        format = if ("EXT_color_buffer_float" in more || "EXT_color_buffer_half_float" in more) G.GL_RGBA16F else G.GL_RGB10_A2
        solid = prog(Shaders.SOLID_V, Shaders.SOLID_F, "uSee", "uBone", "uBend", "uPaint", "uL", "uSpots", "uLit", "uNoise", "uShade"); shade = prog(Shaders.SHADE_V, Shaders.SHADE_F, "uSee", "uBone", "uBend")
        down = prog(Shaders.FULL_V, Shaders.DOWN_F, "uPic", "uPx"); up = prog(Shaders.FULL_V, Shaders.UP_F, "uPic", "uFine", "uPx"); last = prog(Shaders.FULL_V, Shaders.LAST_F, "uPic", "uGlow", "uNoise", "uPx", "uTint")
        empty = gl.genVertexArray(); noise = gl.genTexture(); gl.bindTexture(G.GL_TEXTURE_2D, noise)
        gl.texStorage2D(G.GL_TEXTURE_2D, 8, G.GL_RGBA8, SQUARE, SQUARE); gl.texSubImage2D(G.GL_TEXTURE_2D, SQUARE, SQUARE, G.GL_RGBA, G.GL_UNSIGNED_BYTE, grain); gl.generateMipmap(G.GL_TEXTURE_2D)
        param(G.GL_LINEAR_MIPMAP_LINEAR, G.GL_LINEAR, G.GL_REPEAT)
    }
    private fun param(min: Int, mag: Int, wrap: Int) { gl.texParameteri(G.GL_TEXTURE_2D, G.GL_TEXTURE_MIN_FILTER, min); gl.texParameteri(G.GL_TEXTURE_2D, G.GL_TEXTURE_MAG_FILTER, mag); gl.texParameteri(G.GL_TEXTURE_2D, G.GL_TEXTURE_WRAP_S, wrap); gl.texParameteri(G.GL_TEXTURE_2D, G.GL_TEXTURE_WRAP_T, wrap) }
    /** Soft noise that repeats: three octaves in every channel. */
    private val grain: ByteBuffer by lazy {
        val b = ByteBuffer.allocateDirect(SQUARE * SQUARE * 4).order(ByteOrder.nativeOrder()); val r = java.util.Random(7); val fs = arrayOf(16, 32, 64).map { n -> n to FloatArray(n * n * 4) { r.nextFloat() } }
        for (y in 0 until SQUARE) for (x in 0 until SQUARE) for (c in 0..3) { var s = 0f; var k = .5f
            for ((n, f) in fs) { val u = x * n / SQUARE.toFloat(); val v = y * n / SQUARE.toFloat(); val i = u.toInt(); val j = v.toInt(); val a = ease(0f, 1f, u - i); val d = ease(0f, 1f, v - j)
                fun g(p: Int, q: Int) = f[((q % n) * n + p % n) * 4 + c]
                s += k * mix(mix(g(i, j), g(i + 1, j), a), mix(g(i, j + 1), g(i + 1, j + 1), a), d); k *= .6f }
            b.put((((s / .98f - .5f) * 1.7f + .5f).coerceIn(0f, 1f) * 255).toInt().toByte()) }
        b.position(0); b
    }

    // ---- pictures to draw into ----
    private class Target(val buffer: Int, val color: Int, val depth: Int, val w: Int, val h: Int)
    private var big: Target? = null; private var dark: Target? = null; private var glow: Array<Target>? = null; private var rise: Array<Target>? = null
    private fun target(w: Int, h: Int, color: Boolean, depth: Boolean): Target {
        val f = gl.genFramebuffer(); gl.bindFramebuffer(G.GL_FRAMEBUFFER, f); var c = 0; var d = 0
        if (color) { c = gl.genTexture(); gl.bindTexture(G.GL_TEXTURE_2D, c); gl.texStorage2D(G.GL_TEXTURE_2D, 1, format, w, h); param(G.GL_LINEAR, G.GL_LINEAR, G.GL_CLAMP_TO_EDGE); gl.framebufferTexture2D(G.GL_FRAMEBUFFER, G.GL_COLOR_ATTACHMENT0, G.GL_TEXTURE_2D, c) }
        else gl.drawBuffer(intArrayOf(G.GL_NONE))
        if (depth) { d = gl.genTexture(); gl.bindTexture(G.GL_TEXTURE_2D, d); gl.texStorage2D(G.GL_TEXTURE_2D, 1, G.GL_DEPTH_COMPONENT24, w, h)
            val smooth = if (color) G.GL_NEAREST else G.GL_LINEAR; param(smooth, smooth, G.GL_CLAMP_TO_EDGE)
            if (!color) { gl.texParameteri(G.GL_TEXTURE_2D, G.GL_TEXTURE_COMPARE_MODE, G.GL_COMPARE_REF_TO_TEXTURE); gl.texParameteri(G.GL_TEXTURE_2D, G.GL_TEXTURE_COMPARE_FUNC, G.GL_LEQUAL) }
            gl.framebufferTexture2D(G.GL_FRAMEBUFFER, G.GL_DEPTH_ATTACHMENT, G.GL_TEXTURE_2D, d) }
        return Target(f, c, d, w, h)
    }
    private fun drop(t: Target?) { if (t == null) return; gl.deleteFramebuffer(t.buffer); if (t.color != 0) gl.deleteTexture(t.color); if (t.depth != 0) gl.deleteTexture(t.depth) }
    fun resize(w: Int, h: Int) { this.w = maxOf(1, w); this.h = maxOf(1, h); targets() }
    private fun targets() {
        drop(big); drop(dark); glow?.forEach { drop(it) }; rise?.forEach { drop(it) }; big = null; dark = null; glow = null; rise = null
        val l = LEVELS[level]; val s = minOf(l.share, l.cap / minOf(w, h).toFloat(), 2048f / maxOf(w, h)); bw = maxOf(8, (w * s).toInt()); bh = maxOf(8, (h * s).toInt())
        // The slowest phones, and those that refuse, get ten bits or eight instead of sixteen
        if (level >= 3 && format == G.GL_RGBA16F) format = G.GL_RGB10_A2
        if (cutout) format = G.GL_RGBA16F
        while (true) {
            big = target(bw, bh, color = true, depth = true)
            if (gl.checkFramebufferStatus(G.GL_FRAMEBUFFER) == G.GL_FRAMEBUFFER_COMPLETE) break
            drop(big); format = when (format) { G.GL_RGBA16F -> G.GL_RGB10_A2; G.GL_RGB10_A2 -> G.GL_RGBA8; else -> error("no picture to draw into") }
        }
        // Without shadows still one dot: the shader has to have something to look at
        dark = target(maxOf(1, l.shade), maxOf(1, l.shade), color = false, depth = true)
        fun small(k: Int) = target(maxOf(2, bw / k), maxOf(2, bh / k), color = true, depth = false)
        if (l.glow) { glow = Array(5) { small(4 shl it) }; rise = Array(4) { small(4 shl it) } }
    }

    // ---- the cast ----
    private var now = Show(Place.FOYER, C.MUSTARD)
    /** Where on the screen the cast belongs: middle and half size, -1..1, y up. */
    private val spot = Array(4) { Spring(floatArrayOf(0f, -.25f, .9f, .5f)[it], 7f, 1f) }
    private val eye = Array(3) { Spring(floatArrayOf(0f, 2f, 16f)[it], 5f, 1f) }; private var wide = 1f; private var tall = 1f; private var fresh = true
    private val tan = tan(.30f)

    fun show(s: Show) {
        now = s
        val old = ArrayList(cast); cast.clear()
        for ((i, d) in s.cast.take(8).withIndex()) {
            val a = old.firstOrNull { it.color == d.color && it.kind == d.kind }?.also { old.remove(it) } ?: Actor(d.color, d.kind, d.kind + i * 3).apply { drop(1.4f + i * .55f); x.x = 99f }
            a.mood = d.mood; cast.add(a)
        }
        for (a in old) { a.here.to = 0f; leaving.add(a) }
        arrange()
    }
    private var rows = 1
    private fun arrange() {
        val s = now
        val n = cast.size; if (n == 0) return
        val aspect = spot[2].to * w / (spot[3].to * h).coerceAtLeast(.01f); val podium = s.cast.any { it.step > 0 }
        // As many rows as make the puppets biggest
        rows = if (podium) 1 else (1..3).maxByOrNull { r -> val c = ceil(n / r.toFloat()); minOf(aspect / (c * GAP + .5f), 1 / (TALL + (r - 1) * RISE)) }!!.let { if (it > 1 && n <= 3 && aspect > n * .5f) 1 else it }
        val per = ceil(n / rows.toFloat()).toInt(); var i = 0
        for (r in 0 until rows) { val here = if (r == rows - 1) n - i else minOf(per, n - i)
            for (c in 0 until here) { val a = cast[i]; a.alone = n == 1; a.x.to = (c - (here - 1) / 2f) * GAP; a.z.to = -r * DEEP; a.floor.to = r * RISE + s.cast[i].step * STEP; a.turned = -a.x.to * .06f
                if (a.x.x > 90) { a.x.jump(a.x.to); a.z.jump(a.z.to); a.floor.jump(a.floor.to) }; i++ } }
        wide = ((per - 1) * GAP + 2.9f) / 2; tall = (TALL + (rows - 1) * RISE + if (podium) s.cast.maxOf { it.step } * STEP else 0f) / 2
    }
    /** The empty view in the page, in screen shares: middle x, y and half width, height, -1..1 with y up. */
    fun aim(x: Float, y: Float, hw: Float, hh: Float) { spot[0].to = x; spot[1].to = y; spot[2].to = hw.coerceIn(.08f, 1.5f); spot[3].to = hh.coerceIn(.08f, 1.5f); if (fresh) for (q in spot) q.jump(q.to); arrange() }

    /** The puppet at a spot on the screen, -1..1; it jumps. */
    fun poke(px: Float, py: Float): Boolean {
        var best: Actor? = null; var near = .9f
        for (a in cast) { val x = a.x.x; val y = a.floor.x + 1.7f; val z = a.z.x; val cw = see[3] * x + see[7] * y + see[11] * z + see[15]; if (cw <= 0) continue
            val sx = (see[0] * x + see[4] * y + see[8] * z + see[12]) / cw - px; val sy = (see[1] * x + see[5] * y + see[9] * z + see[13]) / cw - py; val u = 1.7f * see[5] / cw // height of half a puppet
            val d = sqrt(sx * sx * (w / h.toFloat()).let { it * it } + sy * sy * .5f) / u; if (d < near) { near = d; best = a } }
        best?.poke(); return best != null
    }

    /** Time goes on by [dt] seconds; a calm show jumps to its settled picture instead. [jaws] holds an opening for each puppet, below 0 = its mood decides. */
    fun step(dt: Float, jaws: FloatArray?) {
        val calm = now.calm; if (!calm) time += dt; val d = dt.coerceIn(0f, .05f); fresh = false
        for (i in 0 until cast.size) { val a = cast[i]; a.open = jaws?.get(i) ?: -1f; if (shape(a.kind) == null) a.drop(1.4f + i * .55f); if (calm) a.freeze() else a.step(dt) }
        var i = leaving.size; while (--i >= 0) { val a = leaving[i]; a.step(dt); if (calm || a.here.x < .02f) leaving.removeAt(i) }
        if (calm) { for (q in spot) q.jump(q.to) } else for (q in spot) q.step(d)
        // Far enough away for the whole cast to fit its frame
        val far = maxOf(tall / (tan * spot[3].x), wide / (tan * w / h * spot[2].x)) + 1.2f
        eye[0].to = 0f; eye[1].to = tall * .92f + far * .085f; eye[2].to = far; if (calm || first) { for (q in eye) q.jump(q.to); first = false } else for (q in eye) q.step(d)
        look()
    }
    private var first = true
    private fun look() {
        val e = lamps; val far = eye[2].x
        Mat.camera(see, eye[0].x, eye[1].x, far, 0f, tall - .1f, -.3f * (rows - 1) * DEEP, tan, w / h.toFloat(), 1f, far + 24f, spot[0].x, spot[1].x)
        light(e)
    }
    /** Shows only the head of [a] in a square 3.5 units wide with the mouth 1.2 above its bottom; see Actor.face. Then [draw]. */
    fun portrait(a: Actor) {
        cast.clear(); cast.add(a); tall = 1.6f; wide = 1.6f; eye[0].jump(0f); eye[1].jump(2.0f); eye[2].jump(15f)
        Mat.camera(see, 0f, 2f, 15f, 0f, .55f, 0f, 1.75f / 15.07f, 1f, 5f, 30f); now = Show(Place.FOYER, C.WHITE); light(lamps)
    }
    /** Light for the room in front. The key lamp hangs in the gallery on the left; the page's colour glows from the sides. */
    private fun light(e: Lamps) {
        val reach = maxOf(wide, tall) + 1f; val k = maxOf(1f, reach / 3.4f); val kx = -4.4f * k; val ky = tall + 7.6f * k; val kz = 10.5f * k // hangs further away for a bigger cast
        e.put(0, eye[0].x, eye[1].x, eye[2].x, time); e.put(1, kx, ky, kz, if (LEVELS[level].shade > 0) 1f else 0f)
        val l = sqrt(kx * kx + (ky - tall) * (ky - tall) + kz * kz); val half = reach / l
        e.put(2, 2.08f, 1.74f, 1.36f, cos(half * .62f)); e.aim(3, -kx, tall - ky, -kz, cos(half * 1.75f))
        e.aim(4, -.95f, .42f, -.42f, 2.1f); e.tint(5, now.color, 2.0f); v3(e, 5, .35f)
        e.aim(6, .95f, .55f, -.50f, 1.8f); e.put(7, .85f, 1.0f, 2.7f, 0f)
        e.put(8, .115f, .105f, .22f, 0f); e.put(9, .15f, .055f, .045f, 0f); e.aim(10, .85f, .15f, .6f, 0f); e.put(11, .20f, .15f, .22f, 0f)
        Mat.camera(lit, kx, ky, kz, 0f, tall, -.5f * (rows - 1) * DEEP, reach * 1.35f / l, 1f, l * .3f, l + reach * 2 + 9f)
    }
    private fun v3(e: Lamps, i: Int, white: Float) { for (k in 0..2) e.v[i * 4 + k] += white }

    // ---- drawing ----
    private fun upload(t: Thing) {
        t.array = gl.genVertexArray(); gl.bindVertexArray(t.array); t.buffers[0] = gl.genBuffer(); t.buffers[1] = gl.genBuffer()
        gl.bindBuffer(G.GL_ARRAY_BUFFER, t.buffers[0]); gl.bufferData(G.GL_ARRAY_BUFFER, t.solid.corners, G.GL_STATIC_DRAW); gl.bindBuffer(G.GL_ELEMENT_ARRAY_BUFFER, t.buffers[1]); gl.bufferData(G.GL_ELEMENT_ARRAY_BUFFER, t.solid.faces, G.GL_STATIC_DRAW)
        for (i in 0..2) gl.enableVertexAttribArray(i)
        gl.vertexAttribPointer(0, 3, G.GL_FLOAT, false, 24, 0); gl.vertexAttribPointer(1, 4, G.GL_SHORT, true, 24, 12); gl.vertexAttribIPointer(2, 4, G.GL_UNSIGNED_BYTE, 24, 20); gl.bindVertexArray(0)
    }
    private fun put(p: Prog, t: Thing, bones: Bones, paints: FloatArray?) {
        if (t.array == 0) upload(t)
        gl.uniform4fv(p.at.getValue("uBone"), bones.n.coerceAtMost(BONES) * 3, bones.m); gl.uniform4fv(p.at.getValue("uBend"), bones.n.coerceAtMost(BONES), bones.bend)
        if (paints != null) gl.uniform4fv(p.at.getValue("uPaint"), paints.size / 4, paints)
        gl.bindVertexArray(t.array); gl.drawElements(G.GL_TRIANGLES, t.solid.count, G.GL_UNSIGNED_SHORT, 0)
    }
    private fun puppets(p: Prog, paint: Boolean) { for (i in 0 until cast.size + leaving.size) { val a = if (i < cast.size) cast[i] else leaving[i - cast.size]
        val t = shapes[a.kind] ?: Thing(shape(a.kind) ?: continue, a.bones, a.paints).also { shapes[a.kind] = it }
        put(p, t, a.bones, if (paint) a.paints else null) } }
    private fun texture(p: Prog, name: String, unit: Int, t: Int) { gl.activeTexture(G.GL_TEXTURE0 + unit); gl.bindTexture(G.GL_TEXTURE_2D, t); gl.uniform1i(p.at.getValue(name), unit) }
    private fun into(t: Target?, w: Int = this.w, h: Int = this.h) { gl.bindFramebuffer(G.GL_FRAMEBUFFER, t?.buffer ?: 0); gl.viewport(0, 0, t?.w ?: w, t?.h ?: h) }
    private fun px(p: Prog, a: Float, b: Float, c: Float, d: Float) { px[0] = a; px[1] = b; px[2] = c; px[3] = d; gl.uniform4fv(p.at.getValue("uPx"), 1, px) }
    private fun cover() { gl.bindVertexArray(empty); gl.drawArrays(G.GL_TRIANGLES, 0, 3) }
    private val onlyDepth = intArrayOf(G.GL_DEPTH_ATTACHMENT)

    fun draw() {
        val big = big ?: return
        for (i in 0 until cast.size) cast[i].pose(); for (i in 0 until leaving.size) leaving[i].pose()
        for (i in 0 until 16) { val a = if (i % 8 < cast.size) cast[i % 8] else null; val b = risers.bones; b.reset(i); if (a != null && a.floor.x > .12f) { b.move(i, a.x.x, a.floor.x, a.z.x); val k = a.here.x.coerceAtLeast(.001f); b.size(i, k, if (i < 8) a.floor.x else 1f, k) } else b.size(i, 0f) }
        spots.fill(0f); for (i in 0 until cast.size) { val a = cast[i]; spots[i * 4] = a.x.x; spots[i * 4 + 1] = a.z.x + .05f; spots[i * 4 + 2] = .80f; spots[i * 4 + 3] = if (a.floor.x > .1f) 0f else .72f / (1 + a.height * 2.5f) * a.here.x.coerceIn(0f, 1f) }
        gl.enable(G.GL_DEPTH_TEST); gl.enable(G.GL_CULL_FACE); gl.disable(G.GL_BLEND); gl.depthMask(true); gl.cullFace(G.GL_BACK)
        dark?.let { d -> if (d.w == 1) return@let; into(d); gl.clear(G.GL_DEPTH_BUFFER_BIT); gl.useProgram(shade.id); gl.uniformMatrix4fv(shade.at.getValue("uSee"), lit)
            gl.enable(G.GL_POLYGON_OFFSET_FILL); gl.polygonOffset(2f, 3f)
            for (i in 0 until set.size) { val t = set[i]; if (t.shades && t.seen) put(shade, t, t.bones, null) }; puppets(shade, false); gl.disable(G.GL_POLYGON_OFFSET_FILL) }
        into(big); if (cutout) gl.clearColor(0f, 0f, 0f, 0f) else gl.clearColor(.30f, .05f, .07f, 1f); gl.clear(G.GL_COLOR_BUFFER_BIT or G.GL_DEPTH_BUFFER_BIT)
        gl.useProgram(solid.id); gl.uniformMatrix4fv(solid.at.getValue("uSee"), see); gl.uniformMatrix4fv(solid.at.getValue("uLit"), lit); gl.uniform4fv(solid.at.getValue("uL"), 12, lamps.v); gl.uniform4fv(solid.at.getValue("uSpots"), 8, spots)
        texture(solid, "uNoise", 0, noise); texture(solid, "uShade", 1, dark?.depth ?: 0)
        val mirror = !cutout && LEVELS[level].mirror
        if (mirror) { // The cast upside down under the boards, which are then laid over it half clear
            for (i in 0..15) flip[i] = if (i / 4 == 1) -see[i] else see[i]
            gl.uniformMatrix4fv(solid.at.getValue("uSee"), flip); gl.cullFace(G.GL_FRONT); puppets(solid, true); put(solid, risers, risers.bones, risers.paints); gl.cullFace(G.GL_BACK); gl.uniformMatrix4fv(solid.at.getValue("uSee"), see)
        }
        puppets(solid, true)
        if (!cutout) for (i in 0 until set.size) { val t = set[i]; if (!t.seen) continue; if (t.clear && mirror) { gl.enable(G.GL_BLEND); gl.blendFunc(G.GL_SRC_ALPHA, G.GL_ONE_MINUS_SRC_ALPHA) }; put(solid, t, t.bones, t.paints); if (t.clear) gl.disable(G.GL_BLEND) }
        gl.invalidateFramebuffer(G.GL_FRAMEBUFFER, onlyDepth)
        gl.disable(G.GL_DEPTH_TEST); gl.disable(G.GL_CULL_FACE); val soft = glow; val rise = rise
        if (soft != null && rise != null && !cutout) {
            gl.useProgram(down.id); var from = big
            for (i in soft.indices) { val t = soft[i]; into(t); texture(down, "uPic", 0, from.color); px(down, 1f / from.w, 1f / from.h, if (i == 0) 1.3f else 0f, 0f); cover(); from = t }
            gl.useProgram(up.id); for (i in 3 downTo 0) { into(rise[i]); texture(up, "uPic", 0, from.color); texture(up, "uFine", 1, soft[i].color); px(up, 1f / from.w, 1f / from.h, 0f, .85f); cover(); from = rise[i] }
        }
        into(null); gl.useProgram(last.id); texture(last, "uPic", 0, big.color); texture(last, "uGlow", 1, rise?.get(0)?.color ?: big.color); texture(last, "uNoise", 2, noise)
        px(last, 1f / big.w, 1f / big.h, if (soft != null && !cutout) .045f else 0f, if (cutout) 1f else 0f)
        px[0] = 1f; px[1] = 1.0f; px[2] = time; px[3] = 0f; gl.uniform4fv(last.at.getValue("uTint"), 1, px); cover(); gl.bindVertexArray(0)
    }

    /** After [draw]: did anything reach the screen? A column through the middle that is all black means the phone only pretends. */
    fun blank(): Boolean {
        val n = minOf(h, 512); val b = ByteBuffer.allocateDirect(n * 4); gl.readPixels(w / 2, (h - n) / 2, 1, n, b)
        return (0 until n * 4).none { it % 4 != 3 && b.get(it).toInt() != 0 }
    }
}

/** Watches how long frames take and says which of Engine.LEVELS to use. [best] is the longest a good frame takes, in seconds. */
class Pace(private val best: Float) {
    var level = 1; private set
    private var frames = -20; private var slow = 0; private var good = 0; private var top = 0
    /** Loading, a new page: don't judge the next frames. */
    fun rest() { frames = -20; slow = 0 }
    /** True when [level] changed. */
    fun frame(dt: Float): Boolean {
        if (frames++ < 0) return false
        if (dt > best * 1.35f) slow++
        if (frames < 45) return false
        val bad = slow > 16; val fine = slow <= 2; rest()
        if (bad) { good = 0; if (level == Engine.LEVELS.size - 1) return false; top = level + 1; level++; return true }
        good = if (fine) good + 1 else 0
        // A level that was too much once is not tried again
        if (good < 8 || level <= top) return false
        good = 0; level--; return true
    }
}
