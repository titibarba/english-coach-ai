package com.englishcoachai.core.data

import com.englishcoachai.core.common.AppClock
import com.englishcoachai.core.database.dao.ActivityDao
import com.englishcoachai.core.database.dao.VocabularyDao
import com.englishcoachai.core.database.entity.VocabularyReviewEntity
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
