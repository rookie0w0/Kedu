package com.rylan.kedu.ui.screens

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.rylan.kedu.data.BlockType
import com.rylan.kedu.data.Block
import com.rylan.kedu.data.Cloze
import com.rylan.kedu.ui.KeduViewModel
import com.rylan.kedu.ui.components.ClozeFlowText

@Composable
internal fun CardPeek(vm: KeduViewModel, id: Long, close: () -> Unit, edit: () -> Unit) {
    val cards by remember(id) { vm.repo.observeAllCards() }.collectAsState(null)
    if (cards == null) return
    val plans by vm.plans.collectAsState()
    val card = cards?.firstOrNull { it.id == id }
    val content by remember(id) { vm.repo.observeBlocksWithClozes(id) }.collectAsState(null)
    val (blocks, blanks) = content ?: return
    val visible = remember { MutableTransitionState(false).apply { targetState = true } }
    var showAll by remember { mutableStateOf(false) }
    var writing by remember { mutableStateOf(false) }
    var scratch by remember { mutableStateOf(false) }
    LaunchedEffect(visible.isIdle, visible.targetState, card) {
        if (card == null || visible.isIdle && !visible.targetState) close()
    }
    if (card == null) return
    LaunchedEffect(id) { vm.repo.logReview(id, "VIEW") }
    var info by remember { mutableStateOf(false) }
    if(info) CardInfo(card,plans,{info=false}) {vm.updateCard(it)}
    val dismiss = { visible.targetState = false }
    Dialog(onDismissRequest = dismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        AnimatedVisibility(
            visibleState = visible,
            enter = fadeIn(tween(150)) + scaleIn(initialScale = .87f,
                animationSpec = spring(dampingRatio = .78f, stiffness = 460f)) +
                slideInVertically(tween(220)) { it / 14 },
            exit = fadeOut(tween(130)) + scaleOut(targetScale = .91f, animationSpec = tween(150)),
        ) {
            Surface(
                modifier = Modifier.padding(14.dp).widthIn(max = 820.dp).fillMaxWidth()
                    .heightIn(max = 840.dp).fillMaxHeight(.88f),
                shape = RoundedCornerShape(26.dp), shadowElevation = 12.dp,
            ) {
                Column {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        IconButton(dismiss) { Icon(Icons.Default.Close, "关闭卡片") }
                        PenButton(writing) { writing = !writing }
                        IconToggleButton(card.isFavorite, { vm.toggleFavorite(card) }) {
                            Icon(if (card.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder, "收藏", tint=inks.getOrElse(card.mark){inks[0]})
                        }
                        Spacer(Modifier.weight(1f))
                        IconButton({info=true}) { Icon(Icons.Default.Info,"卡片信息") }
                        TextButton(edit) { Text("编辑") }
                    }
                    CardPaper(Modifier.weight(1f).fillMaxWidth(),writing) {
                    Column(Modifier.fillMaxWidth()
                        .padding(horizontal = 22.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        Text(card.title, style = MaterialTheme.typography.headlineSmall)
                        if (blocks.all { it.content.isBlank() }) {
                            OutlinedButton(edit) { Text("添加卡片内容") }
                        }
                        StudyContent(blocks, blanks, showAll)
                    }
                    }
                    ScratchPad(scratch)
                    Row(Modifier.fillMaxWidth().padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton({ scratch = !scratch }) { Text(if (scratch) "收起" else "草稿") }
                        Spacer(Modifier.weight(1f))
                        val masks = blocks.any { it.type == BlockType.FLIP || it.type == BlockType.IMAGE && it.content.contains("\n[[") }
                        if (blanks.isNotEmpty() || masks) {
                            Button({ showAll = !showAll }) {
                                Text(if (showAll) "全部盖回" else "揭示答案")
                            }
                        } else Button(dismiss) { Text("完成") }
                    }
                    val plan = plans.firstOrNull { it.id == card.planId }
                    if (plan != null && !card.completed && !plan.paused && blocks.any { it.content.isNotBlank() })
                        ReviewDock(vm, card, plan, hidden = scratch, done = dismiss)
                }
            }
        }
    }
}

@Composable
internal fun StudyContent(blocks: List<Block>, blanks: List<Cloze>, showAll: Boolean) {
    var answers by remember(showAll, blanks) { mutableStateOf(emptySet<Long>()) }
    blocks.forEach { block ->
        key(block.id) {
            when (block.type) {
                BlockType.FLIP -> Flip(block, showAll)
                BlockType.LINK -> WebLink(block.content)
                BlockType.PDF, BlockType.ATTACHMENT -> DocumentBlock(block)
                BlockType.SCAN -> Unit
                BlockType.IMAGE -> PictureBlock(block, revealAll = showAll)
                BlockType.DIVIDER -> HorizontalDivider()
                else -> if (block.content.isNotBlank()) {
                    if (block.type == BlockType.MATH && (blanks.none { it.blockId == block.id } || showAll)) Formula(block.content)
                    else ClozeFlowText(block.content, blanks.filter { it.blockId == block.id },
                        showAll, answers, { c ->
                            answers = if (c.id in answers) answers - c.id else answers + c.id
                        }, formatting = block.formatting, code = block.type == BlockType.CODE, monospace = block.type == BlockType.CODE || block.type == BlockType.MATH)
                }
            }
        }
    }
}
