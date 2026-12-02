package com.englishcoachai.app

import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.performTextInput
import com.englishcoachai.core.ai.AccessCodeStore
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import javax.inject.Inject

/** Parcours avec le professeur IA connecté (serveur simulé) : réponse, bilan de correction, évaluation de séance. */
@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = HiltTestApplication::class, qualifiers = "w360dp-h800dp-xxhdpi")
class AiTutorScreenshotTest : AppTestBase() {
    @Inject lateinit var codes: AccessCodeStore
    private val server = MockWebServer()

    override fun beforeLaunch() {
        server.dispatcher = object : Dispatcher() {
            var replies = 0
            override fun dispatch(request: RecordedRequest): MockResponse {
                val body = when {
                    request.getHeader("Authorization") != "Bearer test-access-code-123456" -> return MockResponse().setResponseCode(401)
                    request.path!!.endsWith("/v1/tutor/reply") -> when (replies++) {
                        0 -> """{"message":"Nice to meet you! So, how much have you saved for the down payment so far?","corrections":[
                            {"original":"I am agree to help you","corrected":"I agree to help you","explanation_fr":"« agree » est un verbe : on ne l'emploie pas avec « am » (calque de « je suis d'accord »).","natural_alternative":"I'd be happy to help you.","practice_sentence":"I agree with your plan.","category":"grammar"}]}"""
                        else -> """{"message":"Got it, about forty thousand. And is this your first home?","corrections":[
                            {"original":"Since how long you work there?","corrected":"How long have you been working there?","explanation_fr":"Pour une durée qui continue jusqu'à maintenant : present perfect continuous, avec l'inversion de la question.","natural_alternative":"How long have you been with your employer?","practice_sentence":"How long have you been living in Laval?","category":"verb_tense"},
                            {"original":"depend of","corrected":"depend on","explanation_fr":"En anglais : depend ON.","natural_alternative":"It depends on your income.","practice_sentence":"It depends on the rate.","category":"preposition"}]}"""
                    }
                    request.path!!.endsWith("/v1/tutor/evaluate") -> """{"fluency":{"score":3,"comment_fr":"Réponses claires mais courtes ; développez davantage."},
                        "vocabulary":{"score":4,"comment_fr":"Bon emploi de « down payment » et « pre-approval »."},"grammar":{"score":3,"comment_fr":"Erreurs de temps (present perfect) et de prépositions."},
                        "comprehension":{"score":4,"comment_fr":"Vous avez bien suivi les questions du client."},"professionalism":{"score":4,"comment_fr":"Ton courtois et rassurant."},
                        "clarity":{"score":null,"comment_fr":"Pas encore d'explication détaillée à évaluer."},
                        "strengths_fr":["Accueil chaleureux du client","Questions de découverte pertinentes"],"improvements_fr":["Present perfect pour les durées","« depend on »"]}"""
                    else -> return MockResponse().setResponseCode(404)
                }
                return MockResponse().setHeader("Content-Type", "application/json").setBody(body)
            }
        }
        server.start()
        runBlocking {
            prefs.setBackendUrl(server.url("/").toString())
            prefs.setCloudAiConsent(true)
        }
        codes.set("test-access-code-123456")
    }

    @After fun stopServer() = server.shutdown()

    private fun hasText(t: String) = compose.onAllNodesWithText(t, substring = true).fetchSemanticsNodes().isNotEmpty()

    @Test fun capture() {
        compose.onNodeWithTag("nav_TUTOR").performClick()
        compose.onNodeWithText("Simulation client hypothécaire").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTag("chat_input").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("chat_input").performTextInput("Hi Alex, I am agree to help you. Since how long you work there?")
        compose.onNodeWithContentDescription("Envoyer").performClick()
        compose.waitUntil(5_000) { hasText("down payment so far") }
        compose.onNodeWithTag("chat_input").performTextInput("About 40 000 dollars. The amount you can borrow depend of your income.")
        compose.onNodeWithContentDescription("Envoyer").performClick()
        compose.waitUntil(5_000) { hasText("is this your first home") }
        shot("p5_01_conversation_ia")
        compose.waitUntil(5_000) { hasText("Bilan des corrections") }
        compose.onNodeWithTag("chat_list").performScrollToNode(hasTestTag("correction_report"))
        shot("p5_02_bilan_corrections")
        compose.onNodeWithTag("evaluate_session").performClick()
        // Pas de défilement manuel : l'écran doit amener lui-même l'évaluation à la vue.
        compose.waitUntil(5_000) { compose.onAllNodesWithTag("evaluation_card").fetchSemanticsNodes().isNotEmpty() }
        shot("p5_03_evaluation")
        assertEquals(3, server.requestCount)
    }
}
