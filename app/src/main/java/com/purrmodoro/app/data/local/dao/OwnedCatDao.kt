package com.purrmodoro.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.purrmodoro.app.data.local.entity.OwnedCatEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface OwnedCatDao {
    @Query("SELECT * FROM OwnedCat ORDER BY unlocked_time ASC")
    fun observeAll(): Flow<List<OwnedCatEntity>>

    @Query("SELECT * FROM OwnedCat WHERE owned_cat_id = :ownedCatId")
    suspend fun getById(ownedCatId: Long): OwnedCatEntity?

    @Query("SELECT * FROM OwnedCat WHERE cat_id = :catId")
    suspend fun getByCatId(catId: Int): OwnedCatEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIfAbsent(ownedCat: OwnedCatEntity): Long

    @Query(
        "UPDATE OwnedCat SET health_point = :healthPoint, health_status = :healthStatus " +
            "WHERE owned_cat_id = :ownedCatId"
    )
    suspend fun updateHealth(ownedCatId: Long, healthPoint: Int, healthStatus: String)
}
