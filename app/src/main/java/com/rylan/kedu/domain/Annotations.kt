package com.rylan.kedu.domain

import kotlin.math.hypot
import kotlin.math.max

/** A single contiguous replacement, measured in TextField's UTF-16 offsets. */
internal class TextEdit(before: String, after: String) {
    private val left = before.commonPrefixWith(after).length
    private val delta = after.length - before.length
    private val right = before.length - minOf(before.commonSuffixWith(after).length,
        minOf(before.length, after.length) - left)

    fun relocate(start: Int, end: Int): Pair<Int, Int>? {
        if (end <= left) return start to end
        if (start >= right) return start + delta to end + delta
        val a = if (start < left) start else if (start == left) left else right + delta
        val b = if (end >= right) end + delta else left
        if (b <= a || (left < start && right > end)) return null
        return a to b
    }
}

internal fun nearStroke(x: Float, y: Float, ax: Float, ay: Float, bx: Float, by: Float, radius: Float): Boolean {
    val dx = bx - ax
    val dy = by - ay
    val t = (((x - ax) * dx + (y - ay) * dy) / max(.0001f, dx * dx + dy * dy)).coerceIn(0f, 1f)
    return hypot(x - ax - dx * t, y - ay - dy * t) <= radius
}
