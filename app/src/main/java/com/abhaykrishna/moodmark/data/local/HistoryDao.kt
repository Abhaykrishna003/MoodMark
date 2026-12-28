package com.abhaykrishna.moodmark.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface HistoryDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHistory(history: ListeningHistoryEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllHistory(history: List<ListeningHistoryEntity>)

    @Update
    suspend fun updateHistory(history: ListeningHistoryEntity)

    @Query("SELECT * FROM listening_history ORDER BY playedAt DESC")
    fun getAllHistory(): Flow<List<ListeningHistoryEntity>>

    @Query("DELETE FROM listening_history WHERE id = :id")
    suspend fun deleteHistoryEntry(id: Long)

    @Query("DELETE FROM listening_history")
    suspend fun clearHistory()

    @Query("SELECT * FROM listening_history WHERE songId = :songId ORDER BY playedAt DESC")
    suspend fun getHistoryForSong(songId: Long): List<ListeningHistoryEntity>

    @Query("SELECT * FROM listening_history ORDER BY playedAt DESC")
    suspend fun getAllHistoryList(): List<ListeningHistoryEntity>
}
