package com.example.yourfants

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FantsDeckTest {

    @Test
    fun builtInCategories_areRegisteredAndHaveTwoAlternativesPerCard() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val packs = PackCatalogStore.list(context)
            .filter { it.categoryId == "games" && it.gameId == "fants" }

        assertEquals(4, packs.size)

        val cards = FamilyCardPackLoader.loadSelectedCards(context, ArrayList(packs.map { it.id }))
        assertEquals(40, cards.size)
        assertEquals(cards.size, cards.map { it.id }.distinct().size)
        assertTrue(cards.all { it.text.isNotBlank() && it.alternatives.size == 2 })
    }

    @Test
    fun pictcherDeck_hasTenPaperBasedTasks() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val cards = FamilyCardPackLoader.loadSelectedCards(
            context,
            arrayListOf("builtin_fants_pictcher")
        )

        assertEquals(10, cards.size)
        assertTrue(cards.all { it.alternatives.size == 2 })
        assertTrue(cards.all { it.instruction.contains("на бумаге") })
    }
}
