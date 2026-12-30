package com.flapjaw.game.stage

import android.opengl.GLES30 as G
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/** A shape on the graphics chip. Several props may share one. */
class Mesh(val solid: Solid) { internal var array = 0; internal val buffers = IntArray(2) }

/** Something on the set of a film. [shades]: throws a shadow. [glass]: drawn last and seen through, see Lens.GLASS. [grain]: finer clay for big things, so that they look big. */
class Prop(val mesh: Mesh, val bones: Bones, val paints: FloatArray, val shades: Boolean = true, val glass: Boolean = false, val grain: Float = 1f) {
    constructor(solid: Solid, bones: Int, paints: FloatArray, shades: Boolean = true, glass: Boolean = false, grain: Float = 1f) : this(Mesh(solid), Bones(bones), paints, shades, glass, grain)
    var seen = true
}

/** Smoke, sparks, rings and streaks of one frame, in any order; the projector sorts them. Say them again in every frame. */
class Puffs {
    internal val v = FloatArray(MAX * 12); internal var n = 0; private val far = FloatArray(MAX); internal val order = IntArray(MAX)
    fun clear() { n = 0 }
    /** [kind] SMOKE, GLOW, RING or STREAK; [soft] 0 crisp cotton .. 1 fog, or how thick a ring is; [seed] makes them differ; streaks reach by [dx], [dy], [dz]. */
    fun add(kind: Float, x: Float, y: Float, z: Float, size: Float, color: Int, bright: Float, alpha: Float, seed: Float = 0f, soft: Float = .3f, dx: Float = 0f, dy: Float = 0f, dz: Float = 0f) {
        if (n == MAX || alpha <= .004f || size <= 0f) return
        val o = n++ * 12; v[o] = x; v[o + 1] = y; v[o + 2] = z; v[o + 3] = size
        for (k in 0..2) v[o + 4 + k] = light(color, 16 - k * 8) * bright; v[o + 7] = alpha.coerceAtMost(1f)
        v[o + 8] = kind + soft.coerceIn(0f, .99f); v[o + 9] = dx; v[o + 10] = dy; v[o + 11] = if (kind == STREAK) dz else seed
    }
    internal fun sort(ex: Float, ey: Float, ez: Float) { for (i in 0 until n) { val o = i * 12; val a = v[o] - ex; val b = v[o + 1] - ey; val c = v[o + 2] - ez; val d = a * a + b * b + c * c
        far[i] = d; var j = i; while (j > 0 && far[order[j - 1]] < d) { order[j] = order[j - 1]; j-- }; order[j] = i } }
    companion object { const val MAX = 320; const val SMOKE = 0f; const val GLOW = 1f; const val RING = 2f; const val STREAK = 3f }
}

/** All that makes one picture of a film but the things themselves. Films fill it again for every frame; [clear] puts calm values in. */
class Frame {
    // ---- the camera: where it is, what it looks at, half the height it sees at one unit away (a tangent; .2 tele, .45 wide), tilt in radians
    val eye = FloatArray(3); val at = FloatArray(3); var lens = .3f; var tilt = 0f; var near = .5f; var far = 400f
    /** Sharp at this distance; [blur] is how big far points of light get, in shares of the picture's height. */
    var focus = 10f; var blur = 0f
    // ---- light, air and sky
    val lamps = Lamps(); val lit = FloatArray(16); internal var texel = .02f
    private val m1 = FloatArray(16); private val m2 = FloatArray(16); val air = FloatArray(32); val sky = FloatArray(28); val puffs = Puffs(); val balls = FloatArray(BALLS * 4); private var nb = 0
    // ---- the last pass: 1 = black, 1 = white, a jolt outwards from the middle, shade at the edges, exposure, colours 1 = as they are
    var fade = 0f; var flash = 0f; var blast = 0f; var edge = 1f; var exposure = 1f; var vivid = 1.1f; var glow = .06f; val grade = floatArrayOf(1f, 1f, 1f)
    /** From here on for the projector: the camera's own axes. */
    val right = FloatArray(3); val up = FloatArray(3); val ahead = FloatArray(3)

