package com.example.yourfants

import android.content.Intent
import android.os.Bundle
import android.widget.RadioButton
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.android.material.button.MaterialButton

class ProvocationBoardSetupActivity : AppCompatActivity() {
    private var allowed3 = false
    private var allowed4 = false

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

        val man = ProvocationPlayerProfileStore.load(this, "M")
        val woman = ProvocationPlayerProfileStore.load(this, "F")
        val result = ProvocationCardPackLoader.load(this)
        val selectedStages = ProvocationDeckSelectionStore.selectedStages(this)
        val selectedCardsForCheck = selectedStages.flatMap { stage ->
            val selected = ProvocationDeckSelectionStore.selectedDecks(this, stage)
            result.decks.filter { it.stage == stage && it.name in selected }.flatMap { it.cards }
        }
        // A card may be intended for either participant because player/helper
        // roles alternate during the party. Count the whole selected card pool,
        // not a separate minimum for every stage.
        val eligibleCount = if (man != null && woman != null) {
            ProvocationCardEligibility.countEligible(selectedCardsForCheck, man, woman)
        } else 0
        allowed3 = selectedStages.isNotEmpty() && eligibleCount >= 9
        allowed4 = selectedStages.isNotEmpty() && eligibleCount >= 16

        val radio3 = findViewById<RadioButton>(R.id.radio3)
        val radio4 = findViewById<RadioButton>(R.id.radio4)
        radio3.isEnabled = allowed3
        radio4.isEnabled = allowed4
        radio3.alpha = if (allowed3) 1f else 0.4f
        radio4.alpha = if (allowed4) 1f else 0.4f
        when {
            ProvocationDeckSelectionStore.boardSize(this) == 4 && allowed4 -> radio4.isChecked = true
            allowed3 -> radio3.isChecked = true
            else -> {
                Toast.makeText(this, "Недостаточно карточек для выбранных этапов.", Toast.LENGTH_LONG).show()
                finish()
                return
            }
        }

        findViewById<MaterialButton>(R.id.btnSaveBoard).setOnClickListener {
            val size = when {
                radio4.isChecked && allowed4 -> 4
                radio3.isChecked && allowed3 -> 3
                else -> {
                    Toast.makeText(this, "Выбери доступный размер поля.", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
            }
            ProvocationDeckSelectionStore.saveBoardSize(this, size)
            val fresh = ProvocationCardPackLoader.load(this)
            // Keep every selected card in the party pools. Eligibility is a live
            // property of the profiles and may change while the party is running.
            val selectedCards = selectedStages.associateWith { stage ->
                val names = ProvocationDeckSelectionStore.selectedDecks(this, stage)
                fresh.decks.filter { it.stage == stage && it.name in names }.flatMap { it.cards }
            }
            val session = ProvocationGameSessionStore.start(this, selectedStages, selectedCards, size)
            if (man != null && woman != null) {
                val allCards = selectedCards.values.flatten().associateBy { it.id }
                val eligibleIds = allCards.values.filter { card ->
                    ProvocationCardEligibility.isEligible(card, man, woman)
                }.map { it.id }.toSet()
                ProvocationGameSessionStore.applyEligibility(this, session, eligibleIds, true, allCards)
            }
            startActivity(Intent(this, ProvocationGameActivity::class.java))
            finish()
        }
    }
}
