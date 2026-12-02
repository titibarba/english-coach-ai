package com.englishcoachai.core.data

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.englishcoachai.core.ai.AiError
import com.englishcoachai.core.ai.AiResult
import com.englishcoachai.core.ai.ReplySource
import com.englishcoachai.core.ai.TutorGateway
import com.englishcoachai.core.ai.offline.OfflineTutorProvider
import com.englishcoachai.core.common.AppClock
import com.englishcoachai.core.database.EnglishCoachDatabase
import com.englishcoachai.core.datastore.UserPreferencesDataSource
import com.englishcoachai.core.evaluation.PlacementBank
import com.englishcoachai.core.evaluation.PlacementScorer
import com.englishcoachai.core.model.AssessmentMethod
import com.englishcoachai.core.model.CefrLevel
import com.englishcoachai.core.model.Skill
import com.englishcoachai.core.model.TutorMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

/** L'application face au contrat du serveur (simulé) : en-têtes, réponses, erreurs et persistance. */
@RunWith(RobolectricTestRunner::class)
class BackendIntegrationTest {
    private class Clock(var now: Long = 1_700_000_000_000L) : AppClock {
        override fun nowMillis() = now
        override fun todayEpochDay() = now / 86_400_000L
    }
    private val clock = Clock()
    private val server = MockWebServer()
    private val codes = FakeAccessCodeStore("my-secret-access-code-123")
    private lateinit var db: EnglishCoachDatabase
    private lateinit var scope: CoroutineScope
    private lateinit var prefs: UserPreferencesDataSource
    private lateinit var users: UserRepository
    private lateinit var gateway: TutorGateway
    private lateinit var assessments: AssessmentRepository
    private lateinit var conversations: ConversationRepository

    @Before fun setUp() = runTest {
        server.start()
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(ctx, EnglishCoachDatabase::class.java).allowMainThreadQueries().build()
        scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val f = File(ctx.filesDir, "b-${System.nanoTime()}.preferences_pb")
        prefs = UserPreferencesDataSource(PreferenceDataStoreFactory.create(scope = scope) { f })
        users = UserRepository(db.userDao(), clock, prefs)
        gateway = TutorGateway(prefs, OkHttpClient(), OfflineTutorProvider(), codes, clock)
        assessments = AssessmentRepository(db.userDao(), db.activityDao(), users, clock, gateway)
        conversations = ConversationRepository(db.activityDao(), db.contentDao(), users, gateway, assessments, clock)
        ContentSeeder(ctx, db.vocabularyDao(), db.contentDao(), prefs, clock).seed()
        // Adresse du serveur simulé (http local : la validation https s'applique dans les paramètres, pas ici).
        prefs.setBackendUrl(server.url("/").toString())
        prefs.setCloudAiConsent(true)
    }

    @After fun tearDown() { db.close(); scope.cancel(); server.shutdown() }

    private fun json(body: String, code: Int = 200) = MockResponse().setResponseCode(code).setHeader("Content-Type", "application/json").setBody(body)

    @Test fun replyUsesAccessCodeAndRecordsCorrections() = runTest {
        server.enqueue(json("""{"message":"What's your budget?","corrections":[{"original":"I am agree","corrected":"I agree",
            "explanation_fr":"agree est un verbe","natural_alternative":"Sounds good","practice_sentence":"I agree with you","category":"grammar"}]}"""))
        val id = conversations.startSession(TutorMode.MORTGAGE_CLIENT, db.contentDao().observeScenarios().first().first().id)
        val r = conversations.send(id, "I am agree with the price")
        assertEquals(ReplySource.CLOUD_AI, r.gateway.reply.source)
        val req = server.takeRequest()
        assertEquals("Bearer my-secret-access-code-123", req.getHeader("Authorization"))
        val body = req.body.readUtf8()
        assertTrue("consigne de jeu de rôle transmise", body.contains("scenario_brief"))
        assertTrue("aucune donnée personnelle", !body.contains("displayName"))
        assertEquals(1, db.activityDao().observeRecurringMistakes(users.ensureProfileId(), 10).first().size)
    }

