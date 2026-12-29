package com.flapjaw.game.stage

import com.flapjaw.game.ui.C
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * "The Perfect Heist": four burglars hang on ropes in a museum at night, for the most precious thing in the world. All they have to do is be quiet.
 * They whisper each other into a shout, the shout sets them swinging into each other, and then everything falls over that can. What is left under the glass is the boss's lost sock.
 * White with plaster as they are, they stand still when the guard comes; and in the morning they are what people pay to see.
 * The four hang in a row along x at z = 0, each in a frame of its own ([hang]); the treasure stands in front of them.
 */
class Heist : Play(*CUES) {
    companion object {
        /** The boss, the nerd, the strong one, the hungry one. */
        val CUES = arrayOf(intArrayOf(3000, 4700, 11150, 12050, 17800, 18700, 26100, 27550), intArrayOf(5050, 6600, 12400, 13300, 19060, 20100, 27900, 28850), intArrayOf(7350, 8850, 13650, 14600, 20500, 21650, 30200, 31500), intArrayOf(9400, 10800, 14950, 16600, 23100, 24250, 32900, 34200)); const val LENGTH = 36_200
        private const val BOSS = 0; private const val NERD = 1; private const val STRONG = 2; private const val HUNGRY = 3
        private const val BEEP = 6.72f; private const val GROWL = 8.95f; private const val CLACK = 17.45f; private const val CLICK = 18.25f; private const val FLING = 19.05f; private const val BONK = 19.9f; private const val CRASH = 21.85f; private const val TOPPLE = 22.15f; private const val DROP = 24.45f; private const val WHITE = 25.05f
        private const val STEP = 28.95f; private const val POSE = 29.72f; private const val DAY = 32.3f; private const val RUMBLE = 34.4f
        /** Where they hang, how high their feet are, how big they are. */
        private val HX = floatArrayOf(-1.35f, .45f, 2.95f, -3.35f); private val HY = floatArrayOf(4.5f, 3.45f, 2.95f, 3.6f); private val BIG = floatArrayOf(.74f, 1f, 1.38f, 1f)
        /** How far to the right its pillar stands once they pose around it. */
        private const val PX = .55f
        /** The treasure's pillar, the step it stands on, and the dinosaur's place. */
        private const val PZ = 4f; private const val FLOOR = .54f; private const val PTOP = FLOOR + 1.7f; private const val RX = 13.6f; private const val RZ = -1.2f
        /** Rays of light, from wall to wall: x is always the hall's width; height and depth at both ends. The first one is good for toast. */
        private val RAYS = floatArrayOf(4.80f, 1.3f, 3.85f, 1.15f, .7f, 7f, 3.1f, 5.5f, 3.4f, 6.4f, .5f, 7.2f, 1.9f, 2.2f, 1.2f, 2.8f, 8.5f, -4f, 2.5f, -3f, 1.5f, -3.4f, 9.8f, -3.8f, 6.2f, -4.2f, 6.9f, -3.6f, 11f, -4f, 5f, -4f, 3.2f, -2.8f, 3.9f, -3.3f, .4f, 1.2f, 2.6f, 2f, 9.6f, -3.2f, 10.9f, -4.1f, 2.6f, 3f, .35f, 2.4f, 4.6f, -3.6f, 12f, -3.8f, 12.4f, -4f, 4.1f, -3.2f, 1.1f, 8.4f, 1.9f, 8.0f)
        private const val VIOLET = 0xFF9C7BF2.toInt(); private const val MINT = 0xFF35D3BD.toInt(); private const val PINK = 0xFFFF7FA6.toInt(); private const val YOLK = 0xFFFFBE2E.toInt(); private const val GOLD = HeistSet.GOLD; private const val LASER = 0xFFFF1838.toInt(); private const val DUST = 0xFFF4EEE8.toInt()
        /** Where they stand on the roof and after the fall, in which order the dinosaur's bones come loose, and where the visitors are. */
        private val ROOFX = floatArrayOf(-1.45f, .62f, 3.35f, -3.75f); private val DUSTX = floatArrayOf(0f, 1.95f, 3.95f, -2.25f); private val DUSTY = floatArrayOf(1.75f, FLOOR - .2f, FLOOR - .75f, FLOOR + .15f); private val DUSTZ = floatArrayOf(2.75f, 3.2f, 2.5f, 3.2f)
        private val LATER = floatArrayOf(2f, 1f, 4f, 6f, 5f, 7f, 8f, 9f, 9f, 7f, 5f, 0f); private val GUESTX = floatArrayOf(-5.0f, -2.6f, .5f, 3.2f, 5.6f)
    }
    private val boss = Actor(VIOLET, 1, 0).apply { scale = BIG[0]; paints.paint(P.SUIT, 0xFF2C2358.toInt(), .7f, felt = .9f, bump = .2f).paint(P.COLLAR, 0xFFFFC52B.toInt(), .5f, felt = .6f, bump = .12f).paint(P.GEAR, 0xFF2A2050.toInt(), .6f, felt = .8f, bump = .18f).paint(P.TRIM, HeistSet.RED, .8f, felt = 1f, bump = .25f, glow = .04f).paint(P.NOSE, 0xFFFF5A4A.toInt(), .16f) }
    private val nerd = Actor(MINT, 5, 3).apply { scale = BIG[1]; paints.paint(P.SUIT, 0xFF2A3C86.toInt(), .8f, 0xFFFF9A3D.toInt(), Pattern.KNIT, felt = .9f, bump = .2f).paint(P.GEAR, 0xFFFF8A2E.toInt(), .25f, bump = .03f).paint(P.TRIM, 0xFFB8FF4A.toInt(), .2f, glow = 1.1f).paint(P.SHOE, 0xFFFF8A2E.toInt(), .3f).paint(P.NOSE, 0xFFFF9A5A.toInt(), .16f) }
    private val strong = Actor(PINK, 7, 5).apply { scale = BIG[2]; paints.paint(P.SUIT, 0xFFF6F0FF.toInt(), .8f, 0xFF2A2350.toInt(), Pattern.STRIPES, felt = .9f, bump = .2f).paint(P.GEAR, 0xFF2FA9E0.toInt(), .8f, 0xFF2FA9E0.toInt(), Pattern.KNIT, felt = 1f, bump = .25f).paint(P.TRIM, HeistSet.CREAM, .9f, felt = 1f, bump = .35f).paint(P.COLLAR, 0xFF2FA9E0.toInt(), .7f, felt = .9f, bump = .2f).paint(P.SHOE, 0xFF2A2350.toInt(), .3f).paint(P.NOSE, 0xFFFF4F7A.toInt(), .16f) }
    private val hungry = Actor(YOLK, 2, 2).apply { scale = BIG[3]; paints.paint(P.SUIT, 0xFF1F6A5E.toInt(), .8f, felt = .9f, bump = .2f).paint(P.COLLAR, HeistSet.RED, .7f, felt = .8f, bump = .15f).paint(P.GEAR, 0xFFE4E8F2.toInt(), .20f, metal = .9f, bump = .05f).paint(P.TRIM, HeistSet.CREAM, .7f, felt = .8f).paint(P.SHOE, 0xFF7A3F22.toInt(), .3f).paint(P.NOSE, 0xFFFF6A3A.toInt(), .16f) }
    init { cast.add(boss); cast.add(nerd); cast.add(strong); cast.add(hungry) }
    /** Their own colours, to be white and to be clean again. */
    private val own = Array(4) { cast[it].paints.copyOf() }
    override val cuts = floatArrayOf(1.5f, 2.95f, 4.87f, BEEP, 7.22f, GROWL - .03f, 10.98f, 12.22f, 13.47f, 14.77f, 16.68f, 17.72f, 18.97f, 20.2f, CRASH, 22.95f, DROP - .1f, WHITE, 27.72f, STEP, POSE, DAY)
    private fun shot(t: Float): Int { var n = 0; for (c in cuts) if (t >= c) n++; return n }
    override fun crown(i: Int) = when (i) { BOSS -> 2.05f; NERD -> 2.35f; STRONG -> 1.85f; else -> 1.95f }

    // ---- the set ----
    private lateinit var skins: Array<Mesh>
    private lateinit var hall: Prop; private lateinit var columns: Prop; private lateinit var pictures: Prop; private lateinit var clock: Prop; private lateinit var rex: Prop; private lateinit var shrine: Prop; private lateinit var jars: Prop; private lateinit var sock: Prop
    private lateinit var things: Prop; private lateinit var ropes: Prop; private lateinit var lasers: Prop; private lateinit var moon: Prop; private lateinit var guests: Prop
    override fun body(i: Int) = skins[i]
    override fun model(): List<Prop> { skins = arrayOf(HeistSet.boss(), HeistSet.nerd(), HeistSet.strong(), HeistSet.hungry())
        hall = HeistSet.hall(); columns = HeistSet.columns(); pictures = HeistSet.pictures(); clock = HeistSet.clock(); rex = HeistSet.rex(); shrine = HeistSet.shrine(); jars = HeistSet.jars(); sock = HeistSet.sock(); things = HeistSet.luggage(); ropes = HeistSet.ropes(); lasers = HeistSet.lasers(); moon = HeistSet.moon(); guests = HeistSet.visitors()
        return listOf(hall, columns, pictures, clock, rex, shrine, sock, things, ropes, lasers, moon, guests, jars) }

