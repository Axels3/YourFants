package com.example.yourfants

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.android.material.card.MaterialCardView
import com.google.android.material.dialog.MaterialAlertDialogBuilder

class GameSelectionActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_game_selection)

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }

        findViewById<android.view.View>(R.id.btnBack).setOnClickListener { finish() }
        findViewById<MaterialCardView>(R.id.btnCrocodile).setOnClickListener { openFamilyGame("crocodile") }
        findViewById<MaterialCardView>(R.id.btnElias).setOnClickListener { openFamilyGame("elias") }
        findViewById<MaterialCardView>(R.id.btnEquivoki).setOnClickListener { openFamilyGame("equivoki") }
        findViewById<MaterialCardView>(R.id.btnFants).setOnClickListener {
            Toast.makeText(this, "Эта игра пока готовится", Toast.LENGTH_SHORT).show()
        }
    }

    private fun openFamilyGame(gameId: String) {
        val saved = FamilyGameSessionStore.load(this, gameId)
        if (saved == null) {
            startPlayerSetup(gameId)
            return
        }

        val dialog = MaterialAlertDialogBuilder(this)
            .setTitle("Сохранённая игра")
            .setMessage("Для этой игры есть незавершённая партия. Продолжить её или начать новую?")
            .setNegativeButton("Новая игра") { _, _ -> startPlayerSetup(gameId) }
            .setPositiveButton("Продолжить") { _, _ ->
                startActivity(Intent(this, FamilyGameActivity::class.java).apply {
                    putExtra("game_id", gameId)
                    putExtra("category_id", "games")
                    putExtra("resume_game", true)
                })
            }
            .setNeutralButton("Отмена", null)
            .show()

        dialog.window?.setBackgroundDrawable(
            android.graphics.drawable.GradientDrawable().apply {
                setColor(0xFF21183A.toInt())
                cornerRadius = 24f
                setStroke(1, 0x806C4AA1.toInt())
            }
        )
        dialog.findViewById<android.widget.TextView>(androidx.appcompat.R.id.alertTitle)
            ?.setTextColor(0xFFEDE6FF.toInt())
        dialog.findViewById<android.widget.TextView>(android.R.id.message)
            ?.setTextColor(0xFFD0C7E5.toInt())
        listOf(
            androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE,
            androidx.appcompat.app.AlertDialog.BUTTON_NEGATIVE,
            androidx.appcompat.app.AlertDialog.BUTTON_NEUTRAL
        ).forEach { dialog.getButton(it)?.setTextColor(0xFFC9B5FF.toInt()) }
    }

    private fun startPlayerSetup(gameId: String) {
        startActivity(Intent(this, PlayerSetupActivity::class.java).apply {
            putExtra("category_id", "games")
            putExtra("game_id", gameId)
        })
    }
}
