package com.rylan.kedu.ui.screens

import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.contentDescription
import com.rylan.kedu.domain.nearStroke
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.material.icons.filled.Edit
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.unit.*

internal data class Stroke(val points: List<Offset>, val color: Color)

internal class ScratchSession {
    val strokes = mutableStateListOf<Stroke>()
    var size = IntSize.Zero
}

@Composable
internal fun ScratchPad(visible: Boolean, expanded: Boolean = false,
                        session: ScratchSession = remember { ScratchSession() }, board: Boolean = false) {
    val strokes = session.strokes
    var color by remember { mutableStateOf(Color(0xFF2458AE)) }
    var tool by remember { mutableStateOf("笔") }
    var penOnly by remember { mutableStateOf(false) }
    if (!visible) return

    BoxWithConstraints(Modifier.fillMaxWidth()) {
        Column(if (expanded) Modifier.fillMaxSize() else Modifier.fillMaxWidth().height((maxHeight * .38f).coerceAtMost(380.dp))) {
            Row(Modifier.horizontalScroll(rememberScrollState())) {
                FilterChip(penOnly, { penOnly = !penOnly }, { Text("仅用笔") }, Modifier.padding(end = 4.dp))
                listOf("蓝笔" to 0xFF2458AE, "黑笔" to 0xFF192A31, "红笔" to 0xFFBE3546).forEach { (label, rgb) ->
                    FilterChip(tool == "笔" && color == Color(rgb),
                        { color = Color(rgb); tool = "笔" }, { Text(label) }, Modifier.padding(end = 4.dp))
                }
                FilterChip(tool == "橡皮", { tool = if (tool == "笔") "橡皮" else "笔" }, { Text("橡皮") })
                TextButton({ strokes.removeLastOrNull() }, enabled = strokes.isNotEmpty()) { Text("撤销") }
                TextButton({ strokes.clear() }, enabled = strokes.isNotEmpty()) { Text("清空") }
                Text(if (board) "长按可擦除" else if (expanded) "长按擦除 · 离开编辑器清空" else "长按可擦除 · 换题清空", Modifier.padding(14.dp), style = MaterialTheme.typography.bodySmall)
            }
            InkSurface(Modifier.fillMaxSize(),session,tool,penOnly,color,board=board)
        }
    }
}

@Composable
private fun InkSurface(modifier: Modifier, session: ScratchSession, tool: String, penOnly: Boolean,
                       color: Color, overlay: Boolean = false, board: Boolean = false, enabled: Boolean = true) {
    val strokes = session.strokes
    var draft by remember(tool, penOnly) { mutableStateOf(emptyList<Offset>()) }
    Canvas(modifier.onSizeChanged { session.size = it }.semantics {
        contentDescription = if (overlay) "卡面笔迹" else "草稿纸"
        stateDescription = "${strokes.size} 笔"
    }.background(if (overlay) Color.Transparent else if (board) Color.White else Color(0xFFFFFCF4)).clipToBounds()
        .then(if (!enabled) Modifier else Modifier.inkInput(tool, penOnly,
            tap = { pos, size -> strokes.add(Stroke(listOf(pos.normal(size)), color)) },
            draw = { points, size, done ->
                draft = points.map { it.normal(size) }
                if (done) strokes.add(Stroke(draft, color))
            },
            erase = { pos, size ->
                strokes.removeAll { stroke ->
                    stroke.points.indices.any { i ->
                        val a = stroke.points[maxOf(0,i-1)].pixel(size)
                        val b = stroke.points[i].pixel(size)
                        nearStroke(pos.x,pos.y,a.x,a.y,b.x,b.y,18f)
                    }
                }
            }
        ))) {
        val dims = IntSize(size.width.toInt(), size.height.toInt())
        val spacing = 28.dp.toPx()
        var y = spacing
        while (!overlay && !board && y < size.height) {
            drawLine(Color(0xFFE0E5DD), Offset(0f,y), Offset(size.width,y))
            y += spacing
        }
        fun render(points: List<Offset>, ink: Color) {
            if (points.size == 1) drawCircle(ink, 1.2.dp.toPx(), points.first().pixel(dims))
            for (i in 1..points.lastIndex) drawLine(ink, points[i-1].pixel(dims),
                points[i].pixel(dims), 2.dp.toPx(), StrokeCap.Round)
        }
        strokes.forEach { render(it.points, it.color) }
        render(draft, color)
    }
}

@Composable
internal fun CardPaper(modifier: Modifier, writing: Boolean, content: @Composable () -> Unit) {
    val session = remember { ScratchSession() }
    var erase by remember { mutableStateOf(false) }
    var only by remember { mutableStateOf(false) }
    val scroll = rememberScrollState()
    Column(modifier) {
        if (writing) Row(Modifier.horizontalScroll(rememberScrollState())) {
            FilterChip(only,{only=!only},{Text("仅用笔")})
            FilterChip(erase,{erase=!erase},{Text("橡皮")})
            TextButton({session.strokes.removeLastOrNull()}) { Text("撤销") }
            TextButton({session.strokes.clear()}) { Text("清空") }
            Text("临时笔迹 · 退出清空", Modifier.padding(12.dp))
        }
        Box(Modifier.weight(1f).fillMaxWidth().verticalScroll(scroll)) {
            Box(Modifier.fillMaxWidth().heightIn(min=360.dp)) { content() }
            if (writing || session.strokes.isNotEmpty()) InkSurface(Modifier.matchParentSize(),session,if (erase) "橡皮" else "笔",
                only,Color(0xff2761ce),overlay=true,enabled=writing)
        }
    }
}

@Composable
internal fun PenButton(active: Boolean, toggle: () -> Unit) {
    IconButton(toggle) {
        Icon(androidx.compose.material.icons.Icons.Default.Edit,if(active) "收笔" else "卡面书写",
            tint=if(active) MaterialTheme.colorScheme.primary else LocalContentColor.current)
    }
}
