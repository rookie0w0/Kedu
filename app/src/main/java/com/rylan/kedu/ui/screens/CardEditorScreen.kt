package com.rylan.kedu.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import com.rylan.kedu.ui.components.*
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.rylan.kedu.data.Block
import com.rylan.kedu.data.BlockType
import com.rylan.kedu.data.Card
import com.rylan.kedu.data.Cloze
import com.rylan.kedu.data.Plan
import com.rylan.kedu.ui.KeduViewModel
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.runtime.*
import com.rylan.kedu.ui.Glass

private class SelectionActions(val id:Long, val format:(Format)->Unit, val blank:(()->Unit)?)
private val LocalActions = compositionLocalOf<MutableState<SelectionActions?>> { error("No editor") }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CardEditorScreen(
    vm: KeduViewModel,
    cardId: Long,
    onBack: () -> Unit,
) {
    val blocks by vm.repo.observeBlocks(cardId).collectAsState(initial = emptyList())
    val clozes by vm.repo.observeClozes(cardId).collectAsState(initial = emptyList())
    val tags by vm.tags.collectAsState()
    val tree = remember(tags) { com.rylan.kedu.domain.TagTree(tags) }
    val plans by vm.plans.collectAsState()

    var card by remember { mutableStateOf<Card?>(null) }
    var title by remember { mutableStateOf("") }
    var menuOpen by remember { mutableStateOf(false) }
    var showBlocks by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(cardId) {
        vm.repo.getCard(cardId)?.let {
            card = it
            title = it.title
        }
    }

    var info by remember { mutableStateOf(false) }
    if(info) card?.let { c ->
        CardInfo(c.copy(title=title),plans,{ info=false }) { card=it; vm.updateCard(it) }
    }
    fun finish() {
        card?.let { vm.updateCard(it.copy(title=title.ifBlank { "未命名" })) }
        onBack()
    }
    val actions=remember { mutableStateOf<SelectionActions?>(null) }
    val keyboard=androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    val typing=WindowInsets.ime.getBottom(androidx.compose.ui.platform.LocalDensity.current)>0
    CompositionLocalProvider(LocalActions provides actions) {
    Scaffold(
        topBar = {
            Row(Modifier.statusBarsPadding().fillMaxWidth().padding(6.dp),verticalAlignment=Alignment.CenterVertically) {
                IconButton({finish()}) {Icon(Icons.Outlined.Close,"返回")}
                IconButton({info=true}) {
                    val mark=card?.mark ?: 0
                    Icon(if(mark==0) Icons.Outlined.FavoriteBorder else Icons.Outlined.Favorite,"标记",tint=inks.getOrElse(mark){inks[0]})
                }
                Text("编辑卡片",Modifier.weight(1f),maxLines=1,style=MaterialTheme.typography.titleSmall)
                androidx.compose.foundation.layout.Box {
                    IconButton({menuOpen=true}) {Icon(Icons.Outlined.MoreHoriz,"更多")}
                    DropdownMenu(menuOpen,{menuOpen=false}) {
                        DropdownMenuItem({Text("删除卡片")},{
                            menuOpen=false
                            scope.launch { vm.repo.softDeleteCard(cardId); onBack() }
                        })
                    }
                }
                IconButton({info=true}) { Icon(Icons.Outlined.Info,"卡片信息") }
                androidx.compose.material3.FilledIconButton({finish()}) {Icon(Icons.Outlined.Check,"完成编辑")}
            }
        },
        bottomBar = {
            Box(Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(8.dp),contentAlignment=Alignment.Center) {
                Glass {
                    val selected=actions.value
                    if(selected!=null) {
                        Row(Modifier.weight(1f).horizontalScroll(rememberScrollState())) {
                            selected.blank?.let { TextButton(it){Text("挖空")} }
                            Format.entries.forEach { f -> TextButton({ selected.format(f) }){Text(f.label)} }
                        }
                        IconButton({actions.value=null}) {Icon(Icons.Outlined.Close,"收起排版")}
                    } else {
                        IconButton({showBlocks=true}) {Icon(Icons.Outlined.Add,"添加块")}
                        IconButton({vm.addBlock(cardId,BlockType.TEXT)}) {Icon(Icons.Outlined.PostAdd,"文本")}
                        IconButton({vm.addBlock(cardId,BlockType.IMAGE)}) {Icon(Icons.Outlined.Image,"图片与胶带")}
                        IconButton({vm.addBlock(cardId,BlockType.DIVIDER)}) {Icon(Icons.Outlined.HorizontalRule,"分隔线")}
                        if(typing) {
                            IconButton({vm.addBlock(cardId,BlockType.FLIP)}) {Icon(Icons.Outlined.SwapHoriz,"翻面问答")}
                            IconButton({keyboard?.hide()}) {Icon(Icons.Outlined.KeyboardHide,"收起键盘")}
                        }
                    }
                }
            }
        }
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .widthIn(max = 760.dp)
                .wrapContentWidth(Alignment.CenterHorizontally),
        ) {
            OutlinedTextField(
                value = title,
                onValueChange = {
                    title = it
                    card?.let { c -> vm.updateCard(c.copy(title = it)) }
                },
                placeholder = { Text("卡片标题") },
                textStyle = MaterialTheme.typography.titleLarge,
                modifier = Modifier.fillMaxWidth(),
            )

            if (tags.isNotEmpty()) {
                var choosing by remember { mutableStateOf(false) }
                androidx.compose.foundation.layout.Box {
                    TextButton({ choosing = true }) { Text("标签 · " + tree.path(card?.tagId).ifBlank { "未分类" }) }
                    DropdownMenu(choosing, { choosing = false }) {
                        (listOf<Long?>(null) + tree.ordered.map { it.id }).forEach { id ->
                            DropdownMenuItem(text = { Text(tree.path(id).ifBlank { "未分类" }) }, onClick = {
                                choosing = false
                                card?.copy(title = title, tagId = id)?.let { card = it; vm.updateCard(it) }
                            })
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
            Spacer(Modifier.height(8.dp))

            blocks.forEach { block -> androidx.compose.runtime.key(block.id) {
                BlockEditor(
                    block = block,
                    clozes = clozes.filter { it.blockId == block.id },
                    onUpdate = { vm.updateBlock(it) },
                    insertPage = { vm.insertPage(cardId, it) },
                    onDelete = { vm.deleteBlock(block.id) },
                    onAddCloze = { s, e -> vm.addCloze(block.id, s, e) },
                    onClearClozes = { vm.clearClozes(block.id) },
                )
                Spacer(Modifier.height(8.dp))
            } }

            if (showBlocks) {
                BlockTypePicker(
                    onPick = { type ->
                        vm.addBlock(cardId, type)
                        showBlocks = false
                    },
                    onDismiss = { showBlocks = false },
                )
            }

            Spacer(Modifier.height(80.dp))
        }
        }
    }
}

@Composable
private fun BlockEditor(
    insertPage: (String) -> Unit,
    block: Block,
    clozes: List<Cloze>,
    onUpdate: (Block) -> Unit,
    onDelete: () -> Unit,
    onAddCloze: (Int, Int) -> Unit,
    onClearClozes: () -> Unit,
) {
    when (block.type) {
        BlockType.DIVIDER -> {
            Row(
                Modifier.fillMaxWidth().padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                HorizontalDivider(Modifier.weight(1f))
                TextButton(onClick = onDelete) { Text("删除", style = MaterialTheme.typography.bodySmall) }
            }
        }

        BlockType.PDF, BlockType.ATTACHMENT -> DocumentBlock(block, onUpdate, onDelete, insertPage)
        BlockType.SCAN -> ScanBlock(block, onUpdate, onDelete)
        BlockType.IMAGE -> PictureBlock(block, onUpdate, onDelete)

        else -> {
            TextBlockEditor(
                block = block,
                clozes = clozes,
                onUpdate = onUpdate,
                onDelete = onDelete,
                onAddCloze = onAddCloze,
                onClearClozes = onClearClozes,
                monospace = block.type == BlockType.CODE || block.type == BlockType.MATH,
            )
        }
    }
}

@Composable
private fun TextBlockEditor(
    block: Block,
    clozes: List<Cloze>,
    onUpdate: (Block) -> Unit,
    onDelete: () -> Unit,
    onAddCloze: (Int, Int) -> Unit,
    onClearClozes: () -> Unit,
    monospace: Boolean,
) {
    if (block.type == BlockType.FLIP || block.type == BlockType.LINK) {
        var input by remember(block.id) { mutableStateOf(block.content) }
        val flip = block.type == BlockType.FLIP
        Column {
            OutlinedTextField(input, { input = it; onUpdate(block.copy(content = it)) },
                label = { Text(if (flip) "首行写问题，换行写答案" else "网页地址 https://") },
                modifier = Modifier.fillMaxWidth(), minLines = if (flip) 3 else 1, singleLine = !flip)
            if (input.isNotBlank()) {
                if (flip) Flip(block.copy(content = input), false) else WebLink(input)
            }
            TextButton(onDelete) { Text("删除此块") }
        }
        return
    }
    var formatting by remember(block.id) { mutableStateOf(block.formatting) }
    var wordSheet by remember { mutableStateOf(false) }
    val clozeCount = clozes.size
    var preview by remember(block.id) { mutableStateOf(false) }
    var answers by remember(clozes, preview) { mutableStateOf(emptySet<Long>()) }
    val accent = MaterialTheme.colorScheme.primary
    var value by remember(block.id) {
        mutableStateOf(TextFieldValue(block.content, TextRange(block.content.length)))
    }

    // 独立保存「最近一次有效选区」，避免点击按钮时 TextField 失焦导致选区被清空
    var lastSelection by remember(block.id) { mutableStateOf<TextRange?>(null) }

    Column(Modifier.fillMaxWidth()) {
        if (block.type == BlockType.MATH && !preview) {
            Text("LaTeX 公式", style = MaterialTheme.typography.titleSmall)
            Formula(value.text)
        }
        if (wordSheet) WordSheet(value.text, clozes, { wordSheet = false }) { selected ->
            selected.forEach { onAddCloze(it.first, it.last + 1) }
            lastSelection = null
        }
        if (value.text.isNotBlank() && !preview && block.type == BlockType.TEXT) {
            TextButton({ wordSheet = true }) { Text("批量选词挖空") }
        }
        if (clozes.isNotEmpty()) {
            TextButton({ preview = !preview }) {
                Text(if (preview) "返回编辑" else "预览挖空 · $clozeCount 处")
            }
        }
        if (preview && clozes.isNotEmpty()) {
            com.rylan.kedu.ui.components.ClozeFlowText(
                content = value.text, formatting = formatting, code = block.type == BlockType.CODE,
                clozes = clozes,
                revealAll = false,
                revealedIds = answers,
                onToggle = { c -> answers = if (c.id in answers) answers - c.id else answers + c.id },
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                monospace = monospace,
            )
            Text("点按下划线揭开或盖回答案", style = MaterialTheme.typography.bodySmall)
            return@Column
        }
        val actions=LocalActions.current
        val range=lastSelection
        DisposableEffect(block.id,range,clozes,formatting) {
            if(block.type==BlockType.TEXT && range!=null && !range.collapsed && range.max<=value.text.length) {
                actions.value=SelectionActions(block.id,{ f ->
                    formatting=changeFormat(formatting,value.text.length,range.min,range.max,f)
                    onUpdate(block.copy(content=value.text,formatting=formatting))
                },if(clozes.none {it.startIndex<range.max && it.endIndex>range.min}) {{
                    onAddCloze(range.min,range.max)
                    lastSelection=null
                    value=value.copy(selection=TextRange(range.max))
                }} else null)
            }
            onDispose { if(actions.value?.id==block.id) actions.value=null }
        }
        OutlinedTextField(
            value = value,
            onValueChange = { new ->
                if (new.text != value.text) {
                    lastSelection = null
                    formatting = moveFormat(formatting, value.text, new.text)
                    onUpdate(block.copy(content = new.text, formatting = formatting))
                }
                value = new
                val s = new.selection
                lastSelection = s.takeUnless { it.collapsed }
            },
            visualTransformation = androidx.compose.ui.text.input.VisualTransformation { input ->
                val styled = androidx.compose.ui.text.buildAnnotatedString {
                    append(input)
                    decorate(input.text, formatting, block.type == BlockType.CODE, accent)
                    clozes.forEach { c ->
                        if (c.startIndex >= 0 && c.endIndex in (c.startIndex + 1)..input.length)
                            addStyle(androidx.compose.ui.text.SpanStyle(
                                background = accent.copy(alpha = .16f), color = accent,
                                textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline
                            ), c.startIndex, c.endIndex)
                    }
                }
                androidx.compose.ui.text.input.TransformedText(styled, androidx.compose.ui.text.input.OffsetMapping.Identity)
            },
            placeholder = {
                Text(
                    if (block.type == BlockType.MATH) "例如 \\frac{a}{b}" else if (block.type == BlockType.CODE) "输入代码" else "输入内容，选中文字可排版或挖空",
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            textStyle = MaterialTheme.typography.bodyLarge.copy(
                fontFamily = if (monospace) androidx.compose.ui.text.font.FontFamily.Monospace
                else androidx.compose.ui.text.font.FontFamily.Default,
            ),
            minLines = 2,
            modifier = Modifier.fillMaxWidth(),
        )

        Row(
            Modifier.fillMaxWidth().padding(top = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val sel = lastSelection
            val hasSelection = sel != null && sel.start != sel.end && sel.min >= 0
            if (hasSelection && clozes.none { it.startIndex < sel.max && it.endIndex > sel.min }) {
                TextButton(
                    onClick = {
                        // 用保存的选区，确保即使失焦也能正确挖空
                        val s = lastSelection
                        if (s != null && s.start != s.end) {
                            onAddCloze(s.min, s.max)
                            lastSelection = null
                            value = value.copy(selection = TextRange(s.max))
                        }
                    },
                ) { Text("设为挖空") }
            } else {
                Text(
                    text = if (clozeCount > 0) "已挖空 $clozeCount 处" else "选中文字可挖空",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.outline,
                    modifier = Modifier.padding(start = 12.dp),
                )
            }
            Spacer(Modifier.weight(1f))
            if (clozeCount > 0) {
                TextButton(onClick = onClearClozes) {
                    Text("清除挖空", style = MaterialTheme.typography.bodySmall)
                }
            }
            TextButton(onClick = onDelete) {
                Text("删除", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun BlockTypePicker(
    onPick: (BlockType) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("添加内容块") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                listOf(
                    BlockType.TEXT to "文本",
                    BlockType.FLIP to "翻面问答",
                    BlockType.LINK to "网页链接",
                    BlockType.IMAGE to "图片与胶带",
                    BlockType.SCAN to "文档扫描",
                    BlockType.PDF to "PDF 文档",
                    BlockType.ATTACHMENT to "文件附件",
                    BlockType.CODE to "代码",
                    BlockType.MATH to "公式",
                    BlockType.DIVIDER to "分隔线",
                ).forEach { (type, label) ->
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onPick(type) }
                            .padding(vertical = 14.dp),
                    )
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )
}
