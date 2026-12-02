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
import com.englishcoachai.core.model.CefrLevel
import com.englishcoachai.core.model.LessonStatus
import com.englishcoachai.core.model.SegmentType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

@RunWith(RobolectricTestRunner::class)
class LessonRepositoryTest {
    private class Clock(var now: Long = 1_700_000_000_000L) : AppClock {
        override fun nowMillis() = now
        override fun todayEpochDay() = now / 86_400_000L
    }
    private val clock = Clock()
    private lateinit var db: EnglishCoachDatabase
    private lateinit var scope: CoroutineScope
    private lateinit var users: UserRepository
    private lateinit var lessons: LessonRepository
    private lateinit var grammar: GrammarRepository
    private lateinit var assessments: AssessmentRepository
    private lateinit var prefs: UserPreferencesDataSource

    @Before fun setUp() = runTest {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(ctx, EnglishCoachDatabase::class.java).allowMainThreadQueries().build()
        scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val f = File(ctx.filesDir, "l-${System.nanoTime()}.preferences_pb")
        prefs = UserPreferencesDataSource(PreferenceDataStoreFactory.create(scope = scope) { f })
        users = UserRepository(db.userDao(), clock, prefs)
        lessons = LessonRepository(db.userDao(), db.contentDao(), db.activityDao(), users, clock)
        grammar = GrammarRepository(db.contentDao(), db.activityDao(), users, clock)
        assessments = AssessmentRepository(db.userDao(), db.activityDao(), users, clock, com.englishcoachai.core.ai.TutorGateway(prefs, okhttp3.OkHttpClient(), com.englishcoachai.core.ai.offline.OfflineTutorProvider(), FakeAccessCodeStore(), clock))
        ContentSeeder(ctx, db.vocabularyDao(), db.contentDao(), prefs, clock).seed()
    }

    @After fun tearDown() { db.close(); scope.cancel() }

    @Test fun defaultPlanHasTwelveWeeksAndIsIdempotent() = runTest {
        val id = lessons.ensureLessons()
        assertEquals(id, lessons.ensureLessons())
        val weeks = lessons.program.first()
        assertEquals((1..12).toList(), weeks.map { it.week })
        assertEquals(60, weeks.sumOf { it.lessons.size })
        assertEquals(1, lessons.nextLesson.first()!!.week)
        assertEquals("pas de priorités sans évaluation", null, assessments.priorities.first())
    }

    @Test fun lessonResumeAndTimeIsNotCountedTwice() = runTest {
        lessons.ensureLessons()
        val l = lessons.nextLesson.first()!!
        lessons.start(l.id)
        // Étape vocabulaire : 120 s réelles dont 50 s déjà enregistrées par les révisions de cartes
        lessons.completeStep(l.id, nextStepIndex = 1, wallSeconds = 120, loggedDuring = 50)
        val d = lessons.detail(l.id)!!
        assertEquals(LessonStatus.IN_PROGRESS, d.summary.status)
        assertEquals("reprise à l'étape suivante", 1, d.summary.currentStep)
        assertEquals(70, lessons.todaySeconds())
        assertEquals("la leçon en cours reste la suivante", l.id, lessons.nextLesson.first()!!.id)

        lessons.start(l.id) // reprendre ne réinitialise pas
        assertEquals(1, lessons.detail(l.id)!!.summary.currentStep)
        lessons.complete(l.id, 0.8f)
        lessons.complete(l.id, 0.8f)
        assertEquals(1, db.activityDao().getActivity(users.ensureProfileId(), clock.todayEpochDay())!!.lessonsCompleted)
        assertNotEquals(l.id, lessons.nextLesson.first()!!.id)
    }

    @Test fun reassessmentRegeneratesPlanFromCurrentWeek() = runTest {
        lessons.ensureLessons()
        // Terminer les 2 premières semaines (10 leçons)
        lessons.program.first().take(2).flatMap { it.lessons }.forEach { lessons.start(it.id); lessons.complete(it.id, 1f) }
        val answers = (PlacementBank.grammar + PlacementBank.vocabulary + PlacementBank.reading + PlacementBank.listening)
            .filter { it.level <= CefrLevel.B1 }.associate { it.id to it.answerIndex }
        assessments.savePlacement(PlacementScorer.result(answers, emptySet(), ""), clock.now)
        lessons.ensureLessons()
        val weeks = lessons.program.first()
        assertEquals("reprend en semaine 3", 3, weeks.first().week)
        assertEquals(CefrLevel.B1, weeks.first().lessons.first().targetLevel)
        lessons.extend()
        assertEquals(16, lessons.program.first().last().week)
    }

    @Test fun grammarMistakesAreRecordedThenResolvedAndComeBack() = runTest {
        val set = grammar.practiceSet("Prepositions", 4, seed = 1)
        assertEquals(4, set.size)
        val ex = set.first { it.topic == "Prepositions" }
        val wrong = if (ex.options.isNotEmpty()) ex.options.first { it != ex.answer } else "wrong answer"
        assertFalse(grammar.recordAnswer(ex, wrong, 20))
        assertEquals(listOf("Prepositions"), grammar.topicsWithOpenMistakes())
        val mistake = db.activityDao().observeRecurringMistakes(users.ensureProfileId(), 10).first().single()
        assertTrue(mistake.original != mistake.corrected)
        // L'exercice raté revient en tête dans un autre thème
        assertEquals(ex.id, grammar.practiceSet("Past simple", 4, seed = 2).first { it.topic == "Prepositions" }.id)
        assertTrue(grammar.recordAnswer(ex, ex.answer.split('|').first(), 15))
        assertTrue(grammar.topicsWithOpenMistakes().isEmpty())
        assertEquals(2, db.activityDao().getActivity(users.ensureProfileId(), clock.todayEpochDay())!!.exercisesCompleted)
    }

    @Test fun lessonStepsCarryConcreteContent() = runTest {
        lessons.ensureLessons()
        val d = lessons.detail(lessons.nextLesson.first()!!.id)!!
        assertEquals(SegmentType.entries.toList(), d.steps.map { it.type })
        assertTrue(d.steps.first { it.type == SegmentType.GRAMMAR }.grammarTopic!!.isNotBlank())
        assertTrue(d.steps.first { it.type == SegmentType.CONVERSATION }.tutorMode != null)
    }
}
