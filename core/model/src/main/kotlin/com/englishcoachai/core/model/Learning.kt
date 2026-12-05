package com.englishcoachai.core.model

enum class LearningModule(val labelFr: String, val description: String) {
    EVERYDAY("Anglais quotidien", "Présentations, conversations courantes, voyages, restaurants"),
    GRAMMAR("Grammaire", "Temps verbaux, modaux, prépositions, articles, phrasal verbs"),
    PROFESSIONAL("Anglais professionnel", "Téléphone, courriels, réunions, négociations, clients"),
    CANADIAN_FINANCE("Finance canadienne", "Vocabulaire hypothécaire et financier du Canada"),
    ADVANCED_CONVERSATION("Conversations avancées", "Argumentation, analyses, recommandations, négociations"),
}

enum class MistakeCategory(val labelFr: String) {
    GRAMMAR("Grammaire"),
    VOCABULARY("Vocabulaire"),
    SYNTAX("Syntaxe"),
    PRONUNCIATION("Prononciation"),
    VERB_TENSE("Temps verbaux"),
    PREPOSITION("Prépositions"),
    IDIOM("Expressions idiomatiques"),
}

enum class TutorMode(val labelFr: String, val description: String) {
    FREE("Conversation libre", "Parlez de ce que vous voulez"),
    EVERYDAY("Conversation quotidienne", "Situations de la vie courante"),
    PROFESSIONAL("Conversation professionnelle", "Échanges au travail"),
    MORTGAGE_CLIENT("Simulation client hypothécaire", "Le professeur joue un client"),
    MEETING("Simulation de réunion", "Réunion avec des collègues anglophones"),
    FINANCE_DISCUSSION("Discussion financière", "Taux, ratios, marché immobilier"),
    LISTENING("Compréhension orale", "Écoute active et questions"),
}

enum class SegmentType(val labelFr: String) {
    VOCABULARY("Vocabulaire"),
    CONVERSATION("Conversation"),
    GRAMMAR("Grammaire"),
    PROFESSIONAL("Exercice professionnel"),
    REVIEW("Révision et évaluation"),
}

data class SessionSegment(val type: SegmentType, val minutes: Int)

data class SessionPlan(val totalMinutes: Int, val segments: List<SessionSegment>)

enum class VocabularyCategory(val labelFr: String) {
    EVERYDAY("Quotidien"),
    PROFESSIONAL("Professionnel"),
    FINANCE("Finance et hypothèques"),
    CUSTOM("Personnalisé"),
}

data class VocabularyItem(
    val id: Long,
    val term: String,
    val translationFr: String,
    val definition: String,
    val ipa: String,
    val example: String,
    val level: CefrLevel,
    val category: VocabularyCategory,
    val easeFactor: Double,
    val intervalDays: Int,
    val repetitions: Int,
    val nextReviewAtMillis: Long?,
    val lastReviewedAtMillis: Long?,
) {
    /** Difficulté personnelle 0 (facile) à 1 (difficile), dérivée du facteur de facilité SM-2. */
    val personalDifficulty: Float get() = ((2.5 - easeFactor) / (2.5 - 1.3)).coerceIn(0.0, 1.0).toFloat()
    val isMastered: Boolean get() = intervalDays >= 21
    val isLearned: Boolean get() = repetitions >= 1
}

data class ProfessionalScenario(
    val id: Long,
    val code: String,
    val title: String,
    val description: String,
    val userGoal: String,
    val mode: TutorMode,
    val minLevel: CefrLevel,
)

data class UserMistake(
    val id: Long,
    val category: MistakeCategory,
    val original: String,
    val corrected: String,
    val explanationFr: String,
    val naturalAlternative: String?,
    val practiceSentence: String?,
    val occurrences: Int,
    val lastSeenAtMillis: Long,
)

data class GrammarTopic(val topic: String, val exerciseCount: Int)

/** Étape d'une leçon générée, avec le contenu qui la rend concrète. */
data class LessonStep(
    val type: SegmentType,
    val vocabularyCategory: VocabularyCategory? = null,
    val tutorMode: TutorMode? = null,
    val grammarTopic: String? = null,
    val scenarioCode: String? = null,
    val noteFr: String = "",
)

/** Leçon planifiée (avant persistance). */
data class LessonPlanItem(
    val week: Int,
    val day: Int,
    val module: LearningModule,
    val title: String,
    val targetLevel: CefrLevel,
    val steps: List<LessonStep>,
)

