package com.example.yourfants

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

enum class PackOrigin { BUILT_IN, MANUAL, IMPORTED }

data class CardPackInfo(
    val id: String,
    val name: String,
    val description: String,
    val origin: PackOrigin
)

object PackCatalogStore {

    private const val PREFS = "YourFantsCatalog"
    private const val KEY_PACKS = "packs"
    private const val DIRECTORY = "card_packs"

    private data class BuiltInPack(
        val id: String,
        val name: String,
        val fileName: String
    )

    private val builtIns = listOf(
        BuiltInPack(R.id.setCompany.toString(), "Импровизация", "improvisation.json"),
        BuiltInPack(R.id.setHumor.toString(), "Телефон", "phone.json"),
        BuiltInPack(R.id.setBravery.toString(), "Актёрство", "acting.json"),
        BuiltInPack(R.id.setOpen.toString(), "Застольные", "table.json"),
        BuiltInPack(R.id.setFlirt.toString(), "Компания", "company.json"),
        BuiltInPack(R.id.setAwkward.toString(), "Пикантные", "spicy.json"),
        BuiltInPack(R.id.setBigCompany.toString(), "Крокодил", "crocodile.json"),
        BuiltInPack(R.id.setMixed.toString(), "Табу", "taboo.json")
    )

    fun list(context: Context): List<CardPackInfo> {
        val result = builtIns.map {
            CardPackInfo(it.id, it.name, "", PackOrigin.BUILT_IN)
        }.toMutableList()

        val array = preferences(context).getString(KEY_PACKS, null)
            ?.let { runCatching { JSONArray(it) }.getOrNull() }
            ?: JSONArray()

        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            val id = item.optString("id")
            val name = item.optString("name").trim()
            if (id.isBlank() || name.isBlank()) continue

            val origin = runCatching {
                PackOrigin.valueOf(item.optString("origin"))
            }.getOrDefault(PackOrigin.IMPORTED)

            result.add(
                CardPackInfo(
                    id = id,
                    name = name,
                    description = item.optString("description"),
                    origin = origin
                )
            )
        }
        return result
    }

    fun readPack(context: Context, packId: String): JSONObject? {
        val builtIn = builtIns.firstOrNull { it.id == packId }
        return if (builtIn != null) {
            runCatching {
                context.assets.open("cards/${builtIn.fileName}")
                    .bufferedReader().use { JSONObject(it.readText()) }
            }.getOrNull()
        } else {
            val file = File(packDirectory(context), "$packId.json")
            if (!file.isFile) null
            else runCatching { JSONObject(file.readText()) }.getOrNull()
        }
    }

    fun createManualPack(context: Context, name: String, description: String): String {
        val id = UUID.randomUUID().toString()
        val json = JSONObject().apply {
            put("name", name.trim())
            put("description", description.trim())
            put("action", JSONArray())
            put("truth", JSONArray())
            put("penalty", JSONArray())
        }
        writePack(context, id, json)
        addMetadata(context, CardPackInfo(id, name.trim(), description.trim(), PackOrigin.MANUAL))
        return id
    }

    fun importPack(context: Context, source: String): String {
        val json = JSONObject(source)
        val name = json.optString("name").trim()
        require(name.isNotEmpty()) { "В JSON не указано название набора" }

        val hasCards = listOf("action", "truth", "penalty").any { sectionId ->
            val cards = findSection(json, sectionId)
            (0 until cards.length()).any { index ->
                cards.optJSONObject(index)?.optString("text")?.isNotBlank() == true
            }
        }
        require(hasCards) { "В наборе нет карточек с текстом" }

        val id = UUID.randomUUID().toString()
        json.remove("id")
        writePack(context, id, json)
        addMetadata(
            context,
            CardPackInfo(
                id,
                name,
                json.optString("description").trim(),
                PackOrigin.IMPORTED
            )
        )
        return id
    }

    fun saveManualPack(context: Context, packId: String, json: JSONObject) {
        val info = list(context).firstOrNull { it.id == packId }
            ?: error("Набор не найден")
        require(info.origin == PackOrigin.MANUAL) { "Этот набор нельзя редактировать" }
        writePack(context, packId, json)
        updateMetadata(
            context,
            info.copy(
                name = json.optString("name", info.name).trim(),
                description = json.optString("description", info.description).trim()
            )
        )
    }

    fun deletePack(context: Context, packId: String) {
        val info = list(context).firstOrNull { it.id == packId } ?: return
        require(info.origin != PackOrigin.BUILT_IN) { "Встроенный набор нельзя удалить" }
        File(packDirectory(context), "$packId.json").delete()
        val kept = list(context).filter { it.id != packId }
        saveMetadata(context, kept.filter { it.origin != PackOrigin.BUILT_IN })
    }

    private fun findSection(pack: JSONObject, sectionId: String): JSONArray {
        pack.optJSONArray(sectionId)?.let { return it }
        pack.optJSONObject(sectionId)?.optJSONArray("cards")?.let { return it }

        val sectionsObject = pack.optJSONObject("sections")
        sectionsObject?.optJSONArray(sectionId)?.let { return it }
        sectionsObject?.optJSONObject(sectionId)?.optJSONArray("cards")?.let { return it }

        val sectionsArray = pack.optJSONArray("sections")
        if (sectionsArray != null) {
            for (i in 0 until sectionsArray.length()) {
                val section = sectionsArray.optJSONObject(i) ?: continue
                val id = section.optString("id").ifBlank { section.optString("type") }
                if (id == sectionId) return section.optJSONArray("cards") ?: JSONArray()
            }
        }
        return JSONArray()
    }

    private fun writePack(context: Context, packId: String, json: JSONObject) {
        val directory = packDirectory(context)
        if (!directory.exists()) directory.mkdirs()
        File(directory, "$packId.json").writeText(json.toString(2), Charsets.UTF_8)
    }

    private fun packDirectory(context: Context): File =
        File(context.filesDir, DIRECTORY)

    private fun preferences(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun addMetadata(context: Context, info: CardPackInfo) {
        val custom = list(context).filter { it.origin != PackOrigin.BUILT_IN }.toMutableList()
        custom.add(info)
        saveMetadata(context, custom)
    }

    private fun updateMetadata(context: Context, info: CardPackInfo) {
        val custom = list(context).filter { it.origin != PackOrigin.BUILT_IN }
            .map { if (it.id == info.id) info else it }
        saveMetadata(context, custom)
    }

    private fun saveMetadata(context: Context, packs: List<CardPackInfo>) {
        val array = JSONArray()
        packs.forEach { pack ->
            array.put(
                JSONObject().apply {
                    put("id", pack.id)
                    put("name", pack.name)
                    put("description", pack.description)
                    put("origin", pack.origin.name)
                }
            )
        }
        preferences(context).edit().putString(KEY_PACKS, array.toString()).apply()
    }
}
