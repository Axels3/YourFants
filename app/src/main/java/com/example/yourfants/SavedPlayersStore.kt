package com.example.yourfants

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class SavedPlayer(val name: String, val gender: String)

object SavedPlayersStore {
    private const val PREFS = "YourFantsSavedPlayers"
    private const val KEY = "players"

    fun list(context: Context): List<SavedPlayer> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null) ?: return emptyList()
        val array = runCatching { JSONArray(raw) }.getOrNull() ?: return emptyList()
        return (0 until array.length()).mapNotNull { i ->
            val item = array.optJSONObject(i) ?: return@mapNotNull null
            val name = item.optString("name").trim()
            val gender = item.optString("gender")
            if (name.isBlank() || gender !in listOf("M", "F")) null else SavedPlayer(name, gender)
        }
    }

    fun save(context: Context, name: String, gender: String) {
        val cleanName = name.trim()
        if (cleanName.isBlank() || gender !in listOf("M", "F")) return
        val players = list(context).toMutableList()
        if (players.none { it.gender == gender && normalize(it.name) == normalize(cleanName) }) {
            players.add(SavedPlayer(cleanName, gender))
            persist(context, players)
        }
    }

    fun delete(context: Context, player: SavedPlayer) {
        persist(context, list(context).filterNot {
            it.gender == player.gender && normalize(it.name) == normalize(player.name)
        })
    }

    fun normalize(value: String): String {
        val out = StringBuilder()
        value.trim().lowercase().forEach { ch ->
            val type = Character.getType(ch)
            val punctuation = type == Character.CONNECTOR_PUNCTUATION.toInt() ||
                type == Character.DASH_PUNCTUATION.toInt() ||
                type == Character.START_PUNCTUATION.toInt() ||
                type == Character.END_PUNCTUATION.toInt() ||
                type == Character.INITIAL_QUOTE_PUNCTUATION.toInt() ||
                type == Character.FINAL_QUOTE_PUNCTUATION.toInt() ||
                type == Character.OTHER_PUNCTUATION.toInt()
            out.append(if (punctuation || ch.isWhitespace()) ' ' else ch)
        }
        return out.toString().trim().replace(Regex("\\s+"), " ")
    }

    private fun persist(context: Context, players: List<SavedPlayer>) {
        val array = JSONArray()
        players.forEach { array.put(JSONObject().put("name", it.name).put("gender", it.gender)) }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, array.toString()).apply()
    }
}
