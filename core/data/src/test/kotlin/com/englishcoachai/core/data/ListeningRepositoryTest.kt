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
import com.englishcoachai.core.model.CefrLevel
import com.englishcoachai.core.model.EnglishAccent
import com.englishcoachai.core.model.ListeningSpeed
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

@RunWith(RobolectricTestRunner::class)
class ListeningRepositoryTest {
    private class Clock(var now: Long = 1_700_000_000_000L) : AppClock {
        override fun nowMillis() = now
        override fun todayEpochDay() = now / 86_400_000L
    }
    private val clock = Clock()
    private lateinit var db: EnglishCoachDatabase
    private lateinit var scope: CoroutineScope
    private lateinit var repo: ListeningRepository

    @Before fun setUp() = runTest {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(ctx, EnglishCoachDatabase::class.java).allowMainThreadQueries().build()
        scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val f = File(ctx.filesDir, "ls-${System.nanoTime()}.preferences_pb")
        val prefs = UserPreferencesDataSource(PreferenceDataStoreFactory.create(scope = scope) { f })
        val users = UserRepository(db.userDao(), clock, prefs)
        val gateway = TutorGateway(prefs, OkHttpClient(), OfflineTutorProvider(), FakeAccessCodeStore(), clock)
        repo = ListeningRepository(db.contentDao(), db.userDao(), db.activityDao(), users,
            AssessmentRepository(db.userDao(), db.activityDao(), users, clock, gateway), clock)
        ContentSeeder(ctx, db.vocabularyDao(), db.contentDao(), prefs, clock).seed()
        users.ensureProfileId()
    }

    @After fun tearDown() { db.close(); scope.cancel() }

    @Test fun libraryIsCompleteAndAnswersAreSpread() = runTest {
        val ex = repo.exercises.first()
        assertEquals(12, ex.size)
        assertEquals(setOf(CefrLevel.A2, CefrLevel.B1, CefrLevel.B2, CefrLevel.C1), ex.map { it.level }.toSet())
        assertEquals(ListeningSpeed.entries.toSet(), ex.map { it.speed }.toSet())
        assertEquals(EnglishAccent.entries.toSet(), ex.map { it.accent }.toSet())
        ex.forEach { e ->
            assertTrue(e.code, e.lines.size >= 4 && e.lines.all { it.speaker in setOf("A", "B") })
            assertEquals(3, e.questions.size)
            e.questions.forEach { q -> assertEquals(4, q.options.size); assertTrue(q.answerIndex in 0..3) }
        }
        val positions = ex.flatMap { it.questions }.groupingBy { it.answerIndex }.eachCount()
        assertTrue("bonnes réponses réparties : $positions", positions.size == 4 && positions.values.max() <= 15)
        // Le mélange garde la bonne réponse : « What does the customer order? » → « A coffee and a muffin »
        val q = ex.first { it.code == "LS01" }.questions.first()
        assertEquals("A coffee and a muffin", q.options[q.answerIndex])
    }

    @Test fun recommendationProgressesWithResults() = runTest {
        val first = repo.recommendation.first()!!
        assertEquals("LS01", first.exercise.code) // A2, lente
        repo.record(first.exercise, correct = 3, seconds = 90)
        assertEquals(1f, repo.exercises.first().first { it.code == "LS01" }.bestScore!!, 0.001f)
        assertEquals("LS02", repo.recommendation.first()!!.exercise.code) // même niveau, vitesse normale
        val ls02 = repo.exercise("LS02")!!; val ls03 = repo.exercise("LS03")!!
        clock.now += 1_000; repo.record(ls02, 3, 60)
        clock.now += 1_000; repo.record(ls03, 3, 60)
        val next = repo.recommendation.first()!!
        assertEquals(CefrLevel.B1, next.exercise.level)
        assertEquals(3, repo.results.first().size)
    }
}