    // ---- how they hang ----
    private fun swing(t: Float, a: Float, b: Float) = if (t > a && t < b) sin((t - a) / (b - a) * PI.toFloat()) else 0f
    /** How far each rope is from hanging straight; to the right is more than 0. The two at the ends knock each other out, the two in the middle get all of it. */
    private fun ang(i: Int, t: Float): Float { var a = .010f * sin(t * 1.25f + i * 1.7f) * (1 - during(t, 16.6f, FLING, .1f)); val puff = during(t, 13.7f, 14.5f, .2f)
        when (i) {
            HUNGRY -> { a -= .30f * ease(15.0f, 16.5f, t) * (1 - drop(17.05f, CLACK, t)) + .27f * swing(t, CLICK, FLING) - .012f * jolt(t, FLING, .8f) * sin((t - FLING) * 9f); a -= .035f * puff }
            STRONG -> { a += .20f * swing(t, CLACK, CLICK) + .36f * (if (t < FLING) 0f else rush(FLING, BONK, t)) * (1 - ease(22.0f, 23.4f, t)); a += .012f * puff }
            else -> { a += .016f * (jolt(t, CLACK, .3f) - jolt(t, CLICK, .3f) + jolt(t, FLING, .3f)); a -= .045f * puff + .015f * during(t, 15f, 16.6f) * sin(t * 40f) * .3f }
        }
        if (t > CRASH) a += .03f * sin(t * 4.1f + i) * ease(CRASH, 23f, t); return a }
    /** The rope lets them down in two goes: first there are only feet. In the end there is no rope. */
    private fun feet(i: Int, t: Float): Float { val d = i * .055f; val a = mix(HY[i] + 15f, HY[i] + 4.6f, rush(1.45f + d, 1.92f + d, t)); val b = mix(a, HY[i], spring(2.22f + d, 2.56f + d, t)); return if (t < DROP) b else max(-1f, b - 7f * drop(DROP + d, 25.1f + d, t)) }
    /** A frame for each of them to stand on, feet at 0. Worked out in [picture]; acting must not read it. */
    private val hang = Bones(4)
    private fun let(i: Int, t: Float) { val a = ang(i, t); val y = feet(i, t); val l = HeistSet.TOP - y; hang.reset(i); hang.move(i, HX[i] + l * sin(a), HeistSet.TOP - l * cos(a), 0f); val hold = if (i == STRONG) ease(BONK - .1f, BONK + .15f, t) * (1 - ease(22f, 22.4f, t)) else 0f; hang.turnZ(i, a * (1 - .8f * hold) + if (t > DROP) (if (i % 2 == 0) 1 else -1) * 1.6f * drop(DROP, 25.1f, t) else 0f) }

    // ---- acting ----
    /** Looks at a place in the hall. */
    private fun Actor.see(i: Int, px: Float, py: Float, pz: Float, k: Float = 1f) { if (on != null) watch(px - HX[i], py - HY[i], pz, k) else watch(px, py, pz, k) }
    /** Eyes to the side, face to the audience. */
    private fun Actor.peek(side: Float, k: Float = 1f) { yaw.to = mix(yaw.to, side * .34f, k); gazeX.to = mix(gazeX.to, side * .95f, k); gazeY.to = mix(gazeY.to, 0f, k); nod.to = mix(nod.to, 0f, k) }

    override fun act(i: Int, a: Actor, t: Float) { a.here.jump(1f); a.tipX = 0f; a.tipZ = 0f; a.flat = 1f; a.gait = 0f
        when (i) { NERD -> a.squash.to += .17f; HUNGRY -> a.squash.to -= .06f }
        if (t < 1.5f) roof(a, i, t) else if (t < WHITE) { a.on = hang; a.onBone = i; a.stand(0f, 0f, 0f, 0f); dangle(a, i, t); when (i) { BOSS -> boss(a, t); NERD -> nerd(a, t); STRONG -> strong(a, t); else -> hungry(a, t) } }
        else { a.on = null; if (t < POSE) dusty(a, i, t) else statue(a, i, t) }
        a.speak(jaws[i], heat[i], if (t in 2.9f..11f || t > POSE) .55f else 1f) }

    /** Four heads around a hole in the roof, with the moon behind them. */
    private fun roof(a: Actor, i: Int, t: Float) { a.on = null; val x = ROOFX[i]; val u = rush(.05f + .13f * ((i + 1) % 4), .5f + .13f * ((i + 1) % 4), t)
        a.stand(x, HeistSet.TOP - .8f * (1 - u) + .75f, -5.9f + abs(x) * .32f - 2.4f * (1 - u), 0f); a.tipX = .95f * u - .25f; a.watch(0f, 2f, 3f); a.face(.08f, 0f, 1f, .2f); a.arm(0, .8f, 1.0f, .9f, .6f); a.arm(1, .8f, 1.0f, .9f, .6f); if (i == HUNGRY) a.jaw.to = .3f * abs(sin(t * 9f)) }

    private fun dangle(a: Actor, i: Int, t: Float) { val w = (ang(i, t) - ang(i, t - .05f)) / .05f; a.lean.to -= w * .16f; a.roll.to += w * .10f
        for (k in 0..1) { a.foot[k].to = .50f + .16f * sin(t * 1.9f + i * 1.3f + k * 2.2f); a.arm(k, .98f, .78f + .05f * sin(t * 1.5f + i + k), .35f, 2.3f) }; a.gait = .30f; a.pace = .9f * sin(t * 1.35f + i * 2f)
        // Going down, both hands on the rope; every stop goes through all of them
        val d = i * .055f; if (t < 3f) { val up = 1 - ease(2.35f, 2.8f, t); a.arm(0, .28f, 3.0f, -.35f, -.1f, 0f, up); a.arm(1, .28f, 2.75f, -.35f, -.1f, 0f, up); a.squash.to += .10f * during(t, 1.55f + d, 1.85f + d, .05f) + .10f * during(t, 2.25f + d, 2.4f + d, .05f) - .20f * jolt(t, 1.92f + d, .25f) - .16f * jolt(t, 2.50f + d, .25f); a.face(.10f, .1f, 1.05f, .1f); a.see(i, 0f, 2f, 5f) }
        // The knocks: whoever is in the middle is flat for a moment
        if (t in 17.3f..20f) { val hit = jolt(t, CLACK, .30f) + jolt(t, CLICK, .30f) + jolt(t, FLING, .30f); a.squash.to += if (i == BOSS || i == NERD) .20f * hit else -.10f * hit } }

    private fun boss(a: Actor, t: Float) { when {
        t < 2.95f -> a.shut(0f)
        t < 4.87f -> { // Here is the plan. It is a very short plan
            val p = during(t, 3.5f, 4.6f, .2f); a.see(BOSS, 1.5f * sin(t * 1.9f), 5.6f, 14f, .7f); a.face(.05f, -.22f, .62f, .75f); if (t < 3.4f) a.gazeX.to = -.95f else if (t < 3.75f) a.gazeX.to = .95f; a.bow.to = .10f; a.arm(1, .80f, 1.55f, .72f, -.15f, 0f, 1 - p); a.arm(0, .85f, .85f, .5f, 3.8f); a.show(1, .9f, -2.2f, 5f, p); a.roll.to = .08f * sin(t * 3f) }
        t < GROWL -> { val beep = ease(BEEP, BEEP + .1f, t); a.peek(1f); a.face(.03f, -.1f, .7f, .3f); a.arm(0, .3f, 1.0f, .85f, 4.2f, .2f); a.arm(1, .3f, .85f, .9f, 4.2f, .2f); if (beep > 0) { a.see(BOSS, 0f, 3.5f, 5f); a.face(.14f, .3f, 1.1f, 0f); for (k in 0..1) { a.foot[k].to = -.3f; a.arm(k, .95f, 1.7f, .5f, .4f) }; a.squash.to = -.10f } }
        t < 10.98f -> { a.peek(-1f); a.face(.0f, -.45f, .55f, 0f); a.arm(0, .75f, .8f, .5f, 4f); a.arm(1, .75f, .8f, .5f, 4f) }
        t < 12.22f -> { a.peek(-.5f); a.face(-.02f, -.42f, .8f, 0f); a.arm(1, .62f, 1.50f, .95f, -.2f); a.arm(0, .95f, 1.0f, .8f, 1.0f); a.bow.to = .10f; a.lean.to += .04f }
        t < 14.77f -> { a.peek(1f); a.face(.10f, -.1f, 1.05f, 0f); a.arm(0, .9f, 1.2f, .6f, .8f); a.arm(1, .9f, 1.2f, .6f, .8f); val blown = during(t, 13.7f, 14.6f, .1f); a.shut(blown); a.arm(1, .35f, 2.7f, .5f, -.7f, 0f, blown); a.roll.to -= .15f * blown }
        t < 17.3f -> { val loud = during(t, 15f, 16.55f, .1f); a.peek(-1f); a.face(.13f, .4f, 1.1f, 0f); a.arm(0, 1.0f, 1.75f, .3f, -.55f, 0f, loud); a.arm(1, 1.0f, 1.75f, .3f, -.55f, 0f, loud); a.shut(loud); if (t > 16.68f) { a.gazeX.to = if (t < 16.95f) -.9f else .9f; a.yaw.to = 0f; a.arm(0, .55f, 1.2f, .8f, .3f); a.arm(1, .55f, 1.2f, .8f, .3f) } }
        t < 20.2f -> { val say = during(t, 17.7f, 18.75f, .05f); a.face(.06f, .45f, 1f, 0f); a.yaw.to = 0f; a.gazeX.to = .5f * sin(t * 13f); a.arm(0, .95f, 1.7f, .4f, .4f); a.arm(1, .95f, 1.7f, .4f, .4f); if (say > 0) { a.face(.0f, .5f, .55f, 0f, .6f); a.gazeX.to = 0f }; if (t > FLING) { a.peek(1f); a.face(.13f, .3f, 1.1f, 0f) } }
        else -> { a.see(BOSS, 9f, 5f, 0f); a.face(.14f, .45f, 1.1f, 0f); a.arm(0, .72f, 1.75f, .7f, -.5f); a.arm(1, .72f, 1.75f, .7f, -.5f); a.shiver(t, 1f) }
    } }

