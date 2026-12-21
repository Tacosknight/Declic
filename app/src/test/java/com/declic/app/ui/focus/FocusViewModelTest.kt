package com.declic.app.ui.focus

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.declic.app.data.local.entity.MicroStepEntity
import com.declic.app.data.local.entity.TaskEntity
import com.declic.app.data.preferences.UserPreferencesRepository
import com.declic.app.data.repository.TaskRepository
import com.declic.app.focus.FocusServiceController
import com.declic.app.focus.FocusTimerEngine
import com.declic.app.focus.FocusTimerState
import com.declic.app.testing.FakeMicroStepDao
import com.declic.app.testing.FakeTaskDao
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.time.LocalTime

@OptIn(ExperimentalCoroutinesApi::class)
class FocusViewModelTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val testDispatcher = UnconfinedTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun launchingWithTwoMinuteMicroStepResolvesRoomContextAndControlsBrownNoise() = runTest {
        val dataStore = PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { tempFolder.newFile("focus_vm_test.preferences_pb") },
        )
        val prefsRepository = UserPreferencesRepository(dataStore)
        val taskRepository = TaskRepository(FakeTaskDao(), FakeMicroStepDao())

        val taskId = taskRepository.insertTask(TaskEntity(title = "Ranger la cuisine"))
        val stepId = taskRepository.insertMicroStep(
            MicroStepEntity(
                taskId = taskId,
                title = "Mettre les verres près de l'évier",
                estimatedMinutes = 2,
                stepOrder = 0,
            )
        )

        val engine = FocusTimerEngine(
            elapsedRealtimeProvider = { 1000L },
            wallClockProvider = { LocalTime.of(14, 0, 0) },
        )
        val fakeController = FakeFocusServiceController(engine)

        val viewModel = FocusViewModel(
            timerEngine = engine,
            serviceController = fakeController,
            taskRepository = taskRepository,
            userPreferencesRepository = prefsRepository,
        )

        viewModel.applyNavigationParams(
            initialDurationMinutes = 2,
            microStepId = stepId,
        )

        val startedState = withTimeout(5_000L) {
            viewModel.uiState.first { it.timerState.isRunning }
        }
        assertTrue(startedState.timerState.isTwoMinuteMode)
        assertEquals(FocusTimerState.TWO_MINUTES_MS, startedState.timerState.totalDurationMs)
        assertEquals("Ranger la cuisine", startedState.timerState.taskTitle)
        assertEquals("Mettre les verres près de l'évier", startedState.timerState.microStepTitle)
        assertEquals(stepId, startedState.timerState.microStepId)

        // Toggle brown noise persists in DataStore and dispatches to service
        viewModel.toggleBrownNoise()
        val withNoise = withTimeout(5_000L) {
            viewModel.uiState.first { it.brownNoiseEnabled }
        }
        assertTrue(withNoise.brownNoiseEnabled)
        assertEquals(true, fakeController.lastBrownNoiseEnabled)
    }

    private class FakeFocusServiceController(
        private val engine: FocusTimerEngine,
    ) : FocusServiceController {
        var lastBrownNoiseEnabled: Boolean? = null

        override fun start(
            durationMs: Long?,
            taskTitle: String?,
            microStepTitle: String?,
            taskId: Long?,
            microStepId: Long?,
            isTwoMinuteMode: Boolean?,
        ) {
            engine.start(durationMs, taskTitle, microStepTitle, taskId, microStepId, isTwoMinuteMode)
        }

        override fun pause() = engine.pause()
        override fun resume() = engine.resume()
        override fun adjustTime(deltaMs: Long) = engine.adjustTime(deltaMs)
        override fun setTwoMinutes(autoStart: Boolean) = engine.setTwoMinutes(autoStart)
        override fun completeStep() = engine.completeStep()
        override fun stop() = engine.stop()
        override fun setBrownNoiseEnabled(enabled: Boolean) {
            lastBrownNoiseEnabled = enabled
        }
    }
}
