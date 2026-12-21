package com.declic.app.data.backup

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import com.declic.app.data.local.DeclicDatabase
import com.declic.app.data.local.dao.MedicationLogDao
import com.declic.app.data.local.dao.MicroStepDao
import com.declic.app.data.local.dao.RoutineStepDao
import com.declic.app.data.local.dao.TaskDao
import com.declic.app.data.local.entity.EnergyLevel
import com.declic.app.data.local.entity.MedicationLogEntity
import com.declic.app.data.local.entity.MicroStepEntity
import com.declic.app.data.local.entity.RoutinePeriod
import com.declic.app.data.local.entity.RoutineStepEntity
import com.declic.app.data.local.entity.TaskEntity
import com.declic.app.data.local.entity.TaskStatus
import com.declic.app.data.preferences.UserPreferences
import com.declic.app.data.preferences.UserPreferencesRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.LocalDate

@Serializable
data class DeclicBackupSnapshot(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val exportedAtMillis: Long,
    val preferences: BackupPreferences,
    val tasks: List<BackupTask>,
    val microSteps: List<BackupMicroStep>,
    val routineSteps: List<BackupRoutineStep>,
    val medicationLogs: List<BackupMedicationLog>,
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 1
    }
}

@Serializable
data class BackupPreferences(
    val currentEnergyLevel: String,
    val totalVictoriesCount: Int,
    val lastOpenedDate: String,
    val brownNoiseEnabled: Boolean,
    val dayStartHour: Int,
    val dayEndHour: Int,
    val onboardingCompleted: Boolean = true,
)

@Serializable
data class BackupTask(
    val id: Long,
    val title: String,
    val estimatedMinutes: Int,
    val status: String,
    val priorityOrder: Int,
    val scheduledDate: String?,
    val audioNotePath: String?,
    val createdAt: Long,
)

@Serializable
data class BackupMicroStep(
    val id: Long,
    val taskId: Long,
    val title: String,
    val estimatedMinutes: Int,
    val isDone: Boolean,
    val stepOrder: Int,
)

@Serializable
data class BackupRoutineStep(
    val id: Long,
    val period: String,
    val energyLevel: String,
    val title: String,
    val estimatedMinutes: Int,
    val isMedicationReminder: Boolean,
    val reminderTime: String?,
    val stepOrder: Int = 0,
)

@Serializable
data class BackupMedicationLog(
    val id: Long,
    val routineStepId: Long,
    val takenAtTimestamp: Long,
    val dateString: String,
)

sealed interface BackupOperationResult {
    data class ExportSuccess(val taskCount: Int, val routineStepCount: Int) : BackupOperationResult
    data class ImportSuccess(val taskCount: Int, val routineStepCount: Int) : BackupOperationResult
    data class Failure(val message: String) : BackupOperationResult
}

/**
 * 100% local JSON backup/restore manager covering all Room tables + DataStore preferences.
 * Uses Android SAF (`CreateDocument` / `OpenDocument`) with zero network access.
 */
