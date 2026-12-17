package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import com.example.data.local.entity.EqubEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface EqubGroupDao {
    @Query("SELECT * FROM equb_groups ORDER BY isArchived ASC, createdAt DESC")
    fun observeAllGroups(): Flow<List<EqubEntity>>

    @Query("SELECT * FROM equb_groups ORDER BY id ASC")
    suspend fun getAllGroupsSync(): List<EqubEntity>

    @Query("SELECT * FROM equb_groups WHERE id = :id LIMIT 1")
    suspend fun getGroupById(id: Long): EqubEntity?

    @Query("SELECT * FROM equb_groups WHERE LOWER(name) = LOWER(:name) LIMIT 1")
    suspend fun getGroupByName(name: String): EqubEntity?

    @Insert
    suspend fun insertGroup(group: EqubEntity): Long

    @Upsert
    suspend fun upsertGroupWithId(group: EqubEntity)

    @Update
    suspend fun updateGroup(group: EqubEntity)

    @Query("DELETE FROM equb_groups WHERE id = :id")
    suspend fun deleteGroupById(id: Long)

    @Query("DELETE FROM equb_groups")
    suspend fun deleteAll()
}
