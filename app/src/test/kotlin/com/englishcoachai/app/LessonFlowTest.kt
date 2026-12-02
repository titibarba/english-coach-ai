package com.englishcoachai.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import com.englishcoachai.core.data.LessonRepository
import com.englishcoachai.core.model.LessonStatus
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import javax.inject.Inject

@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@Config(application = HiltTestApplication::class, qualifiers = "w411dp-h1600dp-xxhdpi")
class LessonFlowTest : AppTestBase() {
    @Inject lateinit var lessons: LessonRepository

    private fun has(tag: String) = compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
    private fun hasText(t: String) = compose.onAllNodesWithText(t, substring = true).fetchSemanticsNodes().isNotEmpty()

    /** Fait l'étape courante : cartes, exercices ou conversation, puis « Étape suivante ». */
    private fun doCurrentStep() {
        compose.waitForIdle()
        var guard = 0
        while (guard++ < 40) {
            compose.waitForIdle()
            when {
                has("card_reveal") -> compose.onNodeWithTag("card_reveal").performScrollTo().performClick()
                has("grade_GOOD") -> compose.onNodeWithTag("grade_GOOD").performScrollTo().performClick()
                has("exercise_next") -> compose.onNodeWithTag("exercise_next").performScrollTo().performClick()
                has("choice_0") -> compose.onNodeWithTag("choice_0").performScrollTo().performClick()
                has("exercise_input") && has("exercise_check") -> {
                    compose.onNodeWithTag("exercise_input").performTextClearance()
                    compose.onNodeWithTag("exercise_input").performTextInput("I don't know")
                    compose.onNodeWithTag("exercise_check").performScrollTo().performClick()
                }
                // Remise en ordre : on passe (l'étape peut se terminer sans finir tous les exercices).
                else -> break
            }
        }
        compose.onNodeWithTag("next_step").performScrollTo().performClick()
    }

    @Test fun completeLessonThenProgramAndDashboardReflectIt() {
        compose.onNodeWithText("Cours du jour", substring = true).performClick()
        compose.waitUntil(5_000) { has("lesson_start") }
        compose.onNodeWithTag("lesson_start").performScrollTo().performClick()
        compose.waitUntil(5_000) { has("step_title") }

        val first = runBlocking { lessons.nextLesson.first()!! }
        assertEquals(LessonStatus.IN_PROGRESS, first.status)

        // Étape 1 : vocabulaire (3 cartes au moins), puis interruption du cours
        compose.onNodeWithText("Vocabulaire", substring = true).assertIsDisplayed()
        doCurrentStep()
        compose.waitUntil(5_000) { hasText("Étape 2 / 5") }
        // Interruption : retour à l'aperçu, puis au tableau de bord
        compose.onNodeWithContentDescription("Retour").performClick()
        compose.waitUntil(5_000) { hasText("Reprendre le cours") && has("lesson_start") }
        compose.onNodeWithContentDescription("Retour").performClick()

        // Reprise depuis le tableau de bord : on revient à l'étape 2
        compose.waitUntil(5_000) { hasText("Reprendre le cours") && !has("lesson_start") }
        compose.onNodeWithText("Reprendre le cours", substring = true).performClick()
        compose.waitUntil(5_000) { has("lesson_start") }
        compose.onNodeWithTag("lesson_start").performScrollTo().performClick()
        compose.waitUntil(5_000) { hasText("Étape 2 / 5") }

        // Étape 2 : conversation (aller-retour dans le professeur)
        compose.onNodeWithTag("open_chat").performScrollTo().performClick()
        compose.waitUntil(5_000) { has("chat_input") }
        compose.onNodeWithTag("chat_input").performTextInput("I work in mortgage financing.")
        compose.onNodeWithContentDescription("Envoyer").performClick()
        compose.waitUntil(5_000) { hasText("I work in mortgage financing.") }
        compose.onNodeWithContentDescription("Retour").performClick()
        compose.waitUntil(5_000) { hasText("Rouvrir la conversation") }
        doCurrentStep()

        // Étapes 3 à 5 : grammaire, professionnel, bilan
        compose.waitUntil(5_000) { hasText("Étape 3 / 5") }
        doCurrentStep()
        compose.waitUntil(5_000) { hasText("Étape 4 / 5") }
        doCurrentStep()
        compose.waitUntil(5_000) { hasText("Bilan du cours") }
        compose.onNodeWithText("Terminer le cours").performScrollTo().performClick()
        compose.waitUntil(5_000) { has("lesson_done") }

        runBlocking {
            val done = lessons.detail(first.id)!!.summary
            assertEquals(LessonStatus.COMPLETED, done.status)
            assertTrue("temps enregistré", done.elapsedSeconds >= 0)
            assertTrue("la leçon suivante est proposée", lessons.nextLesson.first()!!.id != first.id)
        }
        compose.onNodeWithText("Retour").performScrollTo().performClick()
        compose.onNodeWithTag("nav_PROGRAM").performClick()
        compose.waitUntil(5_000) { hasText("1 / 60 leçons terminées") }
    }
}
