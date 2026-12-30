package com.flapjaw.game.play

import com.flapjaw.game.audio.FxSlot
import com.flapjaw.game.audio.MAX_FX
import com.flapjaw.game.model.*
import org.json.JSONArray
import org.json.JSONObject

/** The room snapshot as it travels between phones. Reading throws JSONException or IllegalArgumentException on nonsense; what is read with opt... came later than PROTOCOL 1, and older phones neither send nor miss it. */
internal object RoomJson {
    fun write(s: RoomState): JSONObject = JSONObject()
        .put("code", s.code).put("host", s.hostDevice).put("phase", s.phase.name).put("round", s.round)
        .put("rules", s.rules.let { r -> JSONObject().put("rounds", r.rounds).put("mode", r.mode.name).put("record", r.recordMode.name).put("casting", r.casting.name)
            .put("notes", r.secretNotes).put("fx", r.effects).put("timing", r.timing).put("clips", JSONArray(r.clipIds)) })
        .put("players", list(s.players) { p -> JSONObject().put("id", p.id).put("name", p.name).put("color", p.color).put("device", p.device).put("on", p.connected).put("score", p.score) })
        .put("films", list(s.films) { f -> JSONObject().put("index", f.index).put("clip", f.clipId).put("duel", f.duelRole)
            .put("parts", list(f.parts) { p -> JSONObject().put("id", p.id).put("role", p.role).put("player", p.playerId).put("note", p.note).put("done", p.done).put("timing", p.timing) }) })
        .put("open", JSONArray(s.openParts)).put("film", s.filmOnScreen).put("plays", s.playCount).put("voted", JSONArray(s.voted))
        .put("tally", JSONObject().also { o -> s.tally.forEach { (k, v) -> o.put(k.toString(), v) } })
        .put("chat", list(s.chat) { JSONObject().put("id", it.playerId).put("name", it.name).put("text", it.text) })
        .put("mini", s.mini)

    fun read(o: JSONObject): RoomState {
        val r = o.getJSONObject("rules"); val tally = o.getJSONObject("tally")
        return RoomState(
            code = o.getString("code"), hostDevice = o.getString("host"), phase = Phase.valueOf(o.getString("phase")), round = o.getInt("round"),
            rules = Rules(r.getInt("rounds"), GameMode.valueOf(r.getString("mode")), RecordMode.valueOf(r.getString("record")), Casting.valueOf(r.getString("casting")),
                r.getBoolean("notes"), r.getBoolean("fx"), r.optBoolean("timing", true), r.getJSONArray("clips").let { a -> List(a.length()) { a.getString(it) } }),
            players = o.getJSONArray("players").objects { Player(it.getInt("id"), it.getString("name"), it.getInt("color"), it.getString("device"), it.getBoolean("on"), it.getInt("score")) },
            films = o.getJSONArray("films").objects { f -> val n = f.getInt("index")
                Film(n, f.getString("clip"), f.getJSONArray("parts").objects { Part(it.getInt("id"), n, it.getInt("role"), it.getInt("player"), it.getString("note"), it.getBoolean("done"), it.optInt("timing", -1)) }, f.getInt("duel")) },
            openParts = o.getJSONArray("open").ints(), filmOnScreen = o.getInt("film"), playCount = o.getInt("plays"), voted = o.getJSONArray("voted").ints(),
            tally = tally.keys().asSequence().associate { it.toInt() to tally.getInt(it) },
            chat = o.getJSONArray("chat").objects { ChatLine(it.getInt("id"), it.getString("name"), it.getString("text")) },
            mini = o.getString("mini"),
        )
    }

    fun writeFx(fx: List<FxSlot>) = list(fx) { JSONObject().put("fx", it.fx).put("amount", it.amount.toDouble()) }
    fun readFx(a: JSONArray): List<FxSlot> {
        require(a.length() <= MAX_FX)
        return a.objects { FxSlot(it.getString("fx").also { id -> require(id.length <= 32) }, it.getDouble("amount").toFloat().also { a -> require(!a.isNaN()) }.coerceIn(0f, 1f)) }
    }

    private fun <E> list(items: List<E>, f: (E) -> JSONObject) = JSONArray().also { a -> items.forEach { a.put(f(it)) } }
}

internal fun <E> JSONArray.objects(f: (JSONObject) -> E): List<E> = List(length()) { f(getJSONObject(it)) }
internal fun JSONArray.ints(): List<Int> = List(length()) { getInt(it) }
