package com.declic.app.domain

import com.declic.app.data.local.entity.MicroStepEntity
import com.declic.app.data.local.templates.BreakdownTemplate
import com.declic.app.data.local.templates.BreakdownTemplateRepository
import com.declic.app.data.repository.TaskRepository
import java.text.Normalizer
import java.util.Locale

class TaskBreakdownUseCase(
    private val templateRepository: BreakdownTemplateRepository,
    private val taskRepository: TaskRepository,
) {
    fun getAllTemplates(): List<BreakdownTemplate> = templateRepository.getAllTemplates()

    /**
     * Associates matching breakdown templates locally using simple French keyword matching
     * (case-insensitive and accent-insensitive, zero network calls).
     */
    fun suggestTemplates(taskTitle: String): List<BreakdownTemplate> {
        val normalizedTitle = normalize(taskTitle)
        if (normalizedTitle.isBlank()) return emptyList()

        val titleTokens = normalizedTitle.split(" ").filter { it.isNotBlank() }.toSet()

        return templateRepository.getAllTemplates()
            .mapNotNull { template ->
                val score = scoreTemplate(
                    template = template,
                    normalizedTitle = normalizedTitle,
                    titleTokens = titleTokens,
                )
                if (score > 0) template to score else null
            }
            .sortedWith(
                compareByDescending<Pair<BreakdownTemplate, Int>> { it.second }
                    .thenBy { it.first.title }
            )
            .map { it.first }
    }

    /**
     * Applies a template in one click to generate and persist linked [MicroStepEntity] items.
     */
    suspend fun applyTemplate(
        taskId: Long,
        template: BreakdownTemplate,
        replaceExisting: Boolean = false,
    ): List<Long> {
        val startOrder = if (replaceExisting) {
            0
        } else {
            taskRepository.getStepsForTask(taskId).size
        }

        val entities = template.steps.mapIndexed { index, step ->
            MicroStepEntity(
                taskId = taskId,
                title = step.title,
                estimatedMinutes = step.estimatedMinutes.coerceIn(1, 3),
                isDone = false,
                stepOrder = startOrder + index,
            )
        }

        return if (replaceExisting) {
            taskRepository.replaceMicroSteps(taskId, entities)
        } else {
            taskRepository.insertMicroSteps(entities)
        }
    }

    private fun scoreTemplate(
        template: BreakdownTemplate,
        normalizedTitle: String,
        titleTokens: Set<String>,
    ): Int {
        var score = 0
        for (keyword in template.keywords) {
            val normalizedKeyword = normalize(keyword)
            if (normalizedKeyword.isBlank()) continue

            when {
                normalizedKeyword.contains(" ") -> {
                    if (normalizedTitle.contains(normalizedKeyword)) {
                        score += 4
                    }
                }
                titleTokens.contains(normalizedKeyword) -> {
                    score += 3
                }
                normalizedKeyword.length >= 4 && titleTokens.any { token ->
                    token.startsWith(normalizedKeyword) ||
                        (token.length >= 4 && normalizedKeyword.startsWith(token))
                } -> {
                    score += 2
                }
                normalizedKeyword.length >= 4 && normalizedTitle.contains(normalizedKeyword) -> {
                    score += 1
                }
            }
        }
        return score
    }

    internal fun normalize(input: String): String {
        val decomposed = Normalizer.normalize(input.lowercase(Locale.FRANCE), Normalizer.Form.NFD)
        val withoutAccents = COMBINING_DIACRITICS_REGEX.replace(decomposed, "")
        return NON_ALNUM_REGEX.replace(withoutAccents, " ").trim()
    }

    companion object {
        private val COMBINING_DIACRITICS_REGEX = Regex("\\p{InCombiningDiacriticalMarks}+")
        private val NON_ALNUM_REGEX = Regex("[^a-z0-9]+")
    }
}
