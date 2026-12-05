package com.remi.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.remiDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "remi_preferences"
)

enum class AppThemeMode(val displayName: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark");

    companion object {
        fun fromValue(value: String?): AppThemeMode {
            if (value == null) return SYSTEM
            return entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: SYSTEM
        }
    }
}

data class UserPreferences(
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val snoozePreset1Minutes: Int = PreferencesManager.DEFAULT_SNOOZE_PRESET_1_MINUTES,
    val snoozePreset2Minutes: Int = PreferencesManager.DEFAULT_SNOOZE_PRESET_2_MINUTES,
    val nagIntervalMinutes: Int = PreferencesManager.DEFAULT_NAG_INTERVAL_MINUTES
)

class PreferencesManager(context: Context) {

    private val dataStore: DataStore<Preferences> = context.applicationContext.remiDataStore

    val userPreferencesFlow: Flow<UserPreferences> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { preferences ->
            UserPreferences(
                themeMode = AppThemeMode.fromValue(preferences[KEY_THEME_MODE]),
                snoozePreset1Minutes = (preferences[KEY_SNOOZE_PRESET_1] ?: DEFAULT_SNOOZE_PRESET_1_MINUTES)
                    .coerceAtLeast(1),
                snoozePreset2Minutes = (preferences[KEY_SNOOZE_PRESET_2] ?: DEFAULT_SNOOZE_PRESET_2_MINUTES)
                    .coerceAtLeast(1),
                nagIntervalMinutes = (preferences[KEY_NAG_INTERVAL] ?: DEFAULT_NAG_INTERVAL_MINUTES)
                    .coerceAtLeast(1)
            )
        }

    val themeModeFlow: Flow<AppThemeMode> = userPreferencesFlow.map { it.themeMode }

    val snoozePreset1Flow: Flow<Int> = userPreferencesFlow.map { it.snoozePreset1Minutes }

    val snoozePreset2Flow: Flow<Int> = userPreferencesFlow.map { it.snoozePreset2Minutes }

    val nagIntervalFlow: Flow<Int> = userPreferencesFlow.map { it.nagIntervalMinutes }

    suspend fun getSnapshot(): UserPreferences = userPreferencesFlow.first()

    suspend fun setThemeMode(mode: AppThemeMode) {
        dataStore.edit { preferences ->
            preferences[KEY_THEME_MODE] = mode.name
        }
    }

    suspend fun setSnoozePreset1Minutes(minutes: Int) {
        dataStore.edit { preferences ->
            preferences[KEY_SNOOZE_PRESET_1] = minutes.coerceAtLeast(1)
        }
    }

    suspend fun setSnoozePreset2Minutes(minutes: Int) {
        dataStore.edit { preferences ->
            preferences[KEY_SNOOZE_PRESET_2] = minutes.coerceAtLeast(1)
        }
    }

    suspend fun setSnoozePresets(preset1Minutes: Int, preset2Minutes: Int) {
        dataStore.edit { preferences ->
            preferences[KEY_SNOOZE_PRESET_1] = preset1Minutes.coerceAtLeast(1)
            preferences[KEY_SNOOZE_PRESET_2] = preset2Minutes.coerceAtLeast(1)
        }
    }

    suspend fun setNagIntervalMinutes(minutes: Int) {
        dataStore.edit { preferences ->
            preferences[KEY_NAG_INTERVAL] = minutes.coerceAtLeast(1)
        }
    }

    companion object {
        const val DEFAULT_SNOOZE_PRESET_1_MINUTES = 15
        const val DEFAULT_SNOOZE_PRESET_2_MINUTES = 60
        const val DEFAULT_NAG_INTERVAL_MINUTES = 10

        val SNOOZE_PRESET_1_OPTIONS: List<Int> = listOf(5, 10, 15, 30)
        val SNOOZE_PRESET_2_OPTIONS: List<Int> = listOf(30, 60, 120, 180)
        val NAG_INTERVAL_OPTIONS: List<Int> = listOf(5, 10, 15, 30)

        private val KEY_THEME_MODE = stringPreferencesKey("theme_mode")
        private val KEY_SNOOZE_PRESET_1 = intPreferencesKey("snooze_preset_1_minutes")
        private val KEY_SNOOZE_PRESET_2 = intPreferencesKey("snooze_preset_2_minutes")
        private val KEY_NAG_INTERVAL = intPreferencesKey("nag_interval_minutes")

        @Volatile
        private var INSTANCE: PreferencesManager? = null

        fun getInstance(context: Context): PreferencesManager {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: PreferencesManager(context.applicationContext).also { INSTANCE = it }
            }
        }

        fun formatSnoozeActionLabel(minutes: Int): String {
            return when {
                minutes >= 60 && minutes % 60 == 0 -> "+${minutes / 60}h"
                minutes > 60 -> "+${minutes / 60}h ${minutes % 60}m"
                else -> "+${minutes}m"
            }
        }

        fun formatDurationLabel(minutes: Int): String {
            return when {
                minutes >= 60 && minutes % 60 == 0 -> {
                    val hours = minutes / 60
                    if (hours == 1) "1 hour" else "$hours hours"
                }
                minutes > 60 -> "${minutes / 60}h ${minutes % 60}m"
                else -> "$minutes min"
            }
        }
    }
}
