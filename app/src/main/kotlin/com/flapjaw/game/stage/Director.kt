package com.flapjaw.game.stage

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * FILMS ACTED IN 3D: notes for whoever makes the next one.
 *
 * What there is
 *   stage/Nobody.kt            a whole film: set, acting, camera, light, smoke. Read it beside this file and copy its shape.
 *   stage/Director.kt          this file: Play (what a film is) and small helpers for time, camera, puppets and props.
 *   stage/Projector.kt         Prop, Puffs, Frame (camera, lamps, sky, fog, last pass) and the projector that draws them. Lens.kt has its shaders.
 *   scenes/NobodyLivesHere.kt  the clip: texts, roles and the score (Band). scenes/Acted.kt is what all of them share, and the photos for phones without 3D.
 *   ui/StagePicture.kt         shows a film in a page. Nothing to do there for a new film.
 *
 * To add a film "x"
 *   1. stage/X.kt: class X : Play(*CUES) with CUES (one IntArray a role: start and end in ms, in pairs) and LENGTH in its companion object.
 *   2. scenes/X….kt: internal object … : Acted("x", X.LENGTH, ::X, X.CUES, Part(key, colour, kind)…, score = { … }), one line in SceneBook, texts in assets/lang/en and fa/scenes.json
 *      (x.title, x.premise, and for each role x.key, x.key.blurb, x.key.1, .2 … one hint a line), then tools/check_lang.py.
 *   3. Takes.kt (tests): one line in films, one in photos. Then tools/glview/stills.sh x makes assets/films/x. Again after every change you can see.
 *   4. FilmTest.lineUp counts the films. ./build.sh test 'FilmTest\|PlayTest' checks the rest: 2 to 4 lines a role of .8 to 3.5 s with .3 s between them, 12 to 30 s in all,
 *      no silence over 1.5 s, the same picture after jumping around, a photo with a pointer for every line.
 *
 * To see it: tools/glview/see.sh x@1.5,3,8-9/6 (needs FLAPJAW_LIB and one ./build.sh check) puts pictures in build/glview; 8-9/6 = six between 8 and 9.
 *   SIZE=960x480 is a phone held sideways: more at the sides, a little less above and below; keep faces out of the top and bottom twelfth. VOICE=1 shouts, VOICE=0 is silence.
 *   Look at sheets of moments first, then at strips of 6 to 12 pictures through everything fast. "see.sh reel" shows a film in a page with the theatre around it.
 *
 * Space: y up, the camera usually at +z looking to -z. A puppet is 1 wide at the shoulders and 3 high, its mouth at 1.9, its face looks to +z at turned = 0; hand 0 is on the left of the picture.
 *   Kinds of puppets 0..7 are in Puppets.kt; paints are yours to change (Actor.paints with P.SKIN and so on), also scale, headOnly, flat (pancake), tipX/tipZ (fall over about the belly).
 *   A puppet can stand on anything that moves: on/onBone = a Bones to stand on; stand() is then measured from there.
 *
 * Acting: [Play.act] only sets where springs should GO (x.to, arm(), watch(), face()), so all of it has weight and follow-through. Later calls win, and most take a k = how much. Always end with speak(jaw, heat):
 *   it moves mouth, head, back, brows and hands with the voice, so a shout looks like one. Never set jaw yourself, but for something nobody has to say (the sneeze).
 *   Player's voices differ: leave the mouth in view and the face towards the camera during a line, and nothing (a flag!) in front of it. Two in a picture is plenty.
 *   Springs lag about .06 s: ask a hand for its blow a little early. Name every cut of the camera in [Play.cuts], or puppets swing into their new places.
 *   A prop in a hand: Bones.with(), or its place from bones.x/y/z(B.HAND, …) and an angle of your own, as with the hammer. Helmets and hats go on B.HEAD.
 * Picture: [Play.picture] works everything out from t alone, no state, no luck but luck(k), and allocates nothing: loops over indices, no lists, no lambdas that catch a var.
 *   Pose what others stand on first, then the others, then props. The first [Play.roles] of the cast speak; more may follow without a line.
 * Light: one key with a TIGHT reach (it is the size of the shadow picture), two coloured rims from behind, soft from above and below, up to two lamps of the set, ball() under everyone so that feet touch the ground.
 *   What is bright glows by itself (a paint with glow > 1). blur .01 to .02 sets the background out of focus; far big things need none.
 * Sets: Clay models, one Prop for whatever moves together, up to 28 bones and 65 000 corners each. Give big things a grain of 3 so that they look big. warp and dim bend and shade.
 *   A film may have some 150 000 corners, 300 puffs, 30 props, and be built within a second here (Nobody: 110 000 with the puppets, 1 s). Fog, smoke over the whole picture and glass cost most on a phone.
 * Cuts to and from white, black, or a face that fills the picture hide everything. Shake is worth more than another explosion.
 */

