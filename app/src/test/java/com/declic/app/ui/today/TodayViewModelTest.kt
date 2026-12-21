package com.declic.app.ui.today

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.declic.app.data.local.entity.EnergyLevel
import com.declic.app.data.local.entity.TaskEntity
import com.declic.app.data.local.entity.TaskStatus
import com.declic.app.data.preferences.UserPreferencesRepository
import com.declic.app.data.repository.TaskRepository
import com.declic.app.domain.DaySegment
import com.declic.app.testing.FakeMicroStepDao
import com.declic.app.testing.FakeTaskDao
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.time.LocalDate
import java.time.LocalTime

@OptIn(ExperimentalCoroutinesApi::class)
class TodayViewModelTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val testDispatcher = UnconfinedTestDispatcher()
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
    fun completingHeroTaskIncrementsVictoriesAndPromotesNextTaskToHero() = runTest {
        val dataStore = PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { tempFolder.newFile("today_vm_test.preferences_pb") },
        )
        val prefsRepository = UserPreferencesRepository(dataStore)
        val taskRepository = TaskRepository(FakeTaskDao(), FakeMicroStepDao())
        val clockFlow = MutableStateFlow(LocalTime.of(15, 0))

        val id1 = taskRepository.insertTask(
            TaskEntity(title = "Tâche 1", status = TaskStatus.INBOX)
        )
        val id2 = taskRepository.insertTask(
            TaskEntity(title = "Tâche 2", status = TaskStatus.INBOX)
        )
        val id3 = taskRepository.insertTask(
            TaskEntity(title = "Tâche 3", status = TaskStatus.INBOX)
        )
        taskRepository.promoteTaskToToday(id1, fixedToday)
        taskRepository.promoteTaskToToday(id2, fixedToday)
        taskRepository.promoteTaskToToday(id3, fixedToday)

        val viewModel = TodayViewModel(
            taskRepository = taskRepository,
            userPreferencesRepository = prefsRepository,
            todayProvider = { fixedToday },
            timeFlow = clockFlow,
        )

        val initialState = withTimeout(5_000L) {
            viewModel.uiState.first { it.heroTask?.title == "Tâche 1" }
        }
        assertEquals("Tâche 1", initialState.heroTask?.title)
        assertEquals(listOf("Tâche 2", "Tâche 3"), initialState.secondaryTasks.map { it.title })
        assertEquals(50, initialState.dayTimeline.progressPercent)
        assertEquals(DaySegment.AFTERNOON, initialState.dayTimeline.segment)
        assertEquals(0, initialState.totalVictoriesCount)

        // Complete the Hero Task
        viewModel.completeTask(initialState.heroTask!!)

        val afterCompletion = withTimeout(5_000L) {
            viewModel.uiState.first {
                it.heroTask?.title == "Tâche 2" && it.totalVictoriesCount == 1
            }
        }
        assertEquals("Tâche 2", afterCompletion.heroTask?.title)
        assertEquals(listOf("Tâche 3"), afterCompletion.secondaryTasks.map { it.title })
        assertEquals(1, afterCompletion.totalVictoriesCount)
        assertEquals(1, afterCompletion.completedTodayTasks.size)

        // Switch battery energy level & advance time into evening
        viewModel.setEnergyLevel(EnergyLevel.SURVIVAL)
        clockFlow.value = LocalTime.of(21, 0)

        val eveningState = withTimeout(5_000L) {
            viewModel.uiState.first {
                it.energyLevel == EnergyLevel.SURVIVAL &&
                    it.dayTimeline.segment == DaySegment.EVENING
            }
        }
        assertEquals(EnergyLevel.SURVIVAL, eveningState.energyLevel)
        assertEquals(DaySegment.EVENING, eveningState.dayTimeline.segment)
        assertEquals("21h00", eveningState.dayTimeline.formattedTime)
    }
}
