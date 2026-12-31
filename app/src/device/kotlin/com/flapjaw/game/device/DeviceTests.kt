// build.sh compiles these as a stranger to main, so internals need this
@file:Suppress("INVISIBLE_MEMBER", "INVISIBLE_REFERENCE")

package com.flapjaw.game.device

import android.app.Activity
import android.app.Instrumentation
import android.app.job.JobInfo
import android.app.job.JobScheduler
import android.content.ComponentName
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.HandlerThread
import android.os.SystemClock
import android.util.Log
import android.view.FrameMetrics
import android.view.TextureView
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.widget.FrameLayout
import com.flapjaw.game.MainActivity
import com.flapjaw.game.Prefs
import com.flapjaw.game.audio.*
import com.flapjaw.game.editor.*
import com.flapjaw.game.model.*
import com.flapjaw.game.net.Lan
import com.flapjaw.game.play.*
import com.flapjaw.game.scenes.SceneBook
import com.flapjaw.game.ui.StageView
import com.flapjaw.game.ui.mixFilm
import com.flapjaw.game.update.FetchJob
import com.flapjaw.game.update.Updater
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread
import kotlin.math.*

/**
 * Checks on a real phone what the simulated tests can't: codecs, sound, microphone, video, sockets, memory, frame times.
 * Runs inside the app. Build with ./build.sh devicetest, start with
 *   adb shell am instrument -w [-e only codec,player] com.flapjaw.game.devicetest/com.flapjaw.game.device.DeviceTests
 * Test videos (tools/test-videos.sh) are in the assets.
 */
class DeviceTests : Instrumentation() {
    private lateinit var only: List<String>
    private lateinit var act: MainActivity
    private val app get() = targetContext
    private var passed = 0; private val failed = ArrayList<String>()

    override fun onCreate(b: Bundle?) { super.onCreate(b); only = b?.getString("only").orEmpty().split(',').filter { it.isNotEmpty() }; start() }

    override fun onStart() {
        say("Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}), ${Build.MANUFACTURER} ${Build.MODEL}, ${Runtime.getRuntime().availableProcessors()} cores, heap ${Runtime.getRuntime().maxMemory() shr 20} MB")
        // The tests build their own downloads; a public release must not arrive in the middle of them
        app.getSharedPreferences("update", 0).edit().putBoolean("auto", false).commit()
        act = startActivitySync(Intent(app, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) as MainActivity
        check("codec", ::codec); check("player", ::player); check("recorder", ::recorder); check("clean", ::clean); check("bed", ::bed); check("mediaSound", ::mediaSound)
        check("nets", ::nets)
        check("importTurned") { import("turned.mp4", 2500, 9000) }
        check("importHevc") { import("hevc.mp4", 1000, 6000) }
        check("importSmall") { import("small.mp4", 0, 7000) }
        check("own", ::own)
        check("video", ::video); check("movie", ::movie); check("pack", ::pack); check("sessions", ::sessions)
        check("frames.plain") { frames(null) }
        check("acted", ::acted)
        for (id in SceneBook.scenes.map { it.clip.id }) check("frames.$id") { frames(id) }
        check("importLong", ::importLong); check("memory", ::memory); check("voices", ::voices); check("scout", ::scout)
        check("update", ::update)
        say("RESULT passed $passed, failed ${failed.size} $failed")
        finish(if (failed.isEmpty()) Activity.RESULT_OK else 1, Bundle())
    }

    // ---- small tools ----
    private fun say(s: String) { Log.i("fjtest", s); sendStatus(0, Bundle().apply { putString(REPORT_KEY_STREAMRESULT, s + "\n") }) }
    private fun check(name: String, f: () -> Unit) {
        if (only.isNotEmpty() && only.none { name.startsWith(it) }) return
        val t = SystemClock.elapsedRealtime()
        try { f(); passed++; say("PASS $name (${SystemClock.elapsedRealtime() - t} ms)") }
        catch (e: Throwable) { failed += name; Log.e("fjtest", name, e); say("FAIL $name: $e\n    page: destroyed ${act.isDestroyed}, finishing ${act.isFinishing}, in front ${act.hasWindowFocus()}\n" + e.stackTrace.take(8).joinToString("\n") { "    at $it" }) }
    }
    private fun must(ok: Boolean, what: () -> String) { if (!ok) throw AssertionError(what()) }
    private fun near(what: String, got: Number, want: Number, by: Number) = must(abs(got.toDouble() - want.toDouble()) <= by.toDouble()) { "$what is $got, not $want (±$by)" }
    private fun <R> main(f: () -> R): R { var r: Result<R>? = null; runOnMainSync { r = runCatching(f) }; return r!!.getOrThrow() }
    private fun until(what: String, seconds: Int, ok: () -> Boolean) {
        val end = SystemClock.elapsedRealtime() + seconds * 1000L
        while (!main(ok)) { must(SystemClock.elapsedRealtime() < end) { "waited $seconds s for $what" }; Thread.sleep(20) }
    }
    private inline fun <R> timed(f: () -> R): Pair<R, Long> { val t = SystemClock.elapsedRealtime(); val r = f(); return r to SystemClock.elapsedRealtime() - t }

    private fun speech(ms: Int, seed: Int = 1) = Mumble.voice(Role("x$seed", "", 0, (0 until ms / 3000 + 1).map { Cue(it * 3000 + 200, min(ms, it * 3000 + 2500)) }.filter { it.endMs - it.startMs > 200 }), ms, seed)
    /** Samples by which [b] runs behind [a], up to [by] either way, and how alike they are there (1 is the same). */
    private fun lag(a: ShortArray, b: ShortArray, by: Int): Pair<Int, Double> {
        // The loudest second and a half is enough
        val n = min(a.size, RATE * 3 / 2); val step = RATE / 4
        val from = (0..a.size - n step step).maxByOrNull { f -> var s = 0.0; for (i in f until f + n step 7) s += a[i].toDouble() * a[i]; s }!!
        var best = 0; var top = -2.0
        for (d in -by..by) {
            var ab = 0.0; var aa = 1.0; var bb = 1.0
            for (i in from until from + n step 3) { val y = if (i + d in b.indices) b[i + d].toDouble() else 0.0; val x = a[i].toDouble(); ab += x * y; aa += x * x; bb += y * y }
            val s = ab / sqrt(aa * bb); if (s > top) { top = s; best = d }
        }
        return best to top
    }
    private fun rms(x: ShortArray): Double { var s = 0.0; for (v in x) s += v.toDouble() * v; return sqrt(s / max(1, x.size)) }

    /** Highest heap use while [f] runs, in MB. */
    private fun <R> peak(f: () -> R): Pair<R, Long> {
        val rt = Runtime.getRuntime(); System.gc(); Thread.sleep(200); System.gc()
        val on = AtomicBoolean(true); var top = 0L
        val t = thread(name = "heap") { while (on.get()) { top = max(top, rt.totalMemory() - rt.freeMemory()); Thread.sleep(10) } }
        try { return f() to (top shr 20) } finally { on.set(false); t.join() }
    }

    // ---- updates ----
    /** The public release 0.2.2, really from GitHub: cut off, then carried on by Android's job alone with the game off the screen. Comes last, and installs nothing. */
    private fun update() {
        val sha = "b87a90eb1a969246fa35724f2e6df45c5eacc1fc96f048bcccf81a649958b88f"; val size = 26_812_902L; val dir = File(app.filesDir, "update"); val part = File(dir, "$sha.part"); val whole = File(dir, "$sha.apk")
        val p = app.getSharedPreferences("update", 0); val before = p.getString("latest", null); val jobs = app.getSystemService(JobScheduler::class.java)!!
        val json = """{"versionCode":99999,"version":"0.2.2","apk":"ververoo-0.2.2.apk","size":$size,"sha256":"$sha"}"""
        fun field(name: String) = Updater::class.java.getDeclaredField(name).apply { isAccessible = true }
        fun sh(c: String) = uiAutomation.executeShellCommand(c).let { android.os.ParcelFileDescriptor.AutoCloseInputStream(it).use { i -> i.readBytes().decodeToString().trim() } }
        fun there() = if (whole.exists()) whole.length() else part.length()
        try {
            sh("input keyevent 3"); until("the game to leave the screen", 20) { !act.front }
            p.edit().putString("latest", json).putBoolean("auto", true).commit(); field("found").set(Updater, Updater.parse(json)); main { Updater.get() }
            val end = SystemClock.elapsedRealtime() + 90_000; while (there() == 0L && SystemClock.elapsedRealtime() < end) Thread.sleep(2)
            if (there() == 0L) return say("  update: NOT TESTED, this phone doesn't reach GitHub (${Updater.wait})")
            // The way Android itself takes the time away
            jobs.cancel(1); Updater::class.java.declaredMethods.single { it.name.startsWith("halt") }.invoke(Updater); until("the download to stop", 40) { field("worker").get(Updater) == null }
            Thread.sleep(2000); val had = there(); must(had in 1 until size) { "$had bytes when it was cut" }
            jobs.schedule(JobInfo.Builder(1, ComponentName(app, FetchJob::class.java)).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).build())
            say("  update: cut at ${had / 1024} KB. " + sh("cmd jobscheduler run -f ${app.packageName} 1")); var least = had; val t = SystemClock.elapsedRealtime()
            while (!whole.exists()) { val n = there(); must(n >= least || whole.exists()) { "started over: $n after $least" }; least = max(n, least); must(SystemClock.elapsedRealtime() - t < 240_000) { "only $least bytes; ${Updater.wait}" }; Thread.sleep(20) }
            near("the file", whole.length(), size, 0); until("the job's end", 20) { jobs.allPendingJobs.none { it.id == 1 } }
            say("  update: the job brought the rest in ${SystemClock.elapsedRealtime() - t} ms")
        } finally { p.edit().putBoolean("auto", false).remove("asked").putString("latest", before).commit(); field("found").set(Updater, null); main { Updater.auto = false } }
    }

