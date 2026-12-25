package com.example.yourfants

import android.content.Context
import org.json.JSONObject

object FamilyGameSessionStore {
    private const val PREFS_NAME = "YourFantsFamilyGameSessions"

    fun save(context: Context, gameId: String, state: JSONObject) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putString("session_$gameId", state.toString()).apply()
    }

    fun load(context: Context, gameId: String): JSONObject? {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString("session_$gameId", null) ?: return null
        return runCatching { JSONObject(raw) }.getOrNull()
    }

    fun clear(context: Context, gameId: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().remove("session_$gameId").apply()
    }
}