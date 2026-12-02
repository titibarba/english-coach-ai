package com.englishcoachai.core.ai.backend

import com.englishcoachai.core.ai.AiError
import com.englishcoachai.core.ai.AiResult
import com.englishcoachai.core.ai.ConversationalAiProvider
import com.englishcoachai.core.ai.ConnectionInfo
import com.englishcoachai.core.ai.Correction
import com.englishcoachai.core.ai.CriterionScore
import com.englishcoachai.core.ai.SessionEvaluation
import com.englishcoachai.core.ai.WritingCorrection
import com.englishcoachai.core.ai.WritingEvaluation
import com.englishcoachai.core.model.CefrLevel
import com.englishcoachai.core.ai.ReplySource
import com.englishcoachai.core.ai.TutorReply
import com.englishcoachai.core.ai.TutorRequest
import com.englishcoachai.core.ai.Usage
import com.englishcoachai.core.model.MistakeCategory
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.SerializationException
import retrofit2.HttpException
import java.io.IOException

/** Fournisseur qui passe par le backend sécurisé. Aucune clé de fournisseur IA dans l'application. */
class BackendAiProvider(private val api: TutorBackendApi, private val allowTraining: Boolean) : ConversationalAiProvider {
    override val id = "backend"

    override suspend fun reply(request: TutorRequest): AiResult<TutorReply> = try {
        val dto = api.reply(
            TutorReplyRequestDto(
                mode = request.context.mode.name,
                level = request.context.level?.name,
                scenarioBrief = request.context.scenarioBrief,
                recurringMistakes = request.context.recurringMistakes.take(MAX_MISTAKES),
                targetVocabulary = request.context.targetVocabulary.take(MAX_VOCAB),
                history = request.history.takeLast(MAX_HISTORY).map { TurnDto(it.role.name.lowercase(), it.content) },
                userMessage = request.userMessage,
                allowTraining = allowTraining,
            )
        )
        AiResult.Success(
            TutorReply(
                message = dto.message,
                corrections = dto.corrections.map {
                    Correction(
                        it.original, it.corrected, it.explanationFr, it.naturalAlternative, it.practiceSentence,
                        runCatching { MistakeCategory.valueOf(it.category.uppercase()) }.getOrDefault(MistakeCategory.GRAMMAR),
                    )
                },
                source = ReplySource.CLOUD_AI,
                usage = dto.usage?.let { Usage(it.inputTokens, it.outputTokens) },
            )
        )
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        AiResult.Failure(mapError(e))
    }

    suspend fun evaluateSession(body: SessionEvaluationRequestDto): AiResult<SessionEvaluation> = safe {
        val r = api.evaluateSession(body)
        SessionEvaluation(
            criteria = listOf(
                CriterionScore("fluency", "Fluidité", r.fluency.score, r.fluency.commentFr),
                CriterionScore("vocabulary", "Vocabulaire", r.vocabulary.score, r.vocabulary.commentFr),
                CriterionScore("grammar", "Grammaire", r.grammar.score, r.grammar.commentFr),
                CriterionScore("comprehension", "Compréhension", r.comprehension.score, r.comprehension.commentFr),
                CriterionScore("professionalism", "Professionnalisme", r.professionalism.score, r.professionalism.commentFr),
                CriterionScore("clarity", "Clarté des explications", r.clarity.score, r.clarity.commentFr),
            ).map { it.copy(score = it.score?.coerceIn(1, 5)) },
            strengthsFr = r.strengthsFr, improvementsFr = r.improvementsFr,
        )
    }

    suspend fun evaluateWriting(prompt: String, text: String): AiResult<WritingEvaluation> = safe {
        val r = api.evaluateWriting(WritingEvaluationRequestDto(prompt, text))
        WritingEvaluation(
            level = r.level?.let { runCatching { CefrLevel.valueOf(it) }.getOrNull() },
            rationaleFr = r.rationaleFr,
            corrections = r.corrections.map { WritingCorrection(it.original, it.corrected, it.explanationFr) },
        )
    }

    suspend fun me(): AiResult<ConnectionInfo> = safe { api.me().let { ConnectionInfo(it.usedTokensToday, it.dailyTokenBudget) } }

    private inline fun <T> safe(block: () -> T): AiResult<T> = try {
        AiResult.Success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        AiResult.Failure(mapError(e))
    }

    private fun mapError(e: Exception): AiError = when (e) {
        is HttpException -> when (e.code()) {
            401, 403 -> AiError.Unauthorized
            402 -> AiError.QuotaExceeded
            422 -> AiError.Refused
            429 -> AiError.RateLimited
            else -> AiError.Server(e.code())
        }
        is IOException -> AiError.Network
        is SerializationException -> AiError.Unexpected("Réponse invalide du serveur")
        else -> AiError.Unexpected(e.message ?: "Erreur inattendue")
    }

    companion object {
        const val MAX_HISTORY = 12
        const val MAX_MISTAKES = 5
        const val MAX_VOCAB = 10
    }
}
