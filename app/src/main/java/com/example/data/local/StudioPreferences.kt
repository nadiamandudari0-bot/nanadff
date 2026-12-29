package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.studioDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "suaraku_preferences",
)

data class StudioSettings(
    val darkMode: Boolean = true,
    val lastVoiceName: String = "",
    val defaultPitch: Float = 1.0f,
    val defaultRate: Float = 1.0f,
)

class StudioPreferences(private val context: Context) {
    private object Keys {
        val DARK_MODE = booleanPreferencesKey("dark_mode")
        val LAST_VOICE_NAME = stringPreferencesKey("last_voice_name")
        val DEFAULT_PITCH = floatPreferencesKey("default_pitch")
        val DEFAULT_RATE = floatPreferencesKey("default_rate")
    }

    val settingsFlow: Flow<StudioSettings> = context.studioDataStore.data.map { prefs ->
        StudioSettings(
            darkMode = prefs[Keys.DARK_MODE] ?: true,
            lastVoiceName = prefs[Keys.LAST_VOICE_NAME] ?: "",
            defaultPitch = prefs[Keys.DEFAULT_PITCH] ?: 1.0f,
            defaultRate = prefs[Keys.DEFAULT_RATE] ?: 1.0f,
        )
    }

    suspend fun setDarkMode(enabled: Boolean) {
        context.studioDataStore.edit { it[Keys.DARK_MODE] = enabled }
    }

    suspend fun setLastVoiceName(name: String) {
        context.studioDataStore.edit { it[Keys.LAST_VOICE_NAME] = name }
    }

    suspend fun saveDefaultTuning(pitch: Float, rate: Float) {
        context.studioDataStore.edit {
            it[Keys.DEFAULT_PITCH] = pitch
            it[Keys.DEFAULT_RATE] = rate
        }
    }
}
