package com.flapjaw.game.stage

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

/** Follows [to] like something on a spring: [w] how fast (radians a second), [z] how soon it settles; below 1 it overshoots. */
class Spring(var x: Float, private val w: Float, private val z: Float) {
    var v = 0f; var to = x; private val home = x
    fun step(dt: Float) { v += (w * w * (to - x) - 2 * z * w * v) * dt; x += v * dt }
    fun jump(a: Float) { x = a; to = a; v = 0f }
    fun rewind() = jump(home)
}

/** One puppet acting. GL thread only. [step] moves time on, [pose] fills [bones]. */
class Actor(val color: Int, val kind: Int, private val seed: Int) {
    val bones = Bones(B.ALL + 2); val paints = Puppets.paints(kind, color); private val f = Puppets.FACES[kind]
    private val root = B.ALL; private val neck = B.ALL + 1
    companion object { private const val CATCH = .55f
        /** Opens the prize's mouth; [b] 0 is where it stands. */
        fun lid(b: Bones, open: Float) { b.copy(0, 1); b.move(1, 0f, 1.12f, -.46f); b.turnX(1, -.16f - .5f * open); b.move(1, 0f, -1.12f, .46f) } }

    var mood = Mood.IDLE; var open = -1f
    /** Where it stands: x, height of the ground, z; and how much of it is there, 0 = gone. */
    val x = Spring(0f, 7f, .85f); val floor = Spring(0f, 9f, .8f); val z = Spring(0f, 7f, .9f); val here = Spring(0f, 11f, .55f)
    var turned = 0f
    /** How fast the theatre moves past on the way to another room, 0 = standing. It runs along. */
    var rush = 0f
    /** Doesn't blink: for moments when nobody would, such as a shout in slow motion. */
    var awake = false
    private var t = seed * 1.37f; private var since = 0f

    // ---- for films (Director.kt): on every beat [play] has the last word on where all springs go
    var play: Play? = null; var part = 0; var clock = 0f
    /** Stands on part [onBone] of something else instead of the boards. */
    var on: Bones? = null; var onBone = 0
    var scale = 1f; var headOnly = false
    /** Pressed against something in front: 1 = not at all, .3 = flat as a pancake. */
    var flat = 1f
    /** Falling and rolling: turned about the belly. */
    var tipX = 0f; var tipZ = 0f
    /** Walking: where in the step it is, in radians, and how big the steps are. */
    var pace = 0f; var gait = 0f

    /** Alone on stage: arms may reach out further. */
    var alone = false
    private val all = ArrayList<Spring>(); private val springs by lazy { all.toTypedArray() }
    private fun s(x: Float, w: Float, z: Float) = Spring(x, w, z).also { all.add(it) }
    val squash = s(0f, 21f, .30f); val lean = s(0f, 9f, .55f); val bow = s(0f, 9f, .6f); val twist = s(0f, 8f, .6f)
    val yaw = s(0f, 11f, .55f); val nod = s(0f, 12f, .5f); val roll = s(0f, 9f, .5f); val puff = s(0f, 24f, .35f)
    val jaw = s(0f, 42f, .62f); private val tongue = s(0f, 26f, .4f)
    val gazeX = s(0f, 38f, .85f); val gazeY = s(0f, 38f, .85f)
    val lid = Array(2) { s(f.lid, 40f, .9f) }; val low = Array(2) { s(0f, 26f, .8f) }; private val tilt = s(0f, 18f, .8f); val big = s(1f, 24f, .45f)
    val browY = Array(2) { s(0f, 20f, .5f) }; val browA = s(0f, 18f, .55f)
    /** x (outwards), y, z of each hand, where its fingers point (0 up, a quarter turn outwards, half a turn down) and its nod. */
    val hand = Array(2) { i -> arrayOf(s(.92f, 10f, .5f), s(.55f, 10f, .5f), s(.25f, 10f, .6f), s(2.85f, 13f, .5f), s(0f, 13f, .6f)) }
    val foot = Array(2) { s(0f, 20f, .5f) }
    /** Loose things lag behind the head: sideways, back and forth, up and down. */
    private val lagX = s(0f, 15f, .20f); private val lagZ = s(0f, 13f, .22f); private val lagY = s(0f, 17f, .22f); val droop = s(0f, 7f, .5f)

