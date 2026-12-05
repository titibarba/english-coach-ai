package com.englishcoachai.core.data

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.englishcoachai.core.ai.TutorGateway
import com.englishcoachai.core.ai.AiError
import com.englishcoachai.core.ai.ReplySource
import com.englishcoachai.core.ai.offline.OfflineTutorProvider
import com.englishcoachai.core.common.AppClock
import com.englishcoachai.core.database.EnglishCoachDatabase
import com.englishcoachai.core.datastore.UserPreferencesDataSource
import com.englishcoachai.core.model.MessageRole
import com.englishcoachai.core.model.TutorMode
import com.englishcoachai.core.model.VocabularyCategory
import com.englishcoachai.core.pedagogy.RecallQuality
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

private class FakeClock(var now: Long = 1_700_000_000_000L) : AppClock {
    override fun nowMillis() = now
    override fun todayEpochDay() = now / 86_400_000L
}

@RunWith(RobolectricTestRunner::class)
class RepositoriesTest {
    private lateinit var db: EnglishCoachDatabase
    private lateinit var prefs: UserPreferencesDataSource
    private lateinit var scope: CoroutineScope
    private val clock = FakeClock()
    private lateinit var users: UserRepository

    @Before fun setUp() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(ctx, EnglishCoachDatabase::class.java).allowMainThreadQueries().build()
        scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val file = File(ctx.filesDir, "test-${System.nanoTime()}.preferences_pb")
        prefs = UserPreferencesDataSource(PreferenceDataStoreFactory.create(scope = scope) { file })
        users = UserRepository(db.userDao(), clock, prefs)
    }

    @After fun tearDown() { db.close(); scope.cancel() }

    private fun seeder() = ContentSeeder(ApplicationProvider.getApplicationContext(), db.vocabularyDao(), db.contentDao(), prefs, clock)

    @Test fun seedLoadsContentAndIsIdempotent() = runTest {
        seeder().seedIfNeeded()
        val finance = db.vocabularyDao().observe(VocabularyCategory.FINANCE, "").first()
        val required = listOf("Mortgage financing", "Mortgage renewal", "Mortgage refinancing", "Fixed interest rate",
            "Variable interest rate", "Down payment", "Amortization period", "Mortgage balance", "Loan-to-value ratio",
            "Gross debt service ratio", "Total debt service ratio", "Mortgage default insurance", "Credit score",
            "Credit report", "Debt consolidation", "Home equity", "Property taxes", "Closing costs", "CMHC insurance",
            "First Home Savings Account", "Tax-Free Savings Account", "Registered Retirement Savings Plan")
        assertTrue(finance.map { it.term }.containsAll(required))
        assertEquals(8, db.contentDao().observeScenarios().first().size)
        assertEquals(12, db.contentDao().observeListening().first().size)
        val total = db.vocabularyDao().observe(null, "").first().size

        // Progression existante préservée lors d'un nouveau chargement
        val repo = VocabularyRepository(db.vocabularyDao(), db.activityDao(), users, clock)
        repo.review(finance.first().id, RecallQuality.GOOD)
        seeder().seed()
        assertEquals(total, db.vocabularyDao().observe(null, "").first().size)
        assertEquals(1, db.vocabularyDao().get(finance.first().id)!!.repetitions)
        val list = db.vocabularyDao().observeLists().first().single()
        assertEquals(ContentSeeder.FINANCE_LIST, list.list.name)
        assertEquals(finance.size, list.items.size)
    }

    @Test fun reviewUpdatesScheduleLogAndDailyActivity() = runTest {
        seeder().seed()
        val repo = VocabularyRepository(db.vocabularyDao(), db.activityDao(), users, clock)
        val queue = repo.reviewQueue(5)
        assertEquals(5, queue.size)
        repo.review(queue[0].id, RecallQuality.AGAIN)
        repo.review(queue[1].id, RecallQuality.EASY)
        val again = repo.get(queue[0].id)!!; val easy = repo.get(queue[1].id)!!
        assertEquals(clock.now + 86_400_000L, again.nextReviewAtMillis)
        assertTrue(easy.easeFactor > again.easeFactor)
        val activity = db.activityDao().getActivity(users.ensureProfileId(), clock.todayEpochDay())!!
        assertEquals(2, activity.wordsReviewed)
        assertEquals("un mot raté n'est pas compté comme appris", 1, repo.observeLearnedCount().first())
    }

    @Test fun customListsAndWords() = runTest {
        seeder().seed()
        val repo = VocabularyRepository(db.vocabularyDao(), db.activityDao(), users, clock)
        val listId = repo.createList("Réunion du lundi")
        assertEquals(listId, repo.createList("Réunion du lundi"))
        val wordId = repo.addCustomWord("Pipeline review", "Revue des dossiers en cours", "", "Let's start the pipeline review.", listId)
        assertEquals(wordId, repo.addCustomWord("pipeline review", "doublon", "", "", null))
        val existing = db.vocabularyDao().observe(VocabularyCategory.FINANCE, "").first().first()
        repo.addToList(listId, existing.id)
        val list = repo.lists.first().first { it.id == listId }
        assertEquals(2, list.items.size)
        assertEquals(2, repo.reviewQueueForList(listId).size)
        repo.review(wordId, RecallQuality.EASY)
        assertEquals("un mot révisé n'est plus dû", 1, repo.reviewQueueForList(listId).size)
        repo.deleteList(listId)
        assertTrue(repo.lists.first().none { it.id == listId })
        assertTrue("la liste système est protégée", repo.lists.first().any { it.isSystem })
        repo.deleteList(repo.lists.first().first { it.isSystem }.id)
        assertTrue(repo.lists.first().any { it.isSystem })
    }

    @Test fun skillsWithoutAssessmentAreNotRated() = runTest {
        users.ensureProfileId()
        val levels = users.skillLevels.first()
        assertEquals(8, levels.size)
        assertTrue(levels.all { it.level == null })
    }

    @Test fun conversationFallsBackOfflineAndPersists() = runTest {
        seeder().seed()
        val gateway = TutorGateway(prefs, OkHttpClient(), OfflineTutorProvider(), FakeAccessCodeStore(), clock)
        val repo = ConversationRepository(db.activityDao(), db.contentDao(), users, gateway, AssessmentRepository(db.userDao(), db.activityDao(), users, clock, TutorGateway(prefs, okhttp3.OkHttpClient(), com.englishcoachai.core.ai.offline.OfflineTutorProvider(), FakeAccessCodeStore(), clock)), clock)
        val scenario = db.contentDao().observeScenarios().first().first()
        val id = repo.startSession(TutorMode.MORTGAGE_CLIENT, scenario.id)
        clock.now += 30_000
        val r = repo.send(id, "Hello, what is your annual income?")
        assertEquals(ReplySource.OFFLINE_FALLBACK, r.gateway.reply.source)
        assertEquals(AiError.NotConfigured, r.gateway.degradedReason)
        val msgs = repo.messages(id).first()
        assertEquals(listOf(MessageRole.TUTOR, MessageRole.USER, MessageRole.TUTOR), msgs.map { it.role })
        val summary = repo.summaries.first().single()
        assertEquals("FIRST_CLIENT_MEETING", summary.scenarioCode)
        assertEquals(30, db.activityDao().getActivity(users.ensureProfileId(), clock.todayEpochDay())!!.conversationSeconds)
    }

    @Test fun backendUrlMustBeHttps() = runTest {
        val repo = PreferencesRepository(prefs, FakeAccessCodeStore())
        assertEquals(false, repo.setBackendUrl("http://example.com"))
        assertEquals(true, repo.setBackendUrl("https://api.example.com/coach"))
        assertEquals("https://api.example.com/coach", repo.preferences.first().backendUrl)
    }

    @Test fun privacyExportAndDeletion() = runTest {
        seeder().seed()
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val gateway = TutorGateway(prefs, OkHttpClient(), OfflineTutorProvider(), FakeAccessCodeStore(), clock)
        val conv = ConversationRepository(db.activityDao(), db.contentDao(), users, gateway, AssessmentRepository(db.userDao(), db.activityDao(), users, clock, TutorGateway(prefs, okhttp3.OkHttpClient(), com.englishcoachai.core.ai.offline.OfflineTutorProvider(), FakeAccessCodeStore(), clock)), clock)
        val id = conv.startSession(TutorMode.FREE)
        conv.send(id, "I am fine thanks")
        val privacy = PrivacyRepository(ctx, db.activityDao(), db.userDao(), db.vocabularyDao(), users, clock)
        File(privacy.audioDirectory, "a.m4a").writeText("x")
        val export = privacy.exportJson()
        assertTrue(export.contains("I am fine thanks"))
        assertEquals(1, privacy.deleteAllAudio())
        privacy.deleteAllConversations()
        assertTrue(conv.summaries.first().isEmpty())
        assertNull(db.activityDao().getSession(id))
    }
}
