package com.notestreak

import android.app.AlarmManager
import android.app.DatePickerDialog
import android.app.PendingIntent
import android.app.TimePickerDialog
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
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
    private var isEditMode = false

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
            setEditMode(false)
        } else {
            setEditMode(true)
        }
        
        val initialAiPrompt = intent.getStringExtra("EXTRA_INITIAL_AI_PROMPT")
        if (!initialAiPrompt.isNullOrEmpty()) {
            Toast.makeText(this, "AI is analyzing your canvas selection...", Toast.LENGTH_SHORT).show()
            binding.btnAiAgent.isEnabled = false
            
            val systemPrompt = "You are an intelligent study assistant. Answer the user's question based on the selected canvas context. Format using Markdown."
            GroqApiClient.chat(systemPrompt, initialAiPrompt) { response ->
                runOnUiThread {
                    binding.btnAiAgent.isEnabled = true
                    if (response != null && !response.startsWith("Error:")) {
                        val summary = "## AI Solution\n\n$response"
                        val currentText = binding.etContent.text.toString()
                        binding.etContent.setText(currentText + "\n\n" + summary)
                        setEditMode(false)
                    } else {
                        Toast.makeText(this, "AI Failed: ${response ?: "Unknown error"}", Toast.LENGTH_LONG).show()
                    }
                }
            }
        }

        binding.btnBack.setOnClickListener { finish() }
        binding.btnSave.setOnClickListener { saveNote() }
        binding.btnSaveTop.setOnClickListener { saveNote() }
        binding.btnReminder.setOnClickListener { showReminderDialog() }
        binding.btnEditToggle.setOnClickListener { toggleEditMode() }
        binding.btnAiAgent.setOnClickListener {
            val currentContent = binding.etContent.text.toString().trim()
            if (currentContent.isEmpty()) {
                Toast.makeText(this, "Please write some notes first for AI to summarize.", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            
            Toast.makeText(this, "AI is analyzing your notes...", Toast.LENGTH_SHORT).show()
            binding.btnAiAgent.isEnabled = false
            
            val systemPrompt = "You are a study assistant. Summarize the following notes with key points, and suggest a revision schedule. Format using Markdown. Do not ask questions, just provide the summary."
            GroqApiClient.chat(systemPrompt, currentContent) { response ->
                runOnUiThread {
                    binding.btnAiAgent.isEnabled = true
                    if (response != null && !response.startsWith("Error:")) {
                        val summary = "## AI Summary\n\n$response\n\n---\n\n## Original Notes\n\n$currentContent"
                        binding.etContent.setText(summary)
                        setEditMode(false)
                        Toast.makeText(this, "AI Summary Generated!", Toast.LENGTH_SHORT).show()
                    } else {
                        Toast.makeText(this, "AI Failed: ${response ?: "Unknown error"}", Toast.LENGTH_LONG).show()
                    }
                }
            }
        }
    }

    private fun setEditMode(edit: Boolean) {
        isEditMode = edit
        if (edit) {
            binding.markdownView.visibility = View.GONE
            binding.etContent.visibility = View.VISIBLE
            binding.btnEditToggle.setImageResource(android.R.drawable.ic_menu_view)
            binding.btnEditToggle.backgroundTintList = getColorStateList(R.color.surface_charcoal)
            binding.btnEditToggle.imageTintList = getColorStateList(R.color.text_secondary)
            binding.btnEditToggle.tooltipText = "Read Mode"
        } else {
            binding.etContent.visibility = View.GONE
            binding.markdownView.visibility = View.VISIBLE
            binding.markdownView.setMarkdown(binding.etContent.text.toString())
            binding.btnEditToggle.setImageResource(android.R.drawable.ic_menu_edit)
            binding.btnEditToggle.backgroundTintList = getColorStateList(R.color.violet_accent)
            binding.btnEditToggle.imageTintList = getColorStateList(R.color.white)
            binding.btnEditToggle.tooltipText = "Edit Mode"
        }
    }
    
    private fun toggleEditMode() {
        setEditMode(!isEditMode)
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
        
        setEditMode(false)
        Toast.makeText(this, "Note saved", Toast.LENGTH_SHORT).show()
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
