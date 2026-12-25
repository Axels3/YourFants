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
    val origin: PackOrigin,
    val categoryId: String = "party",
    val gameId: String = PackCatalogStore.GAME_ID,
    val modeId: String = ""
)

object PackCatalogStore {

    const val GAME_ID = "truth_or_dare"
    const val FORMAT_VERSION = 1

    private const val PREFS = "YourFantsCatalog"
    private const val KEY_PACKS = "packs"
    private const val KEY_HIDDEN_BUILT_INS = "hidden_built_ins"
    private const val DIRECTORY = "card_packs"

    private data class BuiltInPack(
        val id: String,
        val name: String,
        val assetPath: String,
        val categoryId: String = "party",
        val gameId: String = GAME_ID
    )

    private val builtIns = listOf(
        BuiltInPack(R.id.setCompany.toString(), "Импровизация", "cards/improvisation.json"),
        BuiltInPack(R.id.setHumor.toString(), "Телефон", "cards/phone.json"),
        BuiltInPack(R.id.setBravery.toString(), "Актёрство", "cards/acting.json"),
        BuiltInPack(R.id.setOpen.toString(), "Застольные", "cards/table.json"),
        BuiltInPack(R.id.setFlirt.toString(), "Компания", "cards/company.json"),
        BuiltInPack(R.id.setAwkward.toString(), "Пикантные", "cards/spicy.json"),
        BuiltInPack("builtin_crocodile", "Крокодил", "cards/crocodile.json"),
        BuiltInPack("builtin_taboo", "Табу", "cards/taboo.json"),
        BuiltInPack(
            "builtin_family_crocodile_easy",
            "Крокодил — уровень 1",
            "family/crocodile/easy.json",
            categoryId = "games",
            gameId = "crocodile"
        ),
        BuiltInPack(
            "builtin_family_crocodile_absurd",
            "Абсурдные ситуации",
            "family/crocodile/absurd.json",
            categoryId = "games",
            gameId = "crocodile"
        ),
        BuiltInPack(
            "builtin_family_elias_abstract",
            "Абстракция без условий",
            "family/elias/abstract.json",
            categoryId = "games",
            gameId = "elias"
        ),
        BuiltInPack(
            "builtin_family_elias_absurd_required",
            "Абсурд с предписаниями",
            "family/elias/absurd_required.json",
            categoryId = "games",
            gameId = "elias"
        ),
        BuiltInPack(
            "builtin_family_equivoki_simple",
            "Простые слова и фразы",
            "family/equivoki/simple.json",
            categoryId = "games",
            gameId = "equivoki"
        ),
        BuiltInPack(
            "builtin_family_equivoki_abstract",
            "Абстракция",
            "family/equivoki/abstract.json",
            categoryId = "games",
            gameId = "equivoki"
        ),
        BuiltInPack(
            "builtin_family_equivoki_absurd",
            "Абсурд",
            "family/equivoki/absurd.json",
            categoryId = "games",
            gameId = "equivoki"
        ),
        BuiltInPack(
            "builtin_fants_pictcher",
            "Пикчер",
            "fants/pictcher.json",
            categoryId = "games",
            gameId = "fants"
        ),
        BuiltInPack(
            "builtin_fants_table",
            "Застольные",
            "fants/table.json",
            categoryId = "games",
            gameId = "fants"
        ),
        BuiltInPack(
            "builtin_fants_drunk_company",
            "Пьяная компания",
            "fants/drunk_company.json",
            categoryId = "games",
            gameId = "fants"
        ),
        BuiltInPack(
            "builtin_fants_teenagers",
            "Подростковые (16–18)",
            "fants/teenagers.json",
            categoryId = "games",
            gameId = "fants"
        )
    )

