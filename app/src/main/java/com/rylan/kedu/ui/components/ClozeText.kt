package com.rylan.kedu.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import com.rylan.kedu.data.Cloze

/**
 * 把文本 + 挖空区间构建成带样式的 AnnotatedString。
 *
 * 揭示状态由 revealedIds 控制；revealAll 为 true 时全部显示。
 */
fun buildClozeAnnotatedString(
    content: String,
    clozes: List<Cloze>,
    revealedIds: Set<Long>,
    revealAll: Boolean,
    blankColor: Color,
    revealedColor: Color,
): AnnotatedString = buildAnnotatedString {
    if (content.isEmpty()) return@buildAnnotatedString

    val ranges = clozes
        .filter { it.startIndex >= 0 && it.endIndex > it.startIndex && it.startIndex < content.length }
        .map { Triple(it.id, it.startIndex, it.endIndex.coerceAtMost(content.length)) }
        .sortedBy { it.second }

    var cursor = 0
    for ((id, start, end) in ranges) {
        if (start < cursor) continue
        if (cursor < start) append(content.substring(cursor, start))

        val original = content.substring(start, end)
        val revealed = revealAll || id in revealedIds
        if (revealed) {
            withStyle(SpanStyle(color = revealedColor, fontWeight = FontWeight.Medium)) {
                append(original)
            }
        } else {
            // 用全角空格占位，保持与原文字数一致的视觉长度
            withStyle(SpanStyle(background = blankColor, color = blankColor)) {
                append("　".repeat(original.length.coerceAtMost(80)))
            }
        }
        cursor = end
    }
    if (cursor < content.length) append(content.substring(cursor))
}

/**
 * 复习模式下展示带挖空的文本。每个挖空都是可点击的，点击即揭示原文。
 * 已揭示的挖空会以主色显示。
 */
@Composable
fun ClozeFlowText(
    content: String,
    clozes: List<Cloze>,
    revealAll: Boolean,
    revealedIds: Set<Long>,
    onToggle: (Cloze) -> Unit,
    modifier: Modifier = Modifier,
    monospace: Boolean = false,
) {
    val blankBg = MaterialTheme.colorScheme.primaryContainer
    val blankFg = MaterialTheme.colorScheme.onPrimaryContainer
    val revealedFg = MaterialTheme.colorScheme.primary

    val annotated = remember(content, clozes, revealedIds, revealAll) {
        buildAnnotatedString {
            if (content.isEmpty()) return@buildAnnotatedString
            val ranges = clozes
                .filter { it.startIndex >= 0 && it.endIndex > it.startIndex && it.startIndex < content.length }
                .map { Triple(it.id, it.startIndex, it.endIndex.coerceAtMost(content.length)) }
                .sortedBy { it.second }

            var cursor = 0
            for ((id, start, end) in ranges) {
                if (start < cursor) continue
                if (cursor < start) append(content.substring(cursor, start))
                val original = content.substring(start, end)
                val revealed = revealAll || id in revealedIds
                if (revealed) {
                    withStyle(SpanStyle(color = revealedFg, fontWeight = FontWeight.Medium)) {
                        append(original)
                    }
                } else {
                    withStyle(SpanStyle(background = blankBg, color = blankFg)) {
                        append("　".repeat(original.length.coerceAtMost(80)))
                    }
                }
                cursor = end
            }
            if (cursor < content.length) append(content.substring(cursor))
        }
    }

    Text(
        text = annotated,
        style = MaterialTheme.typography.bodyLarge.copy(
            fontFamily = if (monospace) FontFamily.Monospace else FontFamily.Default,
        ),
        modifier = modifier
            .clickable {
                // 点击文本 → 揭示下一个尚未揭示的挖空
                if (!revealAll) {
                    val next = clozes.firstOrNull {
                        it.id !in revealedIds &&
                            it.startIndex >= 0 && it.endIndex > it.startIndex
                    }
                    if (next != null) onToggle(next)
                }
            },
    )
}
