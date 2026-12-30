package com.example.yourfants

import org.json.JSONArray
import org.json.JSONObject

/** Applies the pair's saved profiles to a card's participant requirements. */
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
    ): Int = cards.count { isEligible(it, man, woman) }

    fun isEligible(
        card: ProvocationCardPackLoader.Card,
        man: ProvocationPlayerProfileStore.Profile,
        woman: ProvocationPlayerProfileStore.Profile
    ): Boolean {
        val requirements = card.requirements ?: return card.stage == "acquaintance"
        return runCatching {
            val byRole = mutableMapOf<String, JSONObject>()
            for (i in 0 until requirements.length()) {
                val item = requirements.getJSONObject(i)
                byRole[item.getString("participant")] = item
            }
            if (byRole.keys != setOf("player", "helper_1")) return false

            val profilesByRole = mutableMapOf<String, ProvocationPlayerProfileStore.Profile>()
            byRole.forEach { (role, requirement) ->
                val requiredGender = requirement.getString("gender")
                val profile = when (requiredGender) {
                    "man" -> man
                    "woman" -> woman
                    else -> return false
                }
                if (profile.gender != if (requiredGender == "man") "M" else "F") return false
                val allowedOrientation = stringArray(requirement.getJSONArray("orientation")).toSet()
                if (allowedOrientation.intersect(profile.orientation.toSet()).isEmpty()) return false

                val permissionArray = requirement.getJSONArray("permissions")
                for (i in 0 until permissionArray.length()) {
                    val permission = permissionArray.getJSONObject(i)
                    val category = permission.getString("category")
                    val required = stringArray(permission.getJSONArray("value"))
                    if (required.isNotEmpty() &&
                        !profile.permissions.getOrDefault(category, emptyList()).containsAll(required)
                    ) return false
                }
                profilesByRole[role] = profile
            }

            byRole.forEach { (role, requirement) ->
                val profile = profilesByRole.getValue(role)
                val actions = requirement.getJSONArray("actions")
                for (i in 0 until actions.length()) {
                    val action = actions.getJSONObject(i)
                    val categories = actionPermissions[action.getString("category")].orEmpty()
                    if (categories.isEmpty()) continue
                    val needed = if (action.getString("role") == "perform") "do" else "receive"
                    categories.forEach { category ->
                        if (needed !in profile.permissions.getOrDefault(category, emptyList())) return false
                    }
                }
            }
            true
        }.getOrDefault(false)
    }

    private fun stringArray(array: JSONArray): List<String> =
        List(array.length()) { array.getString(it) }
}
