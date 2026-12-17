package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import com.example.data.local.entity.GuarantorEntity
import com.example.data.local.entity.MemberEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface MemberDao {
    @Query("SELECT * FROM members ORDER BY isArchived ASC, fullName COLLATE NOCASE ASC")
    fun observeAllMembers(): Flow<List<MemberEntity>>

    @Query("SELECT * FROM guarantors ORDER BY id ASC")
    fun observeAllGuarantors(): Flow<List<GuarantorEntity>>

    @Query("SELECT * FROM members ORDER BY id ASC")
    suspend fun getAllMembersSync(): List<MemberEntity>

    @Query("SELECT * FROM guarantors ORDER BY id ASC")
    suspend fun getAllGuarantorsSync(): List<GuarantorEntity>

    @Query("SELECT * FROM members WHERE id = :id LIMIT 1")
    suspend fun getMemberById(id: Long): MemberEntity?

    @Query("SELECT * FROM guarantors WHERE memberId = :memberId LIMIT 1")
    suspend fun getGuarantorForMember(memberId: Long): GuarantorEntity?

    @Insert
    suspend fun insertMember(member: MemberEntity): Long

    @Upsert
    suspend fun upsertMemberWithId(member: MemberEntity)

    @Update
    suspend fun updateMember(member: MemberEntity)

    @Query("DELETE FROM members WHERE id = :id")
    suspend fun deleteMemberById(id: Long)

    @Upsert
    suspend fun insertGuarantor(guarantor: GuarantorEntity): Long

    @Query("DELETE FROM guarantors WHERE memberId = :memberId")
    suspend fun deleteGuarantorsForMember(memberId: Long)

    @Query("DELETE FROM guarantors")
    suspend fun deleteAllGuarantors()

    @Query("DELETE FROM members")
    suspend fun deleteAllMembers()
}
