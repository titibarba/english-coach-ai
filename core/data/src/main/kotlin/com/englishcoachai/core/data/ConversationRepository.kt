package com.englishcoachai.core.data

import com.englishcoachai.core.ai.ChatTurn
import com.englishcoachai.core.ai.Correction
import com.englishcoachai.core.ai.GatewayReply
import com.englishcoachai.core.ai.PedagogicalContext
import com.englishcoachai.core.ai.TutorGateway
import com.englishcoachai.core.ai.TutorRequest
import com.englishcoachai.core.ai.offline.OfflineTutorProvider
import com.englishcoachai.core.common.AppClock
import com.englishcoachai.core.database.dao.ActivityDao
import com.englishcoachai.core.database.dao.ContentDao
import com.englishcoachai.core.database.entity.ConversationMessageEntity
import com.englishcoachai.core.database.entity.ConversationSessionEntity
import com.englishcoachai.core.database.entity.UserMistakeEntity
import com.englishcoachai.core.model.ConversationMessage
import com.englishcoachai.core.model.ConversationSummary
import com.englishcoachai.core.model.MessageRole
import com.englishcoachai.core.model.TutorMode
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

data class SendResult(val gateway: GatewayReply, val corrections: List<Correction>)

@OptIn(ExperimentalCoroutinesApi::class)
@Singleton
class ConversationRepository @Inject constructor(
    private val dao: ActivityDao,
    private val contentDao: ContentDao,
    private val users: UserRepository,
    private val gateway: TutorGateway,
    private val assessments: AssessmentRepository,
    private val clock: AppClock,
) {
    val summaries: Flow<List<ConversationSummary>> =
        users.profile.filterNotNull().flatMapLatest { dao.observeSessionSummaries(it.id) }.map { l -> l.map { it.toModel() } }

    fun messages(sessionId: Long): Flow<List<ConversationMessage>> = dao.observeMessages(sessionId).map { l -> l.map { it.toModel() } }

    /** Ouvre une séance ; le professeur pose la première question (une seule à la fois). */
    suspend fun startSession(mode: TutorMode, scenarioId: Long? = null): Long {
        val userId = users.ensureProfileId()
        val scenario = scenarioId?.let { contentDao.getScenario(it) }
        val now = clock.nowMillis()
        val id = dao.insertSession(
            ConversationSessionEntity(userId = userId, mode = mode, title = scenario?.title ?: mode.labelFr, scenarioId = scenario?.id, startedAt = now)
        )
        dao.insertMessage(ConversationMessageEntity(sessionId = id, role = MessageRole.TUTOR, content = OfflineTutorProvider.opening(mode), createdAt = now))
        return id
    }

    suspend fun send(sessionId: Long, text: String): SendResult {
        val session = requireNotNull(dao.getSession(sessionId)) { "Séance introuvable" }
        val previous = dao.messages(sessionId)
        val history = previous.map { ChatTurn(it.role, it.content) }
        val sentAt = clock.nowMillis()
        val lastTutorAt = previous.lastOrNull { it.role == MessageRole.TUTOR }?.createdAt ?: sentAt
        dao.insertMessage(ConversationMessageEntity(sessionId = sessionId, role = MessageRole.USER, content = text.trim(), createdAt = sentAt))
        val mistakes = dao.observeRecurringMistakes(session.userId, 5).first().map { "${it.original} → ${it.corrected}" }
        val context = PedagogicalContext(
            mode = session.mode,
            level = assessments.priorities.first()?.workingLevel
                ?: users.skillLevels.first().firstOrNull { it.skill == com.englishcoachai.core.model.Skill.SPEAKING }?.level,
            scenarioBrief = session.scenarioId?.let { contentDao.getScenario(it)?.rolePlayBrief },
            recurringMistakes = mistakes,
        )
        val reply = gateway.reply(TutorRequest(context, history, text.trim()))
        val now = clock.nowMillis()
        dao.insertMessage(ConversationMessageEntity(sessionId = sessionId, role = MessageRole.TUTOR, content = reply.reply.message, createdAt = now))
        reply.reply.corrections.forEach { c ->
            dao.recordMistake(
                UserMistakeEntity(
                    userId = session.userId, category = c.category, original = c.original, corrected = c.corrected,
                    explanationFr = c.explanationFr, naturalAlternative = c.naturalAlternative, practiceSentence = c.practiceSentence,
                    source = "CONVERSATION", sourceId = sessionId, createdAt = now, lastSeenAt = now,
                )
            )
        }
        // Temps de conversation estimé : intervalle entre la question et la réponse, plafonné à 3 minutes.
        val seconds = ((sentAt - lastTutorAt) / 1000).toInt().coerceIn(5, 180)
        dao.addActivity(session.userId, clock.todayEpochDay(), seconds = seconds, conversationSeconds = seconds)
        return SendResult(reply, reply.reply.corrections)
    }

    suspend fun delete(sessionId: Long) = dao.deleteSession(sessionId)
}
