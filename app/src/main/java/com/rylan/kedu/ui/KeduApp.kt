package com.rylan.kedu.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.*
import androidx.compose.foundation.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.rylan.kedu.data.*
import com.rylan.kedu.data.Card
import com.rylan.kedu.domain.*
import java.time.*

import com.rylan.kedu.ui.screens.*
import androidx.activity.compose.BackHandler
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalContext

@Composable
fun Glass(modifier:Modifier=Modifier,content:@Composable RowScope.()->Unit) {
    Surface(modifier,shape=CircleShape,color=MaterialTheme.colorScheme.surface.copy(alpha=.94f),
        border=BorderStroke(1.dp,Color.White.copy(alpha=.56f)),shadowElevation=5.dp) {
        Row(Modifier.padding(2.dp),verticalAlignment=Alignment.CenterVertically,
            horizontalArrangement=Arrangement.SpaceEvenly,content=content)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KeduApp(vm:KeduViewModel,isWide:Boolean,onOpenCard:(Long)->Unit,onCreateCard:(Long)->Unit,
            onOpenReview:(Set<Long>)->Unit,onOpenTrash:()->Unit,onOpenPlans:()->Unit) {
    val cards by vm.allCards.collectAsState()
    val due by vm.dueCards.collectAsState()
    val tags by vm.tags.collectAsState()
    val plans by vm.plans.collectAsState()
    val tree=remember(tags){ TagTree(tags) }
    val planMap=remember(plans){ plans.associateBy { it.id } }
    val blocks by remember(vm){vm.repo.libraryBlocks()}.collectAsState(emptyList())
    val history by remember(vm){vm.repo.history()}.collectAsState(emptyList())
    val byCard=remember(blocks){blocks.groupBy { it.block.cardId }}
    var filter by rememberSaveable { mutableStateOf(Criteria()) }
    val subset=remember(cards,filter,tree,planMap){cards.filter {filter.accepts(it,tree,planMap)}}
    val ids=remember(subset){subset.map {it.id}.toSet()}
    val logs=remember(history,ids){history.filter {it.cardId in ids}}
    val today=due.filter {it.id in ids}
    var tab by rememberSaveable { mutableStateOf("卡片") }
    var searching by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var sheet by rememberSaveable { mutableStateOf("") }
    val prefs=LocalContext.current.getSharedPreferences("library",0)
    val flags=remember { mutableStateMapOf<String,Boolean>().apply {
        listOf("周一起始","启用卡片预测","单列布局").forEach { put(it,prefs.getBoolean(it,false)) }
    } }
    val open=onOpenCard
    val visible=remember(subset,searching,query,byCard,tree,tab,logs,today){
        when {
            searching -> subset.filter { c ->
                val text=query.trim()
                listOf(c.title,c.folder,tree.path(c.tagId)).any {it.contains(text,true)} ||
                    byCard[c.id].orEmpty().any { !it.block.type.hasFile && it.block.content.contains(text,true) }
            }
            tab=="今日" -> today
            tab=="最近浏览" -> {
                val index=subset.associateBy {it.id}
                logs.map {it.cardId}.distinct().mapNotNull(index::get)
            }
            else -> subset
        }
    }
    fun back() { if(searching){ searching=false; query="" } else tab="卡片" }
    BackHandler(searching || tab!="卡片"){back()}
    val pages=listOf("卡片","今日","统计","日历","更多")
    val icons=listOf(Icons.Outlined.Style,Icons.Outlined.WbSunny,Icons.Outlined.BarChart,Icons.Outlined.CalendarMonth,Icons.Outlined.UnfoldMore)
    Box(Modifier.fillMaxSize().background(if(MaterialTheme.colorScheme.background.red>.6f) Color(0xffedeff2)
        else MaterialTheme.colorScheme.background).safeDrawingPadding()) {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().padding(16.dp,12.dp),verticalAlignment=Alignment.CenterVertically) {
                if(searching) {
                    val focus=remember { FocusRequester() }
                    OutlinedTextField(query,{query=it},Modifier.weight(1f).focusRequester(focus),singleLine=true,
                        placeholder={Text("搜索卡片")},shape=CircleShape,leadingIcon={Icon(Icons.Outlined.Search,null)})
                    LaunchedEffect(Unit){focus.requestFocus()}
                    IconButton({back()}) { Icon(Icons.Outlined.Close,"关闭搜索") }
                } else {
                    if(tab !in pages) IconButton({back()}) { Icon(Icons.Outlined.ArrowBack,"回到卡片") }
                    Text(tab,Modifier.weight(1f),style=MaterialTheme.typography.headlineMedium,fontWeight=FontWeight.Bold,maxLines=1)
                    if(tab in pages || tab=="最近浏览") Glass {
                        IconButton({sheet="过滤"}) {Icon(Icons.Outlined.FilterList,"过滤条件")}
                    }
                    Spacer(Modifier.width(10.dp))
                    Glass {
                        IconButton({searching=true}) { Icon(Icons.Outlined.Search,"搜索") }
                        IconButton({sheet="更多"}) { Icon(Icons.Outlined.MoreHoriz,"更多选项") }
                    }
                }
            }
            if((searching || filter.count>0) && (searching || tab in pages || tab=="最近浏览")) Row(Modifier.padding(horizontal=16.dp)) {
                AssistChip({sheet="过滤"},{Text(if(filter.count==0) "＋ 过滤卡片" else "筛选 · ${filter.count} 项")})
                if(filter.count>0) TextButton({filter=Criteria()}) { Text("清除") }
            }
            when {
                !searching && tab=="设置" -> MineScreen(vm,onOpenTrash,onOpenPlans)
                !searching && tab=="标签" -> TagsScreen(vm,open)
                !searching && tab=="统计" -> Insights(subset,logs)
                !searching && tab=="日历" -> StudyMonth(subset,logs,planMap,flags["周一起始"]==true,flags["启用卡片预测"]==true,open)
                visible.isEmpty() -> Column(Modifier.fillMaxSize().padding(bottom=80.dp),Arrangement.Center,Alignment.CenterHorizontally) {
                    Icon(Icons.Outlined.Inbox,null,Modifier.size(58.dp),tint=Color.Gray)
                    Text(when {
                        searching || filter.count>0 -> "没有符合条件的卡片"
                        tab=="今日" -> "没有待复习卡片"
                        tab=="最近浏览" -> "暂无浏览记录"
                        else -> "还没有卡片"
                    },fontWeight=FontWeight.Bold)
                    if(tab=="今日" && !searching) Text("设置计划后，到期卡片会在这里出现",style=MaterialTheme.typography.bodySmall)
                    if(!searching && tab=="卡片" && filter.count==0) TextButton({sheet="新建"}) {Text("创建第一张卡片")}
                }
                else -> {
                    if(!searching && tab=="今日") Row(Modifier.fillMaxWidth().padding(horizontal=18.dp),
                        verticalAlignment=Alignment.CenterVertically) {
                        Text("待复习 · ${today.size} 张",Modifier.weight(1f),color=MaterialTheme.colorScheme.onSurfaceVariant)
                        FilledTonalButton({onOpenReview(today.map {it.id}.toSet())}) {
                            Icon(Icons.Outlined.PlayArrow,null)
                            Text("开始复习")
                        }
                    }
                    key(tab,searching) { Board(visible,byCard,tree,planMap,!searching && tab in listOf("卡片","今日") && flags["单列布局"]!=true,isWide,open) }
                }
            }
        }
        if(!searching && tab in pages) Row(Modifier.align(Alignment.BottomCenter).widthIn(max=480.dp).fillMaxWidth().padding(16.dp),
            verticalAlignment=Alignment.CenterVertically) {
            Glass(Modifier.weight(1f)) {
                pages.forEachIndexed { i,name ->
                    IconButton({if(i==4) sheet="更多" else tab=name},Modifier.weight(1f).height(52.dp)
                        .background(if(tab==name) MaterialTheme.colorScheme.primary.copy(.11f) else Color.Transparent,CircleShape)) {
                        Icon(icons[i],name,tint=if(tab==name) MaterialTheme.colorScheme.primary else LocalContentColor.current)
                    }
                }
            }
            Spacer(Modifier.width(10.dp))
            FloatingActionButton({sheet="新建"},shape=CircleShape,containerColor=Color(0xff49b59f),contentColor=Color.White) {
                Icon(Icons.Outlined.Add,"新建卡片",Modifier.size(32.dp))
            }
        }
    }
    when(sheet) {
        "新建" -> LaunchedEffect(Unit) {
            val id=vm.repo.createCard("",filter.tag,null,drafting=true)
            sheet=""
            onCreateCard(id)
        }
        "过滤" -> ModalBottomSheet({sheet=""},sheetState=rememberModalBottomSheetState(skipPartiallyExpanded=true)) {
            Filters(filter,cards,tree){ filter=it; sheet="" }
        }
        "更多" -> ModalBottomSheet({sheet=""},sheetState=rememberModalBottomSheetState(skipPartiallyExpanded=true)) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal=20.dp).navigationBarsPadding()) {
                Text("显示偏好",style=MaterialTheme.typography.labelLarge,color=MaterialTheme.colorScheme.primary)
                listOf("单列布局","周一起始","启用卡片预测").forEach { name ->
                    val checked=flags[name]==true
                    Row(Modifier.fillMaxWidth().clickable {
                        flags[name]=!checked; prefs.edit().putBoolean(name,!checked).apply()
                    }.padding(vertical=6.dp),verticalAlignment=Alignment.CenterVertically) {
                        Text(name,Modifier.weight(1f)); Switch(checked,null)
                    }
                }
                HorizontalDivider(Modifier.padding(vertical=10.dp))
                Text("卡片管理",style=MaterialTheme.typography.labelLarge,color=MaterialTheme.colorScheme.primary)
                val shortcuts=listOf("计划" to Icons.Outlined.EventNote,"标签" to Icons.Outlined.Label,
                    "最近浏览" to Icons.Outlined.History,"随机抽卡" to Icons.Outlined.Shuffle,
                    "废纸篓" to Icons.Outlined.DeleteOutline,"设置与备份导入" to Icons.Outlined.Settings)
                shortcuts.forEach { (name,icon) ->
                    DropdownMenuItem({Text(name)},leadingIcon={Icon(icon,null)},enabled=name!="随机抽卡" || visible.isNotEmpty(),onClick={
                        sheet=""
                        when(name) {
                            "计划" -> onOpenPlans()
                            "废纸篓" -> onOpenTrash()
                            "随机抽卡" -> visible.randomOrNull()?.let { onOpenCard(it.id) }
                            else -> tab=if(name.startsWith("设置")) "设置" else name
                        }
                    })
                }
            }
        }
    }
}
