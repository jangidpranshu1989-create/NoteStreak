package com.notestreak

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import com.notestreak.databinding.ActivityAlarmEditorBinding
import java.util.Calendar

class AlarmEditorActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAlarmEditorBinding
    private var alarmId: Long = 0L
    private var soundUri: String? = null

    private val soundPickerLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == RESULT_OK) {
            soundUri = result.data?.getStringExtra("EXTRA_SELECTED_URI")
            Toast.makeText(this, "Sound updated", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAlarmEditorBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.timePicker.setIs24HourView(false)

        alarmId = intent.getLongExtra("EXTRA_ALARM_ID", 0L)
        if (alarmId > 0) loadAlarm()

        binding.btnBack.setOnClickListener { finish() }
        binding.btnSave.setOnClickListener { saveAlarm() }
        binding.btnSound.setOnClickListener {
            val intent = Intent(this, SoundPickerActivity::class.java)
            intent.putExtra("EXTRA_CURRENT_URI", soundUri ?: "")
            soundPickerLauncher.launch(intent)
        }
    }

    private fun loadAlarm() {
        val db = AppDatabase.getInstance(this).readableDatabase
        val cursor = db.rawQuery("SELECT label, time_hour, time_minute, repeat_days, notes, sound_uri FROM alarms WHERE id = ?", arrayOf(alarmId.toString()))
        if (cursor.moveToFirst()) {
            binding.etLabel.setText(cursor.getString(0))
            binding.timePicker.hour = cursor.getInt(1)
            binding.timePicker.minute = cursor.getInt(2)
            val days = cursor.getString(3).split(",")
            binding.btnMon.isChecked = days.contains("1")
            binding.btnTue.isChecked = days.contains("2")
            binding.btnWed.isChecked = days.contains("3")
            binding.btnThu.isChecked = days.contains("4")
            binding.btnFri.isChecked = days.contains("5")
            binding.btnSat.isChecked = days.contains("6")
            binding.btnSun.isChecked = days.contains("7")
            binding.etNotes.setText(cursor.getString(4))
            soundUri = cursor.getString(5)
        }
        cursor.close()
    }

    private fun saveAlarm() {
        val label = binding.etLabel.text.toString().trim().ifEmpty { "Alarm" }
        val hour = binding.timePicker.hour
        val minute = binding.timePicker.minute
        val notes = binding.etNotes.text.toString()
        
        val days = mutableListOf<String>()
        if (binding.btnMon.isChecked) days.add("1")
        if (binding.btnTue.isChecked) days.add("2")
        if (binding.btnWed.isChecked) days.add("3")
        if (binding.btnThu.isChecked) days.add("4")
        if (binding.btnFri.isChecked) days.add("5")
        if (binding.btnSat.isChecked) days.add("6")
        if (binding.btnSun.isChecked) days.add("7")
        val repeatDays = days.joinToString(",")

        val db = AppDatabase.getInstance(this).writableDatabase
        
        if (alarmId == 0L) {
            val stmt = db.compileStatement("INSERT INTO alarms (label, time_hour, time_minute, repeat_days, notes, sound_uri, is_active) VALUES (?, ?, ?, ?, ?, ?, 1)")
            stmt.bindString(1, label)
            stmt.bindLong(2, hour.toLong())
            stmt.bindLong(3, minute.toLong())
            stmt.bindString(4, repeatDays)
            stmt.bindString(5, notes)
            if (soundUri != null) stmt.bindString(6, soundUri) else stmt.bindNull(6)
            alarmId = stmt.executeInsert()
        } else {
            val stmt = db.compileStatement("UPDATE alarms SET label=?, time_hour=?, time_minute=?, repeat_days=?, notes=?, sound_uri=?, is_active=1 WHERE id=?")
            stmt.bindString(1, label)
            stmt.bindLong(2, hour.toLong())
            stmt.bindLong(3, minute.toLong())
            stmt.bindString(4, repeatDays)
            stmt.bindString(5, notes)
            if (soundUri != null) stmt.bindString(6, soundUri) else stmt.bindNull(6)
            stmt.bindLong(7, alarmId)
            stmt.executeUpdateDelete()
        }

        scheduleAlarm(alarmId, label, hour, minute, soundUri)
        finish()
    }

    private fun scheduleAlarm(id: Long, label: String, hour: Int, minute: Int, soundUri: String?) {
        val alarmManager = getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(this, AlarmReceiver::class.java).apply {
            putExtra("EXTRA_TYPE", "ALARM")
            putExtra("EXTRA_ID", id)
            putExtra("EXTRA_TITLE", label)
            putExtra("EXTRA_TEXT", "It's time!")
            putExtra("EXTRA_SOUND", soundUri)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            this, (2000 + id).toInt(), intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
        }
        
        if (cal.timeInMillis <= System.currentTimeMillis()) {
            cal.add(Calendar.DAY_OF_YEAR, 1)
        }
        
        try {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, cal.timeInMillis, pendingIntent)
        } catch (e: SecurityException) {
            Toast.makeText(this, "Please grant exact alarm permission", Toast.LENGTH_LONG).show()
        }
    }
}
