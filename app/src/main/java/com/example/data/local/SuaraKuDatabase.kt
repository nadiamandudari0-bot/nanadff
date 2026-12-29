package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [VoiceOverRecord::class],
    version = 1,
    exportSchema = false,
)
abstract class SuaraKuDatabase : RoomDatabase() {
    abstract fun voiceOverDao(): VoiceOverDao

    companion object {
        @Volatile
        private var instance: SuaraKuDatabase? = null

        fun getInstance(context: Context): SuaraKuDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    SuaraKuDatabase::class.java,
                    "suaraku_studio.db",
                ).build().also { instance = it }
            }
        }
    }
}
