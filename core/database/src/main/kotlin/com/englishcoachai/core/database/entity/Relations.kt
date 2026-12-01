package com.englishcoachai.core.database.entity

import androidx.room.Embedded
import androidx.room.Junction
import androidx.room.Relation

data class SessionWithMessages(
    @Embedded val session: ConversationSessionEntity,
    @Relation(parentColumn = "id", entityColumn = "sessionId") val messages: List<ConversationMessageEntity>,
)

data class VocabularyListWithItems(
    @Embedded val list: VocabularyListEntity,
    @Relation(
        parentColumn = "id", entityColumn = "id",
        associateBy = Junction(VocabularyListItemCrossRef::class, parentColumn = "listId", entityColumn = "vocabularyId"),
    ) val items: List<VocabularyItemEntity>,
)

data class SessionSummaryRow(
    val id: Long,
    val mode: com.englishcoachai.core.model.TutorMode,
    val title: String,
    val startedAt: Long,
    val messageCount: Int,
    val scenarioCode: String?,
)
