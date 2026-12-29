package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [VoiceOverRecord::class],
    version = 2,
    exportSchema = false,
)
abstract class SuaraKuDatabase : RoomDatabase() {
    abstract fun voiceOverDao(): VoiceOverDao

    companion object {
        @Volatile
        private var instance: SuaraKuDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE voice_over_records ADD COLUMN sourceType TEXT NOT NULL DEFAULT 'TTS'",
                )
                db.execSQL(
                    "ALTER TABLE voice_over_records ADD COLUMN effectName TEXT NOT NULL DEFAULT ''",
                )
            }
        }

        fun getInstance(context: Context): SuaraKuDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    SuaraKuDatabase::class.java,
                    "suaraku_studio.db",
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
