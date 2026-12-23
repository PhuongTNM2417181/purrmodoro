package com.purrmodoro.app.core.di

import android.content.Context
import com.purrmodoro.app.core.platform.BackgroundTimerDriver
import com.purrmodoro.app.core.platform.ClockProvider
import com.purrmodoro.app.core.platform.android.AndroidBackgroundTimerDriver
import com.purrmodoro.app.core.platform.android.SystemClockProvider
import com.purrmodoro.app.data.local.PurrmodoroDatabase
import com.purrmodoro.app.data.local.datastore.UserPrefsDataStore
import com.purrmodoro.app.data.repository.RoomCafeRepository
import com.purrmodoro.app.data.repository.RoomDebugDemoSeeder
import com.purrmodoro.app.data.repository.RoomEconomyRepository
import com.purrmodoro.app.data.repository.RoomStatsRepository
import com.purrmodoro.app.data.repository.RoomTaskRepository
import com.purrmodoro.app.domain.economy.CoinRewardCalculator
import com.purrmodoro.app.domain.economy.CompanionEligibilityPolicy
import com.purrmodoro.app.domain.economy.DebugDemoSeeder
import com.purrmodoro.app.domain.economy.DebugGachaOverrideHolder
import com.purrmodoro.app.domain.economy.GachaEngine
import com.purrmodoro.app.domain.repository.CafeRepository
import com.purrmodoro.app.domain.repository.EconomyRepository
import com.purrmodoro.app.domain.repository.StatsRepository
import com.purrmodoro.app.domain.repository.TaskRepository
import com.purrmodoro.app.domain.tasks.KotlinxLocalDateResolver
import com.purrmodoro.app.domain.tasks.LocalDateResolver
import com.purrmodoro.app.domain.tasks.TaskRewardPolicy
import com.purrmodoro.app.domain.tasks.TaskSorter
import com.purrmodoro.app.domain.tasks.TaskValidator
import com.purrmodoro.app.feature.pomodoro.data.RoomPomodoroRepository
import com.purrmodoro.app.feature.pomodoro.data.UserPrefsTimerStateStore
import com.purrmodoro.app.feature.pomodoro.domain.PomodoroRepository
import com.purrmodoro.app.feature.pomodoro.domain.TimerSessionManager
import com.purrmodoro.app.feature.pomodoro.domain.TimerStateMachine
import com.purrmodoro.app.feature.pomodoro.domain.TimerStateStore
import com.purrmodoro.app.feature.stats.domain.StatsCalculator

/**
 * Manual dependency injection container for Purrmodoro.
 */
class AppContainer(context: Context) {

    private val appContext = context.applicationContext

    val clockProvider: ClockProvider by lazy {
        SystemClockProvider()
    }

    val backgroundTimerDriver: BackgroundTimerDriver by lazy {
        AndroidBackgroundTimerDriver(appContext)
    }

    val database: PurrmodoroDatabase by lazy {
        PurrmodoroDatabase.build(appContext)
    }

    val userPrefsDataStore: UserPrefsDataStore by lazy {
        UserPrefsDataStore(appContext)
    }

    private val tagDao by lazy { database.tagDao() }
    private val taskDao by lazy { database.taskDao() }
    private val catCatalogDao by lazy { database.catCatalogDao() }
    private val ownedCatDao by lazy { database.ownedCatDao() }
    private val cafeSlotDao by lazy { database.cafeSlotDao() }
    private val walletDao by lazy { database.walletDao() }
    private val storeItemDao by lazy { database.storeItemDao() }
    private val inventoryItemDao by lazy { database.inventoryItemDao() }
    private val focusSessionDao by lazy { database.focusSessionDao() }

    // Domain Economy & Gacha Engines
    val coinRewardCalculator: CoinRewardCalculator by lazy {
        CoinRewardCalculator()
    }

    val gachaEngine: GachaEngine by lazy {
        GachaEngine()
    }

    val companionEligibilityPolicy: CompanionEligibilityPolicy by lazy {
        CompanionEligibilityPolicy()
    }

    val debugGachaOverrideHolder: DebugGachaOverrideHolder by lazy {
        DebugGachaOverrideHolder()
    }

    val debugDemoSeeder: DebugDemoSeeder by lazy {
        RoomDebugDemoSeeder(
            database = database,
            clockProvider = clockProvider,
            localDateResolver = localDateResolver
        )
    }

    // Domain Task Management Engines
    val localDateResolver: LocalDateResolver by lazy {
        KotlinxLocalDateResolver()
    }

    val taskValidator: TaskValidator by lazy {
        TaskValidator()
    }

    val taskSorter: TaskSorter by lazy {
        TaskSorter()
    }

    val taskRewardPolicy: TaskRewardPolicy by lazy {
        TaskRewardPolicy()
    }

    // Repositories
    val economyRepository: EconomyRepository by lazy {
        RoomEconomyRepository(database)
    }

    val cafeRepository: CafeRepository by lazy {
        RoomCafeRepository(database)
    }

    val taskRepository: TaskRepository by lazy {
        RoomTaskRepository(
            database = database,
            userPrefsDataStore = userPrefsDataStore,
            clockProvider = clockProvider,
            localDateResolver = localDateResolver,
            taskValidator = taskValidator,
            taskRewardPolicy = taskRewardPolicy
        )
    }

    // Pomodoro Timer Platform & State Machine
    val timerStateStore: TimerStateStore by lazy {
        UserPrefsTimerStateStore(userPrefsDataStore)
    }

    val timerStateMachine: TimerStateMachine by lazy {
        TimerStateMachine(clockProvider)
    }

    val timerSessionManager: TimerSessionManager by lazy {
        TimerSessionManager(
            stateMachine = timerStateMachine,
            stateStore = timerStateStore,
            backgroundTimerDriver = backgroundTimerDriver
        )
    }

    val pomodoroRepository: PomodoroRepository by lazy {
        RoomPomodoroRepository(database = database)
    }

    // Statistics & Streak
    val statsRepository: StatsRepository by lazy {
        RoomStatsRepository(
            focusSessionDao = focusSessionDao,
            taskDao = taskDao
        )
    }

    val statsCalculator: StatsCalculator by lazy {
        StatsCalculator(clockProvider = clockProvider)
    }
}
