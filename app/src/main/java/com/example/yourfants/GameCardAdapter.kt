package com.example.yourfants

import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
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

    class CardViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val card: MaterialCardView = itemView.findViewById(R.id.gameCard)
        val symbol: TextView = itemView.findViewById(R.id.tvCardSymbol)
        val check: TextView = itemView.findViewById(R.id.tvCardCheck)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): CardViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_game_card, parent, false)

        return CardViewHolder(view)
    }

    override fun onBindViewHolder(holder: CardViewHolder, position: Int) {
        val gameCard = cards[position]

        if (gameCard.isOpened) {
            holder.card.setCardBackgroundColor(Color.parseColor("#171A2B"))
            holder.card.strokeColor = Color.parseColor("#303044")
            holder.symbol.visibility = View.GONE
            holder.check.visibility = View.VISIBLE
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


