package com.example.whispertoinput.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "dictionary_entries")
data class DictionaryEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: String,        // TYPE_KEEP, TYPE_REPLACE, TYPE_PREFERRED
    val term: String,
    val replacement: String = ""  // only used for TYPE_REPLACE
) {
    companion object {
        const val TYPE_KEEP = "keep"
        const val TYPE_REPLACE = "replace"
        const val TYPE_PREFERRED = "preferred"
    }
}

@Dao
interface DictionaryEntryDao {
    @Query("SELECT * FROM dictionary_entries ORDER BY type, term ASC")
    fun getAll(): Flow<List<DictionaryEntry>>

    @Query("SELECT * FROM dictionary_entries")
    suspend fun getAllOnce(): List<DictionaryEntry>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: DictionaryEntry): Long

    @Update
    suspend fun update(entry: DictionaryEntry)

    @Delete
    suspend fun delete(entry: DictionaryEntry)
}
