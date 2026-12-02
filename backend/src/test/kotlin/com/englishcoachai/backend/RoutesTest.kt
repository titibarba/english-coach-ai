package com.englishcoachai.backend

import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private class FakeLlm(var next: LlmResult) : LlmClient {
    val calls = mutableListOf<Triple<String, String, List<LlmTurn>>>()
    override suspend fun complete(stableSystem: String, sessionContext: String, turns: List<LlmTurn>, schema: Map<String, Any>, effort: Effort, maxTokens: Long): LlmResult {
        calls += Triple(stableSystem, sessionContext, turns); return next
    }
}

class RoutesTest {
    private val code = "correct-horse-battery-staple"
    private val usage = LlmUsage(100, 20)
    private val okReply = LlmResult.Success(
        """{"message":"How much is your down payment?","corrections":[
           {"original":"I am agree","corrected":"I agree","explanation_fr":"agree est un verbe","natural_alternative":"Sounds good.","practice_sentence":"I agree with you.","category":"grammar"},
           {"original":"a","corrected":"b","explanation_fr":"c","natural_alternative":"d","practice_sentence":"e","category":"syntax"},
           {"original":"a2","corrected":"b","explanation_fr":"c","natural_alternative":"d","practice_sentence":"e","category":"syntax"},
           {"original":"a3","corrected":"b","explanation_fr":"c","natural_alternative":"d","practice_sentence":"e","category":"syntax"}]}""", usage)

    private fun run(llm: FakeLlm, quotas: QuotaManager = QuotaManager(20, 100_000), block: suspend ApplicationTestBuilder.() -> Unit) = testApplication {
        application { coachModule(CoachService(llm, quotas), AccessControl(listOf(code)), quotas) }
        block()
    }

    private val replyBody = """{"mode":"MORTGAGE_CLIENT","level":"B1","scenario_brief":"You are Alex","recurring_mistakes":["I am agree → I agree"],
        "history":[{"role":"tutor","content":"Hello, I want to buy a house."}],"user_message":"I am agree, what is your budget?","allow_training":false}"""

    @Test fun rejectsMissingOrWrongCode() = run(FakeLlm(okReply)) {
        assertEquals(401, client.post("/v1/tutor/reply") { contentType(ContentType.Application.Json); setBody(replyBody) }.status.value)
        assertEquals(401, client.post("/v1/tutor/reply") { header("Authorization", "Bearer wrong-code-wrong-code"); contentType(ContentType.Application.Json); setBody(replyBody) }.status.value)
    }

    @Test fun replyBuildsContextAndCapsCorrections() {
        val llm = FakeLlm(okReply)
        run(llm) {
            val r = client.post("/v1/tutor/reply") { header("Authorization", "Bearer $code"); contentType(ContentType.Application.Json); setBody(replyBody) }
            assertEquals(200, r.status.value)
            val json = Json.parseToJsonElement(r.bodyAsText()).jsonObject
            assertEquals("How much is your down payment?", json["message"]!!.jsonPrimitive.content)
            assertEquals(3, json["corrections"]!!.jsonArray.size)
            assertEquals("explanation_fr", json["corrections"]!!.jsonArray[0].jsonObject.keys.elementAt(2))
            val (system, context, turns) = llm.calls.single()
            assertEquals(Prompts.TUTOR_SYSTEM, system)
            assertTrue(context.contains("You are Alex") && context.contains("B1") && context.contains("I am agree → I agree"))
            assertEquals("l'historique commence par un tour utilisateur", LlmTurn.Role.USER, turns.first().role)
            assertEquals(LlmTurn(LlmTurn.Role.USER, "I am agree, what is your budget?"), turns.last())
            assertTrue("rôles alternés", turns.zipWithNext().all { (a, b) -> a.role != b.role })
        }
    }

    @Test fun mapsRefusalBadOutputAndUpstreamErrors() {
        val llm = FakeLlm(LlmResult.Refused("cyber", usage))
        run(llm) {
            suspend fun status() = client.post("/v1/tutor/reply") { header("Authorization", "Bearer $code"); contentType(ContentType.Application.Json); setBody(replyBody) }.status.value
            assertEquals(422, status())
            llm.next = LlmResult.Success("not json", usage); assertEquals(502, status())
            llm.next = LlmResult.Failure(LlmResult.Failure.Kind.OVERLOADED, ""); assertEquals(503, status())
            llm.next = LlmResult.Failure(LlmResult.Failure.Kind.RATE_LIMITED, ""); assertEquals(429, status())
        }
    }

