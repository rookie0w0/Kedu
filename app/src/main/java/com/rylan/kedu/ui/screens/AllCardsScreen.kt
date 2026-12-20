package com.rylan.kedu.ui.screens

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
import com.rylan.kedu.ui.components.decorate
import androidx.compose.ui.text.buildAnnotatedString

import androidx.compose.foundation.lazy.grid.*
import androidx.compose.material.icons.filled.Favorite

val hearts = listOf("无","红色","粉色","橙色","绿色","薄荷","蓝色","紫色")
val inks = listOf(Color.Gray,Color(0xffec4943),Color(0xffe67bb4),Color(0xfff39240),
    Color(0xff53bc63),Color(0xff43b59e),Color(0xff478ed8),Color(0xffbf46ce))

fun Card.status(plans: Map<Long,Plan>) = when {
    completed -> "已完成"
    plans[planId] == null -> "无计划"
    plans[planId]?.paused == true -> "暂停复习"
    else -> "正常复习"
}

data class Criteria(val mark:Int=0, val folder:String="", val tag:Long?=null,
                    val state:String="", val any:Boolean=false):java.io.Serializable {
    val count get() = listOf(mark!=0,folder.isNotEmpty(),tag!=null,state.isNotEmpty()).count { it }
    fun accepts(c:Card, tree:TagTree, plans:Map<Long,Plan>):Boolean {
        val checks = listOfNotNull(
            if(mark!=0) c.mark==mark else null,
            if(folder.isNotEmpty()) c.folder==folder else null,
            tag?.let { id -> tree.lineage(c.tagId).any { it.id==id } },
            if(state.isNotEmpty()) c.status(plans)==state else null)
        return checks.isEmpty() || if(any) checks.any { it } else checks.all { it }
    }
}

