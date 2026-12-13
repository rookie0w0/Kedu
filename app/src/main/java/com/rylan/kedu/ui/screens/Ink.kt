package com.rylan.kedu.ui.screens

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.*
import androidx.compose.ui.unit.IntSize
import kotlin.math.*

internal fun Modifier.inkInput(
    mode: String,
    tap: (Offset, IntSize) -> Unit,
    draw: (List<Offset>, IntSize, Boolean) -> Unit,
    erase: (Offset, IntSize) -> Unit,
) = pointerInput(mode) {
    awaitEachGesture {
        val down = awaitFirstDown()
        val start = down.position
        val pen = down.type == PointerType.Stylus || down.type == PointerType.Eraser
        val active = mode != "浏览" && mode != "复习"
        var rubbing = down.type == PointerType.Eraser || mode == "橡皮"
        if (active || rubbing) down.consume()
        if (rubbing) erase(start, size)
        val points = mutableListOf(start)
        var moved = false
        while (true) {
            val remaining = viewConfiguration.longPressTimeoutMillis -
                (currentEvent.changes.first().uptimeMillis - down.uptimeMillis)
            val event = if (!moved && !rubbing && mode != "复习")
                withTimeoutOrNull(remaining.coerceAtLeast(1)) { awaitPointerEvent() }
            else awaitPointerEvent()
            if (event == null) {
                rubbing = true
                erase(start, size)
                continue
            }
            val change = event.changes.firstOrNull { it.id == down.id } ?: break
            if (change.isConsumed || event.changes.size > 1) break
            val pos = change.position
            if ((pos - start).getDistance() > (if (pen) 2f else viewConfiguration.touchSlop)) moved = true
            if (moved && !active && !rubbing) break
            if (active || rubbing) change.consume()
            if (rubbing) erase(pos, size)
            else if (moved) {
                points.add(pos)
                draw(points, size, !change.pressed)
            } else if (!change.pressed) tap(start, size)
            if (!change.pressed) break
        }
        draw(emptyList(), size, false)
    }
}

internal fun Offset.normal(size: IntSize) =
    Offset((x / size.width).coerceIn(0f, 1f), (y / size.height).coerceIn(0f, 1f))

internal fun Offset.pixel(size: IntSize) = Offset(x * size.width, y * size.height)

internal fun nearStroke(x: Float, y: Float, ax: Float, ay: Float, bx: Float, by: Float, radius: Float): Boolean {
    val dx = bx - ax
    val dy = by - ay
    val t = (((x - ax) * dx + (y - ay) * dy) / max(.0001f, dx * dx + dy * dy)).coerceIn(0f, 1f)
    return hypot(x - ax - dx * t, y - ay - dy * t) <= radius
}
