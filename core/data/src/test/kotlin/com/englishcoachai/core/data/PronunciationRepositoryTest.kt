package com.englishcoachai.core.data

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.englishcoachai.core.common.AppClock
import com.englishcoachai.core.database.EnglishCoachDatabase
import com.englishcoachai.core.datastore.UserPreferencesDataSource
import com.englishcoachai.core.model.MistakeCategory
import com.englishcoachai.core.pedagogy.pronunciation.AudioStats
import com.englishcoachai.core.pedagogy.pronunciation.PronunciationAnalyzer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

@RunWith(RobolectricTestRunner::class)
class PronunciationRepositoryTest {
    private class Clock(var now: Long = 1_700_000_000_000L) : AppClock {
        override fun nowMillis() = now
        override fun todayEpochDay() = now / 86_400_000L
    }
    private val clock = Clock()
    private lateinit var db: EnglishCoachDatabase
    private lateinit var scope: CoroutineScope
    private lateinit var prefs: UserPreferencesDataSource
    private lateinit var users: UserRepository
    private lateinit var repo: PronunciationRepository

    @Before fun setUp() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(ctx, EnglishCoachDatabase::class.java).allowMainThreadQueries().build()
        scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val f = File(ctx.filesDir, "p-${System.nanoTime()}.preferences_pb")
        prefs = UserPreferencesDataSource(PreferenceDataStoreFactory.create(scope = scope) { f })
        users = UserRepository(db.userDao(), clock, prefs)
        repo = PronunciationRepository(db.activityDao(), users, PrivacyRepository(ctx, db.activityDao(), db.userDao(), db.vocabularyDao(), users, clock), prefs, clock)
    }

    @After fun tearDown() { db.close(); scope.cancel() }

    private val stats = AudioStats(durationMs = 4_000, speakingMs = 3_000, pauseCount = 1, longestPauseMs = 500, hasSpeech = true)

    @Test fun audioIsKeptOnlyWithConsent() = runTest {
        val target = "I think the third payment is due this month."
        val result = PronunciationAnalyzer.analyze(target, listOf("I sink the third payment is due dis month"), stats)

        val noConsent = repo.newAudioFile().apply { writeText("wav") }
        repo.save(target, "TH_VOICELESS", result, noConsent, stats, 0.8f)
        assertFalse("fichier supprimé sans consentement", noConsent.exists())
        assertNull(repo.recent().first().single().audioPath)

        prefs.setVoiceRecordingConsent(true)
        clock.now += 1_000
        val withConsent = repo.newAudioFile().apply { writeText("wav") }
        repo.save(target, "TH_VOICELESS", result, withConsent, stats, 0.8f)
        assertTrue(withConsent.exists())
        assertEquals(withConsent.absolutePath, repo.recent().first().first().audioPath)
    }

    @Test fun missedWordsBecomeRecurringPronunciationMistakesAndStatsAverage() = runTest {
        val target = "Thank you for thinking of me."
        repeat(2) {
            clock.now += 1_000
            repo.save(target, null, PronunciationAnalyzer.analyze(target, listOf("sank you for sinking of me"), stats), null, stats, null)
        }
        val mistakes = db.activityDao().observeRecurringMistakes(users.ensureProfileId(), 10).first()
        assertTrue(mistakes.all { it.category == MistakeCategory.PRONUNCIATION })
        assertEquals(2, mistakes.first().occurrences)
        val s = repo.stats.first()
        assertEquals(2, s.attempts)
        assertEquals(4 / 6f, s.averageMatch!!, 0.01f)
        assertEquals(1f, s.averagePauses!!, 0.01f)
        assertEquals(listOf("thank", "thinking"), s.wordsToWork.sorted())
        assertEquals(2, db.activityDao().getActivity(users.ensureProfileId(), clock.todayEpochDay())!!.exercisesCompleted)
    }
}
