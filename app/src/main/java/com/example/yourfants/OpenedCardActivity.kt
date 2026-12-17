package com.example.yourfants

import android.os.Bundle
import android.view.MotionEvent
import android.view.View
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.button.MaterialButton
import kotlin.math.abs

class OpenedCardActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_PLAYER_NAME = "player_name"
        const val EXTRA_PACK_NAME = "pack_name"
        const val EXTRA_ACTION_TEXT = "action_text"
        const val EXTRA_DESCRIPTION = "description"
        const val EXTRA_TRUTH_TEXT = "truth_text"
        const val EXTRA_PENALTY_TEXT = "penalty_text"
        const val EXTRA_PENALTY_OPTIONS = "penalty_options"
        const val EXTRA_PENALTY_SWIPE_USED = "penalty_swipe_used"

        const val EXTRA_GAME_MODE = "game_mode"
        const val EXTRA_PENALTIES_ENABLED = "penalties_enabled"

        const val RESULT_OUTCOME = "outcome"
        const val RESULT_PENALTY_SWIPE_USED = "penalty_swipe_used"

        const val OUTCOME_ACTION = "action"
        const val OUTCOME_ANSWER = "answer"
        const val OUTCOME_PASS = "pass"
    }

    private enum class Mode {
        ACTION, TRUTH, PENALTY
    }

    private var currentMode = Mode.ACTION
    private var penaltySwipeUsed = false

    private var gameMode = "both"
    private var penaltiesEnabled = true

    private var startX = 0f
    private var startY = 0f

    private var penaltyOptions = arrayListOf<String>()

    private lateinit var cardContent: View

    private lateinit var layoutAction: View
    private lateinit var layoutTruth: View
    private lateinit var layoutPenalty: View

    private lateinit var layoutActionButtons: View
    private lateinit var layoutTruthButtons: View

    private lateinit var btnCompleteAction: MaterialButton
    private lateinit var btnRefuseAction: MaterialButton
    private lateinit var btnAnswer: MaterialButton
    private lateinit var btnRefuse: MaterialButton
    private lateinit var btnPenaltyComplete: MaterialButton

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_opened_card)

        penaltySwipeUsed = intent.getBooleanExtra(
            EXTRA_PENALTY_SWIPE_USED,
            false
        )

        penaltyOptions = intent.getStringArrayListExtra(
            EXTRA_PENALTY_OPTIONS
        ) ?: arrayListOf()

        gameMode = intent.getStringExtra(EXTRA_GAME_MODE) ?: "both"

        penaltiesEnabled = intent.getBooleanExtra(
            EXTRA_PENALTIES_ENABLED,
            true
        )

        bindViews()
        fillCardData()
        setupButtons()
        setupSwipe()

        when (gameMode) {
            "truth" -> showMode(Mode.TRUTH)
            "action" -> showMode(Mode.ACTION)
            else -> showMode(Mode.ACTION)
        }
    }

    private fun bindViews() {
        cardContent = findViewById(R.id.cardContent)

        layoutAction = findViewById(R.id.layoutAction)
        layoutTruth = findViewById(R.id.layoutTruth)
        layoutPenalty = findViewById(R.id.layoutPenalty)

        layoutActionButtons = findViewById(R.id.layoutActionButtons)
        layoutTruthButtons = findViewById(R.id.layoutTruthButtons)

        btnCompleteAction = findViewById(R.id.btnCompleteAction)
        btnRefuseAction = findViewById(R.id.btnRefuseAction)
        btnAnswer = findViewById(R.id.btnAnswer)
        btnRefuse = findViewById(R.id.btnRefuse)
        btnPenaltyComplete = findViewById(R.id.btnPenaltyComplete)
    }

    private fun fillCardData() {
        findViewById<TextView>(R.id.tvCurrentPlayer).text =
            intent.getStringExtra(EXTRA_PLAYER_NAME).orEmpty()

        val packName = intent.getStringExtra(EXTRA_PACK_NAME).orEmpty()

        findViewById<TextView>(R.id.tvActionPackName).text =
            packName.uppercase()

        findViewById<TextView>(R.id.tvTruthPackName).text =
            packName.uppercase()

        findViewById<TextView>(R.id.tvPenaltyPackName).text =
            packName.uppercase()

        findViewById<TextView>(R.id.tvActionTask).text =
            intent.getStringExtra(EXTRA_ACTION_TEXT).orEmpty()

        val description = intent.getStringExtra(EXTRA_DESCRIPTION).orEmpty()
        val descriptionView =
            findViewById<TextView>(R.id.tvActionDescription)

        if (description.isBlank()) {
            descriptionView.visibility = View.GONE
        } else {
            descriptionView.text = description
            descriptionView.visibility = View.VISIBLE
        }

        findViewById<TextView>(R.id.tvTruthTask).text =
            intent.getStringExtra(EXTRA_TRUTH_TEXT).orEmpty()

        findViewById<TextView>(R.id.tvPenaltyTask).text =
            intent.getStringExtra(EXTRA_PENALTY_TEXT).orEmpty()
    }

    private fun setupButtons() {

        // Действие выполнено
        btnCompleteAction.setOnClickListener {
            finishWithResult(OUTCOME_ACTION)
        }

        // Отказ от действия
        btnRefuseAction.setOnClickListener {
            handleRefusal()
        }

        // На вопрос отвечено
        btnAnswer.setOnClickListener {
            finishWithResult(OUTCOME_ANSWER)
        }

        // Отказ от ответа
        btnRefuse.setOnClickListener {
            handleRefusal()
        }

        // Штраф выполнен
        btnPenaltyComplete.setOnClickListener {
            finishWithResult(OUTCOME_PASS)
        }
    }

    // Общая логика отказа от действия или вопроса
    private fun handleRefusal() {
        if (penaltiesEnabled) {
            showRandomPenalty()
        } else {
            finishWithResult(OUTCOME_PASS)
        }
    }

    // Штраф выбирается в момент отказа
    private fun showRandomPenalty() {
        val penaltyText = penaltyOptions.randomOrNull()
            ?: intent.getStringExtra(EXTRA_PENALTY_TEXT).orEmpty()

        if (penaltyText.isBlank()) {
            finishWithResult(OUTCOME_PASS)
            return
        }

        findViewById<TextView>(R.id.tvPenaltyTask).text = penaltyText

        showMode(Mode.PENALTY)
    }

    private fun setupSwipe() {
        cardContent.setOnTouchListener { _, event ->

            when (event.action) {

                MotionEvent.ACTION_DOWN -> {
                    startX = event.x
                    startY = event.y
                    true
                }

                MotionEvent.ACTION_UP -> {
                    val deltaX = event.x - startX
                    val deltaY = event.y - startY

                    if (
                        abs(deltaX) > 90 &&
                        abs(deltaX) > abs(deltaY) * 1.3f
                    ) {
                        handleSwipe(deltaX)
                    }

                    true
                }

                else -> true
            }
        }
    }

    private fun handleSwipe(deltaX: Float) {

        // В режимах «Правда» и «Действие»
        // переход между сторонами карточки запрещён
        if (gameMode != "both") return

        when (currentMode) {

            Mode.ACTION -> {
                if (deltaX < 0) {
                    showMode(Mode.TRUTH)
                }
            }

            Mode.TRUTH -> {
                if (deltaX > 0) {
                    showMode(Mode.ACTION)
                }
            }

            Mode.PENALTY -> {
                if (!penaltySwipeUsed) {
                    penaltySwipeUsed = true

                    if (deltaX > 0) {
                        showMode(Mode.ACTION)
                    } else {
                        showMode(Mode.TRUTH)
                    }
                }
            }
        }
    }

    private fun showMode(mode: Mode) {
        currentMode = mode

        layoutAction.visibility =
            if (mode == Mode.ACTION) View.VISIBLE else View.GONE

        layoutTruth.visibility =
            if (mode == Mode.TRUTH) View.VISIBLE else View.GONE

        layoutPenalty.visibility =
            if (mode == Mode.PENALTY) View.VISIBLE else View.GONE

        layoutActionButtons.visibility =
            if (mode == Mode.ACTION) View.VISIBLE else View.GONE

        layoutTruthButtons.visibility =
            if (mode == Mode.TRUTH) View.VISIBLE else View.GONE

        btnPenaltyComplete.visibility =
            if (mode == Mode.PENALTY) View.VISIBLE else View.GONE
    }

    private fun finishWithResult(outcome: String) {
        setResult(
            RESULT_OK,
            intent.apply {
                putExtra(RESULT_OUTCOME, outcome)
                putExtra(
                    RESULT_PENALTY_SWIPE_USED,
                    penaltySwipeUsed
                )
            }
        )

        finish()
    }
}
