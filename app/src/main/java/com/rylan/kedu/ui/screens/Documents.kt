package com.rylan.kedu.ui.screens

import android.content.*
import android.graphics.*
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import android.text.format.Formatter
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.rylan.kedu.data.Block
import com.rylan.kedu.data.BlockType
import kotlinx.coroutines.*
import java.io.File
import java.util.UUID

internal fun newMedia(ctx: Context) = File(File(ctx.filesDir, "pictures").apply { mkdirs() }, UUID.randomUUID().toString())
internal fun mediaUri(ctx: Context, file: File) = FileProvider.getUriForFile(ctx, ctx.packageName + ".files", file)

internal data class PdfPage(val image: Bitmap, val count: Int)

internal fun readPage(file: File, index: Int): PdfPage {
    ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { fd ->
        PdfRenderer(fd).use { pdf ->
            require(pdf.pageCount > 0)
            pdf.openPage(index.coerceIn(0, pdf.pageCount - 1)).use { page ->
                val scale = 2200f / maxOf(page.width, page.height)
                val image = Bitmap.createBitmap((page.width * scale).toInt().coerceAtLeast(1),
                    (page.height * scale).toInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888)
                image.eraseColor(Color.WHITE)
                page.render(image, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                return PdfPage(image, pdf.pageCount)
            }
        }
    }
}

internal fun importDocument(ctx: Context, uri: Uri, pdf: Boolean): String {
    val resolver = ctx.contentResolver
    val name = resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
        if (it.moveToFirst()) it.getString(0) else null
    }?.replace(Regex("[\\r\\n/]"), "_") ?: if (pdf) "文档.pdf" else "附件"
    val mime = if (pdf) "application/pdf" else resolver.getType(uri) ?: "application/octet-stream"
    val target = newMedia(ctx)
    try {
        requireNotNull(resolver.openInputStream(uri)).use { input -> target.outputStream().use { input.copyTo(it) } }
        if (pdf) readPage(target, 0).image.recycle()
        return target.name + "\n" + mime + "\n" + name
    } catch (e: Exception) {
        target.delete()
        throw e
    }
}

@Composable
internal fun DocumentBlock(block: Block, update: ((Block) -> Unit)? = null, delete: (() -> Unit)? = null,
                           insertPage: ((String) -> Unit)? = null) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val pdf = block.type == BlockType.PDF
    val fields = block.content.split('\n', limit = 3)
    val name = fields.getOrNull(2) ?: if (pdf) "PDF 文档" else "附件"
    val mime = fields.getOrNull(1) ?: "application/octet-stream"
    val file = remember(block.content) {
        runCatching { File(ctx.filesDir, "pictures/" + UUID.fromString(fields.first())) }.getOrNull()
    }
    var busy by remember { mutableStateOf(false) }
    fun message(text: String) = Toast.makeText(ctx, text, Toast.LENGTH_SHORT).show()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null && update != null) scope.launch {
            busy = true
            try {
                val data = withContext(Dispatchers.IO) { importDocument(ctx, uri, pdf) }
                update(block.copy(content = data))
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                message(if (pdf) "无法导入，请选择未加密的 PDF" else "无法读取附件，请换一个文件")
            } finally { busy = false }
        }
    }
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("*/*")) { uri ->
        if (uri != null && file != null) scope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching { file.inputStream().use { src ->
                    requireNotNull(ctx.contentResolver.openOutputStream(uri)).use { src.copyTo(it) }
                } }.isSuccess
            }
            message(if (ok) "已另存" else "保存失败")
        }
    }
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
        Column(Modifier.padding(12.dp)) {
            Text(name, style = MaterialTheme.typography.titleMedium)
            if (file != null && file.isFile) {
                Text(Formatter.formatFileSize(ctx, file.length()), style = MaterialTheme.typography.bodySmall)
                if (pdf) key(file) {
                    var page by rememberSaveable { mutableIntStateOf(0) }
                    var zoom by remember { mutableStateOf(false) }
                    var failed by remember(page) { mutableStateOf(false) }
                    val result by key(page) { produceState<PdfPage?>(null) {
                        value = withContext(Dispatchers.IO) { runCatching { readPage(file, page) }.getOrNull() }
                        failed = value == null
                    } }
                    val shown = result
                    if (shown == null) Text(if (failed) "无法预览此页" else "正在加载…")
                    else {
                        BoxWithConstraints(Modifier.fillMaxWidth()) {
                            val width = maxWidth * if (zoom) 2f else 1f
                            Row(Modifier.horizontalScroll(rememberScrollState())) {
                                Image(shown.image.asImageBitmap(), "PDF 第 ${page+1} 页",
                                    Modifier.width(width).aspectRatio(shown.image.width.toFloat()/shown.image.height)
                                        .clickable { zoom = !zoom })
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TextButton({ page-- }, enabled = page > 0) { Text("上一页") }
                            Text("${page+1} / ${shown.count}")
                            TextButton({ page++ }, enabled = page+1 < shown.count) { Text("下一页") }
                            TextButton({ zoom = !zoom }) { Text(if (zoom) "适宽" else "放大") }
                        }
                        if (insertPage != null) FilledTonalButton({
                            scope.launch {
                                busy = true
                                val target = newMedia(ctx)
                                try {
                                    withContext(Dispatchers.IO) {
                                        target.outputStream().use { check(shown.image.compress(Bitmap.CompressFormat.PNG,100,it)) }
                                    }
                                    insertPage(target.name)
                                    message("已添加到卡片末尾，可贴胶带")
                                } catch (e: Exception) {
                                    target.delete()
                                    if (e is CancellationException) throw e
                                    message("提取页面失败")
                                } finally { busy = false }
                            }
                        }, enabled = !busy) { Text("提取本页为胶带图片") }
                    }
                }
            } else if (block.content.isNotBlank()) Text("文件缺失，请重新选择")
            Row(Modifier.horizontalScroll(rememberScrollState())) {
                if (file?.isFile == true) {
                    TextButton({
                        runCatching {
                            val intent = Intent(Intent.ACTION_VIEW).setDataAndType(mediaUri(ctx, file), mime)
                                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            ctx.startActivity(Intent.createChooser(intent, "打开附件"))
                        }.onFailure { message("无法打开，可先另存文件") }
                    }) { Text("其他应用打开") }
                    TextButton({ save.launch(name) }) { Text("另存") }
                }
                if (update != null) TextButton({ picker.launch(arrayOf(if (pdf) "application/pdf" else "*/*")) },
                    enabled = !busy) { Text(if (busy) "导入中…" else if (file == null) "选择文件" else "更换") }
                if (delete != null) TextButton(delete, enabled = !busy) { Text("删除") }
            }
        }
    }
}
