package com.example.yourfants

import android.content.Intent
import android.os.Bundle
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.android.material.button.MaterialButton

class ProvocationBoardSetupActivity : AppCompatActivity() {
    private data class BoardOption(val id: Int, val cards: Int)

    private val options = listOf(
        BoardOption(R.id.radio9, 9),
        BoardOption(R.id.radio12, 12),
        BoardOption(R.id.radio15, 15),
        BoardOption(R.id.radio16, 16),
        BoardOption(R.id.radio20, 20),
        BoardOption(R.id.radio25, 25)
    )
    private val titles = mapOf(
        "acquaintance" to "Знакомство", "seduction" to "Соблазнение",
        "foreplay" to "Прелюдия", "edge" to "На грани", "finale" to "Финал"
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_provocation_board)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
        findViewById<android.view.View>(R.id.btnBack).setOnClickListener { finish() }

        val stages = ProvocationDeckSelectionStore.selectedStages(this)
        if (stages.isEmpty()) {
            Toast.makeText(this, "Сначала выбери этапы игры.", Toast.LENGTH_LONG).show()
            finish()
            return
        }
        val stageIndex = intent.getIntExtra("stage_index", 0).coerceIn(0, stages.lastIndex)
        val stage = stages[stageIndex]
        findViewById<TextView>(R.id.boardStageTitle).text = titles[stage].orEmpty()
        findViewById<TextView>(R.id.boardStageSubtitle).text =
            "Выбери количество карточек для этапа " + (stageIndex + 1) + " из " + stages.size + "."

        val man = ProvocationPlayerProfileStore.load(this, "M")
        val woman = ProvocationPlayerProfileStore.load(this, "F")
        if (man == null || woman == null) {
            Toast.makeText(this, "Не найдены профили обоих участников.", Toast.LENGTH_LONG).show()
            finish()
            return
        }
        val load = ProvocationCardPackLoader.load(this)
        val selected = ProvocationDeckSelectionStore.selectedDecks(this, stage)
        val cards = load.decks.filter { it.stage == stage && it.name in selected }.flatMap { it.cards }
        val pairCount = ProvocationCardEligibility.countEligibleForPair(cards, man, woman)
        val manCount = ProvocationCardEligibility.countEligibleForPlayer(cards, man, woman)
        val womanCount = ProvocationCardEligibility.countEligibleForPlayer(cards, woman, man)

        val group = findViewById<RadioGroup>(R.id.boardSizeGroup)
        val labels = mapOf(
            9 to "3 × 3  ·  9 карточек",
            12 to "4 × 3  ·  12 карточек",
            15 to "5 × 3  ·  15 карточек",
            16 to "4 × 4  ·  16 карточек",
            20 to "5 × 4  ·  20 карточек",
            25 to "5 × 5  ·  25 карточек"
        )
        options.forEach { option ->
            val radio = findViewById<RadioButton>(option.id)
            val requiredPerPlayer = (option.cards + 1) / 2
            val allowed = pairCount >= option.cards &&
                manCount >= requiredPerPlayer && womanCount >= requiredPerPlayer
            radio.isEnabled = allowed
            radio.alpha = if (allowed) 1f else 0.38f
            radio.text = labels.getValue(option.cards) +
                if (allowed) "" else "  ·  недостаточно карточек"
        }
        val available = options.filter { option ->
            pairCount >= option.cards &&
                manCount >= (option.cards + 1) / 2 &&
                womanCount >= (option.cards + 1) / 2
        }
        findViewById<TextView>(R.id.availableCardsInfo).text =
            "Доступно: " + pairCount + " карточек. Мужчина: " + manCount + ", женщина: " + womanCount + "."
        if (available.isEmpty()) {
            Toast.makeText(this, "Для этапа «" + titles[stage] + "» недостаточно карточек.", Toast.LENGTH_LONG).show()
            finish()
            return
        }

        val savedCount = ProvocationDeckSelectionStore.boardCardCount(this, stage)
        val selectedOption = available.firstOrNull { it.cards == savedCount } ?: available.last()
        group.check(selectedOption.id)

        findViewById<MaterialButton>(R.id.btnSaveBoard).apply {
            text = if (stageIndex == stages.lastIndex) "Начать игру" else "Далее"
            setOnClickListener {
                val option = options.firstOrNull { it.id == group.checkedRadioButtonId }
                if (option == null || option !in available) {
                    Toast.makeText(this@ProvocationBoardSetupActivity, "Выбери доступное количество карточек.", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                ProvocationDeckSelectionStore.saveBoardCardCount(this@ProvocationBoardSetupActivity, stage, option.cards)
                if (stageIndex < stages.lastIndex) {
                    startActivity(
                        Intent(this@ProvocationBoardSetupActivity, ProvocationBoardSetupActivity::class.java)
                            .putExtra("stage_index", stageIndex + 1)
                    )
                    finish()
                    return@setOnClickListener
                }

                val fresh = ProvocationCardPackLoader.load(this@ProvocationBoardSetupActivity)
                val selectedCards = stages.associateWith { selectedStage ->
                    val names = ProvocationDeckSelectionStore.selectedDecks(this@ProvocationBoardSetupActivity, selectedStage)
                    fresh.decks.filter { it.stage == selectedStage && it.name in names }.flatMap { it.cards }
                }
                val eligibleForMan = selectedCards.values.flatten().filter { card ->
                    ProvocationCardEligibility.isEligibleWithOrgasmMarks(card, man, woman, emptySet())
                }.map { it.id }.toSet()
                val eligibleForWoman = selectedCards.values.flatten().filter { card ->
                    ProvocationCardEligibility.isEligibleWithOrgasmMarks(card, woman, man, emptySet())
                }.map { it.id }.toSet()
                val largest = stages.maxOf { ProvocationDeckSelectionStore.boardCardCount(this@ProvocationBoardSetupActivity, it) }
                val legacySize = if (largest <= 15) 3 else 4
                ProvocationGameSessionStore.start(
                    this@ProvocationBoardSetupActivity,
                    stages,
                    selectedCards,
                    legacySize,
                    eligibleForMan,
                    eligibleForWoman,
                    stages.associateWith { selectedStage ->
                        ProvocationDeckSelectionStore.boardCardCount(this@ProvocationBoardSetupActivity, selectedStage)
                    }
                )
                startActivity(Intent(this@ProvocationBoardSetupActivity, ProvocationGameActivity::class.java))
                finish()
            }
        }
    }
}
