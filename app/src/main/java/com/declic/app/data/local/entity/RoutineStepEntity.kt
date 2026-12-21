package com.declic.app.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "routine_steps",
    indices = [
        Index(value = ["period", "energyLevel"]),
    ],
)
data class RoutineStepEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val period: RoutinePeriod,
    val energyLevel: EnergyLevel,
    val title: String,
    val estimatedMinutes: Int = 5,
    val isMedicationReminder: Boolean = false,
    val reminderTime: String? = null,
    val stepOrder: Int = 0,
)
