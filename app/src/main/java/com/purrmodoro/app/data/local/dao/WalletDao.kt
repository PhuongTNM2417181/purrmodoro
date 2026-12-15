package com.purrmodoro.app.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import com.purrmodoro.app.data.local.entity.WalletEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface WalletDao {
    @Query("SELECT * FROM Wallet WHERE wallet_id = 1")
    fun observeWallet(): Flow<WalletEntity?>

    @Query("SELECT fish_coin_balance FROM Wallet WHERE wallet_id = 1")
    suspend fun getBalance(): Int?

    @Query("UPDATE Wallet SET fish_coin_balance = fish_coin_balance + :amount WHERE wallet_id = 1")
    suspend fun addCoins(amount: Int)

    @Query(
        "UPDATE Wallet SET fish_coin_balance = fish_coin_balance - :amount " +
            "WHERE wallet_id = 1 AND fish_coin_balance >= :amount"
    )
    suspend fun deductCoinsIfSufficient(amount: Int): Int
}