    fun clear() { lens = .3f; tilt = 0f; near = .5f; far = 400f; focus = 10f; blur = 0f; air.fill(0f); puffs.clear(); balls.fill(0f); nb = 0; fade = 0f; flash = 0f; blast = 0f; edge = 1f; exposure = 1f; vivid = 1.1f; glow = .06f; grade.fill(1f) }
    fun look(ex: Float, ey: Float, ez: Float, x: Float, y: Float, z: Float, lens: Float) { eye[0] = ex; eye[1] = ey; eye[2] = ez; at[0] = x; at[1] = y; at[2] = z; this.lens = lens; focus = gap(eye, at) }
    private fun gap(a: FloatArray, b: FloatArray): Float { var s = 0f; for (k in 0..2) s += (a[k] - b[k]) * (a[k] - b[k]); return sqrt(s) }

    /** The main lamp shines from the first point at the second and throws the shadows within [reach] around it. Tight reach = crisp shadows. */
    fun key(x: Float, y: Float, z: Float, tx: Float, ty: Float, tz: Float, reach: Float, color: Int, k: Float, cone: Float = 3f) {
        val dx = tx - x; val dy = ty - y; val dz = tz - z; val l = sqrt(dx * dx + dy * dy + dz * dz); val e = lamps
        e.put(1, x, y, z, 1f); e.tint(2, color, k, cos((reach / l * cone * .7f).coerceAtMost(1.4f))); e.aim(3, dx, dy, dz, cos((reach / l * cone).coerceAtMost(1.5f)))
        Mat.camera(lit, x, y, z, tx, ty, tz, reach / l, 1f, maxOf(.1f, l - reach * 3f), l + reach * 3f, a = m1, b = m2); texel = reach * 2 / 1024f
    }
    /** Light along the edges, from the left (4) or right (6) behind; [wide] small = far around the shape. */
    fun rim(i: Int, x: Float, y: Float, z: Float, color: Int, k: Float, wide: Float = 2f) { lamps.aim(i, x, y, z, wide); lamps.tint(i + 1, color, k) }
    fun soft(above: Int, ka: Float, below: Int, kb: Float, x: Float, y: Float, z: Float, fill: Int, kf: Float) { lamps.tint(8, above, ka); lamps.tint(9, below, kb); lamps.aim(10, x, y, z, 0f); lamps.tint(11, fill, kf) }
    /** Lamps that hang in the set, 0 or 1; [reach]: half as bright there. */
    fun lamp(i: Int, x: Float, y: Float, z: Float, reach: Float, color: Int, k: Float) { val o = 8 + i * 8; air[o] = x; air[o + 1] = y; air[o + 2] = z; air[o + 3] = reach; for (c in 0..2) air[o + 4 + c] = light(color, 16 - c * 8) * k }
    /** [thin] > 0: lies on the ground in slow banks, thick up to [top], thinner the faster [thin] is above; [rest] of it hangs everywhere. */
    fun fog(color: Int, bright: Float, from: Float, thick: Float, top: Float = 0f, thin: Float = 0f, rest: Float = 0f) { for (c in 0..2) air[c] = light(color, 16 - c * 8) * bright; air[3] = thick; air[4] = from; air[5] = top; air[6] = thin; air[7] = rest }
    /** Something round that keeps light away from what is near it, like a body from the floor it stands on. */
    fun ball(x: Float, y: Float, z: Float, r: Float) { if (nb < BALLS) { val o = nb++ * 4; balls[o] = x; balls[o + 1] = y; balls[o + 2] = z; balls[o + 3] = r } }
    /** Paints the sky: 0 zenith + stars, 1 horizon + how high it reaches, 2 below, 5/6 clouds; [a] as each says. */
    fun sky(i: Int, color: Int, k: Float, a: Float) { for (c in 0..2) sky[i * 4 + c] = light(color, 16 - c * 8) * k; sky[i * 4 + 3] = a }
    fun sun(x: Float, y: Float, z: Float, size: Float, color: Int, k: Float, halo: Float) { val l = sqrt(x * x + y * y + z * z); sky[12] = x / l; sky[13] = y / l; sky[14] = z / l; sky[15] = cos(size); sky(4, color, k, halo) }

