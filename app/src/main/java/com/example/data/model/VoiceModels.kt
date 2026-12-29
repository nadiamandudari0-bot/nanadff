package com.example.data.model

import java.util.Locale

enum class StudioMode {
    DUBBING,
    AI_CLONE,
    TTS,
}

enum class VoiceSourceType(val dbValue: String, val badgeLabel: String) {
    DUBBING("DUBBING", "DUBBING"),
    REFERENCE("REFERENCE", "REFERENSI"),
    AI_CLONE("AI_CLONE", "AI KLON"),
    TTS("TTS", "TTS HP"),
    ;

    companion object {
        fun fromDb(value: String): VoiceSourceType =
            entries.firstOrNull { it.dbValue.equals(value, ignoreCase = true) } ?: TTS
    }
}

enum class CharacterEffect(
    val id: String,
    val label: String,
    val subtitle: String,
    val pitchFactor: Float,
) {
    NATURAL("natural", "Asli Studio", "Jernih & seimbang", 1.0f),
    CHILD("child", "Anak / Imut", "Ceria & ringan", 1.28f),
    CHIPMUNK("chipmunk", "Kartun Lucu", "Tinggi & jenaka", 1.52f),
    HERO("hero", "Berat / Hero", "Tegas & berwibawa", 0.82f),
    MONSTER("monster", "Monster", "Dalam & dramatis", 0.64f),
    RADIO("radio", "Radio / Robot", "Efek komunikasi", 1.0f),
    ECHO("echo", "Gema / Gua", "Ruang besar", 1.0f),
}

data class VoicePreset(
    val id: String,
    val label: String,
    val subtitle: String,
    val pitch: Float,
    val speechRate: Float,
)

data class ScriptTemplate(
    val id: String,
    val title: String,
    val category: String,
    val body: String,
    val suggestedPresetId: String,
)

data class VoiceOption(
    val name: String,
    val displayName: String,
    val locale: Locale,
    val languageLabel: String,
    val isOffline: Boolean,
    val qualityLabel: String,
    val qualityScore: Int,
) {
    val isIndonesian: Boolean
        get() = locale.language.equals("id", ignoreCase = true) ||
            locale.language.equals("in", ignoreCase = true)

    val isEnglish: Boolean
        get() = locale.language.equals("en", ignoreCase = true)
}

sealed class TtsEngineState {
    data object Initializing : TtsEngineState()
    data class Ready(
        val enginePackage: String,
        val voices: List<VoiceOption>,
    ) : TtsEngineState()
    data class Error(val message: String) : TtsEngineState()
}

data class PreviewState(
    val isSpeaking: Boolean = false,
    val spokenRangeStart: Int = -1,
    val spokenRangeEnd: Int = -1,
)

data class RecordingState(
    val isRecording: Boolean = false,
    val elapsedMs: Long = 0L,
    val liveAmplitude: Float = 0f,
    val liveBars: List<Float> = emptyList(),
    val lastRawFilePath: String? = null,
    val lastProcessedFilePath: String? = null,
    val lastProcessedDurationMs: Long = 0L,
    val lastProcessedPeaks: List<Float> = emptyList(),
    val isProcessingEffect: Boolean = false,
)

data class AudioPlaybackState(
    val activeRecordId: Long? = null,
    val activeTitle: String = "",
    val activeVoiceLabel: String = "",
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
) {
    val progress: Float
        get() = if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
}

object StudioPresets {
    val all: List<VoicePreset> = listOf(
        VoicePreset("natural", "Natural", "Seimbang & santai", 1.0f, 1.0f),
        VoicePreset("narator", "Narator", "Tenang & jelas", 0.90f, 0.90f),
        VoicePreset("berita", "Berita", "Tegas & formal", 0.96f, 1.08f),
        VoicePreset("reels", "Reels", "Cepat & dinamis", 1.06f, 1.24f),
        VoicePreset("sinematik", "Sinematik", "Dalam & dramatis", 0.78f, 0.84f),
        VoicePreset("ceria", "Ceria", "Hangat & iklan", 1.18f, 1.12f),
    )
    val default: VoicePreset = all.first()
}

object ScriptTemplates {
    val all: List<ScriptTemplate> = listOf(
        ScriptTemplate(
            id = "anim_dialog",
            title = "Dialog Animasi",
            category = "Animasi",
            body = "Hei! Jangan lari dulu dong... tunggu aku! Eh, lihat deh di balik pohon itu, kayaknya ada sesuatu yang menyala terang banget!",
            suggestedPresetId = "ceria",
        ),
        ScriptTemplate(
            id = "anim_hero",
            title = "Adegan Epik",
            category = "Animasi",
            body = "Dengarkan baik-baik! Selama langit ini masih biru dan kita berdiri bersama, tak ada satu pun bayangan yang bisa menghentikan langkah kita!",
            suggestedPresetId = "sinematik",
        ),
        ScriptTemplate(
            id = "tiktok_hook",
            title = "Hook TikTok",
            category = "Reels",
            body = "Tunggu sebentar, jangan di-scroll dulu! Tahu nggak sih, ternyata ada trik animasi super simpel yang bikin karaktermu langsung terasa hidup!",
            suggestedPresetId = "reels",
        ),
        ScriptTemplate(
            id = "story_dramatic",
            title = "Narasi Cerita",
            category = "Cerita",
            body = "Malam itu hujan turun lebih deras dari biasanya. Di ujung lorong yang sunyi, sebuah lampu kecil masih menyala, seolah menunggu seseorang yang lama tidak kembali.",
            suggestedPresetId = "narator",
        ),
        ScriptTemplate(
            id = "yt_intro",
            title = "Intro YouTube",
            category = "YouTube",
            body = "Halo semuanya, selamat datang kembali! Di episode kali ini kita akan membawakan cerita animasi baru yang seru. Pastikan tonton sampai akhir, ya!",
            suggestedPresetId = "ceria",
        ),
    )
}
