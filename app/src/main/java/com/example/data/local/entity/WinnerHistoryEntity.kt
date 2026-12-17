package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "winner_history",
    foreignKeys = [
        ForeignKey(
            entity = EqubEntity::class,
            parentColumns = ["id"],
            childColumns = ["groupId"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = MemberEntity::class,
            parentColumns = ["id"],
            childColumns = ["memberId"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = TicketEntity::class,
            parentColumns = ["id"],
            childColumns = ["ticketId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["groupId"]),
        Index(value = ["memberId"]),
        Index(value = ["ticketId"]),
        Index(value = ["groupId", "roundNumber"], unique = true)
    ]
)
data class WinnerHistoryEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val groupId: Long,
    val memberId: Long,
    val ticketId: Long,
    val roundNumber: Int,
    val prizeAmountMinor: Long,
    val payoutAmountMinor: Long,
    val payoutStatus: String = "PAID",
    val drawDate: Long = System.currentTimeMillis(),
    val payoutDate: Long? = null,
    val notes: String = ""
)
