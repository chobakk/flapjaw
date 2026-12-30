package com.flapjaw.game.editor

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.Process
import android.os.SystemClock
import android.util.Log
import com.flapjaw.game.MainActivity
import com.flapjaw.game.Prefs
import com.flapjaw.game.T
import com.flapjaw.game.model.Clip
import java.io.File
import kotlin.concurrent.thread
import kotlin.math.ceil

/**
 * The film being made. It takes minutes, so it goes on without its page, with the screen off and while the player does
 * something else; [MakingService] keeps Android from ending the game meanwhile. If it does all the same, [resume] goes on
 * where it stopped. One at a time. To be called from the main thread.
 */
object Making {
    class Job(val picked: Uri, val uri: Uri, val info: VideoInfo, val part: IntRange, val name: String) {
        @Volatile var far = 0f; @Volatile internal var stopped = false
        /** The game was in the background: Android may have taken the decoders away. */
        @Volatile var away = false
        /** When it began, and how much was done then. */
        internal var since = 0L; internal var from = 0f
        internal var worker: Thread? = null
        /** Minutes to go as far as one can tell, 0 before that. */
        fun left(): Int { val t = SystemClock.elapsedRealtime() - since; val d = far - from; return if (since == 0L || t < 15_000 || d < 0.03f) 0 else ceil((1 - far) / d * t / 60_000).toInt() }
    }
    /** What the page of the job gets to know. */
    interface Watcher { /** Somebody can see the page. */ val here: Boolean; fun far(j: Job); fun made(j: Job, c: Clip); fun failed(j: Job, e: Throwable) }

    var now: Job? = null; private set
    var watcher: Watcher? = null
    /** Hears of the end when nobody sees the page; null means that it failed. */
    var news: ((Clip?) -> Unit)? = null
    private val main = Handler(Looper.getMainLooper())
    private fun note(ctx: Context) = File(ctx.filesDir, "making.json")