    @Test fun refusedCodeFallsBackOfflineWithClearReason() = runTest {
        server.enqueue(json("""{"error":"unauthorized","message":"x"}""", 401))
        val id = conversations.startSession(TutorMode.FREE)
        val r = conversations.send(id, "Hello")
        assertEquals(AiError.Unauthorized, r.gateway.degradedReason)
        assertEquals(ReplySource.OFFLINE_FALLBACK, r.gateway.reply.source)
        codes.set(null)
        assertEquals(AiError.Unauthorized, (gateway.checkConnection() as AiResult.Failure).error)
    }

    @Test fun sessionEvaluationIsStoredAndNeverFakedOffline() = runTest {
        server.enqueue(json("""{"message":"Thanks!","corrections":[]}"""))
        val id = conversations.startSession(TutorMode.MEETING)
        conversations.send(id, "All my files are on track for closing.")
        server.enqueue(json("""{"fluency":{"score":3,"comment_fr":"Réponses courtes"},"vocabulary":{"score":4,"comment_fr":"ok"},
            "grammar":{"score":null,"comment_fr":"Pas assez d'éléments"},"comprehension":{"score":4,"comment_fr":"ok"},
            "professionalism":{"score":5,"comment_fr":"ok"},"clarity":{"score":3,"comment_fr":"ok"},
            "strengths_fr":["Ton professionnel"],"improvements_fr":["Développer les réponses"]}"""))
        val r = conversations.evaluate(id) as AiResult.Success
        assertEquals(6, r.value.criteria.size)
        assertNull(r.value.criteria.first { it.key == "grammar" }.score)
        server.takeRequest(); assertTrue(server.takeRequest().path!!.endsWith("v1/tutor/evaluate"))
        assertEquals(r.value, conversations.evaluation(id).first())
        assertTrue(db.activityDao().getSession(id)!!.endedAt != null)

        prefs.setCloudAiConsent(false)
        val id2 = conversations.startSession(TutorMode.FREE)
        conversations.send(id2, "Hello there")
        assertEquals(AiError.ConsentRequired, (conversations.evaluate(id2) as AiResult.Failure).error)
        assertNull("aucune note inventée hors ligne", conversations.evaluation(id2).first())
    }

    @Test fun writingSampleIsGradedByAiAndReplacesSelfAssessment() = runTest {
        val answers = PlacementBank.reading.filter { it.level <= CefrLevel.B2 }.associate { it.id to it.answerIndex }
        val yes = PlacementBank.canDo.filter { it.level <= CefrLevel.A2 }.map { it.id }.toSet()
        assessments.savePlacement(PlacementScorer.result(answers, yes, "Dear Mr. Smith, I confirm our meeting next Tuesday at 10 a.m. Please bring your two recent pay stubs and a photo ID. Best regards."), clock.now)
        assertEquals(AssessmentMethod.SELF_ASSESSMENT, users.skillLevels.first().first { it.skill == Skill.WRITING }.method)

        clock.now += 1_000
        server.enqueue(json("""{"level":"B1","rationale_fr":"Tâche réalisée, structures simples.","corrections":[{"original":"your two recent pay stubs","corrected":"your two most recent pay stubs","explanation_fr":"superlatif"}]}"""))
        val r = assessments.evaluateLatestWriting() as AiResult.Success
        assertEquals(CefrLevel.B1, r.value.level)
        val writing = users.skillLevels.first().first { it.skill == Skill.WRITING }
        assertEquals(AssessmentMethod.AI_EVALUATION, writing.method)
        assertEquals(CefrLevel.B1, writing.level)
        assertEquals(1, db.activityDao().observeRecurringMistakes(users.ensureProfileId(), 10).first().size)
    }

    @Test fun connectionCheck() = runTest {
        server.enqueue(json("""{"ok":true,"used_tokens_today":1200,"daily_token_budget":400000}"""))
        val r = gateway.checkConnection() as AiResult.Success
        assertEquals(400_000, r.value.dailyTokenBudget)
        assertTrue(server.takeRequest().path!!.endsWith("v1/me"))
    }
}
