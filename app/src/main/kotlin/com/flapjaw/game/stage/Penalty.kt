package com.flapjaw.game.stage

import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * "The Penalty": last minute of the final. The striker has the finest hair in football, the keeper has the shakes, the referee has a whistle he has waited all night to blow, and the ball has just understood what a foot is for.
 * The goal stands on the line z = [GOAL] and opens to +z, the spot is at 0, the run-up goes along +z, right up the far stand. Shots from the goal's side look to +z: there everything is lit from the other side, see [turned].
 */
class Penalty : Play(*CUES) {
    companion object {
        /** The striker, the keeper, the referee, the ball. */
        val CUES = arrayOf(intArrayOf(4600, 6300, 10850, 12450, 18300, 19400, 28000, 29550), intArrayOf(8700, 10400, 17000, 17950, 25700, 27400, 31850, 32750), intArrayOf(2500, 4200, 12850, 14150, 19750, 20850, 29900, 31500), intArrayOf(6700, 8300, 15300, 16600, 22550, 24450, 33100, 34100)); const val LENGTH = 38_000
        private const val STAR = 0; private const val KEEP = 1; private const val REF = 2; private const val BALL = 3
        private const val KICK = 22.15f; private const val APEX = 23.45f; private const val SMACK = 25.15f; private const val OVER = 27.46f; private const val PEEP = 35.02f; private const val BLAST = 35.75f; private const val LAND = 36.78f; private const val AWAY = 37.05f
        private const val GOAL = -10f; private const val DEEP = 2.8f; private const val POST = 5.6f; private const val BAR = 5.2f
        /** The bowl of the stadium: middle, half width and half length of the pitch, rows, how far apart and how steep. */
        private const val MID = 18f; private const val WIDE = 21f; private const val LONG = 35f; private const val ROWS = 6; private const val STEP = 2.1f; private const val RISE = 1.35f
        private const val TOPY = 11f; private const val TOPZ = MID + LONG + 14.7f
        private const val PI1 = 3.14159f; private const val ROUND = .52f; private const val HIGH = 1.121f; private const val R = .497f
        private const val GOLD = 0xFFFFC21C.toInt(); private const val WHITE = 0xFFFFF8EA.toInt(); private const val NAVY = 0xFF1B1D3A.toInt(); private const val GRASS = 0xFF3FA83A.toInt(); private const val RED = 0xFFE92C3C.toInt()
        private val GLITTER = intArrayOf(0xFFFFD23C.toInt(), 0xFFFF4F6E.toInt(), 0xFF4FD8FF.toInt(), 0xFFFFFFFF.toInt(), 0xFF8CFF7A.toInt(), 0xFFFF9A3C.toInt())
        /** Fireworks: when, x, y, z. */
        private val BANGS = floatArrayOf(22.95f, -11f, 40f, -30f, 23.5f, 12f, 38f, -30f, 23.95f, -9f, 30f, -32f, 27.8f, -13f, 17f, -46f, 28.05f, 10f, 18f, -46f, 28.55f, -4f, 18.5f, -48f, 29.1f, 14f, 17f, -46f, 37.0f, -11f, 17f, -46f, 37.35f, 10f, 18f, -46f)
    }
    private val star = Actor(0xFFFF8152.toInt(), 7, 1).apply { paints.paint(P.SUIT, RED, .75f, felt = .9f, bump = .2f).paint(P.COLLAR, GOLD, .7f, felt = .8f, bump = .2f).paint(P.PALE, WHITE, .7f, felt = .7f, bump = .16f).paint(P.TRIM, WHITE, .7f, felt = .7f).paint(P.SHOE, GOLD, .15f, bump = .02f).paint(P.INK, 0xFF7A3B12.toInt(), .6f, felt = .6f, bump = .2f).paint(P.GEAR, 0xFF2A2440.toInt(), .4f) }
    private val keep = Actor(0xFF45C4F5.toInt(), 2, 2).apply { scale = .84f; paints.paint(P.SUIT, 0xFFFFD21F.toInt(), .75f, 0xFF252B5C.toInt(), Pattern.STRIPES, felt = .9f, bump = .2f).paint(P.COLLAR, 0xFF252B5C.toInt(), .7f, felt = .9f, bump = .2f).paint(P.GEAR, 0xFFFF7A1A.toInt(), .5f, felt = .35f, bump = .14f).paint(P.TRIM, WHITE, .6f, felt = .5f).paint(P.INK, 0xFF2B2E78.toInt(), .55f, felt = .5f, bump = .2f).paint(P.SHOE, 0xFFFF7A1A.toInt(), .2f, bump = .03f) }
    private val ref = Actor(0xFFBE7CF2.toInt(), 5, 3).apply { scale = 1.12f; paints.paint(P.SUIT, 0xFF23212F.toInt(), .7f, felt = .8f, bump = .2f).paint(P.COLLAR, WHITE, .7f, felt = .7f).paint(P.INK, WHITE, .85f, felt = 1f, bump = .35f).paint(P.GEAR, WHITE, .85f, felt = 1f, bump = .35f).paint(P.TRIM, 0xFFFFDD2E.toInt(), .3f, bump = .02f).paint(P.SHOE, 0xFF17151F.toInt(), .15f, bump = .03f) }
    private val ball = Actor(0xFFFFFBF2.toInt(), 0, 4).apply { scale = ROUND; headOnly = true; paints.paint(P.SKIN, 0xFFFFFBF2.toInt(), .34f, bump = .10f).paint(P.GEAR, NAVY, .30f, bump = .08f).paint(P.INK, NAVY, .5f, felt = .4f).paint(P.NOSE, 0xFFFF6A8A.toInt(), .16f, bump = .02f); for (k in 0..2) paints[P.EYE * 12 + 4 + k] = light(0xFF2F9A5A.toInt(), 16 - k * 8) }
    init { cast.add(star); cast.add(keep); cast.add(ref); cast.add(ball) }
    override val cuts = floatArrayOf(2.35f, 4.4f, 6.5f, 8.5f, 10.6f, 12.65f, 14.3f, 15.12f, 16.8f, 18.12f, 19.58f, 20.95f, KICK, APEX, 24.6f, 27.46f, 29.72f, 31.68f, 34.25f)
    private fun shot(t: Float): Int { var n = 0; for (c in cuts) if (t >= c) n++; return n }
    /** Seen from the goal. */
    private fun turned(n: Int) = n == 5 || n == 6 || n == 8 || n == 10

    // ---- the set ----
    private lateinit var champ: Mesh; private lateinit var catcher: Mesh; private lateinit var owl: Mesh; private lateinit var leather: Mesh
    private lateinit var pitch: Prop; private lateinit var bowl: Prop; private lateinit var goal: Prop; private lateinit var wig: Prop; private lateinit var whistle: Prop; private lateinit var comb: Prop; private lateinit var leg: Prop
    private lateinit var fansA: Prop; private lateinit var fansB: Prop
    override fun body(i: Int) = when (i) { STAR -> champ; KEEP -> catcher; REF -> owl; else -> leather }
    override fun crown(i: Int) = when (i) { STAR -> 2.55f; KEEP -> 1.75f; BALL -> 1.75f; else -> 1.65f }

    /** The ball's skin: the puppet's own head pushed out until it is round. */
    private fun round(o: FloatArray) { val y = o[1]; val f = Puppets.FACES[0]; val want = .95f * sqrt((1 - ((y - .34f) / .965f).let { it * it }).coerceAtLeast(.0004f)); val s = (want / (f.w * f.wide(y)).coerceAtLeast(.02f)).coerceAtMost(1.3f); o[0] *= s; o[2] *= s }
    /** A spot on it: which way from its middle, how far off the skin. */
    private fun skin(x: Float, y: Float, z: Float, lift: Float, o: FloatArray) { val l = sqrt(x * x + y * y + z * z); val e = y / l; val h = sqrt((1 - e * e).coerceAtLeast(0f)); val g = sqrt(x * x + z * z).coerceAtLeast(1e-5f); val c = x / g; val s = z / g; val q = h / (abs(c).pow(2.35f) + abs(s).pow(2.35f)).pow(1 / 2.35f) * lift; o[0] = .95f * q * c; o[1] = .34f + .96f * e * lift; o[2] = .86f * q * s }

    /** A place on the bowl: angle, how far behind the boards. */
    private fun ring(a: Float, d: Float, o: FloatArray) { val c = cos(a); val s = sin(a); val r = 1 / ((abs(c) / (WIDE + d)).pow(4) + (abs(s) / (LONG + d)).pow(4)).pow(.25f); o[0] = r * c; o[2] = MID + r * s }

