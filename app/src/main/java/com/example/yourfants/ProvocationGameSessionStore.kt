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
        val boardCountsByStage: MutableMap<String, Int> = mutableMapOf()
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
        val pools = mutableMapOf<String, MutableList<String>>()
        stages.forEach { stage ->
            val eligibleIds = cardsByStage[stage].orEmpty().map { it.id }.filter {
                it in eligibleForMan || it in eligibleForWoman
            }.shuffled()
            val requested = (gameCountsByStage[stage] ?: eligibleIds.size).coerceIn(0, eligibleIds.size)
            val balanced = selectBalancedPool(
                eligibleIds, requested, eligibleForMan, eligibleForWoman
            ).orEmpty()
            pools[stage] = balanced.toMutableList()
        }
        val session = Session(
            stages.toMutableList(), 0, pools, mutableListOf(), mutableSetOf(),
            "M", null, mutableSetOf(),
            stages.associateWith { mutableMapOf("M_completed" to 0, "M_refused" to 0, "F_completed" to 0, "F_refused" to 0) }.toMutableMap(),
            boardSize, 0,
            stages.associateWith { stage ->
                boardCountsByStage[stage]?.takeIf { it in setOf(9, 12, 15, 16, 20, 25) } ?: boardSize * boardSize
            }.toMutableMap()
        )
        check(createNextField(session, eligibleForMan, eligibleForWoman))
        save(context, session)
        return session
    }

    fun load(context: Context): Session? {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null) ?: return null
        return runCatching { fromJson(JSONObject(raw)) }.getOrNull()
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
        // Keep completed cards on the field; resolved controls their visual state.
        session.resolved.add(cardId)
        val stageStats = session.stats.getOrPut(cardStage) { mutableMapOf() }
        val key = session.currentPlayer + if (completed) "_completed" else "_refused"
        stageStats[key] = (stageStats[key] ?: 0) + 1
        session.currentPlayer = if (session.currentPlayer == "M") "F" else "M"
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
        while (session.stageIndex < session.stages.size) {
            val stage = session.stages[session.stageIndex]
            val capacity = session.boardCountsByStage[stage] ?: session.boardSize * session.boardSize
            val pool = session.remaining.getOrPut(stage) { mutableListOf() }
            val eligibleCount = pool.count { it in eligibleForMan || it in eligibleForWoman }

            if (eligibleCount >= capacity) {
                val field = selectBalancedField(
                    pool, capacity, session.currentPlayer, eligibleForMan, eligibleForWoman
                )
                if (field != null && field.size == capacity) {
                    session.field.addAll(field)
                    pool.removeAll(field.toSet())
                    session.fieldNumber++
                    return true
                }
            }

            if (session.stageIndex == session.stages.lastIndex) {
                val field = selectBalancedField(
                    pool, capacity, session.currentPlayer, eligibleForMan, eligibleForWoman
                ) ?: return false
                if (field.isEmpty()) return false
                session.field.addAll(field)
                pool.removeAll(field.toSet())
                session.fieldNumber++
                return true
            }

            // Only the first field of the next selected stage may contain leftovers
            // from the previous stage; source draws use the specified 80/20 odds.
            val oldRemainder = pool.toList()
            val nextStage = session.stages[session.stageIndex + 1]
            val nextPool = session.remaining.getOrPut(nextStage) { mutableListOf() }
            val weightedCandidates = weightedTransitionOrder(
                oldRemainder, nextPool, eligibleForMan, eligibleForWoman
            )
            val nextCapacity = session.boardCountsByStage[nextStage] ?: session.boardSize * session.boardSize
            val field = selectBalancedField(
                weightedCandidates, nextCapacity, session.currentPlayer, eligibleForMan, eligibleForWoman
            )

            // Old-stage leftovers not chosen for this transition field are discarded.
            // If the combined pools cannot serve the player whose turn is next,
            // advance again instead of prematurely ending the whole party.
            pool.clear()
            session.stageIndex++
            if (field == null || field.isEmpty()) continue

            nextPool.removeAll(field.filter { it in nextPool }.toSet())
            session.field.addAll(field)
            session.fieldNumber++
            return true
        }
        return false
    }

    /**
     * Draws a weighted candidate order from the two stage pools. While both
     * pools contain eligible cards, each draw chooses the old stage with 80%
     * probability and the next stage with 20%. Once either pool is exhausted,
     * all remaining eligible cards come from the other pool.
     */
    private fun weightedTransitionOrder(
        oldPool: List<String>,
        nextPool: List<String>,
        eligibleForMan: Set<String>,
        eligibleForWoman: Set<String>
    ): List<String> {
        val isEligible = { id: String -> id in eligibleForMan || id in eligibleForWoman }
        val old = oldPool.filter(isEligible).distinct().shuffled().toMutableList()
        val next = nextPool.filter(isEligible).distinct().shuffled().toMutableList()
        val result = mutableListOf<String>()

        while (old.isNotEmpty() && next.isNotEmpty()) {
            if (Random.nextInt(100) < 80) {
                result += old.removeAt(Random.nextInt(old.size))
            } else {
                result += next.removeAt(Random.nextInt(next.size))
            }
        }
        result += old
        result += next
        return result
    }

    /**
     * Select a stage pool that can support either participant starting the stage.
     * For odd pool sizes both participants must have at least the rounded-up half.
     */
    internal fun selectBalancedPool(
        candidates: List<String>,
        requestedCount: Int,
        eligibleForMan: Set<String>,
        eligibleForWoman: Set<String>
    ): List<String>? {
        val eligible = candidates.distinct().filter {
            it in eligibleForMan || it in eligibleForWoman
        }
        for (size in minOf(requestedCount, eligible.size) downTo 1) {
            val requiredForEach = (size + 1) / 2
            val selected = mutableListOf<String>()
            for (index in eligible.indices) {
                if (selected.size == size) break
                val candidate = eligible[index]
                val trial = selected + candidate
                val remaining = eligible.drop(index + 1)
                val slotsLeft = size - trial.size
                val manDeficit = (requiredForEach - trial.count { it in eligibleForMan }).coerceAtLeast(0)
                val womanDeficit = (requiredForEach - trial.count { it in eligibleForWoman }).coerceAtLeast(0)
                val sharedAvailable = remaining.count { it in eligibleForMan && it in eligibleForWoman }
                val manOnlyAvailable = remaining.count { it in eligibleForMan && it !in eligibleForWoman }
                val womanOnlyAvailable = remaining.count { it in eligibleForWoman && it !in eligibleForMan }
                val minimumAdditional = manDeficit + womanDeficit -
                    minOf(sharedAvailable, manDeficit, womanDeficit)
                val canComplete =
                    sharedAvailable + manOnlyAvailable >= manDeficit &&
                    sharedAvailable + womanOnlyAvailable >= womanDeficit &&
                    minimumAdditional <= slotsLeft &&
                    remaining.size >= slotsLeft
                if (canComplete) selected.add(candidate)
            }
            if (selected.size == size &&
                selected.count { it in eligibleForMan } >= requiredForEach &&
                selected.count { it in eligibleForWoman } >= requiredForEach
            ) return selected
        }
        return null
    }

    /**
     * Select a field with enough cards for each participant's alternating turns.
     * Shared cards count for both roles; role-specific cards fill the remaining quotas.
     */
    internal fun selectBalancedField(
        candidates: List<String>,
        capacity: Int,
        firstPlayer: String,
        eligibleForMan: Set<String>,
        eligibleForWoman: Set<String>
    ): List<String>? {
        // Preserve the weighted candidate order while finding the largest
        // field that can serve both participants' alternating turns.
        val eligible = candidates.distinct().filter {
            it in eligibleForMan || it in eligibleForWoman
        }
        if (eligible.isEmpty()) return null

        for (size in minOf(capacity, eligible.size) downTo 1) {
            val manRequired = if (firstPlayer == "M") (size + 1) / 2 else size / 2
            val womanRequired = size - manRequired
            val selected = mutableListOf<String>()

            for (index in eligible.indices) {
                if (selected.size == size) break
                val candidate = eligible[index]
                val trial = selected + candidate
                val remaining = eligible.drop(index + 1)
                val slotsLeft = size - trial.size
                val manCount = trial.count { it in eligibleForMan }
                val womanCount = trial.count { it in eligibleForWoman }
                val manDeficit = (manRequired - manCount).coerceAtLeast(0)
                val womanDeficit = (womanRequired - womanCount).coerceAtLeast(0)

                val sharedAvailable = remaining.count {
                    it in eligibleForMan && it in eligibleForWoman
                }
                val manOnlyAvailable = remaining.count {
                    it in eligibleForMan && it !in eligibleForWoman
                }
                val womanOnlyAvailable = remaining.count {
                    it in eligibleForWoman && it !in eligibleForMan
                }
                val minimumAdditional = manDeficit + womanDeficit -
                    minOf(sharedAvailable, manDeficit, womanDeficit)

                val canComplete =
                    sharedAvailable + manOnlyAvailable >= manDeficit &&
                    sharedAvailable + womanOnlyAvailable >= womanDeficit &&
                    minimumAdditional <= slotsLeft &&
                    remaining.size >= slotsLeft

                if (canComplete) selected.add(candidate)
            }

            if (selected.size == size &&
                selected.count { it in eligibleForMan } >= manRequired &&
                selected.count { it in eligibleForWoman } >= womanRequired
            ) return selected
        }
        return null
    }

    private fun toJson(session: Session): JSONObject {
        val remaining = JSONObject()
        session.remaining.forEach { (stage, ids) -> remaining.put(stage, JSONArray(ids)) }
        val stats = JSONObject()
        session.stats.forEach { (stage, values) -> stats.put(stage, JSONObject(values as Map<*, *>)) }
        return JSONObject()
            .put("active", true)
            .put("stages", JSONArray(session.stages))
            .put("stageIndex", session.stageIndex)
            .put("remaining", remaining)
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

    private fun fromJson(json: JSONObject): Session {
        val stagesArray = json.getJSONArray("stages")
        val stages = MutableList(stagesArray.length()) { stagesArray.getString(it) }
        val remainingJson = json.getJSONObject("remaining")
        val remaining = mutableMapOf<String, MutableList<String>>()
        stages.forEach { stage ->
            val array = remainingJson.optJSONArray(stage) ?: JSONArray()
            remaining[stage] = MutableList(array.length()) { array.getString(it) }
        }
        val fieldArray = json.getJSONArray("field")
        val resolvedArray = json.getJSONArray("resolved")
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
            boardCounts
        )
    }
}
