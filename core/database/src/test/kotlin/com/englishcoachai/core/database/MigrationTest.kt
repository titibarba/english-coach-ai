package com.englishcoachai.core.database

import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import com.englishcoachai.core.model.AssessmentMethod
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class MigrationTest {
    private val name = "migration-test.db"

    @get:Rule
    val helper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), EnglishCoachDatabase::class.java)

    @Test fun migrate1To2KeepsLearningHistory() {
        helper.createDatabase(name, 1).apply {
            execSQL("INSERT INTO user_profile (id, displayName, nativeLanguage, region, occupation, sector, dailyGoalMinutes, daysPerWeek, createdAt, updatedAt) VALUES (1, 'T', 'fr-CA', 'QC', '', '', 30, 5, 0, 0)")
            execSQL("INSERT INTO language_level (userId, skill, level, score, assessedAt, assessmentId) VALUES (1, 'GRAMMAR', 'B1', 60.0, 10, NULL)")
            execSQL("INSERT INTO vocabulary_item (term, translationFr, definition, ipa, example, exampleFr, level, category, isCustom, easeFactor, intervalDays, repetitions, lapses) VALUES ('Equity', 'Valeur', 'd', '/x/', 'e', '', 'B2', 'FINANCE', 0, 2.6, 15, 3, 0)")
            close()
        }
        helper.runMigrationsAndValidate(name, 2, true, Migrations.MIGRATION_1_2).close()

        val db = Room.databaseBuilder(ApplicationProvider.getApplicationContext(), EnglishCoachDatabase::class.java, name)
            .addMigrations(*Migrations.ALL).allowMainThreadQueries().build()
        runBlocking {
            val level = db.userDao().observeLatestLevels(1).first().single()
            assertEquals(AssessmentMethod.TEST, level.method)
            assertEquals(15, db.vocabularyDao().observe(null, "").first().single().intervalDays)
        }
        db.close()
    }

    @Test fun migrate2To3KeepsPronunciationAttempts() {
        helper.createDatabase(name, 2).apply {
            execSQL("INSERT INTO user_profile (id, displayName, nativeLanguage, region, occupation, sector, dailyGoalMinutes, daysPerWeek, createdAt, updatedAt) VALUES (1, 'T', 'fr-CA', 'QC', '', '', 30, 5, 0, 0)")
            execSQL("INSERT INTO pronunciation_attempt (userId, targetText, transcript, audioPath, wordMatchRatio, missedWordsJson, recognizerConfidence, createdAt) VALUES (1, 'Hello', 'hello', NULL, 1.0, '[]', NULL, 5)")
            close()
        }
        helper.runMigrationsAndValidate(name, 3, true, Migrations.MIGRATION_2_3).close()
        val db = Room.databaseBuilder(ApplicationProvider.getApplicationContext(), EnglishCoachDatabase::class.java, name)
            .addMigrations(*Migrations.ALL).allowMainThreadQueries().build()
        runBlocking {
            val a = db.activityDao().pronunciationAttempts(1).single()
            assertEquals("Hello", a.targetText)
            assertEquals(null, a.wordsPerMinute)
        }
        db.close()
    }

    @Test fun everyVersionHasAMigrationPath() {
        // Garde-fou : toute montée de VERSION doit fournir une migration depuis chaque version précédente.
        val covered = Migrations.ALL.map { it.startVersion to it.endVersion }.toSet()
        (1 until EnglishCoachDatabase.VERSION).forEach { v -> assert((v to v + 1) in covered) { "Migration $v → ${v + 1} manquante" } }
    }
}