    // ---- sound ----
    private fun codec() {
        for (ms in listOf(20, 1000, 22_300, MAX_CLIP_MS)) {
            val x = speech(ms); val (bytes, te) = timed { Codec.encode(x) }; val (y, td) = timed { Codec.decode(bytes) }
            must(bytes.isNotEmpty()) { "$ms ms: encoder failed" }
            near("$ms ms: length", y.size, x.size, 0)
            if (ms < 1000) continue
            val (d, like) = lag(x, y, 1500)
            say("  codec $ms ms: ${bytes.size / 1024} KB, encode $te ms, decode $td ms, off by $d samples, likeness ${"%.4f".format(like)}, level ${"%.3f".format(rms(y) / rms(x))}")
            near("$ms ms: shift in samples", d, 0, 1); must(like > 0.8) { "$ms ms: sounds different, $like" }
            // the end as well: no drift
            if (ms > 5000) { val tail = x.size - RATE / 2; val (e, _) = lag(x.copyOfRange(tail - RATE, x.size), y.copyOfRange(tail - RATE, y.size), 300); near("$ms ms: shift at the end", e, 0, 1) }
        }
        must(Codec.decode(Codec.encode(ShortArray(RATE))).all { abs(it.toInt()) < 50 }) { "silence is not silent" }
    }

    private fun player() {
        val p = main { PcmPlayer(app) }; val ends = AtomicInteger(); val off = ArrayList<Int>(); val took = ArrayList<Int>()
        for (round in 1..3) {
            val pcm = speech(3000); ends.set(0); var endAt = 0L
            val t0 = SystemClock.elapsedRealtime(); main { p.play(pcm) { ends.incrementAndGet(); endAt = SystemClock.elapsedRealtime() } }
            var last = 0; var startAt = 0L; var calm = 0L; var worst = 0; var stuck = 0; var moved = t0; var jump = 0
            while (ends.get() == 0) {
                val pos = p.positionMs; val now = SystemClock.elapsedRealtime()
                must(pos >= last) { "position went back from $last to $pos" }
                if (startAt == 0L && pos > 0) startAt = now - pos
                // Until the device tells what is audible, the clock counts what it has taken, which is ahead; it should be steady after a second
                if (calm == 0L && pos >= 1000) calm = now - pos
                if (calm != 0L && pos < 2990) worst = max(worst, abs((now - calm).toInt() - pos))
                if (pos > last) { if (last > 0) jump = max(jump, pos - last); moved = now } else if (startAt != 0L && pos < 2990) stuck = max(stuck, (now - moved).toInt())
                last = pos; must(now - t0 < 8000) { "never ended, at $pos" }; Thread.sleep(8)
            }
            Thread.sleep(400)
            say("  player round $round: first sound after ${startAt - t0} ms, ahead by ${calm - startAt} ms at first, after 1 s off the wall clock by at most $worst ms, longest standstill $stuck ms, largest step $jump ms, onEnd after ${endAt - t0} ms")
            near("onEnd calls", ends.get(), 1, 0); near("last position", p.positionMs, 3000, 0)
            took += (endAt - startAt).toInt(); off += worst
        }
        // A busy emulator can stumble once
        near("total time", took.sorted()[1], 3000, 1500)
        must(off.minOrNull()!! < 80) { "clock is off by $off ms" }
        ends.set(0); main { p.play(speech(1500)) { ends.addAndGet(10) } }; Thread.sleep(700); main { p.play(speech(700)) { ends.incrementAndGet() } }; Thread.sleep(2500)
        near("onEnd calls after a restart", ends.get(), 1, 0)
        main { p.play(speech(1000)) { ends.addAndGet(10) } }; Thread.sleep(500); main { p.stop() }; val at = p.positionMs; Thread.sleep(1500)
        near("onEnd calls after stop", ends.get(), 1, 0); near("position after stop", p.positionMs, at, 0)
    }