    /** Works out the axes and the matrix, [aspect] = width by height. Wider pictures than 4:3 show more at the sides and a little less above and below. */
    internal fun aim(see: FloatArray, aspect: Float): Float {
        for (k in 0..2) ahead[k] = at[k] - eye[k]; norm(ahead)
        val hx = -ahead[2]; val hz = ahead[0]; val hl = sqrt(hx * hx + hz * hz).coerceAtLeast(1e-5f); val sx = hx / hl; val sz = hz / hl
        val ux = -sz * ahead[1]; val uy = sz * ahead[0] - sx * ahead[2]; val uz = sx * ahead[1]; val c = cos(tilt); val s = sin(tilt)
        right[0] = sx * c + ux * s; right[1] = uy * s; right[2] = sz * c + uz * s; up[0] = ux * c - sx * s; up[1] = uy * c; up[2] = uz * c - sz * s
        val tall = lens * (4 / 3f / maxOf(4 / 3f, aspect)).let { sqrt(sqrt(it)) }; val a = (far + near) / (near - far); val b = 2 * far * near / (near - far)
        for (k in 0..2) { see[k * 4] = right[k] / (tall * aspect); see[k * 4 + 1] = up[k] / tall; see[k * 4 + 2] = -ahead[k] * a; see[k * 4 + 3] = ahead[k] }
        see[12] = -dot(right, eye) / (tall * aspect); see[13] = -dot(up, eye) / tall; see[14] = dot(ahead, eye) * a + b; see[15] = -dot(ahead, eye); return tall
    }
    private fun dot(a: FloatArray, b: FloatArray) = a[0] * b[0] + a[1] * b[1] + a[2] * b[2]
    private fun norm(a: FloatArray) { val l = sqrt(dot(a, a)); for (k in 0..2) a[k] /= l }
    companion object { const val BALLS = 10 }
}

/** A film running in a page: the page says when, where and who speaks, the GL thread draws. Written by one thread, read by the other. */
class Showing(val play: Play, val roles: Int) {
    @Volatile var ms = 0
    val jaws = FloatArray(8)
    /** The empty view in pixels of the window: left, top, width, height, and the part of it that isn't scrolled away. */
    @Volatile var place = IntArray(8)
    /** Where each role's head is: x, y in shares of the picture, y down; NaN = out of sight. */
    val marks = FloatArray(16) { Float.NaN }
    /** Runs once on the GL thread, after the first picture. */
    var onFirst: (() -> Unit)? = null
}

/**
 * Draws films that are acted in 3D, into the place the page keeps empty, with the theatre around it. GL thread only.
 * Puppets and sets go through the puppets' own shader with a few lines added (Lens.film), then come glass, smoke and sky, a lens that is sharp at one distance, and the last pass.
 */
class Projector(private val gl: Gl, private val shape: (Int) -> Solid?) {
    @Volatile var showing: Showing? = null; private set
    private val frame = Frame()
    private class Prog(val id: Int, val at: IntArray)
    private lateinit var solid: Prog; private lateinit var shade: Prog; private lateinit var sky: Prog; private lateinit var puff: Prog; private lateinit var down: Prog; private lateinit var up: Prog
    private lateinit var half: Prog; private lateinit var bokeh: Prog; private lateinit var last: Prog; private lateinit var back: Prog
    private var empty = 0; private var noise = 0; private val see = FloatArray(16); private val u = FloatArray(16); private val some = FloatArray(BATCH * 12)
    private val meshes = arrayOfNulls<Mesh>(8); private val sent = ArrayList<Mesh>()

    /** Everything on the chip is gone. */
    fun lost() { made = 0; for (m in sent) m.array = 0; sent.clear(); big = null; dark = null; glow = null; rise = null; soft = null; hazy = null; house = 0; size = 0 }

    private var made = 0; private var wanted = false
    /** A film is coming: its shaders are made ahead, see [warm]. */
    fun want() { wanted = true }
    /** Makes the next one of the shaders, like Engine.warm. False once all are there, or while no film is wanted. */
    fun warm(): Boolean { if (!wanted && showing == null) return false; return more() }
    /** Another film, or none: lets go of what the last one had on the chip. */
    fun put(s: Showing?) {
        for (m in sent) { gl.deleteVertexArray(m.array); gl.deleteBuffer(m.buffers[0]); gl.deleteBuffer(m.buffers[1]); m.array = 0 }; sent.clear()
        showing = s; stale = true; if (s == null) { free(); if (house != 0) gl.deleteTexture(house); house = 0 }
    }

