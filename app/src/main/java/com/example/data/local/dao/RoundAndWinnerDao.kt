package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.local.entity.RoundEntity
import com.example.data.local.entity.WinnerHistoryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface RoundDao {
    @Query("SELECT * FROM rounds ORDER BY groupId ASC, roundNumber ASC")
    fun observeAllRounds(): Flow<List<RoundEntity>>

    @Query("SELECT * FROM rounds ORDER BY id ASC")
    suspend fun getAllRoundsSync(): List<RoundEntity>

    @Query("SELECT * FROM rounds WHERE groupId = :groupId AND roundNumber = :roundNumber LIMIT 1")
    suspend fun getRound(groupId: Long, roundNumber: Int): RoundEntity?

    @Query("SELECT COUNT(*) FROM rounds WHERE groupId = :groupId")
    suspend fun countRoundsForGroup(groupId: Long): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertRound(round: RoundEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRoundWithId(round: RoundEntity): Long

    @Update
    suspend fun updateRound(round: RoundEntity)

    @Query("DELETE FROM rounds WHERE groupId = :groupId")
    suspend fun deleteRoundsForGroup(groupId: Long)

    @Query("DELETE FROM rounds")
    suspend fun deleteAll()
}

@Dao
interface WinnerHistoryDao {
    @Query("SELECT * FROM winner_history ORDER BY drawDate DESC, id DESC")
    fun observeAllWinners(): Flow<List<WinnerHistoryEntity>>

    @Query("SELECT * FROM winner_history ORDER BY id ASC")
    suspend fun getAllWinnersSync(): List<WinnerHistoryEntity>

    @Query("SELECT * FROM winner_history WHERE id = :winnerId")
    suspend fun getWinnerById(winnerId: Long): WinnerHistoryEntity?

    @Query("SELECT * FROM winner_history WHERE groupId = :groupId AND roundNumber = :roundNumber LIMIT 1")
    suspend fun getWinnerForGroupRound(groupId: Long, roundNumber: Int): WinnerHistoryEntity?

    @Query("SELECT COUNT(*) FROM winner_history WHERE groupId = :groupId")
    suspend fun countWinnersForGroup(groupId: Long): Int

    @Query("SELECT COUNT(*) FROM winner_history WHERE memberId = :memberId")
    suspend fun countWinnersForMember(memberId: Long): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertWinner(winner: WinnerHistoryEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWinnerWithId(winner: WinnerHistoryEntity): Long

    @Update
    suspend fun updateWinner(winner: WinnerHistoryEntity)

    @Query("DELETE FROM winner_history")
    suspend fun deleteAll()
}
