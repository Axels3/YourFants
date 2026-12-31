package com.example.yourfants

import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.GridLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.android.material.button.MaterialButton

class ProvocationGameActivity : AppCompatActivity() {
    private lateinit var session: ProvocationGameSessionStore.Session
    private lateinit var allCards: Map<String, ProvocationCardPackLoader.Card>
    private var man: ProvocationPlayerProfileStore.Profile? = null
    private var woman: ProvocationPlayerProfileStore.Profile? = null
    private lateinit var grid: GridLayout
    private lateinit var stageLabel: TextView
    private lateinit var turnLabel: TextView
    private val titles = mapOf(
        "acquaintance" to "Знакомство", "seduction" to "Соблазнение",
        "foreplay" to "Прелюдия", "edge" to "На грани", "finale" to "Финал"
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_provocation_game)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
        val loaded = ProvocationCardPackLoader.load(this)
        allCards = loaded.decks.flatMap { it.cards }.associateBy { it.id }
        man = ProvocationPlayerProfileStore.load(this, "M")
        woman = ProvocationPlayerProfileStore.load(this, "F")
        session = ProvocationGameSessionStore.load(this) ?: run {
            Toast.makeText(this, "Нет сохранённой партии. Начни новую игру.", Toast.LENGTH_LONG).show()
            finish()
            return
        }
        grid = findViewById(R.id.cardGrid)
        stageLabel = findViewById(R.id.stageLabel)
        turnLabel = findViewById(R.id.turnLabel)
        grid.addOnLayoutChangeListener { _, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom ->
            val sizeChanged = (right - left) != (oldRight - oldLeft) ||
                (bottom - top) != (oldBottom - oldTop)
            if (sizeChanged) {
                val active = if (session.currentPlayer == "M") man else woman
                grid.post { renderGrid(active) }
            }
        }
        findViewById<View>(R.id.btnExit).setOnClickListener { confirmExit() }
        findViewById<View>(R.id.btnPermissions).setOnClickListener {
            if (session.openCardId != null) {
                Toast.makeText(this, "Сначала закрой открытую карточку.", Toast.LENGTH_SHORT).show()
            } else {
                startActivity(
                    Intent(this, ProvocationPlayersSetupActivity::class.java)
                        .putExtra("edit_during_game", true)
                        .putExtra("current_player", session.currentPlayer)
                )
            }
        }
        render()
        if (savedInstanceState == null && session.openCardId != null) {
            startActivity(Intent(this, ProvocationOpenedCardActivity::class.java))
        }
    }

    override fun onResume() {
        super.onResume()
        if (::session.isInitialized && ProvocationGameSessionStore.isActive(this)) {
            ProvocationGameSessionStore.load(this)?.let { session = it }
            man = ProvocationPlayerProfileStore.load(this, "M")
            woman = ProvocationPlayerProfileStore.load(this, "F")
            if (::grid.isInitialized) render()
        }
    }

    private fun render() {
        if (session.field.isEmpty()) {
            finishGame()
            return
        }
        val currentProfile = if (session.currentPlayer == "M") man else woman
        val otherProfile = if (session.currentPlayer == "M") woman else man
        val eligibleNow = session.field.filterNot { it in session.resolved }.mapNotNull { id -> allCards[id] }
            .filter { card -> currentProfile != null && otherProfile != null &&
                ProvocationCardEligibility.isEligibleWithOrgasmMarks(card, currentProfile, otherProfile, session.orgasmMarks) }
        val activeProfile = if (session.currentPlayer == "M") man else woman
        val activeName = activeProfile?.name ?: "Участник"
        stageLabel.text = titles[session.currentStage].orEmpty() + "  ·  Поле " + session.fieldNumber
        turnLabel.text = "Ходит: " + activeName
        findViewById<View>(R.id.btnPermissions).apply {
            isEnabled = session.openCardId == null
            alpha = if (isEnabled) 1f else 0.45f
        }
        findViewById<TextView>(R.id.turnHint).text = if (eligibleNow.isEmpty()) {
            "Нет доступных карточек для текущего участника. Можно изменить разрешения."
        } else {
            "Выбери карточку. Недоступные карточки не подходят текущему участнику."
        }
        grid.post { renderGrid(activeProfile) }
    }

    private fun renderGrid(activeProfile: ProvocationPlayerProfileStore.Profile?) {
        if (!::grid.isInitialized || grid.width <= 0 || grid.height <= 0) return
        grid.removeAllViews()
        val cardCount = session.boardCountsByStage[session.currentStage] ?: session.boardSize * session.boardSize
        val (columns, rows) = when (cardCount) {
            9 -> 3 to 3
            12 -> 4 to 3
            15 -> 5 to 3
            16 -> 4 to 4
            20 -> 5 to 4
            25 -> 5 to 5
            else -> 4 to 4
        }
        grid.columnCount = columns
        grid.rowCount = rows
        val margin = dp(4)
        val horizontalSpace = grid.width - margin * 2 * columns
        val verticalSpace = grid.height - margin * 2 * rows
        val size = minOf(horizontalSpace / columns, verticalSpace / rows)
        if (size < dp(40)) {
            findViewById<TextView>(R.id.turnHint).text =
                "Недостаточно места для игрового поля. Уменьши масштаб интерфейса или поверни экран."
            return
        }
        val helper = if (session.currentPlayer == "M") woman else man
        session.field.forEachIndexed { index, id ->
            val card = allCards[id]
            val played = id in session.resolved
            val allowed = !played && card != null && activeProfile != null && helper != null &&
                ProvocationCardEligibility.isEligibleWithOrgasmMarks(card, activeProfile, helper, session.orgasmMarks)
            val tile = MaterialButton(this).apply {
                text = when {
                    card == null -> "?"
                    played -> "✓"
                    else -> String.format("%02d", index + 1)
                }
                textSize = if (columns >= 5) 12f else 15f
                setTextColor(0xFFF4EEFF.toInt())
                isAllCaps = false
                isEnabled = allowed
                alpha = when { played -> 0.72f; allowed -> 1f; else -> 0.32f }
                cornerRadius = dp(18)
                elevation = dp(5).toFloat()
                backgroundTintList = android.content.res.ColorStateList.valueOf(
                    if (played) 0xFF302A40.toInt() else 0xFF191A30.toInt()
                )
                strokeWidth = dp(1)
                strokeColor = android.content.res.ColorStateList.valueOf(
                    if (played) 0xFF62577A.toInt() else 0xFF7E6BBD.toInt()
                )
                setOnClickListener {
                    ProvocationGameSessionStore.setOpenCard(this@ProvocationGameActivity, session, id)
                    startActivity(Intent(this@ProvocationGameActivity, ProvocationOpenedCardActivity::class.java))
                }
            }
            val params = GridLayout.LayoutParams().apply {
                width = size
                height = size
                setMargins(margin, margin, margin, margin)
                rowSpec = GridLayout.spec(index / columns)
                columnSpec = GridLayout.spec(index % columns)
            }
            grid.addView(tile, params)
        }
    }

    private fun confirmExit() {
        AlertDialog.Builder(this, R.style.Theme_YourFants)
            .setTitle("Завершить партию?")
            .setMessage("Текущая партия будет завершена. Продолжить её позже не получится.")
            .setNegativeButton("Продолжить") { d, _ -> d.dismiss() }
            .setPositiveButton("Завершить") { _, _ ->
                ProvocationGameSessionStore.finish(this, session)
                returnToMain()
            }
            .show()
    }

    private fun finishGame() {
        ProvocationGameSessionStore.finish(this, session)
        startActivity(Intent(this, ProvocationGameResultsActivity::class.java))
        finish()
    }

    override fun onBackPressed() {
        confirmExit()
    }

    private fun returnToMain() {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        startActivity(intent)
        finish()
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
