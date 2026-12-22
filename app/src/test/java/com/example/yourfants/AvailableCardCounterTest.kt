package com.example.yourfants

import org.junit.Assert.*
import org.junit.Test

class AvailableCardCounterTest {

    private fun card(id: String, text: String = "Карточка") = TaskCardData(
        id = id,
        packName = "Тестовый набор",
        text = text,
        description = "",
        forbidden = emptyList(),
        required = emptyList()
    )

    private val sections = CardSectionsData(
        action = listOf(card("a1"), card("a2")),
        truth = listOf(card("t1"), card("t2"), card("t3")),
        penalty = listOf(card("p1"))
    )

    @Test
    fun truthMode_countsOnlyTruthCards() {
        val result = calculate(AvailableCardCounter.MODE_TRUTH)
        assertEquals(2, result.availableActionCount)
        assertEquals(3, result.availableTruthCount)
        assertEquals(3, result.availableGameCardCount)
    }

    @Test
    fun actionMode_countsOnlyActionCards() {
        val result = calculate(AvailableCardCounter.MODE_ACTION)
        assertEquals(2, result.availableGameCardCount)
    }

    @Test
    fun bothMode_usesSmallerSectionCount() {
        val result = calculate(AvailableCardCounter.MODE_BOTH)
        assertEquals(2, result.availableGameCardCount)
    }

    @Test
    fun unknownMode_hasNoAvailableGameCards() {
        val result = calculate("unknown")
        assertEquals(0, result.availableGameCardCount)
    }

    @Test
    fun cardsWithUnavailablePlaceholdersAreFiltered() {
        val filtered = sections.copy(
            action = listOf(card("a1"), card("a2", "Найди {partner}"))
        )

        val result = AvailableCardCounter.calculate(
            filtered,
            AvailableCardCounter.MODE_ACTION,
            listOf("Анна"),
            listOf("F"),
            allowPairMM = false,
            allowPairMF = false,
            allowPairFF = false
        )

        assertEquals(1, result.availableActionCount)
        assertEquals("a1", result.actions.single().id)
        assertEquals(1, result.availableGameCardCount)
    }

    private fun calculate(mode: String) = AvailableCardCounter.calculate(
        sections,
        mode,
        listOf("Анна", "Иван"),
        listOf("F", "M"),
        allowPairMM = false,
        allowPairMF = true,
        allowPairFF = false
    )
}
