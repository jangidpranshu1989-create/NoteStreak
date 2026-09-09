package com.notestreak.adapters

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.PopupMenu
import androidx.recyclerview.widget.RecyclerView
import com.notestreak.R
import com.notestreak.databinding.ItemAlarmBinding

data class UnifiedAlarmItem(
    val type: String, // "CUSTOM", "NOTE", "STREAK", "EXAM"
    val id: Long,
    val timeStr: String,
    val label: String,
    val repeatStr: String,
    val isActive: Boolean,
    val sourceObj: Any?
)

class AlarmsAdapter(
    private val onToggle: (UnifiedAlarmItem, Boolean) -> Unit,
    private val onMenuClick: (UnifiedAlarmItem, View) -> Unit
) : RecyclerView.Adapter<AlarmsAdapter.AlarmViewHolder>() {

    private var items = listOf<UnifiedAlarmItem>()

    fun submitList(newList: List<UnifiedAlarmItem>) {
        items = newList
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): AlarmViewHolder {
        val binding = ItemAlarmBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return AlarmViewHolder(binding)
    }

    override fun onBindViewHolder(holder: AlarmViewHolder, position: Int) {
        holder.bind(items[position])
    }

    override fun getItemCount() = items.size

    inner class AlarmViewHolder(private val binding: ItemAlarmBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(item: UnifiedAlarmItem) {
            binding.tvLabel.text = item.label
            binding.tvTime.text = "${item.timeStr} • ${item.repeatStr}".trim()
            
            // Set icon based on type
            val iconRes = when(item.type) {
                "NOTE" -> android.R.drawable.ic_menu_edit
                "STREAK" -> android.R.drawable.ic_menu_myplaces
                "EXAM" -> android.R.drawable.ic_menu_agenda
                else -> android.R.drawable.ic_lock_idle_alarm
            }
            binding.ivIcon.setImageResource(iconRes)
            
            binding.switchActive.setOnCheckedChangeListener(null)
            binding.switchActive.isChecked = item.isActive
            binding.switchActive.isEnabled = item.type == "CUSTOM" // Only custom alarms are toggleable directly here for simplicity, or we can enable for all if we write DB logic
            
            binding.switchActive.setOnCheckedChangeListener { _, isChecked ->
                onToggle(item, isChecked)
            }
            
            // binding.btnMenu.setOnClickListener { onMenuClick(item, it) }
        }
    }
}
