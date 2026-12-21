package com.declic.app.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.declic.app.data.local.entity.EnergyLevel
import com.declic.app.data.local.entity.RoutinePeriod
import com.declic.app.data.local.entity.RoutineStepEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface RoutineStepDao {

    @Query("SELECT * FROM routine_steps ORDER BY period ASC, stepOrder ASC, id ASC")
    fun observeAllSteps(): Flow<List<RoutineStepEntity>>

    @Query("SELECT COUNT(*) FROM routine_steps")
    suspend fun countSteps(): Int

    @Query("SELECT * FROM routine_steps WHERE period = :period ORDER BY stepOrder ASC, id ASC")
    fun observeStepsByPeriod(period: RoutinePeriod): Flow<List<RoutineStepEntity>>

    @Query("SELECT * FROM routine_steps WHERE period = :period AND energyLevel IN (:allowedLevels) ORDER BY stepOrder ASC, id ASC")
    fun observeStepsForEnergy(
        period: RoutinePeriod,
        allowedLevels: List<EnergyLevel>,
    ): Flow<List<RoutineStepEntity>>

    @Query("SELECT * FROM routine_steps WHERE isMedicationReminder = 1 ORDER BY reminderTime ASC, id ASC")
    fun observeMedicationReminderSteps(): Flow<List<RoutineStepEntity>>

    @Query("SELECT * FROM routine_steps ORDER BY period ASC, stepOrder ASC, id ASC")
    suspend fun getAllSteps(): List<RoutineStepEntity>

    @Query("DELETE FROM routine_steps")
    suspend fun deleteAllSteps()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStep(step: RoutineStepEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSteps(steps: List<RoutineStepEntity>): List<Long>

    @Update
    suspend fun updateStep(step: RoutineStepEntity)

    @Update
    suspend fun updateSteps(steps: List<RoutineStepEntity>)

    @Delete
    suspend fun deleteStep(step: RoutineStepEntity)
}
