package com.example.yourfants

import android.content.Intent
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.android.material.card.MaterialCardView
import android.view.ViewGroup

class GameResultsActivity : AppCompatActivity() {

    private val textColor = 0xFFFFFFFF.toInt()
    private val accentColor = 0xFFD8C8FF.toInt()
    private val secondaryColor = 0xFFB9A5E8.toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge()
        setContentView(R.layout.activity_game_results)

        val root = findViewById<View>(R.id.resultsRoot)

        // Анимация салюта поверх элементов экрана
        val fireworksView = FireworksView(this).apply {
            isClickable = false
            isFocusable = false
        }

        (root as ViewGroup).addView(
            fireworksView,
            ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )

        fireworksView.bringToFront()
        fireworksView.start()

        val horizontalPadding = (20 * resources.displayMetrics.density).toInt()

        ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())

            view.setPadding(
                horizontalPadding + systemBars.left,
                systemBars.top,
                horizontalPadding + systemBars.right,
                systemBars.bottom
            )

            insets
        }

        val names = intent.getStringArrayListExtra(
            "result_player_names"
        ) ?: arrayListOf()

        val scores = intent.getIntegerArrayListExtra(
            "result_player_scores"
        ) ?: arrayListOf()

        val opened = intent.getIntegerArrayListExtra(
            "result_player_opened"
        ) ?: arrayListOf()

        val actions = intent.getIntegerArrayListExtra(
            "result_player_actions"
        ) ?: arrayListOf()

        val truths = intent.getIntegerArrayListExtra(
            "result_player_truths"
        ) ?: arrayListOf()

        val refusals = intent.getIntegerArrayListExtra(
            "result_player_refusals"
        ) ?: arrayListOf()

        val gameMode = intent.getStringExtra("result_game_mode") ?: "both"

        val totalTurns = intent.getIntExtra("result_total_turns", 0)
        val totalCards = intent.getIntExtra("result_total_cards", 0)
        val usedCards = intent.getIntExtra("result_total_used_cards", 0)
        val remainingCards = intent.getIntExtra("result_remaining_cards", 0)
        val totalRefusals = refusals.sum()

        val container = findViewById<LinearLayout>(
            R.id.layoutPlayerResults
        )

        // Общая статистика партии
        container.addView(
            createSummaryCard(
                totalTurns,
                totalCards,
                usedCards,
                remainingCards,
                totalRefusals
            )
        )

        // Статистика каждого игрока
        names.forEachIndexed { index, name ->

            container.addView(
                createPlayerCard(
                    name = name,
                    score = scores.getOrElse(index) { 0 },
                    opened = opened.getOrElse(index) { 0 },
                    actions = actions.getOrElse(index) { 0 },
                    truths = truths.getOrElse(index) { 0 },
                    refusals = refusals.getOrElse(index) { 0 },
                    gameMode = gameMode
                )
            )
        }

        findViewById<View>(R.id.btnResultsHome).setOnClickListener {
            val homeIntent = Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP
            }

            startActivity(homeIntent)
            finish()
        }
    }

    private fun createSummaryCard(
        totalTurns: Int,
        totalCards: Int,
        usedCards: Int,
        remainingCards: Int,
        totalRefusals: Int
    ): MaterialCardView {

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(16), dp(18), dp(16))
        }

        addText(
            content,
            "СТАТИСТИКА ПАРТИИ",
            13f,
            accentColor,
            true
        )

        addText(
            content,
            "Всего ходов: $totalTurns",
            15f,
            textColor
        )

        addText(
            content,
            "Использовано карточек: $usedCards из $totalCards",
            15f,
            textColor
        )

        addText(
            content,
            "Отказов: $totalRefusals",
            15f,
            textColor
        )

        addText(
            content,
            "Осталось карточек: $remainingCards",
            15f,
            secondaryColor
        )

        return createCard(content)
    }

    private fun createPlayerCard(
        name: String,
        score: Int,
        opened: Int,
        actions: Int,
        truths: Int,
        refusals: Int,
        gameMode: String
    ): MaterialCardView {

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(16), dp(18), dp(16))
        }

        addText(
            content,
            name,
            19f,
            accentColor,
            true
        )

        addText(
            content,
            "$score очков",
            17f,
            textColor,
            true
        )

        addDivider(content)

        addText(
            content,
            "Всего ходов: $opened",
            14f,
            textColor
        )

        addText(
            content,
            "Использовано карточек: ${actions + truths}",
            14f,
            textColor
        )

        if (gameMode != "truth") {
            addText(
                content,
                "Действий: $actions",
                14f,
                secondaryColor
            )
        }

        if (gameMode != "action") {
            addText(
                content,
                "Правд: $truths",
                14f,
                secondaryColor
            )
        }

        addText(
            content,
            "Отказов: $refusals",
            14f,
            secondaryColor
        )

        return createCard(content)
    }

    private fun createCard(content: LinearLayout): MaterialCardView {

        return MaterialCardView(this).apply {
            radius = dp(22).toFloat()
            cardElevation = 0f
            setCardBackgroundColor(0xFF29263D.toInt())
            strokeWidth = dp(1)
            strokeColor = 0x55C7B5FF.toInt()

            addView(
                content,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
            )

            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(12)
            }
        }
    }

    private fun addText(
        parent: LinearLayout,
        value: String,
        size: Float,
        color: Int,
        bold: Boolean = false
    ) {

        val textView = TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color)
            gravity = Gravity.START

            if (bold) {
                setTypeface(typeface, android.graphics.Typeface.BOLD)
            }

            setPadding(0, dp(3), 0, dp(3))
        }

        parent.addView(
            textView,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )
    }

    private fun addDivider(parent: LinearLayout) {

        val divider = View(this).apply {
            setBackgroundColor(0x447D719E.toInt())
        }

        parent.addView(
            divider,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(1)
            ).apply {
                topMargin = dp(9)
                bottomMargin = dp(9)
            }
        )
    }

    private fun dp(value: Int): Int {
        return (value * resources.displayMetrics.density).toInt()
    }
}