    override fun model(): List<Prop> {
        champ = Mesh(Puppets.own(7) { for (i in 0..1) { for (k in 0..2) { set(0f, .15f - k * .045f, .02f + k * .11f, rx = .35f + k * .12f); box(B.FOOT + i, P.PALE, .12f, .018f, .03f, .015f, 1) }; for (k in 0..5) { set((k % 2 - .5f) * .22f, -.15f, -.14f + (k / 2) * .20f); ball(B.FOOT + i, P.GEAR, .045f, .055f, .045f, 8, 5) } }
            // The one hair that is really his
            set(); tube(B.HEAD, P.INK, floatArrayOf(0f, .98f, 0f, .02f, 1.25f, .02f, .16f, 1.42f, .05f, .24f, 1.30f, .06f, .14f, 1.24f, .06f), 6, 16) { .022f } })
        catcher = Mesh(Puppets.own(2) { for (i in 0..1) { val s = i * 2 - 1f
            set(0f, .30f, 0f); ball(B.HAND + i, P.GEAR, .40f, .36f, .22f, 24, 14, 2.5f); for (k in -1..1) { set(k * .235f, .66f - abs(k) * .05f, 0f, rz = k * -.16f); ball(B.HAND + i, P.GEAR, .145f, .27f, .16f, 14, 10) }; set(s * -.44f, .28f, .03f, rz = s * .9f); ball(B.HAND + i, P.GEAR, .13f, .24f, .15f, 14, 10)
            set(0f, .30f, .20f); ball(B.HAND + i, P.TRIM, .24f, .22f, .06f, 18, 8, 3f); set(0f, -.03f, 0f); lathe(B.HAND + i, P.TRIM, floatArrayOf(.0f, -.12f, .24f, -.10f, .27f, .0f, .25f, .10f, 0f, .12f), nu = 18, soft = 2)
            // Two bunches of hair that say what she feels
            set(0f, .04f, 0f); lathe(B.GEAR + i, P.GEAR, floatArrayOf(0f, -.10f, .15f, -.09f, .18f, 0f, .15f, .09f, 0f, .10f), nu = 14, soft = 2)
            for (k in 0..4) { val a = k * 1.257f + .3f; val c = cos(a); val q = sin(a); set(); tube(B.GEAR + i, P.INK, floatArrayOf(c * .04f, .05f, q * .04f, s * .06f + c * .20f, .30f, q * .20f, s * .18f + c * .34f, .52f, q * .32f, s * .32f + c * .44f, .44f, q * .42f), 7, 14) { v -> .115f * (1 - v * .75f) } } } })
        owl = Mesh(Puppets.own(5) { for (s in intArrayOf(-1, 1)) for (k in 0..3) { set(); val u = k / 3f; tube(B.HEAD, P.GEAR, floatArrayOf(s * .72f, .42f + .16f * k, -.15f, s * (1.02f - .10f * k), .60f + .20f * k, -.12f, s * (1.26f - .12f * k), .82f + .27f * k, -.05f, s * (1.34f - .14f * k), 1.10f + .24f * k, .02f), 9, 14) { v -> (.17f - .03f * u) * (1 - v * .82f) } }
            // The cards look out of the pocket, for anybody who talks
            set(.40f, .98f, .56f, rx = -.42f, rz = -.12f); box(B.BODY, P.TRIM, .10f, .15f, .02f, .015f, 1); set(.30f, .95f, .59f, rx = -.42f, rz = .10f); box(B.BODY, P.NOSE, .10f, .15f, .02f, .015f, 1); set(.35f, .82f, .63f, rx = -.36f); box(B.BODY, P.SUIT, .22f, .12f, .04f, .03f, 2) })
        leather = Mesh(Puppets.giant(0, 1, ::round) { val o = FloatArray(3)
            // Five-cornered patches, and seams that run on from their corners; some lie across the mouth and part with it: x, y, z, size
            val at = floatArrayOf(0f, .90f, .44f, .37f, .82f, -.16f, .56f, .34f, -.82f, -.16f, .56f, .34f, .80f, .52f, -.36f, .37f, -.80f, .52f, -.36f, .37f, 0f, .10f, -1f, .37f, .56f, -.60f, -.62f, .33f, -.56f, -.60f, -.62f, .33f, 0f, -.90f, .46f, .30f)
            for (i in at.indices step 4) { val l = sqrt(at[i] * at[i] + at[i + 1] * at[i + 1] + at[i + 2] * at[i + 2]); val dx = at[i] / l; val dy = at[i + 1] / l; val dz = at[i + 2] / l; val g = sqrt(dx * dx + dz * dz).coerceAtLeast(.001f); val ux = -dz / g; val uz = dx / g; val vx = -dy * uz; val vy = g; val vz = dy * ux; val big = at[i + 3]
                // Up on the skin is v = (-dy uz .. ), so that every patch stands on a side
                val y0 = .34f + .96f * dy; for (up in 0..1) { if (if (up == 1) y0 + big < .05f else y0 - big > 0f) continue; val b = if (up == 1) B.HEAD else B.JAW
                    set(); sheet(b, P.GEAR, 25, 4) { u, v, q -> val a = u * TAU; val c = a % (TAU / 5) - TAU / 10; val w = big * .81f / cos(c) * min(1f, v * 1.34f); val x = -sin(a) * w; val y = cos(a) * w; skin(dx + ux * x + vx * y, dy + vy * y, dz + uz * x + vz * y, if (v > .99f) .985f else 1.012f + .008f * (1 - v), q)
                        val lip = .24f * ((q[0] / .93f).pow(2) - .28f) * exp(-(q[1] / .42f).pow(2)); q[1] = if (up == 1) max(q[1], lip + .045f) else min(q[1], lip - .045f) } }
                for (k in 0..4) { val a = k * TAU / 5; val x = -sin(a); val y = cos(a); fun far(w: Float) { skin(dx + ux * x * w + vx * y * w, dy + vy * y * w, dz + uz * x * w + vz * y * w, 1.002f, o) }; far(big + .30f); val e = o[1]; far(big); if (min(e, o[1]) < .14f && max(e, o[1]) > -.12f || o[2] > .35f && abs(o[0]) < .62f && e in .1f..1.0f) continue
                    val p = FloatArray(12); for (j in 0..3) { far(big - .02f + .32f * j / 3f); o.copyInto(p, j * 3) }; set(); tube(if (e > 0) B.HEAD else B.JAW, P.GEAR, p, 5, 9) { .015f } } } })

        pitch = Prop(Clay().apply { set()
            for (k in 0 until 14) sheet(0, k % 2, 8, 2, round = false) { u, v, o -> o[0] = (u - .5f) * 52f; o[2] = -17f + 5f * (k + 1 - v); o[1] = 0f }
            fun line(x: Float, z: Float, hx: Float, hz: Float) { set(x, 0f, z); box(0, 2, hx, .022f, hz, .02f, 1) }
            for (e in 0..1) { fun q(z: Float): Float { return if (e == 0) z else 36f - z }; line(0f, q(GOAL), 17f, .13f); line(0f, q(5f), 11f, .09f); line(0f, q(-5.6f), 7.4f, .09f); for (s in intArrayOf(-1, 1)) { line(s * 11f, q(-2.5f), .09f, 7.5f); line(s * 7.4f, q(-7.8f), .09f, 2.2f) }; set(0f, 0f, q(0f)); lathe(0, 2, floatArrayOf(.30f, 0f, .28f, .025f, 0f, .03f), nu = 20, soft = 1) }
            line(0f, 18f, 17f, .09f); for (s in intArrayOf(-1, 1)) line(s * 17f, 18f, .09f, 28f); set(0f, 0f, 18f); sheet(0, 2, 48, 3) { u, v, o -> val a = u * TAU; val c = v * TAU; val q = 6f + .09f * cos(c); o[0] = q * cos(a); o[1] = .02f * sin(c); o[2] = q * sin(a) }
            // The goal at the other end, where nobody has anything to do
            post(0, 2, 46f)
            // Blades that catch the light where the camera comes close
            for (k in 0 until 420) { val near = k < 300; val x = if (near) (luck(k + .1f) - .5f) * 11f else (luck(k + .1f) - .5f) * 13f; val z = if (near) -4f + 8f * luck(k * 1.7f + .3f) else -11.5f + 7f * luck(k * 1.7f + .3f); val h = .07f + .07f * luck(k * 2.3f); if (x * x + z * z < .3f) continue
                set(x, 0f, z, rx = (luck(k * 3.1f) - .5f) * .8f, rz = (luck(k * 4.3f) - .5f) * .9f); lathe(0, if ((z + 17f).toInt() / 5 % 2 == 0) 0 else 1, floatArrayOf(.035f, 0f, .022f, h * .6f, 0f, h), nu = 3, soft = 1) }
            // Beyond the walls a town that has gone to bed, but for those who listen on the radio
            set(0f, -.6f, 18f); lathe(0, 3, floatArrayOf(330f, 0f, 160f, .05f, 0f, .1f), nu = 40, soft = 1); for (k in 0 until 420) { val a = luck(k + .7f) * TAU; val r = 60f + 190f * luck(k * 1.3f).pow(1.2f); val x = (r * cos(a) / 9f).toInt() * 9f + 3f * luck(k * 3f); val z = 18f + r * sin(a); if (abs(x) < 46f && z in -28f..64f) continue; set(x, -.2f, z); val w = .30f + r * .0035f; ball(0, 4 + k % 2, w, w, w, 4, 2) }
        }.fire(), 1, paints(6).paint(0, 0xFF3DAE2E.toInt(), .9f, felt = .25f, bump = .4f).paint(1, 0xFF22882A.toInt(), .9f, felt = .25f, bump = .4f).paint(2, WHITE, .8f, felt = .4f, bump = .12f, glow = .06f).paint(3, 0xFF101A40.toInt(), .9f).paint(4, 0xFFFFC46A.toInt(), .5f, glow = 2.6f).paint(5, 0xFF9FD0FF.toInt(), .5f, glow = 1.6f), grain = 1.6f)

        bowl = Prop(Clay().apply { set(); val n = ROWS * 2 + 5
            sheet(0, 0, 72, n, round = true) { u, v, o -> val j = (v * n + .5f).toInt(); val a = -u * TAU; val d: Float; val y: Float
                when { j == 0 -> { d = 0f; y = 0f }; j == 1 -> { d = 0f; y = 1.5f }; j <= ROWS * 2 + 1 -> { val r = (j - 2) / 2; d = 1.2f + r * STEP + if (j % 2 == 1) STEP - .1f else 0f; y = 1.5f + r * RISE }; j == n - 3 + 0 -> { d = 14f; y = 1.5f + ROWS * RISE }; j == n - 2 -> { d = 14f; y = TOPY }; j == n - 1 -> { d = 16f; y = TOPY }; else -> { d = 16.6f; y = -1f } }
                ring(a, d, o); o[1] = y }
            val o = FloatArray(3); val e = FloatArray(3)
            // Boards that shine
            for (k in 0 until 44) { val a = (k + .5f) / 44 * TAU; ring(a - .02f, -.25f, o); ring(a + .02f, -.25f, e); val turn = atan2(-(e[2] - o[2]), e[0] - o[0]); ring(a - TAU / 88 * .94f, -.25f, o); ring(a + TAU / 88 * .94f, -.25f, e); val half = sqrt((e[0] - o[0]).pow(2) + (e[2] - o[2]).pow(2)) / 2; set((o[0] + e[0]) / 2, .72f, (o[2] + e[2]) / 2, ry = turn); box(0, 1 + k * 3 % 4, half, .66f, .10f, .06f, 1) }
            // Pennants along the top
            for (k in 0 until 84) { val a = k / 84f * TAU; ring(a, 14.2f, o); set(o[0], TOPY, o[2]); lathe(0, 5, floatArrayOf(.07f, 0f, .06f, 2.0f, 0f, 2.05f), nu = 4, soft = 1); set(o[0], TOPY + 1.55f, o[2], ry = luck(k + .2f) * 1.2f - .6f, sx = 1f, sy = 1f, sz = .1f); lathe(0, 1 + k % 4, floatArrayOf(.0f, -.45f, .75f, .3f, .0f, .45f), nu = 6, soft = 1) }
            // Four towers of light
            for (sx in intArrayOf(-1, 1)) for (sz in intArrayOf(-1, 1)) { val x = sx * 33f; val z = MID + sz * 45f; set(); tube(0, 5, floatArrayOf(x, 0f, z, x, 15f, z, x, 30f, z), 8, 10) { t -> .7f - .3f * t }; val turn = atan2(-x, MID - z); set(x, 31f, z, ry = turn, rx = .42f); box(0, 5, 4.6f, 3.0f, .5f, .3f, 2)
                for (i in 0..3) for (j in 0..2) { set(x, 31f, z, ry = turn, rx = .42f); val c = cos(turn); val s = sin(turn); val lx = (i - 1.5f) * 2.15f; val ly = (j - 1f) * 1.8f; val lz = .5f - .4f * (j - 1); set(x + lx * c + lz * s, 31f + ly, z - lx * s + lz * c, ry = turn, rx = .42f); ball(0, 6, .85f, .72f, .30f, 12, 6) } }
        }.fire(), 1, paints(7).paint(0, 0xFF1F2A6A.toInt(), .8f, felt = .3f, bump = .2f).paint(1, 0xFFFF4A5E.toInt(), .3f, glow = .38f).paint(2, 0xFFFFC21C.toInt(), .3f, glow = .30f).paint(3, 0xFF27C7E8.toInt(), .3f, glow = .36f).paint(4, 0xFFF6F1E4.toInt(), .3f, glow = .22f).paint(5, 0xFF39437E.toInt(), .5f, metal = .2f).paint(6, 0xFFFFF7E0.toInt(), .2f, glow = 9f), shades = false, grain = 2.4f)

        val crowd = Array(2) { Clay() }; val o = FloatArray(3); var who = 0
        for (r in 0 until ROWS) { var gone = 0f; var lx = 0f; var lz = 0f; val d = 1.2f + STEP * (r + .5f); for (i in 0..2400) { val a = i / 2400f * TAU; ring(a, d, o); if (i > 0) gone += sqrt((o[0] - lx).pow(2) + (o[2] - lz).pow(2)); lx = o[0]; lz = o[2]; if (gone < 1.95f) continue
            gone -= 1.95f; who++; val c = crowd[who % 2]; val b = min(27, i * 28 / 2401); val l = luck(who + .3f); val s = 1.25f + .35f * l; val y = 1.5f + r * RISE
            val nx = -(o[0] / (WIDE + d)).pow(3) / WIDE; val nz = -((o[2] - MID) / (LONG + d)).pow(3) / LONG; val turn = atan2(nx, nz) + (luck(who * 1.9f) - .5f) * .7f; val x = o[0]; val z = o[2]; val skin = (luck(who * 2.7f) * 5.99f).toInt(); val coat = 6 + (luck(who * 3.3f) * 4.99f).toInt()
            c.set(x, y, z, ry = turn, sx = s); c.lathe(b, coat, floatArrayOf(.38f, 0f, .42f, .4f, .20f, .82f), nu = 6, soft = 1); c.set(x, y + 1.08f * s, z, ry = turn, sx = s); c.ball(b, skin, .50f, .47f, .46f, if (z < -15f) 8 else 6, if (z < -15f) 5 else 4)
            if (l > .72f) for (q in intArrayOf(-1, 1)) { c.set(x, y + .62f * s, z, ry = turn, rz = q * -.45f, sx = s); c.lathe(b, coat, floatArrayOf(.13f, .3f, .11f, .8f, 0f, 1.35f), nu = 4, soft = 1) }
            // Those close enough to be seen have eyes and a mouth to shout with
            if (r < 5 && (z < -15f && abs(x) < 19f || z > 50f && r < 3 && abs(x) < 9f)) { val sn = sin(turn); val cs = cos(turn); fun dot(px: Float, py: Float, pz: Float, w: Float, h: Float, p: Int) { c.set(x + (px * cs + pz * sn) * s, y + py * s, z + (pz * cs - px * sn) * s, ry = turn, sx = s); c.ball(b, p, w, h, .06f, 5, 2) }
                dot(-.17f, 1.20f, .43f, .10f, .12f, 11); dot(.17f, 1.20f, .43f, .10f, .12f, 11); dot(-.16f, 1.19f, .48f, .045f, .06f, 12); dot(.18f, 1.19f, .48f, .045f, .06f, 12); if (l < .6f) dot(0f, .93f, .42f, .16f, .08f + .10f * l, 12) } } }
        val wear = paints(13); intArrayOf(0xFFF07A4A.toInt(), 0xFF46B8D8.toInt(), 0xFFB98AE8.toInt(), 0xFF8CCB4A.toInt(), 0xFFF2B63A.toInt(), 0xFFEE7FA4.toInt(), 0xFFD8323F.toInt(), 0xFFF0B428.toInt(), 0xFFEDE6D6.toInt(), 0xFF2E9C92.toInt(), 0xFF3B3F92.toInt(), 0xFFFFFFFF.toInt(), 0xFF2A1430.toInt()).forEachIndexed { i, k -> wear.paint(i, k, .7f, felt = .3f, bump = .12f); if (i < 11) for (c in 0..2) wear[i * 12 + c] *= .52f }
        fansA = Prop(crowd[0].fire(), 28, wear, shades = false, grain = 1.4f); fansB = Prop(crowd[1].fire(), 28, wear, shades = false, grain = 1.4f)

        // 0 posts with the net's roof and sides, 1 its back: flat until somebody walks into it
        goal = Prop(Clay().apply { post(0, 0, GOAL); val z = GOAL - DEEP
            for (s in intArrayOf(-1, 1)) { set(); tube(0, 0, floatArrayOf(s * POST, BAR, GOAL, s * POST, BAR, GOAL - .9f, s * POST, BAR - .6f, GOAL - 1.5f), 8, 10) { .07f } }
            fun cord(b: Int, n: Int, f: (Float, FloatArray) -> Unit) { set(); sheet(b, 1, 4, n) { u, v, q -> f(v, q); val a = u * TAU; q[0] += .026f * cos(a); q[1] += .026f * sin(a); q[2] += .026f * sin(a + .8f) } }
            fun sag(x: Float, y: Float) = exp(-((x - .8f) / 1.9f).pow(2) - ((y - 1.7f) / 1.5f).pow(2))
            for (k in 0..18) { val x = mix(-POST, POST, k / 18f); cord(1, 16) { v, q -> q[0] = x; q[1] = v * BAR; q[2] = -sag(x, v * BAR) }; cord(0, 4) { v, q -> q[0] = x; q[1] = BAR - .18f * sin(v * 3.14f); q[2] = mix(GOAL, z, v) } }
            for (k in 0..8) { val y = k * BAR / 8.4f + .05f; cord(1, 26) { v, q -> q[0] = mix(-POST, POST, v); q[1] = y; q[2] = -sag(q[0], y) }; for (s in intArrayOf(-1, 1)) cord(0, 4) { v, q -> q[0] = s * (POST + .12f * sin(v * 3.14f)); q[1] = y; q[2] = mix(GOAL, z, v) } }
            for (k in 1..4) { val d = z + DEEP * (1 - k / 5f); cord(0, 12) { v, q -> q[0] = mix(-POST, POST, v); q[1] = BAR - .18f * sin(k / 5f * 3.14f); q[2] = d }; for (s in intArrayOf(-1, 1)) cord(0, 6) { v, q -> q[0] = s * (POST + .12f * sin(k / 5f * 3.14f)); q[1] = v * BAR; q[2] = d } }
        }.fire(), 2, paints(2).paint(0, 0xFFFFFFFF.toInt(), .25f, bump = .02f, glow = .10f).paint(1, 0xFFF2F4FF.toInt(), .8f, felt = .3f, glow = .12f))

        // Sits on the puppet's third loose thing, so that it lags behind him
        wig = Prop(Clay().apply { val f = Puppets.FACES[7]; val oy = -(f.top * .92f + .02f); set(0f, oy, .05f)
            sheet(0, 0, 40, 9) { u, v, q -> val a = u * TAU; val c = cos(a); val s = sin(a); val low = mix(.10f, .86f, ease(-.35f, .75f, s)); val y = low + (f.top + .05f - low) * sin(v * TAU / 4); val k = f.wide((y - .02f).coerceAtMost(f.top)); q[0] = (f.w + .06f) * k * (if (c < 0) -1 else 1) * abs(c).pow(2 / f.n); q[1] = y; q[2] = (f.d + .06f) * k * (if (s < 0) -1 else 1) * abs(s).pow(2 / f.n) }
            for (k in 0..6) { val x = (k - 3) / 3f; val high = 1 - .32f * x * x; tube(0, 0, floatArrayOf(x * .74f, .62f, -.66f, x * .92f, 1.18f, -.60f, x * .92f, .95f + .92f * high, -.10f, x * .84f, 1.02f + 1.06f * high, .52f, x * .70f + .05f, .95f + .72f * high, 1.05f, x * .52f + .09f, .95f + .26f * high, 1.10f, x * .42f + .10f, .92f + .24f * high, .80f), 12, 30) { v -> .27f * (.62f + .75f * sin(v * 2.9f).coerceAtLeast(0f)) * (1 - .35f * v) } }
            for (s in intArrayOf(-1, 1)) { tube(0, 0, floatArrayOf(s * 1.02f, .62f, -.12f, s * 1.13f, .36f, -.02f, s * 1.10f, .14f, .08f), 8, 12) { v -> .13f * (1 - v * .6f) } }
        }.fire(), 1, paints(1).paint(0, GOLD, .20f, bump = .10f))
        // Its mouthpiece starts at 0 and looks away from who blows
        whistle = Prop(Clay().apply { set(0f, .02f, .42f); box(0, 0, .17f, .10f, .44f, .05f, 2); set(0f, -.13f, .92f, rz = TAU / 4); lathe(0, 0, floatArrayOf(0f, -.21f, .30f, -.21f, .345f, -.17f, .345f, .17f, .30f, .21f, 0f, .21f), nu = 32, soft = 2); set(0f, -.13f, .92f, rz = TAU / 4); lathe(0, 2, floatArrayOf(0f, -.225f, .17f, -.225f, .17f, .225f, 0f, .225f), nu = 20, soft = 1)
            set(0f, .115f, .66f); box(0, 1, .11f, .02f, .10f, .015f, 1); set(0f, .02f, .84f); ball(0, 2, .10f, nu = 12, nv = 8); set(0f, -.13f, 1.33f); sheet(0, 0, 18, 6) { u, v, q -> val a = u * TAU; val c = v * TAU; q[0] = .025f * sin(c); q[1] = (.10f + .025f * cos(c)) * sin(a); q[2] = (.10f + .025f * cos(c)) * cos(a) }
        }.fire(), 1, paints(3).paint(0, 0xFFFFB62A.toInt(), .14f, metal = .45f, bump = .01f).paint(1, 0xFF1A1020.toInt(), .8f).paint(2, RED, .25f, bump = .02f))
        comb = Prop(Clay().apply { set(0f, .42f, 0f); box(0, 0, .055f, .50f, .035f, .03f, 2); for (k in 0..8) { set(.13f, .08f + k * .095f, 0f); box(0, 0, .11f, .022f, .025f, .015f, 1) } }.fire(), 1, paints(1).paint(0, 0xFF21C7B8.toInt(), .15f, bump = .01f))
        // For the one leg of this film that has work to do
        leg = Prop(Clay().apply { set(); for (k in 0..4) lathe(0, k % 2, floatArrayOf(.15f, k * .2f, .165f, k * .2f + .1f, .15f, k * .2f + .2f), nu = 16, soft = 2) }.fire(), 1, paints(2).paint(0, WHITE, .8f, felt = .8f, bump = .2f).paint(1, RED, .8f, felt = .8f, bump = .2f))
        return listOf(pitch, bowl, fansA, fansB, goal, wig, whistle, comb, leg)
    }
    private fun Clay.post(b: Int, paint: Int, z: Float) { set(); for (s in intArrayOf(-1, 1)) { set(s * POST, 0f, z); lathe(b, paint, floatArrayOf(0f, 0f, .17f, 0f, .17f, BAR * .5f, .17f, BAR + .1f, 0f, BAR + .17f), nu = 16, soft = 1) }; set(0f, BAR, z, rz = TAU / 4); lathe(b, paint, floatArrayOf(0f, -POST, .17f, -POST, .17f, 0f, .17f, POST, 0f, POST), nu = 16, soft = 1) }

