package com.declic.app.ui.routines

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.declic.app.data.local.RoutineSeeder
import com.declic.app.data.local.entity.EnergyLevel
import com.declic.app.data.local.entity.RoutinePeriod
import com.declic.app.data.local.entity.RoutineStepEntity
import com.declic.app.data.preferences.UserPreferencesRepository
import com.declic.app.data.repository.RoutineRepository
import com.declic.app.di.AppContainer
import com.declic.app.focus.GuidedRoutineCoordinator
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

data class RoutineStepItemUi(
    val step: RoutineStepEntity,
    val isDoneToday: Boolean,
    val medicationTakenTimeFormatted: String? = null,
)

data class RoutinesUiState(
    val selectedPeriod: RoutinePeriod = RoutinePeriod.MORNING,
    val energyLevel: EnergyLevel = EnergyLevel.NORMAL,
    val totalVictoriesCount: Int = 0,
    val visibleSteps: List<RoutineStepItemUi> = emptyList(),
    val minutesByEnergyLevel: Map<EnergyLevel, Int> = emptyMap(),
    val isEditMode: Boolean = false,
)

@OptIn(ExperimentalCoroutinesApi::class)
class RoutinesViewModel(
    private val routineRepository: RoutineRepository,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val guidedRoutineCoordinator: GuidedRoutineCoordinator,
    private val clock: Clock = Clock.systemDefaultZone(),
) : ViewModel() {

    private val selectedPeriod = MutableStateFlow(RoutinePeriod.MORNING)
    private val completedRegularStepIds = MutableStateFlow<Set<Long>>(emptySet())
    private val isEditMode = MutableStateFlow(false)

    private val todayDateString: String
        get() = LocalDate.now(clock).toString()

    private val periodStepsFlow = selectedPeriod.flatMapLatest { period ->
        routineRepository.observeStepsByPeriod(period)
    }

    init {
        viewModelScope.launch {
            RoutineSeeder.seedIfEmpty(routineRepository)
        }
    }

    val uiState: StateFlow<RoutinesUiState> = combine(
        selectedPeriod,
        periodStepsFlow,
        routineRepository.observeMedicationLogsForDate(todayDateString),
        userPreferencesRepository.userPreferences,
        combine(completedRegularStepIds, isEditMode) { doneIds, edit -> doneIds to edit },
    ) { period, allStepsForPeriod, medLogsToday, prefs, localPair ->
        val (doneRegularIds, editing) = localPair
        val energy = prefs.currentEnergyLevel
        val logsByStepId = medLogsToday.associateBy { it.routineStepId }

        val minutesByLevel = EnergyLevel.entries.associateWith { level ->
            allStepsForPeriod
                .filter { it.energyLevel.rank <= level.rank }
                .sumOf { it.estimatedMinutes }
        }

        val sortedVisible = allStepsForPeriod
            .filter { it.energyLevel.rank <= energy.rank }
            .sortedWith(compareBy<RoutineStepEntity> { it.stepOrder }.thenBy { it.id })
            .map { step ->
                val medLog = logsByStepId[step.id]
                val isDone = if (step.isMedicationReminder) {
                    medLog != null
                } else {
                    step.id in doneRegularIds
                }
                val takenFormatted = medLog?.let { log ->
                    formatTimestampToHourMinute(log.takenAtTimestamp)
                }
                RoutineStepItemUi(
                    step = step,
                    isDoneToday = isDone,
                    medicationTakenTimeFormatted = takenFormatted,
                )
            }

        RoutinesUiState(
            selectedPeriod = period,
            energyLevel = energy,
            totalVictoriesCount = prefs.totalVictoriesCount,
            visibleSteps = sortedVisible,
            minutesByEnergyLevel = minutesByLevel,
            isEditMode = editing,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = RoutinesUiState(),
    )

    fun selectPeriod(period: RoutinePeriod) {
        selectedPeriod.value = period
    }

    fun selectEnergyLevel(level: EnergyLevel) {
        viewModelScope.launch {
            userPreferencesRepository.setEnergyLevel(level)
        }
    }

    fun toggleEditMode() {
        isEditMode.value = !isEditMode.value
    }

    fun toggleStepChecked(item: RoutineStepItemUi) {
        val step = item.step
        viewModelScope.launch {
            if (step.isMedicationReminder) {
                if (item.isDoneToday) {
                    routineRepository.removeMedicationLog(
                        routineStepId = step.id,
                        dateString = todayDateString,
                    )
                } else {
                    routineRepository.logMedicationTaken(
                        routineStepId = step.id,
                        dateString = todayDateString,
                        takenAtTimestamp = clock.millis(),
                    )
                    userPreferencesRepository.incrementVictories()
                }
            } else {
                val current = completedRegularStepIds.value
                if (step.id in current) {
                    completedRegularStepIds.value = current - step.id
                } else {
                    completedRegularStepIds.value = current + step.id
                    userPreferencesRepository.incrementVictories()
                }
            }
        }
    }

    fun saveStep(
        existingStep: RoutineStepEntity?,
        title: String,
        estimatedMinutes: Int,
        energyLevel: EnergyLevel,
        isMedicationReminder: Boolean,
        reminderTime: String?,
    ) {
        val cleanedTitle = title.trim()
        if (cleanedTitle.isEmpty()) return

        val safeMinutes = estimatedMinutes.coerceIn(1, 60)
        val cleanedReminder = reminderTime?.trim()?.takeIf { it.isNotEmpty() && isMedicationReminder }

        viewModelScope.launch {
            if (existingStep == null) {
                val nextOrder = uiState.value.visibleSteps.size
                routineRepository.insertStep(
                    RoutineStepEntity(
                        period = selectedPeriod.value,
                        energyLevel = energyLevel,
                        title = cleanedTitle,
                        estimatedMinutes = safeMinutes,
                        isMedicationReminder = isMedicationReminder,
                        reminderTime = cleanedReminder,
                        stepOrder = nextOrder,
                    )
                )
            } else {
                routineRepository.updateStep(
                    existingStep.copy(
                        title = cleanedTitle,
                        estimatedMinutes = safeMinutes,
                        energyLevel = energyLevel,
                        isMedicationReminder = isMedicationReminder,
                        reminderTime = cleanedReminder,
                    )
                )
            }
        }
    }

    fun deleteStep(step: RoutineStepEntity) {
        viewModelScope.launch {
            routineRepository.deleteStep(step)
        }
    }

    fun moveStepUp(index: Int) {
        val current = uiState.value.visibleSteps.map { it.step }
        if (index <= 0 || index >= current.size) return
        val mutable = current.toMutableList()
        val moved = mutable.removeAt(index)
        mutable.add(index - 1, moved)
        viewModelScope.launch {
            routineRepository.reorderSteps(mutable)
        }
    }

    fun moveStepDown(index: Int) {
        val current = uiState.value.visibleSteps.map { it.step }
        if (index < 0 || index >= current.size - 1) return
        val mutable = current.toMutableList()
        val moved = mutable.removeAt(index)
        mutable.add(index + 1, moved)
        viewModelScope.launch {
            routineRepository.reorderSteps(mutable)
        }
    }

    /**
     * Launches the active routine sequentially in [FocusTimerService] via [GuidedRoutineCoordinator].
     */
    fun startGuidedRoutine(): Boolean {
        val state = uiState.value
        val remainingSteps = state.visibleSteps
            .filterNot { it.isDoneToday }
            .map { it.step }
        val stepsToRun = remainingSteps.ifEmpty { state.visibleSteps.map { it.step } }
        if (stepsToRun.isEmpty()) return false

        val periodLabel = when (state.selectedPeriod) {
            RoutinePeriod.MORNING -> "Matin"
            RoutinePeriod.EVENING -> "Soir"
            RoutinePeriod.DEPARTURE -> "Départ"
        }
        return guidedRoutineCoordinator.startGuidedRoutine(
            periodLabel = periodLabel,
            steps = stepsToRun,
        )
    }

    private fun formatTimestampToHourMinute(timestampMs: Long): String {
        val zoned = Instant.ofEpochMilli(timestampMs).atZone(clock.zone)
        return TIME_FORMATTER.format(zoned)
    }

    companion object {
        private val TIME_FORMATTER: DateTimeFormatter =
            DateTimeFormatter.ofPattern("HH:mm", Locale.FRANCE)

        fun factory(container: AppContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return RoutinesViewModel(
                        routineRepository = container.routineRepository,
                        userPreferencesRepository = container.userPreferencesRepository,
                        guidedRoutineCoordinator = container.guidedRoutineCoordinator,
                    ) as T
                }
            }
    }
}
