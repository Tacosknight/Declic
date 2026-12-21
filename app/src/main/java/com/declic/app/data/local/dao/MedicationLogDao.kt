package com.declic.app.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.declic.app.data.local.entity.MedicationLogEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface MedicationLogDao {

    @Query("SELECT * FROM medication_logs WHERE dateString = :dateString ORDER BY takenAtTimestamp DESC")
    fun observeLogsForDate(dateString: String): Flow<List<MedicationLogEntity>>

    @Query(
        """
        SELECT * FROM medication_logs
        WHERE routineStepId = :routineStepId AND dateString = :dateString
        ORDER BY takenAtTimestamp DESC
        LIMIT 1
        """
    )
    fun observeLogForStepOnDate(routineStepId: Long, dateString: String): Flow<MedicationLogEntity?>

    @Query("SELECT * FROM medication_logs ORDER BY takenAtTimestamp DESC")
    fun observeAllLogs(): Flow<List<MedicationLogEntity>>

    @Query("SELECT * FROM medication_logs ORDER BY id ASC")
    suspend fun getAllLogs(): List<MedicationLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLog(log: MedicationLogEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLogs(logs: List<MedicationLogEntity>): List<Long>

    @Query("DELETE FROM medication_logs")
    suspend fun deleteAllLogs()

    @Delete
    suspend fun deleteLog(log: MedicationLogEntity)

    @Query("DELETE FROM medication_logs WHERE routineStepId = :routineStepId AND dateString = :dateString")
    suspend fun deleteLogForStepOnDate(routineStepId: Long, dateString: String)
}
