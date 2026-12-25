package com.example.yourfants

import android.content.Context
import org.json.JSONArray

object FamilyCardPackLoader {
    fun loadSelectedCards(context: Context, packIds: List<String>): List<TaskCardData> {
        val result = mutableListOf<TaskCardData>()
        packIds.forEach { packId ->
            val pack = PackCatalogStore.readPack(context, packId) ?: return@forEach
            val cards = pack.optJSONArray("cards")
                ?: pack.optJSONObject("cards")?.optJSONArray("cards")
                ?: pack.optJSONObject("sections")?.optJSONArray("cards")
                ?: JSONArray()
            val packName = pack.optString("name", packId)
            val packDescription = pack.optString("description")
            val packInstruction = pack.optString("instruction").trim()
            for (index in 0 until cards.length()) {
                val card = cards.optJSONObject(index) ?: continue
                val text = card.optString("text").trim().ifBlank { card.optString("task").trim() }
                if (text.isBlank()) continue
                val originalId = card.optString("id").ifBlank { "card_$index" }
                val alternatives = card.optJSONArray("alternatives")?.let { array ->
                    List(array.length()) { array.optString(it).trim() }.filter { it.isNotBlank() }
                }.orEmpty()
                val forbidden = card.optJSONArray("forbidden")?.let { a ->
                    List(a.length()) { a.optString(it) }
                }.orEmpty()
                val required = card.optJSONArray("required")?.let { a ->
                    List(a.length()) { a.optString(it) }
                }.orEmpty()
                result += TaskCardData(
                    id = "${packId}::${originalId}",
                    packName = packName,
                    packDescription = packDescription,
                    text = text,
                    instruction = card.optString("instruction").trim().ifBlank { packInstruction },
                    description = card.optString("description"),
                    forbidden = forbidden,
                    required = required,
                    note = card.optString("note"),
                    alternatives = alternatives
                )
            }
        }
        return result.distinctBy { it.text.trim().lowercase().replace(Regex("\\s+"), " ") }
    }
}