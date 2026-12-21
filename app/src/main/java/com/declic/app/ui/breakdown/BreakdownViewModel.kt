package com.declic.app.ui.breakdown

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.declic.app.data.local.entity.MicroStepEntity
import com.declic.app.data.local.entity.TaskEntity
import com.declic.app.data.local.templates.BreakdownTemplate
import com.declic.app.data.repository.TaskRepository
import com.declic.app.di.AppContainer
import com.declic.app.domain.TaskBreakdownUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class BreakdownUiState(
    val task: TaskEntity? = null,
    val microSteps: List<MicroStepEntity> = emptyList(),
    val activeStepIndex: Int? = null,
    val suggestedTemplates: List<BreakdownTemplate> = emptyList(),
    val allTemplates: List<BreakdownTemplate> = emptyList(),
    val newStepTitle: String = "",
    val newStepMinutes: Int = DEFAULT_MICRO_STEP_MINUTES,
    val isTemplateSheetOpen: Boolean = false,
    val feedbackMessage: String? = null,
) {
    val activeStep: MicroStepEntity?
        get() = activeStepIndex?.let { microSteps.getOrNull(it) }

    val allStepsCompleted: Boolean
        get() = microSteps.isNotEmpty() && activeStepIndex == null

    companion object {
        const val DEFAULT_MICRO_STEP_MINUTES = 2
    }
}

class BreakdownViewModel(
    private val taskId: Long,
    private val taskRepository: TaskRepository,
    private val taskBreakdownUseCase: TaskBreakdownUseCase,
) : ViewModel() {

    private val newStepTitle = MutableStateFlow("")
    private val newStepMinutes = MutableStateFlow(BreakdownUiState.DEFAULT_MICRO_STEP_MINUTES)
    private val isTemplateSheetOpen = MutableStateFlow(false)
    private val feedbackMessage = MutableStateFlow<String?>(null)

    private val allTemplates: List<BreakdownTemplate> by lazy {
        taskBreakdownUseCase.getAllTemplates()
    }

    private val localControls = combine(
        newStepTitle,
        newStepMinutes,
        isTemplateSheetOpen,
        feedbackMessage,
    ) { title, minutes, sheetOpen, feedback ->
        LocalControls(
            newStepTitle = title,
            newStepMinutes = minutes,
            isTemplateSheetOpen = sheetOpen,
            feedbackMessage = feedback,
        )
    }

    val uiState: StateFlow<BreakdownUiState> = combine(
        taskRepository.observeTaskById(taskId),
        taskRepository.observeStepsForTask(taskId),
        localControls,
    ) { task, steps, controls ->
        val sortedSteps = steps.sortedWith(
            compareBy<MicroStepEntity> { it.stepOrder }.thenBy { it.id }
        )
        val activeIndex = sortedSteps.indexOfFirst { !it.isDone }.takeIf { it >= 0 }
        val suggestions = task?.let { taskBreakdownUseCase.suggestTemplates(it.title) }.orEmpty()

        BreakdownUiState(
            task = task,
            microSteps = sortedSteps,
            activeStepIndex = activeIndex,
            suggestedTemplates = suggestions,
            allTemplates = allTemplates,
            newStepTitle = controls.newStepTitle,
            newStepMinutes = controls.newStepMinutes,
            isTemplateSheetOpen = controls.isTemplateSheetOpen,
            feedbackMessage = controls.feedbackMessage,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = BreakdownUiState(allTemplates = allTemplates),
    )

    fun onNewStepTitleChanged(title: String) {
        newStepTitle.value = title
    }

    fun onNewStepMinutesChanged(minutes: Int) {
        newStepMinutes.value = minutes.coerceIn(1, 5)
    }

    fun addQuickStep() {
        val cleaned = newStepTitle.value.trim()
        if (cleaned.isEmpty()) return

        val minutes = newStepMinutes.value
        newStepTitle.value = ""

        viewModelScope.launch {
            val currentSteps = taskRepository.getStepsForTask(taskId)
            taskRepository.insertMicroStep(
                MicroStepEntity(
                    taskId = taskId,
                    title = cleaned,
                    estimatedMinutes = minutes,
                    isDone = false,
                    stepOrder = currentSteps.size,
                )
            )
        }
    }

    fun toggleStepDone(step: MicroStepEntity) {
        viewModelScope.launch {
            taskRepository.setMicroStepDone(stepId = step.id, isDone = !step.isDone)
        }
    }

    fun deleteStep(step: MicroStepEntity) {
        viewModelScope.launch {
            taskRepository.deleteMicroStep(step)
        }
    }

    fun moveStepUp(index: Int) {
        if (index <= 0) return
        reorderSteps(fromIndex = index, toIndex = index - 1)
    }

    fun moveStepDown(index: Int) {
        val currentSize = uiState.value.microSteps.size
        if (index < 0 || index >= currentSize - 1) return
        reorderSteps(fromIndex = index, toIndex = index + 1)
    }

    fun reorderSteps(fromIndex: Int, toIndex: Int) {
        val current = uiState.value.microSteps
        if (fromIndex !in current.indices || toIndex !in current.indices || fromIndex == toIndex) {
            return
        }
        val mutable = current.toMutableList()
        val moved = mutable.removeAt(fromIndex)
        mutable.add(toIndex, moved)

        viewModelScope.launch {
            taskRepository.reorderMicroSteps(mutable)
        }
    }

    fun applyTemplate(template: BreakdownTemplate, replaceExisting: Boolean = false) {
        isTemplateSheetOpen.value = false
        viewModelScope.launch {
            taskBreakdownUseCase.applyTemplate(
                taskId = taskId,
                template = template,
                replaceExisting = replaceExisting,
            )
            feedbackMessage.value = "Modèle « ${template.title} » appliqué"
        }
    }

    fun openTemplateSheet() {
        isTemplateSheetOpen.value = true
    }

    fun closeTemplateSheet() {
        isTemplateSheetOpen.value = false
    }

    fun clearFeedbackMessage() {
        feedbackMessage.value = null
    }

    private data class LocalControls(
        val newStepTitle: String,
        val newStepMinutes: Int,
        val isTemplateSheetOpen: Boolean,
        val feedbackMessage: String?,
    )

    companion object {
        const val TWO_MINUTE_START_DURATION = 2

        fun factory(taskId: Long, container: AppContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return BreakdownViewModel(
                        taskId = taskId,
                        taskRepository = container.taskRepository,
                        taskBreakdownUseCase = container.taskBreakdownUseCase,
                    ) as T
                }
            }
    }
}
