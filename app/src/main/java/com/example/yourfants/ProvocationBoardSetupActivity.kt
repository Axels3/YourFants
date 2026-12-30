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
        val counts = selectedStages.associateWith { stage ->
            val selected = ProvocationDeckSelectionStore.selectedDecks(this, stage)
            val cards = result.decks.filter { it.stage == stage && it.name in selected }.flatMap { it.cards }
            if (man == null || woman == null) Triple(0, 0, 0)
            else Triple(
                ProvocationCardEligibility.countEligibleForPair(cards, man, woman),
                ProvocationCardEligibility.countEligibleForPlayer(cards, man, woman),
                ProvocationCardEligibility.countEligibleForPlayer(cards, woman, man)
            )
        }
        // A field is used over alternating turns; validate both role assignments.
        // A 3x3 field can begin with either participant after earlier odd-sized
        // fields, so both players must be eligible for at least five cards.
        allowed3 = selectedStages.isNotEmpty() && counts.values.all {
            it.first >= 9 && it.second >= 5 && it.third >= 5
        }
        allowed4 = selectedStages.isNotEmpty() && counts.values.all {
            it.first >= 16 && it.second >= 8 && it.third >= 8
        }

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
            val eligibleForMan = selectedCards.values.flatten().filter { card ->
                man != null && woman != null &&
                    ProvocationCardEligibility.isEligibleWithOrgasmMarks(card, man, woman, emptySet())
            }.map { it.id }.toSet()
            val eligibleForWoman = selectedCards.values.flatten().filter { card ->
                woman != null && man != null &&
                    ProvocationCardEligibility.isEligibleWithOrgasmMarks(card, woman, man, emptySet())
            }.map { it.id }.toSet()
            ProvocationGameSessionStore.start(
                this, selectedStages, selectedCards, size, eligibleForMan, eligibleForWoman
            )
            startActivity(Intent(this, ProvocationGameActivity::class.java))
            finish()
        }
    }
}
