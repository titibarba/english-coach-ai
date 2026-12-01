package com.englishcoachai.core.data

import com.englishcoachai.core.database.entity.ConversationMessageEntity
import com.englishcoachai.core.database.entity.DailyLearningActivityEntity
import com.englishcoachai.core.database.entity.ProfessionalScenarioEntity
import com.englishcoachai.core.database.entity.SessionSummaryRow
import com.englishcoachai.core.database.entity.UserMistakeEntity
import com.englishcoachai.core.database.entity.UserProfileEntity
import com.englishcoachai.core.database.entity.VocabularyItemEntity
import com.englishcoachai.core.model.ConversationMessage
import com.englishcoachai.core.model.ConversationSummary
import com.englishcoachai.core.model.DailyActivity
import com.englishcoachai.core.model.ProfessionalScenario
import com.englishcoachai.core.model.UserMistake
import com.englishcoachai.core.model.UserProfile
import com.englishcoachai.core.model.VocabularyItem

internal fun UserProfileEntity.toModel() = UserProfile(id, displayName, occupation, region, dailyGoalMinutes, daysPerWeek)

internal fun VocabularyItemEntity.toModel() = VocabularyItem(
    id, term, translationFr, definition, ipa, example, level, category,
    easeFactor, intervalDays, repetitions, nextReviewAt, lastReviewedAt,
)

internal fun ProfessionalScenarioEntity.toModel() = ProfessionalScenario(id, code, title, description, userGoal, mode, minLevel)

internal fun UserMistakeEntity.toModel() =
    UserMistake(id, category, original, corrected, explanationFr, naturalAlternative, practiceSentence, occurrences, lastSeenAt)

internal fun ConversationMessageEntity.toModel() = ConversationMessage(id, sessionId, role, content, createdAt)

internal fun SessionSummaryRow.toModel() = ConversationSummary(id, mode, title, startedAt, messageCount, scenarioCode)

internal fun DailyLearningActivityEntity.toModel() =
    DailyActivity(epochDay, secondsSpent, lessonsCompleted, wordsReviewed, conversationSeconds)
