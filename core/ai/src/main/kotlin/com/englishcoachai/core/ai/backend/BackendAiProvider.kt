package com.englishcoachai.core.ai.backend

import com.englishcoachai.core.ai.AiError
import com.englishcoachai.core.ai.AiResult
import com.englishcoachai.core.ai.ConversationalAiProvider
import com.englishcoachai.core.ai.Correction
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
    } catch (e: HttpException) {
        AiResult.Failure(
            when (e.code()) {
                429 -> AiError.RateLimited
                402 -> AiError.QuotaExceeded
                else -> AiError.Server(e.code())
            }
        )
    } catch (e: IOException) {
        AiResult.Failure(AiError.Network)
    } catch (e: SerializationException) {
        AiResult.Failure(AiError.Unexpected("Réponse invalide du serveur"))
    }

    companion object {
        const val MAX_HISTORY = 12
        const val MAX_MISTAKES = 5
        const val MAX_VOCAB = 10
    }
}
