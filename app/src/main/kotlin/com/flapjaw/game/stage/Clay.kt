package com.flapjaw.game.stage

import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

const val TAU = (2 * PI).toFloat()
fun ease(a: Float, b: Float, x: Float): Float { val t = ((x - a) / (b - a)).coerceIn(0f, 1f); return t * t * (3 - 2 * t) }
fun mix(a: Float, b: Float, t: Float) = a + (b - a) * t
/** sRGB channel [shift] of a colour as linear light. */
fun light(c: Int, shift: Int) = ((c shr shift and 255) / 255f).pow(2.2f)

/**
 * 3x4 matrices, one per moving part, as three rows of four floats: what the shader reads. move, turn and size work inside
 * the part, like a Canvas. [bend] per part: the tip of a unit long part along y goes sideways by x, z; its middle by z, w.
 */
class Bones(val n: Int) {
    val m = FloatArray(n * 12); val bend = FloatArray(n * 4)
    init { for (b in 0 until n) reset(b) }
    fun reset(b: Int) { val o = b * 12; for (i in 0 until 12) m[o + i] = if (i % 5 == 0) 1f else 0f }
    fun copy(from: Int, to: Int) = System.arraycopy(m, from * 12, m, to * 12, 12)
    fun move(b: Int, x: Float, y: Float, z: Float) { for (r in 0..2) { val o = b * 12 + r * 4; m[o + 3] += m[o] * x + m[o + 1] * y + m[o + 2] * z } }
    fun size(b: Int, x: Float, y: Float = x, z: Float = x) { for (r in 0..2) { val o = b * 12 + r * 4; m[o] *= x; m[o + 1] *= y; m[o + 2] *= z } }
    private fun turn(b: Int, i: Int, j: Int, a: Float) {
        if (a == 0f) return
        val c = cos(a); val s = sin(a)
        for (r in 0..2) { val o = b * 12 + r * 4; val p = m[o + i]; val q = m[o + j]; m[o + i] = p * c + q * s; m[o + j] = q * c - p * s }
    }
    /** Nods: what looks at the audience looks down. */
    fun turnX(b: Int, a: Float) = turn(b, 1, 2, a)
    /** Looks to the audience's right. */
    fun turnY(b: Int, a: Float) = turn(b, 2, 0, a)
    /** Leans to the audience's left. */
    fun turnZ(b: Int, a: Float) = turn(b, 0, 1, a)
    fun x(b: Int, x: Float, y: Float, z: Float) = at(b * 12, x, y, z)
    fun y(b: Int, x: Float, y: Float, z: Float) = at(b * 12 + 4, x, y, z)
    fun z(b: Int, x: Float, y: Float, z: Float) = at(b * 12 + 8, x, y, z)
    private fun at(o: Int, x: Float, y: Float, z: Float) = m[o] * x + m[o + 1] * y + m[o + 2] * z + m[o + 3]
    /** Part [b], built from y = 0 to 1, reaches from one point to another in the space it is in; thickness stays. */
    fun reach(b: Int, x0: Float, y0: Float, z0: Float, x1: Float, y1: Float, z1: Float) {
        move(b, x0, y0, z0)
        val dx = x1 - x0; val dy = y1 - y0; val dz = z1 - z0; val len = maxOf(0.05f, sqrt(dx * dx + dy * dy + dz * dz))
        // x axis: across the arm, as level as it goes with z towards the audience
        var ax = dy; var ay = -dx; val al = sqrt(ax * ax + ay * ay).let { if (it < 1e-3f) { ax = 1f; ay = 0f; 1f } else it }; ax /= al; ay /= al
        val yx = dx / len; val yy = dy / len; val yz = dz / len
        val zx = ay * yz; val zy = -ax * yz; val zz = ax * yy - ay * yx
        for (r in 0..2) { val o = b * 12 + r * 4; val p = m[o]; val q = m[o + 1]; val s = m[o + 2]
            m[o] = p * ax + q * ay; m[o + 1] = (p * yx + q * yy + s * yz) * len; m[o + 2] = p * zx + q * zy + s * zz }
    }
}

/** A finished shape in memory: 24 bytes a corner (place 3 floats, normal 4 shorts with blush last, bone, paint, light left by neighbours, turn to blink). [faces] holds a coarser cover after the first [count], for shadows and mirrors. */
class Solid(val corners: ByteBuffer, val faces: ByteBuffer, val count: Int, val few: Int)

/**
 * Models shapes out of smooth sheets, all in code. Every part belongs to a bone and a paint; [set] places it inside the bone.
 * Slow, so away from the GL and the main thread. To add a thing: Clay().apply { ball(...); lathe(...) }.fire()
 */
