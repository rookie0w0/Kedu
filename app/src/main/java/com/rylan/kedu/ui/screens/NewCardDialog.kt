package com.rylan.kedu.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.unit.dp
import com.rylan.kedu.data.Tag

@Composable
fun NewCardDialog(
    tags: List<Tag>,
    plans: List<com.rylan.kedu.data.Plan>,
    onDismiss: () -> Unit,
    onConfirm: (title: String, tagId: Long?, planId: Long?) -> Unit,
) {
    val tree = remember(tags) { com.rylan.kedu.domain.TagTree(tags) }
    var title by remember { mutableStateOf("") }
    var selectedTagId by remember { mutableStateOf<Long?>(null) }
    var selectedPlan by remember { mutableStateOf<Long?>(null) }
    val focus = remember { FocusRequester() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("新建卡片") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("标题") },
                    placeholder = { Text("比如：英语单词 · abandon") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focus),
                )
                if (plans.isNotEmpty()) {
                    Text("复习计划", style = MaterialTheme.typography.bodySmall)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item { FilterChip(selectedPlan == 0L, { selectedPlan = 0L }, { Text("无计划") }) }
                        items(plans.sortedByDescending { it.isDefault }, key = { it.id }) { plan ->
                            FilterChip(
                                selected = selectedPlan?.let { it == plan.id } ?: plan.isDefault,
                                onClick = { selectedPlan = plan.id },
                                label = { Text(plan.name + if (plan.paused) " · 已暂停" else if (plan.isDefault) " · 默认" else "") },
                            )
                        }
                    }
                }
                if (tags.isNotEmpty()) {
                    Text(
                        "选择标签",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(tree.ordered, key = { it.id }) { tag ->
                            FilterChip(
                                selected = selectedTagId == tag.id,
                                onClick = {
                                    selectedTagId = if (selectedTagId == tag.id) null else tag.id
                                },
                                label = { Text(tree.path(tag.id)) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                ),
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(title, selectedTagId, selectedPlan) },
                enabled = title.isNotBlank(),
            ) { Text("创建") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        },
    )
}
