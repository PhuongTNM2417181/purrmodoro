package com.purrmodoro.app.core.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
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
import com.purrmodoro.app.core.ui.components.CafeCupIcon
import com.purrmodoro.app.core.ui.components.CoinBadge
import com.purrmodoro.app.core.ui.components.PurrButton
import com.purrmodoro.app.core.ui.components.StatsChartIcon
import com.purrmodoro.app.core.ui.components.TasksIcon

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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PurrmodoroNavShell(
    navController: NavHostController = rememberNavController(),
    coinBalance: Int = 50,
    onCoinClick: (() -> Unit)? = null,
    tasksContent: @Composable (onFocusTask: (Long) -> Unit) -> Unit = { onFocusTask ->
        PlaceholderScreen(
            title = "Tasks",
            subtitle = "Task & Tag management (Issue #19–#20)",
            actionLabel = "Focus Sample Task",
            onAction = { onFocusTask(1L) }
        )
    },
    cafeContent: @Composable (onStartFocus: () -> Unit) -> Unit = { onStartFocus ->
        PlaceholderScreen(
            title = "Cat Cafe",
            subtitle = "3-slot Cafe, Catdex & Shop (Issue #11, #15–#16)",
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

    val selectedTab = when {
        currentDestination?.hierarchy?.any { it.route == PurrmodoroRoute.Tasks.route } == true -> PurrmodoroRoute.Tasks
        currentDestination?.hierarchy?.any { it.route == PurrmodoroRoute.Stats.route } == true -> PurrmodoroRoute.Stats
        else -> PurrmodoroRoute.Cafe
    }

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
                    HorizontalDivider(thickness = 1.5.dp, color = colors.border)
                }
            }
        },
        bottomBar = {
            HandheldRetroDock(
                selectedTab = selectedTab,
                onSelectTab = { target ->
                    navController.navigate(target.route) {
                        popUpTo(navController.graph.findStartDestination().id) {
                            saveState = true
                        }
                        launchSingleTop = true
                        restoreState = true
                    }
                }
            )
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = PurrmodoroRoute.Cafe.route,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            composable(PurrmodoroRoute.Tasks.route) {
                tasksContent { taskId ->
                    navController.navigate(PurrmodoroRoute.FocusSession.createRoute(taskId))
                }
            }

            composable(PurrmodoroRoute.Cafe.route) {
                cafeContent {
                    navController.navigate(PurrmodoroRoute.FocusSession.createRoute())
                }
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
internal fun HandheldRetroDock(
    selectedTab: PurrmodoroRoute,
    onSelectTab: (PurrmodoroRoute) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = PurrmodoroTheme.colors
    val typography = PurrmodoroTheme.typography
    val dockShape = RoundedCornerShape(14.dp)
    val centerKeyShape = RoundedCornerShape(12.dp)
    val ledgeHeight = 3.dp

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.background)
            .navigationBarsPadding()
            .padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 10.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        // Outer dock rail with continuous rounded border and 2D bottom ledge
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
        ) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .padding(top = ledgeHeight)
                    .clip(dockShape)
                    .background(colors.surfaceLedge)
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = ledgeHeight)
                    .clip(dockShape)
                    .background(colors.surfaceSubtle)
                    .border(2.dp, colors.inkBorder, dockShape)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Left tab: Tasks
                val tasksSelected = selectedTab == PurrmodoroRoute.Tasks
                val tasksTint = if (tasksSelected) colors.primary else colors.textPrimary
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .semantics { selected = tasksSelected }
                        .clickable(role = Role.Tab) { onSelectTab(PurrmodoroRoute.Tasks) }
                        .padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    TasksIcon(size = 20.dp, tint = tasksTint)
                    Text(
                        text = "TASKS",
                        style = typography.labelBadge,
                        color = tasksTint,
                        maxLines = 1
                    )
                }

                // Spacer reserving center slot for elevated Cafe key
                Box(modifier = Modifier.weight(1.1f))

                // Right tab: Stats
                val statsSelected = selectedTab == PurrmodoroRoute.Stats
                val statsTint = if (statsSelected) colors.primary else colors.textPrimary
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .semantics { selected = statsSelected }
                        .clickable(role = Role.Tab) { onSelectTab(PurrmodoroRoute.Stats) }
                        .padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    StatsChartIcon(size = 20.dp, tint = statsTint)
                    Text(
                        text = "STATS",
                        style = typography.labelBadge,
                        color = statsTint,
                        maxLines = 1
                    )
                }
            }
        }

        // Center elevated Cafe dock key (rises above the dock rail)
        val cafeSelected = selectedTab == PurrmodoroRoute.Cafe
        val centerBg = if (cafeSelected) colors.primary else colors.surface
        val centerContent = if (cafeSelected) colors.onPrimary else colors.textPrimary

        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .offset(y = (-6).dp)
                .defaultMinSize(minWidth = 104.dp, minHeight = 56.dp)
                .height(IntrinsicSize.Min)
                .semantics { selected = cafeSelected }
                .clickable(role = Role.Tab) { onSelectTab(PurrmodoroRoute.Cafe) }
        ) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .padding(top = ledgeHeight)
                    .clip(centerKeyShape)
                    .background(colors.surfaceLedge)
            )
            Column(
                modifier = Modifier
                    .defaultMinSize(minWidth = 104.dp)
                    .padding(bottom = ledgeHeight)
                    .clip(centerKeyShape)
                    .background(centerBg)
                    .border(2.dp, colors.inkBorder, centerKeyShape)
                    .padding(horizontal = 18.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                CafeCupIcon(size = 22.dp, tint = centerContent)
                Text(
                    text = "CAFE",
                    style = typography.labelBadge,
                    color = centerContent,
                    maxLines = 1
                )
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

@Preview(showBackground = true)
@Composable
private fun HandheldRetroDockLightPreview() {
    PurrmodoroTheme(darkTheme = false) {
        HandheldRetroDock(
            selectedTab = PurrmodoroRoute.Cafe,
            onSelectTab = {}
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun HandheldRetroDockDarkPreview() {
    PurrmodoroTheme(darkTheme = true) {
        HandheldRetroDock(
            selectedTab = PurrmodoroRoute.Tasks,
            onSelectTab = {}
        )
    }
}
