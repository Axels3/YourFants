package com.example.yourfants

import android.content.Context

object AvailableCardCounter {

    data class Result(
        val actions: List<TaskCardData>,
        val truths: List<TaskCardData>,
        val count: Int
    )

    fun calculate(
        context: Context,
        selectedSets: ArrayList<String>,
        gameMode: String,
        playerNames: List<String>,
        playerGenders: List<String>,
        allowPairMM: Boolean,
        allowPairMF: Boolean,
        allowPairFF: Boolean
    ): Result {
        val sections = CardPackLoader.loadSelectedCardSections(
            context,
            selectedSets
        )

        return calculate(
            sections,
            gameMode,
            playerNames,
            playerGenders,
            allowPairMM,
            allowPairMF,
            allowPairFF
        )
    }

    fun calculate(
        sections: CardSectionsData,
        gameMode: String,
        playerNames: List<String>,
        playerGenders: List<String>,
        allowPairMM: Boolean,
        allowPairMF: Boolean,
        allowPairFF: Boolean
    ): Result {

        val actions = sections.action.filter { card ->
            CardTargetRules.isEligibleForAllPlayers(
                listOf(card.text, card.description),
                playerNames,
                playerGenders,
                allowPairMM,
                allowPairMF,
                allowPairFF
            )
        }

        val truths = sections.truth.filter { card ->
            CardTargetRules.isEligibleForAllPlayers(
                listOf(card.text, card.description),
                playerNames,
                playerGenders,
                allowPairMM,
                allowPairMF,
                allowPairFF
            )
        }

        val count = when (gameMode) {
            "truth" -> truths.size
            "action" -> actions.size
            else -> minOf(actions.size, truths.size)
        }

        return Result(
            actions = actions,
            truths = truths,
            count = count
        )
    }
}