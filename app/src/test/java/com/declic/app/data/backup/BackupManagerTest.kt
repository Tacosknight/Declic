package com.declic.app.data.backup

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.declic.app.data.local.entity.EnergyLevel
import com.declic.app.data.local.entity.MedicationLogEntity
import com.declic.app.data.local.entity.MicroStepEntity
import com.declic.app.data.local.entity.RoutinePeriod
import com.declic.app.data.local.entity.RoutineStepEntity
import com.declic.app.data.local.entity.TaskEntity
import com.declic.app.data.local.entity.TaskStatus
import com.declic.app.data.preferences.UserPreferencesRepository
import com.declic.app.testing.FakeMedicationLogDao
import com.declic.app.testing.FakeMicroStepDao
import com.declic.app.testing.FakeRoutineStepDao
import com.declic.app.testing.FakeTaskDao
import com.declic.app.ui.onboarding.DeclicOnboardingCards
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.time.LocalDate

class BackupManagerTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun exportAndRestoreRoundTripPreservesAllRoomEntitiesAndPreferences() = runTest {
        val dataStore = PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { tempFolder.newFile("backup_test.preferences_pb") },
        )
        val prefsRepo = UserPreferencesRepository(dataStore)
        val taskDao = FakeTaskDao()
        val microStepDao = FakeMicroStepDao()
        val routineDao = FakeRoutineStepDao()
        val medLogDao = FakeMedicationLogDao()

        val manager = BackupManager(
            taskDao = taskDao,
            microStepDao = microStepDao,
            routineStepDao = routineDao,
            medicationLogDao = medLogDao,
            userPreferencesRepository = prefsRepo,
            nowMillisProvider = { 1_766_340_000_000L },
        )

        // Seed data
        val taskId = taskDao.insertTask(
            TaskEntity(
                title = "Envoyer le justificatif mutuelle",
                estimatedMinutes = 10,
                status = TaskStatus.TODAY,
                priorityOrder = 0,
                scheduledDate = LocalDate.of(2026, 12, 21),
            )
        )
        microStepDao.insertStep(
            MicroStepEntity(
                taskId = taskId,
                title = "Ouvrir l'application mutuelle",
                estimatedMinutes = 2,
                isDone = true,
                stepOrder = 0,
            )
        )
        val routineId = routineDao.insertStep(
            RoutineStepEntity(
                period = RoutinePeriod.MORNING,
                energyLevel = EnergyLevel.SURVIVAL,
                title = "Prendre mon traitement",
                estimatedMinutes = 1,
                isMedicationReminder = true,
                reminderTime = "08:30",
                stepOrder = 0,
            )
        )
        medLogDao.insertLog(
            MedicationLogEntity(
                routineStepId = routineId,
                takenAtTimestamp = 1_766_305_800_000L,
                dateString = "2026-12-21",
            )
        )
        prefsRepo.setEnergyLevel(EnergyLevel.SURVIVAL)
        prefsRepo.incrementVictories(7)
        prefsRepo.setLastOpenedDate("2026-12-21")
        prefsRepo.setBrownNoiseEnabled(true)
        prefsRepo.setDayHours(startHour = 8, endHour = 22)
        prefsRepo.setOnboardingCompleted(true)

        // Export to readable JSON
        val exportedJson = manager.exportToJsonString()
        assertTrue(exportedJson.contains("Envoyer le justificatif mutuelle"))
        assertTrue(exportedJson.contains("Prendre mon traitement"))

        // Wipe everything to simulate fresh device
        medLogDao.deleteAllLogs()
        microStepDao.deleteAllSteps()
        taskDao.deleteAllTasks()
        routineDao.deleteAllSteps()
        prefsRepo.setEnergyLevel(EnergyLevel.FULL)
        prefsRepo.setBrownNoiseEnabled(false)

        // Restore
        val result = manager.restoreFromJsonString(exportedJson)
        assertTrue(result is BackupOperationResult.ImportSuccess)
        val success = result as BackupOperationResult.ImportSuccess
        assertEquals(1, success.taskCount)
        assertEquals(1, success.routineStepCount)

        // Verify full integrity
        val restoredTask = taskDao.getAllTasks().single()
        assertEquals("Envoyer le justificatif mutuelle", restoredTask.title)
        assertEquals(LocalDate.of(2026, 12, 21), restoredTask.scheduledDate)

        val restoredStep = microStepDao.getAllSteps().single()
        assertEquals(restoredTask.id, restoredStep.taskId)
        assertTrue(restoredStep.isDone)

        val restoredRoutine = routineDao.getAllSteps().single()
        assertTrue(restoredRoutine.isMedicationReminder)
        assertEquals("08:30", restoredRoutine.reminderTime)

        val restoredLog = medLogDao.getAllLogs().single()
        assertEquals(restoredRoutine.id, restoredLog.routineStepId)
        assertEquals("2026-12-21", restoredLog.dateString)

        val restoredPrefs = prefsRepo.userPreferences.first()
        assertEquals(EnergyLevel.SURVIVAL, restoredPrefs.currentEnergyLevel)
        assertEquals(7, restoredPrefs.totalVictoriesCount)
        assertEquals("2026-12-21", restoredPrefs.lastOpenedDate)
        assertTrue(restoredPrefs.brownNoiseEnabled)
        assertEquals(8, restoredPrefs.dayStartHour)
        assertEquals(22, restoredPrefs.dayEndHour)
        assertTrue(restoredPrefs.onboardingCompleted)
    }

    @Test
    fun restoreRejectsInvalidJsonWithoutCorruptingExistingData() = runTest {
        val dataStore = PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { tempFolder.newFile("backup_invalid.preferences_pb") },
        )
        val taskDao = FakeTaskDao()
        taskDao.insertTask(TaskEntity(title = "Tâche existante"))

        val manager = BackupManager(
            taskDao = taskDao,
            microStepDao = FakeMicroStepDao(),
            routineStepDao = FakeRoutineStepDao(),
            medicationLogDao = FakeMedicationLogDao(),
            userPreferencesRepository = UserPreferencesRepository(dataStore),
        )

        val result = manager.restoreFromJsonString("{ invalid json ")
        assertTrue(result is BackupOperationResult.Failure)
        assertEquals(1, taskDao.getAllTasks().size)
    }

    @Test
    fun onboardingHasExactlyThreeCalmCardsCoveringCorePrinciples() {
        assertEquals(3, DeclicOnboardingCards.size)
        assertEquals(
            listOf("Pas de retard", "3 tâches max", "Ton rythme, ta batterie"),
            DeclicOnboardingCards.map { it.title },
        )
    }
}
