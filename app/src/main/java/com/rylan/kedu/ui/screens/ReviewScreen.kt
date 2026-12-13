package com.rylan.kedu.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.rylan.kedu.data.Block
import com.rylan.kedu.data.BlockType
import com.rylan.kedu.data.Card
import com.rylan.kedu.data.Cloze
import com.rylan.kedu.data.Plan
import com.rylan.kedu.domain.Rating
import com.rylan.kedu.domain.Scheduler
import com.rylan.kedu.ui.KeduViewModel
import com.rylan.kedu.ui.components.ClozeFlowText
import com.rylan.kedu.ui.components.TagChip
import com.rylan.kedu.ui.components.formatInterval

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReviewScreen(
    vm: KeduViewModel,
    onExit: () -> Unit,
) {
    val dueFlow by vm.dueCards.collectAsState()
    val tags by vm.tags.collectAsState()
    val plans by vm.plans.collectAsState()

    var index by remember { mutableIntStateOf(0) }
    var revealAll by remember { mutableStateOf(false) }
    val revealed = remember { mutableStateMapOf<Long, Boolean>() }
    var finished by remember { mutableStateOf(false) }
    var answeredCount by remember { mutableIntStateOf(0) }

    // 复习队列在进入时快照一次。评分后 card 会立即从 dueCards 中消失，
    // 若直接依赖实时 Flow，index 与 size 会错乱（出现过「复习 3 / 2」）。
    var queue by remember { mutableStateOf<List<Card>>(emptyList()) }
    var snapshotTaken by remember { mutableStateOf(false) }
    LaunchedEffect(dueFlow) {
        if (!snapshotTaken && dueFlow.isNotEmpty()) {
            queue = dueFlow
            snapshotTaken = true
        }
    }

    val current: Card? = queue.getOrNull(index)

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onExit) {
                        Icon(Icons.Filled.Close, contentDescription = "退出复习")
                    }
                },
                title = {
                    Text(
                        text = if (finished) "复习完成" else "复习 ${index + 1} / ${queue.size}",
                        style = MaterialTheme.typography.titleMedium,
                    )
                },
                actions = {
                    if (!finished) {
                        TextButton(onClick = { revealed.clear(); revealAll = !revealAll }) {
                            Icon(Icons.Outlined.Visibility, contentDescription = null)
                            Spacer(Modifier.height(0.dp))
                            Text(if (revealAll) "隐藏" else "全显")
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
    ) { padding ->
        if (finished || current == null) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        if (queue.isEmpty() && answeredCount == 0) "没有待复习的卡片" else "今天复习完了",
                        style = MaterialTheme.typography.titleLarge,
                    )
                    if (answeredCount > 0) {
                        Text(
                            "已复习 $answeredCount 张",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Button(onClick = onExit) { Text("返回") }
                }
            }
            return@Scaffold
        }

        val tag = tags.firstOrNull { it.id == current.tagId }
        val plan = plans.firstOrNull { it.id == current.planId }

        Column(Modifier.fillMaxSize().padding(padding)) {
            if (queue.isNotEmpty()) {
                LinearProgressIndicator(
                    progress = { (index.toFloat()) / queue.size.coerceAtLeast(1) },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                )
            }

            Box(
                Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.TopCenter,
            ) {
            Column(
                Modifier
                    .widthIn(max = 760.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 16.dp),
            ) {
                Text(
                    text = current.title,
                    style = MaterialTheme.typography.headlineMedium,
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (tag != null) TagChip(name = tag.name, colorIndex = tag.colorIndex)
                    plan?.let {
                        Text(
                            "第 ${current.currentStage + 1} 档 / 共 ${it.intervalList.size} 档",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.outline,
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
                Spacer(Modifier.height(16.dp))

                val blocks = remember(current.id) { mutableStateOf<List<Block>>(emptyList()) }
                val clozes = remember(current.id) { mutableStateOf<List<Cloze>>(emptyList()) }
                LaunchedEffect(current.id) {
                    val detail = vm.repo.loadDetail(current.id)
                    blocks.value = detail?.blocks ?: emptyList()
                    clozes.value = detail?.clozes ?: emptyList()
                }

                blocks.value.forEach { block ->
                    when (block.type) {
                        BlockType.DIVIDER -> {
                            HorizontalDivider(
                                Modifier.padding(vertical = 12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                            )
                        }

                        BlockType.IMAGE -> {
                            Text(
                                "[图片] ${block.content}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.outline,
                            )
                            Spacer(Modifier.height(12.dp))
                        }

                        else -> {
                            val bClozes = clozes.value.filter { it.blockId == block.id }
                            val revealedForBlock = revealed.filterValues { it }.keys
                            ClozeFlowText(
                                content = block.content,
                                clozes = bClozes,
                                revealAll = revealAll,
                                revealedIds = revealedForBlock,
                                onToggle = { c -> revealed[c.id] = revealed[c.id] != true },
                                monospace = block.type == BlockType.CODE || block.type == BlockType.MATH,
                            )
                            if (bClozes.isNotEmpty() && !revealAll) {
                                TextButton(
                                    onClick = {
                                        bClozes.forEach { c -> revealed[c.id] = true }
                                    },
                                    modifier = Modifier.padding(top = 0.dp),
                                ) {
                                    Text("揭示（${bClozes.count { revealed[it.id] == true }} / ${bClozes.size}）")
                                }
                            }
                            Spacer(Modifier.height(12.dp))
                        }
                    }
                }
            }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)

            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Row(
                Modifier
                    .widthIn(max = 760.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val planObj: Plan? = plan
                RatingButton(
                    label = "忘记",
                    hint = Scheduler.schedule(current, planObj, Rating.AGAIN).intervalDays,
                    modifier = Modifier.weight(1f),
                    container = MaterialTheme.colorScheme.errorContainer,
                    content = MaterialTheme.colorScheme.onErrorContainer,
                    onClick = {
                        vm.review(current, planObj, Rating.AGAIN)
                        answeredCount++
                        revealed.clear()
                        revealAll = false
                        if (index + 1 >= queue.size) finished = true else index++
                    },
                )
                RatingButton(
                    label = "模糊",
                    hint = Scheduler.schedule(current, planObj, Rating.HARD).intervalDays,
                    modifier = Modifier.weight(1f),
                    container = MaterialTheme.colorScheme.surfaceVariant,
                    content = MaterialTheme.colorScheme.onSurfaceVariant,
                    onClick = {
                        vm.review(current, planObj, Rating.HARD)
                        answeredCount++
                        revealed.clear()
                        revealAll = false
                        if (index + 1 >= queue.size) finished = true else index++
                    },
                )
                RatingButton(
                    label = "记得",
                    hint = Scheduler.schedule(current, planObj, Rating.GOOD).intervalDays,
                    modifier = Modifier.weight(1f),
                    container = MaterialTheme.colorScheme.primary,
                    content = MaterialTheme.colorScheme.onPrimary,
                    onClick = {
                        vm.review(current, planObj, Rating.GOOD)
                        answeredCount++
                        revealed.clear()
                        revealAll = false
                        if (index + 1 >= queue.size) finished = true else index++
                    },
                )
            }
            }
        }
    }
}

@Composable
private fun RatingButton(
    label: String,
    hint: Int,
    modifier: Modifier = Modifier,
    container: androidx.compose.ui.graphics.Color,
    content: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit,
) {
    Button(
        onClick = onClick,
        modifier = modifier.height(56.dp),
        colors = ButtonDefaults.buttonColors(containerColor = container, contentColor = content),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(label, style = MaterialTheme.typography.titleMedium)
            Text(
                formatInterval(hint),
                style = MaterialTheme.typography.bodySmall,
                color = content.copy(alpha = 0.75f),
            )
        }
    }
}