class BackupManager(
    private val taskDao: TaskDao,
    private val microStepDao: MicroStepDao,
    private val routineStepDao: RoutineStepDao,
    private val medicationLogDao: MedicationLogDao,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val transactionRunner: suspend (suspend () -> Unit) -> Unit = { block -> block() },
    private val nowMillisProvider: () -> Long = { System.currentTimeMillis() },
) {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    suspend fun exportToJsonString(): String {
        val prefs = userPreferencesRepository.userPreferences.first()
        val tasks = taskDao.getAllTasks()
        val microSteps = microStepDao.getAllSteps()
        val routineSteps = routineStepDao.getAllSteps()
        val medLogs = medicationLogDao.getAllLogs()

        val snapshot = DeclicBackupSnapshot(
            schemaVersion = DeclicBackupSnapshot.CURRENT_SCHEMA_VERSION,
            exportedAtMillis = nowMillisProvider(),
            preferences = BackupPreferences(
                currentEnergyLevel = prefs.currentEnergyLevel.name,
                totalVictoriesCount = prefs.totalVictoriesCount,
                lastOpenedDate = prefs.lastOpenedDate,
                brownNoiseEnabled = prefs.brownNoiseEnabled,
                dayStartHour = prefs.dayStartHour,
                dayEndHour = prefs.dayEndHour,
                onboardingCompleted = prefs.onboardingCompleted,
            ),
            tasks = tasks.map {
                BackupTask(
                    id = it.id,
                    title = it.title,
                    estimatedMinutes = it.estimatedMinutes,
                    status = it.status.name,
                    priorityOrder = it.priorityOrder,
                    scheduledDate = it.scheduledDate?.toString(),
                    audioNotePath = it.audioNotePath,
                    createdAt = it.createdAt,
                )
            },
            microSteps = microSteps.map {
                BackupMicroStep(
                    id = it.id,
                    taskId = it.taskId,
                    title = it.title,
                    estimatedMinutes = it.estimatedMinutes,
                    isDone = it.isDone,
                    stepOrder = it.stepOrder,
                )
            },
            routineSteps = routineSteps.map {
                BackupRoutineStep(
                    id = it.id,
                    period = it.period.name,
                    energyLevel = it.energyLevel.name,
                    title = it.title,
                    estimatedMinutes = it.estimatedMinutes,
                    isMedicationReminder = it.isMedicationReminder,
                    reminderTime = it.reminderTime,
                    stepOrder = it.stepOrder,
                )
            },
            medicationLogs = medLogs.map {
                BackupMedicationLog(
                    id = it.id,
                    routineStepId = it.routineStepId,
                    takenAtTimestamp = it.takenAtTimestamp,
                    dateString = it.dateString,
                )
            },
        )
        return json.encodeToString(snapshot)
    }

    suspend fun restoreFromJsonString(rawJson: String): BackupOperationResult {
        val snapshot = runCatching {
            json.decodeFromString<DeclicBackupSnapshot>(rawJson)
        }.getOrElse {
            return BackupOperationResult.Failure(
                "Fichier de sauvegarde illisible ou format non reconnu."
            )
        }

        if (snapshot.schemaVersion > DeclicBackupSnapshot.CURRENT_SCHEMA_VERSION) {
            return BackupOperationResult.Failure(
                "Cette sauvegarde provient d'une version plus récente de Déclic."
            )
        }

        val restoredTasks = snapshot.tasks.map { t ->
            TaskEntity(
                id = t.id,
                title = t.title,
                estimatedMinutes = t.estimatedMinutes.coerceIn(1, 240),
                status = runCatching { TaskStatus.valueOf(t.status) }.getOrDefault(TaskStatus.INBOX),
                priorityOrder = t.priorityOrder,
                scheduledDate = t.scheduledDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() },
                audioNotePath = t.audioNotePath,
                createdAt = t.createdAt,
            )
        }
        val validTaskIds = restoredTasks.map { it.id }.toSet()

        val restoredMicroSteps = snapshot.microSteps
            .filter { it.taskId in validTaskIds }
            .map { s ->
                MicroStepEntity(
                    id = s.id,
                    taskId = s.taskId,
                    title = s.title,
                    estimatedMinutes = s.estimatedMinutes.coerceIn(1, 60),
                    isDone = s.isDone,
                    stepOrder = s.stepOrder,
                )
            }

        val restoredRoutineSteps = snapshot.routineSteps.map { r ->
            RoutineStepEntity(
                id = r.id,
                period = runCatching { RoutinePeriod.valueOf(r.period) }
                    .getOrDefault(RoutinePeriod.MORNING),
                energyLevel = runCatching { EnergyLevel.valueOf(r.energyLevel) }
                    .getOrDefault(EnergyLevel.NORMAL),
                title = r.title,
                estimatedMinutes = r.estimatedMinutes.coerceIn(1, 60),
                isMedicationReminder = r.isMedicationReminder,
                reminderTime = r.reminderTime,
                stepOrder = r.stepOrder,
            )
        }
        val validRoutineIds = restoredRoutineSteps.map { it.id }.toSet()

        val restoredMedLogs = snapshot.medicationLogs
            .filter { it.routineStepId in validRoutineIds }
            .map { log ->
                MedicationLogEntity(
                    id = log.id,
                    routineStepId = log.routineStepId,
                    takenAtTimestamp = log.takenAtTimestamp,
                    dateString = log.dateString,
                )
            }

        transactionRunner {
            medicationLogDao.deleteAllLogs()
            microStepDao.deleteAllSteps()
            taskDao.deleteAllTasks()
            routineStepDao.deleteAllSteps()

            if (restoredTasks.isNotEmpty()) taskDao.insertTasks(restoredTasks)
            if (restoredMicroSteps.isNotEmpty()) microStepDao.insertSteps(restoredMicroSteps)
            if (restoredRoutineSteps.isNotEmpty()) routineStepDao.insertSteps(restoredRoutineSteps)
            if (restoredMedLogs.isNotEmpty()) medicationLogDao.insertLogs(restoredMedLogs)
        }

        val restoredPrefs = UserPreferences(
            currentEnergyLevel = runCatching {
                EnergyLevel.valueOf(snapshot.preferences.currentEnergyLevel)
            }.getOrDefault(EnergyLevel.NORMAL),
            totalVictoriesCount = snapshot.preferences.totalVictoriesCount.coerceAtLeast(0),
            lastOpenedDate = snapshot.preferences.lastOpenedDate,
            brownNoiseEnabled = snapshot.preferences.brownNoiseEnabled,
            dayStartHour = snapshot.preferences.dayStartHour,
            dayEndHour = snapshot.preferences.dayEndHour,
            onboardingCompleted = snapshot.preferences.onboardingCompleted,
        )
        userPreferencesRepository.restorePreferences(restoredPrefs)

        return BackupOperationResult.ImportSuccess(
            taskCount = restoredTasks.size,
            routineStepCount = restoredRoutineSteps.size,
        )
    }

    suspend fun exportToUri(context: Context, uri: Uri): BackupOperationResult =
        withContext(Dispatchers.IO) {
            runCatching {
                val payload = exportToJsonString()
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(payload.toByteArray(Charsets.UTF_8))
                } ?: return@withContext BackupOperationResult.Failure(
                    "Impossible d'écrire dans le fichier sélectionné."
                )
                val tasks = taskDao.getAllTasks().size
                val routines = routineStepDao.getAllSteps().size
                BackupOperationResult.ExportSuccess(taskCount = tasks, routineStepCount = routines)
            }.getOrElse {
                BackupOperationResult.Failure("L'export local a échoué. Tu peux réessayer calmement.")
            }
        }

    suspend fun importFromUri(context: Context, uri: Uri): BackupOperationResult =
        withContext(Dispatchers.IO) {
            runCatching {
                val raw = context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)
                    ?.use { it.readText() }
                    ?: return@withContext BackupOperationResult.Failure(
                        "Impossible de lire le fichier sélectionné."
                    )
                restoreFromJsonString(raw)
            }.getOrElse {
                BackupOperationResult.Failure("La restauration a échoué. Vérifie que le fichier est bien une sauvegarde Déclic.")
            }
        }

    companion object {
        fun defaultFileName(today: LocalDate = LocalDate.now()): String =
            "declic_sauvegarde_$today.json"

        fun create(
            database: DeclicDatabase,
            userPreferencesRepository: UserPreferencesRepository,
        ): BackupManager = BackupManager(
            taskDao = database.taskDao(),
            microStepDao = database.microStepDao(),
            routineStepDao = database.routineStepDao(),
            medicationLogDao = database.medicationLogDao(),
            userPreferencesRepository = userPreferencesRepository,
            transactionRunner = { block -> database.withTransaction { block() } },
        )
    }
}
