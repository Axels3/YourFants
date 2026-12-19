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
    var isOpened: Boolean = false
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
        holder.itemView.alpha = 1f

        holder.itemView.layoutParams = holder.itemView.layoutParams.apply {
            height = cardHeight
        }

        if (gameCard.isOpened) {
            holder.card.setCardBackgroundColor(Color.parseColor("#171A2B"))
            holder.card.strokeColor = Color.parseColor("#303044")
            holder.symbol.visibility = View.GONE
            holder.check.visibility = View.VISIBLE

            // Увеличение открытой карточки от центра.
            if (animatedOpenedCards.add(gameCard.task.id)) {
                holder.itemView.scaleX = 0.65f
                holder.itemView.scaleY = 0.65f
                holder.itemView.alpha = 0.3f

                holder.itemView.animate()
                    .scaleX(1f)
                    .scaleY(1f)
                    .alpha(1f)
                    .setDuration(280)
                    .setInterpolator(DecelerateInterpolator())
                    .start()
            }

        } else {
            holder.card.setCardBackgroundColor(gameCard.color)
            holder.card.strokeColor = Color.parseColor("#806B4BC5")
            holder.symbol.text = gameCard.symbol
            holder.symbol.visibility = View.VISIBLE
            holder.check.visibility = View.GONE
        }

        holder.card.setOnClickListener {
            val currentPosition = holder.adapterPosition

            if (!gameCard.isOpened &&
                currentPosition != RecyclerView.NO_POSITION
            ) {
                onCardClick(currentPosition)
            }
        }
    }

    override fun getItemCount(): Int = cards.size
}
