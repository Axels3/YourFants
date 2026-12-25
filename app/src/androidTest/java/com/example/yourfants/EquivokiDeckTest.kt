package com.example.yourfants

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class EquivokiDeckTest {

    @Test
    fun builtInDecks_areRegisteredAndHaveUniqueCards() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val packs = PackCatalogStore.list(context)
            .filter { it.categoryId == "games" && it.gameId == "equivoki" }

        assertEquals(3, packs.size)

        val cards = FamilyCardPackLoader.loadSelectedCards(context, ArrayList(packs.map { it.id }))
        assertEquals(75, cards.size)
        assertEquals(cards.size, cards.map { it.id }.distinct().size)
        assertEquals(
            cards.size,
            cards.map { it.text.trim().lowercase().replace(Regex("\\s+"), " ") }.distinct().size
        )
        assertTrue(cards.all { it.text.isNotBlank() })
    }
}
