package com.notestreak

import android.app.NotificationChannel
import android.app.NotificationChannelGroup
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationCompat
import java.util.Calendar

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        
        if (action == "ACTION_MARK_DONE") {
            val streakId = intent.getLongExtra("EXTRA_ID", 0L)
            if (streakId > 0) markStreakDone(context, streakId)
            val notifManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            notifManager.cancel((3000 + streakId).toInt())
            return
        }
        
        if (action == "ACTION_SNOOZE") {
            val id = intent.getLongExtra("EXTRA_ID", 0L)
            val type = intent.getStringExtra("EXTRA_TYPE") ?: return
            val title = intent.getStringExtra("EXTRA_TITLE") ?: ""
            val text = intent.getStringExtra("EXTRA_TEXT") ?: ""
            val soundUri = intent.getStringExtra("EXTRA_SOUND")
            
            val notifManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val baseId = when (type) {
                "NOTE" -> 1000
                "ALARM" -> 2000
                "STREAK" -> 3000
                "EXAM" -> 4000
                else -> 0
            }
            notifManager.cancel(baseId + id.toInt())
            
            // Snooze logic (re-schedule for 10 mins)
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as android.app.AlarmManager
            val snoozeIntent = Intent(context, AlarmReceiver::class.java).apply {
                putExtra("EXTRA_TYPE", type)
                putExtra("EXTRA_ID", id)
                putExtra("EXTRA_TITLE", title)
                putExtra("EXTRA_TEXT", text)
                putExtra("EXTRA_SOUND", soundUri)
            }
            val pi = PendingIntent.getBroadcast(
                context, (baseId + id).toInt(), snoozeIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            try {
                alarmManager.setExactAndAllowWhileIdle(android.app.AlarmManager.RTC_WAKEUP, System.currentTimeMillis() + 10 * 60 * 1000, pi)
            } catch (e: SecurityException) {
                // Ignore
            }
            return
        }

        val type = intent.getStringExtra("EXTRA_TYPE") ?: return
        val id = intent.getLongExtra("EXTRA_ID", 0L)
        val title = intent.getStringExtra("EXTRA_TITLE") ?: "Reminder"
        val text = intent.getStringExtra("EXTRA_TEXT") ?: ""
        val soundUriStr = intent.getStringExtra("EXTRA_SOUND")

        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        
        val contentIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        val pendingIntent = PendingIntent.getActivity(
            context, id.toInt(), contentIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val channelId = getOrCreateChannel(notificationManager, type, soundUriStr)

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.ic_menu_edit)
            .setContentTitle(title)
            .setContentText(text)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)

        if (type == "STREAK") {
            val markDoneIntent = Intent(context, AlarmReceiver::class.java).apply {
                this.action = "ACTION_MARK_DONE"
                putExtra("EXTRA_ID", id)
            }
            val markDonePi = PendingIntent.getBroadcast(
                context, (3000 + id).toInt(), markDoneIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(android.R.drawable.ic_menu_edit, "Mark done", markDonePi)
        } else if (type == "ALARM") {
            val snoozeIntent = Intent(context, AlarmReceiver::class.java).apply {
                this.action = "ACTION_SNOOZE"
                putExtra("EXTRA_TYPE", type)
                putExtra("EXTRA_ID", id)
                putExtra("EXTRA_TITLE", title)
                putExtra("EXTRA_TEXT", text)
                putExtra("EXTRA_SOUND", soundUriStr)
            }
            val snoozePi = PendingIntent.getBroadcast(
                context, (2000 + id).toInt(), snoozeIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(android.R.drawable.ic_popup_reminder, "Snooze 10m", snoozePi)
        }

        val notifId = when (type) {
            "NOTE" -> 1000 + id.toInt()
            "ALARM" -> 2000 + id.toInt()
            "STREAK" -> 3000 + id.toInt()
            "EXAM" -> 4000 + id.toInt()
            else -> id.toInt()
        }

        notificationManager.notify(notifId, builder.build())
    }
    
    private fun markStreakDone(context: Context, id: Long) {
        val db = AppDatabase.getInstance(context).writableDatabase
        val cursor = db.rawQuery("SELECT count, last_tick_date, longest_streak FROM streaks WHERE id = ?", arrayOf(id.toString()))
        if (cursor.moveToFirst()) {
            val count = cursor.getInt(0)
            val lastTick = cursor.getString(1)
            var longest = cursor.getInt(2)
            
            val todayStr = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault()).format(java.util.Date())
            if (lastTick != todayStr) {
                val newCount = count + 1
                if (newCount > longest) longest = newCount
                db.execSQL("UPDATE streaks SET count = ?, last_tick_date = ?, longest_streak = ? WHERE id = ?", arrayOf(newCount, todayStr, longest, id))
            }
        }
        cursor.close()
    }

    private fun getOrCreateChannel(manager: NotificationManager, type: String, soundUriStr: String?): String {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return "default"
        
        val groupId = type.lowercase()
        if (manager.notificationChannelGroups.none { it.id == groupId }) {
            manager.createNotificationChannelGroup(NotificationChannelGroup(groupId, type + "s"))
        }
        
        val safeUriStr = soundUriStr ?: Settings.System.DEFAULT_NOTIFICATION_URI.toString()
        val channelId = groupId + "_" + safeUriStr.hashCode()
        
        if (manager.getNotificationChannel(channelId) == null) {
            val channel = NotificationChannel(channelId, "$type: Custom Sound", NotificationManager.IMPORTANCE_HIGH)
            channel.group = groupId
            val audioAttr = AudioAttributes.Builder()
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                .build()
            channel.setSound(Uri.parse(safeUriStr), audioAttr)
            manager.createNotificationChannel(channel)
        }
        return channelId
    }
}
