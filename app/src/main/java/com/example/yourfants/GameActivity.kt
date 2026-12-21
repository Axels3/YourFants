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

private data class PlayerGameStats(
    var opened: Int = 0,
    var actions: Int = 0,
    var truths: Int = 0,
    var refusals: Int = 0
)

class GameActivity : AppCompatActivity() {

    private lateinit var gameCardAdapter: GameCardAdapter
    private lateinit var cards: MutableList<GameCard>
    private lateinit var availableCards: MutableList<GameCard>
    private lateinit var tvOpenedCards: TextView
    private lateinit var tvPageIndicator: TextView
    private lateinit var tvActivePlayer: TextView
    private val penaltySwipeStates = mutableMapOf<String, Boolean>()

    private var playerNames = arrayListOf<String>()
    private var playerGenders = arrayListOf<String>()

    private var playerScores = mutableListOf<Int>()
    private var playerStats = mutableListOf<PlayerGameStats>()

    private var currentPlayerIndex = 0
    private var openingCard = false

    private var allowPairMM = false
    private var allowPairMF = true
    private var allowPairFF = false

    private var gameMode = "both"
    private var penaltiesEnabled = true
    private var penaltyOptions = arrayListOf<String>()

    private var boardSize = 15
    private var totalGameCardCount = 30
    private var currentPage = 1
    private var totalOpenedCount = 0
    private var gameFinished = false
    private var savedBoardColumns = 5
    private var pendingCardPosition = -1

    private val openedCardLauncher =
        registerForActivityResult(
            ActivityResultContracts.StartActivityForResult()
        ) { result ->

            openingCard = false

            if (result.resultCode != RESULT_OK || gameFinished) {
                pendingCardPosition = -1
                saveGameState()
                return@registerForActivityResult
            }

            val data = result.data ?: run {
                pendingCardPosition = -1
                saveGameState()
                return@registerForActivityResult
            }

            val position = data.getIntExtra("card_position", -1)
            if (position !in cards.indices) {
                pendingCardPosition = -1
                saveGameState()
                return@registerForActivityResult
            }
            pendingCardPosition = -1

            val card = cards[position]
            val cardId = card.task.id

            val outcome = data.getStringExtra(
                OpenedCardActivity.RESULT_OUTCOME
            ) ?: run {
                saveGameState()
                return@registerForActivityResult
            }

            penaltySwipeStates[cardId] = data.getBooleanExtra(
                OpenedCardActivity.RESULT_PENALTY_SWIPE_USED,
                false
            )

            val stats = playerStats[currentPlayerIndex]

            when (outcome) {

                OpenedCardActivity.OUTCOME_ACTION -> {
                    card.isOpened = true

                    stats.opened++
                    stats.actions++
                    totalOpenedCount++

                    playerScores[currentPlayerIndex] += 5
                }

                OpenedCardActivity.OUTCOME_ANSWER -> {
                    card.isOpened = true

                    stats.opened++
                    stats.truths++
                    totalOpenedCount++

                    playerScores[currentPlayerIndex] += 3
                }

                OpenedCardActivity.OUTCOME_PASS -> {
                    stats.opened++
                    stats.refusals++
                    totalOpenedCount++

                    returnRefusedCard(position)
                }

                else -> return@registerForActivityResult
            }

            // Переходим к следующему игроку.
            val roundFinished = moveToNextPlayer()

            gameCardAdapter.notifyDataSetChanged()

            // Проверяем остаток карточек только после полного круга.
            if (roundFinished &&
                remainingUniqueCardCount() < playerNames.size
            ) {
                finishGame()
                return@registerForActivityResult
            }

            // Если поле закончилось, загружаем следующую страницу.
            if (cards.none { !it.isOpened }) {
                loadNextPage()
            } else {
                updateBoardInfo()
            }
            saveGameState()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge()
        setContentView(R.layout.activity_game)

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())

            v.setPadding(
                systemBars.left,
                systemBars.top,
                systemBars.right,
                systemBars.bottom
            )

