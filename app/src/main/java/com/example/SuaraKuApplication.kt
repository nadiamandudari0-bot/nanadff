package com.example

import android.app.Application
import com.example.audio.AudioPlayerManager
import com.example.audio.TtsEngineManager
import com.example.audio.VoiceRecorderManager
import com.example.data.local.StudioPreferences
import com.example.data.local.SuaraKuDatabase
import com.example.data.local.VoiceOverRepository

class AppContainer(application: Application) {
    val database: SuaraKuDatabase by lazy { SuaraKuDatabase.getInstance(application) }
    val repository: VoiceOverRepository by lazy {
        VoiceOverRepository(database.voiceOverDao(), database.voiceProfileDao())
    }
    val preferences: StudioPreferences by lazy { StudioPreferences(application) }
    val ttsEngine: TtsEngineManager by lazy { TtsEngineManager(application) }
    val audioPlayer: AudioPlayerManager by lazy { AudioPlayerManager() }
    val voiceRecorder: VoiceRecorderManager by lazy { VoiceRecorderManager() }
}

class SuaraKuApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }

    override fun onTerminate() {
        container.voiceRecorder.release()
        container.ttsEngine.release()
        container.audioPlayer.release()
        super.onTerminate()
    }
}
