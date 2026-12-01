package com.englishcoachai.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.englishcoachai.core.database.dao.ActivityDao
import com.englishcoachai.core.database.dao.ContentDao
import com.englishcoachai.core.database.dao.UserDao
import com.englishcoachai.core.database.dao.VocabularyDao
import com.englishcoachai.core.database.entity.AssessmentEntity
import com.englishcoachai.core.database.entity.ConversationMessageEntity
import com.englishcoachai.core.database.entity.ConversationSessionEntity
import com.englishcoachai.core.database.entity.DailyLearningActivityEntity
import com.englishcoachai.core.database.entity.GrammarExerciseEntity
import com.englishcoachai.core.database.entity.LanguageLevelEntity
import com.englishcoachai.core.database.entity.LearningGoalEntity
import com.englishcoachai.core.database.entity.LearningPlanEntity
import com.englishcoachai.core.database.entity.LessonEntity
import com.englishcoachai.core.database.entity.LessonProgressEntity
import com.englishcoachai.core.database.entity.ListeningExerciseEntity
import com.englishcoachai.core.database.entity.ProfessionalScenarioEntity
import com.englishcoachai.core.database.entity.PronunciationAttemptEntity
import com.englishcoachai.core.database.entity.UserMistakeEntity
import com.englishcoachai.core.database.entity.UserProfileEntity
import com.englishcoachai.core.database.entity.VocabularyItemEntity
import com.englishcoachai.core.database.entity.VocabularyListEntity
import com.englishcoachai.core.database.entity.VocabularyListItemCrossRef
import com.englishcoachai.core.database.entity.VocabularyReviewEntity

@Database(
    version = EnglishCoachDatabase.VERSION,
    exportSchema = true,
    entities = [
        UserProfileEntity::class, LanguageLevelEntity::class, LearningGoalEntity::class, LearningPlanEntity::class,
        LessonEntity::class, LessonProgressEntity::class, VocabularyItemEntity::class, VocabularyReviewEntity::class,
        VocabularyListEntity::class, VocabularyListItemCrossRef::class, GrammarExerciseEntity::class,
        ConversationSessionEntity::class, ConversationMessageEntity::class, PronunciationAttemptEntity::class,
        ListeningExerciseEntity::class, AssessmentEntity::class, UserMistakeEntity::class,
        ProfessionalScenarioEntity::class, DailyLearningActivityEntity::class,
    ],
)
abstract class EnglishCoachDatabase : RoomDatabase() {
    abstract fun userDao(): UserDao
    abstract fun vocabularyDao(): VocabularyDao
    abstract fun contentDao(): ContentDao
    abstract fun activityDao(): ActivityDao

    companion object {
        const val VERSION = 2
        const val NAME = "english_coach.db"
    }
}

/**
 * Migrations explicites. Règle du projet : chaque montée de VERSION ajoute ici une Migration
 * (ou une AutoMigration) ET un test de migration utilisant le schéma exporté dans /schemas.
 * Aucune migration destructive n'est autorisée : l'historique pédagogique doit être conservé.
 */
object Migrations {
    /** v1 → v2 : méthode d'évaluation des niveaux. Les niveaux existants proviennent de tests. */
    val MIGRATION_1_2 = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE language_level ADD COLUMN method TEXT NOT NULL DEFAULT 'TEST'")
        }
    }

    val ALL: Array<Migration> = arrayOf(MIGRATION_1_2)
}