    private fun recorder() {
        Prefs(app).micDelayMs = 80
        val r = Recorder(app)
        for (ms in listOf(1500, 4000)) {
            var got: ShortArray? = null; var fails = 0; val t0 = SystemClock.elapsedRealtime(); var first = 0L; var last = 0; var top = 0f
            main { r.start(ms, { got = it }, { fails++ }) }
            while (got == null && fails == 0) {
                val p = r.positionMs; must(p >= last) { "position went back" }; if (first == 0L && p > 0) first = SystemClock.elapsedRealtime() - t0 - p; last = p; top = max(top, r.level)
                must(SystemClock.elapsedRealtime() - t0 < ms + 6000) { "no take after ${ms + 6000} ms, at $p" }; Thread.sleep(10)
            }
            near("failures", fails, 0, 0)
            say("  recorder $ms ms: ${got!!.size} samples in ${SystemClock.elapsedRealtime() - t0} ms, microphone open after $first ms, loudest ${got!!.maxOf { abs(it.toInt()) }}, meter up to $top")
            near("samples", got!!.size, msToSamples(ms), 0); near("position at the end", r.positionMs, ms, 0)
        }
        // Start over in the middle, as the button on the tape does
        var a = 0; var b = 0; main { r.start(3000, { a++ }, { a++ }) }; Thread.sleep(600); main { r.start(1000, { b++ }, { b += 10 }) }; until("second take", 6) { b > 0 }; Thread.sleep(300)
        near("callbacks of the abandoned take", a, 0, 0); near("callbacks of the second take", b, 1, 0)
        // Play and record at the same time: how late does this phone hear itself?
        val p = main { PcmPlayer(app) }; val tone = ShortArray(RATE * 3).also { x -> val g = java.util.Random(5); for (i in RATE until RATE * 5 / 4) x[i] = (g.nextGaussian() * 6000).toInt().coerceIn(-32000, 32000).toShort() }
        Prefs(app).micDelayMs = 0; var take: ShortArray? = null; main { r.start(3500, { take = it }, {}) }; until("microphone", 5) { r.positionMs > 0 }; val at = r.positionMs; main { p.play(tone) {} }
        until("loop take", 10) { take != null }; Prefs(app).micDelayMs = 80
        val (d, like) = if (take!!.any { abs(it.toInt()) > 200 }) lag(tone, take!!, RATE) else 0 to 0.0; say("  loop: " + if (like > 0.3) "heard itself ${samplesToMs(d) - at} ms after play(), likeness ${"%.2f".format(like)}" else "microphone does not hear the speaker here")
    }

    /** Taking the room out of a take of 40 s, which comes in as slowly as from the microphone: how long after the last word is it there? */
    private fun clean() {
        val n = msToSamples(40_000); val hiss = java.util.Random(2); val x = speech(40_000).also { for (i in it.indices) it[i] = (it[i] + hiss.nextGaussian() * 150).toInt().coerceIn(-32768, 32767).toShort() }
        fun work() = Cleaning(x, 0, n) { app.assets.open("clean/model.bin") }
        val (all, t) = timed { work().run { heard(n); start(); result(600_000) } }; must(all != null) { "no clean take" }; say("  clean, 40 s at once: $t ms")
        val (r, heap) = peak { val c = work(); val t0 = SystemClock.elapsedRealtime(); c.start()
            while (true) { val at = ((SystemClock.elapsedRealtime() - t0) * RATE / 1000).toInt(); c.heard(min(at, n)); if (at >= n) break; Thread.sleep(20) }; timed { c.result(12_000) } }
        say("  clean, 40 s while they come in: ${if (r.first == null) "NOT IN TIME, the plain take is used" else "ready ${r.second} ms after the end"}, peak heap $heap MB")
        val y = r.first ?: all!!; near("samples", y.size, n, 0); val pause = { z: ShortArray -> rms(z.copyOfRange(msToSamples(32_600), msToSamples(33_100))) }; must(pause(y) < pause(x) / 4) { "noise ${pause(x)} is still ${pause(y)}" }
        // Without a chip for vectors an emulator may be slower than sound, a phone may not
        must(r.first != null || t > 40_000) { "at once in $t ms, but not in time" }
    }

    private fun bed() {
        for (s in SceneBook.scenes) {
            val c = s.clip; val (x, t) = timed { Bed.of(app, c) }
            near("${c.id}: length", x.size, msToSamples(c.lengthMs), 0); must(rms(x) > 100) { "${c.id} is silent" }
            say("  bed ${c.id}: ${c.lengthMs} ms made in $t ms, level ${rms(x).toInt()}")
        }
        val c = SceneBook.scenes[0].clip; val (_, t) = timed { Bed.of(app, c) }; say("  bed from the file cache: $t ms")
    }

    /** Old Android leaves the time in that a video file says to skip, so all its pictures come this much later: for the game, its player and its cutting alike. */
    private fun lead(name: String): Int { val x = android.media.MediaExtractor(); try { x.setDataSource(asset(name).path); val i = (0 until x.trackCount).first { x.getTrackFormat(it).getString("mime")!!.startsWith("video/") }; x.selectTrack(i); return (x.sampleTime / 1000).toInt() } finally { x.release() } }

    private fun asset(name: String): File { val f = File(app.cacheDir, name); if (!f.exists()) context.assets.open(name).use { i -> f.outputStream().use { i.copyTo(it) } }; return f }

    /** Start of the first beep at or after [fromMs], in ms. */
    private fun beep(x: ShortArray, fromMs: Int): Double {
        val w = RATE / 1000
        for (k in fromMs until x.size / w - 1) { var m = 0; for (i in k * w until (k + 1) * w) m = max(m, abs(x[i].toInt())); if (m > 4000) return k.toDouble() }
        return -1.0
    }

    /** Old Android leaves the 23 ms of silence in that a video file says to skip. Nobody hears it. */
    private val slack = if (Build.VERSION.SDK_INT < 30) 30 else 15

    private fun mediaSound() {
        for (n in listOf("turned.mp4", "hevc.mp4")) {
            val (x, t) = timed { MediaSound.load(app, Uri.fromFile(asset(n)), 6000) }; must(x != null) { "$n: can't be read" }
            near("$n: length", x!!.size, msToSamples(6000), RATE / 10)
            val beeps = (0..4).map { beep(x, it * 1000 + if (it == 0) 0 else -300) }
            say("  mediaSound $n: $t ms, beeps start at $beeps"); for (i in 0..4) near("$n: beep $i", beeps[i], i * 1000, slack)
        }
    }

    /** The library for the big networks loads on this phone and makes the same numbers as on a computer. */
    private fun nets() { val (bad, t) = timed { Nets(app).use { n -> NetNumbers.wrong(n) { say("  $it") } } }; say("  all networks once: $t ms with ${Nets.THREADS} threads"); must(bad.isEmpty()) { bad.joinToString() } }

