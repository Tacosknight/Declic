package com.declic.app.domain

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.declic.app.data.local.entity.TaskEntity
import com.declic.app.data.local.entity.TaskStatus
import com.declic.app.data.preferences.UserPreferencesRepository
import com.declic.app.data.repository.TaskRepository
import com.declic.app.testing.FakeMicroStepDao
import com.declic.app.testing.FakeTaskDao
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class MorningResetUseCaseTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private class MutableClock(
        private var currentInstant: Instant,
        private val zoneId: ZoneId = ZoneId.of("Europe/Paris"),
    ) : Clock() {
        fun setDate(date: LocalDate, hour: Int = 9) {
            currentInstant = date.atTime(hour, 0).atZone(zoneId).toInstant()
        }

        override fun getZone(): ZoneId = zoneId
        override fun withZone(zone: ZoneId): Clock = MutableClock(currentInstant, zone)
        override fun instant(): Instant = currentInstant
    }

    @Test
    fun dayChangeTriggersZeroDebtResetAndLeavesZeroOverdueTasks() = runTest {
        val dataStore = PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { tempFolder.newFile("morning_reset_test.preferences_pb") },
        )
        val prefsRepository = UserPreferencesRepository(dataStore)
        val taskRepository = TaskRepository(FakeTaskDao(), FakeMicroStepDao())

        val day1 = LocalDate.of(2026, 12, 21)
        val day2 = LocalDate.of(2026, 12, 22)
        val clock = MutableClock(day1.atTime(10, 0).atZone(ZoneId.of("Europe/Paris")).toInstant())
        val useCase = MorningResetUseCase(taskRepository, prefsRepository, clock)

        // Day 1: 3 tasks scheduled today, 1 gets completed, 2 remain unfinished
        val t1Id = taskRepository.insertTask(
            TaskEntity(title = "Garagiste", status = TaskStatus.TODAY, scheduledDate = day1)
        )
        val t2Id = taskRepository.insertTask(
            TaskEntity(title = "Mail banque", status = TaskStatus.TODAY, scheduledDate = day1)
        )
        val t3Id = taskRepository.insertTask(
            TaskEntity(title = "Courses", status = TaskStatus.DONE, scheduledDate = day1)
        )
        assertTrue(t1Id > 0 && t2Id > 0 && t3Id > 0)

        // On Day 1 itself -> No reset needed
        val day1Check = useCase.checkDayTransition()
        assertTrue(day1Check is MorningResetCheckResult.NoResetNeeded)
        assertEquals("2026-12-21", prefsRepository.userPreferences.first().lastOpenedDate)

        // Advance mocked Clock across midnight to Day 2
        clock.setDate(day2, hour = 8)

        val day2Check = useCase.checkDayTransition()
        assertTrue(day2Check is MorningResetCheckResult.NeedsReset)
        val pending = (day2Check as MorningResetCheckResult.NeedsReset).pendingTasks
        assertEquals(listOf("Garagiste", "Mail banque"), pending.map { it.title })

        // Decision 1: "On tente aujourd'hui" -> rescheduled cleanly to day2
        val keepResult = useCase.keepForToday(pending[0])
        assertEquals(KeepForTodayResult.KEPT, keepResult)

        // Decision 2: "On lâche prise" -> archived without failure counter
        useCase.letGo(pending[1])

        // Guarantee ZERO overdue tasks remain before day2
        val overdueAfterReset = taskRepository.observeUnfinishedTasksBefore(day2).first()
        assertTrue(overdueAfterReset.isEmpty())

        // Today now has strictly the kept task scheduled for day2
        val todayTasks = taskRepository.observeTodayTasks().first()
        assertEquals(1, todayTasks.size)
        assertEquals("Garagiste", todayTasks.single().title)
        assertEquals(day2, todayTasks.single().scheduledDate)

        // lastOpenedDate is updated and re-checking day2 needs no reset
        assertEquals("2026-12-22", prefsRepository.userPreferences.first().lastOpenedDate)
        assertTrue(useCase.checkDayTransition() is MorningResetCheckResult.NoResetNeeded)
    }

    @Test
    fun escapeHatchMovesAllUnfinishedYesterdayTasksToInboxInOneClick() = runTest {
        val dataStore = PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { tempFolder.newFile("morning_reset_escape.preferences_pb") },
        )
        val prefsRepository = UserPreferencesRepository(dataStore)
        val taskRepository = TaskRepository(FakeTaskDao(), FakeMicroStepDao())

        val day1 = LocalDate.of(2026, 12, 21)
        val day2 = LocalDate.of(2026, 12, 22)
        val clock = MutableClock(day2.atTime(8, 30).atZone(ZoneId.of("Europe/Paris")).toInstant())
        val useCase = MorningResetUseCase(taskRepository, prefsRepository, clock)

        prefsRepository.setLastOpenedDate(day1.toString())
        taskRepository.insertTask(
            TaskEntity(title = "Tâche A", status = TaskStatus.TODAY, scheduledDate = day1)
        )
        taskRepository.insertTask(
            TaskEntity(title = "Tâche B", status = TaskStatus.TODAY, scheduledDate = day1)
        )

        val check = useCase.checkDayTransition() as MorningResetCheckResult.NeedsReset
        assertEquals(2, check.pendingTasks.size)

        useCase.moveAllToBrainDump(check.pendingTasks)

        assertTrue(taskRepository.observeUnfinishedTasksBefore(day2).first().isEmpty())
        assertTrue(taskRepository.observeTodayTasks().first().isEmpty())
        assertEquals(2, taskRepository.observeInboxTasks().first().size)
        assertEquals("2026-12-22", prefsRepository.userPreferences.first().lastOpenedDate)
        assertTrue(useCase.checkDayTransition() is MorningResetCheckResult.NoResetNeeded)
    }

    @Test
    fun keepForTodayRespectsThreePriorityCeilingDuringReset() = runTest {
        val dataStore = PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { tempFolder.newFile("morning_reset_limit.preferences_pb") },
        )
        val prefsRepository = UserPreferencesRepository(dataStore)
        val taskRepository = TaskRepository(FakeTaskDao(), FakeMicroStepDao())

        val day1 = LocalDate.of(2026, 12, 21)
        val day2 = LocalDate.of(2026, 12, 22)
        val clock = MutableClock(day2.atTime(9, 0).atZone(ZoneId.of("Europe/Paris")).toInstant())
        val useCase = MorningResetUseCase(taskRepository, prefsRepository, clock)

        // Already 3 tasks for day2
        repeat(3) { idx ->
            taskRepository.insertTask(
                TaskEntity(title = "Aujourd'hui $idx", status = TaskStatus.TODAY, scheduledDate = day2)
            )
        }
        val yesterdayTaskId = taskRepository.insertTask(
            TaskEntity(title = "Hier 4e", status = TaskStatus.TODAY, scheduledDate = day1)
        )
        val yesterdayTask = taskRepository.getTaskById(yesterdayTaskId)!!

        assertEquals(KeepForTodayResult.LIMIT_REACHED, useCase.keepForToday(yesterdayTask))
        assertEquals(3, taskRepository.getTodayTaskCountForDate(day2))
    }
}
