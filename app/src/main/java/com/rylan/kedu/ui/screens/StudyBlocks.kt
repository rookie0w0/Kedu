package com.rylan.kedu.ui.screens

import androidx.compose.animation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import com.rylan.kedu.data.Block
import com.rylan.kedu.data.Cloze
import java.text.BreakIterator
import java.util.Locale

@Composable
internal fun Flip(block: Block, revealAll: Boolean) {
    var opened by remember(block.id, revealAll) { mutableStateOf(false) }
    val front = block.content.substringBefore('\n').ifBlank { "问题" }
    val back = block.content.substringAfter('\n', "").ifBlank { "尚未填写答案" }
    Surface(onClick = { opened = !opened }, enabled = !revealAll, modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.primaryContainer) {
        AnimatedContent(opened || revealAll, label = "翻面", transitionSpec = {
            (fadeIn() + slideInVertically { it / 4 }) togetherWith fadeOut()
        }) { shown ->
            Column(Modifier.fillMaxWidth().heightIn(min = 148.dp).padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Text(front, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(10.dp))
                if (shown) Text(back, style = MaterialTheme.typography.bodyLarge)
                if (!revealAll) Text(if (shown) "点按盖回" else "点按查看答案",
                    Modifier.padding(top = 6.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@Composable
internal fun WebLink(raw: String) {
    val handler = LocalUriHandler.current
    val url = raw.trim()
    val host = runCatching { java.net.URI(url).takeIf { it.scheme == "https" || it.scheme == "http" }?.host }.getOrNull()
    var failed by remember(url) { mutableStateOf(false) }
    OutlinedButton(onClick = { failed = runCatching { handler.openUri(url) }.isFailure },
        enabled = host != null, shape = RoundedCornerShape(16.dp)) {
        Text(when { failed -> "无法打开链接"; host == null -> "请输入完整网页地址"; else -> "↗  $url" })
    }
}

internal fun tokens(text: String): List<IntRange> {
    val iterator = BreakIterator.getWordInstance(Locale.CHINESE)
    iterator.setText(text)
    return buildList {
        var start = iterator.first()
        var end = iterator.next()
        while (end != BreakIterator.DONE) {
            if (text.substring(start, end).isNotBlank()) add(start until end)
            start = end
            end = iterator.next()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun WordSheet(text: String, clozes: List<Cloze>, dismiss: () -> Unit, apply: (List<IntRange>) -> Unit) {
    val words = remember(text) { tokens(text) }
    val selected = remember(text) { mutableStateListOf<IntRange>() }
    ModalBottomSheet(onDismissRequest = dismiss) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 16.dp)) {
            Text("选词挖空", style = MaterialTheme.typography.headlineSmall)
            Text("可选多个词，灰色的词已有挖空。", style = MaterialTheme.typography.bodySmall)
            FlowRow(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                words.forEach { range ->
                    FilterChip(range in selected, {
                        if (!selected.remove(range)) selected.add(range)
                    }, { Text(text.substring(range)) },
                        enabled = clozes.none { it.startIndex <= range.last && it.endIndex > range.first })
                }
            }
            Button({ apply(selected.toList()); dismiss() }, Modifier.fillMaxWidth(), enabled = selected.isNotEmpty()) {
                Text("设为挖空 · ${selected.size} 处")
            }
        }
    }
}
