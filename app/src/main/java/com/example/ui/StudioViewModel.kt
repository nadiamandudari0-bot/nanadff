package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.audio.AudioEffectsProcessor
import com.example.audio.AudioPlayerManager
import com.example.audio.CustomVoiceCloneClient
import com.example.audio.WavUtils
import com.example.data.local.StudioSettings
import com.example.data.local.VoiceCategory
import com.example.data.local.VoiceOverRecord
import com.example.data.local.VoiceProfile
import com.example.data.model.AudioPlaybackState
import com.example.data.model.CharacterEffect
import com.example.data.model.PreviewState
import com.example.data.model.RecordingState
import com.example.data.model.ScriptTemplate
import com.example.data.model.StudioMode
import com.example.data.model.StudioPresets
import com.example.data.model.TtsEngineState
import com.example.data.model.VoiceOption
import com.example.data.model.VoicePreset
import com.example.data.model.VoiceSourceType
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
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
    DUBBING,
    AI_CLONE,
    FAVORITES,
}

data class StudioUiState(
    val studioMode: StudioMode = StudioMode.DUBBING,
    val title: String = "",
    val scriptText: String = "",
    val teleprompterLarge: Boolean = false,
    val selectedVoice: VoiceOption? = null,
    val selectedPresetId: String = StudioPresets.default.id,
    val selectedEffect: CharacterEffect = CharacterEffect.NATURAL,
    val aiOutputEffect: CharacterEffect = CharacterEffect.NATURAL,
    val aiSpeed: Float = 1.0f,
    val pitch: Float = StudioPresets.default.pitch,
    val speechRate: Float = StudioPresets.default.speechRate,
    val isExporting: Boolean = false,
    val isGeneratingAiClone: Boolean = false,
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

    private val _recordingExtras = MutableStateFlow(RecordingState())
    val recordingState: StateFlow<RecordingState> = combine(
        container.voiceRecorder.isRecording,
        container.voiceRecorder.elapsedMs,
        container.voiceRecorder.liveAmplitude,
        container.voiceRecorder.liveBars,
        _recordingExtras,
    ) { isRec, elapsed, amp, bars, extras ->
        extras.copy(
            isRecording = isRec,
            elapsedMs = elapsed,
            liveAmplitude = amp,
            liveBars = bars,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = RecordingState(),
    )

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

    val voiceProfiles: StateFlow<List<VoiceProfile>> = container.repository.allProfiles
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList(),
        )

    private var appliedInitialPreferences = false
    private var migratedLegacyReference = false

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
                if (!migratedLegacyReference && prefs.referenceAudioPath.isNotBlank()) {
                    migratedLegacyReference = true
                    val existingFile = File(prefs.referenceAudioPath)
                    if (existingFile.exists()) {
                        val currentProfiles = container.repository.getProfilesOnce()
                        if (currentProfiles.none { it.audioFilePath == prefs.referenceAudioPath }) {
                            container.repository.saveProfile(
                                VoiceProfile(
                                    name = prefs.referenceAudioLabel.ifBlank { "Referensi Suaraku" },
                                    category = VoiceCategory.CUSTOM.id,
                                    audioFilePath = prefs.referenceAudioPath,
                                    transcript = prefs.referenceTranscript,
                                    durationMs = WavUtils.readDurationMs(existingFile),
                                ),
                            )
                        }
                    }
                }
            }
        }
    }

    fun selectTab(tab: AppTab) = _uiState.update { it.copy(currentTab = tab) }

    fun selectStudioMode(mode: StudioMode) {
        container.ttsEngine.stopPreview()
        _uiState.update { it.copy(studioMode = mode) }
    }

    fun toggleTeleprompterSize() = _uiState.update { it.copy(teleprompterLarge = !it.teleprompterLarge) }

    fun updateTitle(value: String) = _uiState.update { it.copy(title = value) }

    fun updateScript(value: String) = _uiState.update { it.copy(scriptText = value) }

    fun clearScript() {
        container.ttsEngine.stopPreview()
        _uiState.update { it.copy(title = "", scriptText = "") }
    }

    fun appendPauseMarker() = _uiState.update { it.copy(scriptText = "${it.scriptText}... ") }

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

    // ---- DUBBING & REAL CHARACTER EFFECTS ----

    fun startVoiceRecording() {
        container.ttsEngine.stopPreview()
        container.audioPlayer.stop()
        val tempDir = File(getApplication<Application>().cacheDir, "dubbing_temp").apply { mkdirs() }
        val rawFile = File(tempDir, "raw_${System.currentTimeMillis()}.wav")
        container.voiceRecorder.startRecording(rawFile).onFailure { err ->
            _events.tryEmit(UiEvent.ShowMessage(err.message ?: "Tidak bisa mulai merekam."))
        }
    }

    fun stopVoiceRecording() {
        viewModelScope.launch {
            container.voiceRecorder.stopRecording().fold(
                onSuccess = { recorded ->
                    _recordingExtras.update {
                        it.copy(
                            lastRawFilePath = recorded.file.absolutePath,
                            lastProcessedFilePath = recorded.file.absolutePath,
                            lastProcessedDurationMs = recorded.durationMs,
                            isProcessingEffect = true,
                        )
                    }
                    applyCharacterEffectInternal(recorded.file, _uiState.value.selectedEffect)
                },
                onFailure = { err ->
                    _events.tryEmit(UiEvent.ShowMessage(err.message ?: "Rekaman gagal disimpan."))
                },
            )
        }
    }

    fun selectCharacterEffect(effect: CharacterEffect) {
        _uiState.update { it.copy(selectedEffect = effect) }
        val rawPath = _recordingExtras.value.lastRawFilePath ?: return
        val rawFile = File(rawPath)
        if (!rawFile.exists() || container.voiceRecorder.isRecording.value) return
        viewModelScope.launch { applyCharacterEffectInternal(rawFile, effect) }
    }

    private suspend fun applyCharacterEffectInternal(rawFile: File, effect: CharacterEffect) {
        container.audioPlayer.stop()
        _recordingExtras.update { it.copy(isProcessingEffect = true) }
        val tempDir = File(getApplication<Application>().cacheDir, "dubbing_temp").apply { mkdirs() }
        val processedFile = File(tempDir, "fx_${effect.id}_${System.currentTimeMillis()}.wav")

        AudioEffectsProcessor.applyEffect(rawFile, processedFile, effect).fold(
            onSuccess = { outFile ->
                val meta = WavUtils.analyzeAudioFile(outFile)
                val peaks = if (meta.waveformPeaksCsv.isBlank()) {
                    emptyList()
                } else {
                    meta.waveformPeaksCsv.split(",").mapNotNull { it.toFloatOrNull() }
                }
                _recordingExtras.update {
                    it.copy(
                        lastProcessedFilePath = outFile.absolutePath,
                        lastProcessedDurationMs = meta.durationMs,
                        lastProcessedPeaks = peaks,
                        isProcessingEffect = false,
                    )
                }
            },
            onFailure = { err ->
                _recordingExtras.update { it.copy(isProcessingEffect = false) }
                _events.tryEmit(UiEvent.ShowMessage(err.message ?: "Gagal memproses efek karakter."))
            },
        )
    }

    fun togglePreviewRecordedTake() {
        val processedPath = _recordingExtras.value.lastProcessedFilePath ?: run {
            _events.tryEmit(UiEvent.ShowMessage("Belum ada rekaman suara untuk diputar."))
            return
        }
        val file = File(processedPath)
        if (!file.exists()) {
            _events.tryEmit(UiEvent.ShowMessage("File rekaman sudah tidak tersedia."))
            return
        }
        container.ttsEngine.stopPreview()
        container.audioPlayer.playPreviewFile(
            file = file,
            title = _uiState.value.title.ifBlank { "Pratinjau Dubbing" },
            voiceLabel = "Suara Asli • ${_uiState.value.selectedEffect.label}",
            previewKeyId = AudioPlayerManager.PREVIEW_RECORD_ID,
        )
    }

    fun discardCurrentRecording() {
        container.audioPlayer.stop()
        runCatching { _recordingExtras.value.lastRawFilePath?.let { File(it).delete() } }
        runCatching { _recordingExtras.value.lastProcessedFilePath?.let { File(it).delete() } }
        _recordingExtras.value = RecordingState()
    }

    fun saveRecordedDubbingToLibrary() {
        val processedPath = _recordingExtras.value.lastProcessedFilePath ?: run {
            _events.tryEmit(UiEvent.ShowMessage("Rekam suara dulu sebelum menyimpan."))
            return
        }
        val sourceFile = File(processedPath)
        if (!sourceFile.exists() || sourceFile.length() <= 44L) {
            _events.tryEmit(UiEvent.ShowMessage("File rekaman tidak valid."))
            return
        }
        val state = _uiState.value
        val finalTitle = state.title.trim().ifBlank { "Dubbing ${state.selectedEffect.label}" }
        val scriptLabel = state.scriptText.trim().ifBlank { "(Rekaman suara asli tanpa naskah)" }
        val permanentFile = File(
            WavUtils.voiceoversDir(getApplication()),
            "dub_${WavUtils.sanitizeFileName(finalTitle)}_${System.currentTimeMillis()}.wav",
        )

        viewModelScope.launch {
            runCatching { sourceFile.copyTo(permanentFile, overwrite = true) }.fold(
                onSuccess = { savedFile ->
                    val meta = WavUtils.analyzeAudioFile(savedFile)
                    val record = VoiceOverRecord(
                        title = finalTitle,
                        scriptText = scriptLabel,
                        voiceName = "user_mic",
                        voiceLabel = "Suara Asli",
                        languageLabel = "Mikrofon",
                        pitch = state.selectedEffect.pitchFactor,
                        speechRate = 1.0f,
                        presetName = state.selectedEffect.label,
                        audioFilePath = savedFile.absolutePath,
                        durationMs = meta.durationMs,
                        fileSizeBytes = meta.fileSizeBytes,
                        waveformPeaks = meta.waveformPeaksCsv,
                        sourceType = VoiceSourceType.DUBBING.dbValue,
                        effectName = state.selectedEffect.label,
                    )
                    val id = container.repository.saveRecord(record)
                    _events.tryEmit(UiEvent.ShowMessage("Dubbing \"$finalTitle\" disimpan ke Pustaka!"))
                    container.audioPlayer.playRecord(record.copy(id = id))
                },
                onFailure = { _events.tryEmit(UiEvent.ShowMessage("Gagal menyimpan file dubbing.")) },
            )
        }
    }

    fun saveCurrentRecordingAsReference() {
        val processedPath = _recordingExtras.value.lastProcessedFilePath
            ?: _recordingExtras.value.lastRawFilePath
            ?: run {
                _events.tryEmit(UiEvent.ShowMessage("Rekam suara asli dulu (5–8 detik suara jernih)."))
                return
            }
        val sourceFile = File(processedPath)
        if (!sourceFile.exists() || sourceFile.length() <= 44L) {
            _events.tryEmit(UiEvent.ShowMessage("File rekaman tidak ditemukan."))
            return
        }
        val refFile = File(
            WavUtils.voiceoversDir(getApplication()),
            "ref_voice_${System.currentTimeMillis()}.wav",
        )
        val state = _uiState.value
        val label = state.title.trim().ifBlank { "Referensi ${state.selectedEffect.label}" }
        val transcript = state.scriptText.trim()
        val guessedCategory = when (state.selectedEffect) {
            CharacterEffect.CHILD, CharacterEffect.CHIPMUNK -> VoiceCategory.CHILD
            CharacterEffect.HERO, CharacterEffect.MONSTER -> VoiceCategory.MALE
            else -> VoiceCategory.CUSTOM
        }

        viewModelScope.launch {
            runCatching { sourceFile.copyTo(refFile, overwrite = true) }.fold(
                onSuccess = { outFile ->
                    val durationMs = WavUtils.readDurationMs(outFile)
                    container.repository.saveProfile(
                        VoiceProfile(
                            name = label,
                            category = guessedCategory.id,
                            audioFilePath = outFile.absolutePath,
                            transcript = transcript,
                            durationMs = durationMs,
                        ),
                    )
                    container.preferences.saveReferenceVoice(
                        path = outFile.absolutePath,
                        label = label,
                        transcript = transcript,
                    )
                    val meta = WavUtils.analyzeAudioFile(outFile)
                    container.repository.saveRecord(
                        VoiceOverRecord(
                            title = "Referensi: $label",
                            scriptText = transcript.ifBlank { "Sampel referensi suara pribadi" },
                            voiceName = "user_reference",
                            voiceLabel = "Referensi AI",
                            languageLabel = "Suara Pribadi",
                            pitch = state.selectedEffect.pitchFactor,
                            speechRate = 1.0f,
                            presetName = state.selectedEffect.label,
                            audioFilePath = outFile.absolutePath,
                            durationMs = meta.durationMs,
                            fileSizeBytes = meta.fileSizeBytes,
                            waveformPeaks = meta.waveformPeaksCsv,
                            sourceType = VoiceSourceType.REFERENCE.dbValue,
                            effectName = state.selectedEffect.label,
                        ),
                    )
                    _events.tryEmit(UiEvent.ShowMessage("Disimpan ke Profil Suara AI \"$label\"!"))
                },
                onFailure = { _events.tryEmit(UiEvent.ShowMessage("Gagal menyiapkan sampel referensi.")) },
            )
        }
    }

    // ---- VOICE PROFILES (CEWE / COWO / ANAK KECIL / UPLOAD) ----

    fun importReferenceAudio(
        uri: Uri,
        name: String,
        category: VoiceCategory,
        transcript: String,
    ) {
        viewModelScope.launch {
            WavUtils.importAudioFromUri(getApplication(), uri).fold(
                onSuccess = { imported ->
                    val finalName = name.trim().ifBlank { imported.displayName }
                    val cleanTranscript = transcript.trim()
                    container.repository.saveProfile(
                        VoiceProfile(
                            name = finalName,
                            category = category.id,
                            audioFilePath = imported.file.absolutePath,
                            transcript = cleanTranscript,
                            durationMs = imported.durationMs,
                        ),
                    )
                    container.preferences.saveReferenceVoice(
                        path = imported.file.absolutePath,
                        label = finalName,
                        transcript = cleanTranscript,
                    )
                    _events.tryEmit(UiEvent.ShowMessage("Audio \"$finalName\" (${category.label}) berhasil di-upload!"))
                },
                onFailure = { err ->
                    _events.tryEmit(UiEvent.ShowMessage(err.message ?: "Gagal mengunggah file audio."))
                },
            )
        }
    }

    fun selectVoiceProfile(profile: VoiceProfile) {
        viewModelScope.launch {
            container.preferences.saveReferenceVoice(
                path = profile.audioFilePath,
                label = profile.name,
                transcript = profile.transcript,
            )
            _events.tryEmit(UiEvent.ShowMessage("Profil \"${profile.name}\" aktif untuk AI Klon!"))
        }
    }

    fun updateVoiceProfile(profile: VoiceProfile, newName: String, newCategory: VoiceCategory, newTranscript: String) {
        val updated = profile.copy(
            name = newName.trim().ifBlank { profile.name },
            category = newCategory.id,
            transcript = newTranscript.trim(),
        )
        viewModelScope.launch {
            container.repository.updateProfile(updated)
            if (settings.value.referenceAudioPath == profile.audioFilePath) {
                container.preferences.saveReferenceVoice(
                    path = updated.audioFilePath,
                    label = updated.name,
                    transcript = updated.transcript,
                )
            }
            _events.tryEmit(UiEvent.ShowMessage("Profil \"${updated.name}\" diperbarui!"))
        }
    }

    fun deleteVoiceProfile(profile: VoiceProfile) {
        viewModelScope.launch {
            container.repository.deleteProfile(profile)
            if (settings.value.referenceAudioPath == profile.audioFilePath) {
                val fallback = container.repository.getProfilesOnce().firstOrNull()
                if (fallback != null) {
                    container.preferences.saveReferenceVoice(
                        path = fallback.audioFilePath,
                        label = fallback.name,
                        transcript = fallback.transcript,
                    )
                } else {
                    container.preferences.clearReferenceVoice()
                }
            }
            _events.tryEmit(UiEvent.ShowMessage("Profil \"${profile.name}\" dihapus."))
        }
    }

    fun playVoiceProfile(profile: VoiceProfile) {
        val file = File(profile.audioFilePath)
        if (!file.exists()) {
            _events.tryEmit(UiEvent.ShowMessage("File audio profil tidak ditemukan."))
            return
        }
        container.ttsEngine.stopPreview()
        container.audioPlayer.playPreviewFile(
            file = file,
            title = profile.name,
            voiceLabel = "Profil ${profile.resolvedCategory.label}",
            previewKeyId = -(1000L + profile.id),
        )
    }

    fun setRecordAsReference(record: VoiceOverRecord) {
        val file = File(record.audioFilePath)
        if (!file.exists()) {
            _events.tryEmit(UiEvent.ShowMessage("File audio tidak ditemukan di perangkat."))
            return
        }
        viewModelScope.launch {
            val cleanTranscript = if (record.scriptText.startsWith("(")) "" else record.scriptText
            val profiles = container.repository.getProfilesOnce()
            if (profiles.none { it.audioFilePath == file.absolutePath }) {
                container.repository.saveProfile(
                    VoiceProfile(
                        name = record.title,
                        category = VoiceCategory.CUSTOM.id,
                        audioFilePath = file.absolutePath,
                        transcript = cleanTranscript,
                        durationMs = record.durationMs,
                    ),
                )
            }
            container.preferences.saveReferenceVoice(
                path = file.absolutePath,
                label = record.title,
                transcript = cleanTranscript,
            )
            _events.tryEmit(UiEvent.ShowMessage("\"${record.title}\" dijadikan Sampel Referensi AI!"))
        }
    }

    fun togglePlayReferenceVoice() {
        val refPath = settings.value.referenceAudioPath
        if (refPath.isBlank()) {
            _events.tryEmit(UiEvent.ShowMessage("Belum ada sampel referensi suara."))
            return
        }
        val file = File(refPath)
        if (!file.exists()) {
            _events.tryEmit(UiEvent.ShowMessage("File sampel referensi tidak ditemukan."))
            return
        }
        container.ttsEngine.stopPreview()
        container.audioPlayer.playPreviewFile(
            file = file,
            title = settings.value.referenceAudioLabel.ifBlank { "Sampel Referensi" },
            voiceLabel = "Referensi Suara AI",
            previewKeyId = AudioPlayerManager.REFERENCE_RECORD_ID,
        )
    }

    fun clearReferenceVoice() {
        viewModelScope.launch {
            container.preferences.clearReferenceVoice()
            _events.tryEmit(UiEvent.ShowMessage("Referensi suara dihapus."))
        }
    }

    // ---- AI CLONE GENERATION ----

    fun selectAiOutputEffect(effect: CharacterEffect) = _uiState.update { it.copy(aiOutputEffect = effect) }

    fun updateAiSpeed(speed: Float) = _uiState.update { it.copy(aiSpeed = speed.coerceIn(0.75f, 1.25f)) }

    fun saveCustomServerConfig(url: String, apiKey: String) {
        viewModelScope.launch {
            container.preferences.saveCustomServerConfig(url, apiKey)
            _events.tryEmit(
                UiEvent.ShowMessage(
                    if (url.isBlank()) "URL server AI dikosongkan." else "Pengaturan server AI disimpan!",
                ),
            )
        }
    }

    fun generateAiClonedVoice() {
        val state = _uiState.value
        if (state.isGeneratingAiClone) return
        val prefs = settings.value
        if (prefs.customServerUrl.isBlank()) {
            _events.tryEmit(UiEvent.ShowMessage("Atur URL Server AI kustom dulu di Pengaturan."))
            selectTab(AppTab.SETTINGS)
            return
        }
        if (prefs.referenceAudioPath.isBlank() || !File(prefs.referenceAudioPath).exists()) {
            _events.tryEmit(UiEvent.ShowMessage("Pilih, rekam, atau upload file suara referensi dulu."))
            return
        }
        val script = state.scriptText.trim()
        if (script.isEmpty()) {
            _events.tryEmit(UiEvent.ShowMessage("Tulis naskah animasi yang ingin dibacakan AI."))
            return
        }

        container.audioPlayer.stop()
        _uiState.update { it.copy(isGeneratingAiClone = true) }

        val finalTitle = state.title.trim().ifBlank { "AI Klon ${prefs.referenceAudioLabel.take(16)}" }
        val rawAiFile = File(
            getApplication<Application>().cacheDir,
            "ai_raw_${System.currentTimeMillis()}.wav",
        )
        val outputFile = File(
            WavUtils.voiceoversDir(getApplication()),
            "ai_${WavUtils.sanitizeFileName(finalTitle)}_${System.currentTimeMillis()}.wav",
        )

        viewModelScope.launch {
            val result = CustomVoiceCloneClient.generateClonedVoice(
                serverUrl = prefs.customServerUrl,
                apiKey = prefs.customServerApiKey,
                text = script,
                referenceAudioFile = File(prefs.referenceAudioPath),
                referenceTranscript = prefs.referenceTranscript,
                speed = state.aiSpeed,
                outputFile = rawAiFile,
            )
            result.fold(
                onSuccess = { downloadedFile ->
                    val finalFile = if (state.aiOutputEffect == CharacterEffect.NATURAL) {
                        downloadedFile.copyTo(outputFile, overwrite = true)
                        downloadedFile.delete()
                        outputFile
                    } else {
                        val fxRes = AudioEffectsProcessor.applyEffect(downloadedFile, outputFile, state.aiOutputEffect)
                        downloadedFile.delete()
                        fxRes.getOrElse {
                            _uiState.update { s -> s.copy(isGeneratingAiClone = false) }
                            _events.tryEmit(UiEvent.ShowMessage("Gagal menerapkan efek karakter ke hasil AI."))
                            return@launch
                        }
                    }

                    val meta = WavUtils.analyzeAudioFile(finalFile)
                    val effectLabel = state.aiOutputEffect.label
                    val record = VoiceOverRecord(
                        title = finalTitle,
                        scriptText = script,
                        voiceName = "ai_clone",
                        voiceLabel = "AI • ${prefs.referenceAudioLabel.ifBlank { "Suaraku" }}",
                        languageLabel = "Server Pribadi",
                        pitch = state.aiOutputEffect.pitchFactor,
                        speechRate = state.aiSpeed,
                        presetName = effectLabel,
                        audioFilePath = finalFile.absolutePath,
                        durationMs = meta.durationMs.coerceAtLeast(state.estimatedDurationMs),
                        fileSizeBytes = meta.fileSizeBytes,
                        waveformPeaks = meta.waveformPeaksCsv,
                        sourceType = VoiceSourceType.AI_CLONE.dbValue,
                        effectName = effectLabel,
                    )
                    val id = container.repository.saveRecord(record)
                    _uiState.update { it.copy(isGeneratingAiClone = false) }
                    _events.tryEmit(UiEvent.ShowMessage("Suara AI \"$finalTitle\" selesai & disimpan!"))
                    container.audioPlayer.playRecord(record.copy(id = id))
                },
                onFailure = { error ->
                    runCatching { rawAiFile.delete() }
                    runCatching { outputFile.delete() }
                    _uiState.update { it.copy(isGeneratingAiClone = false) }
                    _events.tryEmit(UiEvent.ShowMessage(error.message ?: "Gagal terhubung ke server AI."))
                },
            )
        }
    }

    // ---- BUILT-IN DEVICE TTS ----

    fun openVoicePicker() = _uiState.update { it.copy(showVoicePickerSheet = true) }
    fun closeVoicePicker() = _uiState.update { it.copy(showVoicePickerSheet = false) }

    fun selectVoice(voice: VoiceOption) {
        _uiState.update { it.copy(selectedVoice = voice, showVoicePickerSheet = false) }
        viewModelScope.launch { container.preferences.setLastVoiceName(voice.name) }
    }

    fun applyPreset(preset: VoicePreset) {
        _uiState.update {
            it.copy(selectedPresetId = preset.id, pitch = preset.pitch, speechRate = preset.speechRate)
        }
    }

    fun updatePitch(pitch: Float) = _uiState.update { it.copy(pitch = pitch.coerceIn(0.5f, 1.8f), selectedPresetId = "custom") }
    fun updateSpeechRate(rate: Float) = _uiState.update { it.copy(speechRate = rate.coerceIn(0.5f, 2.0f), selectedPresetId = "custom") }

    fun resetTuning() {
        val natural = StudioPresets.default
        _uiState.update { it.copy(selectedPresetId = natural.id, pitch = natural.pitch, speechRate = natural.speechRate) }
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
        val started = container.ttsEngine.speakPreview(state.scriptText, state.selectedVoice, state.pitch, state.speechRate)
        if (!started) _events.tryEmit(UiEvent.ShowMessage("Mesin suara belum siap."))
    }

    fun exportAndSaveAudio() {
        val state = _uiState.value
        if (state.isExporting) return
        val script = state.scriptText.trim()
        if (script.isEmpty()) {
            _events.tryEmit(UiEvent.ShowMessage("Tulis naskah terlebih dahulu."))
            return
        }
        if (engineState.value !is TtsEngineState.Ready) {
            _events.tryEmit(UiEvent.ShowMessage("Mesin TTS belum siap."))
            return
        }
        container.audioPlayer.stop()
        _uiState.update { it.copy(isExporting = true) }

        val finalTitle = state.title.trim().ifBlank { "Voice Over" }
        val presetLabel = StudioPresets.all.firstOrNull { it.id == state.selectedPresetId }?.label ?: "Kustom"
        val voice = state.selectedVoice
        val outputFile = File(
            WavUtils.voiceoversDir(getApplication()),
            "${WavUtils.sanitizeFileName(finalTitle)}_${System.currentTimeMillis()}.wav",
        )

        viewModelScope.launch {
            container.ttsEngine.synthesizeToWav(script, voice, state.pitch, state.speechRate, outputFile).fold(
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
                        sourceType = VoiceSourceType.TTS.dbValue,
                        effectName = presetLabel,
                    )
                    val savedId = container.repository.saveRecord(record)
                    _uiState.update { it.copy(isExporting = false) }
                    _events.tryEmit(UiEvent.ShowMessage("Audio WAV \"$finalTitle\" disimpan!"))
                    container.audioPlayer.playRecord(record.copy(id = savedId))
                },
                onFailure = { error ->
                    runCatching { outputFile.delete() }
                    _uiState.update { it.copy(isExporting = false) }
                    _events.tryEmit(UiEvent.ShowMessage(error.message ?: "Gagal menyimpan WAV."))
                },
            )
        }
    }

    // ---- LIBRARY & SETTINGS ----

    fun updateSearchQuery(query: String) = _uiState.update { it.copy(searchQuery = query) }
    fun selectLibraryFilter(filter: LibraryFilter) = _uiState.update { it.copy(libraryFilter = filter) }

    fun togglePlayRecord(record: VoiceOverRecord) {
        container.ttsEngine.stopPreview()
        if (!File(record.audioFilePath).exists()) {
            _events.tryEmit(UiEvent.ShowMessage("File audio tidak ditemukan."))
            return
        }
        container.audioPlayer.togglePlay(record)
    }

    fun pauseActiveAudio() = container.audioPlayer.pause()
    fun resumeActiveAudio() {
        container.ttsEngine.stopPreview()
        container.audioPlayer.resume()
    }
    fun seekActiveAudio(fraction: Float) = container.audioPlayer.seekTo(fraction)
    fun stopActiveAudio() = container.audioPlayer.stop()

    fun toggleFavorite(record: VoiceOverRecord) {
        viewModelScope.launch { container.repository.toggleFavorite(record) }
    }

    fun deleteRecord(record: VoiceOverRecord) {
        if (playbackState.value.activeRecordId == record.id) container.audioPlayer.stop()
        viewModelScope.launch {
            container.repository.deleteRecord(record)
            if (settings.value.referenceAudioPath == record.audioFilePath) {
                container.preferences.clearReferenceVoice()
            }
            _events.tryEmit(UiEvent.ShowMessage("Rekaman \"${record.title}\" dihapus."))
        }
    }

    fun loadRecordIntoStudio(record: VoiceOverRecord) {
        container.ttsEngine.stopPreview()
        val matchingVoice = (engineState.value as? TtsEngineState.Ready)?.voices?.firstOrNull { it.name == record.voiceName }
        val matchingPreset = StudioPresets.all.firstOrNull { it.label.equals(record.presetName, ignoreCase = true) }
        val targetMode = when (record.resolvedSourceType) {
            VoiceSourceType.AI_CLONE -> StudioMode.AI_CLONE
            VoiceSourceType.DUBBING, VoiceSourceType.REFERENCE -> StudioMode.DUBBING
            VoiceSourceType.TTS -> StudioMode.TTS
        }
        _uiState.update {
            it.copy(
                studioMode = targetMode,
                title = record.title,
                scriptText = record.scriptText,
                selectedVoice = matchingVoice ?: it.selectedVoice,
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
            WavUtils.exportToMusicFolder(getApplication(), File(record.audioFilePath), record.title).fold(
                onSuccess = { path -> _events.tryEmit(UiEvent.ShowMessage("Tersimpan di $path")) },
                onFailure = { _events.tryEmit(UiEvent.ShowMessage("Gagal mengekspor ke folder Musik.")) },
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
        viewModelScope.launch { container.preferences.setDarkMode(enabled) }
    }

    fun refreshTtsVoices() {
        container.ttsEngine.refreshVoices()
        _events.tryEmit(UiEvent.ShowMessage("Daftar suara perangkat disegarkan."))
    }

    fun retryTtsEngine() = container.ttsEngine.initialize()

    fun cleanupMissingRecords() {
        viewModelScope.launch {
            val removed = container.repository.removeMissingFiles()
            _events.tryEmit(
                UiEvent.ShowMessage(
                    if (removed > 0) "$removed data audio lama dibersihkan." else "Semua file audio masih tersimpan rapi.",
                ),
            )
        }
    }

    override fun onCleared() {
        container.voiceRecorder.cancelRecording()
        container.ttsEngine.stopPreview()
        super.onCleared()
    }
}
