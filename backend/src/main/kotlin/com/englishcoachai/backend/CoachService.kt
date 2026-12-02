package com.englishcoachai.backend

import kotlinx.serialization.json.Json

/** Erreur métier traduite en code HTTP par les routes. */
class ApiException(val status: Int, val code: String, override val message: String) : RuntimeException(message)

/**
 * Logique du service : construit les requêtes pour le modèle et valide ses réponses.
 * Indépendante du fournisseur (passe par [LlmClient]).
 */
class CoachService(private val llm: LlmClient, private val quotas: QuotaManager) {
    private val json = Json { ignoreUnknownKeys = true; explicitNulls = false }

    suspend fun reply(caller: String, req: TutorReplyRequest): TutorReplyResponse {
        require(req.userMessage.isNotBlank() && req.userMessage.length <= MAX_MESSAGE) { "user_message vide ou trop long" }
        val turns = toTurns(req.history.takeLast(MAX_HISTORY)) + LlmTurn(LlmTurn.Role.USER, req.userMessage)
        val context = Prompts.tutorContext(req.mode, req.level, req.scenarioBrief?.take(MAX_BRIEF), req.recurringMistakes.take(5), req.targetVocabulary.take(10))
        val parsed = call(caller, Prompts.TUTOR_SYSTEM, context, turns, Prompts.TUTOR_REPLY_SCHEMA, Effort.LOW, 4_000) { text, usage ->
            json.decodeFromString(TutorReplyResponse.serializer(), text).copy(usage = usage)
        }
        return parsed.copy(corrections = parsed.corrections.take(MAX_CORRECTIONS))
    }

    suspend fun evaluateSession(caller: String, req: SessionEvaluationRequest): SessionEvaluationResponse {
        require(req.history.any { it.role == "user" }) { "Aucun message de l'apprenant à évaluer" }
        val transcript = req.history.takeLast(MAX_EVAL_HISTORY).joinToString("\n") { t ->
            (if (t.role == "user") "LEARNER: " else "OTHER SPEAKER: ") + t.content.take(MAX_MESSAGE)
        }
        val context = buildString {
            appendLine("Conversation mode: ${Prompts.modeDescription(req.mode)}")
            appendLine("Learner's working level: ${req.level ?: "unknown"}")
            req.scenarioBrief?.let { appendLine("Scenario: ${it.take(MAX_BRIEF)}") }
            if (req.criteria.isNotEmpty()) appendLine("Scenario evaluation focus: ${req.criteria.joinToString(", ")}")
        }
        val turns = listOf(LlmTurn(LlmTurn.Role.USER, "Transcript to evaluate:\n$transcript"))
        return call(caller, Prompts.SESSION_EVALUATION_SYSTEM, context, turns, Prompts.SESSION_EVALUATION_SCHEMA, Effort.MEDIUM, 8_000) { text, usage ->
            json.decodeFromString(SessionEvaluationResponse.serializer(), text).let { r ->
                fun c(x: CriterionDto) = x.copy(score = x.score?.coerceIn(1, 5))
                r.copy(fluency = c(r.fluency), vocabulary = c(r.vocabulary), grammar = c(r.grammar), comprehension = c(r.comprehension),
                    professionalism = c(r.professionalism), clarity = c(r.clarity),
                    strengthsFr = r.strengthsFr.take(3), improvementsFr = r.improvementsFr.take(3), usage = usage)
            }
        }
    }