    private fun prog(v: String, f: String, vararg names: String): Prog {
        val p = gl.createProgram()
        for ((type, src) in arrayOf(G.GL_VERTEX_SHADER to v, G.GL_FRAGMENT_SHADER to f)) { val s = gl.createShader(type); gl.shaderSource(s, src); gl.compileShader(s); gl.shaderOk(s)?.let { error(it) }; gl.attachShader(p, s); gl.deleteShader(s) }
        gl.linkProgram(p); gl.programOk(p)?.let { error(it) }
        return Prog(p, IntArray(names.size) { gl.getUniformLocation(p, names[it]) })
    }
    private fun more(): Boolean { val full = Shaders.FULL_V
        when (made) {
            0 -> solid = prog(Shaders.SOLID_V, Lens.film, "uSee", "uBone", "uBend", "uPaint", "uL", "uLit", "uNoise", "uShade", "uAir", "uBalls")
            1 -> shade = prog(Shaders.SHADE_V, Shaders.SHADE_F, "uSee", "uBone", "uBend")
            2 -> sky = prog(full, Lens.SKY, "uSky", "uRay", "uNoise")
            3 -> puff = prog(Lens.PUFF_V, Lens.PUFF_F, "uSee", "uP", "uAxis", "uNoise", "uSun")
            4 -> down = prog(full, Shaders.DOWN_F, "uPic", "uPx")
            5 -> up = prog(full, Shaders.UP_F, "uPic", "uFine", "uPx")
            6 -> half = prog(full, Lens.HALF, "uPic", "uDeep", "uPx", "uLens")
            7 -> bokeh = prog(full, Lens.BOKEH, "uPic", "uPx")
            8 -> last = prog(full, Lens.LAST, "uPic", "uGlow", "uSoft", "uDeep", "uNoise", "uPx", "uTint", "uLens", "uGrade", "uJolt")
            9 -> { back = prog(full, Lens.HOUSE, "uPic", "uGlow", "uBox", "uTint"); rest() }
            else -> return false
        }
        made++; return true
    }
    private fun rest() {
        empty = gl.genVertexArray(); noise = gl.genTexture(); gl.bindTexture(G.GL_TEXTURE_2D, noise); val n = 128
        gl.texStorage2D(G.GL_TEXTURE_2D, 8, G.GL_RGBA8, n, n); gl.texSubImage2D(G.GL_TEXTURE_2D, n, n, G.GL_RGBA, G.GL_UNSIGNED_BYTE, Lens.grain); gl.generateMipmap(G.GL_TEXTURE_2D); param(G.GL_LINEAR_MIPMAP_LINEAR, G.GL_LINEAR, G.GL_REPEAT)
        format = if (gl.getString(G.GL_EXTENSIONS).orEmpty().let { "EXT_color_buffer_float" in it || "EXT_color_buffer_half_float" in it }) G.GL_RGBA16F else G.GL_RGB10_A2
    }
    private fun start() { while (more()); }
    private fun param(min: Int, mag: Int, wrap: Int) { val t = G.GL_TEXTURE_2D; gl.texParameteri(t, G.GL_TEXTURE_MIN_FILTER, min); gl.texParameteri(t, G.GL_TEXTURE_MAG_FILTER, mag); gl.texParameteri(t, G.GL_TEXTURE_WRAP_S, wrap); gl.texParameteri(t, G.GL_TEXTURE_WRAP_T, wrap) }

