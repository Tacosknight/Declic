package com.declic.app.focus

import com.declic.app.data.local.entity.RoutineStepEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class GuidedRoutineState(
    val isActive: Boolean = false,
    val periodLabel: String = "",
    val steps: List<RoutineStepEntity> = emptyList(),
    val currentIndex: Int = 0,
) {
    val totalSteps: Int get() = steps.size
    val currentStep: RoutineStepEntity? get() = steps.getOrNull(currentIndex)
    val nextStep: RoutineStepEntity? get() = steps.getOrNull(currentIndex + 1)
    val hasNextStep: Boolean get() = isActive && currentIndex + 1 < steps.size
}

/**
 * Coordinates multi-step Guided Routine playback across [FocusTimerService] so each step
 * transitions smoothly into the next without cognitive friction.
 */
class GuidedRoutineCoordinator(
    private val serviceController: FocusServiceController,
) {
    private val _state = MutableStateFlow(GuidedRoutineState())
    val state: StateFlow<GuidedRoutineState> = _state.asStateFlow()

    fun startGuidedRoutine(
        periodLabel: String,
        steps: List<RoutineStepEntity>,
    ): Boolean {
        if (steps.isEmpty()) return false

        _state.value = GuidedRoutineState(
            isActive = true,
            periodLabel = periodLabel,
            steps = steps,
            currentIndex = 0,
        )
        launchStep(periodLabel = periodLabel, index = 0, total = steps.size, step = steps[0])
        return true
    }

    /**
     * Advances to the next step in the guided routine if any remains.
     * Returns the newly launched [RoutineStepEntity], or `null` if the routine is finished.
     */
    fun advanceToNextStep(): RoutineStepEntity? {
        val current = _state.value
        if (!current.isActive) return null

        val nextIndex = current.currentIndex + 1
        val nextStep = current.steps.getOrNull(nextIndex)
        if (nextStep == null) {
            clear()
            return null
        }

        _state.value = current.copy(currentIndex = nextIndex)
        launchStep(
            periodLabel = current.periodLabel,
            index = nextIndex,
            total = current.totalSteps,
            step = nextStep,
        )
        return nextStep
    }

    fun clear() {
        _state.value = GuidedRoutineState()
    }

    private fun launchStep(
        periodLabel: String,
        index: Int,
        total: Int,
        step: RoutineStepEntity,
    ) {
        val durationMs = step.estimatedMinutes.coerceIn(1, 60) * 60_000L
        serviceController.start(
            durationMs = durationMs,
            taskTitle = "Routine $periodLabel (${index + 1}/$total)",
            microStepTitle = step.title,
            taskId = null,
            microStepId = null,
            isTwoMinuteMode = false,
        )
    }
}
