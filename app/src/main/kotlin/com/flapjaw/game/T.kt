package com.flapjaw.game

import android.content.Context
import org.json.JSONObject
import java.io.File
import java.util.Locale

/**
 * All interface text. English lives in assets/lang/en/<module>.json as {"module.key": "text with {0}"}.
 * Other languages sit beside it; player-made ones in files/lang/<code>.json. Missing keys fall back to English.
 */
object T {
    private val en = HashMap<String, String>()
    private val cur = HashMap<String, String>()
    var code = "en"; private set
    val rtl get() = code in setOf("fa", "ar", "he", "ur")
    val locale: Locale get() = Locale.forLanguageTag(code)

    fun load(ctx: Context, lang: String) {
        en.clear(); cur.clear(); code = lang
        read(ctx, "en", en)
        if (lang != "en") read(ctx, lang, cur)
        val own = userFile(ctx, lang)
        if (own.exists()) runCatching { merge(own.readText(), cur) }
        if (cur.isEmpty()) code = "en" // English must not be laid out right to left on, say, a Persian phone
    }

    fun userFile(ctx: Context, lang: String) = File(File(ctx.filesDir, "lang").apply { mkdirs() }, "$lang.json")
    fun english(): Map<String, String> = en

    private fun read(ctx: Context, lang: String, into: HashMap<String, String>) {
        for (f in ctx.assets.list("lang/$lang").orEmpty().sorted())
            merge(ctx.assets.open("lang/$lang/$f").use { it.readBytes().decodeToString() }, into)
    }

    private fun merge(json: String, into: HashMap<String, String>) {
        val o = JSONObject(json)
        for (k in o.keys()) into[k] = o.getString(k)
    }

    operator fun invoke(key: String, vararg args: Any): String {
        var s = cur[key] ?: en[key] ?: key
        // A name in Latin letters at the front would turn the whole sentence round; an invisible mark keeps it right to left
        if (s.startsWith("{") && key in cur && rtl) s = "\u200F$s"
        args.forEachIndexed { i, a -> s = s.replace("{$i}", a.toString()) }
        return s
    }
}
