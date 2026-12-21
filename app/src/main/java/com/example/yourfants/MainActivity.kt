package com.example.yourfants

import android.content.Intent
import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_main)

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(
                systemBars.left,
                systemBars.top,
                systemBars.right,
                systemBars.bottom
            )
            insets
        }

        findViewById<com.google.android.material.card.MaterialCardView>(
            R.id.btnTruthOrDare
        ).setOnClickListener {
            openGameOrSetup()
        }
    }

    private fun openGameOrSetup() {
        if (!GameSessionStore.hasSavedGame(this)) {
            startActivity(Intent(this, GameSetupActivity::class.java))
            return
        }

        AlertDialog.Builder(this)
            .setTitle("Сохранённая игра")
            .setMessage("У тебя есть незавершённая игра. Продолжить её или начать новую?")
            .setPositiveButton("Продолжить") { _, _ ->
                startActivity(
                    Intent(this, GameActivity::class.java).apply {
                        putExtra("resume_game", true)
                    }
                )
            }
            .setNegativeButton("Новая игра") { _, _ ->
                startActivity(Intent(this, GameSetupActivity::class.java))
            }
            .setNeutralButton("Отмена", null)
            .show()
    }
}
