package com.flapjaw.game.editor

import android.content.Intent
import android.net.Uri
import android.view.View
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.LinearLayout
import com.flapjaw.game.MainActivity
import com.flapjaw.game.T
import com.flapjaw.game.audio.Bed
import com.flapjaw.game.model.Clip
import com.flapjaw.game.ui.*
import java.io.File
import java.io.IOException

/** My clips: list, new from a phone video, edit, share, and import. */
class ClipsScreen(act: MainActivity) : Layered(act) {
    override val color = C.LILAC
    override fun onShow() = ClipStore.sweep(act)

    override fun page(): View {
        val mine = ClipStore.videos(act); val all = mine + ClipStore.all(act).filter { it.dir == null }
        val list = column(
            bar(T("editor.clips")),
            button(T("editor.new"), C.INK) { pickVideo() },
            button(T("editor.import"), sp = 19) { pickPack() },
        )
        fun add(v: View) = list.addView(v, LinearLayout.LayoutParams(-1, WRAP_CONTENT).apply { topMargin = act.dp(12) })
        for (id in ClipStore.unfinished(act)) add(panel(
            text(ClipStore.draft(act, id)?.title?.ifEmpty { null } ?: T("editor.unfinished"), 19, bold = true), text(T("editor.unfinished_note"), 15),
            row(button(T("editor.carry_on"), sp = 18) { act.go(EditorScreen(act, id)) }, button(T("editor.delete"), sp = 18) { confirm(T("editor.delete_ask"), T("editor.delete")) { ClipStore.delete(act, id); refresh() } }, even = true).snug(),
            fill = C.MUSTARD, gap = 10))
        if (mine.isEmpty()) add(text(T("editor.none_yet")))
        for (c in all) add(clipCard(c) { act.go(ClipScreen(act, c.id)) })
        return scroll(list)
    }

    private fun pickVideo() = act.launch(Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("video/*")) { i ->
        i?.data?.let { cut(it) }
    }
    /** Goes on with a video the player picked. Call while this screen is showing. */
    fun cut(picked: Uri) = task(T("editor.opening"), { step -> val uri = MediaKit.local(act, picked) { step(T("editor.opening"), 0f) }; uri to (MediaKit.probe(act, uri) ?: throw IOException("not a video")) }) { got, _ ->
        if (got == null) toast(T("editor.not_video")) else if (got.second.durationMs < MIN_PART_MS) toast(T("editor.too_short")) else act.go(PartScreen(act, got.first, got.second))
    }
    private fun pickPack() = act.launch(Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*")) { i -> i?.data?.let { open(it) } }

    /** Installs a .flap file the player picked or opened from another app. Call while this screen is showing. */
    fun open(uri: Uri) = task(T("editor.importing"), { _ ->
        val tmp = File.createTempFile("import", null, act.cacheDir)
        try {
            val ok = act.contentResolver.openInputStream(uri)?.use { ClipStore.copy(it, tmp, MAX_PACK_BYTES) } ?: false
            (if (ok) ClipStore.install(act, tmp) else null) ?: throw IOException("not a clip")
        } finally { tmp.delete() }
    }) { clip, _ -> if (clip == null) toast(T("editor.bad_pack")) else act.go(ClipScreen(act, clip.id)) }
}

/** A still, the title and a line of facts. */
fun Screen.clipCard(c: Clip, onTap: () -> Unit): View {
    val facts = T("editor.facts", c.roles.size, clockText(c.lengthMs)) + if (c.author.isNotEmpty()) "\n" + T("editor.by", c.author) else ""
    return panel(row(poster(act, c).size(112, WRAP_CONTENT), column(text(c.title, 19, bold = true), text(facts, 15), gap = 2, pad = 0).stretch(), gap = 14)).apply {
        isClickable = true; isFocusable = true; contentDescription = c.title + ", " + facts; setOnClickListener { onTap() }
    }
}

/** One clip: watch it, and for video clips everything that can be done with it. */
class ClipScreen(act: MainActivity, private val id: String) : Layered(act) {
    override val color = C.SKY
    private var reel: Reel? = null

    override fun page(): View {
        val c = ClipStore.get(act, id) ?: return column(bar(T("editor.clips")), text(T("editor.gone")))
        val stage = StageView(act).apply { load(c) }
        val watch = button(T("editor.watch"), C.INK) {}
        val r = Reel(stage, {}, { watch.text = T("editor.watch") }); reel = r
        watch.setOnClickListener {
            if (r.playing) r.stop() else task(T("editor.mixing"), { _ -> trial(Bed.of(act, c), c) }) { pcm, _ -> if (pcm == null) toast(T("editor.no_play")) else { watch.text = T("editor.stop"); r.play(pcm, 0) } }
        }
        val page = column(bar(c.title), stage, watch, text(c.premise), gap = 14)
        for (x in c.roles) page.addView(panel(*listOfNotNull(text(x.name, 18, bold = true), if (x.blurb.isEmpty()) null else text(x.blurb, 15)).toTypedArray(), fill = x.color, gap = 0), LinearLayout.LayoutParams(-1, WRAP_CONTENT).apply { topMargin = act.dp(8) })
        if (c.dir != null) {
            fun add(v: View) = page.addView(v, LinearLayout.LayoutParams(-1, WRAP_CONTENT).apply { topMargin = act.dp(12) })
            add(row(button(T("editor.edit"), sp = 19) { edit() }, button(T("editor.share"), sp = 19) { share(c) }, even = true).snug())
            add(row(button(T("editor.export"), sp = 19) { export(c) }, button(T("editor.delete"), sp = 19) { confirm(T("editor.delete_ask"), T("editor.delete")) { ClipStore.delete(act, id); act.back() } }, even = true).snug())
        }
        return scroll(page)
    }

    private fun edit() {
        if (!File(ClipStore.root(act), "$id/draft.json").exists()) return act.replace(EditorScreen(act, id))
        sheet(panel(title(T("editor.left_changes"), 26), button(T("editor.carry_on"), C.INK) { act.replace(EditorScreen(act, id)) },
            button(T("editor.start_over")) { ClipStore.dropDraft(act, id); act.replace(EditorScreen(act, id)) }, gap = 14))
    }

    private fun share(c: Clip) = confirm(T("editor.rights"), T("editor.rights_yes")) { packed(c) { act.startActivity(Intent.createChooser(FlapProvider.send(c), null)) } }
    private fun packed(c: Clip, then: (File) -> Unit) = task(T("editor.packing"), { _ -> ClipStore.pack(act, c) }) { f, _ -> if (f == null) toast(T("editor.no_pack")) else then(f) }

    private fun export(c: Clip) = act.launch(Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("application/octet-stream").putExtra(Intent.EXTRA_TITLE, FlapProvider.fileName(c.title))) { i ->
        val uri = i?.data ?: return@launch
        task(T("editor.packing"), { _ -> act.contentResolver.openOutputStream(uri)!!.use { o -> ClipStore.pack(act, c).inputStream().use { it.copyTo(o) } } }) { n, _ -> toast(T(if (n == null) "editor.no_pack" else "editor.exported")) }
    }

    override fun onHide() { reel?.stop() }
    override fun paused() { reel?.stop() }
}
