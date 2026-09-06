package com.notestreak.fragments

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.PopupMenu
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import com.notestreak.AlarmEditorActivity
import com.notestreak.AlarmReceiver
import com.notestreak.AppDatabase
import com.notestreak.R
import com.notestreak.adapters.AlarmsAdapter
import com.notestreak.adapters.UnifiedAlarmItem
import com.notestreak.databinding.FragmentAlarmsBinding
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class AlarmsFragment : Fragment() {

    private var _binding: FragmentAlarmsBinding? = null
    private val binding get() = _binding!!
    private lateinit var adapter: AlarmsAdapter
    
    private var allItems = listOf<UnifiedAlarmItem>()
    private var currentFilter = "All"

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentAlarmsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        adapter = AlarmsAdapter(
            onToggle = { item, isChecked -> if (item.type == "CUSTOM") toggleAlarm(item.id, isChecked) },
            onMenuClick = { item, anchor -> showPopupMenu(item, anchor) }
        )

        binding.rvAlarms.layoutManager = LinearLayoutManager(requireContext())
        binding.rvAlarms.adapter = adapter

        binding.fabAddAlarm.setOnClickListener {
            startActivity(Intent(requireContext(), AlarmEditorActivity::class.java))
        }

        binding.chipAll.setOnClickListener { setFilter("All") }
        binding.chipCustom.setOnClickListener { setFilter("Custom") }
        binding.chipNotes.setOnClickListener { setFilter("Notes") }
        binding.chipStreaks.setOnClickListener { setFilter("Streaks") }
    }

    override fun onResume() {
        super.onResume()
        loadData()
    }

    private fun loadData() {
        val db = AppDatabase.getInstance(requireContext()).readableDatabase
        val list = mutableListOf<UnifiedAlarmItem>()
        val timeFormat = SimpleDateFormat("hh:mm a", Locale.getDefault())
        val now = System.currentTimeMillis()

        // 1. Custom Alarms
        var cursor = db.rawQuery("SELECT id, label, time_hour, time_minute, repeat_days, is_active FROM alarms", null)
        while (cursor.moveToNext()) {
            val id = cursor.getLong(0)
            val label = cursor.getString(1)
            val h = cursor.getInt(2)
            val m = cursor.getInt(3)
            val days = cursor.getString(4)
            val active = cursor.getInt(5) == 1
            
            val amPm = if (h >= 12) "PM" else "AM"
            val h12 = if (h % 12 == 0) 12 else h % 12
            val timeStr = String.format(Locale.getDefault(), "%02d:%02d %s", h12, m, amPm)
            val repeatStr = if (days.isEmpty()) "(Once)" else "(Repeat)"

            list.add(UnifiedAlarmItem("CUSTOM", id, timeStr, label, repeatStr, active, null))
        }
        cursor.close()

        // 2. Notes
        cursor = db.rawQuery("SELECT id, title, reminder_time FROM notes WHERE reminder_time > ?", arrayOf(now.toString()))
        while (cursor.moveToNext()) {
            val id = cursor.getLong(0)
            val title = cursor.getString(1)
            val rTime = cursor.getLong(2)
            val timeStr = timeFormat.format(Date(rTime))
            list.add(UnifiedAlarmItem("NOTE", id, timeStr, title, "(Note Reminder)", true, null))
        }
        cursor.close()

        // 3. Streaks
        cursor = db.rawQuery("SELECT id, title, reminder_hour, reminder_minute FROM streaks WHERE reminder_hour IS NOT NULL AND is_archived = 0", null)
        while (cursor.moveToNext()) {
            val id = cursor.getLong(0)
            val title = cursor.getString(1)
            val h = cursor.getInt(2)
            val m = cursor.getInt(3)
            val amPm = if (h >= 12) "PM" else "AM"
            val h12 = if (h % 12 == 0) 12 else h % 12
            val timeStr = String.format(Locale.getDefault(), "%02d:%02d %s", h12, m, amPm)
            list.add(UnifiedAlarmItem("STREAK", id, timeStr, title, "(Daily Habit)", true, null))
        }
        cursor.close()

        // 4. Exams
        cursor = db.rawQuery("SELECT id, test_name, reminder_time FROM exams WHERE reminder_time > ?", arrayOf(now.toString()))
        while (cursor.moveToNext()) {
            val id = cursor.getLong(0)
            val title = cursor.getString(1)
            val rTime = cursor.getLong(2)
            val timeStr = timeFormat.format(Date(rTime))
            list.add(UnifiedAlarmItem("EXAM", id, timeStr, title, "(Exam Reminder)", true, null))
        }
        cursor.close()

        allItems = list.sortedBy { it.timeStr }
        applyFilters()
    }

    private fun setFilter(filter: String) {
        currentFilter = filter
        binding.chipAll.setBackgroundResource(if (filter == "All") R.drawable.bg_pill_active else R.drawable.bg_pill_inactive)
        binding.chipCustom.setBackgroundResource(if (filter == "Custom") R.drawable.bg_pill_active else R.drawable.bg_pill_inactive)
        binding.chipNotes.setBackgroundResource(if (filter == "Notes") R.drawable.bg_pill_active else R.drawable.bg_pill_inactive)
        binding.chipStreaks.setBackgroundResource(if (filter == "Streaks") R.drawable.bg_pill_active else R.drawable.bg_pill_inactive)
        applyFilters()
    }

    private fun applyFilters() {
        val filtered = when (currentFilter) {
            "Custom" -> allItems.filter { it.type == "CUSTOM" }
            "Notes" -> allItems.filter { it.type == "NOTE" }
            "Streaks" -> allItems.filter { it.type == "STREAK" }
            else -> allItems
        }
        adapter.submitList(filtered)
    }

    private fun toggleAlarm(id: Long, isActive: Boolean) {
        val db = AppDatabase.getInstance(requireContext()).writableDatabase
        db.execSQL("UPDATE alarms SET is_active = ? WHERE id = ?", arrayOf(if (isActive) 1 else 0, id))
        if (!isActive) {
            val alarmManager = requireContext().getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val intent = Intent(requireContext(), AlarmReceiver::class.java)
            val pi = PendingIntent.getBroadcast(
                requireContext(), (2000 + id).toInt(), intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            alarmManager.cancel(pi)
        }
    }

    private fun showPopupMenu(item: UnifiedAlarmItem, anchor: View) {
        val popup = PopupMenu(requireContext(), anchor)
        if (item.type == "CUSTOM") {
            popup.menu.add(0, 1, 0, "Edit")
            popup.menu.add(0, 2, 1, "Delete")
        } else {
            popup.menu.add(0, 3, 0, "Clear Reminder")
        }

        popup.setOnMenuItemClickListener { menuItem ->
            when (menuItem.itemId) {
                1 -> {
                    val intent = Intent(requireContext(), AlarmEditorActivity::class.java)
                    intent.putExtra("EXTRA_ALARM_ID", item.id)
                    startActivity(intent)
                    true
                }
                2 -> {
                    val db = AppDatabase.getInstance(requireContext()).writableDatabase
                    db.execSQL("DELETE FROM alarms WHERE id = ?", arrayOf(item.id))
                    toggleAlarm(item.id, false)
                    loadData()
                    true
                }
                3 -> {
                    val db = AppDatabase.getInstance(requireContext()).writableDatabase
                    when (item.type) {
                        "NOTE" -> db.execSQL("UPDATE notes SET reminder_time = NULL WHERE id = ?", arrayOf(item.id))
                        "STREAK" -> db.execSQL("UPDATE streaks SET reminder_hour = NULL, reminder_minute = NULL WHERE id = ?", arrayOf(item.id))
                        "EXAM" -> db.execSQL("UPDATE exams SET reminder_time = NULL WHERE id = ?", arrayOf(item.id))
                    }
                    loadData()
                    true
                }
                else -> false
            }
        }
        popup.show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
