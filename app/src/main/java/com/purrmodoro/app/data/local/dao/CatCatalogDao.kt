package com.purrmodoro.app.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import com.purrmodoro.app.data.local.entity.CatCatalogEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CatCatalogDao {
    @Query("SELECT * FROM CatCatalog ORDER BY cat_id ASC")
    fun observeAll(): Flow<List<CatCatalogEntity>>

    @Query("SELECT * FROM CatCatalog ORDER BY cat_id ASC")
    suspend fun getAll(): List<CatCatalogEntity>

    @Query("SELECT * FROM CatCatalog WHERE cat_id = :catId")
    suspend fun getById(catId: Int): CatCatalogEntity?
}
