package com.declic.app.ui.braindump

import com.declic.app.data.local.entity.TaskEntity
import com.declic.app.data.local.entity.TaskStatus
import com.declic.app.data.repository.TaskRepository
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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class BrainDumpViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private val fixedToday = LocalDate.of(2026, 12, 21)

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun quickCaptureInsertsIntoInboxAndClearsField() = runTest {
        val repository = TaskRepository(FakeTaskDao(), FakeMicroStepDao())
        val viewModel = BrainDumpViewModel(repository) { fixedToday }
        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect {}
        }

        viewModel.onCaptureTextChanged("  Prendre RDV chez le dentiste  ")
        viewModel.captureQuickThought()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals("", state.captureText)
        assertEquals(1, state.allCount)
        assertEquals(1, state.toTriageCount)
        assertEquals("Prendre RDV chez le dentiste", state.filteredTasks.single().title)
        assertEquals(TaskStatus.INBOX, state.filteredTasks.single().status)
        job.cancel()
    }

    @Test
    fun promotingFourthTaskTriggersTunnelLimitSheetAndSupportsSwapOrKeepWarm() = runTest {
        val repository = TaskRepository(FakeTaskDao(), FakeMicroStepDao())
        val viewModel = BrainDumpViewModel(repository) { fixedToday }
        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect {}
        }

        val tasks = (1..4).map { idx ->
            val id = repository.insertTask(
                TaskEntity(title = "Priorité $idx", status = TaskStatus.INBOX)
            )
            TaskEntity(id = id, title = "Priorité $idx", status = TaskStatus.INBOX)
        }
        advanceUntilIdle()

        // First 3 succeed directly
        viewModel.requestPromoteToToday(tasks[0])
        advanceUntilIdle()
        viewModel.requestPromoteToToday(tasks[1])
        advanceUntilIdle()
        viewModel.requestPromoteToToday(tasks[2])
        advanceUntilIdle()

        assertNull(viewModel.uiState.value.pendingSwapCandidate)
        assertEquals(3, viewModel.uiState.value.todayTasks.size)

        // 4th triggers the benevolent Tunnel Limit BottomSheet
        viewModel.requestPromoteToToday(tasks[3])
        advanceUntilIdle()

        assertNotNull(viewModel.uiState.value.pendingSwapCandidate)
        assertEquals("Priorité 4", viewModel.uiState.value.pendingSwapCandidate?.title)
        assertEquals(3, viewModel.uiState.value.todayTasks.size)

        // Swap with the second existing TODAY task
        val secondToday = viewModel.uiState.value.todayTasks[1]
        viewModel.swapWithExistingTodayTask(secondToday)
        advanceUntilIdle()

        assertNull(viewModel.uiState.value.pendingSwapCandidate)
        assertEquals(3, viewModel.uiState.value.todayTasks.size)
        assertEquals(
            listOf("Priorité 1", "Priorité 4", "Priorité 3"),
            viewModel.uiState.value.todayTasks.map { it.title },
        )

        // Trigger again with the demoted task and choose "garder au chaud" (Plus tard)
        val demoted = viewModel.uiState.value.filteredTasks.first { it.title == "Priorité 2" }
        viewModel.requestPromoteToToday(demoted)
        advanceUntilIdle()
        assertNotNull(viewModel.uiState.value.pendingSwapCandidate)

        viewModel.keepCandidateWarmInBrainDump()
        advanceUntilIdle()

        assertNull(viewModel.uiState.value.pendingSwapCandidate)
        assertEquals(1, viewModel.uiState.value.laterCount)
        assertEquals(0, viewModel.uiState.value.toTriageCount)

        viewModel.selectFilter(BrainDumpFilter.LATER)
        advanceUntilIdle()
        assertEquals(listOf("Priorité 2"), viewModel.uiState.value.filteredTasks.map { it.title })

        job.cancel()
    }
}
