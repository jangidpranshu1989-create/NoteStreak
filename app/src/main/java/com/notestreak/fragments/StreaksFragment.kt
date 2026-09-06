package com.notestreak.fragments

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import com.notestreak.AppDatabase
import com.notestreak.R
import com.notestreak.StreakDetailActivity
import com.notestreak.adapters.StreaksAdapter
import com.notestreak.databinding.FragmentStreaksBinding
import com.notestreak.models.Streak
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class StreaksFragment : Fragment() {

    private var _binding: FragmentStreaksBinding? = null
    private val binding get() = _binding!!
    private lateinit var adapter: StreaksAdapter
    private val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
    
    private var allStreaks = listOf<Streak>()
    private var currentFilter = "Active"

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentStreaksBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        adapter = StreaksAdapter(
            onTickToggle = { streak -> toggleStreak(streak) },
            onClick = { streak ->
                val intent = Intent(requireContext(), StreakDetailActivity::class.java)
                intent.putExtra("EXTRA_STREAK_ID", streak.id)
                startActivity(intent)
            }
        )

        binding.rvStreaks.layoutManager = LinearLayoutManager(requireContext())
        binding.rvStreaks.adapter = adapter

        binding.fabAddStreak.setOnClickListener { showAddDialog() }

        binding.chipAll.setOnClickListener { setFilter("All") }
        binding.chipActive.setOnClickListener { setFilter("Active") }
        binding.chipCompleted.setOnClickListener { setFilter("Completed") }
        
        setFilter("Active")
    }

    override fun onResume() {
        super.onResume()
        loadData()
    }

    private fun loadData() {
        val db = AppDatabase.getInstance(requireContext()).readableDatabase
        val cursor = db.rawQuery("SELECT id, title, description, emoji, count, longest_streak, last_tick_date, is_archived FROM streaks ORDER BY count DESC", null)
        val list = mutableListOf<Streak>()
        var bestStreakStr = "No active streaks"
        var bestCount = -1

        while (cursor.moveToNext()) {
            val streak = Streak(
                id = cursor.getLong(0),
                title = cursor.getString(1),
                description = cursor.getString(2),
                emoji = cursor.getString(3),
                count = cursor.getInt(4),
                longestStreak = cursor.getInt(5),
                lastTickDate = cursor.getString(6),
                isArchived = cursor.getInt(7) == 1
            )
            list.add(streak)
            if (!streak.isArchived && streak.count > bestCount) {
                bestCount = streak.count
                bestStreakStr = streak.emoji + " " + streak.count + " days - " + streak.title
            }
        }
        cursor.close()
        allStreaks = list
        binding.tvBestStreak.text = bestStreakStr
        applyFilters()
    }

    private fun setFilter(filter: String) {
        currentFilter = filter
        binding.chipAll.setBackgroundResource(if (filter == "All") R.drawable.bg_pill_active else R.drawable.bg_pill_inactive)
        binding.chipActive.setBackgroundResource(if (filter == "Active") R.drawable.bg_pill_active else R.drawable.bg_pill_inactive)
        binding.chipCompleted.setBackgroundResource(if (filter == "Completed") R.drawable.bg_pill_active else R.drawable.bg_pill_inactive)
        applyFilters()
    }

    private fun applyFilters() {
        val filtered = when(currentFilter) {
            "Active" -> allStreaks.filter { !it.isArchived }
            "Completed" -> allStreaks.filter { it.isArchived }
            else -> allStreaks
        }
        adapter.submitList(filtered)
    }

    private fun toggleStreak(streak: Streak) {
        val db = AppDatabase.getInstance(requireContext()).writableDatabase
        val todayStr = dateFormat.format(Date())
        
        var newCount = streak.count
        var newDate: String? = todayStr
        var newLongest = streak.longestStreak

        if (streak.lastTickDate == todayStr) {
            newCount = maxOf(0, streak.count - 1)
            val cal = Calendar.getInstance()
            cal.add(Calendar.DAY_OF_YEAR, -1)
            newDate = dateFormat.format(cal.time)
            if (newCount == 0) newDate = null
        } else {
            var isSequential = false
            if (streak.lastTickDate != null) {
                val cal = Calendar.getInstance()
                cal.add(Calendar.DAY_OF_YEAR, -1)
                val yesterdayStr = dateFormat.format(cal.time)
                if (streak.lastTickDate == yesterdayStr) {
                    isSequential = true
                }
            }
            if (isSequential) {
                newCount += 1
            } else {
                newCount = 1
            }
            if (newCount > newLongest) newLongest = newCount
        }

        val stmt = db.compileStatement("UPDATE streaks SET count = ?, last_tick_date = ?, longest_streak = ? WHERE id = ?")
        stmt.bindLong(1, newCount.toLong())
        if (newDate == null) stmt.bindNull(2) else stmt.bindString(2, newDate)
        stmt.bindLong(3, newLongest.toLong())
        stmt.bindLong(4, streak.id)
        stmt.executeUpdateDelete()

        loadData()
    }

    private fun showAddDialog() {
        val context = requireContext()
        val layout = LinearLayout(context)
        layout.orientation = LinearLayout.VERTICAL
        layout.setPadding(40, 20, 40, 20)

        val emojiInput = EditText(context)
        emojiInput.hint = "Emoji (e.g. 🔥)"
        layout.addView(emojiInput)

        val titleInput = EditText(context)
        titleInput.hint = "Habit title"
        layout.addView(titleInput)

        val descInput = EditText(context)
        descInput.hint = "Short description"
        layout.addView(descInput)

        AlertDialog.Builder(context)
            .setTitle("New Streak")
            .setView(layout)
            .setPositiveButton("Save") { _, _ ->
                val emoji = emojiInput.text.toString().trim().ifEmpty { "🔥" }
                val title = titleInput.text.toString().trim()
                val desc = descInput.text.toString().trim()
                if (title.isNotEmpty()) {
                    val db = AppDatabase.getInstance(context).writableDatabase
                    val stmt = db.compileStatement("INSERT INTO streaks (title, description, emoji, count, longest_streak, is_archived) VALUES (?, ?, ?, 0, 0, 0)")
                    stmt.bindString(1, title)
                    stmt.bindString(2, desc)
                    stmt.bindString(3, emoji)
                    stmt.executeInsert()
                    loadData()
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
