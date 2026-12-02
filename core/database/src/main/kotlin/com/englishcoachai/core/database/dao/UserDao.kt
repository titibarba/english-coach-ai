package com.englishcoachai.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.englishcoachai.core.database.entity.AssessmentEntity
import com.englishcoachai.core.database.entity.LanguageLevelEntity
import com.englishcoachai.core.database.entity.LearningGoalEntity
import com.englishcoachai.core.database.entity.LearningPlanEntity
import com.englishcoachai.core.database.entity.UserProfileEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface UserDao {
    @Query("SELECT * FROM user_profile ORDER BY id LIMIT 1")
    fun observePrimary(): Flow<UserProfileEntity?>

    @Query("SELECT * FROM user_profile ORDER BY id LIMIT 1")
    suspend fun getPrimary(): UserProfileEntity?

    @Insert suspend fun insert(profile: UserProfileEntity): Long
    @Update suspend fun update(profile: UserProfileEntity)

    /** Dernier niveau connu pour chaque compétence. */
    @Query(
        """SELECT l.* FROM language_level l
           INNER JOIN (SELECT skill, MAX(assessedAt) AS latest FROM language_level WHERE userId = :userId GROUP BY skill) m
           ON l.skill = m.skill AND l.assessedAt = m.latest WHERE l.userId = :userId"""
    )
    fun observeLatestLevels(userId: Long): Flow<List<LanguageLevelEntity>>

    @Insert suspend fun insertLevels(levels: List<LanguageLevelEntity>)
    @Insert suspend fun insertAssessment(assessment: AssessmentEntity): Long
    @Query("SELECT * FROM assessment WHERE userId = :userId ORDER BY startedAt DESC")
    fun observeAssessments(userId: Long): Flow<List<AssessmentEntity>>

    @Insert suspend fun insertGoal(goal: LearningGoalEntity): Long
    @Query("SELECT * FROM learning_goal WHERE userId = :userId ORDER BY createdAt")
    fun observeGoals(userId: Long): Flow<List<LearningGoalEntity>>

    @Insert suspend fun insertPlan(plan: LearningPlanEntity): Long
    @Query("SELECT * FROM learning_plan WHERE userId = :userId AND status = 'ACTIVE' ORDER BY createdAt DESC LIMIT 1")
    suspend fun getActivePlan(userId: Long): LearningPlanEntity?
    @Query("SELECT * FROM learning_plan WHERE userId = :userId AND status = 'ACTIVE' ORDER BY createdAt DESC LIMIT 1")
    fun observeActivePlan(userId: Long): Flow<LearningPlanEntity?>

    @Query("SELECT * FROM assessment WHERE userId = :userId AND type = :type AND completedAt IS NOT NULL ORDER BY completedAt DESC LIMIT 1")
    fun observeLatestAssessment(userId: Long, type: String): Flow<AssessmentEntity?>

    @Query("UPDATE learning_plan SET status = 'ARCHIVED' WHERE userId = :userId AND status = 'ACTIVE'")
    suspend fun archiveActivePlans(userId: Long)

    @Query("DELETE FROM learning_goal WHERE userId = :userId")
    suspend fun clearGoals(userId: Long)

    @Insert suspend fun insertGoals(goals: List<LearningGoalEntity>)

    @Transaction
    suspend fun replaceGoals(userId: Long, goals: List<LearningGoalEntity>) {
        clearGoals(userId)
        insertGoals(goals)
    }

    /** Enregistre atomiquement une évaluation, ses niveaux par compétence et le nouveau plan actif. */
    @Transaction
    suspend fun savePlacement(assessment: AssessmentEntity, levels: List<LanguageLevelEntity>, plan: LearningPlanEntity): Long {
        val id = insertAssessment(assessment)
        insertLevels(levels.map { it.copy(assessmentId = id) })
        archiveActivePlans(assessment.userId)
        insertPlan(plan)
        return id
    }
}
