package com.notestreak.fragments

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.PopupMenu
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.notestreak.AlarmEditorActivity
import com.notestreak.AppDatabase
import com.notestreak.ExamEditorActivity
import com.notestreak.NoteEditorActivity
import com.notestreak.R
import com.notestreak.adapters.NotesAdapter
import com.notestreak.databinding.FragmentHomeBinding
import com.notestreak.databinding.ItemCalendarDayBinding
import com.notestreak.models.Note
import com.google.android.material.bottomnavigation.BottomNavigationView
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class HomeFragment : Fragment() {

    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!
    private lateinit var notesAdapter: NotesAdapter

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentHomeBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        
        setupGreeting()
        
        
        val prefs = requireContext().getSharedPreferences("user_prefs", android.content.Context.MODE_PRIVATE)
        binding.tvGreeting.text = prefs.getString("user_name", "Student")
        
        // Settings removed

        binding.tvSeeAll.setOnClickListener {
            (requireActivity() as com.notestreak.MainActivity).selectTab("NOTES")
        }
        
        binding.cardNotes.setOnClickListener { (requireActivity() as com.notestreak.MainActivity).selectTab("NOTES") }
        binding.cardAlarms.setOnClickListener { 
            requireActivity().supportFragmentManager.beginTransaction()
                .replace(R.id.nav_host_fragment, com.notestreak.fragments.AlarmsFragment())
                .addToBackStack(null)
                .commit()
        }
        binding.cardStreaks.setOnClickListener { (requireActivity() as com.notestreak.MainActivity).selectTab("STREAKS") }
        binding.cardExams.setOnClickListener { (requireActivity() as com.notestreak.MainActivity).selectTab("EXAMS") }

        binding.tvMonthYear.setOnClickListener {
            requireActivity().supportFragmentManager.beginTransaction()
                .replace(R.id.nav_host_fragment, com.notestreak.fragments.CalendarFragment())
                .addToBackStack(null)
                .commit()
        }

        notesAdapter = NotesAdapter(
            onClick = { note -> 
                val intent = Intent(requireContext(), NoteEditorActivity::class.java)
                intent.putExtra("EXTRA_NOTE_ID", note.id)
                startActivity(intent)
            },
            onMenuClick = { _, _ -> /* disable menu in home */ }
        )
        binding.rvRecentNotes.layoutManager = LinearLayoutManager(requireContext())
        binding.rvRecentNotes.adapter = notesAdapter
    }

    override fun onResume() {
        super.onResume()
        loadStats()
        setupCalendar()
        loadRecentNotes()
    }

    private fun setupGreeting() {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val greeting = when (hour) {
            in 0..11 -> "Good morning"
            in 12..16 -> "Good afternoon"
            else -> "Good evening"
        }
        binding.tvGreeting.text = "$greeting, NoteStreak"
    }

    private fun loadStats() {
        val db = AppDatabase.getInstance(requireContext()).readableDatabase
        val now = System.currentTimeMillis()
        val todayStr = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())

        var notes = 0
        var alarms = 0
        var streaks = 0
        var streaksDone = 0
        var exams = 0

        var cursor = db.rawQuery("SELECT COUNT(*) FROM notes", null)
        if (cursor.moveToFirst()) notes = cursor.getInt(0)
        cursor.close()

        cursor = db.rawQuery("SELECT COUNT(*) FROM alarms WHERE is_active = 1", null)
        if (cursor.moveToFirst()) alarms = cursor.getInt(0)
        cursor.close()

        cursor = db.rawQuery("SELECT count, last_tick_date FROM streaks WHERE is_archived = 0", null)
        while (cursor.moveToNext()) {
            streaks++
            if (cursor.getString(1) == todayStr) streaksDone++
        }
        cursor.close()

        cursor = db.rawQuery("SELECT COUNT(*) FROM exams WHERE date_millis > ?", arrayOf(now.toString()))
        if (cursor.moveToFirst()) exams = cursor.getInt(0)
        cursor.close()

        binding.tvStatNotes.text = notes.toString()
        binding.tvStatAlarms.text = "$alarms Active"
        binding.tvStatStreaks.text = "$streaks Ongoing"
        binding.tvStatExams.text = "$exams Upcoming"
        // Today focus progress is no longer progress bar in the new UI, just text
        // or a different style. Actually, there's no progress bar in the new design
        // for today's focus, just a button "View". So we don't bind to pbToday.
    }

    private fun setupCalendar() {
        val cal = Calendar.getInstance()
        val monthYearStr = SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(cal.time)
        binding.tvMonthYear.text = monthYearStr

        val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val today = cal.get(Calendar.DAY_OF_MONTH)
        
        cal.set(Calendar.DAY_OF_MONTH, 1)
        val firstDayOfWeek = cal.get(Calendar.DAY_OF_WEEK) - 1

        val days = mutableListOf<Int?>()
        for (i in 0 until firstDayOfWeek) {
            days.add(null)
        }
        for (i in 1..daysInMonth) {
            days.add(i)
        }

        val eventDays = mutableSetOf<Int>()
        val db = AppDatabase.getInstance(requireContext()).readableDatabase
        val monthStart = cal.apply { set(Calendar.DAY_OF_MONTH, 1); set(Calendar.HOUR_OF_DAY, 0) }.timeInMillis
        val monthEnd = cal.apply { set(Calendar.DAY_OF_MONTH, daysInMonth); set(Calendar.HOUR_OF_DAY, 23) }.timeInMillis
        
        var c = db.rawQuery("SELECT date_millis FROM exams WHERE date_millis BETWEEN ? AND ?", arrayOf(monthStart.toString(), monthEnd.toString()))
        while (c.moveToNext()) {
            val tCal = Calendar.getInstance().apply { timeInMillis = c.getLong(0) }
            eventDays.add(tCal.get(Calendar.DAY_OF_MONTH))
        }
        c.close()

        val adapter = CalendarAdapter(days, today, eventDays)
        binding.rvCalendar.layoutManager = GridLayoutManager(requireContext(), 7)
        binding.rvCalendar.adapter = adapter
    }
    
    private fun loadRecentNotes() {
        val db = AppDatabase.getInstance(requireContext()).readableDatabase
        val cursor = db.rawQuery("SELECT id, title, content, subject, is_favorite, updated_at, reminder_time, sound_uri FROM notes ORDER BY updated_at DESC LIMIT 3", null)
        val list = mutableListOf<Note>()
        while (cursor.moveToNext()) {
            list.add(
                Note(
                    id = cursor.getLong(0),
                    title = cursor.getString(1),
                    content = cursor.getString(2),
                    subject = cursor.getString(3),
                    isFavorite = cursor.getInt(4) == 1,
                    updatedAt = cursor.getLong(5),
                    reminderTime = cursor.getLong(6).takeIf { it > 0 },
                    soundUri = cursor.getString(7)
                )
            )
        }
        cursor.close()
        notesAdapter.submitList(list)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    inner class CalendarAdapter(
        private val days: List<Int?>, 
        private val today: Int,
        private val eventDays: Set<Int>
    ) : RecyclerView.Adapter<CalendarAdapter.DayViewHolder>() {

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): DayViewHolder {
            return DayViewHolder(ItemCalendarDayBinding.inflate(LayoutInflater.from(parent.context), parent, false))
        }

        override fun onBindViewHolder(holder: DayViewHolder, position: Int) {
            holder.bind(days[position])
        }

        override fun getItemCount() = days.size

        inner class DayViewHolder(private val b: ItemCalendarDayBinding) : RecyclerView.ViewHolder(b.root) {
            fun bind(day: Int?) {
                if (day == null) {
                    b.tvDayNumber.text = ""
                    b.vEventDot.visibility = View.INVISIBLE
                } else {
                    b.tvDayNumber.text = day.toString()
                    if (day == today) {
                        b.tvDayNumber.setBackgroundResource(R.drawable.bg_circle)
                        b.tvDayNumber.backgroundTintList = android.content.res.ColorStateList.valueOf(requireContext().getColor(R.color.violet_accent))
                    } else {
                        b.tvDayNumber.background = null
                    }
                    b.vEventDot.visibility = if (eventDays.contains(day)) View.VISIBLE else View.INVISIBLE
                }
            }
        }
    }
}
