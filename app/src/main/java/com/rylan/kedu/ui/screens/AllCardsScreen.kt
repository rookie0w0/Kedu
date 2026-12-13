package com.rylan.kedu.ui.screens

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
    val cards by vm.allCards.collectAsState()
    val tags by vm.tags.collectAsState()
    val keyword by vm.searchKeyword.collectAsState()
    var showNewDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("全部", style = MaterialTheme.typography.titleLarge)
                        Text(
                            "${cards.size} 张卡片",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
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
                    title = if (keyword.isBlank()) "还没有卡片" else "没找到匹配的卡片",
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
                    items(cards, key = { it.id }) { card ->
                        val tag = tags.firstOrNull { it.id == card.tagId }
                        ContentContainer(maxWidth = 760) {
                            AllCardItem(
                                card = card,
                                tagName = tag?.name,
                                tagColor = tag?.colorIndex ?: 0,
                                onClick = { onOpenCard(card.id) },
                                onToggleFav = { vm.toggleFavorite(card) },
                            )
                        }
                    }
                }
            }
        }
    }

    if (showNewDialog) {
        NewCardDialog(
            tags = tags,
            onDismiss = { showNewDialog = false },
            onConfirm = { title, tagId ->
                showNewDialog = false
                vm.createCard(title, tagId, null) { id -> onCreateCard(id) }
            },
        )
    }
}

@Composable
private fun AllCardItem(
    card: Card,
    tagName: String?,
    tagColor: Int,
    onClick: () -> Unit,
    onToggleFav: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Text(
                text = card.title,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            IconButton(onClick = onToggleFav, modifier = Modifier) {
                Icon(
                    imageVector = if (card.isFavorite) Icons.Filled.Star else Icons.Outlined.StarBorder,
                    contentDescription = "收藏",
                    tint = if (card.isFavorite) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.outline,
                )
            }
        }
        Spacer(Modifier.height(2.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (tagName != null) TagChip(name = tagName, colorIndex = tagColor)
            Text(
                text = "下次复习 ${formatDate(card.nextReviewAt)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.outline,
            )
        }
    }
}
