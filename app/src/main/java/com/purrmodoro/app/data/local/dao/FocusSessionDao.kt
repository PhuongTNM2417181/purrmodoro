package com.purrmodoro.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.purrmodoro.app.data.local.entity.FocusSessionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface FocusSessionDao {
    @Query("SELECT * FROM FocusSession ORDER BY start_time DESC")
    fun observeAll(): Flow<List<FocusSessionEntity>>

    @Query(
        "SELECT * FROM FocusSession " +
            "WHERE mode = 'FOCUS' AND outcome_status = 'COMPLETED' " +
            "ORDER BY start_time DESC"
    )
    fun observeCompletedFocusSessions(): Flow<List<FocusSessionEntity>>

    @Query(
        "SELECT * FROM FocusSession " +
            "WHERE local_date BETWEEN :startDate AND :endDate " +
            "ORDER BY start_time DESC"
    )
    fun observeByDateRange(startDate: String, endDate: String): Flow<List<FocusSessionEntity>>

    @Query(
        "SELECT EXISTS(SELECT 1 FROM FocusSession " +
            "WHERE mode = :mode AND outcome_status = 'COMPLETED' AND start_time = :startTimeEpochMs)"
    )
    suspend fun hasCompletedSessionForStartTime(mode: String, startTimeEpochMs: Long): Boolean

    @Query("UPDATE FocusSession SET task_title_snapshot = :title WHERE task_id = :taskId")
    suspend fun updateTaskTitleSnapshot(taskId: Long, title: String)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(session: FocusSessionEntity): Long
}
