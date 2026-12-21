package com.example.yourfants

import android.content.Context
import org.json.JSONObject

/**
 * Хранит активную игровую сессию локально на устройстве.
 * Состояние записывается одной JSON-строкой, чтобы сохранить колоду целиком
 * и не потерять порядок карточек между запусками приложения.
 */
object GameSessionStore {

    private const val PREFS_NAME = "YourFantsGameSession"
    private const val KEY_STATE = "active_game_state"

    fun save(context: Context, state: JSONObject) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_STATE, state.toString())
            .apply()
    }

    fun load(context: Context): JSONObject? {
        val rawState = context.getSharedPreferences(
            PREFS_NAME,
            Context.MODE_PRIVATE
        ).getString(KEY_STATE, null) ?: return null

        return try {
            JSONObject(rawState)
        } catch (_: Exception) {
            clear(context)
            null
        }
    }

    fun hasSavedGame(context: Context): Boolean {
        return load(context) != null
    }

    fun clear(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_STATE)
            .apply()
    }
}
