package com.declic.app.data.local.entity

import androidx.room.Embedded
import androidx.room.Relation

data class TaskWithMicroSteps(
    @Embedded val task: TaskEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "taskId",
    )
    val microSteps: List<MicroStepEntity>,
)