    fun begin(ctx: Context, j: Job) {
        val app = ctx.applicationContext; runCatching { note(app).writeText(j.name + "\n" + Look(j.picked, j.uri, j.info, listOf(Scene(j.part.first, j.part.last, 0, emptyList(), 0, 0f)), false).write()) }
        runCatching { app.contentResolver.takePersistableUriPermission(j.picked, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        work(app, j); serve(app)
    }
    /** Keeps Android from ending the game while there is a job. Also asked for when the game comes to the front: a service that Android brought back in the background may not have been allowed to do its work. */
    fun serve(ctx: Context) {
        if (now != null) try { ctx.startService(Intent(ctx, MakingService::class.java)) } catch (e: Exception) { Log.w("flapjaw", "no service", e) } // it goes on as long as Android lets it
    }
    /** Goes on with what was interrupted when Android ended the game. */
    fun resume(ctx: Context) {
        if (now != null || !note(ctx).exists()) return
        val j = runCatching { note(ctx).readText().let { s -> val l = Look.read(s.substringAfter("\n")); Job(l.picked, l.uri, l.info, l.scenes[0].run { fromMs..toMs }, s.substringBefore("\n")) } }.getOrNull()
        if (j == null) note(ctx).delete() else begin(ctx, j)
    }
    fun stop(ctx: Context) { now?.stopped = true; finish(ctx.applicationContext) }

    private fun finish(app: Context) {
        val j = now ?: return; now = null; note(app).delete(); app.stopService(Intent(app, MakingService::class.java)); MakingService.gone(app)
        runCatching { app.contentResolver.releasePersistableUriPermission(j.picked, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
    }

    private var last: Thread? = null
    private fun work(app: Context, j: Job) {
        now = j; val before = last; var told = 0L
        last = thread(name = "own video") {
            Process.setThreadPriority(5) // behind the pages and the sound, but from 10 on Android may keep it, and the networks' threads, on the slow cores
            before?.join() // one that was stopped may need a moment
            val awake = app.getSystemService(PowerManager::class.java).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "ververoo:video").apply { acquire(3 * 3_600_000L) }
            var c: Clip? = null; var bad: Throwable? = null
            try { do { bad = null; j.away = false
                try { c = OwnVideo.make(app, j.uri, j.info, j.part, j.name) { f ->
                    if (j.stopped) throw Cancelled()
                    j.far = f; val t = SystemClock.elapsedRealtime(); if (j.since == 0L) { j.since = t; j.from = f }
                    if (t - told > 100) { told = t; main.post { if (now === j) { watcher?.far(j); MakingService.show(app, j) } } }
                } } catch (e: Throwable) { bad = e; if (e !is Cancelled) Log.w("flapjaw", "own video", e) } // also out of memory
            } while (bad != null && j.away && !j.stopped) } finally { awake.release() }
            main.post {
                val film = c; if (now !== j) { if (film != null) ClipStore.delete(app, film.id); return@post }
                val w = watcher; val alone = w?.here != true; finish(app)
                if (film != null) { if (alone) ClipStore.setTry(app, film.id, false); MakingService.ready(app, film); w?.made(j, film) } else { if (alone) MakingService.failed(app); w?.failed(j, bad!!) }
                if (alone) news?.invoke(film)
            }
        }
    }
}

/** Shows that the game is at work while [Making] is. */
class MakingService : Service() {
    override fun onBind(i: Intent?) = null
    override fun onStartCommand(i: Intent?, flags: Int, id: Int): Int {
        if (T.english().isEmpty()) T.load(this, Prefs(this).language) // Android brought back the game without its page
        try { startForeground(WORK, notice(this, Making.now)) } catch (e: Exception) { Log.w("flapjaw", "in front", e) }
        Making.resume(this); if (Making.now == null) stopSelf()
        return START_STICKY
    }

    companion object {
        private const val WORK = 1; private const val NEWS = 2; private var shown = -1
        private fun manager(ctx: Context) = ctx.getSystemService(NotificationManager::class.java)
        private fun build(ctx: Context, channel: String, name: String, level: Int, film: String? = null): Notification.Builder {
            manager(ctx).createNotificationChannel(NotificationChannel(channel, T(name), level))
            val open = Intent(ctx, MainActivity::class.java).setAction(Intent.ACTION_MAIN).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP).putExtra(FILM, film ?: "")
            return Notification.Builder(ctx, channel).setSmallIcon(android.R.drawable.ic_media_play).setContentIntent(PendingIntent.getActivity(ctx, level, open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
        }
        /** What the notification opens: the id of a film, or empty for the one being made. */
        const val FILM = "made"
        private fun notice(ctx: Context, j: Making.Job?): Notification = build(ctx, "making", "own.channel_work", NotificationManager.IMPORTANCE_LOW).setOngoing(true).setOnlyAlertOnce(true)
            .setContentTitle(T("own.making")).setContentText(left(j)).setProgress(100, ((j?.far ?: 0f) * 100).toInt(), (j?.far ?: 0f) == 0f).build()
        fun left(j: Making.Job?): String = (j?.left() ?: 0).let { if (it == 0) T("own.left_unknown") else if (it == 1) T("own.left_1") else T("own.left_n", it) }
        fun show(ctx: Context, j: Making.Job) { val p = (j.far * 100).toInt(); if (p != shown) { shown = p; manager(ctx).notify(WORK, notice(ctx, j)) } }
        fun ready(ctx: Context, c: Clip) { manager(ctx).notify(NEWS, build(ctx, "ready", "own.channel_ready", NotificationManager.IMPORTANCE_DEFAULT, c.id).setAutoCancel(true).setContentTitle(T("own.ready")).setContentText(c.title).build()) }
        fun failed(ctx: Context) { manager(ctx).notify(NEWS, build(ctx, "ready", "own.channel_ready", NotificationManager.IMPORTANCE_DEFAULT).setAutoCancel(true).setContentTitle(T("own.trouble")).setContentText(T("editor.import_failed")).build()) }
        fun gone(ctx: Context) { shown = -1; manager(ctx).cancel(WORK) }
        fun seen(ctx: Context) = manager(ctx).cancel(NEWS)
    }
}
