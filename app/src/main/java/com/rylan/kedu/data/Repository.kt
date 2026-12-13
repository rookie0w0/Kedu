package com.rylan.kedu.data

import android.content.Context
import androidx.room.withTransaction
import com.rylan.kedu.domain.TextEdit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

/** 卡片 + 它的块和挖空，界面上一次性要用到的完整数据 */
data class CardDetail(
    val card: Card,
    val blocks: List<Block>,
    val clozes: List<Cloze>,
    val plan: Plan?,
    val tag: Tag?,
) {
    fun clozesOf(blockId: Long): List<Cloze> = clozes.filter { it.blockId == blockId }
}

/** 统一的数据入口 */
class KeduRepository(private val db: KeduDatabase) {

    private val cardDao = db.cardDao()
    private val blockDao = db.blockDao()
    private val clozeDao = db.clozeDao()
    private val tagDao = db.tagDao()
    private val planDao = db.planDao()

    // ---------- 卡片 ----------

    fun observeAllCards(): Flow<List<Card>> = cardDao.observeAll()

    fun observeCardsByTag(tagId: Long): Flow<List<Card>> = cardDao.observeByTag(tagId)

    fun observeDueCards(now: Long): Flow<List<Card>> = cardDao.observeDue(now)

    fun observeDueCount(now: Long): Flow<Int> = cardDao.observeDueCount(now)

    fun observeTotalCount(): Flow<Int> = cardDao.observeCount()

    fun searchCards(keyword: String): Flow<List<Card>> = cardDao.search(keyword)

    fun observeTrash(): Flow<List<Card>> = cardDao.observeTrash()

    suspend fun getCard(id: Long): Card? = cardDao.getById(id)

    suspend fun createCard(
        title: String,
        tagId: Long?,
        planId: Long?,
    ): Long {
        val plan = planId?.let { planDao.getById(it) } ?: planDao.getDefault()
        val now = System.currentTimeMillis()
        val card = Card(
            title = title.ifBlank { "未命名" },
            tagId = tagId,
            planId = plan?.id,
            nextReviewAt = com.rylan.kedu.domain.Scheduler.initialReviewAt(plan, now),
            createdAt = now,
        )
        val id = cardDao.insert(card)
        // 新建卡片默认给一个空文本块，方便直接开始写
        blockDao.insert(Block(cardId = id, type = BlockType.TEXT, content = "", orderIndex = 0))
        return id
    }

    suspend fun updateCard(card: Card) = cardDao.update(card)

    suspend fun softDeleteCard(id: Long) = cardDao.softDelete(id)

    suspend fun restoreCard(id: Long) = cardDao.restore(id)

    suspend fun hardDeleteCard(id: Long) = cardDao.hardDelete(id)

    suspend fun setFavorite(id: Long, fav: Boolean) = cardDao.setFavorite(id, fav)

    // ---------- 内容块 ----------

    fun observeBlocks(cardId: Long): Flow<List<Block>> = blockDao.observeByCard(cardId)

    fun observeClozes(cardId: Long): Flow<List<Cloze>> = clozeDao.observeByCard(cardId)

    suspend fun addBlock(cardId: Long, type: BlockType, content: String = ""): Long {
        val next = blockDao.maxOrder(cardId) + 1
        return blockDao.insert(
            Block(cardId = cardId, type = type, content = content, orderIndex = next),
        )
    }

    suspend fun updateBlock(block: Block) = db.withTransaction {
        if (block.type != BlockType.IMAGE && block.type != BlockType.DIVIDER) {
            val ranges = clozeDao.getByBlock(block.id)
            if (ranges.isNotEmpty()) {
                val old = blockDao.getByCard(block.cardId).first { it.id == block.id }
                val edit = TextEdit(old.content, block.content)
                val moved = ranges.mapNotNull { c ->
                    edit.relocate(c.startIndex, c.endIndex)?.let { (a, b) ->
                        c.copy(startIndex = a, endIndex = b)
                    }
                }
                if (moved != ranges) {
                    clozeDao.deleteByBlock(block.id)
                    clozeDao.insertAll(moved)
                }
            }
        }
        blockDao.update(block)
    }

