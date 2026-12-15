package com.purrmodoro.app.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "CatCatalog",
    indices = [
        Index(value = ["name"], unique = true)
    ]
)
data class CatCatalogEntity(
    @PrimaryKey
    @ColumnInfo(name = "cat_id")
    val catId: Int,

    @ColumnInfo(name = "name")
    val name: String,

    @ColumnInfo(name = "rarity")
    val rarity: String
)
