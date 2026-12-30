package com.flapjaw.game.stage

import android.opengl.GLES30 as G
import com.flapjaw.game.ui.C
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/** 4x4 by columns, as GL wants them: looking from [e] at [c]; frustum with the picture's middle moved to ([px], [py]) of the screen, -1..1. */
object Mat {
    /** [a] and [b] are only for working in; whoever draws every picture brings its own. */
    fun camera(o: FloatArray, ex: Float, ey: Float, ez: Float, cx: Float, cy: Float, cz: Float, tall: Float, aspect: Float, near: Float, far: Float, px: Float = 0f, py: Float = 0f, a: FloatArray = FloatArray(16), b: FloatArray = FloatArray(16)) {
        var fx = cx - ex; var fy = cy - ey; var fz = cz - ez; val l = sqrt(fx * fx + fy * fy + fz * fz); fx /= l; fy /= l; fz /= l
        val sl = sqrt(fx * fx + fz * fz); val sx = -fz / sl; val sz = fx / sl; val ux = -sz * fy; val uy = sz * fx - sx * fz; val uz = sx * fy
        a[0] = sx; a[4] = 0f; a[8] = sz; a[1] = ux; a[5] = uy; a[9] = uz; a[2] = -fx; a[6] = -fy; a[10] = -fz; a[3] = 0f; a[7] = 0f; a[11] = 0f; a[15] = 1f
        a[12] = -(sx * ex + sz * ez); a[13] = -(ux * ex + uy * ey + uz * ez); a[14] = fx * ex + fy * ey + fz * ez
        b.fill(0f); b[0] = 1 / (tall * aspect); b[5] = 1 / tall; b[8] = -px; b[9] = -py; b[10] = (far + near) / (near - far); b[11] = -1f; b[14] = 2 * far * near / (near - far)
        for (c in 0..3) for (r in 0..3) o[c * 4 + r] = b[r] * a[c * 4] + b[4 + r] * a[c * 4 + 1] + b[8 + r] * a[c * 4 + 2] + b[12 + r] * a[c * 4 + 3]
    }
}

/** Something to draw: a shape, where its bones are, and its paints. Rooms make theirs with Clay and add them to Engine.set. [shades]: throws a shadow. [clear]: the boards, which mirror the cast and every [twin]. */
class Thing(val solid: Solid, val bones: Bones, val paints: FloatArray, val shades: Boolean = true, val clear: Boolean = false, val twin: Boolean = false) { var array = 0; var buffers = IntArray(2); var seen = true }

/** Light on the stage. Colours are linear and may be far above 1. See uL in Shaders. */
class Lamps {
    val v = FloatArray(48)
    fun put(i: Int, x: Float, y: Float, z: Float, w: Float) { v[i * 4] = x; v[i * 4 + 1] = y; v[i * 4 + 2] = z; v[i * 4 + 3] = w }
    fun aim(i: Int, x: Float, y: Float, z: Float, w: Float) { val l = sqrt(x * x + y * y + z * z); put(i, x / l, y / l, z / l, w) }
    /** Colour from the palette, times how strong it is. */
    fun tint(i: Int, c: Int, k: Float, w: Float = 0f) = put(i, light(c, 16) * k, light(c, 8) * k, light(c, 0) * k, w)
}

/** How much a phone can take, best first: share of the screen drawn, longest short side, size of the shadow picture (0 = none), glow, mirrored cast in the boards, soft background, dust. */
class Level(val share: Float, val cap: Int, val shade: Int, val glow: Boolean, val mirror: Boolean, val far: Boolean, val dust: Int)

/**
 * Draws the theatre. GL thread only (or a test); knows nothing of Android but the GL numbers.
 * A frame: [step] moves time, [draw] does shadow picture, big picture (squeezed light, see Shaders), glow, last pass.
 */
class Engine(private val gl: Gl, private val shape: (Int) -> Solid?) {
    companion object {
        val LEVELS = arrayOf(Level(1f, 900, 1024, true, true, true, 110), Level(.75f, 900, 1024, true, true, true, 110), Level(.62f, 760, 1024, true, false, true, 70), Level(.5f, 640, 512, true, false, false, 40), Level(.4f, 560, 512, false, false, false, 0), Level(.4f, 480, 0, false, false, false, 0))
        private const val SQUARE = 128
        /** Room for one puppet to the side; its height with a hat on; how far back and up the next row stands; a step of the podium. */
        private const val GAP = 2.35f; private const val TALL = 3.75f; private const val DEEP = 1.7f; private const val RISE = 2.2f; private const val STEP = .55f
        /** Seconds the lone lamp stays with each puppet; the noise for it, Props.suspense, keeps the same time. */
        const val HALT = .5f
        /** Who sits in the dressing room when a page has no cast of its own. */
        private val EXTRAS = listOf(5, 2, 6).map { Doll(C.PLAYERS[it], it) }
        /**
         * Light on the cast and the lens, a row for each Place: key lamp's colour, its place (times the usual one), how wide its cone is; light from above, from below, from the front;
         * page's colour from the left, light from the right; exposure, softness behind the cast, height of the eye, how far it stands to the side.
         */
        private val LIGHT = arrayOf(
            floatArrayOf(2.08f, 1.74f, 1.36f, 1f, 1f, 1f, 1f, .115f, .105f, .22f, .15f, .055f, .045f, .20f, .15f, .22f, 2f, .85f, 1f, 2.7f, 1f, .10f, 1f, 0f),
            floatArrayOf(1.75f, 1.28f, .84f, -1f, .9f, 1f, 1f, .14f, .09f, .10f, .16f, .07f, .035f, .20f, .13f, .12f, 1.5f, 2.2f, 1.2f, .5f, .95f, .24f, 1f, .05f),
            floatArrayOf(1.62f, 1.50f, 1.50f, 1f, .9f, 1.1f, 1f, .11f, .12f, .26f, .09f, .05f, .10f, .17f, .16f, .26f, 2f, 2.1f, .25f, .2f, 1f, .13f, 1f, -.06f),
            floatArrayOf(1.30f, 1.16f, 1.12f, 1f, 1f, 1f, .9f, .15f, .12f, .19f, .09f, .04f, .07f, .16f, .13f, .20f, 2.2f, 1.9f, 1.5f, 1.0f, 1f, .06f, 1f, 0f),
            floatArrayOf(2.55f, 2.10f, 1.58f, .12f, 1.22f, .52f, .9f, .10f, .075f, .22f, .11f, .05f, .09f, .15f, .11f, .19f, 2.6f, 1.1f, .7f, 2.8f, 1f, .07f, .75f, 0f),
            floatArrayOf(2.25f, 1.82f, 1.28f, 1f, 1f, 1f, 1.1f, .13f, .12f, .30f, .17f, .08f, .07f, .20f, .15f, .23f, 2.4f, 1.4f, .8f, 2.4f, 1.05f, .05f, .7f, 0f))
    }
    val lamps = Lamps(); private val risers = Rooms.risers(); private val prize = Rooms.prize(); private val prizes = Array(8) { Bones(2) }; private val roses = Rooms.roses(); private val rooms = arrayOfNulls<Room>(6); private val piers = arrayOfNulls<Thing>(2); private var used = HashSet<Thing>(); val cast = ArrayList<Actor>()
    private val leaving = ArrayList<Actor>(); private val shapes = arrayOfNulls<Thing>(8)
    var level = 1; set(v) { if (field != v) { field = v; targets() } }
    /** A cut-out on a clear background, for the sprites. */
    var cutout = false
    private var w = 1; private var h = 1; private var bw = 1; private var bh = 1; private var time = 0f
    private val see = FloatArray(16); private val lit = FloatArray(16); private val flip = FloatArray(16); private val spots = FloatArray(32); private val px = FloatArray(4); private val m1 = FloatArray(16); private val m2 = FloatArray(16)

