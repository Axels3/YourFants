package com.example.yourfants

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.android.material.button.MaterialButton

class ProvocationDeckSelectionActivity : AppCompatActivity() {
    private lateinit var loadResult: ProvocationCardPackLoader.LoadResult
    private lateinit var selection: ProvocationDeckSelectionStore.Selection
    private lateinit var content: LinearLayout
    private lateinit var status: TextView
    private var male: ProvocationPlayerProfileStore.Profile? = null
    private var female: ProvocationPlayerProfileStore.Profile? = null
    private val stageTitles = mapOf(
        "acquaintance" to "Знакомство", "seduction" to "Соблазнение",
        "foreplay" to "Прелюдия", "edge" to "На грани", "finale" to "Финал"
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_provocation_decks)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
        male = ProvocationPlayerProfileStore.load(this, "M")
        female = ProvocationPlayerProfileStore.load(this, "F")
        if (male == null || female == null) {
            Toast.makeText(this, "Сначала настрой профили обоих участников", Toast.LENGTH_LONG).show()
            finish()
            return
        }
        loadResult = ProvocationCardPackLoader.load(this)
        selection = ProvocationDeckSelectionStore.load(this, loadResult.decks)
        content = findViewById(R.id.stagesContainer)
        status = findViewById(R.id.selectionStatus)
        findViewById<View>(R.id.btnBack).setOnClickListener { finish() }
        findViewById<MaterialButton>(R.id.btnContinue).setOnClickListener { continueToBoard() }
        renderStages()
        updateStatus()
    }

    private fun renderStages() {
        content.removeAllViews()
        ProvocationCardPackLoader.stages.forEach { stage ->
            val section = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(16), dp(12), dp(16), dp(12))
                background = getDrawable(R.drawable.bg_player_row)
            }
            content.addView(section, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(14) })

            val stageCheck = CheckBox(this).apply {
                text = stageTitles.getValue(stage)
                textSize = 17f
                setTypeface(typeface, android.graphics.Typeface.BOLD)
                setTextColor(0xFFEDE6FF.toInt())
                buttonTintList = android.content.res.ColorStateList.valueOf(0xFFC9B5FF.toInt())
                isChecked = stage in selection.stages
            }
            section.addView(stageCheck)
            val deckList = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(28), dp(4), 0, 0)
            }
            section.addView(deckList)
            val decks = loadResult.decks.filter { it.stage == stage }.sortedBy { it.name }
            if (decks.isEmpty()) {
                deckList.addView(makeText("Пока нет доступных колод", 13f, false, 0xFF8F879F.toInt()))
            } else {
                decks.forEach { deck ->
                    val deckCheck = CheckBox(this).apply {
                        text = deck.name
                        textSize = 14f
                        setTextColor(0xFFD8D0E8.toInt())
                        buttonTintList = android.content.res.ColorStateList.valueOf(0xFFC9B5FF.toInt())
                        isChecked = selection.decksByStage[stage]?.contains(deck.name) == true
                    }
                    deckList.addView(deckCheck)
                    deckCheck.setOnCheckedChangeListener { _, checked ->
                        val set = selection.decksByStage.getOrPut(stage) { mutableSetOf() }
                        if (checked) set.add(deck.name) else set.remove(deck.name)
                        updateStatus()
                    }
                }
            }
            stageCheck.setOnCheckedChangeListener { _, checked ->
                if (checked) selection.stages.add(stage) else selection.stages.remove(stage)
                updateStatus()
            }
        }
    }

    private fun updateStatus() {
        val problem = validationMessage()
        val counts = selection.stages.sortedBy { ProvocationCardPackLoader.stages.indexOf(it) }.map { stage ->
            val names = selection.decksByStage[stage].orEmpty()
            val cards = loadResult.decks.filter { it.stage == stage && it.name in names }.flatMap { it.cards }
            val count = if (male != null && female != null) {
                ProvocationCardEligibility.countEligibleForPair(cards, male!!, female!!)
            } else 0
            stageTitles.getValue(stage) + ": " + count
        }
        status.text = problem ?: if (counts.isEmpty()) {
            "Выбери этапы и колоды, которые войдут в партию."
        } else {
            "Доступно карточек по этапам: " + counts.joinToString(" · ")
        }
        status.setTextColor(if (problem == null) 0xFFAAA2BC.toInt() else 0xFFFFB4AB.toInt())
        val button = findViewById<MaterialButton>(R.id.btnContinue)
        button.isEnabled = problem == null
        button.alpha = if (problem == null) 1f else 0.45f
    }

    private fun validationMessage(): String? {
        if (selection.stages.isEmpty()) return "Выбери хотя бы один этап."
        val manProfile = male ?: return "Не найден профиль мужчины."
        val womanProfile = female ?: return "Не найден профиль женщины."
        for (stage in ProvocationCardPackLoader.stages.filter { it in selection.stages }) {
            val selectedNames = selection.decksByStage[stage].orEmpty()
            val decks = loadResult.decks.filter { it.stage == stage && it.name in selectedNames }
            if (decks.isEmpty()) return "В этапе «" + stageTitles.getValue(stage) + "» включи хотя бы одну колоду."
            val cards = decks.flatMap { it.cards }
            val eligible = ProvocationCardEligibility.countEligible(cards, manProfile, womanProfile)
            if (eligible < 9) return "В этапе «" + stageTitles.getValue(stage) + "» недостаточно подходящих карточек. Нужно не менее 9."
        }
        return null
    }

    private fun continueToBoard() {
        val problem = validationMessage()
        if (problem != null) {
            updateStatus()
            Toast.makeText(this, problem, Toast.LENGTH_LONG).show()
            return
        }
        ProvocationDeckSelectionStore.save(this, selection, loadResult.decks)
        startActivity(Intent(this, ProvocationBoardSetupActivity::class.java))
    }

    private fun makeText(value: String, size: Float, bold: Boolean, color: Int) =
        TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color)
            if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
        }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
