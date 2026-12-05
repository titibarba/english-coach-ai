package com.englishcoachai.app

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onAllNodesWithTag
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalTestApi::class)
@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
// Écran haut : les éléments des listes paresseuses testés sont composés sans défilement.
@Config(application = HiltTestApplication::class, qualifiers = "w411dp-h1600dp-xxhdpi")
class NavigationTest : AppTestBase() {

    private fun tab(name: String) = compose.onNodeWithTag("nav_$name").performClick()
    private fun title(text: String) = compose.onAllNodesWithText(text)[0].assertIsDisplayed()

    @Test fun topLevelDestinations() {
        title("Tableau de bord")
        tab("PROGRAM"); title("Mon programme")
        tab("TUTOR"); title("Professeur IA")
        tab("PRACTICE"); title("Pratique")
        tab("PROGRESS"); title("Progression")
        tab("HOME"); title("Tableau de bord")
    }

    @Test fun everyPracticeScreenOpens() {
        val screens = listOf(
            "Vocabulaire" to "Réviser maintenant",
            "Grammaire" to "Present simple",
            "Prononciation" to "« th » sourd",
            "Compréhension orale" to "Écoute active avec le professeur",
            "Finance et hypothèques" to "Réviser la liste Finance and Mortgage",
            "Simulations professionnelles" to "Scénario 1 · Première rencontre client",
            "Cours du jour" to "Déroulement",
        )
        screens.forEach { (entry, marker) ->
            tab("PRACTICE")
            compose.onNodeWithText(entry).performClick()
            compose.waitUntil("« $marker » sur $entry", 5_000) { compose.onAllNodesWithText(marker, substring = true).fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithContentDescription("Retour").performClick()
        }
    }

    @Test fun dashboardOpensSettingsAndHistory() {
        compose.onNodeWithContentDescription("Profil et paramètres").performClick()
        title("Profil et paramètres")
        compose.onNodeWithContentDescription("Retour").performClick()
        tab("PROGRESS")
        compose.onNodeWithContentDescription("Historique").performClick()
        title("Conversations")
    }

    @Test fun offlineTutorConversationIsPersistedInHistory() {
        tab("TUTOR")
        compose.onNodeWithText("Simulation client hypothécaire").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithText("I'm looking to buy my first home", substring = true).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("chat_input").performTextInput("Sure! What is your annual income?")
        compose.onNodeWithContentDescription("Envoyer").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithText("forty thousand dollars", substring = true).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Mode hors ligne", substring = true).assertIsDisplayed()

        compose.onNodeWithContentDescription("Retour").performClick()
        tab("PROGRESS")
        compose.onNodeWithContentDescription("Historique").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithText("3 messages", substring = true).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test fun evaluationIsNeverFakedWithoutServer() {
        tab("TUTOR")
        compose.onNodeWithText("Simulation de réunion").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTag("chat_input").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("chat_input").performTextInput("All my files are on track.")
        compose.onNodeWithContentDescription("Envoyer").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithText("All my files are on track.").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("evaluate_session").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTag("evaluation_error").fetchSemanticsNodes().isNotEmpty() }
        assertTrue(compose.onAllNodesWithTag("evaluation_card").fetchSemanticsNodes().isEmpty())
    }

    @Test fun vocabularyReviewUpdatesDashboard() {
        compose.onNodeWithText("Révision du vocabulaire").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithText("Afficher la réponse").fetchSemanticsNodes().isNotEmpty() }
        repeat(3) {
            compose.onNodeWithText("Afficher la réponse").performClick()
            compose.onNodeWithText("Bien").performClick()
        }
        compose.onNodeWithContentDescription("Retour").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithText("3 · 0").fetchSemanticsNodes().isNotEmpty() }
    }

    @Test fun vocabularySearchFilters() {
        tab("PRACTICE")
        compose.onNodeWithText("Vocabulaire").performClick()
        compose.onNodeWithTag("vocab_search").performTextInput("mise de fonds")
        // Attendre le résultat filtré lui-même : présent ET débarrassé des autres mots
        // (une liste encore vide au chargement ne doit pas valider le test).
        compose.waitUntil(10_000) {
            compose.onAllNodesWithText("Down payment").fetchSemanticsNodes().isNotEmpty() &&
                compose.onAllNodesWithText("Credit score").fetchSemanticsNodes().isEmpty()
        }
    }
}
