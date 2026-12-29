package com.example.audio

import android.content.Context
import android.os.Build
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import com.example.data.model.PreviewState
import com.example.data.model.TtsEngineState
import com.example.data.model.VoiceOption
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.File
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.resume

class TtsEngineManager(private val appContext: Context) {

    private var tts: TextToSpeech? = null
    private var rawVoicesMap: Map<String, Voice> = emptyMap()

    private val _engineState = MutableStateFlow<TtsEngineState>(TtsEngineState.Initializing)
    val engineState: StateFlow<TtsEngineState> = _engineState.asStateFlow()

    private val _previewState = MutableStateFlow(PreviewState())
    val previewState: StateFlow<PreviewState> = _previewState.asStateFlow()

    private val exportCallbacks = ConcurrentHashMap<String, (Result<File>) -> Unit>()
    private val exportFiles = ConcurrentHashMap<String, File>()

    init {
        initialize()
    }

    fun initialize() {
        _engineState.value = TtsEngineState.Initializing
        runCatching { tts?.shutdown() }
        tts = TextToSpeech(appContext) { status ->
            val engine = tts
            if (status != TextToSpeech.SUCCESS || engine == null) {
                _engineState.value = TtsEngineState.Error(
                    "Mesin Text-to-Speech tidak tersedia atau gagal dimulai.",
                )
                return@TextToSpeech
            }
            attachListener(engine)
            loadVoices(engine)
        }
    }

    fun refreshVoices() {
        val engine = tts
        if (engine == null) {
            initialize()
            return
        }
        loadVoices(engine)
    }

    private fun attachListener(engine: TextToSpeech) {
        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                if (utteranceId?.startsWith(PREVIEW_PREFIX) == true) {
                    _previewState.value = PreviewState(isSpeaking = true)
                }
            }

            override fun onRangeStart(utteranceId: String?, start: Int, end: Int, frame: Int) {
                if (utteranceId?.startsWith(PREVIEW_PREFIX) == true) {
                    _previewState.value = PreviewState(
                        isSpeaking = true,
                        spokenRangeStart = start,
                        spokenRangeEnd = end,
                    )
                }
            }

            override fun onDone(utteranceId: String?) {
                if (utteranceId == null) return
                if (utteranceId.startsWith(PREVIEW_PREFIX)) {
                    _previewState.value = PreviewState(isSpeaking = false)
                } else if (utteranceId.startsWith(EXPORT_PREFIX)) {
                    val file = exportFiles.remove(utteranceId)
                    val callback = exportCallbacks.remove(utteranceId)
                    if (callback != null) {
                        if (file != null && file.exists() && file.length() > 44L) {
                            callback(Result.success(file))
                        } else {
                            callback(Result.failure(IllegalStateException("Audio WAV gagal dibuat (file kosong).")))
                        }
                    }
                }
            }

            @Deprecated("Deprecated in API 21")
            override fun onError(utteranceId: String?) {
                handleError(utteranceId, TextToSpeech.ERROR)
            }

            override fun onError(utteranceId: String?, errorCode: Int) {
                handleError(utteranceId, errorCode)
            }

