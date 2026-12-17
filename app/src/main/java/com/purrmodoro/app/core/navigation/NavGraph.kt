package com.purrmodoro.app.core.navigation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.purrmodoro.app.core.theme.PurrmodoroTheme
import com.purrmodoro.app.core.ui.components.CoinBadge
import com.purrmodoro.app.core.ui.components.PurrButton
import com.purrmodoro.app.domain.model.EconomyConfig

sealed class PurrmodoroRoute(val route: String) {
    data object Tasks : PurrmodoroRoute("tasks")
    data object Cafe : PurrmodoroRoute("cafe")
    data object Stats : PurrmodoroRoute("stats")
    data object FocusSession : PurrmodoroRoute("focus_session?taskId={taskId}") {
        const val ARG_TASK_ID = "taskId"
        fun createRoute(taskId: Long? = null): String {
            return if (taskId != null) {
                "focus_session?taskId=$taskId"
            } else {
                "focus_session"
            }
        }
    }
}

private data class BottomNavTab(
    val route: PurrmodoroRoute,
    val label: String,
    val badgeText: String
)

private val bottomNavTabs = listOf(
    BottomNavTab(PurrmodoroRoute.Tasks, "Tasks", "✓"),
    BottomNavTab(PurrmodoroRoute.Cafe, "Cafe", "⌂"),
    BottomNavTab(PurrmodoroRoute.Stats, "Stats", "★")
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PurrmodoroNavShell(
    navController: NavHostController = rememberNavController(),
    coinBalance: Int = EconomyConfig.STARTER_FISH_COINS,
    onCoinClick: (() -> Unit)? = null,
    tasksContent: @Composable (onFocusTask: (Long) -> Unit) -> Unit = { onFocusTask ->
        PlaceholderScreen(
            title = "Tasks",
            subtitle = "Task & Tag management (Issue #19–#20)",
            actionLabel = "Focus Sample Task",
            onAction = { onFocusTask(1L) }
        )
    },
    cafeContent: @Composable (onStartFocus: () -> Unit, onNavigateToStats: () -> Unit) -> Unit = { onStartFocus, _ ->
        PlaceholderScreen(
            title = "Cat Cafe",
            subtitle = "3-slot Cafe, Catdex & Shop (Issue #10–#11)",
            actionLabel = "FOCUS NOW",
            onAction = onStartFocus
        )
    },
    statsContent: @Composable () -> Unit = {
        PlaceholderScreen(
            title = "Stats",
            subtitle = "Streak & Focus charts (Issue #21–#22)"
        )
    },
    focusSessionContent: @Composable (taskId: Long?, onBackToCafe: () -> Unit) -> Unit = { taskId, _ ->
        PlaceholderScreen(
            title = "Focus Session",
            subtitle = if (taskId != null) "Linked to Task #$taskId" else "Free Focus"
        )
    }
) {
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val currentRoute = currentDestination?.route

    val showTopBar = currentRoute != PurrmodoroRoute.Cafe.route
    val isFocusRoute = currentRoute?.startsWith("focus_session") == true

    val colors = PurrmodoroTheme.colors
    val typography = PurrmodoroTheme.typography

    Scaffold(
        containerColor = colors.background,
        topBar = {
            if (showTopBar) {
                Column {
                    TopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = colors.surface,
                            titleContentColor = colors.textPrimary,
                            navigationIconContentColor = colors.textPrimary
                        ),
                        title = {
                            val title = when {
                                currentRoute == PurrmodoroRoute.Tasks.route -> "Tasks"
                                currentRoute == PurrmodoroRoute.Stats.route -> "Stats"
                                isFocusRoute -> "Focus Session"
                                else -> "Purrmodoro"
                            }
                            Text(text = title, style = typography.headlineScreen)
                        },
                        navigationIcon = {
                            if (isFocusRoute) {
                                TextButton(onClick = { navController.popBackStack() }) {
                                    Text(
                                        text = "← Cafe",
                                        style = typography.bodyRegular,
                                        color = colors.textPrimary
                                    )
                                }
                            }
                        },
                        actions = {
                            CoinBadge(
                                balance = coinBalance,
                                onClick = onCoinClick,
                                modifier = Modifier.padding(end = 12.dp)
                            )
                        }
                    )
                    HorizontalDivider(thickness = 1.dp, color = colors.border)
                }
            }
        },
        bottomBar = {
            Column(modifier = Modifier.navigationBarsPadding()) {
                HorizontalDivider(thickness = 1.dp, color = colors.border)
                NavigationBar(
                    modifier = Modifier.height(64.dp),
                    containerColor = colors.surface,
                    tonalElevation = 0.dp
                ) {
                    bottomNavTabs.forEach { tab ->
                        val selected = currentDestination?.hierarchy?.any {
                            it.route == tab.route.route ||
                                (tab.route == PurrmodoroRoute.Cafe && isFocusRoute)
                        } == true

                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                navController.navigate(tab.route.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = colors.primary,
                                selectedTextColor = colors.primary,
                                indicatorColor = colors.surfaceSubtle,
                                unselectedIconColor = colors.textSecondary,
                                unselectedTextColor = colors.textSecondary
                            ),
                            icon = { Text(text = tab.badgeText, style = typography.titleCard) },
                            label = { Text(text = tab.label, style = typography.labelBadge) }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        val layoutDirection = LocalLayoutDirection.current
        NavHost(
            navController = navController,
            startDestination = PurrmodoroRoute.Cafe.route,
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    start = innerPadding.calculateStartPadding(layoutDirection),
                    top = if (showTopBar) innerPadding.calculateTopPadding() else 0.dp,
                    end = innerPadding.calculateEndPadding(layoutDirection),
                    bottom = innerPadding.calculateBottomPadding()
                )
        ) {
            composable(PurrmodoroRoute.Tasks.route) {
                tasksContent { taskId ->
                    navController.navigate(PurrmodoroRoute.FocusSession.createRoute(taskId))
                }
            }

            composable(PurrmodoroRoute.Cafe.route) {
                cafeContent(
                    {
                        navController.navigate(PurrmodoroRoute.FocusSession.createRoute())
                    },
                    {
                        navController.navigate(PurrmodoroRoute.Stats.route) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                )
            }

            composable(PurrmodoroRoute.Stats.route) {
                statsContent()
            }

            composable(
                route = PurrmodoroRoute.FocusSession.route,
                arguments = listOf(
                    navArgument(PurrmodoroRoute.FocusSession.ARG_TASK_ID) {
                        type = NavType.LongType
                        defaultValue = -1L
                    }
                )
            ) { backStackEntry ->
                val rawTaskId = backStackEntry.arguments?.getLong(PurrmodoroRoute.FocusSession.ARG_TASK_ID) ?: -1L
                val taskId = rawTaskId.takeIf { it > 0L }
                focusSessionContent(taskId) {
                    navController.popBackStack(PurrmodoroRoute.Cafe.route, inclusive = false)
                }
            }
        }
    }
}

@Composable
private fun PlaceholderScreen(
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = title,
                style = PurrmodoroTheme.typography.headlineScreen,
                color = PurrmodoroTheme.colors.textPrimary
            )
            Text(
                text = subtitle,
                style = PurrmodoroTheme.typography.bodyRegular,
                color = PurrmodoroTheme.colors.textSecondary
            )
            if (actionLabel != null && onAction != null) {
                PurrButton(onClick = onAction) {
                    Text(text = actionLabel)
                }
            }
        }
    }
}
