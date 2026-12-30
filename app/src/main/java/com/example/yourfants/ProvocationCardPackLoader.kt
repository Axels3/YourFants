package com.example.yourfants

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException

/**
 * Independent loader for the Provocation decks.
 * It deliberately does not use PackCatalogStore.
 */
object ProvocationCardPackLoader {
    private const val ROOT = "provication"

    val stages = listOf("acquaintance", "seduction", "foreplay", "edge", "finale")

    private val categories = mapOf(
        "acquaintance" to emptySet(),
        "seduction" to setOf("kissing", "touching", "hugging", "petting", "roleplay"),
        "foreplay" to setOf("intimate_touching", "petting", "blindfold", "roleplay"),
        "edge" to setOf(
            "petting", "intimate_touching", "manual_stimulation", "oral_pleasure",
            "manual_penetration", "anal_caress", "anal_fingering", "blindfold",
            "roleplay", "mutual_masturbation", "masturbation"
        ),
        "finale" to setOf(
            "vaginal_penetration", "anal_penetration", "oral_genital",
            "mutual_masturbation", "masturbation", "roleplay"
        )
    )

    data class Card(
        val id: String,
        val text: String,
        val categories: List<String>,
        val requirements: JSONArray?,
        val imagePath: String?,
        val stage: String,
        val deck: String
    )

    data class Deck(
        val stage: String,
        val name: String,
        val cards: List<Card>,
        val partPaths: List<String>
    )

    data class LoadResult(
        val decks: List<Deck>,
        val rejectedParts: List<String>
    )

