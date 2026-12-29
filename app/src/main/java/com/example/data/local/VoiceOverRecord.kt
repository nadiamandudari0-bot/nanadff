package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "voice_over_records")
data class VoiceOverRecord(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val scriptText: String,
    val voiceName: String,
    val voiceLabel: String,
    val languageLabel: String,
    val pitch: Float,
    val speechRate: Float,
    val presetName: String,
    val audioFilePath: String,
    val durationMs: Long,
    val fileSizeBytes: Long,
    val waveformPeaks: String,
    val createdAt: Long = System.currentTimeMillis(),
    val isFavorite: Boolean = false,
) {
    fun parsedWaveform(): List<Float> {
        if (waveformPeaks.isBlank()) return emptyList()
        return waveformPeaks.split(",").mapNotNull { it.toFloatOrNull()?.coerceIn(0.08f, 1f) }
    }
}
