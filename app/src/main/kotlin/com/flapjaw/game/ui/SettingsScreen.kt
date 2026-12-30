package com.flapjaw.game.ui

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.view.View
import com.flapjaw.game.MainActivity
import com.flapjaw.game.T
import com.flapjaw.game.audio.PcmPlayer
import com.flapjaw.game.audio.RATE
import com.flapjaw.game.audio.Recorder
import com.flapjaw.game.audio.Sfx
import com.flapjaw.game.audio.msToSamples
import com.flapjaw.game.stage.*
import com.flapjaw.game.update.AboutScreen
import org.json.JSONException
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.util.Locale
import kotlin.math.abs

class SettingsScreen(act: MainActivity) : Screen(act) {
    override val color = C.SKY
    override fun content(): View = page(bar(T("home.settings")), column(
        panel(title(T("set.language"), 28), button(Lang.name(T.code), C.MUSTARD, 26) { act.go(LanguageScreen(act)) }, gap = 10),
        toggle(T("set.music"), T("set.music.more"), act.prefs.music) { act.music(it) },
        toggle(T("set.sound"), T("set.sound.more"), act.prefs.sound) { act.prefs.sound = it; Sfx.load(act) },
        toggle(T("set.clean"), T("set.clean.more"), act.prefs.clean) { act.prefs.clean = it },
        toggle(T("set.talk"), T("set.talk.more"), act.prefs.talk) { act.prefs.talk = it },
        panel(title(T("set.mic"), 28), text(T("set.mic.why")), button(T("set.mic.open"), C.PINK) { act.go(MicScreen(act)) }, gap = 10),
        button(T("about.title"), C.VELVET, 24) { act.go(AboutScreen(act)) }, pad = 0, gap = 14))
}

class LicenceScreen(act: MainActivity) : Screen(act) {
    override val color = C.SKY
    override fun content() = page(bar(T("set.fonts")), column(*listOf("Lalezar" to "fonts/Lalezar-OFL.txt", "Vazirmatn" to "fonts/Vazirmatn-OFL.txt", "pyannote segmentation 3.0" to "voices/pyannote-MIT.txt", "3D-Speaker CAM++" to "voices/CAMPlusPlus-Apache.txt", "DeepFilterNet3" to "clean/DeepFilterNet-MIT.txt", "Kokoro 82M" to "talk/Kokoro-Apache.txt",
        "WeSpeaker ResNet152" to "nets/WeSpeaker-CC-BY.txt", "Silero VAD" to "nets/Silero-MIT.txt", "LR-ASD" to "nets/LR-ASD-MIT.txt", "YuNet" to "nets/YuNet-BSD.txt", "dlib" to "nets/dlib.txt", "BandIt v2" to "nets/BandIt-Apache.txt",
        "ONNX Runtime" to "nets/onnxruntime-MIT.txt" /* what is built into it: nets/onnxruntime-parts.txt, too long for a page */).map { (n, f) ->
        panel(title(n, 30), text(act.assets.open(f).use { it.readBytes().decodeToString() }, 13).apply { textDirection = View.TEXT_DIRECTION_LTR })
    }.toTypedArray(), pad = 0))
}

object Lang {
    fun name(code: String): String = Locale.forLanguageTag(code).let { l -> l.getDisplayName(l).replaceFirstChar { it.uppercase(l) } }.ifEmpty { code }
    fun found(ctx: Context): List<String> =
        (ctx.assets.list("lang").orEmpty().map { it.substringBefore('/') } + File(ctx.filesDir, "lang").list().orEmpty().filter { it.endsWith(".json") }.map { it.removeSuffix(".json") }).distinct().sortedBy { name(it) }

    /** Everything a translator needs: each English text by key, or the current translation when improving one. */
    fun export(code: String): String = JSONObject().put("lang.code", code).apply { T.english().toSortedMap().forEach { (k, v) -> put(k, if (T.code == code) T(k) else v) } }.toString(2)