    suspend fun evaluateWriting(caller: String, req: WritingEvaluationRequest): WritingEvaluationResponse {
        require(req.text.length <= 4_000) { "Texte trop long" }
        if (req.text.trim().split(Regex("\\s+")).count { it.isNotBlank() } < MIN_WRITING_WORDS) {
            return WritingEvaluationResponse(null, "Texte trop court pour estimer un niveau.", emptyList(), null)
        }
        val turns = listOf(LlmTurn(LlmTurn.Role.USER, "Task: ${req.prompt.take(500)}\n\nLearner's text:\n${req.text}"))
        return call(caller, Prompts.WRITING_EVALUATION_SYSTEM, "Placement test, written production.", turns, Prompts.WRITING_EVALUATION_SCHEMA, Effort.MEDIUM, 6_000) { text, usage ->
            json.decodeFromString(WritingEvaluationResponse.serializer(), text).copy(usage = usage).let { r ->
                r.copy(level = r.level?.takeIf { it in LEVELS }, corrections = r.corrections.take(5))
            }
        }
    }

    private suspend fun <T> call(
        caller: String, system: String, context: String, turns: List<LlmTurn>, schema: Map<String, Any>,
        effort: Effort, maxTokens: Long, parse: (String, UsageDto) -> T,
    ): T {
        quotas.checkAndCountRequest(caller)
        return when (val r = llm.complete(system, context, turns, schema, effort, maxTokens)) {
            is LlmResult.Success -> {
                quotas.recordTokens(caller, r.usage.billableTotal)
                runCatching { parse(r.json, UsageDto(r.usage.inputTokens + r.usage.cacheReadTokens + r.usage.cacheWriteTokens, r.usage.outputTokens)) }
                    .getOrElse { throw ApiException(502, "bad_model_output", "Réponse du modèle inutilisable") }
            }
            is LlmResult.Refused -> {
                quotas.recordTokens(caller, r.usage.billableTotal)
                throw ApiException(422, "refused", "Le modèle a refusé de répondre à ce message.")
            }
            is LlmResult.Failure -> throw when (r.kind) {
                LlmResult.Failure.Kind.RATE_LIMITED -> ApiException(429, "upstream_rate_limited", "Service IA saturé, réessayez dans un instant.")
                LlmResult.Failure.Kind.OVERLOADED -> ApiException(503, "upstream_overloaded", "Service IA temporairement surchargé.")
                LlmResult.Failure.Kind.UPSTREAM -> ApiException(502, "upstream_error", "Service IA indisponible.")
                LlmResult.Failure.Kind.BAD_OUTPUT -> ApiException(502, "bad_model_output", "Réponse du modèle incomplète.")
            }
        }
    }

    private fun toTurns(history: List<TurnDto>): List<LlmTurn> {
        // Le premier tour envoyé au modèle doit venir de l'utilisateur ; on fusionne les tours consécutifs du même rôle.
        val mapped = history.filter { it.role == "user" || it.role == "tutor" || it.role == "assistant" }
            .map { LlmTurn(if (it.role == "user") LlmTurn.Role.USER else LlmTurn.Role.ASSISTANT, it.content.take(MAX_MESSAGE)) }
        val merged = mutableListOf<LlmTurn>()
        for (t in mapped) {
            val last = merged.lastOrNull()
            if (last != null && last.role == t.role) merged[merged.lastIndex] = last.copy(text = last.text + "\n" + t.text) else merged += t
        }
        // Si l'historique commence par le professeur, on le présente comme contexte côté utilisateur.
        if (merged.firstOrNull()?.role == LlmTurn.Role.ASSISTANT) {
            merged.add(0, LlmTurn(LlmTurn.Role.USER, "(Start of the practice session.)"))
        }
        // Le message courant de l'apprenant suit : le dernier tour doit donc être celui du professeur.
        if (merged.lastOrNull()?.role == LlmTurn.Role.USER) merged.add(LlmTurn(LlmTurn.Role.ASSISTANT, "(…)"))
        return merged
    }

    companion object {
        const val MAX_HISTORY = 12
        const val MAX_EVAL_HISTORY = 60
        const val MAX_MESSAGE = 2_000
        const val MAX_BRIEF = 1_500
        const val MAX_CORRECTIONS = 3
        const val MIN_WRITING_WORDS = 20
        val LEVELS = setOf("A1", "A2", "B1", "B2", "C1", "C2")
    }
}
