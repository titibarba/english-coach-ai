package com.englishcoachai.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import com.englishcoachai.core.database.entity.GrammarExerciseEntity
import com.englishcoachai.core.database.entity.LessonEntity
import com.englishcoachai.core.database.entity.LessonProgressEntity
import com.englishcoachai.core.database.entity.ListeningExerciseEntity
import com.englishcoachai.core.database.entity.ProfessionalScenarioEntity
import kotlinx.coroutines.flow.Flow

data class TopicCount(val topic: String, val count: Int)

@Dao
interface ContentDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insertScenarios(items: List<ProfessionalScenarioEntity>)
    @Query("SELECT * FROM professional_scenario ORDER BY id") fun observeScenarios(): Flow<List<ProfessionalScenarioEntity>>
    @Query("SELECT * FROM professional_scenario WHERE id = :id") suspend fun getScenario(id: Long): ProfessionalScenarioEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insertGrammar(items: List<GrammarExerciseEntity>)
    @Query("SELECT topic, COUNT(*) AS count FROM grammar_exercise GROUP BY topic ORDER BY MIN(id)")
    fun observeGrammarTopics(): Flow<List<TopicCount>>
    @Query("SELECT * FROM grammar_exercise WHERE topic = :topic ORDER BY id")
    suspend fun grammarByTopic(topic: String): List<GrammarExerciseEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insertListening(items: List<ListeningExerciseEntity>)
    @Query("SELECT * FROM listening_exercise ORDER BY level, speed") fun observeListening(): Flow<List<ListeningExerciseEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insertLessons(items: List<LessonEntity>)
    @Upsert suspend fun upsertProgress(progress: LessonProgressEntity)
    @Query("SELECT * FROM lesson_progress WHERE userId = :userId AND status = 'IN_PROGRESS' ORDER BY startedAt DESC LIMIT 1")
    fun observeInProgress(userId: Long): Flow<LessonProgressEntity?>
    @Query("SELECT COUNT(*) FROM lesson_progress WHERE userId = :userId AND status = 'COMPLETED'")
    fun observeCompletedCount(userId: Long): Flow<Int>
}
