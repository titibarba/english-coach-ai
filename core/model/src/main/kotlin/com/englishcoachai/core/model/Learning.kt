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
