package com.notestreak

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

class AppDatabase(context: Context) : SQLiteOpenHelper(context, "notestreak_v2.db", null, 3) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE notes (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                title TEXT NOT NULL,
                content TEXT NOT NULL,
                subject TEXT,
                is_favorite INTEGER DEFAULT 0,
                updated_at INTEGER NOT NULL,
                reminder_time INTEGER,
                sound_uri TEXT,
                is_canvas INTEGER DEFAULT 0,
                canvas_data TEXT
            )
        """)
        db.execSQL("""
            CREATE TABLE alarms (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                label TEXT NOT NULL,
                time_hour INTEGER NOT NULL,
                time_minute INTEGER NOT NULL,
                repeat_days TEXT NOT NULL,
                notes TEXT,
                sound_uri TEXT,
                is_active INTEGER NOT NULL
            )
        """)
        db.execSQL("""
            CREATE TABLE streaks (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                title TEXT NOT NULL,
                description TEXT,
                emoji TEXT NOT NULL,
                count INTEGER NOT NULL,
                longest_streak INTEGER DEFAULT 0,
                last_tick_date TEXT,
                is_archived INTEGER DEFAULT 0,
                reminder_hour INTEGER,
                reminder_minute INTEGER,
                sound_uri TEXT
            )
        """)
        db.execSQL("""
            CREATE TABLE exams (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                subject TEXT NOT NULL,
                test_name TEXT NOT NULL,
                date_millis INTEGER NOT NULL,
                marks_obtained REAL NOT NULL,
                total_marks REAL NOT NULL,
                notes TEXT,
                strengths TEXT,
                weaknesses TEXT,
                reminder_time INTEGER,
                sound_uri TEXT
            )
        """)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 3) {
            db.execSQL("ALTER TABLE notes ADD COLUMN is_canvas INTEGER DEFAULT 0")
            db.execSQL("ALTER TABLE notes ADD COLUMN canvas_data TEXT")
        }
    }
    
    companion object {
        @Volatile private var instance: AppDatabase? = null
        fun getInstance(context: Context): AppDatabase {
            return instance ?: synchronized(this) {
                instance ?: AppDatabase(context.applicationContext).also { instance = it }
            }
        }
    }
}