    /** Reads a translation from a stranger: known keys only, with the same {0} slots as English. Null if there is nothing usable. */
    fun clean(json: String, english: Map<String, String>): Pair<String, Map<String, String>>? {
        val o = try { JSONObject(json) } catch (e: JSONException) { return null }
        val code = o.optString("lang.code")
        if (!Regex("[a-z]{2,3}(-[A-Za-z0-9]{2,8})?").matches(code)) return null
        fun slots(s: String) = Regex("\\{\\d}").findAll(s).map { it.value }.toSet()
        val good = english.keys.filter { k -> (o.opt(k) as? String)?.let { it.isNotBlank() && slots(it) == slots(english.getValue(k)) } == true }
        return if (good.isEmpty()) null else code to good.associateWith { o.getString(it) }
    }
}

class LanguageScreen(act: MainActivity) : Screen(act) {
    override val color = C.MUSTARD
    private var picking = false
    override fun backPressed(): Boolean { if (!picking) return false; picking = false; refresh(); return true }

    override fun content(): View = if (picking) page(bar(T("lang.which")), Flow(act).set(
        Locale.getISOLanguages().filter { it != "en" }.map { it to Lang.name(it) }.filter { (c, n) -> n.lowercase() != c }.sortedBy { it.second }.map { (c, n) -> button(n, sp = 18) { export(c) } }))
    else page(bar(T("set.language")), column(
        *Lang.found(act).map { c -> button(Lang.name(c), if (c == T.code) C.MUSTARD else C.VELVET, 24) { use(c) } }.toTypedArray(),
        panel(title(T("lang.own"), 28), text(T("lang.own.why")), button(T("lang.save"), C.LIME, 20) { picking = true; refresh() }, button(T("lang.load"), C.SKY, 20) { load() }, fill = C.WHITE, gap = 12),
        pad = 0, gap = 10))

    private fun use(code: String) { act.prefs.language = code; T.load(act, code); act.replace(LanguageScreen(act)) }

    private fun export(code: String) {
        picking = false; refresh()
        act.launch(Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("application/json").putExtra(Intent.EXTRA_TITLE, "ververoo-$code.json")) { r ->
            val uri = r?.data ?: return@launch
            try {
                (act.contentResolver.openOutputStream(uri) ?: throw IOException()).use { it.write(Lang.export(code).toByteArray()) }
                toast(T("lang.saved"))
            } catch (e: IOException) { toast(T("lang.save.fail")) }
        }
    }

    private fun load() = act.launch(Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*")) { r -> r?.data?.let { uri ->
        val json = try {
            act.contentResolver.openInputStream(uri)?.use { s ->
                val b = java.io.ByteArrayOutputStream(); val buf = ByteArray(8192)
                while (b.size() < 2_000_000) { val n = s.read(buf); if (n < 0) break; b.write(buf, 0, n) }
                b.toByteArray().decodeToString()
            }
        } catch (e: IOException) { null } catch (e: SecurityException) { null }
        val got = json?.let { Lang.clean(it, T.english()) }
        if (got == null) toast(T("lang.bad")) else {
            val (code, texts) = got
            try { T.userFile(act, code).writeText(JSONObject(texts).toString()) } catch (e: IOException) { return@let toast(T("lang.bad")) }
            val all = T.english().size
            use(code); toast(T("lang.loaded", texts.size, all))
        }
    } }
}

/** Claps a player made along with a flashing beat show how late this phone's microphone is. */
class MicScreen(act: MainActivity) : Screen(act) {
    override val color = C.PINK
    override val music get() = false
    private val beats = List(8) { 1500 + it * 700 }
    private val length = beats.last() + 900
    private val recorder = Recorder(act); private val player = PcmPlayer(act)
    private var take: ShortArray? = null
    private var takeDelay = 0
    private var clock: (() -> Int)? = null
    private var note = ""
    /** Listens along. The mouth to clap to stays on the page: the theatre is a picture or two behind it, which would spoil the measuring. */
    override val show get() = Show(Place.STUDIO, color, listOf(Doll(C.TOMATO, 1, Mood.LISTEN) { if (take == null && clock != null) recorder.level else 0f }), calm = !tall)

