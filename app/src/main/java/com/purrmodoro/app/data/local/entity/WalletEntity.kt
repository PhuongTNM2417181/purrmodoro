package com.purrmodoro.app.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "Wallet")
data class WalletEntity(
    @PrimaryKey
    @ColumnInfo(name = "wallet_id")
    val walletId: Int = 1,

    @ColumnInfo(name = "fish_coin_balance")
    val fishCoinBalance: Int = 0
)