    suspend fun deleteBlock(id: Long) = blockDao.delete(id)

    suspend fun moveBlock(cardId: Long, blockId: Long, up: Boolean) {
        val list = blockDao.getByCard(cardId).toMutableList()
        val idx = list.indexOfFirst { it.id == blockId }
        if (idx < 0) return
        val target = if (up) idx - 1 else idx + 1
        if (target !in list.indices) return
        val a = list[idx]
        val b = list[target]
        blockDao.update(a.copy(orderIndex = b.orderIndex))
        blockDao.update(b.copy(orderIndex = a.orderIndex))
    }

    /** 读取一张卡片的完整内容（编辑页 / 复习页用） */
    suspend fun loadDetail(cardId: Long): CardDetail? {
        val card = cardDao.getById(cardId) ?: return null
        val blocks = blockDao.getByCard(cardId)
        val clozes = clozeDao.getByCard(cardId)
        val plan = card.planId?.let { planDao.getById(it) }
        val tag = card.tagId?.let { tagDao.getById(it) }
        return CardDetail(card, blocks, clozes, plan, tag)
    }

    /** 编辑页用：块变化时实时组装 */
    fun observeBlocksWithClozes(cardId: Long): Flow<Pair<List<Block>, List<Cloze>>> =
        combine(blockDao.observeByCard(cardId), clozeDao.observeByCard(cardId)) { b, c -> b to c }

    // ---------- 挖空 ----------

    suspend fun addCloze(blockId: Long, start: Int, end: Int) {
        if (end <= start) return
        clozeDao.insert(Cloze(blockId = blockId, startIndex = start, endIndex = end))
    }

    suspend fun removeCloze(id: Long) = clozeDao.delete(id)

    suspend fun clearClozesOfBlock(blockId: Long) = clozeDao.deleteByBlock(blockId)

    // ---------- 标签 ----------

    fun observeTags(): Flow<List<Tag>> = tagDao.observeAll()

    suspend fun getTag(id: Long): Tag? = tagDao.getById(id)

    suspend fun createTag(name: String, colorIndex: Int, defaultPlanId: Long? = null): Long =
        tagDao.insert(Tag(name = name, colorIndex = colorIndex, defaultPlanId = defaultPlanId))

    suspend fun updateTag(tag: Tag) = tagDao.update(tag)

    suspend fun deleteTag(id: Long) = tagDao.delete(id)

    fun observeTagCardCount(tagId: Long): Flow<Int> = tagDao.observeCardCount(tagId)

    // ---------- 计划 ----------

    fun observePlans(): Flow<List<Plan>> = planDao.observeAll()

    suspend fun getPlan(id: Long): Plan? = planDao.getById(id)

    suspend fun createPlan(name: String, intervals: String): Long =
        planDao.insert(Plan(name = name, intervals = intervals))

    suspend fun updatePlan(plan: Plan) = planDao.update(plan)

    suspend fun deletePlan(id: Long) = planDao.delete(id)

    suspend fun setDefaultPlan(id: Long) {
        planDao.clearDefault()
        planDao.getById(id)?.let { planDao.update(it.copy(isDefault = true)) }
    }

    // ---------- 复习 ----------

    suspend fun applyReview(cardId: Long, stage: Int, next: Long?) {
        cardDao.applyReview(cardId, stage, next, System.currentTimeMillis())
    }

    // ---------- 备份 ----------

    suspend fun allCardsOnce(): List<Card> = cardDao.getAllOnce()

    suspend fun allTagsOnce(): List<Tag> = tagDao.getAllOnce()

    suspend fun allPlansOnce(): List<Plan> = planDao.getAllOnce()

    suspend fun importAll(cards: List<Card>, tags: List<Tag>, plans: List<Plan>) {
        planDao.insertAll(plans)
        tagDao.insertAll(tags)
        cardDao.insertAll(cards)
    }
}

/** 简单的依赖容器，避免引入 DI 框架 */
object Graph {
    @Volatile
    private var repo: KeduRepository? = null

    fun repository(context: Context): KeduRepository =
        repo ?: synchronized(this) {
            repo ?: KeduRepository(KeduDatabase.get(context)).also { repo = it }
        }
}
