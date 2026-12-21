package com.declic.app.data.local.converter

import androidx.room.TypeConverter
import com.declic.app.data.local.entity.EnergyLevel
import com.declic.app.data.local.entity.RoutinePeriod
import com.declic.app.data.local.entity.TaskStatus
import java.time.LocalDate

class DeclicTypeConverters {

    @TypeConverter
    fun fromLocalDate(date: LocalDate?): String? = date?.toString()

    @TypeConverter
    fun toLocalDate(value: String?): LocalDate? = value?.let(LocalDate::parse)

    @TypeConverter
    fun fromTaskStatus(status: TaskStatus): String = status.name

    @TypeConverter
    fun toTaskStatus(value: String): TaskStatus = TaskStatus.valueOf(value)

    @TypeConverter
    fun fromRoutinePeriod(period: RoutinePeriod): String = period.name

    @TypeConverter
    fun toRoutinePeriod(value: String): RoutinePeriod = RoutinePeriod.valueOf(value)

    @TypeConverter
    fun fromEnergyLevel(level: EnergyLevel): String = level.name

    @TypeConverter
    fun toEnergyLevel(value: String): EnergyLevel = EnergyLevel.valueOf(value)
}
