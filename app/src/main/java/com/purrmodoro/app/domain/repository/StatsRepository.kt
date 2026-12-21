package com.purrmodoro.app.domain.repository

import com.purrmodoro.app.domain.model.FocusSessionRecord
import kotlinx.coroutines.flow.Flow

interface StatsRepository {
    /** Emits completed FOCUS sessions ordered newest-first (start_time DESC). */
    fun observeCompletedFocusSessions(): Flow<List<FocusSessionRecord>>

    /** Emits a live map of taskId -> title for Recent Sessions display. */
    fun observeTaskTitles(): Flow<Map<Long, String>>
}
