package com.declic.app.data.local.converter

import com.declic.app.data.local.entity.EnergyLevel
import com.declic.app.data.local.entity.RoutinePeriod
import com.declic.app.data.local.entity.TaskStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class DeclicTypeConvertersTest {

    private val converters = DeclicTypeConverters()

    @Test
    fun localDateRoundTrip() {
        val date = LocalDate.of(2026, 12, 21)
        val encoded = converters.fromLocalDate(date)
        assertEquals("2026-12-21", encoded)
        assertEquals(date, converters.toLocalDate(encoded))
    }

    @Test
    fun nullLocalDateRoundTrip() {
        assertNull(converters.fromLocalDate(null))
        assertNull(converters.toLocalDate(null))
    }

    @Test
    fun enumsRoundTrip() {
        TaskStatus.entries.forEach { status ->
            assertEquals(status, converters.toTaskStatus(converters.fromTaskStatus(status)))
        }
        RoutinePeriod.entries.forEach { period ->
            assertEquals(period, converters.toRoutinePeriod(converters.fromRoutinePeriod(period)))
        }
        EnergyLevel.entries.forEach { level ->
            assertEquals(level, converters.toEnergyLevel(converters.fromEnergyLevel(level)))
        }
    }
}
