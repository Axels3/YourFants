package com.example.yourfants

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class PackCatalogStoreRegressionTest {

    private val context
        get() = InstrumentationRegistry.getInstrumentation().targetContext

    private val createdPackIds = mutableListOf<String>()

    private fun uniqueName(prefix: String) = "$prefix-${UUID.randomUUID()}"

    private fun createPack(
        name: String,
        category: String = "party",
        game: String = PackCatalogStore.GAME_ID,
        mode: String = ""
    ): String {
        return PackCatalogStore.createManualPack(
            context, name, "Тестовый набор", category, game, mode
        ).also(createdPackIds::add)
    }

    @After
    fun cleanUp() {
        createdPackIds.forEach { PackCatalogStore.deletePack(context, it) }
    }

    @Test
    fun createManualPack_persistsCategoryGameAndModeInMetadataAndJson() {
        val name = uniqueName("Контекст")
        val id = createPack(name, "games", "crocodile", "classic")

        val info = PackCatalogStore.list(context).first { it.id == id }
        val json = PackCatalogStore.readPack(context, id)!!

        assertEquals("games", info.categoryId)
        assertEquals("crocodile", info.gameId)
        assertEquals("classic", info.modeId)
        assertEquals("games", json.getString("category_id"))
        assertEquals("crocodile", json.getString("game_id"))
        assertEquals("classic", json.getString("mode_id"))
        assertTrue(json.getJSONArray("cards").length() == 0)
    }

    @Test
    fun createManualPack_nameUniquenessIsScopedToCategoryGameAndMode() {
        val name = uniqueName("Одинаковое имя")
        createPack(name, "party", "truth_or_dare", "truth")
        createPack(name, "games", "crocodile", "classic")
        createPack(name, "party", "truth_or_dare", "action")

        assertIllegalArgument("уже существует") {
            createPack("  $name. ", "party", "truth_or_dare", "truth")
        }
    }

    @Test
    fun saveManualPack_renamesPackAndUpdatesStoredMetadata() {
        val id = createPack(uniqueName("Старое название"))
        val json = PackCatalogStore.readPack(context, id)!!
        val newName = uniqueName("Новое название")
        json.put("name", newName)
        json.put("description", "Обновлённое описание")

        PackCatalogStore.saveManualPack(context, id, json)

        val info = PackCatalogStore.list(context).first { it.id == id }
        val saved = PackCatalogStore.readPack(context, id)!!
        assertEquals(newName, info.name)
        assertEquals("Обновлённое описание", info.description)
        assertEquals(newName, saved.getString("name"))
    }

    @Test
    fun saveManualPack_rejectsRenameToAnotherPackNameInSameScope() {
        val duplicateName = uniqueName("Занято")
        val firstId = createPack(uniqueName("Первый"))
        createPack(duplicateName)
        val firstJson = PackCatalogStore.readPack(context, firstId)!!
        firstJson.put("name", duplicateName)

        assertIllegalArgument("уже существует") {
            PackCatalogStore.saveManualPack(context, firstId, firstJson)
        }
    }

    @Test
    fun importPack_genericGameKeepsSelectedCategoryGameAndMode() {
        val name = uniqueName("Импорт-крокодил")
        val source = JSONObject().apply {
            put("game_id", "crocodile")
            put("format_version", PackCatalogStore.FORMAT_VERSION)
            put("name", name)
            put("description", "Импорт универсальной игры")
            put("mode_id", "classic")
            put("cards", JSONArray().put(
                JSONObject()
                    .put("id", "word-1")
                    .put("text", "Самолёт")
                    .put("forbidden", JSONArray().put("крылья"))
                    .put("required", JSONArray().put("небо"))
                    .put("note", "Проверка полей")
            ))
        }

        val id = PackCatalogStore.importPack(
            context, source.toString(), "games", "crocodile"
        )
        createdPackIds.add(id)

        val info = PackCatalogStore.list(context).first { it.id == id }
        val saved = PackCatalogStore.readPack(context, id)!!
        val card = saved.getJSONArray("cards").getJSONObject(0)

        assertEquals("games", info.categoryId)
        assertEquals("crocodile", info.gameId)
        assertEquals("classic", info.modeId)
        assertEquals("games", saved.getString("category_id"))
        assertEquals("crocodile", saved.getString("game_id"))
        assertEquals("крылья", card.getJSONArray("forbidden").getString(0))
        assertEquals("небо", card.getJSONArray("required").getString(0))
        assertEquals("Проверка полей", card.getString("note"))
    }

    @Test
    fun createManualPack_rejectsBlankName() {
        assertIllegalArgument("название") {
            createPack("   ")
        }
    }

    private fun assertIllegalArgument(messagePart: String, action: () -> Unit) {
        try {
            action()
            fail("Ожидалось IllegalArgumentException")
        } catch (error: IllegalArgumentException) {
            assertTrue(
                "Ожидалось сообщение с '$messagePart', получено: ${error.message}",
                error.message.orEmpty().contains(messagePart, ignoreCase = true)
            )
        }
    }
}