    // ---- pictures to draw into ----
    private class Target(val buffer: Int, val color: Int, val depth: Int, val w: Int, val h: Int)
    private var format = 0; private var size = 0; private var big: Target? = null; private var dark: Target? = null; private var glow: Array<Target>? = null; private var rise: Array<Target>? = null; private var soft: Target? = null; private var hazy: Target? = null
    private fun target(w: Int, h: Int, color: Boolean, depth: Boolean): Target {
        val f = gl.genFramebuffer(); gl.bindFramebuffer(G.GL_FRAMEBUFFER, f); var c = 0; var d = 0; val t = G.GL_TEXTURE_2D
        if (color) { c = gl.genTexture(); gl.bindTexture(t, c); gl.texStorage2D(t, 1, format, w, h); param(G.GL_LINEAR, G.GL_LINEAR, G.GL_CLAMP_TO_EDGE); gl.framebufferTexture2D(G.GL_FRAMEBUFFER, G.GL_COLOR_ATTACHMENT0, t, c) } else gl.drawBuffer(intArrayOf(G.GL_NONE))
        if (depth) { d = gl.genTexture(); gl.bindTexture(t, d); gl.texStorage2D(t, 1, G.GL_DEPTH_COMPONENT24, w, h); val s = if (color) G.GL_NEAREST else G.GL_LINEAR; param(s, s, G.GL_CLAMP_TO_EDGE)
            if (!color) { gl.texParameteri(t, G.GL_TEXTURE_COMPARE_MODE, G.GL_COMPARE_REF_TO_TEXTURE); gl.texParameteri(t, G.GL_TEXTURE_COMPARE_FUNC, G.GL_LEQUAL) }
            gl.framebufferTexture2D(G.GL_FRAMEBUFFER, G.GL_DEPTH_ATTACHMENT, t, d) }
        return Target(f, c, d, w, h)
    }
    private fun drop(t: Target?) { if (t == null) return; gl.deleteFramebuffer(t.buffer); if (t.color != 0) gl.deleteTexture(t.color); if (t.depth != 0) gl.deleteTexture(t.depth) }
    private fun free() { drop(big); drop(dark); drop(soft); drop(hazy); glow?.forEach { drop(it) }; rise?.forEach { drop(it) }; big = null; dark = null; soft = null; hazy = null; glow = null; rise = null; size = 0 }
    /** [level] as in Engine.LEVELS: 0 the best. Films fill less of the screen than the theatre, so they may be sharper. */
    private fun targets(w: Int, h: Int, level: Int) {
        val key = (w * 8192 + h) * 8 + level; if (key == size && big != null) return
        free(); size = key; val s = minOf(SHARE[level], SIDE[level] / minOf(w, h).toFloat()); val bw = maxOf(16, (w * s).toInt()); val bh = maxOf(16, (h * s).toInt())
        while (true) { big = target(bw, bh, color = true, depth = true); if (gl.checkFramebufferStatus(G.GL_FRAMEBUFFER) == G.GL_FRAMEBUFFER_COMPLETE) break
            drop(big); format = when (format) { G.GL_RGBA16F -> G.GL_RGB10_A2; G.GL_RGB10_A2 -> G.GL_RGBA8; else -> error("no picture to draw into") } }
        val d = if (level < 5) 1024 else 1; dark = target(d, d, color = false, depth = true)
        if (level < 4) { glow = Array(4) { target(maxOf(2, bw / (4 shl it)), maxOf(2, bh / (4 shl it)), color = true, depth = false) }; rise = Array(3) { target(maxOf(2, bw / (4 shl it)), maxOf(2, bh / (4 shl it)), color = true, depth = false) } }
        // Needs a whole number for how blurred each spot is, which only the best format has
        if (level < 3 && format == G.GL_RGBA16F) { hazy = target(bw / 2, bh / 2, color = true, depth = false); soft = target(bw / 2, bh / 2, color = true, depth = false) }
    }

    // ---- the theatre around the film ----
    /** The theatre behind the page has changed: draw it anew. */
    @Volatile var stale = true
    private var house = 0; private var houseW = 0; private var houseH = 0; private var beat = 0; private var dim = 0f
    private fun keep(w: Int, h: Int) {
        if (house == 0 || houseW != w || houseH != h) { if (house != 0) gl.deleteTexture(house); house = gl.genTexture(); gl.bindTexture(G.GL_TEXTURE_2D, house); gl.texStorage2D(G.GL_TEXTURE_2D, 1, G.GL_RGB8, w, h); param(G.GL_LINEAR, G.GL_LINEAR, G.GL_CLAMP_TO_EDGE); houseW = w; houseH = h }
        gl.bindFramebuffer(G.GL_FRAMEBUFFER, 0); gl.bindTexture(G.GL_TEXTURE_2D, house); gl.copyTexSubImage2D(G.GL_TEXTURE_2D, w, h)
    }

