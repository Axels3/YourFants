package com.example.yourfants

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView

class GameActivity : AppCompatActivity() {

    private lateinit var gameCardAdapter: GameCardAdapter
    private lateinit var cards: MutableList<GameCard>
    private lateinit var tvOpenedCards: TextView

    private val penaltySwipeStates = mutableMapOf<String, Boolean>()

    private var playerNames = arrayListOf<String>()
    private var playerGenders = arrayListOf<String>()

    private var playerScores = mutableListOf<Int>()
    private var currentPlayerIndex = 0
    private var openingCard = false

    private var allowPairMM = false
    private var allowPairMF = true
    private var allowPairFF = false

    private var gameMode = "both"
    private var penaltiesEnabled = true
    private var penaltyOptions = arrayListOf<String>()

    private val openedCardLauncher =
        registerForActivityResult(
            ActivityResultContracts.StartActivityForResult()
        ) { result ->

            openingCard = false

            if (result.resultCode != RESULT_OK) return@registerForActivityResult

            val data = result.data ?: return@registerForActivityResult

            val position = data.getIntExtra("card_position", -1)
            if (position !in cards.indices) return@registerForActivityResult

            val cardId = cards[position].task.id

            val outcome = data.getStringExtra(
                OpenedCardActivity.RESULT_OUTCOME
            ) ?: return@registerForActivityResult

            penaltySwipeStates[cardId] = data.getBooleanExtra(
                OpenedCardActivity.RESULT_PENALTY_SWIPE_USED,
                false
            )

            when (outcome) {

                OpenedCardActivity.OUTCOME_ACTION -> {
                    cards[position].isOpened = true
                    playerScores[currentPlayerIndex] += 5
                    moveToNextPlayer()
                }

                OpenedCardActivity.OUTCOME_ANSWER -> {
                    cards[position].isOpened = true
                    playerScores[currentPlayerIndex] += 3
                    moveToNextPlayer()
                }

                OpenedCardActivity.OUTCOME_PASS -> {
                    moveToNextPlayer()
                    shuffleUnusedCards()
                }
            }

            gameCardAdapter.notifyDataSetChanged()
            updateBoardInfo()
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

        setupGameBoard()
    }

    private fun setupGameBoard() {

        val recyclerView = findViewById<RecyclerView>(R.id.rvGameBoard)
        tvOpenedCards = findViewById(R.id.tvOpenedCards)

        val columns = intent.getIntExtra("board_columns", 5)
        val cardCount = intent.getIntExtra("board_cards", 15)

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

        val selectedSets = intent.getStringArrayListExtra("selected_sets")
            ?: arrayListOf()

        val loadedSections = CardPackLoader.loadSelectedCardSections(
            this,
            selectedSets
        )

        penaltyOptions = ArrayList(
            loadedSections.penalty.map { it.text }
        )

        // Оставляем только карточки, подходящие всем игрокам.
        val loadedActions = loadedSections.action.filter { card ->
            CardTargetRules.isEligibleForAllPlayers(
                listOf(card.text, card.description),
                playerNames,
                playerGenders,
                allowPairMM,
                allowPairMF,
                allowPairFF
            )
        }.shuffled()

        val loadedTruths = loadedSections.truth.filter { card ->
            CardTargetRules.isEligibleForAllPlayers(
                listOf(card.text, card.description),
                playerNames,
                playerGenders,
                allowPairMM,
                allowPairMF,
                allowPairFF
            )
        }.shuffled()

        val enoughCards = when (gameMode) {
            "truth" -> loadedTruths.size >= cardCount
            "action" -> loadedActions.size >= cardCount
            else -> loadedActions.size >= cardCount &&
                    loadedTruths.size >= cardCount
        }

        if (!enoughCards) {

            val message = when (gameMode) {
                "truth" -> "Недостаточно подходящих вопросов в выбранных наборах"
                "action" -> "Недостаточно подходящих заданий в выбранных наборах"
                else -> "Недостаточно подходящих заданий или вопросов для выбранного размера поля"
            }

            Toast.makeText(
                this,
                message,
                Toast.LENGTH_LONG
            ).show()

            finish()
            return
        }

        val colors = listOf(
            "#7652B5",
            "#963F68",
            "#267B65",
            "#247F91",
            "#A65B43"
        )

        val symbols = listOf("✦", "♥", "♠", "♦", "✧")

        cards = when (gameMode) {

            "truth" -> {
                loadedTruths.take(cardCount).mapIndexed { index, truth ->
                    GameCard(
                        task = truth,
                        color = Color.parseColor(colors[index % colors.size]),
                        symbol = symbols[index % symbols.size]
                    )
                }.toMutableList()
            }

            "action" -> {
                loadedActions.take(cardCount).mapIndexed { index, action ->
                    GameCard(
                        task = action,
                        color = Color.parseColor(colors[index % colors.size]),
                        symbol = symbols[index % symbols.size]
                    )
                }.toMutableList()
            }

            else -> {
                val selectedActions = loadedActions.take(cardCount)
                val selectedTruths = loadedTruths.take(cardCount)

                selectedActions.mapIndexed { index, action ->
                    GameCard(
                        task = action,
                        truth = selectedTruths[index],
                        color = Color.parseColor(colors[index % colors.size]),
                        symbol = symbols[index % symbols.size]
                    )
                }.toMutableList()
            }
        }

        gameCardAdapter = GameCardAdapter(cards) { position ->
            if (!openingCard && !cards[position].isOpened) {
                openCard(position, recyclerView)
            }
        }

        recyclerView.layoutManager = GridLayoutManager(this, columns)
        recyclerView.adapter = gameCardAdapter

        updateBoardInfo()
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

        val card = cards[position]
        val task = card.task

        val actionText = if (gameMode == "truth") {
            ""
        } else {
            task.text
        }

        val truthText = when (gameMode) {
            "truth" -> task.text
            "both" -> card.truth?.text ?: ""
            else -> ""
        }

        val openIntent = Intent(
            this,
            OpenedCardActivity::class.java
        ).apply {

            putExtra(
                OpenedCardActivity.EXTRA_PLAYER_NAME,
                playerNames[currentPlayerIndex]
            )

            putExtra(
                OpenedCardActivity.EXTRA_PACK_NAME,
                task.packName
            )

            putExtra(
                OpenedCardActivity.EXTRA_ACTION_TEXT,
                actionText
            )

            putExtra(
                OpenedCardActivity.EXTRA_TRUTH_TEXT,
                truthText
            )

            putExtra(
                OpenedCardActivity.EXTRA_DESCRIPTION,
                if (gameMode == "truth") "" else task.description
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

    private fun moveToNextPlayer() {
        currentPlayerIndex =
            (currentPlayerIndex + 1) % playerNames.size
    }

    private fun shuffleUnusedCards() {

        val unusedPositions = cards.indices.filter {
            !cards[it].isOpened
        }

        val shuffledCards = unusedPositions
            .map { cards[it] }
            .shuffled()

        unusedPositions.forEachIndexed { index, position ->
            cards[position] = shuffledCards[index]
        }
    }

    private fun updateBoardInfo() {

        val usedCount = cards.count { it.isOpened }
        val currentName = playerNames[currentPlayerIndex]
        val currentScore = playerScores[currentPlayerIndex]

        tvOpenedCards.text =
            "$usedCount / ${cards.size} использовано · $currentName: $currentScore очков"
    }
}
