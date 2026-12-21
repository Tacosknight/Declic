package com.declic.app.ui.morningreset

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.declic.app.data.local.entity.TaskEntity
import com.declic.app.di.AppContainer
import com.declic.app.domain.KeepForTodayResult
import com.declic.app.domain.MorningResetUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class MorningResetUiState(
    val pendingTasks: List<TaskEntity> = emptyList(),
    val initialTotalCount: Int = 0,
    val resolvedCount: Int = 0,
    val limitNotice: String? = null,
    val isComplete: Boolean = false,
) {
    val currentTask: TaskEntity?
        get() = pendingTasks.firstOrNull()

    val currentStepNumber: Int
        get() = if (initialTotalCount == 0) 0 else (resolvedCount + 1).coerceAtMost(initialTotalCount)
}

class MorningResetViewModel(
    private val morningResetUseCase: MorningResetUseCase,
) : ViewModel() {

    private var capturedInitialCount: Int = 0
    private val resolvedCount = MutableStateFlow(0)
    private val limitNotice = MutableStateFlow<String?>(null)
    private val hasLoadedOnce = MutableStateFlow(false)

    val uiState: StateFlow<MorningResetUiState> = combine(
        morningResetUseCase.observePendingResetTasks(),
        resolvedCount,
        limitNotice,
    ) { pending, resolved, notice ->
        if (!hasLoadedOnce.value && pending.isNotEmpty()) {
            capturedInitialCount = pending.size
            hasLoadedOnce.value = true
        } else if (pending.size + resolved > capturedInitialCount) {
            capturedInitialCount = pending.size + resolved
        }

        val finished = pending.isEmpty() && (hasLoadedOnce.value || resolved > 0)

        MorningResetUiState(
            pendingTasks = pending,
            initialTotalCount = capturedInitialCount.coerceAtLeast(pending.size),
            resolvedCount = resolved,
            limitNotice = notice,
            isComplete = finished,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = MorningResetUiState(),
    )

    fun keepCurrentForToday() {
        val current = uiState.value.currentTask ?: return
        limitNotice.value = null
        viewModelScope.launch {
            when (morningResetUseCase.keepForToday(current)) {
                KeepForTodayResult.KEPT -> {
                    resolvedCount.value += 1
                }
                KeepForTodayResult.LIMIT_REACHED -> {
                    limitNotice.value =
                        "Tu as déjà 3 priorités pour aujourd'hui. Glisse celle-ci dans le Vide-tête ou lâche prise."
                }
            }
        }
    }

    fun moveCurrentToBrainDump() {
        val current = uiState.value.currentTask ?: return
        limitNotice.value = null
        viewModelScope.launch {
            morningResetUseCase.moveToBrainDump(current)
            resolvedCount.value += 1
        }
    }

    fun letGoCurrent() {
        val current = uiState.value.currentTask ?: return
        limitNotice.value = null
        viewModelScope.launch {
            morningResetUseCase.letGo(current)
            resolvedCount.value += 1
        }
    }

    fun moveAllToBrainDump() {
        val remaining = uiState.value.pendingTasks
        limitNotice.value = null
        viewModelScope.launch {
            morningResetUseCase.moveAllToBrainDump(remaining)
            resolvedCount.value += remaining.size
            hasLoadedOnce.value = true
        }
    }

    fun clearLimitNotice() {
        limitNotice.value = null
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return MorningResetViewModel(
                        morningResetUseCase = container.morningResetUseCase,
                    ) as T
                }
            }
    }
}
