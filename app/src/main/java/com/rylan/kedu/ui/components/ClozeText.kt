package com.rylan.kedu.ui.components

import androidx.compose.foundation.text.ClickableText
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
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
        pushStringAnnotation("answer", id.toString())
        if (revealed) {
            withStyle(SpanStyle(color = revealedColor, textDecoration = TextDecoration.Underline)) {
                append(original)
            }
        } else {
            // 用全角空格占位，保持与原文字数一致的视觉长度
            withStyle(SpanStyle(background = blankColor, color = revealedColor, textDecoration = TextDecoration.Underline)) {
                original.forEach { append(when (it) {
                    '\n' -> "\n"
                    in ' '..'~' -> "\u2002"
                    else -> "　"
                }) }
            }
        }
        pop()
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
    formatting: String = "",
    code: Boolean = false,
) {
    val primary = MaterialTheme.colorScheme.primary
    val masked = buildClozeAnnotatedString(content, clozes, revealedIds, revealAll,
        primary.copy(alpha = 0.16f), primary)
    val annotated = buildAnnotatedString {
        append(masked.text)
        decorate(masked.text, formatting, code, primary)
        masked.spanStyles.forEach { addStyle(it.item, it.start, it.end) }
        masked.getStringAnnotations("answer", 0, masked.length).forEach {
            addStringAnnotation("answer", it.item, it.start, it.end)
        }
    }
    ClickableText(
        text = annotated,
        modifier = modifier,
        style = MaterialTheme.typography.bodyLarge.copy(
            color = MaterialTheme.colorScheme.onSurface,
            fontFamily = if (monospace) FontFamily.Monospace else FontFamily.Default,
        ),
        onClick = { offset ->
            val id = annotated.getStringAnnotations("answer", offset, offset + 1)
                .firstOrNull()?.item?.toLongOrNull()
            if (!revealAll) clozes.firstOrNull { it.id == id }?.let(onToggle)
        },
    )
}
