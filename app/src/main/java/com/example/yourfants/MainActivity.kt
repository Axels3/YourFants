package com.example.yourfants

import android.content.Intent
import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import com.google.android.material.dialog.MaterialAlertDialogBuilder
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

        findViewById<com.google.android.material.card.MaterialCardView>(
            R.id.btnGameEditor
        ).setOnClickListener {
            startActivity(Intent(this, CatalogActivity::class.java))
        }
    }

    private fun openGameOrSetup() {
        val session = GameSessionStore.load(this)

        if (session == null) {
            startActivity(Intent(this, GameSetupActivity::class.java))
            return
        }

        val canResumeHere =
            session.gameType == GameSessionStore.TYPE_TRUTH_OR_DARE

        val message = if (canResumeHere) {
            "У тебя есть незавершённая игра. Продолжить её или начать новую?"
        } else {
            "Сохранена игра другого режима. Продолжение этого режима пока недоступно."
        }

        val dialog = MaterialAlertDialogBuilder(this)
            .setTitle("Сохранённая игра")
            .setMessage(message)
            .setNegativeButton("Новая игра") { _, _ ->
                startActivity(Intent(this, GameSetupActivity::class.java))
            }
            .setNeutralButton("Отмена", null)

        if (canResumeHere) {
            dialog.setPositiveButton("Продолжить") { _, _ ->
                startActivity(
                    Intent(this, GameActivity::class.java).apply {
                        putExtra("resume_game", true)
                    }
                )
            }
        }

        dialog.show()
    }
}
