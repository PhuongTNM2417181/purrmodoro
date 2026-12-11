package com.purrmodoro.app.core.di

import android.content.Context
import com.purrmodoro.app.core.platform.ClockProvider
import com.purrmodoro.app.core.platform.android.SystemClockProvider
import com.purrmodoro.app.data.local.PurrmodoroDatabase
import com.purrmodoro.app.data.local.datastore.UserPrefsDataStore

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
}