/**
 * A film acted in 3D by the puppets. One film = one Play; see Nobody.kt for a whole one.
 *
 * Time. A film is a pure function of time and of how far the mouths are open. [act] runs on a fixed beat (120 a second, always from the
 * first beat), so springs and blinking come out the same in every showing; jumping back in time acts everything again from the start,
 * which takes some milliseconds. [picture] gets the exact time and must work out everything else (set, smoke, camera) from it alone.
 */
abstract class Play(vararg val cues: IntArray) {
    companion object { const val BEAT = 120 }
    /** One row of [cues] for each speaker: start and end of every line, in ms. */
    val roles get() = cues.size
    /** A mouth that chatters while its lines are on: for pictures without voices. */
    fun said(role: Int, t: Float): Float { val c = cues[role]; for (i in c.indices step 2) if (t * 1000 >= c[i] && t * 1000 < c[i + 1]) return (.45f + .35f * sin(t * 23f) + .25f * sin(t * 37f + 1f)).coerceIn(0f, 1f); return 0f }
    /** Who is in it: the first [roles] speak, in the order of the clip's roles. */
    val cast = ArrayList<Actor>()
    /** All props. Filled by [build]. */
    var set: List<Prop> = emptyList(); private set
    /** Moments when the picture cuts to somewhere else, in seconds: puppets are at rest in their new place there, instead of swinging into it. */
    open val cuts: FloatArray get() = NONE
    /** Models the set. Slow; runs once, away from the main and the GL thread. */
    protected abstract fun model(): List<Prop>
    fun build() { if (set.isEmpty()) set = model() }
    /** A shape of its own for this member of the cast; null = the puppet of its kind. */
    open fun body(i: Int): Mesh? = null
    open fun grain(i: Int) = 1f

    /** Acting: called on every beat for each of the [cast], after its mood; sets where it stands and where its springs go. */
    abstract fun act(i: Int, a: Actor, t: Float)
    /** Set, camera and light at [t]. Call [Actor.pose] here for everyone, after whatever they stand on has moved. */
    abstract fun picture(f: Frame, t: Float)

    /** The voices now: how far open each mouth is, and how loud it has been lately, both 0..1. */
    val jaws = FloatArray(8); val heat = FloatArray(8)
    private var beat = -1
    /** Acts up to [t] seconds. */
    fun reach(t: Float, now: FloatArray) {
        val to = (t * BEAT).toInt()
        // The clock of a phone's sound may step back a little; that is no reason to act the film again
        if (to < beat - BEAT / 5 || beat < 0) { beat = -1; heat.fill(0f); for (i in 0 until cast.size) cast[i].rewind() }
        for (i in 0 until roles) jaws[i] = now[i]
        while (beat < to) { beat++; val s = beat / BEAT.toFloat(); val cut = beat == 0 || cuts.any { it > s - 1f / BEAT && it <= s }
            for (i in 0 until roles) heat[i] += (jaws[i] - heat[i]) * if (jaws[i] > heat[i]) .055f else .012f
            for (i in 0 until cast.size) { val a = cast[i]; a.play = this; a.part = i; a.clock = s; if (i < roles) a.open = jaws[i]; if (cut) a.settle() else a.step(1f / BEAT) } }
    }

