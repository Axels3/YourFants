package com.example.yourfants

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import kotlin.random.Random

/** Durable party state: pools, current field, open card, turn, orgasm marks and temporary stats. */
object ProvocationGameSessionStore {
    private const val PREFS = "YourFantsProvocationSession"
    private const val KEY = "session"

    data class Session(
        val stages: MutableList<String>,
        var stageIndex: Int,
        val remaining: MutableMap<String, MutableList<String>>,
        val field: MutableList<String>,
        val resolved: MutableSet<String>,
        var currentPlayer: String,
        var openCardId: String?,
        val orgasmMarks: MutableSet<String>,
        val stats: MutableMap<String, MutableMap<String, Int>>,
        val boardSize: Int,
        var fieldNumber: Int,
        val boardCountsByStage: MutableMap<String, Int> = mutableMapOf(),
        val personalPools: MutableMap<String, MutableMap<String, MutableList<String>>> = mutableMapOf()
    ) {
        val currentStage: String get() = stages.getOrElse(stageIndex) { stages.lastOrNull().orEmpty() }
    }

    fun start(
        context: Context,
        stages: List<String>,
        cardsByStage: Map<String, List<ProvocationCardPackLoader.Card>>,
        boardSize: Int,
        eligibleForMan: Set<String>,
        eligibleForWoman: Set<String>,
        boardCountsByStage: Map<String, Int> = emptyMap(),
        gameCountsByStage: Map<String, Int> = emptyMap()
    ): Session {
        require(stages.isNotEmpty())
        require(boardSize == 3 || boardSize == 4)
        val personalPools = mutableMapOf<String, MutableMap<String, MutableList<String>>>()
        listOf("M" to eligibleForMan, "F" to eligibleForWoman).forEach { (player, eligible) ->
            val byStage = mutableMapOf<String, MutableList<String>>()
            stages.forEach { stage ->
                val eligibleIds = cardsByStage[stage].orEmpty().map { it.id }
                    .filter { it in eligible }.distinct().shuffled()
                val requested = (gameCountsByStage[stage] ?: eligibleIds.size).coerceIn(0, eligibleIds.size)
                byStage[stage] = eligibleIds.take(requested).toMutableList()
            }
            personalPools[player] = byStage
        }
        val pools = stages.associateWith { mutableListOf<String>() }.toMutableMap()
        val session = Session(
            stages.toMutableList(), 0, pools, mutableListOf(), mutableSetOf(),
            "M", null, mutableSetOf(),
            stages.associateWith { mutableMapOf("M_completed" to 0, "M_refused" to 0, "F_completed" to 0, "F_refused" to 0) }.toMutableMap(),
            boardSize, 0,
            stages.associateWith { stage ->
                boardCountsByStage[stage]?.takeIf { it in setOf(9, 12, 15, 16, 20, 25) } ?: boardSize * boardSize
            }.toMutableMap(),
            personalPools
        )
        check(createNextField(session, eligibleForMan, eligibleForWoman))
        save(context, session)
        return session
    }

