package com.rylan.kedu.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.ui.graphics.Color
import com.rylan.kedu.domain.steps

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rylan.kedu.data.Card
import com.rylan.kedu.ui.KeduViewModel
import com.rylan.kedu.ui.components.ContentContainer
import com.rylan.kedu.ui.components.EmptyState
import com.rylan.kedu.ui.components.TagChip
import com.rylan.kedu.ui.components.formatDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AllCardsScreen(
    vm: KeduViewModel,
    onOpenCard: (Long) -> Unit,
    onCreateCard: (Long) -> Unit,
) {
    val source by vm.allCards.collectAsState()
    val plans by vm.plans.collectAsState()
    val due by vm.dueCards.collectAsState()
    val dueIds = due.mapTo(mutableSetOf()) { it.id }
    var tab by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(0) }
    val cards = when (tab) {
        1 -> source.filter { it.id in dueIds }
        2 -> source.sortedBy { it.nextReviewAt }
        else -> source
    }
    val tags by vm.tags.collectAsState()
    val tree = remember(tags) { com.rylan.kedu.domain.TagTree(tags) }
    val keyword by vm.searchKeyword.collectAsState()
    var showNewDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text("卡片", style = MaterialTheme.typography.headlineMedium)
                },
                actions = {
                    Row(Modifier.padding(end = 16.dp).background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(13.dp)).padding(3.dp)) {
                        listOf("全部", "今日", "计划").forEachIndexed { i, label ->
                            Surface(onClick = { tab = i }, shape = RoundedCornerShape(10.dp),
                                color = if (i == tab) MaterialTheme.colorScheme.surface else Color.Transparent,
                                shadowElevation = if (i == tab) 1.dp else 0.dp) {
                                Text(label, Modifier.padding(horizontal = 13.dp, vertical = 7.dp),
                                    style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showNewDialog = true },
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text("新建卡片") },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            ContentContainer(maxWidth = 760) {
                OutlinedTextField(
                    shape = RoundedCornerShape(20.dp),
                    value = keyword,
                    onValueChange = vm::setSearch,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    placeholder = { Text("搜索标题") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = {}),
                )
            }

            if (cards.isEmpty()) {
                EmptyState(
                    title = if (tab == 1) "暂无到期卡片" else if (keyword.isBlank()) "还没有卡片" else "没找到匹配的卡片",
                    subtitle = if (keyword.isBlank()) "点右下角新建一张" else "换个关键词试试",
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 8.dp,
                        bottom = 88.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    cards.groupBy { if (tab == 2) it.planId else it.tagId }.forEach { (id, group) ->
                        val title = if (tab == 2) plans.find { it.id == id }?.name ?: "无计划"
                            else tree.path(id).ifBlank { "未分类" }
                        item {
                            ContentContainer {
                                Row(Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically) {
                                    Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                                    Text("${group.size} 张卡片", style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.outline)
                                }
                            }
                        }
                        items(group, key = { it.id }) { card ->
                            val plan = plans.find { it.id == card.planId }
                            ContentContainer {
                                AllCardItem(card, plan, card.id in dueIds,
                                    { onOpenCard(card.id) }, { vm.toggleFavorite(card) })
                            }
                        }
                    }
                }
            }
        }
    }

    if (showNewDialog) {
        NewCardDialog(
            tags = tags, plans = plans,
            onDismiss = { showNewDialog = false },
            onConfirm = { title, tagId, planId ->
                showNewDialog = false
                vm.createCard(title, tagId, planId) { id -> onCreateCard(id) }
            },
        )
    }
}

@Composable
private fun AllCardItem(
    card: Card,
    plan: com.rylan.kedu.data.Plan?,
    due: Boolean,
    onClick: () -> Unit,
    onToggleFav: () -> Unit,
) {
    Surface(onClick = onClick, shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(start = 18.dp, top = 6.dp, end = 10.dp, bottom = 16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(card.title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium,
                    maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (due) Box(Modifier.size(10.dp).background(Color(0xFFED584C), RoundedCornerShape(50)))
                IconButton(onToggleFav) {
                    Icon(if (card.isFavorite) Icons.Filled.Star else Icons.Outlined.StarBorder, "收藏",
                        tint = if (card.isFavorite) Color(0xFFD58B25) else MaterialTheme.colorScheme.outline)
                }
            }
            val count = plan?.steps?.size ?: 0
            val stage = if (card.reviewCount == 0) 0 else (card.currentStage + 1).coerceAtMost(count)
            Row(Modifier.padding(end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(if (plan == null) "无计划" else "$stage / $count   ${plan.name}",
                    Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(when {
                    plan?.paused == true -> "已暂停"
                    due -> "待复习"
                    else -> formatDate(card.nextReviewAt)
                }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}
