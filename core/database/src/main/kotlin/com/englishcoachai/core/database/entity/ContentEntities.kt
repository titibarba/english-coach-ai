package com.englishcoachai.core.database.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.englishcoachai.core.model.CefrLevel
import com.englishcoachai.core.model.LearningModule
import com.englishcoachai.core.model.MistakeCategory
import com.englishcoachai.core.model.TutorMode
import com.englishcoachai.core.model.VocabularyCategory

@Entity(
    tableName = "lesson",
    foreignKeys = [ForeignKey(LearningPlanEntity::class, ["id"], ["planId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("planId"), Index("weekNumber", "dayNumber"), Index(value = ["code"], unique = true)],
)
data class LessonEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val code: String,
    val planId: Long? = null,
    val module: LearningModule,
    val title: String,
    val description: String,
    val weekNumber: Int,
    val dayNumber: Int,
    val targetLevel: CefrLevel,
    val durationMinutes: Int,
    /** Étapes de la leçon (segments, références aux exercices) en JSON. */
    val contentJson: String = "[]",
)

@Entity(
    tableName = "lesson_progress",
    foreignKeys = [
        ForeignKey(LessonEntity::class, ["id"], ["lessonId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(UserProfileEntity::class, ["id"], ["userId"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index(value = ["lessonId", "userId"], unique = true), Index("userId")],
)
data class LessonProgressEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val lessonId: Long,
    val userId: Long,
    /** NOT_STARTED, IN_PROGRESS, COMPLETED */
    val status: String,
    /** Étape courante : permet de reprendre un cours interrompu. */
    val currentStepIndex: Int = 0,
    val elapsedSeconds: Int = 0,
    val score: Float? = null,
    val startedAt: Long? = null,
    val completedAt: Long? = null,
)

@Entity(
    tableName = "vocabulary_item",
    indices = [Index(value = ["term"], unique = true), Index("category"), Index("nextReviewAt")],
)
data class VocabularyItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val term: String,
    val translationFr: String,
    val definition: String,
    val ipa: String,
    /** URI d'un fichier audio local ; null = synthèse vocale de l'appareil. */
    val audioUri: String? = null,
    val example: String,
    val exampleFr: String = "",
    val level: CefrLevel,
    val category: VocabularyCategory,
    val isCustom: Boolean = false,
    // État de répétition espacée (SM-2)
    val easeFactor: Double = 2.5,
    val intervalDays: Int = 0,
    val repetitions: Int = 0,
    val lapses: Int = 0,
    val nextReviewAt: Long? = null,
    val lastReviewedAt: Long? = null,
)

/** Journal de chaque révision (statistiques et analyse de la difficulté). */
@Entity(
    tableName = "vocabulary_review",
    foreignKeys = [ForeignKey(VocabularyItemEntity::class, ["id"], ["vocabularyId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("vocabularyId"), Index("reviewedAt")],
)
data class VocabularyReviewEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val vocabularyId: Long,
    val reviewedAt: Long,
    val quality: Int,
    val intervalAfter: Int,
    val easeAfter: Double,
)

@Entity(tableName = "vocabulary_list", indices = [Index(value = ["name"], unique = true)])
data class VocabularyListEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val isSystem: Boolean = false,
    val createdAt: Long,
)

@Entity(
    tableName = "vocabulary_list_item",
    primaryKeys = ["listId", "vocabularyId"],
    foreignKeys = [
        ForeignKey(VocabularyListEntity::class, ["id"], ["listId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(VocabularyItemEntity::class, ["id"], ["vocabularyId"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("vocabularyId")],
)
data class VocabularyListItemCrossRef(val listId: Long, val vocabularyId: Long)

@Entity(tableName = "grammar_exercise", indices = [Index(value = ["code"], unique = true), Index("topic")])
data class GrammarExerciseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val code: String,
    val topic: String,
    val level: CefrLevel,
    /** MULTIPLE_CHOICE, FILL_BLANK, REORDER, CORRECT_SENTENCE */
    val type: String,
    val prompt: String,
    val optionsJson: String = "[]",
    val answer: String,
    val explanationFr: String,
)

@Entity(tableName = "listening_exercise", indices = [Index(value = ["code"], unique = true), Index("level")])
data class ListeningExerciseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val code: String,
    val title: String,
    val transcript: String,
    /** null = rendu par synthèse vocale à partir de la transcription. */
    val audioUri: String? = null,
    /** SLOW, NORMAL, FAST */
    val speed: String,
    val accent: String,
    val level: CefrLevel,
    val module: LearningModule,
    val questionsJson: String = "[]",
)

@Entity(tableName = "professional_scenario", indices = [Index(value = ["code"], unique = true)])
data class ProfessionalScenarioEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val code: String,
    val title: String,
    val description: String,
    val userGoal: String,
    /** Consigne de jeu de rôle transmise au professeur IA (sans données personnelles). */
    val rolePlayBrief: String,
    val mode: TutorMode,
    val minLevel: CefrLevel,
    val evaluationCriteriaJson: String = "[]",
)

@Entity(
    tableName = "user_mistake",
    foreignKeys = [ForeignKey(UserProfileEntity::class, ["id"], ["userId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("userId", "category"), Index(value = ["userId", "original"], unique = true)],
)
data class UserMistakeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val userId: Long,
    val category: MistakeCategory,
    val original: String,
    val corrected: String,
    val explanationFr: String,
    val naturalAlternative: String? = null,
    val practiceSentence: String? = null,
    /** CONVERSATION, EXERCISE, PRONUNCIATION, ASSESSMENT */
    val source: String,
    val sourceId: Long? = null,
    val occurrences: Int = 1,
    val createdAt: Long,
    val lastSeenAt: Long,
    val resolved: Boolean = false,
)