            insets
        }

        findViewById<TextView>(R.id.btnBack).setOnClickListener {
            finish()
        }

        findViewById<View>(R.id.btnFinishGame).setOnClickListener {
            showFinishConfirmation()
        }

        setupGameBoard(savedInstanceState)
    }

    private fun taskToJson(task: TaskCardData): JSONObject {
        return JSONObject().apply {
            put("id", task.id)
            put("packName", task.packName)
            put("packDescription", task.packDescription)
            put("text", task.text)
            put("description", task.description)
            put("forbidden", JSONArray(task.forbidden))
            put("required", JSONArray(task.required))
            put("note", task.note)
        }
    }

    private fun taskFromJson(json: JSONObject): TaskCardData {
        fun readList(key: String): List<String> {
            val array = json.optJSONArray(key) ?: JSONArray()
            return List(array.length()) { index ->
                array.optString(index)
            }
        }

        return TaskCardData(
            id = json.getString("id"),
            packName = json.optString("packName"),
            packDescription = json.optString("packDescription"),
            text = json.optString("text"),
            description = json.optString("description"),
            forbidden = readList("forbidden"),
            required = readList("required"),
            note = json.optString("note")
        )
    }

    private fun gameCardToJson(card: GameCard): JSONObject {
        return JSONObject().apply {
            put("task", taskToJson(card.task))
            put(
                "truth",
                card.truth?.let { taskToJson(it) } ?: JSONObject.NULL
            )
            put("color", card.color)
            put("symbol", card.symbol)
            put("isOpened", card.isOpened)
        }
    }

    private fun gameCardFromJson(json: JSONObject): GameCard {
        val truthJson = json.opt("truth")

        return GameCard(
            task = taskFromJson(json.getJSONObject("task")),
            truth = if (truthJson is JSONObject) {
                taskFromJson(truthJson)
            } else {
                null
            },
            color = json.getInt("color"),
            symbol = json.optString("symbol"),
            isOpened = json.optBoolean("isOpened", false)
        )
    }

    private fun cardsToJson(source: List<GameCard>): JSONArray {
        return JSONArray().apply {
            source.forEach { put(gameCardToJson(it)) }
        }
    }

    private fun cardsFromJson(source: JSONArray): MutableList<GameCard> {
        return MutableList(source.length()) { index ->
            gameCardFromJson(source.getJSONObject(index))
        }
    }

    private fun saveGameState() {
        if (!::cards.isInitialized || gameFinished) return

        try {
            val state = JSONObject().apply {
                put("version", 1)

                put("players", JSONArray(playerNames))
                put("genders", JSONArray(playerGenders))
                put("scores", JSONArray(playerScores))

                val statsArray = JSONArray()
                playerStats.forEach { stats ->
                    statsArray.put(
                        JSONObject().apply {
                            put("opened", stats.opened)
                            put("actions", stats.actions)
                            put("truths", stats.truths)
                            put("refusals", stats.refusals)
                        }
                    )
                }
                put("stats", statsArray)

                put("cards", cardsToJson(cards))
                put("availableCards", cardsToJson(availableCards))

                put("currentPlayerIndex", currentPlayerIndex)
                put("gameMode", gameMode)
                put("penaltiesEnabled", penaltiesEnabled)

                put("allowPairMM", allowPairMM)
                put("allowPairMF", allowPairMF)
                put("allowPairFF", allowPairFF)

                put("penaltyOptions", JSONArray(penaltyOptions))

                val swipeStates = JSONObject()
                penaltySwipeStates.forEach { (id, used) ->
                    swipeStates.put(id, used)
                }
                put("penaltySwipeStates", swipeStates)

                put("boardSize", boardSize)
                put("boardColumns", savedBoardColumns)
                put("totalGameCardCount", totalGameCardCount)
                put("currentPage", currentPage)
                put("totalOpenedCount", totalOpenedCount)

                put("pendingCardPosition", pendingCardPosition)
            }

            GameSessionStore.save(
                this,
                GameSessionStore.TYPE_TRUTH_OR_DARE,
                state
            )

        } catch (e: Exception) {
            android.util.Log.e(
                "GameActivity",
                "Не удалось сохранить игру",
                e
            )
        }
    }

    private fun restoreGameBoard(
        state: JSONObject,
        recyclerView: RecyclerView,
        reopenPendingCard: Boolean
    ) {
        playerNames = jsonToStringList(state.optJSONArray("players"))
        require(playerNames.isNotEmpty()) { "В сохранении нет игроков" }

        playerGenders = jsonToStringList(state.optJSONArray("genders"))
        while (playerGenders.size < playerNames.size) playerGenders.add("")

        playerScores = jsonToIntList(state.optJSONArray("scores"))
        while (playerScores.size < playerNames.size) playerScores.add(0)

        val statsArray = state.optJSONArray("stats") ?: JSONArray()
        playerStats = MutableList(playerNames.size) { index ->
            val item = statsArray.optJSONObject(index)

            PlayerGameStats(
                opened = item?.optInt("opened") ?: 0,
                actions = item?.optInt("actions") ?: 0,
                truths = item?.optInt("truths") ?: 0,
                refusals = item?.optInt("refusals") ?: 0
            )
        }

        cards = cardsFromJson(state.getJSONArray("cards"))
        availableCards = cardsFromJson(
            state.getJSONArray("availableCards")
        )
        require(cards.isNotEmpty()) { "В сохранении отсутствует игровое поле" }

        currentPlayerIndex = state.optInt("currentPlayerIndex", 0)
            .coerceIn(0, (playerNames.size - 1).coerceAtLeast(0))

        gameMode = state.optString("gameMode", "both")
        penaltiesEnabled = state.optBoolean("penaltiesEnabled", true)

        allowPairMM = state.optBoolean("allowPairMM", false)
        allowPairMF = state.optBoolean("allowPairMF", true)
        allowPairFF = state.optBoolean("allowPairFF", false)

        penaltyOptions = jsonToStringList(
            state.optJSONArray("penaltyOptions")
        )

        penaltySwipeStates.clear()
        val swipeStates = state.optJSONObject("penaltySwipeStates")
        if (swipeStates != null) {
            val keys = swipeStates.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                penaltySwipeStates[key] = swipeStates.optBoolean(key)
            }
        }

        boardSize = state.optInt("boardSize", 15)
        savedBoardColumns = state.optInt("boardColumns", 5)
        totalGameCardCount = state.optInt("totalGameCardCount", 30)
        currentPage = state.optInt("currentPage", 1)
        totalOpenedCount = state.optInt("totalOpenedCount", 0)

        pendingCardPosition = state.optInt("pendingCardPosition", -1)

        gameCardAdapter = GameCardAdapter(cards) { position ->
            if (
                !openingCard &&
                !gameFinished &&
                position in cards.indices &&
                !cards[position].isOpened
            ) {
                openCard(
                    position,
                    recyclerView
                )
            }
        }

        recyclerView.layoutManager = GridLayoutManager(
            this,
            savedBoardColumns.coerceAtLeast(1)
        )

        recyclerView.adapter = gameCardAdapter

        recyclerView.post {
            val columnCount = savedBoardColumns.coerceAtLeast(1)
            val density = resources.displayMetrics.density
            val horizontalMargins = (8 * density).toInt()
            val cellWidth = recyclerView.width / columnCount
            val cardWidth = cellWidth - horizontalMargins
            val cardHeight = (cardWidth * 1.25f).toInt()

            gameCardAdapter.setCardHeight(cardHeight)
        }

        require(currentPage >= 1) { "Некорректный номер страницы" }
        require(boardSize >= 1) { "Некорректный размер поля" }
        require(savedBoardColumns >= 1) { "Некорректное число колонок" }

        updateBoardInfo()

        // Если приложение завершилось во время выполнения задания,
        // возвращаем игрока к той же карточке после восстановления поля.
        if (reopenPendingCard && pendingCardPosition in cards.indices) {
            val position = pendingCardPosition
            recyclerView.post {
                if (!isFinishing && !isDestroyed && position in cards.indices) {
                    openingCard = true
                    launchOpenedCard(position)
                }
            }
        } else {
            pendingCardPosition = -1
        }
    }

    private fun jsonToStringList(array: JSONArray?): ArrayList<String> {
        val result = arrayListOf<String>()
        if (array != null) {
            for (i in 0 until array.length()) {
                result.add(array.optString(i))
            }
        }
        return result
    }

    private fun jsonToIntList(array: JSONArray?): MutableList<Int> {
        val result = mutableListOf<Int>()
        if (array != null) {
            for (i in 0 until array.length()) {
                result.add(array.optInt(i))
            }
        }
        return result
    }

    private fun setupGameBoard(savedInstanceState: Bundle? = null) {

        val recyclerView = findViewById<RecyclerView>(R.id.rvGameBoard)

        tvOpenedCards = findViewById(R.id.tvOpenedCards)
        tvPageIndicator = findViewById(R.id.tvPageIndicator)
        tvActivePlayer = findViewById(R.id.tvActivePlayer)

        val columns = intent.getIntExtra("board_columns", 5)
        savedBoardColumns = columns

        val shouldRestore =
            intent.getBooleanExtra("resume_game", false) ||
                    savedInstanceState != null

        val savedGame = if (shouldRestore) {
            GameSessionStore.load(
                this,
                GameSessionStore.TYPE_TRUTH_OR_DARE
            )?.state
        } else {
            null
        }

        if (savedGame != null) {
            try {
                restoreGameBoard(
                    savedGame,
                    recyclerView,
                    reopenPendingCard = savedInstanceState == null &&
                            intent.getBooleanExtra("resume_game", false)
                )
            } catch (e: Exception) {
                android.util.Log.e("GameActivity", "Не удалось восстановить игру", e)
                GameSessionStore.clear(this)
                Toast.makeText(
                    this,
                    "Сохранённая игра повреждена. Начни новую игру.",
                    Toast.LENGTH_LONG
                ).show()
                finish()
            }
            return
        }

        if (shouldRestore) {
            Toast.makeText(
                this,
                "Не удалось найти сохранённую игру этого режима.",
                Toast.LENGTH_LONG
            ).show()
            finish()
            return
        }

        boardSize = intent.getIntExtra("board_cards", 15)
            .coerceAtLeast(1)

        totalGameCardCount = intent.getIntExtra(
            "game_card_count",
            30
        ).coerceAtLeast(1)

        gameMode = intent.getStringExtra("game_mode") ?: "both"
        penaltiesEnabled = intent.getBooleanExtra("penalties_enabled", true)

        allowPairMM = intent.getBooleanExtra("allow_pair_mm", false)
        allowPairMF = intent.getBooleanExtra("allow_pair_mf", true)
        allowPairFF = intent.getBooleanExtra("allow_pair_ff", false)

        playerNames = intent.getStringArrayListExtra("players")
            ?: arrayListOf()

        if (playerNames.isEmpty()) {
            playerNames.add("Игрок 1")
        }

        playerNames = ArrayList(
            playerNames.mapIndexed { index, name ->
                name.trim().ifEmpty { "Игрок ${index + 1}" }
            }
        )

        playerGenders = intent.getStringArrayListExtra("genders")
            ?: arrayListOf()

        while (playerGenders.size < playerNames.size) {
            playerGenders.add("")
        }

        playerScores = MutableList(playerNames.size) { 0 }

        playerStats = MutableList(playerNames.size) {
            PlayerGameStats()
        }

        val selectedSets = intent.getStringArrayListExtra("selected_sets")
            ?: arrayListOf()

        val loadedSections = CardPackLoader.loadSelectedCardSections(
            this,
            selectedSets
        )

        penaltyOptions = ArrayList(
            loadedSections.penalty.map { it.text }
        )

        // Отбираем карточки, подходящие всем игрокам с учётом правил пар.
        val availableResult = AvailableCardCounter.calculate(
            sections = loadedSections,
            gameMode = gameMode,
            playerNames = playerNames,
            playerGenders = playerGenders,
            allowPairMM = allowPairMM,
            allowPairMF = allowPairMF,
            allowPairFF = allowPairFF
        )

        val loadedActions = availableResult.actions
        val loadedTruths = availableResult.truths
        val possibleCardCount = availableResult.count
        val actualCardCount = minOf(totalGameCardCount, possibleCardCount)

        if (actualCardCount < 1) {
            Toast.makeText(
                this,
                "Нет подходящих карточек для выбранных игроков",
                Toast.LENGTH_LONG
            ).show()
            finish()
            return
        }

        if (actualCardCount < totalGameCardCount) {
            Toast.makeText(
                this,
                "Подходящих карточек оказалось меньше выбранного количества: $actualCardCount",
                Toast.LENGTH_LONG
            ).show()
            totalGameCardCount = actualCardCount
        }

        val colors = listOf(
            "#7652B5",
            "#963F68",
            "#267B65",
            "#247F91",
            "#A65B43"
        )

        val symbols = listOf("✦", "♥", "♠", "♦", "✧")

        val allCards = when (gameMode) {

            "truth" -> {
                loadedTruths.take(actualCardCount).mapIndexed { index, truth ->
                    GameCard(
                        task = truth,
                        color = Color.parseColor(colors[index % colors.size]),
                        symbol = symbols[index % symbols.size]
                    )
                }
            }

            "action" -> {
                loadedActions.take(actualCardCount).mapIndexed { index, action ->
                    GameCard(
                        task = action,
                        color = Color.parseColor(colors[index % colors.size]),
                        symbol = symbols[index % symbols.size]
                    )
                }
            }

            else -> {
                val selectedActions = loadedActions.take(actualCardCount)
                val selectedTruths = loadedTruths.take(actualCardCount)

                selectedActions.mapIndexed { index, action ->
                    GameCard(
                        task = action,
                        truth = selectedTruths[index],
                        color = Color.parseColor(colors[index % colors.size]),
                        symbol = symbols[index % symbols.size]
                    )
                }
            }
        }.shuffled()

        availableCards = allCards.toMutableList()

        cards = availableCards
            .take(boardSize)
            .toMutableList()

        repeat(cards.size) {
            availableCards.removeAt(0)
        }

        gameCardAdapter = GameCardAdapter(cards) { position ->
            if (
                !openingCard &&
                !gameFinished &&
                position in cards.indices &&
                !cards[position].isOpened
            ) {
                openCard(position, recyclerView)
            }
        }

        recyclerView.layoutManager = GridLayoutManager(this, columns)
        recyclerView.adapter = gameCardAdapter

        // Фиксируем пропорции карточек 4:5.
        recyclerView.post {
            val columnCount = columns.coerceAtLeast(1)

            val density = resources.displayMetrics.density
            val horizontalMargins = (8 * density).toInt()

            val cellWidth = recyclerView.width / columnCount
            val cardWidth = cellWidth - horizontalMargins

            val cardHeight = (cardWidth * 1.25f).toInt()

            gameCardAdapter.setCardHeight(cardHeight)
        }

        updateBoardInfo()
        saveGameState()
    }

    private fun openCard(position: Int, recyclerView: RecyclerView) {

        openingCard = true

        val holder = recyclerView.findViewHolderForAdapterPosition(position)

        if (holder == null) {
            launchOpenedCard(position)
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
                    .withEndAction {
                        launchOpenedCard(position)
                    }
                    .start()
            }
            .start()
    }


    private fun launchOpenedCard(position: Int) {

        if (position !in cards.indices) {
            openingCard = false
            pendingCardPosition = -1
            saveGameState()
            return
        }

        pendingCardPosition = position
        saveGameState()

        val card = cards[position]
        val task = card.task

        // Карточка правды может принадлежать другому набору.
        val truthCard = when (gameMode) {
            "truth" -> task
            "both" -> card.truth
            else -> null
        }

        val actionText = if (gameMode == "truth") {
            ""
        } else {
            task.text
        }

        val truthText = truthCard?.text.orEmpty()

        // Описание конкретной карточки действия.
        val actionDescription = if (gameMode == "truth") {
            ""
        } else {
            task.description
        }

        // Данные набора действия.
        val actionPackName = if (gameMode == "truth") {
            ""
        } else {
            task.packName
        }

        val actionPackDescription = if (gameMode == "truth") {
            ""
        } else {
            task.packDescription
        }

        // Данные набора правды.
        val truthPackName = truthCard?.packName.orEmpty()
        val truthPackDescription = truthCard?.packDescription.orEmpty()

        val openIntent = Intent(
            this,
            OpenedCardActivity::class.java
        ).apply {

            putExtra(
                OpenedCardActivity.EXTRA_PLAYER_NAME,
                playerNames[currentPlayerIndex]
            )

            // Сохраняем прежнее поле для режима штрафа.
            putExtra(
                OpenedCardActivity.EXTRA_PACK_NAME,
                task.packName
            )

            // Данные набора действия.
            putExtra("action_pack_name", actionPackName)
            putExtra("pack_description", actionPackDescription)

            // Данные набора правды.
            putExtra("truth_pack_name", truthPackName)
            putExtra("truth_pack_description", truthPackDescription)

            putExtra(
                OpenedCardActivity.EXTRA_ACTION_TEXT,
                actionText
            )

            putExtra(
                OpenedCardActivity.EXTRA_TRUTH_TEXT,
                truthText
            )

            // Описание именно карточки, не набора.
            putExtra(
                OpenedCardActivity.EXTRA_DESCRIPTION,
                actionDescription
            )

            putStringArrayListExtra(
                OpenedCardActivity.EXTRA_FORBIDDEN,
                ArrayList(if (gameMode == "truth") emptyList() else task.forbidden)
            )

            putStringArrayListExtra(
                OpenedCardActivity.EXTRA_REQUIRED,
                ArrayList(if (gameMode == "truth") emptyList() else task.required)
            )

            putExtra(
                OpenedCardActivity.EXTRA_NOTE,
                if (gameMode == "truth") "" else task.note
            )

            putExtra(
                OpenedCardActivity.EXTRA_PENALTY_SWIPE_USED,
                penaltySwipeStates[task.id] ?: false
            )

            putExtra(
                OpenedCardActivity.EXTRA_GAME_MODE,
                gameMode
            )

            putExtra(
                OpenedCardActivity.EXTRA_PENALTIES_ENABLED,
                penaltiesEnabled
            )

            putStringArrayListExtra(
                OpenedCardActivity.EXTRA_PENALTY_OPTIONS,
                penaltyOptions
            )

            putStringArrayListExtra(
                OpenedCardActivity.EXTRA_PLAYERS,
                playerNames
            )

            putStringArrayListExtra(
                OpenedCardActivity.EXTRA_GENDERS,
                playerGenders
            )

            putExtra(
                OpenedCardActivity.EXTRA_CURRENT_PLAYER_INDEX,
                currentPlayerIndex
            )

            putExtra("allow_pair_mm", allowPairMM)
            putExtra("allow_pair_mf", allowPairMF)
            putExtra("allow_pair_ff", allowPairFF)

            putExtra("card_position", position)
        }

        openedCardLauncher.launch(openIntent)
    }


    private fun moveToNextPlayer(): Boolean {

        currentPlayerIndex =
            (currentPlayerIndex + 1) % playerNames.size

        return currentPlayerIndex == 0
    }

    // Отказ возвращает карточку в общую колоду.
    // Колода перемешивается, а на поле выкладывается случайная карточка.
    private fun returnRefusedCard(position: Int) {

        val refusedCard = cards[position]

        refusedCard.isOpened = false

        availableCards.add(refusedCard)
        availableCards.shuffle()

        cards[position] = availableCards.removeAt(0)
    }

    // Считает все карточки, которые ещё не использованы:
    // закрытые карточки текущего поля + карточки в запасе.
    private fun remainingUniqueCardCount(): Int {

        val unopenedOnBoard = cards.count { !it.isOpened }

        return unopenedOnBoard + availableCards.size
    }

    private fun loadNextPage() {

        if (availableCards.isEmpty()) {
            finishGame()
            return
        }

        cards.clear()

        val nextPage = availableCards.take(boardSize)

        cards.addAll(nextPage)

        repeat(nextPage.size) {
            availableCards.removeAt(0)
        }

        currentPage++

        gameCardAdapter.notifyDataSetChanged()
        updateBoardInfo()
    }

    private fun updateBoardInfo() {

        val currentName = playerNames[currentPlayerIndex]

        tvActivePlayer.text = currentName

        tvOpenedCards.text =
            "$totalOpenedCount ходов сыграно"

        val totalPages =
            (totalGameCardCount + boardSize - 1) / boardSize

        tvPageIndicator.text =
            "Страница $currentPage из $totalPages"
    }


    private fun showFinishConfirmation() {

        if (gameFinished) return

        val density = resources.displayMetrics.density
        fun dp(value: Int) = (value * density).toInt()

        val dialog = android.app.Dialog(this)

        val container = android.widget.LinearLayout(this).apply {
            orientation = android.widget.LinearLayout.VERTICAL
            setPadding(dp(22), dp(24), dp(22), dp(22))

            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(Color.parseColor("#29263D"))
                cornerRadius = dp(22).toFloat()
                setStroke(dp(1), Color.parseColor("#55C7B5FF"))
            }
        }

        val title = TextView(this).apply {
            text = "Завершить игру?"
            textSize = 21f
            setTextColor(Color.parseColor("#D8C8FF"))
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            gravity = android.view.Gravity.CENTER
        }

        val message = TextView(this).apply {
            text = "Ты действительно хочешь завершить игру и посмотреть результаты?"
            textSize = 15f
            setTextColor(Color.WHITE)
            gravity = android.view.Gravity.CENTER
            setPadding(0, dp(14), 0, dp(24))
        }

        val buttons = android.widget.LinearLayout(this).apply {
            orientation = android.widget.LinearLayout.HORIZONTAL
            gravity = android.view.Gravity.CENTER
        }

        val continueButton =
            com.google.android.material.button.MaterialButton(this).apply {
                text = "Продолжить"
                isAllCaps = false
                textSize = 14f
                setTextColor(Color.parseColor("#D8C8FF"))
                backgroundTintList =
                    android.content.res.ColorStateList.valueOf(
                        Color.parseColor("#29263D")
                    )
                strokeColor =
                    android.content.res.ColorStateList.valueOf(
                        Color.parseColor("#887D719E")
                    )
                strokeWidth = dp(1)
                cornerRadius = dp(14)
                elevation = 0f
            }

        val finishButton =
            com.google.android.material.button.MaterialButton(this).apply {
                text = "Завершить"
                isAllCaps = false
                textSize = 14f
                setTextColor(Color.WHITE)
                backgroundTintList =
                    android.content.res.ColorStateList.valueOf(
                        Color.parseColor("#8052B5")
                    )
                cornerRadius = dp(14)
                elevation = 0f
            }

        buttons.addView(
            continueButton,
            android.widget.LinearLayout.LayoutParams(
                0, dp(50), 1f
            ).apply {
                marginEnd = dp(8)
            }
        )

        buttons.addView(
            finishButton,
            android.widget.LinearLayout.LayoutParams(
                0, dp(50), 1f
            ).apply {
                marginStart = dp(8)
            }
        )

        container.addView(title)
        container.addView(message)
        container.addView(buttons)

        dialog.setContentView(container)
        dialog.setCancelable(false)

        dialog.window?.apply {
            setBackgroundDrawableResource(android.R.color.transparent)
            setDimAmount(0.65f)
            addFlags(android.view.WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            setLayout(
                (resources.displayMetrics.widthPixels * 0.88).toInt(),
                android.view.WindowManager.LayoutParams.WRAP_CONTENT
            )
        }

        continueButton.setOnClickListener {
            dialog.dismiss()
        }

        finishButton.setOnClickListener {
            dialog.dismiss()
            finishGame()
        }

        dialog.show()

        dialog.window?.setLayout(
            (resources.displayMetrics.widthPixels * 0.88).toInt(),
            android.view.WindowManager.LayoutParams.WRAP_CONTENT
        )
    }


    private fun finishGame() {

        if (gameFinished) return

        gameFinished = true

        val remainingCards = remainingUniqueCardCount()
        val usedCards = totalGameCardCount - remainingCards

        val resultIntent = Intent().apply {
            setClassName(
                this@GameActivity,
                "$packageName.GameResultsActivity"
            )

            putStringArrayListExtra("result_player_names", playerNames)

            putIntegerArrayListExtra(
                "result_player_scores",
                ArrayList(playerScores)
            )

            putIntegerArrayListExtra(
                "result_player_opened",
                ArrayList(playerStats.map { it.opened })
            )

            putIntegerArrayListExtra(
                "result_player_actions",
                ArrayList(playerStats.map { it.actions })
            )

            putIntegerArrayListExtra(
                "result_player_truths",
                ArrayList(playerStats.map { it.truths })
            )

            putIntegerArrayListExtra(
                "result_player_refusals",
                ArrayList(playerStats.map { it.refusals })
            )

            putExtra("result_game_mode", gameMode)

            // Количество ходов, включая отказы.
            putExtra("result_total_opened", totalOpenedCount)
            putExtra("result_total_turns", totalOpenedCount)

            // Общее количество уникальных карточек.
            putExtra("result_total_cards", totalGameCardCount)

            // Количество карточек, действительно использованных.
            putExtra("result_total_used_cards", usedCards)

            // Неиспользованные карточки на поле и в запасе.
            putExtra("result_remaining_cards", remainingCards)
        }

        try {
            GameSessionStore.clear(this)
            startActivity(resultIntent)
            finish()
        } catch (_: Exception) {
            gameFinished = false

            Toast.makeText(
                this,
                "Экран итогов ещё не подключён",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    override fun onPause() {
        saveGameState()
        super.onPause()
    }
}

