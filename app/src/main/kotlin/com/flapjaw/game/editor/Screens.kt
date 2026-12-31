package com.flapjaw.game.editor

import android.content.Intent
import android.net.Uri
import android.view.View
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.LinearLayout
import com.flapjaw.game.MainActivity
import com.flapjaw.game.Shop
import com.flapjaw.game.T
import com.flapjaw.game.audio.Bed
import com.flapjaw.game.model.Clip
import com.flapjaw.game.ui.*
import java.io.File
import java.io.IOException

/** The films: the player's own first, with all that can be done with them, then the built-in ones. [own]: the page "your own video", with only the player's. [kept]: the film that was just put here. */
class ClipsScreen(act: MainActivity, private val own: Boolean = false, private val kept: String? = null) : Layered(act) {
    override val color = C.LILAC
    override fun onShow() = ClipStore.sweep(act)

    override fun page(): View {
        val mine = ClipStore.videos(act).sortedByDescending { it.id == kept }
        fun fresh(go: () -> Unit) = if (Shop.left(act) == 0) Shop.open(act) else go() // before the work, not after it
        val list = column(
            bar(T(if (own) "own.title" else "editor.clips")),
            if (kept == null) null else panel(row(View(act).apply { background = Glyph(Glyph.STAR, C.INK, act.dp(1).toFloat(), 30f, 0f) }.size(34, 34), text(T("own.kept_here"), 18, bold = true).stretch(), gap = 12), fill = C.LIME),
            if (own) button(T("own.new"), if (kept == null) C.INK else C.WHITE, if (kept == null) 26 else 20, icon = Glyph.CAMERA) { fresh { pickVideo() } } else button(T("own.title"), C.INK, 26, icon = Glyph.CAMERA) { ownVideo() },
            if (own) OwnVideo.last(act)?.let { l -> button(T("own.more"), sp = 19) { fresh { act.go(FindScreen(act, l.picked)) } } } else button(T("editor.import"), sp = 19) { pickPack() },
        )
        fun add(v: View) = list.addView(v, LinearLayout.LayoutParams(-1, WRAP_CONTENT).apply { topMargin = act.dp(12) })
        for (id in ClipStore.unfinished(act)) add(panel(
            text(ClipStore.draft(act, id)?.title?.ifEmpty { null } ?: T("editor.unfinished"), 19, bold = true), text(T("editor.unfinished_note"), 15),
            row(button(T("editor.carry_on"), sp = 18) { act.go(EditorScreen(act, id)) }, button(T("editor.delete"), sp = 18) { delete(id) }, even = true).snug(),
            fill = C.MUSTARD, gap = 10))
        add(text(if (mine.isEmpty()) T("editor.none_yet") else T("own.space", mine.size, megabytes(mine.sumOf { ClipStore.bytes(it) }), megabytes(ClipStore.root(act).usableSpace)), 16, bold = mine.isNotEmpty()))
        for (c in mine) add(ownCard(c))
        if (!own) for (c in ClipStore.all(act)) if (c.dir == null) add(clipCard(c) { act.go(ClipScreen(act, c.id)) })
        return scroll(list)
    }
    private fun ownCard(c: Clip): View {
        fun b(words: String, kind: Int, go: () -> Unit) = button(T(words), sp = 16) { go() }.apply { contentDescription = T(words) + ", " + c.title; sign(kind, 20, above = true); setPadding(act.dp(4), act.dp(7), act.dp(4), act.dp(10)) }
        val head = clipCard(c) { act.go(ClipScreen(act, c.id)) }.apply { background = null; setPadding(0, 0, 0, 0) }
        return panel(head, row(b("own.play", Glyph.MIC) { OwnVideo.play(act, c.id) }, b("editor.edit", Glyph.PEN) { editFilm(c.id) }, b("editor.delete", Glyph.BIN) { delete(c.id) }, gap = 6, even = true).sameHeight(), gap = 12)
    }
    private fun delete(id: String) = confirm(T("editor.delete_ask"), T("editor.delete")) { ClipStore.delete(act, ClipStore.latest(id)); refresh() }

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

fun megabytes(n: Long) = if (n >= 10L shl 30) T("own.gb", n shr 30) else T("own.mb", maxOf(1, (n + (1 shl 19)) shr 20))
/** In days, because the calendars of the two languages differ. */
fun age(ms: Long, now: Long = System.currentTimeMillis()): String {
    val zone = java.util.TimeZone.getDefault(); fun day(t: Long) = (t + zone.getOffset(t)) / 86_400_000L
    val n = day(now) - day(ms); return if (n <= 0) T("own.today") else if (n == 1L) T("own.yesterday") else T("own.days_ago", n)
}
/** The simple page for films made here, the full editor for the rest. */
fun Screen.editFilm(id: String) = act.go(if (File(ClipStore.root(act), "${ClipStore.latest(id)}/mix.pcm").exists()) PeopleScreen(act, id) else EditorScreen(act, id))

/** A still, the title and a line of facts. */
fun Screen.clipCard(c: Clip, onTap: () -> Unit): View {
    val facts = T("editor.facts", c.roles.size, clockText(c.lengthMs)) + (if (c.author.isNotEmpty()) "\n" + T("editor.by", c.author) else "") + if (c.dir == null) "" else "\n" + age(ClipStore.savedAt(c)) + " · " + megabytes(ClipStore.bytes(c))
    return panel(row(poster(act, c).size(112, WRAP_CONTENT), column(text(c.title, 19, bold = true), text(facts, 15), gap = 2, pad = 0).stretch(), gap = 14)).apply {
        isClickable = true; isFocusable = true; contentDescription = c.title + ", " + facts; setOnClickListener { onTap() }
    }
}

/** One clip: watch it, and for video clips everything that can be done with it. */
class ClipScreen(act: MainActivity, private var id: String) : Layered(act) {
    override val color = C.SKY
    private var reel: Reel? = null
    /** Edits from a game that was closed all of a sudden come in now. */
    override fun onShow() { if (ClipStore.edited(act, id) && ClipJson.playable(ClipStore.draft(act, id) ?: return)) task(T("editor.saving"), { _ -> OwnVideo.settle(act, id) ?: throw IOException("gone") }, stoppable = false) { c, _ -> if (c != null) refresh() } }

