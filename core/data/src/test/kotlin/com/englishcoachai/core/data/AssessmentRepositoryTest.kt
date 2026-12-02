package com.englishcoachai.core.data

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.englishcoachai.core.common.AppClock
import com.englishcoachai.core.database.EnglishCoachDatabase
import com.englishcoachai.core.datastore.UserPreferencesDataSource
import com.englishcoachai.core.evaluation.PlacementBank
import com.englishcoachai.core.evaluation.PlacementScorer
import com.englishcoachai.core.model.AssessmentMethod
import com.englishcoachai.core.model.CefrLevel
import com.englishcoachai.core.model.Skill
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
class AssessmentRepositoryTest {
    private class Clock(var now: Long = 1_700_000_000_000L) : AppClock {
        override fun nowMillis() = now
        override fun todayEpochDay() = now / 86_400_000L
    }

    private lateinit var db: EnglishCoachDatabase
    private lateinit var scope: CoroutineScope
    private lateinit var prefs: UserPreferencesDataSource
    private lateinit var users: UserRepository
    private lateinit var repo: AssessmentRepository
    private val clock = Clock()

    @Before fun setUp() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(ctx, EnglishCoachDatabase::class.java).allowMainThreadQueries().build()
        scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val f = File(ctx.filesDir, "a-${System.nanoTime()}.preferences_pb")
        prefs = UserPreferencesDataSource(PreferenceDataStoreFactory.create(scope = scope) { f })
        users = UserRepository(db.userDao(), clock, prefs)
        repo = AssessmentRepository(db.userDao(), db.activityDao(), users, clock, com.englishcoachai.core.ai.TutorGateway(prefs, okhttp3.OkHttpClient(), com.englishcoachai.core.ai.offline.OfflineTutorProvider(), FakeAccessCodeStore(), clock))
    }

    @After fun tearDown() { db.close(); scope.cancel() }

    private fun sampleResult(): com.englishcoachai.core.evaluation.PlacementResult {
        val answers = (PlacementBank.grammar + PlacementBank.vocabulary + PlacementBank.reading)
            .filter { it.level <= CefrLevel.B1 }.associate { it.id to it.answerIndex } +
            PlacementBank.grammar.filter { it.level == CefrLevel.B2 }.associate { it.id to (it.answerIndex + 1) % 4 }
        val yes = PlacementBank.canDo.filter { it.level <= CefrLevel.A2 }.map { it.id }.toSet()
        return PlacementScorer.result(answers, yes, "Dear client, ...")
    }

    @Test fun onboardingStoresProfileGoalsAndFlag() = runTest {
        users.completeOnboarding("Alex", "Conseiller hypothécaire", 30, 5, listOf("Devenir bilingue", "Être à l'aise en réunion"))
        assertEquals("Alex", users.profile.first()!!.displayName)
        assertEquals(2, users.goals.first().size)
        assertTrue(prefs.preferences.first().onboardingCompleted)
        users.completeOnboarding("Alex", "", 30, 5, listOf("Devenir bilingue"))
        assertEquals("les objectifs sont remplacés, pas dupliqués", 1, users.goals.first().size)
    }

    @Test fun placementStoresLevelsWithMethodAndPlan() = runTest {
        users.ensureProfileId()
        assertTrue(repo.reassessmentDue.first())
        repo.savePlacement(sampleResult(), clock.now - 20 * 60_000)

        val levels = users.skillLevels.first().associateBy { it.skill }
        assertEquals(CefrLevel.B1, levels[Skill.GRAMMAR]!!.level)
        assertEquals(AssessmentMethod.TEST, levels[Skill.GRAMMAR]!!.method)
        assertEquals(AssessmentMethod.SELF_ASSESSMENT, levels[Skill.SPEAKING]!!.method)
        assertNull("écoute non passée : non évaluée", levels[Skill.LISTENING]!!.level)

        val p = repo.priorities.first()!!
        assertEquals(CefrLevel.B1, p.workingLevel)
        assertTrue(p.weakGrammarTopics.isNotEmpty())
        assertFalse(repo.reassessmentDue.first())
        assertEquals(1, repo.history.first().size)
        assertEquals(20 * 60, db.activityDao().getActivity(users.ensureProfileId(), clock.todayEpochDay())!!.secondsSpent)

        // Réévaluation : nouveau plan actif, ancien archivé, historique conservé
        clock.now += 30L * 86_400_000L
        assertTrue(repo.reassessmentDue.first())
        repo.savePlacement(sampleResult(), clock.now - 60_000)
        assertEquals(2, repo.history.first().size)
        assertEquals(clock.now, repo.priorities.first()!!.createdAtMillis)
    }
}
