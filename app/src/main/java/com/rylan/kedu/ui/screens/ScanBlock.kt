package com.rylan.kedu.ui.screens

import android.graphics.Bitmap
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.rylan.kedu.data.Block
import com.rylan.kedu.data.BlockType
import java.io.File
import java.util.UUID
import kotlinx.coroutines.*
import kotlin.math.*

private val corners = listOf(Offset.Zero, Offset(1f,0f), Offset(1f,1f), Offset(0f,1f))

internal fun straighten(input: Bitmap, crop: List<Offset>, mono: Boolean): Bitmap {
    val p = crop.map { Offset(it.x * input.width, it.y * input.height) }
    require(p.size == 4)
    for (i in p.indices) {
        val a = p[(i+1)%4] - p[i]
        val b = p[(i+2)%4] - p[(i+1)%4]
        require(a.x * b.y - a.y * b.x > 1f)
    }
    val w = max((p[1]-p[0]).getDistance(), (p[2]-p[3]).getDistance())
    val h = max((p[2]-p[1]).getDistance(), (p[3]-p[0]).getDistance())
    val scale = min(1f, 2560f/max(w,h))
    val width = (w * scale).roundToInt()
    val height = (h * scale).roundToInt()
    require(width >= 16 && height >= 16)
    val src = p.flatMap { listOf(it.x, it.y) }.toFloatArray()
    val dst = corners.flatMap { listOf(it.x * width, it.y * height) }.toFloatArray()
    val transform = Matrix()
    require(transform.setPolyToPoly(src, 0, dst, 0, 4))
    val paint = Paint(Paint.FILTER_BITMAP_FLAG)
    if (mono) {
        val gray = ColorMatrix().apply { setSaturation(0f) }
        val contrast = ColorMatrix(floatArrayOf(
            1.65f,0f,0f,0f,-68f, 0f,1.65f,0f,0f,-68f,
            0f,0f,1.65f,0f,-68f, 0f,0f,0f,1f,0f))
        gray.postConcat(contrast)
        paint.colorFilter = ColorMatrixColorFilter(gray)
    }
    return Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888).also {
        it.eraseColor(android.graphics.Color.WHITE)
        android.graphics.Canvas(it).drawBitmap(input, transform, paint)
    }
}

@Composable
internal fun ScanBlock(block: Block, update: (Block) -> Unit, delete: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val dir = remember { File(ctx.cacheDir, "capture").apply { mkdirs() } }
    LaunchedEffect(dir) {
        withContext(Dispatchers.IO) {
            val cutoff = System.currentTimeMillis() - 24L * 3600 * 1000
            dir.listFiles()?.filter { it.isFile && it.lastModified() < cutoff }?.forEach { it.delete() }
        }
    }
    var path by rememberSaveable(block.id) { mutableStateOf("") }
    var editing by rememberSaveable(block.id) { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    fun error(text: String) = Toast.makeText(ctx, text, Toast.LENGTH_SHORT).show()
    fun clear() {
        if (path.isNotBlank()) File(dir,path).delete()
        path = ""
        editing = false
    }
    fun prepare(): File {
        clear()
        path = UUID.randomUUID().toString() + ".jpg"
        return File(dir,path)
    }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        if (ok) editing = true else clear()
    }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) scope.launch {
            busy = true
            val tmp = prepare()
            try {
                withContext(Dispatchers.IO) {
                    requireNotNull(ctx.contentResolver.openInputStream(uri)).use { src ->
                        tmp.outputStream().use { src.copyTo(it) }
                    }
                }
                editing = true
            } catch (e: Exception) {
                clear()
                if (e is CancellationException) throw e
                error("无法读取照片")
            } finally { busy = false }
        }
    }
    Column {
        Text("文档扫描", style = MaterialTheme.typography.titleMedium)
        Row(Modifier.horizontalScroll(rememberScrollState())) {
            Button({
                runCatching { camera.launch(mediaUri(ctx,prepare())) }
                    .onFailure { clear(); error("未找到相机，请从相册导入") }
            }, enabled = !busy) { Text("拍摄文档") }
            TextButton({ gallery.launch("image/*") }, enabled = !busy) { Text("从相册导入") }
            TextButton(delete, enabled = !busy) { Text("删除") }
        }
    }
    if (!editing) return
    val source by produceState<Bitmap?>(null, path) {
        val tmp = File(dir,path)
        value = withContext(Dispatchers.IO) { runCatching { decodePicture(tmp, true).asAndroidBitmap() }.getOrNull() }
        if (value == null) { clear(); error("读取失败，请重新拍摄") }
    }
    val original = source ?: return
    var turns by remember { mutableIntStateOf(0) }
    var mono by remember { mutableStateOf(true) }
    val image = remember(turns,original) {
        if (turns == 0) original else Bitmap.createBitmap(original,0,0,original.width,original.height,
            Matrix().apply { postRotate(90f * turns) },true)
    }
    var crop by remember(turns) { mutableStateOf(corners) }
    Dialog(onDismissRequest = { if (!busy) clear() }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.safeDrawingPadding().padding(16.dp)) {
                Text("拖动四角，对齐纸张边缘", style = MaterialTheme.typography.titleMedium)
                Row(Modifier.horizontalScroll(rememberScrollState())) {
                    TextButton({ turns = (turns+1)%4 }) { Text("旋转") }
                    TextButton({ crop = corners }) { Text("重置") }
                    FilterChip(mono, { mono = !mono }, { Text("黑白增强") })
                }
                Box(Modifier.weight(1f).fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                    Box(Modifier.aspectRatio(image.width.toFloat()/image.height)) {
                        Image(image.asImageBitmap(), "待校正文档", Modifier.matchParentSize(),
                            colorFilter = if (mono) ColorFilter.colorMatrix(androidx.compose.ui.graphics.ColorMatrix().apply { setToSaturation(0f) }) else null)
                        Canvas(Modifier.matchParentSize().pointerInput(turns) {
                            var at = 0
                            detectDragGestures(onDragStart = { start ->
                                at = crop.indices.minBy { (crop[it].pixel(size) - start).getDistance() }
                            }) { change, _ ->
                                change.consume()
                                crop = crop.toMutableList().apply { set(at, change.position.normal(this@pointerInput.size)) }
                            }
                        }) {
                            val points = crop.map { Offset(it.x*size.width, it.y*size.height) }
                            points.forEachIndexed { i,pt ->
                                drawLine(Color(0xFF00AC90),pt,points[(i+1)%4],3.dp.toPx())
                            }
                            points.forEach {
                                drawCircle(Color.White,11.dp.toPx(),it)
                                drawCircle(Color(0xFF00876E),8.dp.toPx(),it)
                            }
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton({ clear() }, enabled = !busy) { Text("取消") }
                    Button({
                        val selected = crop
                        val filter = mono
                        busy = true
                        scope.launch {
                            val target = newMedia(ctx)
                            try {
                                withContext(Dispatchers.IO) {
                                    val page = straighten(image, selected, filter)
                                    try { target.outputStream().use { check(page.compress(Bitmap.CompressFormat.JPEG,94,it)) } }
                                    finally { page.recycle() }
                                }
                                update(block.copy(type = BlockType.IMAGE, content = target.name))
                                clear()
                            } catch (e: Exception) {
                                target.delete()
                                if (e is CancellationException) throw e
                                error("请检查四角是否交叉，以及设备可用空间")
                            } finally { busy = false }
                        }
                    }, enabled = !busy) { Text(if (busy) "正在校正…" else "校正并插入") }
                }
            }
        }
    }
}
