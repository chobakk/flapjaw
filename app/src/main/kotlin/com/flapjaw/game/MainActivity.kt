package com.flapjaw.game

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.net.Uri
import android.os.Bundle
import android.os.Parcelable
import android.view.TextureView
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.FrameLayout
import com.flapjaw.game.audio.Music
import com.flapjaw.game.audio.Sfx
import com.flapjaw.game.editor.ClipStore
import com.flapjaw.game.editor.ClipsScreen
import com.flapjaw.game.editor.FindScreen
import com.flapjaw.game.editor.Kept
import com.flapjaw.game.editor.Making
import com.flapjaw.game.editor.MakingService
import com.flapjaw.game.editor.OwnVideo
import com.flapjaw.game.editor.PeopleScreen
import com.flapjaw.game.play.Session
import com.flapjaw.game.scenes.Tune
import com.flapjaw.game.stage.Place
import com.flapjaw.game.stage.World
import com.flapjaw.game.ui.HomeScreen
import com.flapjaw.game.ui.Screen
import com.flapjaw.game.ui.BlockedScreen
import com.flapjaw.game.ui.gate
import com.flapjaw.game.ui.shut
import com.flapjaw.game.ui.dp
import com.flapjaw.game.ui.moves
import com.flapjaw.game.update.Updater

