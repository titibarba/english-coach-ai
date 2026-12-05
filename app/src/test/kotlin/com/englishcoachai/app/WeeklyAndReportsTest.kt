package com.englishcoachai.app

import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import com.englishcoachai.core.data.ReportRepository
import com.englishcoachai.core.data.VocabularyRepository
import com.englishcoachai.core.pedagogy.RecallQuality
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
class WeeklyAndReportsTest : AppTestBase() {
    @Inject lateinit var vocabulary: VocabularyRepository
    @Inject lateinit var reports: ReportRepository

    override fun beforeLaunch() {
        runBlocking { vocabulary.review(vocabulary.reviewQueue(1).single().id, RecallQuality.GOOD) }
    }

    private fun has(tag: String) = compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
    private fun hasText(t: String) = compose.onAllNodesWithText(t, substring = true).fetchSemanticsNodes().isNotEmpty()

    private fun enabled(tag: String) = compose.onAllNodesWithTag(tag).fetchSemanticsNodes().firstOrNull()
        ?.config?.contains(androidx.compose.ui.semantics.SemanticsProperties.Disabled) == false

    @Test fun weeklyQuizFromDashboardThenWeeklyReport() {
        compose.waitUntil(10_000) { hasText("Évaluation de la semaine") }
        compose.onNodeWithText("Évaluation de la semaine").performScrollTo().performClick()
        var guard = 0
        var shotTaken = false
        while (!has("weekly_done") && guard++ < 60) {
            compose.waitForIdle()
            when {
                has("quiz_next") -> compose.onNodeWithTag("quiz_next").performScrollTo().performClick()
                has("exercise_next") -> compose.onNodeWithTag("exercise_next").performScrollTo().performClick()
                has("quiz_v_0") && enabled("quiz_v_0") -> { if (!shotTaken) { shot("p9_01_evaluation"); shotTaken = true }; compose.onNodeWithTag("quiz_v_0").performScrollTo().performClick() }
                has("choice_0") && enabled("choice_0") -> compose.onNodeWithTag("choice_0").performScrollTo().performClick()
                has("exercise_input") -> { compose.onNodeWithTag("exercise_input").performTextReplacement("I don't know"); compose.onNodeWithTag("exercise_check").performScrollTo().performClick() }
                has("reorder_chip") -> compose.onAllNodesWithTag("reorder_chip").onFirst().performScrollTo().performClick()
                has("exercise_check") && enabled("exercise_check") -> compose.onNodeWithTag("exercise_check").performScrollTo().performClick()
            }
        }
        compose.waitUntil(10_000) { has("weekly_done") }
        compose.waitUntil(10_000) { runBlocking { reports.weeklyResults.first().isNotEmpty() } }
        assertEquals(1, runBlocking { reports.weeklyResults.first().size })
        compose.onNodeWithText("Voir le bilan de la semaine").performScrollTo().performClick()
        compose.waitUntil(10_000) { hasText("Évaluation hebdomadaire") && hasText("Mots révisés") }
        shot("p9_02_bilan_semaine")
        compose.onNodeWithTag("nav_PROGRESS").performClick()
        compose.onNodeWithTag("open_monthly_report").performScrollTo().performClick()
        compose.waitUntil(10_000) { hasText("Rapport mensuel ·") && hasText("Temps d'apprentissage") }
        shot("p9_03_rapport_mensuel")
    }
}