    // ---- acting ----
    override fun act(i: Int, a: Actor, t: Float) { a.tipX = 0f; a.tipZ = 0f; a.gait = 0f; when (i) { STAR -> striker(a, t); KEEP -> keeper(a, t); REF -> referee(a, t); else -> ball(a, t) } }

    /** Steps of somebody whose place comes from the time: [far] is how far so far, [k] how hard. */
    private fun Actor.march(far: Float, k: Float, step: Float = .95f) { pace = far / step * 3.14f / scale; gait = k; val s = sin(pace); floor.jump(floor.to + abs(s) * .11f * k * scale); roll.to += s * .06f * k; lean.to += s * .05f * k }
    private fun runUp(t: Float) = if (t < 12.65f) mix(1.6f, 11.5f, ((t - 10.6f) / 2.05f).coerceAtLeast(0f)) else mix(14f, 44f, (t - 12.65f) / 1.65f)
    private fun charge(t: Float) = when { t < 19.58f -> mix(40f, 10.5f, (t - 18.12f) / 1.46f); t < 20.95f -> mix(13f, 1.5f, (t - 19.9f) / 1.05f); else -> mix(5.6f, 1.75f, ((t - 20.95f) / 1.18f).coerceIn(0f, 1f).let { it * (1.45f - .45f * it) }) }

