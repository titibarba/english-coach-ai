package com.englishcoachai.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.englishcoachai.core.database.entity.ConversationMessageEntity
import com.englishcoachai.core.database.entity.ConversationSessionEntity
import com.englishcoachai.core.database.entity.DailyLearningActivityEntity
import com.englishcoachai.core.database.entity.PronunciationAttemptEntity
import com.englishcoachai.core.database.entity.SessionSummaryRow
import com.englishcoachai.core.database.entity.SessionWithMessages
import com.englishcoachai.core.database.entity.UserMistakeEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ActivityDao {
    @Query("SELECT * FROM daily_learning_activity WHERE userId = :userId AND epochDay >= :fromEpochDay ORDER BY epochDay")
    fun observeActivitySince(userId: Long, fromEpochDay: Long): Flow<List<DailyLearningActivityEntity>>

    @Query("SELECT * FROM daily_learning_activity WHERE userId = :userId ORDER BY epochDay")
    fun observeAllActivity(userId: Long): Flow<List<DailyLearningActivityEntity>>

    @Query("SELECT * FROM daily_learning_activity WHERE userId = :userId AND epochDay = :epochDay")
    suspend fun getActivity(userId: Long, epochDay: Long): DailyLearningActivityEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insertActivity(a: DailyLearningActivityEntity): Long
    @Update suspend fun updateActivity(a: DailyLearningActivityEntity)

    /** Ajoute du temps et des compteurs à la journée, en créant la ligne si nécessaire. */
    @Transaction
    suspend fun addActivity(
        userId: Long, epochDay: Long, seconds: Int = 0, lessons: Int = 0, words: Int = 0,
        exercises: Int = 0, conversationSeconds: Int = 0,
    ) {
        val current = getActivity(userId, epochDay) ?: DailyLearningActivityEntity(userId = userId, epochDay = epochDay)
            .let { it.copy(id = insertActivity(it)) }
        updateActivity(
            current.copy(
                secondsSpent = current.secondsSpent + seconds,
                lessonsCompleted = current.lessonsCompleted + lessons,
                wordsReviewed = current.wordsReviewed + words,
                exercisesCompleted = current.exercisesCompleted + exercises,
                conversationSeconds = current.conversationSeconds + conversationSeconds,
            )
        )
    }

    // Conversations
    @Insert suspend fun insertSession(s: ConversationSessionEntity): Long
    @Update suspend fun updateSession(s: ConversationSessionEntity)
    @Insert suspend fun insertMessage(m: ConversationMessageEntity): Long
    @Query("SELECT * FROM conversation_session WHERE id = :id") suspend fun getSession(id: Long): ConversationSessionEntity?
    @Query("SELECT * FROM conversation_session WHERE id = :id") fun observeSession(id: Long): Flow<ConversationSessionEntity?>
    @Query("SELECT * FROM conversation_message WHERE sessionId = :sessionId ORDER BY createdAt, id")
    fun observeMessages(sessionId: Long): Flow<List<ConversationMessageEntity>>
    @Query("SELECT * FROM conversation_message WHERE sessionId = :sessionId ORDER BY createdAt, id")
    suspend fun messages(sessionId: Long): List<ConversationMessageEntity>
    @Query(
        """SELECT s.id, s.mode, s.title, s.startedAt, COUNT(m.id) AS messageCount, p.code AS scenarioCode
           FROM conversation_session s LEFT JOIN conversation_message m ON m.sessionId = s.id
           LEFT JOIN professional_scenario p ON p.id = s.scenarioId
           WHERE s.userId = :userId GROUP BY s.id ORDER BY s.startedAt DESC"""
    )
    fun observeSessionSummaries(userId: Long): Flow<List<SessionSummaryRow>>
    @Transaction @Query("SELECT * FROM conversation_session WHERE userId = :userId ORDER BY startedAt")
    suspend fun allSessionsWithMessages(userId: Long): List<SessionWithMessages>
    @Query("SELECT * FROM conversation_session WHERE userId = :userId AND evaluationJson IS NOT NULL ORDER BY startedAt")
    fun observeEvaluatedSessions(userId: Long): Flow<List<ConversationSessionEntity>>
    @Query("DELETE FROM conversation_session WHERE id = :id") suspend fun deleteSession(id: Long)
    @Query("DELETE FROM conversation_session WHERE userId = :userId") suspend fun deleteAllSessions(userId: Long)
    @Query("SELECT audioPath FROM conversation_message WHERE audioPath IS NOT NULL UNION SELECT audioPath FROM pronunciation_attempt WHERE audioPath IS NOT NULL")
    suspend fun allAudioPaths(): List<String>
    @Query("UPDATE conversation_message SET audioPath = NULL") suspend fun clearMessageAudio()
    @Query("UPDATE pronunciation_attempt SET audioPath = NULL") suspend fun clearPronunciationAudio()

    // Prononciation
    @Insert suspend fun insertPronunciation(a: PronunciationAttemptEntity): Long
    @Query("SELECT * FROM pronunciation_attempt WHERE userId = :userId ORDER BY createdAt DESC")
    suspend fun pronunciationAttempts(userId: Long): List<PronunciationAttemptEntity>
    @Query("SELECT * FROM pronunciation_attempt WHERE userId = :userId ORDER BY createdAt DESC LIMIT :limit")
    fun observePronunciationAttempts(userId: Long, limit: Int): Flow<List<PronunciationAttemptEntity>>

    // Erreurs
    @Query("SELECT * FROM user_mistake WHERE userId = :userId AND original = :original")
    suspend fun findMistake(userId: Long, original: String): UserMistakeEntity?
    @Insert suspend fun insertMistake(m: UserMistakeEntity): Long
    @Update suspend fun updateMistake(m: UserMistakeEntity)
    @Query("SELECT * FROM user_mistake WHERE userId = :userId AND resolved = 0 ORDER BY occurrences DESC, lastSeenAt DESC LIMIT :limit")
    fun observeRecurringMistakes(userId: Long, limit: Int): Flow<List<UserMistakeEntity>>
    @Query("UPDATE user_mistake SET resolved = 1 WHERE userId = :userId AND source = 'EXERCISE' AND sourceId = :exerciseId")
    suspend fun resolveExerciseMistakes(userId: Long, exerciseId: Long)

    @Query("SELECT * FROM user_mistake WHERE userId = :userId ORDER BY lastSeenAt")
    suspend fun allMistakes(userId: Long): List<UserMistakeEntity>

    /** Enregistre une erreur ; une erreur déjà vue incrémente son compteur d'occurrences. */
    @Transaction
    suspend fun recordMistake(m: UserMistakeEntity) {
        val existing = findMistake(m.userId, m.original)
        if (existing == null) insertMistake(m)
        else updateMistake(existing.copy(occurrences = existing.occurrences + 1, lastSeenAt = m.lastSeenAt, resolved = false))
    }
}
