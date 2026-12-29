package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface VoiceOverDao {
    @Query("SELECT * FROM voice_over_records ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<VoiceOverRecord>>

    @Query("SELECT * FROM voice_over_records ORDER BY createdAt DESC")
    suspend fun getAllOnce(): List<VoiceOverRecord>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(record: VoiceOverRecord): Long

    @Query("UPDATE voice_over_records SET isFavorite = :isFavorite WHERE id = :id")
    suspend fun updateFavorite(id: Long, isFavorite: Boolean)

    @Query("DELETE FROM voice_over_records WHERE id = :id")
    suspend fun deleteById(id: Long)
}
