package com.rylan.kedu.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.widget.Toast
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.draganddrop.dragAndDropTarget
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draganddrop.*
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.*
import java.io.File
import java.util.UUID

internal fun pictureFile(context: Context) =
    File(File(context.filesDir,"pictures").apply { mkdirs() }, UUID.randomUUID().toString())

internal fun renderBoard(session: ScratchSession, file: File) {
    val size = session.size
    require(size.width > 0 && size.height > 0)
    val scale = 2048f / maxOf(size.width,size.height)
    val bitmap = Bitmap.createBitmap((size.width*scale).toInt(),(size.height*scale).toInt(), Bitmap.Config.ARGB_8888)
    try {
        val canvas = Canvas(bitmap)
        canvas.drawColor(android.graphics.Color.WHITE)
        val brush = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeWidth=4f; strokeCap=Paint.Cap.ROUND }
        for (stroke in session.strokes) {
            brush.color=stroke.color.toArgb()
            stroke.points.forEachIndexed { i,p ->
                val a=stroke.points[maxOf(0,i-1)]
                if(i==0) canvas.drawPoint(p.x*bitmap.width,p.y*bitmap.height,brush)
                else canvas.drawLine(a.x*bitmap.width,a.y*bitmap.height,p.x*bitmap.width,p.y*bitmap.height,brush)
            }
        }
        file.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG,100,it)) }
    } finally { bitmap.recycle() }
}

@Composable
internal fun Whiteboard(close:()->Unit, insert:(String)->Unit) {
    val session=remember { ScratchSession() }
    val context=LocalContext.current
    val scope=rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    Dialog({ if(!busy) close() },properties=DialogProperties(usePlatformDefaultWidth=false)) {
        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.safeDrawingPadding().padding(12.dp)) {
                Row {
                    TextButton(close,enabled=!busy){Text("取消")}
                    Spacer(Modifier.weight(1f))
                    Button({
                        busy=true
                        val file=pictureFile(context)
                        scope.launch {
                            try {
                                withContext(Dispatchers.IO) { renderBoard(session,file) }
                                insert(file.name)
                                close()
                            } catch(e:Exception) {
                                file.delete()
                                if(e is CancellationException) throw e
                                Toast.makeText(context,"手绘图保存失败",Toast.LENGTH_SHORT).show()
                            } finally { busy=false }
                        }
                    },enabled=!busy && session.strokes.isNotEmpty()){Text("插入手绘图")}
                }
                if (!busy) ScratchPad(true,true,session,board=true) else CircularProgressIndicator()
            }
        }
    }
}

internal fun ClipData?.imageUris() = (0 until (this?.itemCount ?: 0)).mapNotNull {
    this?.getItemAt(it)?.uri?.takeIf { uri -> uri.scheme=="content" }
}

@Composable
internal fun imageDrop(paste:Boolean, consumed:()->Unit, insert:(String)->Unit):Modifier {
    val context=LocalContext.current
    val activity=LocalActivity.current
    val scope=rememberCoroutineScope()
    val latest by rememberUpdatedState(insert)
    fun receive(data:ClipData?, release:()->Unit = {}) {
        val uris=data.imageUris()
        scope.launch {
            var imported=0
            try {
                for(uri in uris) {
                    val file=pictureFile(context)
                    try {
                        withContext(Dispatchers.IO) {
                            requireNotNull(context.contentResolver.openInputStream(uri)).use { src ->
                                file.outputStream().use { src.copyTo(it) }
                            }
                            decodePicture(file)
                        }
                        latest(file.name)
                        imported++
                    } catch(e:Exception) {
                        file.delete()
                        if(e is CancellationException) throw e
                    }
                }
                Toast.makeText(context,if(imported==0) "没有可读取的图片，请复制图片后粘贴" else "已插入 $imported 张图片",Toast.LENGTH_SHORT).show()
            } finally { release() }
        }
    }
    LaunchedEffect(paste) {
        if(paste) {
            receive(context.getSystemService(ClipboardManager::class.java)?.primaryClip)
            consumed()
        }
    }
    val target=remember(activity) {
        object:DragAndDropTarget {
            override fun onDrop(event:DragAndDropEvent):Boolean {
                val native=event.toAndroidDragEvent()
                val grant=runCatching { activity?.requestDragAndDropPermissions(native) }.getOrNull()
                receive(native.clipData) { grant?.release() }
                return true
            }
        }
    }
    return Modifier.dragAndDropTarget({ event ->
        val description=event.toAndroidDragEvent().clipDescription
        description?.hasMimeType("image/*")==true || description?.hasMimeType("text/uri-list")==true ||
            description?.hasMimeType("application/octet-stream")==true
    },target)
}