            override fun onStop(utteranceId: String?, interrupted: Boolean) {
                if (utteranceId?.startsWith(PREVIEW_PREFIX) == true) {
                    _previewState.value = PreviewState(isSpeaking = false)
                } else if (utteranceId?.startsWith(EXPORT_PREFIX) == true) {
                    exportFiles.remove(utteranceId)
                    exportCallbacks.remove(utteranceId)?.invoke(
                        Result.failure(IllegalStateException("Proses ekspor dibatalkan.")),
                    )
                }
            }
        })
    }

    private fun handleError(utteranceId: String?, errorCode: Int) {
        if (utteranceId?.startsWith(PREVIEW_PREFIX) == true) {
            _previewState.value = PreviewState(isSpeaking = false)
        } else if (utteranceId?.startsWith(EXPORT_PREFIX) == true) {
            exportFiles.remove(utteranceId)
            exportCallbacks.remove(utteranceId)?.invoke(
                Result.failure(IllegalStateException("Gagal membuat audio (kode TTS: $errorCode).")),
            )
        }
    }

    private fun loadVoices(engine: TextToSpeech) {
        val rawVoices: Set<Voice> = runCatching { engine.voices ?: emptySet() }.getOrDefault(emptySet())
        rawVoicesMap = rawVoices.associateBy { it.name }

        val mapped = rawVoices.map { voice ->
            val locale = voice.locale ?: Locale.getDefault()
            val langName = locale.getDisplayName(Locale.forLanguageTag("id-ID"))
                .replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }
            val qualityScore = voice.quality
            val qualityLabel = when {
                qualityScore >= Voice.QUALITY_VERY_HIGH -> "Sangat Tinggi"
                qualityScore >= Voice.QUALITY_HIGH -> "Tinggi"
                qualityScore >= Voice.QUALITY_NORMAL -> "Standar"
                else -> "Ringan"
            }
            VoiceOption(
                name = voice.name,
                displayName = buildFriendlyVoiceName(voice, locale),
                locale = locale,
                languageLabel = langName,
                isOffline = !voice.isNetworkConnectionRequired,
                qualityLabel = qualityLabel,
                qualityScore = qualityScore,
            )
        }.sortedWith(
            compareByDescending<VoiceOption> { it.isIndonesian }
                .thenByDescending { it.isOffline }
                .thenByDescending { it.isEnglish }
                .thenByDescending { it.qualityScore }
                .thenBy { it.languageLabel }
                .thenBy { it.displayName },
        )

        val fallbackList = if (mapped.isNotEmpty()) {
            mapped
        } else {
            val indonesianLocale = Locale.forLanguageTag("id-ID")
            listOf(
                VoiceOption(
                    name = DEFAULT_SYSTEM_VOICE,
                    displayName = "Suara Bawaan Sistem",
                    locale = indonesianLocale,
                    languageLabel = "Bahasa Indonesia",
                    isOffline = true,
                    qualityLabel = "Standar",
                    qualityScore = Voice.QUALITY_NORMAL,
                ),
            )
        }

        val enginePackage = runCatching { engine.defaultEngine ?: "Android TTS" }.getOrDefault("Android TTS")
        _engineState.value = TtsEngineState.Ready(
            enginePackage = enginePackage,
            voices = fallbackList,
        )
    }

    private fun buildFriendlyVoiceName(voice: Voice, locale: Locale): String {
        val code = locale.toLanguageTag().uppercase(Locale.ROOT)
        val rawTail = voice.name
            .substringAfterLast("#")
            .substringAfterLast("-")
            .replace("_", " ")
            .trim()
        val label = when {
            rawTail.contains("female", ignoreCase = true) -> "Wanita"
            rawTail.contains("male", ignoreCase = true) -> "Pria"
            rawTail.length in 1..10 -> rawTail.uppercase(Locale.ROOT)
            else -> "Vokal"
        }
        val langShort = locale.getDisplayLanguage(Locale.forLanguageTag("id-ID"))
            .replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }
        return "$langShort • $label ($code)"
    }

    private fun applyVoiceParameters(
        engine: TextToSpeech,
        voiceOption: VoiceOption?,
        pitch: Float,
        speechRate: Float,
    ) {
        val selectedVoice = voiceOption?.let { rawVoicesMap[it.name] }
        if (selectedVoice != null) {
            engine.voice = selectedVoice
        } else if (voiceOption != null) {
            val result = engine.setLanguage(voiceOption.locale)
            if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                engine.language = Locale.getDefault()
            }
        } else {
            val idResult = engine.setLanguage(Locale.forLanguageTag("id-ID"))
            if (idResult == TextToSpeech.LANG_MISSING_DATA || idResult == TextToSpeech.LANG_NOT_SUPPORTED) {
                engine.language = Locale.getDefault()
            }
        }
        engine.setPitch(pitch.coerceIn(0.5f, 2.0f))
        engine.setSpeechRate(speechRate.coerceIn(0.4f, 2.5f))
    }

    fun speakPreview(
        text: String,
        voiceOption: VoiceOption?,
        pitch: Float,
        speechRate: Float,
    ): Boolean {
        val engine = tts ?: return false
        val cleaned = text.trim()
        if (cleaned.isEmpty()) return false
        applyVoiceParameters(engine, voiceOption, pitch, speechRate)
        val utteranceId = "$PREVIEW_PREFIX${UUID.randomUUID()}"
        val params = Bundle().apply {
            putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, 1.0f)
        }
        val res = engine.speak(cleaned, TextToSpeech.QUEUE_FLUSH, params, utteranceId)
        if (res == TextToSpeech.SUCCESS) {
            _previewState.value = PreviewState(isSpeaking = true)
            return true
        }
        return false
    }

    fun stopPreview() {
        runCatching { tts?.stop() }
        _previewState.value = PreviewState(isSpeaking = false)
    }

    suspend fun synthesizeToWav(
        text: String,
        voiceOption: VoiceOption?,
        pitch: Float,
        speechRate: Float,
        outputFile: File,
    ): Result<File> = suspendCancellableCoroutine { continuation ->
        val engine = tts
        if (engine == null) {
            continuation.resume(Result.failure(IllegalStateException("Mesin TTS belum siap.")))
            return@suspendCancellableCoroutine
        }
        val cleaned = text.trim()
        if (cleaned.isEmpty()) {
            continuation.resume(Result.failure(IllegalStateException("Naskah masih kosong.")))
            return@suspendCancellableCoroutine
        }

        // Stop any active preview before synthesizing to file
        stopPreview()
        applyVoiceParameters(engine, voiceOption, pitch, speechRate)

        val utteranceId = "$EXPORT_PREFIX${UUID.randomUUID()}"
        exportFiles[utteranceId] = outputFile
        exportCallbacks[utteranceId] = { result ->
            if (continuation.isActive) {
                continuation.resume(result)
            }
        }

        continuation.invokeOnCancellation {
            exportFiles.remove(utteranceId)
            exportCallbacks.remove(utteranceId)
            runCatching { engine.stop() }
        }

        val params = Bundle()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            params.putString(TextToSpeech.Engine.KEY_PARAM_UTTERANCE_ID, utteranceId)
        }
        val result = engine.synthesizeToFile(cleaned, params, outputFile, utteranceId)
        if (result != TextToSpeech.SUCCESS) {
            exportFiles.remove(utteranceId)
            exportCallbacks.remove(utteranceId)
            if (continuation.isActive) {
                continuation.resume(
                    Result.failure(IllegalStateException("Mesin TTS menolak permintaan ekspor audio.")),
                )
            }
        }
    }

    fun release() {
        exportCallbacks.clear()
        exportFiles.clear()
        runCatching {
            tts?.stop()
            tts?.shutdown()
        }
        tts = null
    }

    companion object {
        private const val PREVIEW_PREFIX = "preview_"
        private const val EXPORT_PREFIX = "export_"
        const val DEFAULT_SYSTEM_VOICE = "system_default"
    }
}
