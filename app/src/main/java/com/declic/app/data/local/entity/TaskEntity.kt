package com.declic.app.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.LocalDate

@Entity(
    tableName = "tasks",
    indices = [
        Index(value = ["status", "priorityOrder"]),
        Index(value = ["scheduledDate"]),
    ],
)
data class TaskEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val title: String,
    val estimatedMinutes: Int = 15,
    val status: TaskStatus = TaskStatus.INBOX,
    val priorityOrder: Int = 0,
    val scheduledDate: LocalDate? = null,
    val audioNotePath: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
)