    /** A finished room moves in. */
    fun open(p: Place, r: Room) { rooms[p.ordinal] = r; r.floor.array = 0; for (t in r.body) t.array = 0 }
    fun piers(a: Thing, b: Thing) { piers[0] = a; piers[1] = b; a.array = 0; b.array = 0 }

    // ---- programs ----
    private inner class Prog(v: String, f: String, vararg names: String) {
        val at = HashMap<String, Int>(); val id = gl.createProgram()
        init { for ((type, src) in arrayOf(G.GL_VERTEX_SHADER to v, G.GL_FRAGMENT_SHADER to f)) { val s = gl.createShader(type); gl.shaderSource(s, src); gl.compileShader(s); gl.shaderOk(s)?.let { error(it) }; gl.attachShader(id, s); gl.deleteShader(s) }
            gl.linkProgram(id); gl.programOk(id)?.let { error(it) }; for (n in names) at[n] = gl.getUniformLocation(id, n) }
    }
    private lateinit var solid: Prog; private lateinit var room: Prog; private lateinit var shade: Prog; private lateinit var down: Prog; private lateinit var up: Prog; private lateinit var far: Prog; private lateinit var last: Prog; private lateinit var beam: Prog; private lateinit var dust: Prog
    /** Only for special moments, so made one by one after the first pictures are out. */
    private var bits: Prog? = null; private var sparks: Prog? = null; private var cloth: Prog? = null; private var drawn = 0
    private fun bits() = bits ?: Prog(Air.BITS_V, Air.BITS_F, "uSee", "uBurst", "uTone").also { bits = it }
    private fun sparks() = sparks ?: Prog(Air.SPARK_V, Air.SPARK_F, "uSee", "uBurst").also { sparks = it }
    private fun cloth() = cloth ?: Prog(Air.CLOTH_V, Air.CLOTH_F, "uCloth", "uNoise").also { cloth = it }
    private var empty = 0; private var noise = 0; private var format = G.GL_RGBA8

