package com.englishcoachai.app

import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = HiltTestApplication::class, qualifiers = "w360dp-h800dp-xxhdpi")
class VocabularyListsTest : AppTestBase() {
    private fun hasText(t: String) = compose.onAllNodesWithText(t, substring = true).fetchSemanticsNodes().isNotEmpty()
    private fun has(tag: String) = compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()

    @Test fun createListAddOwnWordAndReviewIt() {
        compose.onNodeWithTag("nav_PRACTICE").performClick()
        compose.onNodeWithText("Vocabulaire").performClick()
        compose.onNodeWithTag("tab_lists").performClick()
        compose.waitUntil(10_000) { hasText("Finance and Mortgage Vocabulary") }
        compose.onNodeWithTag("new_list").performClick()
        compose.onNodeWithTag("list_name").performTextReplacement("Réunion du lundi")
        compose.onNodeWithTag("save_list").performClick()
        compose.waitUntil(10_000) { hasText("Réunion du lundi") }
        compose.onNodeWithTag("new_word").performClick()
        compose.onNodeWithTag("word_term").performTextReplacement("Pipeline review")
        compose.onNodeWithTag("word_translation").performTextReplacement("Revue des dossiers en cours")
        compose.onNodeWithTag("save_word").performClick()
        compose.waitUntil(10_000) { hasText("Pipeline review") }
        shot("p4_01_mes_listes")
        compose.onNodeWithTag("review_list_Réunion du lundi").performClick()
        compose.waitUntil(10_000) { hasText("Afficher la réponse") }
        compose.onNodeWithText("Pipeline review").assertExists()
        compose.onNodeWithText("Afficher la réponse").performClick()
        compose.waitUntil(10_000) { hasText("Revue des dossiers en cours") }
    }
}
