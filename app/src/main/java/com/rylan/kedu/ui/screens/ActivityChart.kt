package com.rylan.kedu.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.rylan.kedu.domain.Streak
import com.rylan.kedu.ui.KeduViewModel
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Composable
internal fun ActivityChart(vm: KeduViewModel) {
    val days by remember { vm.repo.daily() }.collectAsState(emptyList())
    val counts = days.associate { it.dayKey to it.times }
    var span by remember { mutableIntStateOf(7) }
    val today = LocalDate.now()
    val values = (span-1 downTo 0).map {
        counts[today.minusDays(it.toLong()).format(DateTimeFormatter.BASIC_ISO_DATE).toInt()] ?: 0
    }
    val ink = MaterialTheme.colorScheme.primary
    Surface(shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("复习趋势", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                listOf(7,30).forEach { n ->
                    FilterChip(span == n, { span = n }, { Text("$n 天") }, Modifier.padding(start = 6.dp))
                }
            }
            Text("今日 ${values.last()} 次    近 $span 天 ${values.sum()} 次    连续 ${Streak.current(counts.keys)} 天",
                style = MaterialTheme.typography.bodyMedium)
            if (values.sum() == 0) Text("完成一次评分后，这里会记录每天的复习次数。", color = MaterialTheme.colorScheme.onSurfaceVariant)
            else {
                Canvas(Modifier.fillMaxWidth().height(116.dp)) {
                    val path = Path()
                    repeat(4) {
                        val y = size.height * it / 3
                        drawLine(ink.copy(alpha = .12f), Offset(0f,y), Offset(size.width,y))
                    }
                    val peak = values.max().toFloat()
                    values.forEachIndexed { i, value ->
                        val x = size.width * i / values.lastIndex
                        val y = size.height * (1 - value / peak)
                        if (i == 0) path.moveTo(x,y) else path.lineTo(x,y)
                        if (span == 7) drawCircle(ink, 3.dp.toPx(), Offset(x,y))
                    }
                    drawPath(path, ink, style = Stroke(2.dp.toPx(), join = StrokeJoin.Round))
                    path.lineTo(size.width, size.height)
                    path.lineTo(0f, size.height)
                    path.close()
                    drawPath(path, Brush.verticalGradient(listOf(ink.copy(alpha = .32f), Color.Transparent)))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(today.minusDays(span - 1L).toString(), style = MaterialTheme.typography.bodySmall)
                    Text("峰值 ${values.max()} 次", style = MaterialTheme.typography.bodySmall)
                    Text("今天", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}
