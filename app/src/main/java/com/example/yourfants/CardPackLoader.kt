package com.example.yourfants

import android.content.Context
import org.json.JSONObject

data class TargetData(
    val type: String,
    val selection: String,
    val gender: String,
    val count: Int
)

data class TaskCardData(
    val id: String,
    val packName: String,
    val text: String,
    val description: String,
    val forbidden: List<String>,
    val required: List<String>,
    val target: TargetData? = null
)

// Три отдельных раздела выбранных наборов
data class CardSectionsData(
    val action: List<TaskCardData>,
    val truth: List<TaskCardData>,
    val penalty: List<TaskCardData>
)

object CardPackLoader {

    private val packFiles = mapOf(
        R.id.setCompany.toString() to "improvisation.json"
    )

    // Новый основной метод: загружает все три раздела
    fun loadSelectedCardSections(
        context: Context,
        selectedSetIds: ArrayList<String>
    ): CardSectionsData {

        val actionCards = mutableListOf<TaskCardData>()
        val truthCards = mutableListOf<TaskCardData>()
        val penaltyCards = mutableListOf<TaskCardData>()

        for (setId in selectedSetIds) {

            val fileName = packFiles[setId] ?: continue

            try {
                val jsonText = context.assets
                    .open("cards/$fileName")
                    .bufferedReader()
                    .use { it.readText() }

                val pack = JSONObject(jsonText)
                val packName = pack.optString("name")
                val sections = pack.getJSONArray("sections")

                for (i in 0 until sections.length()) {
                    val section = sections.getJSONObject(i)
                    val sectionId = section.optString("id")

                    val cards = section.optJSONArray("cards")
                        ?: continue

                    for (j in 0 until cards.length()) {
                        val card = cards.getJSONObject(j)

                        val text = card.optString("text").trim()
                        if (text.isEmpty()) continue

                        val targetJson = card.optJSONObject("target")

                        val target = targetJson?.let {
                            TargetData(
                                type = it.optString("type"),
                                selection = it.optString("selection"),
                                gender = it.optString("gender"),
                                count = it.optInt("count", 1)
                            )
                        }

                        val task = TaskCardData(
                            id = card.optString("id"),
                            packName = packName,
                            text = text,
                            description = card.optString("description").trim(),
                            forbidden = readStringList(card, "forbidden"),
                            required = readStringList(card, "required"),
                            target = target
                        )

                        when (sectionId) {
                            "action" -> actionCards.add(task)
                            "truth" -> truthCards.add(task)
                            "penalty" -> penaltyCards.add(task)
                        }
                    }
                }

            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        return CardSectionsData(
            action = actionCards,
            truth = truthCards,
            penalty = penaltyCards
        )
    }

    // Старый метод оставляем для совместимости
    fun loadSelectedActionCards(
        context: Context,
        selectedSetIds: ArrayList<String>
    ): List<TaskCardData> {
        return loadSelectedCardSections(context, selectedSetIds).action
    }

    private fun readStringList(
        json: JSONObject,
        key: String
    ): List<String> {
        val array = json.optJSONArray(key) ?: return emptyList()

        return (0 until array.length())
            .mapNotNull { index ->
                array.optString(index)
                    .trim()
                    .takeIf { it.isNotEmpty() }
            }
    }
}