    private fun nerd(a: Actor, t: Float) { fun gadget(k: Float = 1f) { a.arm(0, .34f, .72f, 1.05f, .15f, .5f, k); a.arm(1, .38f, .70f, 1.05f, .15f, .5f, k) }
        when {
            t < 2.95f -> Unit
            t < 4.87f -> { gadget(); a.see(NERD, .4f, 4.4f, 1.6f); a.face(.05f, .05f, .8f, .4f) }
            t < BEEP -> { gadget(); val p = during(t, 5.6f, 6.35f, .15f); a.see(NERD, .4f, 4.3f, 2f, .35f + .3f * sin(t * 2.7f)); a.face(.10f, .08f, .95f, .9f); a.arm(0, .72f, 1.75f, .7f, .0f, 0f, p); a.nod.to -= .10f * p; a.roll.to = .10f * sin(t * 4.2f); if (t > 6.45f) { a.arm(0, .02f, 1.22f, 1.10f, -.9f); a.watch(0f, .9f, 1.4f) } }
            t < 7.35f -> { gadget(.6f); a.see(NERD, 0f, 3f, 6f); a.face(.16f, .3f, 1.12f, 0f); a.squash.to -= .12f; for (k in 0..1) a.foot[k].to = -.4f }
            t < 10.98f -> { gadget(); if (t < GROWL) a.peek(1f) else a.peek(-1f); a.face(.12f, .2f, 1f, 0f) }
            t < 12.22f -> { gadget(); a.peek(-1f); a.face(.12f, .0f, 1.05f, 0f) }
            t < 13.47f -> { a.peek(-.55f); a.face(.0f, -.40f, .95f, 0f); a.arm(0, 1.12f, 1.45f, .75f, .3f); a.arm(1, 1.0f, 1.05f, .8f, .9f); a.bow.to = .12f; a.lean.to += .06f }
            t < 14.77f -> { a.peek(1f); val blown = during(t, 13.7f, 14.6f, .1f); a.shut(blown); a.face(.10f, .3f, 1f, 0f); a.arm(0, .9f, 1.6f, .3f, -.4f, 0f, blown); a.arm(1, .9f, 1.6f, .3f, -.4f, 0f, blown); a.roll.to -= .18f * blown }
            t < 17.3f -> { val loud = during(t, 15f, 16.55f, .1f); a.peek(-1f); a.face(.13f, .4f, 1.1f, 0f); a.arm(0, 1.05f, 1.6f, .2f, -.6f, 0f, loud); a.arm(1, 1.05f, 1.6f, .2f, -.6f, 0f, loud); a.shut(loud); if (t > 16.68f) { a.yaw.to = 0f; a.gazeX.to = if (t < 17.0f) .9f else -.9f; gadget() } }
            t < FLING -> { a.face(.08f, .4f, 1f, 0f); a.yaw.to = 0f; a.gazeX.to = -.5f * sin(t * 12f); a.arm(0, .9f, 1.7f, .4f, .4f); a.arm(1, .9f, 1.7f, .4f, .4f) }
            t < 20.2f -> { a.turned = .15f; a.yaw.to = .30f; a.gazeX.to = .9f; a.face(.14f, .42f, 1.1f, 0f); a.show(1, 7f, 3.0f, 2.5f); a.arm(0, .75f, 1.95f, .6f, -.3f); a.lean.to -= .10f }
            else -> { a.see(NERD, 9f, 5f, 0f); a.face(.14f, .45f, 1.1f, 0f); a.arm(0, .98f, 1.5f, .45f, -.45f); a.arm(1, .98f, 1.5f, .45f, -.45f); a.shiver(t, 1f) }
        } }

    private fun strong(a: Actor, t: Float) { fun bear(k: Float = 1f) { a.arm(0, .06f, .86f, .98f, -.9f, .2f, k); a.arm(1, .20f, .72f, .98f, -1.0f, .2f, k) }
        when {
            t < 2.95f -> Unit
            t < BEEP -> { a.arm(0, .9f, .9f, .5f, 2.4f); a.arm(1, .85f, .9f, .5f, 3.8f); a.peek(-.8f); a.face(.03f, .1f, .8f, .1f) }
            t < 10.98f -> { val calm = ease(8.9f, 9.1f, t); bear(); a.face(.12f, .52f, 1.0f, .15f); a.see(STRONG, 6f * sin(t * 2.6f), 6f, 14f, .8f * (1 - calm)); a.shiver(t, .9f * (1 - calm)); a.squash.to = -.05f; if (t in 7.9f..8.4f) { a.gazeX.to = -.95f }; if (t < 7.22f) { a.see(STRONG, 0f, 3f, 5f); a.face(.16f, .4f, 1.12f, 0f) }; if (calm > 0) a.peek(-1f) }
            t < 13.47f -> { bear(); a.peek(-1f); a.face(.05f, -.05f, .85f, 0f) }
            t < 14.77f -> { val loud = during(t, 13.6f, 14.6f, .1f); a.peek(-.35f); a.face(-.02f, -.42f, 1f, 0f); bear(1 - loud); a.arm(0, .95f, 1.25f, .85f, .7f, 0f, loud); a.arm(1, 1.0f, 1.55f, .6f, .6f, 0f, loud); a.bow.to = .16f * loud }
            t < 17.3f -> { val loud = during(t, 15f, 16.55f, .1f); a.peek(-1f); a.face(.13f, .4f, 1.1f, 0f); a.arm(0, .80f, 1.75f, .3f, -.6f, 0f, loud); a.arm(1, .80f, 1.75f, .3f, -.6f, 0f, loud); a.shut(loud); if (t > 16.68f) { bear(); a.yaw.to = 0f; a.gazeX.to = if (t < 17.05f) -.9f else 0f } }
            t < BONK -> { a.face(.14f, .4f, 1.1f, 0f); val fly = ease(FLING, FLING + .15f, t); a.arm(0, 1.1f, 1.7f, .4f, .6f); a.arm(1, 1.1f, 1.7f, .4f, .6f); a.peek(1f, .5f); a.jaw.to = max(a.jaw.to, .8f * fly); a.lean.to += .25f * fly }
            t < CRASH -> { val say = during(t, 20.4f, 21.7f, .15f); a.turned = -.10f; a.squash.to = -.24f * jolt(t, BONK, .4f); a.peek(if (t < 20.45f) .9f else .15f); a.face(.13f, .42f, 1f, 0f); a.face(.12f, .35f, .85f, 1f, say); if (sin(t * 5f) > .55f && say > 0) a.gazeX.to = .95f
                a.arm(1, 1.22f, 1.25f, .72f, .30f); a.arm(0, .95f, 1.05f, .75f, 1.3f); a.roll.to = .10f * sin(t * 5f) * say; if (t > 21.68f) { a.peek(1f); a.face(.15f, .5f, 1.1f, 0f) } }
            else -> { a.see(STRONG, 2f, 6f, -3f, .6f); a.face(.15f, .5f, 1.1f, 0f); bear(); a.shiver(t, 1.2f) }
        } }

