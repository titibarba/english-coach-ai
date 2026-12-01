package com.englishcoachai.core.model

data class UserProfile(
    val id: Long,
    val displayName: String,
    val occupation: String,
    val region: String,
    val dailyGoalMinutes: Int,
    val daysPerWeek: Int,
)

enum class ThemeMode(val labelFr: String) { SYSTEM("Selon le système"), LIGHT("Clair"), DARK("Sombre") }

data class UserPreferences(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val sessionMinutes: Int = 30,
    val reminderEnabled: Boolean = false,
    val reminderHour: Int = 18,
    val reminderMinute: Int = 0,
    val voiceRecordingConsent: Boolean = false,
    val cloudAiConsent: Boolean = false,
    /** Toujours faux par défaut : aucune utilisation pour l'entraînement de modèles sans accord explicite. */
    val modelTrainingConsent: Boolean = false,
    val backendUrl: String = "",
    val contentSeedVersion: Int = 0,
)

data class DailyActivity(
    val epochDay: Long,
    val secondsSpent: Int,
    val lessonsCompleted: Int,
    val wordsReviewed: Int,
    val conversationSeconds: Int,
)

data class DashboardStats(
    val lessonsCompleted: Int,
    val totalSeconds: Long,
    val practiceDays: Int,
    val wordsLearned: Int,
    val wordsMastered: Int,
    val wordsDue: Int,
    val todaySeconds: Int,
    val daysPracticedThisWeek: Int,
)
