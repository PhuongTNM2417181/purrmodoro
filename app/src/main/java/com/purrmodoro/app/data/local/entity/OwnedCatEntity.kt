package com.purrmodoro.app.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "OwnedCat",
    foreignKeys = [
        ForeignKey(
            entity = CatCatalogEntity::class,
            parentColumns = ["cat_id"],
            childColumns = ["cat_id"],
            onDelete = ForeignKey.RESTRICT,
            onUpdate = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["cat_id"], unique = true)
    ]
)
data class OwnedCatEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "owned_cat_id")
    val ownedCatId: Long = 0L,

    @ColumnInfo(name = "cat_id")
    val catId: Int,

    @ColumnInfo(name = "health_status")
    val healthStatus: String = "HEALTHY",

    @ColumnInfo(name = "health_point")
    val healthPoint: Int = 100,

    @ColumnInfo(name = "unlocked_time")
    val unlockedTime: Long
)
