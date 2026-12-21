package com.declic.app.domain

import com.declic.app.data.local.entity.TaskEntity
import com.declic.app.data.local.templates.LocalBreakdownTemplateRepository
import com.declic.app.data.repository.TaskRepository
import com.declic.app.testing.FakeMicroStepDao
import com.declic.app.testing.FakeTaskDao
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class TaskBreakdownUseCaseTest {

    private fun loadRealAssetRepository(): LocalBreakdownTemplateRepository {
        val assetFile = listOf(
            File("src/main/assets/breakdown_templates.json"),
            File("app/src/main/assets/breakdown_templates.json"),
        ).first { it.exists() }
        return LocalBreakdownTemplateRepository { assetFile.readText(Charsets.UTF_8) }
    }

    @Test
    fun assetJsonLoadsFifteenValidTemplatesWithOneToThreeMinuteSteps() {
        val repository = loadRealAssetRepository()
        val templates = repository.getAllTemplates()

        assertEquals(15, templates.size)
        assertEquals(15, templates.map { it.id }.distinct().size)

        templates.forEach { template ->
            assertTrue("Title blank for ${template.id}", template.title.isNotBlank())
            assertTrue("Keywords empty for ${template.id}", template.keywords.isNotEmpty())
            assertTrue("Steps empty for ${template.id}", template.steps.size >= 3)
            template.steps.forEach { step ->
                assertTrue("Step title blank in ${template.id}", step.title.isNotBlank())
                assertTrue(
                    "Step duration ${step.estimatedMinutes} out of 1..3 in ${template.id}",
                    step.estimatedMinutes in 1..3,
                )
            }
        }
    }

    @Test
    fun suggestsTemplatesByFrenchKeywordsIncludingAccents() {
        val taskRepo = TaskRepository(FakeTaskDao(), FakeMicroStepDao())
        val useCase = TaskBreakdownUseCase(loadRealAssetRepository(), taskRepo)

        assertEquals(
            "ranger_cuisine",
            useCase.suggestTemplates("Faire la vaisselle dans la cuisine").first().id,
        )
        assertEquals(
            "payer_facture",
            useCase.suggestTemplates("Déclarer mes impôts ce soir").first().id,
        )
        assertEquals(
            "payer_facture",
            useCase.suggestTemplates("Payer les impots").first().id,
        )
        assertEquals(
            "rdv_medical",
            useCase.suggestTemplates("Appeler le médecin pour un rdv").first().id,
        )
        assertEquals(
            "email_administratif",
            useCase.suggestTemplates("Envoyer un mail à la mairie").first().id,
        )
        assertEquals(
            "faire_lessive",
            useCase.suggestTemplates("Lancer une machine de linge").first().id,
        )
        assertEquals(
            "douche_survie",
            useCase.suggestTemplates("Prendre une douche rapide").first().id,
        )
        assertTrue(useCase.suggestTemplates("Zzz xyz inconnu").isEmpty())
    }

    @Test
    fun applyTemplatePersistsLinkedMicroStepsInOrderAndSupportsReplace() = runTest {
        val taskRepo = TaskRepository(FakeTaskDao(), FakeMicroStepDao())
        val useCase = TaskBreakdownUseCase(loadRealAssetRepository(), taskRepo)

        val taskId = taskRepo.insertTask(TaskEntity(title = "Ranger la cuisine"))
        val kitchenTemplate = useCase.suggestTemplates("Ranger la cuisine").first()

        val insertedIds = useCase.applyTemplate(taskId = taskId, template = kitchenTemplate)
        assertEquals(kitchenTemplate.steps.size, insertedIds.size)

        val stored = taskRepo.observeStepsForTask(taskId).first()
        assertEquals(kitchenTemplate.steps.size, stored.size)
        assertEquals(kitchenTemplate.steps.map { it.title }, stored.map { it.title })
        assertEquals((0 until stored.size).toList(), stored.map { it.stepOrder })
        assertTrue(stored.all { it.taskId == taskId && !it.isDone })

        val showerTemplate = useCase.getAllTemplates().first { it.id == "douche_survie" }
        useCase.applyTemplate(
            taskId = taskId,
            template = showerTemplate,
            replaceExisting = true,
        )

        val replaced = taskRepo.observeStepsForTask(taskId).first()
        assertEquals(showerTemplate.steps.size, replaced.size)
        assertEquals(showerTemplate.steps.map { it.title }, replaced.map { it.title })
        assertFalse(replaced.any { it.title == kitchenTemplate.steps.first().title })
    }
}
