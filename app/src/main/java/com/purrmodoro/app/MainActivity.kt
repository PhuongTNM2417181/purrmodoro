package com.purrmodoro.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.rememberNavController
import com.purrmodoro.app.core.navigation.ActiveTimerBannerState
import com.purrmodoro.app.core.navigation.ActiveTimerStatus
import com.purrmodoro.app.core.navigation.PurrmodoroNavShell
import com.purrmodoro.app.core.navigation.PurrmodoroRoute
import com.purrmodoro.app.core.platform.android.TimerForegroundService
import com.purrmodoro.app.core.theme.PurrmodoroTheme
import com.purrmodoro.app.domain.model.EconomyConfig
import com.purrmodoro.app.feature.cafe.ui.CafeScreen
import com.purrmodoro.app.feature.cafe.ui.CatHealthModal
import com.purrmodoro.app.feature.cafe.ui.UnifiedCafeDrawer
import com.purrmodoro.app.feature.cafe.viewmodel.CafeDrawerTab
import com.purrmodoro.app.feature.cafe.viewmodel.CafeTimerSnapshot
import com.purrmodoro.app.feature.cafe.viewmodel.CafeUiEvent
import com.purrmodoro.app.feature.cafe.viewmodel.CafeViewModel
import com.purrmodoro.app.feature.pomodoro.domain.TimerStatus
import com.purrmodoro.app.feature.pomodoro.ui.FocusSessionScreen
import com.purrmodoro.app.feature.pomodoro.viewmodel.FocusSessionEvent
import com.purrmodoro.app.feature.pomodoro.viewmodel.FocusSessionViewModel
import com.purrmodoro.app.feature.stats.ui.StatsScreen
import com.purrmodoro.app.feature.stats.viewmodel.StatsViewModel
import com.purrmodoro.app.feature.tasks.ui.TasksScreen
import com.purrmodoro.app.feature.tasks.viewmodel.TasksUiEffect
import com.purrmodoro.app.feature.tasks.viewmodel.TasksViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.map

class MainActivity : ComponentActivity() {

    private val pendingOpenFocusCounter = mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        consumeOpenFocusExtra(intent)

        val appContainer = (application as PurrmodoroApp).container

