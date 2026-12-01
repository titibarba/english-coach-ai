package com.englishcoachai.core.database

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.englishcoachai.core.database.entity.ConversationMessageEntity
import com.englishcoachai.core.database.entity.ConversationSessionEntity
import com.englishcoachai.core.database.entity.UserMistakeEntity
import com.englishcoachai.core.database.entity.UserProfileEntity
import com.englishcoachai.core.database.entity.VocabularyItemEntity
import com.englishcoachai.core.model.CefrLevel
import com.englishcoachai.core.model.MessageRole
import com.englishcoachai.core.model.MistakeCategory
import com.englishcoachai.core.model.TutorMode
import com.englishcoachai.core.model.VocabularyCategory
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class DatabaseTest {
    private lateinit var db: EnglishCoachDatabase
    private var userId = 0L

    @Before fun setUp() = runTest {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), EnglishCoachDatabase::class.java)
            .allowMainThreadQueries().build()
        userId = db.userDao().insert(UserProfileEntity(displayName = "Test", createdAt = 0, updatedAt = 0))
    }

    @After fun tearDown() = db.close()

    private fun word(term: String, next: Long? = null, interval: Int = 0, reps: Int = 0) = VocabularyItemEntity(
        term = term, translationFr = "t", definition = "d", ipa = "/x/", example = "e",
        level = CefrLevel.B1, category = VocabularyCategory.FINANCE, nextReviewAt = next, intervalDays = interval, repetitions = reps,
    )

    @Test fun vocabularyUniqueTermIsIgnoredOnReseed() = runTest {
        val dao = db.vocabularyDao()
        dao.insertIgnore(listOf(word("Down payment"), word("Credit score")))
        val second = dao.insertIgnore(listOf(word("Down payment")))
        assertEquals(-1L, second.single())
        assertEquals(2, dao.observe(null, "").first().size)
    }

    @Test fun dueItemsAndCounters() = runTest {
        val dao = db.vocabularyDao()
        dao.insertIgnore(listOf(word("a", next = 100), word("b", next = 10_000), word("c"), word("d", next = 50, interval = 30, reps = 4)))
        assertEquals(listOf("d", "a", "c"), dao.due(now = 1_000, limit = 10, category = null).map { it.term })
        assertEquals(2, dao.observeOverdueCount(1_000).first())
        assertEquals(1, dao.observeLearnedCount().first())
        assertEquals(1, dao.observeMasteredCount().first())
    }

    @Test fun searchMatchesTermAndTranslation() = runTest {
        val dao = db.vocabularyDao()
        dao.insertIgnore(listOf(word("Mortgage renewal").copy(translationFr = "renouvellement"), word("Equity")))
        assertEquals(1, dao.observe(null, "renouv").first().size)
        assertEquals(1, dao.observe(VocabularyCategory.FINANCE, "equ").first().size)
    }

    @Test fun dailyActivityAccumulates() = runTest {
        val dao = db.activityDao()
        dao.addActivity(userId, 20_000, seconds = 300, words = 5)
        dao.addActivity(userId, 20_000, seconds = 120, lessons = 1)
        val a = dao.getActivity(userId, 20_000)!!
        assertEquals(420, a.secondsSpent); assertEquals(5, a.wordsReviewed); assertEquals(1, a.lessonsCompleted)
    }

    @Test fun recurringMistakesIncrementOccurrences() = runTest {
        val dao = db.activityDao()
        val m = UserMistakeEntity(userId = userId, category = MistakeCategory.PREPOSITION, original = "I am agree",
            corrected = "I agree", explanationFr = "agree est un verbe", source = "CONVERSATION", createdAt = 1, lastSeenAt = 1)
        dao.recordMistake(m); dao.recordMistake(m.copy(lastSeenAt = 2))
        val list = dao.observeRecurringMistakes(userId, 10).first()
        assertEquals(1, list.size); assertEquals(2, list[0].occurrences)
    }

    @Test fun deletingSessionCascadesToMessages() = runTest {
        val dao = db.activityDao()
        val s = dao.insertSession(ConversationSessionEntity(userId = userId, mode = TutorMode.FREE, title = "t", startedAt = 1))
        dao.insertMessage(ConversationMessageEntity(sessionId = s, role = MessageRole.USER, content = "Hi", createdAt = 1))
        assertEquals(1, dao.observeSessionSummaries(userId).first().single().messageCount)
        dao.deleteSession(s)
        assertEquals(0, dao.messages(s).size)
        assertNull(dao.getSession(s))
    }
}
