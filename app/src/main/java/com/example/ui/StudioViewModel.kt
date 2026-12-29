package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.audio.WavUtils
import com.example.data.local.StudioSettings
import com.example.data.local.VoiceOverRecord
import com.example.data.model.AudioPlaybackState
import com.example.data.model.PreviewState
import com.example.data.model.ScriptTemplate
import com.example.data.model.StudioPresets
import com.example.data.model.TtsEngineState
import com.example.data.model.VoiceOption
import com.example.data.model.VoicePreset
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

enum class AppTab {
    STUDIO,
    LIBRARY,
    SETTINGS,
}

enum class LibraryFilter {
    ALL,
    FAVORITES,
    PLAYABLE,
}

data class StudioUiState(
    val title: String = "",
    val scriptText: String = "",
    val selectedVoice: VoiceOption? = null,
    val selectedPresetId: String = StudioPresets.default.id,
    val pitch: Float = StudioPresets.default.pitch,
    val speechRate: Float = StudioPresets.default.speechRate,
    val isExporting: Boolean = false,
    val searchQuery: String = "",
    val libraryFilter: LibraryFilter = LibraryFilter.ALL,
    val currentTab: AppTab = AppTab.STUDIO,
    val showVoicePickerSheet: Boolean = false,
) {
    val wordCount: Int
        get() = scriptText.trim().split(Regex("\\s+")).count { it.isNotBlank() }

    val charCount: Int
        get() = scriptText.length

    val estimatedDurationMs: Long
        get() {
            if (wordCount == 0) return 0L
            // ~140 words/min baseline for natural Indonesian speech adjusted by speechRate
            val wordsPerSecond = (140.0 / 60.0) * speechRate.coerceIn(0.4f, 2.5f)
            return ((wordCount / wordsPerSecond) * 1000.0).toLong().coerceAtLeast(1000L)
        }
}

sealed class UiEvent {
    data class ShowMessage(val message: String) : UiEvent()
    data class ShareAudioFile(val file: File, val title: String) : UiEvent()
}

