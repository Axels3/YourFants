package com.example.yourfants

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** Local two-person profiles for the Provocation game. */
object ProvocationPlayerProfileStore {
    private const val PREFS = "YourFantsProvocationProfiles"
    private val permissionCategories = listOf(
        "classic_sex", "oral_genital", "vaginal_fingering", "masturbation",
        "mutual_masturbation", "anal_caress", "anilingus", "anal_fingering",
        "anal_sex", "cross_dressing", "deep_oral", "domination",
        "same_sex_interaction"
    )

    data class Profile(
        val name: String,
        val gender: String,
        val orientation: List<String>,
        val permissions: Map<String, List<String>>
    )

    fun load(context: Context, gender: String): Profile? {
        if (gender !in setOf("M", "F")) return null
        val key = if (gender == "M") "man" else "woman"
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(key, null) ?: return null
        return runCatching {
            val json = JSONObject(raw)
            val orientationArray = json.getJSONArray("orientation")
            val orientation = List(orientationArray.length()) { orientationArray.getString(it) }
            val permissionArray = json.getJSONArray("permissions")
            val permissions = mutableMapOf<String, List<String>>()
            for (i in 0 until permissionArray.length()) {
                val item = permissionArray.getJSONObject(i)
                val values = item.getJSONArray("value")
                permissions[item.getString("category")] = List(values.length()) { values.getString(it) }
            }
            Profile(json.getString("name"), json.getString("gender"), orientation, permissions)
        }.getOrNull()
    }

    fun save(context: Context, profile: Profile) {
        require(profile.gender in setOf("M", "F"))
        require(profile.name.isNotBlank())
        require(profile.orientation.isNotEmpty())
        require(profile.orientation.all { it in setOf("heterosexual", "homosexual", "bisexual") })
        require(profile.permissions.keys == permissionCategories.toSet())

        val permissions = JSONArray()
        permissionCategories.forEach { category ->
            val values = profile.permissions.getValue(category)
            require(values == emptyList<String>() || values == listOf("do") ||
                values == listOf("receive") || values == listOf("do", "receive"))
            permissions.put(JSONObject().put("category", category).put("value", JSONArray(values)))
        }
        val orientation = JSONArray()
        profile.orientation.forEach { orientation.put(it) }
        val json = JSONObject()
            .put("name", profile.name.trim())
            .put("gender", profile.gender)
            .put("orientation", orientation)
            .put("permissions", permissions)

        val key = if (profile.gender == "M") "man" else "woman"
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(key, json.toString()).apply()
    }
}
