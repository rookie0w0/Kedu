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
fun CardInfo(card:Card,plans:List<Plan>,dismiss:()->Unit,save:(Card)->Unit) {
    var mark by rememberSaveable { mutableIntStateOf(card.mark) }
    var folder by rememberSaveable { mutableStateOf(card.folder) }
    var plan by rememberSaveable { mutableStateOf(card.planId) }
    var completed by rememberSaveable { mutableStateOf(card.completed) }
    ModalBottomSheet(dismiss,sheetState=rememberModalBottomSheetState(skipPartiallyExpanded=true)) {
        Column(Modifier.padding(horizontal=18.dp).navigationBarsPadding().imePadding().verticalScroll(rememberScrollState())) {
            Text("卡片信息 · 已复习 ${card.reviewCount} 次",style=MaterialTheme.typography.titleLarge)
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
                val changed=card.planId!=chosen?.id
                save(card.copy(mark=mark,isFavorite=mark!=0,folder=folder.trim(),completed=completed,
                    planId=chosen?.id,currentStage=if(changed) 0 else card.currentStage,
                    nextReviewAt=if(changed) chosen?.let {Scheduler.initialReviewAt(it)} else card.nextReviewAt))
                dismiss()
            },Modifier.fillMaxWidth().padding(vertical=12.dp)) {Text("保存")}
        }
    }
}