    /** 0..1: how high he holds his sandwich. */
    private fun hungry(a: Actor, t: Float) { fun snack(up: Float = 0f, k: Float = 1f) { a.arm(0, .46f, .52f + .25f * up, 1.22f, -.2f, .7f, k); a.arm(1, .46f, .52f + .25f * up, 1.22f, -.2f, .7f, k) }
        when {
            t < 2.35f -> Unit
            t < BEEP -> { snack(1.1f + .5f * sin(t * 6f)); a.see(HUNGRY, -3.3f, 4.9f, 2f, .8f); a.face(.06f, .1f, .7f, .9f); a.jaw.to = max(0f, .28f * sin(t * 11f)); a.puff.to = .3f }
            t < GROWL -> { snack(); a.see(HUNGRY, -3f, 4.6f, 1.5f); a.face(.13f, .1f, 1.1f, .2f) }
            t < 10.98f -> { // His stomach has something to say, and there is a toaster right here
                val g = during(t, GROWL + .02f, 9.35f, .04f); snack(); a.squash.to += .06f * sin(t * 38f) * g; a.see(HUNGRY, -3.3f, 2f, 2f, g); a.face(.14f, .4f, 1.1f, 0f); val say = ease(9.36f, 9.5f, t); a.peek(.55f, say); a.face(.12f, .5f, .92f, .8f, say); a.roll.to = .16f * sin(t * 3.4f) * say; a.bow.to = .06f * say }
            t < 14.77f -> { snack(); a.peek(1f); a.face(.12f, .45f, 1f, .2f); a.squash.to -= .05f; a.shut(during(t, 13.7f, 14.6f, .1f)) }
            t < 16.68f -> { val loud = ease(14.85f, 15.1f, t); a.peek(.10f); a.face(-.03f, -.55f, .85f, 0f); a.shut(ease(15.3f, 15.6f, t)); for (k in 0..1) a.low[k].to = .95f; a.arm(0, 1.15f, 1.2f, .5f, 1.6f, 0f, loud); a.arm(1, 1.15f, 1.35f, .9f, .9f, 0f, loud); a.bow.to = -.12f * loud; a.puff.to = .5f; a.shiver(t, .7f * loud); a.nod.to = -.10f }
            t < 17.3f -> { snack(); a.yaw.to = 0f; a.gazeX.to = if (t < 16.9f) .9f else if (t < 17.1f) -.9f else .9f; a.face(.16f, .3f, 1.12f, 0f); a.lean.to = 0f }
            t < 20.2f -> { a.face(.13f, .4f, 1.1f, 0f); a.arm(0, 1.2f, 1.7f, .4f, .5f); snackHand(a); a.peek(.8f, .6f); if (t > CLICK && t < FLING) a.jaw.to = .5f }
            t < 22.95f -> { a.see(HUNGRY, 9f, 5f, 0f); a.face(.14f, .45f, 1.1f, 0f); snack(.5f); a.shiver(t, 1f) }
            else -> { val gone = ease(23.0f, 23.1f, t); a.see(HUNGRY, -2.0f + 1.2f * (t - 23f), 6.3f, 5f, gone * .8f); a.face(.14f, .62f, 1.05f, 0f); a.arm(0, 1.0f, 1.55f + .1f * sin(t * 9f), .95f, .3f, 0f, gone); a.arm(1, 1.22f, 1.85f + .1f * sin(t * 8f + 1), .95f, .7f, 0f, gone); a.lean.to -= .10f * gone; a.gait = 1f; a.pace = t * 13f }
        } }
    private fun snackHand(a: Actor) = a.arm(1, .85f, 1.15f, .95f, .8f, .4f)

    /** After the dust: white all over, around the thing they came for. */
    private fun dusty(a: Actor, i: Int, t: Float) { val x = DUSTX[i]; val z = DUSTZ[i]; val y = DUSTY[i]; val at = 25.55f + .13f * ((i + 1) % 4); val up = spring(at, at + .3f, t); a.stand(x, mix(y - 3.6f, y, up), z, -x * .07f)
        for (k in 0..1) a.arm(k, .85f, .8f, .5f, 2.4f); a.watch(0f, 2.6f, PZ + .5f); a.face(.12f, .1f, 1.05f, .1f)
        if (t < STEP) when (i) {
            BOSS -> { val take = ease(25.98f, 26.15f, t); a.nod.to = 0f; a.gazeX.to = .1f; a.gazeY.to = -.6f * (1 - take); a.arm(0, .10f, 1.05f, 1.35f, .3f, .4f, 1 - take); a.arm(1, 1.10f, 2.02f, .62f, -.25f, 0f, take); a.arm(0, .10f, .92f, 1.05f, -1.0f, .2f, take); a.face(.12f, .62f, .85f, 1f, take); a.roll.to = (-.16f + .08f * sin(t * 3.4f)) * take; a.gazeX.to = .7f * take; a.shut(during(t, 26.9f, 27.3f, .1f) + ease(27.75f, 28f, t)); a.squash.to = .02f * sin(t * 9f) * take }
            NERD -> { val mad = ease(27.6f, 27.8f, t); a.peek(-.8f, ease(26.3f, 26.6f, t)); a.face(.04f, .0f, .75f, 0f, ease(26.5f, 27f, t)); a.peek(-.35f, mad); a.face(.12f, -.35f, 1.1f, 0f, mad); a.arm(0, 1.05f, 1.45f, .85f, .9f, 0f, mad); a.arm(1, 1.0f, 1.75f, .6f, .3f, 0f, mad) }
            STRONG -> { val w = ease(26.7f, 27.1f, t); a.peek(-.8f); a.face(.14f, .62f, .75f, .7f, w); a.arm(0, .08f, 1.05f, 1.0f, -.8f, 0f, w); a.arm(1, .16f, .95f, 1.0f, -.8f, 0f, w); a.roll.to = .14f * w; a.squash.to = .03f * sin(t * 13f) * w }
            else -> { a.peek(.8f); a.face(.10f, .2f, .95f, .1f); a.arm(1, .55f, 1.25f, .9f, -.2f) } }
        else { a.see(i, 14f, 3f, 14f); a.peek(1f, .5f); a.face(.17f, .45f, 1.12f, 0f); a.squash.to = .10f * jolt(t, STEP, .3f) - .12f * ease(29.45f, 29.6f, t); a.arm(0, .95f, 1.75f, .5f, .3f); a.arm(1, .95f, 1.75f, .5f, .3f); a.shiver(t, 1f) } }

    /** Art. */
    private fun statue(a: Actor, i: Int, t: Float) { val dark = during(t, 30.15f, 31.5f, .08f); val day = t > DAY; val look = if (day) ease(RUMBLE + .1f, RUMBLE + .2f, t) else 0f; a.bow.to = 0f; a.roll.to = 0f; a.lean.to = 0f; a.nod.to = 0f; a.twist.to = 0f; if (i == NERD) a.squash.to = .15f else a.squash.to = 0f
        when (i) {
            BOSS -> { a.stand(PX, PTOP + .36f, PZ + .12f, -.05f); a.arm(0, .62f, .82f, .35f, 4.0f); a.arm(1, 1.0f, 2.55f, .35f, .15f); a.nod.to = -.14f; a.yaw.to = .15f; a.face(.05f, -.1f, .55f, .6f); a.lean.to = .04f }
            NERD -> { a.stand(-1.45f, FLOOR, PZ + .1f, .16f); a.arm(0, -.12f, 1.35f, 1.12f, -.35f, .2f); a.arm(1, .05f, .82f, .95f, 4.4f, .1f); a.nod.to = .10f; a.bow.to = .10f; a.roll.to = .10f; a.face(.05f, .1f, .5f, .1f) }
            STRONG -> { val weak = dark + ease(DAY, 35f, t) * .7f; val q = sin(t * 43f) * .05f * weak; a.stand(3.25f, FLOOR, PZ + .3f, -.14f); a.arm(0, 1.20f, 2.30f + q, .25f, .1f); a.arm(1, 1.20f, 2.30f - q, .25f, .1f); a.face(.02f, -.1f, .8f, .5f); a.squash.to = -.04f - .05f * weak; a.roll.to = q * .3f; a.face(.10f, .5f, .95f, .1f, dark) }
            else -> { a.stand(-3.0f, FLOOR, PZ + 1.5f, .16f); a.arm(0, .98f, 2.35f, .10f, .2f); a.arm(1, .92f, 1.05f, .85f, 1.9f); a.twist.to = .16f; a.roll.to = .10f; a.lean.to = -.07f; a.face(.06f, .05f, .85f, .4f) } }
        a.gazeX.to = 0f; a.gazeY.to = 0f
        // While the torch is elsewhere only eyes move, after it
        if (dark > 0) { a.gazeX.to = mix(0f, if (i == STRONG) -.4f else if (t < 30.9f) -.9f else .8f, dark); for (k in 0..1) a.lid[k].to = 1.05f }
        if (day) { val say = during(t, 32.85f, 34.25f, .1f); if (i == HUNGRY) { a.gazeX.to = .8f * sin(t * 2.6f) * say; a.face(.10f, .4f, 1f, .5f, say); a.squash.to = .05f * sin(t * 38f) * during(t, RUMBLE, 34.85f, .04f); a.face(.14f, .5f, 1.1f, .2f, look) } else { a.gazeX.to = -.95f * look; a.yaw.to = mix(a.yaw.to, -.38f, look); a.face(.12f, if (i == BOSS) -.4f else .2f, 1.1f, .3f, look) } } }

    // ---- the picture ----
    override fun picture(f: Frame, t: Float) { val s = shot(t)
        for (i in 0..3) { let(i, t); val a = cast[i]; a.pose(); val b = a.bones
            if (t < WHITE || i == BOSS && t > POSE) for (k in 0..1) b.move(B.FOOT + k, 0f, if (i == BOSS) -.34f else -.24f, 0f)
            if (s == 0) for (k in 0..1) b.size(B.FOOT + k, 0f)
            // The other sock goes on while nobody looks
            val w = if (t < WHITE) 0f else 1f; val from = own[i]; val to = a.paints
            for (k in from.indices) { val p = k / 12; val c = k % 12; to[k] = if (w == 0f || p == P.EYE || p == P.MOUTH || p == P.TONGUE || p == P.TOOTH || i == BOSS && p == P.TRIM) from[k] else when (c) { 0 -> .80f; 1 -> .76f; 2 -> .72f; 3 -> .75f; 4, 5, 6 -> .62f; 7 -> if (from[k] == Pattern.KNIT) Pattern.KNIT else 0f; 8 -> .45f; 9 -> 0f; 10 -> .16f; else -> .03f } }
            val g = B.GEAR + 5; when (i) { NERD -> { b.move(g, -.05f, 1.02f, -.05f); b.turnZ(g, .10f); b.turnY(g, if (t < WHITE) t * 3.1f else .5f) }
                STRONG -> { b.move(g, .10f, .99f, 0f); b.turnZ(g, -.14f) }
                HUNGRY -> { val dong = jolt(t, CLACK, .4f) + jolt(t, FLING, .4f); b.move(g, 0f, .72f + .16f * dong, -.05f); b.turnX(g, -.10f); b.turnZ(g, .06f + .16f * dong * sin(t * 45f)) } } }
        f.sky(0, 0xFF0B1440.toInt(), .8f, 1f); f.sky(1, 0xFF1C3A8E.toInt(), .8f, .8f); f.sky(2, 0xFF0A0F30.toInt(), .5f, .9f); f.sky(5, 0xFF3A5AB0.toInt(), .5f, .6f); f.sky(6, 0xFF6A4AB0.toInt(), .45f, .5f); f.sun(-.4f, .8f, -.5f, .02f, 0xFFFFE2B0.toInt(), 0f, 0f)
        if (s == 22) { f.sky(0, 0xFF58B4F0.toInt(), 1.1f, 0f); f.sky(1, 0xFFCFEFFF.toInt(), 1.2f, .8f) }
        camera(f, t, s); lights(f, t, s); house(t, s); gear(t, s); air(f, t, s)
        if (t < .25f) f.fade = 1 - ease(0f, .25f, t); if (t > 35.94f) f.fade = ease(35.94f, 36.12f, t); if (t in WHITE - .25f..26.2f) f.flash = if (t < WHITE) ease(WHITE - .25f, WHITE - .02f, t) else 1 - ease(WHITE + .02f, 25.75f, t)
        if (s == 22) f.flash = max(.85f * jolt(t, DAY, .30f), max(.7f * jolt(t, 34.92f, .2f), max(.45f * jolt(t, 32.72f, .15f), .7f * jolt(t, 35.2f, .2f)))) }

