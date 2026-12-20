package com.rylan.kedu.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface CardDao {
    @Query("DELETE FROM cards")
    suspend fun clearAll()


    @Query("SELECT * FROM cards WHERE isDeleted = 0 ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<Card>>

    @Query("SELECT * FROM cards WHERE isDeleted = 0 AND tagId = :tagId ORDER BY createdAt DESC")
    fun observeByTag(tagId: Long): Flow<List<Card>>

    @Query(
        """
        SELECT * FROM cards
        WHERE isDeleted = 0 AND completed = 0 AND nextReviewAt IS NOT NULL AND nextReviewAt <= :now
        AND EXISTS (SELECT 1 FROM plans p WHERE p.id = cards.planId AND p.paused = 0)
        ORDER BY nextReviewAt ASC
        """,
    )
    fun observeDue(now: Long): Flow<List<Card>>

    @Query("SELECT * FROM cards WHERE isDeleted = 0 AND title LIKE '%' || :kw || '%' ORDER BY createdAt DESC")
    fun search(kw: String): Flow<List<Card>>

    @Query("SELECT * FROM cards WHERE id = :id")
    suspend fun getById(id: Long): Card?

    @Query("SELECT * FROM cards WHERE id = :id")
    fun observeById(id: Long): Flow<Card?>

    @Query("SELECT COUNT(*) FROM cards WHERE isDeleted = 0")
    fun observeCount(): Flow<Int>

    @Query(
        """
        SELECT COUNT(*) FROM cards
        WHERE isDeleted = 0 AND completed = 0 AND nextReviewAt IS NOT NULL AND nextReviewAt <= :now
        AND EXISTS (SELECT 1 FROM plans p WHERE p.id = cards.planId AND p.paused = 0)
        """,
    )
    fun observeDueCount(now: Long): Flow<Int>

    /** 通知里用，一次性取值 */
    @Query(
        """
        SELECT COUNT(*) FROM cards
        WHERE isDeleted = 0 AND completed = 0 AND nextReviewAt IS NOT NULL AND nextReviewAt <= :now
        AND EXISTS (SELECT 1 FROM plans p WHERE p.id = cards.planId AND p.paused = 0)
        """,
    )
    suspend fun countDueOnce(now: Long): Int

    @Insert
    suspend fun insert(card: Card): Long

    @Update
    suspend fun update(card: Card)

    @Query(
        """
        UPDATE cards SET
            currentStage = :stage,
            nextReviewAt = :next,
            completed = CASE WHEN :next IS NULL THEN 1 ELSE 0 END,
            reviewCount = reviewCount + 1,
            lastReviewedAt = :now
        WHERE id = :id
        """,
    )
    suspend fun applyReview(id: Long, stage: Int, next: Long?, now: Long)

    @Query("UPDATE cards SET isDeleted = 1 WHERE id = :id")
    suspend fun softDelete(id: Long)

    @Query("UPDATE cards SET isDeleted = 0 WHERE id = :id")
    suspend fun restore(id: Long)

    @Query("SELECT * FROM cards WHERE isDeleted = 1 ORDER BY createdAt DESC")
    fun observeTrash(): Flow<List<Card>>

    @Query("DELETE FROM cards WHERE id = :id")
    suspend fun hardDelete(id: Long)

    @Query("UPDATE cards SET isFavorite = :fav, mark = CASE WHEN :fav THEN 5 ELSE 0 END WHERE id = :id")
    suspend fun setFavorite(id: Long, fav: Boolean)

    @Query("SELECT * FROM cards WHERE isDeleted = 0")
    suspend fun getAllOnce(): List<Card>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(cards: List<Card>)
}

data class LibraryBlock(
    @androidx.room.Embedded val block: Block,
    @androidx.room.Relation(parentColumn = "id", entityColumn = "blockId") val masks: List<Cloze>
)

@Dao
interface BlockDao {
    @Transaction
    @Query("SELECT * FROM blocks WHERE cardId IN (SELECT id FROM cards WHERE isDeleted = 0) ORDER BY orderIndex, id")
    fun library(): Flow<List<LibraryBlock>>

    @Query("SELECT content FROM blocks WHERE type IN ('IMAGE','PDF','ATTACHMENT','SCAN')")
    suspend fun pictures(): List<String>

    @Query("SELECT * FROM blocks WHERE id = :id")
    suspend fun find(id: Long): Block?


    @Query("SELECT * FROM blocks WHERE cardId = :cardId ORDER BY orderIndex ASC")
    fun observeByCard(cardId: Long): Flow<List<Block>>

    @Query("SELECT * FROM blocks WHERE cardId = :cardId ORDER BY orderIndex ASC")
    suspend fun getByCard(cardId: Long): List<Block>

    @Insert
    suspend fun insert(block: Block): Long

    @Insert
    suspend fun insertAll(blocks: List<Block>)

    @Update
    suspend fun update(block: Block)

    @Query("DELETE FROM blocks WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM blocks WHERE cardId = :cardId")
    suspend fun deleteByCard(cardId: Long)

    @Query("SELECT COALESCE(MAX(orderIndex), -1) FROM blocks WHERE cardId = :cardId")
    suspend fun maxOrder(cardId: Long): Int
}

@Dao
interface ClozeDao {


    @Query("SELECT * FROM clozes WHERE blockId = :blockId ORDER BY startIndex ASC")
    suspend fun getByBlock(blockId: Long): List<Cloze>

    @Query(
        """
        SELECT c.* FROM clozes c
        INNER JOIN blocks b ON c.blockId = b.id
        WHERE b.cardId = :cardId
        ORDER BY c.blockId, c.startIndex
        """,
    )
    suspend fun getByCard(cardId: Long): List<Cloze>

    @Query(
        """
        SELECT c.* FROM clozes c
        INNER JOIN blocks b ON c.blockId = b.id
        WHERE b.cardId = :cardId
        ORDER BY c.blockId, c.startIndex
        """,
    )
    fun observeByCard(cardId: Long): Flow<List<Cloze>>

    @Insert
    suspend fun insert(cloze: Cloze): Long

    @Query("DELETE FROM clozes WHERE blockId = :blockId")
    suspend fun deleteByBlock(blockId: Long)

    @Query("DELETE FROM clozes WHERE id = :id")
    suspend fun delete(id: Long)

    @Insert
    suspend fun insertAll(clozes: List<Cloze>)
}

@Dao
interface TagDao {
    @Query("DELETE FROM tags")
    suspend fun clearAll()


    @Query("SELECT * FROM tags ORDER BY createdAt ASC")
    fun observeAll(): Flow<List<Tag>>

    @Query("SELECT * FROM tags ORDER BY createdAt ASC")
    suspend fun getAllOnce(): List<Tag>

    @Query("SELECT * FROM tags WHERE id = :id")
    suspend fun getById(id: Long): Tag?

    @Insert
    suspend fun insert(tag: Tag): Long

    @Update
    suspend fun update(tag: Tag)

    @Query("DELETE FROM tags WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT COUNT(*) FROM cards WHERE tagId = :tagId AND isDeleted = 0")
    fun observeCardCount(tagId: Long): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(tags: List<Tag>)
}

@Dao
interface PlanDao {
    @Query("DELETE FROM plans")
    suspend fun clearAll()


    @Query("SELECT * FROM plans ORDER BY createdAt ASC")
    fun observeAll(): Flow<List<Plan>>

    @Query("SELECT * FROM plans ORDER BY createdAt ASC")
    suspend fun getAllOnce(): List<Plan>

    @Query("SELECT * FROM plans WHERE id = :id")
    suspend fun getById(id: Long): Plan?

    @Query("SELECT * FROM plans WHERE isDefault = 1 LIMIT 1")
    suspend fun getDefault(): Plan?

    @Insert
    suspend fun insert(plan: Plan): Long

    @Update
    suspend fun update(plan: Plan)

    @Query("DELETE FROM plans WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("UPDATE plans SET isDefault = 0")
    suspend fun clearDefault()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(plans: List<Plan>)
}

data class DailyReviews(val dayKey: Int, val times: Int)

@Dao
interface ReviewLogDao {
    @Query("SELECT * FROM review_logs ORDER BY reviewedAt DESC")
    fun history(): Flow<List<ReviewLog>>

    @Query("SELECT dayKey, COUNT(*) AS times FROM review_logs WHERE rating != 'VIEW' GROUP BY dayKey ORDER BY dayKey")
    fun daily(): Flow<List<DailyReviews>>

    @Query("DELETE FROM review_logs WHERE cardId = :id")
    suspend fun forget(id: Long)


    @Insert
    suspend fun insert(log: ReviewLog)

    /** 所有有复习记录的日期（去重后按天），用于算连续天数 */
    @Query("SELECT DISTINCT dayKey FROM review_logs WHERE rating != 'VIEW' ORDER BY dayKey DESC")
    fun observeDayKeys(): Flow<List<Int>>

    @Query("SELECT DISTINCT dayKey FROM review_logs WHERE rating != 'VIEW' ORDER BY dayKey DESC")
    suspend fun allDayKeysOnce(): List<Int>

    /** 今日已复习的卡片数（按卡片去重，同一张卡评两次只算一张） */
    @Query("SELECT COUNT(DISTINCT cardId) FROM review_logs WHERE rating != 'VIEW' AND dayKey = :dayKey")
    fun observeTodayReviewed(dayKey: Int): Flow<Int>

    @Query("SELECT COUNT(*) FROM review_logs WHERE rating != 'VIEW'")
    fun observeTotalReviews(): Flow<Int>

    @Query("SELECT * FROM review_logs ORDER BY reviewedAt ASC")
    suspend fun getAllOnce(): List<ReviewLog>

    @Query("DELETE FROM review_logs")
    suspend fun clearAll()
}