fun excerpt(block:Block, blanks:List<Cloze>):String = when(block.type) {
    BlockType.FLIP -> block.content.substringBefore('\n')
    BlockType.SCAN -> "▧ 扫描件"
    BlockType.IMAGE -> "▧ 图片"
    BlockType.PDF -> "▧ PDF"
    BlockType.ATTACHMENT -> "▧ 附件"
    BlockType.DIVIDER -> "────────"
    else -> StringBuilder(block.content.take(320)).apply {
        blanks.forEach { b ->
            for(i in b.startIndex.coerceAtLeast(0) until minOf(length,b.endIndex)) setCharAt(i,'＿')
        }
    }.toString()
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Choices(title:String, labels:List<String>, selected:Int, heartsMode:Boolean=false, click:(Int)->Unit) {
    Text(title,fontWeight=FontWeight.Bold,modifier=Modifier.padding(top=12.dp))
    FlowRow(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
        labels.forEachIndexed { i,label ->
            FilterChip(i==selected,{click(i)}, { Text(label) },shape=CircleShape,
                leadingIcon=if(heartsMode && i>0) { { Icon(Icons.Filled.Favorite,null,tint=inks[i],modifier=Modifier.size(17.dp)) } } else null)
        }
    }
}

@Composable
fun Filters(current:Criteria,cards:List<Card>,tree:TagTree,apply:(Criteria)->Unit) {
    var f by rememberSaveable { mutableStateOf(current) }
    val folders = cards.map { it.folder }.filter(String::isNotBlank).distinct().sorted()
    val states = listOf("正常复习","暂停复习","无计划","已完成")
    Column(Modifier.padding(horizontal=20.dp).navigationBarsPadding()) {
        Row(verticalAlignment=Alignment.CenterVertically) {
            Text("过滤条件",Modifier.weight(1f),style=MaterialTheme.typography.titleLarge)
            TextButton({f=f.copy(any=!f.any)}) { Text(if(f.any)"任一符合" else "全部符合") }
        }
        Column(Modifier.weight(1f,false).verticalScroll(rememberScrollState())) {
            Choices("标记",listOf("全部")+hearts.drop(1),f.mark,true) { f=f.copy(mark=it) }
            if(folders.isNotEmpty()) Choices("文件夹",listOf("全部")+folders,folders.indexOf(f.folder)+1) {
                f=f.copy(folder=folders.getOrNull(it-1).orEmpty())
            }
            val tags=tree.ordered
            if(tags.isNotEmpty()) Choices("标签 · 包含子标签",listOf("全部")+tags.map { tree.path(it.id) },tags.indexOfFirst { it.id==f.tag }+1) {
                f=f.copy(tag=tags.getOrNull(it-1)?.id)
            }
            Choices("复习状态",listOf("全部")+states,states.indexOf(f.state)+1) { f=f.copy(state=states.getOrNull(it-1).orEmpty()) }
        }
        Row(Modifier.padding(vertical=12.dp)) {
            TextButton({ f=Criteria() }) { Text("重置") }
            Button({apply(f)},Modifier.weight(1f)) { Text("应用筛选") }
        }
    }
}

@Composable
fun Board(cards:List<Card>, previews:Map<Long,List<LibraryBlock>>, tree:TagTree, plans:Map<Long,Plan>,
          grid:Boolean, wide:Boolean, open:(Long)->Unit) {
    LazyVerticalGrid(if(!grid) GridCells.Fixed(1) else if(wide) GridCells.Adaptive(190.dp) else GridCells.Fixed(2),
        contentPadding=PaddingValues(16.dp,8.dp,16.dp,112.dp),
        horizontalArrangement=Arrangement.spacedBy(10.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
        items(cards,key={it.id}) { c ->
            Surface({open(c.id)},shape=RoundedCornerShape(20.dp),shadowElevation=1.dp) {
                Column(Modifier.then(if(grid) Modifier.height(246.dp) else Modifier).padding(14.dp)) {
                    Row {
                        Text(c.title.ifBlank { "未命名" },Modifier.weight(1f),fontWeight=FontWeight.Bold,maxLines=2,overflow=TextOverflow.Ellipsis)
                        if(c.mark in 1..7) Icon(Icons.Filled.Favorite,hearts[c.mark],Modifier.size(17.dp),inks[c.mark])
                    }
                    if(grid) HorizontalDivider(Modifier.padding(vertical=9.dp),color=MaterialTheme.colorScheme.outlineVariant.copy(alpha=.5f))
                    val accent=MaterialTheme.colorScheme.primary
                    val source=previews[c.id]
                    val summary=remember(source,accent) {
                        buildAnnotatedString {
                            for ((block,masks) in source.orEmpty()) {
                                val text=excerpt(block,masks).take(320)
                                if(text.isBlank()) continue
                                if(length>0) append("\n")
                                append(buildAnnotatedString {
                                    append(text)
                                    decorate(text,block.formatting,block.type==BlockType.CODE,accent)
                                })
                                if(length>=320) break
                            }
                        }
                    }
                    Text(summary,if(grid) Modifier.weight(1f) else Modifier,
                        style=MaterialTheme.typography.bodySmall,maxLines=if(grid) 7 else 1,overflow=TextOverflow.Ellipsis)
                    val meta=listOf(c.folder,tree.path(c.tagId)).filter(String::isNotBlank).joinToString(" / ")
                    if(meta.isNotEmpty()) Text("# $meta",maxLines=1,style=MaterialTheme.typography.labelMedium,color=MaterialTheme.colorScheme.primary)
                    val status=c.status(plans)
                    val footer=if(status=="正常复习") plans[c.planId]?.name.orEmpty()+" · "+c.reviewCount+" 次" else status
                    val due=status=="正常复习" && (c.nextReviewAt ?: Long.MAX_VALUE)<=System.currentTimeMillis()
                    Text(if(due) "● 待复习 · ${c.reviewCount} 次" else "◎ $footer",
                        Modifier.padding(top=4.dp),style=MaterialTheme.typography.labelMedium,
                        color=if(due) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,maxLines=1)

                }
            }
        }
    }
}
