package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "save_slots")
data class SaveSlotEntity(
    @PrimaryKey val slotId: Int,
    val nameFa: String,
    val eraId: String,
    val dayNumber: Int,
    val population: Int,
    val exploredPercent: Int,
    val updatedAtMs: Long,
    val payloadJson: String
)
