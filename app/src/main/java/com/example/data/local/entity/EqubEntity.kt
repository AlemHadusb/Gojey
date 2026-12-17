package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "equb_groups")
data class EqubEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val name: String,
    val description: String = "",
    val amountPerShareMinor: Long,
    val frequencyDays: Int = 30,
    val totalRounds: Int = 12,
    val currentRound: Int = 1,
    val status: String = "ACTIVE",
    val isArchived: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)
