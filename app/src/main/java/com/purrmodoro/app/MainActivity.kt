package com.purrmodoro.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.rememberNavController
import com.purrmodoro.app.core.navigation.PurrmodoroNavShell
import com.purrmodoro.app.core.navigation.PurrmodoroRoute
import com.purrmodoro.app.core.theme.PurrmodoroTheme
import com.purrmodoro.app.domain.model.EconomyConfig
import com.purrmodoro.app.feature.cafe.ui.CafeScreen
import com.purrmodoro.app.feature.cafe.ui.CatHealthModal
import com.purrmodoro.app.feature.cafe.ui.UnifiedCafeDrawer
import com.purrmodoro.app.feature.cafe.viewmodel.CafeTimerSnapshot
import com.purrmodoro.app.feature.cafe.viewmodel.CafeUiEvent
import com.purrmodoro.app.feature.cafe.viewmodel.CafeViewModel
import com.purrmodoro.app.feature.tasks.ui.TasksScreen
import com.purrmodoro.app.feature.tasks.viewmodel.TasksUiEffect
import com.purrmodoro.app.feature.tasks.viewmodel.TasksViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.map
import java.time.LocalDate

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val appContainer = (application as PurrmodoroApp).container

        setContent {
            PurrmodoroTheme {
                val navController = rememberNavController()
                val cafeViewModelFactory = remember(appContainer) {
                    object : ViewModelProvider.Factory {
                        @Suppress("UNCHECKED_CAST")
                        override fun <T : ViewModel> create(modelClass: Class<T>): T {
                            if (modelClass.isAssignableFrom(CafeViewModel::class.java)) {
                                return CafeViewModel(
                                    cafeRepository = appContainer.cafeRepository,
                                    economyRepository = appContainer.economyRepository,
                                    debugGachaOverrideHolder = appContainer.debugGachaOverrideHolder,
                                    completedFocusDatesFlow = appContainer.focusSessionDao
                                        .observeCompletedFocusSessions()
                                        .map { sessions -> sessions.map { it.localDate } },
                                    clockProvider = appContainer.clockProvider,
                                    todayLocalDateProvider = { LocalDate.now().toString() },
                                    timerSnapshotFlow = appContainer.userPrefsDataStore
                                        .timerState
                                        .map { state ->
                                            CafeTimerSnapshot(
                                                timerStatus = state.timerStatus,
                                                sessionMode = state.sessionMode,
                                                endEpochMs = state.endEpochMs,
                                                pausedRemainingMs = state.pausedRemainingMs
                                            )
                                        }
                                ) as T
                            }
                            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
                        }
                    }
                }
                val cafeViewModel: CafeViewModel = viewModel(factory = cafeViewModelFactory)
                val walletBalance by appContainer.economyRepository
                    .observeWalletBalance()
                    .collectAsStateWithLifecycle(initialValue = EconomyConfig.STARTER_FISH_COINS)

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

                LaunchedEffect(tasksViewModel, navController) {
                    tasksViewModel.effects.collect { effect ->
                        when (effect) {
                            is TasksUiEffect.NavigateToFocusTask -> {
                                navController.navigate(
                                    PurrmodoroRoute.FocusSession.createRoute(effect.taskId)
                                )
                            }
                            TasksUiEffect.NavigateToActiveFocus -> {
                                navController.navigate(PurrmodoroRoute.FocusSession.createRoute())
                            }
                        }
                    }
                }

                val onOpenCafeShop: () -> Unit = {
                    cafeViewModel.onEvent(CafeUiEvent.OnOpenShopDrawer)
                }

                PurrmodoroNavShell(
                    navController = navController,
                    coinBalance = walletBalance,
                    onCoinClick = onOpenCafeShop,
                    tasksContent = { _, onOpenActiveFocus ->
                        val tasksUiState by tasksViewModel.uiState.collectAsStateWithLifecycle()
                        TasksScreen(
                            uiState = tasksUiState,
                            coinBalance = walletBalance,
                            onCoinClick = onOpenCafeShop,
                            taskEditorState = tasksViewModel.taskEditorState,
                            tagEditorState = tasksViewModel.tagEditorState,
                            localDateResolver = appContainer.localDateResolver,
                            onEvent = tasksViewModel::onEvent,
                            onOpenActiveFocus = onOpenActiveFocus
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
                    }
                )

                // Hoisted Cafe Drawer & Health Modal so CoinBadge opens Shop over ANY active tab
                CafeGlobalModalsHost(cafeViewModel = cafeViewModel)
            }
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
