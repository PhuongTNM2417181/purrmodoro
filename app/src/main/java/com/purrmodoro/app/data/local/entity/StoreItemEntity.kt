package com.purrmodoro.app.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "StoreItem",
    indices = [
        Index(value = ["name"], unique = true),
        Index(value = ["type"], unique = true)
    ]
)
data class StoreItemEntity(
    @PrimaryKey
    @ColumnInfo(name = "store_item_id")
    val storeItemId: Int,

    @ColumnInfo(name = "name")
    val name: String,

    @ColumnInfo(name = "type")
    val type: String,

    @ColumnInfo(name = "price")
    val price: Int,

    @ColumnInfo(name = "description")
    val description: String = ""
)