    // ---- video ----
    private val made = HashMap<String, Clip>()

    private fun import(name: String, from: Int, to: Int) {
        val uri = Uri.fromFile(asset(name)); val info = MediaKit.probe(app, uri) ?: throw AssertionError("$name: probe says no")
        say("  $name: ${info.width}x${info.height} turned ${info.rotation}, ${info.mime}, ${info.durationMs} ms, sound ${info.hasSound}")
        var frames = 0; val (_, tf) = timed { MediaKit.frames(app, uri, listOf(500, 3000, 5500), 120, false) { _, b -> frames++; must(b.height > b.width) { "$name: strip picture is ${b.width}x${b.height}" } } }
        near("$name: strip pictures", frames, 3, 0)
        val steps = LinkedHashMap<String, Long>(); val t0 = SystemClock.elapsedRealtime()
        val (id, heap) = peak { Importer.run(act, uri, info, from, to) { s, _ -> steps.getOrPut(s) { SystemClock.elapsedRealtime() - t0 } } }
        val total = SystemClock.elapsedRealtime() - t0; val dir = File(ClipStore.root(app), id); val draft = ClipStore.draft(app, id)!!
        val out = MediaKit.probe(File(dir, "video.mp4"))!!
        say("  import $name $from..$to: $total ms (steps begin at ${steps.values}), 3 pictures $tf ms, peak heap $heap MB, result ${out.mime} ${out.width}x${out.height} turned ${out.rotation} ${File(dir, "video.mp4").length() / 1024} KB, starts at ${draft.offsetMs} ms, lines ${draft.roles[0].cues.size}")
        // Sound in the clip's own files lines up with the original
        val mix = Pcm.read(File(dir, "mix.pcm")); near("$name: sound length", mix.size, msToSamples(to - from), 0)
        val first = (1000 - from % 1000) % 1000; near("$name: first beep in the clip", beep(mix, max(0, first - 200)), first, slack)
        val d = draft.copy(title = "Test $name", premise = "Red above, blue below", strength = 0f, roles = listOf(Role("One", "", com.flapjaw.game.ui.C.PLAYERS[0], listOf(Cue(500, 1800), Cue(2200, 3500))), Role("Two", "", com.flapjaw.game.ui.C.PLAYERS[1], listOf(Cue(1800, 2200), Cue(3500, 4500)))))
        val want = Pcm.bed(mix, Pcm.read(File(dir, "voice.pcm")), d); val part = File(dir, "bed.part")
        val (_, ts) = timed { MediaKit.writeSound(want, part, app.cacheDir) }
        val clip = ClipStore.save(app, id, d, part); made[name] = clip
        must(clip.id != id && File(clip.dir, "video.mp4").exists() && !File(clip.dir, "draft.json").exists()) { "$name: not saved properly" }
        val got = Bed.of(app, clip); near("$name: bed length", got.size, want.size, 0)
        val (off, like) = lag(want, got, 2000)
        // A beep repeats itself every 48 samples, so its start settles it
        say("  saved $name: sound written in $ts ms, beep at ${beep(got, max(0, first - 200))} ms, off by $off samples, likeness ${"%.3f".format(like)}")
        // The encoder swallows the first 42 ms of a file; what comes after stays in time
        near("$name: beep in the saved sound", beep(got, max(0, first - 200)), max(first, 42), if (first < 42) 42 else slack)
    }

    /** The short way: scenes, then a film that can be played as it is. The test videos only beep, so everyone takes turns. */
    private fun own() {
        for (name in listOf("talk.mp4", "turned.mp4", "hevc.mp4", "small.mp4", "long.mp4")) {
            val (uri, info) = OwnVideo.open(app, Uri.fromFile(asset(name))) {}; val steps = LinkedHashSet<Int>()
            val (r, t) = timed { peak { OwnVideo.scenes(app, uri, info) { k, f -> must(k in 0..2 && f in -0.01f..1.01f) { "step $k, $f" }; steps += k } } }; val (found, heap) = r
            say("  own $name: ${found.size} scenes of ${info.durationMs} ms in $t ms, steps $steps, peak heap $heap MB: ${found.map { "${it.fromMs}..${it.toMs} ${it.people} people" }}")
            val s = found.ifEmpty { OwnVideo.plain(info.durationMs) }.let { l -> (if (name == "talk.mp4") l.firstOrNull { it.fromMs > 0 } else null) ?: l[0] }; must(s.fromMs >= 0 && s.toMs <= info.durationMs && s.toMs - s.fromMs in MIN_PART_MS..MAX_CLIP_MS && s.stillMs in s.fromMs..s.toMs) { "$name: scene ${s.fromMs}..${s.toMs}, still ${s.stillMs}" }
            var far = 0f; val (made, u) = timed { peak { OwnVideo.make(act, uri, info, s.fromMs..s.toMs, name) { must(it >= far - 0.01f) { "progress goes back from $far to $it" }; far = it } } }; val c = made.first
            say("  own $name: film '${c.title}' in $u ms, peak heap ${made.second} MB, ${c.roles.map { "${it.name}: ${it.cues.size}" }}")
            must(c.title.isNotEmpty() && c.roles.isNotEmpty() && c.roles.all { it.name.isNotEmpty() && it.cues.isNotEmpty() }) { "$name: can't be played" }; near("$name: length", c.lengthMs, s.toMs - s.fromMs, 0); near("$name: sound", Bed.of(app, c).size, msToSamples(c.lengthMs), 0)
            if (name == "talk.mp4") { must(s.people > 0 && c.roles.size in 1..3) { "$name: ${s.people} people, ${c.roles.size} roles" }; near("$name: start on the cut", s.fromMs, 10_000 + lead(name), 40) }
            must(ClipStore.unfinished(app).isEmpty()) { "$name: leftovers" }; ClipStore.delete(app, c.id)
        }
        // Stopped halfway, nothing stays behind
        val (uri, info) = OwnVideo.open(app, Uri.fromFile(asset("small.mp4"))) {}; val before = ClipStore.root(app).list()!!.toSet()
        for (at in listOf(0.1f, 0.5f, 0.9f)) try { OwnVideo.make(act, uri, info, 0..7000, "x") { if (it >= at) throw Cancelled() }; must(false) { "did not stop at $at" } } catch (e: Cancelled) {}
        must(ClipStore.root(app).list()!!.toSet() == before) { "leftovers of a stopped film" }
    }

    /** What the picture shows: tenths of a second, or -1 when it can't be read. */
    private fun tenths(b: Bitmap): Int {
        fun lum(x: Int, y: Int): Int { val p = b.getPixel(x, y); return ((p shr 16 and 255) + (p shr 8 and 255) + (p and 255)) / 3 }
        val up = b.getPixel(b.width / 2, b.height / 9); if ((up shr 16 and 255) < 150 || (up and 255) > 100) return -1 // nothing there yet
        var n = 0
        for (i in 0 until 8) { val l = lum(b.width * (2 * i + 1) / 16, b.height / 2); if (l > 160) n = n or (1 shl i) else if (l > 95) return -1 }
        return n
    }
    private fun texture(v: View): TextureView? = if (v is TextureView) v else (v as? ViewGroup)?.let { g -> (0 until g.childCount).firstNotNullOfOrNull { texture(g.getChildAt(it)) } }

