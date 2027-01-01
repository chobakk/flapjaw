package com.flapjaw.game.update

import android.app.PendingIntent
import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.ConnectivityManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.SystemClock
import com.flapjaw.game.MainActivity
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import kotlin.concurrent.thread

/** What latest.json on the release page says. */
class Release(val code: Int, val version: String, val notes: String, val apk: String, val size: Long, val sha256: String)

/**
 * Finds the newest GitHub release, fetches it bit by bit whenever there is a connection, and installs it when the player says so.
 * Android itself refuses an APK that was not signed with the key of the installed app, so a tampered file cannot replace the game.
 *
 * Not Android's DownloadManager: after five tries that bring nothing it throws away what it had, and a phone that is
 * online but can't reach GitHub gets there in a quarter of an hour. Here one thread does the work while the game is open, and
 * [FetchJob] has Android start it again when the game is closed, the line comes back or the phone was restarted.
 */
object Updater {
    const val REPO = "chobakk/flapjaw"
    internal var site = "https://github.com/$REPO/releases"
    private const val MAX_APK = 500L * 1024 * 1024
    private const val JOB = 1
    private const val HOUR = 3_600_000L
    private val main = Handler(Looper.getMainLooper())
    private lateinit var app: Context
    private val prefs get() = app.getSharedPreferences("update", 0)

    /** The newer version found by the last check, else null. */
    @Volatile var found: Release? = null; private set
    /** T keys: what came of the player's last tap, and why the download stands still. */
    @Volatile var note = ""; private set
    @Volatile var wait = ""; private set
    /** Called on the main thread whenever a page should look here again. */
    val watch = LinkedHashSet<() -> Unit>()
    private fun tell() { main.post { watch.toList().forEach { it() } } }

    fun version(ctx: Context): String = ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName.orEmpty()
    private fun code(ctx: Context) = ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionCode

    /** Whether new versions are fetched without being asked for. */
    var auto: Boolean
        get() = prefs.getBoolean("auto", true)
        set(on) { prefs.edit().putBoolean("auto", on).remove("asked").apply(); wake(true) }

    // ---- fetching ----
    private val lock = Object()
    private var worker: Thread? = null
    private var job: Pair<FetchJob, JobParameters>? = null
    /** GitHub should be asked for the newest version. */
    @Volatile private var due = false
    private var checked = 0L
    /** The worker should let go of what it is doing and look at everything anew. */
    @Volatile private var stir = false
    @Volatile private var front: MainActivity? = null

    // Named by checksum: pieces of two releases never mix, whatever the server says about them
    private val dir get() = File(app.filesDir, "update").apply { mkdirs() }
    private fun part(r: Release) = File(dir, r.sha256 + ".part")
    private fun file(r: Release) = File(dir, r.sha256 + ".apk")
    /** A file that arrives damaged twice would only eat the player's data; then it takes a tap. */
    private fun wanted(r: Release) = prefs.getInt("damaged", 0) < 2 && (auto || prefs.getString("asked", "") == r.sha256)
    val ready get() = found?.let { file(it).exists() } == true
    val fetching get() = found?.let { !file(it).exists() && wanted(it) } == true
    val percent get() = found?.let { (part(it).length() * 100 / it.size).toInt().coerceAtMost(99) } ?: 0

    private fun known(ctx: Context) { app = ctx.applicationContext; if (found == null) found = prefs.getString("latest", null)?.let { runCatching { parse(it) }.getOrNull() }?.takeIf { it.code > code(app) } }

    /** The game was opened. */
    fun recall(ctx: Context) { known(ctx); checked = 0 }
    fun resumed(act: MainActivity) {
        front = act; ask()
        due = true // asks at every opening, but a download that runs is only cut short for it now and then
        wake(checked == 0L || SystemClock.elapsedRealtime() - checked > HOUR)
    }
    fun paused() { front = null }

    /** The player asks for a check, or for the download of what was found. */
    fun check() { note = "about.checking"; due = true; tell(); wake(true) }
    fun get() { val r = found ?: return; prefs.edit().putString("asked", r.sha256).putInt("damaged", 0).apply(); note = ""; tell(); wake() }

    internal fun begin(s: FetchJob, p: JobParameters) { known(s); synchronized(lock) { job = s to p; wake() } }
    /** Android takes the connection or the time away. With the game in front the work goes on without the job. */
    internal fun halt() = synchronized(lock) { job = null; if (front == null) { stir = true; lock.notifyAll() } }

    private fun wake(anew: Boolean = false) = synchronized(lock) {
        if (anew) stir = true
        if (worker == null) worker = thread(name = "update", isDaemon = true) { work() } else lock.notifyAll()
    }

