package com.englishcoachai.core.ai

import com.englishcoachai.core.ai.backend.BackendAiProvider
import com.englishcoachai.core.ai.backend.TutorBackendApi
import com.englishcoachai.core.ai.offline.OfflineTutorProvider
import com.englishcoachai.core.model.CefrLevel
import com.englishcoachai.core.model.MessageRole
import com.englishcoachai.core.model.MistakeCategory
import com.englishcoachai.core.model.TutorMode
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

class BackendAiProviderTest {
    private val server = MockWebServer()
    private lateinit var provider: BackendAiProvider

    @Before fun setUp() {
        server.start()
        val api = Retrofit.Builder().baseUrl(server.url("/"))
            .addConverterFactory(Json { ignoreUnknownKeys = true }.asConverterFactory("application/json".toMediaType()))
            .build().create(TutorBackendApi::class.java)
        provider = BackendAiProvider(api, allowTraining = false)
    }

    @After fun tearDown() = server.shutdown()

    private val request = TutorRequest(
        PedagogicalContext(TutorMode.MORTGAGE_CLIENT, CefrLevel.B1, recurringMistakes = listOf("I am agree")),
        history = (1..30).map { ChatTurn(MessageRole.USER, "m$it") },
        userMessage = "I am agree with you",
    )

    @Test fun parsesReplyAndCorrections() = runTest {
        server.enqueue(MockResponse().setBody(
            """{"message":"Great! What is your budget?","corrections":[{"original":"I am agree","corrected":"I agree",
               "explanation_fr":"« agree » est un verbe.","category":"grammar"}],"usage":{"input_tokens":120,"output_tokens":30}}"""
        ))
        val r = provider.reply(request) as AiResult.Success
        assertEquals("Great! What is your budget?", r.value.message)
        assertEquals(MistakeCategory.GRAMMAR, r.value.corrections.single().category)
        assertEquals(120, r.value.usage!!.inputTokens)

        val recorded = server.takeRequest()
        val body = recorded.body.readUtf8()
        assertTrue(body.contains("\"allow_training\":false"))
        assertTrue("historique tronqué", body.contains("m30") && !body.contains("\"m1\""))
        assertEquals("aucune clé côté client", null, recorded.getHeader("Authorization"))
    }

    @Test fun mapsRateLimitAndQuota() = runTest {
        server.enqueue(MockResponse().setResponseCode(429))
        assertEquals(AiResult.Failure(AiError.RateLimited), provider.reply(request))
        server.enqueue(MockResponse().setResponseCode(402))
        assertEquals(AiResult.Failure(AiError.QuotaExceeded), provider.reply(request))
        server.enqueue(MockResponse().setResponseCode(503))
        assertEquals(AiResult.Failure(AiError.Server(503)), provider.reply(request))
    }

    @Test fun mapsNetworkFailure() = runTest {
        server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AT_START))
        assertEquals(AiResult.Failure(AiError.Network), provider.reply(request))
    }

    @Test fun offlineTutorAsksOneQuestionAtATimeThenStops() = runTest {
        val offline = OfflineTutorProvider()
        val history = mutableListOf<ChatTurn>()
        val seen = mutableSetOf<String>()
        repeat(10) {
            val msg = (offline.reply(TutorRequest(PedagogicalContext(TutorMode.MEETING, null), history, "ok")) as AiResult.Success).value
            assertTrue(msg.corrections.isEmpty())
            assertEquals(ReplySource.OFFLINE_FALLBACK, msg.source)
            seen += msg.message
            history += ChatTurn(MessageRole.TUTOR, msg.message)
        }
        assertEquals(5, seen.size) // 4 questions + message de fin
    }

    @Test fun rateLimiterSlidingWindow() {
        var now = 0L
        val l = RateLimiter(2, 1000) { now }
        assertTrue(l.tryAcquire()); assertTrue(l.tryAcquire()); assertFalse(l.tryAcquire())
        now = 1000
        assertTrue(l.tryAcquire())
    }
}
