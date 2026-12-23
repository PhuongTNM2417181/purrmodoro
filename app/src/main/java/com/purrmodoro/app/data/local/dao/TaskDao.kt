package com.purrmodoro.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.purrmodoro.app.data.local.entity.TaskEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface TaskDao {
    @Query("SELECT * FROM Task ORDER BY status ASC, created_time DESC")
    fun observeAll(): Flow<List<TaskEntity>>

    @Query("SELECT * FROM Task WHERE task_id = :taskId")
    suspend fun getById(taskId: Long): TaskEntity?

    @Query("SELECT * FROM Task WHERE task_id IN (:taskIds)")
    suspend fun getByIds(taskIds: List<Long>): List<TaskEntity>

    @Query("SELECT * FROM Task WHERE task_id = :taskId")
    fun observeById(taskId: Long): Flow<TaskEntity?>

    @Query(
        "SELECT COUNT(*) FROM Task " +
            "WHERE completion_bonus_claimed_status = 1 AND bonus_claimed_date = :localDate"
    )
    fun observeDailyBonusCount(localDate: String): Flow<Int>

    @Query(
        "SELECT COUNT(*) FROM Task " +
            "WHERE completion_bonus_claimed_status = 1 AND bonus_claimed_date = :localDate"
    )
    suspend fun getDailyBonusCount(localDate: String): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(task: TaskEntity): Long

    @Update
    suspend fun update(task: TaskEntity)

    @Query("UPDATE Task SET total_focused_minutes = total_focused_minutes + :minutes WHERE task_id = :taskId")
    suspend fun addFocusedMinutes(taskId: Long, minutes: Int)

    @Query("UPDATE Task SET tag_id = :tagId WHERE task_id IN (:taskIds)")
    suspend fun updateTagForTasks(taskIds: List<Long>, tagId: Long?)

    @Query("DELETE FROM Task WHERE task_id = :taskId")
    suspend fun deleteById(taskId: Long)

    @Query("DELETE FROM Task WHERE task_id IN (:taskIds)")
    suspend fun deleteByIds(taskIds: List<Long>)
}
