package com.englishcoachai.core.data

import com.englishcoachai.core.common.AppClock
import com.englishcoachai.core.database.dao.ActivityDao
import com.englishcoachai.core.database.dao.ContentDao
import com.englishcoachai.core.database.dao.UserDao
import com.englishcoachai.core.database.entity.LearningPlanEntity
import com.englishcoachai.core.database.entity.LessonEntity
import com.englishcoachai.core.database.entity.LessonProgressEntity
import com.englishcoachai.core.model.CefrLevel
import com.englishcoachai.core.model.LessonDetail
import com.englishcoachai.core.model.LessonPlanItem
import com.englishcoachai.core.model.LessonStatus
import com.englishcoachai.core.model.LessonStep
import com.englishcoachai.core.model.LessonSummary
import com.englishcoachai.core.model.SegmentType
import com.englishcoachai.core.model.Skill
import com.englishcoachai.core.model.TutorMode
import com.englishcoachai.core.model.VocabularyCategory
import com.englishcoachai.core.pedagogy.PlanGenerator
import com.englishcoachai.core.pedagogy.PlanInput
import com.englishcoachai.core.pedagogy.ProgramBlueprint
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
internal data class StoredStep(
    val type: String, val vocabularyCategory: String? = null, val tutorMode: String? = null,
    val grammarTopic: String? = null, val scenarioCode: String? = null, val note: String = "",
)

data class ProgramWeek(val week: Int, val lessons: List<LessonSummary>)

