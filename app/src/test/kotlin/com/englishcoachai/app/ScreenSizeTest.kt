package com.englishcoachai.app

import android.graphics.Bitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Vérifie l'affichage sur plusieurs tailles d'écran (petit téléphone, téléphone, tablette en paysage)
 * et enregistre des captures dans app/build/screenshots pour revue visuelle.
 */
@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = HiltTestApplication::class)
class ScreenSizeTest : AppTestBase() {

    private fun tour(prefix: String) {
        compose.onAllNodesWithText("Tableau de bord")[0].assertIsDisplayed()
        shot("${prefix}_01_dashboard")
        compose.onNodeWithTag("nav_PROGRAM").performClick(); shot("${prefix}_02_programme")
        compose.onNodeWithTag("nav_TUTOR").performClick(); shot("${prefix}_03_professeur")
        compose.onNodeWithTag("nav_PRACTICE").performClick(); shot("${prefix}_04_pratique")
        compose.onNodeWithText("Finance et hypothèques").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithText("Amortization period").fetchSemanticsNodes().isNotEmpty() }
        shot("${prefix}_05_finance")
        compose.onNodeWithTag("nav_PROGRESS").performClick(); shot("${prefix}_06_progression")
    }

    @Test @Config(qualifiers = "w360dp-h800dp-xxhdpi") fun phone() = tour("phone")
    @Test @Config(qualifiers = "w320dp-h568dp-hdpi") fun smallPhone() = tour("small")
    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi") fun tabletLandscape() = tour("tablet")
    /** Accessibilité : grands caractères (150 %) sur un téléphone. */
    @Test @Config(qualifiers = "w360dp-h800dp-xxhdpi", fontScale = 1.5f) fun largeFont() {
        shot("a11y_01_dashboard")
        compose.onNodeWithTag("nav_PRACTICE").performClick(); shot("a11y_02_pratique")
        compose.onNode(androidx.compose.ui.test.hasScrollAction()).performScrollToNode(androidx.compose.ui.test.hasText("Cours du jour"))
        compose.onNodeWithText("Cours du jour").performClick()
        compose.waitUntil(10_000) { compose.onAllNodesWithTag("lesson_start").fetchSemanticsNodes().isNotEmpty() }
        shot("a11y_03_cours")
    }

    @Test @Config(qualifiers = "w360dp-h800dp-night-xxhdpi") fun phoneDarkMode() {
        shot("dark_01_dashboard")
        compose.onNodeWithTag("nav_TUTOR").performClick()
        compose.onNodeWithText("Simulation client hypothécaire").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithText("first home", substring = true).fetchSemanticsNodes().isNotEmpty() }
        shot("dark_02_chat")
    }
}
