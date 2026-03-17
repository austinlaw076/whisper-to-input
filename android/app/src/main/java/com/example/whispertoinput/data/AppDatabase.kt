package com.example.whispertoinput.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [SttProfile::class, TextOpsProfile::class, DictionaryEntry::class],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun sttProfileDao(): SttProfileDao
    abstract fun textOpsProfileDao(): TextOpsProfileDao
    abstract fun dictionaryEntryDao(): DictionaryEntryDao

    companion object {
        @Volatile private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "whisper_db"
                ).build()
                INSTANCE = instance
                instance
            }
        }
    }
}
