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
        var fieldNumber: Int
    ) {
        val currentStage: String get() = stages.getOrElse(stageIndex) { stages.lastOrNull().orEmpty() }
    }

    fun start(
        context: Context,
        stages: List<String>,
        cardsByStage: Map<String, List<ProvocationCardPackLoader.Card>>,
        boardSize: Int
    ): Session {
        require(stages.isNotEmpty())
        require(boardSize == 3 || boardSize == 4)
        val pools = mutableMapOf<String, MutableList<String>>()
        stages.forEach { stage ->
            pools[stage] = cardsByStage[stage].orEmpty().map { it.id }.shuffled().toMutableList()
        }
        val session = Session(
            stages.toMutableList(), 0, pools, mutableListOf(), mutableSetOf(),
            "M", null, mutableSetOf(),
            stages.associateWith { mutableMapOf("M_completed" to 0, "M_refused" to 0, "F_completed" to 0, "F_refused" to 0) }.toMutableMap(),
            boardSize, 0
        )
        check(createNextField(session))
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
        eligibleIds: Set<String> = emptySet(),
        cardsById: Map<String, ProvocationCardPackLoader.Card> = emptyMap()
    ): Boolean {
        if (cardId !in session.field || cardId in session.resolved) return false
        session.field.remove(cardId)
        session.resolved.add(cardId)
        val stageStats = session.stats.getOrPut(cardStage) { mutableMapOf() }
        val key = session.currentPlayer + if (completed) "_completed" else "_refused"
        stageStats[key] = (stageStats[key] ?: 0) + 1
        session.field.shuffle()
        session.currentPlayer = if (session.currentPlayer == "M") "F" else "M"
        session.openCardId = null
        if (cardsById.isNotEmpty()) reconcileField(session, eligibleIds, cardsById)
        if (session.field.isEmpty()) {
            if (!createNextField(session)) {
                finish(context, session)
                return false
            }
            if (cardsById.isNotEmpty()) reconcileField(session, eligibleIds, cardsById)
        }
        save(context, session)
        return true
    }

    /** Reconcile the live party with updated pair permissions. */
    fun applyEligibility(
        context: Context,
        session: Session,
        eligibleIds: Set<String>,
        openCardEligible: Boolean = true,
        cardsById: Map<String, ProvocationCardPackLoader.Card> = emptyMap()
    ): Boolean {
        // Keep invalid cards in their stage pool so a later permission change can
        // make them available again. Refill only from the current stage, preserving
        // the approved stage-transition rules.
        if (session.openCardId != null &&
            (!openCardEligible || session.openCardId !in session.field)
        ) {
            session.openCardId = null
        }
        if (cardsById.isNotEmpty()) reconcileField(session, eligibleIds, cardsById)
        save(context, session)
        return true
    }

    private fun reconcileField(
        session: Session,
        eligibleIds: Set<String>,
        cardsById: Map<String, ProvocationCardPackLoader.Card>
    ) {
        val currentStage = session.currentStage
        val toReturn = session.field.filter { id ->
            id !in eligibleIds && cardsById[id]?.stage == currentStage
        }
        toReturn.forEach { id ->
            session.field.remove(id)
            session.remaining.getOrPut(currentStage) { mutableListOf() }.add(id)
        }

        val capacity = session.boardSize * session.boardSize
        val pool = session.remaining.getOrPut(currentStage) { mutableListOf() }
        val candidates = pool.filter { it in eligibleIds && it !in session.field }.shuffled()
        for (id in candidates) {
            if (session.field.size >= capacity) break
            pool.remove(id)
            session.field.add(id)
        }
        // Keep a visible field even when the active participant currently has
        // no eligible card; these fallback cards remain disabled until settings
        // change, rather than causing the party to end or silently changing turn.
        if (session.field.size < capacity) {
            val fallback = pool.filter { it !in session.field }.shuffled()
            for (id in fallback) {
                if (session.field.size >= capacity) break
                pool.remove(id)
                session.field.add(id)
            }
        }
        session.field.shuffle()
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

    private fun createNextField(session: Session): Boolean {
        val capacity = session.boardSize * session.boardSize
        while (session.stageIndex < session.stages.size) {
            val stage = session.stages[session.stageIndex]
            val pool = session.remaining.getOrPut(stage) { mutableListOf() }
            if (pool.size >= capacity) {
                session.field.addAll(pool.shuffled().take(capacity))
                session.field.forEach { pool.remove(it) }
                session.fieldNumber++
                return true
            }
            if (session.stageIndex == session.stages.lastIndex) {
                if (pool.isEmpty()) return false
                session.field.addAll(pool.shuffled())
                pool.clear()
                session.fieldNumber++
                return true
            }

            // Carry the previous stage's short remainder into only the first field of the next stage.
            val oldRemainder = pool.toMutableList()
            pool.clear()
            session.stageIndex++
            val nextStage = session.stages[session.stageIndex]
            val nextPool = session.remaining.getOrPut(nextStage) { mutableListOf() }
            val field = mutableListOf<String>()
            while (field.size < capacity && (oldRemainder.isNotEmpty() || nextPool.isNotEmpty())) {
                val takeOld = when {
                    oldRemainder.isEmpty() -> false
                    nextPool.isEmpty() -> true
                    else -> Random.nextInt(100) < 80
                }
                val source = if (takeOld) oldRemainder else nextPool
                val picked = source.removeAt(Random.nextInt(source.size))
                field += picked
            }
            // Any old-stage cards not selected for this transition field are discarded.
            session.field.addAll(field)
            if (session.field.isNotEmpty()) {
                session.fieldNumber++
                return true
            }
        }
        return false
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
        return Session(
            stages, json.getInt("stageIndex"), remaining,
            MutableList(fieldArray.length()) { fieldArray.getString(it) },
            MutableList(resolvedArray.length()) { resolvedArray.getString(it) }.toMutableSet(),
            json.optString("currentPlayer", "M"),
            json.optString("openCardId").takeIf { it.isNotBlank() && it != "null" },
            MutableList(marksArray.length()) { marksArray.getString(it) }.toMutableSet(),
            stats, json.optInt("boardSize", 4), json.optInt("fieldNumber", 1)
        )
    }
}
