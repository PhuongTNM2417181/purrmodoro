package com.purrmodoro.app.data.local.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "purrmodoro_prefs")

data class TimerPersistedState(
    val timerStatus: String = "IDLE",
    val sessionMode: String = "FOCUS",
    val endEpochMs: Long? = null,
    val pausedRemainingMs: Long = 0L,
    val plannedDurationSec: Int = 25 * 60,
    val startedEpochMs: Long? = null,
    val linkedTaskId: Long? = null,
    val selectedCompanionCatId: Long? = null,
    val consumedBaitItemId: Long? = null
)

data class TimerPreferences(
    val defaultFocusMinutes: Int = 25,
    val defaultBreakMinutes: Int = 5
)

data class TaskBonusQuotaPrefs(
    val date: String? = null,
    val count: Int = 0
)

class UserPrefsDataStore(private val context: Context) {

    private object Keys {
        val TIMER_STATUS = stringPreferencesKey("timer_status")
        val SESSION_MODE = stringPreferencesKey("session_mode")
        val END_EPOCH_MS = longPreferencesKey("end_epoch_ms")
        val PAUSED_REMAINING_MS = longPreferencesKey("paused_remaining_ms")
        val PLANNED_DURATION_SEC = intPreferencesKey("planned_duration_sec")
        val STARTED_EPOCH_MS = longPreferencesKey("started_epoch_ms")
        val LINKED_TASK_ID = longPreferencesKey("linked_task_id")
        val SELECTED_COMPANION_CAT_ID = longPreferencesKey("selected_companion_cat_id")
        val CONSUMED_BAIT_ITEM_ID = longPreferencesKey("consumed_bait_item_id")

        val DEFAULT_FOCUS_MINUTES = intPreferencesKey("default_focus_minutes")
        val DEFAULT_BREAK_MINUTES = intPreferencesKey("default_break_minutes")

        val TASK_BONUS_QUOTA_DATE = stringPreferencesKey("task_bonus_quota_date")
        val TASK_BONUS_QUOTA_COUNT = intPreferencesKey("task_bonus_quota_count")
    }

    val timerState: Flow<TimerPersistedState> = context.dataStore.data.map { prefs ->
        TimerPersistedState(
            timerStatus = prefs[Keys.TIMER_STATUS] ?: "IDLE",
            sessionMode = prefs[Keys.SESSION_MODE] ?: "FOCUS",
            endEpochMs = prefs[Keys.END_EPOCH_MS],
            pausedRemainingMs = prefs[Keys.PAUSED_REMAINING_MS] ?: 0L,
            plannedDurationSec = prefs[Keys.PLANNED_DURATION_SEC] ?: (25 * 60),
            startedEpochMs = prefs[Keys.STARTED_EPOCH_MS],
            linkedTaskId = prefs[Keys.LINKED_TASK_ID],
            selectedCompanionCatId = prefs[Keys.SELECTED_COMPANION_CAT_ID],
            consumedBaitItemId = prefs[Keys.CONSUMED_BAIT_ITEM_ID]
        )
    }

    val timerPreferences: Flow<TimerPreferences> = context.dataStore.data.map { prefs ->
        TimerPreferences(
            defaultFocusMinutes = prefs[Keys.DEFAULT_FOCUS_MINUTES] ?: 25,
            defaultBreakMinutes = prefs[Keys.DEFAULT_BREAK_MINUTES] ?: 5
        )
    }

    val taskBonusQuota: Flow<TaskBonusQuotaPrefs> = context.dataStore.data.map { prefs ->
        TaskBonusQuotaPrefs(
            date = prefs[Keys.TASK_BONUS_QUOTA_DATE],
            count = prefs[Keys.TASK_BONUS_QUOTA_COUNT] ?: 0
        )
    }

    suspend fun saveTimerState(state: TimerPersistedState) {
        context.dataStore.edit { prefs ->
            prefs[Keys.TIMER_STATUS] = state.timerStatus
            prefs[Keys.SESSION_MODE] = state.sessionMode
            prefs[Keys.PAUSED_REMAINING_MS] = state.pausedRemainingMs
            prefs[Keys.PLANNED_DURATION_SEC] = state.plannedDurationSec

            setOrRemove(prefs, Keys.END_EPOCH_MS, state.endEpochMs)
            setOrRemove(prefs, Keys.STARTED_EPOCH_MS, state.startedEpochMs)
            setOrRemove(prefs, Keys.LINKED_TASK_ID, state.linkedTaskId)
            setOrRemove(prefs, Keys.SELECTED_COMPANION_CAT_ID, state.selectedCompanionCatId)
            setOrRemove(prefs, Keys.CONSUMED_BAIT_ITEM_ID, state.consumedBaitItemId)
        }
    }

    suspend fun clearTimerState() {
        context.dataStore.edit { prefs ->
            prefs[Keys.TIMER_STATUS] = "IDLE"
            prefs[Keys.PAUSED_REMAINING_MS] = 0L
            prefs.remove(Keys.END_EPOCH_MS)
            prefs.remove(Keys.STARTED_EPOCH_MS)
            prefs.remove(Keys.LINKED_TASK_ID)
            prefs.remove(Keys.CONSUMED_BAIT_ITEM_ID)
        }
    }

    suspend fun setDefaultFocusMinutes(minutes: Int) {
        context.dataStore.edit { prefs ->
            prefs[Keys.DEFAULT_FOCUS_MINUTES] = minutes
        }
    }

    suspend fun setDefaultBreakMinutes(minutes: Int) {
        context.dataStore.edit { prefs ->
            prefs[Keys.DEFAULT_BREAK_MINUTES] = minutes
        }
    }

    suspend fun recordTaskBonusClaimed(localDate: String, newCount: Int) {
        context.dataStore.edit { prefs ->
            val existingDate = prefs[Keys.TASK_BONUS_QUOTA_DATE]
            val existingCount = if (existingDate == localDate) {
                prefs[Keys.TASK_BONUS_QUOTA_COUNT] ?: 0
            } else {
                0
            }
            prefs[Keys.TASK_BONUS_QUOTA_DATE] = localDate
            prefs[Keys.TASK_BONUS_QUOTA_COUNT] = maxOf(existingCount, newCount).coerceAtLeast(0)
        }
    }

    private fun <T> setOrRemove(
        prefs: androidx.datastore.preferences.core.MutablePreferences,
        key: Preferences.Key<T>,
        value: T?
    ) {
        if (value != null) {
            prefs[key] = value
        } else {
            prefs.remove(key)
        }
    }
}