    private fun striker(a: Actor, t: Float) {
        a.here.jump(if (t in KICK..27.8f) 0f else 1f); a.scale = 1f
        when {
            t < 4.4f -> { a.stand(-2.1f, 0f, .7f, .45f); a.arm(0, 1.1f, 2.15f + .12f * sin(t * 7f), .4f, .3f + .3f * sin(t * 7f)); a.arm(1, .72f, .62f, .25f, 1.9f); a.face(.04f, -.1f, .62f, .9f); a.yaw.to = .5f * sin(t * 1.9f); a.nod.to = -.14f }
            t < 8.5f -> { a.stand(-1.30f, 0f, -.35f, .40f); val say = during(t, 4.6f, 6.3f, .15f); val c = sin(t * 5.2f); a.arm(0, .78f, .62f, .2f, 1.9f); a.arm(1, 1.0f + .14f * c, 2.75f + .10f * cos(t * 5.2f), .95f, -.35f + .2f * c, .2f); a.face(.05f, -.12f, .52f, .95f); a.nod.to = -.16f; a.bow.to = -.08f; a.yaw.to = -.38f + .28f * sin(t * 1.7f + 1f); a.gazeX.to = .3f * sin(t * 2.3f); a.roll.to = .10f * sin(t * 2.1f)
                val wink = during(t, 5.75f, 6.05f, .06f); a.lid[1].to = mix(a.lid[1].to, -.5f, wink); a.browY[0].to += .10f * wink; a.roll.to += .10f * wink; a.squash.to = .04f * say * sin(t * 6f); if (t > 6.5f) { a.watch(-.05f, .5f, .8f, .8f); a.face(-.08f, -.4f, .7f, .7f) } }
            t < 14.3f -> { a.stand(.15f * sin(t * 1.3f) + if (t > 12.65f) -1.4f else .35f, 0f, runUp(t), PI1); a.march(-runUp(t), 1f, 1.1f); val s = sin(a.pace); a.nod.to = -.10f; a.face(.06f, -.15f, .68f, .9f); a.watch(0f, 1.6f, -8f, .5f)
                a.arm(0, .95f, 1.25f + .2f * s, .75f, .5f); a.arm(1, .95f, 1.75f + .12f * sin(t * 12f), .75f, .1f, .3f * sin(t * 12f)); a.bow.to = -.06f }
            t < 16.8f -> { val far = t < 15.12f; val back = ease(14.55f, 14.8f, t) * if (far) 1f else 0f; a.stand(if (far) -.1f else 3.6f, TOPY, TOPZ, PI1 - 2.75f * back); a.face(.05f, -.12f, .55f, 1f); a.nod.to = -.1f; a.arm(0, .74f, .62f, .2f, 1.9f); a.arm(1, 1.0f, 1.5f + .6f * back, .5f, .3f); val wink = during(t, 14.86f, 15.1f, .05f); a.lid[0].to = mix(a.lid[0].to, -.5f, wink); a.roll.to = -.12f * wink
                a.scale = if (far) 1f else 1.7f; if (!far) { val go = ease(16.2f, 16.5f, t); a.arm(1, 1.25f, 2.2f + .2f * sin(t * 11f), .4f, .2f); a.bow.to = .3f * go; a.march(t * 6f, go) } }
            t < 20.95f -> { val z = charge(t); a.stand(if (t < 19.58f) .3f * sin(z * .22f) else -.3f, 0f, z, PI1); a.march(-z, 1.35f, 1.5f); val s = sin(a.pace); a.bow.to = .16f; a.nod.to = -.16f; a.arm(0, .72f, .95f + .65f * s, .45f + .55f * s, .4f); a.arm(1, .72f, .95f - .65f * s, .45f - .55f * s, .4f); a.face(-.10f, -.45f, .85f, .55f); a.watch(0f, 1.4f, -3f, .6f) }
            t < KICK -> { val z = charge(t); a.stand(.10f, 0f, z, PI1 + .55f); val s = ease(20.95f, 21.7f, t); val hit = ease(21.86f, 22.12f, t); a.march(-z, .8f * (1 - s), 1.3f); a.bow.to = mix(-.12f, .14f, hit); a.twist.to = mix(-.35f, .25f, hit); a.nod.to = .05f; a.arm(0, 1.25f, mix(1.7f, 1.0f, hit), mix(.7f, -.2f, hit), .8f); a.arm(1, 1.25f, mix(1.2f, 1.9f, hit), mix(-.4f, .7f, hit), .8f); a.face(-.14f, -.5f, .8f, .9f); a.watch(0f, .6f, 0f, .8f); a.jaw.to = max(a.jaw.to, .35f) }
            t < 34.25f -> { val u = rush(27.86f, 28.6f, t); a.stand(mix(6.2f, -1.25f, u), -.34f, mix(-3.2f, -5.0f, u), mix(-.9f, .16f, u)); val say = during(t, 28f, 29.5f, .15f); val stop = ease(29.9f, 30.15f, t); a.bow.to = mix(-.42f, -.12f, u) - .10f * say; a.nod.to = -.12f; a.arm(0, 1.35f, 2.1f + .12f * sin(t * 13f), .3f, .5f); a.arm(1, 1.35f, 2.1f - .12f * sin(t * 13f), .3f, .5f); a.face(.10f, -.05f, .8f, 1f); a.squash.to = .06f * sin(t * 15f) * say; for (i in 0..1) a.foot[i].to = .5f
                if (stop > 0) { a.watch(1.4f, 2.4f, -4.4f, stop); a.face(.14f, .35f, 1.05f, 0f, stop); a.arm(0, 1.3f, 1.75f, .4f, .8f, 0f, stop); a.arm(1, 1.3f, 1.55f, .4f, .8f, 0f, stop); a.bow.to = 0f; a.jaw.to = max(a.jaw.to, .30f * stop) } }
            else -> { a.stand(-.72f, 0f, -6.8f, .0f); a.watch(-3f, 2.2f, -6f, .55f); a.face(.0f, -.1f, .6f, .5f); a.arm(0, .80f, .62f, .2f, 1.9f); a.arm(1, .80f, .62f, .2f, 1.9f); val cover = during(t, 34.55f, 35.0f, .15f); a.shut(cover); a.arm(0, .98f, 1.95f, .35f, -.5f, 0f, cover); a.arm(1, .98f, 1.95f, .35f, -.5f, 0f, cover); a.roll.to = .05f * sin(t * 2f)
                blown(a, t); val feel = ease(36.35f, 36.55f, t); val see = ease(36.95f, 37.1f, t)
                if (feel > 0) { a.gazeY.to = 1f; a.gazeX.to = 0f; a.yaw.to = 0f; a.nod.to = 0f; a.face(.16f, .5f, 1.1f, 0f); a.arm(0, .98f + .08f * sin(t * 16f), 2.75f, .35f, -.5f, 0f, feel); a.arm(1, .98f - .08f * sin(t * 16f), 2.75f, .35f, -.5f, 0f, feel); a.watch(.85f, .9f, -4.2f, see); a.jaw.to = max(a.jaw.to, .75f * see); a.shiver(t, see * .7f) } }
        }
        a.speak(jaws[STAR], heat[STAR])
    }
    /** What the great blast does to whoever stands near. */
    private fun blown(a: Actor, t: Float, k: Float = 1f) { val b = during(t, BLAST + .03f, 36.25f, .12f) * k; if (b > 0) { a.lean.to = -.34f * b + .03f * sin(t * 60f) * b; a.roll.to = -.22f * b + .05f * sin(t * 53f) * b; a.shut(b); a.arm(0, .9f, 1.6f + .2f * sin(t * 41f), .5f, 1.2f, 0f, b); a.arm(1, 1.35f, 1.7f + .2f * sin(t * 47f), .3f, 1.2f, 0f, b); a.jaw.to = max(a.jaw.to, (.45f + .2f * sin(t * 57f)) * b) } }

    private fun keeper(a: Actor, t: Float) {
        a.droop.to = 0f; a.here.jump(1f)
        fun up(i: Int, k: Float = 1f) = a.arm(i, .75f, 1.75f, .7f, .1f, .1f, k)
        when {
            t < 8.5f -> { val s = sin(t * 4.2f); a.stand(1.4f * s, .25f * abs(sin(t * 8.4f)), -9.3f, 0f); a.lean.to = -.08f * cos(t * 4.2f); up(0); up(1); a.face(.12f, .45f, 1.08f, 0f); a.shiver(t, .6f) }
            t < 10.6f -> { val say = during(t, 8.7f, 10.4f, .15f); a.stand(0f, 0f, -9.0f, 0f); a.shiver(t, 1f); a.face(.15f, .5f, 1.1f, 0f); val l = during(t, 8.5f, 9.05f, .1f); val r = during(t, 9.2f, 9.75f, .1f); val me = ease(9.85f, 10.05f, t); a.arm(0, mix(.8f, 1.5f, l), mix(1.4f, 1.5f, l), .55f, mix(.4f, 1.4f, l)); a.arm(1, mix(.8f, 1.5f, r), mix(1.4f, 1.5f, r), .55f, mix(.4f, 1.4f, r)); a.yaw.to = -.45f * l + .45f * r; a.gazeX.to = -1f * l + 1f * r; a.lean.to = .10f * l - .10f * r
                if (me > 0) { a.arm(0, .62f, .95f + .06f * sin(t * 30f), .9f, .3f, .3f, me); a.arm(1, .62f, .95f - .06f * sin(t * 30f), .9f, .3f, .3f, me); a.squash.to = -.10f * me; a.droop.to = .9f * me; a.watch(0f, 1.8f, 2f, me) }; a.nod.to -= .05f * say }
            t < 16.8f -> { a.stand(0f, 0f, -9.0f, 0f); a.shiver(t, .8f); up(0); up(1) }
            t < 24.6f -> { a.stand(.1f, .12f * abs(sin(t * 15f)), -9.0f, 0f); a.face(.17f, .5f, 1.1f, 0f); val point = ease(16.86f, 17.0f, t) * (1 - ease(17.95f, 18.05f, t)); a.shiver(t, 1f); a.arm(0, .80f, .95f + .1f * sin(t * 20f), .85f, .5f, .1f); a.arm(1, 1.38f, 1.90f + .10f * sin(t * 26f), 1.0f, .55f, .7f, point); a.bow.to = -.10f; a.watch(0f, 1.9f, 6f, .8f); a.big.to = 1.12f; a.nod.to -= .06f }
            t < SMACK -> { a.stand(0f, 0f, -8.4f, 0f); a.shut(1f); a.face(.10f, .55f, a.lid[0].to, 0f); a.shiver(t, 1.6f); a.squash.to = -.10f; a.droop.to = .8f; a.nod.to = .10f; a.yaw.to = .35f; a.arm(0, .60f, 1.95f, 1.05f, .0f, -.2f); a.arm(1, .60f, 1.95f, 1.05f, .0f, -.2f) }
            t < 27.46f -> { val open = ease(25.42f, 25.5f, t); val joy = ease(25.6f, 25.75f, t); val u = ease(26.0f, 27.45f, t); val dance = joy * (1 - ease(27.35f, 27.5f, t)); a.stand(.5f * sin(t * 4.6f) * u * dance + .85f * u, .30f * abs(sin((t - 25.7f) * 7.6f)) * dance, mix(-8.4f, GOAL - 1.75f, u), .06f * sin(t * 9f)); a.squash.to = -.32f * jolt(t, SMACK, .25f); a.lean.to = .14f * sin((t - 25.7f) * 7.6f) * dance
                a.shut(1 - open); a.face(.13f, .2f, 1.1f, 0f); a.face(.14f, .1f, 1.05f, 1f, joy); a.watch(-.6f, 2.2f, -7f, open * (1 - joy)); hug(a, 1 - joy); if (joy > 0) { serve(a, joy); a.arm(1, 1.05f, 2.0f + .35f * sin((t - 25.7f) * 15.2f), .5f, .2f, 0f, joy) }; val oh = ease(27.46f, 27.54f, t); a.face(.05f, .2f, 1.1f, 0f, oh); a.jaw.to = max(a.jaw.to, .12f * oh) }
            t < 31.68f -> { a.stand(mix(.85f, 1.75f, ease(28.0f, 28.4f, t)), 0f, GOAL - 1.75f, -.06f); serve(a, 1f); a.arm(1, .9f, .6f, .4f, 2.6f); a.face(.13f, .5f, 1.1f, 0f); a.watch(1.2f, 0f, GOAL + .4f, during(t, 28.4f, 29.1f)); a.droop.to = 1f; a.shiver(t, .5f); if (t < 28f) { a.yaw.to = -.2f; a.gazeY.to = -1f; a.gazeX.to = -.3f } }
            t < 34.25f -> { a.stand(.55f, 0f, GOAL - .8f, -.05f); serve(a, 1f); val no = during(t, 31.85f, 32.75f, .1f); val shaken = during(t, 33.1f, 34.1f, .08f); a.face(.17f, .55f, 1.12f, 0f); a.big.to = 1.1f; a.watch(1.5f, 2f, -2f, 1 - ease(31.75f, 31.85f, t)); a.watch(0f, 1.6f, -2f, no); a.arm(1, 1.22f, 1.62f, .55f, -.1f, 0f); a.shiver(t, 1.2f * no); a.droop.to = .3f
                if (t > 32.9f) { a.watch(-.8f, 1.7f, GOAL + .6f, .9f); a.face(.12f, .3f, .95f, 0f); a.droop.to = 1f; a.floor.x += .07f * abs(sin(t * 13f)) * shaken; a.lean.to = .10f * sin(t * 13f) * shaken; a.arm(1, .85f, .5f, .4f, 2.7f) } }
            else -> { a.stand(2.72f + .3f * ease(36.4f, 36.8f, t), 0f, -6.4f, -.20f); a.face(.14f, .5f, 1.05f, 0f); a.watch(-3f, 2.2f, -5.8f, .7f); a.shiver(t, .6f); val ears = ease(34.4f, 34.6f, t); a.arm(0, 1.12f, 1.85f, .30f, -.75f, 0f, ears); a.arm(1, 1.12f, 1.85f, .30f, -.75f, 0f, ears); a.shut(during(t, 34.6f, 35.0f, .1f)); a.bow.to = .08f
                blown(a, t); val see = ease(36.95f, 37.1f, t); if (see > 0) { a.watch(.85f, .8f, -4.2f, see); a.face(.14f, .1f, 1.1f, .8f, see); a.arm(0, .45f, 1.35f, .95f, -.4f, 0f, see); a.arm(1, .35f, 1.35f, .95f, -.6f, 0f, see); a.squash.to = .05f * sin(t * 22f) * see } }
        }
        a.speak(jaws[KEEP], heat[KEEP])
    }
    /** The ball between both gloves, or up on the left one like something to eat. */
    private fun hug(a: Actor, k: Float) { a.arm(0, .66f, 1.55f, 1.15f, -.1f, 0f, k); a.arm(1, .66f, 1.55f, 1.15f, -.1f, 0f, k) }
    private fun serve(a: Actor, k: Float) = a.arm(0, 1.42f, 1.28f, .62f, 1.2f, .3f, k)

