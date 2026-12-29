package com.example.data.model

import java.util.Locale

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
        VoicePreset(
            id = "natural",
            label = "Natural",
            subtitle = "Seimbang & santai",
            pitch = 1.0f,
            speechRate = 1.0f,
        ),
        VoicePreset(
            id = "narator",
            label = "Narator",
            subtitle = "Tenang & jelas",
            pitch = 0.90f,
            speechRate = 0.90f,
        ),
        VoicePreset(
            id = "berita",
            label = "Berita",
            subtitle = "Tegas & formal",
            pitch = 0.96f,
            speechRate = 1.08f,
        ),
        VoicePreset(
            id = "reels",
            label = "Reels",
            subtitle = "Cepat & dinamis",
            pitch = 1.06f,
            speechRate = 1.24f,
        ),
        VoicePreset(
            id = "sinematik",
            label = "Sinematik",
            subtitle = "Dalam & dramatis",
            pitch = 0.78f,
            speechRate = 0.84f,
        ),
        VoicePreset(
            id = "ceria",
            label = "Ceria",
            subtitle = "Hangat & iklan",
            pitch = 1.18f,
            speechRate = 1.12f,
        ),
    )

    val default: VoicePreset = all.first()
}

object ScriptTemplates {
    val all: List<ScriptTemplate> = listOf(
        ScriptTemplate(
            id = "yt_intro",
            title = "Intro YouTube",
            category = "YouTube",
            body = "Halo semuanya, selamat datang kembali di channel ini! Di video kali ini, kita akan membahas tips praktis yang bisa langsung kamu terapkan hari ini. Pastikan tonton sampai selesai, ya!",
            suggestedPresetId = "ceria",
        ),
        ScriptTemplate(
            id = "tiktok_hook",
            title = "Hook TikTok",
            category = "Reels",
            body = "Tunggu sebentar, jangan di-scroll dulu! Tahu nggak sih, ternyata ada cara super simpel yang sering terlewat oleh banyak orang. Simak tiga langkah cepatnya berikut ini.",
            suggestedPresetId = "reels",
        ),
        ScriptTemplate(
            id = "podcast_open",
            title = "Pembuka Podcast",
            category = "Podcast",
            body = "Selamat malam, dan terima kasih sudah meluangkan waktu untuk mendengar. Ambil minuman hangatmu, duduk dengan nyaman, karena beberapa menit ke depan kita akan bercerita pelan-pelan tentang perjalanan hari ini.",
            suggestedPresetId = "narator",
        ),
        ScriptTemplate(
            id = "promo_produk",
            title = "Iklan Produk",
            category = "Promosi",
            body = "Ingin hasil yang lebih cepat, rapi, dan memuaskan setiap hari? Kenalkan koleksi terbaru kami yang dirancang khusus untuk kenyamanan kamu. Pesan sekarang dan rasakan bedanya sejak pemakaian pertama!",
            suggestedPresetId = "ceria",
        ),
        ScriptTemplate(
            id = "story_dramatic",
            title = "Narasi Cerita",
            category = "Cerita",
            body = "Malam itu hujan turun lebih deras dari biasanya. Di ujung lorong yang sunyi, sebuah lampu kecil masih menyala, seolah menunggu seseorang yang sejak lama tidak pernah kembali.",
            suggestedPresetId = "sinematik",
        ),
    )
}
