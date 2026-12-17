package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "rounds",
    foreignKeys = [
        ForeignKey(
            entity = EqubEntity::class,
            parentColumns = ["id"],
            childColumns = ["groupId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["groupId"]),
        Index(value = ["groupId", "roundNumber"], unique = true)
    ]
)
data class RoundEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val groupId: Long,
    val roundNumber: Int,
    val startDate: Long = System.currentTimeMillis(),
    val dueDate: Long = System.currentTimeMillis(),
    val closedDate: Long? = null,
    val expectedTotalMinor: Long = 0L,
    val collectedTotalMinor: Long = 0L,
    val status: String = "OPEN"
)
