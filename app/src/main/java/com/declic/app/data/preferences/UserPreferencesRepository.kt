package com.declic.app.data.preferences

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.declic.app.data.local.entity.EnergyLevel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

data class UserPreferences(
    val currentEnergyLevel: EnergyLevel = EnergyLevel.NORMAL,
    val totalVictoriesCount: Int = 0,
    val lastOpenedDate: String = "",
    val brownNoiseEnabled: Boolean = false,
    val dayStartHour: Int = DEFAULT_DAY_START_HOUR,
    val dayEndHour: Int = DEFAULT_DAY_END_HOUR,
    val onboardingCompleted: Boolean = false,
) {
    companion object {
        const val DEFAULT_DAY_START_HOUR = 7
        const val DEFAULT_DAY_END_HOUR = 23
    }
}

class UserPreferencesRepository(
    private val dataStore: DataStore<Preferences>,
) {
    private object Keys {
        val CURRENT_ENERGY_LEVEL = stringPreferencesKey("current_energy_level")
        val TOTAL_VICTORIES_COUNT = intPreferencesKey("total_victories_count")
        val LAST_OPENED_DATE = stringPreferencesKey("last_opened_date")
        val BROWN_NOISE_ENABLED = booleanPreferencesKey("brown_noise_enabled")
        val DAY_START_HOUR = intPreferencesKey("day_start_hour")
        val DAY_END_HOUR = intPreferencesKey("day_end_hour")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
    }

    val userPreferences: Flow<UserPreferences> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            val energyName = prefs[Keys.CURRENT_ENERGY_LEVEL]
            val energyLevel = energyName?.let {
                runCatching { EnergyLevel.valueOf(it) }.getOrNull()
            } ?: EnergyLevel.NORMAL

            UserPreferences(
                currentEnergyLevel = energyLevel,
                totalVictoriesCount = (prefs[Keys.TOTAL_VICTORIES_COUNT] ?: 0).coerceAtLeast(0),
                lastOpenedDate = prefs[Keys.LAST_OPENED_DATE] ?: "",
                brownNoiseEnabled = prefs[Keys.BROWN_NOISE_ENABLED] ?: false,
                dayStartHour = (prefs[Keys.DAY_START_HOUR] ?: UserPreferences.DEFAULT_DAY_START_HOUR)
                    .coerceIn(0, 23),
                dayEndHour = (prefs[Keys.DAY_END_HOUR] ?: UserPreferences.DEFAULT_DAY_END_HOUR)
                    .coerceIn(1, 23),
                onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            )
        }

    suspend fun setEnergyLevel(energyLevel: EnergyLevel) {
        dataStore.edit { prefs ->
            prefs[Keys.CURRENT_ENERGY_LEVEL] = energyLevel.name
        }
    }

    /**
     * Strictly incremental victory counter: never resets to zero.
     */
    suspend fun incrementVictories(delta: Int = 1) {
        require(delta > 0) { "Victory delta must be strictly positive." }
        dataStore.edit { prefs ->
            val current = (prefs[Keys.TOTAL_VICTORIES_COUNT] ?: 0).coerceAtLeast(0)
            prefs[Keys.TOTAL_VICTORIES_COUNT] = current + delta
        }
    }

    suspend fun setLastOpenedDate(isoDateString: String) {
        dataStore.edit { prefs ->
            prefs[Keys.LAST_OPENED_DATE] = isoDateString
        }
    }

    suspend fun setBrownNoiseEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.BROWN_NOISE_ENABLED] = enabled
        }
    }

    suspend fun setDayHours(startHour: Int, endHour: Int) {
        val safeStart = startHour.coerceIn(0, 22)
        val safeEnd = endHour.coerceIn(safeStart + 1, 23)
        dataStore.edit { prefs ->
            prefs[Keys.DAY_START_HOUR] = safeStart
            prefs[Keys.DAY_END_HOUR] = safeEnd
        }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.ONBOARDING_COMPLETED] = completed
        }
    }

    suspend fun restorePreferences(preferences: UserPreferences) {
        val safeStart = preferences.dayStartHour.coerceIn(0, 22)
        val safeEnd = preferences.dayEndHour.coerceIn(safeStart + 1, 23)
        dataStore.edit { prefs ->
            prefs[Keys.CURRENT_ENERGY_LEVEL] = preferences.currentEnergyLevel.name
            prefs[Keys.TOTAL_VICTORIES_COUNT] = preferences.totalVictoriesCount.coerceAtLeast(0)
            prefs[Keys.LAST_OPENED_DATE] = preferences.lastOpenedDate
            prefs[Keys.BROWN_NOISE_ENABLED] = preferences.brownNoiseEnabled
            prefs[Keys.DAY_START_HOUR] = safeStart
            prefs[Keys.DAY_END_HOUR] = safeEnd
            prefs[Keys.ONBOARDING_COMPLETED] = preferences.onboardingCompleted
        }
    }
}
