package com.rylan.kedu.ui.screens

import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.contentDescription
import com.rylan.kedu.domain.nearStroke
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.unit.*

internal data class Stroke(val points: List<Offset>, val color: Color)

internal class ScratchSession {
    val strokes = mutableStateListOf<Stroke>()
}

@Composable
internal fun ScratchPad(visible: Boolean, expanded: Boolean = false,
                        session: ScratchSession = remember { ScratchSession() }) {
    val strokes = session.strokes
    var color by remember { mutableStateOf(Color(0xFF2458AE)) }
    var tool by remember { mutableStateOf("笔") }
    var penOnly by remember { mutableStateOf(false) }
    if (!visible) return
    var draft by remember(tool, penOnly) { mutableStateOf(emptyList<Offset>()) }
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
                Text(if (expanded) "长按擦除 · 离开编辑器清空" else "长按可擦除 · 换题清空", Modifier.padding(14.dp), style = MaterialTheme.typography.bodySmall)
            }
            Canvas(Modifier.semantics {
                contentDescription = "草稿纸"
                stateDescription = "${strokes.size} 笔"
            }.fillMaxSize().background(Color(0xFFFFFCF4)).clipToBounds()
                .inkInput(tool, penOnly,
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
                )) {
                val dims = IntSize(size.width.toInt(), size.height.toInt())
                val spacing = 28.dp.toPx()
                var y = spacing
                while (y < size.height) {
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
    }
}
