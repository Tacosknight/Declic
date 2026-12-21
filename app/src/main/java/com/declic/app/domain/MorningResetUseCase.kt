package com.declic.app.domain

import com.declic.app.data.local.entity.TaskEntity
import com.declic.app.data.local.entity.TaskStatus
import com.declic.app.data.preferences.UserPreferencesRepository
import com.declic.app.data.repository.TaskRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import java.time.Clock
import java.time.LocalDate

sealed interface MorningResetCheckResult {
    data class NeedsReset(
        val pendingTasks: List<TaskEntity>,
        val today: LocalDate,
    ) : MorningResetCheckResult

    data class NoResetNeeded(
        val today: LocalDate,
    ) : MorningResetCheckResult
}

enum class KeepForTodayResult {
    KEPT,
    LIMIT_REACHED,
}

/**
 * Zero-Debt ("Zéro Dette") day-change engine.
 * Never marks tasks as overdue in red; instead triggers the benevolent Morning Reset flow
 * whenever unfinished TODAY tasks remain from a previous day.
 */
class MorningResetUseCase(
    private val taskRepository: TaskRepository,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val clock: Clock = Clock.systemDefaultZone(),
) {
    fun currentDate(): LocalDate = LocalDate.now(clock)

    fun observePendingResetTasks(): Flow<List<TaskEntity>> =
        taskRepository.observeUnfinishedTasksBefore(currentDate())

    suspend fun checkDayTransition(): MorningResetCheckResult {
        val today = currentDate()
        val todayIso = today.toString()
        val lastOpenedDate = userPreferencesRepository.userPreferences.first().lastOpenedDate

        // Normalize any legacy TODAY task with null scheduledDate when the day changed
        if (lastOpenedDate.isNotBlank() && lastOpenedDate != todayIso) {
            val legacyUnscheduled = taskRepository.observeTodayTasks().first()
                .filter { it.scheduledDate == null }
            val previousDay = runCatching { LocalDate.parse(lastOpenedDate) }
                .getOrDefault(today.minusDays(1))
            legacyUnscheduled.forEach { task ->
                taskRepository.updateTaskStatus(
                    taskId = task.id,
                    status = TaskStatus.TODAY,
                    scheduledDate = previousDay,
                )
            }
        }

        val pendingFromPreviousDays = taskRepository.observeUnfinishedTasksBefore(today).first()

        return if (pendingFromPreviousDays.isNotEmpty()) {
            MorningResetCheckResult.NeedsReset(
                pendingTasks = pendingFromPreviousDays,
                today = today,
            )
        } else {
            if (lastOpenedDate != todayIso) {
                userPreferencesRepository.setLastOpenedDate(todayIso)
            }
            MorningResetCheckResult.NoResetNeeded(today = today)
        }
    }

    /**
     * "On tente aujourd'hui" -> moves task to today's date within the strict ceiling of 3.
     */
    suspend fun keepForToday(task: TaskEntity): KeepForTodayResult {
        val today = currentDate()
        val alreadyForToday = taskRepository.getTodayTaskCountForDate(today)
        if (alreadyForToday >= TaskRepository.MAX_DAILY_PRIORITIES) {
            return KeepForTodayResult.LIMIT_REACHED
        }
        taskRepository.updateTaskStatus(
            taskId = task.id,
            status = TaskStatus.TODAY,
            scheduledDate = today,
        )
        finalizeIfNoPendingTasksRemain(today)
        return KeepForTodayResult.KEPT
    }

    /**
     * "Dans le Vide-tête" -> returns task calmly to INBOX with zero guilt.
     */
    suspend fun moveToBrainDump(task: TaskEntity) {
        val today = currentDate()
        taskRepository.updateTaskStatus(
            taskId = task.id,
            status = TaskStatus.INBOX,
            scheduledDate = null,
        )
        finalizeIfNoPendingTasksRemain(today)
    }

    /**
     * "On lâche prise" -> archives task without ever incrementing any failure metric.
     */
    suspend fun letGo(task: TaskEntity) {
        val today = currentDate()
        taskRepository.updateTaskStatus(
            taskId = task.id,
            status = TaskStatus.ARCHIVED,
            scheduledDate = null,
        )
        finalizeIfNoPendingTasksRemain(today)
    }

    /**
     * Escape hatch: "Tout remettre dans le Vide-tête" in one tap.
     */
    suspend fun moveAllToBrainDump(tasks: List<TaskEntity>) {
        val today = currentDate()
        tasks.forEach { task ->
            taskRepository.updateTaskStatus(
                taskId = task.id,
                status = TaskStatus.INBOX,
                scheduledDate = null,
            )
        }
        userPreferencesRepository.setLastOpenedDate(today.toString())
    }

    suspend fun markResetCompleted() {
        userPreferencesRepository.setLastOpenedDate(currentDate().toString())
    }

    private suspend fun finalizeIfNoPendingTasksRemain(today: LocalDate) {
        val remaining = taskRepository.observeUnfinishedTasksBefore(today).first()
        if (remaining.isEmpty()) {
            userPreferencesRepository.setLastOpenedDate(today.toString())
        }
    }
}
