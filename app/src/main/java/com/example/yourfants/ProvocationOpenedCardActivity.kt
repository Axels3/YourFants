package com.example.yourfants

import android.os.Bundle
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.android.material.button.MaterialButton
import kotlin.math.abs

class ProvocationOpenedCardActivity : AppCompatActivity() {
    private lateinit var session: ProvocationGameSessionStore.Session
    private lateinit var card: ProvocationCardPackLoader.Card
    private lateinit var cards: Map<String, ProvocationCardPackLoader.Card>
    private lateinit var gestureDetector: GestureDetector
    private lateinit var cardText: TextView
    private lateinit var cardContent: View
    private var swipeStartX = 0f
    private var swipeStartY = 0f
    private var swipeCommitted = false
    private lateinit var image: ImageView
    private lateinit var imageButton: MaterialButton
    private var imageVisible = false
    private val titles = mapOf(
        "acquaintance" to "Знакомство", "seduction" to "Соблазнение",
        "foreplay" to "Прелюдия", "edge" to "На грани", "finale" to "Финал"
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_family_task)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
        val loaded = ProvocationCardPackLoader.load(this)
        cards = loaded.decks.flatMap { it.cards }.associateBy { it.id }
        session = ProvocationGameSessionStore.load(this) ?: run { finish(); return }
        val id = session.openCardId ?: session.field.firstOrNull() ?: run { finish(); return }
        card = cards[id] ?: run {
            Toast.makeText(this, "Карточка больше недоступна.", Toast.LENGTH_SHORT).show()
            finish()
            return
        }
        cardText = findViewById(R.id.tvTask)
        cardContent = findViewById(R.id.taskCard)
        image = findViewById(R.id.cardImage)
        imageButton = findViewById(R.id.btnImage)
        renderCard()
        findViewById<View>(R.id.btnBack).setOnClickListener { closeCard() }
        findViewById<MaterialButton>(R.id.btnGuessed).setOnClickListener { resolve(true) }
        findViewById<MaterialButton>(R.id.btnSkip).setOnClickListener { resolve(false) }
        imageButton.setOnClickListener { toggleImage() }
        findViewById<MaterialButton>(R.id.btnManOrgasm).setOnClickListener { markOrgasm("M") }
        findViewById<MaterialButton>(R.id.btnWomanOrgasm).setOnClickListener { markOrgasm("F") }
        gestureDetector = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onDown(e: MotionEvent): Boolean = true

