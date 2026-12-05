package com.englishcoachai.core.pedagogy

import com.englishcoachai.core.model.CefrLevel
import com.englishcoachai.core.model.LearningModule
import com.englishcoachai.core.model.LessonPlanItem
import com.englishcoachai.core.model.LessonStep
import com.englishcoachai.core.model.SegmentType
import com.englishcoachai.core.model.Skill
import com.englishcoachai.core.model.TutorMode
import com.englishcoachai.core.model.VocabularyCategory

/** Données de personnalisation issues de l'évaluation (toutes facultatives). */
data class PlanInput(
    val workingLevel: CefrLevel? = null,
    val focusSkills: List<Skill> = emptyList(),
    val weakGrammarTopics: List<String> = emptyList(),
    val daysPerWeek: Int = 5,
)

/**
 * Moteur pédagogique : transforme la trame de 12 semaines en leçons quotidiennes personnalisées.
 * Déterministe (mêmes entrées → même plan) pour être testable et reproductible.
 */
object PlanGenerator {
    /** Thèmes de grammaire présents dans la bibliothèque d'exercices. */
    val GRAMMAR_TOPICS = listOf(
        "Present simple", "Present continuous", "Past simple", "Present perfect", "Future forms", "Conditionals",
        "Modal verbs", "Prepositions", "Articles", "Phrasal verbs", "Construction des phrases",
    )
    val DEFAULT_LEVEL = CefrLevel.A2
    private val SCENARIOS = listOf("FIRST_CLIENT_MEETING", "MORTGAGE_RENEWAL", "EXPLAIN_RATES", "QUALIFICATION", "TEAM_MEETING")
    private val ADVANCED_SCENARIOS = listOf("OBJECTION_HANDLING", "REFINANCE_DEBT", "CREDIT_COMMITTEE")

    fun generate(input: PlanInput, fromWeek: Int = 1, toWeek: Int = ProgramBlueprint.INITIAL_WEEKS): List<LessonPlanItem> {
        val days = input.daysPerWeek.coerceIn(1, 7)
        return (fromWeek.coerceAtLeast(1)..toWeek).flatMap { week ->
            val blueprint = ProgramBlueprint.weeks.getOrNull(week - 1) ?: extensionWeek(week, input)
            (1..days).map { day -> lesson(blueprint, week, day, input) }
        }
    }

    /** Prolongation ciblée sur les compétences les plus faibles (après les 12 semaines ou sur demande). */
    fun extension(input: PlanInput, fromWeek: Int, weeks: Int = 4): List<LessonPlanItem> =
        generate(input, fromWeek, fromWeek + weeks - 1)

    /** Niveau de contenu : niveau de travail, puis un cran au-dessus en seconde moitié (plafonné à C1). */
    fun targetLevel(input: PlanInput, week: Int): CefrLevel {
        val base = input.workingLevel ?: DEFAULT_LEVEL
        val stretch = week > ProgramBlueprint.INITIAL_WEEKS / 2
        return if (stretch && base < CefrLevel.C1) CefrLevel.entries[base.ordinal + 1] else base
    }

    private fun extensionWeek(week: Int, input: PlanInput): WeekPlan {
        val module = when (input.focusSkills.firstOrNull()) {
            Skill.GRAMMAR -> LearningModule.GRAMMAR
            Skill.VOCABULARY -> LearningModule.CANADIAN_FINANCE
            Skill.READING, Skill.WRITING -> LearningModule.PROFESSIONAL
            else -> LearningModule.ADVANCED_CONVERSATION
        }
        val focus = input.focusSkills.firstOrNull()?.labelFr ?: "consolidation"
        return WeekPlan(week, "Renforcement : $focus", module, listOf("Approfondissement ciblé"), "Révision ciblée des erreurs")
    }

    private fun lesson(w: WeekPlan, week: Int, day: Int, input: PlanInput): LessonPlanItem {
        val topic = w.topics[(day - 1) % w.topics.size]
        val steps = listOf(
            LessonStep(SegmentType.VOCABULARY, vocabularyCategory = vocabularyFor(w.primaryModule, day), noteFr = "Mots liés à : $topic"),
            LessonStep(SegmentType.CONVERSATION, tutorMode = conversationMode(w.primaryModule, day, input), noteFr = topic),
            LessonStep(SegmentType.GRAMMAR, grammarTopic = grammarTopic(w, week, day, input)),
            professionalStep(w, week, day),
            LessonStep(SegmentType.REVIEW, noteFr = if (week == ProgramBlueprint.INITIAL_WEEKS && day == input.daysPerWeek) "Fin du parcours initial : refaites le test de positionnement." else ""),
        )
        return LessonPlanItem(week, day, w.primaryModule, "${w.title} — $topic", targetLevel(input, week), steps)
    }

