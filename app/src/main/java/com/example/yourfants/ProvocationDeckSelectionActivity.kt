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
        findViewById<MaterialButton>(R.id.btnContinue).apply { text = "Настроить этапы"; setOnClickListener { continueToBoard() } }
        renderStages()
        updateStatus()
    }

    private fun renderStages() {
        content.removeAllViews()
        ProvocationCardPackLoader.stages.forEach { stage ->
            val stageCheck = CheckBox(this).apply {
                text = stageTitles.getValue(stage)
                textSize = 17f
                setTypeface(typeface, android.graphics.Typeface.BOLD)
                setTextColor(0xFFEDE6FF.toInt())
                buttonTintList = android.content.res.ColorStateList.valueOf(0xFFC9B5FF.toInt())
                isChecked = stage in selection.stages
                setPadding(dp(14), dp(12), dp(14), dp(12))
                background = getDrawable(R.drawable.bg_player_row)
            }
            content.addView(stageCheck, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(12) })
            stageCheck.setOnCheckedChangeListener { _, checked ->
                if (checked) selection.stages.add(stage) else selection.stages.remove(stage)
                updateStatus()
            }
        }
    }

    private fun updateStatus() {
        val problem = validationMessage()
        status.text = problem ?: "Выбери этапы, которые войдут в партию. Колоды и параметры каждого этапа настраиваются отдельно."
        status.setTextColor(if (problem == null) 0xFFAAA2BC.toInt() else 0xFFFFB4AB.toInt())
        val button = findViewById<MaterialButton>(R.id.btnContinue)
        button.isEnabled = problem == null
        button.alpha = if (problem == null) 1f else 0.45f
    }

    private fun validationMessage(): String? {
        if (selection.stages.isEmpty()) return "Выбери хотя бы один этап."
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
        startActivity(Intent(this, ProvocationBoardSetupActivity::class.java).putExtra("stage_index", 0))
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
