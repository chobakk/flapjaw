package com.flapjaw.game.update

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import android.os.Handler
import android.os.Looper
import com.flapjaw.game.MainActivity
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import kotlin.concurrent.thread

/** What latest.json on the release page says. */
class Release(val code: Int, val version: String, val notes: String, val apk: String, val size: Long, val sha256: String)

/**
 * Reads the newest GitHub release and installs it. Android itself refuses an APK that was not signed with
 * the key of the installed app, so a tampered file cannot replace the game.
 */
object Updater {
    const val REPO = "chobakk/flapjaw"
    private const val LATEST = "https://github.com/$REPO/releases/latest/download/"
    private const val MAX_APK = 500L * 1024 * 1024
    private val main = Handler(Looper.getMainLooper())
    /** The download in charge; an older one stops when this moves on. */
    @Volatile private var run = 0

    /** The newer version found by the last check, else null. */
    var found: Release? = null; private set
    private var onProblem: ((String) -> Unit)? = null
    /** Android's question to the player, kept until the game is on screen: nothing may open from the background. */
    private var question: Intent? = null
    private var front: MainActivity? = null

    fun version(ctx: Context): String = ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName.orEmpty()
    private fun code(ctx: Context) = ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionCode

    /** onResult gets false when GitHub could not be reached; then look at [found]. */
    fun check(ctx: Context, onResult: (Boolean) -> Unit) {
        val mine = code(ctx)
        thread(name = "update-check") {
            val r = runCatching {
                val json = open(LATEST + "latest.json").use { it.inputStream.use { s -> readSmall(s) } }
                parse(json).also { ctx.getSharedPreferences("update", 0).edit().putString("latest", json).apply() }
            }.getOrNull()
            main.post { if (r != null) found = r.takeIf { it.code > mine }; onResult(r != null) }
        }
    }

    /** What the last check found, so the notice on Home stays until the update is installed. */
    fun recall(ctx: Context) { if (found == null) found = ctx.getSharedPreferences("update", 0).getString("latest", null)?.let { runCatching { parse(it) }.getOrNull() }?.takeIf { it.code > code(ctx) } }

    /** Quiet check for Home, at most once a day. */
    fun checkDaily(ctx: Context, onFound: () -> Unit) {
        val p = ctx.getSharedPreferences("update", 0); val now = System.currentTimeMillis()
        if (now - p.getLong("checked", 0) in 0..86_400_000) return
        check(ctx) { ok -> if (ok) { p.edit().putLong("checked", now).apply(); if (found != null) onFound() } }
    }

    fun parse(json: String): Release {
        val o = JSONObject(json)
        val apk = o.getString("apk"); val sha = o.getString("sha256").lowercase()
        require(Regex("[A-Za-z0-9._-]+\\.apk").matches(apk) && Regex("[0-9a-f]{64}").matches(sha)) { "bad release file" }
        return Release(o.getInt("versionCode"), o.getString("version"), o.optString("notes"), apk, o.getLong("size").also { require(it in 1..MAX_APK) }, sha)
    }

    /** Download, verify, hand to the system installer. onProgress 0..99, and 100 once the installer has it; onFail gets a T key. */
    fun install(act: MainActivity, r: Release, onProgress: (Int) -> Unit, onFail: (String) -> Unit) {
        val me = ++run; onProblem = onFail; question = null
        val app = act.applicationContext
        thread(name = "update-download") {
            val file = File(app.cacheDir, "update-$me.apk")
            val problem = try {
                download(r, file, me) { p -> main.post { if (run == me) onProgress(minOf(p, 99)) } }
                if (run == me) { commit(app, file); main.post { if (run == me) onProgress(100) } }
                null
            } catch (e: IOException) { "about.failDownload" } catch (e: RuntimeException) { "about.failInstall" } // the installer refuses in several ways
            file.delete()
            if (problem != null) main.post { if (run == me) onFail(problem) }
        }
    }

    fun cancel() { run++; onProblem = null; question = null }

    private fun download(r: Release, file: File, me: Int, onProgress: (Int) -> Unit) {
        val sha = MessageDigest.getInstance("SHA-256"); var got = 0L; var shown = -1
        open("https://github.com/$REPO/releases/download/v${r.version}/${r.apk}").use { c ->
            c.inputStream.use { s -> file.outputStream().use { out ->
                val b = ByteArray(65536)
                while (run == me) {
                    val n = s.read(b); if (n < 0) break
                    got += n; if (got > r.size) throw IOException("too long")
                    out.write(b, 0, n); sha.update(b, 0, n)
                    val p = (got * 100 / r.size).toInt(); if (p != shown) { shown = p; onProgress(p) }
                }
            } }
        }
        if (run == me && (got != r.size || hex(sha.digest()) != r.sha256)) throw IOException("damaged download")
    }

    private fun commit(app: Context, file: File) {
        val pi = app.packageManager.packageInstaller
        pi.mySessions.forEach { pi.abandonSession(it.sessionId) } // earlier tries nobody confirmed; Android allows only so many
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply { setAppPackageName(app.packageName); setSize(file.length()) }
        pi.openSession(pi.createSession(params)).use { s ->
            s.openWrite("flapjaw", 0, file.length()).use { out -> file.inputStream().use { it.copyTo(out) }; s.fsync(out) }
            // FLAG_MUTABLE (API 31): the installer has to add its answer to this intent
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or if (Build.VERSION.SDK_INT >= 31) 0x02000000 else 0
            s.commit(PendingIntent.getBroadcast(app, 1, Intent(app, InstallAnswer::class.java), flags).intentSender)
        }
    }

    fun resumed(act: MainActivity) { front = act; ask() }
    fun paused() { front = null }
    private fun ask() { val a = front ?: return; question?.let { question = null; a.startActivity(it) } }

    fun answer(i: Intent) {
        when (i.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> { question = i.getParcelableExtra(Intent.EXTRA_INTENT); ask() }
            PackageInstaller.STATUS_SUCCESS -> {}
            PackageInstaller.STATUS_FAILURE_ABORTED -> onProblem?.invoke("about.stopped")
            else -> onProblem?.invoke("about.failInstall")
        }
    }

    private fun open(url: String): HttpURLConnection = (URL(url).openConnection() as HttpURLConnection).apply {
        connectTimeout = 15_000; readTimeout = 30_000; useCaches = false
        if (responseCode != 200) { val c = responseCode; disconnect(); throw IOException("HTTP $c") }
    }
    private inline fun <T> HttpURLConnection.use(f: (HttpURLConnection) -> T): T = try { f(this) } finally { disconnect() }
    private fun readSmall(s: java.io.InputStream): String {
        val out = java.io.ByteArrayOutputStream(); val b = ByteArray(8192)
        while (true) { val n = s.read(b); if (n < 0) return out.toString("UTF-8"); out.write(b, 0, n); if (out.size() > 65536) throw IOException("too long") }
    }
    private fun hex(b: ByteArray) = b.joinToString("") { "%02x".format(it) }
}

/** The system installer answers here. Not exported, so no other app can pretend to be it and have us open things. */
class InstallAnswer : BroadcastReceiver() { override fun onReceive(ctx: Context, i: Intent) = Updater.answer(i) }