    /** One picture on a screen of [w] x [h]. [theatre] draws what is behind the page; every other time if it is [alive], else only when it changed. */
    fun show(w: Int, h: Int, level: Int, alive: Boolean, dt: Float, theatre: () -> Unit) {
        val s = showing ?: return; start(); val q = s.place // it may be another one in the next moment
        val x = q[0]; val y = h - q[1] - q[3]; val pw = q[2]; val ph = q[3]
        val full = pw >= w - 2 && ph >= h - 2; beat++; dim = minOf(1f, dim + dt * 1.6f); if (house == 0) dim = 0f
        if (!full && (stale || house == 0 || alive && beat and 1 == 0)) { stale = false; theatre(); keep(w, h) }
        if (pw < 8 || ph < 8) { gl.bindFramebuffer(G.GL_FRAMEBUFFER, 0); return }
        draw(s.play, s.ms / 1000f, s.jaws, pw, ph, level); s.play.mark(s.marks, s.roles, see)
        gl.bindFramebuffer(G.GL_FRAMEBUFFER, 0); gl.viewport(0, 0, w, h)
        if (full) { gl.clearColor(0f, 0f, 0f, 1f); gl.clear(G.GL_COLOR_BUFFER_BIT) } else { gl.useProgram(back.id); texture(back, 0, 0, house); texture(back, 1, 1, (rise?.get(2) ?: big!!).color)
            four(back, 2, x / w.toFloat(), y / h.toFloat(), pw / w.toFloat(), ph / h.toFloat()); four(back, 3, mix(1f, .6f, dim), if (rise != null) .55f * dim else 0f, w / h.toFloat(), 0f); cover() }
        gl.viewport(x, y, pw, ph); gl.enable(G.GL_SCISSOR_TEST); gl.scissor(q[4], h - q[7], maxOf(0, q[6] - q[4]), maxOf(0, q[7] - q[5])); develop(); gl.disable(G.GL_SCISSOR_TEST); gl.bindVertexArray(0)
        s.onFirst?.let { s.onFirst = null; it() }
    }
    /** A still of its own, [w] x [h]. For pictures made on a computer. */
    fun still(p: Play, t: Float, jaws: FloatArray, w: Int, h: Int, marks: FloatArray? = null) { start(); draw(p, t, jaws, w, h, 0); if (marks != null) p.mark(marks, p.roles, see); gl.bindFramebuffer(G.GL_FRAMEBUFFER, 0); gl.viewport(0, 0, w, h); develop() }

