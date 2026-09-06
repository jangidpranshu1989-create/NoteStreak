package com.notestreak

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build

class NoteStreakApp : Application() {

    override fun onCreate() {
        super.onCreate()
        CrashHandler.init(this)
        createNotificationChannels()
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            
            val notesChannel = NotificationChannel("notes_channel", "Notes Reminders", NotificationManager.IMPORTANCE_HIGH)
            val alarmsChannel = NotificationChannel("alarms_channel", "Alarms", NotificationManager.IMPORTANCE_HIGH)
            val streaksChannel = NotificationChannel("streaks_channel", "Streak Reminders", NotificationManager.IMPORTANCE_HIGH)
            val examsChannel = NotificationChannel("exams_channel", "Exam Reminders", NotificationManager.IMPORTANCE_HIGH)
            
            manager.createNotificationChannel(notesChannel)
            manager.createNotificationChannel(alarmsChannel)
            manager.createNotificationChannel(streaksChannel)
            manager.createNotificationChannel(examsChannel)
        }
    }
}
