package com.declic.app.ui.today

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.declic.app.data.local.entity.EnergyLevel
import com.declic.app.data.local.entity.TaskEntity
import com.declic.app.data.preferences.UserPreferencesRepository
import com.declic.app.data.repository.TaskRepository
import com.declic.app.di.AppContainer
import com.declic.app.domain.DayTimelineCalculator
import com.declic.app.domain.DayTimelineState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime

data class TodayUiState(
    val heroTask: TaskEntity? = null,
    val secondaryTasks: List<TaskEntity> = emptyList(),
    val completedTodayTasks: List<TaskEntity> = emptyList(),
    val energyLevel: EnergyLevel = EnergyLevel.NORMAL,
    val totalVictoriesCount: Int = 0,
    val dayTimeline: DayTimelineState = DayTimelineCalculator.calculate(LocalTime.now()),
) {
    val activeTaskCount: Int
        get() = (if (heroTask != null) 1 else 0) + secondaryTasks.size
}

class TodayViewModel(
    private val taskRepository: TaskRepository,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val todayProvider: () -> LocalDate = { LocalDate.now() },
    timeFlow: Flow<LocalTime> = defaultTimeTickerFlow(),
) : ViewModel() {

    val uiState: StateFlow<TodayUiState> = combine(
        taskRepository.observeTodayTasks(),
        taskRepository.observeCompletedTasksForDate(todayProvider()),
        userPreferencesRepository.userPreferences,
        timeFlow,
    ) { todayTasks, completedToday, prefs, currentTime ->
        val cappedActive = todayTasks.take(TaskRepository.MAX_DAILY_PRIORITIES)
        val heroTask = cappedActive.firstOrNull()
        val secondaryTasks = cappedActive.drop(1)

        TodayUiState(
            heroTask = heroTask,
            secondaryTasks = secondaryTasks,
            completedTodayTasks = completedToday,
            energyLevel = prefs.currentEnergyLevel,
            totalVictoriesCount = prefs.totalVictoriesCount,
            dayTimeline = DayTimelineCalculator.calculate(
                currentTime = currentTime,
                dayStartHour = prefs.dayStartHour,
                dayEndHour = prefs.dayEndHour,
            ),
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = TodayUiState(),
    )

    fun setEnergyLevel(energyLevel: EnergyLevel) {
        viewModelScope.launch {
            userPreferencesRepository.setEnergyLevel(energyLevel)
        }
    }

    fun completeTask(task: TaskEntity) {
        viewModelScope.launch {
            taskRepository.completeTask(taskId = task.id, today = todayProvider())
            userPreferencesRepository.incrementVictories()
        }
    }

    companion object {
        private const val TIME_REFRESH_INTERVAL_MS = 30_000L

        fun defaultTimeTickerFlow(): Flow<LocalTime> = flow {
            while (true) {
                emit(LocalTime.now())
                delay(TIME_REFRESH_INTERVAL_MS)
            }
        }

        fun factory(container: AppContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return TodayViewModel(
                        taskRepository = container.taskRepository,
                        userPreferencesRepository = container.userPreferencesRepository,
                    ) as T
                }
            }
    }
}
