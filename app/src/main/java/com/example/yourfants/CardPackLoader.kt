
package com.example.yourfants

import android.content.Context
import android.util.Log
import org.json.JSONArray
import org.json.JSONObject

data class TaskCardData(
    val id: String,
    val packName: String,
    val packDescription: String = "",
    val text: String,
    val description: String,
    val forbidden: List<String>,
    val required: List<String>,
    val note: String = ""
)

data class CardSectionsData(
    val action: List<TaskCardData>,
    val truth: List<TaskCardData>,
    val penalty: List<TaskCardData>
)

object CardTargetRules {

    fun partnerCandidates(
        currentIndex: Int,
        genders: List<String>,
        allowMM: Boolean,
        allowMF: Boolean,
        allowFF: Boolean
    ): List<Int> {

        if (currentIndex !in genders.indices) return emptyList()

        val currentGender = genders[currentIndex]

        return genders.indices.filter { index ->

            if (index == currentIndex) return@filter false

            when (currentGender) {
                "M" -> when (genders[index]) {
                    "M" -> allowMM
                    "F" -> allowMF
                    else -> false
                }

                "F" -> when (genders[index]) {
                    "M" -> allowMF
                    "F" -> allowFF
                    else -> false
                }

                else -> false
            }
        }
    }

    fun isEligibleForAllPlayers(
        texts: List<String>,
        playerNames: List<String>,
        genders: List<String>,
        allowMM: Boolean,
        allowMF: Boolean,
        allowFF: Boolean
    ): Boolean {

        val combinedText = texts.joinToString("\n")

        if (combinedText.contains("{player}") && playerNames.size < 2) {
            return false
        }

        if (combinedText.contains("{partner}")) {

            if (playerNames.size < 2) return false

            for (index in playerNames.indices) {

                val candidates = partnerCandidates(
                    index,
                    genders,
                    allowMM,
                    allowMF,
                    allowFF
                )

                if (candidates.isEmpty()) {
                    return false
                }
            }
        }

        return true
    }

    fun isEligibleForPlayer(
        text: String,
        currentIndex: Int,
        playerNames: List<String>,
        genders: List<String>,
        allowMM: Boolean,
        allowMF: Boolean,
        allowFF: Boolean
    ): Boolean {

        if (text.contains("{player}") && playerNames.size < 2) {
            return false
        }

        if (text.contains("{partner}")) {

            return partnerCandidates(
                currentIndex,
                genders,
                allowMM,
                allowMF,
                allowFF
            ).isNotEmpty()
        }

        return true
    }

    fun createSubstitutions(
        texts: List<String>,
        currentIndex: Int,
        playerNames: List<String>,
        genders: List<String>,
        allowMM: Boolean,
        allowMF: Boolean,
        allowFF: Boolean
    ): Map<String, String>? {

        val combinedText = texts.joinToString("\n")
        val result = mutableMapOf<String, String>()

        if (combinedText.contains("{player}")) {

            val candidates = playerNames.indices.filter {
                it != currentIndex
            }

            val selected = candidates.randomOrNull()
                ?: return null

            result["{player}"] = playerNames[selected]
        }

        if (combinedText.contains("{partner}")) {

            val candidates = partnerCandidates(
                currentIndex,
                genders,
                allowMM,
                allowMF,
                allowFF
            )

            val selected = candidates.randomOrNull()
                ?: return null

            result["{partner}"] = playerNames[selected]
        }

        return result
    }

    fun applySubstitutions(
        text: String,
        substitutions: Map<String, String>
    ): String {

        var result = text

        substitutions.forEach { (placeholder, name) ->
            result = result.replace(placeholder, name)
        }

        return result
    }
}

object CardPackLoader {

    private const val TAG = "CardPackLoader"

    private val packFiles = mapOf(
        R.id.setCompany.toString() to "improvisation.json",
        R.id.setHumor.toString() to "phone.json",
        R.id.setBravery.toString() to "acting.json",
        R.id.setOpen.toString() to "table.json",
        R.id.setFlirt.toString() to "company.json",
        R.id.setAwkward.toString() to "spicy.json",
        R.id.setBigCompany.toString() to "crocodile.json",
        R.id.setMixed.toString() to "taboo.json"
    )