    private val head = FloatArray(4); private val spot = FloatArray(3)
    /** Where the heads of the roles are in the picture, for the pointer. */
    fun mark(marks: FloatArray, roles: Int, see: FloatArray) { for (i in 0 until min(roles, marks.size / 2)) { val a = cast[i]; val b = a.bones; val y = crown(i); spot[0] = b.x(B.HEAD, 0f, y, 0f); spot[1] = b.y(B.HEAD, 0f, y, 0f); spot[2] = b.z(B.HEAD, 0f, y, 0f); point(i, spot)
        for (k in 0..3) head[k] = see[k] * spot[0] + see[4 + k] * spot[1] + see[8 + k] * spot[2] + see[12 + k]
        val x = head[0] / head[3]; val v = head[1] / head[3]; val out = head[3] <= 0 || a.here.x < .1f || abs(x) > 1.25f || v < -1.1f || v > 3f
        marks[i * 2] = if (out) Float.NaN else x * .5f + .5f; marks[i * 2 + 1] = if (out) Float.NaN else .5f - v * .5f } }
    /** Height over the mouth at which the pointer hangs, in the puppet's own measure. Above the picture it slides down to the edge. */
    open fun crown(i: Int) = 1.75f
    /** Moves the spot x, y, z that the pointer of role [i] hangs over, where the audience sees something else than the head: its shadow, say. */
    open fun point(i: Int, o: FloatArray) {}
}
private val NONE = FloatArray(0)

// ---- time ----
/** 1 from [a] to [b], with soft ramps of [r] seconds outside. */
fun during(t: Float, a: Float, b: Float, r: Float = .25f) = ease(a - r, a, t) * (1 - ease(b, b + r, t))
/** 0 to 1 between [a] and [b]: starts at once and lands softly; starts slowly and hits; swings past and back. */
fun rush(a: Float, b: Float, t: Float): Float { val u = 1 - ((t - a) / (b - a)).coerceIn(0f, 1f); return 1 - u * u * u }
fun drop(a: Float, b: Float, t: Float): Float { val u = ((t - a) / (b - a)).coerceIn(0f, 1f); return u * u }
fun spring(a: Float, b: Float, t: Float): Float { val u = (t - a) / (b - a); return if (u <= 0) 0f else if (u > 5) 1f else 1 - exp(-3.2f * u) * cos(u * 8.2f) }
/** A blow at [at] that dies away within about [len] seconds. */
fun jolt(t: Float, at: Float, len: Float) = if (t < at) 0f else exp(-4f * (t - at) / len)
/** Always the same number, 0..1, for the same [k]. */
fun luck(k: Float): Float { val a = sin(k * 12.9898f + 4.1f) * 43758.547f; return a - floor(a) }
/** Wanders between -1 and 1 without ever repeating itself soon. */
fun drift(t: Float, seed: Float) = (sin(t * 1.0f + seed * 7f) + sin(t * 1.73f + seed * 3f) * .7f + sin(t * 2.91f + seed * 11f) * .4f) / 2.1f