        setContent {
            PurrmodoroTheme {
                val navController = rememberNavController()
                var hasRequestedNotificationPermission by remember { mutableStateOf(false) }
                val notificationPermissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestPermission()
                ) {}
                val requestNotificationPermissionIfNeeded: () -> Unit = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        !hasRequestedNotificationPermission &&
                        ContextCompat.checkSelfPermission(
                            this@MainActivity,
                            Manifest.permission.POST_NOTIFICATIONS
                        ) != PackageManager.PERMISSION_GRANTED
                    ) {
                        hasRequestedNotificationPermission = true
                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
                val walletBalance by appContainer.economyRepository
                    .observeWalletBalance()
                    .collectAsStateWithLifecycle(initialValue = EconomyConfig.STARTER_FISH_COINS)
                val cafeViewModelFactory = remember(appContainer) {
                    object : ViewModelProvider.Factory {
                        @Suppress("UNCHECKED_CAST")
                        override fun <T : ViewModel> create(modelClass: Class<T>): T {
                            if (modelClass.isAssignableFrom(CafeViewModel::class.java)) {
                                return CafeViewModel(
                                    cafeRepository = appContainer.cafeRepository,
                                    economyRepository = appContainer.economyRepository,
                                    debugGachaOverrideHolder = appContainer.debugGachaOverrideHolder,
                                    debugDemoSeeder = appContainer.debugDemoSeeder,
                                    completedFocusDatesFlow = appContainer.statsRepository
                                        .observeCompletedFocusSessions()
                                        .map { sessions -> sessions.map { it.localDate } },
                                    clockProvider = appContainer.clockProvider,
                                    todayLocalDateProvider = {
                                        appContainer.localDateResolver.toLocalDateString(
                                            appContainer.clockProvider.nowEpochMs()
                                        )
                                    },
                                    timerSnapshotFlow = appContainer.timerSessionManager
                                        .snapshotFlow
                                        .map { snapshot ->
                                            CafeTimerSnapshot(
                                                timerStatus = snapshot.status.name,
                                                sessionMode = snapshot.mode.name,
                                                endEpochMs = snapshot.endEpochMs,
                                                pausedRemainingMs = snapshot.pausedRemainingMs
                                            )
                                        },
                                    isDebugMode = BuildConfig.DEBUG
                                ) as T
                            }
                            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
                        }
                    }
                }
                val cafeViewModel: CafeViewModel = viewModel(factory = cafeViewModelFactory)

                val tasksViewModelFactory = remember(appContainer) {
                    object : ViewModelProvider.Factory {
                        @Suppress("UNCHECKED_CAST")
                        override fun <T : ViewModel> create(modelClass: Class<T>): T {
                            if (modelClass.isAssignableFrom(TasksViewModel::class.java)) {
                                return TasksViewModel(
                                    taskRepository = appContainer.taskRepository,
                                    taskSorter = appContainer.taskSorter,
                                    localDateResolver = appContainer.localDateResolver,
                                    clockProvider = appContainer.clockProvider
                                ) as T
                            }
                            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
                        }
                    }
                }
                val tasksViewModel: TasksViewModel = viewModel(factory = tasksViewModelFactory)

                val statsViewModelFactory = remember(appContainer) {
                    StatsViewModel.factory(
                        statsRepository = appContainer.statsRepository,
                        statsCalculator = appContainer.statsCalculator
                    )
                }
                val statsViewModel: StatsViewModel = viewModel(factory = statsViewModelFactory)

                LaunchedEffect(tasksViewModel, navController) {
                    tasksViewModel.effects.collect { effect ->
                        val isAlreadyOnFocus = navController.currentDestination?.route == PurrmodoroRoute.FocusSession.route
                        val targetRoute = when (effect) {
                            is TasksUiEffect.NavigateToFocusTask ->
                                PurrmodoroRoute.FocusSession.createRoute(effect.taskId)
                            TasksUiEffect.NavigateToActiveFocus ->
                                PurrmodoroRoute.FocusSession.createRoute()
                        }
                        navController.navigate(targetRoute) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = !isAlreadyOnFocus
                            }
                            launchSingleTop = true
                        }
                    }
                }

                val onOpenCafeShop: () -> Unit = {
                    cafeViewModel.onEvent(CafeUiEvent.OnOpenShopDrawer)
                }

                val focusViewModelFactory = remember(appContainer) {
                    object : ViewModelProvider.Factory {
                        @Suppress("UNCHECKED_CAST")
                        override fun <T : ViewModel> create(modelClass: Class<T>): T {
                            if (modelClass.isAssignableFrom(FocusSessionViewModel::class.java)) {
                                return FocusSessionViewModel(
                                    timerSessionManager = appContainer.timerSessionManager,
                                    timerStateMachine = appContainer.timerStateMachine,
                                    cafeRepository = appContainer.cafeRepository,
                                    economyRepository = appContainer.economyRepository,
                                    pomodoroRepository = appContainer.pomodoroRepository,
                                    companionEligibilityPolicy = appContainer.companionEligibilityPolicy,
                                    coinRewardCalculator = appContainer.coinRewardCalculator,
                                    gachaEngine = appContainer.gachaEngine,
                                    debugGachaOverrideHolder = appContainer.debugGachaOverrideHolder,
                                    clockProvider = appContainer.clockProvider,
                                    localDateProvider = appContainer.localDateResolver::toLocalDateString,
                                    isDebugMode = BuildConfig.DEBUG
                                ) as T
                            }
                            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
                        }
                    }
                }
                val focusSessionViewModel: FocusSessionViewModel = viewModel(factory = focusViewModelFactory)
                val focusUiState by focusSessionViewModel.uiState.collectAsStateWithLifecycle()

                LaunchedEffect(pendingOpenFocusCounter.intValue) {
                    if (pendingOpenFocusCounter.intValue > 0) {
                        val isAlreadyOnFocus = navController.currentDestination?.route == PurrmodoroRoute.FocusSession.route
                        navController.navigate(PurrmodoroRoute.FocusSession.createRoute()) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = !isAlreadyOnFocus
                            }
                            launchSingleTop = true
                        }
                    }
                }

                val activeTimerBanner = when (focusUiState.timerStatus) {
                    TimerStatus.RUNNING -> ActiveTimerBannerState(
                        status = ActiveTimerStatus.RUNNING,
                        sessionMode = focusUiState.sessionMode,
                        formattedRemaining = focusUiState.formattedRemaining,
                        isExpiredPendingClaim = focusUiState.isExpiredPendingClaim,
                        progressFraction = focusUiState.progressFraction,
                        linkedTaskId = focusUiState.linkedTaskId,
                        linkedTaskTitle = focusUiState.linkedTask?.title
                    )

                    TimerStatus.PAUSED -> ActiveTimerBannerState(
                        status = ActiveTimerStatus.PAUSED,
                        sessionMode = focusUiState.sessionMode,
                        formattedRemaining = focusUiState.formattedRemaining,
                        isExpiredPendingClaim = false,
                        progressFraction = focusUiState.progressFraction,
                        linkedTaskId = focusUiState.linkedTaskId,
                        linkedTaskTitle = focusUiState.linkedTask?.title
                    )

                    TimerStatus.IDLE -> null
                }

                PurrmodoroNavShell(
                    navController = navController,
                    coinBalance = walletBalance,
                    activeTimerBanner = activeTimerBanner,
                    onCoinClick = onOpenCafeShop,
                    tasksContent = { activeTimer, _, onReturnToTimer ->
                        val tasksUiState by tasksViewModel.uiState.collectAsStateWithLifecycle()
                        TasksScreen(
                            uiState = tasksUiState,
                            coinBalance = walletBalance,
                            onCoinClick = onOpenCafeShop,
                            activeTimer = activeTimer,
                            taskEditorState = tasksViewModel.taskEditorState,
                            tagEditorState = tasksViewModel.tagEditorState,
                            localDateResolver = appContainer.localDateResolver,
                            onEvent = tasksViewModel::onEvent,
                            onOpenActiveFocus = onReturnToTimer
                        )
                    },
                    cafeContent = { onStartFocus, onNavigateToStats ->
                        val cafeUiState by cafeViewModel.uiState.collectAsStateWithLifecycle()
                        CafeScreen(
                            uiState = cafeUiState,
                            onEvent = cafeViewModel::onEvent,
                            onNavigateToStats = onNavigateToStats,
                            onStartFocus = onStartFocus,
                            renderSharedModals = false
                        )
                    },
                    statsContent = { onStartFocus ->
                        StatsScreen(
                            viewModel = statsViewModel,
                            onStartFocus = onStartFocus,
                            hasActiveMiniTimer = activeTimerBanner != null
                        )
                    },
                    focusSessionContent = { taskId, onBackToCafe ->
                        LaunchedEffect(taskId) {
                            focusSessionViewModel.onEvent(FocusSessionEvent.OnEnterScreen(taskId))
                        }
                        FocusSessionScreen(
                            uiState = focusUiState,
                            onEvent = focusSessionViewModel::onEvent,
                            onOpenCafeForCure = { openBag ->
                                onBackToCafe()
                                if (openBag) {
                                    cafeViewModel.onEvent(CafeUiEvent.OnOpenMenuDrawer)
                                    cafeViewModel.onEvent(CafeUiEvent.OnSelectDrawerTab(CafeDrawerTab.BAG))
                                } else {
                                    cafeViewModel.onEvent(CafeUiEvent.OnOpenShopDrawer)
                                }
                            },
                            onBackToCafe = onBackToCafe,
                            onBeforeStartTimer = requestNotificationPermissionIfNeeded
                        )
                    }
                )

                // Hoisted Cafe Drawer & Health Modal so CoinBadge opens Shop over ANY active tab
                CafeGlobalModalsHost(cafeViewModel = cafeViewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        consumeOpenFocusExtra(intent)
    }

    private fun consumeOpenFocusExtra(intent: Intent?) {
        if (intent?.getBooleanExtra(TimerForegroundService.EXTRA_OPEN_FOCUS_SESSION, false) == true) {
            pendingOpenFocusCounter.intValue += 1
            intent.removeExtra(TimerForegroundService.EXTRA_OPEN_FOCUS_SESSION)
        }
    }
}

private const val GLOBAL_CAFE_FEEDBACK_DISMISS_MS = 2_500L

@Composable
private fun CafeGlobalModalsHost(cafeViewModel: CafeViewModel) {
    val cafeUiState by cafeViewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(cafeUiState.feedbackMessage, cafeUiState.isDrawerOpen, cafeUiState.isHealthModalOpen) {
        if (cafeUiState.feedbackMessage != null && (cafeUiState.isDrawerOpen || cafeUiState.isHealthModalOpen)) {
            delay(GLOBAL_CAFE_FEEDBACK_DISMISS_MS)
            cafeViewModel.onEvent(CafeUiEvent.OnConsumeFeedbackMessage)
        }
    }

    if (cafeUiState.isDrawerOpen) {
        UnifiedCafeDrawer(
            uiState = cafeUiState,
            onEvent = cafeViewModel::onEvent,
            onDismiss = { cafeViewModel.onEvent(CafeUiEvent.OnDismissDrawer) }
        )
    }

    if (cafeUiState.isHealthModalOpen) {
        CatHealthModal(
            uiState = cafeUiState,
            onEvent = cafeViewModel::onEvent,
            onDismiss = { cafeViewModel.onEvent(CafeUiEvent.OnDismissHealthModal) }
        )
    }
}
