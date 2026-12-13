package com.rylan.kedu.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.rylan.kedu.data.Block
import com.rylan.kedu.data.BlockType
import com.rylan.kedu.data.Card
import com.rylan.kedu.data.Cloze
import com.rylan.kedu.data.Graph
import com.rylan.kedu.data.KeduRepository
import com.rylan.kedu.data.Plan
import com.rylan.kedu.data.Tag
import com.rylan.kedu.domain.Rating
import com.rylan.kedu.domain.Scheduler
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class KeduViewModel(app: Application) : AndroidViewModel(app) {

    val repo: KeduRepository = Graph.repository(app)

    // ---------- 今日 ----------

    private val clock = kotlinx.coroutines.flow.flow {
        while (true) {
            emit(System.currentTimeMillis())
            kotlinx.coroutines.delay(30_000)
        }
    }
    @OptIn(ExperimentalCoroutinesApi::class)
    val dueCards: StateFlow<List<Card>> = clock.flatMapLatest { repo.observeDueCards(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val dueCount: StateFlow<Int> = dueCards.map { it.size }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    // ---------- 全部 ----------

    private val _searchKeyword = MutableStateFlow("")
    val searchKeyword = _searchKeyword.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val allCards: StateFlow<List<Card>> = _searchKeyword
        .flatMapLatest { kw ->
            if (kw.isBlank()) repo.observeAllCards() else repo.searchCards(kw.trim())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val totalCount: StateFlow<Int> = repo.observeTotalCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    fun setSearch(kw: String) {
        _searchKeyword.value = kw
    }

    // ---------- 标签 / 计划 ----------

    val tags: StateFlow<List<Tag>> = repo.observeTags()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val plans: StateFlow<List<Plan>> = repo.observePlans()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val trash: StateFlow<List<Card>> = repo.observeTrash()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun cardsOfTag(tagId: Long): Flow<List<Card>> = repo.observeCardsByTag(tagId)

    fun createTag(name: String, colorIndex: Int, planId: Long?, parentId: Long? = null) = viewModelScope.launch {
        repo.createTag(name.trim(), colorIndex, planId, parentId)
    }

    fun editTag(tag: Tag) = viewModelScope.launch { repo.updateTag(tag) }

    fun deleteTag(id: Long) = viewModelScope.launch { repo.deleteTag(id) }

    fun createPlan(name: String, intervals: String) = viewModelScope.launch {
        repo.createPlan(name.trim(), intervals)
    }

    fun updatePlan(plan: Plan) = viewModelScope.launch { repo.updatePlan(plan) }

    fun deletePlan(id: Long) = viewModelScope.launch { repo.deletePlan(id) }

    fun setDefaultPlan(id: Long) = viewModelScope.launch { repo.setDefaultPlan(id) }

    // ---------- 卡片操作 ----------

    fun createCard(title: String, tagId: Long?, planId: Long?, onCreated: (Long) -> Unit) =
        viewModelScope.launch {
            val id = repo.createCard(title, tagId, planId)
            onCreated(id)
        }

    fun deleteCard(id: Long) = viewModelScope.launch { repo.softDeleteCard(id) }

    /** 供 UI 同步调用：更新卡片（内部起协程） */
    fun updateCard(card: Card) = viewModelScope.launch { repo.updateCard(card) }

    fun restoreCard(id: Long) = viewModelScope.launch { repo.restoreCard(id) }

    fun permanentlyDelete(id: Long) = viewModelScope.launch { repo.hardDeleteCard(id) }

    fun toggleFavorite(card: Card) = viewModelScope.launch {
        repo.setFavorite(card.id, !card.isFavorite)
    }

    // ---------- 块 ----------

    fun addBlock(cardId: Long, type: BlockType) = viewModelScope.launch {
        repo.addBlock(cardId, type)
    }

    fun insertPage(cardId: Long, name: String) = viewModelScope.launch {
        repo.addBlock(cardId, BlockType.IMAGE, name)
    }

    fun updateBlock(block: Block) = viewModelScope.launch { repo.updateBlock(block) }

    fun deleteBlock(id: Long) = viewModelScope.launch { repo.deleteBlock(id) }

    fun moveBlock(cardId: Long, blockId: Long, up: Boolean) = viewModelScope.launch {
        repo.moveBlock(cardId, blockId, up)
    }

    // ---------- 挖空 ----------

    fun addCloze(blockId: Long, start: Int, end: Int) = viewModelScope.launch {
        repo.addCloze(blockId, start, end)
    }

    fun removeCloze(id: Long) = viewModelScope.launch { repo.removeCloze(id) }

    fun clearClozes(blockId: Long) = viewModelScope.launch { repo.clearClozesOfBlock(blockId) }

    // ---------- 复习 ----------

    fun record(id: Long, stage: Int, minutes: Int, rating: String, elapsed: Long) = viewModelScope.launch {
        repo.recordReview(id, stage, System.currentTimeMillis() + minutes * 60000L, rating, elapsed)
    }

}

/** 编辑页的状态 */
data class EditorState(
    val card: Card? = null,
    val blocks: List<Block> = emptyList(),
    val clozes: List<Cloze> = emptyList(),
    val plan: Plan? = null,
    val tag: Tag? = null,
    val loading: Boolean = true,
)