    private fun <R> onStage(c: Clip, f: (StageView) -> R): R {
        val s = main { act.home(); StageView(act).also { s -> s.load(c); act.root.addView(s, FrameLayout.LayoutParams(-1, -2)) } }
        try { return f(s) } finally { main { act.root.removeView(s) } }
    }

    /** Whether Android's own player turns a phone's upright film the right way here; old emulators don't. */
    private fun androidTurns(): Boolean {
        val v = main { act.home(); android.widget.VideoView(act).also { v -> act.root.addView(v, FrameLayout.LayoutParams(540, 960)); v.setZOrderOnTop(true); v.setVideoPath(asset("turned.mp4").path); v.setOnPreparedListener { v.start() } } }
        try {
            val t0 = SystemClock.elapsedRealtime(); val at = IntArray(2)
            while (SystemClock.elapsedRealtime() - t0 < 10_000) {
                Thread.sleep(700); main { v.getLocationOnScreen(at) }; val b = uiAutomation.takeScreenshot() ?: continue
                // Upper left is red either way; lower left is blue only when upright
                val up = b.getPixel(at[0] + 60, at[1] + 100); val low = b.getPixel(at[0] + 60, at[1] + 860)
                if ((up shr 16 and 255) > 150 && (up and 255) < 100) return ((low and 255) > 150).also { say("  Android's own player shows turned.mp4 " + if (it) "upright" else "on its side") }
            }
            say("  Android's own player shows nothing"); return true
        } finally { main { v.stopPlayback(); act.root.removeView(v) } }
    }

    private fun video() {
        must(made.isNotEmpty()) { "nothing imported" }
        val turns = androidTurns()
        for ((name, clip) in made) onStage(clip) { s ->
            val from = when (name) { "turned.mp4" -> 2500; "hevc.mp4" -> 1000; else -> 0 }
            val side = !turns && name == "turned.mp4"
            fun look(): Bitmap? = main { texture(s)?.takeIf { it.isAvailable }?.getBitmap(216, 384) }?.let { if (side) Bitmap.createBitmap(it, 0, 0, it.width, it.height, android.graphics.Matrix().apply { postRotate(90f) }, false) else it }
            fun time(): Int = look()?.let { tenths(it) } ?: -1
            // Stills: exact, and the right way up
            var wrong = 0
            for (t in listOf(0, 1234, 3050, 400)) {
                main { s.still(t) }; val want = (from + t) / 100; var got = -1; val t0 = SystemClock.elapsedRealtime()
                while (SystemClock.elapsedRealtime() - t0 < 6000) { got = time(); if (abs(got - want) <= 0) break; Thread.sleep(30) }
                say("  video $name still at $t: shows ${got * 100 - from} after ${SystemClock.elapsedRealtime() - t0} ms")
                if (abs(got - want) > 1) {
                    val b = look(); val m = android.media.MediaMetadataRetriever().apply { setDataSource(File(clip.dir, "video.mp4").path) }
                    fun colours(p: Bitmap?) = if (p == null) "none" else listOf(1, 5, 9).joinToString("/") { Integer.toHexString(p.getPixel(p.width / 3, p.height * it / 10)) }
                    say("    on screen ${colours(b)}, in the file ${colours(m.getFrameAtTime(1_000_000L, 3))}")
                }
                if (abs(got - want) > 1) wrong++
            }
            if (wrong > 0) {
                // The film as it was before the import, in the same player: is it the phone that can't play it?
                val pane = main { MoviePane(act, 0f) { it.setDataSource(asset(name).path) }.also { act.root.addView(it, FrameLayout.LayoutParams(540, 960)) } }
                try { for (t in listOf(1000, 2234, 4050)) { main { pane.show(t, false) }; Thread.sleep(3000); say("    the original at $t shows ${(main { texture(pane)?.getBitmap(216, 384) }?.let { tenths(it) } ?: -1) * 100}") } }
                finally { main { pane.release(); act.root.removeView(pane) } }
            }
            must(wrong == 0) { "$name: $wrong of 4 stills are wrong" }
            val b = look()!!; val up = b.getPixel(b.width / 2, b.height / 9); val low = b.getPixel(b.width / 2, b.height * 8 / 9); val r = texture(s)!!
            if (name == "turned.mp4") say("  video $name: turned by the surface like this: " + FloatArray(16).also { m -> main { r.surfaceTexture!!.getTransformMatrix(m) } }.joinToString { "%.0f".format(it) })
            must((up shr 16 and 255) > 150 && (low and 255) > 150) { "$name: not upright, ${up.toUInt().toString(16)} over ${low.toUInt().toString(16)}" }
            near("$name: shape", r.width.toDouble() / r.height, 9 / 16.0, 0.02)
            // Running on an outside clock, as in a game
            val t0 = SystemClock.elapsedRealtime(); val clock = { (SystemClock.elapsedRealtime() - t0).toInt() }; main { s.run { clock() } }
            val off = ArrayList<Int>(); var seen = -1L; var slow = 0
            // Reading the picture takes a while on an emulator, so it is only known to be from between c and d; a picture stands for 100 ms
            while (clock() < 4500) { val c = clock(); val k = time(); val d = clock(); slow = max(slow, d - c)
                if (k >= 0) { val v = k * 100 - from; val o = if (v + 100 < c) v + 100 - c else if (v > d) v - d else 0; if (seen < 0 && abs(o) < 100) seen = c.toLong(); off += o }; Thread.sleep(40) }
            main { s.halt() }; val late = off.drop(off.size / 3).sorted()
            say("  video $name running: in step after $seen ms, then off by ${late.first()}..${late.last()} ms, median ${late[late.size / 2]} (read from ${off.size} pictures, each in at most $slow ms)")
            // An emulator decodes large video on the processor and can't keep up
            must(late.isNotEmpty() && (name != "small.mp4" || abs(late[late.size / 2]) < 120)) { "$name: out of step by ${late.getOrNull(late.size / 2)} ms" }
        }
    }

