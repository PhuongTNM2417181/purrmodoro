package com.purrmodoro.app.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "InventoryItem",
    foreignKeys = [
        ForeignKey(
            entity = StoreItemEntity::class,
            parentColumns = ["store_item_id"],
            childColumns = ["store_item_id"],
            onDelete = ForeignKey.RESTRICT,
            onUpdate = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["store_item_id"], unique = true)
    ]
)
data class InventoryItemEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "item_id")
    val itemId: Long = 0L,

    @ColumnInfo(name = "store_item_id")
    val storeItemId: Int,

    @ColumnInfo(name = "owned_quantity")
    val ownedQuantity: Int = 0
)
