package com.rylan.kedu.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Label
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Label
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.ViewAgenda
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.rylan.kedu.ui.screens.AllCardsScreen
import com.rylan.kedu.ui.screens.MineScreen
import com.rylan.kedu.ui.screens.TagsScreen
import com.rylan.kedu.ui.screens.TodayScreen

enum class Dest(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    TODAY("today", "今日", Icons.Filled.CalendarMonth, Icons.Outlined.CalendarMonth),
    ALL("all", "全部", Icons.Outlined.ViewAgenda, Icons.Outlined.ViewAgenda),
    TAGS("tags", "标签", Icons.Filled.Label, Icons.Outlined.Label),
    MINE("mine", "我的", Icons.Filled.Person, Icons.Outlined.Person),
}

/**
 * 根界面：手机用底部导航，平板用侧边导航。
 */
@Composable
fun KeduApp(
    vm: KeduViewModel,
    isWide: Boolean,
    onOpenCard: (Long) -> Unit,
    onCreateCard: (Long) -> Unit,
    onOpenReview: () -> Unit,
    onOpenTrash: () -> Unit,
    onOpenPlans: () -> Unit,
    onOpenTagsManage: () -> Unit,
) {
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route

    if (isWide) {
        Row(Modifier.fillMaxSize()) {
            NavigationRail(
                containerColor = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxHeight(),
            ) {
                Dest.entries.forEach { dest ->
                    val selected = currentRoute == dest.route
                    NavigationRailItem(
                        selected = selected,
                        onClick = { navController.navigateToTab(dest.route) },
                        icon = {
                            Icon(
                                if (selected) dest.selectedIcon else dest.unselectedIcon,
                                contentDescription = dest.label,
                            )
                        },
                        label = { Text(dest.label) },
                    )
                }
            }
            VerticalDivider()
            NavHost(
                navController = navController,
                startDestination = Dest.TODAY.route,
                modifier = Modifier.fillMaxSize(),
            ) {
                appGraph(vm, onOpenCard, onCreateCard, onOpenReview, onOpenTrash, onOpenPlans, onOpenTagsManage)
            }
        }
    } else {
        Scaffold(
            bottomBar = {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                    Dest.entries.forEach { dest ->
                        val selected = currentRoute == dest.route
                        NavigationBarItem(
                            selected = selected,
                            onClick = { navController.navigateToTab(dest.route) },
                            icon = {
                                Icon(
                                    if (selected) dest.selectedIcon else dest.unselectedIcon,
                                    contentDescription = dest.label,
                                )
                            },
                            label = { Text(dest.label) },
                        )
                    }
                }
            },
        ) { padding ->
            NavHost(
                navController = navController,
                startDestination = Dest.TODAY.route,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
            ) {
                appGraph(vm, onOpenCard, onCreateCard, onOpenReview, onOpenTrash, onOpenPlans, onOpenTagsManage)
            }
        }
    }
}

private fun androidx.navigation.NavHostController.navigateToTab(route: String) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

private fun androidx.navigation.NavGraphBuilder.appGraph(
    vm: KeduViewModel,
    onOpenCard: (Long) -> Unit,
    onCreateCard: (Long) -> Unit,
    onOpenReview: () -> Unit,
    onOpenTrash: () -> Unit,
    onOpenPlans: () -> Unit,
    onOpenTagsManage: () -> Unit,
) {
    composable(Dest.TODAY.route) {
        TodayScreen(vm = vm, onOpenCard = onOpenCard, onStartReview = onOpenReview)
    }
    composable(Dest.ALL.route) {
        AllCardsScreen(vm, onOpenCard, onCreateCard)
    }
    composable(Dest.TAGS.route) {
        TagsScreen(vm = vm, onOpenCard = onOpenCard, onManage = onOpenTagsManage)
    }
    composable(Dest.MINE.route) {
        MineScreen(vm = vm, onOpenTrash = onOpenTrash, onOpenPlans = onOpenPlans)
    }
}