    // ---- drawing ----
    private fun upload(m: Mesh) {
        m.array = gl.genVertexArray(); gl.bindVertexArray(m.array); m.buffers[0] = gl.genBuffer(); m.buffers[1] = gl.genBuffer(); sent.add(m)
        gl.bindBuffer(G.GL_ARRAY_BUFFER, m.buffers[0]); gl.bufferData(G.GL_ARRAY_BUFFER, m.solid.corners, G.GL_STATIC_DRAW); gl.bindBuffer(G.GL_ELEMENT_ARRAY_BUFFER, m.buffers[1]); gl.bufferData(G.GL_ELEMENT_ARRAY_BUFFER, m.solid.faces, G.GL_STATIC_DRAW)
        for (i in 0..2) gl.enableVertexAttribArray(i)
        gl.vertexAttribPointer(0, 3, G.GL_FLOAT, false, 24, 0); gl.vertexAttribPointer(1, 4, G.GL_SHORT, true, 24, 12); gl.vertexAttribIPointer(2, 4, G.GL_UNSIGNED_BYTE, 24, 20); gl.bindVertexArray(0)
    }
    private var fine = 0f
    private fun put(p: Prog, m: Mesh, b: Bones, paints: FloatArray?, grain: Float) {
        if (m.array == 0) upload(m)
        val n = minOf(b.n, BONES); gl.uniform4fv(p.at[1], n * 3, b.m); gl.uniform4fv(p.at[2], n, b.bend)
        if (paints != null) { gl.uniform4fv(p.at[3], paints.size / 4, paints); if (grain != fine) { fine = grain; frame.air[24] = grain; gl.uniform4fv(p.at[8], 8, frame.air) } }
        gl.bindVertexArray(m.array); gl.drawElements(G.GL_TRIANGLES, m.solid.count, G.GL_UNSIGNED_SHORT, 0)
    }
    private fun things(p: Prog, play: Play, paint: Boolean, glass: Boolean) {
        if (!glass) for (i in 0 until play.cast.size) { val a = play.cast[i]; if (a.here.x < .02f) continue; val own = play.body(i); val m = own ?: meshes[a.kind] ?: Mesh(shape(a.kind) ?: continue).also { meshes[a.kind] = it }; put(p, m, a.bones, if (paint) a.paints else null, play.grain(i)) }
        for (i in 0 until play.set.size) { val t = play.set[i]; if (t.seen && t.glass == glass && (paint || t.shades)) put(p, t.mesh, t.bones, if (paint) t.paints else null, t.grain) }
    }
    private fun texture(p: Prog, name: Int, unit: Int, t: Int) { gl.activeTexture(G.GL_TEXTURE0 + unit); gl.bindTexture(G.GL_TEXTURE_2D, t); gl.uniform1i(p.at[name], unit) }
    private fun into(t: Target) { gl.bindFramebuffer(G.GL_FRAMEBUFFER, t.buffer); gl.viewport(0, 0, t.w, t.h) }
    private fun four(p: Prog, name: Int, a: Float, b: Float, c: Float, d: Float) { u[0] = a; u[1] = b; u[2] = c; u[3] = d; gl.uniform4fv(p.at[name], 1, u) }
    private fun cover() { gl.bindVertexArray(empty); gl.drawArrays(G.GL_TRIANGLES, 0, 3) }

