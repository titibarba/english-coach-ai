package com.englishcoachai.core.data

import com.englishcoachai.core.common.AppClock
import com.englishcoachai.core.database.dao.ActivityDao
import com.englishcoachai.core.database.dao.ContentDao
import com.englishcoachai.core.database.dao.UserDao
import com.englishcoachai.core.database.entity.AssessmentEntity
import com.englishcoachai.core.database.entity.ListeningExerciseEntity
import com.englishcoachai.core.model.CefrLevel
import com.englishcoachai.core.model.DialogueLine
import com.englishcoachai.core.model.EnglishAccent
import com.englishcoachai.core.model.ListeningExercise
import com.englishcoachai.core.model.ListeningQuestion
import com.englishcoachai.core.model.ListeningResult
import com.englishcoachai.core.model.ListeningSpeed
import com.englishcoachai.core.pedagogy.ListeningProgression
import com.englishcoachai.core.pedagogy.ListeningRecommendation
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

@Serializable internal data class StoredListeningResult(val code: String, val level: String, val correct: Int, val total: Int)

/** Exercices d'écoute, résultats (conservés comme évaluations de type LISTENING) et recommandation automatique. */
@OptIn(ExperimentalCoroutinesApi::class)
@Singleton
class ListeningRepository @Inject constructor(
    private val contentDao: ContentDao,
    private val userDao: UserDao,
    private val activityDao: ActivityDao,
    private val users: UserRepository,
    private val assessments: AssessmentRepository,
    private val clock: AppClock,
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val questionsSer = ListSerializer(StoredListeningQuestion.serializer())

    val results: Flow<List<ListeningResult>> = users.profile.filterNotNull().flatMapLatest { userDao.observeAssessments(it.id) }.map { list ->
        list.filter { it.type == TYPE && it.completedAt != null }.mapNotNull { a ->
            runCatching { json.decodeFromString(StoredListeningResult.serializer(), a.resultsJson) }.getOrNull()?.let {
                ListeningResult(it.code, CefrLevel.valueOf(it.level), it.correct / it.total.coerceAtLeast(1).toFloat(), a.completedAt!!)
            }
        }.sortedBy { it.atMillis }
    }

    val exercises: Flow<List<ListeningExercise>> = combine(contentDao.observeListening(), results) { list, res ->
        val best = res.groupBy { it.code }.mapValues { (_, r) -> r.maxOf { it.score } }
        list.map { it.toModel(best[it.code]) }.sortedWith(compareBy({ it.level }, { it.speed.ordinal }, { it.code }))
    }

    val recommendation: Flow<ListeningRecommendation?> = combine(exercises, results, assessments.priorities) { ex, res, p ->
        ListeningProgression.recommend(ex, p?.workingLevel, res)
    }

    suspend fun exercise(code: String): ListeningExercise? = contentDao.listeningByCode(code)?.toModel(null)

    suspend fun record(exercise: ListeningExercise, correct: Int, seconds: Int) {
        val uid = users.ensureProfileId()
        val now = clock.nowMillis()
        userDao.insertAssessment(
            AssessmentEntity(userId = uid, type = TYPE, startedAt = now - seconds * 1000L, completedAt = now,
                resultsJson = json.encodeToString(StoredListeningResult.serializer(),
                    StoredListeningResult(exercise.code, exercise.level.name, correct, exercise.questions.size)))
        )
        activityDao.addActivity(uid, clock.todayEpochDay(), seconds = seconds.coerceIn(10, 900), exercises = 1)
    }

    private fun ListeningExerciseEntity.toModel(best: Float?) = ListeningExercise(
        id, code, title,
        lines = transcript.lines().filter { it.isNotBlank() }.map { l ->
            val i = l.indexOf(':'); if (i in 1..3) DialogueLine(l.substring(0, i).trim(), l.substring(i + 1).trim()) else DialogueLine("A", l.trim())
        },
        speed = runCatching { ListeningSpeed.valueOf(speed) }.getOrDefault(ListeningSpeed.NORMAL),
        accent = EnglishAccent.of(accent), level = level, module = module,
        questions = runCatching { json.decodeFromString(questionsSer, questionsJson) }.getOrDefault(emptyList()).map { ListeningQuestion(it.q, it.o, it.a) },
        bestScore = best,
    )

    companion object { const val TYPE = "LISTENING" }
}
