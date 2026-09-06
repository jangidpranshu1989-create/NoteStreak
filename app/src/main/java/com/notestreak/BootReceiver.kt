package com.notestreak

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import java.util.Calendar

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            val db = AppDatabase.getInstance(context).readableDatabase
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val now = System.currentTimeMillis()

            // Notes
            var cursor = db.rawQuery("SELECT id, title, content, reminder_time, sound_uri FROM notes WHERE reminder_time > ?", arrayOf(now.toString()))
            while (cursor.moveToNext()) {
                scheduleAlarm(context, alarmManager, "NOTE", cursor.getLong(0), cursor.getString(1), cursor.getString(2), cursor.getLong(3), cursor.getString(4))
            }
            cursor.close()

            // Alarms
            cursor = db.rawQuery("SELECT id, label, time_hour, time_minute, sound_uri FROM alarms WHERE is_active = 1", null)
            while (cursor.moveToNext()) {
                val cal = Calendar.getInstance().apply {
                    set(Calendar.HOUR_OF_DAY, cursor.getInt(2))
                    set(Calendar.MINUTE, cursor.getInt(3))
                    set(Calendar.SECOND, 0)
                }
                if (cal.timeInMillis <= now) cal.add(Calendar.DAY_OF_YEAR, 1)
                scheduleAlarm(context, alarmManager, "ALARM", cursor.getLong(0), cursor.getString(1), "It's time!", cal.timeInMillis, cursor.getString(4))
            }
            cursor.close()

            // Streaks
            cursor = db.rawQuery("SELECT id, title, reminder_hour, reminder_minute, sound_uri FROM streaks WHERE reminder_hour IS NOT NULL", null)
            while (cursor.moveToNext()) {
                val cal = Calendar.getInstance().apply {
                    set(Calendar.HOUR_OF_DAY, cursor.getInt(2))
                    set(Calendar.MINUTE, cursor.getInt(3))
                    set(Calendar.SECOND, 0)
                }
                if (cal.timeInMillis <= now) cal.add(Calendar.DAY_OF_YEAR, 1)
                scheduleAlarm(context, alarmManager, "STREAK", cursor.getLong(0), cursor.getString(1), "Daily reminder", cal.timeInMillis, cursor.getString(4))
            }
            cursor.close()

            // Exams
            cursor = db.rawQuery("SELECT id, test_name, reminder_time, sound_uri FROM exams WHERE reminder_time > ?", arrayOf(now.toString()))
            while (cursor.moveToNext()) {
                scheduleAlarm(context, alarmManager, "EXAM", cursor.getLong(0), cursor.getString(1), "Upcoming exam study reminder", cursor.getLong(2), cursor.getString(3))
            }
            cursor.close()
        }
    }

    private fun scheduleAlarm(context: Context, alarmManager: AlarmManager, type: String, id: Long, title: String, text: String, timeMillis: Long, soundUri: String?) {
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            putExtra("EXTRA_TYPE", type)
            putExtra("EXTRA_ID", id)
            putExtra("EXTRA_TITLE", title)
            putExtra("EXTRA_TEXT", text)
            putExtra("EXTRA_SOUND", soundUri)
        }
        val baseId = when(type) {
            "NOTE" -> 1000
            "ALARM" -> 2000
            "STREAK" -> 3000
            "EXAM" -> 4000
            else -> 0
        }
        val pi = PendingIntent.getBroadcast(
            context, baseId + id.toInt(), intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        try {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, timeMillis, pi)
        } catch (e: SecurityException) {
            // Can't schedule if permission denied
        }
    }
}
