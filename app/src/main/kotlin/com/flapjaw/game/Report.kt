package com.flapjaw.game

import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.UUID
import java.util.concurrent.Executors
import org.json.JSONArray
import org.json.JSONObject

/**
 * Tells the developer's manager app that this phone uses the app, and brings back what the developer has to say: a message, an
 * update that is needed, a block. Without an address it does nothing at all, and no failure here may ever be noticed.
 * The keys are no secrets: they can hand in reports of this app and read nothing.
 */
object Report {
    /** Tests and emulators must not turn up among the real phones. */
    internal fun address(hardware: String = Build.HARDWARE) =
        if (hardware in setOf("robolectric", "goldfish", "ranchu")) "" else "https://ezlmbhfqbwkiylagylrj.supabase.co/rest/v1/rpc/report"
    internal var url = address()
    private const val APIKEY = "sb_publishable_vIugnWSfIbBjua8WKs13rg_tmnWfXIT"
    private const val APP = "ververoo"
    private const val KEY = "ververoo_56d8d154252a639adc2c983e"
    private const val EVERY = 120_000L

    /** [id] as text, whatever the server uses. */
    class News(val id: String, val title: String, val body: String)

    /** What the last answer said. Main thread. */
    var latest: String? = null; private set
    var required = false; private set
    var message: String? = null; private set
    var news = emptyList<News>(); private set
    /** Called on the main thread after every answer. */
    var changed: () -> Unit = {}
    /** The app was opened, not merely looked at again. */
    var opened = true

    private val main = Handler(Looper.getMainLooper())
    private val work = Executors.newSingleThreadExecutor { Thread(it, "report").apply { isDaemon = true } }
    private lateinit var app: Context
    private var edition: String? = null
    private var lang = { "fa" }
    private val prefs get() = app.getSharedPreferences("report", 0)
    private val tick = Runnable { beat() }

    val on get() = url.isNotEmpty()
    /** Stays until the server takes it back. */
    val blocked get() = on && prefs.getBoolean("blocked", false)

