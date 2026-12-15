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
import java.time.*

private fun Long.date()=Instant.ofEpochMilli(this).atZone(ZoneId.systemDefault()).toLocalDate()
private fun LocalDate.key()=year*10000+monthValue*100+dayOfMonth
private fun LocalDate.label()="${year}年${monthValue}月${dayOfMonth}日"

@Composable
private fun Panel(title:String, body:@Composable ColumnScope.()->Unit) {
    Surface(shape=RoundedCornerShape(26.dp),modifier=Modifier.fillMaxWidth()) {
        Column(Modifier.padding(18.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
            Text(title,color=MaterialTheme.colorScheme.primary,fontWeight=FontWeight.Bold)
            HorizontalDivider()
            body()
        }
    }
}

@Composable
private fun RowScope.Metric(name:String,value:String) {
    Column(Modifier.weight(1f)) {
        Text(name,style=MaterialTheme.typography.labelLarge,color=MaterialTheme.colorScheme.primary)
        Text(value,style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold)
    }
}

@Composable
fun Insights(cards:List<Card>,logs:List<ReviewLog>) {
    var offset by rememberSaveable { mutableLongStateOf(0L) }
    val date=LocalDate.now().minusDays(offset)
    val reviews=logs.filter {it.rating!="VIEW"}
    val day=reviews.filter { it.dayKey==date.key() }
    val timed=day.filter {it.elapsedMs>0}
    val total=timed.sumOf {it.elapsedMs}
    val week=reviews.filter {it.dayKey in date.minusDays(6).key()..date.key()}
    val avg=week.size/7.0
    LazyColumn(contentPadding=PaddingValues(16.dp,0.dp,16.dp,110.dp),verticalArrangement=Arrangement.spacedBy(14.dp)) {
        item {
            Row(verticalAlignment=Alignment.CenterVertically) {
                IconButton({offset++}) { Icon(Icons.Outlined.ChevronLeft,"前一天") }
                TextButton({offset=0},Modifier.weight(1f)){Text(date.label()+if(offset==0L)" · 今日" else " · 回今天")}
                IconButton({offset--},enabled=offset>0){Icon(Icons.Outlined.ChevronRight,"后一天")}
            }
        }
        item { Panel(if(offset==0L)"今日成果" else "当日成果") {
            Row { Metric("复习","${day.size} 次"); Metric("复习用时",if(day.isNotEmpty() && timed.isEmpty()) "未记录" else "${total/1000} 秒") }
            Row { Metric("查看","${logs.count {it.dayKey==date.key() && it.rating=="VIEW"}} 次")
                Metric("新卡片","${cards.count {it.createdAt.date()==date}} 张") }
        } }
        item { Panel("复习次数") {
            Row { Metric("当日复习","${day.size}"); Metric("七日平均","%.1f".format(avg))
                Metric("对比平均",if(day.size.toDouble()==avg)"持平" else "%+.1f".format(day.size-avg)) }
            Row(horizontalArrangement=Arrangement.spacedBy(4.dp)) {
                val groups=listOf(day.count {it.rating in listOf("GOOD","EASY")},day.count {it.rating=="HARD"},day.count {it.rating=="AGAIN"})
                (groups+(day.size-groups.sum())).forEachIndexed { i,n ->
                    if(i<3 || n>0) Column(Modifier.weight(1f)) {
                        val color=inks[listOf(5,3,1,6)[i]]
                        Box(Modifier.fillMaxWidth().height(8.dp).background(color.copy(.15f),CircleShape)){
                            Box(Modifier.fillMaxWidth(n.toFloat()/day.size.coerceAtLeast(1)).fillMaxHeight().background(color,CircleShape))
                        }
                        Text(listOf("认识","模糊","忘记","其他")[i]+" · $n",style=MaterialTheme.typography.labelMedium)
                        Text("${100*n/day.size.coerceAtLeast(1)}%")
                    }
                }
            }
        } }
        item { Panel("复习用时") {
            Row { Metric("平均单次",if(timed.isEmpty()) "—" else "%.1f 秒".format(total/1000.0/timed.size))
                Metric("已计时","${timed.size} / ${day.size} 次") }
            if(timed.size<day.size) Text("用时仅统计有计时数据的记录")
        } }
        item { Panel("近七天 · 复习次数") {
            Row(verticalAlignment=Alignment.Bottom) {
                val counts=(6L downTo 0).map {d-> week.count { it.dayKey==date.minusDays(d).key() }}
                counts.forEachIndexed { i,n ->
                    Column(Modifier.weight(1f),horizontalAlignment=Alignment.CenterHorizontally) {
                        Text("$n")
                        Box(Modifier.width(14.dp).height((2+72*n/counts.max().coerceAtLeast(1)).dp).background(inks[5],CircleShape))
                        Text("${date.minusDays(6L-i).dayOfMonth}日",style=MaterialTheme.typography.labelSmall)
                    }
                }
            }
        } }
    }
}

internal fun calendarOffset(first:LocalDate,monday:Boolean)=(first.dayOfWeek.value+(if(monday)6 else 0))%7

@Composable
fun StudyMonth(cards:List<Card>,logs:List<ReviewLog>,plans:Map<Long,Plan>,monday:Boolean,predict:Boolean,open:(Long)->Unit) {
    val now=LocalDate.now()
    var epoch by rememberSaveable { mutableLongStateOf(now.toEpochDay()) }
    val selected=LocalDate.ofEpochDay(epoch)
    val first=selected.withDayOfMonth(1)
    val offset=calendarOffset(first,monday)
    val scheduled=cards.filter { it.status(plans)=="正常复习" && it.nextReviewAt!=null }
    val entries=buildList {
        scheduled.forEach { c ->
            val time=c.nextReviewAt!!
            add(Triple(time.date(),"待复习",c))
            if(predict && time>=System.currentTimeMillis()) Scheduler.schedule(c,plans[c.planId],Rating.GOOD,time).nextReviewAt?.let {
                add(Triple(it.date(),"预测",c))
            }
        }
        val index=cards.associateBy {it.id}
        logs.filter {it.rating!="VIEW" && it.dayKey in first.key()..first.plusDays(first.lengthOfMonth()-1L).key()}.forEach { log ->
            index[log.cardId]?.let { add(Triple(first.withDayOfMonth(log.dayKey%100),"已复习",it)) }
        }
    }.groupBy { it.first }
    LazyColumn(contentPadding=PaddingValues(12.dp,0.dp,12.dp,110.dp)) {
        item {
            Row(verticalAlignment=Alignment.CenterVertically) {
                IconButton({epoch=selected.minusMonths(1).toEpochDay()}){Icon(Icons.Outlined.ChevronLeft,"上个月")}
                TextButton({epoch=now.toEpochDay()},Modifier.weight(1f)) {Text("${first.year} 年 ${first.monthValue} 月  ·  今天",fontWeight=FontWeight.Bold)}
                IconButton({epoch=selected.plusMonths(1).toEpochDay()}){Icon(Icons.Outlined.ChevronRight,"下个月")}
            }
            Row { (if(monday)"一二三四五六日" else "日一二三四五六").forEach {
                Box(Modifier.weight(1f).padding(vertical=10.dp),contentAlignment=Alignment.Center){Text(it.toString(),color=Color.Gray)}
            } }
            repeat((offset+first.lengthOfMonth()+6)/7){r->
                HorizontalDivider()
                Row {
                    repeat(7){i->
                        val d=first.plusDays((7*r+i-offset).toLong())
                        val active=d.month==first.month
                        Column(Modifier.weight(1f).height(66.dp).clickable(enabled=active){epoch=d.toEpochDay()},
                            horizontalAlignment=Alignment.CenterHorizontally) {
                            if(active) {
                                val list=entries[d].orEmpty().distinctBy { (it.second=="预测") to it.third.id }
                                Box(Modifier.size(34.dp).background(if(d==selected) MaterialTheme.colorScheme.primary else Color.Transparent,CircleShape),contentAlignment=Alignment.Center){
                                    Text("${d.dayOfMonth}",fontWeight=FontWeight.Bold,color=when(d){
                                        selected->MaterialTheme.colorScheme.onPrimary
                                        now->MaterialTheme.colorScheme.primary
                                        else->LocalContentColor.current
                                    })
                                }
                                if(list.isNotEmpty()) Text("${list.count {it.second!="预测"}}"+if(list.any {it.second=="预测"})"+${list.count {it.second=="预测"}}" else "",
                                    style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }
            if(predict) Text("＋ 表示按「认识」推算的下一次复习",style=MaterialTheme.typography.bodySmall)
            Text(selected.label(),Modifier.padding(vertical=14.dp),fontWeight=FontWeight.Bold)
            if(entries[selected].isNullOrEmpty()) Text("这天没有复习安排或记录")
        }
        val stacks = entries[selected].orEmpty().groupBy { it.third.id }
        items(stacks.values.toList(),key={it.first().third.id}) { stack ->
            val card = stack.first().third
            Surface({open(card.id)},Modifier.padding(vertical=4.dp).fillMaxWidth(),shape=RoundedCornerShape(18.dp)) {
                Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                    Text(card.title,fontWeight=FontWeight.Bold)
                    Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                        listOf("已复习" to 0xff146b58,"待复习" to 0xffa24a0a,"预测" to 0xff415ba2).forEach { (label,rgb) ->
                            val count=stack.count { it.second==label }
                            if(count>0) Surface(color=Color(rgb),contentColor=Color.White,shape=CircleShape) {
                                Text(if(label=="已复习") "$label $count 次" else label,
                                    Modifier.padding(horizontal=10.dp,vertical=5.dp),style=MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }
        }
    }
}