    private fun camera(f: Frame, t: Float, s: Int) { when (s) {
        0 -> { val u = rush(0f, 1.5f, t); f.look(.0f, 2.2f, 3.2f, -.1f, 16f, -3.6f, .42f); f.to(u, 0f, 4.2f, 2.4f, -.1f, 16f, -4.9f, .33f); f.hand(t, .006f) }
        1 -> { val u = ease(2.1f, 2.7f, t); f.look(.4f, 5.6f, 13.5f, -.2f, 5.4f, 0f, .29f); f.to(u, .2f, 5.5f, 14.6f, -.2f, 5.0f, 0f, .30f); f.hand(t, .005f); f.shake(t, .008f * (jolt(t, 1.98f, .2f) + jolt(t, 2.6f, .2f))); f.blur = .008f }
        2 -> { val u = ease(2.95f, 4.9f, t); f.look(-.7f, 5.5f, 8.0f, -1.30f, 5.80f, 0f, .24f); f.to(u, -1.1f, 5.6f, 7.0f, -1.30f, 5.82f, 0f, .235f); f.hand(t, .008f); f.blur = .018f }
        3 -> { val u = ease(4.87f, 6.7f, t); f.look(1.5f, 6.0f, 8.0f, .55f, 5.55f, 0f, .27f); f.to(u, 1.0f, 5.9f, 7.2f, .45f, 5.55f, 0f, .26f); f.hand(t, .008f); f.blur = .018f }
        4 -> { val u = ease(BEEP, 7.3f, t); f.look(1.5f, 6.8f, 19f, 0f, 4.8f, 0f, .36f); f.to(u, -.5f, 3.2f, 15.5f, 0f, 4.6f, 0f, .36f); f.hand(t, .006f) }
        5 -> { val u = ease(7.22f, 8.95f, t); f.look(4.2f, 5.2f, 10.5f, 2.6f, 5.75f, 0f, .28f); f.to(u, 3.7f, 5.3f, 9.2f, 2.8f, 5.8f, 0f, .265f); f.hand(t, .010f); f.blur = .016f }
        6 -> { val u = ease(9.3f, 10.9f, t); f.look(-3.9f, 5.1f, 9.4f, -2.7f, 5.35f, 0f, .27f); f.to(u, -3.5f, 5.1f, 8.4f, -3.0f, 5.35f, 0f, .26f); f.hand(t, .008f); f.shake(t, .010f * during(t, GROWL, 9.35f, .04f)); f.blur = .016f }
        7 -> { val u = rush(10.98f, 11.4f, t); f.look(-1.0f, 5.5f, 7.0f, -1.35f, 5.95f, 0f, .24f); f.to(u, -1.2f, 5.5f, 5.9f, -1.38f, 5.95f, 0f, .24f); f.tilt = .06f; f.hand(t, .012f); f.blur = .018f }
        8 -> { val u = rush(12.22f, 12.6f, t); f.look(.8f, 5.5f, 7.2f, .45f, 5.75f, 0f, .25f); f.to(u, .6f, 5.5f, 6.2f, .42f, 5.75f, 0f, .25f); f.tilt = -.08f; f.hand(t, .014f); f.blur = .018f }
        9 -> { val u = rush(13.47f, 13.85f, t); f.look(2.2f, 4.6f, 9.0f, 2.8f, 5.9f, 0f, .27f); f.to(u, 2.3f, 4.6f, 7.6f, 2.9f, 5.9f, 0f, .27f); f.tilt = .10f; f.hand(t, .016f); f.shake(t, .010f * during(t, 13.65f, 14.6f, .05f)); f.blur = .016f }
        10 -> { val u = ease(14.8f, 16.4f, t); val x = HX[HUNGRY] + (HeistSet.TOP - 5.4f) * sin(ang(HUNGRY, t)) * .97f; f.look(x + .3f, 5.0f, 7.6f, x, 5.55f, 0f, .27f); f.to(u, x + .1f, 5.35f, 5.2f, x, 5.55f, 0f, .27f); f.tilt = -.05f; f.shake(t, .008f + .016f * u); f.blur = .016f; f.blast = .035f * during(t, 15.1f, 16.6f, .1f) }
        11 -> { f.look(-1.4f, 5.4f, 17.5f, -1.4f, 5.5f, 0f, .30f); f.hand(t, .003f); f.shake(t, .02f * jolt(t, CLACK, .25f)); f.blur = .006f }
        12 -> { val u = ease(17.72f, 18.9f, t); f.look(-1.0f, 5.5f, 9.4f, -1.0f, 5.7f, 0f, .27f); f.to(u, -1.2f, 5.6f, 8.0f, -1.2f, 5.8f, 0f, .235f); f.shake(t, .02f * jolt(t, CLICK, .25f)); f.hand(t, .006f); f.blur = .012f }
        13 -> { val u = ease(FLING, 19.9f, t); f.look(-.1f, 5.4f, 11.0f, 1.2f, 5.7f, 0f, .30f); f.to(u, -.6f, 5.5f, 13.0f, 4.1f, 6.0f, -.6f, .33f); f.shake(t, .02f * jolt(t, FLING, .25f) + .035f * jolt(t, BONK, .3f)); f.hand(t, .006f); f.blur = .006f }
        14 -> { val u = ease(20.2f, 21.7f, t); f.look(7.6f, 5.6f, 11.5f, 8.7f, 6.2f, 0f, .30f); f.to(u, 7.8f, 5.7f, 10.6f, 8.6f, 6.25f, 0f, .29f); f.shake(t, .004f * ease(21.0f, 21.8f, t)); f.hand(t, .006f); f.blur = .008f }
        15 -> { val u = ease(CRASH, 23f, t); f.look(4.5f, 5.2f, 21f, 5.2f, 5.0f, -2f, .34f); f.to(u, 1.0f, 5.2f, 21f, -.8f, 4.8f, -2f, .36f); f.shake(t, .006f + .03f * jolt(t, 21.95f, .3f) + .02f * (jolt(t, 22.6f, .2f) + jolt(t, 22.8f, .2f))) }
        16 -> { val u = ease(22.95f, 24.35f, t); f.look(-2.6f, 4.6f, 9.6f, -2.9f, 5.7f, 0f, .30f); f.to(u, -2.7f, 4.6f, 8.6f, -2.9f, 5.75f, 0f, .30f); f.shake(t, .010f); f.hand(t, .01f); f.blur = .012f }
        17 -> { f.look(0f, 1.3f, 14.5f, -.2f, 4.6f, 0f, .42f); f.shake(t, .03f) }
        18 -> { val u = ease(25.85f, 26.6f, t); f.look(.9f, 3.3f, 15.5f, .9f, 3.0f, 3f, .30f); f.to(u, .35f, 3.8f, 11.6f, .42f, 3.72f, 3f, .195f); f.hand(t, .004f); f.blur = .008f }
        19 -> { val u = rush(27.72f, 28.1f, t); f.look(1.5f, 2.9f, 11.4f, 1.7f, 2.9f, 3f, .29f); f.to(u, 1.4f, 2.8f, 9.9f, 1.75f, 3.0f, 3f, .28f); f.tilt = .05f; f.hand(t, .010f); f.blur = .012f }
        20 -> { f.look(.6f, 3.4f, 15.5f, .7f, 3.0f, 3f, .30f); f.hand(t, .006f); f.shake(t, .014f * (jolt(t, STEP, .2f) + jolt(t, 29.3f, .2f))); f.blur = .006f }
        21 -> { val u = ease(30.0f, 30.4f, t) * (1 - ease(31.5f, 31.8f, t)); f.look(.2f, 3.3f, 18.0f, .1f, 3.45f, PZ, .30f); f.to(u, 1.5f, 3.1f, 16.2f, 1.1f, 3.3f, PZ, .285f); f.hand(t, .004f); f.blur = .008f }
        else -> { val u = ease(DAY, 34f, t); f.look(.3f, 3.6f, 23f, .1f, 3.7f, PZ, .33f); f.to(u, -1.8f, 3.2f, 18.5f, -1.35f, 3.15f, PZ, .245f); f.to(ease(34.3f, 35.05f, t), .2f, 3.6f, 20.5f, .0f, 3.55f, PZ, .31f); f.hand(t, .003f); f.blur = .006f }
    } }

