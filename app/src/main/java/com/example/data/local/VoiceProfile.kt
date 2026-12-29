package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class VoiceCategory(val id: String, val label: String) {
    FEMALE("female", "Cewe"),
    MALE("male", "Cowo"),
    CHILD("child", "Anak Kecil"),
    NARRATOR("narrator", "Narator"),
    CUSTOM("custom", "Karakter"),
    ;

    companion object {
        fun fromId(value: String): VoiceCategory =
            entries.firstOrNull { it.id.equals(value, ignoreCase = true) } ?: CUSTOM
    }
}

@Entity(tableName = "voice_profiles")
data class VoiceProfile(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val category: String = VoiceCategory.CUSTOM.id,
    val audioFilePath: String,
    val transcript: String = "",
    val durationMs: Long = 0L,
    val createdAt: Long = System.currentTimeMillis(),
) {
    val resolvedCategory: VoiceCategory
        get() = VoiceCategory.fromId(category)
}
