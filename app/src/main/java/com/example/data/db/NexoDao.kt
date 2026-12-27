package com.example.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ConnectionProfileDao {
    @Query("SELECT * FROM connection_profiles ORDER BY lastConnectedAt DESC, createdAt DESC")
    fun observeAll(): Flow<List<ConnectionProfileEntity>>

    @Query("SELECT * FROM connection_profiles WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): ConnectionProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(profile: ConnectionProfileEntity): Long

    @Update
    suspend fun update(profile: ConnectionProfileEntity)

    @Delete
    suspend fun delete(profile: ConnectionProfileEntity)

    @Query("UPDATE connection_profiles SET lastConnectedAt = :timestamp WHERE id = :id")
    suspend fun markConnected(id: Long, timestamp: Long)
}

@Dao
interface MacroDao {
    @Query("SELECT * FROM macros ORDER BY isBuiltIn DESC, title ASC")
    fun observeAll(): Flow<List<MacroEntity>>

    @Query("SELECT COUNT(*) FROM macros")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(macro: MacroEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(macros: List<MacroEntity>)

    @Delete
    suspend fun delete(macro: MacroEntity)
}

@Dao
interface SessionHistoryDao {
    @Query("SELECT * FROM session_history ORDER BY endedAt DESC LIMIT 50")
    fun observeRecent(): Flow<List<SessionHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: SessionHistoryEntity)

    @Query("DELETE FROM session_history")
    suspend fun clearAll()
}
