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
    val referenceAudioPath: String = "",
    val referenceAudioLabel: String = "",
    val referenceTranscript: String = "",
    val customServerUrl: String = "",
    val customServerApiKey: String = "",
)

class StudioPreferences(private val context: Context) {
    private object Keys {
        val DARK_MODE = booleanPreferencesKey("dark_mode")
        val LAST_VOICE_NAME = stringPreferencesKey("last_voice_name")
        val DEFAULT_PITCH = floatPreferencesKey("default_pitch")
        val DEFAULT_RATE = floatPreferencesKey("default_rate")
        val REFERENCE_AUDIO_PATH = stringPreferencesKey("reference_audio_path")
        val REFERENCE_AUDIO_LABEL = stringPreferencesKey("reference_audio_label")
        val REFERENCE_TRANSCRIPT = stringPreferencesKey("reference_transcript")
        val CUSTOM_SERVER_URL = stringPreferencesKey("custom_server_url")
        val CUSTOM_SERVER_API_KEY = stringPreferencesKey("custom_server_api_key")
    }

    val settingsFlow: Flow<StudioSettings> = context.studioDataStore.data.map { prefs ->
        StudioSettings(
            darkMode = prefs[Keys.DARK_MODE] ?: true,
            lastVoiceName = prefs[Keys.LAST_VOICE_NAME] ?: "",
            defaultPitch = prefs[Keys.DEFAULT_PITCH] ?: 1.0f,
            defaultRate = prefs[Keys.DEFAULT_RATE] ?: 1.0f,
            referenceAudioPath = prefs[Keys.REFERENCE_AUDIO_PATH] ?: "",
            referenceAudioLabel = prefs[Keys.REFERENCE_AUDIO_LABEL] ?: "",
            referenceTranscript = prefs[Keys.REFERENCE_TRANSCRIPT] ?: "",
            customServerUrl = prefs[Keys.CUSTOM_SERVER_URL] ?: "",
            customServerApiKey = prefs[Keys.CUSTOM_SERVER_API_KEY] ?: "",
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

    suspend fun saveReferenceVoice(path: String, label: String, transcript: String) {
        context.studioDataStore.edit {
            it[Keys.REFERENCE_AUDIO_PATH] = path
            it[Keys.REFERENCE_AUDIO_LABEL] = label
            it[Keys.REFERENCE_TRANSCRIPT] = transcript
        }
    }

    suspend fun clearReferenceVoice() {
        context.studioDataStore.edit {
            it.remove(Keys.REFERENCE_AUDIO_PATH)
            it.remove(Keys.REFERENCE_AUDIO_LABEL)
            it.remove(Keys.REFERENCE_TRANSCRIPT)
        }
    }

    suspend fun saveCustomServerConfig(url: String, apiKey: String) {
        context.studioDataStore.edit {
            it[Keys.CUSTOM_SERVER_URL] = url.trim()
            it[Keys.CUSTOM_SERVER_API_KEY] = apiKey.trim()
        }
    }
}