    override fun content(): View {
        val delay = text(T("mic.now", act.prefs.micDelayMs), 18, bold = true)
        val beat = object : View(act) {
            override fun onDraw(c: Canvas) {
                val t = clock?.invoke() ?: -1
                val last = beats.lastOrNull { it <= t }
                val s = height * 0.78f
                Puppet.draw(c, (width - s) / 2, height * 0.02f + s * 0.08f, s * 0.92f, C.TEAL, 2, if (last == null) 0f else maxOf(0f, 1 - (t - last) / 300f))
                val r = act.dp(8).toFloat(); val p = android.graphics.Paint(1)
                beats.forEachIndexed { i, b ->
                    val x = width / 2f + (i - 3.5f) * r * 3.4f * (if (T.rtl) -1 else 1)
                    p.color = C.INK; c.drawCircle(x, height - r * 2.4f, r, p); p.color = if (b <= t) C.TOMATO else C.WHITE; c.drawCircle(x, height - r * 2.4f, r * 0.7f, p)
                }
                if (clock != null) postInvalidateOnAnimation()
            }
        }.size(h = 230).apply { background = Ticket(C.SKY, act.dp(1).toFloat()) }
        val slide = slider(400, act.prefs.micDelayMs, T("set.mic")) { act.prefs.micDelayMs = it; delay.text = T("mic.now", it) }
        return page(bar(T("set.mic")), column(
            text(note.ifEmpty { T("mic.how") }, 18, bold = note.isNotEmpty()), beat,
            if (clock != null) button(T("mic.stop")) { stop(); refresh() } else button(T(if (take == null) "mic.clap" else "mic.again"), if (take == null) C.INK else C.WHITE) { withMic { record() } },
            delay, slide, text(T("mic.slide"), 16),
            button(T("mic.play"), if (take == null) C.WHITE else C.INK, enabled = take != null && clock == null) { play() }, *(if (tall && act.world.view != null) arrayOf(onStage { View(act) }.apply { minimumHeight = act.dp(150) }.fill()) else emptyArray()), pad = 0))
    }

    private fun record() {
        stop(); note = T("mic.listening"); takeDelay = act.prefs.micDelayMs; clock = { recorder.positionMs }; act.world.live(true); refresh()
        recorder.start(length, { heard(it) }, { stop(); note = T("rec.fail"); refresh() })
    }
    fun heard(pcm: ShortArray) {
        clock = null; take = pcm; act.world.live(false)
        val late = clapDelay(pcm, beats)
        if (late == null) note = T("mic.none") else { act.prefs.micDelayMs = (takeDelay + late).coerceIn(0, 400); note = T("mic.set") }
        refresh()
    }
    private fun play() {
        val t = take ?: return
        clock = { player.positionMs }; note = T("mic.check"); refresh()
        player.play(shift(t, act.prefs.micDelayMs - takeDelay)) { clock = null; refresh() }
    }
    private fun stop() { act.world.live(false); recorder.cancel(); player.stop(); clock = null; note = "" }
    override fun paused() { if (clock != null) { stop(); refresh() } }
    override fun onHide() = stop()
    override fun backPressed() = shut()
}

/** Moves a take earlier by [ms] (later when negative), same length. */
fun shift(pcm: ShortArray, ms: Int): ShortArray { val n = if (ms < 0) -msToSamples(-ms) else msToSamples(ms); return ShortArray(pcm.size) { pcm.getOrElse(it + n) { 0 } } }

/** Median lateness in ms of claps against the beats, or null when fewer than half were heard. */
fun clapDelay(pcm: ShortArray, beats: List<Int>): Int? {
    val win = RATE / 200 // 5 ms
    val loud = IntArray(pcm.size / win) { w -> var m = 0; for (i in w * win until (w + 1) * win) m = maxOf(m, abs(pcm[i].toInt())); m }
    if (loud.isEmpty()) return null
    val quiet = loud.sorted()[loud.size / 2]
    val late = beats.mapNotNull { b ->
        val span = ((b - 250) / 5).coerceAtLeast(0)..((b + 400) / 5).coerceAtMost(loud.size - 1)
        val top = span.maxOfOrNull { loud[it] } ?: return@mapNotNull null
        if (top < 1500 || top < quiet * 4) null else span.first { loud[it] >= top / 2 } * 5 - b
    }
    return if (late.size * 2 < beats.size) null else late.sorted()[late.size / 2]
}
