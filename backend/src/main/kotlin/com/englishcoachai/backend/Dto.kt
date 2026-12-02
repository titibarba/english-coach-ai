package com.englishcoachai.backend

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable data class TurnDto(val role: String, val content: String)

@Serializable
data class TutorReplyRequest(
    val mode: String,
    val level: String? = null,
    @SerialName("scenario_brief") val scenarioBrief: String? = null,
    @SerialName("recurring_mistakes") val recurringMistakes: List<String> = emptyList(),
    @SerialName("target_vocabulary") val targetVocabulary: List<String> = emptyList(),
    val history: List<TurnDto> = emptyList(),
    @SerialName("user_message") val userMessage: String,
    @SerialName("allow_training") val allowTraining: Boolean = false,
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

@Serializable data class UsageDto(@SerialName("input_tokens") val inputTokens: Long, @SerialName("output_tokens") val outputTokens: Long)

@Serializable data class TutorReplyResponse(val message: String, val corrections: List<CorrectionDto>, val usage: UsageDto? = null)

@Serializable
data class SessionEvaluationRequest(
    val mode: String,
    val level: String? = null,
    @SerialName("scenario_brief") val scenarioBrief: String? = null,
    val criteria: List<String> = emptyList(),
    val history: List<TurnDto>,
)

@Serializable data class CriterionDto(val score: Int? = null, @SerialName("comment_fr") val commentFr: String)

@Serializable
data class SessionEvaluationResponse(
    val fluency: CriterionDto, val vocabulary: CriterionDto, val grammar: CriterionDto,
    val comprehension: CriterionDto, val professionalism: CriterionDto, val clarity: CriterionDto,
    @SerialName("strengths_fr") val strengthsFr: List<String>,
    @SerialName("improvements_fr") val improvementsFr: List<String>,
    val usage: UsageDto? = null,
)

@Serializable data class WritingEvaluationRequest(val prompt: String, val text: String)

@Serializable data class WritingCorrectionDto(val original: String, val corrected: String, @SerialName("explanation_fr") val explanationFr: String)

@Serializable
data class WritingEvaluationResponse(
    val level: String? = null,
    @SerialName("rationale_fr") val rationaleFr: String,
    val corrections: List<WritingCorrectionDto> = emptyList(),
    val usage: UsageDto? = null,
)

@Serializable
data class MeResponse(val ok: Boolean, @SerialName("used_tokens_today") val usedTokensToday: Long, @SerialName("daily_token_budget") val dailyTokenBudget: Long)

@Serializable data class ErrorResponse(val error: String, val message: String)
