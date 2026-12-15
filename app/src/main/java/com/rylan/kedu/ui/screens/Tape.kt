package com.rylan.kedu.ui.screens

import com.rylan.kedu.domain.nearStroke
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.unit.*
import com.rylan.kedu.data.Block
import org.json.JSONArray
import kotlin.math.*

private val colors = listOf(0xFFECABB9, 0xFFFFD987, 0xFF88DCC8, 0xFF9EC8FF, 0xFFC6B4EF).map { Color(it) }
private val modes = listOf("浏览", "矩形", "直线", "自由", "调整", "橡皮", "标注")
private val patterns = listOf("斜纹", "纯色", "圆点", "网格", "交叉", "横纹")

private data class Tape(val mode: String, val color: Int, val pattern: Int, val points: List<Offset>) {
    fun encode() = JSONArray().put(mode).put(color).put(pattern).apply {
        points.forEach { put(it.x.toDouble()); put(it.y.toDouble()) }
    }

    fun hit(pos: Offset, size: IntSize): Boolean {
        val p = points.map { it.pixel(size) }
        if (mode == "矩形") return pos in bounds(p)
        return (1..p.lastIndex).any {
            val a = p[it-1]
            val b = p[it]
            nearStroke(pos.x, pos.y, a.x, a.y, b.x, b.y, size.width * .023f)
        }
    }
}

private fun bounds(p: List<Offset>): Rect {
    val a = p.first()
    val b = p.last()
    return Rect(min(a.x,b.x), min(a.y,b.y), max(a.x,b.x), max(a.y,b.y))
}

private fun readTapes(content: String) = runCatching {
    val all = JSONArray(content.substringAfter('\n', "[]"))
    List(all.length()) { i ->
        val a = all.getJSONArray(i)
        Tape(a.getString(0), a.getInt(1).coerceIn(colors.indices), a.getInt(2),
            (3 until a.length() step 2).map { Offset(a.getDouble(it).toFloat(), a.getDouble(it+1).toFloat()) }
                .also { require(it.size >= 2 && it.all { p -> p.x in 0f..1f && p.y in 0f..1f }) })
    }
}.getOrDefault(emptyList())

private fun DrawScope.paint(tape: Tape, open: Boolean) {
    val p = tape.points.map { it.pixel(IntSize(size.width.toInt(), size.height.toInt())) }
    if (tape.mode == "标注") {
        val ink = listOf(Color(0xffcb3645), Color(0xffa55a00), Color(0xff087866), Color(0xff2458ae), Color(0xff492779))[tape.color]
        for (i in 1..p.lastIndex) drawLine(ink,p[i-1],p[i],maxOf(1f,size.width*.004f),StrokeCap.Round)
        return
    }
    val tint = colors[tape.color]
    val rect = bounds(p)
    val path = Path().apply {
        if (tape.mode == "矩形") addRect(rect)
        else {
            moveTo(p.first().x, p.first().y)
            for (i in 1..p.lastIndex) lineTo(p[i].x, p[i].y)
        }
    }
    val mask = if (tape.mode == "矩形") path else {
        val brush = android.graphics.Paint().apply {
            style = android.graphics.Paint.Style.STROKE
            strokeWidth = size.width * .046f
            strokeCap = android.graphics.Paint.Cap.ROUND
            strokeJoin = android.graphics.Paint.Join.ROUND
        }
        Path().also { brush.getFillPath(path.asAndroidPath(), it.asAndroidPath()) }
    }
    drawPath(mask, tint.copy(alpha = if (open) .13f else 1f))
    if (open) drawPath(mask, tint, style = Stroke(1.dp.toPx()))
    if (open || tape.pattern == 1) return
    clipPath(mask) {
        val r = mask.getBounds()
        val step = 9.dp.toPx()
        val white = Color.White.copy(alpha = .57f)
        var x = r.left - r.height
        while (x <= r.right + r.height) {
            val delta = if (tape.pattern == 3) 0f else r.height
            if (tape.pattern in listOf(0,3,4)) drawLine(white, Offset(x,r.bottom), Offset(x+delta,r.top), 1.dp.toPx())
            if (tape.pattern == 4) drawLine(white, Offset(x,r.top), Offset(x+delta,r.bottom), 1.dp.toPx())
            x += step
        }
        var y = r.top + step/2
        while (y < r.bottom) {
            if (tape.pattern == 2) {
                x = r.left + step/2
                while (x < r.right) { drawCircle(white, 1.5.dp.toPx(), Offset(x,y)); x += step }
            }
            if (tape.pattern == 3 || tape.pattern == 5) drawLine(white, Offset(r.left,y), Offset(r.right,y), 1.dp.toPx())
            y += step
        }
    }
}

