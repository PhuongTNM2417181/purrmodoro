package com.purrmodoro.app.core.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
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
import com.purrmodoro.app.core.ui.components.BackArrowIcon
import com.purrmodoro.app.core.ui.components.CafeCupIcon
import com.purrmodoro.app.core.ui.components.CoinBadge
import com.purrmodoro.app.core.ui.components.FreeFocusTimerBanner
import com.purrmodoro.app.core.ui.components.InlineTaskTimerPill
import com.purrmodoro.app.core.ui.components.PurrButton
import com.purrmodoro.app.core.ui.components.PurrButtonVariant
import com.purrmodoro.app.core.ui.components.PurrCard
import com.purrmodoro.app.domain.model.EconomyConfig
import com.purrmodoro.app.domain.model.SessionMode
import com.purrmodoro.app.core.ui.components.StatsChartIcon
import com.purrmodoro.app.core.ui.components.TasksIcon

enum class ActiveTimerStatus {
    RUNNING,
    PAUSED
}

data class ActiveTimerBannerState(
    val status: ActiveTimerStatus,
    val sessionMode: SessionMode,
    val formattedRemaining: String,
    val isExpiredPendingClaim: Boolean = false,
    val progressFraction: Float = 1f,
    val linkedTaskId: Long? = null,
    val linkedTaskTitle: String? = null
) {
    fun pillLabel(): String = when {
        isExpiredPendingClaim -> "FINISHED · 00:00"
        status == ActiveTimerStatus.PAUSED -> "PAUSED · $formattedRemaining"
        sessionMode == SessionMode.BREAK -> "BREAK · $formattedRemaining"
        else -> "FOCUSING · $formattedRemaining"
    }

    fun isLinkedToTask(taskId: Long): Boolean = linkedTaskId == taskId

    fun bannerTitle(): String = when {
        isExpiredPendingClaim -> "SESSION FINISHED"
        status == ActiveTimerStatus.PAUSED ->
            if (!linkedTaskTitle.isNullOrBlank()) "PAUSED · $linkedTaskTitle" else "PAUSED"
        sessionMode == SessionMode.BREAK -> "BREAK"
        !linkedTaskTitle.isNullOrBlank() -> "FOCUSING · $linkedTaskTitle"
        else -> "FREE FOCUS"
    }
}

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
    coinBalance: Int = EconomyConfig.STARTER_FISH_COINS,
    activeTimerBanner: ActiveTimerBannerState? = null,
    onCoinClick: (() -> Unit)? = null,
    tasksContent: @Composable (
        activeTimer: ActiveTimerBannerState?,
        onFocusTask: (Long) -> Unit,
        onReturnToTimer: () -> Unit
    ) -> Unit = { activeTimer, onFocusTask, onReturnToTimer ->
        TasksPlaceholderScreen(
            activeTimer = activeTimer,
            onFocusTask = onFocusTask,
            onReturnToTimer = onReturnToTimer
        )
    },
    cafeContent: @Composable (onStartFocus: () -> Unit, onNavigateToStats: () -> Unit) -> Unit = { onStartFocus, _ ->
        PlaceholderScreen(
            title = "Cat Cafe",
            subtitle = "3-slot Cafe, Catdex & Shop (Issue #10–#11)",
            actionLabel = activeTimerBanner?.pillLabel() ?: "FOCUS NOW",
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

    val colors = PurrmodoroTheme.colors

    val selectedTab = when {
        currentDestination?.hierarchy?.any { it.route == PurrmodoroRoute.Tasks.route } == true -> PurrmodoroRoute.Tasks
        currentDestination?.hierarchy?.any { it.route == PurrmodoroRoute.Stats.route } == true -> PurrmodoroRoute.Stats
        else -> PurrmodoroRoute.Cafe
    }

    val isOnStats = currentDestination?.route == PurrmodoroRoute.Stats.route

    Scaffold(
        containerColor = colors.background,
        bottomBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.background)
            ) {
                AnimatedVisibility(
                    visible = activeTimerBanner != null && isOnStats,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    if (activeTimerBanner != null) {
                        MiniTimerBar(
                            banner = activeTimerBanner,
                            onClick = {
                                navController.navigate(PurrmodoroRoute.FocusSession.createRoute()) {
                                    launchSingleTop = true
                                }
                            },
                            modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 8.dp)
                        )
                    }
                }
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
        }
    ) { innerPadding ->
        val layoutDirection = LocalLayoutDirection.current
        NavHost(
            navController = navController,
            startDestination = PurrmodoroRoute.Cafe.route,
            enterTransition = { fadeIn(animationSpec = tween(durationMillis = 150)) },
            exitTransition = { fadeOut(animationSpec = tween(durationMillis = 150)) },
            popEnterTransition = { fadeIn(animationSpec = tween(durationMillis = 150)) },
            popExitTransition = { fadeOut(animationSpec = tween(durationMillis = 150)) },
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    start = innerPadding.calculateStartPadding(layoutDirection),
                    top = 0.dp,
                    end = innerPadding.calculateEndPadding(layoutDirection),
                    bottom = innerPadding.calculateBottomPadding()
                )
        ) {
            composable(PurrmodoroRoute.Tasks.route) {
                PurrmodoroTopBarScreen(
                    title = "Tasks",
                    coinBalance = coinBalance,
                    onCoinClick = onCoinClick
                ) {
                    tasksContent(
                        activeTimerBanner,
                        { taskId ->
                            navController.navigate(PurrmodoroRoute.FocusSession.createRoute(taskId)) {
                                launchSingleTop = true
                            }
                        },
                        {
                            navController.navigate(PurrmodoroRoute.FocusSession.createRoute()) {
                                launchSingleTop = true
                            }
                        }
                    )
                }
            }

            composable(PurrmodoroRoute.Cafe.route) {
                cafeContent(
                    {
                        navController.navigate(PurrmodoroRoute.FocusSession.createRoute()) {
                            launchSingleTop = true
                        }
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
                PurrmodoroTopBarScreen(
                    title = "Stats",
                    coinBalance = coinBalance,
                    onCoinClick = onCoinClick
                ) {
                    statsContent()
                }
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
                PurrmodoroTopBarScreen(
                    title = "Focus Session",
                    coinBalance = coinBalance,
                    onCoinClick = onCoinClick,
                    onBackClick = { navController.popBackStack() }
                ) {
                    focusSessionContent(taskId) {
                        val popped = navController.popBackStack(PurrmodoroRoute.Cafe.route, inclusive = false)
                        if (!popped) {
                            navController.navigate(PurrmodoroRoute.Cafe.route) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PurrmodoroTopBarScreen(
    title: String,
    coinBalance: Int,
    onCoinClick: (() -> Unit)?,
    onBackClick: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val colors = PurrmodoroTheme.colors
    val typography = PurrmodoroTheme.typography

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        TopAppBar(
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = colors.surface,
                titleContentColor = colors.textPrimary,
                navigationIconContentColor = colors.textPrimary
            ),
            title = {
                Text(
                    text = title,
                    style = typography.headlineScreen,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            navigationIcon = {
                if (onBackClick != null) {
                    RetroBackChip(
                        label = "CAFE",
                        onClick = onBackClick,
                        modifier = Modifier.padding(start = 10.dp, end = 6.dp)
                    )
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
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            content()
        }
    }
}

@Composable
private fun RetroBackChip(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = PurrmodoroTheme.colors
    val shape = PurrmodoroTheme.shapes.small

    Box(
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Box(modifier = Modifier.height(IntrinsicSize.Min)) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .padding(top = 2.dp)
                    .clip(shape)
                    .background(colors.surfaceLedge)
            )
            Row(
                modifier = Modifier
                    .padding(bottom = 2.dp)
                    .clip(shape)
                    .background(colors.surfaceSubtle)
                    .border(1.5.dp, colors.inkBorder, shape)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                BackArrowIcon(size = 13.dp, tint = colors.textPrimary)
                Text(
                    text = label,
                    style = PurrmodoroTheme.typography.labelBadge,
                    color = colors.textPrimary,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
internal fun MiniTimerBar(
    banner: ActiveTimerBannerState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = PurrmodoroTheme.colors
    val typography = PurrmodoroTheme.typography
    val shape = PurrmodoroTheme.shapes.medium
    val ledgeHeight = 2.dp

    val accentColor = when {
        banner.isExpiredPendingClaim -> colors.accentCoin
        banner.status == ActiveTimerStatus.PAUSED -> colors.textSecondary
        banner.sessionMode == SessionMode.BREAK -> colors.secondary
        else -> colors.primary
    }

    val clampedProgress = banner.progressFraction.coerceIn(0f, 1f)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 52.dp)
            .height(IntrinsicSize.Min)
            .clickable(role = Role.Button, onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .padding(top = ledgeHeight)
                .clip(shape)
                .background(colors.surfaceLedge)
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = ledgeHeight)
                .clip(shape)
                .background(colors.surface)
                .border(2.dp, colors.inkBorder, shape)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(accentColor)
                        .border(1.dp, colors.inkBorder, CircleShape)
                )

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = banner.pillLabel(),
                        style = typography.labelBadge,
                        color = colors.textPrimary,
                        maxLines = 1
                    )
                    if (!banner.linkedTaskTitle.isNullOrBlank()) {
                        Text(
                            text = banner.linkedTaskTitle,
                            style = typography.bodyRegular,
                            color = colors.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Text(
                    text = if (banner.isExpiredPendingClaim) "CLAIM" else "RETURN",
                    style = typography.labelBadge,
                    color = colors.primary,
                    maxLines = 1
                )
            }

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
            ) {
                drawRect(
                    color = colors.surfaceSubtle,
                    topLeft = Offset.Zero,
                    size = size
                )
                val fillWidth = (size.width * clampedProgress).coerceAtLeast(0f)
                if (fillWidth > 0f) {
                    drawRoundRect(
                        color = accentColor,
                        topLeft = Offset.Zero,
                        size = Size(fillWidth, size.height),
                        cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                    )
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
    val activeKeyShape = RoundedCornerShape(12.dp)
    val ledgeHeight = 3.dp

    val dockTabs = listOf(
        Triple(PurrmodoroRoute.Tasks, "TASKS", "tasks"),
        Triple(PurrmodoroRoute.Cafe, "CAFE", "cafe"),
        Triple(PurrmodoroRoute.Stats, "STATS", "stats")
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.background)
            .navigationBarsPadding()
            .padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 10.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        // Outer dock rail with continuous rounded border and 2D bottom ledge
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(62.dp)
        ) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .padding(top = ledgeHeight)
                    .clip(dockShape)
                    .background(colors.surfaceLedge)
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .padding(bottom = ledgeHeight)
                    .clip(dockShape)
                    .background(colors.surfaceSubtle)
                    .border(2.dp, colors.inkBorder, dockShape)
            )
        }

        // 3 equal tab slots; whichever tab is active rises above the dock rail
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            dockTabs.forEach { (route, label, iconKey) ->
                val isSelected = selectedTab == route
                val liftOffset by animateDpAsState(
                    targetValue = if (isSelected) (-6).dp else 0.dp,
                    animationSpec = tween(durationMillis = 120),
                    label = "DockTabLift_$iconKey"
                )
                val contentTint = if (isSelected) colors.onPrimary else colors.textPrimary

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .offset(y = liftOffset)
                        .padding(horizontal = 2.dp)
                        .defaultMinSize(minHeight = 58.dp)
                        .height(IntrinsicSize.Min)
                        .semantics { selected = isSelected }
                        .clickable(role = Role.Tab) { onSelectTab(route) },
                    contentAlignment = Alignment.Center
                ) {
                    if (isSelected) {
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .padding(top = ledgeHeight)
                                .clip(activeKeyShape)
                                .background(colors.surfaceLedge)
                        )
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = if (isSelected) ledgeHeight else 5.dp)
                            .then(
                                if (isSelected) {
                                    Modifier
                                        .clip(activeKeyShape)
                                        .background(colors.primary)
                                        .border(2.dp, colors.inkBorder, activeKeyShape)
                                        .padding(vertical = 8.dp)
                                } else {
                                    Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .padding(vertical = 7.dp)
                                }
                            ),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        when (iconKey) {
                            "tasks" -> TasksIcon(size = 20.dp, tint = contentTint)
                            "cafe" -> CafeCupIcon(size = 22.dp, tint = contentTint)
                            else -> StatsChartIcon(size = 20.dp, tint = contentTint)
                        }
                        Text(
                            text = label,
                            style = typography.labelBadge,
                            color = contentTint,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TasksPlaceholderScreen(
    activeTimer: ActiveTimerBannerState?,
    onFocusTask: (Long) -> Unit,
    onReturnToTimer: () -> Unit
) {
    val colors = PurrmodoroTheme.colors
    val typography = PurrmodoroTheme.typography
    val sampleTasks = listOf(
        1L to "Sample Task A",
        2L to "Sample Task B"
    )
    val orderedTasks = if (activeTimer?.linkedTaskId != null) {
        sampleTasks.sortedByDescending { (id, _) -> activeTimer.isLinkedToTask(id) }
    } else {
        sampleTasks
    }
    val showTopFreeFocusBanner = activeTimer != null &&
        (activeTimer.linkedTaskId == null || sampleTasks.none { (id, _) -> activeTimer.isLinkedToTask(id) })

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Task & Tag management preview (merge feature/tasks to replace)",
                style = typography.bodyRegular,
                color = colors.textSecondary
            )

            if (showTopFreeFocusBanner) {
                FreeFocusTimerBanner(
                    label = activeTimer.bannerTitle(),
                    formattedRemaining = activeTimer.formattedRemaining,
                    isExpiredPendingClaim = activeTimer.isExpiredPendingClaim,
                    onClick = onReturnToTimer
                )
            }

            orderedTasks.forEach { (taskId, title) ->
                val isLinked = activeTimer?.isLinkedToTask(taskId) == true
                PurrCard(
                    active = isLinked,
                    emphasized = isLinked,
                    containerColor = colors.surface,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = title,
                                style = typography.titleCard,
                                color = colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Task #$taskId",
                                style = typography.bodyRegular,
                                color = colors.textSecondary
                            )
                        }

                        if (isLinked) {
                            InlineTaskTimerPill(
                                formattedRemaining = activeTimer.formattedRemaining,
                                isPaused = activeTimer.status == ActiveTimerStatus.PAUSED,
                                isExpiredPendingClaim = activeTimer.isExpiredPendingClaim,
                                onClick = onReturnToTimer
                            )
                        } else {
                            PurrButton(
                                onClick = { onFocusTask(taskId) },
                                variant = PurrButtonVariant.Primary,
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                ledgeHeight = 3.dp
                            ) {
                                Text(text = "FOCUS", style = typography.labelBadge)
                            }
                        }
                    }
                }
            }
        }

        PurrButton(
            onClick = {},
            variant = PurrButtonVariant.Primary,
            enabled = false,
            contentPadding = PaddingValues(horizontal = 0.dp, vertical = 0.dp),
            ledgeHeight = 3.dp,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .size(52.dp)
        ) {
            Text(text = "+", style = typography.headlineScreen)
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

@Preview(showBackground = true)
@Composable
private fun MiniTimerBarLightPreview() {
    PurrmodoroTheme(darkTheme = false) {
        MiniTimerBar(
            banner = ActiveTimerBannerState(
                status = ActiveTimerStatus.RUNNING,
                sessionMode = SessionMode.FOCUS,
                formattedRemaining = "18:42",
                progressFraction = 0.72f,
                linkedTaskTitle = "Read Chapter 5"
            ),
            onClick = {},
            modifier = Modifier.padding(12.dp)
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun MiniTimerBarDarkExpiredPreview() {
    PurrmodoroTheme(darkTheme = true) {
        MiniTimerBar(
            banner = ActiveTimerBannerState(
                status = ActiveTimerStatus.RUNNING,
                sessionMode = SessionMode.FOCUS,
                formattedRemaining = "00:00",
                isExpiredPendingClaim = true,
                progressFraction = 0f,
                linkedTaskTitle = "Write Unit Tests"
            ),
            onClick = {},
            modifier = Modifier.padding(12.dp)
        )
    }
}
