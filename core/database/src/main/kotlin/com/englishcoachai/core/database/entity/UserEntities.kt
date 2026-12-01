package com.englishcoachai.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.englishcoachai.core.model.AssessmentMethod
import com.englishcoachai.core.model.CefrLevel
import com.englishcoachai.core.model.LearningModule
import com.englishcoachai.core.model.Skill

@Entity(tableName = "user_profile")
data class UserProfileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val displayName: String,
    val nativeLanguage: String = "fr-CA",
    val region: String = "Québec, Canada",
    val occupation: String = "",
    val sector: String = "Financement hypothécaire",
    val dailyGoalMinutes: Int = 30,
    val daysPerWeek: Int = 5,
    val createdAt: Long,
    val updatedAt: Long,
)

/** Niveau CECRL par compétence. Une ligne par compétence et par évaluation (historique conservé). */
@Entity(
    tableName = "language_level",
    foreignKeys = [
        ForeignKey(UserProfileEntity::class, ["id"], ["userId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(AssessmentEntity::class, ["id"], ["assessmentId"], onDelete = ForeignKey.SET_NULL),
    ],
    indices = [Index("userId", "skill"), Index("assessmentId")],
)
data class LanguageLevelEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val userId: Long,
    val skill: Skill,
    val level: CefrLevel,
    /** Score normalisé de 0 à 100. */
    val score: Float,
    val assessedAt: Long,
    val assessmentId: Long? = null,
    /** Ajouté en v2 : distingue un niveau mesuré d'une auto-évaluation. */
    @ColumnInfo(defaultValue = "TEST") val method: AssessmentMethod = AssessmentMethod.TEST,
)

@Entity(
    tableName = "learning_goal",
    foreignKeys = [ForeignKey(UserProfileEntity::class, ["id"], ["userId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("userId")],
)
data class LearningGoalEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val userId: Long,
    val title: String,
    val description: String = "",
    val module: LearningModule? = null,
    val targetEpochDay: Long? = null,
    val achieved: Boolean = false,
    val createdAt: Long,
)

@Entity(
    tableName = "learning_plan",
    foreignKeys = [ForeignKey(UserProfileEntity::class, ["id"], ["userId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("userId")],
)
data class LearningPlanEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val userId: Long,
    val startEpochDay: Long,
    val durationWeeks: Int = 12,
    /** ACTIVE, COMPLETED, ARCHIVED */
    val status: String = "ACTIVE",
    /** Paramètres de personnalisation (lacunes ciblées, etc.) en JSON. */
    val personalizationJson: String = "{}",
    val createdAt: Long,
)

@Entity(
    tableName = "assessment",
    foreignKeys = [ForeignKey(UserProfileEntity::class, ["id"], ["userId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("userId", "type")],
)
data class AssessmentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val userId: Long,
    /** PLACEMENT, WEEKLY, MONTHLY, SIMULATION */
    val type: String,
    val startedAt: Long,
    val completedAt: Long? = null,
    /** Résultats détaillés par compétence et par item, en JSON. */
    val resultsJson: String = "{}",
)

@Entity(
    tableName = "daily_learning_activity",
    foreignKeys = [ForeignKey(UserProfileEntity::class, ["id"], ["userId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index(value = ["userId", "epochDay"], unique = true)],
)
data class DailyLearningActivityEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val userId: Long,
    val epochDay: Long,
    val secondsSpent: Int = 0,
    val lessonsCompleted: Int = 0,
    val wordsReviewed: Int = 0,
    val exercisesCompleted: Int = 0,
    val conversationSeconds: Int = 0,
)
