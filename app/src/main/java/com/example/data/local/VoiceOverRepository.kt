package com.example.data.local

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File

class VoiceOverRepository(
    private val dao: VoiceOverDao,
) {
    val allRecords: Flow<List<VoiceOverRecord>> = dao.observeAll()

    suspend fun saveRecord(record: VoiceOverRecord): Long = withContext(Dispatchers.IO) {
        dao.insert(record)
    }

    suspend fun toggleFavorite(record: VoiceOverRecord) = withContext(Dispatchers.IO) {
        dao.updateFavorite(record.id, !record.isFavorite)
    }

    suspend fun deleteRecord(record: VoiceOverRecord) = withContext(Dispatchers.IO) {
        runCatching {
            val file = File(record.audioFilePath)
            if (file.exists()) {
                file.delete()
            }
        }
        dao.deleteById(record.id)
    }

    suspend fun removeMissingFiles(): Int = withContext(Dispatchers.IO) {
        val records = dao.getAllOnce()
        var removed = 0
        for (record in records) {
            val file = File(record.audioFilePath)
            if (!file.exists() || file.length() == 0L) {
                dao.deleteById(record.id)
                removed++
            }
        }
        removed
    }
}
