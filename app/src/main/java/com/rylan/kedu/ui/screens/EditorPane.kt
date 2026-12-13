package com.rylan.kedu.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.rylan.kedu.data.Block
import com.rylan.kedu.data.Cloze

@Composable
internal fun EditorPane(
    modifier: Modifier, title: String, blocks: List<Block>, blanks: List<Cloze>,
    session: ScratchSession, scratch: Boolean, onChange: (Boolean) -> Unit, close: () -> Unit
) {
    val scroll = rememberScrollState()
    var revealed by remember(blocks, blanks) { mutableStateOf(false) }
    Surface(modifier, shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                FilterChip(!scratch, { onChange(false) }, { Text("实时预览") })
                Spacer(Modifier.width(8.dp))
                FilterChip(scratch, { onChange(true) }, { Text("手写草稿") })
                Spacer(Modifier.weight(1f))
                TextButton(close) { Text("收起") }
            }
            if (scratch) Text("临时草稿 · 关闭编辑器后清空", style = MaterialTheme.typography.labelMedium)
            ScratchPad(scratch, expanded = true, session = session)
            if (!scratch) {
                Surface(Modifier.fillMaxWidth().weight(1f), shape = RoundedCornerShape(18.dp)) {
                    Column(Modifier.verticalScroll(scroll).padding(18.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        Text(title.ifBlank { "未命名" }, style = MaterialTheme.typography.headlineSmall)
                        if (blocks.all { it.content.isBlank() }) {
                            Text("在左侧输入内容，这里会显示复习时的效果。", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        StudyContent(blocks, blanks, revealed)
                    }
                }
                if (blanks.isNotEmpty() || blocks.any { it.type == com.rylan.kedu.data.BlockType.FLIP || it.content.contains("\n[[") }) {
                    FilledTonalButton({ revealed = !revealed }, Modifier.fillMaxWidth()) {
                        Text(if (revealed) "全部盖回" else "揭示答案")
                    }
                }
            }
        }
    }
}
