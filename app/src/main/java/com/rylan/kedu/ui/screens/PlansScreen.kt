package com.rylan.kedu.ui.screens

import com.rylan.kedu.domain.*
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.unit.dp
import com.rylan.kedu.ui.KeduViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlansScreen(vm: KeduViewModel, onBack: () -> Unit) {
    val plans by vm.plans.collectAsState()
    var showAdd by remember { mutableStateOf(false) }

    var expanded by remember { mutableStateOf<Long?>(null) }
    androidx.activity.compose.BackHandler(onBack = onBack)
    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                title = { Text("复习计划", style = MaterialTheme.typography.titleLarge) },
                actions = {
                    IconButton(onClick = { showAdd = true }) {
                        Icon(Icons.Filled.Add, contentDescription = "新建计划")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Text("自建计划", style = MaterialTheme.typography.titleMedium)
                if (plans.none { !it.isTemplate }) Text("还没有自建计划。点右上角 ＋ 自定义，或直接使用内置模板。",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            listOf(false, true).forEach { template ->
                if (template) item { Text("内置模板", style = MaterialTheme.typography.titleMedium) }
                items(plans.filter { it.isTemplate == template }, key = { it.id }) { plan ->
                    val open = expanded == plan.id
                    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(Modifier.padding(16.dp)) {
                            Row(Modifier.fillMaxWidth().clickable { expanded = if (open) null else plan.id },
                                verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(plan.name + if (plan.isDefault) "  ·  默认" else "", style = MaterialTheme.typography.titleMedium)
                                    Text(if (plan.paused) "已暂停提醒" else plan.steps.joinToString("  ›  ") { durationLabel(it) },
                                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                                }
                                Text(if (open) "收起" else "详情", color = MaterialTheme.colorScheme.primary)
                            }
                            if (open) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("暂停此计划下的复习", Modifier.weight(1f))
                                    androidx.compose.material3.Switch(plan.paused, { vm.updatePlan(plan.copy(paused = it)) })
                                }
                                plan.steps.forEachIndexed { i, minutes ->
                                    Text("●   第 ${i + 1} 次     ${if (i == 0) "新建" else "上次复习"}后 ${durationLabel(minutes)}",
                                        Modifier.padding(vertical = 6.dp), style = MaterialTheme.typography.bodyMedium)
                                }
                                if (!plan.isDefault) Row {
                                    TextButton({ vm.setDefaultPlan(plan.id) }) { Text("设为默认") }
                                    if (!template) TextButton({ vm.deletePlan(plan.id) }) { Text("删除计划") }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAdd) {
        AddPlanDialog(
            onDismiss = { showAdd = false },
            onConfirm = { name, intervals ->
                showAdd = false
                vm.createPlan(name, intervals)
            },
        )
    }
}

@Composable
private fun AddPlanDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, String) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var intervals by remember { mutableStateOf("1,2,4,7,15,30") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("新建复习计划") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("名称") },
                    placeholder = { Text("比如：考研政治") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = intervals,
                    onValueChange = { intervals = it },
                    label = { Text("每次复习的间隔") },
                    placeholder = { Text("1,2,4,7,15,30") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    "例如 30分钟,12小时,1,2,4。纯数字按天计算，间隔从上次复习起算。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.outline,
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(name, intervals) },
                enabled = name.isNotBlank() && parseMinutes(intervals) != null,
            ) { Text("创建") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )
}
