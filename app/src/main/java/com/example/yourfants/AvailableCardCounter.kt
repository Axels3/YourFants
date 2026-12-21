package com.example.yourfants

import android.content.Context

object AvailableCardCounter {

    const val MODE_TRUTH = "truth"
    const val MODE_ACTION = "action"
    const val MODE_BOTH = "both"

    data class Result(
        val actions: List<TaskCardData>,
        val truths: List<TaskCardData>,
        val availableActionCount: Int,
        val availableTruthCount: Int,
        val availableGameCardCount: Int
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

        val gameCardCount = when (gameMode) {
            MODE_TRUTH -> truths.size
            MODE_ACTION -> actions.size
            MODE_BOTH -> minOf(actions.size, truths.size)
            else -> 0
        }

        return Result(
            actions = actions,
            truths = truths,
            availableActionCount = actions.size,
            availableTruthCount = truths.size,
            availableGameCardCount = gameCardCount
        )
    }
}