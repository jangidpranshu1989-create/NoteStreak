package com.notestreak

import android.app.AlarmManager
import android.app.DatePickerDialog
import android.app.PendingIntent
import android.app.TimePickerDialog
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.notestreak.databinding.ActivityNoteEditorBinding
import java.util.Calendar

class NoteEditorActivity : AppCompatActivity() {

    private lateinit var binding: ActivityNoteEditorBinding
    private var noteId: Long = 0L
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
        binding = ActivityNoteEditorBinding.inflate(layoutInflater)
        setContentView(binding.root)

        noteId = intent.getLongExtra("EXTRA_NOTE_ID", 0L)
        if (noteId > 0) {
            loadNote()
        }

        binding.btnBack.setOnClickListener { finish() }
        binding.btnSave.setOnClickListener { saveNote() }
        binding.btnReminder.setOnClickListener { showReminderDialog() }
    }

    private fun loadNote() {
        val db = AppDatabase.getInstance(this).readableDatabase
        val cursor = db.rawQuery("SELECT title, content, subject, reminder_time, sound_uri FROM notes WHERE id = ?", arrayOf(noteId.toString()))
        if (cursor.moveToFirst()) {
            binding.etTitle.setText(cursor.getString(0))
            binding.etContent.setText(cursor.getString(1))
            binding.etSubject.setText(cursor.getString(2))
            val rem = cursor.getLong(3)
            if (rem > 0) reminderTime = rem
            soundUri = cursor.getString(4)
        }
        cursor.close()
    }

    private fun showReminderDialog() {
        val options = arrayOf("Pick Time", "Pick Sound", "Clear Reminder")
        AlertDialog.Builder(this)
            .setTitle("Reminder Settings")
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

    private fun saveNote() {
        val title = binding.etTitle.text.toString().trim()
        val content = binding.etContent.text.toString().trim()
        val subject = binding.etSubject.text.toString().trim()
        if (title.isEmpty() && content.isEmpty()) {
            finish()
            return
        }

        val db = AppDatabase.getInstance(this).writableDatabase
        val now = System.currentTimeMillis()
        val remVal = reminderTime ?: 0L

        if (noteId == 0L) {
            val stmt = db.compileStatement("INSERT INTO notes (title, content, subject, updated_at, reminder_time, sound_uri) VALUES (?, ?, ?, ?, ?, ?)")
            stmt.bindString(1, title)
            stmt.bindString(2, content)
            stmt.bindString(3, subject)
            stmt.bindLong(4, now)
            stmt.bindLong(5, remVal)
            if (soundUri != null) stmt.bindString(6, soundUri) else stmt.bindNull(6)
            noteId = stmt.executeInsert()
        } else {
            val stmt = db.compileStatement("UPDATE notes SET title = ?, content = ?, subject = ?, updated_at = ?, reminder_time = ?, sound_uri = ? WHERE id = ?")
            stmt.bindString(1, title)
            stmt.bindString(2, content)
            stmt.bindString(3, subject)
            stmt.bindLong(4, now)
            stmt.bindLong(5, remVal)
            if (soundUri != null) stmt.bindString(6, soundUri) else stmt.bindNull(6)
            stmt.bindLong(7, noteId)
            stmt.executeUpdateDelete()
        }

        if (reminderTime != null && reminderTime!! > System.currentTimeMillis()) {
            scheduleReminder(title, content)
        }
        
        val intent = Intent(this, WidgetProvider::class.java).apply {
            action = android.appwidget.AppWidgetManager.ACTION_APPWIDGET_UPDATE
        }
        sendBroadcast(intent)
        finish()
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

    private fun scheduleReminder(title: String, content: String) {
        val alarmManager = getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(this, AlarmReceiver::class.java).apply {
            putExtra("EXTRA_TYPE", "NOTE")
            putExtra("EXTRA_ID", noteId)
            putExtra("EXTRA_TITLE", title)
            putExtra("EXTRA_TEXT", content)
            putExtra("EXTRA_SOUND", soundUri)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            this, (1000 + noteId).toInt(), intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        
        try {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, reminderTime!!, pendingIntent)
        } catch (e: SecurityException) {
            Toast.makeText(this, "Please grant exact alarm permission", Toast.LENGTH_LONG).show()
        }
    }
}
