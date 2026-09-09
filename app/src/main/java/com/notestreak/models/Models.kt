package com.notestreak.models

data class Note(
    val id: Long = 0,
    val title: String,
    val content: String,
    val subject: String? = null,
    val isFavorite: Boolean = false,
    val updatedAt: Long,
    val reminderTime: Long? = null,
    val soundUri: String? = null,
    val isCanvas: Boolean = false,
    val canvasData: String? = null
)

data class Alarm(
    val id: Long = 0,
    val label: String,
    val timeHour: Int,
    val timeMinute: Int,
    val repeatDays: String, // e.g. "1,2,3,4,5,6,7" for Mon-Sun
    val notes: String? = null,
    val soundUri: String? = null,
    val isActive: Boolean
)

data class Streak(
    val id: Long = 0,
    val title: String,
    val description: String? = null,
    val emoji: String,
    val count: Int,
    val longestStreak: Int = 0,
    val lastTickDate: String?, // yyyy-MM-dd
    val isArchived: Boolean = false,
    val reminderHour: Int? = null,
    val reminderMinute: Int? = null,
    val soundUri: String? = null
)

data class Exam(
    val id: Long = 0,
    val subject: String,
    val testName: String,
    val dateMillis: Long,
    val marksObtained: Float,
    val totalMarks: Float,
    val notes: String?,
    val strengths: String? = null,
    val weaknesses: String? = null,
    val reminderTime: Long? = null,
    val soundUri: String? = null
) {
    val percentage: Float get() = if (totalMarks > 0) (marksObtained / totalMarks) * 100 else 0f
}