    private fun referee(a: Actor, t: Float) {
        a.here.jump(1f); a.scale = 1.12f; a.puff.to = 0f
        when {
            t < 10.6f -> { a.stand(if (t < 4.4f) 2.5f else 5.5f, 0f, -1.3f, -.16f); val say = during(t, 2.5f, 4.2f, .15f); val rub = sin(t * 15f); a.face(.05f, -.10f, .82f, .6f); a.arm(1, .52f, 1.36f, 1.08f, .1f, .15f); a.arm(0, .02f + .10f * rub, 1.55f + .10f * rub, 1.18f, -1.2f); a.watch(1.75f, 1.8f, .2f, .7f * (1 - ease(2.9f, 3.1f, t))); a.roll.to = .10f * sin(t * 2.6f)
                val show = ease(2.42f, 2.62f, t); if (show > 0) { a.arm(1, 1.30f, 1.62f + .08f * sin(t * 9f), .60f, .25f, .1f, show); a.arm(0, .80f, 1.40f + .12f * sin(t * 9f), .85f, .4f, 0f, show); a.watch(1.4f, 2.1f, 6f, show); a.face(.10f, -.25f, .95f, .4f, show) }; a.squash.to = .03f * sin(t * 9f) * say; if (t < 2.35f) a.arm(1, .92f, 2.2f, .5f, .15f) }
            t < 14.3f -> { val look = 1 - ease(12.95f, 13.1f, t); a.stand(if (t < 12.65f) -14f else 1.15f, 0f, -.5f, PI1 + .12f); a.face(.06f, .1f, .9f, 0f); a.watch(0f, 1.9f, 20f, look * .5f); val tap = sin(t * 16f); a.arm(1, 1.15f, .80f, .60f, .9f, .2f); a.arm(0, 1.15f, 1.75f + .1f * sin(t * 7f), .55f, .7f); a.watch(.2f, 1.9f, -6f, 1 - look); a.face(.10f, -.3f, .85f, 0f, 1 - look); a.roll.to = .14f * sin(t * 4.2f) * (1 - look); a.foot[0].to = -.25f * max(0f, tap) }
            t < 22.2f -> { a.stand(if (t in 19.58f..20.95f) 2.4f else -14f, 0f, -1.2f, -.05f); val say = during(t, 19.75f, 20.85f, .1f); a.face(.16f, .45f, 1.1f, 0f); a.arm(0, .95f, 1.75f, 1.15f, .15f, -.15f); a.arm(1, .60f + .22f * sin(t * 17f), 1.45f + .28f * cos(t * 17f), 1.0f, .1f); a.watch(-.8f, 2f, 5f, .8f); a.squash.to = .07f * sin(t * 14f) * say; a.floor.x += .12f * abs(sin(t * 11f)) * say; val gust = ease(20.45f, 20.7f, t); a.lean.to = .22f * gust; a.twist.to = .5f * gust }
            t < 31.68f -> { val say = during(t, 29.9f, 31.5f, .1f); val u = rush(29.72f, 29.95f, t); a.stand(mix(4.5f, 1.25f, u), .34f * abs(sin((t - 29.9f) * 8.2f)) * (1 - ease(30.9f, 31.1f, t)) * u, -4.6f, -.14f); a.face(-.12f, -.6f, .85f, 0f); a.bow.to = .12f; val cut = sin((t - 29.9f) * 16.4f); a.arm(0, .55f + .5f * cut, 1.35f, 1.0f, 1.0f); a.arm(1, .55f + .5f * cut, 1.45f, 1.0f, 1.0f); a.watch(0f, 2f, 3f, .8f); a.yaw.to = .25f * cut * (1 - ease(30.8f, 31f, t)); a.puff.to = .3f * say
                val again = ease(30.85f, 31.02f, t); if (again > 0) { a.arm(1, 1.15f, 1.75f + .08f * sin(t * 24f), 1.2f, .1f, .9f, again); a.arm(0, .72f, .72f, .35f, 1.8f, 0f, again); a.face(-.05f, -.5f, .95f, .1f, again) } }
            else -> { a.stand(-3.40f + .2f * ease(36.4f, 36.8f, t), 0f, -6.0f, .98f); val suck = ease(34.3f, 34.98f, t); val out = ease(PEEP, PEEP + .12f, t); val suck2 = ease(35.35f, 35.72f, t) * (1 - ease(BLAST, BLAST + .5f, t)); val big = max(suck * (1 - out), suck2 * 1.35f); a.scale = 1.12f * (1 + .16f * big); a.puff.to = 1.1f * big; a.squash.to = .10f * big; a.bow.to = -.24f * big; a.nod.to = -.12f * big; a.face(.10f, -.1f, .9f, .2f)
                a.arm(1, .22f, 1.62f, 1.25f, -.3f, .2f); a.arm(0, .30f, 1.55f, 1.2f, -.4f, .2f); val puzzled = during(t, 35.18f, 35.42f, .06f); a.face(.17f, .3f, 1.1f, 0f, puzzled); a.gazeY.to = -1f * puzzled
                val b = during(t, BLAST, 36.25f, .05f); if (b > 0) { a.shut(b); a.bow.to = .22f * b; a.nod.to = .02f; a.lean.to = .14f * b + .03f * sin(t * 70f); a.puff.to = .8f * b; a.squash.to = .05f * sin(t * 66f) * b }
                val proud = ease(36.45f, 36.7f, t); if (proud > 0) { a.turned = mix(.98f, .30f, proud); a.face(.12f, .1f, .62f, 1f, proud); a.arm(1, .30f, .78f, 1.0f, -.6f, .1f, proud); a.arm(0, .25f, .60f, 1.02f, -.9f, .1f, proud); a.watch(0f, 1.9f, 1f, proud * .7f); a.roll.to = .16f * proud; a.squash.to = .03f * sin(t * 8f) } }
        }
        a.speak(jaws[REF], heat[REF])
    }

    /** Puts the middle of the ball somewhere, tipped back and forth and sideways about itself. */
    private fun fly(a: Actor, cx: Float, cy: Float, cz: Float, turn: Float, tx: Float = 0f, tz: Float = 0f) { a.tipX = tx; a.tipZ = tz; val s = a.scale; val m = (HIGH / ROUND - 1.5f) * s; val x = -sin(tz) * m; val y = cos(tz) * cos(tx) * m; val z = cos(tz) * sin(tx) * m; val c = cos(turn); val n = sin(turn); a.stand(cx - (x * c + z * n), cy - 1.5f * s - y, cz - (z * c - x * n), turn) }
    private fun height(t: Float): Float { val u = (t - KICK) / (SMACK - KICK); return .5f + 4 * 34f * u * (1 - u) + 1.5f * u }
    private fun along(t: Float) = mix(0f, -7.4f, (t - KICK) / (SMACK - KICK))

