package com.englishcoachai.app

import android.Manifest
import android.app.Application
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.englishcoachai.core.data.PronunciationRepository
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import javax.inject.Inject

@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = HiltTestApplication::class, qualifiers = "w360dp-h800dp-xxhdpi")
class VoiceFlowTest : AppTestBase() {
    @Inject lateinit var pronunciation: PronunciationRepository
    private val engine = FakeSpeechEngine.instance

    override fun beforeLaunch() {
        shadowOf(ApplicationProvider.getApplicationContext<Application>()).grantPermissions(Manifest.permission.RECORD_AUDIO)
        engine.nextHypotheses = listOf("I sink the third payment is due this month")
        engine.failFileRecognition = false
    }

    @Test fun fileRecognitionFailureOffersLiveMode() {
        runBlocking { prefs.setVoiceRecordingConsent(true) }
        engine.failFileRecognition = true
        engine.nextHypotheses = listOf("thank you for thinking of me")
        compose.onNodeWithTag("nav_PRACTICE").performClick()
        compose.onNodeWithText("Prononciation").performClick()
        compose.waitUntil(10_000) { hasText("« th » sourd") }
        compose.onNodeWithText("« th » sourd", substring = true).performClick()
        compose.waitUntil(10_000) { enabled("record_button") }
        compose.onNodeWithTag("record_button").performClick()
        compose.waitUntil(10_000) { has("retry_live") }
        assertTrue("l'enregistrement reste réécoutable", has("replay"))
        compose.onNodeWithTag("retry_live").performScrollTo().performClick()
        compose.waitUntil(10_000) { has("drill_result") }
        assertTrue(engine.dictations >= 1)
    }

    private fun has(tag: String) = compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
    private fun enabled(tag: String) = compose.onAllNodesWithTag(tag).fetchSemanticsNodes().firstOrNull()
        ?.config?.contains(androidx.compose.ui.semantics.SemanticsProperties.Disabled) == false
    private fun hasText(t: String) = compose.onAllNodesWithText(t, substring = true).fetchSemanticsNodes().isNotEmpty()

    @Test fun pronunciationDrillRecordsAnalysesAndSaves() {
        compose.onNodeWithTag("nav_PRACTICE").performClick()
        compose.onNodeWithText("Prononciation").performClick()
        compose.waitUntil(10_000) { hasText("« th » sourd") }
        shot("p6_01_prononciation")
        compose.onNodeWithText("« th » sourd", substring = true).performClick()
        compose.onNodeWithText("Phrase 2").performClick()
        compose.waitUntil(10_000) { enabled("record_button") }
        compose.onNodeWithTag("record_button").performClick()
        // Premier enregistrement : consentement explicite demandé
        compose.waitUntil(10_000) { hasText("Enregistrement de votre voix") }
        shot("p6_02_consentement")
        assertEquals(0, engine.recordCalls)
        compose.onNodeWithText("J'accepte").performClick()
        compose.waitUntil(10_000) { !hasText("Enregistrement de votre voix") }
        assertTrue(runBlocking { prefs.preferences.first().voiceRecordingConsent })
        compose.onNodeWithTag("record_button").performClick()
        compose.waitUntil(10_000) { has("drill_result") }
        compose.onNodeWithTag("drill_result").performScrollTo()
        shot("p6_03_resultat")
        assertTrue(hasText("Entendu : « I sink the third payment is due this month »"))
        assertTrue(hasText("« think » compris comme « sink »"))
        assertTrue(has("replay"))

        val attempt = runBlocking { pronunciation.recent().first().first() }
        assertEquals(8 / 9f, attempt.matchRatio, 0.01f)
        assertEquals(listOf("think"), attempt.missedWords)
        assertTrue("débit mesuré sur l'enregistrement", (attempt.wordsPerMinute ?: 0f) > 0f)
        assertEquals(1, attempt.pauseCount)
        assertTrue("audio conservé avec consentement", File(attempt.audioPath!!).exists())

        compose.onNodeWithTag("nav_PROGRESS").performClick()
        compose.waitUntil(10_000) { hasText("Sur vos 1 dernières lectures") }
    }

    @Test fun voiceConversationSendsDictatedMessage() {
        runBlocking { prefs.setVoiceRecordingConsent(true) }
        engine.nextHypotheses = listOf("I work in mortgage financing in Montreal")
        compose.onNodeWithTag("nav_TUTOR").performClick()
        compose.onNodeWithText("Conversation vocale").performClick()
        compose.onNodeWithText("Conversation professionnelle").performClick()
        compose.waitUntil(10_000) { has("voice_mic") && enabled("voice_mic") }
        compose.onNodeWithTag("voice_mic").performClick()
        compose.waitUntil(10_000) { hasText("I work in mortgage financing in Montreal") }
        compose.waitUntil(10_000) { compose.onAllNodesWithText("responsibilities", substring = true).fetchSemanticsNodes().isNotEmpty() }
        shot("p6_04_conversation_vocale")
        assertTrue(engine.dictations >= 1)
    }
}
