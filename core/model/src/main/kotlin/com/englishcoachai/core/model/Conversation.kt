package com.englishcoachai.core.model

enum class MessageRole { USER, TUTOR, SYSTEM }

data class ConversationMessage(
    val id: Long,
    val sessionId: Long,
    val role: MessageRole,
    val content: String,
    val createdAtMillis: Long,
)

data class ConversationSummary(
    val id: Long,
    val mode: TutorMode,
    val title: String,
    val startedAtMillis: Long,
    val messageCount: Int,
    val scenarioCode: String?,
)