    fun load(context: Context): LoadResult {
        val rejected = mutableListOf<String>()
        val byDeck = linkedMapOf<Pair<String, String>, MutableList<Pair<Int, Pair<String, List<Card>>>>>()
        // Track part filenames even when their JSON cannot be parsed.
        val partFiles = linkedMapOf<Pair<String, String>, MutableList<Pair<Int, String>>>()

        stages.forEach { stage ->
            val stagePath = "$ROOT/$stage"
            val deckNames = try {
                context.assets.list(stagePath).orEmpty().sorted()
            } catch (_: IOException) {
                emptyList()
            }
            deckNames.forEach { deckName ->
                val deckPath = "$stagePath/$deckName"
                val files = try {
                    context.assets.list(deckPath).orEmpty()
                        .filter { it.endsWith(".json") }
                        .sorted()
                } catch (_: IOException) {
                    emptyList()
                }
                files.forEach { fileName ->
                    val match = Regex("^([a-z0-9_]+)_part_(\\d+)\\.json$").matchEntire(fileName)
                    if (match == null || match.groupValues[1] != deckName) {
                        rejected += "$deckPath/$fileName"
                        return@forEach
                    }
                    val partNumber = match.groupValues[2].toIntOrNull()
                    if (partNumber == null || partNumber <= 0) {
                        rejected += "$deckPath/$fileName"
                        return@forEach
                    }
                    val path = "$deckPath/$fileName"
                    partFiles.getOrPut(stage to deckName) { mutableListOf() }.add(partNumber to path)
                    val parsed = runCatching { parsePart(context, path, stage, deckName) }.getOrNull()
                    if (parsed == null) {
                        rejected += path
                        return@forEach
                    }
                    byDeck.getOrPut(stage to deckName) { mutableListOf() }
                        .add(partNumber to (path to parsed))
                }
            }
        }

        val decks = mutableListOf<Deck>()
        byDeck.toSortedMap(compareBy<Pair<String, String>> { it.first }.thenBy { it.second })
            .forEach { (key, parts) ->
                val sorted = parts.sortedBy { it.first }
                val duplicateParts = partFiles[key].orEmpty()
                    .groupBy { it.first }.filterValues { it.size > 1 }.keys
                val duplicatePaths = partFiles[key].orEmpty()
                    .filter { it.first in duplicateParts }.map { it.second }.toSet()
                rejected += duplicatePaths
                val validParts = sorted.filter { it.first !in duplicateParts }
                // If an ID is repeated across parts of the same deck, reject every
                // part participating in the collision, not just the later one.
                val partsById = validParts.flatMap { part ->
                    part.second.second.map { card -> card.id to part.first }
                }.groupBy({ it.first }, { it.second })
                val conflictingPartNumbers = partsById.values
                    .filter { it.distinct().size > 1 }
                    .flatten()
                    .toSet()
                val cards = mutableListOf<Card>()
                val paths = mutableListOf<String>()
                validParts.forEach { (partNumber, pair) ->
                    if (partNumber in conflictingPartNumbers) {
                        rejected += pair.first
                    } else {
                        cards += pair.second
                        paths += pair.first
                    }
                }
                if (cards.isNotEmpty()) decks += Deck(key.first, key.second, cards, paths)
            }

        // IDs must be unique across every distinct stage/deck pair.
        val duplicateDeckIds = decks.flatMap { deck ->
            deck.cards.map { it.id to (deck.stage to deck.name) }
        }.groupBy { it.first }
            .filterValues { entries -> entries.map { it.second }.distinct().size > 1 }
            .keys
        val filteredDecks = decks.filterNot { deck ->
            deck.cards.any { it.id in duplicateDeckIds }
        }
        // Fully identical cards may be collapsed only across different decks.
        // ID, text, categories and structurally equal requirements must all match.
        // Two distinct available images are meaningful and therefore keep both.
        val retainedCards = mutableListOf<Card>()
        filteredDecks.forEach { deck ->
            deck.cards.forEach { card ->
                val duplicateIndex = retainedCards.indexOfFirst { existing ->
                    existing.stage == card.stage &&
                        existing.deck != card.deck &&
                        existing.id == card.id &&
                        existing.text == card.text &&
                        existing.categories == card.categories &&
                        canonicalJson(existing.requirements) == canonicalJson(card.requirements) &&
                        !(existing.imagePath != null && card.imagePath != null &&
                            existing.imagePath != card.imagePath)
                }
                if (duplicateIndex < 0) {
                    retainedCards += card
                } else {
                    val existing = retainedCards[duplicateIndex]
                    if (existing.imagePath == null && card.imagePath != null) {
                        retainedCards[duplicateIndex] = card
                    }
                }
            }
        }
        val uniqueCardsByDeck = retainedCards.groupBy { it.stage to it.deck }
        val deduplicatedDecks = filteredDecks.mapNotNull { deck ->
            val uniqueCards = uniqueCardsByDeck[deck.stage to deck.name].orEmpty()
            if (uniqueCards.isEmpty()) null else deck.copy(cards = uniqueCards)
        }
        return LoadResult(deduplicatedDecks, rejected.distinct())
    }

    /** Canonicalizes JSON objects without depending on their key insertion order. */
    private fun canonicalJson(value: Any?): String = when (value) {
        null, JSONObject.NULL -> "null"
        is JSONObject -> {
            val keys = mutableListOf<String>()
            val iterator = value.keys()
            while (iterator.hasNext()) keys += iterator.next()
            keys.sorted().joinToString(prefix = "{", postfix = "}") { key ->
                JSONObject.quote(key) + ":" + canonicalJson(value.get(key))
            }
        }
        is JSONArray -> (0 until value.length()).joinToString(prefix = "[", postfix = "]") { index ->
            canonicalJson(value.get(index))
        }
        is String -> JSONObject.quote(value)
        else -> value.toString()
    }

