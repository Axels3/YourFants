package com.example.yourfants

import android.content.Intent
import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import android.widget.Toast
import com.google.android.material.card.MaterialCardView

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
        findViewById<MaterialCardView>(R.id.btnCrocodile).setOnClickListener {
            startActivity(Intent(this, PlayerSetupActivity::class.java).apply {
                putExtra("category_id", "games")
                putExtra("game_id", "crocodile")
            })
        }
        listOf(R.id.btnElias, R.id.btnEquivoki, R.id.btnFants).forEach { id ->
            findViewById<MaterialCardView>(id).setOnClickListener {
                Toast.makeText(this, "Эта игра пока готовится", Toast.LENGTH_SHORT).show()
            }
        }
    }
}
