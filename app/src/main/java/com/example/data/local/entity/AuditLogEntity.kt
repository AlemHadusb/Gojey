package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "audit_logs")
data class AuditLogEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val actionType: String,
    val entityType: String,
    val entityId: Long? = null,
    val summary: String,
    val timestamp: Long = System.currentTimeMillis()
)