            override fun onFling(e1: MotionEvent?, e2: MotionEvent, velocityX: Float, velocityY: Float): Boolean {
                if (e1 == null ||
                    abs(e1.x - e2.x) < dp(70) ||
                    abs(e1.y - e2.y) > abs(e1.x - e2.x) * 0.8f
                ) return false
                return navigateCard(if (e1.x > e2.x) 1 else -1)
            }
        })
        // Observe gestures on the scroll container without consuming touch events,
        // so vertical scrolling continues to work normally.
        cardText.isClickable = false
        findViewById<View>(R.id.taskCard).setOnTouchListener { _, event ->
            gestureDetector.onTouchEvent(event)
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    swipeStartX = event.x
                    swipeStartY = event.y
                    swipeCommitted = false
                    cardContent.animate().cancel()
                    cardContent.translationX = 0f
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.x - swipeStartX
                    val dy = event.y - swipeStartY
                    if (abs(dx) > abs(dy) && abs(dx) > dp(12)) {
                        cardContent.translationX = dx * 0.45f
                    }
                }
                MotionEvent.ACTION_UP -> {
                    val dx = event.x - swipeStartX
                    val dy = event.y - swipeStartY
                    if (!swipeCommitted && abs(dx) >= dp(70) && abs(dx) > abs(dy) * 1.2f) {
                        navigateCard(if (dx < 0f) 1 else -1)
                    }
                    if (!swipeCommitted) {
                        cardContent.animate().translationX(0f).setDuration(150L).start()
                    }
                }
                MotionEvent.ACTION_CANCEL -> {
                    if (!swipeCommitted) cardContent.animate().translationX(0f).setDuration(150L).start()
                }
            }
            false
        }
    }

    private fun navigateCard(direction: Int): Boolean {
        val player = if (session.currentPlayer == "M") {
            ProvocationPlayerProfileStore.load(this, "M")
        } else {
            ProvocationPlayerProfileStore.load(this, "F")
        }
        val helper = if (session.currentPlayer == "M") {
            ProvocationPlayerProfileStore.load(this, "F")
        } else {
            ProvocationPlayerProfileStore.load(this, "M")
        }
        if (player == null || helper == null) return false
        val eligibleIds = session.field.filter { id ->
            id !in session.resolved &&
                cards[id]?.let {
                    ProvocationCardEligibility.isEligibleWithOrgasmMarks(it, player, helper, session.orgasmMarks)
                } == true
        }
        if (eligibleIds.isEmpty()) return false
        val current = eligibleIds.indexOf(session.openCardId).takeIf { it >= 0 } ?: 0
        val next = (current + direction).coerceIn(0, eligibleIds.lastIndex)
        if (next == current) return false
        val nextId = eligibleIds.getOrNull(next) ?: return false
        animateToCard(nextId, direction)
        return true
    }

    private fun animateToCard(nextId: String, direction: Int) {
        val nextCard = cards[nextId] ?: return
        swipeCommitted = true
        val width = cardContent.width.coerceAtLeast(dp(280).toInt()).toFloat()
        val exitX = if (direction > 0) -width else width
        cardContent.animate().cancel()
        cardContent.animate()
            .translationX(exitX)
            .setDuration(150L)
            .withEndAction {
                ProvocationGameSessionStore.setOpenCard(this, session, nextId)
                card = nextCard
                imageVisible = false
                renderCard()
                cardContent.translationX = -exitX * 0.28f
                cardContent.animate().translationX(0f).setDuration(190L).start()
            }
            .start()
    }

    private fun renderCard() {
        findViewById<TextView>(R.id.tvVariantIndicator).text = titles[card.stage].orEmpty()
        cardText.text = card.text
        image.visibility = View.GONE
        imageButton.visibility = if (card.imagePath != null) View.VISIBLE else View.GONE
        imageButton.text = "Показать изображение"
        val finale = card.stage == "finale"
        findViewById<MaterialButton>(R.id.btnManOrgasm).apply {
            visibility = if (finale) View.VISIBLE else View.GONE
            isEnabled = "M" !in session.orgasmMarks
            text = if ("M" in session.orgasmMarks) "Мужчина кончил ✓" else "Мужчина кончил"
        }
        findViewById<MaterialButton>(R.id.btnWomanOrgasm).apply {
            visibility = if (finale) View.VISIBLE else View.GONE
            isEnabled = "F" !in session.orgasmMarks
            text = if ("F" in session.orgasmMarks) "Женщина кончила ✓" else "Женщина кончила"
        }
        val completed = findViewById<MaterialButton>(R.id.btnGuessed)
        val refused = findViewById<MaterialButton>(R.id.btnSkip)
        if (card.stage == "acquaintance") {
            completed.text = "Ответил"
            refused.text = "Пропустить"
        } else {
            completed.text = "Выполнено"
            refused.text = "Отказ"
        }
        findViewById<TextView>(R.id.tvCurrentPlayer).text =
            "Ходит: " + (if (session.currentPlayer == "M") ProvocationPlayerProfileStore.load(this, "M")?.name else ProvocationPlayerProfileStore.load(this, "F")?.name).orEmpty()
        findViewById<TextView>(R.id.tvInstruction).visibility = View.GONE
        findViewById<TextView>(R.id.tvForbiddenLabel).visibility = View.GONE
        findViewById<TextView>(R.id.tvForbidden).visibility = View.GONE
        findViewById<TextView>(R.id.tvRequiredLabel).visibility = View.GONE
        findViewById<TextView>(R.id.tvRequired).visibility = View.GONE
        findViewById<TextView>(R.id.tvSwipeHint).apply {
            visibility = View.VISIBLE
            text = "Свайп влево — следующая карточка · вправо — предыдущая"
        }
        findViewById<View>(R.id.orgasmButtons).visibility = if (finale) View.VISIBLE else View.GONE
    }

    private fun toggleImage() {
        val imagePath = card.imagePath ?: return
        if (imageVisible) {
            image.visibility = View.GONE
            imageVisible = false
            imageButton.text = "Показать изображение"
            return
        }
        val bitmap = runCatching {
            assets.open(imagePath).use {
                android.graphics.BitmapFactory.decodeStream(it)
            }
        }.getOrNull()
        if (bitmap == null) {
            Toast.makeText(this, "Изображение недоступно.", Toast.LENGTH_SHORT).show()
            return
        }
        image.setImageBitmap(bitmap)
        image.visibility = View.VISIBLE
        imageVisible = true
        imageButton.text = "Скрыть изображение"
    }

    private fun markOrgasm(gender: String) {
        ProvocationGameSessionStore.markOrgasm(this, session, gender)
        session.orgasmMarks.add(gender)
        if (card.stage == "finale" && session.orgasmMarks.containsAll(setOf("M", "F"))) {
            ProvocationGameSessionStore.finish(this, session)
            startActivity(android.content.Intent(this, ProvocationGameResultsActivity::class.java))
            finish()
            return
        }
        val man = ProvocationPlayerProfileStore.load(this, "M")
        val woman = ProvocationPlayerProfileStore.load(this, "F")
        val current = if (session.currentPlayer == "M") man else woman
        val helper = if (session.currentPlayer == "M") woman else man
        val excludedFinaleIds = if (man != null && woman != null) {
            cards.values.filter { candidate ->
                candidate.stage == "finale" &&
                    (ProvocationCardEligibility.isEligible(candidate, man, woman) ||
                        ProvocationCardEligibility.isEligible(candidate, woman, man)) &&
                    !(ProvocationCardEligibility.isEligibleWithOrgasmMarks(candidate, man, woman, session.orgasmMarks) ||
                        ProvocationCardEligibility.isEligibleWithOrgasmMarks(candidate, woman, man, session.orgasmMarks))
            }.map { it.id }.toSet()
        } else emptySet()
        val openCardAllowed = current != null && helper != null &&
            ProvocationCardEligibility.isEligibleWithOrgasmMarks(card, current, helper, session.orgasmMarks)
        val eligibleForMan = if (man != null && woman != null) cards.values.filter {
            ProvocationCardEligibility.isEligibleWithOrgasmMarks(it, man, woman, session.orgasmMarks)
        }.map { it.id }.toSet() else emptySet()
        val eligibleForWoman = if (man != null && woman != null) cards.values.filter {
            ProvocationCardEligibility.isEligibleWithOrgasmMarks(it, woman, man, session.orgasmMarks)
        }.map { it.id }.toSet() else emptySet()
        if (!ProvocationGameSessionStore.applyOrgasmEligibility(
                this, session, excludedFinaleIds, openCardAllowed, eligibleForMan, eligibleForWoman
            )
        ) {
            startActivity(android.content.Intent(this, ProvocationGameResultsActivity::class.java))
            finish()
            return
        }
        if (session.openCardId != card.id) {
            finish()
            return
        }
        renderCard()
    }

    private fun resolve(completed: Boolean) {
        val man = ProvocationPlayerProfileStore.load(this, "M")
        val woman = ProvocationPlayerProfileStore.load(this, "F")
        val eligibleForMan = if (man != null && woman != null) cards.values.filter {
            ProvocationCardEligibility.isEligibleWithOrgasmMarks(it, man, woman, session.orgasmMarks)
        }.map { it.id }.toSet() else emptySet()
        val eligibleForWoman = if (man != null && woman != null) cards.values.filter {
            ProvocationCardEligibility.isEligibleWithOrgasmMarks(it, woman, man, session.orgasmMarks)
        }.map { it.id }.toSet() else emptySet()
        val more = ProvocationGameSessionStore.resolve(
            this, session, card.id, card.stage, completed, eligibleForMan, eligibleForWoman
        )
        if (!more) {
            ProvocationGameSessionStore.finish(this, session)
            startActivity(android.content.Intent(this, ProvocationGameResultsActivity::class.java))
            finish()
            return
        }
        finish()
    }

    private fun closeCard() {
        // Closing the card returns to the field and unlocks the permission editor.
        ProvocationGameSessionStore.setOpenCard(this, session, null)
        finish()
    }

    override fun onBackPressed() {
        closeCard()
    }

    private fun dp(value: Int): Float = value * resources.displayMetrics.density
}
