package com.example.yourfants

import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import org.json.JSONObject

class CrocodileGameActivity : AppCompatActivity() {
    private data class TaskCard(val id: String, val text: String)

    private val remainingCards = mutableListOf<TaskCard>()
    private val visibleChoices = mutableListOf<TaskCard>()
    private val players = mutableListOf<String>()
    private var currentPlayer = 0
    private var selectedCard: TaskCard? = null

    private lateinit var cardChoices: View
    private lateinit var tvPlayer: TextView
    private lateinit var tvInstruction: TextView
    private lateinit var tvTask: TextView
    private lateinit var choiceButtons: List<Button>
    private lateinit var btnGuessed: Button
    private lateinit var btnSkip: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_crocodile_game)

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }

        cardChoices = findViewById(R.id.cardChoices)
        tvPlayer = findViewById(R.id.tvCurrentPlayer)
        tvInstruction = findViewById(R.id.tvInstruction)
        tvTask = findViewById(R.id.tvTask)
        choiceButtons = listOf(
            findViewById(R.id.choiceOne),
            findViewById(R.id.choiceTwo),
            findViewById(R.id.choiceThree)
        )
        btnGuessed = findViewById(R.id.btnGuessed)
        btnSkip = findViewById(R.id.btnSkip)

        findViewById<View>(R.id.btnBack).setOnClickListener { finish() }
        choiceButtons.forEachIndexed { index, button ->
            button.setOnClickListener { chooseCard(index) }
        }
        btnGuessed.setOnClickListener { finishTurn() }
        btnSkip.setOnClickListener { finishTurn() }

        loadPlayers()
        loadDeck()
        showNextTurn()
    }

    private fun loadPlayers() {
        val prefs = getSharedPreferences("YourFantsPrefs", MODE_PRIVATE)
        val count = prefs.getInt("player_count", 2).coerceAtLeast(2)
        for (i in 0 until count) {
            val name = prefs.getString("player_name_$i", "")?.trim().orEmpty()
            players += name.ifBlank { "Игрок ${i + 1}" }
        }
    }

    private fun loadDeck() {
        val json = assets.open("family/crocodile/easy.json").bufferedReader().use { it.readText() }
        val cards = JSONObject(json).getJSONArray("cards")
        for (i in 0 until cards.length()) {
            val item = cards.getJSONObject(i)
            remainingCards += TaskCard(item.getString("id"), item.getString("text"))
        }
    }

    private fun showNextTurn() {
        selectedCard = null
        tvPlayer.text = "Ход игрока: ${players[currentPlayer]}"
        tvInstruction.text = "Выбери одну из доступных карточек"
        tvTask.visibility = View.GONE
        btnGuessed.visibility = View.GONE
        btnSkip.visibility = View.GONE
        cardChoices.visibility = View.VISIBLE
        choiceButtons.forEach { it.visibility = View.VISIBLE }
        visibleChoices.clear()

        if (remainingCards.isEmpty()) {
            showDeckFinished()
            return
        }

        val count = minOf(3, remainingCards.size)
        val choices = remainingCards.shuffled().take(count)
        visibleChoices.addAll(choices)
        choiceButtons.forEachIndexed { index, button ->
            if (index < visibleChoices.size) {
                button.visibility = View.VISIBLE
                button.text = "✦\n\nКАРТОЧКА ${index + 1}"
                button.isEnabled = true
            } else {
                button.visibility = View.INVISIBLE
            }
        }
    }

    private fun chooseCard(index: Int) {
        val card = visibleChoices.getOrNull(index) ?: return
        selectedCard = card
        remainingCards.removeAll { it.id == card.id }
        cardChoices.visibility = View.GONE
        tvInstruction.text = "Изобрази задание, не произнося слов"
        tvTask.text = card.text
        tvTask.visibility = View.VISIBLE
        btnGuessed.visibility = View.VISIBLE
        btnSkip.visibility = View.VISIBLE
    }

    private fun finishTurn() {
        if (selectedCard == null) return
        currentPlayer = (currentPlayer + 1) % players.size
        showNextTurn()
    }

    private fun showDeckFinished() {
        AlertDialog.Builder(this)
            .setTitle("Карточки закончились")
            .setMessage("Все 25 заданий сыграны. Начать заново?")
            .setCancelable(false)
            .setNegativeButton("Выйти") { _, _ -> finish() }
            .setPositiveButton("Заново") { _, _ ->
                remainingCards.clear()
                loadDeck()
                currentPlayer = 0
                showNextTurn()
            }
            .show()
            .also { dialog ->
                dialog.window?.setBackgroundDrawableResource(R.drawable.bg_player_row)
            }
    }
}
