package com.rylan.kedu.ui.screens

import android.os.SystemClock
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.rylan.kedu.data.Card
import com.rylan.kedu.ui.Glass
import kotlinx.coroutines.delay

@Composable
internal fun HeartMenu(card:Card,save:(Card)->Unit) {
    var menu by remember { mutableStateOf(false) }
    Box {
        IconButton({menu=true},Modifier.size(42.dp)) {
            Icon(if(card.mark==0) Icons.Default.FavoriteBorder else Icons.Default.Favorite,"标记",
                tint=inks.getOrNull(card.mark)?.takeIf {card.mark!=0} ?: LocalContentColor.current)
        }
        DropdownMenu(menu,{menu=false},Modifier.width(194.dp),shape=RoundedCornerShape(24.dp)) {
            hearts.indices.forEach { i ->
                DropdownMenuItem({Text(if(i==0)"取消标记" else hearts[i])},{
                    menu=false
                    save(card.copy(mark=i,isFavorite=i!=0))
                },leadingIcon={ Icon(if(i==0) Icons.Default.HeartBroken else Icons.Default.Favorite,null,tint=inks[i]) })
                if(i==0) HorizontalDivider()
            }
        }
    }
}

internal class DetailClock {
    var enabled by mutableStateOf(true)
    var countEditing by mutableStateOf(true)
    private var read by mutableLongStateOf(0L)
    private var edit by mutableLongStateOf(0L)
    private var start:Long?=null
    private var editing=false
    fun tick() {
        val now=SystemClock.elapsedRealtime()
        val delta=now-(start ?: return)
        if(editing) edit+=delta else read+=delta
        start=now
    }
    fun begin(mode:Boolean) { tick(); editing=mode; start=SystemClock.elapsedRealtime() }
    fun stop() { tick(); start=null }
    fun elapsed()=read+edit
    fun values()=listOf(read,edit,elapsed())
    fun reset() {tick();read=0;edit=0}
}

@Composable
internal fun TrackClock(clock:DetailClock,editing:Boolean) {
    val owner=LocalLifecycleOwner.current
    DisposableEffect(owner,editing,clock.enabled,clock.countEditing) {
        val listener=LifecycleEventObserver { _,event ->
            if(event==Lifecycle.Event.ON_RESUME && clock.enabled && (!editing || clock.countEditing)) clock.begin(editing)
            if(event==Lifecycle.Event.ON_PAUSE) clock.stop()
        }
        owner.lifecycle.addObserver(listener)
        onDispose {owner.lifecycle.removeObserver(listener);clock.stop()}
    }
    LaunchedEffect(clock) { while(true) { delay(250);clock.tick() } }
}

private fun time(ms:Long)="%02d:%02d".format(ms/60000,ms/1000%60)

@Composable
internal fun ClockButton(clock:DetailClock) {
    var menu by remember {mutableStateOf(false)}
    var settings by remember {mutableStateOf(false)}
    Box {
        Glass {
            TextButton({menu=true},contentPadding=PaddingValues(horizontal=6.dp),modifier=Modifier.height(42.dp).semantics { contentDescription="计时器" }) {
                Text(time(clock.elapsed()),color=MaterialTheme.colorScheme.onSurface,maxLines=1)
            }
        }
        DropdownMenu(menu,{menu=false},Modifier.width(212.dp),shape=RoundedCornerShape(24.dp)) {
            clock.values().forEachIndexed { i,v ->
                ListItem(headlineContent={Text(time(v))},supportingContent={Text(listOf("查看用时","编辑用时","总计")[i])},
                    leadingContent={Icon(listOf(Icons.Default.Visibility,Icons.Default.Edit,Icons.Default.Timer)[i],null)})
            }
            HorizontalDivider()
            DropdownMenuItem({Text(if(clock.enabled)"关闭计时" else "开启计时")},{clock.enabled=!clock.enabled;menu=false})
            DropdownMenuItem({Text("计时设置")},{settings=!settings})
            if(settings) {
                DropdownMenuItem({Text("计入编辑用时")},{clock.countEditing=!clock.countEditing},
                    trailingIcon={Switch(clock.countEditing,null)})
                DropdownMenuItem({Text("本次清零")},{clock.reset();menu=false})
            }
        }
    }
}
