package com.example.yourfants

import org.junit.Assert.*
import org.junit.Test

class CardTargetRulesTest {

    @Test
    fun partnerCandidates_respectGenderRules() {
        val genders = listOf("M", "M", "F", "F")

        assertEquals(listOf(1), CardTargetRules.partnerCandidates(0, genders, true, false, false))
        assertEquals(listOf(2, 3), CardTargetRules.partnerCandidates(0, genders, false, true, false))
        assertEquals(listOf(0, 1), CardTargetRules.partnerCandidates(2, genders, false, true, false))
        assertTrue(CardTargetRules.partnerCandidates(8, genders, true, true, true).isEmpty())
    }

    @Test
    fun playerPlaceholder_requiresAnotherPlayer() {
        assertFalse(
            CardTargetRules.isEligibleForAllPlayers(
                listOf("Позови {player}"),
                listOf("Анна"),
                listOf("F"),
                true, true, true
            )
        )
        assertTrue(
            CardTargetRules.isEligibleForAllPlayers(
                listOf("Позови {player}"),
                listOf("Анна", "Иван"),
                listOf("F", "M"),
                true, true, true
            )
        )
    }

    @Test
    fun partnerPlaceholder_requiresValidPartnerForEveryPlayer() {
        val names = listOf("Анна", "Иван")
        val genders = listOf("F", "M")

        assertTrue(
            CardTargetRules.isEligibleForAllPlayers(
                listOf("Обратись к {partner}"),
                names, genders,
                false, true, false
            )
        )
        assertFalse(
            CardTargetRules.isEligibleForAllPlayers(
                listOf("Обратись к {partner}"),
                names, genders,
                false, false, false
            )
        )
    }

    @Test
    fun substitutions_replacePlaceholders() {
        assertEquals(
            "Анна, передай Ивану привет",
            CardTargetRules.applySubstitutions(
                "{player}, передай {partner} привет",
                mapOf("{player}" to "Анна", "{partner}" to "Ивану")
            )
        )
    }
}
