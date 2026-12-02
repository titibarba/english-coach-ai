package com.englishcoachai.core.database.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.englishcoachai.core.model.MessageRole
import com.englishcoachai.core.model.TutorMode

@Entity(
    tableName = "conversation_session",
    foreignKeys = [
        ForeignKey(UserProfileEntity::class, ["id"], ["userId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(ProfessionalScenarioEntity::class, ["id"], ["scenarioId"], onDelete = ForeignKey.SET_NULL),
    ],
    indices = [Index("userId", "startedAt"), Index("scenarioId")],
)
data class ConversationSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val userId: Long,
    val mode: TutorMode,
    val title: String,
    val scenarioId: Long? = null,
    val startedAt: Long,
    val endedAt: Long? = null,
    /** Évaluation de fin de séance (fluidité, vocabulaire, grammaire...) en JSON. */
    val evaluationJson: String? = null,
)

@Entity(
    tableName = "conversation_message",
    foreignKeys = [ForeignKey(ConversationSessionEntity::class, ["id"], ["sessionId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("sessionId", "createdAt")],
)
data class ConversationMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: Long,
    val role: MessageRole,
    val content: String,
    val createdAt: Long,
    val audioPath: String? = null,
    val isVoice: Boolean = false,
)

@Entity(
    tableName = "pronunciation_attempt",
    foreignKeys = [ForeignKey(UserProfileEntity::class, ["id"], ["userId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("userId", "createdAt")],
)
data class PronunciationAttemptEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val userId: Long,
    val targetText: String,
    val transcript: String,
    val audioPath: String? = null,
    /** Proportion de mots cibles retrouvés dans la transcription (qualité de transcription, pas un score d'accent). */
    val wordMatchRatio: Float,
    val missedWordsJson: String = "[]",
    /** Confiance renvoyée par le moteur, si disponible. */
    val recognizerConfidence: Float? = null,
    val createdAt: Long,
    // Ajoutés en v3 : mesures de fluidité calculées sur l'enregistrement (null si non mesurables).
    val durationMs: Long? = null,
    val wordsPerMinute: Float? = null,
    val pauseCount: Int? = null,
    val drillCode: String? = null,
)
