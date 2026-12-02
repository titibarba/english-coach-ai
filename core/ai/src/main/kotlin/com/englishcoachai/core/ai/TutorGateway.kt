package com.englishcoachai.core.ai

import com.englishcoachai.core.ai.backend.BackendAiProvider
import com.englishcoachai.core.ai.backend.SessionEvaluationRequestDto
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
    private val accessCodes: AccessCodeStore,
    clock: AppClock,
) {
    private val limiter = RateLimiter(maxRequests = 20, windowMillis = 60_000) { clock.nowMillis() }
    val usage = UsageTracker()
    private var cached: Pair<String, BackendAiProvider>? = null
    private val json = Json { ignoreUnknownKeys = true; explicitNulls = false }

    suspend fun reply(request: TutorRequest): GatewayReply {
        val p = prefs.preferences.first()
        val reason: AiError? = precondition(p) ?: if (!limiter.tryAcquire()) AiError.RateLimited else null
        if (reason == null) {
            when (val r = provider(p.backendUrl, p.modelTrainingConsent).reply(request)) {
                is AiResult.Success -> { usage.record(r.value.usage); return GatewayReply(r.value, null) }
                is AiResult.Failure -> return fallback(request, r.error)
            }
        }
        return fallback(request, reason)
    }

    /** Évaluation de fin de séance : jamais simulée hors ligne (pas de fausses notes). */
    suspend fun evaluateSession(body: SessionEvaluationRequestDto): AiResult<SessionEvaluation> {
        val p = prefs.preferences.first()
        precondition(p)?.let { return AiResult.Failure(it) }
        return provider(p.backendUrl, p.modelTrainingConsent).evaluateSession(body)
    }

    suspend fun evaluateWriting(prompt: String, text: String): AiResult<WritingEvaluation> {
        val p = prefs.preferences.first()
        precondition(p)?.let { return AiResult.Failure(it) }
        return provider(p.backendUrl, p.modelTrainingConsent).evaluateWriting(prompt, text)
    }

    /** Vérifie l'adresse et le code d'accès sans appeler le modèle. */
    suspend fun checkConnection(): AiResult<ConnectionInfo> {
        val p = prefs.preferences.first()
        if (p.backendUrl.isBlank()) return AiResult.Failure(AiError.NotConfigured)
        if (accessCodes.get().isNullOrBlank()) return AiResult.Failure(AiError.Unauthorized)
        return provider(p.backendUrl, p.modelTrainingConsent).me()
    }

    private fun precondition(p: com.englishcoachai.core.model.UserPreferences): AiError? = when {
        p.backendUrl.isBlank() -> AiError.NotConfigured
        !p.cloudAiConsent -> AiError.ConsentRequired
        accessCodes.get().isNullOrBlank() -> AiError.Unauthorized
        else -> null
    }

    private suspend fun fallback(request: TutorRequest, reason: AiError): GatewayReply {
        val r = offline.reply(request) as AiResult.Success
        return GatewayReply(r.value, reason)
    }

    @Synchronized
    private fun provider(baseUrl: String, allowTraining: Boolean): BackendAiProvider {
        val key = "$baseUrl|$allowTraining"
        cached?.takeIf { it.first == key }?.let { return it.second }
        val url = if (baseUrl.endsWith("/")) baseUrl else "$baseUrl/"
        // Le code d'accès est lu à chaque requête : le modifier dans les paramètres prend effet immédiatement.
        val client = okHttp.newBuilder().addInterceptor { chain ->
            val code = accessCodes.get()
            val req = chain.request().newBuilder().apply { if (!code.isNullOrBlank()) header("Authorization", "Bearer $code") }.build()
            chain.proceed(req)
        }.build()
        val api = Retrofit.Builder().baseUrl(url).client(client)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build().create(TutorBackendApi::class.java)
        return BackendAiProvider(api, allowTraining).also { cached = key to it }
    }
}
