package com.notestreak

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import android.database.Cursor

class WidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (appWidgetId in appWidgetIds) {
            val views = RemoteViews(context.packageName, R.layout.widget_notes)
            
            // Set up Add button intent
            val intent = Intent(context, MainActivity::class.java)
            val pendingIntent = PendingIntent.getActivity(
                context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_add_btn, pendingIntent)
            
            // Fetch top notes
            val db = AppDatabase.getInstance(context).readableDatabase
            var notesText = ""
            val cursor: Cursor = db.rawQuery("SELECT title FROM notes ORDER BY updated_at DESC LIMIT 3", null)
            if (cursor.moveToFirst()) {
                do {
                    notesText += "• " + cursor.getString(0) + "\n"
                } while (cursor.moveToNext())
            } else {
                notesText = "No recent notes"
            }
            cursor.close()
            
            views.setTextViewText(R.id.widget_notes_list, notesText.trim())
            
            // Open app on click of widget body
            views.setOnClickPendingIntent(R.id.widget_notes_list, pendingIntent)
            
            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }
}
