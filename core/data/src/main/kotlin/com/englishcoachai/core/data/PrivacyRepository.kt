package com.englishcoachai.core.data

import android.content.Context
import com.englishcoachai.core.common.AppClock
import com.englishcoachai.core.database.dao.ActivityDao
import com.englishcoachai.core.database.dao.UserDao
import com.englishcoachai.core.database.dao.VocabularyDao
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/** Droits de l'utilisateur (Loi 25 au Québec, LPRPDE au Canada) : accès, portabilité, suppression. */
@Singleton
class PrivacyRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val activityDao: ActivityDao,
    private val userDao: UserDao,
    private val vocabularyDao: VocabularyDao,
    private val users: UserRepository,
    private val clock: AppClock,
) {
    val audioDirectory: File get() = File(context.filesDir, "audio").apply { mkdirs() }

    suspend fun deleteAllConversations() = activityDao.deleteAllSessions(users.ensureProfileId())

    /** Supprime les fichiers audio et retire leurs références en base. Retourne le nombre de fichiers supprimés. */
    suspend fun deleteAllAudio(): Int {
        val referenced = activityDao.allAudioPaths().map(::File)
        val all = (referenced + (audioDirectory.listFiles()?.toList() ?: emptyList())).distinct()
        val deleted = all.count { it.exists() && it.delete() }
        activityDao.clearMessageAudio()
        activityDao.clearPronunciationAudio()
        return deleted
    }

    /** Exporte toutes les données personnelles dans un document JSON lisible. */
    suspend fun exportJson(): String {
        val userId = users.ensureProfileId()
        val profile = userDao.getPrimary()
        val doc: JsonObject = buildJsonObject {
            put("format", "english-coach-ai-export/1")
            put("exportedAt", clock.nowMillis())
            put("profile", buildJsonObject {
                put("displayName", profile?.displayName); put("occupation", profile?.occupation)
                put("region", profile?.region); put("dailyGoalMinutes", profile?.dailyGoalMinutes)
            })
            put("conversations", buildJsonArray {
                activityDao.allSessionsWithMessages(userId).forEach { s ->
                    add(buildJsonObject {
                        put("mode", s.session.mode.name); put("title", s.session.title); put("startedAt", s.session.startedAt)
                        put("messages", buildJsonArray {
                            s.messages.forEach { m -> add(buildJsonObject { put("role", m.role.name); put("content", m.content); put("at", m.createdAt) }) }
                        })
                    })
                }
            })
            put("mistakes", buildJsonArray {
                activityDao.allMistakes(userId).forEach { m ->
                    add(buildJsonObject {
                        put("category", m.category.name); put("original", m.original); put("corrected", m.corrected)
                        put("explanationFr", m.explanationFr); put("occurrences", m.occurrences)
                    })
                }
            })
            put("vocabularyProgress", buildJsonArray {
                vocabularyDao.observe(null, "").first().filter { it.lastReviewedAt != null }.forEach { v ->
                    add(buildJsonObject {
                        put("term", v.term); put("intervalDays", v.intervalDays); put("repetitions", v.repetitions)
                        put("lastReviewedAt", v.lastReviewedAt)
                    })
                }
            })
            put("dailyActivity", buildJsonArray {
                activityDao.observeAllActivity(userId).first().forEach { a ->
                    add(buildJsonObject { put("epochDay", a.epochDay); put("seconds", a.secondsSpent); put("wordsReviewed", a.wordsReviewed) })
                }
            })
            put("pronunciationAttempts", buildJsonArray {
                activityDao.pronunciationAttempts(userId).forEach { p ->
                    add(buildJsonObject { put("target", p.targetText); put("transcript", p.transcript); put("at", p.createdAt) })
                }
            })
        }
        return Json { prettyPrint = true }.encodeToString(JsonObject.serializer(), doc)
    }
}
