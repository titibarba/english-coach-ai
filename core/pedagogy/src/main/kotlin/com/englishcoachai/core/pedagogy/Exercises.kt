package com.englishcoachai.core.pedagogy

import com.englishcoachai.core.model.GrammarExercise
import com.englishcoachai.core.model.GrammarExerciseType
import com.englishcoachai.core.model.LessonStep
import com.englishcoachai.core.model.MistakeCategory
import com.englishcoachai.core.model.SegmentType
import com.englishcoachai.core.model.SessionSegment
import java.text.Normalizer
import kotlin.random.Random

object GrammarChecker {
    /** Normalise pour comparer sans pénaliser la casse, les espaces, la ponctuation finale ou les apostrophes typographiques. */
    fun normalize(s: String): String = Normalizer.normalize(s, Normalizer.Form.NFC)
        .replace('’', '\'').replace('‘', '\'')
        .lowercase().trim().trimEnd('.', '!', '?', ' ')
        .replace(Regex("\\s+"), " ")
        .replace(Regex("\\s+([,.!?])"), "$1")

    fun accepted(e: GrammarExercise): List<String> = e.answer.split('|').map { it.trim() }

    fun isCorrect(e: GrammarExercise, userAnswer: String): Boolean = when (e.type) {
        GrammarExerciseType.MULTIPLE_CHOICE -> accepted(e).any { it == userAnswer.trim() }
        else -> accepted(e).any { normalize(it) == normalize(userAnswer) }
    }

    /** Phrase de l'apprenant reconstituée (pour l'historique des erreurs). */
    fun filled(e: GrammarExercise, answer: String): String =
        if (e.prompt.contains("___")) {
            val parts = answer.split(" / ")
            var i = 0
            Regex("___").replace(e.prompt) { parts.getOrElse(i++) { parts.last() } }
        } else answer

    fun category(topic: String): MistakeCategory = when (topic) {
        "Present simple", "Present continuous", "Past simple", "Present perfect", "Future forms" -> MistakeCategory.VERB_TENSE
        "Prepositions" -> MistakeCategory.PREPOSITION
        "Phrasal verbs" -> MistakeCategory.IDIOM
        "Construction des phrases" -> MistakeCategory.SYNTAX
        else -> MistakeCategory.GRAMMAR
    }
}

object ExerciseSelector {
    /**
     * Choisit les exercices d'une étape : surtout le thème du jour, complété par les thèmes où l'apprenant
     * a des erreurs non résolues ; les exercices ratés reviennent en premier.
     */
    fun select(
        all: List<GrammarExercise>,
        topic: String,
        mistakeTopics: List<String>,
        missedIds: Set<Long>,
        count: Int,
        seed: Long,
    ): List<GrammarExercise> {
        val rnd = Random(seed)
        val primary = all.filter { it.topic == topic }.sortedByDescending { it.id in missedIds }.let { l ->
            l.filter { it.id in missedIds } + l.filter { it.id !in missedIds }.shuffled(rnd)
        }
        val remedial = all.filter { it.topic in mistakeTopics && it.topic != topic }
            .sortedByDescending { it.id in missedIds }
        val primaryCount = if (remedial.isEmpty()) count else (count * 0.6).toInt().coerceAtLeast(1)
        val chosen = (primary.take(primaryCount) + remedial.take(count - primaryCount.coerceAtMost(primary.size))).distinct()
        return (chosen + primary.drop(primaryCount) + all.shuffled(rnd)).distinct().take(count)
    }

    /** Environ un exercice par minute, au moins 2. */
    fun countFor(minutes: Int) = minutes.coerceIn(2, 8)
}

object LessonTiming {
    /** Étapes conservées pour la durée choisie, avec leur temps conseillé. */
    fun steps(steps: List<LessonStep>, sessionMinutes: Int): List<Pair<LessonStep, Int>> {
        val plan = SessionPlanner.plan(sessionMinutes).segments.associate { it.type to it.minutes }
        return steps.mapNotNull { s -> plan[s.type]?.let { s to it } }
    }

    fun minutesFor(type: SegmentType, segments: List<SessionSegment>) = segments.firstOrNull { it.type == type }?.minutes ?: 0
}
