package com.example.yourfants

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.android.material.card.MaterialCardView

class FamilyGameResultsActivity : AppCompatActivity() {
    private var gameId = "crocodile"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_family_game_results)

        val root = findViewById<ViewGroup>(R.id.main)
        ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(view.paddingLeft, bars.top, view.paddingRight, bars.bottom)
            insets
        }

        // Тот же салют, что и на итоговом экране «Вечеринки».
        FireworksView(this).apply {
            isClickable = false
            isFocusable = false
        }.also { fireworks ->
            root.addView(
                fireworks,
                ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            )
            fireworks.bringToFront()
            fireworks.start()
        }

        gameId = intent.getStringExtra("game_id") ?: "crocodile"
        val title = when (gameId) {
            "crocodile" -> "Крокодил"
            "elias" -> "Элиас"
            "equivoki" -> "Экивоки"
            "fants" -> "Фанты"
            else -> "Игра"
        }
        val used = intent.getIntExtra("used_count", 0)
        val total = intent.getIntExtra("game_card_count", 0)
        val names = intent.getStringArrayListExtra("result_player_names") ?: arrayListOf()
        val scores = intent.getIntegerArrayListExtra("result_player_scores") ?: arrayListOf()
        val main = intent.getIntegerArrayListExtra("result_player_main") ?: arrayListOf()
        val alternative = intent.getIntegerArrayListExtra("result_player_alternative") ?: arrayListOf()
        val skipped = intent.getIntegerArrayListExtra("result_player_skipped") ?: arrayListOf()

        findViewById<TextView>(R.id.tvResultsGameTitle).text = title
        findViewById<TextView>(R.id.tvResultsSummary).text =
            "Угадано заданий: $used из $total\nОсновное — 5 очков · альтернатива — 3 · пропуск — 0"

        val playersContainer = findViewById<LinearLayout>(R.id.layoutFamilyPlayerResults)
        names.forEachIndexed { index, name ->
            playersContainer.addView(
                createPlayerCard(
                    name = name,
                    score = scores.getOrElse(index) { 0 },
                    mainCount = main.getOrElse(index) { 0 },
                    alternativeCount = alternative.getOrElse(index) { 0 },
                    skippedCount = skipped.getOrElse(index) { 0 }
                )
            )
        }
        if (names.isEmpty()) {
            playersContainer.addView(makeText("Статистика игроков недоступна", 15f, 0xFFD0C7E5.toInt()))
        }

        findViewById<View>(R.id.btnNewFamilyGame).setOnClickListener {
            startActivity(Intent(this, GameSetupActivity::class.java).apply {
                putExtra("category_id", "games")
                putExtra("game_id", gameId)
            })
            finish()
        }
        findViewById<View>(R.id.btnFamilyGamesMenu).setOnClickListener {
            startActivity(Intent(this, GameSelectionActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_CLEAR_TOP
            })
            finish()
        }
    }

    private fun createPlayerCard(
        name: String,
        score: Int,
        mainCount: Int,
        alternativeCount: Int,
        skippedCount: Int
    ): MaterialCardView {
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(15), dp(18), dp(15))
        }
        content.addView(makeText(name, 19f, 0xFFD8C8FF.toInt(), true))
        content.addView(makeText("$score очков", 18f, Color.WHITE, true))
        content.addView(makeText("Основные задания: $mainCount × 5", 14f, 0xFFD0C7E5.toInt()))
        content.addView(makeText("Альтернативные: $alternativeCount × 3", 14f, 0xFFD0C7E5.toInt()))
        content.addView(makeText("Пропуски: $skippedCount × 0", 14f, 0xFFB9A5E8.toInt()))

        return MaterialCardView(this).apply {
            radius = dp(20).toFloat()
            cardElevation = 0f
            setCardBackgroundColor(0xFF29263D.toInt())
            strokeWidth = dp(1)
            strokeColor = 0x55C7B5FF.toInt()
            addView(content, ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(10) }
        }
    }

    private fun makeText(value: String, size: Float, color: Int, bold: Boolean = false) =
        TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color)
            gravity = Gravity.START
            if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
            setPadding(0, dp(3), 0, dp(3))
        }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
