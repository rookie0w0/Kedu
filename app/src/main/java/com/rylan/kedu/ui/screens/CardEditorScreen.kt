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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.input.key.*
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics

private class SelectionActions(val id:Long, val format:(Format)->Unit, val blank:(()->Unit)?)
private val LocalActions = compositionLocalOf<MutableState<SelectionActions?>> { error("No editor") }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CardEditorScreen(
    vm: KeduViewModel,
    cardId: Long,
    creating: Boolean = false,
    onBack: () -> Unit,
) {
    val content by remember(cardId) { vm.repo.observeBlocksWithClozes(cardId) }
        .collectAsState(initial = emptyList<Block>() to emptyList<Cloze>())
    val (blocks, clozes) = content
    val scroll = rememberScrollState()
    var pendingAppend by remember { mutableStateOf(false) }
    fun append(type: BlockType) {
        pendingAppend = true
        vm.addBlock(cardId, type)
    }
    LaunchedEffect(blocks.lastOrNull()?.id) {
        if (pendingAppend) {
            pendingAppend = false
            withFrameNanos { }
            scroll.animateScrollTo(scroll.maxValue)
        }
    }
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

    var board by remember { mutableStateOf(false) }
    var paste by remember { mutableStateOf(false) }
    fun insertPicture(name:String) {
        pendingAppend=true
        vm.insertPage(cardId,name)
    }
    val drop=Modifier.imageDrop(paste,{paste=false},::insertPicture)
    if(board) Whiteboard({board=false},::insertPicture)
    var shortcuts by remember { mutableStateOf(false) }
    if (shortcuts) AlertDialog(
        onDismissRequest = { shortcuts = false },
        title = { Text("外接键盘快捷键") },
        text = { Text("Ctrl + S    保存并退出\nCtrl + Enter    追加文本块\n\n选中文字后\nCtrl + B    粗体\nCtrl + I    斜体\nCtrl + U    下划线") },
        confirmButton = { TextButton({ shortcuts = false }) { Text("知道了") } }
    )
    var info by remember { mutableStateOf(false) }
    if(info) card?.let { c ->
        CardInfo(c.copy(title=title),plans,vm,{ info=false },onDeleted=onBack) { card=it; vm.updateCard(it) }
    }
    var leaving by remember { mutableStateOf(false) }
    fun finish() {
        if(leaving) return
        val current=card ?: return
        leaving=true
        if(!creating) {
            vm.updateCard(current.copy(title=title.trim().ifBlank { "未命名" }))
            onBack()
            return
        }
        scope.launch {
            val saved=vm.repo.loadDetail(cardId)
            if(creating && title.isBlank() && saved!=null &&
                saved.blocks.all { it.type==BlockType.TEXT && it.content.isBlank() }) {
                vm.repo.hardDeleteCard(cardId)
            } else {
                val chosen=current.planId?.let { vm.repo.getPlan(it) }
                vm.repo.updateCard(current.copy(
                    title=title.trim().ifBlank { "未命名" },
                    nextReviewAt=chosen?.let {com.rylan.kedu.domain.Scheduler.initialReviewAt(it)}
                ))
            }
            onBack()
        }
    }
    androidx.activity.compose.BackHandler { finish() }
    val titleFocus=remember { FocusRequester() }
    val newBlank=creating && title.isBlank() && blocks.size<=1 &&
        blocks.all { it.type==BlockType.TEXT && it.content.isBlank() }
    var introduceBody by remember { mutableStateOf(false) }
    var bodyShown by rememberSaveable { mutableStateOf(false) }
    val actions=remember { mutableStateOf<SelectionActions?>(null) }
    val keyboard=androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    val typing=WindowInsets.ime.getBottom(androidx.compose.ui.platform.LocalDensity.current)>0
    val focus = LocalFocusManager.current
    LaunchedEffect(card!=null) {
        if(creating && card!=null && title.isEmpty()) {
            titleFocus.requestFocus()
            keyboard?.show()
        }
    }
    LaunchedEffect(introduceBody) {
        if(introduceBody) {
            withFrameNanos { }
            bodyShown=true
            focus.moveFocus(FocusDirection.Next)
            introduceBody=false
        }
    }
    var expanded by rememberSaveable { mutableStateOf(!creating) }
    var scratch by rememberSaveable { mutableStateOf(false) }
    val session = remember(cardId) { ScratchSession() }
    var fraction by rememberSaveable { mutableFloatStateOf(.52f) }
    BoxWithConstraints(Modifier.fillMaxSize().then(drop).onPreviewKeyEvent { event ->
        if (event.type != KeyEventType.KeyDown || !event.isCtrlPressed || event.isAltPressed) false
        else when (event.key) {
            Key.S -> { finish(); true }
            Key.Enter -> { append(BlockType.TEXT); true }
            Key.B -> actions.value?.let { it.format(Format.Bold); true } ?: false
            Key.I -> actions.value?.let { it.format(Format.Italic); true } ?: false
            Key.U -> actions.value?.let { it.format(Format.Underline); true } ?: false
            else -> false
        }
    }) {
        val paneWidth = (maxWidth - 68.dp).value.coerceAtLeast(1f)
        val pixels = with(androidx.compose.ui.platform.LocalDensity.current) { paneWidth.dp.toPx() }
        val minShare = (330f / paneWidth).coerceIn(.30f, .50f)
        val share = fraction.coerceIn(minShare, 1f - minShare)
        val tablet = maxWidth >= 760.dp
        val split = tablet && expanded
        CompositionLocalProvider(LocalActions provides actions) {
        Scaffold(
            containerColor=if(MaterialTheme.colorScheme.background.red>.6f)
                androidx.compose.ui.graphics.Color(0xffedeff2) else MaterialTheme.colorScheme.background,
            topBar = {
                Row(Modifier.statusBarsPadding().fillMaxWidth().padding(6.dp),verticalAlignment=Alignment.CenterVertically) {
                    Glass { IconButton({finish()},Modifier.size(42.dp)) {Icon(Icons.Outlined.Close,"返回")} }
                    Spacer(Modifier.width(5.dp))
                    Glass { card?.let { c -> HeartMenu(c.copy(title=title)) { card=it;vm.updateCard(it) } } }
                    Spacer(Modifier.width(6.dp))
                    if(creating) Spacer(Modifier.weight(1f)) else Text("编辑卡片",Modifier.weight(1f),maxLines=1,style=MaterialTheme.typography.titleSmall)
                    if (tablet) {
                        TextButton({ expanded = !expanded }) {
                            Icon(Icons.Outlined.VerticalSplit, null)
                            Spacer(Modifier.width(4.dp))
                            Text(if (split) "专注编辑" else "打开侧栏")
                        }
                    }
                    Glass {
                    androidx.compose.foundation.layout.Box {
                        IconButton({menuOpen=true}) {Icon(Icons.Outlined.MoreHoriz,"更多")}
                        DropdownMenu(menuOpen,{menuOpen=false}) {
                            DropdownMenuItem({Text("手写插入")},{ menuOpen=false; board=true })
                            DropdownMenuItem({Text("粘贴图片")},{ menuOpen=false; paste=true })
                            DropdownMenuItem({Text("键盘快捷键")},{ menuOpen=false; shortcuts=true })
                            DropdownMenuItem({Text("删除卡片")},{
                                menuOpen=false
                                scope.launch { vm.repo.softDeleteCard(cardId); onBack() }
                            })
                        }
                    }
                    IconButton({info=true}) { Icon(Icons.Outlined.Info,"卡片信息") }
                    }
                    Spacer(Modifier.width(5.dp))
                    androidx.compose.material3.FilledIconButton({finish()},colors=androidx.compose.material3.IconButtonDefaults.filledIconButtonColors(containerColor=androidx.compose.ui.graphics.Color(0xff48b69f))) {Icon(Icons.Outlined.Check,"完成编辑")}
                }
            },
            bottomBar = {
                Box(Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(8.dp),contentAlignment=Alignment.Center) {
                    Glass(Modifier.widthIn(max = 760.dp)) {
                        val selected=actions.value
                        if(selected!=null) {
                            Row(Modifier.weight(1f).horizontalScroll(rememberScrollState())) {
                                selected.blank?.let { TextButton(it){Text("挖空")} }
                                Format.entries.forEach { f -> TextButton({ selected.format(f) }){Text(f.label)} }
                            }
                            IconButton({actions.value=null}) {Icon(Icons.Outlined.Close,"收起排版")}
                        } else {
                            Row(Modifier.weight(1f,false).horizontalScroll(rememberScrollState())) {
                            IconButton({showBlocks=true}) {Icon(Icons.Outlined.Add,"添加块")}
                            IconButton({if(newBlank && blocks.isNotEmpty()) introduceBody=true else append(BlockType.TEXT)}) {Icon(Icons.Outlined.PostAdd,"文本")}
                            IconButton({append(BlockType.IMAGE)}) {Icon(Icons.Outlined.Image,"图片与胶带")}
                            if(typing) IconButton({keyboard?.hide();board=true}) {Icon(Icons.Outlined.Draw,"手写插入")}
                            if(tablet && typing) IconButton({paste=true}) {Icon(Icons.Outlined.ContentPaste,"粘贴图片")}
                            if(tablet || !typing) IconButton({append(BlockType.DIVIDER)}) {Icon(Icons.Outlined.HorizontalRule,"分隔线")}
                            if (typing) {
                                IconButton({append(BlockType.FLIP)}) {Icon(Icons.Outlined.SwapHoriz,"翻面问答")}
                            }
                            if (typing) {
                                IconButton({append(BlockType.MATH)}) {Icon(Icons.Outlined.Functions,"公式")}
                                IconButton({append(BlockType.CODE)}) {Icon(Icons.Outlined.Code,"代码")}
                                IconButton({append(BlockType.PDF)}) {Icon(Icons.Outlined.PictureAsPdf,"PDF 文档")}
                                IconButton({append(BlockType.SCAN)}) {Icon(Icons.Outlined.DocumentScanner,"文档扫描")}
                                IconButton({append(BlockType.ATTACHMENT)}) {Icon(Icons.Outlined.AttachFile,"文件附件")}
                            }
                            }
                            if(typing) {
                                IconButton({keyboard?.hide()}) {Icon(Icons.Outlined.KeyboardHide,"收起键盘")}
                            }
                        }
                    }
                }
            }
        ) { padding ->
            Row(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding)
                .padding(horizontal = if (tablet) 20.dp else 12.dp),
                horizontalArrangement = Arrangement.Center) {
            Column(
                Modifier.weight(share, fill = split)
                    .widthIn(max = if (split) 960.dp else 760.dp)
                    .fillMaxSize().verticalScroll(scroll).padding(vertical = 8.dp),
            ) {
                androidx.compose.material3.TextField(
                    colors = paperColors(),
                    value = title,
                    onValueChange = {
                        title = it
                        card?.let { c -> vm.updateCard(c.copy(title = it)) }
                    },
                    enabled=card!=null,
                    singleLine=creating,
                    keyboardOptions=KeyboardOptions(imeAction=ImeAction.Next),
                    keyboardActions=KeyboardActions(onNext={introduceBody=true}),
                    placeholder = { if(!creating) Text("卡片标题") },
                    textStyle = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.fillMaxWidth().focusRequester(titleFocus).background(MaterialTheme.colorScheme.onSurface.copy(alpha=.045f),androidx.compose.foundation.shape.RoundedCornerShape(14.dp)),
                )

                if (tags.isNotEmpty() && !newBlank) {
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


                Spacer(Modifier.height(8.dp))

                if(!newBlank || introduceBody || bodyShown) blocks.forEach { block -> androidx.compose.runtime.key(block.id) {
                    androidx.compose.material3.Surface(
                        shape=androidx.compose.foundation.shape.RoundedCornerShape(14.dp),
                        color=MaterialTheme.colorScheme.onSurface.copy(alpha=.045f)) {
                    BlockEditor(
                        block = block,
                        clozes = clozes.filter { it.blockId == block.id },
                        onUpdate = { vm.updateBlock(it) },
                        insertPage = { vm.insertPage(cardId, it) },
                        onDelete = { vm.deleteBlock(block.id) },
                        onAddCloze = { s, e -> vm.addCloze(block.id, s, e) },
                        onClearClozes = { vm.clearClozes(block.id) },
                    )
                    }
                    Spacer(Modifier.height(8.dp))
                } }

                if (showBlocks) {
                    BlockTypePicker(
                        onPick = { type ->
                            append(type)
                            showBlocks = false
                        },
                        onDismiss = { showBlocks = false },
                    )
                }

                Spacer(Modifier.height(36.dp))
            }
            if (split) Box(
                Modifier.width(28.dp).fillMaxHeight().semantics { contentDescription = "调整分栏宽度" }
                    .draggable(rememberDraggableState { dx ->
                        fraction = (fraction.coerceIn(minShare, 1f - minShare) + dx / pixels)
                            .coerceIn(minShare, 1f - minShare)
                    }, Orientation.Horizontal)
                    .clickable(onClickLabel = "均分两栏") { fraction = .5f },
                contentAlignment = Alignment.Center
            ) {
                Box(Modifier.width(4.dp).height(48.dp).background(MaterialTheme.colorScheme.outlineVariant, CircleShape))
            }
            if (split) EditorPane(Modifier.weight(1f - share).fillMaxHeight(), title, blocks, clozes, session, scratch,
                onChange = { writing ->
                    scratch = writing
                    if (writing) {
                        focus.clearFocus()
                        keyboard?.hide()
                    }
                }, close = { expanded = false })
            }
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
        if (lastSelection!=null && !preview && block.type == BlockType.TEXT) {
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
        androidx.compose.material3.TextField(
            colors = paperColors(),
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
                    if (block.type == BlockType.MATH) "例如 \\frac{a}{b}" else if (block.type == BlockType.CODE) "输入代码" else "正文",
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            textStyle = MaterialTheme.typography.bodyLarge.copy(
                fontFamily = if (monospace) androidx.compose.ui.text.font.FontFamily.Monospace
                else androidx.compose.ui.text.font.FontFamily.Default,
            ),
            minLines = 1,
            modifier = Modifier.fillMaxWidth().onFocusChanged {
                if (!it.isFocused && actions.value?.id == block.id) {
                    lastSelection = null
                }
            },
        )

        if(value.text.isNotBlank() || block.type!=BlockType.TEXT) Row(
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

@Composable
private fun paperColors(): androidx.compose.material3.TextFieldColors {
    val clear = androidx.compose.ui.graphics.Color.Transparent
    return androidx.compose.material3.TextFieldDefaults.colors(
        focusedContainerColor=clear,unfocusedContainerColor=clear,
        focusedIndicatorColor=clear,unfocusedIndicatorColor=clear
    )
}