    fun loadSelectedCardSections(
        context: Context,
        selectedSetIds: ArrayList<String>
    ): CardSectionsData {

        val actionCards = mutableListOf<TaskCardData>()
        val truthCards = mutableListOf<TaskCardData>()
        val penaltyCards = mutableListOf<TaskCardData>()

        Log.d(TAG, "Начало загрузки наборов: $selectedSetIds")

        for (setId in selectedSetIds) {

            Log.d(TAG, "Выбран setId: $setId")

            val fileName = packFiles[setId]

            if (fileName == null) {
                Log.e(TAG, "Не найден файл для setId=$setId")
                continue
            }

            try {

                val jsonText = context.assets
                    .open("cards/$fileName")
                    .bufferedReader()
                    .use { it.readText() }

                Log.d(TAG, "Файл прочитан: $fileName")

                val pack = JSONObject(jsonText)
                val packName = pack.optString("name", fileName)
                val packDescription = pack.optString("description", "").trim()

                val action = readSection(pack, "action")
                val truth = readSection(pack, "truth")
                val penalty = readSection(pack, "penalty")

                actionCards.addAll(
                    createCards(action, packName, packDescription)
                )

                truthCards.addAll(
                    createCards(truth, packName, packDescription)
                )

                penaltyCards.addAll(
                    createCards(penalty, packName, packDescription)
                )

                Log.d(
                    TAG,
                    "$fileName загружен: " +
                            "action=${action.length()}, " +
                            "truth=${truth.length()}, " +
                            "penalty=${penalty.length()}"
                )

            } catch (e: Exception) {

                Log.e(
                    TAG,
                    "Ошибка загрузки $fileName: ${e.message}",
                    e
                )
            }
        }

        Log.d(
            TAG,
            "ИТОГО: action=${actionCards.size}, " +
                    "truth=${truthCards.size}, " +
                    "penalty=${penaltyCards.size}"
        )

        return CardSectionsData(
            action = actionCards,
            truth = truthCards,
            penalty = penaltyCards
        )
    }

    private fun readSection(
        pack: JSONObject,
        sectionId: String
    ): JSONArray {

        val rootArray = pack.optJSONArray(sectionId)

        if (rootArray != null) {
            return rootArray
        }

        val rootObject = pack.optJSONObject(sectionId)

        if (rootObject != null) {
            val cards = rootObject.optJSONArray("cards")

            if (cards != null) {
                return cards
            }
        }

        val sectionsObject = pack.optJSONObject("sections")

        if (sectionsObject != null) {
            val cards = sectionsObject.optJSONArray(sectionId)

            if (cards != null) {
                return cards
            }

            val sectionObject = sectionsObject.optJSONObject(sectionId)

            if (sectionObject != null) {
                val nestedCards = sectionObject.optJSONArray("cards")

                if (nestedCards != null) {
                    return nestedCards
                }
            }
        }

        val sectionsArray = pack.optJSONArray("sections")

        if (sectionsArray != null) {

            for (i in 0 until sectionsArray.length()) {

                val section = sectionsArray.optJSONObject(i)
                    ?: continue

                val id = section.optString("id")
                    .ifEmpty { section.optString("type") }

                if (id == sectionId) {

                    val cards = section.optJSONArray("cards")

                    if (cards != null) {
                        return cards
                    }
                }
            }
        }

        Log.w(TAG, "Раздел '$sectionId' не найден в наборе")
        return JSONArray()
    }

    private fun createCards(
        array: JSONArray,
        packName: String,
        packDescription: String
    ): List<TaskCardData> {

        val result = mutableListOf<TaskCardData>()

        for (i in 0 until array.length()) {

            val card = array.optJSONObject(i)
                ?: continue

            val text = card.optString("text").trim()

            if (text.isEmpty()) {
                Log.w(TAG, "Пропущена карточка без текста в наборе $packName")
                continue
            }

            result.add(
                TaskCardData(
                    id = card.optString("id"),
                    packName = packName,
                    packDescription = packDescription,
                    text = text,
                    description = card.optString("description").trim(),
                    forbidden = readStringList(card, "forbidden"),
                    required = readStringList(card, "required"),
                    note = card.optString("note", "").trim()
                )
            )
        }

        return result
    }

    private fun readStringList(
        json: JSONObject,
        key: String
    ): List<String> {

        val array = json.optJSONArray(key)
            ?: return emptyList()

        return (0 until array.length())
            .mapNotNull { index ->
                array.optString(index)
                    .trim()
                    .takeIf { it.isNotEmpty() }
            }
    }

    fun loadSelectedActionCards(
        context: Context,
        selectedSetIds: ArrayList<String>
    ): List<TaskCardData> {

        return loadSelectedCardSections(
            context,
            selectedSetIds
        ).action
    }
}
