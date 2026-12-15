package com.purrmodoro.app.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "Tag",
    indices = [
        Index(value = ["tag_name"], unique = true)
    ]
)
data class TagEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "tag_id")
    val tagId: Long = 0L,

    @ColumnInfo(name = "tag_name")
    val tagName: String,

    @ColumnInfo(name = "custom_color")
    val customColor: String
)
