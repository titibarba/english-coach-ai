package com.englishcoachai.core.data

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.englishcoachai.core.ai.TutorGateway
import com.englishcoachai.core.ai.offline.OfflineTutorProvider
import com.englishcoachai.core.common.AppClock
import com.englishcoachai.core.database.EnglishCoachDatabase
import com.englishcoachai.core.datastore.UserPreferencesDataSource
import com.englishcoachai.core.pedagogy.RecallQuality
import com.englishcoachai.core.pedagogy.ReportBuilder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

@RunWith(RobolectricTestRunner::class)
class ReportRepositoryTest {
    private class Clock(var now: Long = 1_764_500_000_000L) : AppClock {
        override fun nowMillis() = now
        override fun todayEpochDay() = java.time.Instant.ofEpochMilli(now).atZone(java.time.ZoneId.systemDefault()).toLocalDate().toEpochDay()
    }
    private val clock = Clock()
    private lateinit var db: EnglishCoachDatabase
    private lateinit var scope: CoroutineScope
    private lateinit var reports: ReportRepository
    private lateinit var vocabulary: VocabularyRepository
    private lateinit var listening: ListeningRepository

    @Before fun setUp() = runTest {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(ctx, EnglishCoachDatabase::class.java).allowMainThreadQueries().build()
        scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val f = File(ctx.filesDir, "r-${System.nanoTime()}.preferences_pb")
        val prefs = UserPreferencesDataSource(PreferenceDataStoreFactory.create(scope = scope) { f })
        val users = UserRepository(db.userDao(), clock, prefs)
        val gateway = TutorGateway(prefs, OkHttpClient(), OfflineTutorProvider(), FakeAccessCodeStore(), clock)
        val assessments = AssessmentRepository(db.userDao(), db.activityDao(), users, clock, gateway)
        val privacy = PrivacyRepository(ctx, db.activityDao(), db.userDao(), db.vocabularyDao(), users, clock)
        vocabulary = VocabularyRepository(db.vocabularyDao(), db.activityDao(), users, clock)
        listening = ListeningRepository(db.contentDao(), db.userDao(), db.activityDao(), users, assessments, clock)
        reports = ReportRepository(
            db.userDao(), db.activityDao(), db.vocabularyDao(), users,
            GrammarRepository(db.contentDao(), db.activityDao(), users, clock), listening,
            PronunciationRepository(db.activityDao(), users, privacy, prefs, clock),
            ConversationRepository(db.activityDao(), db.contentDao(), users, gateway, assessments, clock),
            ProgressRepository(db.activityDao(), db.vocabularyDao(), db.contentDao(), users, clock), clock,
        )
        ContentSeeder(ctx, db.vocabularyDao(), db.contentDao(), prefs, clock).seed()
        users.ensureProfileId()
    }

    @After fun tearDown() { db.close(); scope.cancel() }

    @Test fun weeklyQuizIsWellFormedSavedAndReported() = runTest {
        assertFalse("pas d'évaluation proposée sans pratique cette semaine", reports.weeklyDue.first())
        val word = vocabulary.reviewQueue(1).single()
        vocabulary.review(word.id, RecallQuality.GOOD)
        listening.record(listening.exercise("LS01")!!, correct = 2, seconds = 120)
        assertTrue(reports.weeklyDue.first())

        val quiz = reports.buildWeeklyQuiz(seed = 7)
        assertEquals(8, quiz.size)
        val vocab = quiz.filterIsInstance<QuizQuestion.Vocabulary>()
        assertEquals(4, vocab.size)
        assertEquals("le mot déjà révisé est prioritaire", word.term, vocab.first().term)
        vocab.forEach { q -> assertEquals(4, q.options.toSet().size); assertTrue(q.answerIndex in 0..3) }
        assertEquals(4, quiz.filterIsInstance<QuizQuestion.Grammar>().size)

        reports.saveWeekly(vocabCorrect = 3, vocabTotal = 4, grammarCorrect = 2, grammarTotal = 4, seconds = 240)
        assertEquals(5 / 8f, reports.weeklyResults.first().single().score, 0.001f)
        assertFalse("déjà faite cette semaine", reports.weeklyDue.first())

        val (from, to) = ReportBuilder.weekBounds(clock.todayEpochDay())
        val r = reports.report(from, to).first()
        assertEquals(2 / 3f, r.listeningAverage!!, 0.001f)
        assertEquals(5 / 8f, r.weeklyQuizScore!!, 0.001f)
        assertEquals(1, r.wordsReviewed)
        assertTrue(r.totalSeconds >= 120 + 240)
    }
}
