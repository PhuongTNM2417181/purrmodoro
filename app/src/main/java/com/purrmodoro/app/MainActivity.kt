package com.purrmodoro.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.rememberNavController
import com.purrmodoro.app.core.navigation.PurrmodoroNavShell
import com.purrmodoro.app.core.navigation.PurrmodoroRoute
import com.purrmodoro.app.core.theme.PurrmodoroTheme
import com.purrmodoro.app.feature.cafe.ui.CafeScreen
import com.purrmodoro.app.feature.cafe.viewmodel.CafeDrawerTab
import com.purrmodoro.app.feature.cafe.viewmodel.CafeTimerSnapshot
import com.purrmodoro.app.feature.cafe.viewmodel.CafeUiEvent
import com.purrmodoro.app.feature.cafe.viewmodel.CafeViewModel
import com.purrmodoro.app.feature.pomodoro.ui.FocusSessionScreen
import com.purrmodoro.app.feature.pomodoro.viewmodel.FocusSessionEvent
import com.purrmodoro.app.feature.pomodoro.viewmodel.FocusSessionViewModel
import kotlinx.coroutines.flow.map
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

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
                val cafeUiState by cafeViewModel.uiState.collectAsStateWithLifecycle()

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
                                    clockProvider = appContainer.clockProvider,
                                    localDateProvider = { epochMs ->
                                        Instant.ofEpochMilli(epochMs)
                                            .atZone(ZoneId.systemDefault())
                                            .toLocalDate()
                                            .toString()
                                    }
                                ) as T
                            }
                            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
                        }
                    }
                }
                val focusSessionViewModel: FocusSessionViewModel = viewModel(factory = focusViewModelFactory)
                val focusUiState by focusSessionViewModel.uiState.collectAsStateWithLifecycle()

                PurrmodoroNavShell(
                    navController = navController,
                    coinBalance = cafeUiState.walletBalance,
                    onCoinClick = {
                        navController.navigate(PurrmodoroRoute.Cafe.route) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                        cafeViewModel.onEvent(CafeUiEvent.OnOpenShopDrawer)
                    },
                    cafeContent = { onStartFocus, onNavigateToStats ->
                        CafeScreen(
                            uiState = cafeUiState,
                            onEvent = cafeViewModel::onEvent,
                            onNavigateToStats = onNavigateToStats,
                            onStartFocus = onStartFocus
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
                            }
                        )
                    }
                )
            }
        }
    }
}
