package com.purrmodoro.app.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "CafeSlot",
    foreignKeys = [
        ForeignKey(
            entity = OwnedCatEntity::class,
            parentColumns = ["owned_cat_id"],
            childColumns = ["owned_cat_id"],
            onDelete = ForeignKey.SET_NULL,
            onUpdate = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["owned_cat_id"], unique = true)
    ]
)
data class CafeSlotEntity(
    @PrimaryKey
    @ColumnInfo(name = "slot_number")
    val slotNumber: Int,

    @ColumnInfo(name = "owned_cat_id")
    val ownedCatId: Long? = null,

    @ColumnInfo(name = "status")
    val status: String = "EMPTY"
)
