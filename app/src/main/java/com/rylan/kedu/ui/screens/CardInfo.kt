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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CardInfo(card:Card,plans:List<Plan>,vm:com.rylan.kedu.ui.KeduViewModel,dismiss:()->Unit,onDeleted:()->Unit={},save:(Card)->Unit) {
    var mark by rememberSaveable { mutableIntStateOf(card.mark) }
    var folder by rememberSaveable { mutableStateOf(card.folder) }
    var plan by rememberSaveable { mutableStateOf(card.planId) }
    var completed by rememberSaveable { mutableStateOf(card.completed) }
    var deleting by remember { mutableStateOf(false) }
    val history by remember(vm) { vm.repo.history() }.collectAsState(emptyList())
    val logs=history.filter {it.cardId==card.id}
    val last=logs.firstOrNull {it.rating!="VIEW"}
    val active=plans.firstOrNull {it.id==card.planId}
    fun date(t:Long?)=t?.let { java.text.SimpleDateFormat("yyyy/MM/dd HH:mm",java.util.Locale.CHINA).format(java.util.Date(it)) } ?: "暂无记录"
    if(deleting) AlertDialog(onDismissRequest={deleting=false},title={Text("移至废纸篓？")},
        confirmButton={TextButton({vm.deleteCard(card.id);dismiss();onDeleted()}){Text("确认删除")}},
        dismissButton={TextButton({deleting=false}){Text("取消")}})
    ModalBottomSheet(dismiss,sheetState=rememberModalBottomSheetState(skipPartiallyExpanded=true)) {
        Column(Modifier.padding(horizontal=18.dp).navigationBarsPadding().imePadding().verticalScroll(rememberScrollState())) {
            Row(verticalAlignment=Alignment.CenterVertically) {
                Text("复习进度",Modifier.weight(1f),style=MaterialTheme.typography.titleLarge,color=MaterialTheme.colorScheme.primary)
                IconButton({deleting=true}) {Icon(Icons.Outlined.Delete,"删除卡片")}
            }
            val steps=active?.steps.orEmpty()
            val stage=card.currentStage.coerceIn(0,steps.lastIndex.coerceAtLeast(0))
            val progress=if(card.completed) steps.size else if(steps.firstOrNull()==0) stage else stage+1
            Text(active?.let { "${it.name}   ·   $progress / ${steps.size}" } ?: "无复习计划")
            if(active!=null && !card.completed && !active.paused) {
                LinearProgressIndicator(progress={ progress.toFloat()/steps.size },modifier=Modifier.fillMaxWidth().padding(vertical=10.dp))
                Text("下次复习   "+date(card.nextReviewAt))
                Text("预计到达末档   "+date(card.nextReviewAt?.plus(steps.drop(stage+1).sumOf {it.toLong()}*60000L)),
                    style=MaterialTheme.typography.bodySmall)
            } else if(active!=null) Text(if(card.completed)"已完成" else "已暂停")
            HorizontalDivider(Modifier.padding(vertical=14.dp))
            Text("记录",color=MaterialTheme.colorScheme.primary,style=MaterialTheme.typography.titleMedium)
            Text("上次复习   "+date(card.lastReviewedAt))
            val rating=mapOf("GOOD" to "认识","HARD" to "模糊","AGAIN" to "忘记","RESET" to "完全忘记","EASY" to "简单")
            Text("上次评分   "+(last?.let {rating[it.rating] ?: "自定义"} ?: "暂无记录"))
            Text("总计复习 ${card.reviewCount} 次     总计查看 ${logs.count {it.rating=="VIEW"}} 次")
            HorizontalDivider(Modifier.padding(vertical=14.dp))
            Choices("标记",hearts,mark,true) { mark=it }
            OutlinedTextField(folder,{folder=it},Modifier.fillMaxWidth(),label={Text("文件夹名称")},singleLine=true)
            Choices("复习计划",listOf("无计划")+plans.map {it.name+if(it.paused)" · 暂停" else ""},
                plans.indexOfFirst {it.id==plan}+1) {plan=plans.getOrNull(it-1)?.id}
            if(plan!=card.planId) Text("更换计划后，从第一阶段重新排期。")
            Row(verticalAlignment=Alignment.CenterVertically) {
                Checkbox(completed,{completed=it}); Text("已完成 · 停止提醒")
            }
            Button({
                val chosen=plans.find {it.id==plan}
                val changed=card.planId!=chosen?.id || (card.completed && !completed && card.nextReviewAt==null)
                save(card.copy(mark=mark,isFavorite=mark!=0,folder=folder.trim(),completed=completed,
                    planId=chosen?.id,currentStage=if(changed) 0 else card.currentStage,
                    nextReviewAt=if(changed) chosen?.let {Scheduler.initialReviewAt(it)} else card.nextReviewAt))
                dismiss()
            },Modifier.fillMaxWidth().padding(vertical=12.dp)) {Text("保存")}
        }
    }
}
