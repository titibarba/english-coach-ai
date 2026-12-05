package com.englishcoachai.core.data

import com.englishcoachai.core.common.AppClock
import com.englishcoachai.core.database.dao.ActivityDao
import com.englishcoachai.core.database.dao.UserDao
import com.englishcoachai.core.database.dao.VocabularyDao
import com.englishcoachai.core.database.entity.AssessmentEntity
import com.englishcoachai.core.model.GrammarExercise
import com.englishcoachai.core.model.PeriodReport
import com.englishcoachai.core.model.WeeklyQuizResult
import com.englishcoachai.core.pedagogy.ReportBuilder
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.random.Random

sealed interface QuizQuestion {
    data class Vocabulary(val itemId: Long, val term: String, val options: List<String>, val answerIndex: Int) : QuizQuestion
    data class Grammar(val exercise: GrammarExercise) : QuizQuestion
}

@Serializable internal data class StoredWeekly(val score: Float, val vocabulary: Float, val grammar: Float)

/** Évaluation hebdomadaire et rapports (hebdomadaire, mensuel). */
@OptIn(ExperimentalCoroutinesApi::class)
@Singleton
class ReportRepository @Inject constructor(
    private val userDao: UserDao,
    private val activityDao: ActivityDao,
    private val vocabularyDao: VocabularyDao,
    private val users: UserRepository,
    private val grammar: GrammarRepository,
    private val listening: ListeningRepository,
    private val pronunciation: PronunciationRepository,
    private val conversations: ConversationRepository,
    private val progress: ProgressRepository,
    private val clock: AppClock,
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val uid = users.profile.filterNotNull().map { it.id }

    val weeklyResults: Flow<List<WeeklyQuizResult>> = uid.flatMapLatest { userDao.observeAssessments(it) }.map { l ->
        l.filter { it.type == WEEKLY && it.completedAt != null }.mapNotNull { a ->
            runCatching { json.decodeFromString(StoredWeekly.serializer(), a.resultsJson) }.getOrNull()
                ?.let { WeeklyQuizResult(a.completedAt!!, it.score, it.vocabulary, it.grammar) }
        }.sortedBy { it.atMillis }
    }

    /** Proposée si aucune évaluation hebdomadaire depuis 7 jours et au moins un jour de pratique cette semaine. */
    val weeklyDue: Flow<Boolean> = combine(weeklyResults, progress.dashboardStats) { w, s ->
        val last = w.lastOrNull()?.atMillis
        s.daysPracticedThisWeek > 0 && (last == null || clock.nowMillis() - last >= 7 * DAY_MS)
    }

    /** 4 questions de vocabulaire (mots déjà vus en priorité) + 4 de grammaire (points faibles en priorité). */
    suspend fun buildWeeklyQuiz(seed: Long = clock.nowMillis()): List<QuizQuestion> {
        val rnd = Random(seed)
        val all = vocabularyDao.observe(null, "").first()
        val seen = all.filter { it.repetitions > 0 || it.lastReviewedAt != null }
        val pool = (seen.shuffled(rnd) + all.shuffled(rnd)).distinctBy { it.id }
        val vocab = pool.take(4).map { w ->
            val distractors = all.filter { it.id != w.id && it.translationFr != w.translationFr }.shuffled(rnd).take(3).map { it.translationFr }
            val options = (distractors + w.translationFr).shuffled(rnd)
            QuizQuestion.Vocabulary(w.id, w.term, options, options.indexOf(w.translationFr))
        }
        val topic = grammar.topicsWithOpenMistakes().firstOrNull() ?: listOf("Present perfect", "Prepositions", "Conditionals", "Modal verbs").random(rnd)
        return vocab + grammar.practiceSet(topic, 4, seed).map { QuizQuestion.Grammar(it) }
    }

    suspend fun saveWeekly(vocabCorrect: Int, vocabTotal: Int, grammarCorrect: Int, grammarTotal: Int, seconds: Int) {
        val u = users.ensureProfileId()
        val now = clock.nowMillis()
        val total = (vocabTotal + grammarTotal).coerceAtLeast(1)
        userDao.insertAssessment(AssessmentEntity(userId = u, type = WEEKLY, startedAt = now - seconds * 1000L, completedAt = now,
            resultsJson = json.encodeToString(StoredWeekly.serializer(), StoredWeekly(
                (vocabCorrect + grammarCorrect) / total.toFloat(),
                vocabCorrect / vocabTotal.coerceAtLeast(1).toFloat(), grammarCorrect / grammarTotal.coerceAtLeast(1).toFloat()))))
        activityDao.addActivity(u, clock.todayEpochDay(), seconds = seconds.coerceIn(30, 1_800))
    }

    fun report(from: Long, to: Long): Flow<PeriodReport> = combine(
        uid.flatMapLatest { activityDao.observeAllActivity(it) }.map { l -> l.map { it.toModel() } },
        listening.results,
        combine(pronunciation.recent(1_000), conversations.scores, weeklyResults) { p, c, w -> Triple(p, c, w) },
        progress.recurringMistakes(50),
    ) { act, lis, (pro, conv, weekly), mistakes ->
        ReportBuilder.build(from, to, act, lis, pro, conv, weekly, mistakes)
    }

    fun today(): Long = clock.todayEpochDay()

    companion object {
        const val WEEKLY = "WEEKLY"
        private const val DAY_MS = 86_400_000L
    }
}
