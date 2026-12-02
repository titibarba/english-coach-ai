package com.englishcoachai.app

import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Captures du cours guidé et du programme (app/build/screenshots). */
@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = HiltTestApplication::class, qualifiers = "w360dp-h800dp-xxhdpi")
class LessonScreenshotTest : AppTestBase() {
    private fun has(tag: String) = compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
    private fun hasText(t: String) = compose.onAllNodesWithText(t, substring = true).fetchSemanticsNodes().isNotEmpty()

    @Test fun capture() {
        shot("p3_01_dashboard")
        compose.onNodeWithText("Cours du jour", substring = true).performClick()
        compose.waitUntil(5_000) { has("lesson_start") }
        shot("p3_02_apercu")
        compose.onNodeWithTag("lesson_start").performScrollTo().performClick()
        compose.waitUntil(5_000) { has("card_reveal") }
        compose.onNodeWithTag("card_reveal").performClick()
        shot("p3_03_vocabulaire")
        compose.onNodeWithTag("next_step").performScrollTo().performClick()
        compose.waitUntil(5_000) { has("open_chat") }
        shot("p3_04_conversation")
        compose.onNodeWithTag("next_step").performScrollTo().performClick()
        compose.waitUntil(5_000) { has("exercise_prompt") }
        shot("p3_05_grammaire")
        if (has("choice_1")) compose.onNodeWithTag("choice_1").performScrollTo().performClick()
        else if (has("exercise_check")) compose.onNodeWithTag("exercise_check").performScrollTo().performClick()
        compose.waitForIdle()
        shot("p3_06_correction")
        compose.onNodeWithTag("next_step").performScrollTo().performClick()
        compose.waitUntil(5_000) { hasText("Étape 4") }
        compose.onNodeWithTag("next_step").performScrollTo().performClick()
        compose.waitUntil(5_000) { hasText("Bilan du cours") }
        shot("p3_07_bilan")
        compose.onNodeWithText("Terminer le cours").performScrollTo().performClick()
        compose.waitUntil(5_000) { has("lesson_done") }
        compose.onNodeWithTag("nav_PROGRAM").performClick()
        compose.waitUntil(5_000) { hasText("/ 60 leçons terminées") }
        shot("p3_08_programme")
    }
}