enum class LessonStatus { NOT_STARTED, IN_PROGRESS, COMPLETED }

data class LessonSummary(
    val id: Long,
    val week: Int,
    val day: Int,
    val module: LearningModule,
    val title: String,
    val targetLevel: CefrLevel,
    val status: LessonStatus,
    val currentStep: Int,
    val elapsedSeconds: Int,
    val score: Float?,
)

data class LessonDetail(val summary: LessonSummary, val steps: List<LessonStep>)

enum class GrammarExerciseType { MULTIPLE_CHOICE, FILL_BLANK, REORDER, CORRECT_SENTENCE }

data class GrammarExercise(
    val id: Long,
    val code: String,
    val topic: String,
    val level: CefrLevel,
    val type: GrammarExerciseType,
    val prompt: String,
    val options: List<String>,
    /** Réponse attendue ; plusieurs réponses acceptées séparées par « | ». */
    val answer: String,
    val explanationFr: String,
)

/** Indicateurs vocaux mesurés (jamais convertis en niveau CECRL). */
data class VoiceStats(
    val attempts: Int,
    /** Intelligibilité moyenne : part des mots reconnus par le moteur (0 à 1). */
    val averageMatch: Float?,
    val averageWordsPerMinute: Float?,
    val averagePauses: Float?,
    val wordsToWork: List<String>,
)

data class PronunciationAttemptSummary(
    val id: Long, val targetText: String, val transcript: String, val matchRatio: Float,
    val missedWords: List<String>, val wordsPerMinute: Float?, val pauseCount: Int?, val audioPath: String?, val createdAtMillis: Long,
)

enum class ListeningSpeed(val labelFr: String, val rate: Float) { SLOW("Lente", 0.8f), NORMAL("Normale", 1.0f), FAST("Rapide", 1.2f) }

enum class EnglishAccent(val tag: String, val labelFr: String) {
    CANADIAN("en-CA", "Canadien"), AMERICAN("en-US", "Américain"), BRITISH("en-GB", "Britannique"), AUSTRALIAN("en-AU", "Australien");
    companion object { fun of(tag: String) = entries.firstOrNull { it.tag == tag } ?: CANADIAN }
}

data class DialogueLine(val speaker: String, val text: String)

data class ListeningQuestion(val question: String, val options: List<String>, val answerIndex: Int)

data class ListeningExercise(
    val id: Long,
    val code: String,
    val title: String,
    val lines: List<DialogueLine>,
    val speed: ListeningSpeed,
    val accent: EnglishAccent,
    val level: CefrLevel,
    val module: LearningModule,
    val questions: List<ListeningQuestion>,
    /** Meilleur score obtenu (0 à 1), null si jamais fait. */
    val bestScore: Float? = null,
)

data class ListeningResult(val code: String, val level: CefrLevel, val score: Float, val atMillis: Long)

data class VocabularyList(val id: Long, val name: String, val isSystem: Boolean, val items: List<VocabularyItem>)

/** Rapport sur une période (semaine ou mois), comparé à la période précédente de même durée. */
data class PeriodReport(
    val fromEpochDay: Long,
    val toEpochDay: Long,
    val totalSeconds: Long,
    val previousTotalSeconds: Long,
    val daysPracticed: Int,
    val previousDaysPracticed: Int,
    val lessonsCompleted: Int,
    val wordsReviewed: Int,
    val conversationSeconds: Long,
    /** Moyenne des scores d'écoute (0 à 1) sur la période ; null si aucune écoute. */
    val listeningAverage: Float?,
    val previousListeningAverage: Float?,
    /** Intelligibilité moyenne (0 à 1) des lectures à voix haute ; null si aucune. */
    val pronunciationAverage: Float?,
    /** Moyenne des notes d'évaluation de conversation (1 à 5) ; null si aucune séance évaluée. */
    val conversationScore: Float?,
    val previousConversationScore: Float?,
    val weeklyQuizScore: Float?,
    val topMistakes: List<UserMistake>,
)

/** Score moyen d'une séance de conversation évaluée par l'IA (1 à 5). */
data class ConversationScore(val atMillis: Long, val average: Float)

data class WeeklyQuizResult(val atMillis: Long, val score: Float, val vocabulary: Float, val grammar: Float)