    fun list(context: Context): List<CardPackInfo> {
        val hidden = preferences(context).getStringSet(KEY_HIDDEN_BUILT_INS, emptySet()) ?: emptySet()
        val array = preferences(context).getString(KEY_PACKS, null)
            ?.let { runCatching { JSONArray(it) }.getOrNull() }
            ?: JSONArray()
        val overrides = (0 until array.length()).mapNotNull { array.optJSONObject(it) }
            .associateBy { it.optString("id") }
        val result = builtIns.filterNot { it.id in hidden }.map { builtIn ->
            val saved = overrides[builtIn.id]
            CardPackInfo(
                builtIn.id,
                saved?.optString("name")?.takeIf { it.isNotBlank() } ?: builtIn.name,
                saved?.optString("description").orEmpty(),
                PackOrigin.BUILT_IN,
                saved?.optString("category_id")?.ifBlank { builtIn.categoryId } ?: builtIn.categoryId,
                saved?.optString("game_id")?.ifBlank { builtIn.gameId } ?: builtIn.gameId,
                saved?.optString("mode_id").orEmpty()
            )
        }.toMutableList()

        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            val id = item.optString("id")
            val name = item.optString("name").trim()
            if (id.isBlank() || name.isBlank()) continue

            val origin = runCatching {
                PackOrigin.valueOf(item.optString("origin"))
            }.getOrDefault(PackOrigin.IMPORTED)

            if (builtIns.none { it.id == id }) {
                result.add(
                    CardPackInfo(
                        id = id,
                        name = name,
                        description = item.optString("description"),
                        origin = origin,
                        categoryId = item.optString("category_id").ifBlank { "party" },
                        gameId = item.optString("game_id").ifBlank { GAME_ID },
                        modeId = item.optString("mode_id")
                    )
                )
            }
        }
        return result
    }

    fun readPack(context: Context, packId: String): JSONObject? {
        val builtIn = builtIns.firstOrNull { it.id == packId }
        val file = File(packDirectory(context), "$packId.json")
        val source = runCatching {
            if (file.isFile) {
                JSONObject(file.readText())
            } else if (builtIn != null) {
                context.assets.open(builtIn.assetPath)
                    .bufferedReader().use { JSONObject(it.readText()) }
            } else {
                return null
            }
        }.getOrNull() ?: return null

        val metadata = list(context).firstOrNull { it.id == packId }
        source.put("name", source.optString("name").ifBlank { metadata?.name ?: builtIn?.name.orEmpty() })
        source.put("category_id", source.optString("category_id").ifBlank { metadata?.categoryId ?: builtIn?.categoryId ?: "party" })
        source.put("game_id", source.optString("game_id").ifBlank { metadata?.gameId ?: builtIn?.gameId ?: GAME_ID })
        source.put("mode_id", source.optString("mode_id").ifBlank { metadata?.modeId.orEmpty() })
        return ensureCardIds(source)
    }

    fun createManualPack(
        context: Context,
        name: String,
        description: String,
        categoryId: String = "party",
        gameId: String = GAME_ID,
        modeId: String = ""
    ): String {
        require(name.isNotBlank()) { "Укажи название набора" }
        requireNameAvailable(context, name, null, categoryId, gameId, modeId)
        val id = UUID.randomUUID().toString()
        val json = JSONObject().apply {
            put("game_id", gameId)
            put("category_id", categoryId)
            put("mode_id", modeId)
            put("format_version", FORMAT_VERSION)
            put("name", name.trim())
            put("description", description.trim())
            if (gameId == GAME_ID) {
                put("action", JSONArray())
                put("truth", JSONArray())
                put("penalty", JSONArray())
            } else {
                put("cards", JSONArray())
            }
        }
        writePack(context, id, json)
        addMetadata(context, CardPackInfo(id, name.trim(), description.trim(), PackOrigin.MANUAL, categoryId, gameId, modeId))
        return id
    }

    fun importPack(
        context: Context,
        source: String,
        targetCategoryId: String = "party",
        targetGameId: String = GAME_ID
    ): String {
        val json = try {
            JSONObject(source)
        } catch (_: Exception) {
            throw IllegalArgumentException("Файл не является корректным JSON")
        }

        validateImportPack(json, targetGameId)

        val name = json.getString("name").trim()
        val categoryId = targetCategoryId
        val gameId = targetGameId
        val modeId = json.optString("mode_id")
        json.put("category_id", categoryId)
        json.put("game_id", gameId)
        requireNameAvailable(context, name, null, categoryId, gameId, modeId)
        val id = UUID.randomUUID().toString()
        json.remove("id")
        writePack(context, id, json)
        addMetadata(
            context,
            CardPackInfo(
                id,
                name,
                json.optString("description").trim(),
                PackOrigin.IMPORTED,
                categoryId,
                gameId,
                modeId
            )
        )
        return id
    }

    private fun validateImportPack(json: JSONObject, expectedGameId: String) {
        val gameId = json.optString("game_id")
        require(gameId == expectedGameId) {
            if (gameId.isBlank()) {
                "В файле отсутствует идентификатор игры (game_id)"
            } else {
                "Этот файл предназначен для другой игры (game_id: $gameId). Ожидается: $expectedGameId"
            }
        }

        val version = try {
            json.getInt("format_version")
        } catch (_: Exception) {
            throw IllegalArgumentException("Не указана версия формата файла (format_version)")
        }
        require(version == FORMAT_VERSION) {
            "Версия формата $version не поддерживается. Поддерживается версия $FORMAT_VERSION"
        }

        val name = json.opt("name")
        require(name is String && name.trim().isNotEmpty()) {
            "Не указано название набора (name)"
        }

        val description = json.opt("description")
        require(description == null || description is String) {
            "Поле description должно содержать текст"
        }

        val sectionIds = if (expectedGameId == GAME_ID) {
            listOf("action", "truth", "penalty")
        } else {
            listOf("cards")
        }
        var totalCards = 0
        sectionIds.forEach { sectionId ->
            val section = json.opt(sectionId)
            require(section is JSONArray) {
                "Раздел '$sectionId' отсутствует или имеет неверный формат: ожидается массив"
            }

            val cardIds = mutableSetOf<String>()
            for (index in 0 until section.length()) {
                val card = section.opt(index)
                require(card is JSONObject) {
                    "Карточка №${index + 1} в разделе '$sectionId' должна быть объектом"
                }

                val text = card.opt("text")
                require(text is String && text.trim().isNotEmpty()) {
                    "У карточки №${index + 1} в разделе '$sectionId' отсутствует текст"
                }

                listOf("description", "note").forEach { field ->
                    val value = card.opt(field)
                    require(value == null || value is String) {
                        "Поле '$field' карточки №${index + 1} должно содержать текст"
                    }
                }

                listOf("forbidden", "required").forEach { field ->
                    val value = card.opt(field)
                    require(value == null || value is JSONArray) {
                        "Поле '$field' карточки №${index + 1} должно быть массивом строк"
                    }
                    if (value is JSONArray) {
                        for (wordIndex in 0 until value.length()) {
                            require(value.opt(wordIndex) is String) {
                                "Поле '$field' карточки №${index + 1} содержит не текстовое значение"
                            }
                        }
                    }
                }

                val cardId = card.optString("id").trim()
                if (cardId.isNotEmpty()) {
                    require(cardIds.add(cardId)) {
                        "Повторяется идентификатор карточки '$cardId' в разделе '$sectionId'"
                    }
                }
                totalCards++
            }
        }

        require(totalCards > 0) { "В наборе нет ни одной карточки" }
    }

    fun saveManualPack(context: Context, packId: String, json: JSONObject) {
        val info = list(context).firstOrNull { it.id == packId }
            ?: error("Набор не найден")
        val newName = json.optString("name", info.name).trim()
        require(newName.isNotBlank()) { "Укажи название набора" }
        requireNameAvailable(context, newName, packId, info.categoryId, info.gameId, info.modeId)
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
        File(packDirectory(context), "$packId.json").delete()
        if (info.origin == PackOrigin.BUILT_IN) {
            val hidden = preferences(context).getStringSet(KEY_HIDDEN_BUILT_INS, emptySet())?.toMutableSet() ?: mutableSetOf()
            hidden.add(packId)
            preferences(context).edit().putStringSet(KEY_HIDDEN_BUILT_INS, hidden).apply()
        }
        saveMetadata(context, readMetadata(context).filter { it.id != packId })
    }

    private fun requireNameAvailable(
        context: Context,
        name: String,
        excludingId: String?,
        categoryId: String,
        gameId: String,
        modeId: String
    ) {
        val normalized = SavedPlayersStore.normalize(name)
        require(normalized.isNotBlank()) { "Укажи название набора" }
        val duplicate = list(context).firstOrNull {
            it.id != excludingId &&
                it.categoryId == categoryId &&
                it.gameId == gameId &&
                it.modeId == modeId &&
                SavedPlayersStore.normalize(it.name) == normalized
        }
        require(duplicate == null) { "Набор с таким названием уже существует в этой категории и игре" }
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

    private fun ensureCardIds(json: JSONObject): JSONObject {
        listOf("action", "truth", "penalty", "cards").forEach { section ->
            val cards = json.optJSONArray(section) ?: return@forEach
            for (index in 0 until cards.length()) {
                val card = cards.optJSONObject(index) ?: continue
                if (card.optString("id").isBlank()) {
                    card.put("id", "legacy_${section}_$index")
                }
            }
        }
        return json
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

    private fun readMetadata(context: Context): List<CardPackInfo> {
        val array = preferences(context).getString(KEY_PACKS, null)
            ?.let { runCatching { JSONArray(it) }.getOrNull() } ?: JSONArray()
        return (0 until array.length()).mapNotNull { index ->
            val item = array.optJSONObject(index) ?: return@mapNotNull null
            val id = item.optString("id")
            val name = item.optString("name").trim()
            if (id.isBlank() || name.isBlank()) null else CardPackInfo(
                id, name, item.optString("description"),
                runCatching { PackOrigin.valueOf(item.optString("origin")) }.getOrDefault(PackOrigin.IMPORTED),
                item.optString("category_id").ifBlank { "party" },
                item.optString("game_id").ifBlank { GAME_ID },
                item.optString("mode_id")
            )
        }
    }

    private fun addMetadata(context: Context, info: CardPackInfo) {
        val all = readMetadata(context).filterNot { it.id == info.id }.toMutableList()
        all.add(info)
        saveMetadata(context, all)
    }

    private fun updateMetadata(context: Context, info: CardPackInfo) {
        val all = readMetadata(context).filterNot { it.id == info.id }.toMutableList()
        all.add(info)
        saveMetadata(context, all)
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
                    put("category_id", pack.categoryId)
                    put("game_id", pack.gameId)
                    put("mode_id", pack.modeId)
                }
            )
        }
        preferences(context).edit().putString(KEY_PACKS, array.toString()).apply()
    }
}
