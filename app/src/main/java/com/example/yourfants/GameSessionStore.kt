package com.example.yourfants

import android.content.Context
import org.json.JSONObject

/**
 * Универсальное локальное хранилище активных игровых сессий.
 *
 * Хранилище не зависит от конкретного режима игры:
 * каждый режим передаёт собственный gameType и JSON-состояние.
 */
data class SavedGameSession(
    val gameType: String,
    val state: JSONObject,
    val version: Int
)

object GameSessionStore {

    const val TYPE_TRUTH_OR_DARE = "truth_or_dare"
    const val TYPE_COUPLES = "couples"

    private const val PREFS_NAME = "YourFantsGameSession"
    private const val KEY_STATE = "active_game_state"
    private const val CURRENT_VERSION = 2

    fun save(
        context: Context,
        gameType: String,
        state: JSONObject
    ) {
        require(gameType.isNotBlank()) {
            "Тип игровой сессии не может быть пустым"
        }

        val envelope = JSONObject().apply {
            put("storageVersion", CURRENT_VERSION)
            put("gameType", gameType)
            put("state", state)
            put("savedAt", System.currentTimeMillis())
        }

        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_STATE, envelope.toString())
            .apply()
    }

    /**
     * Возвращает сохранённую сессию независимо от игрового режима.
     * Поддерживает прежний формат v1, где состояние хранилось напрямую.
     */
    fun load(context: Context): SavedGameSession? {
        val rawState = context.getSharedPreferences(
            PREFS_NAME,
            Context.MODE_PRIVATE
        ).getString(KEY_STATE, null) ?: return null

        return try {
            val json = JSONObject(rawState)

            if (json.has("gameType") && json.opt("state") is JSONObject) {
                SavedGameSession(
                    gameType = json.getString("gameType"),
                    state = json.getJSONObject("state"),
                    version = json.optInt("storageVersion", CURRENT_VERSION)
                )
            } else {
                // Миграция старого формата сохранения обычной игры.
                SavedGameSession(
                    gameType = TYPE_TRUTH_OR_DARE,
                    state = json,
                    version = 1
                )
            }
        } catch (_: Exception) {
            clear(context)
            null
        }
    }

    fun load(
        context: Context,
        expectedGameType: String
    ): SavedGameSession? {
        return load(context)?.takeIf { it.gameType == expectedGameType }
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
