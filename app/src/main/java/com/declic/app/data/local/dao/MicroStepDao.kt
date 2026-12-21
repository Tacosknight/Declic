package com.declic.app.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.declic.app.data.local.entity.MicroStepEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface MicroStepDao {

    @Query("SELECT * FROM micro_steps WHERE taskId = :taskId ORDER BY stepOrder ASC, id ASC")
    fun observeStepsForTask(taskId: Long): Flow<List<MicroStepEntity>>

    @Query("SELECT * FROM micro_steps WHERE taskId = :taskId ORDER BY stepOrder ASC, id ASC")
    suspend fun getStepsForTask(taskId: Long): List<MicroStepEntity>

    @Query("SELECT * FROM micro_steps WHERE id = :stepId")
    suspend fun getStepById(stepId: Long): MicroStepEntity?

    @Query(
        """
        SELECT * FROM micro_steps
        WHERE taskId = :taskId AND isDone = 0
        ORDER BY stepOrder ASC, id ASC
        LIMIT 1
        """
    )
    fun observeNextUndoneStep(taskId: Long): Flow<MicroStepEntity?>

    @Query("SELECT * FROM micro_steps ORDER BY taskId ASC, stepOrder ASC, id ASC")
    suspend fun getAllSteps(): List<MicroStepEntity>

    @Query("DELETE FROM micro_steps")
    suspend fun deleteAllSteps()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStep(step: MicroStepEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSteps(steps: List<MicroStepEntity>): List<Long>

    @Update
    suspend fun updateStep(step: MicroStepEntity)

    @Update
    suspend fun updateSteps(steps: List<MicroStepEntity>)

    @Delete
    suspend fun deleteStep(step: MicroStepEntity)

    @Query("UPDATE micro_steps SET isDone = :isDone WHERE id = :stepId")
    suspend fun setStepDone(stepId: Long, isDone: Boolean)

    @Query("DELETE FROM micro_steps WHERE taskId = :taskId")
    suspend fun deleteStepsForTask(taskId: Long)

    @Transaction
    suspend fun replaceStepsForTask(taskId: Long, steps: List<MicroStepEntity>): List<Long> {
        deleteStepsForTask(taskId)
        return insertSteps(steps)
    }
}
