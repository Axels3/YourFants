package com.example.yourfants

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import org.json.JSONArray
import org.json.JSONObject

class FamilyGameActivity : AppCompatActivity() {
    private lateinit var recyclerView: RecyclerView
    private lateinit var adapter: GameCardAdapter
    private lateinit var cards: MutableList<GameCard>
    private var allDeck = mutableListOf<TaskCardData>()
    private var availablePool = mutableListOf<TaskCardData>()
    private val usedIds = linkedSetOf<String>()
    private val boardCompletedIds = linkedSetOf<String>()
    private val players = arrayListOf<String>()
    private val playerScores = arrayListOf<Int>()
    private val playerMainGuessed = arrayListOf<Int>()
    private val playerAlternativeGuessed = arrayListOf<Int>()
    private val playerSkipped = arrayListOf<Int>()

    private var gameId = "crocodile"
    private var boardSize = 15
    private var boardColumns = 5
    private var gameCardCount = 25
    private var currentPage = 1
    private var currentPlayerIndex = 0
    private var openingCard = false
    private var pendingCardId: String? = null
    private var pendingVariants = mutableListOf<TaskCardData>()
    private var pendingIndex = 0
    private var equivokiMethods = listOf("drawing", "questions", "opposites")
    private var isFinished = false

    private lateinit var tvActivePlayer: TextView
    private lateinit var tvOpenedCards: TextView
    private lateinit var tvPageIndicator: TextView

    private val taskLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        openingCard = false
        if (result.resultCode != RESULT_OK || isFinished) {
            saveGameState()
            return@registerForActivityResult
        }
        val data = result.data ?: return@registerForActivityResult
        val outcome = data.getStringExtra(FamilyTaskActivity.EXTRA_OUTCOME) ?: return@registerForActivityResult
        val selectedId = data.getStringExtra(FamilyTaskActivity.EXTRA_SELECTED_TASK_ID).orEmpty()
        val mainId = pendingCardId ?: return@registerForActivityResult
        val mainTask = allDeck.firstOrNull { it.id == mainId } ?: return@registerForActivityResult

        when (outcome) {
            FamilyTaskActivity.OUTCOME_GUESSED -> {
                if (selectedId.isBlank()) return@registerForActivityResult

                if (gameId == "fants") {
                    if (usedIds.contains(mainId)) return@registerForActivityResult
                    usedIds.add(mainId)
                    availablePool.removeAll { it.id == mainId }
                    if (currentPlayerIndex in playerScores.indices) {
                        if (selectedId == mainId) {
                            playerScores[currentPlayerIndex] += 5
                            playerMainGuessed[currentPlayerIndex]++
                        } else {
                            playerScores[currentPlayerIndex] += 3
                            playerAlternativeGuessed[currentPlayerIndex]++
                        }
                    }
                    boardCompletedIds.add(mainId)
                    cards.firstOrNull { it.task.id == mainId }?.isOpened = true
                } else {
                    if (usedIds.contains(selectedId)) return@registerForActivityResult
                    usedIds.add(selectedId)
                    availablePool.removeAll { it.id == selectedId }
                    if (currentPlayerIndex in playerScores.indices) {
                        if (selectedId == mainId) {
                            playerScores[currentPlayerIndex] += 5
                            playerMainGuessed[currentPlayerIndex]++
                        } else {
                            playerScores[currentPlayerIndex] += 3
                            playerAlternativeGuessed[currentPlayerIndex]++
                        }
                    }
                    boardCompletedIds.add(mainId)
                    cards.firstOrNull { it.task.id == mainId }?.isOpened = true
                    if (selectedId != mainId) {
                        boardCompletedIds.add(selectedId)
                        cards.firstOrNull { it.task.id == selectedId }?.isOpened = true
                        if (availablePool.none { it.id == mainId }) availablePool.add(mainTask)
                    }
                }
            }
            FamilyTaskActivity.OUTCOME_SKIP -> {
                if (currentPlayerIndex in playerSkipped.indices) playerSkipped[currentPlayerIndex]++
                // Выбывает исходная карточка, открытая в начале хода.
                // Выбранная свайпом альтернатива не подменяет её при пропуске.
                usedIds.add(mainId)
                availablePool.removeAll { it.id == mainId }
                boardCompletedIds.add(mainId)
                cards.firstOrNull { it.task.id == mainId }?.isOpened = true
                replaceBoardCard(mainId)
            }
            else -> return@registerForActivityResult
        }

