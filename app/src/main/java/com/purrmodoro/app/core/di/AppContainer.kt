package com.purrmodoro.app.core.di

import android.content.Context
import com.purrmodoro.app.core.platform.ClockProvider
import com.purrmodoro.app.core.platform.android.SystemClockProvider
import com.purrmodoro.app.data.local.PurrmodoroDatabase
import com.purrmodoro.app.data.local.datastore.UserPrefsDataStore
import com.purrmodoro.app.data.repository.RoomCafeRepository
import com.purrmodoro.app.data.repository.RoomEconomyRepository
import com.purrmodoro.app.data.repository.RoomTaskRepository
import com.purrmodoro.app.domain.economy.CoinRewardCalculator
import com.purrmodoro.app.domain.economy.CompanionEligibilityPolicy
import com.purrmodoro.app.domain.economy.DebugGachaOverrideHolder
import com.purrmodoro.app.domain.economy.GachaEngine
import com.purrmodoro.app.domain.repository.CafeRepository
import com.purrmodoro.app.domain.repository.EconomyRepository
import com.purrmodoro.app.domain.repository.TaskRepository
import com.purrmodoro.app.domain.tasks.KotlinxLocalDateResolver
import com.purrmodoro.app.domain.tasks.LocalDateResolver
import com.purrmodoro.app.domain.tasks.TaskRewardPolicy
import com.purrmodoro.app.domain.tasks.TaskSorter
import com.purrmodoro.app.domain.tasks.TaskValidator

/**
 * Manual dependency injection container for Purrmodoro.
 */
class AppContainer(context: Context) {

    private val appContext = context.applicationContext

    val clockProvider: ClockProvider by lazy {
        SystemClockProvider()
    }

    val database: PurrmodoroDatabase by lazy {
        PurrmodoroDatabase.build(appContext)
    }

    val userPrefsDataStore: UserPrefsDataStore by lazy {
        UserPrefsDataStore(appContext)
    }

    val tagDao by lazy { database.tagDao() }
    val taskDao by lazy { database.taskDao() }
    val catCatalogDao by lazy { database.catCatalogDao() }
    val ownedCatDao by lazy { database.ownedCatDao() }
    val cafeSlotDao by lazy { database.cafeSlotDao() }
    val walletDao by lazy { database.walletDao() }
    val storeItemDao by lazy { database.storeItemDao() }
    val inventoryItemDao by lazy { database.inventoryItemDao() }
    val focusSessionDao by lazy { database.focusSessionDao() }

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
}
