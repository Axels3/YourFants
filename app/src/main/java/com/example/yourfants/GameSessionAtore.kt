package com.example.yourfants

import android.content.Context
import org.json.JSONObject
import java.io.File

/**
 * Локальное сохранение текущей партии.
 *
 * GameActivity передаёт сюда полный снимок состояния в JSON.
 * Запись выполняется через временный файл, чтобы не потерять
 * последнее сохранение при внезапном завершении приложения.
 */
object GameSessionStore {

    private const val FILE_NAME = "active_game.json"

    private fun saveFile(context: Context): File {
        return File(context.filesDir, FILE_NAME)
    }

    fun hasSavedGame(context: Context): Boolean {
        val file = saveFile(context)
        if (!file.exists()) return false

        return try {
            val json = JSONObject(file.readText())
            json.optBoolean("active", false)
        } catch (_: Exception) {
            false
        }
    }

    fun save(context: Context, state: JSONObject) {
        val file = saveFile(context)
        val tempFile = File(context.filesDir, "$FILE_NAME.tmp")

        try {
            val completeState = JSONObject(state.toString())
            completeState.put("active", true)

            tempFile.writeText(completeState.toString())
            if (file.exists()) file.delete()

            if (!tempFile.renameTo(file)) {
                file.writeText(completeState.toString())
                tempFile.delete()
            }
        } catch (e: Exception) {
            tempFile.delete()
            throw e
        }
    }

    fun load(context: Context): JSONObject? {
        val file = saveFile(context)
        if (!file.exists()) return null

        return try {
            val state = JSONObject(file.readText())
            if (state.optBoolean("active", false)) state else null
        } catch (_: Exception) {
            null
        }
    }

    fun clear(context: Context) {
        saveFile(context).delete()
        File(context.filesDir, "$FILE_NAME.tmp").delete()
    }
}