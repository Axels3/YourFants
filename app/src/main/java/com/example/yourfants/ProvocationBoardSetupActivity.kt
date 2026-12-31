package com.example.yourfants

import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.EditText
import android.widget.GridLayout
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
    private data class BoardOption(val id: Int, val columns: Int, val rows: Int, val cards: Int)

    private val options = listOf(
        BoardOption(R.id.size3x3, 3, 3, 9),
        BoardOption(R.id.size3x4, 4, 3, 12),
        BoardOption(R.id.size5x3, 5, 3, 15),
        BoardOption(R.id.size4x4, 4, 4, 16),
        BoardOption(R.id.size5x4, 5, 4, 20),
        BoardOption(R.id.size5x5, 5, 5, 25)
    )
    private val titles = mapOf(
        "acquaintance" to "Знакомство", "seduction" to "Соблазнение",
        "foreplay" to "Прелюдия", "edge" to "На грани", "finale" to "Финал"
    )
    private lateinit var selection: ProvocationDeckSelectionStore.Selection
    private lateinit var stage: String
    private lateinit var stageList: List<String>
    private lateinit var decksGrid: GridLayout
    private lateinit var boardGroup: RadioGroup
    private lateinit var countInput: EditText
    private lateinit var availableLabel: TextView
    private lateinit var continueButton: android.widget.Button
    private var man: ProvocationPlayerProfileStore.Profile? = null
    private var woman: ProvocationPlayerProfileStore.Profile? = null
    private var availableCards = 0
    private var maxGameCards = 0
    private var updatingCount = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_game_setup)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val barsInsets = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(barsInsets.left, barsInsets.top, barsInsets.right, barsInsets.bottom)
            insets
        }

        val loaded = ProvocationCardPackLoader.load(this)
        selection = ProvocationDeckSelectionStore.load(this, loaded.decks)
        stageList = ProvocationCardPackLoader.stages.filter { it in selection.stages }
        if (stageList.isEmpty()) {
            Toast.makeText(this, "Сначала выбери этапы игры.", Toast.LENGTH_LONG).show()
            finish()
            return
        }
        val index = intent.getIntExtra("stage_index", 0)
        if (index !in stageList.indices) {
            finish()
            return
        }
        stage = stageList[index]
        man = ProvocationPlayerProfileStore.load(this, "M")
        woman = ProvocationPlayerProfileStore.load(this, "F")
        if (man == null || woman == null) {
            Toast.makeText(this, "Не найдены профили обоих участников.", Toast.LENGTH_LONG).show()
            finish()
            return
        }

        findViewById<TextView>(R.id.tvSetupHeader).text = "ПРОВОКАЦИЯ"
        findViewById<TextView>(R.id.tvSetupTitle).text = titles.getValue(stage)
        findViewById<TextView>(R.id.tvSetupSubtitle).text =
            "Этап ${index + 1} из ${stageList.size}. Выбери колоды, поле и количество карточек."
        findViewById<View>(R.id.btnBack).setOnClickListener {
            if (index > 0) {
                startActivity(Intent(this, ProvocationBoardSetupActivity::class.java).putExtra("stage_index", index - 1))
            }
            finish()
        }

        configureSharedSetupLayout()
        decksGrid = findViewById(R.id.setsGrid)
        boardGroup = findViewById(R.id.boardSizeGroup)
        countInput = findViewById(R.id.etGameCardCount)
        availableLabel = findViewById(R.id.tvAvailableCards)
        continueButton = findViewById(R.id.btnStartGame)

        renderDecks(loaded.decks.filter { it.stage == stage })
        boardGroup.setOnCheckedChangeListener { _, _ ->
            updateLimits()
            persistCurrentSelection()
        }
        setupCountControls()
        updateLimits()
        val savedBoard = ProvocationDeckSelectionStore.boardCardCount(this, stage)
        val savedOption = options.firstOrNull { it.cards == savedBoard }
        if (savedOption != null) boardGroup.check(savedOption.id)
        val savedCount = ProvocationDeckSelectionStore.gameCardCount(this, stage)
            .takeIf { it != Int.MAX_VALUE } ?: minOf(30, maxGameCards)
        countInput.setText(savedCount.toString())
        continueButton.text = if (index == stageList.lastIndex) "Начать игру" else "Далее"
        continueButton.setOnClickListener { saveAndContinue(index) }
        findViewById<View>(R.id.btnStartGame).setOnClickListener { saveAndContinue(index) }
    }

    private fun configureSharedSetupLayout() {
        findViewById<View>(R.id.playerSetupSection).visibility = View.GONE
        findViewById<RadioGroup>(R.id.gameModeGroup).let { hideSection(it, 2) }
        findViewById<View>(R.id.switchPenalties).parent?.let { (it as View).visibility = View.GONE }
        findViewById<View>(R.id.switchPairMM).parent?.let { hideSection(it as View, 2) }
        findViewById<View>(R.id.equivokiMethodsSection).visibility = View.GONE
        findViewById<View>(R.id.tvFantsHint).visibility = View.GONE

        hideTextSection(findViewById(R.id.main), "Ориентация экрана")

        findViewById<TextView>(R.id.tvSetsTitle).text = "Колоды этапа"
        findViewById<TextView>(R.id.tvSetsSubtitle).text = "Выбери одну или несколько колод."
        findViewById<TextView>(R.id.tvAvailableCards).text = "Доступно карточек: 0"
        findViewById<View>(R.id.btnStartGame).isEnabled = false
    }

    private fun hideTextSection(view: View, text: String) {
        if (view is TextView && view.text?.toString() == text) {
            (view.parent as? View)?.visibility = View.GONE
            return
        }
        if (view is ViewGroup) {
            for (index in 0 until view.childCount) hideTextSection(view.getChildAt(index), text)
        }
    }

    private fun hideSection(view: View, precedingSiblings: Int) {
        val parent = view.parent as? ViewGroup ?: run {
            view.visibility = View.GONE
            return
        }
        val index = parent.indexOfChild(view)
        view.visibility = View.GONE
        for (offset in 1..precedingSiblings) {
            val previous = index - offset
            if (previous >= 0) parent.getChildAt(previous).visibility = View.GONE
        }
    }

    private fun renderDecks(decks: List<ProvocationCardPackLoader.Deck>) {
        decksGrid.removeAllViews()
        decksGrid.columnCount = 2
        decks.forEach { deck ->
            val check = CheckBox(this).apply {
                text = deck.name
                tag = deck.name
                textSize = 13f
                setTextColor(0xFFE4D9FF.toInt())
                buttonTintList = android.content.res.ColorStateList.valueOf(0xFFB69AFB.toInt())
                isChecked = selection.decksByStage[stage]?.contains(deck.name) == true
            }
            val params = GridLayout.LayoutParams().apply {
                width = 0
                height = dp(48)
                columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                setMargins(dp(4), dp(4), dp(4), dp(4))
            }
            decksGrid.addView(check, params)
            check.setOnCheckedChangeListener { _, checked ->
                val selected = selection.decksByStage.getOrPut(stage) { mutableSetOf() }
                if (checked) selected.add(deck.name) else selected.remove(deck.name)
                updateLimits()
            }
        }
    }

    private fun selectedCards(): List<ProvocationCardPackLoader.Card> {
        val loaded = ProvocationCardPackLoader.load(this)
        val selected = selection.decksByStage[stage].orEmpty()
        return loaded.decks.filter { it.stage == stage && it.name in selected }.flatMap { it.cards }
    }

    private fun selectedBoardOption(): BoardOption? =
        options.firstOrNull { it.id == boardGroup.checkedRadioButtonId }

    private fun updateLimits() {
        val cards = selectedCards()
        val m = man ?: return
        val f = woman ?: return
        val manCount = ProvocationCardEligibility.countEligibleForPlayer(cards, m, f)
        val womanCount = ProvocationCardEligibility.countEligibleForPlayer(cards, f, m)
        val manIds = cards.filter { ProvocationCardEligibility.isEligible(it, m, f) }.map { it.id }.toSet()
        val womanIds = cards.filter { ProvocationCardEligibility.isEligible(it, f, m) }.map { it.id }.toSet()
        availableCards = (manIds + womanIds).size
        // The configured game-card count is a separate quota for EACH player.
        maxGameCards = minOf(manCount, womanCount)
        availableLabel.text = "Карточек в общем пуле: $availableCards · Ходов каждому: до $maxGameCards · Мужчина: $manCount · Женщина: $womanCount"

        options.forEach { option ->
            val radio = findViewById<RadioButton>(option.id)
            val allowed = availableCards >= option.cards &&
                manCount >= option.cards &&
                womanCount >= option.cards
            radio.isEnabled = allowed
            radio.alpha = if (allowed) 1f else 0.35f
        }

        val chosen = selectedBoardOption()
        val allowedOptions = options.filter { option ->
            availableCards >= option.cards &&
                manCount >= option.cards &&
                womanCount >= option.cards
        }
        if (chosen != null && chosen !in allowedOptions) {
            allowedOptions.lastOrNull()?.let { boardGroup.check(it.id) }
        }
        val minimum = selectedBoardOption()?.cards ?: 9
        val max = maxGameCards
        val current = countInput.text.toString().toIntOrNull() ?: minimum
        val corrected = if (max == 0) 0 else current.coerceIn(minOf(minimum, max), max)
        if (countInput.text.toString() != corrected.toString()) {
            updatingCount = true
            countInput.setText(corrected.toString())
            countInput.setSelection(countInput.text.length)
            updatingCount = false
        }
        val valid = maxGameCards >= minimum
        continueButton.isEnabled = valid
        continueButton.alpha = if (valid) 1f else 0.45f
    }

    private fun setupCountControls() {
        countInput.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                if (updatingCount) return
                val value = s?.toString()?.toIntOrNull() ?: return
                val minimum = selectedBoardOption()?.cards ?: 9
                val corrected = value.coerceIn(minOf(minimum, maxGameCards), maxGameCards.coerceAtLeast(0))
                if (corrected.toString() != s.toString()) {
                    updatingCount = true
                    countInput.setText(corrected.toString())
                    countInput.setSelection(countInput.text.length)
                    updatingCount = false
                }
            }
        })
        findViewById<View>(R.id.btnDecreaseCards).setOnClickListener { changeCount(-1) }
        findViewById<View>(R.id.btnIncreaseCards).setOnClickListener { changeCount(1) }
    }

    private fun changeCount(delta: Int) {
        val minimum = selectedBoardOption()?.cards ?: 9
        val current = countInput.text.toString().toIntOrNull() ?: minimum
        val next = (current + delta).coerceIn(minOf(minimum, maxGameCards), maxGameCards.coerceAtLeast(0))
        countInput.setText(next.toString())
        countInput.setSelection(countInput.text.length)
    }

    private fun persistCurrentSelection() {
        val option = selectedBoardOption() ?: return
        val count = countInput.text.toString().toIntOrNull() ?: option.cards
        ProvocationDeckSelectionStore.saveBoardCardCount(this, stage, option.cards)
        if (count > 0) ProvocationDeckSelectionStore.saveGameCardCount(this, stage, count)
        ProvocationDeckSelectionStore.save(this, selection, ProvocationCardPackLoader.load(this).decks)
    }

    private fun saveAndContinue(index: Int) {
        updateLimits()
        val option = selectedBoardOption()
        val count = countInput.text.toString().toIntOrNull()
        if (option == null || count == null || count < option.cards || count > maxGameCards) {
            Toast.makeText(this, "Проверь размер поля и количество доступных карточек.", Toast.LENGTH_LONG).show()
            return
        }
        if (selection.decksByStage[stage].isNullOrEmpty()) {
            Toast.makeText(this, "Выбери хотя бы одну колоду этапа.", Toast.LENGTH_LONG).show()
            return
        }
        persistCurrentSelection()
        if (index < stageList.lastIndex) {
            startActivity(Intent(this, ProvocationBoardSetupActivity::class.java).putExtra("stage_index", index + 1))
            finish()
            return
        }

        val manProfile = man ?: return
        val womanProfile = woman ?: return
        val fresh = ProvocationCardPackLoader.load(this)
        val selectedCardsByStage = stageList.associateWith { selectedStage ->
            val names = selection.decksByStage[selectedStage].orEmpty()
            fresh.decks.filter { it.stage == selectedStage && it.name in names }.flatMap { it.cards }
        }
        val eligibleForMan = selectedCardsByStage.values.flatten().filter {
            ProvocationCardEligibility.isEligibleWithOrgasmMarks(it, manProfile, womanProfile, emptySet())
        }.map { it.id }.toSet()
        val eligibleForWoman = selectedCardsByStage.values.flatten().filter {
            ProvocationCardEligibility.isEligibleWithOrgasmMarks(it, womanProfile, manProfile, emptySet())
        }.map { it.id }.toSet()
        val boardCounts = stageList.associateWith { ProvocationDeckSelectionStore.boardCardCount(this, it) }
        val gameCounts = stageList.associateWith { stageName ->
            ProvocationDeckSelectionStore.gameCardCount(this, stageName)
                .takeIf { it != Int.MAX_VALUE } ?: selectedCardsByStage[stageName].orEmpty().size
        }
        val largest = boardCounts.values.maxOrNull() ?: 16
        ProvocationGameSessionStore.start(
            this, stageList, selectedCardsByStage,
            if (largest <= 15) 3 else 4,
            eligibleForMan, eligibleForWoman,
            boardCounts, gameCounts
        )
        startActivity(Intent(this, ProvocationGameActivity::class.java))
        finish()
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}