// ---- the camera ----
/** A hand holds the camera: [k] .01 breathing .. .06 running. Shares of the distance to what it looks at. */
fun Frame.hand(t: Float, k: Float) { val d = focus * k; at[0] += drift(t * 1.9f, .3f) * d; at[1] += drift(t * 2.3f, .9f) * d; tilt += drift(t * 1.4f, .6f) * k * .6f }
/** The ground jumps under the camera. [k] in shares of the distance, for as long as a jolt gives more than 0. */
fun Frame.shake(t: Float, k: Float) { if (k <= .0005f) return; val d = focus * k; val x = sin(t * 71f) + .6f * sin(t * 113f); val y = sin(t * 83f + 1) + .6f * sin(t * 127f + 2); for (i in 0..1) { val v = (if (i == 0) x else y) * d; at[i] += v; eye[i] += v * .55f }; tilt += sin(t * 59f) * k * .5f }
/** Between two set-ups, for a move from one [look] to another: call look() for the start, then this for the end. */
fun Frame.to(u: Float, ex: Float, ey: Float, ez: Float, x: Float, y: Float, z: Float, lens: Float) = look(mix(eye[0], ex, u), mix(eye[1], ey, u), mix(eye[2], ez, u), mix(at[0], x, u), mix(at[1], y, u), mix(at[2], z, u), mix(this.lens, lens, u))

// ---- the puppets: call these in Play.act. All of them only say where springs should go, so everything they do has weight ----
/** Stands here, at once: for walks and falls worked out from the time. */
fun Actor.stand(px: Float, py: Float, pz: Float, turn: Float = turned) { x.jump(px); floor.jump(py); z.jump(pz); turned = turn }
/** Walks from one place to another between two moments, feet and all; stands before and after. */
fun Actor.walk(t: Float, a: Float, b: Float, x0: Float, z0: Float, x1: Float, z1: Float, y: Float = 0f, step: Float = .95f) {
    val u = ((t - a) / (b - a)).coerceIn(0f, 1f); val dx = x1 - x0; val dz = z1 - z0; val far = sqrt(dx * dx + dz * dz); val k = during(t, a + .08f, b - .12f, .12f)
    stand(mix(x0, x1, u), y, mix(z0, z1, u), if (k > 0) atan2(dx, dz) * k + turned * (1 - k) else turned); pace = u * far / step * 3.14f / scale; gait = k
    floor.jump(y + abs(sin(pace)) * .10f * k * scale); roll.to += sin(pace) * .07f * k; lean.to += sin(pace) * .05f * k; hand[0][2].to += sin(pace) * .35f * k; hand[1][2].to -= sin(pace) * .35f * k
}
/** Looks at a spot, in the space it stands in: eyes first, then head, then a little of the body. */
fun Actor.watch(px: Float, py: Float, pz: Float, k: Float = 1f) {
    val dx = px - x.x; val dz = pz - z.x; val d = sqrt(dx * dx + dz * dz); var a = atan2(dx, dz) - turned - twist.x; while (a > 3.1416f) a -= 6.2832f; while (a < -3.1416f) a += 6.2832f
    val b = atan2(py - floor.x - 1.9f * scale, d); yaw.to = mix(yaw.to, (a * .75f).coerceIn(-.95f, .95f), k); nod.to = mix(nod.to, -(b * .7f).coerceIn(-.6f, .6f), k); twist.to += (a * .2f).coerceIn(-.3f, .3f) * k
    gazeX.to = mix(gazeX.to, ((a - yaw.x) * 1.9f).coerceIn(-1f, 1f), k); gazeY.to = mix(gazeY.to, ((b + nod.x) * 2.2f).coerceIn(-1f, 1f), k)
}
/** Hand [i] (0 left in the picture, 1 right): how far out, up and forward; which way the fingers point (0 up, 1.57 out, 3 down) and nod. The arm follows. */
fun Actor.arm(i: Int, out: Float, up: Float, ahead: Float, point: Float = 1.2f, tip: Float = 0f, k: Float = 1f) { val h = hand[i]; h[0].to = mix(h[0].to, out, k); h[1].to = mix(h[1].to, up, k); h[2].to = mix(h[2].to, ahead, k); h[3].to = mix(h[3].to, point, k); h[4].to = mix(h[4].to, tip, k) }
/** Points at a spot in the space it stands in. */
fun Actor.show(i: Int, px: Float, py: Float, pz: Float, k: Float = 1f) {
    val s = i * 2 - 1f; val dx = (px - x.x) / scale; val dz = (pz - z.x) / scale; val c = cos(turned); val n = sin(turned); val lx = dx * c - dz * n; val lz = dx * n + dz * c; val ly = (py - floor.x) / scale - 1.02f
    val d = sqrt(lx * lx + ly * ly + lz * lz).coerceAtLeast(.1f); arm(i, .47f + lx / d * 1.15f * s, 1.02f + ly / d * 1.15f, .06f + lz / d * 1.15f, atan2(lx * s, ly) , atan2(lz, sqrt(lx * lx + ly * ly)) * .9f, k)
}
/** Hand [i] is at a spot in the space it stands in: on a stick, a bag, somebody's shoulder. */
fun Actor.hold(i: Int, px: Float, py: Float, pz: Float, point: Float = 1.0f, tip: Float = 0f, k: Float = 1f) {
    val s = i * 2 - 1f; val dx = (px - x.x) / scale; val dz = (pz - z.x) / scale; val c = cos(turned); val n = sin(turned); arm(i, (dx * c - dz * n) * s, (py - floor.x) / scale, dx * n + dz * c, point, tip, k)
}
/** The face: brows up, brows angry (-) or worried (+), upper lids open 0..1.1, smile 0..1. */
fun Actor.face(up: Float, angle: Float, lids: Float, smile: Float, k: Float = 1f) { for (i in 0..1) { browY[i].to = mix(browY[i].to, up, k); lid[i].to = if (lid[i].to < 0) lid[i].to else mix(lid[i].to, lids, k); low[i].to = mix(low[i].to, smile * .5f, k) }; browA.to = mix(browA.to, angle, k) }
/** Eyes shut. */
fun Actor.shut(k: Float) { if (k > 0) for (i in 0..1) { lid[i].to = mix(lid[i].to, -.55f, k); low[i].to = mix(low[i].to, .45f, k) } }
/** Shivers. */
fun Actor.shiver(t: Float, k: Float) { x.x += sin(t * 47f) * .012f * k; roll.to += sin(t * 53f) * .03f * k; for (i in 0..1) hand[i][1].to += sin(t * 41f + i) * .05f * k }
/**
 * Speaks with the whole body: [jaw] opens the mouth and throws the head back a little, syllable by syllable; [heat], how loud it has been lately, straightens the back, lifts brows and hands. A shout looks like a shout.
 */
