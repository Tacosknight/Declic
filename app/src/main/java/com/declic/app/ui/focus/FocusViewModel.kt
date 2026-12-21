package com.declic.app.ui.focus

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.declic.app.data.preferences.UserPreferencesRepository
import com.declic.app.data.repository.TaskRepository
import com.declic.app.di.AppContainer
import com.declic.app.focus.FocusServiceController
import com.declic.app.focus.FocusTimerEngine
import com.declic.app.focus.FocusTimerState
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class FocusUiState(
    val timerState: FocusTimerState = FocusTimerState(),
    val brownNoiseEnabled: Boolean = false,
)

class FocusViewModel(
    private val timerEngine: FocusTimerEngine,
    private val serviceController: FocusServiceController,
    private val taskRepository: TaskRepository,
    private val userPreferencesRepository: UserPreferencesRepository,
) : ViewModel() {

    private var lastAppliedNavKey: String? = null

    val uiState: StateFlow<FocusUiState> = combine(
        timerEngine.state,
        userPreferencesRepository.userPreferences,
    ) { timerState, prefs ->
        FocusUiState(
            timerState = timerState,
            brownNoiseEnabled = prefs.brownNoiseEnabled,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = FocusUiState(timerState = timerEngine.state.value),
    )

    /**
     * Initializes or launches the Focus session from navigation parameters
     * (for example, "Essayer juste 2 minutes" from the Breakdown screen).
     */
    fun applyNavigationParams(
        initialDurationMinutes: Int?,
        microStepId: Long?,
    ) {
        val navKey = "${initialDurationMinutes ?: "none"}_${microStepId ?: "none"}"
        if (lastAppliedNavKey == navKey) return
        lastAppliedNavKey = navKey

        viewModelScope.launch {
            val currentTimer = timerEngine.state.value

            if (initialDurationMinutes != null || microStepId != null) {
                val microStep = microStepId?.let { taskRepository.getMicroStepById(it) }
                val parentTask = microStep?.let { taskRepository.getTaskById(it.taskId) }
                    ?: taskRepository.observeTodayTasks().first().firstOrNull()

                val durationMs = ((initialDurationMinutes ?: parentTask?.estimatedMinutes ?: 10)
                    .coerceIn(1, 120)) * 60_000L
                val isTwoMinute = initialDurationMinutes == 2

                serviceController.start(
                    durationMs = durationMs,
                    taskTitle = parentTask?.title ?: "Session Focus",
                    microStepTitle = microStep?.title,
                    taskId = parentTask?.id,
                    microStepId = microStep?.id,
                    isTwoMinuteMode = isTwoMinute,
                )
            } else if (!currentTimer.hasStarted && currentTimer.taskTitle.isBlank()) {
                val heroTask = taskRepository.observeTodayTasks().first().firstOrNull()
                if (heroTask != null) {
                    val nextStep = taskRepository.observeNextUndoneStep(heroTask.id).first()
                    timerEngine.configureSession(
                        durationMs = (heroTask.estimatedMinutes.coerceIn(1, 120)) * 60_000L,
                        taskTitle = heroTask.title,
                        microStepTitle = nextStep?.title,
                        taskId = heroTask.id,
                        microStepId = nextStep?.id,
                        isTwoMinuteMode = false,
                    )
                }
            }
        }
    }

    fun toggleStartPause() {
        val current = timerEngine.state.value
        when {
            current.isRunning -> serviceController.pause()
            current.hasStarted && !current.isCompleted -> serviceController.resume()
            else -> serviceController.start()
        }
    }

    fun adjustMinutes(deltaMinutes: Int) {
        serviceController.adjustTime(deltaMinutes * 60_000L)
    }

    fun setTwoMinutes() {
        serviceController.setTwoMinutes(autoStart = true)
    }

    fun toggleBrownNoise() {
        val nextEnabled = !uiState.value.brownNoiseEnabled
        viewModelScope.launch {
            userPreferencesRepository.setBrownNoiseEnabled(nextEnabled)
        }
        serviceController.setBrownNoiseEnabled(nextEnabled)
    }

    fun completeCurrentStep() {
        serviceController.completeStep()
    }

    fun continueForFiveMoreMinutes() {
        val current = timerEngine.state.value
        serviceController.start(
            durationMs = FocusTimerState.FIVE_MINUTES_MS,
            taskTitle = current.taskTitle,
            microStepTitle = current.microStepTitle,
            taskId = current.taskId,
            microStepId = current.microStepId,
            isTwoMinuteMode = false,
        )
    }

    fun stopAndReset() {
        serviceController.stop()
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return FocusViewModel(
                        timerEngine = container.focusTimerEngine,
                        serviceController = container.focusServiceController,
                        taskRepository = container.taskRepository,
                        userPreferencesRepository = container.userPreferencesRepository,
                    ) as T
                }
            }
    }
}