    private fun draw(play: Play, t: Float, jaws: FloatArray, w: Int, h: Int, level: Int) {
        targets(w, h, level); val big = big!!; val dark = dark!!; val f = frame
        play.reach(t, jaws); f.clear(); play.picture(f, t); val tall = f.aim(see, w / h.toFloat()); val e = f.lamps
        e.put(0, f.eye[0], f.eye[1], f.eye[2], t); if (dark.w == 1) e.v[7] = 0f; f.air[25] = f.texel * 1.4f
        gl.enable(G.GL_DEPTH_TEST); gl.enable(G.GL_CULL_FACE); gl.disable(G.GL_BLEND); gl.depthMask(true); gl.cullFace(G.GL_BACK)
        if (dark.w > 1) { into(dark); gl.clear(G.GL_DEPTH_BUFFER_BIT); gl.useProgram(shade.id); gl.uniformMatrix4fv(shade.at[0], f.lit); gl.enable(G.GL_POLYGON_OFFSET_FILL); gl.polygonOffset(2f, 3f); things(shade, play, paint = false, glass = false); gl.disable(G.GL_POLYGON_OFFSET_FILL) }
        into(big); gl.clearColor(0f, 0f, 0f, 1f); gl.clear(G.GL_COLOR_BUFFER_BIT or G.GL_DEPTH_BUFFER_BIT)
        gl.useProgram(solid.id); gl.uniformMatrix4fv(solid.at[0], see); gl.uniformMatrix4fv(solid.at[5], f.lit); gl.uniform4fv(solid.at[4], 12, e.v); gl.uniform4fv(solid.at[9], Frame.BALLS, f.balls); fine = -1f
        texture(solid, 6, 0, noise); texture(solid, 7, 1, dark.depth); things(solid, play, paint = true, glass = false)
        // The sky only where nothing stands
        gl.useProgram(sky.id); val aspect = w / h.toFloat(); gl.uniform4fv(sky.at[0], 7, f.sky)
        for (k in 0..2) { u[k] = f.right[k] * tall * aspect; u[4 + k] = f.up[k] * tall; u[8 + k] = f.ahead[k] }; u[3] = t; u[7] = 0f; u[11] = 0f; gl.uniform4fv(sky.at[1], 3, u); texture(sky, 2, 0, noise); cover()
        gl.enable(G.GL_BLEND); gl.blendFunc(G.GL_SRC_ALPHA, G.GL_ONE_MINUS_SRC_ALPHA)
        gl.useProgram(solid.id); texture(solid, 6, 0, noise); texture(solid, 7, 1, dark.depth); fine = -1f; things(solid, play, paint = true, glass = true)
        val q = f.puffs; if (q.n > 0) { q.sort(f.eye[0], f.eye[1], f.eye[2]); gl.depthMask(false); gl.disable(G.GL_CULL_FACE); gl.blendFunc(G.GL_ONE, G.GL_ONE_MINUS_SRC_ALPHA)
            gl.useProgram(puff.id); gl.uniformMatrix4fv(puff.at[0], see); for (k in 0..2) { u[k] = f.right[k]; u[4 + k] = f.up[k]; u[8 + k] = f.eye[k] }; u[3] = 0f; u[7] = 0f; u[11] = t; gl.uniform4fv(puff.at[2], 3, u)
            System.arraycopy(e.v, 4, u, 0, 8); for (k in 0..3) { u[8 + k] = e.v[32 + k]; u[12 + k] = e.v[36 + k] }; gl.uniform4fv(puff.at[4], 4, u); texture(puff, 3, 0, noise); gl.bindVertexArray(empty)
            var i = 0; while (i < q.n) { val n = minOf(BATCH, q.n - i); for (k in 0 until n) System.arraycopy(q.v, q.order[i + k] * 12, some, k * 12, 12); gl.uniform4fv(puff.at[1], n * 3, some); gl.drawArrays(G.GL_TRIANGLES, 0, n * 6); i += n }
            gl.depthMask(true) }
        gl.disable(G.GL_BLEND); gl.disable(G.GL_DEPTH_TEST); gl.disable(G.GL_CULL_FACE)
        val glow = glow; val rise = rise; val soft = soft; val hazy = hazy
        if (glow != null && rise != null) {
            gl.useProgram(down.id); var from = big
            for (i in glow.indices) { into(glow[i]); texture(down, 0, 0, from.color); four(down, 1, 1f / from.w, 1f / from.h, if (i == 0) 1.2f else 0f, 0f); cover(); from = glow[i] }
            gl.useProgram(up.id); for (i in 2 downTo 0) { into(rise[i]); texture(up, 0, 0, from.color); texture(up, 1, 1, glow[i].color); four(up, 2, 1f / from.w, 1f / from.h, 0f, .85f); cover(); from = rise[i] }
        }
        if (soft != null && hazy != null && f.blur > 0f) {
            into(hazy); gl.useProgram(half.id); texture(half, 0, 0, big.color); texture(half, 1, 1, big.depth); four(half, 2, 1f / big.w, 1f / big.h, 0f, 0f); lens(half, 3); cover()
            into(soft); gl.useProgram(bokeh.id); texture(bokeh, 0, 0, hazy.color); four(bokeh, 1, hazy.h / hazy.w.toFloat(), 1f, 0f, 0f); cover()
        }
    }
    private fun lens(p: Prog, name: Int) = four(p, name, frame.near, frame.far, frame.focus, frame.blur)
    /** The last pass, into whatever is bound. */
    private fun develop() { val big = big!!; val f = frame; gl.disable(G.GL_DEPTH_TEST); gl.disable(G.GL_CULL_FACE); gl.disable(G.GL_BLEND)
        gl.useProgram(last.id); texture(last, 0, 0, big.color); texture(last, 1, 1, rise?.get(0)?.color ?: big.color); texture(last, 2, 2, (soft ?: big).color); texture(last, 3, 3, big.depth); texture(last, 4, 4, noise)
        four(last, 5, 1f / big.w, 1f / big.h, if (rise != null) f.glow else 0f, f.edge); four(last, 6, f.exposure, f.lamps.v[3], f.fade, f.flash)
        if (soft != null) lens(last, 7) else four(last, 7, f.near, f.far, f.focus, 0f); four(last, 8, f.grade[0], f.grade[1], f.grade[2], f.vivid); four(last, 9, f.blast, 0f, 0f, 0f); cover() }

    private companion object { const val BATCH = 40; val SHARE = floatArrayOf(1f, .9f, .75f, .62f, .5f, .45f); val SIDE = intArrayOf(1080, 900, 760, 640, 560, 480) }
}