    private fun ball(a: Actor, t: Float) {
        a.here.jump(1f); a.on = null; a.flat = 1f; a.scale = ROUND; val j = jaws[BALL]
        when {
            t < 4.4f -> { a.sit(0f, 0f, .10f, .16f * abs(sin(t * 5f))); a.face(.05f, 0f, .85f, .9f); a.yaw.to = .5f * sin(t * 2.2f); a.gazeX.to = .8f * sin(t * 2.2f); a.squash.to = -.08f * cos(t * 10f) }
            t < 8.5f -> { val press = .5f + .5f * sin(t * 6f); a.sit(.12f, .72f, .05f); a.squash.to = -.10f - .10f * press; val say = during(t, 6.7f, 8.3f, .1f); a.face(.12f, .55f, 1.05f, 0f); a.nod.to = -.10f; a.gazeY.to = .9f; a.shiver(t, .6f); a.gazeX.to = -.25f
                if (say > 0) { a.gazeY.to = mix(.9f, 0f, max(during(t, 6.95f, 7.5f, .1f), ease(7.95f, 8.1f, t))); a.roll.to = .16f * sin(t * 8f) * say; a.big.to = 1.12f } }
            t < 12.65f -> { a.sit(0f, 0f, PI1 + .9f); a.face(.10f, .3f, 1f, .1f); a.watch(0f, 1.6f, 8f, .5f); a.gazeX.to = -.8f }
            t < 16.8f -> { val h = abs(sin((t - 15.12f) * 7.2f)); a.sit(-.62f, -.1f, PI1 - .08f + .35f * sin(t * 3.6f), .62f * h); a.squash.to = .16f * (h - .55f); a.face(.13f, .15f, .95f, 1f); a.roll.to = .16f * sin(t * 7.2f) }
            t < 20.95f -> { a.sit(0f, 0f, PI1); a.face(.16f, .5f, 1.1f, 0f); a.shiver(t, 1f) }
            t < KICK -> { val peek = 1 - ease(21.35f, 21.5f, t); a.sit(0f, 0f, -1.15f); a.shiver(t, 1.5f); a.face(.12f, .6f, 1.1f, 0f); a.watch(-.8f, 1.5f, 2.4f, peek * .9f); a.shut(1 - peek); a.squash.to = -.12f; a.jaw.to = max(j, .18f + .08f * sin(t * 38f)); if (t > 22.09f) { a.flat = .6f; a.squash.to = .1f } }
            t < APEX -> { val w = t - KICK; fly(a, .25f * sin(w * 5f), height(t), along(t), .30f * sin(w * 4.1f), -1.02f, .5f * sin(w * 6.1f)); a.flat = 1 - .45f * jolt(t, KICK, .22f); a.squash.to = .16f * jolt(t, KICK, .8f); a.face(.17f, .55f, 1.12f, 0f); a.big.to = 1.18f; a.gazeY.to = .1f; a.shiver(t, 1f) }
            t < 24.6f -> { val w = ease(23.5f, 23.85f, t); val fall = ease(24.1f, 24.6f, t); fly(a, 0f, height(t), along(t), .22f * sin(t * 3f), -.26f + .24f * fall, .20f * sin(t * 4.2f)); a.face(.13f, mix(.4f, 0f, w), 1.05f, w); a.big.to = 1.08f; a.gazeX.to = .7f * sin(t * 5f) * (1 - w); a.squash.to = .05f * sin(t * 12f) * w; a.roll.to = .10f * sin(t * 9f) * w }
            t < SMACK -> { fly(a, 0f, mix(12f, 2.02f, drop(24.6f, SMACK, t)), -7.42f, 0f, -.5f + 8f * (SMACK - t)); a.squash.to = .18f; a.face(.1f, 0f, 1f, 1f) }
            t < 34.25f -> { a.on = cradle; a.onBone = 0; a.stand(0f, -HIGH, 0f, 0f); a.squash.to = -.35f * jolt(t, SMACK, .3f); a.face(.10f, 0f, .95f, .8f)
                if (t < 25.7f) { a.yaw.to = .35f * sin(t * 9f); a.roll.to = .3f * sin(t * 6f); a.gazeX.to = sin(t * 9f); a.gazeY.to = cos(t * 9f) }
                else if (t < 27.46f) { a.roll.to = .12f * sin(t * 7.6f); val oh = ease(27.35f, 27.45f, t); a.gazeY.to = -.9f * oh; a.face(.15f, .2f, 1.1f, .2f, oh) }
                else if (t < 31.68f) { a.gazeX.to = -.6f + .9f * ease(29.8f, 29.9f, t); a.face(.12f, .3f, 1.05f, 0f) }
                else { val hit = ease(32.75f, 32.95f, t); val yes = during(t, 33.0f, 34.2f, .08f); a.watch(.9f, .9f, .3f, .7f * (1 - hit)); a.face(.15f, 0f, 1.1f, 1f, hit); a.floor.x += .34f * abs(sin((t - 33.0f) * 9.5f)) * yes; a.squash.to = .14f * sin((t - 33f) * 19f) * yes; a.roll.to = .22f * sin(t * 9.5f) * yes; a.turned = .12f * yes } }
            else -> { val h = abs(sin((t - 34.25f) * 8f)) * (1 - ease(34.7f, 35f, t)); a.sit(.85f, -4.2f, -.08f, .4f * h); a.squash.to = .12f * (h - .5f) * (1 - ease(34.7f, 35f, t)); a.face(.12f, .1f, 1.05f, .8f); a.watch(-3f, 2.2f, -5.8f, .6f); a.shut(during(t, 34.8f, 34.98f, .06f))
                val b = during(t, BLAST + .03f, 36.2f, .1f); a.lean.to = -.20f * b; a.roll.to = -.25f * b; a.shut(b); a.squash.to -= .42f * jolt(t, LAND, .28f); a.gazeY.to = 1f * during(t, 36.35f, 36.8f, .06f)
                val vain = ease(36.95f, 37.12f, t); if (vain > 0) { a.watch(.3f, 1.2f, 3f, vain); a.face(.10f, -.12f, .55f, 1f, vain); a.nod.to = -.14f * vain; a.yaw.to = .28f * sin((t - 36.9f) * 5.2f) * vain; a.roll.to = .16f * sin((t - 36.9f) * 5.2f) * vain; val wink = during(t, 37.4f, 37.65f, .05f); a.lid[1].to = mix(a.lid[1].to, -.55f, wink) } }
        }
        a.speak(j, heat[BALL])
    }
    /** On the ground, or hopping [up] over it. */
    private fun Actor.sit(px: Float, pz: Float, turn: Float, up: Float = 0f) = stand(px, R - HIGH + up, pz, turn)

    // ---- the picture ----
    private val cradle = Bones(1)

    override fun picture(f: Frame, t: Float) { val n = shot(t)
        star.pose(); keep.pose(); ref.pose(); val k = keep.bones; val g = B.HAND; val one = ease(25.6f, 25.8f, t)
        cradle.reset(0); cradle.move(0, mix((k.x(g, 0f, .3f, .3f) + k.x(g + 1, 0f, .3f, .3f)) / 2, k.x(g, 0f, .35f, .15f), one), mix((k.y(g, 0f, .3f, .3f) + k.y(g + 1, 0f, .3f, .3f)) / 2, k.y(g, 0f, .35f, .15f) + .60f, one), mix((k.z(g, 0f, .3f, .3f) + k.z(g + 1, 0f, .3f, .3f)) / 2, k.z(g, 0f, .35f, .15f), one)); cradle.turnZ(0, -keep.lean.x)
        boot(t); ball.pose()
        f.sky(0, 0xFF0C1238.toInt(), .55f, .9f); f.sky(1, 0xFF4660D0.toInt(), .50f, .45f); f.sky(2, 0xFF16224A.toInt(), .30f, .10f); f.sky(5, 0xFF4A5CC0.toInt(), .28f, .6f); f.sky(6, 0xFF7A4AB0.toInt(), .25f, .5f); f.sun(.3f, .5f, -1f, .02f, WHITE, 0f, 0f)
        f.fog(0xFF33489E.toInt(), .20f, 14f, .009f); if (n == 14) f.fog(0xFF33489E.toInt(), .09f, 14f, .009f); f.vivid = 1.16f; f.glow = .06f
        camera(f, t, n); lights(f, t, n); props(t); air(f, t, n)
        if (t < .25f) f.fade = 1 - ease(0f, .25f, t); if (t > 37.86f) f.fade = ease(37.86f, 37.98f, t)
        val w = t - KICK; if (w in 0f..0.22f) { f.flash = .55f * (1 - w / .22f); f.blast = .08f * (1 - w / .22f) }
        if (t in BLAST..36.4f) f.blast = .016f * (1 - ease(36.1f, 36.4f, t))
    }

    /** The shoe with work to do: on the ball's head, then into the ball. */
    private fun boot(t: Float) { val rest = t in 4.4f..8.5f; val kick = t >= 20.95f && t < KICK; leg.seen = rest || kick; if (!leg.seen) return
        val b = star.bones; val x: Float; val y: Float; val z: Float; val q = B.FOOT + 1; b.reset(q)
        if (rest) { x = .02f; y = 1.06f - .05f * sin(t * 6f); z = .74f; b.move(q, x, y, z); b.turnY(q, 1.15f); b.turnX(q, .10f + .05f * sin(t * 6f)); b.size(q, 1.12f) }
        else { val back = ease(21.0f, 21.7f, t); val hit = drop(21.84f, 22.15f, t); val sz = charge(t); x = mix(-.35f, -1.12f, back) * (1 - .7f * hit); y = mix(.2f, 1.75f, back) + (.50f - 1.75f) * hit - .32f * sin(hit * 3.14f); z = mix(sz - .2f, sz + 1.55f, back) + (.72f - sz - 1.55f) * hit; b.move(q, x, y, z); b.turnY(q, PI1); b.turnX(q, mix(0f, mix(1.25f, -.35f, hit), back)); b.size(q, 1.35f) }
        val l = leg.bones; l.reset(0); val o = B.BODY; l.reach(0, b.x(o, .28f, .42f, .15f), b.y(o, .28f, .42f, .15f), b.z(o, .28f, .42f, .15f), b.x(q, 0f, .10f, -.02f), b.y(q, 0f, .10f, -.02f), b.z(q, 0f, .10f, -.02f)) }

    private fun camera(f: Frame, t: Float, n: Int) { when (n) {
        0 -> { val u = ease(-.3f, 2.2f, t); f.look(-14f, 23f, 47f, -2f, 0f, 4f, .46f); f.to(u, -.2f, 2.3f, 7.6f, .1f, 1.75f, -2.0f, .36f); f.hand(t, .003f) }
        1 -> { val u = ease(2.35f, 4.4f, t); f.look(1.4f, 1.9f, 4.4f, 2.55f, 2.35f, -1.3f, .33f); f.to(u, 1.5f, 2.0f, 3.9f, 2.65f, 2.42f, -1.3f, .325f); f.hand(t, .006f); f.blur = .013f }
        2 -> { val u = ease(4.4f, 6.5f, t); f.look(.95f, .80f, 6.3f, -.55f, 1.95f, 0f, .345f); f.to(u, .50f, .90f, 5.7f, -.62f, 2.02f, 0f, .335f); f.hand(t, .006f); f.blur = .012f }
        3 -> { val u = ease(6.5f, 8.4f, t); f.look(.95f, .42f, 3.7f, -.02f, .92f, .7f, .34f); f.to(u, .70f, .45f, 3.2f, .02f, .82f, .7f, .33f); f.hand(t, .008f); f.blur = .016f }
        4 -> { val u = ease(8.5f, 9.7f, t); f.look(0f, 1.4f, -.6f, 0f, 2.55f, -9f, .40f); f.to(u, .1f, 1.55f, -4.6f, 0f, 1.75f, -9f, .33f); f.hand(t, .008f) }
        5 -> { val u = (t - 10.6f) / 2.05f; f.look(-1.1f, 1.5f, -4.4f, .15f, 1.45f, 3f, .30f); f.to(u, -.9f, 1.45f, -3.4f, .25f, 1.95f, 10f, .23f); f.hand(t, .006f); f.blur = .010f; f.focus = runUp(t) + 2.5f }
        6 -> { val u = ease(12.65f, 14.3f, t); f.look(.1f, 2.0f, -5.6f, .35f, 2.25f, -.5f, .33f); f.to(u, 0f, 2.05f, -5.2f, .35f, 2.3f, -.5f, .33f); f.hand(t, .006f) }
        7 -> { val u = ease(14.3f, 15.2f, t); f.look(1.6f, TOPY + 3.2f, TOPZ + 6.2f, .5f, TOPY - .2f, TOPZ - 6f, .42f); f.to(u, 1.35f, TOPY + 2.7f, TOPZ + 4.8f, .35f, TOPY + .8f, TOPZ - 4f, .50f); f.hand(t, .004f) }
        8 -> { val u = ease(15.12f, 16.8f, t); f.look(-.35f, .80f, -3.6f, -.12f, 1.12f, 0f, .36f); f.to(u, -.35f, .75f, -3.4f, -.14f, 1.02f, 0f, .36f); f.hand(t, .005f) }
        9 -> { val u = ease(16.8f, 17.2f, t); f.look(-.3f, 1.5f, -3.6f, .15f, 1.80f, -9f, .34f); f.to(u, -.1f, 1.55f, -4.6f, .22f, 1.80f, -9f, .33f); f.hand(t, .014f); f.blur = .010f }
        10 -> { val u = ((t - 18.12f) / 1.46f); f.look(.5f, .9f, 2f, 0f, 2.3f, 30f, .085f); f.to(u, .4f, .9f, 2f, 0f, 2.35f, 11f, .215f); f.focus = charge(t) - 2f; f.hand(t, .006f); f.shake(t, .004f + .006f * u); f.blur = .010f }
        11 -> { f.look(1.5f, 1.8f, 4.0f, 1.95f, 2.25f, -1.2f, .34f); f.hand(t, .014f); f.shake(t, .010f * during(t, 20.3f, 20.8f, .15f)); f.blur = .010f }
        12 -> { val u = ease(20.95f, 22.1f, t); f.look(-6.2f, .70f, .9f, 0f, 1.62f, 2.7f, .42f); f.to(u, -5.0f, .55f, .3f, 0f, 1.42f, 1.55f, .43f); f.hand(t, .004f); f.edge = 1.5f; f.blur = .007f }
        13 -> { val y = height(t); val z = along(t); val far = 3.1f + .9f * ease(22.5f, APEX, t); f.look(.7f, y + far * .84f, z + far * .56f, .05f, y + .05f, z - .1f, .36f); f.hand(t, .02f); f.shake(t, .010f); f.tilt += .22f * sin((t - KICK) * 2.6f); f.near = .4f }
        14 -> { val y = height(t); val z = along(t); val u = ease(APEX, 24.5f, t); val fall = ease(24.1f, 24.6f, t); f.look(-.7f + 1.2f * u, y - .25f + .5f * fall, z + 3.7f, 0f, y + .22f - .3f * fall, z, .36f); f.hand(t, .008f); f.tilt = .10f - .2f * u; f.sun(.06f, .16f, -1f, .25f, 0xFFFFF0C8.toInt(), 1.15f, .55f) }
        15 -> { val u = ease(25.1f, 25.7f, t); f.look(.4f, 1.3f, -2.1f, 0f, 2.55f, -8.4f, .38f); f.to(u, -.25f, 1.75f, -3.3f, -.62f, 1.95f, -8.4f, .345f); f.to(ease(26.0f, 27.4f, t), .3f, 2.0f, -3.2f, .25f, 1.60f, GOAL - 1.2f, .33f); f.hand(t, .006f); f.shake(t, .022f * jolt(t, SMACK, .3f)); if (t < 27.2f) f.blur = .006f }
        16 -> { val u = ease(27.85f, 28.6f, t); f.look(.2f, 2.5f, -.8f, .1f, 2.15f, -10f, .47f); f.to(u, .35f, 1.5f, 1.0f, -.15f, 2.15f, -6f, .36f); f.hand(t, .006f); f.shake(t, .012f * jolt(t, 27.8f, .8f)) }
        17 -> { val u = ease(29.72f, 31.6f, t); f.look(.0f, 1.7f, .9f, .35f, 2.05f, -4.8f, .37f); f.to(u, .15f, 1.8f, .3f, .45f, 2.15f, -4.8f, .36f); f.hand(t, .008f); f.shake(t, .006f * heat[REF]); f.blur = .006f }
        18 -> { val u = ease(32.8f, 33.1f, t); f.look(-.05f, 1.75f, -5.9f, .22f, 1.75f, GOAL - .8f, .32f); f.to(u, -.35f, 1.7f, -6.3f, -.08f, 1.75f, GOAL - .8f, .31f); f.hand(t, .008f); f.blur = .009f }
        else -> { val u = ease(36.6f, 37.7f, t); f.look(-.1f, 1.9f, 2.6f, -.34f, 2.35f, -6.2f, .395f); f.to(u, .1f, 1.35f, 1.8f, -.16f, 1.95f, -6f, .40f); f.hand(t, .005f); f.shake(t, .020f * during(t, BLAST, 36.15f, .12f) + .012f * jolt(t, LAND, .2f)) }
    } }

