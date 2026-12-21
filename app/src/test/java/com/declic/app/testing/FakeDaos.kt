package com.declic.app.testing

import com.declic.app.data.local.dao.MedicationLogDao
import com.declic.app.data.local.dao.MicroStepDao
import com.declic.app.data.local.dao.RoutineStepDao
import com.declic.app.data.local.dao.TaskDao
import com.declic.app.data.local.entity.EnergyLevel
import com.declic.app.data.local.entity.MedicationLogEntity
import com.declic.app.data.local.entity.MicroStepEntity
import com.declic.app.data.local.entity.RoutinePeriod
import com.declic.app.data.local.entity.RoutineStepEntity
import com.declic.app.data.local.entity.TaskEntity
import com.declic.app.data.local.entity.TaskStatus
import com.declic.app.data.local.entity.TaskWithMicroSteps
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import java.time.LocalDate

class FakeTaskDao : TaskDao {
    private var nextId = 1L
    private val tasks = MutableStateFlow<List<TaskEntity>>(emptyList())

    override fun observeTasksByStatus(status: TaskStatus): Flow<List<TaskEntity>> =
        tasks.map { list ->
            list.filter { it.status == status }
                .sortedWith(compareBy<TaskEntity> { it.priorityOrder }.thenByDescending { it.createdAt })
        }

    override fun observeTodayTasks(): Flow<List<TaskEntity>> =
        tasks.map { list ->
            list.filter { it.status == TaskStatus.TODAY }
                .sortedWith(compareBy<TaskEntity> { it.priorityOrder }.thenBy { it.createdAt })
        }

    override fun observeInboxTasks(): Flow<List<TaskEntity>> =
        tasks.map { list ->
            list.filter { it.status == TaskStatus.INBOX }
                .sortedByDescending { it.createdAt }
        }

    override fun observeBrainDumpTasks(): Flow<List<TaskEntity>> =
        tasks.map { list ->
            list.filter { it.status == TaskStatus.INBOX || it.status == TaskStatus.ARCHIVED }
                .sortedByDescending { it.createdAt }
        }

    override fun observeCompletedTasksForDate(date: LocalDate): Flow<List<TaskEntity>> =
        tasks.map { list ->
            list.filter { it.status == TaskStatus.DONE && it.scheduledDate == date }
                .sortedWith(compareBy<TaskEntity> { it.priorityOrder }.thenByDescending { it.createdAt })
        }

    override fun observeTaskById(taskId: Long): Flow<TaskEntity?> =
        tasks.map { list -> list.firstOrNull { it.id == taskId } }

    override suspend fun getTaskById(taskId: Long): TaskEntity? =
        tasks.value.firstOrNull { it.id == taskId }

    override fun observeTaskWithMicroSteps(taskId: Long): Flow<TaskWithMicroSteps?> =
        observeTaskById(taskId).map { task -> task?.let { TaskWithMicroSteps(it, emptyList()) } }

    override fun observeTodayTasksWithMicroSteps(): Flow<List<TaskWithMicroSteps>> =
        observeTodayTasks().map { list -> list.map { TaskWithMicroSteps(it, emptyList()) } }

    override fun observeUnfinishedTasksBefore(today: LocalDate): Flow<List<TaskEntity>> =
        tasks.map { list ->
            list.filter {
                it.status == TaskStatus.TODAY && it.scheduledDate != null && it.scheduledDate < today
            }
        }

    override fun observeTodayTaskCount(): Flow<Int> =
        observeTodayTasks().map { it.size }

    override suspend fun getTodayTaskCount(): Int =
        tasks.value.count { it.status == TaskStatus.TODAY }

    override suspend fun getTodayTaskCountForDate(date: LocalDate): Int =
        tasks.value.count { it.status == TaskStatus.TODAY && it.scheduledDate == date }

    override suspend fun getAllTasks(): List<TaskEntity> =
        tasks.value.sortedBy { it.id }

