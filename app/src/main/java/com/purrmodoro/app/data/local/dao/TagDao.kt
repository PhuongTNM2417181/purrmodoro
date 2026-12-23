package com.purrmodoro.app.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.purrmodoro.app.data.local.entity.TagEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface TagDao {
    @Query("SELECT * FROM Tag ORDER BY tag_name ASC")
    fun observeAll(): Flow<List<TagEntity>>

    @Query("SELECT * FROM Tag ORDER BY tag_name ASC")
    suspend fun getAll(): List<TagEntity>

    @Query("SELECT * FROM Tag WHERE tag_id = :tagId")
    suspend fun getById(tagId: Long): TagEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(tag: TagEntity): Long

    @Update
    suspend fun update(tag: TagEntity)

    @Delete
    suspend fun delete(tag: TagEntity)
}
