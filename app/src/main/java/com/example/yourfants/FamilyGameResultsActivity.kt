package com.example.yourfants

import android.content.Intent
import android.os.Bundle
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

class FamilyGameResultsActivity : AppCompatActivity() {
    private var gameId = "crocodile"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_family_game_results)

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }

        gameId = intent.getStringExtra("game_id") ?: "crocodile"
        val title = when (gameId) {
            "crocodile" -> "Крокодил"
            "elias" -> "Элиас"
            "equivoki" -> "Экивоки"
            else -> "Игра"
        }
        val used = intent.getIntExtra("used_count", 0)
        val total = intent.getIntExtra("game_card_count", 0)

        findViewById<TextView>(R.id.tvResultsGameTitle).text = title
        findViewById<TextView>(R.id.tvResultsSummary).text =
            "Использовано заданий: $used из $total"

        findViewById<android.view.View>(R.id.btnNewFamilyGame).setOnClickListener {
            startActivity(Intent(this, GameSetupActivity::class.java).apply {
                putExtra("category_id", "games")
                putExtra("game_id", gameId)
            })
            finish()
        }
        findViewById<android.view.View>(R.id.btnFamilyGamesMenu).setOnClickListener {
            startActivity(Intent(this, GameSelectionActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_CLEAR_TOP
            })
            finish()
        }
    }
}