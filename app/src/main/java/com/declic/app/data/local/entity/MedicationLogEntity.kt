package com.declic.app.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "medication_logs",
    foreignKeys = [
        ForeignKey(
            entity = RoutineStepEntity::class,
            parentColumns = ["id"],
            childColumns = ["routineStepId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["routineStepId"]),
        Index(value = ["dateString"]),
        Index(value = ["routineStepId", "dateString"]),
    ],
)
data class MedicationLogEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val routineStepId: Long,
    val takenAtTimestamp: Long = System.currentTimeMillis(),
    val dateString: String,
)
