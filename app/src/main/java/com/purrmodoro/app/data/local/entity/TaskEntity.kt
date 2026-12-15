package com.purrmodoro.app.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "Task",
    foreignKeys = [
        ForeignKey(
            entity = TagEntity::class,
            parentColumns = ["tag_id"],
            childColumns = ["tag_id"],
            onDelete = ForeignKey.SET_NULL,
            onUpdate = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["tag_id"], name = "idx_task_tag_id"),
        Index(value = ["bonus_claimed_date"], name = "idx_task_bonus_claimed_date")
    ]
)
data class TaskEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "task_id")
    val taskId: Long = 0L,

    @ColumnInfo(name = "tag_id")
    val tagId: Long? = null,

    @ColumnInfo(name = "title")
    val title: String,

    @ColumnInfo(name = "priority")
    val priority: String = "MEDIUM",

    @ColumnInfo(name = "deadline")
    val deadline: Long? = null,

    @ColumnInfo(name = "status")
    val status: String = "ACTIVE",

    @ColumnInfo(name = "total_focused_minutes")
    val totalFocusedMinutes: Int = 0,

    @ColumnInfo(name = "completion_bonus_claimed_status")
    val completionBonusClaimedStatus: Boolean = false,

    @ColumnInfo(name = "bonus_claimed_date")
    val bonusClaimedDate: String? = null,

    @ColumnInfo(name = "created_time")
    val createdTime: Long,

    @ColumnInfo(name = "completed_time")
    val completedTime: Long? = null
)
