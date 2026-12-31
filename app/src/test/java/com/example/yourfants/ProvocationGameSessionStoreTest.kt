package com.example.yourfants

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProvocationGameSessionStoreTest {

    @Test
    fun selectBalancedField_excludesCardsAvailableToOnlyOneParticipant() {
        val manOnly = (1..5).map { "m$it" }
        val womanOnly = (1..4).map { "w$it" }
        val shared = (1..3).map { "s$it" }
        val field = ProvocationGameSessionStore.selectBalancedField(
            candidates = manOnly + womanOnly + shared,
            capacity = 9,
            firstPlayer = "M",
            eligibleForMan = (manOnly + shared).toSet(),
            eligibleForWoman = (womanOnly + shared).toSet()
        )
        assertEquals(shared.toSet(), field?.toSet())
    }

    @Test
    fun selectBalancedField_returnsOnlySharedCardsWhenBoardHasRoom() {
        val shared = (1..4).map { "s$it" }
        val manOnly = listOf("m1", "m2")
        val womanOnly = listOf("w1", "w2")
        val field = ProvocationGameSessionStore.selectBalancedField(
            candidates = shared + manOnly + womanOnly,
            capacity = 9,
            firstPlayer = "F",
            eligibleForMan = (shared + manOnly).toSet(),
            eligibleForWoman = (shared + womanOnly).toSet()
        )
        assertEquals(shared.toSet(), field?.toSet())
    }

    @Test
    fun selectBalancedPool_includesOnlyCardsEligibleForBothParticipants() {
        val manOnly = listOf("m1", "m2")
        val womanOnly = listOf("w1", "w2")
        val shared = listOf("s1", "s2", "s3")
        val pool = ProvocationGameSessionStore.selectBalancedPool(
            candidates = manOnly + womanOnly + shared,
            requestedCount = 9,
            eligibleForMan = (manOnly + shared).toSet(),
            eligibleForWoman = (womanOnly + shared).toSet()
        )
        assertEquals(shared.toSet(), pool?.toSet())
    }

    @Test
    fun selectBalancedPool_respectsRequestedCount() {
        val shared = (1..5).map { "s$it" }.toSet()
        val pool = ProvocationGameSessionStore.selectBalancedPool(
            candidates = shared.toList(),
            requestedCount = 3,
            eligibleForMan = shared,
            eligibleForWoman = shared
        )
        assertEquals(3, pool?.size)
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