class StudioViewModel(
    application: Application,
    private val container: AppContainer,
) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(StudioUiState())
    val uiState: StateFlow<StudioUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<UiEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<UiEvent> = _events.asSharedFlow()

    val engineState: StateFlow<TtsEngineState> = container.ttsEngine.engineState
    val previewState: StateFlow<PreviewState> = container.ttsEngine.previewState
    val playbackState: StateFlow<AudioPlaybackState> = container.audioPlayer.playbackState

    val settings: StateFlow<StudioSettings> = container.preferences.settingsFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = StudioSettings(),
        )

    val records: StateFlow<List<VoiceOverRecord>> = container.repository.allRecords
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList(),
        )

    private var appliedInitialPreferences = false

    init {
        viewModelScope.launch {
            engineState.collect { state ->
                if (state is TtsEngineState.Ready) {
                    val savedVoiceName = settings.value.lastVoiceName
                    val current = _uiState.value.selectedVoice
                    if (current == null || state.voices.none { it.name == current.name }) {
                        val preferred = state.voices.firstOrNull { it.name == savedVoiceName }
                            ?: state.voices.firstOrNull { it.isIndonesian && it.isOffline }
                            ?: state.voices.firstOrNull { it.isIndonesian }
                            ?: state.voices.firstOrNull { it.isOffline }
                            ?: state.voices.firstOrNull()
                        _uiState.update { it.copy(selectedVoice = preferred) }
                    }
                }
            }
        }
        viewModelScope.launch {
            settings.collect { prefs ->
                if (!appliedInitialPreferences) {
                    appliedInitialPreferences = true
                    _uiState.update {
                        it.copy(
                            pitch = prefs.defaultPitch,
                            speechRate = prefs.defaultRate,
                        )
                    }
                }
            }
        }
    }

    fun selectTab(tab: AppTab) {
        _uiState.update { it.copy(currentTab = tab) }
    }

    fun updateTitle(value: String) {
        _uiState.update { it.copy(title = value) }
    }

    fun updateScript(value: String) {
        _uiState.update { it.copy(scriptText = value) }
    }

    fun clearScript() {
        container.ttsEngine.stopPreview()
        _uiState.update { it.copy(title = "", scriptText = "") }
    }

    fun appendPauseMarker() {
        _uiState.update { state ->
            val current = state.scriptText
            val separator = when {
                current.isEmpty() -> ""
                current.endsWith(" ") || current.endsWith("\n") -> "... "
                else -> "... "
            }
            state.copy(scriptText = current + separator)
        }
    }

    fun applyTemplate(template: ScriptTemplate) {
        val preset = StudioPresets.all.firstOrNull { it.id == template.suggestedPresetId }
        _uiState.update { state ->
            state.copy(
                title = template.title,
                scriptText = template.body,
                selectedPresetId = preset?.id ?: state.selectedPresetId,
                pitch = preset?.pitch ?: state.pitch,
                speechRate = preset?.speechRate ?: state.speechRate,
            )
        }
    }

    fun openVoicePicker() {
        _uiState.update { it.copy(showVoicePickerSheet = true) }
    }

    fun closeVoicePicker() {
        _uiState.update { it.copy(showVoicePickerSheet = false) }
    }

    fun selectVoice(voice: VoiceOption) {
        _uiState.update { it.copy(selectedVoice = voice, showVoicePickerSheet = false) }
        viewModelScope.launch {
            container.preferences.setLastVoiceName(voice.name)
        }
    }

    fun applyPreset(preset: VoicePreset) {
        _uiState.update {
            it.copy(
                selectedPresetId = preset.id,
                pitch = preset.pitch,
                speechRate = preset.speechRate,
            )
        }
    }

    fun updatePitch(pitch: Float) {
        _uiState.update {
            it.copy(
                pitch = pitch.coerceIn(0.5f, 1.8f),
                selectedPresetId = "custom",
            )
        }
    }

    fun updateSpeechRate(rate: Float) {
        _uiState.update {
            it.copy(
                speechRate = rate.coerceIn(0.5f, 2.0f),
                selectedPresetId = "custom",
            )
        }
    }

    fun resetTuning() {
        val natural = StudioPresets.default
        _uiState.update {
            it.copy(
                selectedPresetId = natural.id,
                pitch = natural.pitch,
                speechRate = natural.speechRate,
            )
        }
    }

    fun saveCurrentAsDefaultTuning() {
        val state = _uiState.value
        viewModelScope.launch {
            container.preferences.saveDefaultTuning(state.pitch, state.speechRate)
            _events.tryEmit(UiEvent.ShowMessage("Pengaturan pitch & kecepatan dijadikan default"))
        }
    }

    fun togglePreview() {
        if (previewState.value.isSpeaking) {
            container.ttsEngine.stopPreview()
            return
        }
        val state = _uiState.value
        if (state.scriptText.isBlank()) {
            _events.tryEmit(UiEvent.ShowMessage("Tulis naskah terlebih dahulu."))
            return
        }
        container.audioPlayer.stop()
        val started = container.ttsEngine.speakPreview(
            text = state.scriptText,
            voiceOption = state.selectedVoice,
            pitch = state.pitch,
            speechRate = state.speechRate,
        )
        if (!started) {
            _events.tryEmit(UiEvent.ShowMessage("Mesin suara belum siap. Coba muat ulang di Pengaturan."))
        }
    }

    fun stopPreview() {
        container.ttsEngine.stopPreview()
    }

    fun exportAndSaveAudio() {
        val state = _uiState.value
        if (state.isExporting) return
        val script = state.scriptText.trim()
        if (script.isEmpty()) {
            _events.tryEmit(UiEvent.ShowMessage("Tulis naskah terlebih dahulu sebelum menyimpan."))
            return
        }
        if (engineState.value !is TtsEngineState.Ready) {
            _events.tryEmit(UiEvent.ShowMessage("Mesin TTS belum siap. Buka Pengaturan untuk memeriksa."))
            return
        }

        container.audioPlayer.stop()
        _uiState.update { it.copy(isExporting = true) }

        val finalTitle = state.title.trim().ifBlank {
            script.split(Regex("\\s+")).take(4).joinToString(" ")
                .replace(Regex("[^a-zA-Z0-9\\s]"), "")
                .trim()
                .ifBlank { "Voice Over" }
        }
        val presetLabel = StudioPresets.all.firstOrNull { it.id == state.selectedPresetId }?.label
            ?: "Kustom"
        val voice = state.selectedVoice
        val outputFile = File(
            WavUtils.voiceoversDir(getApplication()),
            "${WavUtils.sanitizeFileName(finalTitle)}_${System.currentTimeMillis()}.wav",
        )

        viewModelScope.launch {
            val result = container.ttsEngine.synthesizeToWav(
                text = script,
                voiceOption = voice,
                pitch = state.pitch,
                speechRate = state.speechRate,
                outputFile = outputFile,
            )
            result.fold(
                onSuccess = { wavFile ->
                    val metadata = WavUtils.analyzeAudioFile(wavFile)
                    val record = VoiceOverRecord(
                        title = finalTitle,
                        scriptText = script,
                        voiceName = voice?.name ?: "system_default",
                        voiceLabel = voice?.displayName ?: "Suara Sistem",
                        languageLabel = voice?.languageLabel ?: "Bahasa Indonesia",
                        pitch = state.pitch,
                        speechRate = state.speechRate,
                        presetName = presetLabel,
                        audioFilePath = wavFile.absolutePath,
                        durationMs = metadata.durationMs.coerceAtLeast(state.estimatedDurationMs),
                        fileSizeBytes = metadata.fileSizeBytes,
                        waveformPeaks = metadata.waveformPeaksCsv,
                    )
                    val savedId = container.repository.saveRecord(record)
                    _uiState.update { it.copy(isExporting = false) }
                    _events.tryEmit(UiEvent.ShowMessage("Audio WAV \"$finalTitle\" disimpan ke Pustaka!"))
                    // Auto-play the newly exported record so user immediately hears the result
                    container.audioPlayer.playRecord(record.copy(id = savedId))
                },
                onFailure = { error ->
                    runCatching { if (outputFile.exists()) outputFile.delete() }
                    _uiState.update { it.copy(isExporting = false) }
                    _events.tryEmit(
                        UiEvent.ShowMessage(error.message ?: "Gagal menyimpan file audio WAV."),
                    )
                },
            )
        }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun selectLibraryFilter(filter: LibraryFilter) {
        _uiState.update { it.copy(libraryFilter = filter) }
    }

    fun togglePlayRecord(record: VoiceOverRecord) {
        container.ttsEngine.stopPreview()
        val file = File(record.audioFilePath)
        if (!file.exists()) {
            _events.tryEmit(UiEvent.ShowMessage("File audio tidak ditemukan di perangkat."))
            return
        }
        container.audioPlayer.togglePlay(record)
    }

    fun pauseActiveAudio() {
        container.audioPlayer.pause()
    }

    fun resumeActiveAudio() {
        container.ttsEngine.stopPreview()
        container.audioPlayer.resume()
    }

    fun seekActiveAudio(fraction: Float) {
        container.audioPlayer.seekTo(fraction)
    }

    fun stopActiveAudio() {
        container.audioPlayer.stop()
    }

    fun toggleFavorite(record: VoiceOverRecord) {
        viewModelScope.launch {
            container.repository.toggleFavorite(record)
        }
    }

    fun deleteRecord(record: VoiceOverRecord) {
        if (playbackState.value.activeRecordId == record.id) {
            container.audioPlayer.stop()
        }
        viewModelScope.launch {
            container.repository.deleteRecord(record)
            _events.tryEmit(UiEvent.ShowMessage("Rekaman \"${record.title}\" dihapus."))
        }
    }

    fun loadRecordIntoStudio(record: VoiceOverRecord) {
        container.ttsEngine.stopPreview()
        val matchingVoice = (engineState.value as? TtsEngineState.Ready)
            ?.voices?.firstOrNull { it.name == record.voiceName }
        val matchingPreset = StudioPresets.all.firstOrNull {
            it.label.equals(record.presetName, ignoreCase = true)
        }
        _uiState.update { state ->
            state.copy(
                title = record.title,
                scriptText = record.scriptText,
                selectedVoice = matchingVoice ?: state.selectedVoice,
                selectedPresetId = matchingPreset?.id ?: "custom",
                pitch = record.pitch,
                speechRate = record.speechRate,
                currentTab = AppTab.STUDIO,
            )
        }
        _events.tryEmit(UiEvent.ShowMessage("Naskah \"${record.title}\" dimuat ke Studio."))
    }

    fun exportRecordToMusic(record: VoiceOverRecord) {
        viewModelScope.launch {
            val res = WavUtils.exportToMusicFolder(
                context = getApplication(),
                sourceFile = File(record.audioFilePath),
                displayTitle = record.title,
            )
            res.fold(
                onSuccess = { path ->
                    _events.tryEmit(UiEvent.ShowMessage("Tersimpan di $path"))
                },
                onFailure = {
                    _events.tryEmit(UiEvent.ShowMessage("Gagal mengekspor ke folder Musik."))
                },
            )
        }
    }

    fun shareRecord(record: VoiceOverRecord) {
        val file = File(record.audioFilePath)
        if (!file.exists()) {
            _events.tryEmit(UiEvent.ShowMessage("File audio tidak ditemukan."))
            return
        }
        _events.tryEmit(UiEvent.ShareAudioFile(file, record.title))
    }

    fun toggleDarkMode(enabled: Boolean) {
        viewModelScope.launch {
            container.preferences.setDarkMode(enabled)
        }
    }

    fun refreshTtsVoices() {
        container.ttsEngine.refreshVoices()
        _events.tryEmit(UiEvent.ShowMessage("Daftar suara perangkat disegarkan."))
    }

    fun retryTtsEngine() {
        container.ttsEngine.initialize()
    }

    fun cleanupMissingRecords() {
        viewModelScope.launch {
            val removed = container.repository.removeMissingFiles()
            val message = if (removed > 0) {
                "$removed data audio lama dibersihkan."
            } else {
                "Semua file audio masih tersimpan rapi."
            }
            _events.tryEmit(UiEvent.ShowMessage(message))
        }
    }

    override fun onCleared() {
        container.ttsEngine.stopPreview()
        super.onCleared()
    }
}