    /** Films saved to the gallery: the right picture at the right time, and the sound in step with it. */
    private fun movie() {
        if (Build.VERSION.SDK_INT < 29) uiAutomation.executeShellCommand("pm grant ${app.packageName} android.permission.WRITE_EXTERNAL_STORAGE").let { android.os.ParcelFileDescriptor.AutoCloseInputStream(it).use { i -> i.readBytes() } }
        val paper = SceneBook.scene("rent")
        for ((name, clip) in listOf("drawn" to paper.clip, "acted" to SceneBook.scene("nobody").clip) + made.toList()) {
            val pcm = speech(clip.lengthMs); val mouths = clip.roles.map { Mixer.mouth(pcm) }
            val (uri, t) = timed { Movie.save(app, clip, mouths, Codec.encode(pcm)) {} }
            val info = MediaKit.probe(app, uri) ?: throw AssertionError("$name: what was saved is no video"); say("  movie $name: ${clip.lengthMs} ms film saved in $t ms, ${info.width}x${info.height} turned ${info.rotation}, ${info.durationMs} ms, sound ${info.hasSound}, $uri")
            must(info.hasSound) { "$name: no sound" }; near("$name: length", info.durationMs, clip.lengthMs, 150)
            val heard = MediaSound.load(app, uri, clip.lengthMs) ?: throw AssertionError("$name: its sound can't be read"); val (off, like) = lag(pcm, heard, 4800)
            say("  movie $name: sound off by ${off * 1000 / RATE} ms, likeness ${"%.2f".format(like)}"); must(abs(off) * 1000 / RATE <= 45 && like > 0.6) { "$name: sound is off" }
            var seen = 0; val from = when (name) { "turned.mp4" -> 2500; "hevc.mp4" -> 1000; else -> 0 }
            MediaKit.frames(app, uri, listOf(500, 1500, 3200), 240, true) { i, b -> seen++; val at = listOf(500, 1500, 3200)[i]
                if (name == "drawn") {
                    val want = Bitmap.createBitmap(240, 180, Bitmap.Config.ARGB_8888); android.graphics.Canvas(want).let { c -> c.scale(0.3f, 0.3f); paper.draw(c, at, FloatArray(clip.roles.size) { k -> mouths[k].getOrElse(at / 20) { 0f } }, -1) }
                    var d = 0L; for (y in 0 until 180 step 3) for (x in 0 until 240 step 3) { val p = b.getPixel(x, y); val q = want.getPixel(x, y); for (s in intArrayOf(0, 8, 16)) d += abs((p shr s and 255) - (q shr s and 255)) }
                    say("  movie drawn at $at: differs by ${d / 14400} of 255"); must(d / 14400 < 20) { "drawn: another picture at $at" }
                } else if (name == "acted") { // The sky over the empty planet: neither black nor all one colour
                    val some = HashSet<Int>(); for (y in 0 until 180 step 9) for (x in 0 until 240 step 9) some += b.getPixel(x, y) and 0xF0F0F0; say("  movie acted at $at: ${some.size} colours"); must(some.size > 20) { "acted: no picture at $at" }
                } else { val got = tenths(b); say("  movie $name at $at: shows ${got * 100 - from}"); must(abs(got - (from + at) / 100) <= 1) { "$name: another picture at $at" } }
            }
            near("$name: pictures", seen, 3, 0); app.contentResolver.delete(uri, null, null)
        }
    }

    private fun pack() {
        must(made.isNotEmpty()) { "nothing imported" }
        for ((name, clip) in made.toList()) {
            fun talking(c: Clip) = Talk.kept(app, c).keys.let { if (it.isEmpty()) null else Talk.bed(app, c, it, emptySet()) }
            val said = talking(clip); val (f, t) = timed { ClipStore.pack(app, clip) }; val kept = File(app.cacheDir, "kept.flap"); f.copyTo(kept, true)
            must(ClipStore.install(app, kept)?.id == clip.id) { "$name: a clip we have is not found again" }
            ClipStore.delete(app, clip.id); must(ClipStore.get(app, clip.id) == null) { "$name: not deleted" }
            val (back, u) = timed { ClipStore.install(app, kept) }; must(back != null && back.id == clip.id && back.roles.size == 2 && back.lengthMs == clip.lengthMs) { "$name: not installed" }
            say("  pack $name: ${kept.length() / 1024} KB, packed in $t ms, installed in $u ms"); near("$name: bed after the trip", Bed.of(app, back!!).size, msToSamples(clip.lengthMs), 0); made[name] = back
            val heard = talking(back); must((said == null) == (heard == null)) { "$name: its own voices are lost" }
            if (said != null && heard != null) { val (off, like) = lag(said, heard, 4800); say("  its own voices after the trip: $off samples late, alike $like"); must(abs(off) < 960) { "$name: its own voices moved" } }
        }
        val junk = File(app.cacheDir, "junk.flap").apply { writeBytes(ByteArray(5000) { it.toByte() }) }; must(ClipStore.install(app, junk) == null) { "junk got in" }
    }

