package com.example.yourfants

import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView

class ProvocationGameActivity : AppCompatActivity() {
    private lateinit var session: ProvocationGameSessionStore.Session
    private lateinit var allCards: Map<String, ProvocationCardPackLoader.Card>
    private lateinit var recyclerView: RecyclerView
    private lateinit var adapter: GameCardAdapter
    private val boardCards = mutableListOf<GameCard>()
    private var man: ProvocationPlayerProfileStore.Profile? = null
    private var woman: ProvocationPlayerProfileStore.Profile? = null
    private lateinit var stageLabel: TextView
    private lateinit var turnLabel: TextView
    private val titles = mapOf(
        "acquaintance" to "Знакомство", "seduction" to "Соблазнение",
        "foreplay" to "Прелюдия", "edge" to "На грани", "finale" to "Финал"
    )
    private val tileColors = listOf("#7652B5", "#963F68", "#267B65", "#247F91", "#A65B43")
    private val tileSymbols = listOf("✦", "♥", "♠", "♦", "✧")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_game)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
        allCards = ProvocationCardPackLoader.load(this).decks.flatMap { it.cards }.associateBy { it.id }
        man = ProvocationPlayerProfileStore.load(this, "M")
        woman = ProvocationPlayerProfileStore.load(this, "F")
        session = ProvocationGameSessionStore.load(this) ?: run {
            Toast.makeText(this, "Нет сохранённой партии. Начни новую игру.", Toast.LENGTH_LONG).show()
            finish()
            return
        }

        recyclerView = findViewById(R.id.rvGameBoard)
        stageLabel = findViewById(R.id.tvBoardLabel)
        turnLabel = findViewById(R.id.tvActivePlayer)
        findViewById<TextView>(R.id.tvAppTitle).text = "ПРОВОКАЦИЯ"
        findViewById<TextView>(R.id.tvChooseCard).text = "Выбери карточку"
        findViewById<View>(R.id.btnBack).setOnClickListener { confirmExit() }
        findViewById<View>(R.id.btnFinishGame).setOnClickListener { confirmExit() }
        findViewById<View>(R.id.btnPermissions).apply {
            visibility = View.VISIBLE
            setOnClickListener {
                if (session.openCardId != null) {
                    Toast.makeText(this@ProvocationGameActivity, "Сначала закрой открытую карточку.", Toast.LENGTH_SHORT).show()
                } else {
                    startActivity(
                        Intent(this@ProvocationGameActivity, ProvocationPlayersSetupActivity::class.java)
                            .putExtra("edit_during_game", true)
                            .putExtra("current_player", session.currentPlayer)
                    )
                }
            }
        }
        adapter = GameCardAdapter(boardCards) { position ->
            val id = boardCards.getOrNull(position)?.task?.id
            if (id != null && id !in session.resolved &&
                boardCards.getOrNull(position)?.isAvailable == true
            ) {
                ProvocationGameSessionStore.setOpenCard(this, session, id)
                startActivity(Intent(this, ProvocationOpenedCardActivity::class.java))
            }
        }
        recyclerView.adapter = adapter
        recyclerView.itemAnimator = androidx.recyclerview.widget.DefaultItemAnimator()
        render()
    }

    override fun onResume() {
        super.onResume()
        if (::session.isInitialized && ProvocationGameSessionStore.isActive(this)) {
            ProvocationGameSessionStore.load(this)?.let { session = it }
            man = ProvocationPlayerProfileStore.load(this, "M")
            woman = ProvocationPlayerProfileStore.load(this, "F")
            if (::recyclerView.isInitialized) render()
        }
    }

    private fun render() {
        if (session.field.isEmpty()) {
            finishGame()
            return
        }
        val active = if (session.currentPlayer == "M") man else woman
        val helper = if (session.currentPlayer == "M") woman else man
        val activeName = active?.name ?: "Участник"
        stageLabel.text = titles[session.currentStage].orEmpty() + " · Поле " + session.fieldNumber
        turnLabel.text = "Ходит: " + activeName
        findViewById<TextView>(R.id.tvOpenedCards).text =
            "Отмечено: ${session.resolved.count { it in session.field }} из ${session.field.size}"
        findViewById<TextView>(R.id.tvPageIndicator).text = "Этап: " + titles[session.currentStage].orEmpty()
        findViewById<TextView>(R.id.tvPageIndicator).visibility = View.VISIBLE
        findViewById<View>(R.id.btnPermissions).apply {
            isEnabled = session.openCardId == null
            alpha = if (isEnabled) 1f else 0.45f
        }
        findViewById<TextView>(R.id.tvChooseCard).text =
            if (active == null || helper == null) "Нет профиля игрока" else "Выбери карточку"
        val count = session.boardCountsByStage[session.currentStage] ?: 16
        val columns = when (count) { 9 -> 3; 12 -> 4; 15 -> 5; 16 -> 4; 20, 25 -> 5; else -> 4 }
        recyclerView.layoutManager = GridLayoutManager(this, columns)
        boardCards.clear()
        session.field.forEachIndexed { index, id ->
            val source = allCards[id]
            val resolved = id in session.resolved
            val activeProfile = if (session.currentPlayer == "M") man else woman
            val allowed = !resolved && source != null && activeProfile != null && man != null && woman != null &&
                id in session.personalPools[session.currentPlayer]?.get(source.stage).orEmpty() &&
                ProvocationCardEligibility.isEligibleWithOrgasmMarks(
                    source,
                    if (session.currentPlayer == "M") man!! else woman!!,
                    if (session.currentPlayer == "M") woman!! else man!!,
                    session.orgasmMarks
                )
            val task = TaskCardData(
                id = id,
                packName = source?.let { titles[it.stage] }.orEmpty(),
                text = source?.text ?: "",
                description = "",
                forbidden = emptyList(),
                required = emptyList()
            )
            boardCards += GameCard(
                task = task,
                color = Color.parseColor(tileColors[index % tileColors.size]),
                symbol = tileSymbols[index % tileSymbols.size],
                isOpened = resolved,
                isAvailable = allowed
            )
        }
        adapter.notifyDataSetChanged()
        recyclerView.post {
            if (recyclerView.width <= 0) return@post
            val cellWidth = recyclerView.width / columns
            val cardWidth = cellWidth - dp(8)
            adapter.setCardHeight((cardWidth * 1.25f).toInt())
        }
    }

    private fun confirmExit() {
        AlertDialog.Builder(this, R.style.Theme_YourFants)
            .setTitle("Завершить партию?")
            .setMessage("Текущая партия будет завершена. Продолжить её позже не получится.")
            .setNegativeButton("Продолжить") { d, _ -> d.dismiss() }
            .setPositiveButton("Завершить") { _, _ ->
                ProvocationGameSessionStore.finish(this, session)
                returnToMain()
            }
            .show()
    }

    private fun finishGame() {
        ProvocationGameSessionStore.finish(this, session)
        startActivity(Intent(this, ProvocationGameResultsActivity::class.java))
        finish()
    }

    override fun onBackPressed() {
        confirmExit()
    }

    private fun returnToMain() {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        startActivity(intent)
        finish()
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