    private var hop = 0f; private var hopV = 0f; private var crouch = 0f; private var power = 0f
    private var nextHop = 0f; private var nextBlink = 1f + seed * .4f; private var blink = 0f; private var nextLook = 0f; private var lookX = 0f; private var lookY = 0f
    /** Seconds since it was told to lift the prize; at [CATCH] that falls into its hands. */
    private var held = 0f
    private var poked = 0f; private var hx = 0f; private var hy = 0f; private var hz = 0f
    private val o = FloatArray(5)
    val height get() = hop

    private fun rnd(k: Float): Float { val a = sin(k * 12.9898f + seed * 78.233f) * 43758.547f; return a - floor(a) }
    private fun wave(hz: Float, more: Float = 0f) = sin((t * hz + more) * 2 * PI.toFloat())

    /** Comes on: falls from the flies. */
    fun drop(high: Float) { hop = high; hopV = 0f; here.x = .7f; here.to = 1f }
    fun leap(p: Float) { if (hop <= 0f && crouch <= 0f) { crouch = .11f; power = p } }
    /** Someone prodded it: a jump, eyes shut tight, a yelp. */
    fun poke() { poked = 1f; leap(4.4f); squash.v -= 5f; puff.v += 3f; roll.v += if (seed % 2 == 0) 5f else -5f }

    /** Back to before the first beat of a film. */
    fun rewind() { for (q in springs) q.rewind(); x.rewind(); floor.rewind(); z.rewind(); here.jump(1f); t = seed * 1.37f; since = 0f; hop = 0f; hopV = 0f; crouch = 0f; power = 0f; nextHop = 0f; nextBlink = 1f + seed * .4f; blink = 0f; nextLook = 0f; lookX = 0f; lookY = 0f; poked = 0f; tipX = 0f; tipZ = 0f; flat = 1f; gait = 0f; pace = 0f }
    /** After a cut: is where it should be, without swinging there. */
    fun settle() { for (n in 0..1) { tick(1 / 120f, false); for (q in springs) q.jump(q.to) } }

    /** Settles at once in the pose that says most, for phones with motion off and pages that need the power. */
    fun freeze() { here.jump(1f); x.jump(x.to); floor.jump(floor.to); z.jump(z.to); t = 2.05f + seed * .13f; since = 9f; held = 9f; hop = 0f; crouch = 0f; poked = 0f; blink = 0f; lookX = 0f; lookY = 0f; bust = false
        // Twice: first what the mood wants, then what that does to the loose things
        for (n in 0..1) { tick(0f, still = true); for (q in springs) { q.x = q.to; q.v = 0f } }
        if (mood == Mood.CHEER) hop = .22f + .12f * (seed % 3) }

    private var bust = false
    /** Only the head, holding still, mouth at height 0: for the sprites. The crown stays put so that eyes and jaw can be put together freely. */
    fun face(jawOpen: Float, look: Float, shut: Float) { bust = true; mood = Mood.IDLE; here.jump(1f); x.jump(0f); z.jump(0f); floor.jump(-1.24f - f.chin * .93f); for (q in springs) q.jump(0f)
        jaw.jump(jawOpen); tongue.jump(jawOpen); big.jump(1f); gazeX.jump(look); yaw.jump(.16f); roll.jump(-.03f); for (i in 0..1) { lid[i].jump(mix(f.lid, -.55f, shut)); low[i].jump(mix(.14f, .52f, shut)); browY[i].jump(.03f) }; browA.jump(f.brow) }

    fun step(dt: Float) { bust = headOnly; var left = dt.coerceIn(0f, .06f); while (left > 1e-4f) { val d = minOf(left, 1 / 120f); tick(d, false); left -= d } }

    private fun talk(): Float { // Bursts with rests, like the flat puppets
        val on = sin(t * 1.1f) + sin(t * 2.7f) > -.5f
        return if (on) abs(sin(t * 9.3f) * .75f + sin(t * 14.1f) * .3f).coerceAtMost(1f) else .02f
    }

