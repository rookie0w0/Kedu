package com.rylan.kedu.ui.screens

import android.speech.tts.TextToSpeech
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.rylan.kedu.data.*
import com.rylan.kedu.ui.KeduViewModel

@Composable
internal fun DetailMenu(expanded:Boolean,close:()->Unit,blocks:List<Block>,blanks:List<Cloze>,
    vm:KeduViewModel,all:Boolean,reveal:(Boolean)->Unit,write:()->Unit,scratch:()->Unit,
    select:(String)->Unit,info:()->Unit) {
    var previous by remember {mutableStateOf<Boolean?>(null)}
    var redo by remember {mutableStateOf<Boolean?>(null)}
    val context=LocalContext.current
    val prefs=remember {context.getSharedPreferences("detail",0)}
    var quick by remember {mutableStateOf(prefs.getBoolean("quick",true))}
    var customize by remember {mutableStateOf(false)}
    var actions by remember {mutableStateOf(false)}
    fun change(value:Boolean) {
        if(all!=value){ previous=all;redo=null;reveal(value) }
        close()
    }
    DropdownMenu(expanded,{close();customize=false;actions=false},Modifier.width(246.dp),shape=RoundedCornerShape(28.dp)) {
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly) {
            IconButton({redo=all;reveal(previous!!);previous=null},enabled=previous!=null){Icon(Icons.Default.Undo,"撤销显隐")}
            IconButton({previous=all;reveal(redo!!);redo=null},enabled=redo!=null){Icon(Icons.Default.Redo,"重做显隐")}
            IconButton({change(true)}){Icon(Icons.Default.Visibility,"显示全部")}
            IconButton({change(false)}){Icon(Icons.Default.VisibilityOff,"隐藏全部")}
        }
        HorizontalDivider()
        if(quick) Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly) {
            listOf("搜索","朗读").forEach { label ->
                TextButton({close();select(label)}) {Text(label)}
            }
        }
        DropdownMenuItem({Text(if(all)"全部盖回" else "揭示答案")},{change(!all)})
        listOf("切换为默写","多选","选词操作","草稿","卡面书写","目录").forEachIndexed { i,label ->
            DropdownMenuItem({Text(label)},{
                close()
                when(label) {
                    "草稿" -> scratch()
                    "卡面书写" -> write()
                    else -> select(label)
                }
            },leadingIcon={Icon(listOf(Icons.Default.EditNote,Icons.Default.Checklist,Icons.Default.GridView,
                Icons.Default.Draw,Icons.Default.Edit,Icons.Default.List)[i],null)})
        }
        HorizontalDivider()
        DropdownMenuItem({Text("动作")},{actions=!actions})
        if(actions) {
            DropdownMenuItem({Text("复制正文")},{close();select("复制正文")})
            DropdownMenuItem({Text("复习计划与分类")},{close();info()})
        }
        DropdownMenuItem({Text("自定义工具栏")},{customize=!customize})
        if(customize) DropdownMenuItem({Text("搜索与朗读快捷栏")},{
            quick=!quick;prefs.edit().putBoolean("quick",quick).apply()
        },trailingIcon={Switch(quick,null)})
        if(!quick) listOf("搜索","朗读").forEach { label -> DropdownMenuItem({Text(label)},{close();select(label)}) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DetailAction(tool:String,close:()->Unit,blocks:List<Block>,blanks:List<Cloze>,vm:KeduViewModel) {
    if(tool.isEmpty()) return
    val context=LocalContext.current
    val texts=blocks.filter { !it.type.hasFile && it.content.isNotBlank() }
    val body=texts.joinToString("\n"){it.content}
    var input by remember {mutableStateOf("")}
    var answer by remember {mutableStateOf(false)}
    var selected by remember {mutableStateOf(emptySet<Long>())}
    var focus by remember {mutableStateOf<Block?>(null)}
    fun copy(value:String) {
        context.getSystemService(android.content.ClipboardManager::class.java)?.setPrimaryClip(android.content.ClipData.newPlainText("卡片",value))
        close()
    }
    if(tool=="复制正文") {LaunchedEffect(Unit){copy(body)};return}
    if(tool=="选词操作") focus?.let { block ->
        WordSheet(block.content,blanks.filter {it.blockId==block.id},close) { ranges ->
            ranges.forEach {vm.addCloze(block.id,it.first,it.last+1)}
            close()
        }
        return
    }
    ModalBottomSheet(close,sheetState=rememberModalBottomSheetState(skipPartiallyExpanded=true)) {
        Column(Modifier.fillMaxWidth().padding(horizontal=20.dp).imePadding().navigationBarsPadding()
            .verticalScroll(rememberScrollState()).padding(bottom=24.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
            Text(tool,style=MaterialTheme.typography.titleLarge)
            when(tool) {
                "朗读" -> {
                    var ready by remember { mutableStateOf<Int?>(null) }
                    val voice=remember { TextToSpeech(context){ready=it} }
                    DisposableEffect(voice){onDispose{voice.stop();voice.shutdown()}}
                    var error by remember {mutableStateOf(false)}
                    if(ready==TextToSpeech.SUCCESS && !error && body.isNotBlank()) {
                        Button({
                            voice.stop()
                            body.chunked(3000).forEachIndexed {i,line->
                                if(voice.speak(line,TextToSpeech.QUEUE_ADD,null,"part$i")==TextToSpeech.ERROR) error=true
                            }
                        }){Text("朗读全文（含答案）")}
                        TextButton({voice.stop()}){Text("停止")}
                    } else Text(if(ready==null)"准备中…" else "没有可朗读的内容或系统语音不可用")
                }
                "切换为默写" -> {
                    OutlinedTextField(input,{input=it},Modifier.fillMaxWidth(),minLines=5,placeholder={Text("凭记忆写下内容")})
                    Button({answer=!answer}){Text(if(answer)"收起原文" else "对照原文")}
                    if(answer) Text(body)
                }
                else -> {
                    if(tool=="搜索") OutlinedTextField(input,{input=it},Modifier.fillMaxWidth(),placeholder={Text("搜索正文")})
                    if(tool=="多选") Button({copy(texts.filter {it.id in selected}.joinToString("\n"){it.content})},enabled=selected.isNotEmpty()){Text("复制所选 · ${selected.size}")}
                    if(tool=="选词操作") Text("选择段落，批量添加挖空")
                    val list=if(tool=="目录") blocks else texts.filter {it.content.contains(input,true)}
                    if(list.isEmpty()) Text("没有匹配的内容")
                    list.forEachIndexed { i,b ->
                        val label=if(b.type.hasFile) excerpt(b,emptyList()) else b.content.take(56)
                        TextButton({
                            if(tool=="多选") selected=if(b.id in selected)selected-b.id else selected+b.id
                            else focus=if(focus==b)null else b
                        }) {Text((if(b.id in selected)"✓ " else "")+"${i+1}   $label")}
                        if(focus==b) StudyContent(listOf(b),blanks,false)
                    }
                }
            }
        }
    }
}