    override suspend fun insertTask(task: TaskEntity): Long {
        val id = if (task.id == 0L) nextId++ else task.id
        if (id >= nextId) nextId = id + 1
        tasks.value = tasks.value.filterNot { it.id == id } + task.copy(id = id)
        return id
    }

    override suspend fun insertTasks(tasks: List<TaskEntity>): List<Long> =
        tasks.map { insertTask(it) }

    override suspend fun deleteAllTasks() {
        tasks.value = emptyList()
    }

    override suspend fun updateTask(task: TaskEntity) {
        tasks.value = tasks.value.map { if (it.id == task.id) task else it }
    }

    override suspend fun deleteTask(task: TaskEntity) {
        tasks.value = tasks.value.filterNot { it.id == task.id }
    }

    override suspend fun updateTaskStatus(
        taskId: Long,
        status: TaskStatus,
        scheduledDate: LocalDate?,
    ) {
        tasks.value = tasks.value.map {
            if (it.id == taskId) it.copy(status = status, scheduledDate = scheduledDate) else it
        }
    }

    override suspend fun updatePriorityOrder(taskId: Long, priorityOrder: Int) {
        tasks.value = tasks.value.map {
            if (it.id == taskId) it.copy(priorityOrder = priorityOrder) else it
        }
    }
}

class FakeMicroStepDao : MicroStepDao {
    private var nextId = 1L
    private val steps = MutableStateFlow<List<MicroStepEntity>>(emptyList())

    override fun observeStepsForTask(taskId: Long): Flow<List<MicroStepEntity>> =
        steps.map { list ->
            list.filter { it.taskId == taskId }
                .sortedWith(compareBy<MicroStepEntity> { it.stepOrder }.thenBy { it.id })
        }

    override suspend fun getStepsForTask(taskId: Long): List<MicroStepEntity> =
        steps.value.filter { it.taskId == taskId }
            .sortedWith(compareBy<MicroStepEntity> { it.stepOrder }.thenBy { it.id })

    override suspend fun getStepById(stepId: Long): MicroStepEntity? =
        steps.value.firstOrNull { it.id == stepId }

    override fun observeNextUndoneStep(taskId: Long): Flow<MicroStepEntity?> =
        observeStepsForTask(taskId).map { list -> list.firstOrNull { !it.isDone } }

    override suspend fun getAllSteps(): List<MicroStepEntity> =
        steps.value.sortedWith(compareBy<MicroStepEntity> { it.taskId }.thenBy { it.stepOrder }.thenBy { it.id })

    override suspend fun deleteAllSteps() {
        steps.value = emptyList()
    }

    override suspend fun insertStep(step: MicroStepEntity): Long {
        val id = if (step.id == 0L) nextId++ else step.id
        if (id >= nextId) nextId = id + 1
        steps.value = steps.value.filterNot { it.id == id } + step.copy(id = id)
        return id
    }

    override suspend fun insertSteps(steps: List<MicroStepEntity>): List<Long> =
        steps.map { insertStep(it) }

    override suspend fun updateStep(step: MicroStepEntity) {
        steps.value = steps.value.map { if (it.id == step.id) step else it }
    }

    override suspend fun updateSteps(steps: List<MicroStepEntity>) {
        val byId = steps.associateBy { it.id }
        this.steps.value = this.steps.value.map { existing -> byId[existing.id] ?: existing }
    }

    override suspend fun deleteStep(step: MicroStepEntity) {
        steps.value = steps.value.filterNot { it.id == step.id }
    }

    override suspend fun setStepDone(stepId: Long, isDone: Boolean) {
        steps.value = steps.value.map { if (it.id == stepId) it.copy(isDone = isDone) else it }
    }

    override suspend fun deleteStepsForTask(taskId: Long) {
        steps.value = steps.value.filterNot { it.taskId == taskId }
    }
}

class FakeRoutineStepDao : RoutineStepDao {
    private var nextId = 1L
    private val steps = MutableStateFlow<List<RoutineStepEntity>>(emptyList())

