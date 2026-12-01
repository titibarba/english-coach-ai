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
    val onboardingCompleted: Boolean = false,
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

/** Objectifs proposés à l'accueil, tirés du profil de l'apprenant. */
val DEFAULT_LEARNING_GOALS = listOf(
    "Devenir bilingue",
    "Parler anglais avec fluidité",
    "Comprendre les anglophones à vitesse normale",
    "Améliorer ma prononciation",
    "Maîtriser l'anglais professionnel",
    "Travailler entièrement en anglais",
    "Maîtriser le vocabulaire financier canadien",
    "Être à l'aise en réunion",
)

/** Priorités issues de la dernière évaluation : guident le plan et le professeur. */
data class PlanPriorities(
    val workingLevel: CefrLevel?,
    val focusSkills: List<Skill>,
    val weakGrammarTopics: List<String>,
    val createdAtMillis: Long,
)

data class AssessmentSummary(val id: Long, val type: String, val completedAtMillis: Long, val workingLevel: CefrLevel?)
