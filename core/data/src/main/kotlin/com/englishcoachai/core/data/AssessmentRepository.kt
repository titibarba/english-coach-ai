package com.englishcoachai.core.data

import com.englishcoachai.core.common.AppClock
import com.englishcoachai.core.database.dao.ActivityDao
import com.englishcoachai.core.database.dao.UserDao
import com.englishcoachai.core.database.entity.AssessmentEntity
import com.englishcoachai.core.database.entity.LanguageLevelEntity
import com.englishcoachai.core.database.entity.LearningPlanEntity
import com.englishcoachai.core.evaluation.PlacementResult
import com.englishcoachai.core.model.AssessmentSummary
import com.englishcoachai.core.model.CefrLevel
import com.englishcoachai.core.model.PlanPriorities
import com.englishcoachai.core.model.Skill
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
internal data class PlanPersonalization(
    val workingLevel: String? = null,
    val focusSkills: List<String> = emptyList(),
    val weakGrammarTopics: List<String> = emptyList(),
)

@Serializable
internal data class StoredSkillResult(
    val skill: String, val level: String?, val score: Float, val method: String,
    val correct: Int, val answered: Int, val missedTopics: List<String>, val capped: Boolean,
)

@Serializable
internal data class StoredPlacement(
    val skills: List<StoredSkillResult>,
    val workingLevel: String?,
    val globalLevel: String?,
    val focusSkills: List<String>,
    val weakGrammarTopics: List<String>,
    val writingSample: String,
)

@OptIn(ExperimentalCoroutinesApi::class)
@Singleton
class AssessmentRepository @Inject constructor(
    private val userDao: UserDao,
    private val activityDao: ActivityDao,
    private val users: UserRepository,
    private val clock: AppClock,
    private val gateway: com.englishcoachai.core.ai.TutorGateway,
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val userId = users.profile.filterNotNull().map { it.id }

    /** Enregistre le résultat, les niveaux par compétence (avec leur méthode) et le nouveau plan personnalisé. */
    suspend fun savePlacement(result: PlacementResult, startedAtMillis: Long): Long {
        val uid = users.ensureProfileId()
        val now = clock.nowMillis()
        val stored = StoredPlacement(
            skills = result.skills.map {
                StoredSkillResult(it.skill.name, it.level?.name, it.score, it.method.name, it.correct, it.answered, it.missedTopics, it.capped)
            },
            workingLevel = result.workingLevel?.name, globalLevel = result.globalLevel?.name,
            focusSkills = result.focusSkills.map { it.name }, weakGrammarTopics = result.weakGrammarTopics,
            writingSample = result.writingSample,
        )
        val levels = result.skills.filter { it.level != null }.map {
            LanguageLevelEntity(userId = uid, skill = it.skill, level = it.level!!, score = it.score, assessedAt = now, method = it.method)
        }
        val plan = LearningPlanEntity(
            userId = uid, startEpochDay = clock.todayEpochDay(), durationWeeks = 12, createdAt = now,
            personalizationJson = json.encodeToString(
                PlanPersonalization.serializer(),
                PlanPersonalization(result.workingLevel?.name, result.focusSkills.map { it.name }, result.weakGrammarTopics),
            ),
        )
        val id = userDao.savePlacement(
            AssessmentEntity(userId = uid, type = PLACEMENT, startedAt = startedAtMillis, completedAt = now,
                resultsJson = json.encodeToString(StoredPlacement.serializer(), stored)),
            levels, plan,
        )
        val seconds = ((now - startedAtMillis) / 1000).toInt().coerceIn(0, 60 * 60)
        activityDao.addActivity(uid, clock.todayEpochDay(), seconds = seconds, exercises = result.skills.sumOf { it.answered })
        return id
    }

    val priorities: Flow<PlanPriorities?> = userId.flatMapLatest { userDao.observeActivePlan(it) }.map { plan ->
        plan?.let {
            val p = runCatching { json.decodeFromString(PlanPersonalization.serializer(), it.personalizationJson) }.getOrNull()
                ?: return@let null
            // Plan par défaut (aucune évaluation) : pas de priorités à afficher.
            if (p.workingLevel == null && p.focusSkills.isEmpty()) return@let null
            PlanPriorities(
                workingLevel = p.workingLevel?.let { l -> runCatching { CefrLevel.valueOf(l) }.getOrNull() },
                focusSkills = p.focusSkills.mapNotNull { s -> runCatching { Skill.valueOf(s) }.getOrNull() },
                weakGrammarTopics = p.weakGrammarTopics,
                createdAtMillis = it.createdAt,
            )
        }
    }

    val history: Flow<List<AssessmentSummary>> = userId.flatMapLatest { userDao.observeAssessments(it) }.map { list ->
        list.filter { it.completedAt != null && it.type == PLACEMENT }.map { a ->
            val wl = runCatching { json.decodeFromString(StoredPlacement.serializer(), a.resultsJson).workingLevel }.getOrNull()
            AssessmentSummary(a.id, a.type, a.completedAt!!, wl?.let { runCatching { CefrLevel.valueOf(it) }.getOrNull() })
        }
    }

    /** Vrai s'il n'y a jamais eu de positionnement ou si le dernier date de plus de [REASSESS_DAYS] jours. */
    val reassessmentDue: Flow<Boolean> = userId.flatMapLatest { userDao.observeLatestAssessment(it, PLACEMENT) }.map { last ->
        last?.completedAt == null || clock.nowMillis() - last.completedAt!! > REASSESS_DAYS * DAY_MS
    }

    /**
     * Fait noter par l'IA le courriel rédigé lors du dernier positionnement. Si un niveau est estimé,
     * il remplace l'auto-évaluation de l'expression écrite (méthode « Évalué par l'IA »).
     */
    suspend fun evaluateLatestWriting(): com.englishcoachai.core.ai.AiResult<com.englishcoachai.core.ai.WritingEvaluation>? {
        val uid = users.ensureProfileId()
        val last = userDao.observeLatestAssessment(uid, PLACEMENT).first() ?: return null
        val sample = runCatching { json.decodeFromString(StoredPlacement.serializer(), last.resultsJson).writingSample }.getOrNull()
        if (sample.isNullOrBlank()) return null
        val r = gateway.evaluateWriting(com.englishcoachai.core.evaluation.PlacementBank.WRITING_PROMPT, sample)
        if (r is com.englishcoachai.core.ai.AiResult.Success) {
            val now = clock.nowMillis()
            r.value.level?.let { level ->
                userDao.insertLevels(listOf(LanguageLevelEntity(
                    userId = uid, skill = Skill.WRITING, level = level,
                    score = (com.englishcoachai.core.evaluation.MEASURED_LEVELS.indexOf(level).coerceAtLeast(0) + 1) * 20f,
                    assessedAt = now, assessmentId = last.id, method = com.englishcoachai.core.model.AssessmentMethod.AI_EVALUATION,
                )))
            }
            r.value.corrections.forEach { c ->
                activityDao.recordMistake(com.englishcoachai.core.database.entity.UserMistakeEntity(
                    userId = uid, category = com.englishcoachai.core.model.MistakeCategory.GRAMMAR, original = c.original, corrected = c.corrected,
                    explanationFr = c.explanationFr, source = "ASSESSMENT", sourceId = last.id, createdAt = now, lastSeenAt = now,
                ))
            }
        }
        return r
    }

    companion object {
        const val PLACEMENT = "PLACEMENT"
        const val REASSESS_DAYS = 28L
        private const val DAY_MS = 86_400_000L
    }
}
