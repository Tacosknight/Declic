package com.declic.app.data.repository

import com.declic.app.data.local.dao.MedicationLogDao
import com.declic.app.data.local.dao.RoutineStepDao
import com.declic.app.data.local.entity.EnergyLevel
import com.declic.app.data.local.entity.MedicationLogEntity
import com.declic.app.data.local.entity.RoutinePeriod
import com.declic.app.data.local.entity.RoutineStepEntity
import kotlinx.coroutines.flow.Flow

class RoutineRepository(
    private val routineStepDao: RoutineStepDao,
    private val medicationLogDao: MedicationLogDao,
) {
    fun observeAllSteps(): Flow<List<RoutineStepEntity>> = routineStepDao.observeAllSteps()

    fun observeStepsByPeriod(period: RoutinePeriod): Flow<List<RoutineStepEntity>> =
        routineStepDao.observeStepsByPeriod(period)

    fun observeStepsForEnergy(
        period: RoutinePeriod,
        energyLevel: EnergyLevel,
    ): Flow<List<RoutineStepEntity>> {
        val allowed = EnergyLevel.entries.filter { it.rank <= energyLevel.rank }
        return routineStepDao.observeStepsForEnergy(period, allowed)
    }

    fun observeMedicationReminderSteps(): Flow<List<RoutineStepEntity>> =
        routineStepDao.observeMedicationReminderSteps()

    fun observeMedicationLogsForDate(dateString: String): Flow<List<MedicationLogEntity>> =
        medicationLogDao.observeLogsForDate(dateString)

    fun observeMedicationLogForStepOnDate(
        routineStepId: Long,
        dateString: String,
    ): Flow<MedicationLogEntity?> =
        medicationLogDao.observeLogForStepOnDate(routineStepId, dateString)

    suspend fun countSteps(): Int = routineStepDao.countSteps()

    suspend fun insertStep(step: RoutineStepEntity): Long = routineStepDao.insertStep(step)

    suspend fun insertSteps(steps: List<RoutineStepEntity>): List<Long> =
        routineStepDao.insertSteps(steps)

    suspend fun updateStep(step: RoutineStepEntity) = routineStepDao.updateStep(step)

    suspend fun reorderSteps(reordered: List<RoutineStepEntity>) {
        val normalized = reordered.mapIndexed { index, step ->
            step.copy(stepOrder = index)
        }
        routineStepDao.updateSteps(normalized)
    }

    suspend fun deleteStep(step: RoutineStepEntity) = routineStepDao.deleteStep(step)

    suspend fun logMedicationTaken(
        routineStepId: Long,
        dateString: String,
        takenAtTimestamp: Long = System.currentTimeMillis(),
    ): Long = medicationLogDao.insertLog(
        MedicationLogEntity(
            routineStepId = routineStepId,
            takenAtTimestamp = takenAtTimestamp,
            dateString = dateString,
        )
    )

    suspend fun removeMedicationLog(routineStepId: Long, dateString: String) =
        medicationLogDao.deleteLogForStepOnDate(routineStepId, dateString)
}
