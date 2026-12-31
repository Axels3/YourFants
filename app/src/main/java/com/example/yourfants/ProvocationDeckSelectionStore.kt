package com.example.yourfants

import android.content.Context
import org.json.JSONArray

/** Persists stage and deck selection separately for each Provocation stage. */
object ProvocationDeckSelectionStore {
    private const val PREFS = "YourFantsProvocationSelection"
    private const val INITIALIZED = "initialized"
    private const val STAGES = "selected_stages"
    private const val BOARD_SIZE = "board_size"
    private const val GAME_COUNT_PREFIX = "game_count_"

    data class Selection(
        val stages: MutableSet<String>,
        val decksByStage: MutableMap<String, MutableSet<String>>
    )

    fun load(context: Context, availableDecks: List<ProvocationCardPackLoader.Deck>): Selection {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val initialized = prefs.getBoolean(INITIALIZED, false)
        val selectedStages = if (initialized) readSet(prefs.getString(STAGES, null))
            else mutableSetOf("acquaintance")
        val byStage = mutableMapOf<String, MutableSet<String>>()
        ProvocationCardPackLoader.stages.forEach { stage ->
            val available = availableDecks.filter { it.stage == stage }.map { it.name }.toSet()
            val saved = if (initialized) readSet(prefs.getString("decks_" + stage, null))
                else available.toMutableSet()
            byStage[stage] = saved.intersect(available).toMutableSet()
        }
        return Selection(
            selectedStages.intersect(ProvocationCardPackLoader.stages.toSet()).toMutableSet(),
            byStage
        )
    }

    fun save(context: Context, selection: Selection, availableDecks: List<ProvocationCardPackLoader.Deck>) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val editor = prefs.edit()
            .putBoolean(INITIALIZED, true)
            .putString(STAGES, JSONArray(ProvocationCardPackLoader.stages.filter { it in selection.stages }).toString())
        ProvocationCardPackLoader.stages.forEach { stage ->
            val available = availableDecks.filter { it.stage == stage }.map { it.name }.toSet()
            val selected = selection.decksByStage[stage].orEmpty().intersect(available)
            editor.putString("decks_" + stage, JSONArray(selected.sorted()).toString())
        }
        editor.apply()
    }

    fun selectedDecks(context: Context, stage: String): Set<String> {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return readSet(prefs.getString("decks_" + stage, null))
    }

    fun selectedStages(context: Context): List<String> {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val selected = readSet(prefs.getString(STAGES, null))
        return ProvocationCardPackLoader.stages.filter { it in selected }
    }

    fun saveBoardSize(context: Context, size: Int) {
        require(size == 3 || size == 4)
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putInt(BOARD_SIZE, size).apply()
    }

    fun boardSize(context: Context): Int =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt(BOARD_SIZE, 4)

    fun saveBoardCardCount(context: Context, stage: String, count: Int) {
        require(stage in ProvocationCardPackLoader.stages)
        require(count in setOf(9, 12, 15, 16, 20, 25))
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putInt("board_count_" + stage, count).apply()
    }

    fun saveGameCardCount(context: Context, stage: String, count: Int) {
        require(stage in ProvocationCardPackLoader.stages)
        require(count >= 1)
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putInt(GAME_COUNT_PREFIX + stage, count).apply()
    }

    fun gameCardCount(context: Context, stage: String): Int {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return prefs.getInt(GAME_COUNT_PREFIX + stage, Int.MAX_VALUE)
    }

    fun boardCardCount(context: Context, stage: String): Int {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val legacy = prefs.getInt(BOARD_SIZE, 4).let { it * it }
        return prefs.getInt("board_count_" + stage, legacy)
            .takeIf { it in setOf(9, 12, 15, 16, 20, 25) } ?: 16
    }

    private fun readSet(raw: String?): MutableSet<String> {
        if (raw == null) return mutableSetOf()
        return runCatching {
            val array = JSONArray(raw)
            MutableList(array.length()) { array.getString(it) }.toMutableSet()
        }.getOrDefault(mutableSetOf())
    }
}
