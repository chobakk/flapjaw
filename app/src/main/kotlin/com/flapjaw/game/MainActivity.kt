package com.flapjaw.game

import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import com.flapjaw.game.play.Session
import com.flapjaw.game.ui.HomeScreen
import com.flapjaw.game.ui.Screen
import com.flapjaw.game.update.Updater

class MainActivity : Activity() {
    lateinit var prefs: Prefs
    lateinit var root: FrameLayout
    var session: Session? = null
    private val stack = ArrayList<Screen>()
    val top get() = stack.lastOrNull()

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        prefs = Prefs(this)
        T.load(this, prefs.language)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        root = FrameLayout(this)
        setContentView(root)
        go(HomeScreen(this))
    }

    /** Open a screen on top; back returns here. */
    fun go(s: Screen) { top?.hide(); stack.add(s); show(s) }

    /** Swap the current screen; back skips it. */
    fun replace(s: Screen) { stack.removeLastOrNull()?.let { it.hide(); it.closed() }; stack.add(s); show(s) }

    fun back() {
        if (stack.size <= 1) { finish(); return }
        stack.removeAt(stack.size - 1).let { it.hide(); it.closed() }
        show(stack.last())
    }

    /** Close everything above Home. */
    fun home() {
        while (stack.size > 1) stack.removeAt(stack.size - 1).let { it.hide(); it.closed() }
        show(stack.last())
    }

    private fun show(s: Screen) {
        root.layoutDirection = if (T.rtl) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
        root.removeAllViews()
        root.addView(s.build())
        s.shown()
    }

    private fun <E> ArrayList<E>.removeLastOrNull(): E? = if (isEmpty()) null else removeAt(size - 1)

    @Deprecated("platform") override fun onBackPressed() { if (top?.backPressed() != true) back() }
    override fun onPause() { top?.paused(); super.onPause() }

    // Permissions and pickers without androidx
    private val waiting = HashMap<Int, (Boolean) -> Unit>()
    private val results = HashMap<Int, (Intent?) -> Unit>()
    private var nextCode = 1

    fun ask(permission: String, then: (Boolean) -> Unit) {
        if (checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED) return then(true)
        val c = nextCode++; waiting[c] = then; requestPermissions(arrayOf(permission), c)
    }

    fun launch(i: Intent, then: (Intent?) -> Unit) { val c = nextCode++; results[c] = then; startActivityForResult(i, c) }

    override fun onRequestPermissionsResult(c: Int, p: Array<out String>, r: IntArray) {
        waiting.remove(c)?.invoke(r.isNotEmpty() && r[0] == PackageManager.PERMISSION_GRANTED)
    }

    override fun onActivityResult(c: Int, r: Int, d: Intent?) { results.remove(c)?.invoke(if (r == RESULT_OK) d else null) }

    /** The system installer answers here during an update. */
    override fun onNewIntent(i: Intent) { super.onNewIntent(i); Updater.installerAnswer(this, i) }

    override fun onDestroy() { session?.leave(); super.onDestroy() }
}
