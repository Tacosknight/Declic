package com.declic.app.widget

import com.declic.app.data.local.entity.TaskEntity
import com.declic.app.data.local.entity.TaskStatus
import com.declic.app.data.repository.RoutineRepository
import com.declic.app.data.repository.TaskRepository
import com.declic.app.focus.FocusTimerEngine
import com.declic.app.testing.FakeMedicationLogDao
import com.declic.app.testing.FakeMicroStepDao
import com.declic.app.testing.FakeRoutineStepDao
import com.declic.app.testing.FakeTaskDao
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.util.concurrent.atomic.AtomicInteger

@OptIn(ExperimentalCoroutinesApi::class)
class WidgetSyncCoordinatorTest {

    @Test
    fun roomAndTimerChangesTriggerWidgetUpdatesAndStopCleansUp() = runTest {
        val taskRepo = TaskRepository(FakeTaskDao(), FakeMicroStepDao())
        val routineRepo = RoutineRepository(FakeRoutineStepDao(), FakeMedicationLogDao())
        var fakeElapsed = 0L
        val timerEngine = FocusTimerEngine(
            elapsedRealtimeProvider = { fakeElapsed },
            wallClockProvider = { LocalTime.of(10, 0) },
        )
        val refreshCount = AtomicInteger(0)

        val coordinator = WidgetSyncCoordinator(
            taskRepository = taskRepo,
            routineRepository = routineRepo,
            focusTimerEngine = timerEngine,
            onRefreshWidgets = { refreshCount.incrementAndGet() },
            scope = kotlinx.coroutines.CoroutineScope(UnconfinedTestDispatcher(testScheduler)),
        )

        coordinator.start()
        advanceUntilIdle()
        val baseline = refreshCount.get()

        // 1. Insert and promote Hero Task -> triggers widget update
        val id = taskRepo.insertTask(TaskEntity(title = "Poster le courrier", status = TaskStatus.INBOX))
        taskRepo.promoteTaskToToday(id, LocalDate.now())
        advanceUntilIdle()
        val afterHeroChange = refreshCount.get()
        assertTrue(afterHeroChange > baseline)

        // 2. Start 2-minute focus timer -> triggers widget update
        timerEngine.start(durationMs = 120_000L, taskTitle = "Poster le courrier", isTwoMinuteMode = true)
        advanceUntilIdle()
        val afterTimerStart = refreshCount.get()
        assertTrue(afterTimerStart > afterHeroChange)

        // 3. Log medication taken today -> triggers widget update
        routineRepo.logMedicationTaken(routineStepId = 1L, dateString = LocalDate.now().toString())
        advanceUntilIdle()
        val afterMedLog = refreshCount.get()
        assertTrue(afterMedLog > afterTimerStart)

        // 4. Stop cleanly cancels all observers -> further changes do not leak or fire updates
        coordinator.stop()
        val countAtStop = refreshCount.get()
        timerEngine.pause()
        advanceUntilIdle()
        assertTrue(refreshCount.get() == countAtStop)
    }
}
