package com.declic.app.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.declic.app.data.local.entity.TaskEntity
import com.declic.app.data.local.entity.TaskStatus
import com.declic.app.data.local.entity.TaskWithMicroSteps
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

@Dao
interface TaskDao {

    @Query("SELECT * FROM tasks WHERE status = :status ORDER BY priorityOrder ASC, createdAt DESC")
    fun observeTasksByStatus(status: TaskStatus): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE status = 'TODAY' ORDER BY priorityOrder ASC, createdAt ASC")
    fun observeTodayTasks(): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE status = 'INBOX' ORDER BY createdAt DESC")
    fun observeInboxTasks(): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE status IN ('INBOX', 'ARCHIVED') ORDER BY createdAt DESC")
    fun observeBrainDumpTasks(): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE status = 'DONE' AND scheduledDate = :date ORDER BY priorityOrder ASC, createdAt DESC")
    fun observeCompletedTasksForDate(date: LocalDate): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE id = :taskId")
    fun observeTaskById(taskId: Long): Flow<TaskEntity?>

    @Query("SELECT * FROM tasks WHERE id = :taskId")
    suspend fun getTaskById(taskId: Long): TaskEntity?

    @Transaction
    @Query("SELECT * FROM tasks WHERE id = :taskId")
    fun observeTaskWithMicroSteps(taskId: Long): Flow<TaskWithMicroSteps?>

    @Transaction
    @Query("SELECT * FROM tasks WHERE status = 'TODAY' ORDER BY priorityOrder ASC, createdAt ASC")
    fun observeTodayTasksWithMicroSteps(): Flow<List<TaskWithMicroSteps>>

    @Query(
        """
        SELECT * FROM tasks
        WHERE status = 'TODAY' AND scheduledDate IS NOT NULL AND scheduledDate < :today
        ORDER BY priorityOrder ASC, createdAt ASC
        """
    )
    fun observeUnfinishedTasksBefore(today: LocalDate): Flow<List<TaskEntity>>

    @Query("SELECT COUNT(*) FROM tasks WHERE status = 'TODAY'")
    fun observeTodayTaskCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM tasks WHERE status = 'TODAY'")
    suspend fun getTodayTaskCount(): Int

    @Query("SELECT COUNT(*) FROM tasks WHERE status = 'TODAY' AND scheduledDate = :date")
    suspend fun getTodayTaskCountForDate(date: LocalDate): Int

    @Query("SELECT * FROM tasks ORDER BY id ASC")
    suspend fun getAllTasks(): List<TaskEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTask(task: TaskEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTasks(tasks: List<TaskEntity>): List<Long>

    @Query("DELETE FROM tasks")
    suspend fun deleteAllTasks()

    @Update
    suspend fun updateTask(task: TaskEntity)

    @Delete
    suspend fun deleteTask(task: TaskEntity)

    @Query("UPDATE tasks SET status = :status, scheduledDate = :scheduledDate WHERE id = :taskId")
    suspend fun updateTaskStatus(taskId: Long, status: TaskStatus, scheduledDate: LocalDate?)

    @Query("UPDATE tasks SET priorityOrder = :priorityOrder WHERE id = :taskId")
    suspend fun updatePriorityOrder(taskId: Long, priorityOrder: Int)

    @Transaction
    suspend fun swapTodayTask(
        taskToDemoteId: Long,
        taskToPromoteId: Long,
        today: LocalDate,
    ) {
        val demoted = getTaskById(taskToDemoteId)
        val slotOrder = demoted?.priorityOrder ?: 0
        updateTaskStatus(taskId = taskToDemoteId, status = TaskStatus.INBOX, scheduledDate = null)
        updatePriorityOrder(taskId = taskToDemoteId, priorityOrder = 0)
        updateTaskStatus(taskId = taskToPromoteId, status = TaskStatus.TODAY, scheduledDate = today)
        updatePriorityOrder(taskId = taskToPromoteId, priorityOrder = slotOrder)
    }
}