fun Actor.speak(jaw: Float, heat: Float, k: Float = 1f) {
    val loud = ease(.25f, .8f, heat) * k; nod.to -= jaw * (.07f + .13f * loud) * k; squash.to += (jaw - .3f) * .055f * loud; bow.to += (.06f * jaw - .10f * loud) * k; for (i in 0..1) { browY[i].to += (jaw * .05f + loud * .05f) * k; hand[i][1].to += jaw * .22f * loud; hand[i][0].to += loud * .10f }
    roll.to += sin(clock * 5.3f) * .06f * loud; puff.to = jaw * .25f * loud
}

// ---- props ----
/** One paint: colour, roughness, second colour, pattern, felt, metal, bump, glow. */
fun FloatArray.paint(i: Int, c: Int, rough: Float, second: Int = c, pattern: Float = 0f, felt: Float = 0f, metal: Float = 0f, bump: Float = .05f, glow: Float = 0f) = apply {
    val o = i * 12; for (k in 0..2) { this[o + k] = light(c, 16 - k * 8); this[o + 4 + k] = light(second, 16 - k * 8) }
    this[o + 3] = rough; this[o + 7] = pattern; this[o + 8] = felt; this[o + 9] = metal; this[o + 10] = bump; this[o + 11] = glow
}
fun paints(n: Int) = FloatArray(n * 12)
/** Part [b] starts where part [from] of something else is: a hat on a head, a hammer in a hand. Then move and turn it. */
fun Bones.with(b: Int, other: Bones, from: Int) = System.arraycopy(other.m, from * 12, m, b * 12, 12)
