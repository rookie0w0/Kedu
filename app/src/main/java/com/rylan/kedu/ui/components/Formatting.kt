package com.rylan.kedu.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.sp
import com.rylan.kedu.domain.TextEdit

internal enum class Format(val label: String) {
    Bold("粗体"), Italic("斜体"), Underline("下划线"), Strike("删除线"),
    Mark("高亮"), Accent("强调色"), Heading("标题"), Clear("清除格式")
}

// Store contiguous runs of equal style, with UTF-16 offsets matching TextField.
internal data class Run(val start: Int, val end: Int, val bits: Int)
internal fun readRuns(raw: String, length: Int): List<Run> = raw.split(';').mapNotNull {
    val fields = it.split(',')
    if (fields.size != 3) return@mapNotNull null
    val a = fields[0].toIntOrNull() ?: return@mapNotNull null
    val b = fields[1].toIntOrNull() ?: return@mapNotNull null
    val mask = fields[2].toIntOrNull() ?: return@mapNotNull null
    if (a < 0 || b <= a || b > length || mask !in 1..127) null else Run(a,b,mask)
}
private fun List<Run>.encode() = joinToString(";") { "${it.start},${it.end},${it.bits}" }

internal fun changeFormat(raw: String, length: Int, start: Int, end: Int, style: Format): String {
    if (start < 0 || end <= start || end > length) return raw
    val masks = IntArray(length)
    readRuns(raw, length).forEach { masks.fill(it.bits, it.start, it.end) }
    val bit = 1 shl style.ordinal
    val remove = (start until end).all { masks[it] and bit != 0 }
    for (i in start until end) masks[i] = when {
        style == Format.Clear -> 0
        remove -> masks[i] and bit.inv()
        else -> masks[i] or bit
    }
    val runs = mutableListOf<Run>()
    var i = 0
    while (i < length) {
        val a = i++
        while (i < length && masks[i] == masks[a]) i++
        if (masks[a] != 0) runs.add(Run(a,i,masks[a]))
    }
    return runs.encode()
}

internal fun moveFormat(raw: String, before: String, after: String): String {
    if (raw.isBlank()) return ""
    val edit = TextEdit(before, after)
    return readRuns(raw, before.length).mapNotNull { run ->
        edit.relocate(run.start, run.end)?.let { (a,b) -> Run(a,b,run.bits) }
    }.encode()
}

private val token = Regex("""(?s:/\*.*?\*/)|//[^\n]*|#[^\n]*|"(?:\\.|[^"\\])*"|'(?:\\.|[^'\\])*'|\b\d+(?:\.\d+)?\b|\b(?:fun|def|val|var|let|const|class|object|interface|private|public|static|int|double|float|void|boolean|String|function|return|if|else|elif|for|while|from|import|in|as|try|catch|except|finally|throw|new|true|false|null|None|True|False|async|await|SELECT|FROM|WHERE|INSERT|UPDATE|DELETE|JOIN|AND|OR)\b|\b\w+(?=\()""")

internal fun AnnotatedString.Builder.decorate(text: String, raw: String, code: Boolean, accent: Color) {
    val dark = accent.red > .45f
    if (code) token.findAll(text).forEach { m ->
        val color = when {
            m.value.first() in "#/" -> if (dark) 0xFF97C9B4 else 0xFF437769
            m.value.first() in "\"'" -> if (dark) 0xFFFFB68B else 0xFFA3411C
            m.value.first().isDigit() -> if (dark) 0xFFF8D56E else 0xFF926100
            text.getOrNull(m.range.last+1) == '(' -> if (dark) 0xFF90C4FF else 0xFF135FAC
            else -> if (dark) 0xFFD2ADFF else 0xFF8139A4
        }
        addStyle(SpanStyle(color = Color(color)), m.range.first, m.range.last + 1)
    }
    readRuns(raw, text.length).forEach { run ->
        fun has(f: Format) = run.bits and (1 shl f.ordinal) != 0
        val lines = listOfNotNull(TextDecoration.Underline.takeIf { has(Format.Underline) },
            TextDecoration.LineThrough.takeIf { has(Format.Strike) })
        addStyle(SpanStyle(
            fontWeight = if (has(Format.Bold) || has(Format.Heading)) FontWeight.Bold else null,
            fontStyle = if (has(Format.Italic)) FontStyle.Italic else null,
            textDecoration = if (lines.isEmpty()) null else TextDecoration.combine(lines),
            fontSize = if (has(Format.Heading)) 22.sp else androidx.compose.ui.unit.TextUnit.Unspecified,
            color = if (has(Format.Accent)) accent else Color.Unspecified,
            background = if (has(Format.Mark)) Color(0x66FFCF42) else Color.Unspecified,
        ), run.start, run.end)
    }
}
