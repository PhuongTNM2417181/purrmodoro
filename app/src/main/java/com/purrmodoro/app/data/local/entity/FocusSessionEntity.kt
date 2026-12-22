package com.purrmodoro.app.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "FocusSession",
    foreignKeys = [
        ForeignKey(
            entity = TaskEntity::class,
            parentColumns = ["task_id"],
            childColumns = ["task_id"],
            onDelete = ForeignKey.SET_NULL,
            onUpdate = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = InventoryItemEntity::class,
            parentColumns = ["item_id"],
            childColumns = ["item_id"],
            onDelete = ForeignKey.SET_NULL,
            onUpdate = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = CatCatalogEntity::class,
            parentColumns = ["cat_id"],
            childColumns = ["cat_id"],
            onDelete = ForeignKey.RESTRICT,
            onUpdate = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["task_id"], name = "idx_session_task_id"),
        Index(value = ["item_id"], name = "idx_session_item_id"),
        Index(value = ["cat_id"], name = "idx_session_cat_id"),
        Index(value = ["local_date"], name = "idx_session_local_date")
    ]
)
data class FocusSessionEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "session_id")
    val sessionId: Long = 0L,

    @ColumnInfo(name = "task_id")
    val taskId: Long? = null,

    @ColumnInfo(name = "item_id")
    val itemId: Long? = null,

    @ColumnInfo(name = "cat_id")
    val catId: Int? = null,

    @ColumnInfo(name = "mode")
    val mode: String,

    @ColumnInfo(name = "outcome_status")
    val outcomeStatus: String,

    @ColumnInfo(name = "planned_duration")
    val plannedDuration: Int,

    @ColumnInfo(name = "actual_duration")
    val actualDuration: Int,

    @ColumnInfo(name = "start_time")
    val startTime: Long,

    @ColumnInfo(name = "end_time")
    val endTime: Long,

    @ColumnInfo(name = "local_date")
    val localDate: String,

    @ColumnInfo(name = "fish_coins_earned")
    val fishCoinsEarned: Int = 0,

    @ColumnInfo(name = "task_title_snapshot")
    val taskTitleSnapshot: String? = null
)