        clearPendingState()
        currentPlayerIndex = (currentPlayerIndex + 1) % players.size

        if (usedIds.size >= gameCardCount) {
            finishGame()
            return@registerForActivityResult
        }

        if (cards.none { !it.isOpened }) {
            loadNextPage()
        } else {
            updateBoardInfo()
        }
        adapter.notifyDataSetChanged()
        saveGameState()
        if (cards.isEmpty() && availablePool.isEmpty()) finishGame()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_game)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }

        gameId = intent.getStringExtra("game_id") ?: "crocodile"
        boardSize = intent.getIntExtra("board_cards", 15).coerceAtLeast(1)
        boardColumns = intent.getIntExtra("board_columns", 5).coerceAtLeast(1)
        gameCardCount = intent.getIntExtra("game_card_count", 25).coerceAtLeast(1)

        tvActivePlayer = findViewById(R.id.tvActivePlayer)
        tvOpenedCards = findViewById(R.id.tvOpenedCards)
        tvPageIndicator = findViewById(R.id.tvPageIndicator)
        findViewById<TextView>(R.id.tvAppTitle).text = gameTitle()
        findViewById<TextView>(R.id.tvChooseCard).text = "Выбери карточку"
        findViewById<TextView>(R.id.tvBoardLabel).text = "Игровое поле"
        findViewById<View>(R.id.btnBack).setOnClickListener { finish() }
        findViewById<View>(R.id.btnFinishGame).setOnClickListener { showFinishConfirmation() }

        val resume = intent.getBooleanExtra("resume_game", false) ||
            savedInstanceState?.getBoolean("family_state_saved", false) == true
        if (resume) {
            val saved = FamilyGameSessionStore.load(this, gameId)
            if (saved == null) {
                Toast.makeText(this, "Сохранённая партия не найдена", Toast.LENGTH_LONG).show()
                finish()
                return
            }
            runCatching { restoreGameState(saved) }.onFailure {
                FamilyGameSessionStore.clear(this, gameId)
                Toast.makeText(this, "Сохранённая партия повреждена", Toast.LENGTH_LONG).show()
                finish()
                return
            }
        } else {
            FamilyGameSessionStore.clear(this, gameId)
            initializeNewGame()
        }

        if (!::cards.isInitialized || cards.isEmpty()) {
            Toast.makeText(this, "Нет карточек для выбранных наборов", Toast.LENGTH_LONG).show()
            finish()
            return
        }
        setupBoard()
        updateBoardInfo()
        saveGameState()
        // При явном продолжении из меню повторно открываем незавершённое задание.
        // При восстановлении Android сам вернёт верхнюю Activity из стека.
        if (intent.getBooleanExtra("resume_game", false) &&
            savedInstanceState == null &&
            pendingCardId != null &&
            pendingVariants.isNotEmpty()
        ) {
            recyclerView.post { launchPendingTask() }
        }
    }

    private fun gameTitle(): String = when (gameId) {
        "crocodile" -> "КРОКОДИЛ"
        "elias" -> "ЭЛИАС"
        "equivoki" -> "ЭКИВОКИ"
        "fants" -> "ФАНТЫ"
        else -> gameId.uppercase()
    }

    private fun initializeNewGame() {
        players.clear()
        players.addAll(intent.getStringArrayListExtra("players") ?: arrayListOf("Игрок 1"))
        if (players.isEmpty()) players.add("Игрок 1")
        for (i in players.indices) if (players[i].isBlank()) players[i] = "Игрок ${i + 1}"

        val selectedSets = intent.getStringArrayListExtra("selected_sets") ?: arrayListOf()
        equivokiMethods = if (gameId == "equivoki") {
            (intent.getStringArrayListExtra("equivoki_methods") ?: arrayListOf())
                .filter { it in setOf("drawing", "questions", "opposites") }
                .ifEmpty { listOf("drawing", "questions", "opposites") }
        } else {
            listOf("drawing", "questions", "opposites")
        }
        allDeck = FamilyCardPackLoader.loadSelectedCards(this, selectedSets).toMutableList()
        if (allDeck.isEmpty()) {
            Toast.makeText(this, "Выбери набор с карточками в настройках", Toast.LENGTH_LONG).show()
            finish()
            return
        }
        boardSize = boardSize.coerceAtMost(allDeck.size)
        gameCardCount = gameCardCount.coerceIn(boardSize.coerceAtLeast(1), allDeck.size)
        val shuffled = allDeck.shuffled()
        cards = shuffled.take(boardSize).mapIndexed { index, task -> makeGameCard(task, index) }.toMutableList()
        val onBoard = cards.map { it.task.id }.toSet()
        availablePool = shuffled.filterNot { it.id in onBoard }.toMutableList()
        usedIds.clear()
        boardCompletedIds.clear()
        playerScores.clear()
        playerMainGuessed.clear()
        playerAlternativeGuessed.clear()
        playerSkipped.clear()
        repeat(players.size) {
            playerScores.add(0)
            playerMainGuessed.add(0)
            playerAlternativeGuessed.add(0)
            playerSkipped.add(0)
        }
        currentPlayerIndex = 0
        pendingCardId = null
        pendingVariants.clear()
        pendingIndex = 0
    }

    private fun makeGameCard(task: TaskCardData, index: Int): GameCard {
        val colors = listOf("#7652B5", "#963F68", "#267B65", "#247F91", "#A65B43")
        val symbols = listOf("✦", "♥", "♠", "♦", "✧")
        return GameCard(task = task, color = Color.parseColor(colors[index % colors.size]), symbol = symbols[index % symbols.size])
    }

    private fun setupBoard() {
        recyclerView = findViewById(R.id.rvGameBoard)
        adapter = GameCardAdapter(cards) { position ->
            if (!openingCard && position in cards.indices && !cards[position].isOpened) {
                openCardWithAnimation(position)
            }
        }
        recyclerView.layoutManager = GridLayoutManager(this, boardColumns)
        recyclerView.adapter = adapter
        recyclerView.post {
            val density = resources.displayMetrics.density
            val cellWidth = recyclerView.width / boardColumns
            val cardWidth = cellWidth - (8 * density).toInt()
            adapter.setCardHeight((cardWidth * 1.25f).toInt())
        }
    }

    private fun openCardWithAnimation(position: Int) {
        if (openingCard || position !in cards.indices || cards[position].isOpened) return
        openingCard = true

        val holder = recyclerView.findViewHolderForAdapterPosition(position)
        if (holder == null) {
            openCard(position)
            return
        }

        val cardView = holder.itemView
        cardView.cameraDistance = 12000 * resources.displayMetrics.density
        cardView.animate()
            .rotationY(90f)
            .setDuration(120)
            .withEndAction {
                cardView.rotationY = -90f
                cardView.animate()
                    .rotationY(0f)
                    .setDuration(120)
                    .withEndAction { openCard(position) }
                    .start()
            }
            .start()
    }

    private fun openCard(position: Int) {
        val task = cards.getOrNull(position)?.task ?: run {
            openingCard = false
            return
        }
        if (task.id in usedIds) return
        if (pendingCardId == task.id && pendingVariants.isNotEmpty()) {
            launchPendingTask()
            return
        }
        val previousPendingKey = "${gameId}_${pendingCardId.orEmpty()}"
        getSharedPreferences("FamilyTaskState", MODE_PRIVATE).edit().remove(previousPendingKey).apply()
        getSharedPreferences("FamilyTaskState", MODE_PRIVATE).edit()
            .remove("${gameId}_${task.id}").apply()

        pendingCardId = task.id
        pendingVariants = if (gameId == "fants") {
            listOf(task) + task.alternatives.take(2).mapIndexed { index, alternative ->
                task.copy(
                    id = "${task.id}::alternative_${index + 1}",
                    text = alternative,
                    alternatives = emptyList()
                )
            }
        } else {
            val sourcePackId = task.id.substringBefore("::")
            val alternatives = allDeck
                .filter { it.id != task.id && it.id !in usedIds && it.id.substringBefore("::") == sourcePackId }
                .shuffled()
                .take(if (gameId == "equivoki") 3 else 2)
            (listOf(task) + alternatives).map { candidate ->
                if (gameId == "equivoki") assignEquivokiMethod(candidate) else candidate
            }
        }.toMutableList()
        pendingIndex = 0
        saveGameState()
        launchPendingTask()
    }

    private fun assignEquivokiMethod(task: TaskCardData): TaskCardData {
        val method = equivokiMethods.random()
        val isPhrase = task.text.trim().split(Regex("\\s+")).count { it.isNotBlank() } > 1
        val instruction = when (method) {
            "drawing" -> "РИСОВАНИЕ\nНарисуй и дай угадать!\nИзобрази загаданное рисунком. Нельзя писать буквы и цифры или давать словесные подсказки.\nМожно использовать жесты, показывать количество слов и слогов, отвечать на вопросы «Да» и «Нет».\nПеред началом объяви остальным способ объяснения!"
            "questions" -> "ВОПРОСЫ\nОтвечай на вопросы!\nОстальные задают тебе вопросы, чтобы отгадать загаданное.\nОтвечать можно только тремя способами: «Да», «Нет», «Не знаю».\nКоличество вопросов не ограничено. Другие подсказки давать нельзя.\nПеред началом объяви остальным способ объяснения!"
            else -> if (isPhrase) {
                "ПЕРЕВЁРТЫШ\nОбъясни через противоположность!\nДля фразы — разбери её на отдельные слова и для каждого найди противоположность или контрастную ассоциацию.\nНе используй общие категории вместо конкретных образов!\nПеред началом объяви остальным способ объяснения!"
            } else {
                "ПЕРЕВЁРТЫШ\nОбъясни через противоположность!\nДля одного слова — назови его противоположность или подбери контрастную ассоциацию.\nНе используй общие категории вместо конкретных образов!\nПеред началом объяви остальным способ объяснения!"
            }
        }
        return task.copy(instruction = instruction)
    }

    private fun launchPendingTask() {
        openingCard = true
        val mainId = pendingCardId ?: run {
            openingCard = false
            return
        }
        if (pendingVariants.isEmpty()) return
        taskLauncher.launch(Intent(this, FamilyTaskActivity::class.java).apply {
            putExtra("game_id", gameId)
            putExtra("card_id", mainId)
            putExtra("player_name", players.getOrElse(currentPlayerIndex) { "Игрок" })
            putStringArrayListExtra("task_ids", ArrayList(pendingVariants.map { it.id }))
            putStringArrayListExtra("task_texts", ArrayList(pendingVariants.map { it.text }))
            putStringArrayListExtra("task_instructions", ArrayList(pendingVariants.map { it.instruction }))
            putExtra("initial_index", pendingIndex)
            putStringArrayListExtra("task_forbidden", ArrayList(pendingVariants.map { it.forbidden.joinToString("\n") }))
            putStringArrayListExtra("task_required", ArrayList(pendingVariants.map { it.required.joinToString("\n") }))
        })
    }

    private fun clearPendingState() {
        val key = "${gameId}_${pendingCardId.orEmpty()}"
        getSharedPreferences("FamilyTaskState", MODE_PRIVATE).edit().remove(key).apply()
        pendingCardId = null
        pendingVariants.clear()
        pendingIndex = 0
    }

    private fun replaceBoardCard(cardId: String) {
        val position = cards.indexOfFirst { it.task.id == cardId }
        if (position < 0) return
        cards.removeAt(position)

        val onBoard = cards.map { it.task.id }.toSet()
        val replacement = availablePool
            .filter { it.id !in usedIds && it.id !in boardCompletedIds && it.id !in onBoard }
            .randomOrNull()

        if (replacement != null) {
            availablePool.removeAll { it.id == replacement.id }
            cards.add(position.coerceAtMost(cards.size), makeGameCard(replacement, position))
        }
    }

    private fun loadNextPage() {
        val nextPage = availablePool
            .filter { it.id !in usedIds && it.id !in boardCompletedIds }
            .shuffled()
            .take(boardSize)
        if (nextPage.isEmpty()) {
            cards.clear()
            adapter.notifyDataSetChanged()
            finishGame()
            return
        }

        cards.clear()
        nextPage.forEach { task ->
            availablePool.removeAll { it.id == task.id }
            cards.add(makeGameCard(task, cards.size))
        }
        currentPage++
        adapter.notifyDataSetChanged()
        updateBoardInfo()
    }

    private fun updateBoardInfo() {
        tvActivePlayer.text = players.getOrElse(currentPlayerIndex) { "Игрок" }
        tvOpenedCards.text = "${usedIds.size} из ${gameCardCount} использовано"
        tvPageIndicator.text = "Страница ${currentPage} · доступно заданий: ${(allDeck.size - usedIds.size).coerceAtLeast(0)}"
    }

    private fun taskToJson(task: TaskCardData) = JSONObject().apply {
        put("id", task.id); put("packName", task.packName); put("packDescription", task.packDescription)
        put("text", task.text); put("instruction", task.instruction); put("description", task.description)
        put("forbidden", JSONArray(task.forbidden)); put("required", JSONArray(task.required)); put("note", task.note)
        put("alternatives", JSONArray(task.alternatives))
    }

    private fun taskFromJson(json: JSONObject): TaskCardData {
        fun readList(key: String): List<String> {
            val array = json.optJSONArray(key) ?: JSONArray()
            return List(array.length()) { array.optString(it) }
        }
        return TaskCardData(
            id = json.getString("id"), packName = json.optString("packName"),
            packDescription = json.optString("packDescription"), text = json.optString("text"),
            instruction = json.optString("instruction"), description = json.optString("description"), forbidden = readList("forbidden"),
            required = readList("required"), note = json.optString("note"),
            alternatives = readList("alternatives")
        )
    }

    private fun taskListToJson(tasks: List<TaskCardData>) = JSONArray().apply { tasks.forEach { put(taskToJson(it)) } }
    private fun taskListFromJson(array: JSONArray?): MutableList<TaskCardData> {
        if (array == null) return mutableListOf()
        return MutableList(array.length()) { taskFromJson(array.getJSONObject(it)) }
    }

    private fun saveGameState() {
        if (!::cards.isInitialized || isFinished) return
        val state = JSONObject().apply {
            put("gameId", gameId); put("allDeck", taskListToJson(allDeck))
            put("board", taskListToJson(cards.map { it.task }))
            put("openedIds", JSONArray(cards.filter { it.isOpened }.map { it.task.id }))
            put("availablePool", taskListToJson(availablePool)); put("usedIds", JSONArray(usedIds.toList()))
            put("boardCompletedIds", JSONArray(boardCompletedIds.toList()))
            put("players", JSONArray(players)); put("currentPlayerIndex", currentPlayerIndex)
            put("playerScores", JSONArray(playerScores))
            put("playerMainGuessed", JSONArray(playerMainGuessed))
            put("playerAlternativeGuessed", JSONArray(playerAlternativeGuessed))
            put("playerSkipped", JSONArray(playerSkipped))
            put("boardSize", boardSize); put("boardColumns", boardColumns); put("gameCardCount", gameCardCount)
            put("currentPage", currentPage)
            put("pendingCardId", pendingCardId ?: JSONObject.NULL)
            put("pendingVariants", taskListToJson(pendingVariants)); put("pendingIndex", pendingIndex)
            put("equivokiMethods", JSONArray(equivokiMethods))
        }
        FamilyGameSessionStore.save(this, gameId, state)
    }

    private fun restoreGameState(state: JSONObject) {
        require(state.optString("gameId") == gameId)
        allDeck = taskListFromJson(state.optJSONArray("allDeck"))
        cards = taskListFromJson(state.optJSONArray("board")).mapIndexed { index, task -> makeGameCard(task, index) }.toMutableList()
        val openedIds = state.optJSONArray("openedIds") ?: JSONArray()
        val openedSet = (0 until openedIds.length()).map { openedIds.optString(it) }.toSet()
        cards.forEach { card -> card.isOpened = card.task.id in openedSet }
        boardCompletedIds.clear()
        val completed = state.optJSONArray("boardCompletedIds")
        if (completed != null) {
            for (i in 0 until completed.length()) boardCompletedIds.add(completed.optString(i))
        } else {
            boardCompletedIds.addAll(openedSet)
        }
        availablePool = taskListFromJson(state.optJSONArray("availablePool"))
        usedIds.clear()
        val used = state.optJSONArray("usedIds") ?: JSONArray()
        for (i in 0 until used.length()) usedIds.add(used.optString(i))
        players.clear()
        val savedPlayers = state.optJSONArray("players") ?: JSONArray()
        for (i in 0 until savedPlayers.length()) players.add(savedPlayers.optString(i))
        if (players.isEmpty()) players.add("Игрок 1")
        fun restorePlayerValues(key: String, target: MutableList<Int>) {
            target.clear()
            val values = state.optJSONArray(key)
            repeat(players.size) { index -> target.add(values?.optInt(index, 0) ?: 0) }
        }
        restorePlayerValues("playerScores", playerScores)
        restorePlayerValues("playerMainGuessed", playerMainGuessed)
        restorePlayerValues("playerAlternativeGuessed", playerAlternativeGuessed)
        restorePlayerValues("playerSkipped", playerSkipped)
        currentPlayerIndex = state.optInt("currentPlayerIndex", 0).coerceIn(0, players.lastIndex)
        boardSize = state.optInt("boardSize", boardSize)
        boardColumns = state.optInt("boardColumns", boardColumns)
        gameCardCount = state.optInt("gameCardCount", gameCardCount)
        currentPage = state.optInt("currentPage", 1).coerceAtLeast(1)
        pendingCardId = if (state.isNull("pendingCardId")) null else state.optString("pendingCardId")
        pendingVariants = taskListFromJson(state.optJSONArray("pendingVariants"))
        val savedMethods = state.optJSONArray("equivokiMethods")
        equivokiMethods = if (savedMethods != null) {
            List(savedMethods.length()) { savedMethods.optString(it) }
                .filter { it in setOf("drawing", "questions", "opposites") }
                .ifEmpty { listOf("drawing", "questions", "opposites") }
        } else {
            listOf("drawing", "questions", "opposites")
        }
        pendingIndex = state.optInt("pendingIndex", 0).coerceAtLeast(0)
        require(allDeck.isNotEmpty() && cards.isNotEmpty())
    }

    private fun showFinishConfirmation() {
        AlertDialog.Builder(this).setTitle("Завершить игру?")
            .setMessage("Текущая партия будет завершена.")
            .setNegativeButton("Продолжить", null)
            .setPositiveButton("Завершить") { _, _ -> finishGame() }.show()
    }

    private fun finishGame() {
        if (isFinished) return
        isFinished = true
        FamilyGameSessionStore.clear(this, gameId)
        startActivity(Intent(this, FamilyGameResultsActivity::class.java).apply {
            putExtra("game_id", gameId)
            putExtra("used_count", usedIds.size)
            putExtra("game_card_count", gameCardCount)
            putStringArrayListExtra("result_player_names", ArrayList(players))
            putIntegerArrayListExtra("result_player_scores", ArrayList(playerScores))
            putIntegerArrayListExtra("result_player_main", ArrayList(playerMainGuessed))
            putIntegerArrayListExtra("result_player_alternative", ArrayList(playerAlternativeGuessed))
            putIntegerArrayListExtra("result_player_skipped", ArrayList(playerSkipped))
        })
        finish()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        saveGameState()
        outState.putBoolean("family_state_saved", true)
        super.onSaveInstanceState(outState)
    }

    override fun onPause() {
        saveGameState()
        super.onPause()
    }
}