@Composable
internal fun TapePhoto(photo: ImageBitmap, block: Block, update: ((Block) -> Unit)?, revealAll: Boolean) {
    val name = block.content.substringBefore('\n')
    val editing = update != null
    var mode by remember { mutableStateOf(if (editing) "浏览" else "复习") }
    val color = remember { mutableIntStateOf(0) }
    val pattern = remember { mutableIntStateOf(0) }
    val tapes = remember(block.id, name, if (editing) null else block.content) { mutableStateOf(readTapes(block.content)) }
    val opened = remember { mutableStateOf(setOf<Int>()) }
    var all by remember { mutableStateOf(false) }
    var draft by remember(mode) { mutableStateOf<Tape?>(null) }
    var adjusting by remember(mode) { mutableIntStateOf(-1) }
    val radius = with(androidx.compose.ui.platform.LocalDensity.current) { 16.dp.toPx() }
    fun save(items: List<Tape>) {
        if (update == null) return
        tapes.value = items
        opened.value = emptySet()
        all = false
        val json = JSONArray().apply { items.forEach { put(it.encode()) } }
        update(block.copy(content = "$name\n$json"))
    }
    if (editing) {
        Row(Modifier.horizontalScroll(rememberScrollState())) {
            (listOf("浏览","标注") + modes.drop(1).dropLast(1)).forEach { FilterChip(mode == it, { mode = it }, { Text(it) }, Modifier.padding(end = 6.dp)) }
        }
        if (mode in modes.subList(1,4) || mode == "标注") {
            Row {
                colors.forEachIndexed { i, c ->
                    TextButton({ color.intValue = i }, Modifier.size(44.dp),
                        contentPadding = PaddingValues(0.dp)) {
                        Box(Modifier.size(24.dp).background(c, androidx.compose.foundation.shape.CircleShape),
                            contentAlignment = androidx.compose.ui.Alignment.Center) {
                            if (i == color.intValue) Text("✓", color = Color.Black)
                        }
                    }
                }
                if (mode != "标注") TextButton({ pattern.intValue = (pattern.intValue + 1) % patterns.size }) {
                    Text(patterns[pattern.intValue])
                }
            }
        }
        Text(when (mode) {
            "标注" -> "在图片上写字 · 标注随卡片保存"
            "调整" -> "拖动胶带移动位置，拖动矩形右下角圆点调整大小"
            "浏览" -> "点按揭开或盖回 · 长按擦除"
            else -> "拖动绘制胶带 · 长按擦除"
        }, style = MaterialTheme.typography.bodySmall)
    }
    Box(Modifier.fillMaxWidth().aspectRatio(photo.width.toFloat()/photo.height).clipToBounds()) {
        Image(photo, "卡片图片", Modifier.matchParentSize())
        Canvas(Modifier.matchParentSize().inkInput(mode,
            tap = { pos, size ->
                val i = tapes.value.indexOfLast { it.mode != "标注" && it.hit(pos, size) }
                if (mode == "标注") save(tapes.value + Tape(mode,color.intValue,0,List(2){pos.normal(size)}))
                else if (i >= 0) opened.value = if (i in opened.value) opened.value - i else opened.value + i
            },
            draw = { points, size, done ->
                if (mode == "调整" && points.size >= 2) {
                    val start = points.first()
                    val end = points.last().normal(size)
                    val items = tapes.value
                    val handle = items.indexOfLast {
                        it.mode == "矩形" && (bounds(it.points).bottomRight.pixel(size) - start).getDistance() < radius
                    }
                    val i = if (handle >= 0) handle else items.indexOfLast { it.hit(start, size) }
                    if (i >= 0) {
                        adjusting = i
                        val tape = items[i]
                        val changed = if (handle >= 0) {
                            val anchor = bounds(tape.points).topLeft
                            listOf(anchor, Offset(end.x.coerceAtLeast((anchor.x + .01f).coerceAtMost(1f)),
                                end.y.coerceAtLeast((anchor.y + .01f).coerceAtMost(1f))))
                        } else {
                            val delta = end - start.normal(size)
                            val dx = delta.x.coerceIn(-tape.points.minOf { it.x }, 1f - tape.points.maxOf { it.x })
                            val dy = delta.y.coerceIn(-tape.points.minOf { it.y }, 1f - tape.points.maxOf { it.y })
                            tape.points.map { it + Offset(dx,dy) }
                        }
                        val replacement = tape.copy(points = changed)
                        draft = replacement
                        if (done) save(items.toMutableList().apply { set(i, replacement) })
                    }
                } else if (editing && points.size >= 2) {
                    val path = if (mode == "自由" || mode == "标注") points else listOf(points.first(), points.last())
                    val tape = Tape(mode, color.intValue, pattern.intValue, path.map { it.normal(size) })
                    draft = tape
                    if (done) save(tapes.value + tape)
                } else { draft = null; adjusting = -1 }
            },
            erase = { pos, size ->
                val i = tapes.value.indexOfLast { it.hit(pos, size) }
                if (i >= 0) save(tapes.value.filterIndexed { j, _ -> j != i })
            }
        )) {
            tapes.value.forEachIndexed { i, saved ->
                val tape = if (i == adjusting) draft ?: saved else saved
                paint(tape, revealAll || all || i in opened.value)
                if (mode == "调整" && tape.mode == "矩形") {
                    val corner = bounds(tape.points).bottomRight.pixel(IntSize(size.width.toInt(), size.height.toInt()))
                    drawCircle(Color.White, 8.dp.toPx(), corner)
                    drawCircle(Color(0xFF167D6C), 6.dp.toPx(), corner)
                }
            }
            if (mode != "调整") draft?.let { paint(it, false) }
        }
    }
    if (editing && tapes.value.isNotEmpty()) {
        Row(Modifier.horizontalScroll(rememberScrollState())) {
            TextButton({ all = !all; opened.value = emptySet() }) { Text(if (all) "全部盖回" else "全部揭开") }
            TextButton({ save(tapes.value.dropLast(1)) }) { Text("撤销末笔") }
            TextButton({ save(tapes.value.filter { it.mode == "标注" }) }) { Text("清空胶带") }
        }
    }
}