    // ---- two phones in one ----
    private fun sessions() {
        val clip = made["turned.mp4"] ?: SceneBook.scenes[0].clip
        var host: Session? = null; var why = ""; val (_, open) = timed { main { Sessions.host(act, { host = it }, { why = it }) }; until("the room", 10) { host != null || why != "" } }; must(why == "") { why }
        val h = host!!; say("  sessions: room ${h.state.code} open after $open ms at '${h.address}', interfaces ${Lan.addresses().map { it.first + " " + it.second }}")
        try {
            main { h.addPlayer("Ana") }
            var ads = emptyList<RoomAd>(); val t0 = SystemClock.elapsedRealtime(); val watch = main { Sessions.nearby(act) { ads = it } }
            until("the room in the list", 15) { ads.any { it.code == h.state.code } }; say("  sessions: found after ${SystemClock.elapsedRealtime() - t0} ms: $ads"); main { watch.close() }
            var nsd = ""; val t1 = SystemClock.elapsedRealtime(); val look = app.getSystemService(android.content.Context.NSD_SERVICE) as android.net.nsd.NsdManager
            val l = object : android.net.nsd.NsdManager.DiscoveryListener {
                override fun onDiscoveryStarted(t: String) {}
                override fun onDiscoveryStopped(t: String) {}
                override fun onStartDiscoveryFailed(t: String, e: Int) { nsd = "failed $e" }
                override fun onStopDiscoveryFailed(t: String, e: Int) {}
                override fun onServiceFound(i: android.net.nsd.NsdServiceInfo) { if (h.state.code in i.serviceName) nsd = i.serviceName }
                override fun onServiceLost(i: android.net.nsd.NsdServiceInfo) {}
            }
            look.discoverServices("_flapjaw._tcp.", 1, l); while (nsd == "" && SystemClock.elapsedRealtime() - t1 < 10_000) Thread.sleep(50); runCatching { look.stopServiceDiscovery(l) }
            say("  sessions: NSD ${nsd.ifEmpty { "found nothing in 10 s" }} after ${SystemClock.elapsedRealtime() - t1} ms")

            // The guest lacks the video, so it has to travel
            val lan = Lan(app); val at = Lan.parse(ads.first { it.code == h.state.code }.address)!!; var arrived: Clip? = null
            val gear = Gear("guest-phone", "guest-key-123", app.cacheDir, { emptyList() }, { arrived }, { throw IllegalStateException() }, { f -> say("  sessions: clip came over, ${f.length() / 1024} KB"); ClipStore.install(app, f).also { arrived = it } })
            var guest: Session? = null; main { GuestSession(gear) { _, _ -> lan.dial(at) }.start({ guest = it }, { why = it }) }; until("the guest", 10) { guest != null || why != "" }; must(why == "") { why }; val g = guest!!
            main { g.addPlayer("Ben"); g.addPlayer("Cy") } // with two there is nothing to vote on
            until("three players", 5) { h.state.players.size == 3 && g.state.players.size == 3 }
            main { h.setRules(Rules(rounds = 1, clipIds = listOf(clip.id))); h.advance() }; until("casting on both", 5) { g.state.phase == Phase.CASTING }
            until("the clip on the guest", 30) { g.clip(clip.id) != null }
            main { h.startRecording() }; until("recording on both", 5) { g.state.phase == Phase.RECORDING }
            val voices = HashMap<Int, ShortArray>(); val t2 = SystemClock.elapsedRealtime()
            for (s in listOf(h, g)) main { for (p in s.state.films.flatMap { it.parts }.filter { s.state.player(it.playerId)?.device == s.device }) { val v = speech(clip.lengthMs, p.id); voices[p.id] = v; s.submit(p.id, Performance(v, listOf(FxSlot("giant")))) } }
            until("the premiere on both", 30) { h.state.phase == Phase.PREMIERE && g.state.phase == Phase.PREMIERE }
            until("every voice everywhere", 30) { voices.keys.all { h.performance(it) != null && g.performance(it) != null } }; say("  sessions: ${voices.size} voices on both phones after ${SystemClock.elapsedRealtime() - t2} ms")
            for ((id, v) in voices) for (s in listOf(h, g)) { val x = s.performance(id)!!; near("voice length", x.pcm.size, v.size, 0); near("voice shift", lag(v, x.pcm, 600).first, 0, 1); must(x.fx == listOf(FxSlot("giant"))) { "effects got lost: ${x.fx}" } }
            main { h.showFilm(0) }; until("the film on both", 12) { h.state.playCount == 1 && g.state.playCount == 1 }
            main { for (s in listOf(h, g)) s.toss(Toss(s.localPlayers[0].id, s === g, .5f, .5f)) }; until("a rose and a tomato on both", 5) { h.tossed == 1 to 1 && g.tossed == 1 to 1 }
            main { h.openVoting() }; until("voting", 5) { g.state.phase == Phase.VOTING }
            main { for (s in listOf(h, g)) for (p in s.localPlayers) s.state.votesFor(p.id).firstOrNull()?.let { s.vote(p.id, it) } }; until("results on both", 8) { h.state.phase == Phase.RESULTS && g.state.phase == Phase.RESULTS }
            must(h.state.tally == g.state.tally && h.state.tally.values.sum() == 3) { "votes: ${h.state.tally} and ${g.state.tally}" }
            main { h.leave() }; until("the goodbye", 5) { g.problem == "play.hostLeft" }; main { g.leave() }
        } finally { main { h.leave() } }
    }

    // ---- pictures ----
    /** The films acted in 3D, drawn by the theatre behind the pages: something to see, and it moves. */
    private fun acted() {
        must(act.world.view != null) { "no 3D here" }
        act.world.saving++ // an emulator draws on its processor; how slow that is doesn't matter here
        for (s in SceneBook.scenes.filter { it.javaClass.superclass?.simpleName == "Acted" }) { val c = s.clip; onStage(c) { v ->
            val t0 = SystemClock.elapsedRealtime(); val at = IntArray(2); main { v.run { ((SystemClock.elapsedRealtime() - t0) % c.lengthMs).toInt() } }
            until("${c.id} in 3D", 60) { must(act.world.films) { "${c.id}: the phone gave up on films in 3D" }; act.world.film?.onFirst == null && act.world.film != null }
            val ready = SystemClock.elapsedRealtime() - t0
            fun look(): IntArray { main { v.getLocationOnScreen(at) }; var b = uiAutomation.takeScreenshot(); var n = 0; while (b == null && n++ < 5) { Thread.sleep(1000); b = uiAutomation.takeScreenshot() }; must(b != null) { "Android takes no picture of the screen" }; return IntArray(400) { b.getPixel(at[0] + v.width * (it % 20 * 2 + 1) / 40, at[1] + v.height * (it / 20 * 2 + 1) / 40) and 0xF0F0F0 } }
            Thread.sleep(500); val a = look(); Thread.sleep(1500); val b = look(); val moved = a.indices.count { a[it] != b[it] }; main { v.halt() }
            say("  acted ${c.id}: in 3D after $ready ms, ${a.toSet().size} colours, $moved of 400 spots changed in 1.5 s"); must(a.toSet().size > 20 && moved > 20) { "${c.id}: no moving picture" }
        } }
        act.world.saving--
    }

    /** The film on screen as in the premiere, with mouths moving: what the main thread and the renderer need for a frame. */
    private fun frames(id: String?) {
        val c = SceneBook.scene(id ?: "lift").clip; val issue = ArrayList<Double>(); val h = HandlerThread("metrics").apply { start() }; val draw = ArrayList<Double>(); val total = ArrayList<Double>(); var lost = 0
        val l = Window.OnFrameMetricsAvailableListener { _, m, dropped -> synchronized(draw) { draw += m.getMetric(FrameMetrics.DRAW_DURATION) / 1e6; total += m.getMetric(FrameMetrics.TOTAL_DURATION) / 1e6; issue += m.getMetric(FrameMetrics.COMMAND_ISSUE_DURATION) / 1e6; lost += dropped } }
        val dt = onStage(c) { s ->
            Thread.sleep(300); main { act.window.addOnFrameMetricsAvailableListener(l, Handler(h.looper)) }
            // The whole film in 8 s, so every part of it gets its turn
            val t0 = SystemClock.elapsedRealtime()
            // For comparison: a page where only one small square moves
            if (id == null) main { val v = object : View(act) { override fun onDraw(k: android.graphics.Canvas) { k.drawRect(SystemClock.elapsedRealtime() % 500f, 0f, 600f, 90f, android.graphics.Paint()); invalidate() } }; s.removeAllViews(); s.addView(v) }
            else main { s.run(0 /* with the pointer: under a film in 3D the page draws nothing else */, { r, t -> abs(sin(t / 90f + r)) }) { ((SystemClock.elapsedRealtime() - t0) * c.lengthMs / 8000).toInt() } }
            Thread.sleep(8000); while (synchronized(draw) { draw.size } <= 20 && SystemClock.elapsedRealtime() - t0 < 40_000) Thread.sleep(500) // a busy emulator may only manage one a second
            main { s.halt(); act.window.removeOnFrameMetricsAvailableListener(l) }; SystemClock.elapsedRealtime() - t0
        }
        h.quitSafely(); val d = synchronized(draw) { draw.sorted() }; val a = total.sorted(); must(d.size > 20) { "$id: only ${d.size} frames" }
        fun f(x: List<Double>, q: Double) = "%.1f".format(x[((x.size - 1) * q).toInt()])
        say("  frames $id: ${"%.0f".format(d.size * 1000.0 / dt)} a second; drawing on the main thread ${f(d, .5)} ms, 95%% ${f(d, .95)}, worst ${f(d, 1.0)}; render thread ${f(issue.sorted(), .5)} ms; whole frame ${f(a, .5)} ms, 95%% ${f(a, .95)}; lost $lost".replace("%%", "%"))
        // An emulator draws on the processor that this thread waits for as well, so there only the middle one says anything about the code
        val q = if (Build.HARDWARE == "ranchu") .5 else .95; must(d[(d.size * q).toInt()] < 16) { "$id: drawing takes ${f(d, q)} ms" }
    }

