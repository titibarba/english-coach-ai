package com.englishcoachai.backend

import com.anthropic.client.okhttp.AnthropicOkHttpClient
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class ClaudeLlmClientTest {
    private val server = MockWebServer()
    private lateinit var llm: ClaudeLlmClient

    @Before fun setUp() {
        server.start()
        val client = AnthropicOkHttpClient.builder().apiKey("test-key").baseUrl(server.url("/").toString()).maxRetries(0).build()
        llm = ClaudeLlmClient(client, ClaudeLlmClient.DEFAULT_MODEL)
    }

    @After fun tearDown() = server.shutdown()

    private fun message(text: String, stop: String = "end_turn", extra: String = "") = MockResponse()
        .setHeader("Content-Type", "application/json")
        .setBody("""{"id":"msg_1","type":"message","role":"assistant","model":"claude-opus-5-5",
            "content":[{"type":"thinking","thinking":"","signature":"sig"},{"type":"text","text":${Json.encodeToString(kotlinx.serialization.serializer<String>(), text)}}],
            "stop_reason":"$stop","stop_sequence":null $extra,
            "usage":{"input_tokens":40,"output_tokens":25,"cache_read_input_tokens":900,"cache_creation_input_tokens":0}}""")

    private fun call() = runBlocking {
        llm.complete("STABLE RULES", "Mode: MEETING", listOf(LlmTurn(LlmTurn.Role.USER, "Hi"), LlmTurn(LlmTurn.Role.ASSISTANT, "Hello?"), LlmTurn(LlmTurn.Role.USER, "I am agree")),
            Prompts.TUTOR_REPLY_SCHEMA, Effort.LOW, 4_000)
    }

    @Test fun requestShapeAndParsing() {
        server.enqueue(message("""{"message":"Great. What's next?","corrections":[]}"""))
        val r = call() as LlmResult.Success
        assertEquals("""{"message":"Great. What's next?","corrections":[]}""", r.json)
        assertEquals(900, r.usage.cacheReadTokens)

        val req = server.takeRequest()
        assertEquals("/v1/messages", req.path)
        // Le SDK choisit l'en-tête d'authentification (x-api-key ou Authorization: Bearer selon sa version).
        assertTrue("clé transmise", req.getHeader("x-api-key") == "test-key" || req.getHeader("Authorization") == "Bearer test-key")
        assertTrue(req.getHeader("anthropic-beta")!!.contains("server-side-fallback-2026-07-01"))
        val body = Json.parseToJsonElement(req.body.readUtf8()).jsonObject
        assertEquals("claude-opus-5-5", body["model"]!!.jsonPrimitive.content)
        assertEquals("default", body["fallbacks"]!!.jsonPrimitive.content)
        val system = body["system"]!!.jsonArray
        assertEquals("STABLE RULES", system[0].jsonObject["text"]!!.jsonPrimitive.content)
        assertTrue("consignes stables en cache", system[0].jsonObject.containsKey("cache_control"))
        assertFalse("contexte variable hors cache", system[1].jsonObject.containsKey("cache_control"))
        assertTrue("historique mis en cache", body.containsKey("cache_control"))
        val out = body["output_config"]!!.jsonObject
        assertEquals("low", out["effort"]!!.jsonPrimitive.content)
        assertEquals("json_schema", out["format"]!!.jsonObject["type"]!!.jsonPrimitive.content)
        assertTrue(out["format"]!!.jsonObject["schema"] is JsonObject)
        assertFalse("pas de paramètres d'échantillonnage", body.containsKey("temperature"))
        assertFalse("réflexion non désactivée (400 sur ce modèle)", body.containsKey("thinking"))
        assertEquals(listOf("user", "assistant", "user"), body["messages"]!!.jsonArray.map { it.jsonObject["role"]!!.jsonPrimitive.content })
    }

    @Test fun refusalIsReported() {
        server.enqueue(message("", stop = "refusal", extra = ""","stop_details":{"type":"refusal","category":"cyber","explanation":"x"}"""))
        assertTrue(call() is LlmResult.Refused)
    }

    @Test fun truncatedOutputIsRejected() {
        server.enqueue(message("""{"message":"Gre""", stop = "max_tokens"))
        assertEquals(LlmResult.Failure.Kind.BAD_OUTPUT, (call() as LlmResult.Failure).kind)
    }

    @Test fun upstreamErrorsAreMapped() {
        server.enqueue(MockResponse().setResponseCode(429).setHeader("Content-Type", "application/json")
            .setBody("""{"type":"error","error":{"type":"rate_limit_error","message":"slow down"}}"""))
        assertEquals(LlmResult.Failure.Kind.RATE_LIMITED, (call() as LlmResult.Failure).kind)
        server.enqueue(MockResponse().setResponseCode(529).setHeader("Content-Type", "application/json")
            .setBody("""{"type":"error","error":{"type":"overloaded_error","message":"busy"}}"""))
        assertEquals(LlmResult.Failure.Kind.OVERLOADED, (call() as LlmResult.Failure).kind)
        server.enqueue(MockResponse().setResponseCode(500).setHeader("Content-Type", "application/json")
            .setBody("""{"type":"error","error":{"type":"api_error","message":"oops"}}"""))
        assertEquals(LlmResult.Failure.Kind.UPSTREAM, (call() as LlmResult.Failure).kind)
    }

    @Test fun schemasRespectStructuredOutputRules() {
        // additionalProperties:false obligatoire sur chaque objet ; pas de contraintes numériques ni de longueur.
        fun check(node: Any?) {
            when (node) {
                is Map<*, *> -> {
                    if (node["type"] == "object") assertEquals(false, node["additionalProperties"])
                    listOf("minimum", "maximum", "minLength", "maxLength", "multipleOf").forEach { assertFalse(it, node.containsKey(it)) }
                    assertFalse("type multiple non utilisé", node["type"] is List<*>)
                    node.values.forEach(::check)
                }
                is List<*> -> node.forEach(::check)
            }
        }
        listOf(Prompts.TUTOR_REPLY_SCHEMA, Prompts.SESSION_EVALUATION_SCHEMA, Prompts.WRITING_EVALUATION_SCHEMA).forEach(::check)
    }
}