    /** Where the guard's torch looks: in from the right, over all of them, away to the left; and back, because something creaked. */
    private fun torch(t: Float) = mix(mix(15f, -13f, ease(29.55f, 30.3f, t)), mix(3.6f, .2f, ease(31.75f, 32.1f, t)), ease(31.35f, 31.62f, t))

    private fun lights(f: Frame, t: Float, s: Int) { val wide = s == 4 || s == 11 || s == 15 || s == 13 || s == 1
        if (s == 0) { f.key(1.5f, 1f, 9f, 0f, 16f, -4f, 7f, 0xFFFFD9A0.toInt(), .75f); f.rim(4, -.6f, .6f, -.7f, 0xFFBFD4FF.toInt(), 5f, 1.5f); f.rim(6, .6f, .6f, -.7f, 0xFFBFD4FF.toInt(), 5f, 1.5f); f.soft(0xFF7F9BFF.toInt(), .35f, 0xFFFFC06A.toInt(), .22f, 0f, -.6f, .8f, 0xFF6A7BFF.toInt(), .15f); return }
        if (s == 22) { f.key(-1.5f, 27f, 15f, .4f, 2.5f, PZ, 8.5f, 0xFFFFEBC8.toInt(), 1.5f); f.rim(4, -.9f, .4f, -.5f, 0xFFBFE8FF.toInt(), 1.0f, 2f); f.rim(6, .9f, .4f, -.5f, 0xFFFFD9A0.toInt(), 2.0f, 2f); f.soft(0xFFD9EEFF.toInt(), .34f, 0xFFFFD9B0.toInt(), .16f, .2f, .2f, .9f, 0xFFFFFFFF.toInt(), .05f) }
        else if (s == 21) { val x = torch(t); f.key(-1.5f, 3.2f, 24f, x, 3.4f + .25f * sin(t * 3f), PZ, 3.4f, 0xFFFFF2CC.toInt(), 1.75f, 1.25f); f.rim(4, -.9f, .45f, -.5f, 0xFF4FA8FF.toInt(), 2.8f, 1.8f); f.rim(6, .9f, .45f, -.5f, 0xFF8A6BFF.toInt(), 2.6f, 1.8f); f.soft(0xFF6A86FF.toInt(), .42f, 0xFF4A5AC0.toInt(), .20f, .1f, .5f, .85f, 0xFF7FA0FF.toInt(), .34f) }
        else { val low = s >= 18; val red = if (t > BEEP && t < DROP) 1f else 0f
            if (low) f.key(-3f, 17f, 14f, .8f, 2.6f, 3.2f, 6f, 0xFFF2F0FF.toInt(), if (s == 20) 1.2f else 1.9f, 1.15f) else if (wide) f.key(-5f, 25f, 13f, if (s == 15) f.at[0] else if (s == 13) 2f else 0f, 4.5f, 0f, if (s == 1) 7f else 10f, 0xFFE6ECFF.toInt(), 1.9f, 1.05f) else f.key(f.at[0] - 4f, 20f, 13f, f.at[0], 5.4f, .2f, 5.5f, 0xFFF4F1FF.toInt(), 2.0f, 1.0f)
            f.rim(4, -.92f, .35f, -.45f, 0xFF35B0FF.toInt(), 2.8f, 1.8f); f.rim(6, .92f, .35f, -.45f, if (red > 0) 0xFFFF3A6A.toInt() else 0xFF9A6BFF.toInt(), 2.8f, 1.8f); f.soft(0xFF4A62E8.toInt(), if (low) .30f else .20f, 0xFFFFA84A.toInt(), if (low) .16f else .12f, .5f, .1f, .8f, 0xFF7A6BFF.toInt(), .14f)
            f.lamp(0, 0f, PTOP + 1.0f, PZ + if (low) .6f else .2f, if (low) 1.6f else 2.6f, 0xFFFFC24A.toInt(), if (low) .7f else if (s == 17) 0f else 1.6f); if (red > 0) f.lamp(1, f.at[0], 4.2f, 2.6f, 1.8f, LASER, .8f) }
        if (s >= 18) for (i in 0..3) { val b = cast[i].bones; f.ball(b.x(B.BODY, 0f, .55f, 0f), b.y(B.BODY, 0f, .55f, 0f), b.z(B.BODY, 0f, .55f, 0f), .8f * BIG[i]) }
        if (s in 1..20) f.fog(0xFF20308C.toInt(), .16f, 12f, .035f) else if (s == 22) f.fog(0xFFDCEBFF.toInt(), .5f, 24f, .010f) }

    private fun Bones.none(b: Int) = size(b, 0f)
    /** Something that falls from height [h] after [u] seconds, and bounces once. */
    private fun fall(h: Float, u: Float): Float { if (u <= 0) return h; val g = 15f; val hit = kotlin.math.sqrt(2 * h / g); return if (u < hit) h - g / 2 * u * u else { val w = u - hit; max(0f, 3.2f * w - g / 2 * w * w) } }
    /** When column [i] starts to lean, from the right to the left. */
    private fun lean(i: Int) = TOPPLE + .11f * i

    /** The hall, and how it comes down. */
    private fun house(t: Float, s: Int) { val day = s == 22; val ruin = t > WHITE && !day
        moon.seen = s == 0; val m = moon.bones; m.reset(0); m.move(0, -1.5f, 82f, -40f); m.size(0, 21f)
        hall.seen = true; hall.bones.reset(0); columns.seen = s != 0; pictures.seen = s != 0; clock.seen = s != 0
        val c = columns.bones; for (i in 0..5) { val x = HeistSet.COLUMNS[i]; val v = 6 + i; c.reset(i); c.move(i, x, 0f, HeistSet.CZ); c.reset(v); c.move(v, x, HeistSet.CTALL, HeistSet.CZ)
            if (!day && t > lean(i) - .6f) { val u = t - lean(i); val a = 1.36f * drop(0f, .62f, u) - .06f * jolt(u, .62f, .3f) * abs(sin((u - .62f) * 16f)) + .012f * sin(t * 40f) * ease(-.6f, 0f, u); c.move(i, -.9f, 0f, 0f); c.turnZ(i, a); c.move(i, .9f, 0f, 0f)
                val w = u - .12f; if (w > 0) { val h = fall(HeistSet.CTALL, w); c.reset(v); c.move(v, x - 5.5f * min(w, 1.0f), h + .4f, HeistSet.CZ + 2.4f * min(w, 1f)); c.turnZ(v, 5f * w); c.turnX(v, 2f * w); if (w > .94f) c.none(v) } } }
        // The old faces have seen many come and go
        val p = pictures.bones; val sx = when (s) { 2, 7 -> -1f; 3, 8, 13 -> 1f; 5, 9 -> 3f; 6, 10, 16 -> -3.5f; 11 -> HX[HUNGRY] - 4f; 14, 15 -> 9f; 21 -> torch(t); else -> 0f }
        for (i in 0..4) { p.reset(i); p.move(i, HeistSet.PICTURES[i], HeistSet.PY, HeistSet.BACK + .12f); val hit = lean(4 - i) + .5f; val a = if (day) (if (i % 2 == 0) .05f else -.03f) else .30f * (if (i % 2 == 0) 1 else -1) * spring(hit, hit + .4f, t) + .03f * sin(t * 45f) * during(t, 15.2f, 16.6f, .2f); p.move(i, 0f, 1.6f, 0f); p.turnZ(i, a); p.move(i, 0f, -1.6f, 0f)
            p.copy(i, 5 + i); p.move(5 + i, ((sx - HeistSet.PICTURES[i]) * .02f).coerceIn(-.07f, .07f), if (s > 17) -.03f else 0f, 0f) }
        val k = clock.bones; k.reset(0); k.move(0, 0f, 10.6f, HeistSet.BACK + .15f); if (ruin) k.turnZ(0, -.25f); for (b in 1..3) k.copy(0, b); k.turnZ(1, if (day) 1.9f else -.1f); k.turnZ(2, if (day) 2.6f else -t * .105f - .6f); k.turnZ(3, .20f * sin(t * PI.toFloat() * 2f / 1f * .5f))
        // The dinosaur: one arm short from the moment he is hugged, then in twelve pieces
        rex.seen = s in 1..20 || s == 21; val r = rex.bones; val near = ease(BONK - .02f, BONK + .06f, t); val shaky = ease(20.9f, CRASH, t)
        for (b in 0..11) { val x = HeistSet.REX[b * 2]; val y = HeistSet.REX[b * 2 + 1]; r.reset(b); val u = t - CRASH - .035f * LATER[b]
            if (u <= 0) { val w = (.03f * jolt(t, BONK, .7f) * sin((t - BONK) * 24f) + .014f * shaky * sin(t * 37f + b)) * (y * .25f); r.move(b, RX + x + w * 2, y, RZ + w); if (b <= 1) { r.turnY(b, -.55f * near); r.turnZ(b, .10f * near) }; if (b == 1) r.turnZ(1, .10f + .32f * near + .05f * sin(t * 33f) * shaky) }
            else { val d = min(u, 1.1f); r.move(b, RX + x + (luck(b * 3f) - .62f) * 5f * d, fall(y - .35f, u) + .35f, RZ + (luck(b * 5f) - .2f) * 3.5f * d); r.turnZ(b, (luck(b * 7f) - .3f) * 5f * d); r.turnX(b, (luck(b * 9f) - .5f) * 2f * d)
                if (b == 0) { r.reset(0); val q = min(1f, u / .42f); if (q < 1) { r.move(0, mix(RX + x, 9.9f, q), mix(y, 5.2f, q) + 1.6f * sin(q * 3.14f), mix(RZ, HeistSet.CZ + .9f, q)); r.turnZ(0, 5f * q) } else { val e = u - .42f; r.move(0, 9.9f - 1.5f * min(e, 1f), fall(5f, e) + .45f, HeistSet.CZ + .9f + 2f * min(1f, e)); r.turnZ(0, 5f + 2f * min(e, 1f)) } } } }
        if (t > BONK) { val b = strong.bones; val h = B.HAND + 1; if (t < 22.4f) { r.reset(11); r.move(11, b.x(h, 0f, .30f, .1f), b.y(h, 0f, .30f, .1f), b.z(h, 0f, .30f, .1f)); r.turnZ(11, .6f + .2f * sin(t * 5f)); r.size(11, 1.25f) } }
        if (s >= 21) { val b = strong.bones; r.reset(0); val h = B.HAND; r.move(0, (b.x(h, 0f, .3f, 0f) + b.x(h + 1, 0f, .3f, 0f)) / 2 - .1f, (b.y(h, 0f, .3f, 0f) + b.y(h + 1, 0f, .3f, 0f)) / 2 + .55f, (b.z(h, 0f, .3f, 0f) + b.z(h + 1, 0f, .3f, 0f)) / 2); r.move(0, .40f, 0f, 0f); r.turnY(0, .75f); r.size(0, 1.18f); r.turnZ(0, (b.y(h + 1, 0f, .3f, 0f) - b.y(h, 0f, .3f, 0f)) * .3f); if (day) { rex.seen = true; for (b2 in 1..11) r.none(b2) } }
        // The treasure
        shrine.seen = s != 0; val q = shrine.bones; for (b in 0..3) q.reset(b); q.move(0, 0f, 0f, PZ); q.move(1, if (t > POSE) PX else 0f, PTOP, PZ); q.move(2, .3f, .72f, PZ + 5.3f); if (!day) q.none(2)
        // The cloth goes with the glass
        if (t < 26f && s != 17) { val c2 = rush(25.12f, 25.6f, t); q.move(3, -2.6f * c2, PTOP + .10f + 1.5f * sin(c2 * 3.1f) - 1.9f * c2 * c2, PZ - 1.2f * c2); q.turnZ(3, 1.9f * c2); q.size(3, .92f) } else q.none(3)
        val j = jars.bones; for (b in 0..1) j.reset(b); jars.seen = s in 1..18 || day; if (day) { j.move(1, .1f, FLOOR, PZ); j.size(1, 5.0f, 3.9f, 4.2f) } else j.none(1)
        val roll = drop(25.35f, 25.8f, t); if (t < 25.82f && s != 17) { j.move(0, -1.6f * ease(25.2f, 25.6f, t), PTOP + .02f - 2.2f * roll, PZ); j.turnZ(0, 1.8f * ease(25.25f, 25.75f, t) + .02f * sin(t * 50f) * during(t, 15.2f, 16.6f, .1f)); j.size(0, .72f, .95f, .72f) } else j.none(0)
        guests.seen = day; val g = guests.bones; for (b in 0..6) g.reset(b); if (day) { g.move(0, .4f, 0f, PZ + 6.8f); for (b in 1..5) { val x = GUESTX[b - 1]; g.move(b, x + .1f * sin(t * 1.3f + b), 1.35f + .10f * luck(b * 3f) + .05f * abs(sin(t * 2.1f + b * 2)), PZ + 9.6f + .4f * luck(b * 5f)); g.turnZ(b, .08f * sin(t * 1.1f + b)); g.size(b, .82f) } } }

