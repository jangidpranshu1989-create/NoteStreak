package com.notestreak

import android.app.AlarmManager
import android.app.DatePickerDialog
import android.app.PendingIntent
import android.app.TimePickerDialog
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.notestreak.databinding.ActivityExamEditorBinding
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class ExamEditorActivity : AppCompatActivity() {

    private lateinit var binding: ActivityExamEditorBinding
    private var examId: Long = 0L
    private var dateMillis: Long = System.currentTimeMillis()
    private val dateFormat = SimpleDateFormat("MMM dd, yyyy", Locale.getDefault())

    private var reminderTime: Long? = null
    private var soundUri: String? = null

    private val soundPickerLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == RESULT_OK) {
            soundUri = result.data?.getStringExtra("EXTRA_SELECTED_URI")
            Toast.makeText(this, "Sound updated", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityExamEditorBinding.inflate(layoutInflater)
        setContentView(binding.root)

        examId = intent.getLongExtra("EXTRA_EXAM_ID", 0L)
        if (examId > 0) {
            loadExam()
        } else {
            updateDateButton()
        }

        binding.btnBack.setOnClickListener { finish() }
        binding.btnSave.setOnClickListener { saveExam() }
        binding.btnDate.setOnClickListener { pickDate() }
        binding.btnReminder.setOnClickListener { showReminderDialog() }
    }

    private fun loadExam() {
        val db = AppDatabase.getInstance(this).readableDatabase
        val cursor = db.rawQuery("SELECT subject, test_name, date_millis, marks_obtained, total_marks, notes, reminder_time, sound_uri FROM exams WHERE id = ?", arrayOf(examId.toString()))
        if (cursor.moveToFirst()) {
            binding.etSubject.setText(cursor.getString(0))
            binding.etTestName.setText(cursor.getString(1))
            dateMillis = cursor.getLong(2)
            binding.etMarksObtained.setText(cursor.getFloat(3).toString())
            binding.etTotalMarks.setText(cursor.getFloat(4).toString())
            binding.etNotes.setText(cursor.getString(5))
            val rem = cursor.getLong(6)
            if (rem > 0) reminderTime = rem
            soundUri = cursor.getString(7)
            updateDateButton()
        }
        cursor.close()
    }

    private fun updateDateButton() {
        binding.btnDate.text = dateFormat.format(dateMillis)
    }

    private fun pickDate() {
        val cal = Calendar.getInstance()
        cal.timeInMillis = dateMillis
        DatePickerDialog(this, { _, year, month, day ->
            cal.set(year, month, day)
            dateMillis = cal.timeInMillis
            updateDateButton()
        }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show()
    }

    private fun showReminderDialog() {
        val options = arrayOf("Pick Time", "Pick Sound", "Clear Reminder")
        AlertDialog.Builder(this)
            .setTitle("Study Reminder Settings")
            .setItems(options) { _, which ->
                when (which) {
                    0 -> pickReminderTime()
                    1 -> {
                        val intent = Intent(this, SoundPickerActivity::class.java)
                        intent.putExtra("EXTRA_CURRENT_URI", soundUri ?: "")
                        soundPickerLauncher.launch(intent)
                    }
                    2 -> {
                        reminderTime = null
                        soundUri = null
                        Toast.makeText(this, "Reminder cleared", Toast.LENGTH_SHORT).show()
                    }
                }
            }
            .show()
    }

    private fun pickReminderTime() {
        val calendar = Calendar.getInstance()
        DatePickerDialog(this, { _, year, month, day ->
            TimePickerDialog(this, { _, hour, minute ->
                val remCal = Calendar.getInstance().apply {
                    set(year, month, day, hour, minute, 0)
                }
                reminderTime = remCal.timeInMillis
                Toast.makeText(this, "Reminder set!", Toast.LENGTH_SHORT).show()
            }, calendar.get(Calendar.HOUR_OF_DAY), calendar.get(Calendar.MINUTE), true).show()
        }, calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH), calendar.get(Calendar.DAY_OF_MONTH)).show()
    }

    private fun saveExam() {
        val subject = binding.etSubject.text.toString().trim()
        val testName = binding.etTestName.text.toString().trim()
        val marksObtainedStr = binding.etMarksObtained.text.toString().trim()
        val totalMarksStr = binding.etTotalMarks.text.toString().trim()
        val notes = binding.etNotes.text.toString().trim()

        if (subject.isEmpty() || testName.isEmpty() || marksObtainedStr.isEmpty() || totalMarksStr.isEmpty()) {
            Toast.makeText(this, "Please fill in all required fields", Toast.LENGTH_SHORT).show()
            return
        }

        val marksObtained = marksObtainedStr.toFloatOrNull() ?: 0f
        val totalMarks = totalMarksStr.toFloatOrNull() ?: 0f

        val db = AppDatabase.getInstance(this).writableDatabase
        val remVal = reminderTime ?: 0L

        if (examId == 0L) {
            val stmt = db.compileStatement("INSERT INTO exams (subject, test_name, date_millis, marks_obtained, total_marks, notes, reminder_time, sound_uri) VALUES (?, ?, ?, ?, ?, ?, ?, ?)")
            stmt.bindString(1, subject)
            stmt.bindString(2, testName)
            stmt.bindLong(3, dateMillis)
            stmt.bindDouble(4, marksObtained.toDouble())
            stmt.bindDouble(5, totalMarks.toDouble())
            stmt.bindString(6, notes)
            stmt.bindLong(7, remVal)
            if (soundUri != null) stmt.bindString(8, soundUri) else stmt.bindNull(8)
            examId = stmt.executeInsert()
            
            // Contextual Automation: Auto-create study streak if score is low
            if (totalMarks > 0 && (marksObtained / totalMarks) < 0.5f) {
                val streakStmt = db.compileStatement("INSERT INTO streaks (title, description, emoji, count, longest_streak, is_archived) VALUES (?, ?, ?, ?, ?, ?)")
                streakStmt.bindString(1, "Study $subject")
                streakStmt.bindString(2, "Automatically created due to low score in $testName. Let's improve!")
                streakStmt.bindString(3, "📚")
                streakStmt.bindLong(4, 0)
                streakStmt.bindLong(5, 0)
                streakStmt.bindLong(6, 0)
                streakStmt.executeInsert()
                Toast.makeText(this, "Low score detected. Auto-created a study streak for $subject!", Toast.LENGTH_LONG).show()
                
                // Set an alarm for study
                val alarmIntent = Intent(this, AlarmReceiver::class.java).apply {
                    putExtra("EXTRA_TYPE", "STREAK")
                    putExtra("EXTRA_ID", 1L) // Dummy id
                    putExtra("EXTRA_TITLE", "Smart Revision: $subject")
                    putExtra("EXTRA_TEXT", "Time to study for $subject and improve your grades!")
                }
                val pendingIntent = PendingIntent.getBroadcast(
                    this, (5000 + examId).toInt(), alarmIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                val alarmManager = getSystemService(Context.ALARM_SERVICE) as AlarmManager
                // Schedule alarm 1 day from now
                val studyTime = System.currentTimeMillis() + 24 * 60 * 60 * 1000
                try {
                    alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, studyTime, pendingIntent)
                } catch (e: SecurityException) {
                    // Ignore
                }
            }
        } else {
            val stmt = db.compileStatement("UPDATE exams SET subject = ?, test_name = ?, date_millis = ?, marks_obtained = ?, total_marks = ?, notes = ?, reminder_time = ?, sound_uri = ? WHERE id = ?")
            stmt.bindString(1, subject)
            stmt.bindString(2, testName)
            stmt.bindLong(3, dateMillis)
            stmt.bindDouble(4, marksObtained.toDouble())
            stmt.bindDouble(5, totalMarks.toDouble())
            stmt.bindString(6, notes)
            stmt.bindLong(7, remVal)
            if (soundUri != null) stmt.bindString(8, soundUri) else stmt.bindNull(8)
            stmt.bindLong(9, examId)
            stmt.executeUpdateDelete()
        }

        if (reminderTime != null && reminderTime!! > System.currentTimeMillis()) {
            scheduleReminder(testName)
        }

        finish()
    }

    private fun scheduleReminder(testName: String) {
        val alarmManager = getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(this, AlarmReceiver::class.java).apply {
            putExtra("EXTRA_TYPE", "EXAM")
            putExtra("EXTRA_ID", examId)
            putExtra("EXTRA_TITLE", "Upcoming Exam: $testName")
            putExtra("EXTRA_TEXT", "Time to review your notes!")
            putExtra("EXTRA_SOUND", soundUri)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            this, (4000 + examId).toInt(), intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        try {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, reminderTime!!, pendingIntent)
        } catch (e: SecurityException) {
            Toast.makeText(this, "Please grant exact alarm permission", Toast.LENGTH_LONG).show()
        }
    }
}
