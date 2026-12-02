package com.englishcoachai.core.ai

import com.englishcoachai.core.model.CefrLevel
import com.englishcoachai.core.model.MessageRole
import com.englishcoachai.core.model.MistakeCategory
import com.englishcoachai.core.model.TutorMode

/**
 * Contexte pédagogique minimal transmis à l'IA. Volontairement aucun nom, courriel
 * ni identifiant : seulement ce qui est nécessaire pour adapter l'enseignement.
 */
data class PedagogicalContext(
    val mode: TutorMode,
    val level: CefrLevel?,
    val scenarioBrief: String? = null,
    val recurringMistakes: List<String> = emptyList(),
    val targetVocabulary: List<String> = emptyList(),
)

data class ChatTurn(val role: MessageRole, val content: String)

data class TutorRequest(
    val context: PedagogicalContext,
    /** Historique récent seulement (fenêtre glissante) pour limiter coût et exposition. */
    val history: List<ChatTurn>,
    val userMessage: String,
)

data class Correction(
    val original: String,
    val corrected: String,
    val explanationFr: String,
    val naturalAlternative: String?,
    val practiceSentence: String?,
    val category: MistakeCategory,
)

data class TutorReply(
    val message: String,
    /** Corrections structurées, à présenter à intervalles pertinents (pas à chaque message). */
    val corrections: List<Correction> = emptyList(),
    val source: ReplySource,
    val usage: Usage? = null,
)

enum class ReplySource { CLOUD_AI, OFFLINE_FALLBACK }

data class Usage(val inputTokens: Int, val outputTokens: Int)

sealed interface AiError {
    data object NotConfigured : AiError
    data object ConsentRequired : AiError
    data object Network : AiError
    data object RateLimited : AiError
    data object QuotaExceeded : AiError
    /** Code d'accès absent ou refusé par le serveur. */
    data object Unauthorized : AiError
    /** Le modèle a refusé de répondre à ce message. */
    data object Refused : AiError
    data class Server(val code: Int) : AiError
    data class Unexpected(val message: String) : AiError
}

sealed interface AiResult<out T> {
    data class Success<T>(val value: T) : AiResult<T>
    data class Failure(val error: AiError) : AiResult<Nothing>
}

/** Fournisseur de modèle conversationnel interchangeable (backend maison, autre fournisseur...). */
interface ConversationalAiProvider {
    val id: String
    suspend fun reply(request: TutorRequest): AiResult<TutorReply>
}

/** Critère d'évaluation de fin de séance ; [score] null = pas assez d'éléments pour juger. */
data class CriterionScore(val key: String, val labelFr: String, val score: Int?, val commentFr: String)

data class SessionEvaluation(val criteria: List<CriterionScore>, val strengthsFr: List<String>, val improvementsFr: List<String>)

data class WritingCorrection(val original: String, val corrected: String, val explanationFr: String)

data class WritingEvaluation(val level: com.englishcoachai.core.model.CefrLevel?, val rationaleFr: String, val corrections: List<WritingCorrection>)

data class ConnectionInfo(val usedTokensToday: Long, val dailyTokenBudget: Long)

/** Code d'accès au serveur, saisi par l'utilisateur et stocké chiffré sur l'appareil. */
interface AccessCodeStore {
    fun get(): String?
    fun set(code: String?)
}
