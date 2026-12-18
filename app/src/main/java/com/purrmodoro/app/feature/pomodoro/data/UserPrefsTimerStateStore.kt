package com.purrmodoro.app.feature.pomodoro.data

import com.purrmodoro.app.data.local.datastore.TimerPersistedState
import com.purrmodoro.app.data.local.datastore.TimerPreferences
import com.purrmodoro.app.data.local.datastore.UserPrefsDataStore
import com.purrmodoro.app.feature.pomodoro.domain.TimerStateStore
import kotlinx.coroutines.flow.Flow

/**
 * [TimerStateStore] implementation backed by [UserPrefsDataStore].
 */
class UserPrefsTimerStateStore(
    private val userPrefsDataStore: UserPrefsDataStore
) : TimerStateStore {

    override val timerState: Flow<TimerPersistedState>
        get() = userPrefsDataStore.timerState

    override val timerPreferences: Flow<TimerPreferences>
        get() = userPrefsDataStore.timerPreferences

    override suspend fun saveTimerState(state: TimerPersistedState) {
        userPrefsDataStore.saveTimerState(state)
    }

    override suspend fun clearTimerState() {
        userPrefsDataStore.clearTimerState()
    }

    override suspend fun setDefaultFocusMinutes(minutes: Int) {
        userPrefsDataStore.setDefaultFocusMinutes(minutes)
    }

    override suspend fun setDefaultBreakMinutes(minutes: Int) {
        userPrefsDataStore.setDefaultBreakMinutes(minutes)
    }
}
