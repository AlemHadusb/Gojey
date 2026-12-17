package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "app_settings")
data class AppSettingEntity(
    @PrimaryKey
    val settingKey: String,
    val settingValue: String,
    val updatedAt: Long = System.currentTimeMillis()
)