    private fun vocabularyFor(module: LearningModule, day: Int): VocabularyCategory? = when (module) {
        LearningModule.EVERYDAY -> VocabularyCategory.EVERYDAY
        LearningModule.PROFESSIONAL -> VocabularyCategory.PROFESSIONAL
        LearningModule.CANADIAN_FINANCE -> VocabularyCategory.FINANCE
        LearningModule.ADVANCED_CONVERSATION -> if (day % 2 == 0) VocabularyCategory.FINANCE else VocabularyCategory.PROFESSIONAL
        LearningModule.GRAMMAR -> null
    }

    private fun conversationMode(module: LearningModule, day: Int, input: PlanInput): TutorMode {
        // Écoute active un jour sur deux quand la compréhension orale est prioritaire.
        if (Skill.LISTENING in input.focusSkills && day % 2 == 0) return TutorMode.LISTENING
        return when (module) {
            LearningModule.EVERYDAY -> TutorMode.EVERYDAY
            LearningModule.PROFESSIONAL -> TutorMode.PROFESSIONAL
            LearningModule.CANADIAN_FINANCE -> TutorMode.FINANCE_DISCUSSION
            LearningModule.ADVANCED_CONVERSATION -> if (day % 2 == 0) TutorMode.MEETING else TutorMode.FINANCE_DISCUSSION
            LearningModule.GRAMMAR -> TutorMode.FREE
        }
    }

    private fun grammarTopic(w: WeekPlan, week: Int, day: Int, input: PlanInput): String {
        val weak = input.weakGrammarTopics.filter { it in GRAMMAR_TOPICS }
        // Points faibles en priorité : un jour sur deux, et tous les jours des semaines de révision.
        val revisionWeek = w.grammarFocus !in GRAMMAR_TOPICS && w.grammarFocus != "Prepositions & articles"
        if (weak.isNotEmpty() && (revisionWeek || day % 2 == 0)) return weak[(week + day) % weak.size]
        return when {
            w.grammarFocus == "Prepositions & articles" -> if (day % 2 == 1) "Prepositions" else "Articles"
            w.grammarFocus in GRAMMAR_TOPICS -> w.grammarFocus
            else -> GRAMMAR_TOPICS[(week * 7 + day) % GRAMMAR_TOPICS.size]
        }
    }

    private fun professionalStep(w: WeekPlan, week: Int, day: Int): LessonStep = when (w.primaryModule) {
        LearningModule.CANADIAN_FINANCE ->
            LessonStep(SegmentType.PROFESSIONAL, tutorMode = TutorMode.MORTGAGE_CLIENT, scenarioCode = SCENARIOS[(week + day) % 4], noteFr = "Simulation client")
        LearningModule.ADVANCED_CONVERSATION -> ADVANCED_SCENARIOS[(week + day) % ADVANCED_SCENARIOS.size].let { code ->
            LessonStep(SegmentType.PROFESSIONAL, tutorMode = if (code == "CREDIT_COMMITTEE") TutorMode.MEETING else TutorMode.MORTGAGE_CLIENT,
                scenarioCode = code, noteFr = if (code == "CREDIT_COMMITTEE") "Comité de crédit" else "Simulation client avancée")
        }
        LearningModule.PROFESSIONAL ->
            if (day % 2 == 0) LessonStep(SegmentType.PROFESSIONAL, tutorMode = TutorMode.MEETING, scenarioCode = "TEAM_MEETING", noteFr = "Simulation de réunion")
            else LessonStep(SegmentType.PROFESSIONAL, tutorMode = TutorMode.PROFESSIONAL, noteFr = "Échange professionnel")
        else -> LessonStep(SegmentType.PROFESSIONAL, tutorMode = TutorMode.PROFESSIONAL, noteFr = "Votre rôle au travail")
    }
}
