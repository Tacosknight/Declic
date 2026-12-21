package com.declic.app.ui.braindump

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.declic.app.data.local.entity.TaskEntity
import com.declic.app.data.local.entity.TaskStatus
import com.declic.app.data.repository.TaskRepository
import com.declic.app.di.AppContainer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

enum class BrainDumpFilter(val label: String) {
    ALL("Tout"),
    TO_TRIAGE("À trier"),
    LATER("Plus tard"),
}

data class BrainDumpUiState(
    val captureText: String = "",
    val selectedFilter: BrainDumpFilter = BrainDumpFilter.ALL,
    val filteredTasks: List<TaskEntity> = emptyList(),
    val allCount: Int = 0,
    val toTriageCount: Int = 0,
    val laterCount: Int = 0,
    val todayTasks: List<TaskEntity> = emptyList(),
    val pendingSwapCandidate: TaskEntity? = null,
    val voiceFeedbackMessage: String? = null,
    val confirmationMessage: String? = null,
)

class BrainDumpViewModel(
    private val taskRepository: TaskRepository,
    private val todayProvider: () -> LocalDate = { LocalDate.now() },
) : ViewModel() {

    private val captureText = MutableStateFlow("")
    private val selectedFilter = MutableStateFlow(BrainDumpFilter.ALL)
    private val pendingSwapCandidate = MutableStateFlow<TaskEntity?>(null)
    private val voiceFeedbackMessage = MutableStateFlow<String?>(null)
    private val confirmationMessage = MutableStateFlow<String?>(null)

    private val localControlState = combine(
        captureText,
        selectedFilter,
        pendingSwapCandidate,
        voiceFeedbackMessage,
        confirmationMessage,
    ) { text, filter, candidate, voiceMsg, confirmMsg ->
        LocalControlState(
            captureText = text,
            selectedFilter = filter,
            pendingSwapCandidate = candidate,
            voiceFeedbackMessage = voiceMsg,
            confirmationMessage = confirmMsg,
        )
    }

    val uiState: StateFlow<BrainDumpUiState> = combine(
        taskRepository.observeBrainDumpTasks(),
        taskRepository.observeTodayTasks(),
        localControlState,
    ) { brainDumpTasks, todayTasks, controls ->
        val toTriage = brainDumpTasks.filter { it.status == TaskStatus.INBOX }
        val later = brainDumpTasks.filter { it.status == TaskStatus.ARCHIVED }
        val filtered = when (controls.selectedFilter) {
            BrainDumpFilter.ALL -> brainDumpTasks
            BrainDumpFilter.TO_TRIAGE -> toTriage
            BrainDumpFilter.LATER -> later
        }

        BrainDumpUiState(
            captureText = controls.captureText,
            selectedFilter = controls.selectedFilter,
            filteredTasks = filtered,
            allCount = brainDumpTasks.size,
            toTriageCount = toTriage.size,
            laterCount = later.size,
            todayTasks = todayTasks.take(TaskRepository.MAX_DAILY_PRIORITIES),
            pendingSwapCandidate = controls.pendingSwapCandidate,
            voiceFeedbackMessage = controls.voiceFeedbackMessage,
            confirmationMessage = controls.confirmationMessage,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = BrainDumpUiState(),
    )

    fun onCaptureTextChanged(text: String) {
        captureText.value = text
    }

    /**
     * One-click quick capture with zero required extra fields.
     */
    fun captureQuickThought() {
        val cleaned = captureText.value.trim()
        if (cleaned.isEmpty()) return

        captureText.value = ""
        voiceFeedbackMessage.value = null

        viewModelScope.launch {
            taskRepository.insertTask(
                TaskEntity(
                    title = cleaned,
                    status = TaskStatus.INBOX,
                )
            )
        }
    }

    fun onVoiceTranscriptionReceived(transcription: String) {
        val cleaned = transcription.trim()
        if (cleaned.isEmpty()) return

        voiceFeedbackMessage.value = null
        val existing = captureText.value.trim()
        captureText.value = if (existing.isEmpty()) cleaned else "$existing $cleaned"
    }

    fun onVoiceFallbackMessage(message: String) {
        voiceFeedbackMessage.value = message
    }

    fun clearVoiceFeedback() {
        voiceFeedbackMessage.value = null
    }

    fun clearConfirmationMessage() {
        confirmationMessage.value = null
    }

    fun selectFilter(filter: BrainDumpFilter) {
        selectedFilter.value = filter
    }

    fun requestPromoteToToday(task: TaskEntity) {
        viewModelScope.launch {
            val promoted = taskRepository.promoteTaskToToday(
                taskId = task.id,
                today = todayProvider(),
            )
            if (promoted) {
                confirmationMessage.value = "« ${task.title} » ajoutée à Aujourd'hui"
            } else {
                pendingSwapCandidate.value = task
            }
        }
    }

    fun swapWithExistingTodayTask(existingTodayTask: TaskEntity) {
        val candidate = pendingSwapCandidate.value ?: return
        pendingSwapCandidate.value = null
        viewModelScope.launch {
            taskRepository.swapTodayTask(
                taskToDemoteId = existingTodayTask.id,
                taskToPromoteId = candidate.id,
                today = todayProvider(),
            )
            confirmationMessage.value =
                "Échange fait : « ${candidate.title} » passe dans Aujourd'hui"
        }
    }

    fun keepCandidateWarmInBrainDump() {
        val candidate = pendingSwapCandidate.value ?: return
        pendingSwapCandidate.value = null
        viewModelScope.launch {
            taskRepository.keepTaskForLater(candidate.id)
            confirmationMessage.value = "Gardée au chaud dans « Plus tard »"
        }
    }

    fun dismissTunnelLimitSheet() {
        pendingSwapCandidate.value = null
    }

    fun deleteTask(task: TaskEntity) {
        viewModelScope.launch {
            taskRepository.deleteTask(task)
        }
    }

    private data class LocalControlState(
        val captureText: String,
        val selectedFilter: BrainDumpFilter,
        val pendingSwapCandidate: TaskEntity?,
        val voiceFeedbackMessage: String?,
        val confirmationMessage: String?,
    )

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return BrainDumpViewModel(
                        taskRepository = container.taskRepository,
                    ) as T
                }
            }
    }
}
