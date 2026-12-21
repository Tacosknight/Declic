package com.declic.app.ui.breakdown

import com.declic.app.data.local.entity.TaskEntity
import com.declic.app.data.local.templates.LocalBreakdownTemplateRepository
import com.declic.app.data.repository.TaskRepository
import com.declic.app.domain.TaskBreakdownUseCase
import com.declic.app.testing.FakeMicroStepDao
import com.declic.app.testing.FakeTaskDao
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
class BreakdownViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun loadRealAssetRepository(): LocalBreakdownTemplateRepository {
        val assetFile = listOf(
            File("src/main/assets/breakdown_templates.json"),
            File("app/src/main/assets/breakdown_templates.json"),
        ).first { it.exists() }
        return LocalBreakdownTemplateRepository { assetFile.readText(Charsets.UTF_8) }
    }

    @Test
    fun selectiveAttentionActiveStepIndexAndCrudReorderWorkEndToEnd() = runTest {
        val taskRepo = TaskRepository(FakeTaskDao(), FakeMicroStepDao())
        val useCase = TaskBreakdownUseCase(loadRealAssetRepository(), taskRepo)
        val taskId = taskRepo.insertTask(TaskEntity(title = "Faire la vaisselle"))

        val viewModel = BreakdownViewModel(
            taskId = taskId,
            taskRepository = taskRepo,
            taskBreakdownUseCase = useCase,
        )
        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect {}
        }
        advanceUntilIdle()

        // Suggested template automatically detected from French keyword
        assertEquals("ranger_cuisine", viewModel.uiState.value.suggestedTemplates.first().id)
        assertNull(viewModel.uiState.value.activeStepIndex)

        // Quick-add 3 micro-steps
        viewModel.onNewStepTitleChanged("Poser les verres près de l'évier")
        viewModel.onNewStepMinutesChanged(2)
        viewModel.addQuickStep()
        advanceUntilIdle()

        viewModel.onNewStepTitleChanged("Jeter les emballages")
        viewModel.onNewStepMinutesChanged(1)
        viewModel.addQuickStep()
        advanceUntilIdle()

        viewModel.onNewStepTitleChanged("Remplir l'évier d'eau chaude")
        viewModel.onNewStepMinutesChanged(2)
        viewModel.addQuickStep()
        advanceUntilIdle()

        assertEquals(3, viewModel.uiState.value.microSteps.size)
        assertEquals(0, viewModel.uiState.value.activeStepIndex)
        assertEquals("Poser les verres près de l'évier", viewModel.uiState.value.activeStep?.title)

        // Reorder: move step 2 up to index 1
        viewModel.moveStepUp(2)
        advanceUntilIdle()
        assertEquals(
            listOf(
                "Poser les verres près de l'évier",
                "Remplir l'évier d'eau chaude",
                "Jeter les emballages",
            ),
            viewModel.uiState.value.microSteps.map { it.title },
        )

        // Complete active step 0 -> selective attention shifts to index 1
        viewModel.toggleStepDone(viewModel.uiState.value.microSteps[0])
        advanceUntilIdle()
        assertEquals(1, viewModel.uiState.value.activeStepIndex)
        assertEquals("Remplir l'évier d'eau chaude", viewModel.uiState.value.activeStep?.title)

        // Delete last step and complete step 1 -> all steps completed
        viewModel.deleteStep(viewModel.uiState.value.microSteps[2])
        advanceUntilIdle()
        assertEquals(2, viewModel.uiState.value.microSteps.size)

        viewModel.toggleStepDone(viewModel.uiState.value.microSteps[1])
        advanceUntilIdle()
        assertNull(viewModel.uiState.value.activeStepIndex)
        assertTrue(viewModel.uiState.value.allStepsCompleted)

        job.cancel()
    }
}
