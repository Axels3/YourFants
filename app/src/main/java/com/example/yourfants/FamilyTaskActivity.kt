package com.example.yourfants

import android.content.Intent
import android.os.Bundle
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.View
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import kotlin.math.abs

class FamilyTaskActivity : AppCompatActivity() {
    companion object {
        const val EXTRA_OUTCOME = "family_task_outcome"
        const val EXTRA_SELECTED_TASK_ID = "family_selected_task_id"
        const val OUTCOME_GUESSED = "guessed"
        const val OUTCOME_SKIP = "skip"
    }

    private lateinit var taskIds: ArrayList<String>
    private lateinit var taskTexts: ArrayList<String>
    private lateinit var taskInstructions: ArrayList<String>
    private lateinit var taskForbidden: ArrayList<String>
    private lateinit var taskRequired: ArrayList<String>
    private var currentIndex = 0
    private var gameId = "crocodile"
    private var cardId = ""
    private lateinit var tvInstruction: TextView
    private lateinit var tvTask: TextView
    private lateinit var tvForbidden: TextView
    private lateinit var tvRequired: TextView
    private lateinit var tvForbiddenLabel: TextView
    private lateinit var tvRequiredLabel: TextView
    private lateinit var tvVariant: TextView
    private lateinit var tvSwipeHint: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_family_task)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }

        gameId = intent.getStringExtra("game_id") ?: "crocodile"
        cardId = intent.getStringExtra("card_id").orEmpty()
        taskIds = intent.getStringArrayListExtra("task_ids") ?: arrayListOf()
        taskTexts = intent.getStringArrayListExtra("task_texts") ?: arrayListOf()
        taskInstructions = intent.getStringArrayListExtra("task_instructions") ?: arrayListOf()
        taskForbidden = intent.getStringArrayListExtra("task_forbidden") ?: arrayListOf()
        taskRequired = intent.getStringArrayListExtra("task_required") ?: arrayListOf()
        if (taskIds.isEmpty() || taskIds.size != taskTexts.size) {
            finish()
            return
        }

        val stateKey = "${gameId}_${cardId}"
        currentIndex = getSharedPreferences("FamilyTaskState", MODE_PRIVATE)
            .getInt(stateKey, intent.getIntExtra("initial_index", 0))
            .coerceIn(0, taskIds.lastIndex)

        findViewById<TextView>(R.id.tvCurrentPlayer).text =
            "Ход игрока: ${intent.getStringExtra("player_name").orEmpty()}"
        tvInstruction = findViewById(R.id.tvInstruction)
        tvTask = findViewById(R.id.tvTask)
        tvForbidden = findViewById(R.id.tvForbidden)
        tvRequired = findViewById(R.id.tvRequired)
        tvForbiddenLabel = findViewById(R.id.tvForbiddenLabel)
        tvRequiredLabel = findViewById(R.id.tvRequiredLabel)
        tvVariant = findViewById(R.id.tvVariantIndicator)
        tvSwipeHint = findViewById(R.id.tvSwipeHint)
        findViewById<View>(R.id.btnBack).setOnClickListener { finish() }
        findViewById<View>(R.id.btnGuessed).setOnClickListener { finishWithOutcome(OUTCOME_GUESSED) }
        findViewById<View>(R.id.btnSkip).setOnClickListener { finishWithOutcome(OUTCOME_SKIP) }

        val detector = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onDown(event: MotionEvent): Boolean = true
            override fun onFling(first: MotionEvent?, second: MotionEvent, velocityX: Float, velocityY: Float): Boolean {
                val start = first ?: return false
                val dx = second.x - start.x
                val dy = second.y - start.y
                if (abs(dx) < dp(55) || abs(dx) < abs(dy) * 1.2f) return false
                if (taskIds.size > 1) {
                    currentIndex = if (dx < 0) (currentIndex + 1) % taskIds.size
                    else (currentIndex - 1 + taskIds.size) % taskIds.size
                    persistIndex()
                    renderTask()
                }
                return true
            }
        })
        findViewById<View>(R.id.taskCard).setOnTouchListener { _, event -> detector.onTouchEvent(event) }
        renderTask()
    }

    private fun renderTask() {
        tvInstruction.text = taskInstructions.getOrNull(currentIndex).orEmpty().trim()
        tvInstruction.visibility = if (tvInstruction.text.isBlank()) View.GONE else View.VISIBLE
        tvTask.text = taskTexts[currentIndex]
        val forbidden = taskForbidden.getOrNull(currentIndex).orEmpty().trim()
        val required = taskRequired.getOrNull(currentIndex).orEmpty().trim()
        tvForbidden.text = forbidden
        tvRequired.text = required
        tvForbidden.visibility = if (forbidden.isBlank()) View.GONE else View.VISIBLE
        tvForbiddenLabel.visibility = if (forbidden.isBlank()) View.GONE else View.VISIBLE
        tvRequired.visibility = if (required.isBlank()) View.GONE else View.VISIBLE
        tvRequiredLabel.visibility = if (required.isBlank()) View.GONE else View.VISIBLE
        tvVariant.text = "Вариант ${currentIndex + 1} из ${taskIds.size}"
        tvSwipeHint.visibility = if (taskIds.size > 1) View.VISIBLE else View.GONE
    }

    private fun persistIndex() {
        getSharedPreferences("FamilyTaskState", MODE_PRIVATE).edit()
            .putInt("${gameId}_${cardId}", currentIndex).apply()
    }

    private fun finishWithOutcome(outcome: String) {
        setResult(RESULT_OK, Intent().apply {
            putExtra(EXTRA_OUTCOME, outcome)
            putExtra(EXTRA_SELECTED_TASK_ID, taskIds[currentIndex])
        })
        getSharedPreferences("FamilyTaskState", MODE_PRIVATE).edit()
            .remove("${gameId}_${cardId}").apply()
        finish()
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}