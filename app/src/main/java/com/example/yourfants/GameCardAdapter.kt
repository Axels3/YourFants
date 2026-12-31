package com.example.yourfants

import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.card.MaterialCardView

data class GameCard(
    val task: TaskCardData,
    val truth: TaskCardData? = null,
    val color: Int,
    val symbol: String,
    var isOpened: Boolean = false,
    var isAvailable: Boolean = true
)

class GameCardAdapter(
    private val cards: MutableList<GameCard>,
    private val onCardClick: (Int) -> Unit
) : RecyclerView.Adapter<GameCardAdapter.CardViewHolder>() {

    private var cardHeight = ViewGroup.LayoutParams.WRAP_CONTENT

    // Запоминаем карточки, для которых анимация уже проигрывалась.
    private val animatedOpenedCards = mutableSetOf<String>()

    class CardViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val card: MaterialCardView = itemView.findViewById(R.id.gameCard)
        val symbol: TextView = itemView.findViewById(R.id.tvCardSymbol)
        val check: TextView = itemView.findViewById(R.id.tvCardCheck)
    }

    fun setCardHeight(height: Int) {
        if (height <= 0 || cardHeight == height) return

        cardHeight = height
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): CardViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_game_card, parent, false)

        view.layoutParams = view.layoutParams.apply {
            height = cardHeight
        }

        return CardViewHolder(view)
    }

    override fun onBindViewHolder(holder: CardViewHolder, position: Int) {
        val gameCard = cards[position]

        holder.itemView.animate().cancel()
        holder.itemView.scaleX = 1f
        holder.itemView.scaleY = 1f
        holder.itemView.rotationY = 0f
        holder.itemView.alpha = 1f
        holder.itemView.isEnabled = !gameCard.isOpened && gameCard.isAvailable
        holder.itemView.cameraDistance = 8000f * holder.itemView.resources.displayMetrics.density

        holder.itemView.layoutParams = holder.itemView.layoutParams.apply {
            height = cardHeight
        }

        if (gameCard.isOpened) {
            holder.card.setCardBackgroundColor(Color.parseColor("#171A2B"))
            holder.card.strokeColor = Color.parseColor("#303044")
            holder.symbol.visibility = View.GONE
            holder.check.visibility = View.VISIBLE
            holder.itemView.alpha = 1f

            // При возвращении с экрана задания карточка плавно переворачивается
            // обратной стороной и показывает отметку использованной карточки.
            if (animatedOpenedCards.add(gameCard.task.id)) {
                holder.itemView.rotationY = 90f
                holder.itemView.alpha = 0.75f
                holder.itemView.animate()
                    .rotationY(0f)
                    .alpha(1f)
                    .setDuration(260)
                    .setInterpolator(DecelerateInterpolator())
                    .start()
            }

        } else {
            holder.card.setCardBackgroundColor(gameCard.color)
            holder.card.strokeColor = Color.parseColor("#806B4BC5")
            holder.symbol.text = gameCard.symbol
            holder.symbol.visibility = View.VISIBLE
            holder.check.visibility = View.GONE
            holder.itemView.alpha = if (gameCard.isAvailable) 1f else 0.34f
        }

        holder.card.setOnClickListener {
            val currentPosition = holder.adapterPosition

            if (!gameCard.isOpened &&
                currentPosition != RecyclerView.NO_POSITION &&
                holder.itemView.isEnabled
            ) {
                val clickedId = gameCard.task.id
                holder.itemView.isEnabled = false
                holder.itemView.animate().cancel()
                holder.itemView.animate()
                    .rotationY(90f)
                    .alpha(0.75f)
                    .setDuration(150)
                    .setInterpolator(DecelerateInterpolator())
                    .withEndAction {
                        val latestPosition = cards.indexOfFirst {
                            it.task.id == clickedId
                        }
                        if (latestPosition >= 0 && !cards[latestPosition].isOpened) {
                            onCardClick(latestPosition)
                        } else {
                            holder.itemView.rotationY = 0f
                            holder.itemView.alpha = 1f
                            holder.itemView.isEnabled = true
                        }
                    }
                    .start()
            }
        }
    }

    override fun getItemCount(): Int = cards.size
}
