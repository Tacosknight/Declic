package com.declic.app.data.preferences

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.declic.app.data.local.entity.EnergyLevel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class UserPreferencesRepositoryTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun readsDefaultsAndPersistsAllPreferenceFields() = runTest {
        val dataStore = PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { tempFolder.newFile("declic_prefs_test.preferences_pb") },
        )
        val repository = UserPreferencesRepository(dataStore)

        val initial = repository.userPreferences.first()
        assertEquals(EnergyLevel.NORMAL, initial.currentEnergyLevel)
        assertEquals(0, initial.totalVictoriesCount)
        assertEquals("", initial.lastOpenedDate)
        assertFalse(initial.brownNoiseEnabled)
        assertEquals(7, initial.dayStartHour)
        assertEquals(23, initial.dayEndHour)

        repository.setEnergyLevel(EnergyLevel.SURVIVAL)
        repository.incrementVictories()
        repository.incrementVictories(2)
        repository.setLastOpenedDate("2026-12-21")
        repository.setBrownNoiseEnabled(true)
        repository.setDayHours(startHour = 7, endHour = 21)

        val updated = repository.userPreferences.first()
        assertEquals(EnergyLevel.SURVIVAL, updated.currentEnergyLevel)
        assertEquals(3, updated.totalVictoriesCount)
        assertEquals("2026-12-21", updated.lastOpenedDate)
        assertTrue(updated.brownNoiseEnabled)
        assertEquals(7, updated.dayStartHour)
        assertEquals(21, updated.dayEndHour)
    }
}
