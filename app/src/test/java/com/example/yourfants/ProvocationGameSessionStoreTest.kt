package com.example.yourfants

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ProvocationGameSessionStoreTest {

    @Test
    fun selectBalancedField_includesCardsFromEitherPersonalPool() {
        val manOnly = listOf("m1", "m2")
        val womanOnly = listOf("w1", "w2")
        val shared = listOf("s1", "s2")
        val field = ProvocationGameSessionStore.selectBalancedField(
            candidates = manOnly + womanOnly + shared,
            capacity = 9,
            firstPlayer = "M",
            eligibleForMan = (manOnly + shared).toSet(),
            eligibleForWoman = (womanOnly + shared).toSet()
        )
        assertEquals((manOnly + womanOnly + shared).toSet(), field?.toSet())
    }

    @Test
    fun selectBalancedPool_usesUnionOfPersonalEligibility() {
        val manOnly = listOf("m1", "m2")
        val womanOnly = listOf("w1", "w2")
        val pool = ProvocationGameSessionStore.selectBalancedPool(
            candidates = manOnly + womanOnly,
            requestedCount = 10,
            eligibleForMan = manOnly.toSet(),
            eligibleForWoman = womanOnly.toSet()
        )
        assertEquals((manOnly + womanOnly).toSet(), pool?.toSet())
    }

    @Test
    fun selectBalancedPool_respectsRequestedCount() {
        val candidates = (1..5).map { "c$it" }
        val pool = ProvocationGameSessionStore.selectBalancedPool(
            candidates = candidates,
            requestedCount = 3,
            eligibleForMan = candidates.toSet(),
            eligibleForWoman = emptySet()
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