class Clay {
    private var p = FloatArray(30000); private var nr = FloatArray(30000); private var tag = ByteArray(40000); private var shade = FloatArray(10000); private var blush = FloatArray(10000)
    private var faces = ShortArray(60000); private var rough = ShortArray(20000); private var np = 0; private var nf = 0; private var nc = 0
    val corners get() = np
    private val at = Bones(1); private val o = FloatArray(3)
    /** 1..255 for what comes next: its turn to blink, 0 = steady. */
    var turn = 0
    /** Last touch on every corner in bone space, for shapes that share a curve such as the smile. */
    var warp: ((FloatArray) -> Unit)? = null

    fun set(x: Float = 0f, y: Float = 0f, z: Float = 0f, rx: Float = 0f, ry: Float = 0f, rz: Float = 0f, sx: Float = 1f, sy: Float = sx, sz: Float = sx) = apply {
        at.reset(0); at.move(0, x, y, z); at.turnZ(0, rz); at.turnY(0, ry); at.turnX(0, rx); at.size(0, sx, sy, sz)
    }

    /** On from [set], along its own turned axes. */
    fun move(x: Float, y: Float, z: Float = 0f) = apply { at.move(0, x, y, z) }

    /** A sheet of (nu + 1) x (nv + 1) corners, or nu around when [round]. Closed shapes turn their outside out by themselves; open ones face where u goes right and v goes up. */
    fun sheet(bone: Int, paint: Int, nu: Int, nv: Int, round: Boolean = true, f: (u: Float, v: Float, o: FloatArray) -> Unit) {
        val cols = if (round) nu else nu + 1; val from = np; val more = cols * (nv + 1); val f0 = nf
        while (np + more > shade.size) { p = p.copyOf(p.size * 2); nr = nr.copyOf(nr.size * 2); tag = tag.copyOf(tag.size * 2); shade = shade.copyOf(shade.size * 2); blush = blush.copyOf(blush.size * 2) }
        while (nf + nu * nv * 6 > faces.size) faces = faces.copyOf(faces.size * 2)
        check(np + more < 65535)
        for (j in 0..nv) for (i in 0 until cols) {
            f(i / nu.toFloat(), j / nv.toFloat(), o)
            val x = at.x(0, o[0], o[1], o[2]); val y = at.y(0, o[0], o[1], o[2]); val z = at.z(0, o[0], o[1], o[2])
            o[0] = x; o[1] = y; o[2] = z; warp?.invoke(o)
            o.copyInto(p, np * 3); tag[np * 4] = bone.toByte(); tag[np * 4 + 1] = paint.toByte(); tag[np * 4 + 3] = turn.toByte(); shade[np] = 1f; blush[np] = 0f; np++
        }
        for (j in 0 until nv) for (i in 0 until nu) {
            val a = from + j * cols + i; val b = from + j * cols + (i + 1) % cols; val c = a + cols; val d = b + cols
            for (k in intArrayOf(a, b, d, a, d, c)) faces[nf++] = k.toShort()
        }
        // Every second corner is enough for a shadow, where there are plenty
        val k2 = if (nu >= 12 && nv >= 8 && nu % 2 == 0 && nv % 2 == 0) 2 else 1; val r0 = nc; while (nc + nu * nv * 6 > rough.size) rough = rough.copyOf(rough.size * 2)
        for (j in 0 until nv step k2) for (i in 0 until nu step k2) { val a = from + j * cols + i; val b = from + j * cols + (i + k2) % cols; for (k in intArrayOf(a, b, b + cols * k2, a, b + cols * k2, a + cols * k2)) rough[nc++] = k.toShort() }
        fun idx(k: Int) = (faces[k].toInt() and 0xFFFF) * 3
        if (round) {
            var vol = 0.0; val cx = p[from * 3]; val cy = p[from * 3 + 1]; val cz = p[from * 3 + 2]
            for (k in f0 until nf step 3) { val a = idx(k); val b = idx(k + 1); val c = idx(k + 2)
                val ax = p[a] - cx; val ay = p[a + 1] - cy; val az = p[a + 2] - cz; val bx = p[b] - cx; val by = p[b + 1] - cy; val bz = p[b + 2] - cz; val qx = p[c] - cx; val qy = p[c + 1] - cy; val qz = p[c + 2] - cz
                vol += ax * (by * qz - bz * qy) + ay * (bz * qx - bx * qz) + az * (bx * qy - by * qx) }
            if (vol < 0) for (k in f0 until nf step 3) { val t = faces[k + 1]; faces[k + 1] = faces[k + 2]; faces[k + 2] = t }
            if (vol < 0) for (k in r0 until nc step 3) { val t = rough[k + 1]; rough[k + 1] = rough[k + 2]; rough[k + 2] = t }
        }
        for (k in from * 3 until np * 3) nr[k] = 0f
        for (k in f0 until nf step 3) { val a = idx(k); val b = idx(k + 1); val c = idx(k + 2)
            val ux = p[b] - p[a]; val uy = p[b + 1] - p[a + 1]; val uz = p[b + 2] - p[a + 2]; val vx = p[c] - p[a]; val vy = p[c + 1] - p[a + 1]; val vz = p[c + 2] - p[a + 2]
            val nx = uy * vz - uz * vy; val ny = uz * vx - ux * vz; val nz = ux * vy - uy * vx
            for (q in intArrayOf(a, b, c)) { nr[q] += nx; nr[q + 1] += ny; nr[q + 2] += nz } }
        // Where a whole row meets in one point its corners share one normal
        for (j in intArrayOf(0, nv)) { val r = (from + j * cols) * 3
            if ((1 until cols).all { abs(p[r + it * 3] - p[r]) + abs(p[r + it * 3 + 1] - p[r + 1]) + abs(p[r + it * 3 + 2] - p[r + 2]) < 1e-5f })
                for (k in 0..2) { var s = 0f; for (i in 0 until cols) s += nr[r + i * 3 + k]; for (i in 0 until cols) nr[r + i * 3 + k] = s } }
        for (q in from until np) { val k = q * 3; val l = sqrt(nr[k] * nr[k] + nr[k + 1] * nr[k + 1] + nr[k + 2] * nr[k + 2]).coerceAtLeast(1e-12f); for (i in 0..2) nr[k + i] /= l }
    }

