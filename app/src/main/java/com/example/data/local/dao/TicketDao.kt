package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import com.example.data.local.entity.TicketEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface TicketDao {
    @Query("SELECT * FROM tickets ORDER BY id ASC")
    fun observeAllTickets(): Flow<List<TicketEntity>>

    @Query("SELECT * FROM tickets ORDER BY id ASC")
    suspend fun getAllTicketsSync(): List<TicketEntity>

    @Query("SELECT * FROM tickets WHERE id = :id LIMIT 1")
    suspend fun getTicketById(id: Long): TicketEntity?

    @Query("SELECT * FROM tickets WHERE groupId = :groupId ORDER BY id ASC")
    suspend fun getTicketsForGroup(groupId: Long): List<TicketEntity>

    @Query("SELECT * FROM tickets WHERE memberId = :memberId ORDER BY id ASC")
    suspend fun getTicketsForMember(memberId: Long): List<TicketEntity>

    @Query("SELECT * FROM tickets WHERE groupId = :groupId AND UPPER(ticketNumber) = UPPER(:ticketNumber) LIMIT 1")
    suspend fun getTicketByNumber(groupId: Long, ticketNumber: String): TicketEntity?

    @Insert
    suspend fun insertTicket(ticket: TicketEntity): Long

    @Upsert
    suspend fun upsertTicketWithId(ticket: TicketEntity)

    @Update
    suspend fun updateTicket(ticket: TicketEntity)

    @Query("DELETE FROM tickets WHERE groupId = :groupId")
    suspend fun deleteTicketsForGroup(groupId: Long)

    @Query("DELETE FROM tickets WHERE memberId = :memberId")
    suspend fun deleteTicketsForMember(memberId: Long)

    @Query("DELETE FROM tickets")
    suspend fun deleteAll()
}