class MainActivity : Activity() {
    lateinit var prefs: Prefs
    lateinit var root: FrameLayout
    lateinit var world: World
    var session: Session? = null; set(v) { field = v; ClipStore.game = v != null }
    private val stack = ArrayList<Screen>()
    val top get() = stack.lastOrNull()
    /** The player wants to go on without the update that is needed. */
    var later = false
    private val heard = { if (front) gate() }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        prefs = Prefs(this); session = null // nor is there one from before
        T.load(this, prefs.language)
        Report.start(this, if (Edition.UPDATES_ITSELF) "github" else "bazaar") { if (T.code == "fa") "fa" else "en" }
        if (b == null) Report.opened = true
        Report.changed = heard
        volumeControlStream = android.media.AudioManager.STREAM_MUSIC; Sfx.load(this); com.flapjaw.game.ui.Puppet.load(this); com.flapjaw.game.scenes.Stills.load(this)
        root = FrameLayout(this)
        world = World(this)
        setContentView(FrameLayout(this).apply { world.view?.let { addView(it, FrameLayout.LayoutParams(-1, -1)) }; addView(root, FrameLayout.LayoutParams(-1, -1)) })
        size = resources.configuration.run { fontScale * densityDpi }
        Updater.recall(this); Shop.recall(this)
        Making.resume(this); if (b == null && Making.now == null) { OwnVideo.forget(this); OwnVideo.tidyUp(applicationContext) }
        Making.news = { if (front) top?.toast(T(if (it != null) "own.ready" else "own.trouble")) }
        go(HomeScreen(this)); if (Report.blocked) gate()
        // While it was closed the film may have been finished
        val done = b?.getStringArray("had")?.let { had -> if (Making.now == null) ClipStore.videos(this).firstOrNull { it.id !in had }?.id else null }
        (b?.getString("film") ?: done)?.let { go(PeopleScreen(this, it)) } ?: b?.getString("video")?.let { go(FindScreen(this, Uri.parse(it))) }
        // Not when Android brings back what it closed, or from the list of recent apps: that file was opened the first time
        if (b == null && intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY == 0) received(intent)
    }

    /** A video being worked on survives when Android closes the game in the background. */
    override fun onSaveInstanceState(b: Bundle) { super.onSaveInstanceState(b); if (session == null) (stack.lastOrNull { it is Kept } as Kept?)?.keep(b) }

    /** Open a screen on top; back returns here. */
    fun go(s: Screen) { if (top is BlockedScreen) return; top?.hide(); stack.add(s); show(s) }

    /** Swap the current screen; back skips it. */
    fun replace(s: Screen) { stack.removeLastOrNull()?.let { it.hide(); it.closed() }; stack.add(s); show(s) }

    fun back() {
        if (stack.size <= 1) { finish(); return }
        stack.removeAt(stack.size - 1).let { it.hide(); it.closed() }
        show(stack.last(), -1)
    }

    /** Close everything above Home. */
    fun home() {
        while (stack.size > 1) stack.removeAt(stack.size - 1).let { it.hide(); it.closed() }
        show(stack.last(), -1)
    }

    private fun show(s: Screen, from: Int = 1) {
        hideKeyboard()
        root.layoutDirection = if (T.rtl) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
        val old = root.getChildAt(0)
        root.removeAllViews()
        root.addView(s.build(from))
        old?.let { leave(it, -from) }
        s.shown(); tune()
        // Once this page is in place, not while it is being put there
        root.post { if (front && top === s) gate() }
        // A game, a film and an own video keep the screen on; a phone left on a menu may sleep
        window.setFlags(if (session != null || !s.music) WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON else 0, WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    /** Lets a view that was just taken out of [root] fade away above the new page. It is only a picture by then: no taps, and nobody finds it. */
    fun leave(v: View, to: Int) {
        root.overlay.clear()
        // A film from a video lets go of its decoder when it goes, and must not come back for a moment
        fun film(x: View): Boolean = x is TextureView || x is ViewGroup && (0 until x.childCount).any { film(x.getChildAt(it)) }
        if (!moves() || film(v)) return
        root.overlay.add(v)
        v.animate().alpha(0f).translationX(dp(40f * to * if (T.rtl) -1 else 1).toFloat()).setStartDelay(0).setDuration(170).withLayer().withEndAction { root.overlay.remove(v) }
    }

    var front = false; private set
    fun music(on: Boolean) { prefs.music = on; if (on) Music.ask(); tune() }
    /** Call when the page in front may have changed its mind about music. */
    fun tune() = Music.want(this, front && top?.music == true, when (top?.show?.place) { Place.FOYER -> Tune.MAIN; Place.JURY -> Tune.TENSE; Place.PODIUM -> Tune.WIN; else -> Tune.CALM })

    /** Call before a text field goes away: Android would leave the keyboard up. */
    fun hideKeyboard() { (root.findFocus() as? EditText)?.let { getSystemService(InputMethodManager::class.java).hideSoftInputFromWindow(it.windowToken, 0) } }

    private fun <E> ArrayList<E>.removeLastOrNull(): E? = if (isEmpty()) null else removeAt(size - 1)

    @Deprecated("platform") override fun onBackPressed() { Sfx.play(Sfx.Kind.BACK); if (top?.shut() == true) return; if (top?.backPressed() != true) back() }
    override fun onStart() { super.onStart(); Report.front(this, true) }
    override fun onStop() { Report.front(this, false); super.onStop() }
    override fun onResume() { super.onResume(); front = true; Sfx.away = false; world.resume(); Music.arrive(this); tune(); Making.serve(this); Updater.resumed(this); gate() }
    override fun onPause() { front = false; Sfx.away = true; world.pause(); tune(); Updater.paused(); top?.paused(); super.onPause() }

    private var size = 0f
    override fun onConfigurationChanged(c: Configuration) { super.onConfigurationChanged(c); val now = c.fontScale * c.densityDpi; if (now != size) { size = now; top?.run { paused(); refresh() } } }
    override fun dispatchTouchEvent(e: android.view.MotionEvent): Boolean { if (e.actionMasked == android.view.MotionEvent.ACTION_DOWN) world.touch(); return super.dispatchTouchEvent(e) }

    // Permissions and pickers without androidx
    private val waiting = HashMap<Int, (Boolean) -> Unit>()
    private val results = HashMap<Int, (Intent?) -> Unit>()
    private var nextCode = 1

    fun ask(permission: String, then: (Boolean) -> Unit) {
        if (checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED) return then(true)
        val c = nextCode++; waiting[c] = then; requestPermissions(arrayOf(permission), c)
    }

    fun launch(i: Intent, then: (Intent?) -> Unit) { val c = nextCode++; results[c] = then
        try { startActivityForResult(i, c) } catch (e: ActivityNotFoundException) { results.remove(c); then(null) } }

    override fun onRequestPermissionsResult(c: Int, p: Array<out String>, r: IntArray) {
        waiting.remove(c)?.invoke(r.isNotEmpty() && r[0] == PackageManager.PERMISSION_GRANTED)
    }

    override fun onActivityResult(c: Int, r: Int, d: Intent?) {
        val ok = if (r == RESULT_OK) d else null
        results.remove(c)?.let { return it(ok) }
        // A picker can push the game out of a small phone's memory, and whoever asked is gone. A picked video tells what it was for.
        val uri = ok?.data ?: return
        if (contentResolver.getType(uri).orEmpty().startsWith("video/")) { home(); go(FindScreen(this, uri)) }
    }

    override fun onNewIntent(i: Intent) { super.onNewIntent(i); received(i) }

    /** From the notification about the film being made, or about the finished one, whose [id] it has then. */
    private fun made(id: String) {
        MakingService.seen(this); if (session != null) { top?.toast(T(if (id.isEmpty()) "own.goes_on" else "own.kept")); return }
        val now = Making.now; val find = stack.lastOrNull { it is FindScreen }
        if (id.isEmpty()) { if (now != null && find == null) go(FindScreen(this, now.picked)) } else if ((top as? PeopleScreen)?.id != ClipStore.latest(id)) { home(); go(if (ClipStore.get(this, ClipStore.latest(id)) != null) PeopleScreen(this, id) else ClipsScreen(this, own = true)) }
    }

    /** A film file opened from another app, like a chat, or a video shared from the gallery. */
    private fun received(i: Intent) {
        i.getStringExtra(MakingService.FILM)?.let { return made(it) }
        val uri = (when (i.action) { Intent.ACTION_VIEW -> i.data; Intent.ACTION_SEND -> i.getParcelableExtra<Parcelable>(Intent.EXTRA_STREAM) as? Uri; else -> null }) ?: return
        // Anything else could point another app's request at our own files
        if (uri.scheme != "content") return
        val video = (i.type ?: contentResolver.getType(uri)).orEmpty().startsWith("video/")
        if (top is BlockedScreen) return
        // Films must not change under a running game
        if (session != null) { top?.toast(T("editor.game_on")); return }
        home(); if (video) go(FindScreen(this, uri)) else ClipsScreen(this).let { go(it); it.open(uri) }
    }

    override fun onDestroy() {
        while (stack.isNotEmpty()) stack.removeAt(stack.size - 1).let { it.hide(); it.closed() }
        session?.leave(); Making.news = null; if (Report.changed === heard) Report.changed = {}; super.onDestroy()
    }
}