    override fun observeAllSteps(): Flow<List<RoutineStepEntity>> =
        steps.map { list ->
            list.sortedWith(
                compareBy<RoutineStepEntity> { it.period }
                    .thenBy { it.stepOrder }
                    .thenBy { it.id }
            )
        }

    override suspend fun countSteps(): Int = steps.value.size

    override fun observeStepsByPeriod(period: RoutinePeriod): Flow<List<RoutineStepEntity>> =
        steps.map { list ->
            list.filter { it.period == period }
                .sortedWith(compareBy<RoutineStepEntity> { it.stepOrder }.thenBy { it.id })
        }

    override fun observeStepsForEnergy(
        period: RoutinePeriod,
        allowedLevels: List<EnergyLevel>,
    ): Flow<List<RoutineStepEntity>> =
        observeStepsByPeriod(period).map { list -> list.filter { it.energyLevel in allowedLevels } }

    override fun observeMedicationReminderSteps(): Flow<List<RoutineStepEntity>> =
        steps.map { list -> list.filter { it.isMedicationReminder } }

    override suspend fun getAllSteps(): List<RoutineStepEntity> =
        steps.value.sortedWith(
            compareBy<RoutineStepEntity> { it.period }
                .thenBy { it.stepOrder }
                .thenBy { it.id }
        )

    override suspend fun deleteAllSteps() {
        steps.value = emptyList()
    }

    override suspend fun insertStep(step: RoutineStepEntity): Long {
        val id = if (step.id == 0L) nextId++ else step.id
        if (id >= nextId) nextId = id + 1
        steps.value = steps.value.filterNot { it.id == id } + step.copy(id = id)
        return id
    }

    override suspend fun insertSteps(steps: List<RoutineStepEntity>): List<Long> =
        steps.map { insertStep(it) }

    override suspend fun updateStep(step: RoutineStepEntity) {
        steps.value = steps.value.map { if (it.id == step.id) step else it }
    }

    override suspend fun updateSteps(steps: List<RoutineStepEntity>) {
        val byId = steps.associateBy { it.id }
        this.steps.value = this.steps.value.map { existing -> byId[existing.id] ?: existing }
    }

    override suspend fun deleteStep(step: RoutineStepEntity) {
        steps.value = steps.value.filterNot { it.id == step.id }
    }
}

class FakeMedicationLogDao : MedicationLogDao {
    private var nextId = 1L
    private val logs = MutableStateFlow<List<MedicationLogEntity>>(emptyList())

    override fun observeLogsForDate(dateString: String): Flow<List<MedicationLogEntity>> =
        logs.map { list ->
            list.filter { it.dateString == dateString }
                .sortedByDescending { it.takenAtTimestamp }
        }

    override fun observeLogForStepOnDate(
        routineStepId: Long,
        dateString: String,
    ): Flow<MedicationLogEntity?> =
        observeLogsForDate(dateString).map { list ->
            list.firstOrNull { it.routineStepId == routineStepId }
        }

    override fun observeAllLogs(): Flow<List<MedicationLogEntity>> =
        logs.map { list -> list.sortedByDescending { it.takenAtTimestamp } }

    override suspend fun getAllLogs(): List<MedicationLogEntity> =
        logs.value.sortedBy { it.id }

    override suspend fun insertLog(log: MedicationLogEntity): Long {
        val id = if (log.id == 0L) nextId++ else log.id
        if (id >= nextId) nextId = id + 1
        logs.value = logs.value.filterNot { it.id == id } + log.copy(id = id)
        return id
    }

    override suspend fun insertLogs(logs: List<MedicationLogEntity>): List<Long> =
        logs.map { insertLog(it) }

    override suspend fun deleteAllLogs() {
        logs.value = emptyList()
    }

    override suspend fun deleteLog(log: MedicationLogEntity) {
        logs.value = logs.value.filterNot { it.id == log.id }
    }

    override suspend fun deleteLogForStepOnDate(routineStepId: Long, dateString: String) {
        logs.value = logs.value.filterNot {
            it.routineStepId == routineStepId && it.dateString == dateString
        }
    }
}
