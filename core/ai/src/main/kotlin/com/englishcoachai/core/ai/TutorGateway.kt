package com.englishcoachai.core.ai

import com.englishcoachai.core.ai.backend.BackendAiProvider
import com.englishcoachai.core.ai.backend.TutorBackendApi
import com.englishcoachai.core.ai.offline.OfflineTutorProvider
import com.englishcoachai.core.common.AppClock
import com.englishcoachai.core.datastore.UserPreferencesDataSource
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import javax.inject.Inject
import javax.inject.Singleton

data class GatewayReply(val reply: TutorReply, val degradedReason: AiError?)

/**
 * Point d'entrée unique du professeur IA. Choisit le fournisseur et bascule automatiquement
 * sur le mode hors ligne en cas d'indisponibilité, de quota ou d'absence de consentement.
 */
@Singleton
class TutorGateway @Inject constructor(
    private val prefs: UserPreferencesDataSource,
    private val okHttp: OkHttpClient,
    private val offline: OfflineTutorProvider,
    clock: AppClock,
) {
    private val limiter = RateLimiter(maxRequests = 20, windowMillis = 60_000) { clock.nowMillis() }
    val usage = UsageTracker()
    private var cached: Pair<String, ConversationalAiProvider>? = null
    private val json = Json { ignoreUnknownKeys = true; explicitNulls = false }

    suspend fun reply(request: TutorRequest): GatewayReply {
        val p = prefs.preferences.first()
        val reason: AiError? = when {
            p.backendUrl.isBlank() -> AiError.NotConfigured
            !p.cloudAiConsent -> AiError.ConsentRequired
            !limiter.tryAcquire() -> AiError.RateLimited
            else -> null
        }
        if (reason == null) {
            when (val r = provider(p.backendUrl, p.modelTrainingConsent).reply(request)) {
                is AiResult.Success -> { usage.record(r.value.usage); return GatewayReply(r.value, null) }
                is AiResult.Failure -> return fallback(request, r.error)
            }
        }
        return fallback(request, reason)
    }

    private suspend fun fallback(request: TutorRequest, reason: AiError): GatewayReply {
        val r = offline.reply(request) as AiResult.Success
        return GatewayReply(r.value, reason)
    }

    @Synchronized
    private fun provider(baseUrl: String, allowTraining: Boolean): ConversationalAiProvider {
        val key = "$baseUrl|$allowTraining"
        cached?.takeIf { it.first == key }?.let { return it.second }
        val url = if (baseUrl.endsWith("/")) baseUrl else "$baseUrl/"
        val api = Retrofit.Builder().baseUrl(url).client(okHttp)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build().create(TutorBackendApi::class.java)
        return BackendAiProvider(api, allowTraining).also { cached = key to it }
    }
}