    fun start(context: Context, edition: String?, lang: () -> String) {
        this.edition = edition; this.lang = lang
        if (this::app.isInitialized) return
        app = context.applicationContext
        val before = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            try { crash(e.toString(), e.stackTraceToString()) } catch (_: Throwable) {} // the crash itself matters more
            before?.uncaughtException(t, e)
        }
    }

    /** Call when a window of the app comes on screen and leaves it. The old one may leave after the new one came. */
    fun front(window: Any, here: Boolean) {
        if (here) shown = window else if (shown === window) shown = null else return
        main.removeCallbacks(tick); if (here) beat()
    }
    private var shown: Any? = null

    private fun beat() {
        if (!on) return
        val type = if (opened) "open" else "beat"; opened = false
        work.execute { if (post(type) == "ok") flush() }
        main.postDelayed(tick, EVERY)
    }

    fun seen(id: String) {
        prefs.edit().putStringSet("seen", prefs.getStringSet("seen", emptySet())!! + id).apply()
        news = news.filter { it.id != id }
    }

    /** [then] hears on the main thread whether it has arrived. If not, it goes with a later report. */
    fun feedback(text: String, contact: String, then: (Boolean) -> Unit) {
        val id = keep("feedback", JSONObject().put("text", cut(text, 4000)).apply { if (contact.isNotBlank()) put("contact", cut(contact.trim(), 200)) })
        work.execute { val sent = id in flush(); main.post { then(sent) } }
    }

    /** Keeps it for the next start. */
    fun crash(error: String, stack: String) {
        if (on) keep("crash", JSONObject().put("error", cut(clean(error), 300)).put("stack", cut(clean(stack), 8000)).put("version", version()))
    }

    /** What an error says may hold a name, a file or a number of the person. */
    internal fun clean(s: String) = s
        .replace(Regex("\"[^\"\n]*\"|'[^'\n]*'|«[^»\n]*»|“[^”\n]*”|`[^`\n]*`"), "*")
        .replace(Regex("\\S+@\\S+\\.\\S+"), "*")
        .replace(Regex("(?<![\\w.])/[^\n:)]*"), "*")
        .replace(Regex("\\d{5,}"), "*")

    /** The server refuses a zero character and half an emoji. */
    private fun cut(s: String, max: Int) = s.replace("\u0000", "").take(max).let { if (it.lastOrNull()?.isHighSurrogate() == true) it.dropLast(1) else it }
    private fun version() = app.packageManager.getPackageInfo(app.packageName, 0).versionName.orEmpty().take(40)

    @Synchronized private fun kept() = try { JSONArray(prefs.getString("kept", "[]")) } catch (_: Exception) { JSONArray() }
    @Synchronized private fun keep(type: String, data: JSONObject): String {
        val id = UUID.randomUUID().toString(); val old = kept().items()
        val same = old.filter { it.getString("type") == type }.takeLast(if (type == "crash") 4 else 19)
        save(old.filter { it.getString("type") != type } + same + JSONObject().put("type", type).put("id", id).put("data", data))
        return id
    }
    @Synchronized private fun drop(id: String) = save(kept().items().filter { it.getString("id") != id })
    /** At once: after a crash there is no later. */
    private fun save(all: List<JSONObject>) { prefs.edit().putString("kept", JSONArray(all).toString()).commit() }
    private fun JSONArray.items() = (0 until length()).map { getJSONObject(it) }

    /** Sends what was kept and says what has arrived. */
    private fun flush(): Set<String> {
        val sent = HashSet<String>()
        for (x in kept().items()) {
            val id = x.getString("id"); val answer = post(x.getString("type"), id, x.getJSONObject("data"))
            if (answer == "ok") sent += id else if (answer != "bad_request") break
            drop(id)
        }
        return sent
    }

    /** "ok", the server's error, or null if it could not be reached. */
    private fun post(type: String, id: String? = null, data: JSONObject? = null): String? = try {
        if (!on) null else {
            val body = JSONObject().put("v", 1).put("app", APP).put("key", KEY).put("type", type).put("device", device())
                .put("name", "${Build.MANUFACTURER} ${Build.MODEL}".take(80)).put("platform", "android").put("os", "Android ${Build.VERSION.RELEASE}".take(60))
                .put("version", version()).put("lang", lang())
                .putOpt("edition", edition).putOpt("id", id).putOpt("data", data)
            val c = URL(url).openConnection() as HttpURLConnection
            try {
                c.connectTimeout = 10_000; c.readTimeout = 10_000; c.requestMethod = "POST"; c.doOutput = true
                c.setRequestProperty("apikey", APIKEY); c.setRequestProperty("Content-Type", "application/json")
                c.outputStream.use { it.write(body.toString().toByteArray()) }
                when (c.responseCode) {
                    200 -> {
                        val answer = JSONObject(c.inputStream.use { it.readBytes().decodeToString() })
                        if (answer.optBoolean("ok")) { take(answer); "ok" } else answer.optString("error")
                    }
                    400 -> "bad_request"
                    else -> null
                }
            } finally { c.disconnect() }
        }
    } catch (_: Exception) { null }

    private fun take(answer: JSONObject) {
        prefs.edit().putBoolean("blocked", answer.optBoolean("blocked")).apply()
        val update = answer.optJSONObject("update"); val seen = prefs.getStringSet("seen", emptySet())!!
        val fresh = answer.optJSONArray("announcements")?.items().orEmpty().map { News(it.getString("id"), pick(it.optJSONObject("title")).orEmpty(), pick(it.optJSONObject("body")).orEmpty()) }
        main.post {
            latest = update?.text("latest"); required = update?.optBoolean("required") == true; message = pick(update?.optJSONObject("message"))
            news = fresh.filter { it.id !in seen }
            changed()
        }
    }

    /** The app's language, or else the other one. */
    private fun pick(pair: JSONObject?) = pair?.run { text(lang()) ?: text("fa") ?: text("en") }
    private fun JSONObject.text(name: String) = if (isNull(name)) null else getString(name).ifBlank { null }

    /** The same for as long as the app is signed with the same key and the phone is not reset. */
    fun device(): String {
        @Suppress("HardwareIds") val own = Settings.Secure.getString(app.contentResolver, Settings.Secure.ANDROID_ID)
        if (!own.isNullOrBlank()) return hash("android", own.lowercase())
        val made = prefs.getString("random", null) ?: UUID.randomUUID().toString().also { prefs.edit().putString("random", it).apply() }
        return hash("random", made)
    }
    internal fun hash(kind: String, raw: String) =
        MessageDigest.getInstance("SHA-256").digest("chobakk-manager:$kind:$raw".toByteArray()).joinToString("") { "%02x".format(java.util.Locale.ROOT, it) }
}
