package com.englishcoachai.backend

/** Tour de conversation transmis au modèle. */
data class LlmTurn(val role: Role, val text: String) { enum class Role { USER, ASSISTANT } }

data class LlmUsage(val inputTokens: Long, val outputTokens: Long, val cacheReadTokens: Long = 0, val cacheWriteTokens: Long = 0) {
    val billableTotal: Long get() = inputTokens + outputTokens + cacheReadTokens + cacheWriteTokens
}

sealed interface LlmResult {
    /** [json] : texte JSON conforme au schéma demandé. */
    data class Success(val json: String, val usage: LlmUsage) : LlmResult
    data class Refused(val category: String?, val usage: LlmUsage) : LlmResult
    data class Failure(val kind: Kind, val detail: String) : LlmResult {
        enum class Kind { RATE_LIMITED, OVERLOADED, UPSTREAM, BAD_OUTPUT }
    }
}

enum class Effort { LOW, MEDIUM, HIGH }

/** Abstraction du fournisseur de modèle : remplaçable sans toucher aux routes ni à l'application. */
interface LlmClient {
    suspend fun complete(
        stableSystem: String,
        sessionContext: String,
        turns: List<LlmTurn>,
        schema: Map<String, Any>,
        effort: Effort,
        maxTokens: Long,
    ): LlmResult
}