    /** Ropes, rays, and what they have in their hands. */
    private fun gear(t: Float, s: Int) { val r = ropes.bones; ropes.seen = t < WHITE
        for (i in 0..3) { r.reset(i); val k = BIG[i]
            if (s == 0) { r.move(i, HX[i] * .75f, 15f - 11.5f * drop(.95f + .07f * i, 1.45f + .07f * i, t) + 2f, -1.8f); continue }
            val x = hang.x(i, 0f, 1.12f * k, -.70f * k); val y = hang.y(i, 0f, 1.12f * k, -.70f * k); val z = hang.z(i, 0f, 1.12f * k, -.70f * k); r.move(i, x, y, z); if (t < DROP) { r.turnZ(i, atan2(x - HX[i], HeistSet.TOP - y)); r.turnX(i, .06f) } else r.turnZ(i, .3f * sin(t * 9f + i)) }
        lasers.seen = t > BEEP && t < DROP + .1f; val l = lasers.bones; if (lasers.seen) for (b in 0 until HeistSet.BEAMS) { val o = b * 4; val u = rush(BEEP + .03f * b, BEEP + .03f * b + .16f, t); val left = b % 2 == 0; val x0 = if (left) -HeistSet.WIDE else HeistSet.WIDE; l.reset(b); val on = u > 0 && !(t > CRASH && sin(t * 31f + b * 5) > .75f)
            if (on) { val y0 = RAYS[o + if (left) 0 else 2]; val z0 = RAYS[o + if (left) 1 else 3]; val y1 = RAYS[o + if (left) 2 else 0]; val z1 = RAYS[o + if (left) 3 else 1]; l.reach(b, x0, y0, z0, mix(x0, -x0, u), mix(y0, y1, u), mix(z0, z1, u)) } else l.none(b) }
        // The sandwich: whole, then in six
        val g = things.bones; things.seen = s != 0; val h = hungry.bones; for (b in 0..5) { g.reset(b); val lift = b * .105f - .12f + if (b == 5) .05f else 0f
            if (t < 23.02f) { val both = t < 17.3f || t > 20.2f; val x = if (both) (h.x(B.HAND, 0f, .3f, 0f) + h.x(B.HAND + 1, 0f, .3f, 0f)) / 2 else h.x(B.HAND + 1, 0f, .4f, .1f); val y = if (both) (h.y(B.HAND, 0f, .3f, 0f) + h.y(B.HAND + 1, 0f, .3f, 0f)) / 2 else h.y(B.HAND + 1, 0f, .4f, .1f); val z = if (both) (h.z(B.HAND, 0f, .3f, 0f) + h.z(B.HAND + 1, 0f, .3f, 0f)) / 2 + .18f else h.z(B.HAND + 1, 0f, .4f, .1f)
                val loud = during(t, 15f, 17.3f, .15f); g.move(b, x, y + lift, z); g.turnX(b, .28f); g.size(b, .92f); if (loud > 0) { g.reset(b); g.move(b, mix(x, h.x(B.HAND, 0f, .35f, .1f), loud), mix(y, h.y(B.HAND, 0f, .35f, .1f), loud) + lift, mix(z, h.z(B.HAND, 0f, .35f, .1f), loud)); g.turnX(b, .28f); g.size(b, .92f) } }
            else if (t < WHITE) { val u = t - 23.02f; val e = rush(0f, 1.5f, u); g.move(b, -3.1f + 1.6f * e + (luck(b * 3f) - .5f) * 1.6f * e, 4.55f + lift + (1.6f + .55f * b) * e * .55f - .7f * u * u, 1.8f + .5f * e); g.turnZ(b, (luck(b * 5f) - .5f) * 3.4f * e); g.turnX(b, .3f + (luck(b * 7f) - .3f) * 3f * e); g.size(b, .92f) }
            else if (t >= POSE && b == 5) { g.move(5, h.x(B.HAND, 0f, .42f, 0f), h.y(B.HAND, 0f, .42f, 0f), h.z(B.HAND, 0f, .42f, .05f)); g.turnZ(5, .9f); g.turnX(5, 1.1f) } else g.none(b) }
        val n = nerd.bones; for (b in 6..8) g.reset(b); if (t < 17.3f && t > 2.95f && s != 8 && s != 9 && s != 10) { g.move(6, (n.x(B.HAND, 0f, .25f, 0f) + n.x(B.HAND + 1, 0f, .25f, 0f)) / 2, n.y(B.HAND + 1, 0f, .30f, 0f), n.z(B.HAND + 1, 0f, .25f, 0f) + .22f); g.turnX(6, -.35f); g.turnZ(6, .05f * sin(t * 5f)); g.copy(6, 7); g.move(7, .22f, .72f, 0f); g.size(7, if (t > BEEP) 1.5f else .8f + .5f * max(0f, sin(t * 14f))) } else { g.none(6); g.none(7) }
        val b = strong.bones; val hug = t > 2.95f && t < 13.55f || t in 16.7f..17.3f || t in CRASH..WHITE; if (hug) { g.with(8, b, B.BODY); g.move(8, .10f, .74f, .98f); g.turnZ(8, .16f + .05f * sin(t * 4f)); g.size(8, 1.02f) } else g.none(8)
        // The most precious thing in the world
        val k = sock.bones; sock.seen = s != 0; k.reset(0); k.reset(1); val o = boss.bones; val take = ease(25.98f, 26.15f, t)
        if (t < POSE) { k.none(1); val hx = o.x(B.HAND + 1, 0f, .30f, .1f); val hy = o.y(B.HAND + 1, 0f, .30f, .1f); val hz = o.z(B.HAND + 1, 0f, .30f, .12f); if (t < WHITE) k.none(0); k.move(0, mix(.42f, hx, take), mix(PTOP + .34f, hy + .10f, take), mix(PZ, hz, take)); k.turnZ(0, mix(-1.35f, .12f + .10f * sin(t * 4f), take)); k.turnX(0, mix(-.55f, 0f, take)); k.size(0, mix(.82f, .95f, take)); k.bend[0] = .10f * sin(t * 4f - 1) * take } else { k.none(0); k.with(1, o, B.FOOT + 1) } }