    /** With a fresh GL context: everything from before is gone. */
    fun begin() {
        for (t in used) t.array = 0; used.clear(); glow = null; rise = null; big = null; dark = null; blur = null; bits = null; sparks = null; cloth = null; drawn = 0; warmed = 0
        val more = gl.getString(G.GL_EXTENSIONS).orEmpty()
        format = if ("EXT_color_buffer_float" in more || "EXT_color_buffer_half_float" in more) G.GL_RGBA16F else G.GL_RGB10_A2
        empty = gl.genVertexArray(); noise = gl.genTexture(); gl.bindTexture(G.GL_TEXTURE_2D, noise)
        gl.texStorage2D(G.GL_TEXTURE_2D, 8, G.GL_RGBA8, SQUARE, SQUARE); gl.texSubImage2D(G.GL_TEXTURE_2D, SQUARE, SQUARE, G.GL_RGBA, G.GL_UNSIGNED_BYTE, grain); gl.generateMipmap(G.GL_TEXTURE_2D)
        param(G.GL_LINEAR_MIPMAP_LINEAR, G.GL_LINEAR, G.GL_REPEAT)
    }
    private var warmed = 0
    /** Makes the next one of the programs: slow phones need seconds for all of them, and the page waits for the first picture. False once all are there. Throws when the phone can't. */
    fun warm(): Boolean {
        when (warmed) {
            0 -> solid = Prog(Shaders.SOLID_V, Shaders.SOLID_F, "uSee", "uBone", "uBend", "uPaint", "uL", "uSpots", "uLit", "uNoise", "uShade")
            1 -> shade = Prog(Shaders.SHADE_V, Shaders.SHADE_F, "uSee", "uBone", "uBend")
            2 -> down = Prog(Shaders.FULL_V, Shaders.DOWN_F, "uPic", "uPx")
            3 -> up = Prog(Shaders.FULL_V, Shaders.UP_F, "uPic", "uFine", "uPx")
            4 -> last = Prog(Shaders.FULL_V, Shaders.LAST_F, "uPic", "uGlow", "uNoise", "uFar", "uDeep", "uFocus", "uPx", "uTint")
            5 -> room = Prog(Shaders.ROOM_V, Shaders.ROOM_F, "uSee", "uBone", "uPaint", "uL", "uSpots", "uAir", "uLit", "uNoise", "uShade")
            6 -> far = Prog(Shaders.FULL_V, Air.FAR_F, "uPic", "uDeep", "uFocus", "uPx")
            7 -> beam = Prog(Air.BEAM_V, Air.BEAM_F, "uSee", "uEye", "uBeam", "uNoise")
            8 -> dust = Prog(Air.DUST_V, Air.DUST_F, "uSee", "uL", "uBox", "uTone")
            else -> return false
        }
        warmed++; return true
    }
    /** All of it at once, for pictures without a page. */
    fun start() { begin(); while (warm()); }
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
    private var big: Target? = null; private var dark: Target? = null; private var glow: Array<Target>? = null; private var rise: Array<Target>? = null; private var blur: Array<Target>? = null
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
        drop(big); drop(dark); glow?.forEach { drop(it) }; rise?.forEach { drop(it) }; blur?.forEach { drop(it) }; big = null; dark = null; glow = null; rise = null; blur = null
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
        if (l.far && !cutout) blur = Array(2) { small(3) }
    }

    // ---- the cast ----
    private var now = Show(Place.FOYER, C.MUSTARD)
    /** Where on the screen the cast belongs: middle and half size, -1..1, y up. */
    private val spot = Array(4) { Spring(floatArrayOf(0f, -.25f, .9f, .5f)[it], 7f, 1f) }
    private val eye = Array(3) { Spring(floatArrayOf(0f, 2f, 16f)[it], 5f, 1f) }; private var wide = 1.5f; private var tall = TALL / 2; private var fresh = true
    private val tan = tan(.30f)
    /** Which room the camera is at, counted in rooms along the house. */
    private val here = Spring(0f, 5.2f, 1f); private val tint = Array(3) { Spring(1f, 6f, 1f) }; private val touch = Array(2) { Spring(0f, 4f, .8f) }
    private val frame = Sight(); private val mood = LIGHT[0].copyOf()
    /** See [behind]; 1 when all is out of focus. */
    private val haze = Spring(0f, 5f, 1f)
    /** Light comes up once the room and its cast have been modelled. */
    private var dawn = 0f; val bright get() = dawn > .9f
    /** The house curtain: 1 open, 0 shut; its hem follows and swings. */
    private val rail = Spring(1f, 7f, 1f); private val hem = Spring(1f, 6f, .45f)
    private class Shot(val kind: Burst, val born: Float, val seed: Float); private val shots = ArrayList<Shot>(); private var flash = 0f
    /** Seconds a calm show may still move, so that the camera can finish its way. */
    private var grace = 0f; private var frozen = false
    /** Nothing will move until the next call: no need to draw again. */
    val still get() = now.calm && grace <= 0 && rail.x == rail.to && hem.x == hem.to

    /** Pages that read from right to left have their cast stand that way too. */
    var mirror = false
    /** The page has no place for its cast: the theatre is only its background, out of focus. */
    private var behind = false
    /** [moves] false: no way there either, the new picture is just there. */
    fun show(s: Show, moves: Boolean = !s.calm, behind: Boolean = s.calm && s.cast.isEmpty()) {
        this.behind = behind
        val going = s.place != now.place && !first; if (going || s.calm) hunt(0f); if (s.calm) dusk.jump(0f)
        val list = if (s.cast.isEmpty() && s.place == Place.DRESSING) EXTRAS else s.cast.take(8)
        val same = !going && s.calm && now.calm && list.map { Triple(it.color, it.kind, it.mood) } == cast.map { Triple(it.color, it.kind, it.mood) }
        now = Show(s.place, s.color, list, s.calm); here.to = s.place.ordinal.toFloat(); for (i in 0..2) tint[i].to = light(s.color, 16 - i * 8)
        grace = if (s.calm && moves && (going || first)) 1.5f else if (s.calm && moves && same) grace else 0f; if (s.calm) shots.clear(); frozen = frozen && same
        val old = ArrayList(cast); cast.clear()
        for ((i, d) in list.withIndex()) {
            // On the way to another room new faces wait for the camera high up in the flies
            val a = old.firstOrNull { it.color == d.color && it.kind == d.kind }?.also { old.remove(it) } ?: Actor(d.color, d.kind, d.kind + i * 3).apply { drop((if (going) 6f else 1.4f) + i * .55f); x.x = 99f }
            a.mood = d.mood; cast.add(a)
        }
        for (a in old) { a.here.to = 0f; leaving.add(a) }
        arrange()
    }
    private var rows = 1
    private fun arrange() {
        val list = now.cast; val n = cast.size; if (n == 0) { rows = 1; wide = 1.5f; tall = TALL / 2; return }
        val aspect = spot[2].to * w / (spot[3].to * h).coerceAtLeast(.01f)
        // The winners stand on their boxes behind everyone else, the best in the middle
        val shared = list.count { it.step == 1 } > 4 // too many for one step: they stand in rows, the winners behind
        val best = list.indices.filter { !shared && list[it].step > 0 }.sortedBy { list[it].step }; val rest = list.indices.filter { shared || list[it].step <= 0 }.sortedBy { list[it].step }; val top = best.maxOfOrNull { list[it].step } ?: 0; val podium = best.isNotEmpty()
        val lift = list.any { it.mood == Mood.LIFT }; val rise = if (lift && !podium) RISE * 1.55f else RISE // the row behind looks over the prizes
        fun height(rows: Int) = if (!podium) TALL + (rows - 1) * rise + (if (lift) .75f else 0f) else TALL + (rows - 1) * RISE * .8f + (top + if (rest.isEmpty()) 0 else 1) * STEP + 1.7f
        // As many rows as make the puppets biggest
        val more = if (podium) 1 else 0; val m = rest.size
        fun across(r: Int) = maxOf(best.size, if (r == 0) 0 else ceil(m / r.toFloat()).toInt())
        val r0 = if (m == 0) 0 else (1..3 - more).maxByOrNull { r -> minOf(aspect / (across(r) * GAP + .5f), 1 / height(r + more)) }!!.let { if (it > 1 && n <= 3 && aspect > n * .5f) 1 else it }
        rows = r0 + more; val per = across(r0)
        fun stand(i: Int, x: Float, row: Int, y: Float) { val a = cast[i]; a.alone = n == 1; a.x.to = x; a.z.to = -row * DEEP; a.floor.to = y; a.turned = -x * .06f; if (a.x.x > 90) { a.x.jump(x); a.z.jump(a.z.to); a.floor.jump(y) } }
        var i = 0; for (r in 0 until r0) { val here = if (r == r0 - 1) m - i else minOf(ceil(m / r0.toFloat()).toInt(), m - i); for (c in 0 until here) stand(rest[i++], (c - (here - 1) / 2f) * if (mirror) -GAP else GAP, r, r * rise * if (podium) .8f else 1f) }
        val places = best.indices.map { (it - (best.size - 1) / 2f) * GAP }.sortedBy { abs(it) * 2 + if (it > 0) .1f else 0f }
        for ((k, b) in best.withIndex()) stand(b, places[k], r0, r0 * RISE * .8f + (top - list[b].step + 1) * STEP + if (r0 > 0) STEP else 0f)
        frame.cup = if (podium) places[0] else 0f; frame.cupZ = -r0 * DEEP
        wide = ((per - 1) * GAP + 2.9f) / 2; tall = height(rows) / 2
    }
    /** The empty view in the page, in screen shares: middle x, y and half width, height, -1..1 with y up. */
    fun aim(x: Float, y: Float, hw: Float, hh: Float) { spot[0].to = x; spot[1].to = y; spot[2].to = hw.coerceIn(.08f, 1.5f); spot[3].to = hh.coerceIn(.08f, 1.5f); if (fresh) for (q in spot) q.jump(q.to); arrange() }

    /** Where the page shows its film, like [aim]; [hw] 0 = no film, and the cinema's screen hangs where it looks best. */
    fun film(x: Float, y: Float, hw: Float, hh: Float) { pane.to = if (hw > 0) 1f else 0f; if (hw > 0) { val f = frame.film; f[0] = x; f[1] = y; f[2] = hw; f[3] = hh } }
    private val pane = Spring(0f, 9f, 1f)
    /** The red lamp in the studio, lit while the microphone listens. */
    fun live(on: Boolean) { lamp = if (on) 1f else 0f; if (now.calm) frame.live = lamp }
    private var lamp = 0f

    /** The puppet at a spot on the screen, -1..1; it jumps, and the camera leans that way for a moment. */
    fun poke(px: Float, py: Float): Boolean {
        var best: Actor? = null; var near = .9f; touch[0].v += px * 3; touch[1].v += py * 2
        for (a in cast) { val x = a.x.x; val y = a.floor.x + 1.7f; val z = a.z.x; val cw = see[3] * x + see[7] * y + see[11] * z + see[15]; if (cw <= 0) continue
            val sx = (see[0] * x + see[4] * y + see[8] * z + see[12]) / cw - px; val sy = (see[1] * x + see[5] * y + see[9] * z + see[13]) / cw - py; val u = 1.7f * see[5] / cw // height of half a puppet
            val d = sqrt(sx * sx * (w / h.toFloat()).let { it * it } + sy * sy * .5f) / u; if (d < near) { near = d; best = a } }
        best?.poke(); return best != null
    }

    /** Something hit the cinema's screen above the cast: one of them gets a fright from a tomato, or jumps for a rose. [x]: where, 0..1 from the left. */
    fun startle(x: Float, rose: Boolean) { if (now.calm || cast.isEmpty()) return; val a = cast.sortedBy { it.x.x }[(x * cast.size).toInt().coerceIn(0, cast.size - 1)]; if (rose) a.leap(3.2f) else a.poke() }

    fun burst(b: Burst) {
        if (now.calm) return
        // Never more than two bright flashes a second: some people can't bear them
        if (b == Burst.FLASH && shots.any { it.kind == b && time - it.born < .5f }) return
        shots.add(Shot(b, time, (time * 7.31f) % 1f)); if (shots.size > 6) shots.removeAt(0)
        if (b == Burst.FLASH) flash = 1f
        if (b == Burst.APPLAUSE) for ((i, a) in cast.withIndex()) if (a.mood != Mood.SULK) a.leap(3.4f + .4f * (i % 3))
    }
    /** [moves] false: it's there at once. */
    fun curtain(shut: Boolean, moves: Boolean) { val to = if (shut) 0f else 1f; rail.to = to; if (!moves) { rail.jump(to); hem.jump(to) } }

    // ---- the prize giving ----
    /** How dark it is, 0..1; the one lamp left, and where on the stage it points. */
    private val dusk = Spring(0f, 9f, 1f); private var lone = 1f; private val seekX = Spring(0f, 9f, .62f); private val seekY = Spring(1.7f, 9f, .8f); private val seekZ = Spring(0f, 9f, 1f)
    private var hunting = false; private var left = 0f; private var stop = 0f; private var target = -1; private var seen = 0; private var glory = 0f; private val dimmed = intArrayOf(5, 7, 8, 9, 11); private var lifts = false
    /** For [jewel] alone. */
    private var solo = -1f
    /** The camera goes up to the winners for the first seconds and then back to everybody: 0..1, their middle and how much room they need. */
    private val close = Spring(0f, 4.2f, 1f); private var starX = 0f; private var starY = 0f; private var starZ = 0f; private var starWide = 0f
    /** See World.hunt. Nobody here knows who has won, so the light can't tell either. */
    fun hunt(s: Float) {
        if (s > 0 && now.calm) return
        if (hunting && s <= 0) for (i in cast.indices) now.cast.getOrNull(i)?.let { cast[i].mood = it.mood }
        hunting = s > 0; if (hunting) shots.clear() /* no old confetti in the dark */; left = s; stop = 0f; target = -1; seen = 0; if (s <= 0 && dusk.x > .5f) flash = .7f; if (hunting) dusk.to = 1f else dusk.jump(0f); if (hunting) { seekX.jump(-wide * 1.5f); seekY.jump(1.7f); seekZ.jump(0f); lone = 1f }
    }
    /** Whoever is in the light thinks it's them, until it moves on. */
    private fun seek(dt: Float) {
        left -= dt; stop -= dt; val n = cast.size; if (n == 0) return
        if (left > 0 && stop <= 0) { stop += HALT; val r = (time * 7919.7f).toInt()
            if (n == 1) { target = if (target == 0) -1 else 0; seekX.to = if (target == 0) cast[0].x.to else if (r % 2 == 0) wide else -wide }
            else { target = if (target < 0) r % n else (target + 1 + r % (n - 1)) % n; val a = cast[target]; seekX.to = a.x.to; seekY.to = a.floor.to + 1.7f; seekZ.to = a.z.to } }
        for (i in 0 until n) { val a = cast[i]; val on = left > 0 && i == target && abs(a.x.x - seekX.x) < .8f; if (on) seen = seen or (1 shl i); a.mood = if (on) Mood.WAVE else if (left > 0 && seen shr i and 1 == 1) Mood.SULK else Mood.NERVOUS }
    }
    private fun strew() { val f = frame; val b = roses.bones; val k = f.size.coerceAtMost(1.5f)
        for (i in 0 until 8) { val t = ((glory - 1.1f - i * .23f) / 1.05f).coerceIn(0f, 1f); b.reset(i); if (t <= 0f) { b.size(i, 0f); continue }
            val s = if (i % 2 == 0) -1f else 1f; val x = s * (.25f + .72f * ((i * .37f) % 1f)) * f.half(1.5f) * .9f; val z = 1.1f + .9f * ((i * .61f) % 1f); val fly = 1 - t
            b.move(i, x + fly * s * 1.4f, mix(-1.2f, .10f, t) + 4f * t * fly * 1.6f, z + fly * 6f); b.turnY(i, i * 2.1f + fly * 3); b.turnX(i, TAU / 4 * .94f + fly * 9f); b.size(i, k) } }

    /** Time goes on by [dt] seconds; a calm show jumps to its settled picture instead. [jaws] holds an opening for each puppet, below 0 = its mood decides. */
    fun step(dt: Float, jaws: FloatArray?) {
        val d = dt.coerceIn(0f, .05f); val calm = now.calm && grace <= 0; if (now.calm) grace -= dt; fresh = false
        rail.step(d); hem.to = rail.x; hem.step(d); if (abs(rail.x - rail.to) < .003f && abs(rail.v) < .02f) { rail.jump(rail.to); hem.to = rail.to; if (now.calm || abs(hem.x - hem.to) < .003f && abs(hem.v) < .02f) hem.jump(rail.to) }
        if (calm || first) { here.jump(here.to); for (q in tint) q.jump(q.to); for (q in touch) q.jump(0f); if (calm) flash = 0f }
        if (calm || first) pane.jump(pane.to) else pane.step(d); frame.filmed = pane.x
        var loud = 0f; if (jaws != null) for (j in jaws) loud = maxOf(loud, j); frame.loud += (loud - frame.loud) * minOf(1f, d * 9); frame.live += (lamp - frame.live) * if (calm) 1f else minOf(1f, d * 16)
        haze.to = if (behind) 1f else 0f; if (calm || first) haze.jump(haze.to) else haze.step(d)
        if (hunting && !calm) seek(dt); if (!calm) { dusk.step(d); lone += ((if (left > 0) 1f else 0f) - lone) * minOf(1f, d * 20); seekX.step(d); seekY.step(d); seekZ.step(d) }
        lifts = false; for (i in 0 until cast.size) if (cast[i].mood == Mood.LIFT) lifts = true
        glory = if (now.place != Place.PODIUM || !lifts) 0f else if (calm) 99f else glory + dt
        if (glory == 0f || glory > 3.2f) close.to = 0f else if (close.to == 0f) { close.to = 1f; var a = 99f; var b = -99f; for (i in 0 until cast.size) if (cast[i].mood == Mood.LIFT) { val q = cast[i]; a = minOf(a, q.x.to); b = maxOf(b, q.x.to); starY = q.floor.to + 2.75f; starZ = q.z.to }; starX = (a + b) / 2; starWide = (b - a) / 2 + 1.7f }
        if (calm) close.jump(0f) else close.step(d)
        val up = rooms[now.place.ordinal] != null && cast.all { shape(it.kind) != null }; if (up) dawn = if (calm) 1f else minOf(1f, dawn + dt * 2.5f)
        val was = here.x; if (!calm) { time += dt; here.step(d); for (q in tint) q.step(d); for (q in touch) q.step(d); flash *= exp(-dt * 7f) }
        if (abs(here.x - here.to) < .0005f) here.jump(here.to)
        val rush = here.v.coerceIn(-1.6f, 1.6f); shots.removeAll { time - it.born > 7.5f }
        for (i in 0 until cast.size) { val a = cast[i]; a.open = jaws?.get(i) ?: -1f; a.rush = if (abs(rush) > .35f) rush else 0f; if (shape(a.kind) == null) a.drop(1.4f + i * .55f); if (!calm) a.step(dt) else if (!frozen) a.freeze() }
        // A calm show that was reached by travelling stops where it is; every other one takes its settled pose once
        if (calm || now.calm && grace < .2f) frozen = true
        var i = leaving.size; while (--i >= 0) { val a = leaving[i]; a.x.x -= (here.x - was) * frame.wall; a.x.to = a.x.x; a.step(dt); if (calm || a.here.x < .02f) leaving.removeAt(i) }
        if (calm) { for (q in spot) q.jump(q.to) } else for (q in spot) q.step(d)
        // Far enough away for the whole cast to fit its frame
        for (k in mood.indices) { val p = here.x.coerceIn(0f, 5f); val a = p.toInt().coerceAtMost(4); mood[k] = mix(LIGHT[a][k], LIGHT[a + 1][k], p - a) }
        val far = maxOf(tall / (tan * spot[3].x), wide / (tan * w / h * spot[2].x)) + 1.2f
        val near = minOf(far, maxOf(2.9f / (tan * spot[3].x), starWide / (tan * w / h * spot[2].x)) + 1.2f + starZ)
        eye[0].to = 0f; eye[1].to = mix((tall * .92f + far * .085f) * mood[22], starY + .4f, close.x); eye[2].to = mix(far, near, close.x); if (calm || first) { for (q in eye) q.jump(q.to); first = false } else for (q in eye) q.step(d)
        look()
    }
    private var first = true
    private fun look() {
        val f = frame; val far = eye[2].x; val mid = mix(tall, starY, close.x); val side = starX * close.x; val v = here.v; val aspect = w / h.toFloat(); val alive = if (now.calm) 0f else far * .006f
        f.d = far; f.ey = eye[1].x; f.w = tan * aspect * far; f.m = side - spot[0].x * f.w; f.up = mid + (1 - spot[1].x) * tan * far; f.down = mid + (-1 - spot[1].x) * tan * far; f.t = time; f.wide = wide; f.tall = tall; f.back = -(rows - 1) * DEEP - 1f
        f.size = maxOf(1f, tall * 2 / 3.9f, wide / 2.1f); f.wall = maxOf(28f, 2 * f.half(-7.4f) + 4); for (i in 0..2) f.tint[i] = tint[i].x
        // On the way the camera draws back and leads; standing, it breathes like one that is held by hand
        val ex = side + mood[23] * far + v.coerceIn(-2f, 2f) * .9f + alive * (sin(time * .43f) + .5f * sin(time * 1.07f + 1)) + touch[0].x * far * .05f; val ey = eye[1].x + alive * .6f * sin(time * .61f + 2) + touch[1].x * far * .025f; val ez = far * (1 + .10f * minOf(1.5f, abs(v)))
        lens(ex, ey, ez)
        Mat.camera(see, ex, ey, ez, side, mid - .1f, mix(-.3f * (rows - 1) * DEEP, starZ, close.x), tan, aspect, 1f, ez + 24f, spot[0].x, spot[1].x, m1, m2)
        see.copyInto(f.see); light(lamps, ex, ey, ez)
        for (i in 0..5) { val r = rooms[i] ?: continue; if (near(i)) { r.pose(f, (i - here.x) * f.wall); shade(r) } }
        for (i in 0..1) piers[i]?.bones?.put(0, (floor(here.x + .5f) - .5f + i - here.x) * f.wall)
    }
    /** What the dark leaves of a room's own light. */
    private fun shade(r: Room) { val q = dusk.x; if (q < .01f) return; val k = 1 - .93f * q; for (i in 4..30) if (i / 4 != 3 && i / 4 != 5 && i % 4 < 3) r.air[i] *= k; for (i in r.beams.indices) if (i % 12 in 8..10) r.beams[i] *= 1 - q }
    private val focus = FloatArray(4)
    private fun lens(ex: Float, ey: Float, ez: Float) { val f = ez + 24f; focus[0] = 2 * f / (f - 1); focus[1] = (f + 1) / (f - 1); focus[2] = (sqrt(ex * ex + ey * ey * .2f + ez * ez) + rows * DEEP + .4f) * (1 - haze.x); focus[3] = mix(mood[21], 1f, haze.x) }
    private fun near(i: Int) = abs(i - here.x) * frame.wall < frame.wall / 2 + frame.half(-7.4f) + 3
    /** Shows only the head of [a] in a square 3.5 units wide with the mouth 1.2 above its bottom; see Actor.face. Then [draw]. */
    fun portrait(a: Actor) {
        cast.clear(); cast.add(a); tall = 1.6f; wide = 1.6f; eye[0].jump(0f); eye[1].jump(2.0f); eye[2].jump(15f); for (q in tint) q.jump(1f)
        Mat.camera(see, 0f, 2f, 15f, 0f, .55f, 0f, 1.75f / 15.07f, 1f, 5f, 30f); now = Show(Place.FOYER, C.WHITE); light(lamps, 0f, 2f, 15f)
    }
    /** The prize alone, its mouth [open], or below 0 a rose, in a square 2.6 units wide: for the pictures. Then [draw]. */
    fun jewel(open: Float) { solo = open; portrait(Actor(C.WHITE, 0, 0)); cast.clear()
        if (open < 0) { roses.bones.reset(0); for (i in 1..7) roses.bones.size(i, 0f); roses.bones.move(0, -.55f, 1.55f, 0f); roses.bones.turnZ(0, .85f); roses.bones.turnX(0, .75f); roses.bones.size(0, 2.1f) } else { prizes[0].reset(0); prizes[0].turnY(0, -.25f); Actor.lid(prizes[0], open) }
        glory = if (open < 0) 2f else 0f; Mat.camera(see, 0f, 2.2f, 15f, 0f, 1.12f, 0f, 1.3f / 15.04f, 1f, 5f, 30f) }
    /** Light for the cast in the room in front, see LIGHT. The key lamp hangs in the gallery; the page's colour glows from the side. */
    private fun light(e: Lamps, ex: Float, ey: Float, ez: Float) {
        val m = mood; val reach = maxOf(wide, tall) + 1f; val k = maxOf(1f, reach / 3.4f); val kx = -4.4f * k * m[3]; val ky = tall + 7.6f * k * m[4]; val kz = 10.5f * k * m[5] // hangs further away for a bigger cast
        e.put(0, ex, ey, ez, time); e.put(1, kx, ky, kz, if (LEVELS[level].shade > 0) 1f else 0f)
        val l = sqrt(kx * kx + (ky - tall) * (ky - tall) + kz * kz); val half = reach / l * m[6]
        e.put(2, m[0], m[1], m[2], cos(half * .62f)); e.aim(3, -kx, tall - ky, -kz, cos(half * 1.75f))
        val q = dusk.x.coerceIn(0f, 1f)
        if (q > .001f) { val dx = seekX.x - kx; val dy = seekY.x - ky; val dz = seekZ.x - kz; val far = sqrt(dx * dx + dy * dy + dz * dz); val k1 = mix(1f, 1.7f * lone.coerceIn(0f, 1f), q)
            e.put(2, m[0] * k1, m[1] * k1, m[2] * k1, cos(mix(half * .62f, 1.45f / far, q))); e.aim(3, mix(-kx, dx, q), mix(tall - ky, dy, q), mix(-kz, dz, q), cos(mix(half * 1.75f, 1.95f / far, q))) }
        var fire = 0f; for (s in shots) if (s.kind == Burst.FIREWORKS) for (i in 0..7) { val t = time - s.born - i * .42f - .59f; if (t > 0) fire += exp(-t * 4f) }
        e.aim(4, -.95f, .42f, -.42f, 2.1f); e.put(5, tint[0].x * m[16] + .35f, tint[1].x * m[16] + .35f, tint[2].x * m[16] + .35f, 0f)
        e.aim(6, .95f, .55f, -.50f, 1.8f); e.put(7, m[17] + fire, m[18] + fire * .7f, m[19] + fire * .8f, 0f)
        e.put(8, m[7] + fire * .10f, m[8] + fire * .08f, m[9] + fire * .10f, 0f); e.put(9, m[10], m[11], m[12], 0f); e.aim(10, .85f, .15f, .6f, 0f); e.put(11, m[13], m[14], m[15], 0f)
        if (q > .001f) for (i in dimmed) for (n in 0..2) e.v[i * 4 + n] *= 1 - .86f * q
        for (r in rooms) if (r != null) { r.air[28] = tint[0].x * .55f + .02f; r.air[29] = tint[1].x * .55f + .02f; r.air[30] = tint[2].x * .55f + .02f }
        Mat.camera(lit, kx, ky, kz, 0f, tall, -.5f * (rows - 1) * DEEP, reach * 1.35f / l * maxOf(1f, m[6]), 1f, l * .3f, l + reach * 2 + 9f, a = m1, b = m2)
    }

    // ---- drawing ----
    private fun upload(t: Thing) {
        used.add(t); t.array = gl.genVertexArray(); gl.bindVertexArray(t.array); t.buffers[0] = gl.genBuffer(); t.buffers[1] = gl.genBuffer()
        gl.bindBuffer(G.GL_ARRAY_BUFFER, t.buffers[0]); gl.bufferData(G.GL_ARRAY_BUFFER, t.solid.corners, G.GL_STATIC_DRAW); gl.bindBuffer(G.GL_ELEMENT_ARRAY_BUFFER, t.buffers[1]); gl.bufferData(G.GL_ELEMENT_ARRAY_BUFFER, t.solid.faces, G.GL_STATIC_DRAW)
        for (i in 0..2) gl.enableVertexAttribArray(i)
        gl.vertexAttribPointer(0, 3, G.GL_FLOAT, false, 24, 0); gl.vertexAttribPointer(1, 4, G.GL_SHORT, true, 24, 12); gl.vertexAttribIPointer(2, 4, G.GL_UNSIGNED_BYTE, 24, 20); gl.bindVertexArray(0)
    }
    /** Triangles since the last [draw] began. */
    var count = 0; private set
    private fun put(p: Prog, t: Thing, bones: Bones, paints: FloatArray?, few: Boolean = false) {
        if (t.array == 0) upload(t)
        gl.uniform4fv(p.at.getValue("uBone"), bones.n.coerceAtMost(BONES) * 3, bones.m); p.at["uBend"]?.let { gl.uniform4fv(it, bones.n.coerceAtMost(BONES), bones.bend) }
        if (paints != null) gl.uniform4fv(p.at.getValue("uPaint"), paints.size / 4, paints)
        val n = if (few) t.solid.few else t.solid.count; count += n / 3; gl.bindVertexArray(t.array); gl.drawElements(G.GL_TRIANGLES, n, G.GL_UNSIGNED_SHORT, if (few) t.solid.count * 2 else 0)
    }
    private fun puppets(p: Prog, paint: Boolean, few: Boolean = false) { for (i in 0 until cast.size + leaving.size) { val a = if (i < cast.size) cast[i] else leaving[i - cast.size]
        val t = shapes[a.kind] ?: Thing(shape(a.kind) ?: continue, a.bones, a.paints).also { shapes[a.kind] = it }
        put(p, t, a.bones, if (paint) a.paints else null, few) } }
    private fun texture(p: Prog, name: String, unit: Int, t: Int) { gl.activeTexture(G.GL_TEXTURE0 + unit); gl.bindTexture(G.GL_TEXTURE_2D, t); gl.uniform1i(p.at.getValue(name), unit) }
    private fun into(t: Target?, w: Int = this.w, h: Int = this.h) { gl.bindFramebuffer(G.GL_FRAMEBUFFER, t?.buffer ?: 0); gl.viewport(0, 0, t?.w ?: w, t?.h ?: h) }
    private fun px(p: Prog, a: Float, b: Float, c: Float, d: Float, name: String = "uPx") { px[0] = a; px[1] = b; px[2] = c; px[3] = d; gl.uniform4fv(p.at.getValue(name), 1, px) }
    private fun cover() { gl.bindVertexArray(empty); gl.drawArrays(G.GL_TRIANGLES, 0, 3) }
    /** The prizes in their winners' hands, and the roses. */
    private fun gifts(p: Prog, paint: Boolean, few: Boolean = false) { if (solo >= 0) put(p, prize, prizes[0], prize.paints); for (i in 0 until cast.size) if (cast[i].mood == Mood.LIFT) put(p, prize, prizes[i], if (paint) prize.paints else null, few); if (glory > 1f) put(p, roses, roses.bones, if (paint) roses.paints else null, few) }
    private val onlyDepth = intArrayOf(G.GL_DEPTH_ATTACHMENT)

    fun draw() {
        val big = big ?: return
        for (i in 0 until cast.size) cast[i].pose(); for (i in 0 until leaving.size) leaving[i].pose()
        val big1 = if (now.place == Place.PODIUM) .86f else .62f; for (i in 0 until cast.size) if (cast[i].mood == Mood.LIFT) cast[i].carry(prizes[i], big1); if (glory > 1f && !cutout) strew()
        var won = false; risers.bones.reset(16); for (i in 0 until 16) { val a = if (i % 8 < cast.size) cast[i % 8] else null; val b = risers.bones; b.reset(i); if (a != null && a.floor.x > .12f && now.cast.isNotEmpty()) { b.move(i, a.x.x, a.floor.x, a.z.x); val k = a.here.x.coerceAtLeast(.001f) * ease(3.4f, 1.4f, a.height).coerceAtLeast(.001f); b.size(i, k, if (i < 8) a.floor.x else 1f, k); if (i > 7 && now.cast[i - 8].step == 1) { b.copy(i, 16); won = true } } else b.size(i, 0f) }; if (!won) risers.bones.size(16, 0f)
        spots.fill(0f); for (i in 0 until cast.size) { val a = cast[i]; spots[i * 4] = a.x.x; spots[i * 4 + 1] = a.z.x + .05f; spots[i * 4 + 2] = .80f; spots[i * 4 + 3] = if (a.floor.x > .1f) 0f else .72f / (1 + a.height * 2.5f) * a.here.x.coerceIn(0f, 1f) }
        count = 0; drawn++; if (drawn in 6..8) { if (drawn == 6) cloth() else if (drawn == 7) bits() else sparks() }
        val l = LEVELS[level]; val shut = rail.x < .004f && hem.x < .02f && !cutout
        gl.enable(G.GL_DEPTH_TEST); gl.enable(G.GL_CULL_FACE); gl.disable(G.GL_BLEND); gl.depthMask(true); gl.cullFace(G.GL_BACK)
        if (!shut) dark?.let { d -> if (d.w == 1) return@let; into(d); gl.clear(G.GL_DEPTH_BUFFER_BIT); gl.useProgram(shade.id); gl.uniformMatrix4fv(shade.at.getValue("uSee"), lit)
            gl.enable(G.GL_POLYGON_OFFSET_FILL); gl.polygonOffset(2f, 3f); put(shade, risers, risers.bones, null); if (!cutout && cast.size < 4) gifts(shade, false, true)
            if (!cutout) rooms[now.place.ordinal]?.body?.forEach { if (it.shades) put(shade, it, it.bones, null) }; puppets(shade, false, few = !cutout); gl.disable(G.GL_POLYGON_OFFSET_FILL) }
        // What the boards mirror where nothing stands: the dark of the room
        into(big); val sky = rooms[here.x.toInt().coerceIn(0, 5)]?.air; fun dusk(i: Int): Float = sqrt((if (sky == null) .1f else sky[4 + i]) * .35f)
        if (cutout) gl.clearColor(0f, 0f, 0f, 0f) else gl.clearColor(dusk(0), dusk(1), dusk(2), 1f); gl.clear(G.GL_COLOR_BUFFER_BIT or G.GL_DEPTH_BUFFER_BIT)
        if (!shut) scene(l)
        if (!cutout && (rail.x < .995f || hem.x < .995f)) curtain()
        val blur = blur; val hazy = blur != null && !shut && focus[3] > 0
        // Never with an empty list: that kills the Android emulator
        if (!hazy) gl.invalidateFramebuffer(G.GL_FRAMEBUFFER, onlyDepth)
        gl.disable(G.GL_DEPTH_TEST); gl.disable(G.GL_CULL_FACE); val soft = glow; val rise = rise
        if (hazy && blur != null) { gl.useProgram(far.id); texture(far, "uDeep", 1, big.depth); gl.uniform4fv(far.at.getValue("uFocus"), 1, focus); var from = big
            for (i in 0..1) { into(blur[i]); texture(far, "uPic", 0, from.color); px(far, 1f / big.w, 1f / big.h, big.h / 1000f * if (i == 0) 5f else 9f, i.toFloat()); cover(); from = blur[i] } }
        if (soft != null && rise != null && !cutout) {
            gl.useProgram(down.id); var from = big
            for (i in soft.indices) { val t = soft[i]; into(t); texture(down, "uPic", 0, from.color); px(down, 1f / from.w, 1f / from.h, if (i == 0) 1.3f else 0f, 0f); cover(); from = t }
            gl.useProgram(up.id); for (i in 3 downTo 0) { into(rise[i]); texture(up, "uPic", 0, from.color); texture(up, "uFine", 1, soft[i].color); px(up, 1f / from.w, 1f / from.h, 0f, .85f); cover(); from = rise[i] }
        }
        into(null); gl.useProgram(last.id); texture(last, "uPic", 0, big.color); texture(last, "uGlow", 1, rise?.get(0)?.color ?: big.color); texture(last, "uNoise", 2, noise); texture(last, "uFar", 3, if (hazy) blur!![1].color else noise); texture(last, "uDeep", 4, if (hazy) big.depth else noise)
        val sharp = focus[3]; if (!hazy) focus[3] = 0f; gl.uniform4fv(last.at.getValue("uFocus"), 1, focus); focus[3] = sharp
        px(last, 1f / big.w, 1f / big.h, if (soft != null && !cutout) .055f else 0f, if (cutout) 1f else 0f)
        px[0] = 1f; px[1] = if (cutout) 1f else mood[20] * (1 + 1.9f * flash) * maxOf(.02f, dawn * dawn) * (1 - .985f * dusk.x * (1 - lone).coerceIn(0f, 1f)); px[2] = time; px[3] = 0f; gl.uniform4fv(last.at.getValue("uTint"), 1, px); cover(); gl.bindVertexArray(0)
    }
    private val none = IntArray(0)

    private fun scene(l: Level) {
        val mirror = !cutout && l.mirror; val lamps = lamps.v
        fun start(p: Prog, m: FloatArray) { gl.useProgram(p.id); gl.uniformMatrix4fv(p.at.getValue("uSee"), m); gl.uniformMatrix4fv(p.at.getValue("uLit"), lit); gl.uniform4fv(p.at.getValue("uL"), 12, lamps); gl.uniform4fv(p.at.getValue("uSpots"), 8, spots); texture(p, "uNoise", 0, noise); texture(p, "uShade", 1, dark?.depth ?: 0) }
        if (mirror) { // The cast upside down under the boards, which are then laid over it half clear
            for (i in 0..15) flip[i] = if (i / 4 == 1) -see[i] else see[i]
            gl.cullFace(G.GL_FRONT); start(solid, flip); puppets(solid, true, few = true); gifts(solid, true, true); put(solid, risers, risers.bones, risers.paints, few = true)
            start(room, flip); for (i in 0..5) { val r = rooms[i]; if (r != null && near(i)) { gl.uniform4fv(room.at.getValue("uAir"), 8, r.air); for (t in r.body) if (t.twin) put(room, t, t.bones, t.paints, few = true) } }; gl.cullFace(G.GL_BACK)
        }
        start(solid, see); puppets(solid, true, few = cast.size > 3); if (cutout) return gifts(solid, true) // more than three are small enough for the coarser cover
        put(solid, risers, risers.bones, risers.paints); gifts(solid, true, cast.size > 3); start(room, see)
        for (i in 0..5) { val r = rooms[i]; if (r == null || !near(i)) continue; gl.uniform4fv(room.at.getValue("uAir"), 8, r.air); for (t in r.body) put(room, t, t.bones, t.paints)
            if (mirror) { gl.enable(G.GL_BLEND); gl.blendFunc(G.GL_SRC_ALPHA, G.GL_ONE_MINUS_SRC_ALPHA) }; put(room, r.floor, r.floor.bones, r.floor.paints); gl.disable(G.GL_BLEND) }
        if (here.x != here.to || now.place == Place.FOYER) for (t in piers) if (t != null && abs(t.bones.m[3]) < frame.half(2f) + 2) put(room, t, t.bones, t.paints)
        flying(l)
    }

    private val two = FloatArray(8); private val one4 = FloatArray(12)
    private fun quads(n: Int) { count += n * 2; gl.bindVertexArray(empty); gl.drawArrays(G.GL_TRIANGLES, 0, n * 6) }
    /** Paper and petals, then what only adds light: beams, dust, sparks. */
    private fun flying(l: Level) {
        val f = frame; fun shot(p: Prog, s: Shot, kind: Float) { two[0] = time - s.born; two[1] = s.seed; two[2] = kind; two[4] = f.half(0f); two[5] = f.up.coerceAtMost(f.half(0f) * 4); gl.uniform4fv(p.at.getValue("uBurst"), 2, two) }
        gl.disable(G.GL_CULL_FACE)
        if (shots.any { it.kind == Burst.CONFETTI || it.kind == Burst.APPLAUSE }) { val p = bits(); gl.useProgram(p.id); gl.uniformMatrix4fv(p.at.getValue("uSee"), see); System.arraycopy(mood, 0, px, 0, 3); gl.uniform4fv(p.at.getValue("uTone"), 1, px)
            for (s in shots) if (s.kind == Burst.CONFETTI) { shot(p, s, 0f); quads(if (level < 3) 220 else 110) } else if (s.kind == Burst.APPLAUSE) { shot(p, s, 1f); quads(46) } }
        gl.enable(G.GL_BLEND); gl.blendFunc(G.GL_ONE_MINUS_DST_COLOR, G.GL_ONE); gl.depthMask(false)
        gl.useProgram(beam.id); gl.uniformMatrix4fv(beam.at.getValue("uSee"), see); gl.uniform4fv(beam.at.getValue("uEye"), 1, lamps.v); texture(beam, "uNoise", 0, noise); gl.bindVertexArray(empty)
        for (i in 0..5) { val r = rooms[i]; if (r != null && near(i)) for (b in 0 until r.beams.size / 12) { System.arraycopy(r.beams, b * 12, one4, 0, 12); gl.uniform4fv(beam.at.getValue("uBeam"), 3, one4); count += 2; gl.drawArrays(G.GL_TRIANGLE_STRIP, 0, 4) } }
        // The lone lamp's beam falls just behind its puppet, or it would fog the face
        val q = dusk.x * lone; if (q > .02f) { val z = seekZ.x - 1f; val c = one4; c[0] = seekX.x * .35f + f.half(0f) * .55f; c[1] = f.top(z) * 1.08f; c[2] = z; c[3] = .10f; c[4] = seekX.x; c[5] = seekY.x - 1.75f; c[6] = z; c[7] = 1.45f; c[8] = .95f * q; c[9] = .82f * q; c[10] = .58f * q; c[11] = .35f; gl.uniform4fv(beam.at.getValue("uBeam"), 3, c); count += 2; gl.drawArrays(G.GL_TRIANGLE_STRIP, 0, 4) }
        if (l.dust > 0) { gl.useProgram(dust.id); gl.uniformMatrix4fv(dust.at.getValue("uSee"), see); System.arraycopy(lamps.v, 0, sixteen, 0, 16); sixteen[7] = h / w.toFloat(); gl.uniform4fv(dust.at.getValue("uL"), 4, sixteen); px(dust, f.half(0f) * 1.1f, f.up.coerceIn(3f, 14f), .55f, 0f, "uBox"); px(dust, mood[0], mood[1], mood[2], 0f, "uTone"); quads(l.dust) }
        if (shots.any { it.kind != Burst.CONFETTI }) { val p = sparks(); gl.useProgram(p.id); gl.uniformMatrix4fv(p.at.getValue("uSee"), see)
            for (s in shots) if (s.kind == Burst.FIREWORKS) { shot(p, s, 0f); quads(448) } else if (s.kind != Burst.CONFETTI) { shot(p, s, if (s.kind == Burst.FLASH) 2f else 1f); quads(if (s.kind == Burst.FLASH) 6 else 14) } }
        gl.depthMask(true); gl.disable(G.GL_BLEND); gl.enable(G.GL_CULL_FACE)
    }
    private val sixteen = FloatArray(16)

    private fun curtain() { val p = cloth(); gl.disable(G.GL_CULL_FACE); gl.useProgram(p.id); texture(p, "uNoise", 0, noise); val c = one4; c[0] = rail.x; c[1] = hem.x; c[2] = rail.v * .5f; c[3] = if (now.calm) 0f else time; c[4] = w / h.toFloat(); c[5] = 0f; c[6] = 0f; c[7] = 0f
        for (i in 0..2) c[8 + i] = mix(LIGHT[0][i], tint[i].x * 2, .12f); c[11] = 0f; gl.uniform4fv(p.at.getValue("uCloth"), 3, c); quads(2 * 104 * 14) }

    /** After [draw]: did anything reach the screen? A column through the middle that is all black means the phone only pretends. */
    fun blank(): Boolean {
        val n = minOf(h, 512); val b = ByteBuffer.allocateDirect(n * 4); gl.readPixels(w / 2, (h - n) / 2, 1, n, b)
        return (0 until n * 4).none { it % 4 != 3 && b.get(it).toInt() != 0 }
    }
}

