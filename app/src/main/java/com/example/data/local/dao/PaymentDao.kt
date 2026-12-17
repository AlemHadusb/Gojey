package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import com.example.data.local.entity.PaymentEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PaymentDao {
    @Query("SELECT * FROM payments ORDER BY paymentDate DESC, id DESC")
    fun observeAllPayments(): Flow<List<PaymentEntity>>

    @Query("SELECT * FROM payments ORDER BY id ASC")
    suspend fun getAllPaymentsSync(): List<PaymentEntity>

    @Query("SELECT * FROM payments WHERE id = :id LIMIT 1")
    suspend fun getPaymentById(id: Long): PaymentEntity?

    @Query("SELECT COUNT(*) FROM payments WHERE groupId = :groupId")
    suspend fun countPaymentsForGroup(groupId: Long): Int

    @Query("SELECT COUNT(*) FROM payments WHERE memberId = :memberId")
    suspend fun countPaymentsForMember(memberId: Long): Int

    @Query("SELECT COUNT(*) FROM payments WHERE ticketId = :ticketId AND roundNumber = :roundNumber AND status = 'APPROVED'")
    suspend fun countApprovedPaymentForTicketRound(ticketId: Long, roundNumber: Int): Int

    @Insert
    suspend fun insertPayment(payment: PaymentEntity): Long

    @Upsert
    suspend fun upsertPaymentWithId(payment: PaymentEntity)

    @Update
    suspend fun updatePayment(payment: PaymentEntity)

    @Query("DELETE FROM payments")
    suspend fun deleteAll()
}
