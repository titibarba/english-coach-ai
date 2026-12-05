package com.englishcoachai.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.englishcoachai.core.database.entity.VocabularyItemEntity
import com.englishcoachai.core.database.entity.VocabularyListEntity
import com.englishcoachai.core.database.entity.VocabularyListItemCrossRef
import com.englishcoachai.core.database.entity.VocabularyListWithItems
import com.englishcoachai.core.database.entity.VocabularyReviewEntity
import com.englishcoachai.core.model.VocabularyCategory
import kotlinx.coroutines.flow.Flow

@Dao
interface VocabularyDao {
    @Query(
        """SELECT * FROM vocabulary_item
           WHERE (:category IS NULL OR category = :category)
           AND (:query = '' OR term LIKE '%' || :query || '%' OR translationFr LIKE '%' || :query || '%')
           ORDER BY term COLLATE NOCASE"""
    )
    fun observe(category: VocabularyCategory?, query: String): Flow<List<VocabularyItemEntity>>

    @Query("SELECT * FROM vocabulary_item WHERE id = :id")
    suspend fun get(id: Long): VocabularyItemEntity?

    /** Éléments dus : jamais vus ou date de révision dépassée. Les plus en retard d'abord. */
    @Query(
        """SELECT * FROM vocabulary_item WHERE (nextReviewAt IS NULL OR nextReviewAt <= :now)
           AND (:category IS NULL OR category = :category)
           ORDER BY CASE WHEN nextReviewAt IS NULL THEN 1 ELSE 0 END, nextReviewAt, easeFactor LIMIT :limit"""
    )
    suspend fun due(now: Long, limit: Int, category: VocabularyCategory?): List<VocabularyItemEntity>

    @Query("SELECT COUNT(*) FROM vocabulary_item WHERE nextReviewAt IS NOT NULL AND nextReviewAt <= :now")
    fun observeOverdueCount(now: Long): Flow<Int>

    @Query("SELECT COUNT(*) FROM vocabulary_item WHERE repetitions >= 1")
    fun observeLearnedCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM vocabulary_item WHERE intervalDays >= :masteredInterval")
    fun observeMasteredCount(masteredInterval: Int = 21): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(items: List<VocabularyItemEntity>): List<Long>

    @Insert suspend fun insert(item: VocabularyItemEntity): Long
    @Update suspend fun update(item: VocabularyItemEntity)
    @Insert suspend fun insertReview(review: VocabularyReviewEntity): Long

    @Transaction
    suspend fun applyReview(item: VocabularyItemEntity, review: VocabularyReviewEntity) {
        update(item)
        insertReview(review)
    }

    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insertList(list: VocabularyListEntity): Long
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun addToList(ref: VocabularyListItemCrossRef)
    @Query("DELETE FROM vocabulary_list_item WHERE listId = :listId AND vocabularyId = :vocabularyId")
    suspend fun removeFromList(listId: Long, vocabularyId: Long)
    @Query("SELECT * FROM vocabulary_list WHERE name = :name") suspend fun getListByName(name: String): VocabularyListEntity?
    @Query("SELECT * FROM vocabulary_item WHERE term = :term COLLATE NOCASE") suspend fun getByTerm(term: String): VocabularyItemEntity?
    @Query("DELETE FROM vocabulary_list WHERE id = :id AND isSystem = 0") suspend fun deleteList(id: Long)
    @Query("""SELECT v.* FROM vocabulary_item v INNER JOIN vocabulary_list_item l ON l.vocabularyId = v.id
              WHERE l.listId = :listId AND (v.nextReviewAt IS NULL OR v.nextReviewAt <= :now)
              ORDER BY CASE WHEN v.nextReviewAt IS NULL THEN 1 ELSE 0 END, v.nextReviewAt, v.easeFactor LIMIT :limit""")
    suspend fun dueInList(listId: Long, now: Long, limit: Int): List<VocabularyItemEntity>
    @Transaction @Query("SELECT * FROM vocabulary_list ORDER BY isSystem DESC, name")
    fun observeLists(): Flow<List<VocabularyListWithItems>>
}