    private fun parsePart(
        context: Context,
        path: String,
        expectedStage: String,
        expectedDeck: String
    ): List<Card> {
        val json = context.assets.open(path).bufferedReader().use { JSONObject(it.readText()) }
        requireExactKeys(json, setOf("stage", "deck", "cards"))
        require((json.opt("stage") as? String) == expectedStage)
        require((json.opt("deck") as? String) == expectedDeck)
        val cards = json.opt("cards") as? JSONArray ?: error("cards must be an array")
        require(cards.length() > 0)

        val result = mutableListOf<Card>()
        val ids = mutableSetOf<String>()
        var previousIdNumber: Int? = null
        for (index in 0 until cards.length()) {
            val item = cards.opt(index) as? JSONObject ?: error("card must be an object")
            val allowed = if (expectedStage == "acquaintance") {
                setOf("id", "text", "image")
            } else {
                setOf("id", "text", "card_categories", "requirements", "image")
            }
            require(item.keys().asSequence().all { it in allowed }) { "Unknown card field" }
            val id = item.opt("id") as? String ?: error("id is required")
            require(Regex("^" + Regex.escape(expectedDeck) + "_\\d{3,}$").matches(id))
            require(ids.add(id)) { "Duplicate ID in part" }
            val idNumber = id.substringAfterLast('_').toIntOrNull()
                ?: error("Card ID suffix must be numeric")
            previousIdNumber?.let { previous ->
                require(idNumber == previous + 1) { "Card IDs must be sequential within a part" }
            }
            previousIdNumber = idNumber
            if (!item.has("text")) continue
            val text = item.opt("text") as? String ?: error("text must be a string")
            if (text.isBlank()) continue

            val categoryArray = item.opt("card_categories")
            val cardCategories = when (categoryArray) {
                null -> emptyList()
                is JSONArray -> List(categoryArray.length()) { i ->
                    categoryArray.opt(i) as? String ?: error("Category must be string")
                }
                else -> error("card_categories must be an array")
            }
            require(cardCategories.all { it in categories.getValue(expectedStage) })

            val requirements = if (expectedStage == "acquaintance") {
                require(!item.has("requirements"))
                null
            } else {
                item.opt("requirements") as? JSONArray ?: error("requirements is required")
            }
            if (expectedStage != "acquaintance") validateRequirements(requirements!!)

            // An invalid or missing image must not invalidate an otherwise valid card.
            val imagePath = (item.opt("image") as? String)
                ?.takeIf { it == "$id.jpg" }
                ?.let { fileName ->
                    val deckFolder = path.substringBeforeLast('/')
                    "$deckFolder/pictures/$fileName"
                }
                ?.takeIf { candidate ->
                    runCatching {
                        val options = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
                        context.assets.open(candidate).use { stream ->
                            android.graphics.BitmapFactory.decodeStream(stream, null, options)
                        }
                        options.outWidth > 0 && options.outHeight > 0 && options.outMimeType == "image/jpeg"
                    }.getOrDefault(false)
                }
            result += Card(id, text, cardCategories, requirements, imagePath, expectedStage, expectedDeck)
        }
        return result
    }

