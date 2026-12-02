package com.englishcoachai.core.ai.backend

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST

/**
 * Contrat du backend sécurisé (voir docs/API.md). Le backend détient la clé du fournisseur IA,
 * applique les quotas et ne conserve pas les échanges pour l'entraînement.
 */
interface TutorBackendApi {
    @POST("v1/tutor/reply")
    suspend fun reply(@Body body: TutorReplyRequestDto): TutorReplyResponseDto

    @POST("v1/tutor/evaluate")
    suspend fun evaluateSession(@Body body: SessionEvaluationRequestDto): SessionEvaluationResponseDto

    @POST("v1/writing/evaluate")
    suspend fun evaluateWriting(@Body body: WritingEvaluationRequestDto): WritingEvaluationResponseDto

    @GET("v1/me")
    suspend fun me(): MeResponseDto
}

@Serializable
data class SessionEvaluationRequestDto(
    val mode: String,
    val level: String?,
    @SerialName("scenario_brief") val scenarioBrief: String? = null,
    val criteria: List<String> = emptyList(),
    val history: List<TurnDto>,
)

@Serializable data class CriterionDto(val score: Int? = null, @SerialName("comment_fr") val commentFr: String = "")

@Serializable
data class SessionEvaluationResponseDto(
    val fluency: CriterionDto, val vocabulary: CriterionDto, val grammar: CriterionDto,
    val comprehension: CriterionDto, val professionalism: CriterionDto, val clarity: CriterionDto,
    @SerialName("strengths_fr") val strengthsFr: List<String> = emptyList(),
    @SerialName("improvements_fr") val improvementsFr: List<String> = emptyList(),
)

@Serializable data class WritingEvaluationRequestDto(val prompt: String, val text: String)

@Serializable data class WritingCorrectionDto(val original: String, val corrected: String, @SerialName("explanation_fr") val explanationFr: String)

@Serializable
data class WritingEvaluationResponseDto(
    val level: String? = null,
    @SerialName("rationale_fr") val rationaleFr: String = "",
    val corrections: List<WritingCorrectionDto> = emptyList(),
)

@Serializable
data class MeResponseDto(val ok: Boolean, @SerialName("used_tokens_today") val usedTokensToday: Long = 0, @SerialName("daily_token_budget") val dailyTokenBudget: Long = 0)

@Serializable
data class TutorReplyRequestDto(
    val mode: String,
    val level: String?,
    @SerialName("scenario_brief") val scenarioBrief: String? = null,
    @SerialName("recurring_mistakes") val recurringMistakes: List<String> = emptyList(),
    @SerialName("target_vocabulary") val targetVocabulary: List<String> = emptyList(),
    val history: List<TurnDto>,
    @SerialName("user_message") val userMessage: String,
    @SerialName("allow_training") val allowTraining: Boolean,
)

@Serializable data class TurnDto(val role: String, val content: String)

@Serializable
data class TutorReplyResponseDto(
    val message: String,
    val corrections: List<CorrectionDto> = emptyList(),
    val usage: UsageDto? = null,
)

@Serializable
data class CorrectionDto(
    val original: String,
    val corrected: String,
    @SerialName("explanation_fr") val explanationFr: String,
    @SerialName("natural_alternative") val naturalAlternative: String? = null,
    @SerialName("practice_sentence") val practiceSentence: String? = null,
    val category: String,
)

@Serializable data class UsageDto(@SerialName("input_tokens") val inputTokens: Int, @SerialName("output_tokens") val outputTokens: Int)
