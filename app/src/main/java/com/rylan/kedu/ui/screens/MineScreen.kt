package com.rylan.kedu.ui.screens

import androidx.compose.foundation.clickable
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.Schedule
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import com.rylan.kedu.data.BackupManager
import com.rylan.kedu.data.KeduDatabase
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.rylan.kedu.notify.Reminder
import com.rylan.kedu.ui.KeduViewModel
import androidx.compose.material3.Switch
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.material.icons.outlined.NotificationsActive

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MineScreen(
    vm: KeduViewModel,
    onOpenTrash: () -> Unit,
    onOpenPlans: () -> Unit,
) {
    val total by vm.totalCount.collectAsState()
    val due by vm.dueCount.collectAsState()
    val trash by vm.trash.collectAsState()
    val plans by vm.plans.collectAsState()

    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }

    // ---------- 每日提醒 ----------
    var reminderOn by remember { mutableStateOf(Reminder.isEnabled(context)) }
    var reminderHour by remember { mutableIntStateOf(Reminder.hour(context)) }
    var reminderMinute by remember { mutableIntStateOf(Reminder.minute(context)) }
    var showTimePicker by remember { mutableStateOf(false) }

    // Android 13+ 需要运行时申请通知权限
    val notifPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            Reminder.setEnabled(context, true)
            reminderOn = true
        } else {
            reminderOn = false
            scope.launch { snackbar.showSnackbar("没有通知权限，提醒无法弹出") }
        }
    }

    fun toggleReminder(enable: Boolean) {
        if (enable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            return
        }
        Reminder.setEnabled(context, enable)
        reminderOn = enable
        if (enable) {
            scope.launch {
                snackbar.showSnackbar("已开启，每天 ${two(reminderHour)}:${two(reminderMinute)} 提醒")
            }
        }
    }

    // 导出：让用户选保存位置
    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip"),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val r = BackupManager.export(context, uri, vm.repo)
                snackbar.showSnackbar(
                    r.fold(
                        onSuccess = { "已导出 $it 张卡片" },
                        onFailure = { "导出失败：${it.message}" },
                    ),
                )
            }
        }
    }

    // 导入：让用户选文件
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val db = KeduDatabase.get(context)
                val r = BackupManager.import(context, uri, db)
                snackbar.showSnackbar(
                    r.fold(
                        onSuccess = { "已恢复 $it 张卡片" },
                        onFailure = { "恢复失败：${it.message}" },
                    ),
                )
            }
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text("我的", style = MaterialTheme.typography.titleLarge) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                    ),
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(20.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                    ) {
                        StatItem("总卡片", "$total", Modifier.weight(1f))
                        StatItem("待复习", "$due", Modifier.weight(1f))
                        StatItem("自建计划", "${plans.count { !it.isTemplate }}", Modifier.weight(1f))
                    }
                }
            }
            item { ActivityChart(vm) }

            item {
                Column {
                    SettingRow(
                        icon = Icons.Outlined.Schedule,
                        title = "复习计划",
                        subtitle = "${plans.count { it.isTemplate }} 个内置模板 · 另可自定义复习间隔",
                        onClick = onOpenPlans,
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
                    SettingRow(
                        icon = Icons.Outlined.Delete,
                        title = "回收站",
                        subtitle = if (trash.isEmpty()) "空" else "${trash.size} 张已删除的卡片",
                        onClick = onOpenTrash,
                    )
                }
            }

            item {
                Column {
                    Text(
                        "提醒",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 4.dp, bottom = 4.dp),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Outlined.NotificationsActive,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text("每日提醒", style = MaterialTheme.typography.titleMedium)
                            Text(
                                if (reminderOn) {
                                    "每天 ${two(reminderHour)}:${two(reminderMinute)}，有待复习才提醒"
                                } else {
                                    "关闭时不打扰"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.outline,
                            )
                        }
                        Switch(checked = reminderOn, onCheckedChange = { toggleReminder(it) })
                    }
                    if (reminderOn) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showTimePicker = true }
                                .padding(vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Spacer(Modifier.width(38.dp))
                            Text("提醒时间", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                            Text(
                                "${two(reminderHour)}:${two(reminderMinute)}",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Spacer(Modifier.width(6.dp))
                            Icon(
                                Icons.Filled.ChevronRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.outline,
                            )
                        }
                    }
                }
            }

            item {
                Column {
                    Text(
                        "数据",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 4.dp, bottom = 4.dp),
                    )
                    SettingRow(
                        icon = Icons.Outlined.FileUpload,
                        title = "导出备份",
                        subtitle = "含图片、扫描件和附件 · 卸载后保留在所选位置",
                        onClick = { exportLauncher.launch(BackupManager.suggestFileName()) },
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
                    SettingRow(
                        icon = Icons.Outlined.FileDownload,
                        title = "从备份恢复",
                        subtitle = "会覆盖当前全部数据",
                        onClick = { importLauncher.launch(arrayOf("application/zip", "application/json", "*/*")) },
                    )
                }
            }

            item {
                Column(Modifier.padding(horizontal = 4.dp)) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "刻度 · v${context.packageManager.getPackageInfo(context.packageName, 0).versionName}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.outline,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "卡片保存在此设备中 · 卸载前请手动备份",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.outline,
                    )
                }
            }
        }
    }

    if (showTimePicker) {
        val pickerState = rememberTimePickerState(
            initialHour = reminderHour,
            initialMinute = reminderMinute,
            is24Hour = true,
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = { Text("选择提醒时间") },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    TimePicker(state = pickerState)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    reminderHour = pickerState.hour
                    reminderMinute = pickerState.minute
                    Reminder.setTime(context, pickerState.hour, pickerState.minute)
                    showTimePicker = false
                    scope.launch {
                        snackbar.showSnackbar(
                            "已改为每天 ${two(pickerState.hour)}:${two(pickerState.minute)}",
                        )
                    }
                }) { Text("确定") }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) { Text("取消") }
            },
        )
    }
}

/** 补零成两位，8 → "08" */
private fun two(v: Int): String = if (v < 10) "0$v" else "$v"

@Composable
private fun StatItem(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f),
        )
    }
}

@Composable
private fun SettingRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.outline,
            )
        }
        Icon(
            Icons.Filled.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.outline,
        )
    }
}