    // ---- memory: the longest film with every voice ----
    private fun importLong() {
        val uri = Uri.fromFile(asset("long.mp4")); val info = MediaKit.probe(app, uri)!!; val t = SystemClock.elapsedRealtime()
        val (id, heap) = peak { Importer.run(act, uri, info, 0, MAX_CLIP_MS) { _, _ -> } }; say("  import of 3:30: ${SystemClock.elapsedRealtime() - t} ms, peak heap $heap of ${Runtime.getRuntime().maxMemory() shr 20} MB")
        val dir = File(ClipStore.root(app), id); val t2 = SystemClock.elapsedRealtime()
        val roles = List(MAX_ROLES) { r -> Role("R$r", "", com.flapjaw.game.ui.C.PLAYERS[r], (0 until 40).map { Cue(it * 5000 + r * 700, it * 5000 + r * 700 + 1800) }) }
        val (clip, h2) = peak { val d = ClipStore.draft(app, id)!!.copy(title = "Long", roles = roles); val part = File(dir, "bed.part")
            MediaKit.writeSound(Pcm.bed(Pcm.read(File(dir, "mix.pcm")), Pcm.read(File(dir, "voice.pcm")), d), part, app.cacheDir); ClipStore.save(app, id, d, part) }
        say("  saving it: ${SystemClock.elapsedRealtime() - t2} ms, peak heap $h2 MB"); made["long.mp4"] = clip
    }

    /** Cuts and scenes, on every kind of video there is; nobody talks in them. */
    private fun scout() {
        val cuts = Uri.fromFile(asset("cuts.mp4")).let { u -> val i = MediaKit.probe(app, u)!!; val (c, t) = timed { Scout.cuts(app, u, i) {} }; say("  cuts at ${c.toList()} in $t ms"); c }
        near("cuts", cuts.size, 3, 0); listOf(3000, 5000, 9000).forEachIndexed { i, t -> near("cut $i", cuts[i], t + lead("cuts.mp4"), 40) }
        for (n in listOf("cuts.mp4", "turned.mp4", "hevc.mp4", "small.mp4", "long.mp4")) {
            val u = Uri.fromFile(asset(n)); val i = MediaKit.probe(app, u)!!; val begin = LinkedHashMap<Int, Long>(); val t0 = SystemClock.elapsedRealtime()
            val (l, heap) = peak { Scout.scenes(app, u, i) { s, _ -> begin.getOrPut(s) { SystemClock.elapsedRealtime() - t0 } } }
            say("  scenes in $n: ${l.map { "${it.fromMs}..${it.toMs} people ${it.people}" }} in ${SystemClock.elapsedRealtime() - t0} ms, stages begin at ${begin.values}, peak heap $heap MB")
            must(l.isNotEmpty() && l.all { it.fromMs in 0 until it.toMs && it.toMs <= i.durationMs }) { "$n: bad scenes" }
        }
    }

    /** Telling people apart in the longest film: two made-up voices taking turns. Only for time and memory: to the networks a buzz is no person. */
    private fun voices() {
        val dir = File(app.cacheDir, "voices").apply { deleteRecursively(); mkdirs() }; val turn = RATE * 5 / 2
        val one = Array(2) { k -> val f0 = if (k == 0) 115.0 else 210.0; val fm = if (k == 0) listOf(600.0, 1100.0, 2500.0) else listOf(450.0, 2100.0, 2900.0)
            ShortArray(turn) { i -> val t = i / RATE.toDouble(); val ph = 2 * PI * (f0 * t - 0.12 * f0 * cos(2 * PI * 0.9 * t) / (2 * PI * 0.9)); val mv = 1 + 0.25 * sin(2 * PI * 1.3 * t); var s = 0.0
                for (h in 1..25) s += sin(h * ph) * fm.indices.sumOf { n -> exp(-((h * f0 - fm[n] * mv) / (90 + 40 * n)).pow(2)) / (n + 1) }
                (s * sqrt(max(0.0, sin(2 * PI * 2.1 * t))) * 6000).toInt().coerceIn(-32000, 32000).toShort() } }
        Pcm.write(File(dir, "mix.pcm"), ShortArray(msToSamples(MAX_CLIP_MS)).also { x -> for (k in 0 until x.size / (turn + RATE / 2)) one[k % 2].copyInto(x, k * (turn + RATE / 2)) })
        val t = SystemClock.elapsedRealtime(); val (h, heap) = peak { Voices.heard(app, dir) {} }; val took = SystemClock.elapsedRealtime() - t
        val roles = Voices.roles(h, 0, MAX_CLIP_MS)
        say("  voices in 3:30: $took ms, peak heap $heap of ${Runtime.getRuntime().maxMemory() shr 20} MB, ${roles.map { "${it.name}: ${it.cues.size} lines" }}"); must(roles.isNotEmpty()) { "nobody found" }
    }

    private fun memory() {
        val clip = made["long.mp4"] ?: throw AssertionError("no long clip"); val n = clip.roles.size
        // As in a game: the takes sit in the session while the film is mixed
        val takes = (0 until n).associateWith { Performance(speech(clip.lengthMs, it + 1), listOf(FxSlot("monster"), FxSlot("reverb"))) }
        val film = Film(0, clip.id, List(n) { Part(it, 0, it, it) }); val file = File(app.cacheDir, "reel-test.aac"); val t = SystemClock.elapsedRealtime()
        val (r, heap) = peak { val (pcm, mouths) = mixFilm(clip, film, takes) { Bed.of(app, clip) }; val t2 = SystemClock.elapsedRealtime(); say("  mix of 3:30 with $n voices and 2 effects each: ${t2 - t} ms"); file.writeBytes(Codec.encode(pcm)); say("  its AAC copy: ${SystemClock.elapsedRealtime() - t2} ms, ${file.length() / 1024} KB"); pcm to mouths }
        say("  peak heap $heap of ${Runtime.getRuntime().maxMemory() shr 20} MB"); near("length", r.first.size, msToSamples(clip.lengthMs), 0); near("mouths", r.second.size, n, 0)
    }
}
