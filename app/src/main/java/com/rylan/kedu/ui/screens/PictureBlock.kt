package com.rylan.kedu.ui.screens

import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.rylan.kedu.data.Block
import java.io.File
import java.util.UUID
import kotlinx.coroutines.*

internal fun decodePicture(file: File, software: Boolean = false): ImageBitmap {
    val bitmap = if (Build.VERSION.SDK_INT >= 28) {
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(file)) { decoder, info, _ ->
            if (software) decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val side = maxOf(info.size.width, info.size.height)
            if (side > 2560) decoder.setTargetSize(
                (info.size.width * 2560L / side).toInt().coerceAtLeast(1),
                (info.size.height * 2560L / side).toInt().coerceAtLeast(1))
        }
    } else {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, options)
        options.inJustDecodeBounds = false
        while (maxOf(options.outWidth, options.outHeight) / options.inSampleSize > 2560)
            options.inSampleSize *= 2
        requireNotNull(BitmapFactory.decodeFile(file.path, options))
    }
    return bitmap.asImageBitmap()
}

@Composable
internal fun PictureBlock(block: Block, update: ((Block) -> Unit)? = null,
                          delete: (() -> Unit)? = null, revealAll: Boolean = false) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val directory = File(context.filesDir, "pictures")
    val name = block.content.substringBefore('\n')
    var failure by remember(block.id, name) { mutableStateOf(false) }
    var busy by remember(block.id) { mutableStateOf(false) }
    val bitmap by key(name) {
        produceState<ImageBitmap?>(null) {
            if (name.isNotEmpty()) {
                value = withContext(Dispatchers.IO) {
                    runCatching { decodePicture(File(directory, File(name).name)) }.getOrNull()
                }
                failure = value == null
            }
        }
    }
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        bitmap?.let { photo ->
            key(block.id, name, revealAll) { TapePhoto(photo, block, update, revealAll) }
        }
        if (failure) Text("图片无法读取，请重新选择", color = MaterialTheme.colorScheme.error)
        if (update != null && delete != null) {
            val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
                if (uri != null) scope.launch {
                    busy = true
                    val target = File(directory, UUID.randomUUID().toString())
                    try {
                        withContext(Dispatchers.IO) {
                            directory.mkdirs()
                            requireNotNull(context.contentResolver.openInputStream(uri)).use { input ->
                                target.outputStream().use { input.copyTo(it) }
                            }
                            decodePicture(target)
                        }
                        update(block.copy(content = target.name))
                    } catch (e: Exception) {
                        target.delete()
                        if (e is CancellationException) throw e
                        failure = true
                    } finally { busy = false }
                }
            }
            Row {
                Button({ picker.launch("image/*") }, enabled = !busy) {
                    Text(if (busy) "导入中…" else if (name.isEmpty()) "选择图片" else "更换图片")
                }
                Spacer(Modifier.weight(1f))
                TextButton(delete, enabled = !busy) { Text("删除图片") }
            }
        }
    }
}
