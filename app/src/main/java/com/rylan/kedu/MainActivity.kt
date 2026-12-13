package com.rylan.kedu

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.foundation.layout.fillMaxSize
import androidx.lifecycle.viewmodel.compose.viewModel
import com.rylan.kedu.notify.Reminder
import com.rylan.kedu.ui.KeduApp
import com.rylan.kedu.ui.KeduViewModel
import com.rylan.kedu.ui.screens.CardEditorScreen
import com.rylan.kedu.ui.screens.PlansScreen
import com.rylan.kedu.ui.screens.ReviewScreen
import com.rylan.kedu.ui.screens.TrashScreen
import com.rylan.kedu.ui.theme.KeduTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // 通知渠道要先建好，且每次启动重排一次闹钟，
        // 防止系统清理掉闹钟后提醒就永久失效了。
        Reminder.ensureChannel(this)
        Reminder.rescheduleIfNeeded(this)

        setContent {
            KeduTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                ) {
                    Root()
                }
            }
        }
    }
}

/** 简易路由：用一个状态变量表示当前在哪个「全屏」页面 */
private sealed interface Overlay {
    data object Home : Overlay
    data class Editor(val cardId: Long) : Overlay
    data class Review(val ids: Set<Long>) : Overlay
    data object Trash : Overlay
    data object Plans : Overlay
}

@Composable
private fun Root() {
    val vm: KeduViewModel = viewModel()
    // Android can reclaim the host Activity while a camera or document picker is open.
    val editorSaver = remember {
        androidx.compose.runtime.saveable.Saver<Overlay, Long>(
            save = { (it as? Overlay.Editor)?.cardId ?: 0L },
            restore = { if (it > 0L) Overlay.Editor(it) else Overlay.Home },
        )
    }
    var overlay by androidx.compose.runtime.saveable.rememberSaveable(stateSaver = editorSaver) {
        mutableStateOf<Overlay>(Overlay.Home)
    }

    // 宽度 >= 600dp 视为平板，使用自适应网格
    val configuration = LocalConfiguration.current
    val isWide = configuration.screenWidthDp >= 600

    var preview by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<Long?>(null) }
    val libraryState = androidx.compose.runtime.saveable.rememberSaveableStateHolder()
    if (overlay == Overlay.Home || overlay is Overlay.Editor) {
        libraryState.SaveableStateProvider("library") {
            KeduApp(
                vm = vm,
                isWide = isWide,
                onOpenCard = { preview = it },
                onCreateCard = { overlay = Overlay.Editor(it) },
                onOpenReview = { overlay = Overlay.Review(it) },
                onOpenTrash = { overlay = Overlay.Trash },
                onOpenPlans = { overlay = Overlay.Plans },
            )
        }
    }
    when (val o = overlay) {
        is Overlay.Home -> preview?.let { id ->
            com.rylan.kedu.ui.screens.CardPeek(vm, id,
                close = { preview = null },
                edit = { overlay = Overlay.Editor(id) })
        } ?: Unit
        is Overlay.Editor -> {
            androidx.activity.compose.BackHandler { overlay = Overlay.Home }
            Surface(Modifier.fillMaxSize()) {
                CardEditorScreen(vm, o.cardId) { overlay = Overlay.Home }
            }
        }

        is Overlay.Review -> {
            ReviewScreen(vm = vm, ids = o.ids, onExit = { overlay = Overlay.Home })
        }

        is Overlay.Trash -> {
            TrashScreen(vm = vm, onBack = { overlay = Overlay.Home })
        }

        is Overlay.Plans -> {
            PlansScreen(vm = vm, onBack = { overlay = Overlay.Home })
        }
    }
}
