package com.example.whispertoinput.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "textops_profiles")
data class TextOpsProfile(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val endpoint: String = "https://api.openai.com/v1/chat/completions",
    val apiKey: String = "",
    val model: String = "gpt-4o-mini",
    val systemPrompt: String = "You are a helpful writing assistant. When given text and an editing command, return only the edited text without any preamble or explanation.",
    val isDefault: Boolean = false
)

@Dao
interface TextOpsProfileDao {
    @Query("SELECT * FROM textops_profiles ORDER BY isDefault DESC, name ASC")
    fun getAll(): Flow<List<TextOpsProfile>>

    @Query("SELECT * FROM textops_profiles WHERE isDefault = 1 LIMIT 1")
    suspend fun getDefault(): TextOpsProfile?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(profile: TextOpsProfile): Long

    @Update
    suspend fun update(profile: TextOpsProfile)

    @Delete
    suspend fun delete(profile: TextOpsProfile)

    @Query("UPDATE textops_profiles SET isDefault = 0")
    suspend fun clearDefaults()

    @Query("UPDATE textops_profiles SET isDefault = 1 WHERE id = :id")
    suspend fun setDefault(id: Long)

    @Query("SELECT COUNT(*) FROM textops_profiles")
    suspend fun count(): Int
}