    private fun tick(d: Float, still: Boolean) {
        if (!still) t += d; since += d; held = if (mood == Mood.LIFT) held + d else 0f
        x.step(d); floor.step(d); z.step(d); here.step(d)
        val breath = sin(t * 2.1f)
        // ---- what the mood wants ----
        var mouth = if (open >= 0) open else 0f; var smile = .18f; var lids = f.lid; var brow = 0f; var angle = f.brow; var gx = lookX; var gy = lookY; var eyes = 1f
        lean.to = wave(.13f) * .035f; bow.to = .02f + breath * .008f; twist.to = wave(.09f, .3f) * .10f; yaw.to = lookX * .30f; nod.to = -lookY * .12f + wave(.21f) * .02f; roll.to = wave(.11f, .7f) * .05f; droop.to = 0f
        for (i in 0..1) { val h = hand[i]; h[0].to = .93f; h[1].to = .52f + breath * .015f + wave(.17f, i * .4f) * .02f; h[2].to = .30f; h[3].to = 2.85f; h[4].to = -.25f; foot[i].to = 0f }
        fun put(i: Int, a: Float, b: Float, c: Float, lean: Float = 0f, tip: Float = 0f) { val h = hand[i]; h[0].to = a; h[1].to = b; h[2].to = c; h[3].to = lean; h[4].to = tip }
        val main = seed % 2; val other = 1 - main; val side = main * 2 - 1f
        when (mood) {
            Mood.IDLE -> if (open < 0) mouth = if (sin(t * .63f) > .86f) .10f else 0f
            Mood.TALK -> { if (open < 0) mouth = if (still) .72f else talk(); val g = sin(t * 2.3f); val k = sin(t * 1.37f)
                put(main, 1.12f + .10f * g, 1.02f + .24f * k, .72f, .75f + .3f * g, .1f); put(other, .98f, .62f + .12f * g, .55f, 1.9f, -.1f)
                nod.to += -mouth * .10f + .05f * g; roll.to += .07f * k; twist.to += .10f * g; brow = .05f + mouth * .07f; bow.to += .05f }
            Mood.WAVE -> { val s = if (still) .4f else sin(t * 9.5f); put(main, (if (alone) 1.52f else 1.32f) + .08f * s, 2.16f, .55f, -.10f + .55f * s, .1f); smile = .55f; roll.to = -side * .13f; lean.to += side * -.04f; brow = .08f; if (open < 0) mouth = .46f + .1f * wave(.5f); squash.to = 0f }
            Mood.CHEER -> { val s = if (still) 0f else sin(t * 11f + seed); put(0, 1.30f + .07f * s, 2.18f, .35f, .15f + .2f * s, 0f); put(1, 1.30f - .07f * s, 2.18f, .35f, .15f - .2f * s, 0f); smile = .8f; lids = 1.05f; brow = .13f; eyes = 1.05f; if (open < 0) mouth = .80f + .16f * wave(1.4f); nod.to = -.10f; gy = .2f
                if (!still && since > nextHop) { nextHop = since + .62f + .16f * rnd(floor(since * 3)); leap(3.3f + 1.7f * rnd(floor(since * 5))); twist.v += (rnd(since) - .5f) * 7 } }
            Mood.SULK -> { put(0, .30f, .74f, .80f, 4.3f, .2f); put(1, .27f, .60f, .84f, 4.3f, .2f); smile = 0f; lids = .40f; brow = -.05f; angle = -.36f; nod.to = .24f; bow.to = .13f; yaw.to = side * .32f; gx = -side * .75f; gy = -.12f; roll.to = side * .05f; droop.to = .55f; squash.to = -.045f + breath * .012f; if (open < 0) mouth = 0f }
            Mood.NERVOUS -> { val j = if (still) 0f else sin(t * 47f) * .010f; val q = if (still) 0f else sin(t * 6.1f) * .05f; put(0, .19f + q * .4f, 1.12f + q, 1.02f, -.5f, .25f); put(1, .19f - q * .4f, 1.12f - q, 1.02f, -.5f, .25f)
                x.x += j * .25f; roll.to = j * 2; lids = 1.06f; smile = 0f; angle = .42f; brow = .09f; eyes = 1.06f; if (open < 0) mouth = if (still) .16f else .10f + .07f * abs(sin(t * 24f)); bow.to = .06f; squash.to = -.035f; if (!still) gx = if (sin(t * 3.7f) + sin(t * 1.9f) > 0) .85f else -.85f; yaw.to = gx * .12f }
            Mood.LIFT -> { val got = held > CATCH; val s = if (still || !got) 0f else sin(t * 7f); if (!still && got && held - d <= CATCH) { squash.v -= 6f; puff.v += 3f }
                for (i in 0..1) if (got) put(i, .40f, 3.02f + .09f * s, .84f, .2f, -.9f) else put(i, .85f, 2.75f, .6f, .1f, -.3f)
                smile = .85f; lids = 1.05f; brow = .14f; eyes = 1.06f; if (open < 0) mouth = if (got) .78f + .16f * wave(1.3f) else .5f; gy = if (got) .25f else 1f; nod.to = if (got) -.03f else -.22f; lean.to = .07f * s * side; roll.to = -.06f * s * side
                if (!still && got && since > nextHop) { nextHop = since + .9f + .5f * rnd(floor(since * 3)); leap(2.4f + rnd(floor(since * 5))) } }
            Mood.LISTEN -> { put(main, 1.25f, 1.76f, .50f, -.40f, 0f); roll.to = -side * .19f; yaw.to = -side * .16f; bow.to = .05f; gx = -side * .5f; gy = .08f; brow = .09f; smile = .25f; lids = 1f; nod.to = .03f + .05f * sin(t * 1.7f).let { it * it * it }; if (open < 0) mouth = 0f; twist.to = side * .14f }
        }
        if (mood != Mood.SULK && mood != Mood.NERVOUS) squash.to = breath * .010f
        if (open > .05f && mood != Mood.CHEER) { brow += open * .06f; nod.to -= open * .06f }
        // ---- glancing and blinking ----
        if (!still) {
            nextLook -= d
            if (nextLook < 0 && play == null) { val r = rnd(t); nextLook = .5f + 2.3f * rnd(t + 1); if (r < .45f) { lookX = 0f; lookY = 0f } else { lookX = (rnd(t + 2) - .5f) * 1.7f; lookY = (rnd(t + 3) - .4f) * .7f } ; if (abs(lookX - gazeX.x) > .5f && blink <= 0 && rnd(t + 4) > .4f) blink = .13f }
            nextBlink -= d; if (nextBlink < 0) { blink = .15f; nextBlink = if (rnd(t + 5) > .8f) .28f else 1.4f + 3.4f * rnd(t + 6) }
            if (blink > 0) blink = if (awake) 0f else blink - d
            if (poked > 0) poked = max(0f, poked - d * 1.15f)
        } else { gx *= .6f; if (mood == Mood.IDLE) { gx = side * -.25f; gy = 0f } }
        val yelp = ease(.12f, .42f, poked)
        if (yelp > 0) { mouth = max(mouth, .92f * yelp); smile = mix(smile, 1f, yelp); brow = .14f; angle = .1f; for (i in 0..1) put(i, 1.32f, 1.75f, .5f, .7f, 0f) }
        if (rush != 0f) { twist.to = rush * .55f; yaw.to = rush * .25f; lean.to = -rush * .16f; gx = rush; mouth = max(mouth, .45f); brow = .10f; for (i in 0..1) put(i, 1.18f, 1.45f + .25f * sin(t * 17f + i * PI.toFloat()), .3f, .8f, 0f); if (hop <= 0f && crouch <= 0f) { crouch = .03f; power = 2.5f + .5f * rnd(floor(t * 4)) } }
        // ---- the hop: crouch, fly, land ----
        if (crouch > 0) { crouch -= d; squash.to = -.20f; if (crouch <= 0) { hopV = power; hop = .001f; squash.v += 4.6f } }
        if (hop > 0) { hopV -= 15.5f * d; hop += hopV * d; squash.to = (hopV * .018f).coerceIn(-.03f, .10f); for (i in 0..1) foot[i].to = .4f
            if (hop <= 0) { hop = 0f; squash.v += hopV * 1.05f; puff.v += hopV * .5f; hopV = 0f } }
        val shut = if (blink > 0) 1f else 0f
        for (i in 0..1) { lid[i].to = lids * (1 - shut) - shut * .55f - yelp * .9f; low[i].to = max(smile, mouth * .25f).coerceAtMost(.62f) * .75f + yelp * .5f + shut * .5f; browY[i].to = brow + if (kind == 7 && i == 1 && mood != Mood.SULK) .07f else 0f }
        browA.to = angle; big.to = eyes; gazeX.to = gx; gazeY.to = gy; jaw.to = mouth; tongue.to = mouth
        play?.act(part, this, clock)
        for (q in springs) q.step(d)
        jaw.x = jaw.x.coerceIn(-.02f, 1.12f)
        // ---- what the head's movement does to what hangs on it ----
        val nx = x.x * .8f - roll.x * 1.5f - lean.x * 2.4f + yaw.x * .25f; val ny = hop + squash.x * 1.3f; val nz = nod.x * 1.4f + bow.x * 2f - jaw.x * .10f
        lagX.to = nx; lagY.to = ny; lagZ.to = nz
        if (still) { lagX.jump(nx); lagY.jump(ny); lagZ.jump(nz) }
        hx = (lagX.x - nx).coerceIn(-.6f, .6f); hy = (lagY.x - ny).coerceIn(-.5f, .5f); hz = (lagZ.x - nz).coerceIn(-.5f, .5f)
    }