    private fun work() {
        Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND) // a game may be running
        var idle = 0 // tries in a row that brought nothing
        while (true) {
            stir = false
            if (due) look()
            val r = found; val had = r?.let { part(it).length() } ?: 0
            // What was installed or replaced meanwhile
            dir.listFiles()?.forEach { if (r == null || !it.name.startsWith(r.sha256)) it.delete() }
            wait = try { if (r != null && wanted(r) && !file(r).exists()) fetch(r); "" } catch (e: Full) { "about.full" } catch (e: IOException) { "about.waits" } catch (e: RuntimeException) { "about.waits" } // some phones' network code throws these, and a game may be running
            idle = if (r != null && part(r).length() > had) 0 else idle + 1
            tell()
            synchronized(lock) {
                val left = fetching
                // In front it tries for as long as it takes; otherwise the job knows better when it's worth it
                if (!left && !(due && front != null) || front == null && (idle > 2 || stir && job == null)) {
                    val j = job; job = null; worker = null
                    if (j != null) j.first.jobFinished(j.second, left) else if (!left) app.getSystemService(JobScheduler::class.java).cancel(JOB)
                    return
                }
                if (!stir) lock.wait(minOf(60_000L, 1000L shl minOf(idle, 6)))
            }
        }
    }

    private fun look() {
        val asked = note == "about.checking" || note == "about.offline"
        val got = runCatching { val json = open("$site/latest/download/latest.json").use { it.inputStream.use { s -> readSmall(s) } }; json to parse(json) }.getOrNull()
        if (got != null) {
            val (json, r) = got; prefs.edit().putString("latest", json).apply { if (r.sha256 != found?.sha256) remove("damaged") }.apply()
            found = r.takeIf { it.code > code(app) }; due = false; checked = SystemClock.elapsedRealtime()
        }
        if (asked) note = if (got == null) "about.offline" else if (found == null) "about.latest" else ""
        tell()
    }

    fun parse(json: String): Release {
        val o = JSONObject(json)
        val apk = o.getString("apk"); val sha = o.getString("sha256").lowercase()
        require(Regex("[A-Za-z0-9._-]+\\.apk").matches(apk) && Regex("[0-9a-f]{64}").matches(sha)) { "bad release file" }
        return Release(o.getInt("versionCode"), o.getString("version"), o.optString("notes"), apk, o.getLong("size").also { require(it in 1..MAX_APK) }, sha)
    }

    private class Full : IOException()

    /** Goes on where the part ends, and returns when the file is there and proven right, or early when stirred. */
    private fun fetch(r: Release) {
        val jobs = app.getSystemService(JobScheduler::class.java)
        // Scheduling it again would stop the one that runs
        if (jobs.allPendingJobs.none { it.id == JOB }) jobs.schedule(JobInfo.Builder(JOB, ComponentName(app, FetchJob::class.java)).setPersisted(true)
            .setRequiredNetworkType(3 /* NETWORK_TYPE_NOT_ROAMING, API 24 */).setBackoffCriteria(60_000, JobInfo.BACKOFF_POLICY_LINEAR).build())
        val part = part(r); val have = part.length()
        if (have < r.size) {
            @Suppress("DEPRECATION") if (app.getSystemService(ConnectivityManager::class.java).activeNetworkInfo?.isRoaming == true) throw IOException("roaming")
            if (dir.usableSpace < r.size - have) throw Full()
            open("$site/download/v${r.version}/${r.apk}", have).use { c -> receive(c, r, part, have) }
        }
        if (part.length() < r.size) return
        if (sha(part) != r.sha256) { part.delete(); prefs.edit().putInt("damaged", prefs.getInt("damaged", 0) + 1).apply(); throw IOException("damaged") }
        if (!part.renameTo(file(r))) throw IOException("can't rename")
    }

    private fun receive(c: HttpURLConnection, r: Release, part: File, have: Long) {
        // A server that can't skip sends all of it: what we have is read past, never thrown away
        val rest = c.responseCode == 206; var at = if (rest) have else 0L
        val says = if (rest) c.getHeaderField("Content-Range") == "bytes $have-${r.size - 1}/${r.size}" else (c.getHeaderField("Content-Length") ?: "${r.size}") == "${r.size}"
        if (!says) throw IOException("another file")
        wait = "" // it has the line again; without this About says "waiting" for the whole rest of the download
        var shown = -1; val b = ByteArray(65536)
        FileOutputStream(part, true).use { out -> c.inputStream.use { s ->
            while (!stir) {
                val n = s.read(b); if (n < 0) break
                if (at + n > r.size) throw IOException("too long")
                val skip = (have - at).coerceIn(0, n.toLong()).toInt(); out.write(b, skip, n - skip); at += n
                val p = percent; if (p != shown) { shown = p; tell() }
            }
        } }
        if (at < r.size && !stir) throw IOException("cut off")
    }

    // ---- installing ----
    /** The installation in charge; an older one stops when this moves on. */
    @Volatile private var run = 0
    var installing = false; private set
    /** Android's question to the player, kept until the game is on screen: nothing may open from the background. */
    private var question: Intent? = null

    /** Hands the fetched file to the system installer. Android closes the game when it goes through. */
    fun install() {
        val r = found ?: return; val me = ++run; question = null; installing = true; note = "about.confirm"; tell()
        thread(name = "update-install") {
            val bad = try { commit(r, me); false } catch (e: IOException) { true } catch (e: RuntimeException) { true } // the installer refuses in several ways
            main.post { if (run == me) { installing = false; if (bad) note = "about.failInstall"; tell(); wake() } }
        }
    }

    /** The player left the page: nothing may come up in the middle of a game. */
    fun cancel() { run++; installing = false; question = null; note = "" }

    private fun commit(r: Release, me: Int) {
        val pi = app.packageManager.packageInstaller
        pi.mySessions.forEach { pi.abandonSession(it.sessionId) } // earlier tries nobody confirmed; Android allows only so many
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply { setAppPackageName(app.packageName); setSize(r.size) }
        // API 31: an app may update itself without Android's question (2 is USER_ACTION_NOT_REQUIRED). Where Android wants to ask all the same, answer() gets the question
        if (Build.VERSION.SDK_INT >= 31) runCatching { params.javaClass.getMethod("setRequireUserAction", Int::class.javaPrimitiveType).invoke(params, 2) }
        pi.openSession(pi.createSession(params)).use { s ->
            val sha = s.openWrite("flapjaw", 0, r.size).use { out -> sha(file(r), out).also { s.fsync(out) } }
            // It may have lain here for weeks
            if (sha != r.sha256) { file(r).delete(); s.abandon(); throw IOException("damaged") }
            if (run != me) return s.abandon()
            // FLAG_MUTABLE (API 31): the installer has to add its answer to this intent
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or if (Build.VERSION.SDK_INT >= 31) 0x02000000 else 0
            s.commit(PendingIntent.getBroadcast(app, 1, Intent(app, InstallAnswer::class.java), flags).intentSender)
        }
    }

    private fun ask() { val a = front ?: return; question?.let { question = null; if (a.session == null) a.startActivity(it) } }

    fun answer(ctx: Context, i: Intent) {
        when (i.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> { question = i.getParcelableExtra(Intent.EXTRA_INTENT); ask() }
            // The new version is told. Android 10 and later don't let it open by itself, and say nothing about it
            PackageInstaller.STATUS_SUCCESS -> ctx.startActivity(Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            PackageInstaller.STATUS_FAILURE_ABORTED -> { note = "about.stopped"; tell() }
            else -> { note = "about.failInstall"; tell() }
        }
    }

    // ---- small tools ----
    private fun open(url: String, from: Long = 0): HttpURLConnection = (URL(url).openConnection() as HttpURLConnection).apply {
        connectTimeout = 15_000; readTimeout = 20_000; useCaches = false
        setRequestProperty("Accept-Encoding", "identity"); if (from > 0) setRequestProperty("Range", "bytes=$from-")
        val c = try { responseCode } catch (e: IOException) { disconnect(); throw e }
        if (c != 200 && !(c == 206 && from > 0)) { disconnect(); throw IOException("HTTP $c") }
    }
    private inline fun <T> HttpURLConnection.use(f: (HttpURLConnection) -> T): T = try { f(this) } finally { disconnect() }
    private fun readSmall(s: java.io.InputStream): String {
        val out = java.io.ByteArrayOutputStream(); val b = ByteArray(8192)
        while (true) { val n = s.read(b); if (n < 0) return out.toString("UTF-8"); out.write(b, 0, n); if (out.size() > 65536) throw IOException("too long") }
    }
    /** The checksum of a file, which is copied to [to] on the way. */
    private fun sha(f: File, to: java.io.OutputStream? = null): String {
        val d = MessageDigest.getInstance("SHA-256"); val b = ByteArray(65536)
        f.inputStream().use { s -> while (true) { val n = s.read(b); if (n < 0) break; d.update(b, 0, n); to?.write(b, 0, n) } }
        return d.digest().joinToString("") { "%02x".format(it) }
    }
}

/** The system installer answers here. Not exported, so no other app can pretend to be it and have us open things. */
class InstallAnswer : BroadcastReceiver() { override fun onReceive(ctx: Context, i: Intent) = Updater.answer(ctx, i) }

/** While this runs Android keeps the game's process awake for the download, also with the screen off and the game closed. */
class FetchJob : JobService() {
    override fun onStartJob(p: JobParameters): Boolean { Updater.begin(this, p); return true }
    override fun onStopJob(p: JobParameters): Boolean { Updater.halt(); return true }
}