/** Watches how long frames take and says which of Engine.LEVELS to use. [best] is the longest a good frame takes, in seconds. */
class Pace(private val best: Float) {
    var level = 1; private set
    /** The phone can't even do the last level: better a picture that stands still than a page that hangs. */
    var tired = false
    private var frames = -20; private var slow = 0; private var good = 0; private var top = 0; private var crawl = 0; private var late = 0; private var patience = 90
    /** Loading, a new page: don't judge the next frames. */
    fun rest() { frames = -20; slow = 0; late = 0 }
    /** True when [level] changed. */
    fun frame(dt: Float): Boolean {
        crawl = if (dt > .2f) crawl + 1 else 0
        if (crawl == 5) { crawl = 0; val end = Engine.LEVELS.size - 1; if (level == end) { tired = true; return false }; top = level; level = end; good = 0; rest(); return true }
        if (frames++ < 0) return false
        if (dt > best * 1.35f) slow++; if (dt > .12f) late++
        if (frames < 45) return false
        val bad = slow > 16; val fine = slow <= 2; val jerky = late > 22; rest()
        if (bad) { good = 0; if (level == Engine.LEVELS.size - 1) { tired = jerky; return false }; top = level + 1; level++; return true }
        good = if (fine) good + 1 else 0
        // A level that was too much once is tried again after more than a minute without a slow picture, and then ever more rarely
        if (good < if (level > top) 8 else patience) return false
        if (level <= top) patience *= 2
        good = 0; level--; return true
    }
}