    private fun corner(a: Float, n: Float) = if (a < 0) -(-a).pow(2 / n) else a.pow(2 / n)

    /** Ball to box: [n] 2 is round, 3 soft, 8 nearly a box. */
    fun ball(bone: Int, paint: Int, rx: Float, ry: Float = rx, rz: Float = rx, nu: Int = 24, nv: Int = 14, n: Float = 2f) = sheet(bone, paint, nu, nv) { u, v, o ->
        val a = u * TAU; val b = (v - .5f) * TAU / 2; val r = corner(cos(b).coerceAtLeast(0f), n)
        o[0] = rx * r * corner(cos(a), n); o[1] = ry * corner(sin(b), n); o[2] = rz * r * corner(sin(a), n)
    }
    /** Box with rounded edges. */
    fun box(bone: Int, paint: Int, hx: Float, hy: Float, hz: Float, r: Float, k: Int = 3) = sheet(bone, paint, 4 * k + 4, 2 * k + 3) { u, v, o ->
        val i = (u * (4 * k + 4) + .5f).toInt(); val q = i / (k + 1); val a = (q + (i % (k + 1)) / k.toFloat()) * TAU / 4
        val j = (v * (2 * k + 3) + .5f).toInt(); val up = j > k + 1
        val b = when { j == 0 || j == 2 * k + 3 -> 1f; up -> (j - k - 2) / k.toFloat(); else -> 1 - (j - 1) / k.toFloat() } * TAU / 4
        // First and last row close the lids in the middle
        val lid = j == 0 || j == 2 * k + 3; val c = cos(b)
        o[0] = if (lid) 0f else (if (q == 0 || q == 3) hx - r else r - hx) + r * c * cos(a)
        o[1] = (if (up) hy - r else r - hy) + r * (if (up) sin(b) else -sin(b))
        o[2] = if (lid) 0f else (if (q < 2) hz - r else r - hz) + r * c * sin(a)
    }
    /** Turned on a lathe along y: [line] is radius, height, radius, height... smoothed. The cross-section is [sx] by [sz], from round (n 2) to square. */
    fun lathe(bone: Int, paint: Int, line: FloatArray, sx: Float = 1f, sz: Float = 1f, n: Float = 2f, nu: Int = 28, soft: Int = 4) {
        val k = line.size / 2 - 1
        sheet(bone, paint, nu, k * soft) { u, v, o ->
            val t = v * k; val i = minOf(k - 1, t.toInt()); val f = t - i
            val r = maxOf(0f, curve(line, i, f, 0)); val a = u * TAU
            o[0] = r * sx * corner(cos(a), n); o[1] = curve(line, i, f, 1); o[2] = r * sz * corner(sin(a), n)
        }
    }
    private fun curve(l: FloatArray, i: Int, f: Float, c: Int, w: Int = 2): Float {
        val k = l.size / w - 1; fun g(j: Int) = l[j.coerceIn(0, k) * w + c]
        val a = g(i - 1); val b = g(i); val d = g(i + 1); val e = g(i + 2)
        // Softer than Catmull-Rom so that profiles don't bulge past their points
        val s = 0.42f; val m0 = (d - a) * s; val m1 = (e - b) * s; val f2 = f * f; val f3 = f2 * f
        return (2 * f3 - 3 * f2 + 1) * b + (f3 - 2 * f2 + f) * m0 + (-2 * f3 + 3 * f2) * d + (f3 - f2) * m1
    }
    /** A tube along smoothed points x, y, z...; [r] gives its radius from start to end, and round caps close it. */
    fun tube(bone: Int, paint: Int, path: FloatArray, nu: Int = 10, nv: Int = 20, flat: Float = 1f, r: (Float) -> Float) {
        val k = path.size / 3 - 1; val c = FloatArray(3); val d = FloatArray(3); val a = FloatArray(3); val b = FloatArray(3)
        fun spot(t: Float, q: FloatArray) { val s = (t * k).coerceIn(0f, k - 1e-4f); val i = s.toInt(); for (j in 0..2) q[j] = curve(path, i, s - i, j, 3) }
        fun unit(q: FloatArray) { val l = sqrt(q[0] * q[0] + q[1] * q[1] + q[2] * q[2]).coerceAtLeast(1e-9f); for (j in 0..2) q[j] /= l }
        a[0] = 1f; a[1] = .13f; a[2] = .07f; var last = -1f
        sheet(bone, paint, nu, nv) { u, v, o ->
            // The caps take the first and last three rows
            val cap = 3f / nv; val t = ((v - cap) / (1 - 2 * cap)).coerceIn(0f, 1f); val e = if (v < cap) 1 - v / cap else if (v > 1 - cap) (v - 1 + cap) / cap else 0f
            if (v != last) { last = v
                spot(t, c); spot(minOf(1f, t + .01f), d); spot(maxOf(0f, t - .01f), b); for (j in 0..2) d[j] -= b[j]; unit(d)
                val s = a[0] * d[0] + a[1] * d[1] + a[2] * d[2]; for (j in 0..2) a[j] -= d[j] * s; unit(a)
                b[0] = d[1] * a[2] - d[2] * a[1]; b[1] = d[2] * a[0] - d[0] * a[2]; b[2] = d[0] * a[1] - d[1] * a[0] }
            val w = r(t); val out = w * cos(e * TAU / 4).coerceAtLeast(0f); val on = w * sin(e * TAU / 4) * if (v < .5f) -1 else 1
            for (j in 0..2) o[j] = c[j] + d[j] * on + (a[j] * cos(u * TAU) + b[j] * sin(u * TAU) * flat) * out
        }
    }