    private fun air(f: Frame, t: Float, s: Int) { val q = f.puffs
        fun stars(at: Float, x: Float, y: Float, z: Float, k: Float, c: Int) { val u = t - at; if (u in 0f..0.35f) for (i in 0 until 10) { val a = i * .628f + at; val r = (.5f + 2f * rush(0f, .3f, u)) * k; q.add(Puffs.STREAK, x + cos(a) * r, y + sin(a) * r, z, .05f * k, c, 5f, 1 - u / .35f, 0f, .3f, cos(a) * .7f * k, sin(a) * .7f * k, 0f) } }
        fun cloud(at: Float, x: Float, y: Float, z: Float, k: Float, n: Int, len: Float) { val u = t - at; if (u > 0 && u < len) for (i in 0 until n) { val a = i * 2.4f; val r = luck(i * 2f + at); val d = (.4f + 2.6f * r) * rush(0f, len * .8f, u) * k; q.add(Puffs.SMOKE, x + cos(a) * d, y + (.3f + 1.6f * luck(i + 5f)) * rush(0f, len, u) * k, z + sin(a) * d * .6f, (.45f + 1.1f * rush(0f, len, u)) * k, DUST, if (at > 29f) .5f else 1f, .8f * (1 - u / len) * ease(0f, .05f, u), luck(i + at), .35f) } }
        // Dust in the moonlight, and the treasure's own shine
        if (s in 1..20) { for (i in 0 until 22) { val x = (luck(i * 5f) - .5f) * 16f + drift(t * .3f, i * 1f); val y = 1f + luck(i * 5f + 1) * 9f + .4f * drift(t * .4f, i + 40f); q.add(Puffs.GLOW, x, y, -2f + luck(i * 5f + 2) * 9f, .035f + .035f * luck(i * 5f + 3), 0xFFBFD4FF.toInt(), 2.5f, .35f + .3f * sin(t * 1.6f + i * 9f)) }
            if (s < 17) q.add(Puffs.GLOW, 0f, PTOP + .55f, PZ - .3f, 1.5f + .08f * sin(t * 2.4f), 0xFFFFC24A.toInt(), 1.2f, .30f, soft = .9f) }
        // Where the first ray meets the wall of bread: toast
        if (t in 7.3f..13.4f) { val h = hungry.bones; val x = h.x(B.HAND, .0f, .3f, 0f) + .1f; val y = 4.68f; for (i in 0 until 7) { val u = (t * .9f + i / 7f) % 1f; q.add(Puffs.SMOKE, x - .25f + .15f * sin(u * 7f + i), y + .1f + .9f * u, 1.45f, .07f + .16f * u, 0xFFDCD6F0.toInt(), 1.1f, .5f * (1 - u) * ease(0f, .15f, u), luck(i + 3f), .5f) }; q.add(Puffs.GLOW, x - .12f, y, 1.5f, .22f + .05f * sin(t * 60f), 0xFFFF7A3A.toInt(), 4f, .9f, soft = .5f) }
        // A stomach, heard from outside
        fun rumble(at: Float, x: Float, y: Float, z: Float) { val u = t - at; for (k in 0..3) { val w = u - k * .13f; if (w in 0f..0.45f) q.add(Puffs.RING, x, y, z, .8f + 2.6f * w, 0xFFFFE2A0.toInt(), 1.8f, .8f * (1 - w / .45f), 0f, .10f) } }
        rumble(GROWL + .02f, HX[HUNGRY], HY[HUNGRY] + .65f, .9f); rumble(RUMBLE, -3.05f, FLOOR + .65f, PZ + 2.5f)
        // Shouts one can see: three small ones, and the big one
        fun shout(a: Float, b: Float, i: Int, k: Float) { if (t in a..b + .3f) { val h = cast[i].bones; val x = h.x(B.HEAD, 0f, 0f, 1f); val y = h.y(B.HEAD, 0f, 0f, 1f); val z = h.z(B.HEAD, 0f, 0f, 1f); for (n in 0 until 14) { val u = (t * 3.2f + n / 14f) % 1f; if (t - u / 3.2f < a || t - u / 3.2f > b) continue; val g = (n * 2.4f) % 6.28f; val d = (.9f + 2.6f * u) * k; q.add(Puffs.STREAK, x + cos(g) * d, y + sin(g) * d * .75f, z + .3f, .035f * k, 0xFFFFFFFF.toInt(), 2.4f, .75f * (1 - u) * ease(0f, .2f, u), 0f, .3f, cos(g) * .5f * k, sin(g) * .4f * k, .3f) } } }
        shout(11.2f, 12.0f, BOSS, .55f); shout(12.45f, 13.25f, NERD, .75f); shout(13.7f, 14.5f, STRONG, 1.0f); shout(15.05f, 16.5f, HUNGRY, 1.0f)
        // Knocks
        stars(CLACK, -2.35f, 5.7f, 1.0f, .8f, 0xFFFFF2C0.toInt()); stars(CLICK, 1.75f, 5.7f, 1.2f, .8f, 0xFFFFF2C0.toInt()); stars(FLING, -2.35f, 5.7f, 1.0f, .8f, 0xFFFFF2C0.toInt()); stars(BONK, 9.0f, 6.5f, 1.0f, 1.2f, 0xFFFFE9A0.toInt())
        // Down it comes
        if (t > CRASH && t < 25.2f) { cloud(22.35f, RX - 1f, .3f, RZ + 1f, 1.5f, 16, 1.6f); for (i in 0..5) cloud(lean(i) + .55f, HeistSet.COLUMNS[i] - 4f, .3f, HeistSet.CZ + 1.5f, 1.3f, 13, 1.5f)
            if (s >= 16) for (i in 0 until 26) { val u = ((t * .9f + luck(i * 2f)) % 1f); q.add(Puffs.STREAK, (luck(i * 3f) - .5f) * 16f, 12f - 11f * u * u, -3f + 7f * luck(i * 5f), .05f + .05f * luck(i + 1f), DUST, 1.2f, .8f, 0f, .3f, 0f, .5f, 0f) } }
        if (t in DROP + .1f..WHITE + .1f) { val u = t - DROP - .1f; for (i in 0 until 60) { val a = i * 2.4f; val r = luck(i * 3f); q.add(Puffs.SMOKE, cos(a) * (2f + 9f * r), .4f + 9f * luck(i + 5f) * u, sin(a) * 4f + 13f * u * luck(i + 2f), .8f + 4.5f * u, DUST, 1.3f, .85f * ease(0f, .1f, u), luck(i + 7f), .3f) } }
        // It settles, and goes on settling
        if (t in WHITE..STEP + .8f) for (i in 0 until 34) { val a = i * 2.4f; val u = t - WHITE; val r = 3.5f + 6f * luck(i * 3f); val k = 1 - ease(.6f + luck(i + 1f), 2.6f + 1.2f * luck(i + 1f), u); q.add(Puffs.SMOKE, cos(a) * (r + .5f * u), .4f + 3.2f * luck(i + 5f) * (1 - .25f * u).coerceAtLeast(.1f), PZ - 2.2f + sin(a) * r * .45f, 1.2f + .5f * u, DUST, 1.05f, .62f * k, luck(i + 7f), .5f) }
        // Tears of joy, on two faces
        fun weep(i: Int, a: Float, b: Float) { if (t in a..b) { val h = cast[i].bones; val f2 = Puppets.FACES[cast[i].kind]; for (n in 0 until 6) { val u = (t * 1.6f + n / 6f) % 1f; val e = if (n % 2 == 0) -1f else 1f; val x = e * (f2.eyeX + .16f + .35f * u); val y = f2.eyeY - .1f + .45f * u - 1.7f * u * u; q.add(Puffs.GLOW, h.x(B.HEAD, x, y, f2.d + .12f + .1f * u), h.y(B.HEAD, x, y, f2.d + .12f + .1f * u), h.z(B.HEAD, x, y, f2.d + .12f + .1f * u), .13f * BIG[i], 0xFF7FD8FF.toInt(), 2.4f, ease(0f, .1f, u) * (1 - u), soft = .05f) } } }
        weep(BOSS, 26.35f, 28.9f); weep(STRONG, 27.0f, 28.9f)
        if (t in 25.95f..28f) for (i in 0 until 10) { val a = i * .628f + t * .5f; val r = 1.0f + .25f * sin(t * 3f + i); q.add(Puffs.GLOW, .55f + cos(a) * r, 3.3f + sin(a) * r, 3.4f, .09f, 0xFFFFE08A.toInt(), 4f, .5f + .5f * sin(t * 9f + i * 2f)) }
        // Off they go: nothing but a swirl of dust
        cloud(29.48f, 0f, 1.2f, PZ + 1.0f, 2.0f, 24, .85f) }
}
