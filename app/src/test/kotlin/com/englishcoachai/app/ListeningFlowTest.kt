package com.englishcoachai.app

import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.englishcoachai.core.data.ListeningRepository
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import javax.inject.Inject

@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = HiltTestApplication::class, qualifiers = "w360dp-h800dp-xxhdpi")
class ListeningFlowTest : AppTestBase() {
    @Inject lateinit var listening: ListeningRepository
    private fun has(tag: String) = compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()

    @Test fun recommendedExerciseIsAnsweredCorrectedAndRecorded() {
        compose.onNodeWithTag("nav_PRACTICE").performClick()
        compose.onNodeWithText("Compréhension orale").performClick()
        compose.waitUntil(10_000) { has("listening_recommended") }
        shot("p7_01_ecoute")
        compose.onNodeWithTag("listening_recommended").performClick()
        compose.waitUntil(10_000) { has("q0_o0") }
        val ex = runBlocking { listening.exercise("LS01")!! }
        // Bonnes réponses aux deux premières questions, mauvaise à la troisième
        ex.questions.forEachIndexed { i, q ->
            val choice = if (i < 2) q.answerIndex else (q.answerIndex + 1) % 4
            compose.onNodeWithTag("q${i}_o$choice").performScrollTo().performClick()
        }
        compose.onNodeWithTag("listening_submit").performScrollTo().performClick()
        compose.waitUntil(10_000) { has("listening_score") }
        compose.onNodeWithTag("listening_score").performScrollTo()
        shot("p7_02_correction")
        compose.waitUntil(10_000) { compose.onAllNodesWithText("Résultat : 2 / 3").fetchSemanticsNodes().isNotEmpty() }
        compose.waitUntil(10_000) { runBlocking { listening.results.first().isNotEmpty() } }
        val r = runBlocking { listening.results.first().single() }
        assertEquals("LS01", r.code)
        assertEquals(2 / 3f, r.score, 0.001f)
    }
}
