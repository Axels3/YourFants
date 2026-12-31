package com.example.yourfants

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProvocationGameSessionStoreTest {

    @Test
    fun selectBalancedField_fillsBoardWithAlternatingRoleAvailability() {
        val manOnly = (1..5).map { "m$it" }
        val womanOnly = (1..4).map { "w$it" }
        val candidates = manOnly + womanOnly

        val field = ProvocationGameSessionStore.selectBalancedField(
            candidates = candidates,
            capacity = 9,
            firstPlayer = "M",
            eligibleForMan = manOnly.toSet(),
            eligibleForWoman = womanOnly.toSet()
        )

        assertNotNull(field)
        assertEquals(9, field!!.size)
        assertEquals(5, field.count { it in manOnly })
        assertEquals(4, field.count { it in womanOnly })
        assertEquals(9, field.toSet().size)
    }

    @Test
    fun selectBalancedField_sharedCardsCountForBothParticipants() {
        val shared = (1..4).map { "s$it" }.toSet()

        val field = ProvocationGameSessionStore.selectBalancedField(
            candidates = shared.toList(),
            capacity = 4,
            firstPlayer = "F",
            eligibleForMan = shared,
            eligibleForWoman = shared
        )

        assertEquals(shared, field?.toSet())
    }

    @Test
    fun selectBalancedField_returnsLargestAvailableBalancedField() {
        val manOnly = (1..5).map { "m$it" }
        val womanOnly = (1..4).map { "w$it" }

        val field = ProvocationGameSessionStore.selectBalancedField(
            candidates = manOnly + womanOnly,
            capacity = 16,
            firstPlayer = "M",
            eligibleForMan = manOnly.toSet(),
            eligibleForWoman = womanOnly.toSet()
        )

        assertEquals(9, field?.size)
        assertTrue(field.orEmpty().count { it in manOnly } >= 5)
        assertTrue(field.orEmpty().count { it in womanOnly } >= 4)
    }

    @Test
    fun selectBalancedPool_supportsEitherParticipantStarting() {
        val manOnly = (1..4).map { "m$it" }
        val womanOnly = (1..4).map { "w$it" }
        val shared = "shared"
        val pool = ProvocationGameSessionStore.selectBalancedPool(
            candidates = manOnly + womanOnly + shared,
            requestedCount = 9,
            eligibleForMan = manOnly.toSet() + shared,
            eligibleForWoman = womanOnly.toSet() + shared
        )
        assertNotNull(pool)
        val selected = pool.orEmpty()
        assertEquals(9, selected.size)
        assertTrue(selected.count { it in manOnly || it == shared } >= 5)
        assertTrue(selected.count { it in womanOnly || it == shared } >= 5)
    }

    @Test
    fun selectBalancedPool_reducesCountWhenOneParticipantHasFewerEligibleCards() {
        val manOnly = (1..8).map { "m$it" }
        val womanOnly = (1..3).map { "w$it" }
        val pool = ProvocationGameSessionStore.selectBalancedPool(
            candidates = manOnly + womanOnly,
            requestedCount = 11,
            eligibleForMan = manOnly.toSet(),
            eligibleForWoman = womanOnly.toSet()
        )
        assertNotNull(pool)
        val selected = pool.orEmpty()
        assertEquals(6, selected.size)
        assertEquals(3, selected.count { it in manOnly })
        assertEquals(3, selected.count { it in womanOnly })
    }

    @Test
    fun selectBalancedField_returnsNullWhenNoCardIsEligible() {
        val field = ProvocationGameSessionStore.selectBalancedField(
            candidates = listOf("a", "b", "c"),
            capacity = 9,
            firstPlayer = "M",
            eligibleForMan = emptySet(),
            eligibleForWoman = emptySet()
        )

        assertNull(field)
    }
}