    override fun page(): View {
        id = ClipStore.latest(id); val c = ClipStore.get(act, id) ?: return column(bar(T("editor.clips")), text(T("editor.gone")))
        val stage = StageView(act).apply { load(c); framed() }
        val watch = button(T("editor.watch"), icon = Glyph.PLAY) {}
        val r = Reel(stage, {}, { watch.text = T("editor.watch") }); reel = r
        watch.setOnClickListener {
            if (r.playing) r.stop() else task(T("editor.mixing"), { _ -> trial(Bed.of(act, c), c) }) { pcm, _ -> if (pcm == null) toast(T("editor.no_play")) else { watch.text = T("editor.stop"); r.play(pcm, 0) } }
        }
        val page = column(bar(c.title), stage, watch, button(T("own.play_film"), C.INK, 26, icon = Glyph.MIC) { OwnVideo.play(act, id) }, text(c.premise), gap = 14)
        for (x in c.roles) page.addView(owned(panel(text(x.name, 18, bold = true), if (x.blurb.isEmpty()) null else text(x.blurb, 15), gap = 0), x.color), LinearLayout.LayoutParams(-1, WRAP_CONTENT).apply { topMargin = act.dp(8) })
        if (c.dir != null) {
            fun add(v: View) = page.addView(v, LinearLayout.LayoutParams(-1, WRAP_CONTENT).apply { topMargin = act.dp(12) })
            add(row(button(T("editor.edit"), sp = 19) { edit() }, button(T("editor.share"), sp = 19) { share(c) }, even = true).snug())
            add(row(button(T("editor.export"), sp = 19) { export(c) }, button(T("editor.delete"), sp = 19) { confirm(T("editor.delete_ask"), T("editor.delete")) { ClipStore.delete(act, id); act.back() } }, even = true).snug())
        }
        return scroll(page)
    }

    private fun edit() {
        if (!ClipStore.edited(act, id)) return editFilm(id)
        sheet(panel(title(T("editor.left_changes"), 26), button(T("editor.carry_on"), C.INK) { editFilm(id) }, button(T("editor.start_over")) { ClipStore.dropDraft(act, id); editFilm(id) }, gap = 14))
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