    @Test fun perCodeRateLimitAndDailyBudget() {
        run(FakeLlm(okReply), QuotaManager(requestsPerMinute = 2, dailyBudget = 250)) {
            suspend fun status() = client.post("/v1/tutor/reply") { header("Authorization", "Bearer $code"); contentType(ContentType.Application.Json); setBody(replyBody) }.status.value
            assertEquals(200, status()); assertEquals(200, status())
            assertEquals("limite par minute", 429, status())
        }
        run(FakeLlm(okReply), QuotaManager(requestsPerMinute = 50, dailyBudget = 200)) {
            suspend fun status() = client.post("/v1/tutor/reply") { header("Authorization", "Bearer $code"); contentType(ContentType.Application.Json); setBody(replyBody) }.status.value
            assertEquals(200, status()); assertEquals(200, status())
            assertEquals(402, status())
        }
    }

    @Test fun sessionEvaluationClampsScoresAndKeepsNulls() {
        val llm = FakeLlm(LlmResult.Success("""{"fluency":{"score":7,"comment_fr":"x"},"vocabulary":{"score":3,"comment_fr":"x"},
            "grammar":{"score":null,"comment_fr":"Pas assez d'éléments"},"comprehension":{"score":4,"comment_fr":"x"},
            "professionalism":{"score":0,"comment_fr":"x"},"clarity":{"score":3,"comment_fr":"x"},
            "strengths_fr":["a","b","c","d"],"improvements_fr":["a"]}""", usage))
        run(llm) {
            val r = client.post("/v1/tutor/evaluate") {
                header("Authorization", "Bearer $code"); contentType(ContentType.Application.Json)
                setBody("""{"mode":"MEETING","history":[{"role":"tutor","content":"Update?"},{"role":"user","content":"All files are on track."}]}""")
            }
            assertEquals(200, r.status.value)
            val j = Json.parseToJsonElement(r.bodyAsText()).jsonObject
            assertEquals("5", j["fluency"]!!.jsonObject["score"]!!.jsonPrimitive.content)
            assertEquals("1", j["professionalism"]!!.jsonObject["score"]!!.jsonPrimitive.content)
            assertEquals("null", j["grammar"]!!.jsonObject["score"].toString())
            assertEquals(3, j["strengths_fr"]!!.jsonArray.size)
            assertTrue(llm.calls.single().third.single().text.contains("LEARNER: All files are on track."))
        }
    }

    @Test fun writingEvaluationSkipsTooShortTextsAndValidatesLevel() {
        val llm = FakeLlm(LlmResult.Success("""{"level":"Z9","rationale_fr":"r","corrections":[]}""", usage))
        run(llm) {
            suspend fun post(text: String) = client.post("/v1/writing/evaluate") {
                header("Authorization", "Bearer $code"); contentType(ContentType.Application.Json)
                setBody("""{"prompt":"Write an email","text":"$text"}""")
            }.bodyAsText()
            assertTrue(post("Hello Sir.").contains("trop court"))
            assertTrue("aucun appel au modèle pour un texte trop court", llm.calls.isEmpty())
            val long = (1..30).joinToString(" ") { "word" }
            val j = Json.parseToJsonElement(post(long)).jsonObject
            assertEquals("niveau invalide rejeté", "null", j["level"].toString())
        }
    }

    @Test fun meEndpointChecksCodeWithoutCallingModel() {
        val llm = FakeLlm(okReply)
        run(llm) {
            assertEquals(401, client.get("/v1/me").status.value)
            val r = client.get("/v1/me") { header("Authorization", "Bearer $code") }
            assertEquals(200, r.status.value)
            assertTrue(r.bodyAsText().contains("\"daily_token_budget\":100000"))
            assertTrue(llm.calls.isEmpty())
        }
    }

    @Test fun accessCodesMustBeLongEnough() {
        assertTrue(runCatching { AccessControl(listOf("short")) }.isFailure)
    }
}
