package com.englishcoachai.app

import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Captures de l'accueil et du test sur téléphone, pour revue visuelle (app/build/screenshots). */
@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = HiltTestApplication::class, qualifiers = "w360dp-h800dp-xxhdpi")
class PlacementScreenshotTest : AppTestBase() {
    override val onboardingCompleted = false
    private fun has(tag: String) = compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
    private fun hasText(t: String) = compose.onAllNodesWithText(t, substring = true).fetchSemanticsNodes().isNotEmpty()

    @Test fun capture() {
        shot("p2_01_bienvenue")
        compose.onNodeWithTag("onboarding_next").performClick()
        compose.onNodeWithTag("onboarding_name").performTextInput("Alex")
        shot("p2_02_profil")
        compose.onNodeWithTag("onboarding_next").performClick(); shot("p2_03_objectifs")
        compose.onNodeWithTag("onboarding_next").performClick(); shot("p2_04_donnees")
        compose.onNodeWithTag("onboarding_next").performClick(); shot("p2_05_intro_test")
        compose.onNodeWithText("Passer le test").performClick()
        compose.waitUntil(5_000) { has("assessment_start") }
        compose.onNodeWithTag("assessment_start").performClick()
        shot("p2_06_vocabulaire")
        val shots = mutableSetOf<String>()
        var guard = 0
        // Répond toujours la première option : le parcours traverse chaque type d'écran.
        while (!hasText("Votre profil par compétence") && guard++ < 200) {
            compose.waitForIdle()
            when {
                hasText("Préparation de la voix") -> compose.mainClock.advanceTimeBy(5_000)
                has("skip_section") -> { if (shots.add("listen")) shot("p2_09_ecoute"); compose.onNodeWithTag("skip_section").performScrollTo().performClick() }
                hasText("2 écoutes maximum") && !has("option_0") -> { if (shots.add("listen")) shot("p2_09_ecoute"); compose.onNodeWithText("Écouter", substring = true).performScrollTo().performClick() }
                has("option_0") -> {
                    if (hasText("Marc") && shots.add("read")) shot("p2_08_lecture")
                    if (hasText("___") && shots.add("gram")) shot("p2_07_grammaire")
                    compose.onNodeWithTag("option_0").performScrollTo().performClick()
                }
                has("writing_input") -> {
                    compose.onNodeWithTag("writing_input").performTextInput("Dear Ms. Smith, I confirm our meeting next Tuesday at 10 a.m. Please bring two recent pay stubs and a photo ID. Best regards, Alex")
                    shot("p2_10_redaction")
                    compose.onNodeWithTag("writing_continue").performScrollTo().performClick()
                }
                has("self_continue") -> {
                    val first = compose.onAllNodesWithTag("self_continue")
                    if (shots.add("self")) {
                        compose.onAllNodesWithText("Je peux", substring = true)[0].performClick()
                        shot("p2_11_auto_evaluation")
                    }
                    first[0].performScrollTo().performClick()
                }
            }
        }
        shot("p2_12_resultats")
    }
}
