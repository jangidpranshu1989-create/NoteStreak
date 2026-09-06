package com.notestreak.adapters

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.notestreak.databinding.ItemStreakBinding
import com.notestreak.models.Streak
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class StreaksAdapter(
    private val onTickToggle: (Streak) -> Unit,
    private val onClick: (Streak) -> Unit
) : RecyclerView.Adapter<StreaksAdapter.StreakViewHolder>() {

    private var streaks = listOf<Streak>()
    private val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())

    fun submitList(newList: List<Streak>) {
        streaks = newList
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): StreakViewHolder {
        val binding = ItemStreakBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return StreakViewHolder(binding)
    }

    override fun onBindViewHolder(holder: StreakViewHolder, position: Int) {
        holder.bind(streaks[position])
    }

    override fun getItemCount() = streaks.size

    inner class StreakViewHolder(private val binding: ItemStreakBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(streak: Streak) {
            binding.tvEmoji.text = streak.emoji
            binding.tvTitle.text = streak.title
            binding.tvCount.text = streak.count.toString() + " day streak"
            
            val today = dateFormat.format(Date())
            val isTickedToday = streak.lastTickDate == today
            
            if (isTickedToday) {
                binding.ivTick.setImageResource(android.R.drawable.checkbox_on_background)
            } else {
                binding.ivTick.setImageResource(android.R.drawable.checkbox_off_background)
            }
            
            binding.ivTick.setOnClickListener { onTickToggle(streak) }
            binding.root.setOnClickListener { onClick(streak) }
        }
    }
}
