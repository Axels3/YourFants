package com.example.yourfants

import org.junit.Assert.*
import org.junit.Test

class CardTargetRulesRegressionTest {

    @Test
    fun partnerPlaceholderInDescription_isValidatedLikePlaceholderInText() {
        val eligible = CardTargetRules.isEligibleForAllPlayers(
            texts = listOf("Обычный текст карточки", "Дополнение: обратись к {partner}"),
            playerNames = listOf("Анна"),
            genders = listOf("F"),
            allowMM = true,
            allowMF = true,
            allowFF = true
        )

        assertFalse(eligible)
    }

    @Test
    fun playerPlaceholderInDescription_requiresAtLeastTwoPlayers() {
        val eligible = CardTargetRules.isEligibleForAllPlayers(
            texts = listOf("Обычное задание", "Описание: выбери {player}"),
            playerNames = listOf("Иван"),
            genders = listOf("M"),
            allowMM = true,
            allowMF = true,
            allowFF = true
        )

        assertFalse(eligible)
    }

    @Test
    fun partnerPlaceholder_isEligibleOnlyWhenEveryPlayerHasAllowedPartner() {
        val names = listOf("Иван", "Пётр", "Анна")
        val genders = listOf("M", "M", "F")

        assertFalse(
            CardTargetRules.isEligibleForAllPlayers(
                listOf("Поговори с {partner}"),
                names, genders,
                allowMM = false,
                allowMF = true,
                allowFF = false
            )
        )

        assertTrue(
            CardTargetRules.isEligibleForAllPlayers(
                listOf("Поговори с {partner}"),
                names, genders,
                allowMM = true,
                allowMF = true,
                allowFF = false
            )
        )
    }

    @Test
    fun createSubstitutions_returnsOnlyOtherPlayersAndAllowedPartner() {
        val names = listOf("Иван", "Пётр", "Анна")
        val genders = listOf("M", "M", "F")

        val substitutions = CardTargetRules.createSubstitutions(
            texts = listOf("{player} и {partner}"),
            currentIndex = 0,
            playerNames = names,
            genders = genders,
            allowMM = false,
            allowMF = true,
            allowFF = false
        )

        assertNotNull(substitutions)
        assertTrue(names.drop(1).contains(substitutions!!["{player}"]))
        assertEquals("Анна", substitutions["{partner}"])
    }

    @Test
    fun applySubstitutions_replacesBothPlaceholdersAndLeavesOtherTextUntouched() {
        val result = CardTargetRules.applySubstitutions(
            "Позови {player}, затем обратись к {partner}.",
            mapOf("{player}" to "Петю", "{partner}" to "Анну")
        )

        assertEquals("Позови Петю, затем обратись к Анну.", result)
    }
}
