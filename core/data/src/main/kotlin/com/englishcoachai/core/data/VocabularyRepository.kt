package com.englishcoachai.core.data

import com.englishcoachai.core.common.AppClock
import com.englishcoachai.core.database.dao.ActivityDao
import com.englishcoachai.core.database.dao.VocabularyDao
import com.englishcoachai.core.database.entity.VocabularyReviewEntity
import com.englishcoachai.core.database.entity.VocabularyItemEntity
import com.englishcoachai.core.database.entity.VocabularyListEntity
import com.englishcoachai.core.database.entity.VocabularyListItemCrossRef
import com.englishcoachai.core.model.CefrLevel
import com.englishcoachai.core.model.VocabularyList
import com.englishcoachai.core.model.VocabularyCategory
import com.englishcoachai.core.model.VocabularyItem
import com.englishcoachai.core.pedagogy.RecallQuality
import com.englishcoachai.core.pedagogy.Sm2Scheduler
import com.englishcoachai.core.pedagogy.SrsState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class VocabularyRepository @Inject constructor(
    private val dao: VocabularyDao,
    private val activityDao: ActivityDao,
    private val users: UserRepository,
    private val clock: AppClock,
) {
    fun observe(category: VocabularyCategory?, query: String = ""): Flow<List<VocabularyItem>> =
        dao.observe(category, query.trim()).map { list -> list.map { it.toModel() } }

    fun observeLearnedCount(): Flow<Int> = dao.observeLearnedCount()
    fun observeMasteredCount(): Flow<Int> = dao.observeMasteredCount()
    fun observeOverdueCount(): Flow<Int> = dao.observeOverdueCount(clock.nowMillis())

    suspend fun get(id: Long): VocabularyItem? = dao.get(id)?.toModel()

    val lists: Flow<List<VocabularyList>> = dao.observeLists().map { l ->
        l.map { VocabularyList(it.list.id, it.list.name, it.list.isSystem, it.items.map { v -> v.toModel() }.sortedBy { v -> v.term.lowercase() }) }
    }

    /** Crée une liste personnalisée (nom unique) ; retourne son identifiant. */
    suspend fun createList(name: String): Long {
        val n = name.trim().take(60)
        require(n.isNotEmpty()) { "Nom de liste vide" }
        dao.getListByName(n)?.let { return it.id }
        return dao.insertList(VocabularyListEntity(name = n, createdAt = clock.nowMillis()))
    }

    suspend fun deleteList(id: Long) = dao.deleteList(id)
    suspend fun addToList(listId: Long, wordId: Long) = dao.addToList(VocabularyListItemCrossRef(listId, wordId))
    suspend fun removeFromList(listId: Long, wordId: Long) = dao.removeFromList(listId, wordId)

    /**
     * Ajoute un mot ou une expression personnelle (révisé ensuite par répétition espacée).
     * Si le terme existe déjà, il est réutilisé plutôt que dupliqué.
     */
    suspend fun addCustomWord(term: String, translationFr: String, definition: String, example: String, listId: Long?): Long {
        val t = term.trim(); val tr = translationFr.trim()
        require(t.isNotEmpty() && tr.isNotEmpty()) { "Le terme et sa traduction sont obligatoires" }
        val id = dao.getByTerm(t)?.id ?: dao.insert(
            VocabularyItemEntity(
                term = t.take(80), translationFr = tr.take(120), definition = definition.trim().take(300), ipa = "",
                example = example.trim().take(300), level = CefrLevel.B1, category = VocabularyCategory.CUSTOM, isCustom = true,
            )
        )
        listId?.let { addToList(it, id) }
        return id
    }

    suspend fun reviewQueueForList(listId: Long, limit: Int = 20): List<VocabularyItem> =
        dao.dueInList(listId, clock.nowMillis(), limit).map { it.toModel() }

    /** File de révision : éléments en retard d'abord, puis nouveaux éléments, limitée par séance. */
    suspend fun reviewQueue(limit: Int = 20, category: VocabularyCategory? = null): List<VocabularyItem> =
        dao.due(clock.nowMillis(), limit, category).map { it.toModel() }

    suspend fun review(itemId: Long, quality: RecallQuality) {
        val item = dao.get(itemId) ?: return
        val now = clock.nowMillis()
        val result = Sm2Scheduler.review(SrsState(item.easeFactor, item.intervalDays, item.repetitions), quality.value, now)
        val lapsed = quality.value < 3 && item.repetitions > 0
        dao.applyReview(
            item.copy(
                easeFactor = result.state.easeFactor, intervalDays = result.state.intervalDays,
                repetitions = result.state.repetitions, nextReviewAt = result.nextReviewAtMillis,
                lastReviewedAt = now, lapses = item.lapses + if (lapsed) 1 else 0,
            ),
            VocabularyReviewEntity(
                vocabularyId = itemId, reviewedAt = now, quality = quality.value,
                intervalAfter = result.state.intervalDays, easeAfter = result.state.easeFactor,
            ),
        )
        activityDao.addActivity(users.ensureProfileId(), clock.todayEpochDay(), seconds = SECONDS_PER_CARD, words = 1)
    }

    private companion object { const val SECONDS_PER_CARD = 10 }
}
