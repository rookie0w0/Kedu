package com.rylan.kedu.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.rylan.kedu.ui.KeduViewModel
import com.rylan.kedu.ui.components.EmptyState
import com.rylan.kedu.ui.theme.TagColors
import com.rylan.kedu.ui.theme.tagColor

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TagsScreen(
    vm: KeduViewModel,
    onOpenCard: (Long) -> Unit,

) {
    val tags by vm.tags.collectAsState()
    val tree = remember(tags) { com.rylan.kedu.domain.TagTree(tags) }
    val cards by remember { vm.repo.observeAllCards() }.collectAsState(emptyList())
    var editing by remember { mutableStateOf<com.rylan.kedu.data.Tag?>(null) }
    var parent by remember { mutableStateOf<Long?>(null) }
    var expanded by remember { mutableStateOf<Long?>(null) }
    var showAdd by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("标签", style = MaterialTheme.typography.titleLarge)
                        Text(
                            "${tags.size} 个标签",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { showAdd = true }) {
                        Icon(Icons.Filled.Add, contentDescription = "新建标签")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
    ) { padding ->
        if (tags.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(padding)) {
                EmptyState(
                    title = "还没有标签",
                    subtitle = "用标签给卡片分组，比如「英语」「专业课」",
                    modifier = Modifier.align(Alignment.Center),
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            ) {
                items(tree.ordered, key = { it.id }) { tag ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { expanded = if (expanded == tag.id) null else tag.id }
                            .padding(start = ((tree.lineage(tag.id).size - 1).coerceIn(0, 6) * 16).dp, top = 14.dp, bottom = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(tagColor(tag.colorIndex)),
                        )
                        Spacer(Modifier.size(12.dp))
                        Text(
                            text = tag.name,
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f),
                        )
                        Icon(
                            Icons.Filled.ChevronRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.outline,
                        )
                    }
                    if (expanded == tag.id) {
                        val ids = tree.subtree(tag.id)
                        val grouped = cards.filter { it.tagId in ids }
                        Row {
                            TextButton({ parent = tag.id; showAdd = true }) { Text("＋ 添加子标签") }
                            TextButton({ editing = tag; parent = tag.parentId; showAdd = true }) { Text("编辑与移动") }
                        }
                        Text(tree.path(tag.id) + " · " + grouped.size + " 张", style = MaterialTheme.typography.bodySmall)
                        if (grouped.isEmpty()) Text("此标签下还没有卡片", Modifier.padding(16.dp))
                        grouped.forEach { card ->
                            androidx.compose.material3.Surface(onClick = { onOpenCard(card.id) },
                                shape = androidx.compose.foundation.shape.RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
                                Text(card.title, Modifier.padding(16.dp))
                            }
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
                }
            }
        }
    }

    if (showAdd) {
        AddTagDialog(
            original = editing, tree = tree, initialParent = parent,
            onDismiss = { showAdd = false; parent = null; editing = null },
            onConfirm = { name, colorIdx, selectedParent ->
                showAdd = false
                val current = editing
                if (current == null) vm.createTag(name, colorIdx, null, selectedParent)
                else vm.editTag(current.copy(name = name.trim(), colorIndex = colorIdx, parentId = selectedParent))
                editing = null
                parent = null
            },
        )
    }
}

@Composable
fun AddTagDialog(
    original: com.rylan.kedu.data.Tag?,
    tree: com.rylan.kedu.domain.TagTree,
    initialParent: Long?,
    onDismiss: () -> Unit,
    onConfirm: (name: String, colorIndex: Int, parent: Long?) -> Unit,
) {
    var name by remember { mutableStateOf(original?.name ?: "") }
    var selectedParent by remember { mutableStateOf(initialParent) }
    var showParents by remember { mutableStateOf(false) }
    val excluded = remember(tree, original) { original?.let { tree.subtree(it.id) } ?: emptySet() }
    var colorIndex by remember { mutableStateOf(original?.colorIndex ?: 0) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (original == null) "新建标签" else "编辑标签") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("名称") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Box {
                    TextButton({ showParents = true }) {
                        Text("上级 · " + tree.path(selectedParent).ifBlank { "顶层" })
                    }
                    androidx.compose.material3.DropdownMenu(showParents, { showParents = false }) {
                        val choices = listOf<Long?>(null) + tree.ordered.map { it.id }.filterNot(excluded::contains)
                        choices.forEach { id ->
                            androidx.compose.material3.DropdownMenuItem(
                                text = { Text(tree.path(id).ifBlank { "顶层" }) },
                                onClick = { selectedParent = id; showParents = false })
                        }
                    }
                }
                Text(
                    "颜色",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TagColors.forEachIndexed { idx, color ->
                        Box(
                            Modifier
                                .size(if (idx == colorIndex) 30.dp else 24.dp)
                                .clip(CircleShape)
                                .background(color)
                                .clickable { colorIndex = idx },
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(name, colorIndex, selectedParent) },
                enabled = name.isNotBlank(),
            ) { Text(if (original == null) "创建" else "保存") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )
}
