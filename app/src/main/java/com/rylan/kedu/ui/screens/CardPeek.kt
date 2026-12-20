package com.rylan.kedu.ui.screens

import androidx.compose.animation.*
import com.rylan.kedu.ui.Glass
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.saveable.rememberSaveable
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
internal fun CardPeek(vm: KeduViewModel, id: Long, close: () -> Unit) {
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
    var editing by rememberSaveable { mutableStateOf(false) }
    val clock=remember(id){DetailClock()}
    TrackClock(clock,editing)
    var info by remember { mutableStateOf(false) }
    var more by remember { mutableStateOf(false) }
    var tool by remember { mutableStateOf("") }
    val dismiss = { visible.targetState = false }
    Dialog(onDismissRequest = {if(editing) editing=false else dismiss()},
        properties = DialogProperties(usePlatformDefaultWidth=false,decorFitsSystemWindows=false)) {
        if(info) CardInfo(card,plans,vm,{info=false}) {vm.updateCard(it)}
        if(editing) {
            CardEditorScreen(vm,id) { editing=false }
            return@Dialog
        }
        AnimatedVisibility(
            visibleState = visible,
            enter = fadeIn(tween(150)) + scaleIn(initialScale = .87f,
                animationSpec = spring(dampingRatio = .78f, stiffness = 460f)) +
                slideInVertically(tween(220)) { it / 14 },
            exit = fadeOut(tween(130)) + scaleOut(targetScale = .91f, animationSpec = tween(150)),
        ) {
            Surface(Modifier.fillMaxSize(),color=if(MaterialTheme.colorScheme.background.red>.6f)
                Color(0xffedeff2) else MaterialTheme.colorScheme.background) {
                Column(Modifier.safeDrawingPadding(),horizontalAlignment=Alignment.CenterHorizontally) {
                    Row(Modifier.fillMaxWidth().padding(10.dp,8.dp),verticalAlignment=Alignment.CenterVertically,
                        horizontalArrangement=Arrangement.spacedBy(5.dp)) {
                        Glass { IconButton(dismiss,Modifier.size(42.dp)){ Icon(Icons.Default.Close,"关闭卡片") } }
                        Glass { HeartMenu(card) {vm.updateCard(it)} }
                        ClockButton(clock)
                        Spacer(Modifier.weight(1f))
                        Glass {
                            Box {
                                IconButton({more=true},Modifier.size(42.dp)){Icon(Icons.Default.MoreHoriz,"更多")}
                                DetailMenu(more,{more=false},blocks,blanks,vm,showAll,
                                    reveal={showAll=it},write={writing=!writing},scratch={scratch=!scratch},
                                    select={tool=it},info={info=true})
                            }
                            IconButton({info=true},Modifier.size(42.dp)){Icon(Icons.Default.Info,"卡片信息")}
                            IconButton({editing=true},Modifier.size(42.dp)){Icon(Icons.Default.Edit,"编辑")}
                        }
                    }
                    DetailAction(tool,{tool=""},blocks,blanks,vm)
                    CardPaper(Modifier.weight(1f).widthIn(max=900.dp).fillMaxWidth(),writing) {
                    Column(Modifier.fillMaxWidth()
                        .padding(horizontal = 22.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        Text(card.title, style = MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold)
                        if (blocks.all { it.content.isBlank() }) {
                            OutlinedButton({editing=true}) { Text("添加卡片内容") }
                        }
                        StudyContent(blocks, blanks, showAll)
                    }
                    }
                    ScratchPad(scratch)
                    if(scratch || writing) TextButton({scratch=false;writing=false}) { Text("收起") }
                    val plan = plans.firstOrNull { it.id == card.planId }
                    if (plan != null && !card.completed && !plan.paused && blocks.any { it.content.isNotBlank() })
                        Surface(Modifier.widthIn(max=760.dp).padding(8.dp),shape=RoundedCornerShape(32.dp),shadowElevation=5.dp) {
                            ReviewDock(vm,card,plan,hidden=scratch,elapsed={clock.tick();clock.elapsed()},done=dismiss)
                        }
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