@OptIn(ExperimentalCoroutinesApi::class)
@Singleton
class LessonRepository @Inject constructor(
    private val userDao: UserDao,
    private val contentDao: ContentDao,
    private val activityDao: ActivityDao,
    private val users: UserRepository,
    private val clock: AppClock,
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val stepsSerializer = ListSerializer(StoredStep.serializer())
    private val mutex = Mutex()

    /**
     * Garantit un plan actif avec ses leçons. Sans évaluation, un plan par défaut (non personnalisé) est créé.
     * Après une réévaluation, le nouveau plan reprend à la semaine où l'apprenant est rendu.
     */
    suspend fun ensureLessons(): Long = mutex.withLock {
        val uid = users.ensureProfileId()
        val plan = userDao.getActivePlan(uid) ?: userDao.insertPlan(
            LearningPlanEntity(userId = uid, startEpochDay = clock.todayEpochDay(), createdAt = clock.nowMillis())
        ).let { userDao.getActivePlan(uid)!! }
        if (contentDao.lessonCount(plan.id) == 0) {
            val input = planInput(plan)
            val doneWeeks = contentDao.completedCount(uid) / input.daysPerWeek
            val from = (doneWeeks + 1).coerceAtMost(ProgramBlueprint.INITIAL_WEEKS)
            insert(plan.id, PlanGenerator.generate(input, fromWeek = from))
        }
        plan.id
    }

    /** Ajoute 4 semaines ciblées sur les compétences prioritaires. */
    suspend fun extend(weeks: Int = 4) {
        val planId = ensureLessons()
        val uid = users.ensureProfileId()
        val plan = userDao.getActivePlan(uid) ?: return
        val from = (contentDao.maxWeek(planId) ?: 0) + 1
        insert(planId, PlanGenerator.extension(planInput(plan), from, weeks))
    }

    private suspend fun planInput(plan: LearningPlanEntity): PlanInput {
        val p = runCatching { json.decodeFromString(PlanPersonalization.serializer(), plan.personalizationJson) }.getOrNull()
        return PlanInput(
            workingLevel = p?.workingLevel?.let { runCatching { CefrLevel.valueOf(it) }.getOrNull() },
            focusSkills = p?.focusSkills.orEmpty().mapNotNull { runCatching { Skill.valueOf(it) }.getOrNull() },
            weakGrammarTopics = p?.weakGrammarTopics.orEmpty(),
            daysPerWeek = users.profile.first()?.daysPerWeek ?: 5,
        )
    }

    private suspend fun insert(planId: Long, items: List<LessonPlanItem>) {
        contentDao.insertLessons(items.map { l ->
            LessonEntity(
                code = "P$planId-W${l.week}-D${l.day}", planId = planId, module = l.module, title = l.title,
                description = l.steps.joinToString(" · ") { it.type.labelFr }, weekNumber = l.week, dayNumber = l.day,
                targetLevel = l.targetLevel, durationMinutes = 30,
                contentJson = json.encodeToString(stepsSerializer, l.steps.map {
                    StoredStep(it.type.name, it.vocabularyCategory?.name, it.tutorMode?.name, it.grammarTopic, it.scenarioCode, it.noteFr)
                }),
            )
        })
    }

    private fun LessonEntity.summary(p: LessonProgressEntity?) = LessonSummary(
        id, weekNumber, dayNumber, module, title, targetLevel,
        p?.status?.let { runCatching { LessonStatus.valueOf(it) }.getOrNull() } ?: LessonStatus.NOT_STARTED,
        p?.currentStepIndex ?: 0, p?.elapsedSeconds ?: 0, p?.score,
    )

    private fun LessonEntity.steps(): List<LessonStep> = runCatching { json.decodeFromString(stepsSerializer, contentJson) }.getOrDefault(emptyList()).map {
        LessonStep(
            SegmentType.valueOf(it.type), it.vocabularyCategory?.let { c -> VocabularyCategory.valueOf(c) },
            it.tutorMode?.let { m -> TutorMode.valueOf(m) }, it.grammarTopic, it.scenarioCode, it.note,
        )
    }

    /** Programme actif, regroupé par semaine, avec l'état de chaque leçon. */
    val program: Flow<List<ProgramWeek>> = users.profile.filterNotNull().flatMapLatest { u ->
        userDao.observeActivePlan(u.id).flatMapLatest { plan ->
            if (plan == null) flowOf(emptyList())
            else combine(contentDao.observeLessons(plan.id), contentDao.observeProgress(u.id)) { lessons, progress ->
                val byLesson = progress.associateBy { it.lessonId }
                lessons.map { it.summary(byLesson[it.id]) }.groupBy { it.week }.map { (w, l) -> ProgramWeek(w, l) }
            }
        }
    }

    /** Leçon à faire : celle en cours, sinon la première non terminée. Pas de notion de retard. */
    val nextLesson: Flow<LessonSummary?> = program.map { weeks ->
        val all = weeks.flatMap { it.lessons }
        all.firstOrNull { it.status == LessonStatus.IN_PROGRESS } ?: all.firstOrNull { it.status != LessonStatus.COMPLETED }
    }

    suspend fun detail(lessonId: Long): LessonDetail? {
        val l = contentDao.getLesson(lessonId) ?: return null
        return LessonDetail(l.summary(contentDao.getProgress(lessonId, users.ensureProfileId())), l.steps())
    }

    suspend fun scenarioId(code: String): Long? = contentDao.scenarioByCode(code)?.id

    /** Démarre ou reprend une leçon. */
    suspend fun start(lessonId: Long): LessonSummary? {
        val uid = users.ensureProfileId()
        val p = contentDao.getProgress(lessonId, uid)
        if (p == null || p.status == LessonStatus.NOT_STARTED.name) {
            contentDao.upsertProgress(
                LessonProgressEntity(id = p?.id ?: 0, lessonId = lessonId, userId = uid, status = LessonStatus.IN_PROGRESS.name, startedAt = clock.nowMillis())
            )
        }
        return detail(lessonId)?.summary
    }

    /** Secondes de pratique déjà comptées aujourd'hui (pour éviter le double comptage du temps). */
    suspend fun todaySeconds(): Int = activityDao.getActivity(users.ensureProfileId(), clock.todayEpochDay())?.secondsSpent ?: 0

    /**
     * Enregistre la fin d'une étape. [wallSeconds] = durée réelle de l'étape ; [loggedDuring] = temps déjà
     * enregistré par les activités de l'étape (cartes, exercices, conversation). Seule la différence est ajoutée.
     */
    suspend fun completeStep(lessonId: Long, nextStepIndex: Int, wallSeconds: Int, loggedDuring: Int) {
        val uid = users.ensureProfileId()
        val p = contentDao.getProgress(lessonId, uid) ?: return
        val wall = wallSeconds.coerceIn(0, 60 * 60)
        contentDao.upsertProgress(p.copy(currentStepIndex = nextStepIndex, elapsedSeconds = p.elapsedSeconds + wall))
        val extra = (wall - loggedDuring).coerceAtLeast(0)
        if (extra > 0) activityDao.addActivity(uid, clock.todayEpochDay(), seconds = extra)
    }

    suspend fun complete(lessonId: Long, score: Float?) {
        val uid = users.ensureProfileId()
        val p = contentDao.getProgress(lessonId, uid) ?: return
        if (p.status == LessonStatus.COMPLETED.name) return
        contentDao.upsertProgress(p.copy(status = LessonStatus.COMPLETED.name, completedAt = clock.nowMillis(), score = score))
        activityDao.addActivity(uid, clock.todayEpochDay(), lessons = 1)
    }
}