    fun load(context: Context): Session? {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null) ?: return null
        return runCatching { fromJson(JSONObject(raw), context) }.getOrNull()
    }

    fun save(context: Context, session: Session) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY, toJson(session).toString()).apply()
    }

    fun setOpenCard(context: Context, session: Session, id: String?) {
        session.openCardId = id
        save(context, session)
    }

    fun moveOpenCard(context: Context, session: Session, delta: Int): String? {
        if (session.field.isEmpty()) return null
        val current = session.openCardId?.let { session.field.indexOf(it) } ?: 0
        val next = (current + delta).coerceIn(0, session.field.lastIndex)
        session.openCardId = session.field[next]
        save(context, session)
        return session.openCardId
    }

    fun resolve(
        context: Context,
        session: Session,
        cardId: String,
        cardStage: String,
        completed: Boolean,
        eligibleForMan: Set<String>,
        eligibleForWoman: Set<String>
    ): Boolean {
        if (cardId !in session.field || cardId in session.resolved) return false
        val playerPool = session.personalPools[session.currentPlayer]?.get(cardStage)
            ?: return false
        // A selected card is consumed only from the active player's personal pool.
        if (!playerPool.remove(cardId)) return false
        // Keep completed cards on the field; resolved controls their visual state.
        session.resolved.add(cardId)
        val stageStats = session.stats.getOrPut(cardStage) { mutableMapOf() }
        val key = session.currentPlayer + if (completed) "_completed" else "_refused"
        stageStats[key] = (stageStats[key] ?: 0) + 1
        val otherPlayer = if (session.currentPlayer == "M") "F" else "M"
        val otherHasFieldCard = session.field.any { id ->
            id !in session.resolved && session.personalPools[otherPlayer]
                ?.get(cardStage)?.contains(id) == true
        }
        session.currentPlayer = if (otherHasFieldCard) otherPlayer else session.currentPlayer
        session.openCardId = null
        // Keep the completed field visible until every tile is resolved.
        if (session.field.isNotEmpty() && session.resolved.containsAll(session.field)) {
            session.field.clear()
            if (!createNextField(session, eligibleForMan, eligibleForWoman)) {
                finish(context, session)
                return false
            }
        }
        save(context, session)
        return true
    }

    /**
     * Permission edits affect availability, not field composition. Keep every
     * unopened field card in place; only close the card that just became invalid.
     */
    fun applyEligibility(
        context: Context,
        session: Session,
        openCardEligible: Boolean = true
    ): Boolean {
        if (session.openCardId != null &&
            (!openCardEligible || session.openCardId !in session.field)
        ) {
            session.openCardId = null
        }
        save(context, session)
        return true
    }

    /**
     * Orgasm marks are permanent finale restrictions, unlike editable profile
     * permissions. Keep unavailable field tiles visible and mark them resolved.
     */
    fun applyOrgasmEligibility(
        context: Context,
        session: Session,
        excludedFinaleIds: Set<String>,
        openCardEligible: Boolean,
        eligibleForMan: Set<String>,
        eligibleForWoman: Set<String>
    ): Boolean {
        session.personalPools.values.forEach { it["finale"]?.removeAll(excludedFinaleIds) }
        session.remaining["finale"]?.removeAll(excludedFinaleIds)
        // Cards made unavailable by an orgasm stay visible, but are marked as
        // resolved so the field can finish without silently removing tiles.
        session.resolved.addAll(excludedFinaleIds.filter { it in session.field })
        if (session.openCardId != null &&
            (!openCardEligible || session.openCardId !in session.field ||
                session.openCardId in excludedFinaleIds)
        ) {
            session.openCardId = null
        }
        if (session.field.isNotEmpty() && session.resolved.containsAll(session.field)) {
            session.field.clear()
            if (!createNextField(session, eligibleForMan, eligibleForWoman)) {
                finish(context, session)
                return false
            }
        }
        save(context, session)
        return true
    }

    fun markOrgasm(context: Context, session: Session, gender: String) {
        require(gender == "M" || gender == "F")
        session.orgasmMarks.add(gender)
        save(context, session)
    }

    fun finish(context: Context, session: Session) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY, toJson(session).put("active", false).toString()).apply()
    }

    fun isActive(context: Context): Boolean = load(context) != null &&
        runCatching {
            val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null)
            raw != null && JSONObject(raw).optBoolean("active", true)
        }.getOrDefault(false)

    private fun createNextField(
        session: Session,
        eligibleForMan: Set<String>,
        eligibleForWoman: Set<String>
    ): Boolean {
        // Resolved markers belong to the previous field only. A card retained in
        // the other player's pool may legitimately appear again on a later field.
        session.resolved.clear()
        while (session.stageIndex < session.stages.size) {
            val stage = session.stages[session.stageIndex]
            val capacity = session.boardCountsByStage[stage] ?: session.boardSize * session.boardSize
            val manPool = session.personalPools["M"]?.get(stage).orEmpty()
            val womanPool = session.personalPools["F"]?.get(stage).orEmpty()
            // The shared field is drawn from the union of personal pools. IDs are
            // distinct on the field, but remain in both personal pools until used.
            if (manPool.isEmpty() && womanPool.isNotEmpty()) session.currentPlayer = "F"
            if (womanPool.isEmpty() && manPool.isNotEmpty()) session.currentPlayer = "M"
            val manDraw = manPool.shuffled()
            val womanDraw = womanPool.shuffled()
            val candidates = mutableListOf<String>()
            var manIndex = 0
            var womanIndex = 0
            while (candidates.size < capacity &&
                (manIndex < manDraw.size || womanIndex < womanDraw.size)
            ) {
                if (manIndex < manDraw.size) {
                    val id = manDraw[manIndex++]
                    if (id !in candidates) candidates += id
                }
                if (candidates.size < capacity && womanIndex < womanDraw.size) {
                    val id = womanDraw[womanIndex++]
                    if (id !in candidates) candidates += id
                }
            }
            if (candidates.isNotEmpty()) {
                session.field.addAll(candidates)
                // Start with a player who has at least one card on this field.
                val activeHasCard = candidates.any { it in session.personalPools[session.currentPlayer]?.get(stage).orEmpty() }
                if (!activeHasCard) session.currentPlayer = if (session.currentPlayer == "M") "F" else "M"
                session.fieldNumber++
                return true
            }
            session.stageIndex++
        }
        return false
    }

    /** Return a swiped card to the active player's pool and replace its field slot. */
    fun returnSwipedCard(
        context: Context,
        session: Session,
        cardId: String,
        cardStage: String,
        eligibleForActivePlayer: Set<String>
    ): String? {
        if (cardId !in session.field || cardId in session.resolved) return null
        val playerPool = session.personalPools[session.currentPlayer]?.get(cardStage) ?: return null
        if (cardId !in playerPool) return null
        val slot = session.field.indexOf(cardId)
        val replacement = playerPool.firstOrNull { it in eligibleForActivePlayer && it !in session.field }
            ?: return null
        session.field[slot] = replacement
        session.openCardId = replacement
        // The swiped card remains in the player's pool and is eligible to reappear.
        save(context, session)
        return replacement
    }

    internal fun selectBalancedPool(
        candidates: List<String>,
        requestedCount: Int,
        eligibleForMan: Set<String>,
        eligibleForWoman: Set<String>
    ): List<String>? {
        if (requestedCount <= 0) return emptyList()
        return candidates.distinct().filter { it in eligibleForMan || it in eligibleForWoman }
            .take(requestedCount).takeIf { it.isNotEmpty() }
    }

    internal fun selectBalancedField(
        candidates: List<String>,
        capacity: Int,
        firstPlayer: String,
        eligibleForMan: Set<String>,
        eligibleForWoman: Set<String>
    ): List<String>? {
        if (capacity <= 0) return null
        return candidates.distinct().filter { it in eligibleForMan || it in eligibleForWoman }
            .take(capacity).takeIf { it.isNotEmpty() }
    }

    private fun toJson(session: Session): JSONObject {
        val remaining = JSONObject()
        session.remaining.forEach { (stage, ids) -> remaining.put(stage, JSONArray(ids)) }
        val personalPools = JSONObject().apply {
            session.personalPools.forEach { (player, byStage) ->
                put(player, JSONObject().apply { byStage.forEach { (stage, ids) -> put(stage, JSONArray(ids)) } })
            }
        }
        val stats = JSONObject()
        session.stats.forEach { (stage, values) -> stats.put(stage, JSONObject(values as Map<*, *>)) }
        return JSONObject()
            .put("active", true)
            .put("stages", JSONArray(session.stages))
            .put("stageIndex", session.stageIndex)
            .put("remaining", remaining)
            .put("personalPools", personalPools)
            .put("field", JSONArray(session.field))
            .put("resolved", JSONArray(session.resolved))
            .put("currentPlayer", session.currentPlayer)
            .put("openCardId", session.openCardId)
            .put("orgasmMarks", JSONArray(session.orgasmMarks))
            .put("stats", stats)
            .put("boardSize", session.boardSize)
            .put("boardCountsByStage", JSONObject().apply {
                session.boardCountsByStage.forEach { (stage, count) -> put(stage, count) }
            })
            .put("fieldNumber", session.fieldNumber)
    }

    private fun fromJson(json: JSONObject, context: Context): Session {
        val stagesArray = json.getJSONArray("stages")
        val stages = MutableList(stagesArray.length()) { stagesArray.getString(it) }
        val remainingJson = json.getJSONObject("remaining")
        val remaining = mutableMapOf<String, MutableList<String>>()
        stages.forEach { stage ->
            val array = remainingJson.optJSONArray(stage) ?: JSONArray()
            remaining[stage] = MutableList(array.length()) { array.getString(it) }
        }
        val personalPoolsJson = json.optJSONObject("personalPools")
        val personalPools = mutableMapOf<String, MutableMap<String, MutableList<String>>>()
        listOf("M", "F").forEach { player ->
            val playerJson = personalPoolsJson?.optJSONObject(player)
            val byStage = mutableMapOf<String, MutableList<String>>()
            stages.forEach { stage ->
                val array = playerJson?.optJSONArray(stage) ?: remainingJson.optJSONArray(stage) ?: JSONArray()
                byStage[stage] = MutableList(array.length()) { array.getString(it) }
            }
            personalPools[player] = byStage
        }
        val fieldArray = json.getJSONArray("field")
        val resolvedArray = json.getJSONArray("resolved")
        // Migrate an older shared-pool save. Unresolved cards already placed on
        // the field were removed from the legacy pool, so restore them to both
        // personal pools using the authoritative card-to-stage mapping.
        if (personalPoolsJson == null) {
            val cardStages = ProvocationCardPackLoader.load(context).decks
                .flatMap { it.cards }.associate { it.id to it.stage }
            val resolvedIds = (0 until resolvedArray.length()).map { index -> resolvedArray.getString(index) }.toSet()
            for (i in 0 until fieldArray.length()) {
                val id = fieldArray.getString(i)
                if (id in resolvedIds) continue
                val stage = cardStages[id] ?: continue
                listOf("M", "F").forEach { player ->
                    val playerStagePool = personalPools[player]?.get(stage) ?: return@forEach
                    if (id !in playerStagePool) playerStagePool.add(id)
                }
            }
        }
        val marksArray = json.getJSONArray("orgasmMarks")
        val statsJson = json.getJSONObject("stats")
        val stats = mutableMapOf<String, MutableMap<String, Int>>()
        stages.forEach { stage ->
            val values = statsJson.optJSONObject(stage) ?: JSONObject()
            stats[stage] = mutableMapOf(
                "M_completed" to values.optInt("M_completed"),
                "M_refused" to values.optInt("M_refused"),
                "F_completed" to values.optInt("F_completed"),
                "F_refused" to values.optInt("F_refused")
            )
        }
        val boardCountsJson = json.optJSONObject("boardCountsByStage")
        val boardCounts = stages.associateWith { stage ->
            boardCountsJson?.optInt(stage, json.optInt("boardSize", 4).let { it * it })
                ?.takeIf { it in setOf(9, 12, 15, 16, 20, 25) } ?: 16
        }.toMutableMap()
        return Session(
            stages, json.getInt("stageIndex"), remaining,
            MutableList(fieldArray.length()) { fieldArray.getString(it) },
            MutableList(resolvedArray.length()) { resolvedArray.getString(it) }.toMutableSet(),
            json.optString("currentPlayer", "M"),
            json.optString("openCardId").takeIf { it.isNotBlank() && it != "null" },
            MutableList(marksArray.length()) { marksArray.getString(it) }.toMutableSet(),
            stats, json.optInt("boardSize", 4), json.optInt("fieldNumber", 1),
            boardCounts, personalPools
        )
    }
}
