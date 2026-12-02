package com.englishcoachai.core.data

import com.englishcoachai.core.common.AppClock
import com.englishcoachai.core.database.dao.ActivityDao
import com.englishcoachai.core.database.dao.ContentDao
import com.englishcoachai.core.database.entity.GrammarExerciseEntity
import com.englishcoachai.core.database.entity.UserMistakeEntity
import com.englishcoachai.core.model.GrammarExercise
import com.englishcoachai.core.model.GrammarExerciseType
import com.englishcoachai.core.pedagogy.ExerciseSelector
import com.englishcoachai.core.pedagogy.GrammarChecker
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

internal fun GrammarExerciseEntity.toModel() = GrammarExercise(
    id, code, topic, level,
    runCatching { GrammarExerciseType.valueOf(type) }.getOrDefault(GrammarExerciseType.MULTIPLE_CHOICE),
    prompt, runCatching { Json.decodeFromString(ListSerializer(String.serializer()), optionsJson) }.getOrDefault(emptyList()),
    answer, explanationFr,
)

@Singleton
class GrammarRepository @Inject constructor(
    private val contentDao: ContentDao,
    private val activityDao: ActivityDao,
    private val users: UserRepository,
    private val clock: AppClock,
) {
    suspend fun byTopic(topic: String): List<GrammarExercise> = contentDao.grammarByTopic(topic).map { it.toModel() }

    /** Sélection adaptative : thème demandé + thèmes et exercices déjà ratés et non résolus. */
    suspend fun practiceSet(topic: String, count: Int, seed: Long = clock.nowMillis()): List<GrammarExercise> {
        val missed = contentDao.missedGrammar(users.ensureProfileId())
        return ExerciseSelector.select(
            contentDao.allGrammar().map { it.toModel() }, topic,
            mistakeTopics = missed.map { it.topic }.distinct(), missedIds = missed.map { it.id }.toSet(), count = count, seed = seed,
        )
    }

    suspend fun topicsWithOpenMistakes(): List<String> = contentDao.missedGrammar(users.ensureProfileId()).map { it.topic }.distinct()

    /** Enregistre la réponse : erreur ajoutée à l'historique, ou erreurs passées résolues si c'est réussi. */
    suspend fun recordAnswer(exercise: GrammarExercise, userAnswer: String, secondsSpent: Int): Boolean {
        val uid = users.ensureProfileId()
        val correct = GrammarChecker.isCorrect(exercise, userAnswer)
        val now = clock.nowMillis()
        if (correct) activityDao.resolveExerciseMistakes(uid, exercise.id)
        else activityDao.recordMistake(
            UserMistakeEntity(
                userId = uid, category = GrammarChecker.category(exercise.topic),
                original = GrammarChecker.filled(exercise, userAnswer), corrected = GrammarChecker.filled(exercise, GrammarChecker.accepted(exercise).first()),
                explanationFr = exercise.explanationFr, practiceSentence = null,
                source = "EXERCISE", sourceId = exercise.id, createdAt = now, lastSeenAt = now,
            )
        )
        activityDao.addActivity(uid, clock.todayEpochDay(), seconds = secondsSpent.coerceIn(0, 300), exercises = 1)
        return correct
    }
}
