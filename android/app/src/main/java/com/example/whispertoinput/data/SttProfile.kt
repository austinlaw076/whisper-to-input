package com.example.whispertoinput.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "stt_profiles")
data class SttProfile(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val backend: String = "OpenAI API",
    val endpoint: String = "",
    val apiKey: String = "",
    val model: String = "whisper-1",
    val languageCode: String = "auto",
    val isDefault: Boolean = false
)

@Dao
interface SttProfileDao {
    @Query("SELECT * FROM stt_profiles ORDER BY isDefault DESC, name ASC")
    fun getAll(): Flow<List<SttProfile>>

    @Query("SELECT * FROM stt_profiles WHERE isDefault = 1 LIMIT 1")
    suspend fun getDefault(): SttProfile?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(profile: SttProfile): Long

    @Update
    suspend fun update(profile: SttProfile)

    @Delete
    suspend fun delete(profile: SttProfile)

    @Query("UPDATE stt_profiles SET isDefault = 0")
    suspend fun clearDefaults()

    @Query("UPDATE stt_profiles SET isDefault = 1 WHERE id = :id")
    suspend fun setDefault(id: Long)

    @Query("SELECT COUNT(*) FROM stt_profiles")
    suspend fun count(): Int
}
