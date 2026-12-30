package com.example.yourfants

import org.json.JSONArray
import org.json.JSONObject

/** Evaluates requirements for a concrete player/helper role assignment. */
object ProvocationCardEligibility {
    private val actionPermissions = mapOf(
        "vaginal_penetration" to listOf("classic_sex"),
        "oral_genital" to listOf("oral_genital"),
        "deep_oral" to listOf("oral_genital", "deep_oral"),
        "vaginal_fingering" to listOf("vaginal_fingering"),
        "manual_genital" to listOf("mutual_masturbation"),
        "self_masturbation" to listOf("masturbation"),
        "anal_caress" to listOf("anal_caress"),
        "anilingus" to listOf("anilingus"),
        "anal_fingering" to listOf("anal_fingering"),
        "anal_penetration" to listOf("anal_sex"),
        "cross_dressing" to listOf("cross_dressing"),
        "domination" to listOf("domination"),
        "same_sex_interaction" to listOf("same_sex_interaction")
    )

    fun countEligible(
        cards: List<ProvocationCardPackLoader.Card>,
        man: ProvocationPlayerProfileStore.Profile,
        woman: ProvocationPlayerProfileStore.Profile
    ): Int = cards.count { isEligibleForPair(it, man, woman) }

    fun countEligibleForPair(
        cards: List<ProvocationCardPackLoader.Card>,
        man: ProvocationPlayerProfileStore.Profile,
        woman: ProvocationPlayerProfileStore.Profile
    ): Int = cards.count { isEligibleForPair(it, man, woman) }

    /** Counts cards the specified participant can open as the first player role. */
    fun countEligibleForPlayer(
        cards: List<ProvocationCardPackLoader.Card>,
        player: ProvocationPlayerProfileStore.Profile,
        helper: ProvocationPlayerProfileStore.Profile
    ): Int = cards.count { isEligible(it, player, helper) }

    fun isEligibleForPair(
        card: ProvocationCardPackLoader.Card,
        man: ProvocationPlayerProfileStore.Profile,
        woman: ProvocationPlayerProfileStore.Profile
    ): Boolean = isEligible(card, man, woman) || isEligible(card, woman, man)

    /** Applies finale-only restrictions after a participant has reached orgasm. */
    fun isEligibleWithOrgasmMarks(
        card: ProvocationCardPackLoader.Card,
        player: ProvocationPlayerProfileStore.Profile,
        helper: ProvocationPlayerProfileStore.Profile,
        orgasmMarks: Set<String>
    ): Boolean {
        if (!isEligible(card, player, helper)) return false
        if (card.stage != "finale" || orgasmMarks.isEmpty()) return true
        val requirements = card.requirements ?: return true
        // Restrictions apply to the participant's actual role in each action,
        // not to every action in which the participant appears.
        val penetrationActions = setOf(
            "vaginal_penetration", "anal_penetration", "vaginal_fingering", "anal_fingering"
        )
        val manualPenetrationActions = setOf("vaginal_fingering", "anal_fingering")
        for (i in 0 until requirements.length()) {
            val item = requirements.getJSONObject(i)
            val gender = if (item.getString("gender") == "man") "M" else "F"
            val actions = item.getJSONArray("actions")
            for (j in 0 until actions.length()) {
                val action = actions.getJSONObject(j)
                val category = action.getString("category")
                val role = action.getString("role")

                // After his orgasm, a man cannot perform penetration. He may
                // still receive anal penetration and continue non-penetrative
                // actions for his partner.
                if ("M" in orgasmMarks && gender == "M" &&
                    role == "perform" && category in penetrationActions
                ) return false

                // After her orgasm, keep non-clitoral stimulation available:
                // some women are comfortable continuing oral/manual ласки, and
                // vaginal penetration remains allowed. Block only explicitly
                // clitoral stimulation and manual penetration performed by her.
                if ("F" in orgasmMarks && gender == "F" &&
                    role == "perform" && category in manualPenetrationActions
                ) return false
                // Clitoral stimulation is marked structurally in card_categories,
                // never inferred from wording in the card text.
                if ("F" in orgasmMarks && gender == "F" &&
                    role == "receive" && "clitoral_stimulation" in card.categories
                ) return false

                // Self-masturbation is performed by the participant recorded
                // with role=perform; the mirrored receive record is only a link.
                if (gender in orgasmMarks &&
                    category == "self_masturbation" && role == "perform"
                ) return false
            }
        }
        return true
    }
    fun isEligible(
        card: ProvocationCardPackLoader.Card,
        player: ProvocationPlayerProfileStore.Profile,
        helper: ProvocationPlayerProfileStore.Profile
    ): Boolean {
        val requirements = card.requirements ?: return card.stage == "acquaintance"
        return runCatching {
            val byRole = mutableMapOf<String, JSONObject>()
            for (i in 0 until requirements.length()) {
                val item = requirements.getJSONObject(i)
                byRole[item.getString("participant")] = item
            }
            if (byRole.keys != setOf("player", "helper_1")) return false
            val profiles = mapOf("player" to player, "helper_1" to helper)
            byRole.forEach { (role, requirement) ->
                val profile = profiles.getValue(role)
                val expectedGender = if (requirement.getString("gender") == "man") "M" else "F"
                if (profile.gender != expectedGender) return false
                val orientation = stringArray(requirement.getJSONArray("orientation")).toSet()
                if (orientation.intersect(profile.orientation.toSet()).isEmpty()) return false
                // A mutual-masturbation card has two independent gates:
                // each participant must allow self-masturbation (checked by
                // the self_masturbation action below) and mutual masturbation.
                if ("mutual_masturbation" in card.categories &&
                    "do" !in profile.permissions.getOrDefault("mutual_masturbation", emptyList())
                ) return false

                val permissions = requirement.getJSONArray("permissions")
                for (i in 0 until permissions.length()) {
                    val permission = permissions.getJSONObject(i)
                    val category = permission.getString("category")
                    val required = stringArray(permission.getJSONArray("value"))
                    if (required.isNotEmpty() &&
                        !profile.permissions.getOrDefault(category, emptyList()).containsAll(required)
                    ) return false
                }
                val actions = requirement.getJSONArray("actions")
                for (i in 0 until actions.length()) {
                    val action = actions.getJSONObject(i)
                    val categories = actionPermissions[action.getString("category")].orEmpty()
                    val role = action.getString("role")
                    // The mirror receive record identifies the second participant;
                    // it does not mean that person receives physical stimulation.
                    val needed = when {
                        action.getString("category") == "self_masturbation" && role == "receive" -> null
                        role == "perform" -> "do"
                        else -> "receive"
                    }
                    if (needed != null) {
                        categories.forEach { category ->
                            if (needed !in profile.permissions.getOrDefault(category, emptyList())) return false
                        }
                    }
                }
            }
            true
        }.getOrDefault(false)
    }

    private fun stringArray(array: JSONArray): List<String> =
        List(array.length()) { array.getString(it) }
}