    private fun lights(f: Frame, t: Float, n: Int) {
        // From the subject to the camera, and what is right in the picture
        val dx = if (n == 12) -1f else 0f; val dz = if (n == 12) 0f else if (turned(n)) -1f else 1f; val rx = dz; val rz = -dx
        var x = f.at[0]; var y = 1f; var z = f.at[2]; var reach = 5.2f; var high = 9f; var side = 5f; var cone = 3.2f; var away = 10f
        when (n) { 0 -> { x = 0f; z = -1.5f; reach = 9f; cone = 9f; away = 50f; high = 45f }; 1 -> { x = 2.3f; z = -1f; reach = 4f }; 2, 3 -> { x = -.5f; z = .2f; reach = 3.2f; high = 7f }; 5 -> { x = 0f; z = runUp(t) - 1f; reach = 5f; high = 6f }; 6 -> { x = .7f; z = .5f }; 7 -> { y = TOPY; z = TOPZ; reach = 6f; high = 16f; away = 24f; cone = 16f }; 8 -> { x = 0f; z = .6f; reach = 3f }; 10 -> { x = 0f; z = charge(t); reach = 4.5f; high = 5f }; 12 -> { x = 0f; z = 1.6f; reach = 4f; high = 6f }
            // Up there the lamps are beside the ball, and its shadow falls on nothing
            13 -> { x = 0f; y = height(t); z = along(t); reach = 2.5f; high = 4f; side = 12f; cone = 9f }; 14 -> { x = 0f; y = height(t); z = along(t); reach = 2.5f; high = 3f; side = 8f; cone = 9f }; 16, 17 -> { x = .2f; z = -6.8f; reach = 7f }; 19 -> { x = -.2f; z = -6.5f; reach = 6f } }
        f.key(x + dx * away + rx * side, y + high, z + dz * away + rz * side, x, y, z, reach, 0xFFFFF1DC.toInt(), 1.75f, cone); if (n == 13 || n == 14) f.lamps.v[7] = 0f
        f.rim(4, -.8f * rx - .6f * dx, .28f, -.6f * dz - .8f * rz, 0xFF66CCFF.toInt(), 2.4f, 2f); f.rim(6, .8f * rx - .6f * dx, .30f, -.6f * dz + .8f * rz, 0xFFFFA86A.toInt(), 2.0f, 2f)
        f.soft(0xFF5E7CF0.toInt(), .24f, 0xFF3C9A48.toInt(), .20f, -.5f * rx + .7f * dx, .35f, .7f * dz - .5f * rz, 0xFFA8BAFF.toInt(), .24f)
        if (n == 8) f.lamp(0, 3.2f, TOPY + 3.2f, TOPZ - 4.5f, 5f, 0xFFFFE2B0.toInt(), 2.4f)
        // The shining boards throw some light on the grass
        if (n != 12 && !turned(n)) { f.lamp(0, -6f, 1.6f, -16f, 4f, 0xFFFF5A70.toInt(), .5f); f.lamp(1, 7f, 1.6f, -16f, 4f, 0xFF3AD0F0.toInt(), .5f) }
        for (i in 0..2) { val a = cast[i]; if (a.here.x > .5f) f.ball(a.bones.x(B.BODY, 0f, .5f, 0f), a.bones.y(B.BODY, 0f, .5f, 0f), a.bones.z(B.BODY, 0f, .5f, 0f), .78f * a.scale) }
        val b = ball.bones; f.ball(b.x(B.HEAD, 0f, .34f, 0f), b.y(B.HEAD, 0f, .34f, 0f), b.z(B.HEAD, 0f, .34f, 0f), .42f)
    }

    /** How the thousands feel: 0 holding their breath .. 1 beside themselves. */
    private fun fever(t: Float) = .35f + .4f * (1 - ease(1.8f, 3f, t)) + .5f * during(t, 17.8f, 20.6f, .6f) - .3f * during(t, 21.1f, 22.0f, .3f) + .55f * during(t, 22.2f, 24.6f, .1f) - .35f * during(t, 25.2f, 25.75f, .05f) + .65f * during(t, 27.9f, 29.8f, .10f) - .35f * during(t, 27.3f, 27.75f, .08f) - .35f * during(t, 34.4f, 35.75f, .3f) + .6f * ease(36.8f, 37.1f, t)
    private fun fans(p: Prop, t: Float, odd: Float) { val b = p.bones; val e = fever(t); for (i in 0 until 28) { b.reset(i); val h = e * .75f * abs(sin(t * (5.2f + .8f * luck(i + odd * 40f)) + i * 2.4f + odd * 1.7f))
        // The wave goes around, for want of anything to watch
        var d = (t * 7f - i + 280f) % 28f; if (d > 14f) d -= 28f; val on = 1 - during(t, 17.5f, 36.9f, .5f); val wave = 1.5f * on * exp(-d * d * .35f); val gust = during(t, BLAST + .1f, 36.3f, .1f); b.move(i, .2f * sin(t * 3f + i) * e, h + wave - .4f * gust, 0f) } }

    private fun props(t: Float) {
        fans(fansA, t, 0f); fans(fansB, t, 1f)
        // The goal: her back in the net, and off it goes with the wind
        val g = goal.bones; for (b in 0..1) { g.reset(b); val w = t - BLAST - .10f; if (w > 0) { val u = w * w; g.move(b, 2.5f * u + 2f * w, 9f * u + .6f * w, GOAL - 16f * u - 3f * w); g.turnX(b, -2.2f * u - .5f * w); g.turnZ(b, -.9f * u); g.move(b, 0f, 0f, -GOAL) } }
        g.move(1, 0f, 0f, GOAL - DEEP); val push = spring(27.34f, 27.62f, t) * (1 - ease(31.5f, 31.7f, t)); g.size(1, 1f, 1f, .06f + .95f * push + .10f * sin(t * 2.2f)); goal.seen = t < AWAY && !turned(shot(t))
        hair(t); horn(t)
        val c = comb.bones; comb.seen = t in 4.4f..8.5f; if (comb.seen) { c.with(0, star.bones, B.HAND + 1); c.move(0, 0f, .22f, .12f); c.turnZ(0, 1.2f); c.turnY(0, -.5f) }
    }

    private fun hair(t: Float) { val b = wig.bones; val s = star.bones; val h = B.GEAR + 2; val off = BLAST + .14f; wig.seen = t >= off || star.here.x > .1f
        when { t < off -> { b.with(0, s, h) }
            t < LAND -> { val u = (t - off) / (LAND - off); val q = ball.bones; val x0 = s.x(h, 0f, 0f, 0f); val y0 = s.y(h, 0f, 0f, 0f); val z0 = s.z(h, 0f, 0f, 0f); val x1 = q.x(B.HEAD, 0f, 1.05f, 0f); val y1 = q.y(B.HEAD, 0f, 1.05f, 0f); val z1 = q.z(B.HEAD, 0f, 1.05f, 0f)
                b.reset(0); b.move(0, mix(x0, x1, u) + 1.5f * sin(u * 3.14f), mix(y0, y1, u * u) + 1.7f * sin(u * 3.14f), mix(z0, z1, u) - .6f * sin(u * 3.14f)); b.turnY(0, 12.566f * u); b.turnZ(0, -.9f * sin(u * 3.14f)); b.turnX(0, .5f * sin(u * 6.28f)); b.size(0, mix(1f, .68f, u)) }
            else -> { b.with(0, ball.bones, B.HEAD); val q = jolt(t, LAND, .35f) * cos((t - LAND) * 24f); b.move(0, 0f, 1.16f, -.04f); b.turnX(0, .12f * sin((t - LAND) * 9f) * exp(-(t - LAND) * 2f)); b.size(0, 1.3f * (1 + .25f * q), 1.3f * (1 - .4f * q), 1.3f * (1 + .25f * q)) } } }

