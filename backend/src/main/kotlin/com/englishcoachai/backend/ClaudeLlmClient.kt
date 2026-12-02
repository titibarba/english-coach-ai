package com.englishcoachai.backend

import com.anthropic.client.AnthropicClient
import com.anthropic.client.okhttp.AnthropicOkHttpClient
import com.anthropic.core.JsonValue
import com.anthropic.errors.AnthropicIoException
import com.anthropic.errors.AnthropicServiceException
import com.anthropic.errors.RateLimitException
import com.anthropic.models.messages.CacheControlEphemeral
import com.anthropic.models.messages.JsonOutputFormat
import com.anthropic.models.messages.Message
import com.anthropic.models.messages.MessageCreateParams
import com.anthropic.models.messages.OutputConfig
import com.anthropic.models.messages.StopReason
import com.anthropic.models.messages.TextBlockParam
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.slf4j.LoggerFactory

/**
 * Appel de Claude via le SDK Java officiel (POST /v1/messages).
 * - Consignes pédagogiques stables en tête et mises en cache ; contexte de séance (variable) après le point de cache.
 * - Sortie JSON garantie par un schéma (output_config.format) : pas d'analyse de texte libre.
 * - Repli serveur en cas de refus (« fallbacks: default »), comme recommandé pour ce modèle.
 * Aucun contenu de conversation n'est journalisé.
 */
class ClaudeLlmClient(
    private val client: AnthropicClient,
    private val model: String,
) : LlmClient {
    private val log = LoggerFactory.getLogger(ClaudeLlmClient::class.java)

    override suspend fun complete(
        stableSystem: String,
        sessionContext: String,
        turns: List<LlmTurn>,
        schema: Map<String, Any>,
        effort: Effort,
        maxTokens: Long,
    ): LlmResult = withContext(Dispatchers.IO) {
        val builder = MessageCreateParams.builder()
            .model(model)
            .maxTokens(maxTokens)
            .systemOfTextBlockParams(
                listOf(
                    TextBlockParam.builder().text(stableSystem).cacheControl(CacheControlEphemeral.builder().build()).build(),
                    TextBlockParam.builder().text(sessionContext).build(),
                )
            )
            // Met aussi en cache l'historique de la conversation d'un tour à l'autre.
            .cacheControl(CacheControlEphemeral.builder().build())
            .outputConfig(
                OutputConfig.builder()
                    .effort(
                        when (effort) {
                            Effort.LOW -> OutputConfig.Effort.LOW
                            Effort.MEDIUM -> OutputConfig.Effort.MEDIUM
                            Effort.HIGH -> OutputConfig.Effort.HIGH
                        }
                    )
                    .format(JsonOutputFormat.builder().schema(JsonOutputFormat.Schema.builder().apply {
                        schema.forEach { (k, v) -> putAdditionalProperty(k, JsonValue.from(v)) }
                    }.build()).build())
                    .build()
            )
            .putAdditionalHeader("anthropic-beta", "server-side-fallback-2026-07-01")
            .putAdditionalBodyProperty("fallbacks", JsonValue.from("default"))
        turns.forEach { t ->
            when (t.role) {
                LlmTurn.Role.USER -> builder.addUserMessage(t.text)
                LlmTurn.Role.ASSISTANT -> builder.addAssistantMessage(t.text)
            }
        }
        try {
            val response: Message = client.messages().create(builder.build())
            val u = response.usage()
            val usage = LlmUsage(
                u.inputTokens(), u.outputTokens(),
                u.cacheReadInputTokens().orElse(0L), u.cacheCreationInputTokens().orElse(0L),
            )
            log.info("claude ok model={} stop={} in={} out={} cacheRead={} cacheWrite={}",
                model, response.stopReason().orElse(null), usage.inputTokens, usage.outputTokens, usage.cacheReadTokens, usage.cacheWriteTokens)
            val stop = response.stopReason().orElse(null)
            if (stop == StopReason.REFUSAL) {
                return@withContext LlmResult.Refused(response.stopDetails().flatMap { it.category() }.map { it.toString() }.orElse(null), usage)
            }
            if (stop == StopReason.MAX_TOKENS) return@withContext LlmResult.Failure(LlmResult.Failure.Kind.BAD_OUTPUT, "max_tokens")
            val text = response.content().mapNotNull { b -> b.text().map { it.text() }.orElse(null) }.joinToString("")
            if (text.isBlank()) LlmResult.Failure(LlmResult.Failure.Kind.BAD_OUTPUT, "empty")
            else LlmResult.Success(text, usage)
        } catch (e: RateLimitException) {
            log.warn("claude rate limited")
            LlmResult.Failure(LlmResult.Failure.Kind.RATE_LIMITED, "rate_limit")
        } catch (e: AnthropicServiceException) {
            val overloaded = e.statusCode() == 529 || e.errorType().map { it.toString().contains("overloaded", ignoreCase = true) }.orElse(false)
            log.warn("claude error status={} overloaded={}", e.statusCode(), overloaded)
            LlmResult.Failure(if (overloaded) LlmResult.Failure.Kind.OVERLOADED else LlmResult.Failure.Kind.UPSTREAM, "status ${e.statusCode()}")
        } catch (e: AnthropicIoException) {
            log.warn("claude network error")
            LlmResult.Failure(LlmResult.Failure.Kind.UPSTREAM, "network")
        }
    }

    companion object {
        const val DEFAULT_MODEL = "claude-opus-5-5"

        /** Clé lue dans ANTHROPIC_API_KEY (jamais dans le code ni dans l'application mobile). */
        fun fromEnv(model: String): ClaudeLlmClient = ClaudeLlmClient(AnthropicOkHttpClient.fromEnv(), model)
    }
}
