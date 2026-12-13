package com.rylan.kedu.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.runtime.*
import androidx.compose.material3.FilledTonalButton
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
fun TodayScreen(
    vm: KeduViewModel,
    onOpenCard: (Long) -> Unit,
    onCreateCard: (Long) -> Unit,
    onStartReview: () -> Unit,
) {
    val due by vm.dueCards.collectAsState()
    val tags by vm.tags.collectAsState()

    val plans by vm.plans.collectAsState()
    val cards by remember { vm.repo.observeAllCards() }.collectAsState(emptyList())
    val recent = cards.take(4)
    var add by remember { mutableStateOf(false) }
    if (add) NewCardDialog(tags, plans, { add = false }) { title, tag, plan ->
        add = false
        vm.createCard(title, tag, plan, onCreateCard)
    }
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("今日", style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = if (due.isEmpty()) "没有待复习的卡片" else "${due.size} 张待复习",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                actions = {
                    FilledTonalButton({ add = true }, Modifier.padding(end = 14.dp)) { Text("＋ 新建卡片") }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
    ) { padding ->
        if (due.isEmpty()) {
            LazyColumn(Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    ContentContainer {
                        Card(onClick = { add = true }, modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                            Column(Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(if (cards.isEmpty()) "制作第一张卡片" else "暂时没有到期卡片", style = MaterialTheme.typography.headlineSmall)
                                Text(if (cards.isEmpty()) "选词挖空、贴图片胶带，或写一组翻面问答。" else "可以打开最近的卡片提前复习，也可以继续制卡。")
                                Text("新建卡片  →", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
                if (recent.isNotEmpty()) {
                    item { ContentContainer { Text("最近创建", style = MaterialTheme.typography.titleLarge) } }
                    items(recent, key = { it.id }) { card ->
                        val tag = tags.firstOrNull { it.id == card.tagId }
                        ContentContainer {
                            DueCardItem(card, tag?.name, tag?.colorIndex ?: 0, plans.any { it.id == card.planId && it.paused }) { onOpenCard(card.id) }
                        }
                    }
                    item { ContentContainer { ActivityChart(vm) } }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item {
                    ContentContainer {
                        Card(
                            onClick = onStartReview,
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                            ),
                        ) {
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 18.dp, vertical = 20.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        "开始复习",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onPrimary,
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        "共 ${due.size} 张卡片",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f),
                                    )
                                }
                                Icon(
                                    Icons.Filled.ChevronRight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                )
                            }
                        }
                    }
                }
                items(due, key = { it.id }) { card ->
                    ContentContainer {
                        DueCardItem(
                            card = card,
                            tagName = tags.firstOrNull { it.id == card.tagId }?.name,
                            tagColor = tags.firstOrNull { it.id == card.tagId }?.colorIndex ?: 0,
                            onClick = { onOpenCard(card.id) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DueCardItem(
    card: Card,
    tagName: String?,
    tagColor: Int,
    paused: Boolean = false,
    onClick: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(
                text = card.title,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(6.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (tagName != null) {
                    TagChip(name = tagName, colorIndex = tagColor)
                }
                Text(
                    text = if (paused) "已暂停" else "复习时间  ${formatDate(card.nextReviewAt)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.outline,
                )
            }
        }
    }
}