    /** Darkens what a ball at x, y, z with radius [r] shades on [bone] nearby: where parts touch, light doesn't get in. */
    fun shade(bone: Int, x: Float, y: Float, z: Float, r: Float, k: Float = .8f, paint: Int = -1) {
        for (i in 0 until np) if (tag[i * 4].toInt() == bone && (paint < 0 || tag[i * 4 + 1].toInt() == paint)) {
            val dx = x - p[i * 3]; val dy = y - p[i * 3 + 1]; val dz = z - p[i * 3 + 2]; val d = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(1e-4f)
            val c = (nr[i * 3] * dx + nr[i * 3 + 1] * dy + nr[i * 3 + 2] * dz) / d
            shade[i] *= 1 - k * (r * r / maxOf(r * r, d * d)) * (c * .7f + .3f).coerceIn(0f, 1f)
        }
    }
    /** Rosy where [f] says so, 0..1. */
    fun blush(bone: Int, paint: Int, f: (Float, Float, Float) -> Float) { for (i in 0 until np) if (tag[i * 4].toInt() == bone && tag[i * 4 + 1].toInt() == paint) blush[i] = f(p[i * 3], p[i * 3 + 1], p[i * 3 + 2]).coerceIn(0f, 1f) }
    /** Light that reaches a corner, by place: for hollows. */
    fun dim(bone: Int, paint: Int, f: (Float, Float, Float) -> Float) { for (i in 0 until np) if (tag[i * 4].toInt() == bone && tag[i * 4 + 1].toInt() == paint) shade[i] *= f(p[i * 3], p[i * 3 + 1], p[i * 3 + 2]) }

    fun fire(): Solid {
        val v = ByteBuffer.allocateDirect(np * 24).order(ByteOrder.nativeOrder())
        for (i in 0 until np) {
            for (k in 0..2) v.putFloat(p[i * 3 + k])
            for (k in 0..2) v.putShort((nr[i * 3 + k] * 32767).toInt().toShort()); v.putShort((blush[i] * 32767).toInt().toShort())
            v.put(tag[i * 4]); v.put(tag[i * 4 + 1]); v.put((shade[i].coerceIn(0f, 1f) * 255).toInt().toByte()); v.put(tag[i * 4 + 3])
        }
        val f = ByteBuffer.allocateDirect((nf + nc) * 2).order(ByteOrder.nativeOrder()); for (i in 0 until nf) f.putShort(faces[i]); for (i in 0 until nc) f.putShort(rough[i])
        v.position(0); f.position(0); return Solid(v, f, nf, nc)
    }
}
