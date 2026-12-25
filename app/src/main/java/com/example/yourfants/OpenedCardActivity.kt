
package com.example.yourfants

import android.os.Bundle
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.button.MaterialButton
import kotlin.math.abs

class OpenedCardActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_PLAYER_NAME = "player_name"
        const val EXTRA_PACK_NAME = "pack_name"

        const val EXTRA_ACTION_PACK_NAME = "action_pack_name"
        const val EXTRA_PACK_DESCRIPTION = "pack_description"
        const val EXTRA_TRUTH_PACK_NAME = "truth_pack_name"
        const val EXTRA_TRUTH_PACK_DESCRIPTION = "truth_pack_description"

        const val EXTRA_ACTION_TEXT = "action_text"
        const val EXTRA_DESCRIPTION = "description"
        const val EXTRA_TRUTH_TEXT = "truth_text"
        const val EXTRA_PENALTY_TEXT = "penalty_text"
        const val EXTRA_PENALTY_OPTIONS = "penalty_options"
        const val EXTRA_PENALTY_SWIPE_USED = "penalty_swipe_used"

        const val EXTRA_FORBIDDEN = "extra_forbidden"
        const val EXTRA_REQUIRED = "extra_required"
        const val EXTRA_NOTE = "extra_note"

        const val EXTRA_GAME_MODE = "game_mode"
        const val EXTRA_PENALTIES_ENABLED = "penalties_enabled"

        const val EXTRA_PLAYERS = "players"
        const val EXTRA_GENDERS = "genders"
        const val EXTRA_CURRENT_PLAYER_INDEX = "current_player_index"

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
    private var startRawX = 0f
    private var startRawY = 0f

    private var penaltyOptions = arrayListOf<String>()
    private var playerNames = arrayListOf<String>()
    private var playerGenders = arrayListOf<String>()

    private var currentPlayerIndex = 0

    private var allowPairMM = false
    private var allowPairMF = true
    private var allowPairFF = false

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

        WindowCompat.setDecorFitsSystemWindows(window, false)
        setContentView(R.layout.activity_opened_card)
        applySystemBarInsets()

        penaltySwipeUsed = intent.getBooleanExtra(
            EXTRA_PENALTY_SWIPE_USED,
            false
        )

        penaltyOptions = intent.getStringArrayListExtra(
            EXTRA_PENALTY_OPTIONS
        ) ?: arrayListOf()

        playerNames = intent.getStringArrayListExtra(
            EXTRA_PLAYERS
        ) ?: arrayListOf()

        playerGenders = intent.getStringArrayListExtra(
            EXTRA_GENDERS
        ) ?: arrayListOf()

        currentPlayerIndex = intent.getIntExtra(
            EXTRA_CURRENT_PLAYER_INDEX,
            0
        )

        allowPairMM = intent.getBooleanExtra("allow_pair_mm", false)
        allowPairMF = intent.getBooleanExtra("allow_pair_mf", true)
        allowPairFF = intent.getBooleanExtra("allow_pair_ff", false)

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

    private fun applySystemBarInsets() {
        val root = findViewById<View>(R.id.openedCardRoot)
        val content = findViewById<View>(R.id.openedCardContent)
        val baseLeft = content.paddingLeft
        val baseTop = content.paddingTop
        val baseRight = content.paddingRight
        val baseBottom = content.paddingBottom

        ViewCompat.setOnApplyWindowInsetsListener(root) { _, insets ->
            val systemBars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or
                    WindowInsetsCompat.Type.displayCutout()
            )
            content.setPadding(
                baseLeft + systemBars.left,
                baseTop + systemBars.top,
                baseRight + systemBars.right,
                baseBottom + systemBars.bottom
            )
            insets
        }
        ViewCompat.requestApplyInsets(root)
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

        // Старое название набора оставляем для режима штрафа.
        val packName = intent.getStringExtra(EXTRA_PACK_NAME).orEmpty()

        findViewById<TextView>(R.id.tvPenaltyPackName).text =
            packName.uppercase()

        // Отдельные названия и описания наборов.
        val actionPackName = intent.getStringExtra(
            EXTRA_ACTION_PACK_NAME
        ).orEmpty()

        val actionPackDescription = intent.getStringExtra(
            EXTRA_PACK_DESCRIPTION
        ).orEmpty()

        val truthPackName = intent.getStringExtra(
            EXTRA_TRUTH_PACK_NAME
        ) ?: packName

        val truthPackDescription = intent.getStringExtra(
            EXTRA_TRUTH_PACK_DESCRIPTION
        ).orEmpty()

        findViewById<TextView>(R.id.tvActionPackName).text =
            actionPackName.uppercase()

        findViewById<TextView>(R.id.tvTruthPackName).text =
            truthPackName.uppercase()

        val actionText = intent.getStringExtra(EXTRA_ACTION_TEXT).orEmpty()
        val truthText = intent.getStringExtra(EXTRA_TRUTH_TEXT).orEmpty()
        val description = intent.getStringExtra(EXTRA_DESCRIPTION).orEmpty()

        val forbidden = intent.getStringArrayListExtra(EXTRA_FORBIDDEN)
            ?: arrayListOf()

        val required = intent.getStringArrayListExtra(EXTRA_REQUIRED)
            ?: arrayListOf()

        val note = intent.getStringExtra(EXTRA_NOTE).orEmpty()

        val substitutions = CardTargetRules.createSubstitutions(
            listOf(
                actionText,
                truthText,
                description,
                actionPackDescription,
                truthPackDescription,
                forbidden.joinToString("\n"),
                required.joinToString("\n"),
                note
            ),
            currentPlayerIndex,
            playerNames,
            playerGenders,
            allowPairMM,
            allowPairMF,
            allowPairFF
        ) ?: emptyMap()

        findViewById<TextView>(R.id.tvActionTask).text =
            CardTargetRules.applySubstitutions(actionText, substitutions)

        findViewById<TextView>(R.id.tvTruthTask).text =
            CardTargetRules.applySubstitutions(truthText, substitutions)

        // Описание набора действия.
        val actionPackDescriptionView =
            findViewById<TextView>(R.id.tvActionPackDescription)

        val resolvedActionPackDescription =
            CardTargetRules.applySubstitutions(
                actionPackDescription,
                substitutions
            )

        if (resolvedActionPackDescription.isBlank()) {
            actionPackDescriptionView.visibility = View.GONE
        } else {
            actionPackDescriptionView.text = resolvedActionPackDescription
            actionPackDescriptionView.visibility = View.VISIBLE
        }

        // Описание набора правды.
        val truthPackDescriptionView =
            findViewById<TextView>(R.id.tvTruthPackDescription)

        val resolvedTruthPackDescription =
            CardTargetRules.applySubstitutions(
                truthPackDescription,
                substitutions
            )

        if (resolvedTruthPackDescription.isBlank()) {
            truthPackDescriptionView.visibility = View.GONE
        } else {
            truthPackDescriptionView.text = resolvedTruthPackDescription
            truthPackDescriptionView.visibility = View.VISIBLE
        }

        // Описание конкретной карточки действия.
        val descriptionView =
            findViewById<TextView>(R.id.tvActionDescription)

        val resolvedDescription =
            CardTargetRules.applySubstitutions(description, substitutions)

        if (resolvedDescription.isBlank()) {
            descriptionView.visibility = View.GONE
        } else {
            descriptionView.text = resolvedDescription
            descriptionView.visibility = View.VISIBLE
        }

        val resolvedForbidden = forbidden.map {
            CardTargetRules.applySubstitutions(it, substitutions)
        }.filter { it.isNotBlank() }
        val resolvedRequired = required.map {
            CardTargetRules.applySubstitutions(it, substitutions)
        }.filter { it.isNotBlank() }
        val resolvedNote = CardTargetRules.applySubstitutions(note, substitutions)

        bindOptionalCardDetail(
            R.id.labelActionForbidden,
            R.id.tvActionForbidden,
            R.id.dividerActionForbidden,
            resolvedForbidden.joinToString(" • ")
        )
        bindOptionalCardDetail(
            R.id.labelActionRequired,
            R.id.tvActionRequired,
            R.id.dividerActionRequired,
            resolvedRequired.joinToString(" • ")
        )
        bindOptionalCardDetail(
            R.id.labelActionNote,
            R.id.tvActionNote,
            R.id.dividerActionNote,
            resolvedNote
        )
        findViewById<View>(R.id.dividerActionDetails).visibility =
            if (resolvedForbidden.isNotEmpty() || resolvedRequired.isNotEmpty() ||
                resolvedNote.isNotBlank()
            ) View.VISIBLE else View.GONE

        findViewById<TextView>(R.id.tvPenaltyTask).text =
            intent.getStringExtra(EXTRA_PENALTY_TEXT).orEmpty()
    }

    private fun bindOptionalCardDetail(
        labelId: Int,
        valueId: Int,
        dividerId: Int,
        value: String
    ) {
        val visible = value.isNotBlank()
        findViewById<View>(labelId).visibility =
            if (visible) View.VISIBLE else View.GONE
        findViewById<TextView>(valueId).apply {
            text = value
            visibility = if (visible) View.VISIBLE else View.GONE
        }
        findViewById<View>(dividerId).visibility =
            if (visible) View.VISIBLE else View.GONE
    }

    private fun setupButtons() {
        btnCompleteAction.setOnClickListener {
            finishWithResult(OUTCOME_ACTION)
        }

        btnRefuseAction.setOnClickListener {
            handleRefusal()
        }

        btnAnswer.setOnClickListener {
            finishWithResult(OUTCOME_ANSWER)
        }

        btnRefuse.setOnClickListener {
            handleRefusal()
        }

        btnPenaltyComplete.setOnClickListener {
            finishWithResult(OUTCOME_PASS)
        }
    }

    private fun handleRefusal() {
        if (penaltiesEnabled) {
            showRandomPenalty()
        } else {
            finishWithResult(OUTCOME_PASS)
        }
    }

    private fun showRandomPenalty() {
        val eligiblePenalties = penaltyOptions.filter { text ->
            CardTargetRules.isEligibleForPlayer(
                text,
                currentPlayerIndex,
                playerNames,
                playerGenders,
                allowPairMM,
                allowPairMF,
                allowPairFF
            )
        }

        val penaltyText = eligiblePenalties.randomOrNull()
            ?: intent.getStringExtra(EXTRA_PENALTY_TEXT).orEmpty()

        if (
            penaltyText.isBlank() ||
            !CardTargetRules.isEligibleForPlayer(
                penaltyText,
                currentPlayerIndex,
                playerNames,
                playerGenders,
                allowPairMM,
                allowPairMF,
                allowPairFF
            )
        ) {
            finishWithResult(OUTCOME_PASS)
            return
        }

        val substitutions = CardTargetRules.createSubstitutions(
            listOf(penaltyText),
            currentPlayerIndex,
            playerNames,
            playerGenders,
            allowPairMM,
            allowPairMF,
            allowPairFF
        ) ?: emptyMap()

        findViewById<TextView>(R.id.tvPenaltyTask).text =
            CardTargetRules.applySubstitutions(
                penaltyText,
                substitutions
            )

        showMode(Mode.PENALTY)
    }

    private fun setupSwipe() {
        cardContent.setOnClickListener {
            // Обработка обычного нажатия для доступности.
        }

        cardContent.setOnTouchListener { view, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    startX = event.x
                    startY = event.y
                    startRawX = event.rawX
                    startRawY = event.rawY
                    true
                }

                MotionEvent.ACTION_MOVE -> {
                    if (!modeTransitionRunning) {
                        val deltaX = event.rawX - startRawX
                        val deltaY = event.rawY - startRawY

                        // Карточка следует за пальцем только при горизонтальном жесте.
                        if (abs(deltaX) > abs(deltaY) * 1.1f) {
                            val maxDrag = view.width.coerceAtLeast(1) * 0.9f
                            view.translationX = deltaX.coerceIn(-maxDrag, maxDrag)
                            view.alpha = 1f - (abs(view.translationX) /
                                view.width.coerceAtLeast(1).toFloat()) * 0.25f
                        }
                    }
                    true
                }

                MotionEvent.ACTION_UP -> {
                    val deltaX = event.rawX - startRawX
                    val deltaY = event.rawY - startRawY

                    val density = view.resources.displayMetrics.density
                    val minSwipeDistance = maxOf(
                        36f * density,
                        view.width * 0.10f,
                        ViewConfiguration.get(view.context).scaledTouchSlop * 2f
                    )
                    val isSwipe =
                        abs(deltaX) >= minSwipeDistance &&
                            abs(deltaX) > abs(deltaY) * 1.2f

                    if (isSwipe) {
                        handleSwipe(deltaX)
                    } else {
                        animateSwipeReturn(if (deltaX >= 0f) 1 else -1)
                    }

                    true
                }

                MotionEvent.ACTION_CANCEL -> {
                    animateSwipeReturn(if (view.translationX >= 0f) 1 else -1)
                    true
                }

                else -> true
            }
        }
    }

    private var modeTransitionRunning = false

    private fun handleSwipe(deltaX: Float) {
        if (gameMode != "both" || modeTransitionRunning) return

        when (currentMode) {
            Mode.ACTION -> {
                if (deltaX < 0) {
                    animateModeChange(Mode.TRUTH, -1)
                } else {
                    animateSwipeReturn(1)
                }
            }

            Mode.TRUTH -> {
                if (deltaX > 0) {
                    animateModeChange(Mode.ACTION, 1)
                } else {
                    animateSwipeReturn(-1)
                }
            }

            Mode.PENALTY -> {
                if (!penaltySwipeUsed) {
                    penaltySwipeUsed = true
                    animateModeChange(
                        if (deltaX > 0) Mode.ACTION else Mode.TRUTH,
                        if (deltaX > 0) 1 else -1
                    )
                } else {
                    animateSwipeReturn(if (deltaX > 0) 1 else -1)
                }
            }
        }
    }

    private fun animateSwipeReturn(direction: Int) {
        if (modeTransitionRunning) return
        modeTransitionRunning = true
        cardContent.animate()
            .translationX(0f)
            .alpha(1f)
            .setDuration(190)
            .setInterpolator(android.view.animation.DecelerateInterpolator())
            .withEndAction { modeTransitionRunning = false }
            .start()
    }

    private fun animateModeChange(mode: Mode, direction: Int) {
        if (modeTransitionRunning) return
        modeTransitionRunning = true
        val distance = cardContent.width.coerceAtLeast(1).toFloat()
        val outgoing = if (direction < 0) -distance else distance

        cardContent.animate()
            .translationX(outgoing)
            .alpha(0.35f)
            .setDuration(150)
            .setInterpolator(android.view.animation.AccelerateInterpolator())
            .withEndAction {
                showMode(mode)
                cardContent.translationX = -outgoing * 0.28f
                cardContent.alpha = 0.35f
                cardContent.animate()
                    .translationX(0f)
                    .alpha(1f)
                    .setDuration(230)
                    .setInterpolator(android.view.animation.DecelerateInterpolator())
                    .withEndAction { modeTransitionRunning = false }
                    .start()
            }
            .start()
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