    private fun validateRequirements(requirements: JSONArray) {
        val permissionCategories = setOf(
            "classic_sex", "oral_genital", "vaginal_fingering", "masturbation",
            "mutual_masturbation", "anal_caress", "anilingus", "anal_fingering",
            "anal_sex", "cross_dressing", "deep_oral", "domination",
            "same_sex_interaction"
        )
        val actionCategories = setOf(
            "kissing", "touching", "hugging", "petting", "vaginal_penetration",
            "oral_genital", "deep_oral", "vaginal_fingering", "manual_genital",
            "self_masturbation", "anal_caress", "anilingus", "anal_fingering",
            "anal_penetration", "cross_dressing", "domination", "same_sex_interaction"
        )
        require(requirements.length() == 2)
        val participants = mutableMapOf<String, JSONObject>()
        for (index in 0 until requirements.length()) {
            val participant = requirements.opt(index) as? JSONObject ?: error("Requirement must be object")
            requireExactKeys(
                participant,
                setOf("participant", "gender", "orientation", "actions", "permissions")
            )
            val role = participant.opt("participant") as? String ?: error("participant must be string")
            require(role in setOf("player", "helper_1"))
            require(!participants.containsKey(role))
            val gender = participant.opt("gender") as? String ?: error("gender must be string")
            require(gender in setOf("man", "woman"))
            val orientations = participant.opt("orientation") as? JSONArray ?: error("orientation must be array")
            require(orientations.length() > 0)
            val orientationValues = mutableSetOf<String>()
            for (i in 0 until orientations.length()) {
                val value = orientations.opt(i) as? String ?: error("orientation value must be string")
                require(value in setOf("heterosexual", "homosexual", "bisexual"))
                require(orientationValues.add(value))
            }

            val permissions = participant.opt("permissions") as? JSONArray ?: error("permissions must be array")
            require(permissions.length() == permissionCategories.size)
            val seenPermissions = mutableSetOf<String>()
            for (i in 0 until permissions.length()) {
                val permission = permissions.opt(i) as? JSONObject ?: error("permission must be object")
                requireExactKeys(permission, setOf("category", "value"))
                val category = permission.opt("category") as? String ?: error("permission category must be string")
                require(category in permissionCategories && seenPermissions.add(category))
                val values = permission.opt("value") as? JSONArray ?: error("permission value must be array")
                val actual = List(values.length()) { j ->
                    values.opt(j) as? String ?: error("permission value must be string")
                }
                require(actual == emptyList<String>() ||
                    actual == listOf("do") ||
                    actual == listOf("receive") ||
                    actual == listOf("do", "receive"))
            }
            require(seenPermissions == permissionCategories)

            val actions = participant.opt("actions") as? JSONArray ?: error("actions must be array")
            val uniqueActions = mutableSetOf<String>()
            for (i in 0 until actions.length()) {
                val action = actions.opt(i) as? JSONObject ?: error("action must be object")
                requireExactKeys(action, setOf("category", "action_type", "role", "partner"))
                val actionCategory = action.opt("category") as? String ?: error("action category must be string")
                val actionRole = action.opt("role") as? String ?: error("action role must be string")
                val actionPartner = action.opt("partner") as? String ?: error("action partner must be string")
                require(actionCategory in actionCategories)
                require(actionRole in setOf("perform", "receive"))
                require(actionPartner in setOf("player", "helper_1") && actionPartner != role)
                val types = action.opt("action_type") as? JSONArray ?: error("action_type must be array")
                require(types.length() == 0) { "action_type must be empty in the first version" }
                val signature = listOf(
                    actionCategory,
                    types.toString(),
                    actionRole,
                    actionPartner
                ).joinToString("|")
                require(uniqueActions.add(signature)) { "Duplicate action record" }
            }
            participants[role] = participant
        }
        require(participants.keys == setOf("player", "helper_1"))
        require(participants.getValue("player").optString("gender") !=
            participants.getValue("helper_1").optString("gender"))

        // Every action must have exactly one mirrored record on the other participant.
        participants.forEach { (role, participant) ->
            val otherRole = if (role == "player") "helper_1" else "player"
            val ownActions = participant.getJSONArray("actions")
            val otherActions = participants.getValue(otherRole).getJSONArray("actions")
            for (i in 0 until ownActions.length()) {
                val action = ownActions.getJSONObject(i)
                val category = action.opt("category") as? String ?: error("action category must be string")
                val actionType = action.getJSONArray("action_type").toString()
                val actionRole = action.opt("role") as? String ?: error("action role must be string")
                val oppositeRole = if (actionRole == "perform") "receive" else "perform"
                var matches = 0
                for (j in 0 until otherActions.length()) {
                    val candidate = otherActions.getJSONObject(j)
                    if ((candidate.opt("category") as? String) == category &&
                        candidate.optJSONArray("action_type")?.toString() == actionType &&
                        (candidate.opt("role") as? String) == oppositeRole &&
                        (candidate.opt("partner") as? String) == role
                    ) matches++
                }
                require(matches == 1) { "Action must have exactly one mirrored record" }
            }
        }
    }

    private fun requireExactKeys(json: JSONObject, allowed: Set<String>) {
        require(json.keys().asSequence().all { it in allowed }) { "Unknown JSON field" }
        require(allowed.all { json.has(it) }) { "Missing required JSON field" }
    }
}
