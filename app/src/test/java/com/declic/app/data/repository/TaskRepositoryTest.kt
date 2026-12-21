package com.declic.app.data.repository

import com.declic.app.data.local.entity.TaskEntity
import com.declic.app.data.local.entity.TaskStatus
import com.declic.app.testing.FakeMicroStepDao
import com.declic.app.testing.FakeTaskDao
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class TaskRepositoryTest {

    @Test
    fun promoteTaskToTodayEnforcesMaxThreePriorities() = runTest {
        val fakeTaskDao = FakeTaskDao()
        val repository = TaskRepository(fakeTaskDao, FakeMicroStepDao())
        val today = LocalDate.of(2026, 12, 21)

        val ids = (1..4).map { idx ->
            repository.insertTask(TaskEntity(title = "Tâche $idx", status = TaskStatus.INBOX))
        }

        assertTrue(repository.promoteTaskToToday(ids[0], today))
        assertTrue(repository.promoteTaskToToday(ids[1], today))
        assertTrue(repository.promoteTaskToToday(ids[2], today))
        assertFalse(repository.promoteTaskToToday(ids[3], today))
        assertEquals(TaskRepository.MAX_DAILY_PRIORITIES, fakeTaskDao.getTodayTaskCount())
    }

    @Test
    fun swapTodayTaskReplacesSlotWithoutExceedingThreePriorities() = runTest {
        val fakeTaskDao = FakeTaskDao()
        val repository = TaskRepository(fakeTaskDao, FakeMicroStepDao())
        val today = LocalDate.of(2026, 12, 21)

        val ids = (1..4).map { idx ->
            repository.insertTask(TaskEntity(title = "Tâche $idx", status = TaskStatus.INBOX))
        }
        repository.promoteTaskToToday(ids[0], today)
        repository.promoteTaskToToday(ids[1], today)
        repository.promoteTaskToToday(ids[2], today)

        repository.swapTodayTask(
            taskToDemoteId = ids[1],
            taskToPromoteId = ids[3],
            today = today,
        )

        val todayTasks = repository.observeTodayTasks().first()
        assertEquals(3, todayTasks.size)
        assertEquals(listOf("Tâche 1", "Tâche 4", "Tâche 3"), todayTasks.map { it.title })

        val inboxTasks = repository.observeInboxTasks().first()
        assertEquals(listOf("Tâche 2"), inboxTasks.map { it.title })
    }
}
