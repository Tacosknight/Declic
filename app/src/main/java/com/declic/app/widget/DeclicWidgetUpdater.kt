package com.declic.app.widget

import android.content.Context
import androidx.glance.appwidget.updateAll
import com.declic.app.data.repository.RoutineRepository
import com.declic.app.data.repository.TaskRepository
import com.declic.app.focus.FocusTimerEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.time.LocalDate

/**
 * Centralized, leak-free Glance widget updater.
 * Always operates on [Context.getApplicationContext] and deduplicates rapid timer/Room emissions.
 */
object DeclicWidgetUpdater {

    suspend fun updateAllWidgets(context: Context) {
        val appContext = context.applicationContext
        runCatching { CurrentFocusWidget().updateAll(appContext) }
        runCatching { QuickDumpWidget().updateAll(appContext) }
    }
}

/**
 * Application-scoped observer that keeps Glance widgets synchronized with Room changes
 * and FocusTimerEngine state changes without holding any Activity or View references.
 */
class WidgetSyncCoordinator(
    private val taskRepository: TaskRepository,
    private val routineRepository: RoutineRepository,
    private val focusTimerEngine: FocusTimerEngine,
    private val onRefreshWidgets: suspend () -> Unit,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
) {
    private var started = false
    private val jobs = mutableListOf<Job>()

    @Synchronized
    fun start() {
        if (started) return
        started = true

        jobs += scope.launch {
            taskRepository.observeTodayTasks()
                .map { tasks -> tasks.firstOrNull()?.let { Triple(it.id, it.title, it.estimatedMinutes) } }
                .distinctUntilChanged()
                .collect { onRefreshWidgets() }
        }

        jobs += scope.launch {
            focusTimerEngine.state
                .map { state ->
                    // Throttle to whole-second display changes & state transitions
                    listOf(
                        state.isRunning,
                        state.isCompleted,
                        state.formattedRemaining,
                        state.displayHeadline,
                    )
                }
                .distinctUntilChanged()
                .collect { onRefreshWidgets() }
        }

        jobs += scope.launch {
            routineRepository.observeMedicationLogsForDate(LocalDate.now().toString())
                .map { logs -> logs.map { it.routineStepId to it.takenAtTimestamp } }
                .distinctUntilChanged()
                .collect { onRefreshWidgets() }
        }
    }

    @Synchronized
    fun stop() {
        jobs.forEach { it.cancel() }
        jobs.clear()
        started = false
    }
}
