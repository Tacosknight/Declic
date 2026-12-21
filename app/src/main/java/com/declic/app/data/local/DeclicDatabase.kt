package com.declic.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.declic.app.data.local.converter.DeclicTypeConverters
import com.declic.app.data.local.dao.MedicationLogDao
import com.declic.app.data.local.dao.MicroStepDao
import com.declic.app.data.local.dao.RoutineStepDao
import com.declic.app.data.local.dao.TaskDao
import com.declic.app.data.local.entity.MedicationLogEntity
import com.declic.app.data.local.entity.MicroStepEntity
import com.declic.app.data.local.entity.RoutineStepEntity
import com.declic.app.data.local.entity.TaskEntity

@Database(
    entities = [
        TaskEntity::class,
        MicroStepEntity::class,
        RoutineStepEntity::class,
        MedicationLogEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
@TypeConverters(DeclicTypeConverters::class)
abstract class DeclicDatabase : RoomDatabase() {

    abstract fun taskDao(): TaskDao
    abstract fun microStepDao(): MicroStepDao
    abstract fun routineStepDao(): RoutineStepDao
    abstract fun medicationLogDao(): MedicationLogDao

    companion object {
        const val DATABASE_NAME = "declic_database"

        @Volatile
        private var instance: DeclicDatabase? = null

        fun getInstance(context: Context): DeclicDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    DeclicDatabase::class.java,
                    DATABASE_NAME,
                ).build().also { instance = it }
            }
        }
    }
}
