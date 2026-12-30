package com.example.yourfants

import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.android.material.button.MaterialButton

class ProvocationGameResultsActivity : AppCompatActivity() {
    private val titles = mapOf(
        "acquaintance" to "Знакомство", "seduction" to "Соблазнение",
        "foreplay" to "Прелюдия", "edge" to "На грани", "finale" to "Финал"
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_provocation_results)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
        val session = ProvocationGameSessionStore.load(this)
        val container = findViewById<LinearLayout>(R.id.resultsContainer)
        if (session != null) {
            val man = ProvocationPlayerProfileStore.load(this, "M")?.name ?: "Мужчина"
            val woman = ProvocationPlayerProfileStore.load(this, "F")?.name ?: "Женщина"
            session.stages.forEach { stage ->
                val counts = session.stats[stage].orEmpty()
                val section = TextView(this).apply {
                    text = (titles[stage] ?: stage) + "\n" +
                        "$man: выполнено ${counts["M_completed"] ?: 0}, отказов ${counts["M_refused"] ?: 0}\n" +
                        "$woman: выполнено ${counts["F_completed"] ?: 0}, отказов ${counts["F_refused"] ?: 0}"
                    textSize = 15f
                    setTextColor(0xFFEDE6FF.toInt())
                    setPadding(dp(14), dp(12), dp(14), dp(12))
                    background = getDrawable(R.drawable.bg_player_row)
                }
                container.addView(section, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) })
            }
        }
        findViewById<MaterialButton>(R.id.btnFinish).setOnClickListener {
            val intent = android.content.Intent(this, MainActivity::class.java).apply {
                flags = android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    android.content.Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            startActivity(intent)
            finish()
        }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
