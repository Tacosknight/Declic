package com.declic.app.data.repository

import com.declic.app.data.local.dao.MicroStepDao
import com.declic.app.data.local.dao.TaskDao
import com.declic.app.data.local.entity.MicroStepEntity
import com.declic.app.data.local.entity.TaskEntity
import com.declic.app.data.local.entity.TaskStatus
import com.declic.app.data.local.entity.TaskWithMicroSteps
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

class TaskRepository(
    private val taskDao: TaskDao,
    private val microStepDao: MicroStepDao,
) {
    fun observeTodayTasks(): Flow<List<TaskEntity>> = taskDao.observeTodayTasks()

    fun observeTodayTasksWithMicroSteps(): Flow<List<TaskWithMicroSteps>> =
        taskDao.observeTodayTasksWithMicroSteps()

    fun observeInboxTasks(): Flow<List<TaskEntity>> = taskDao.observeInboxTasks()

    fun observeBrainDumpTasks(): Flow<List<TaskEntity>> = taskDao.observeBrainDumpTasks()

    fun observeCompletedTasksForDate(date: LocalDate): Flow<List<TaskEntity>> =
        taskDao.observeCompletedTasksForDate(date)

    fun observeTasksByStatus(status: TaskStatus): Flow<List<TaskEntity>> =
        taskDao.observeTasksByStatus(status)

    fun observeTaskById(taskId: Long): Flow<TaskEntity?> = taskDao.observeTaskById(taskId)

    fun observeTaskWithMicroSteps(taskId: Long): Flow<TaskWithMicroSteps?> =
        taskDao.observeTaskWithMicroSteps(taskId)

    fun observeUnfinishedTasksBefore(today: LocalDate): Flow<List<TaskEntity>> =
        taskDao.observeUnfinishedTasksBefore(today)

    fun observeTodayTaskCount(): Flow<Int> = taskDao.observeTodayTaskCount()

    suspend fun getTodayTaskCountForDate(date: LocalDate): Int =
        taskDao.getTodayTaskCountForDate(date)

    fun observeStepsForTask(taskId: Long): Flow<List<MicroStepEntity>> =
        microStepDao.observeStepsForTask(taskId)

    fun observeNextUndoneStep(taskId: Long): Flow<MicroStepEntity?> =
        microStepDao.observeNextUndoneStep(taskId)

    suspend fun insertTask(task: TaskEntity): Long = taskDao.insertTask(task)

    suspend fun updateTask(task: TaskEntity) = taskDao.updateTask(task)

    suspend fun deleteTask(task: TaskEntity) = taskDao.deleteTask(task)

    /**
     * Promotes a task into TODAY only if the strict Tunnel View ceiling (MAX_DAILY_PRIORITIES = 3)
     * has not been reached. Returns true if promoted, false if the ceiling is already full.
     */
    suspend fun promoteTaskToToday(taskId: Long, today: LocalDate = LocalDate.now()): Boolean {
        val currentCount = taskDao.getTodayTaskCount()
        if (currentCount >= MAX_DAILY_PRIORITIES) {
            return false
        }
        taskDao.updateTaskStatus(taskId = taskId, status = TaskStatus.TODAY, scheduledDate = today)
        taskDao.updatePriorityOrder(taskId = taskId, priorityOrder = currentCount)
        return true
    }

    /**
     * Atomically swaps an existing TODAY priority back to INBOX and promotes [taskToPromoteId]
     * into its slot, keeping the active TODAY ceiling strictly <= MAX_DAILY_PRIORITIES.
     */
    suspend fun swapTodayTask(
        taskToDemoteId: Long,
        taskToPromoteId: Long,
        today: LocalDate = LocalDate.now(),
    ) {
        taskDao.swapTodayTask(
            taskToDemoteId = taskToDemoteId,
            taskToPromoteId = taskToPromoteId,
            today = today,
        )
    }

    suspend fun keepTaskForLater(taskId: Long) {
        taskDao.updateTaskStatus(
            taskId = taskId,
            status = TaskStatus.ARCHIVED,
            scheduledDate = null,
        )
    }

    suspend fun completeTask(taskId: Long, today: LocalDate = LocalDate.now()) {
        taskDao.updateTaskStatus(
            taskId = taskId,
            status = TaskStatus.DONE,
            scheduledDate = today,
        )
    }

    suspend fun updateTaskStatus(
        taskId: Long,
        status: TaskStatus,
        scheduledDate: LocalDate? = null,
    ) = taskDao.updateTaskStatus(taskId, status, scheduledDate)

    suspend fun getTaskById(taskId: Long): TaskEntity? = taskDao.getTaskById(taskId)

    suspend fun getMicroStepById(stepId: Long): MicroStepEntity? =
        microStepDao.getStepById(stepId)

    suspend fun getStepsForTask(taskId: Long): List<MicroStepEntity> =
        microStepDao.getStepsForTask(taskId)

    suspend fun insertMicroStep(step: MicroStepEntity): Long = microStepDao.insertStep(step)

    suspend fun insertMicroSteps(steps: List<MicroStepEntity>): List<Long> =
        microStepDao.insertSteps(steps)

    suspend fun replaceMicroSteps(taskId: Long, steps: List<MicroStepEntity>): List<Long> =
        microStepDao.replaceStepsForTask(taskId, steps)

    suspend fun reorderMicroSteps(reorderedSteps: List<MicroStepEntity>) {
        val normalized = reorderedSteps.mapIndexed { index, step ->
            step.copy(stepOrder = index)
        }
        microStepDao.updateSteps(normalized)
    }

    suspend fun setMicroStepDone(stepId: Long, isDone: Boolean) =
        microStepDao.setStepDone(stepId, isDone)

    suspend fun deleteMicroStep(step: MicroStepEntity) {
        microStepDao.deleteStep(step)
        val remaining = microStepDao.getStepsForTask(step.taskId)
        if (remaining.isNotEmpty()) {
            reorderMicroSteps(remaining)
        }
    }

    companion object {
        const val MAX_DAILY_PRIORITIES = 3
    }
}