    fun pose() { val b = bones; b.bend.fill(0f)
        val sy = 1 + squash.x; val sx = 1 / sqrt(max(.4f, sy)); val k = max(.001f, here.x)
        b.reset(root); on?.let { System.arraycopy(it.m, onBone * 12, b.m, root * 12, 12) }; b.move(root, x.x, floor.x + hop, z.x); val w = k * scale / sqrt(flat); b.size(root, w, w, k * scale * flat); b.turnY(root, twist.x + turned); b.turnZ(root, lean.x)
        if (tipX != 0f || tipZ != 0f) { b.move(root, 0f, 1.5f, 0f); b.turnX(root, tipX); b.turnZ(root, tipZ); b.move(root, 0f, -1.5f, 0f) }
        b.copy(root, B.BODY); b.turnX(B.BODY, bow.x); b.size(B.BODY, sx, sy, sx)
        // The head sits on the body's bent back but keeps its own shape
        b.copy(root, neck); b.turnX(neck, bow.x); b.move(neck, 0f, 1.24f * sy, .02f); b.copy(neck, B.TIE); b.move(B.TIE, 0f, -1.24f, -.02f); b.turnZ(B.TIE, hx * .08f)
        b.turnY(neck, yaw.x); b.turnX(neck, nod.x); b.turnZ(neck, roll.x)
        val hs = 1 + squash.x * .55f + puff.x * .05f; val hw = 1 / sqrt(max(.4f, hs)); b.size(neck, hw, hs, hw); b.move(neck, 0f, f.chin * .93f, .06f)
        // The mouth opens both ways around the screws
        val gape = max(0f, jaw.x)
        b.copy(neck, B.HEAD); if (!bust) hinge(B.HEAD, -gape * .24f); b.copy(neck, B.JAW); hinge(B.JAW, jaw.x * if (bust) .55f else .46f)
        b.copy(B.JAW, B.TONGUE); b.turnX(B.TONGUE, -(tongue.x - jaw.x) * .5f - gape * .10f); b.move(B.TONGUE, 0f, gape * .02f, gape * .05f)
        for (i in 0..1) { val s = i * 2 - 1f; val e = B.EYE + i; val r = f.eye * big.x
            b.copy(B.HEAD, e); b.move(e, s * f.eyeX, f.eyeY, f.eyeZ); b.turnY(e, s * .10f); b.size(e, r)
            b.copy(e, B.LID + i); b.turnZ(B.LID + i, -s * browA.x * .5f); b.turnX(B.LID + i, -mix(-.62f, .98f, (lid[i].x + .55f) / 1.55f))
            b.copy(e, B.LOW + i); b.turnX(B.LOW + i, -mix(-1.25f, -.10f, low[i].x))
            b.turnY(e, gazeX.x * .52f - s * .15f); b.turnX(e, -gazeY.x * .45f)
            val w = B.BROW + i; val by = f.eyeY + f.eye * 1.30f + browY[i].x - max(0f, .8f - lid[i].x) * .03f
            b.copy(B.HEAD, w); b.move(w, s * (f.eyeX + .01f), by, f.front(f.eyeX, minOf(by, f.top * .93f)) + .02f); b.turnY(w, s * .30f); b.turnX(w, -.25f); b.turnZ(w, -s * browA.x)
            // Arms: hands go where the acting wants them, sleeves follow
            val h = hand[i]; val px = s * h[0].x; val py = h[1].x * sy; val pz = h[2].x; val ax = s * .47f * sx; val ay = 1.02f * sy; val az = .06f
            val a = B.ARM + i; b.copy(root, a); b.turnX(a, bow.x); b.copy(a, B.HAND + i); b.reach(a, ax, ay, az, px, py, pz)
            val dx = px - ax; val dy = py - ay; val dz = pz - az; val far = sqrt(dx * dx + dy * dy + dz * dz); val slack = max(0f, 1.02f - far) * .42f + .05f
            b.bend[a * 4 + 2] = slack * s * mix(-.6f, 1f, ease(-.5f, .1f, dy)); b.bend[a * 4 + 3] = -slack * .6f
            // Up past the head, not through it
            if (mood == Mood.LIFT) { b.bend[a * 4 + 2] = s * .62f * ease(1.6f, 2.8f, h[1].x); b.bend[a * 4 + 3] = .25f }
            val g = B.HAND + i; b.move(g, px, py, pz); b.turnZ(g, -s * h[3].x); b.turnY(g, s * -.75f * ease(2.1f, 2.75f, h[3].x) * ease(3.9f, 3.2f, h[3].x)); b.turnX(g, h[4].x)
            val q = B.FOOT + i; b.copy(root, q); val step = pace + i * PI.toFloat(); b.move(q, s * .33f, .125f + gait * .17f * max(0f, cos(step)), .16f + gait * .26f * sin(step)); b.turnX(q, foot[i].x); b.turnY(q, s * .16f) }
        for (i in 0..5) { val g = B.GEAR + i; if (!Puppets.pin(kind, i, o)) { b.copy(B.HEAD, g); continue }
            b.copy(B.HEAD, g); b.move(g, o[0], o[1], o[2]); b.turnZ(g, o[3]); b.turnX(g, o[4])
            val s = if (o[0] < 0) -1f else 1f; val m = b.bend; val c = g * 4
            when (kind) {
                1, 6 -> { b.turnZ(g, -hx * .35f); b.turnX(g, hz * .3f); b.move(g, 0f, max(0f, hy * .55f), 0f) } // hats lift off on the way down
                3 -> { b.turnZ(g, -hx * .6f); b.size(g, 1f, 1 + hy * .5f, 1f) }
                4 -> { m[c] = hx * 1.5f + droop.x * s * .9f + if (i == 1) .16f + .1f * hy else -.03f; m[c + 1] = hz * 1.3f + droop.x * .6f - .10f; b.size(g, 1 - hy * .2f, (1 + hy * .7f) * mix(1f, .82f, droop.x), 1f)
                    if (i == 1) { m[c] += .20f; m[c + 1] += .26f; b.turnZ(g, -.22f) } }
                5 -> { b.move(g, hx * .16f, hy * .16f, hz * .1f); b.size(g, 1 - hy * .1f, 1 + hy * .25f, 1f) }
                7 -> { b.turnZ(g, -hx * .5f); b.turnX(g, hz * .4f) ; b.size(g, 1f, 1 + hy * .3f, 1f) }
                else -> { m[c] = hx * 1.7f + droop.x * (i - .5f) * .8f; m[c + 1] = hz * 1.6f + droop.x * .8f; b.size(g, 1f, 1 + hy * .5f, 1f) }
            }
        }
        if (bust) { b.size(B.BODY, 0f); b.size(B.TIE, 0f); for (i in 0..1) { b.size(B.ARM + i, 0f); b.size(B.HAND + i, 0f); b.size(B.FOOT + i, 0f) }; if (kind == 4) for (i in 0..1) b.size(B.GEAR + i, .95f, .86f, .95f) }
    }
    /** After [pose]: puts the prize ([b]: its cup and its lid), [k] times its size, on the hands, or in the air on its way there. Its mouth says what the winner says, else it chatters. */
    fun carry(b: Bones, k: Float) {
        val up = (1 - held / CATCH).coerceAtLeast(0f); System.arraycopy(bones.m, root * 12, b.m, 0, 12)
        b.move(0, 0f, (if (up > 0) 3.02f else (hand[0][1].x + hand[1][1].x) / 2) * (1 + squash.x) + .10f + 9f * up * (2 - up), (hand[0][2].x + hand[1][2].x) / 2)
        b.turnY(0, up * 7f + if (held > 8f) 0f else .22f * sin(t * 2.3f)); b.size(0, k)
        val gape = if (open >= 0) open else if (up > 0) .9f else .25f + .6f * abs(sin(t * 8.5f)) * ease(-.2f, .4f, sin(t * 1.9f)); lid(b, gape)
    }
    private fun hinge(b: Int, a: Float) { bones.move(b, 0f, 0f, Puppets.HINGE); bones.turnX(b, a); bones.move(b, 0f, 0f, -Puppets.HINGE) }
}
