package com.englishcoachai.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.englishcoachai.core.data.AssessmentRepository
import com.englishcoachai.core.model.AssessmentMethod
import com.englishcoachai.core.model.Skill
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import javax.inject.Inject

private fun ComposeTestRule.has(tag: String) = onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
private fun ComposeTestRule.hasText(t: String) = onAllNodesWithText(t, substring = true).fetchSemanticsNodes().isNotEmpty()

@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@Config(application = HiltTestApplication::class, qualifiers = "w411dp-h1600dp-xxhdpi")
class OnboardingAndPlacementTest : AppTestBase() {
    override val onboardingCompleted = false
    @Inject lateinit var assessments: AssessmentRepository

    @Test fun firstLaunchOnboardingThenFullPlacementTest() {
        // Accueil : la navigation globale est masquée
        compose.onNodeWithText("Bienvenue dans English Coach AI").assertIsDisplayed()
        assertTrue(!compose.has("nav_HOME"))
        compose.onNodeWithTag("onboarding_next").performClick()
        compose.onNodeWithTag("onboarding_name").performTextInput("Alex")
        repeat(3) { compose.onNodeWithTag("onboarding_next").performClick() }
        compose.onNodeWithText("Passer le test").performClick()

        // Test : on répond toujours la première option, coche le premier énoncé, écrit un courriel
        compose.waitUntil(5_000) { compose.has("assessment_start") }
        compose.onNodeWithTag("assessment_start").performClick()
        var guard = 0
        while (!compose.hasText("Votre profil par compétence") && guard++ < 150) {
            compose.waitForIdle()
            when {
                compose.hasText("Préparation de la voix") -> compose.mainClock.advanceTimeBy(5_000)
                compose.has("skip_section") -> compose.onNodeWithTag("skip_section").performScrollTo().performClick()
                compose.hasText("Écouter") && !compose.has("option_0") -> compose.onNodeWithText("Écouter", substring = true).performScrollTo().performClick()
                compose.has("option_0") -> compose.onNodeWithTag("option_0").performScrollTo().performClick()
                compose.has("writing_input") -> {
                    compose.onNodeWithTag("writing_input").performTextInput("Dear Ms. Smith, I confirm our meeting next Tuesday at 10 a.m. Please bring two pay stubs and your ID.")
                    compose.onNodeWithTag("writing_continue").performScrollTo().performClick()
                }
                compose.has("self_continue") -> {
                    compose.onNodeWithTag("self_continue").performScrollTo().performClick()
                }
            }
        }
        compose.waitUntil(5_000) { compose.hasText("Votre profil par compétence") }
        assertTrue("aucun niveau global affiché", compose.hasText("Aucun niveau global n'est attribué"))

        // Données enregistrées : niveaux avec méthode, plan, accueil terminé
        runBlocking {
            val levels = users.skillLevels.first().associateBy { it.skill }
            assertEquals(AssessmentMethod.TEST, levels[Skill.GRAMMAR]!!.method)
            assertNotNull(levels[Skill.GRAMMAR]!!.level)
            assertEquals(AssessmentMethod.SELF_ASSESSMENT, levels[Skill.SPEAKING]!!.method)
            assertNotNull(assessments.priorities.first())
            assertTrue(prefs.preferences.first().onboardingCompleted)
            assertEquals("Alex", users.profile.first()!!.displayName)
            assertNull("C2 jamais attribué", levels.values.firstOrNull { it.level?.name == "C2" })
        }

        // Programme personnalisé, navigation de nouveau visible
        compose.onNodeWithText("Voir mon programme").performScrollTo().performClick()
        compose.waitUntil(5_000) { compose.hasText("Priorités :") }
        compose.onAllNodesWithText("Mon programme").onFirst().assertIsDisplayed()
        assertTrue(compose.has("nav_HOME"))
    }

    @Test fun skippingTheTestLeadsToDashboardWithTestInvitation() {
        compose.onNodeWithTag("onboarding_next").performClick()
        compose.onNodeWithTag("onboarding_name").performTextInput("Sam")
        repeat(3) { compose.onNodeWithTag("onboarding_next").performClick() }
        compose.onNodeWithText("Plus tard").performClick()
        compose.waitUntil(5_000) { compose.hasText("Bonjour, Sam") }
        compose.onNodeWithText("Test de positionnement").assertIsDisplayed()
    }

    @Test fun nameIsRequired() {
        compose.onNodeWithTag("onboarding_next").performClick()
        compose.onNodeWithTag("onboarding_next").performClick()
        compose.onNodeWithText("Votre profil").assertIsDisplayed()
    }
}
