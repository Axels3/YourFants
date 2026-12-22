package com.example.yourfants

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PackCatalogStoreTest {

    private val context
        get() = InstrumentationRegistry.getInstrumentation().targetContext

    private fun validPack(): JSONObject = JSONObject().apply {
        put("game_id", PackCatalogStore.GAME_ID)
        put("format_version", PackCatalogStore.FORMAT_VERSION)
        put("name", "Тестовый импорт")
        put("description", "Проверка формата")
        put("action", JSONArray().put(
            JSONObject().put("id", "a1").put("text", "Выполни действие")
                .put("forbidden", JSONArray().put("слово"))
                .put("required", JSONArray().put("предмет"))
                .put("note", "Примечание")
        ))
        put("truth", JSONArray())
        put("penalty", JSONArray())
    }

    @Test
    fun importPack_acceptsValidPackAndPersistsIt() {
        val id = PackCatalogStore.importPack(context, validPack().toString())

        try {
            val info = PackCatalogStore.list(context).first { it.id == id }
            assertEquals(PackOrigin.IMPORTED, info.origin)

            val saved = PackCatalogStore.readPack(context, id)
            assertNotNull(saved)
            assertEquals(PackCatalogStore.GAME_ID, saved!!.getString("game_id"))
            assertEquals("Тестовый импорт", saved.getString("name"))
            val card = saved.getJSONArray("action").getJSONObject(0)
            assertEquals("Примечание", card.getString("note"))
            assertEquals("слово", card.getJSONArray("forbidden").getString(0))
        } finally {
            PackCatalogStore.deletePack(context, id)
        }
    }

    @Test
    fun importPack_rejectsMalformedJson() {
        assertIllegalArgument("Файл не является корректным JSON") {
            PackCatalogStore.importPack(context, "{bad")
        }
    }

    @Test
    fun importPack_rejectsWrongGameId() {
        val json = validPack().put("game_id", "another_game")
        assertIllegalArgument("другой игры") {
            PackCatalogStore.importPack(context, json.toString())
        }
    }

    @Test
    fun importPack_rejectsMissingFormatVersion() {
        val json = validPack().put("format_version", JSONObject.NULL)
        assertIllegalArgument("версия формата") {
            PackCatalogStore.importPack(context, json.toString())
        }
    }

    @Test
    fun importPack_rejectsUnsupportedFormatVersion() {
        val json = validPack().put("format_version", 99)
        assertIllegalArgument("не поддерживается") {
            PackCatalogStore.importPack(context, json.toString())
        }
    }

    @Test
    fun importPack_rejectsMissingSectionsAndEmptyPack() {
        val missingSection = validPack().put("truth", JSONObject.NULL)
        assertIllegalArgument("truth") {
            PackCatalogStore.importPack(context, missingSection.toString())
        }

        val empty = validPack()
            .put("action", JSONArray())
        assertIllegalArgument("нет ни одной карточки") {
            PackCatalogStore.importPack(context, empty.toString())
        }
    }

    @Test
    fun importPack_rejectsInvalidCardFieldsAndDuplicateIds() {
        val invalidText = validPack().put(
            "action",
            JSONArray().put(JSONObject().put("text", "  "))
        )
        assertIllegalArgument("отсутствует текст") {
            PackCatalogStore.importPack(context, invalidText.toString())
        }

        val duplicateIds = validPack().put(
            "action",
            JSONArray()
                .put(JSONObject().put("id", "same").put("text", "Первая"))
                .put(JSONObject().put("id", "same").put("text", "Вторая"))
        )
        assertIllegalArgument("Повторяется идентификатор") {
            PackCatalogStore.importPack(context, duplicateIds.toString())
        }
    }

    private fun assertIllegalArgument(messagePart: String, action: () -> Unit) {
        try {
            action()
            fail("Ожидалось IllegalArgumentException")
        } catch (error: IllegalArgumentException) {
            assertTrue(
                "Сообщение должно содержать '$messagePart', получено: ${error.message}",
                error.message.orEmpty().contains(messagePart, ignoreCase = true)
            )
        }
    }
}
