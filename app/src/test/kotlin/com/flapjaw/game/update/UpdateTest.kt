package com.flapjaw.game.update

import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.content.Intent
import android.content.pm.PackageInstaller
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.TextView
import com.flapjaw.game.MainActivity
import com.flapjaw.game.Shot
import com.flapjaw.game.T
import com.flapjaw.game.play.Sessions
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import org.robolectric.shadow.api.Shadow
import org.robolectric.shadows.ShadowLooper
import java.io.File
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.security.MessageDigest
import java.util.Collections
import java.util.Random
import java.util.concurrent.CountDownLatch
import kotlin.concurrent.thread

/** A small GitHub with bad habits: one page about the newest release, a redirect to its file, and lines that drop. */
private class Hub {
    class File(val code: Int, val version: String, val bytes: ByteArray) { val sha = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) } }
    private val door = ServerSocket(0, 50, InetAddress.getByName("127.0.0.1")); val url = "http://127.0.0.1:${door.localPort}"
    @Volatile var newest = file(90_000, "9.0.0"); val files = HashMap<String, File>()
    @Volatile var down = false; @Volatile var ranges = true; @Volatile var spoilt = false
    /** Bytes until the line drops, for each of the next answers. */
    val cuts: MutableList<Int> = Collections.synchronizedList(ArrayList())
    /** After so many bytes the line falls silent until [go]. */
    @Volatile var silentAt = -1; val go = CountDownLatch(1); val reached = CountDownLatch(1)
    /** Where each answer with a piece of the file began, and all the bytes sent. */
    val began: MutableList<Int> = Collections.synchronizedList(ArrayList()); @Volatile var sent = 0; @Volatile var asked = 0
    init { thread(isDaemon = true) { while (true) { val s = try { door.accept() } catch (e: java.io.IOException) { break }; thread(isDaemon = true) { try { s.use { serve(it) } } catch (e: java.io.IOException) {} } } } }
    fun file(code: Int, version: String) = File(code, version, ByteArray(3_000_000).also { Random(code.toLong()).nextBytes(it) })
    fun close() = door.close()
    fun json(f: File = newest) = """{"versionCode":${f.code},"version":"${f.version}","notes":"New films","apk":"ververoo-${f.version}.apk","size":${f.bytes.size},"sha256":"${f.sha}"}"""

    private fun serve(s: Socket) {
        val i = s.getInputStream().bufferedReader(); val path = (i.readLine() ?: return).split(' ')[1]; var from = 0
        while (true) { val l = i.readLine() ?: return; if (l.isEmpty()) break; if (l.startsWith("Range: bytes=")) from = l.substringAfter('=').removeSuffix("-").toInt() }
        val o = s.getOutputStream(); fun head(t: String) = o.write((t + "\r\nConnection: close\r\n\r\n").replace("\n", "\r\n").replace("\r\r", "\r").toByteArray())
        if (down) return head("HTTP/1.1 503 Down\nContent-Length: 0")
        if (path == "/latest/download/latest.json") { asked++; val b = json().toByteArray(); head("HTTP/1.1 200 OK\nContent-Length: ${b.size}"); return o.write(b) }
        if (path.startsWith("/download/")) return head("HTTP/1.1 302 Found\nLocation: $url/blob/${path.split('/')[2]}\nContent-Length: 0")
        files["v" + newest.version] = newest; val f = files.getValue(path.substringAfterLast('/')); if (!ranges) from = 0
        val b = f.bytes.copyOfRange(from, f.bytes.size); if (spoilt) b[b.size - 1]++
        // Another ETag each time, as if the file had been put there anew
        head((if (from > 0) "HTTP/1.1 206 Partial Content\nContent-Range: bytes $from-${f.bytes.size - 1}/${f.bytes.size}" else "HTTP/1.1 200 OK") + "\nETag: \"${began.size}\"\nContent-Length: ${b.size}"); began += from
        val end = if (cuts.isEmpty()) b.size else minOf(b.size, cuts.removeAt(0)); var at = 0
        while (at < end) {
            if (silentAt in 0..at) { silentAt = -1; o.flush(); reached.countDown(); go.await() }
            val n = minOf(8192, end - at); o.write(b, at, n); at += n; sent += n
        }
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xhdpi")
class UpdateTest {
    private val sha = "ab".repeat(32)
    private fun json(apk: String = "flapjaw-0.2.0.apk", size: Long = 5, sha: String = this.sha) =
        """{"versionCode":200,"version":"0.2.0","notes":"New films","apk":"$apk","size":$size,"sha256":"$sha"}"""

    @Test fun readsRelease() { val r = Updater.parse(json()); assertEquals(200, r.code); assertEquals("New films", r.notes) }
    @Test fun refusesOddReleases() {
        for (bad in listOf(json(apk = "../x.apk"), json(apk = "http://x/y.apk"), json(size = 0), json(size = 1L shl 40), json(sha = "12"), "{}", "hi"))
            assertTrue(bad, runCatching { Updater.parse(bad) }.isFailure)
    }

    // ---- fetching ----
    private val hub = Hub()
    private val app get() = RuntimeEnvironment.getApplication()
    private lateinit var door: ActivityController<MainActivity>
    private val act get() = door.get()
    private val jobs get() = app.getSystemService(JobScheduler::class.java)!!
    private val dir get() = File(app.filesDir, "update")
    private val part get() = File(dir, hub.newest.sha + ".part").length().toInt()

    @Before fun up() { killed(); Shot.english(); Updater.site = hub.url }
    @After fun down() { killed(); Updater.site = "http://127.0.0.1:9"; hub.go.countDown(); hub.close() }
    private fun field(name: String) = Updater::class.java.getDeclaredField(name).apply { isAccessible = true }
    /** What is left of the updater when Android ends the game: nothing but its files. */
    private fun killed() {
        Updater.paused(); Updater.halt(); if (hub.reached.count == 0L) hub.go.countDown()
        for (i in 1..1000) { if (field("worker").get(Updater) == null) break; Updater.halt(); Thread.sleep(20) }
        assertNull(field("worker").get(Updater)); field("found").set(Updater, null); Updater.cancel(); ShadowLooper.idleMainLooper()
    }
    private fun open() { door = Shot.build().setup() }
    private fun until(what: String, ok: () -> Boolean) { for (i in 1..1500) { ShadowLooper.idleMainLooper(); if (ok()) return; Thread.sleep(20) }; fail("waited for $what; note '${Updater.note}', wait '${Updater.wait}', part $part") }
    private fun done() = until("the end of the work") { field("worker").get(Updater) == null }
    private fun all(v: View = act.root): List<View> = listOf(v) + if (v is ViewGroup) (0 until v.childCount).flatMap { all(v.getChildAt(it)) } else emptyList()
    private fun has(s: String) = all().any { (it as? TextView)?.text?.toString() == s }
    private fun tap(s: String) { all().last { (it as? TextView)?.text?.toString() == s }.performClick(); ShadowLooper.idleMainLooper() }
    private fun arrived() { until("the file") { Updater.ready }; done(); assertArrayEquals(hub.newest.bytes, File(dir, hub.newest.sha + ".apk").readBytes()); assertEquals("nothing else is left", 1, dir.list()!!.size); assertTrue("no job either", jobs.allPendingJobs.isEmpty()) }

    @Test fun comesByItselfAndWaitsForTheTap() {
        open(); arrived(); assertEquals(listOf(0), hub.began.toList())
        assertTrue(has(T("about.ready", "9.0.0"))); assertNull("installs nothing by itself", shadowOf(act).nextStartedActivity); assertTrue(app.packageManager.packageInstaller.mySessions.isEmpty())
        // Opened again: asks for news, fetches nothing
        killed(); open(); assertTrue("known at once", has(T("about.ready", "9.0.0"))); done(); assertEquals(2, hub.asked); assertEquals(1, hub.began.size)
        // A look at another app is no reason to ask, an hour is
        door.pause().resume(); done(); assertEquals(2, hub.asked)
        door.pause(); org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofMinutes(61)); door.resume(); until("a new question") { hub.asked == 3 }
        // Installed meanwhile
        done(); hub.newest = hub.file(1, "0.0.1"); Updater.check(); until("tidying up") { dir.list()!!.isEmpty() }; until("the page") { !has(T("about.ready", "9.0.0")) }
    }

    @Test fun goesOnAfterEachCut() {
        hub.cuts += listOf(400_000, 0, 900_000, 700_000); open(); arrived()
        assertEquals("each time from where it stopped, whatever the ETag", listOf(0, 400_000, 400_000, 1_300_000, 2_000_000), hub.began.toList()); assertEquals("not a byte twice", 3_000_000, hub.sent)
    }

    @Test fun saysItWaitsOnlyWhileItWaits() {
        hub.cuts += 400_000; hub.silentAt = 1_000_000; open(); until("the cut") { Updater.wait == "about.waits" }
        hub.reached.await(); until("the second piece") { part > 1_300_000 }; assertEquals("", Updater.wait); hub.go.countDown(); arrived()
    }

    @Test fun keepsWhatItHasWithoutRange() {
        hub.ranges = false; hub.cuts += listOf(2_000_000, 500_000); open(); var most = 0
        until("the file") { val p = part; if (!Updater.ready) { assertTrue("$p after $most", p >= most || Updater.ready); most = p }; Updater.ready }; arrived(); assertEquals(3, hub.began.size)
    }

    @Test fun aDamagedFileIsNeverKept() {
        hub.spoilt = true; open(); until("giving up") { hub.began.size == 2 && !Updater.fetching }; done()
        assertFalse(Updater.ready); assertTrue("not a third time by itself", has(T("about.newVersion", "9.0.0"))); assertEquals(0, dir.list()!!.size)
        killed(); open(); done(); assertEquals(2, hub.began.size)
        hub.spoilt = false; act.go(AboutScreen(act)); tap(T("about.get")); arrived(); assertTrue(has(T("about.install")))
    }

    @Test fun goesOnWithoutTheGameAndWhenOpenedAgain() {
        hub.silentAt = 1_000_000; open(); hub.reached.await(); until("a million") { part > 900_000 }
        val i = jobs.allPendingJobs.single(); assertTrue("also after a restart", i.isPersisted); assertEquals(android.app.job.JobInfo.NETWORK_TYPE_NOT_ROAMING, i.networkType)
        hub.down = true; killed(); val had = part; assertTrue("$had", had > 900_000); assertEquals("stays with Android", 1, jobs.allPendingJobs.size)
        // GitHub can't be reached: Android is to try again later
        fun job(): FetchJob { val s = Robolectric.buildService(FetchJob::class.java).create().get(); assertTrue(s.onStartJob(Shadow.newInstanceOf(JobParameters::class.java))); return s }
        var s = job(); done(); assertTrue(shadowOf(s).isJobFinished); assertTrue(shadowOf(s).isRescheduleNeeded); assertEquals(had, part)
        // The next time all goes well, and the game wasn't opened
        hub.down = false; killed(); s = job(); until("the file") { Updater.ready }; done(); assertTrue(shadowOf(s).isJobFinished); assertFalse(shadowOf(s).isRescheduleNeeded); assertEquals(listOf(0, had), hub.began.toList())
        hub.down = true; killed(); open(); assertTrue("there at once, also offline", has(T("about.ready", "9.0.0")))
    }

    @Test fun openedWithoutInternet() {
        hub.down = true; open(); act.go(AboutScreen(act)); tap(T("about.check")); until("the answer") { has(T("about.offline")) }
        hub.down = false; until("the internet") { Updater.found != null }; arrived()
    }

    @Test fun aNewerReleaseTakesOver() {
        hub.silentAt = 1_000_000; open(); hub.reached.await(); until("a million") { part > 900_000 }; val old = hub.newest.sha
        hub.newest = hub.file(90_100, "9.1.0"); Updater.check(); hub.go.countDown(); arrived(); assertEquals("9.1.0", Updater.found!!.version); assertFalse(File(dir, "$old.part").exists())
    }

    @Test fun theSwitch() {
        hub.silentAt = 1_000_000; open(); hub.reached.await(); until("a million") { part > 900_000 }
        act.go(AboutScreen(act)); val s = { all().filterIsInstance<CheckBox>().single() }; assertTrue(s().isChecked); s().performClick(); hub.go.countDown(); done()
        val had = part; assertFalse(Updater.ready); assertTrue(jobs.allPendingJobs.isEmpty()); act.home(); assertTrue(has(T("about.newVersion", "9.0.0")))
        killed(); open(); done(); assertEquals("asks, but fetches nothing", 1, hub.began.size)
        act.go(AboutScreen(act)); assertFalse(s().isChecked); s().performClick(); arrived(); assertEquals(listOf(0, had), hub.began.toList())
    }

    // ---- installing ----
    @Test fun oneTapInstalls() {
        open(); arrived(); all().last { (it as? TextView)?.text?.toString() == T("about.ready", "9.0.0") }.performClick(); assertEquals("about.confirm", Updater.note)
        until("the installer") { !Updater.installing }; assertEquals(1, app.packageManager.packageInstaller.mySessions.size)
        // The pretend installer answers without saying what; the real one does, to the new version
        InstallAnswer().onReceive(app, Intent().putExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_SUCCESS)); assertEquals(MainActivity::class.java.name, shadowOf(app).nextStartedActivity.component!!.className)
    }

    @Test fun nothingComesUpInAGame() {
        open(); arrived(); tap(T("about.ready", "9.0.0")); act.session = Sessions.local(act)
        InstallAnswer().onReceive(app, Intent().putExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_PENDING_USER_ACTION).putExtra(Intent.EXTRA_INTENT, Intent("confirm")))
        assertNull(shadowOf(act).nextStartedActivity); act.session = null; door.pause().resume(); assertNull("nor later", shadowOf(act).nextStartedActivity)
    }

    @Test fun checksOnceMoreBeforeInstalling() {
        open(); arrived(); File(dir, hub.newest.sha + ".apk").run { writeBytes(readBytes().also { it[5]++ }) }; tap(T("about.ready", "9.0.0"))
        until("the refusal") { Updater.note == "about.failInstall" }; assertTrue(app.packageManager.packageInstaller.mySessions.isEmpty()); arrived(); assertEquals("fetched anew", 2, hub.began.size)
    }

    @Test fun about() {
        hub.newest = hub.file(1, "0.0.1"); val app = Shot.app(); assertEquals(java.io.File("VERSION").readText().trim(), Updater.version(app))
        app.go(AboutScreen(app)); Shot.save(app.root, "about")
    }
}
