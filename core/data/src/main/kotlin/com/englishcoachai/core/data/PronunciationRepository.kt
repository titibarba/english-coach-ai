package com.englishcoachai.core.data

import com.englishcoachai.core.common.AppClock
import com.englishcoachai.core.database.dao.ActivityDao
import com.englishcoachai.core.database.entity.PronunciationAttemptEntity
import com.englishcoachai.core.database.entity.UserMistakeEntity
import com.englishcoachai.core.datastore.UserPreferencesDataSource
import com.englishcoachai.core.model.MistakeCategory
import com.englishcoachai.core.model.PronunciationAttemptSummary
import com.englishcoachai.core.model.VoiceStats
import com.englishcoachai.core.pedagogy.pronunciation.AudioStats
import com.englishcoachai.core.pedagogy.pronunciation.PronunciationResult
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@OptIn(ExperimentalCoroutinesApi::class)
@Singleton
class PronunciationRepository @Inject constructor(
    private val dao: ActivityDao,
    private val users: UserRepository,
    private val privacy: PrivacyRepository,
    private val prefs: UserPreferencesDataSource,
    private val clock: AppClock,
) {
    private val listSer = ListSerializer(String.serializer())

    /** Fichier d'enregistrement dans le dossier audio privé (supprimable depuis les paramètres). */
    fun newAudioFile(): File = File(privacy.audioDirectory, "pron-${clock.nowMillis()}.wav")

    /**
     * Enregistre une tentative. Sans consentement à l'enregistrement vocal, le fichier audio est supprimé
     * immédiatement et seules la transcription et les mesures sont conservées.
     */
    suspend fun save(target: String, drillCode: String?, result: PronunciationResult, audio: File?, stats: AudioStats?, confidence: Float?): Long {
        val uid = users.ensureProfileId()
        val keepAudio = prefs.preferences.first().voiceRecordingConsent
        if (!keepAudio) audio?.delete()
        val now = clock.nowMillis()
        val id = dao.insertPronunciation(
            PronunciationAttemptEntity(
                userId = uid, targetText = target, transcript = result.transcript,
                audioPath = audio?.takeIf { keepAudio && it.exists() }?.absolutePath,
                wordMatchRatio = result.matchRatio, missedWordsJson = Json.encodeToString(listSer, result.missedWords),
                recognizerConfidence = confidence, createdAt = now,
                durationMs = stats?.durationMs, wordsPerMinute = result.wordsPerMinute, pauseCount = result.pauseCount, drillCode = drillCode,
            )
        )
        // Mots non reconnus : erreurs de prononciation « probables » (le moteur ne mesure pas les sons).
        result.missedWords.distinct().take(5).forEach { w ->
            dao.recordMistake(
                UserMistakeEntity(
                    userId = uid, category = MistakeCategory.PRONUNCIATION, original = "« $w » (non reconnu)", corrected = w,
                    explanationFr = "Mot non reconnu par la reconnaissance vocale. Réécoutez le modèle et répétez lentement." +
                        (result.tips.firstOrNull()?.let { " $it" } ?: ""),
                    source = "PRONUNCIATION", sourceId = id, createdAt = now, lastSeenAt = now,
                )
            )
        }
        val seconds = ((stats?.durationMs ?: 5_000L) / 1000).toInt().coerceIn(1, 60) + 10
        dao.addActivity(uid, clock.todayEpochDay(), seconds = seconds, exercises = 1)
        return id
    }

    fun recent(limit: Int = 20): Flow<List<PronunciationAttemptSummary>> =
        users.profile.filterNotNull().flatMapLatest { dao.observePronunciationAttempts(it.id, limit) }.map { l -> l.map { it.summary() } }

    /** Moyennes sur les 30 dernières tentatives. */
    val stats: Flow<VoiceStats> = recent(30).map { l ->
        val wpm = l.mapNotNull { it.wordsPerMinute }
        val pauses = l.mapNotNull { it.pauseCount }
        VoiceStats(
            attempts = l.size,
            averageMatch = l.takeIf { it.isNotEmpty() }?.map { it.matchRatio }?.average()?.toFloat(),
            averageWordsPerMinute = wpm.takeIf { it.isNotEmpty() }?.average()?.toFloat(),
            averagePauses = pauses.takeIf { it.isNotEmpty() }?.average()?.toFloat(),
            wordsToWork = l.flatMap { it.missedWords }.groupingBy { it.lowercase() }.eachCount()
                .entries.sortedByDescending { it.value }.filter { it.value >= 2 }.map { it.key }.take(8),
        )
    }

    private fun PronunciationAttemptEntity.summary() = PronunciationAttemptSummary(
        id, targetText, transcript, wordMatchRatio,
        runCatching { Json.decodeFromString(listSer, missedWordsJson) }.getOrDefault(emptyList()),
        wordsPerMinute, pauseCount, audioPath, createdAt,
    )
}
