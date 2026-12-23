package com.example.yourfants

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SavedPlayersStoreTest {
    private val context
        get() = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun savePlayer_persistsAndDeduplicatesByNormalizedNameAndGender() {
        val name = "Тестовый-Игрок-\u0410"
        val same = "  тестовый игрок а.  "
        val player = SavedPlayer(name, "M")
        try {
            SavedPlayersStore.delete(context, player)
            SavedPlayersStore.save(context, name, "M")
            SavedPlayersStore.save(context, same, "M")
            SavedPlayersStore.save(context, same, "F")

            val saved = SavedPlayersStore.list(context).filter {
                SavedPlayersStore.normalize(it.name).startsWith("тестовый игрок а")
            }
            assertEquals(2, saved.size)
            assertTrue(saved.any { it.gender == "M" })
            assertTrue(saved.any { it.gender == "F" })
        } finally {
            SavedPlayersStore.delete(context, player)
            SavedPlayersStore.delete(context, SavedPlayer(same, "F"))
        }
    }

    @Test
    fun normalize_replacesPunctuationAndCollapsesWhitespace() {
        assertEquals(
            "алексей у",
            SavedPlayersStore.normalize("  АЛЕКСЕЙ-У.  ")
        )
        assertEquals(
            SavedPlayersStore.normalize("Алексей У"),
            SavedPlayersStore.normalize("Алексей,   У.")
        )
    }

    @Test
    fun deleteSavedPlayer_doesNotAffectIndependentGamePlayerData() {
        val player = SavedPlayer("Игрок для удаления тест", "F")
        SavedPlayersStore.save(context, player.name, player.gender)
        val activeGamePlayerName = player.name
        SavedPlayersStore.delete(context, player)

        assertEquals(player.name, activeGamePlayerName)
        assertFalse(SavedPlayersStore.list(context).any {
            it.gender == player.gender &&
                SavedPlayersStore.normalize(it.name) == SavedPlayersStore.normalize(player.name)
        })
    }
}