    private fun horn(t: Float) { val b = whistle.bones; val r = ref.bones; val h = B.HAND + 1; whistle.seen = t < 14.3f || t in 19.58f..20.95f || t > 27f
        when { t < 10.6f -> { b.with(0, r, h); b.move(0, 0f, .32f, .10f); b.turnY(0, -1.25f); b.turnX(0, -.25f); b.move(0, 0f, .10f, -.65f); b.size(0, 1.15f) }
            t < 14.3f -> { b.with(0, r, h); b.move(0, 0f, .30f, .12f); b.turnY(0, 1.2f); b.move(0, 0f, .08f, -.65f); b.size(0, 1.1f) }
            // He has it, he hasn't, he has it
            t < 22.2f -> { val w = (t - 19.6f) * 2.4f; val u = w - kotlin.math.floor(w); b.reset(0); b.move(0, r.x(h, 0f, .4f, .2f) * .4f + 3.35f * .6f, max(1.5f, r.y(h, 0f, .4f, .2f)) + 1.9f * u * (1 - u), r.z(h, 0f, .4f, .2f) + .1f); b.turnZ(0, t * 5f); b.turnX(0, t * 9f); b.move(0, 0f, .1f, -.65f); b.size(0, 1.1f) }
            t < 34.25f -> { b.with(0, r, h); b.move(0, 0f, .30f, .12f); b.turnY(0, -1.0f); b.move(0, 0f, .08f, -.65f); b.size(0, 1.1f) }
            t < 36.5f -> { b.with(0, r, B.HEAD); b.move(0, 0f, .0f, .84f); val buzz = during(t, BLAST, 36.25f, .03f); b.turnX(0, .06f * sin(t * 90f) * buzz); b.turnY(0, .05f * sin(t * 77f) * buzz); b.size(0, .82f + .2f * buzz + .1f * during(t, PEEP, PEEP + .08f, .04f)) }
            else -> { b.with(0, r, B.BODY); b.move(0, -.30f, .72f, .92f); b.turnY(0, 1.45f); b.turnX(0, -.25f); b.move(0, 0f, .08f, -.35f); b.size(0, 1.0f) } } }

    private val spot = FloatArray(3)
    private fun air(f: Frame, t: Float, n: Int) { val q = f.puffs
        // Halos of the four towers
        for (sx in -1..1 step 2) for (sz in -1..1 step 2) { q.add(Puffs.GLOW, sx * 31.8f, 31f, MID + sz * 43.6f, 11f, 0xFFDCE8FF.toInt(), .9f, .55f, soft = .99f) }
        // Everybody wants a picture of it
        for (i in 0 until 12) { val w = t * 2.6f + i * .37f; val k = kotlin.math.floor(w); val u = w - k; if (u > .16f) continue; val a = luck(k * 3.1f + i) * TAU; ring(a, 2f + 11f * luck(k * 5.3f + i), spot); val r = (sqrt(1f) * luck(k * 5.3f + i)); q.add(Puffs.GLOW, spot[0], 2.8f + 8.4f * r, spot[2], 1.5f, 0xFFFFFFFF.toInt(), 2.6f, 1 - u / .16f, soft = .3f) }
        for (i in BANGS.indices step 4) { val u = (t - BANGS[i]) / 1.3f; if (u !in 0f..1f) continue; val c = GLITTER[i / 4 % 6]; if (u < .15f) q.add(Puffs.GLOW, BANGS[i + 1], BANGS[i + 2], BANGS[i + 3], 5f, c, 2f, 1 - u / .15f, soft = .6f)
            for (k in 0 until 26) { val y = 1 - 2 * (k + .5f) / 26; val h = sqrt(1 - y * y); val a = k * 2.4f; val d = 8f * rush(0f, 1f, u); val l = 1.8f * (1 - u) + .2f; val dx = cos(a) * h; val dz = sin(a) * h; q.add(Puffs.STREAK, BANGS[i + 1] + dx * d, BANGS[i + 2] + y * d - 3f * u * u, BANGS[i + 3] + dz * d, .13f, c, 3f, 1 - u * u, 0f, .3f, dx * l, y * l - 1.2f * u, dz * l) } }
        when (n) {
            8 -> { val v = (t * 1.3f) % 1f; val s = sin(v * 3.14f); q.add(Puffs.GLOW, 3.6f, TOPY + 5.3f, TOPZ + 2f, 4.6f * s, 0xFFFFE27A.toInt(), 2.4f, .9f * s, soft = .4f); steps(q, TOPZ - 1f, t, 1.6f, 1f, if (t > 16.3f) 10 else 0) }
            5 -> steps(q, runUp(t), t, .3f, -1f, 6); 10 -> steps(q, charge(t), t, .5f, 1f, 22)
            11 -> { val u = during(t, 20.35f, 20.8f, .12f); for (i in 0 until 14) { val v = (t * 2.2f + i / 14f) % 1f; q.add(Puffs.STREAK, 1.9f - 2.6f * luck(i + .4f), .4f + 3.4f * luck(i * 1.9f), 4f - 8f * v, .025f, WHITE, 1.4f, .5f * u, 0f, .3f, 0f, 0f, 1.6f) } }
            12 -> { val b = ball.bones; for (i in 0 until 3) { val v = (t * 1.6f + i / 3f) % 1f; q.add(Puffs.GLOW, b.x(B.HEAD, (i - 1) * .75f, .9f, .4f) - .10f * v * (i - 1), b.y(B.HEAD, 0f, .95f, 0f) + .35f * v - .5f * v * v, b.z(B.HEAD, 0f, 0f, .9f), .055f, 0xFF8FDFFF.toInt(), 1.6f, .9f * (1 - v), soft = .05f) }; steps(q, charge(t), t, .4f, 1f, 8) }
            13 -> { val y = height(t); val z = along(t); for (i in 0 until 26) { val a = i * 2.4f; val v = (t * (3f + luck(i + .2f)) + luck(i * 2f)) % 1f; val r = .8f + 1.6f * luck(i * 3f); q.add(Puffs.STREAK, cos(a) * r, y + 2.5f - 6f * v, z + sin(a) * r, .018f, WHITE, 1.6f, .55f * sin(v * 3.14f), 0f, .3f, 0f, 1.5f, 0f) }
                val w = (t - KICK) / .35f; if (w in 0f..1f) for (i in 0 until 14) { val a = i * .45f; q.add(Puffs.SMOKE, cos(a) * (.4f + 1.5f * w), .3f + .3f * w, sin(a) * (.4f + 1.5f * w), .3f + .4f * w, 0xFFBFE8A8.toInt(), .9f, .7f * (1 - w), luck(i + .5f), .5f) } }
            14 -> { val y = height(APEX + .4f); for (i in 0 until 60) glint(q, t, i, 0f, y, -7.5f, 5f, 8f, 1f)
                // Clouds in the moonlight, which come up past the falling ball
                for (i in 0 until 38) { val k = luck(i + .4f); q.add(Puffs.SMOKE, (i % 19 - 9 + luck(i * 3.3f)) * 1.9f, 28.5f - 17f * k, -24f - 8f * luck(i * 2.1f), 2.6f + 1.8f * luck(i * 1.9f), if (i % 3 == 0) 0xFF7F96E8.toInt() else 0xFFC9D4FF.toInt(), .8f, .5f, luck(i * 4f), .8f) } }
            15 -> { val w = (t - SMACK) / .4f; if (w in 0f..1f) for (i in 0 until 10) { val a = i * .628f; val d = .5f + .9f * rush(0f, 1f, w); q.add(Puffs.STREAK, cos(a) * d, 2.0f + sin(a) * d, -7.2f, .03f, 0xFFFFE9A0.toInt(), 3f, 1 - w, 0f, .3f, cos(a) * .4f, sin(a) * .4f, 0f) } }
        }
        if (n >= 16) for (i in 0 until if (n == 18) 50 else 96) glint(q, t, i, 0f, 4.2f, if (n == 18) -13f else -8.4f, 7.5f, 9f, ease(27.8f, 28.2f, t))
        if (n == 19) { val b = whistle.bones; val x = b.x(0, 0f, 0f, 1.1f); val y = b.y(0, 0f, 0f, 1.1f); val z = b.z(0, 0f, 0f, 1.1f); val w = (t - PEEP) / .35f; if (w in 0f..1f) q.add(Puffs.SMOKE, x + .5f * w, y + .3f * w, z, .10f + .12f * w, WHITE, 1.3f, .8f * (1 - w), .3f, .2f)
            val k = during(t, BLAST, 36.2f, .06f); if (k > 0) { for (i in 0 until 22) { val v = (t * (2.4f + luck(i + .3f)) + luck(i * 2f)) % 1f; val a = (luck(i * 3f) - .5f) * 1.3f; val up = (luck(i * 5f) - .4f) * 1.1f; val d = 9f * v; q.add(Puffs.STREAK, x + d * cos(a), y + d * up * .5f, z + d * sin(a) * .5f, .035f, WHITE, 1.4f, .45f * k * sin(v * 3.14f), 0f, .3f, 1.5f * cos(a), 1.5f * up * .5f, .7f * sin(a)) }
                for (i in 0..3) { val v = (t * 3.4f + i / 4f) % 1f; q.add(Puffs.RING, x + 6f * v, y + .4f * v, z + 1.2f * v, .3f + 3.2f * v, 0xFFFFE9A0.toInt(), .9f, .28f * k * (1 - v), luck(i + .1f), .08f) } }
            val l = (t - LAND) / .5f; if (l in 0f..1f) for (i in 0 until 12) { val a = i * .524f; val d = .55f + .8f * rush(0f, 1f, l); q.add(Puffs.SMOKE, .85f + cos(a) * d, .2f + .4f * l, -4.2f + sin(a) * d, .22f + .25f * l, 0xFFD8F0C8.toInt(), 1f, .55f * (1 - l), luck(i + .6f), .4f) }
            // Hair like this has its own light
            for (i in 0..2) { val u = (t - 37.05f - i * .22f) / .4f; if (u in 0f..1f) { val o = wig.bones; val s = .42f * sin(u * 3.14f); val px = o.x(0, (i - 1) * .6f, .75f + .2f * (i % 2), .9f); val py = o.y(0, (i - 1) * .6f, .75f + .2f * (i % 2), .9f); val pz = o.z(0, 0f, 0f, 1.3f); q.add(Puffs.GLOW, px, py, pz, s * .8f, WHITE, 2f, .9f, soft = .7f); q.add(Puffs.STREAK, px, py - s, pz, .022f, WHITE, 6f, 1f, 0f, .3f, 0f, 2 * s, 0f); q.add(Puffs.STREAK, px - s, py, pz, .022f, WHITE, 6f, 1f, 0f, .3f, 2 * s, 0f, 0f) } } }
    }
    private fun steps(q: Puffs, z: Float, t: Float, k: Float, way: Float, n: Int) { for (i in 0 until n) { val v = (t * 1.7f + i / n.toFloat()) % 1f; q.add(Puffs.SMOKE, (luck(i + .4f) - .5f) * 1.6f * (1 + v), .15f + .9f * v * k * 2, z + way * (.4f + 5f * v), .25f + .9f * v * k * 1.6f, 0xFFDDF2CC.toInt(), 1.5f, .5f * (1 - v), luck(i * 2f), .5f) } }
    /** One paper scrap of many, around a place, within [wide] and [tall]; the blast takes them all along. */
    private fun glint(q: Puffs, t: Float, i: Int, x: Float, y: Float, z: Float, wide: Float, tall: Float, k: Float) { val v = (luck(i * 1.7f) + t * (.13f + .10f * luck(i + .3f))) % 1f; val a = t * (5f + 5f * luck(i * 2.3f)) + i; val s = .10f + .07f * luck(i * 3.7f); val wind = 14f * ease(BLAST, 36.8f, t) * (t - BLAST).coerceAtLeast(0f); val gone = 1 - ease(35.9f, 36.6f, t) * (1 - ease(36.7f, 37.4f, t)) ; val c = cos(a)
        q.add(Puffs.STREAK, x + (luck(i + .6f) - .5f) * 2 * wide + .5f * sin(t * 1.7f + i) + if (gone < 1f) wind * .4f else 0f, y + tall * (.5f - v), z + (luck(i * 4.1f) - .5f) * wide, s * (.35f + .65f * abs(c)), GLITTER[i % 6], 1.5f, k * gone * ease(0f, .06f, v) * ease(1f, .92f, v), 0f, .1f, s * 2.4f * cos(i * 1.1f + t), s * 2.4f * sin(a * .6f), s * sin(i * 2f)) }
}
