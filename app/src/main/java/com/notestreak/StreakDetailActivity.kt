package com.notestreak

import android.os.Bundle
import android.view.View
import android.widget.PopupMenu
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.notestreak.databinding.ActivityStreakDetailBinding
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class StreakDetailActivity : AppCompatActivity() {

    private lateinit var binding: ActivityStreakDetailBinding
    private var streakId: Long = 0L
    private val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
    private var isArchived = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityStreakDetailBinding.inflate(layoutInflater)
        setContentView(binding.root)

        streakId = intent.getLongExtra("EXTRA_STREAK_ID", 0L)
        if (streakId > 0) {
            loadStreak()
        }

        binding.btnBack.setOnClickListener { finish() }
        binding.btnMenu.setOnClickListener { showMenu(it) }
        binding.btnMarkToday.setOnClickListener {
            markToday()
        }
    }

    private fun loadStreak() {
        val db = AppDatabase.getInstance(this).readableDatabase
        val cursor = db.rawQuery("SELECT title, description, emoji, count, longest_streak, last_tick_date, is_archived FROM streaks WHERE id = ?", arrayOf(streakId.toString()))
        if (cursor.moveToFirst()) {
            binding.tvTitle.text = cursor.getString(0)
            binding.tvDescription.text = cursor.getString(1) ?: ""
            binding.tvEmoji.text = cursor.getString(2)
            binding.tvCurrentStreak.text = cursor.getInt(3).toString()
            binding.tvLongestStreak.text = "Longest streak: " + cursor.getInt(4) + " days"
            
            val lastTick = cursor.getString(5)
            isArchived = cursor.getInt(6) == 1
            
            val todayStr = dateFormat.format(Date())
            if (lastTick == todayStr) {
                binding.btnMarkToday.text = "COMPLETED TODAY"
                binding.btnMarkToday.isEnabled = false
                binding.btnMarkToday.backgroundTintList = android.content.res.ColorStateList.valueOf(getColor(R.color.status_green))
            } else {
                binding.btnMarkToday.text = "MARK TODAY"
                binding.btnMarkToday.isEnabled = true
                binding.btnMarkToday.backgroundTintList = android.content.res.ColorStateList.valueOf(getColor(R.color.violet_accent))
            }
            
            // Build the 7-day strip (just UI mock for now based on if today is ticked)
            // In a real app we'd track each individual day ticked, but we only have `last_tick_date` and `count`.
            // So we'll extrapolate: if ticked today, then the past `count` days are checked.
            val count = cursor.getInt(3)
            val weekViews = listOf(binding.day1, binding.day2, binding.day3, binding.day4, binding.day5, binding.day6, binding.day7)
            val cal = Calendar.getInstance()
            // Assume day7 is today
            for (i in 6 downTo 0) {
                val dayName = SimpleDateFormat("E", Locale.getDefault()).format(cal.time).first().toString()
                weekViews[i].text = dayName
                
                // Extremely simple visualization extrapolation
                val daysAgo = 6 - i
                if (lastTick == todayStr && daysAgo < count) {
                    weekViews[i].setTextColor(getColor(R.color.violet_accent))
                } else if (lastTick != todayStr && (daysAgo - 1) < count && daysAgo > 0) {
                    weekViews[i].setTextColor(getColor(R.color.violet_accent))
                } else {
                    weekViews[i].setTextColor(getColor(R.color.text_secondary))
                }
                
                cal.add(Calendar.DAY_OF_YEAR, -1)
            }

        }
        cursor.close()
    }

    private fun markToday() {
        val db = AppDatabase.getInstance(this).writableDatabase
        val todayStr = dateFormat.format(Date())
        
        var count = 0
        var longest = 0
        var lastTick: String? = null
        
        var c = db.rawQuery("SELECT count, longest_streak, last_tick_date FROM streaks WHERE id = ?", arrayOf(streakId.toString()))
        if (c.moveToFirst()) {
            count = c.getInt(0)
            longest = c.getInt(1)
            lastTick = c.getString(2)
        }
        c.close()

        if (lastTick == todayStr) return

        var isSequential = false
        if (lastTick != null) {
            val cal = Calendar.getInstance()
            cal.add(Calendar.DAY_OF_YEAR, -1)
            val yesterdayStr = dateFormat.format(cal.time)
            if (lastTick == yesterdayStr) isSequential = true
        }
        
        if (isSequential) count += 1 else count = 1
        if (count > longest) longest = count

        val stmt = db.compileStatement("UPDATE streaks SET count = ?, last_tick_date = ?, longest_streak = ? WHERE id = ?")
        stmt.bindLong(1, count.toLong())
        stmt.bindString(2, todayStr)
        stmt.bindLong(3, longest.toLong())
        stmt.bindLong(4, streakId)
        stmt.executeUpdateDelete()

        loadStreak()
    }

    private fun showMenu(anchor: View) {
        val popup = PopupMenu(this, anchor)
        popup.menu.add(0, 1, 0, if (isArchived) "Unarchive" else "Archive")
        popup.menu.add(0, 2, 1, "Delete")
        popup.setOnMenuItemClickListener {
            when (it.itemId) {
                1 -> {
                    val db = AppDatabase.getInstance(this).writableDatabase
                    db.execSQL("UPDATE streaks SET is_archived = ? WHERE id = ?", arrayOf(if (isArchived) 0 else 1, streakId))
                    finish()
                    true
                }
                2 -> {
                    AlertDialog.Builder(this)
                        .setTitle("Delete")
                        .setMessage("Are you sure?")
                        .setPositiveButton("Delete") { _, _ ->
                            val db = AppDatabase.getInstance(this).writableDatabase
                            db.execSQL("DELETE FROM streaks WHERE id = ?", arrayOf(streakId))
                            finish()
                        }
                        .setNegativeButton("Cancel", null)
                        .show()
                    true
                }
                else -> false
            }
        }
        popup.show()
    }
}
