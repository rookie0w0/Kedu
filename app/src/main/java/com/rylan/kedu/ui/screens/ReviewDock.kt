package com.rylan.kedu.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.rylan.kedu.data.Card
import com.rylan.kedu.data.Plan
import com.rylan.kedu.domain.*
import com.rylan.kedu.ui.KeduViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ReviewDock(vm: KeduViewModel, card: Card, plan: Plan?, hidden: Boolean = false, elapsed: (() -> Long)? = null, done: () -> Unit) {
    val timer = remember(card.id) { StudyTimer() }
    val owner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(owner, timer) {
        val listener = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) timer.start()
            if (event == androidx.lifecycle.Lifecycle.Event.ON_PAUSE) timer.pause()
        }
        owner.lifecycle.addObserver(listener)
        onDispose { owner.lifecycle.removeObserver(listener); timer.pause() }
    }
    if (hidden) return
    var more by remember(card.id) { mutableStateOf(false) }
    var submitted by remember(card.id) { mutableStateOf(false) }
    fun submit(stage: Int, minutes: Int, rating: String) {
        if (submitted) return
        submitted = true
        more = false
        vm.record(card.id, stage, minutes, rating, elapsed?.invoke() ?: timer.total())
        done()
    }
    Column(Modifier.widthIn(max = 760.dp).fillMaxWidth().padding(horizontal = 14.dp).padding(bottom = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(plan?.name ?: "复习", Modifier.weight(1f), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            TextButton({ more = true }) { Text("更多复习选项") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(Triple(Rating.GOOD, "认识", 0xFF319F89), Triple(Rating.HARD, "模糊", 0xFFFFB36A),
                Triple(Rating.AGAIN, "忘记", 0xFFE46364)).forEach { (rating, label, tint) ->
                val outcome = Scheduler.schedule(card, plan, rating)
                Surface(onClick = { submit(outcome.nextStage, outcome.intervalMinutes, rating.name) },
                    modifier = Modifier.weight(1f), shape = RoundedCornerShape(32.dp),
                    color = Color(tint), contentColor = if (rating == Rating.HARD) Color(0xFF50310C) else Color.White) {
                    Column(Modifier.padding(vertical = 9.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(label, style = MaterialTheme.typography.titleMedium)
                        Text(if(outcome.nextReviewAt==null) "完成计划" else "+ " + durationLabel(outcome.intervalMinutes), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
    if (more) ModalBottomSheet(onDismissRequest = { more = false }) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 22.dp).padding(bottom = 24.dp)) {
            Text("下次复习", style = MaterialTheme.typography.headlineSmall)
            Text("选择间隔会保留当前进度", style = MaterialTheme.typography.bodyMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(10,30,60,360,720,840,1440,2880,4320,10080,21600,43200).forEach { minutes ->
                    AssistChip({ submit(card.currentStage, minutes, "CUSTOM") }, { Text("+ " + durationLabel(minutes)) })
                }
            }
            FilledTonalButton({ submit(0, plan?.steps?.first() ?: 1440, "RESET") }, Modifier.fillMaxWidth()) {
                Text("完全忘记 · 从第一档重新开始")
            }
        }
    }
}

private class StudyTimer {
    private var elapsed = 0L
    private var startAt: Long? = null
    fun start() { if (startAt == null) startAt = android.os.SystemClock.elapsedRealtime() }
    fun total() = elapsed + (startAt?.let { android.os.SystemClock.elapsedRealtime() - it } ?: 0L)
    fun pause() { elapsed = total(); startAt = null }
}
