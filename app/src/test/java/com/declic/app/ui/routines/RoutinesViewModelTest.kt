package com.declic.app.ui.routines

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.declic.app.data.local.entity.EnergyLevel
import com.declic.app.data.local.entity.RoutinePeriod
import com.declic.app.data.preferences.UserPreferencesRepository
import com.declic.app.data.repository.RoutineRepository
import com.declic.app.focus.FocusServiceController
import com.declic.app.focus.GuidedRoutineCoordinator
import com.declic.app.testing.FakeMedicationLogDao
import com.declic.app.testing.FakeRoutineStepDao
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId

@OptIn(ExperimentalCoroutinesApi::class)
class RoutinesViewModelTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val testDispatcher = UnconfinedTestDispatcher()
    private val parisZone = ZoneId.of("Europe/Paris")
    private val fixedClock = Clock.fixed(
        LocalDate.of(2026, 12, 21).atTime(8, 42).atZone(parisZone).toInstant(),
        parisZone,
    )

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun seedsRoutinesAdaptsToEnergyLogsMedicationTimestampAndChainsGuidedRoutine() = runTest {
        val dataStore = PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { tempFolder.newFile("routines_vm_test.preferences_pb") },
        )
        val prefsRepository = UserPreferencesRepository(dataStore)
        val routineRepository = RoutineRepository(FakeRoutineStepDao(), FakeMedicationLogDao())
        val startedSessions = mutableListOf<String>()
        val fakeController = object : FocusServiceController {
            override fun start(
                durationMs: Long?,
                taskTitle: String?,
                microStepTitle: String?,
                taskId: Long?,
                microStepId: Long?,
                isTwoMinuteMode: Boolean?,
            ) {
                startedSessions.add("${taskTitle.orEmpty()}|${microStepTitle.orEmpty()}")
            }

            override fun pause() {}
            override fun resume() {}
            override fun adjustTime(deltaMs: Long) {}
            override fun setTwoMinutes(autoStart: Boolean) {}
            override fun completeStep() {}
            override fun stop() {}
            override fun setBrownNoiseEnabled(enabled: Boolean) {}
        }
        val coordinator = GuidedRoutineCoordinator(fakeController)

        val viewModel = RoutinesViewModel(
            routineRepository = routineRepository,
            userPreferencesRepository = prefsRepository,
            guidedRoutineCoordinator = coordinator,
            clock = fixedClock,
        )

        // Default seeded morning NORMAL routine loads
        val normalState = withTimeout(5_000L) {
            viewModel.uiState.first { it.visibleSteps.isNotEmpty() }
        }
        assertEquals(RoutinePeriod.MORNING, normalState.selectedPeriod)
        assertEquals(EnergyLevel.NORMAL, normalState.energyLevel)
        val normalCount = normalState.visibleSteps.size

        // Switch to SURVIVAL -> strictly fewer steps (essentials only)
        viewModel.selectEnergyLevel(EnergyLevel.SURVIVAL)
        val survivalState = withTimeout(5_000L) {
            viewModel.uiState.first { it.energyLevel == EnergyLevel.SURVIVAL }
        }
        assertTrue(survivalState.visibleSteps.size < normalCount)
        assertEquals(3, survivalState.visibleSteps.size)

        // Check medication reminder step -> logs MedicationLogEntity with exact "08:42"
        val medItem = survivalState.visibleSteps.first { it.step.isMedicationReminder }
        assertNull(medItem.medicationTakenTimeFormatted)

        viewModel.toggleStepChecked(medItem)
        val afterMedChecked = withTimeout(5_000L) {
            viewModel.uiState.first { state ->
                state.totalVictoriesCount == 1 &&
                    state.visibleSteps.any {
                        it.step.id == medItem.step.id && it.medicationTakenTimeFormatted == "08:42"
                    }
            }
        }
        assertEquals(1, afterMedChecked.totalVictoriesCount)
        assertNotNull(
            afterMedChecked.visibleSteps.first { it.step.id == medItem.step.id }
                .medicationTakenTimeFormatted
        )

        // Launch Guided Routine -> chains remaining unchecked steps in FocusServiceController
        val launched = viewModel.startGuidedRoutine()
        assertTrue(launched)
        assertEquals(1, startedSessions.size)
        assertTrue(startedSessions[0].contains("Routine Matin (1/2)"))

        val secondStep = coordinator.advanceToNextStep()
        assertNotNull(secondStep)
        assertEquals(2, startedSessions.size)
        assertTrue(startedSessions[1].contains("Routine Matin (2/2)"))

        val afterLast = coordinator.advanceToNextStep()
        assertNull(afterLast)
        assertFalse(coordinator.state.value.isActive)
    }
}
